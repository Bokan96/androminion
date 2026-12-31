/**
 * The relay for Cherry Realms' network games over the internet.
 *
 * The engine runs on the host's phone. The host makes a room (POST /rooms) and gets a code, a short English word such
 * as SUN, and a secret token, then keeps a WebSocket to /rooms/<code>/host?token=<token>. Guests type the code and
 * connect to /rooms/<code>/join. The relay only passes the frames on, without reading them:
 *
 * - from a guest to the host: the guest's number (4 bytes) and the frame;
 * - from the host to a guest: the guest's number and the frame, which the guest gets without the number;
 * - to the host as text: {"t":"join","id":n} and {"t":"leave","id":n} when a guest connects or goes.
 *
 * One Durable Object per room. It uses the WebSocket hibernation API, so a room that waits costs nothing. A room ends
 * 10 minutes after its host has gone, and in any case after 12 hours.
 *
 * The app's updates: GET /app/latest says which version is the newest, GET /app/apk/<versionCode> sends its APK.
 * Both only for the app, which sends the key UPDATE_KEY (a secret of this Worker) in X-App-Key. The APKs are in KV,
 * in parts of at most 20 MiB because a value can't be larger than 25 MiB; tools/upload_release.py puts them there.
 *
 * The first download, for people without the app: GET /get/<DOWNLOAD_KEY> sends the newest APK. The key is another
 * secret of this Worker, and the link is only for those who are given it: with any other key, the answer is the same
 * as for an address that doesn't exist, and search engines are told not to list it.
 *
 * Invitations: GET /join/<code> opens the app, or shows a page with the code, see invite.ts.
 */

import { assetLinks, invitePage } from "./invite";

export interface Env {
  ROOMS: DurableObjectNamespace;
  UPDATES: KVNamespace;
  UPDATE_KEY: string;
  DOWNLOAD_KEY?: string;
}

/** A release in KV: "release:<versionCode>", and the newest one also as "latest" */
interface Release {
  versionName: string;
  versionCode: number;
  size: number;
  sha256: string;
  parts: number;
}

// The room codes: 88 common English words that are easy to say and type, many of them from the game's world. A room
// keeps its word while it lasts, see alarm(), so a new room takes a word that no other room has.
const WORDS = [
  // animals
  "ANT", "APE", "BAT", "BEE", "CAT", "COW", "CUB", "DOG", "ELK", "EMU", "FOX", "HEN", "PIG", "RAM",
  // nature
  "ASH", "BAY", "ELM", "FOG", "ICE", "IVY", "MUD", "OAK", "SEA", "SKY", "SUN",
  // the kingdom and its cards
  "ACE", "ARK", "ARM", "AXE", "BOW", "BOX", "CUP", "DEN", "ELF", "GEM", "HAT", "HUT", "INK", "JAR", "JUG", "KEY",
  "LOG", "MAP", "MUG", "PEN", "POT", "ROD", "SAW", "SPY", "TIN", "TOY", "VAT", "WAX",
  // food
  "BUN", "EGG", "HAM", "JAM", "NUT", "OAT", "PIE", "TEA",
  // things at home
  "BAG", "BED", "BUS", "CAP", "CAR", "FAN", "LID", "NET", "PAN", "PIN", "RUG", "TOP", "VAN", "WEB",
  // numbers and other common words
  "ART", "DAY", "EYE", "FUN", "JOY", "ONE", "RED", "SIX", "SKI", "TEN", "TWO", "WIN", "ZOO",
];
const MAX_GUESTS = 8; // the host refuses those it has no seat for
const ROOM_HOURS = 12;
const HOST_AWAY_MINUTES = 10;

/** The app's update check and download, see the comment at the top */
async function updates(request: Request, env: Env, ctx: ExecutionContext, parts: string[]): Promise<Response> {
  if (!env.UPDATE_KEY || request.headers.get("X-App-Key") !== env.UPDATE_KEY)
    return new Response("Not allowed", { status: 403 });
  if (request.method !== "GET")
    return new Response("Not allowed", { status: 405 });

  if (parts.length === 2 && parts[1] === "latest") {
    const latest = await env.UPDATES.get("latest");
    if (!latest)
      return new Response("No release", { status: 404 });
    return new Response(latest, { headers: { "Content-Type": "application/json", "Cache-Control": "no-store" } });
  }

  if (parts.length === 3 && parts[1] === "apk" && /^[0-9]+$/.test(parts[2])) {
    const release = await env.UPDATES.get<Release>("release:" + parts[2], "json");
    if (!release)
      return new Response("No such version", { status: 404 });
    return sendApk(release, env, ctx);
  }
  return new Response("Not found", { status: 404 });
}

/** The parts of the APK one after the other, with the whole length, so that the app can show how far the download is */
function sendApk(release: Release, env: Env, ctx: ExecutionContext): Response {
  const { readable, writable } = new FixedLengthStream(release.size);
  ctx.waitUntil((async () => {
    for (let i = 0; i < release.parts; i++) {
      const part = await env.UPDATES.get("apk:" + release.versionCode + ":" + i, "stream");
      if (!part) {
        await writable.abort("A part of the APK is missing");
        return;
      }
      await part.pipeTo(writable, { preventClose: true });
    }
    await writable.close();
  })());
  return new Response(readable, { headers: apkHeaders(release) });
}

function apkHeaders(release: Release): Record<string, string> {
  return {
    "Content-Type": "application/vnd.android.package-archive",
    "Content-Disposition": `attachment; filename="CherryRealms_${release.versionName}.apk"`,
    "Cache-Control": "no-store",
    "X-Robots-Tag": "noindex, nofollow",
  };
}

/** The private download link, see the comment at the top; null for a wrong key, as for any unknown address */
async function download(request: Request, env: Env, ctx: ExecutionContext, key: string): Promise<Response | null> {
  if (!env.DOWNLOAD_KEY || key !== env.DOWNLOAD_KEY)
    return null;
  if (request.method !== "GET" && request.method !== "HEAD")
    return new Response("Not allowed", { status: 405 });
  const release = await env.UPDATES.get<Release>("latest", "json");
  if (!release)
    return new Response("There is no version to download yet", { status: 404 });
  if (request.method === "HEAD") // a browser or a chat app that only asks what is behind the link
    return new Response(null, { headers: { ...apkHeaders(release), "Content-Length": String(release.size) } });
  return sendApk(release, env, ctx);
}

function randomIndex(count: number): number {
  const value = new Uint32Array(1);
  crypto.getRandomValues(value);
  return value[0] % count;
}

function randomString(length: number, alphabet: string): string {
  const bytes = new Uint8Array(length);
  crypto.getRandomValues(bytes);
  return Array.from(bytes, (b) => alphabet[b % alphabet.length]).join("");
}

export default {
  async fetch(request: Request, env: Env, ctx: ExecutionContext): Promise<Response> {
    const url = new URL(request.url);
    const parts = url.pathname.split("/").filter((p) => p.length > 0);

    if (parts[0] === "app")
      return updates(request, env, ctx, parts);

    if (parts.length === 2 && parts[0] === "get") {
      const apk = await download(request, env, ctx, parts[1]);
      if (apk)
        return apk;
    }

    if (parts.length === 2 && parts[0] === "join") {
      const page = invitePage(request, parts[1]);
      if (page)
        return page;
    }

    if (url.pathname === "/.well-known/assetlinks.json")
      return assetLinks();

    if (request.method === "POST" && parts.length === 1 && parts[0] === "rooms") {
      // A new room, under a word that no other room has now
      for (let attempt = 0; attempt < 30; attempt++) {
        const code = WORDS[randomIndex(WORDS.length)];
        const token = randomString(32, "0123456789abcdef");
        const room = env.ROOMS.get(env.ROOMS.idFromName(code));
        const made = await room.fetch("https://room/create", { method: "POST", body: token });
        if (made.ok)
          return Response.json({ code, token });
      }
      return new Response("No free room", { status: 503 });
    }

    if (parts.length === 3 && parts[0] === "rooms" && (parts[2] === "host" || parts[2] === "join")) {
      const code = parts[1].toUpperCase();
      if (!/^[A-Z]{3}$/.test(code))
        return new Response("No such room", { status: 404 });
      if (request.headers.get("Upgrade") !== "websocket")
        return new Response("A WebSocket is expected", { status: 426 });
      return env.ROOMS.get(env.ROOMS.idFromName(code)).fetch(request);
    }

    return new Response("Cherry Realms relay", { status: 404 });
  },
};

export class Room {
  constructor(private state: DurableObjectState, private env: Env) {}

  async fetch(request: Request): Promise<Response> {
    const url = new URL(request.url);
    const storage = this.state.storage;

    if (url.pathname === "/create") {
      if (await storage.get("token"))
        return new Response("Taken", { status: 409 });
      await storage.put("token", await request.text());
      await storage.put("next", 1);
      await storage.put("expires", Date.now() + ROOM_HOURS * 3600 * 1000);
      // Until the host connects, as if it had gone: a room nobody uses gives its word back after 10 minutes
      await storage.put("hostGone", Date.now());
      await this.armAlarm();
      return new Response("ok");
    }

    const token = await storage.get<string>("token");
    if (!token)
      return new Response("No such room", { status: 404 });

    const pair = new WebSocketPair();
    const [client, server] = Object.values(pair);
    if (url.pathname.endsWith("/host")) {
      if (url.searchParams.get("token") !== token)
        return new Response("Not the host", { status: 403 });
      for (const old of this.state.getWebSockets("host"))
        old.close(4002, "Another connection of the host");
      this.state.acceptWebSocket(server, ["host"]);
      await storage.delete("hostGone");
      await this.armAlarm();
    } else {
      if (this.state.getWebSockets("guest").length >= MAX_GUESTS)
        return new Response("Full", { status: 409 });
      const id = (await storage.get<number>("next")) ?? 1;
      await storage.put("next", id + 1);
      this.state.acceptWebSocket(server, ["guest", "g" + id]);
      server.serializeAttachment({ id });
      this.toHost(JSON.stringify({ t: "join", id }));
    }
    return new Response(null, { status: 101, webSocket: client });
  }

  private toHost(message: string | ArrayBuffer) {
    for (const host of this.state.getWebSockets("host")) {
      try {
        host.send(message);
      } catch {
        // gone in the meantime
      }
    }
  }

  async webSocketMessage(ws: WebSocket, message: string | ArrayBuffer) {
    if (typeof message === "string")
      return; // frames are binary
    if (this.state.getTags(ws).includes("host")) {
      if (message.byteLength < 4)
        return;
      const id = new DataView(message).getInt32(0);
      for (const guest of this.state.getWebSockets("g" + id)) {
        try {
          guest.send(message.slice(4));
        } catch {
          // gone in the meantime
        }
      }
    } else {
      const { id } = ws.deserializeAttachment() as { id: number };
      const out = new Uint8Array(4 + message.byteLength);
      new DataView(out.buffer).setInt32(0, id);
      out.set(new Uint8Array(message), 4);
      this.toHost(out.buffer);
    }
  }

  async webSocketClose(ws: WebSocket, code: number, reason: string) {
    await this.left(ws);
  }

  async webSocketError(ws: WebSocket) {
    await this.left(ws);
  }

  private async left(ws: WebSocket) {
    if (this.state.getTags(ws).includes("host")) {
      if (this.state.getWebSockets("host").some((h) => h !== ws))
        return; // replaced by a new connection of the host
      // The guests connect again and wait for the host to come back
      for (const guest of this.state.getWebSockets("guest"))
        guest.close(4001, "The host has gone");
      await this.state.storage.put("hostGone", Date.now());
      await this.armAlarm();
    } else {
      const { id } = ws.deserializeAttachment() as { id: number };
      this.toHost(JSON.stringify({ t: "leave", id }));
    }
  }

  /** The next time the room is checked: when the host has been away too long, or when it expires */
  private async armAlarm() {
    const expires = (await this.state.storage.get<number>("expires")) ?? Date.now();
    const hostGone = await this.state.storage.get<number>("hostGone");
    const when = hostGone ? Math.min(expires, hostGone + HOST_AWAY_MINUTES * 60 * 1000) : expires;
    await this.state.storage.setAlarm(when);
  }

  async alarm() {
    const expires = (await this.state.storage.get<number>("expires")) ?? 0;
    const hostGone = await this.state.storage.get<number>("hostGone");
    const now = Date.now();
    if (now >= expires || (hostGone && now >= hostGone + HOST_AWAY_MINUTES * 60 * 1000)) {
      for (const ws of this.state.getWebSockets())
        ws.close(4003, "The room has ended");
      await this.state.storage.deleteAll();
    } else {
      await this.armAlarm();
    }
  }
}
