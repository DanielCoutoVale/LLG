# Networking

The main scene sends `test message` to `POST http://127.0.0.1:8080/message`
when it starts and displays the server's acknowledgement.

Start the server with `./gradlew :server:application:run`, then run
`client/project.godot` in Godot 4. The response is a fixed acknowledgement and
does not contain the submitted message or simulation state.
