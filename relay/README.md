# Cherry Realms relay

Network games between phones on different networks go through this relay. The game runs on the host's phone; the relay only passes each game's frames on between the host and its guests, without reading them. On the same Wi-Fi, phones connect directly and don't use the relay.

It is a Cloudflare Worker with one Durable Object per room, on Cloudflare's free plan.

## How it works

- `POST /rooms` makes a room and returns `{ code, token }`: the code is a short English word of 3 letters, such as `SUN`, from the list in `src/index.ts` (88 common words, many from the game's world), and the token is the host's secret. A new room only gets a word that no other room has at the moment, since a room keeps its word while it lasts.
- The host connects with a WebSocket to `/rooms/<code>/host?token=<token>`, each guest to `/rooms/<code>/join` (at most 8 guests).
- Host to guest: `[int32 guest id][frame]`. Guest to host: the relay puts the guest's id in front. Guests joining and leaving are text messages to the host.
- The Durable Object uses the WebSocket hibernation API, so a waiting room costs nothing.
- When the host leaves, its guests are closed with code 4001. A room ends 10 minutes after its host has left (or, if the host never connects, 10 minutes after it was made), or 12 hours after it was made.

## Invitations

The lobby shares a link with the code in it, `https://androminion-relay.<your subdomain>.workers.dev/join/SUN` (`src/invite.ts`):

- On a phone with the app, the link opens the app, which joins the game by itself if the person has given their name before.
- Android only lets the app open the links because the relay confirms it: `GET /.well-known/assetlinks.json` names the app's package and the SHA-256 fingerprint of its signing certificate. If you sign the app with your own key, put your fingerprint into `src/invite.ts`; `apksigner verify --print-certs` shows it.
- Without the app, or in a browser inside another app, the link shows a small page with the code and a button that opens the app (`androminion://join/SUN`). The page doesn't say whether the room exists, and it doesn't lead to the download below.

## Updates

The relay also keeps the app's releases, privately, so that the app can update itself (`app/.../util/Updates.java`):

- `GET /app/latest` returns the newest release: `{ versionName, versionCode, size, sha256, parts }`.
- `GET /app/apk/<versionCode>` sends its APK.
- Both answer only with the header `X-App-Key`, which must be the Worker's secret `UPDATE_KEY`. The app gets the same key from `update.key` in `local.properties` when it is built; neither is in the repository. A new key: put it in `local.properties` and run `npx wrangler secret put UPDATE_KEY` here.
- The APKs are in the KV namespace `UPDATES`, in parts of 20 MiB, because a value can't be larger than 25 MiB.

A new release: build it with `.\dev.ps1 release <version>`, then run `python tools/upload_release.py` at the top of the repository. It uploads the APK, makes it the newest, and deletes all but the last 3 releases. The version code is the build's date and hour (`yyMMddHH`); to release again within the same hour, set `VERSION_CODE` to a higher number before building. The app looks once a day, and on the About page when asked; a newer version code is an update.

### The first download

The app updates itself, but someone without it needs the APK once. `GET /get/<key>` sends the newest one, without the header, so it works as a plain link in any browser:

```
https://androminion-relay.<your subdomain>.workers.dev/get/<key>
```

- The key is the Worker's secret `DOWNLOAD_KEY`, not the app's `UPDATE_KEY`. `download.key` in `local.properties` keeps it for you; the app doesn't contain it, and it isn't in the repository.
- Give the link only to the people who may have the app. Everyone who has it can download, and can pass it on.
- With any other key the answer is the same as for an address that doesn't exist. Search engines are told not to list the link.
- To end a link, choose a new key: put it in `local.properties` and run `npx wrangler secret put DOWNLOAD_KEY` here. The old link stops working at once; the app's own updates go on.

KV's free plan: 1 GB, 100,000 reads and 1,000 writes a day. An update check is 1 read, a download 3, an upload about 4 writes.

## Free plan

The Workers Free plan includes SQLite-backed Durable Objects: 100,000 requests a day. Incoming WebSocket messages count as one request per 20 messages.

Measured: one game of three people on three phones and one computer player, with random choices, sent at most about 10,600 messages into the relay. That is roughly 550 requests, so about 180 such games a day fit into the free plan. Connections and new rooms add a few requests per game. When the limit is reached, new rooms fail until the next day; games on the same Wi-Fi don't need the relay.

## Deploy

In this folder, once:

```
npm install
npx wrangler login     # opens the browser: allow Wrangler to use your Cloudflare account
npx wrangler deploy    # prints https://androminion-relay.<your subdomain>.workers.dev
```

Then put that address into `local.properties` at the top of the repository, and build the app again:

```
relay.url=https://androminion-relay.<your subdomain>.workers.dev
```

Without `relay.url` the app has no internet option, only games on the same network.

### A second address

`cherry-realms.toml` is a second Worker with the same code under another name. It has no rooms of its own: it uses those of the relay above, and the same releases. That way, the address in new versions of the app can change while older versions go on with the old one, get their updates there and still meet the new ones in a room. After the relay itself:

```
npx wrangler deploy --config cherry-realms.toml
npx wrangler secret put UPDATE_KEY --config cherry-realms.toml
npx wrangler secret put DOWNLOAD_KEY --config cherry-realms.toml
```

Then its address goes into `relay.url`. Changes to `src/` have to be deployed to both.

## Testing on this PC

```
npx wrangler dev --port 8787 --ip 127.0.0.1
```

The emulator reaches it at `http://10.0.2.2:8787`: set `relay.debug.url=http://10.0.2.2:8787` in `local.properties`. Only debug builds may use plain HTTP to that address, see `app/src/debug`.
