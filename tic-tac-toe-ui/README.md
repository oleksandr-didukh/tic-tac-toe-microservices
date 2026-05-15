# Tic-Tac-Toe UI

The React frontend for visualizing the automated Tic-Tac-Toe simulations in real-time.

## Architecture

The application is built using React and TypeScript, structured into modular components.

```mermaid
graph TD
    App[App Component] --> GameControls[GameControls Component]
    App --> GameResult[GameResult Component]
    App --> GameBoard[GameBoard Component]
    App --> GameLog[GameLog Component]
    
    App -.->|Custom Hook| useGameSession((useGameSession Hook))
    useGameSession -.->|API Calls| APIService{api.ts Service}
    useGameSession -.->|SSE| EventSource
```

## Best Practices Implemented

* **Modular Components:** UI is split into logical, reusable parts.
* **Custom Hooks:** State management and SSE event listening are encapsulated in `useGameSession`.
* **CSS Modules:** Styling is scoped locally to avoid global namespace collisions (`*.module.css`).
* **Environment Configuration:** API endpoints are driven by `.env` variables (`API_GW_URL`), defaulting to `http://localhost:29000`.
* **Strict Typing:** Uses TypeScript interfaces for domain objects (`Move`, `GameSession`).

## Tech Stack
* React 19
* TypeScript
* Vite
* CSS Modules
