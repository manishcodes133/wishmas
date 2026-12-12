# Wishmas frontend

React 19 + TypeScript + Vite. See the root [README](../README.md) and
[docs/ARCHITECTURE.md](../docs/ARCHITECTURE.md#6-frontend-architecture).

| Script | Purpose |
|---|---|
| `npm run dev` | Dev server on :5173 (proxies /api, /actuator, /ws to `BACKEND_URL`) |
| `npm run typecheck` | TypeScript project build check |
| `npm run lint` | oxlint |
| `npm test` | Vitest (jsdom) |
| `npm run build` | Production build to `dist/` |
