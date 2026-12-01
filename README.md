# MigBattle — Android multi-account moderation companion

MigBattle is an Android Studio source project for a MigReborn Developer WebSocket client.

## Current features
- Manage up to 10 separate account sessions.
- Connect to the documented WebSocket endpoint: `wss://developer.mig33.id/developer/ws`.
- Respond to `auth.required` with `developer.login` and read `session.ready`.
- Keep-alive ping and bounded reconnect attempts.
- Room join and participant query controls, gated by `rooms.join` and `rooms.read`.
- Displays participant-result payloads in the activity log because the response schema needs confirmation against the live service.
- Vote-kick is manually confirmed and sent through one selected account with `rooms.kick` permission (not broadcast across all accounts).
- Add and remove account cards.
- Dark blue dashboard with account totals, online count, room controls, and activity log.

## Important limitations
- This is source code, not a compiled APK. A local Android build environment is required to produce an installable APK.
- Live server compatibility has not been tested in this environment.
- Room discovery/listing is not implemented; enter a room name manually.
- Participant response is logged as JSON until the exact live response schema is confirmed.
- The API action is a vote-kick request, not a guaranteed direct kick.
- Account passwords are held in memory for the current app process only; they are not written to disk. Do not share passwords or screenshots containing credentials.
- Use only accounts you own or are authorized to operate and follow room rules.

## Build
1. Open the `MigBattle` folder in Android Studio (Giraffe or newer).
2. Allow Gradle sync to complete.
3. Choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
4. Install the generated debug APK on your Android device.

## API
WebSocket endpoint: `wss://developer.mig33.id/developer/ws`
Public API reference: `https://mig33.id/api.html`
