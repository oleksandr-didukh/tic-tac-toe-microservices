import styles from './GameBoard.module.css';
import type {GameSession, GameState} from '../../types/game';

interface GameBoardProps {
  session: GameSession;
  gameState: GameState;
}

type Position = [number, number];

function getWinningPositions(gameState: GameState): Position[] {
  const { board, status } = gameState;
  const winner = status === 'WIN_X' ? 'X' : status === 'WIN_O' ? 'O' : null;

  if (!winner) {
    return [];
  }

  const size = gameState.boardSize;

  for (let row = 0; row < size; row++) {
    if (board[row].every(cell => cell === winner)) {
      return board[row].map((_, col) => [row, col]);
    }
  }

  for (let col = 0; col < size; col++) {
    if (board.every(row => row[col] === winner)) {
      return board.map((_, row) => [row, col]);
    }
  }

  if (board.every((row, index) => row[index] === winner)) {
    return board.map((_, index) => [index, index]);
  }

  if (board.every((row, index) => row[size - 1 - index] === winner)) {
    return board.map((_, index) => [index, size - 1 - index]);
  }

  return [];
}

function isWinningCell(positions: Position[], rowIndex: number, colIndex: number): boolean {
  return positions.some(([r, c]) => r === rowIndex && c === colIndex);
}

export function GameBoard({ session, gameState }: GameBoardProps) {
  const winningPositions = getWinningPositions(gameState);

  return (
    <div className={styles.boardSection}>
      <div className={styles.status}>
        <p>Session State: <strong>{session.status}</strong></p>
        {session.status === 'IN_PROGRESS' && (
          <p>Current Turn: <span className={`${styles.playerBadge} ${styles[session.currentPlayer.toLowerCase()]}`}>{session.currentPlayer}</span></p>
        )}
      </div>
      
      <div 
        className={styles.board} 
        style={{ 
          gridTemplateColumns: `repeat(${session.boardSize}, 1fr)`,
          gridTemplateRows: `repeat(${session.boardSize}, 1fr)`
        }}
      >
        {gameState.board.map((row, rowIndex) =>
          row.map((cell, colIndex) => (
            <div
              key={`${rowIndex}-${colIndex}`}
              className={`${styles.cell} ${cell ? styles[cell.toLowerCase()] : ''} ${isWinningCell(winningPositions, rowIndex, colIndex) ? styles.winningCell : ''}`}
            >
              <span className={styles.cellValue}>{cell}</span>
              {isWinningCell(winningPositions, rowIndex, colIndex) && (
                <span className={styles.flamingoBlink} aria-hidden="true">🦩</span>
              )}
            </div>
          ))
        )}
      </div>
    </div>
  );
}
