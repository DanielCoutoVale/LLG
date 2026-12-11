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

## Export and platform checks

The presets in `client/export_presets.cfg` target Godot **4.4.1 stable** and
its matching export templates: Web (without threads), Linux and Windows
(x86_64), macOS (universal), Android (APK), and iOS (Xcode project). Install that Godot version
and its export templates first. Run the following from the repository root;
`godot` below denotes the 4.4.1 executable. Keep the output directory outside
the project so exports cannot be included in subsequent exports:

```sh
mkdir -p /tmp/llg-exports/{web,linux,windows,macos,android}
godot --headless --path client --editor --import
godot --headless --path client --export-debug Web /tmp/llg-exports/web/index.html
godot --headless --path client --export-debug Linux /tmp/llg-exports/linux/llg.x86_64
godot --headless --path client --export-debug Windows /tmp/llg-exports/windows/llg.exe
godot --headless --path client --export-debug macOS /tmp/llg-exports/macos/llg.zip
godot --headless --path client --export-debug Android /tmp/llg-exports/android/llg.apk
```

For Android, configure the Android SDK, Java SDK and a local debug keystore in
Godot's Editor Settings before exporting; install the APK using `adb install -r`
and launch it on a device. The preset requests the Internet permission. For a
device, configure a reachable HTTPS endpoint before export; its localhost is
the device itself, and Android may block cleartext HTTP. The placeholder
`org.example.llg` Android package and macOS bundle IDs must be replaced with
identifiers controlled by the maintainer before distribution.

For the debug APK, use the SDK build-tools `apksigner` to verify its signature
and check that the signer is the expected local debug certificate:

```sh
apksigner verify --verbose --print-certs /tmp/llg-exports/android/llg.apk
adb devices -l
adb install -r /tmp/llg-exports/android/llg.apk
adb shell monkey -p org.example.llg -c android.intent.category.LAUNCHER 1
```

Select one authorized device or emulator if several are connected. Confirm the
launcher icon and the displayed `test message received`, not just a successful
install or HTTP response. Record the device model, Android version, endpoint
setup and observed result in F08. If an installed APK has a different signing
key, Android will reject the update; uninstalling it removes its app data.

The exports above are for testing, not distribution: Windows signing is off,
macOS uses ad-hoc signing, and Android uses a local debug key. Release signing,
Apple notarization, Android release keys and store configuration require
maintainer-owned credentials and platform tooling. Never commit keystores,
passwords, certificates or provisioning profiles; Godot stores secret preset
settings under the ignored `client/.godot/` directory. Other signing settings
and identifiers may be saved in the tracked export preset; use a disposable
project copy for local iOS configuration.

For an Android release, configure a maintainer-controlled package identifier
and release keystore in the Godot Android export settings, export a release
build, and verify its signing certificate with `apksigner` against the intended
release certificate before distribution. Keep the release key protected and
backed up; future updates must use the appropriate signing identity. No release
key or distribution signing is provided by this project.

Start the server as described above, configure the endpoint before exporting,
then launch each exported build on its target. Keep the Linux/Windows executable
and its `.pck` together; unpack the macOS ZIP before launching. Serve the web
directory over HTTP(S), not `file://`, with the correct JavaScript and
`application/wasm` MIME types and route `/message` to the server for the
same-origin default. Use HTTPS and the deployment safeguards above outside
local testing. The web preset does not require cross-origin isolation headers
for threads. Confirm the scene displays `test message received` and record the
OS/browser or device, export and launch results, and any failures in F08.
An HTTP 200 alone or an export alone is not a platform acceptance check.

### iOS project and device check

Use macOS with full Xcode installed, its license accepted and command-line
tools selected (`xcode-select -p` should point to Xcode), Godot 4.4.1 stable,
and matching export templates. Use an iOS device supported by the installed
Xcode and the preset's iOS 14.0 minimum. Device deployment also requires an
Apple development team, a unique bundle identifier controlled by that team,
and a development certificate and provisioning profile for the device. Xcode
can manage signing and provisioning with an appropriately configured account.
Do not commit account details or signing material.

From the repository root, make a disposable copy so the locally configured
team and identifier do not modify the tracked preset:

```sh
WORK="$(mktemp -d /tmp/llg-ios.XXXXXX)"
cp -R client "$WORK/client"
rm -rf "$WORK/client/.godot"
mkdir -p "$WORK/export"
```

In that copy, set `networking/server_url` to the reachable HTTPS `/message`
endpoint, with a certificate trusted by iOS. Do not use the device's localhost
for a server on another host. Apply the deployment safeguards above. Open
`$WORK/client/project.godot` in Godot, and in Project > Export > iOS set
Application > App Store Team ID and replace the placeholder bundle identifier
with the team's identifier. Keep **Export Project Only** enabled. Then export
the Xcode project (substitute the actual Godot executable path if needed):

```sh
godot --headless --path "$WORK/client" --editor --import
godot --headless --path "$WORK/client" --export-debug iOS "$WORK/export/llg.xcodeproj"
open "$WORK/export/llg.xcodeproj"
```

In Xcode, select the app target and the same team under Signing & Capabilities,
enable automatic signing or configure the appropriate development profile,
select the connected device and run the Debug scheme. Trust the developer on
the device and enable Developer Mode if prompted. Confirm the scene displays
`test message received`, not just that the build or HTTP request succeeded.
Record Godot, macOS, Xcode, iOS and device versions, export, launch and
communication results in F08. A simulator can be checked only if the installed
Godot templates and Xcode support that simulator architecture; it does not
replace a provisioned-device check. For a LAN endpoint, iOS local-network
privacy requirements may require an appropriate usage description and user
permission; do not disable transport security to make the check pass.
The placeholder identifier and `client/ios_icon.svg` are not distribution-ready.
Remove the disposable copy and exported project when finished.
