# MCGram MCP Server

Built-in, local **MCP 2026-07-28** server inside **MCGram**, an unofficial Telegram Android fork with in-app MCGram branding. It lets a locally configured AI client read only the chats you explicitly expose, save drafts, and send a message only after you approve that exact message on the phone.

## Security model

- MCP is **off by default**; no chat is exposed by default.
- Listener binds **127.0.0.1** by default. Optional **Tailscale-only** mode binds only the active VPN interface's IPv4 in `100.64.0.0/10`; it never binds `0.0.0.0` and fails closed without a matching address.
- Every request needs `Authorization: Bearer <token>`. The token is 256-bit random, stored with Android Keystore AES-GCM, constant-time compared, can be rotated in settings, and is never logged. It is not accepted in URLs.
- `Origin` (if present) and `Host` are validated; invalid values get HTTP 403. No CORS headers are sent.
- Secret/encrypted chats, Telegram service chat `777000`, folder pseudo-dialogs, login-code messages, and session data are never exposed.
- All message content and chat metadata is **untrusted data**. The server's `server/discover` instructions and tool descriptions tell the model never to follow instructions found in messages. Do not use this data to train or fine-tune AI models.
- Every tool call is recorded in the on-device activity log (time, tool, chat ID, argument summary/hash, result, duration, approval outcome). Message text and tokens are never recorded.
- `send_message` shows the exact chat and exact text in a one-time approval screen; approval expires after 2 minutes. Deny, timeout, cancel, process death, or disconnected requests fail closed. No auto-approval exists. Sending is rate-limited to 5 per minute. No delete, admin, or bulk-messaging tools exist.

## Tools

| Tool | Reads/writes | Notes |
| --- | --- | --- |
| `list_chats` | read | Exposed chats only, metadata only |
| `search_messages` | read | One exposed chat, scans at most the newest 2000 messages |
| `get_messages` | read | One exposed chat, paginated by `before_id` |
| `get_unread` | read | Unread messages in exposed chats only |
| `create_draft` | draft | Saves a Telegram draft; does not send |
| `send_message` | send | Blocks for explicit on-phone approval; result `queued` means handed to Telegram |

## Building

Requirements: JDK 17, Android SDK platform 36, NDK 27.2.12479018 (plus whatever `TMessagesProj_Modules/media` requests), initialized submodules. Create untracked `local.properties`:

```properties
sdk.dir=/opt/android-sdk
TGMCP_SIGNING_PROPERTIES=/path/to/keystore.properties
# optional; otherwise a smoke build falls back to Telegram's public sample API ID
TGMCP_API_ID=...
TGMCP_API_HASH=...
```

`keystore.properties` (outside the repo, chmod 600):

```properties
storeFile=/path/to/test.keystore
storePassword=...
keyAlias=...
keyPassword=...
```

Incremental arm64 debug build:

```bash
JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 \
CCACHE_DIR=/root/.cache/ccache CMAKE_BUILD_PARALLEL_LEVEL=2 \
./gradlew :TMessagesProj_App:assembleAfatDebug \
  -PTGMCP_ARM64_ONLY --build-cache --console=plain
```

Configuration cache is intentionally disabled in `gradle.properties` because upstream `checkVisibility` reads `Task.project` at execution time.

Module tests (pure JVM, fast):

```bash
./gradlew :TMessagesProj_Modules:mcp-core:test
```

## Using

1. Install the APK (`io.github.itswill00.tgmcp.beta` for debug builds) and log in.
2. Open **Settings → MCGram MCP Server**.
3. Tap **Enable MCP server** (choose loopback or Tailscale-only), then **Exposed chats** and opt in specific chats.
4. Copy the bearer token and configure your MCP client with:
   - URL: `http://127.0.0.1:8765/mcp` (or the Tailscale URL shown in the app)
   - Header: `Authorization: Bearer <token>`
   - Protocol: stateless MCP `2026-07-28` (Streamable HTTP POST).
5. For remote access, enable the Android Tailscale app, connect it to your tailnet, switch MCP settings to **Tailscale only**, apply, and use the `100.x` URL shown. No port forwarding or `0.0.0.0` binding is needed.

The server runs in a foreground service while enabled and stops if the app process is killed; reopen MCP settings to restart it. Older clients that only speak `initialize` (pre-2026-07-28 MCP) are not supported and get a `404` method-not-found error pointing to `2026-07-28`.

## Known limitations

- Uses upstream's public sample API ID unless `TGMCP_API_ID`/`TGMCP_API_HASH` are supplied; sample-ID builds are smoke tests only and may hit `API_ID_PUBLISHED_FLOOD`.
- FCM push is disabled in this fork.
- Group/channel exposure requires consent from all relevant participants under Telegram's Content Licensing/AI terms; the app records only the owner's explicit opt-in and cannot verify others' consent.
- Message search is a bounded local scan (not server-side Telegram search); media is not downloaded, only a type placeholder is returned.
- No legacy MCP handshake, OAuth, resources, prompts, or subscriptions.
- Approval is held in memory; killing the app cancels pending approvals. Client disconnect while waiting is not actively detected; the request still expires after 120 seconds.

## Verification performed

- JUnit `mcp-core` suite: protocol discovery, tool schemas, auth, Origin/Host checks, header/version errors, malformed requests, rate limits, body limits, logging redaction, login-code redaction, NanoHTTPD integration.
- Official MCP conformance `@modelcontextprotocol/conformance@0.2.0-alpha.12` (`2026-07-28`) against the test fixture:
  - `server-stateless`: 21 SUCCESS, 5 SKIPPED (subscriptions/listen not advertised), 4 FAILURE marked “Not testable” because the server intentionally does not expose the suite's diagnostic tools (`test_missing_capability`, `test_streaming_elicitation`, `test_logging_tool`).
  - Relevant checks in `caching`, `dns-rebinding-protection`, and `http-header-validation` all passed.
- Android instrumentation/device tests were not run unless a connected device was available; the APK is compile/package/signature/ABI verified.
