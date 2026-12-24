# HyperLPA relay

Connect HyperLPA phones and trusted browsers across networks. The relay runs in
your Cloudflare account. Devices connect out over
HTTPS and WebSocket, so there is no server to maintain or port to forward.

[![Deploy to Cloudflare](https://deploy.workers.cloudflare.com/button)](https://deploy.workers.cloudflare.com/?url=https://github.com/FreeTeaspoon/HyperLPA/tree/main/relay)

The relay forwards encrypted commands and results. The phone with the eUICC does
the card work, including profile downloads. On the controlling phone, its readers
appear in **Active reader** as `SIM1 on Device name` and `SIM2 on Device name`.

## Before you start

- Install [HyperLPA](https://github.com/FreeTeaspoon/HyperLPA/releases) on both phones. The phone with the eUICC needs a reader that already works locally.
- Have a Cloudflare account that can use Workers and SQLite Durable Objects. Check the [Workers limits](https://developers.cloudflare.com/workers/platform/limits/) and [Durable Objects pricing](https://developers.cloudflare.com/durable-objects/platform/pricing/). The relay uses [WebSocket hibernation](https://developers.cloudflare.com/durable-objects/best-practices/websockets/), but application presence checks still use requests, and rate reservations and operations use storage. Updated clients send presence without storing ciphertext; see [temporary presence delivery](PROTOCOL.md#temporary-presence-delivery).
- Make a unique enrollment key and save it in your password manager. `openssl rand -hex 32` generates one with 32 random bytes. You will enter the same key on both phones.

## Deploy to Cloudflare

1. Select **Deploy to Cloudflare** above and sign in to Cloudflare and GitHub. Cloudflare creates a copy of the `relay` directory in your GitHub account, provisions the Durable Object, and deploys the Worker. Review the Worker name and account before deploying.
2. When asked for `ENROLLMENT_KEY`, enter the key you saved. Cloudflare stores it as a Worker secret. The field must not be left blank.
3. Copy the deployed HTTPS `workers.dev` address. Open `<your address>/health` and check for `{"protocol":1,"groups":1}`.

Use the relay address as an origin such as `https://hyperlpa-relay.example.workers.dev`.
Do not include `/health`, a trailing path, a query, or credentials. A custom Worker
domain works too. Each deployment is one private device group, with room for up to
64 registered devices and 32 pairings per phone.

Cloudflare's deploy flow creates a separate GitHub repository for the relay and
connects it to Workers Builds for future deployments. [Cloudflare explains the
deploy button and its Git integration](https://developers.cloudflare.com/workers/platform/deploy-buttons/).

### Deploy from the command line

Use this route if you want to deploy from your own checkout. It needs Node.js 22
or later. From the HyperLPA repository root:

```sh
cd relay
npm ci
npm run check
npm test
npx wrangler login
npx wrangler deploy
npx wrangler secret put ENROLLMENT_KEY
```

Paste your saved key when Wrangler prompts. Registration remains disabled until
the secret exists. Wrangler prints the Worker address; check its `/health` endpoint
as above. You can also deploy code and the secret together using Wrangler's
[`--secrets-file` option](https://developers.cloudflare.com/workers/configuration/secrets/)
with a protected, untracked file. Never put the enrollment key in `wrangler.jsonc`,
an APK, Git, or public logs.

## Pair your phones

1. Install HyperLPA on each phone. Verify its reader works locally and grant that
   reader's required Android permissions.
2. Open **Settings → Remote devices**, enter the same relay origin and enrollment
   key, and give each phone a distinct name.
3. Enable **Remote access** on each phone. This starts a foreground service.
4. On one phone, choose **Create pairing code**. On the other, choose **Add device**
   and scan the QR code. Alternatively, copy the pairing code, transfer it privately
   and choose **Enter pairing code** to paste it. The first phone can show the same
   code again until it expires after ten minutes or receives a pairing request.
5. Approve the incoming request on the phone that created the code. Approval gives
   both phones control of each other's compatible readers. Pair other devices
   separately; pairing does not transitively authorize an entire group.
6. Return to Profiles and select `SIM1 on Device name` or `SIM2 on Device name` in
   **Active reader**. Use the existing profile and notification screens.

## What you can do

### Web trusted group

The [web dashboard](../web/README.md) runs as a static Vite app on Vercel. Deploy
the updated relay and Android app, then set `WEB_ORIGINS` on the Worker to the exact
frontend origin. Browser HTTP and WebSocket requests from other origins are
rejected. Native Android connections do not send an Origin header.

Create one owner browser using the deployment enrollment key. Pair each phone with
that owner and explicitly approve its owner authority on the phone. Additional
browsers use a one-use ten-minute invitation, receive owner approval once, and get
per-phone profile/notification permissions. They do not need the enrollment key.
The owner provisions distinct phone/browser pair secrets through encrypted
messages and encrypted relay packages. The relay receives no plaintext pair keys.
Ordinary phone pairing below remains separate and does not confer group authority.

Keep an encrypted owner recovery export and its separate recovery key. There is
no password reset or second owner. The owner must be connected to change group
membership; already approved controllers can operate while it is offline. Relay
revocation blocks a member immediately. Offline phones apply key removals when
the owner and phone reconnect. See the web guide for setup, recovery, and limits.

### Native phone workflows

The remote reader supports the same profile workflow as a local reader: refresh,
download with preview and progress, enable or disable, rename, and delete. You can
also manage eUICC names, tags, pinning, reminders, artwork, eUICC notifications,
SM-DP+ settings, SM-DS discovery, and confirmed memory reset. Batch downloads use
the selected remote reader. App settings, backups, and Android permissions stay
on each phone.

On the source phone, open **Settings → Remote devices → Phone notifications**.
Turn on sharing and grant notification access. Select the paired devices under
**Share with** and choose which apps to include under **Apps**.
The source keeps up to 150 entries for seven days
in encrypted local storage. Viewers receive temporary encrypted snapshots and can
ask the source to delete entries. Android may redact sensitive notifications.
There is no cloud archive or offline browser history.

## Keep the connection available

The target must be online and have a usable local reader. This feature does not
give the ordinary APK protected telephony privileges or bypass a card's signing
allowlist. The relay cannot wake a force-stopped phone. On HyperOS, allow background
autostart and unrestricted battery use for unattended access. Reopen the app after
force-stop. A profile switch can interrupt the target's mobile data; Wi-Fi or a
second data SIM helps keep the connection available during that operation.

Remote access is opt-in. Turning it off stops the connection and cancels an
outstanding download preview. A card operation already accepted can finish.
Removing a peer revokes future commands and discards its pairing key. If the
other phone is offline, remove the pairing there too before pairing again.
Resolve outstanding operations before choosing **More options → Remove relay**
in **Remote devices**. This unregisters the phone and removes its local relay
settings and pairings.

## Privacy and operation recovery

- Every pair has a random 256-bit secret transferred in the pairing code. The
  enrollment key only admits phones to the relay; it cannot decrypt profile data.
  Exchange pairing codes through a trusted channel. Device names alone are not
  identity proofs. Anyone holding an unused code can request its pairing.
- HKDF-SHA256 derives separate keys for each direction. AES-256-GCM encrypts and
  authenticates messages, with a random 96-bit nonce and authenticated routing,
  protocol, request ID, and expiration fields. TLS authenticates the relay.
- The relay sees IP addresses, opaque device/pair IDs, timing, and message sizes.
  It stores hashed relay tokens and short-lived ciphertext. It never receives
  pairing secrets, activation codes, profile names, or SIM identifiers in plaintext.
  Observability is disabled in the supplied Worker configuration.
- Android stores pair keys, relay tokens, and the operation journal in an atomic,
  Android Keystore-encrypted file outside backup storage. Uninstalling or clearing
  app data requires registration and pairing again.
- Commands expire after two minutes. A target journals a command before performing
  it, binds it to a reader and EID, serializes hardware access, and retains its
  result for 24 hours. A disconnect causes status queries, never an automatic
  repeat of a mutation. Downloads continue on the target while the controller
  reconnects. An unconfirmed preview times out after two minutes.
- Android process death can occur after a card changes but before its result is
  committed. The UI reports an unverified outcome and requires a refresh before
  another change. This is not an exactly-once guarantee from the eUICC. A saved
  success without a fresh snapshot also requires a refresh.
- Large snapshots are split into independently encrypted parts. Frame, transfer,
  inbox, registration, and request-rate limits bound memory and storage. Custom
  artwork is resized for transfer; full-resolution source files stay on the host.

This version uses pair secrets without forward secrecy. Compromise of a pair key
can expose that pair's previously captured traffic. Removing and re-pairing creates
a new key. It has not undergone an independent security audit.

Rotating `ENROLLMENT_KEY` prevents new registrations with the old enrollment key.
It does not revoke existing relay tokens or device pairings. To retire a phone,
remove its pairings on its peers and unregister it when possible. The trusted
group owner can also revoke enrolled members through the web dashboard. There is
no multi-user account system in this build.

## For developers

[PROTOCOL.md](PROTOCOL.md) describes the HTTPS/WebSocket contract. Android has no
Cloudflare SDK or account identifier. Another backend can implement the contract;
this repository ships the Cloudflare backend and the [browser controller](../web/README.md).

For local relay development, copy `.dev.vars.example` to the ignored `.dev.vars`,
replace the empty `ENROLLMENT_KEY` with a disposable key, and run `npm run dev`.
The Android client requires HTTPS with a trusted certificate, including in
development.

### Tests

`npm test` runs the relay in Cloudflare's local Durable Object runtime, including
authentication, single-use ticket races, spoofing, replay/acknowledgement, inbox
bounds, expiry, and revocation. Android JVM tests cover cryptography, tampering,
serialization, and multipart transfer.

`RemoteDevicesIntegrationTest` also has an opt-in live relay test. Put an untracked
`remote-test-config.json` in the debug APK's private `files` directory with
`relay` and `enrollment` fields, then run that instrumentation class. It creates
temporary paired clients, tests the real encrypted network transport, and uses a
simulated card engine for mutations. It unregisters those temporary clients at
the end. Without that file the live test is skipped; the encrypted journal test
still runs. Never use a real carrier activation code in this test.
