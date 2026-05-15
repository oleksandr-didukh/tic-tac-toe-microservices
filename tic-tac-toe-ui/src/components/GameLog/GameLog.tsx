import styles from './GameLog.module.css';
import type {Move} from '../../types/game';

interface GameLogProps {
  moves: Move[];
}

export function GameLog({ moves }: GameLogProps) {
  return (
    <div className={styles.logSection}>
      <h3>Move History</h3>
      <ul className={styles.moveLog}>
        {moves && moves.length > 0 ? (
          moves.map((move, idx) => (
            <li key={idx}>
              <span className={`${styles.playerBadge} ${styles[move.player.toLowerCase()]}`}>{move.player}</span> 
              moved to row {move.row}, col {move.col}
            </li>
          ))
        ) : (
          <li className={styles.noMoves}>No moves yet...</li>
        )}
      </ul>
    </div>
  );
}