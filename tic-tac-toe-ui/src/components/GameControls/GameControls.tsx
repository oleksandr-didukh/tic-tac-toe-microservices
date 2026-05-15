import styles from './GameControls.module.css';

interface GameControlsProps {
  boardSize: number;
  setBoardSize: (s: number) => void;
  strategyX: string;
  setStrategyX: (s: string) => void;
  strategyO: string;
  setStrategyO: (s: string) => void;
  delay: number;
  setDelay: (d: number) => void;
  isSimulating: boolean;
  canReset: boolean;
  startSimulation: () => void;
  stopSimulation: () => void;
  resetGame: () => void;
}

export function GameControls(props: GameControlsProps) {
  return (
    <div className={styles.controls}>
      <div className={styles.controlGroup}>
        <label htmlFor="board-size">Board Size: </label>
        <select 
          id="board-size" 
          value={props.boardSize} 
          onChange={(e) => props.setBoardSize(Number(e.target.value))}
          disabled={props.isSimulating}
        >
          {[3, 4, 5, 6].map(size => (
            <option key={size} value={size}>{size}x{size}</option>
          ))}
        </select>
      </div>

      <div className={styles.controlGroup}>
        <label htmlFor="strategyX">Strategy (Player X): </label>
        <select 
          id="strategyX" 
          value={props.strategyX} 
          onChange={(e) => props.setStrategyX(e.target.value)}
          disabled={props.isSimulating}
        >
          <option value="RANDOM">RandomMoveStrategy</option>
          <option value="HEURISTIC">HeuristicMoveStrategy</option>
        </select>
      </div>

      <div className={styles.controlGroup}>
        <label htmlFor="strategyO">Strategy (Player O): </label>
        <select 
          id="strategyO" 
          value={props.strategyO} 
          onChange={(e) => props.setStrategyO(e.target.value)}
          disabled={props.isSimulating}
        >
          <option value="RANDOM">RandomMoveStrategy</option>
          <option value="HEURISTIC">HeuristicMoveStrategy</option>
        </select>
      </div>

      <div className={styles.controlGroup}>
        <label htmlFor="delay">Play Delay (ms): </label>
        <input 
          id="delay"
          type="number"
          min="50"
          max="5000"
          value={props.delay}
          onChange={(e) => props.setDelay(Number(e.target.value))}
          disabled={props.isSimulating}
        />
      </div>
      
      <div className={styles.buttonGroup}>
        {!props.isSimulating ? (
          <button className={`${styles.btn} ${styles.btnStart}`} onClick={props.startSimulation}>
            Start Simulation
          </button>
        ) : (
          <button className={`${styles.btn} ${styles.btnStop}`} onClick={props.stopSimulation}>
            Stop Simulation
          </button>
        )}
        
        <button 
          className={`${styles.btn} ${styles.btnReset}`} 
          onClick={props.resetGame} 
          disabled={!props.canReset}
        >
          Reset
        </button>
      </div>
    </div>
  );
}