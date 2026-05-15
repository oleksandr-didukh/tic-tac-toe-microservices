import {useCallback, useEffect, useRef, useState} from 'react';
import type {GameSession} from '../types/game';
import * as api from '../services/api';

type SessionUpdateSource = 'poll' | 'sse';

export function useGameSession() {
  const [boardSize, setBoardSize] = useState<number>(3);
  const [strategyX, setStrategyX] = useState<string>('RANDOM');
  const [strategyO, setStrategyO] = useState<string>('RANDOM');
  const [delay, setDelay] = useState<number>(500);

  const [session, setSession] = useState<GameSession | null>(null);
  const [error, setError] = useState<string>('');
  const [notice, setNotice] = useState<string>('');
  const [isSimulating, setIsSimulating] = useState(false);

  const sessionRef = useRef<GameSession | null>(null);
  const lastAppliedVersionRef = useRef<number | null>(null);
  const eventSourceRef = useRef<EventSource | null>(null);
  const serviceShutdownRef = useRef(false);
  const streamOpenedRef = useRef(false);

  const closeStream = useCallback(() => {
    if (eventSourceRef.current) {
      eventSourceRef.current.close();
      eventSourceRef.current = null;
    }
  }, []);

  const setSessionState = useCallback((nextSession: GameSession | null) => {
    sessionRef.current = nextSession;
    if (nextSession?.version != null) {
      lastAppliedVersionRef.current = nextSession.version;
    }
    setSession(nextSession);
  }, []);

  const isOlderUpdate = useCallback((incomingSession: GameSession) => {
    if (incomingSession.version == null) {
      return false;
    }

    return lastAppliedVersionRef.current != null && incomingSession.version <= lastAppliedVersionRef.current;
  }, []);

  const handleTerminalSession = useCallback((updatedSession: GameSession) => {
    if (updatedSession.status === 'FINISHED' || updatedSession.status === 'CANCELLED' || updatedSession.status === 'FAILED') {
      closeStream();
      setIsSimulating(false);
      if (updatedSession.status === 'FAILED') {
        setError(updatedSession.failureReason || 'Simulation failed.');
      }
    }
  }, [closeStream]);

  const applySessionUpdate = useCallback((updatedSession: GameSession) => {
    if (isOlderUpdate(updatedSession)) {
      console.debug(
          `Ignored stale session update for ${updatedSession.id}: v${updatedSession.version} <= v${lastAppliedVersionRef.current}`
      );
      return;
    }

    setSessionState(updatedSession);
    handleTerminalSession(updatedSession);
  }, [handleTerminalSession, isOlderUpdate, setSessionState]);

  const refreshSession = useCallback(async (sessionId: string, source: SessionUpdateSource) => {
    try {
      const refreshedSession = await api.getSession(sessionId);
      console.debug(`Session snapshot (${source}) fetched: id=${refreshedSession.id}, v=${refreshedSession.version}`);
      applySessionUpdate(refreshedSession);
    } catch (err) {
      console.error(`Failed to refresh session from ${source}:`, err);
      closeStream();
      setIsSimulating(false);
      setError(err instanceof Error ? err.message : 'Could not refresh the simulation state.');
    }
  }, [applySessionUpdate, closeStream]);

  useEffect(() => {
    return () => {
      closeStream();
    };
  }, [closeStream]);

  const resetGame = () => {
    closeStream();
    setSessionState(null);
    setError('');
    setNotice('');
    setIsSimulating(false);
    serviceShutdownRef.current = false;
    streamOpenedRef.current = false;
    lastAppliedVersionRef.current = null;
  };

  const stopSimulation = async () => {
    if (!sessionRef.current) return;
    try {
      await api.stopSession(sessionRef.current.id);
      void refreshSession(sessionRef.current.id, 'poll');
    } catch (err) {
      console.error('Failed to stop simulation:', err);
      setError(err instanceof Error ? err.message : 'Failed to stop simulation.');
    }
  };

  const startSimulation = async () => {
    setError('');
    setNotice('');
    setSessionState(null);
    setIsSimulating(true);
    serviceShutdownRef.current = false;
    streamOpenedRef.current = false;
    closeStream();

    try {
      const sessionData = await api.createSession(boardSize);
      setSessionState(sessionData);

      const es = new EventSource(api.getSessionStreamUrl(sessionData.id));
      eventSourceRef.current = es;

      es.onopen = () => {
        streamOpenedRef.current = true;
        void refreshSession(sessionData.id, 'sse');
      };

      es.addEventListener('session-update', (event) => {
        try {
          const updatedSession: GameSession = JSON.parse(event.data);
          applySessionUpdate(updatedSession);
        } catch (err) {
          console.error('Failed to parse session update event:', err);
          setError('Received invalid session update event.');
        }
      });

      es.addEventListener('service-shutdown', () => {
        serviceShutdownRef.current = true;
        closeStream();
        setIsSimulating(false);
        setNotice('Game Session Service is shutting down. The last visible board state may not include the final move.');
      });

      es.onerror = () => {
        console.error('SSE Error:', sessionData.id);
        closeStream();
        if (serviceShutdownRef.current) {
          return;
        }
        setIsSimulating(false);
        if (streamOpenedRef.current) {
          setNotice('Game Session Service is no longer streaming updates. The last visible board state may not include the final move.');
          void refreshSession(sessionData.id, 'sse');
        } else {
          setError('Could not connect to the simulation stream.');
        }
      };

      await api.simulateSession(sessionData.id, strategyX, strategyO, delay);

    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'An error occurred';
      setError(msg);
      setIsSimulating(false);
      closeStream();
      serviceShutdownRef.current = false;
      streamOpenedRef.current = false;
    }
  };

  useEffect(() => {
    if (!isSimulating || !session?.id) {
      return;
    }

    const intervalId = window.setInterval(() => {
      if (eventSourceRef.current?.readyState === EventSource.OPEN) {
        return;
      }

      void refreshSession(session.id, 'poll');
    }, 1000);

    return () => window.clearInterval(intervalId);
  }, [isSimulating, refreshSession, session?.id]);

  return {
    boardSize, setBoardSize,
    strategyX, setStrategyX,
    strategyO, setStrategyO,
    delay, setDelay,
    session,
    error,
    notice,
    isSimulating,
    startSimulation,
    stopSimulation,
    resetGame
  };
}
