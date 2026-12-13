# Implementor FAQ
Answers to questions about how and why Hiscores works the way it does.
Add a question when someone asks it; fix its answer when the code changes it.

## API

### How can a script submit a score with a sharing link?
Hiscores has no command-line tool of its own, so a script sends one `POST` request with the token from the link.
- A sharing link has the form `{{base-url}}/#/games/{{game-id}}?token={{token}}`.
- The link itself only opens the web app, because a browser never sends the part after `#` to the server.
- The script therefore takes the game id and the token from the link, and calls the API under `{{base-url}}/api`:

  ```bash
  curl -i "{{base-url}}/api/games/{{game-id}}/scores" \
    -H "Authorization: Bearer {{token}}" \
    -H "Content-Type: application/json" \
    -d '{"player-name": "Hilde", "score": 400}'
  ```

- `player-name` is mandatory, because a sharing token identifies a game and not a player.
- `201 Created` means the score is kept; `202 Accepted` means it is valid but too low for the leaderboard.

Details: [rest-api-spec.md](specs/rest-api-spec.md) "Submit a Score",
[ScoreRoutes.java](../server/src/main/java/com/pellicciotta/hiscores/server/ScoreRoutes.java), and
[token-manager.js](../webapp/src/js/views/token-manager.js), which builds the link.

## Admin Console

### Why are there no broadcasts or system events?
Hiscores has neither feature: its server has no route or table for them, and no requirement asks for them.
- The Admin Console has six screens: Overview, Users, Games, Tokens, Logs, and Changelog.
- Inbox messages come only from the app itself: a submitted or removed score, a removed game, or a planned account deletion.
- Logs shows recent server log entries, but they live in memory and a restart clears them, so they are no audit trail.
- Auth and Todos do have both features, with their own API routes behind the shared screens of support.webapp.
- The vendored copy here already holds those screens, so only the server side, the adapters, and the wiring are missing.

Details: [admin-spec.md](specs/admin-spec.md), [data-model-spec.md](specs/data-model-spec.md),
[LogBuffer.java](../server/src/main/java/com/pellicciotta/hiscores/server/LogBuffer.java), and
[screens.js](../admin/js/screens.js).

## Review Instance

### How does the reviewer sign in again after Sign out?
Remove the `hiscores.review-start-id` key from the browser's `localStorage` and reload the page.
- The web app signs the reviewer in once per server start and remembers that start under this key.
  So Sign out holds, and the signed-out views stay reviewable.
- Run this in the browser console: `localStorage.removeItem('hiscores.review-start-id'); location.reload()`.
- A private window also signs in, because it starts without the key.
- The next start of the review server signs in again too, but it reloads the dataset and drops all changes.
- The Sign in button does not help, because it goes to the real Auth service.

Details: [devops.md](devops.md#review-instance) and `reviewSignIn` in [auth.js](../webapp/src/js/auth.js).
