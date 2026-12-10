# Networking

The main scene sends `test message` to `/message` when it starts and displays
the fixed acknowledgement, without returning the submitted message or simulation
state.

## Configuration

The server reads `LLG_BIND_ADDRESS` (default `127.0.0.1`), `LLG_BIND_PORT`
(default `8080`, or `0` for an ephemeral port), and `LLG_ALLOWED_ORIGINS`
(default empty). Start it with `./gradlew :server:application:run`; the
`LLG_DATABASE_URL`, `LLG_DATABASE_USER`, and `LLG_DATABASE_PASSWORD`
environment variables and an initialized PostgreSQL server are also required.

Set `networking/server_url` in `client/project.godot` to the **full** HTTP(S)
endpoint, including `/message`, before running or exporting the Godot project.
When empty, native clients use `http://127.0.0.1:8080/message`; web clients use
the page's origin plus `/message`. For a web client, JavaScriptBridge must be
available. A native client on another machine must use the server's reachable
address, not its own localhost.

For a browser served from the same origin, reverse proxy `/message` to the
server and leave both `server_url` and `LLG_ALLOWED_ORIGINS` empty. For a
separate browser origin, set `server_url` to the server's externally reachable
HTTPS endpoint and set `LLG_ALLOWED_ORIGINS` to a comma-separated list of exact
browser origins, for example `https://client.example:8443,https://other.example`.
An origin contains a scheme, host and optional port, not a path or trailing
slash. Wildcards are not supported. The server permits only POST and the
`Content-Type` header in CORS preflights.

## Deployment safety

The HTTP server has no TLS, authentication, authorization, or rate limiting.
Do not expose it directly to the public internet. Use a trusted network and a
properly secured HTTPS reverse proxy with access controls and rate limits;
restrict the bind address and firewall to the necessary interfaces and peers.
For example, set `LLG_BIND_ADDRESS` to a specific private interface only when
remote access is required. CORS controls browser response access, not
authentication or access by non-browser clients. Use HTTPS for the page and
endpoint to avoid mixed-content blocking and protect traffic. Secure PostgreSQL
separately and do not place database credentials in client exports.
