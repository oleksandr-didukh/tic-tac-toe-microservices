import styles from './GameResult.module.css';

interface GameResultProps {
  status: string;
  gameStatus?: string;
  failureReason?: string;
}

export function GameResult({ status, gameStatus, failureReason }: GameResultProps) {
  if (status !== 'FINISHED' && status !== 'CANCELLED' && status !== 'FAILED') {
    return null;
  }

  const isFinished = status === 'FINISHED';
  const displayStatus = gameStatus ? gameStatus.replace('_', ' ') : '';

  return (
    <div className={`${styles.gameResult} ${isFinished ? styles.finished : styles.cancelled}`}>
      {isFinished ? (
        <h2>Game Over: {displayStatus}</h2>
      ) : status === 'FAILED' ? (
        <h2>Simulation Failed: {failureReason || 'Unknown error'}</h2>
      ) : (
        <h2>Simulation Stopped Manually</h2>
      )}
    </div>
  );
}
