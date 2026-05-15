export interface Move {
  player: string;
  row: number;
  col: number;
}

export type SessionStatus = 'CREATED' | 'IN_PROGRESS' | 'FINISHED' | 'CANCELLED' | 'FAILED';
export type Player = 'X' | 'O';

export interface GameState {
  id: string;
  boardSize: number;
  board: (string | null)[][];
  status: string;
  moveCount: number;
}

export interface GameSession {
  id: string;
  boardSize: number;
  status: SessionStatus;
  currentPlayer: Player;
  currentGameState?: GameState | null;
  moves: Move[];
  version?: number | null;
  failureReason?: string;
}

export interface ErrorResponse {
  code: string;
  message: string;
}
