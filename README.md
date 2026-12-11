# LLG

Latin language game and research simulation based on systemic-functional linguistics.

- [Architecture](specifications/architecture.md)
- [Roadmap](ROADMAP.md)
- [Tickets](tickets/INDEX.md)
- [Agent instructions](AGENTS.md)

Status: foundation scaffold, not a working simulation. The client can display a
fixed server acknowledgement and the four base modules have independent
PostgreSQL stores. See [F06](tickets/01-foundation/F06.md),
[F07](tickets/01-foundation/F07.md), and [F08](tickets/01-foundation/F08.md)
for evidence and outstanding platform checks.

## Local startup

Install Java 25, Docker Compose, and Godot 4.4.1. From the repository root,
choose local database credentials without committing them (the password prompt
below is for Bash):

```bash
export LLG_DATABASE_NAME=llg LLG_DATABASE_USER=llg
read -rs -p 'Local PostgreSQL password: ' LLG_DATABASE_PASSWORD; echo
export LLG_DATABASE_PASSWORD
export LLG_DATABASE_URL=jdbc:postgresql://127.0.0.1:5432/llg
docker compose up -d --wait
./gradlew :server:application:run
```

In another terminal, open `client/project.godot` in Godot and run the main
scene. With the default local endpoint it should display `test message received`.
The server requires PostgreSQL to be available before it starts. Compose
initialization credentials and database name apply only to an empty volume;
see [F07](tickets/01-foundation/F07.md) for persistence and cleanup. For
remote or browser configuration and deployment precautions, see
[networking](client/networking/README.md). Do not expose the HTTP server
directly to the public internet.

Run `./gradlew clean test` for Java regressions. Real PostgreSQL acceptance is
a separate `:server:application:postgresTest` task; see F07 for prerequisites.
