# Poker with Friends

Multiplayer Texas Hold'em (No-Limit, play chips only). Create a room, share the 6-character code or link, and play with friends in the browser.

- **Frontend:** React + Vite (`frontend/`)
- **Backend:** Java 17, Spring Boot, WebSocket/STOMP (`backend/`). The server deals cards and validates every move; players never receive other players' hole cards until showdown.

## Deploy for free (Render)

[![Deploy to Render](https://render.com/images/deploy-to-render-button.svg)](https://render.com/deploy?repo=https://github.com/shreyash9107/poker-with-friends)

The `Dockerfile` builds the React app and bundles it into the Spring Boot jar, so a single free web service serves both. `render.yaml` configures it. Free instances sleep after 15 minutes idle; the first visit after that takes about a minute.

## Run locally

```bash
# backend on :8080
cd backend && ./mvnw spring-boot:run

# frontend on :5173 (proxies /api and /ws to :8080)
cd frontend && npm install && npm run dev
```

Or run everything in one container:

```bash
docker build -t poker . && docker run -p 8080:8080 poker
```

## Tests

```bash
cd backend && ./mvnw test
```

## Rules

- 2 to 8 players per room. Host sets starting chips (default 1,000), blinds (default 10/20) and whether rebuys are allowed.
- Dealer button moves left each hand. Heads-up, the dealer posts the small blind.
- Pre-flop, flop, turn, river, showdown. Best 5 of 7 cards wins; ties split, odd chip goes to the first winner left of the dealer.
- Fold, check, call, bet/raise, all-in. Minimum raise equals the last raise. An incomplete all-in raise does not reopen raising for players who already acted.
- Side pots are created automatically for all-ins.
- 30-second turn timer: check if possible, otherwise fold.
- A disconnected player has 60 seconds to rejoin (same browser), then folds and sits out until they return.
