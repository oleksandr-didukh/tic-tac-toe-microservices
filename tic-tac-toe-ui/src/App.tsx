import {useGameSession} from './hooks/useGameSession';
import {GameControls} from './components/GameControls/GameControls';
import {GameBoard} from './components/GameBoard/GameBoard';
import {GameLog} from './components/GameLog/GameLog';
import {GameResult} from './components/GameResult/GameResult';
import styles from './App.module.css';
import './global.css';
import type {CSSProperties} from 'react';

function App() {
  const {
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
  } = useGameSession();

  const canReset = !(isSimulating && session?.status === 'IN_PROGRESS');

  const flamingoCloud = Array.from({length: 48}, (_, index) => {
    const phase = (index * 17) % 100;
    return {
      left: `${(phase * 1.17) % 100}%`,
      top: `${(index * 11.3) % 100}%`,
      size: 0.55 + (index % 7) * 0.12,
      rotation: -20 + (index % 9) * 5,
      drift: ((index % 6) - 3) * 6,
      duration: 10 + (index % 9),
      delay: phase / 8
    };
  });

  const flamingoStyle = (flamingo: { left: string; top: string; size: number; rotation: number; drift: number; duration: number; delay: number; }): CSSProperties & {[key: string]: string} => ({
    ['--left']: flamingo.left,
    ['--top']: flamingo.top,
    ['--size']: `${flamingo.size}`,
    ['--rotation']: `${flamingo.rotation}deg`,
    ['--drift']: `${flamingo.drift}px`,
    ['--duration']: `${flamingo.duration}s`,
    ['--delay']: `${flamingo.delay}s`
  } as CSSProperties & {[key: string]: string});

  return (
    <div className={styles.appContainer}>
      <div className={styles.flamingoLayer} aria-hidden="true">
        {flamingoCloud.map((flamingo, index) => (
            <span
                key={`flamingo-${index}`}
                className={styles.flamingo}
                style={flamingoStyle(flamingo)}
            />
        ))}
      </div>

      <h1>Tic Tac Toe Simulation</h1>
      
      <GameControls 
        boardSize={boardSize} setBoardSize={setBoardSize}
        strategyX={strategyX} setStrategyX={setStrategyX}
        strategyO={strategyO} setStrategyO={setStrategyO}
        delay={delay} setDelay={setDelay}
        isSimulating={isSimulating}
        canReset={canReset}
        startSimulation={startSimulation}
        stopSimulation={stopSimulation}
        resetGame={resetGame}
      />

      {error && <div className={styles.error}>{error}</div>}
      {notice && <div className={styles.notice}>{notice}</div>}

      {session && (
        <div className={styles.gameArea}>
          <GameResult status={session.status} gameStatus={session.currentGameState?.status} failureReason={session.failureReason} />
          
          {session.currentGameState && (
            <div className={styles.gameMain}>
              <GameBoard session={session} gameState={session.currentGameState} />
              <GameLog moves={session.moves} />
            </div>
          )}
        </div>
      )}
    </div>
  );
}

export default App;
