import type { ErrorResponse } from '../types/game';

export const API_GW_BASE_URL = import.meta.env.API_GW_URL || 'http://localhost:29000';

export const createSession = async (boardSize: number) => {
  const res = await fetch(`${API_GW_BASE_URL}/api/v1/sessions`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ boardSize })
  });
  if (!res.ok) {
    const errData: ErrorResponse | null = await res.json().catch(() => null);
    throw new Error(errData?.message || `Failed to create session (Code: ${errData?.code || 'UNKNOWN'})`);
  }
  return res.json();
};

export const simulateSession = async (sessionId: string, strategyX: string, strategyO: string, delayMs: number) => {
  const res = await fetch(`${API_GW_BASE_URL}/api/v1/sessions/${sessionId}/simulate`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ strategyX, strategyO, delayMs })
  });
  if (!res.ok) {
    const errData: ErrorResponse | null = await res.json().catch(() => null);
    throw new Error(errData?.message || `Failed to start simulation (Code: ${errData?.code || 'UNKNOWN'})`);
  }
};

export const getSession = async (sessionId: string) => {
  const res = await fetch(`${API_GW_BASE_URL}/api/v1/sessions/${sessionId}`);
  if (!res.ok) {
    const errData: ErrorResponse | null = await res.json().catch(() => null);
    throw new Error(errData?.message || `Failed to refresh session (Code: ${errData?.code || 'UNKNOWN'})`);
  }
  return res.json();
};

export const stopSession = async (sessionId: string) => {
  const res = await fetch(`${API_GW_BASE_URL}/api/v1/sessions/${sessionId}`, { method: 'DELETE' });
  if (!res.ok) {
    const errData: ErrorResponse | null = await res.json().catch(() => null);
    throw new Error(errData?.message || `Failed to stop session (Code: ${errData?.code || 'UNKNOWN'})`);
  }
};

export const getSessionStreamUrl = (sessionId: string) => {
  return `${API_GW_BASE_URL}/api/v1/stream/sessions/${sessionId}`;
};
