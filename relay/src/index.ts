/**
 * The relay for Androminion's network games over the internet.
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
 */

export interface Env {
  ROOMS: DurableObjectNamespace;
}

// The room codes: short English words that are easy to say and type. A room keeps its word while it lasts, see
// alarm(), so a new room takes a word that no other room has.
const WORDS = [
  "ACE", "AIR", "ALE", "ANT", "APE", "ARC", "ARK", "ARM", "ART", "ASH", "AXE", "BAG", "BAT", "BAY", "BED", "BEE",
  "BIB", "BOA", "BOW", "BOX", "BUD", "BUG", "BUN", "BUS", "CAB", "CAN", "CAP", "CAR", "CAT", "COB", "COD", "COG",
  "COT", "COW", "CUB", "CUP", "DAM", "DAY", "DEN", "DEW", "DIG", "DOG", "DOT", "DUO", "EAR", "EEL", "EGG", "ELF",
  "ELK", "ELM", "EMU", "END", "EYE", "FAN", "FAX", "FEZ", "FIG", "FIN", "FIR", "FLY", "FOG", "FOX", "FRY", "FUN",
  "GAP", "GEM", "GIG", "GNU", "GUM", "HAM", "HAT", "HAY", "HEM", "HEN", "HOP", "HUB", "HUG", "HUT", "ICE", "INK",
  "IVY", "JAM", "JAR", "JAY", "JET", "JIG", "JOG", "JOY", "JUG", "KEG", "KEY", "KID", "KIN", "KIT", "LAB", "LAP",
  "LAW", "LEG", "LID", "LIP", "LOG", "LOT", "MAP", "MAT", "MIX", "MOP", "MUD", "MUG", "NAP", "NET", "NIB", "NOD",
  "NUT", "OAK", "OAR", "OAT", "OIL", "ONE", "OWL", "PAD", "PAN", "PAW", "PEA", "PEG", "PEN", "PET", "PIE", "PIG",
  "PIN", "PIT", "POD", "POP", "POT", "PRO", "PUN", "PUP", "RAM", "RAY", "RED", "RIB", "RIM", "ROD", "ROW", "RUG",
  "RYE", "SAP", "SAW", "SEA", "SET", "SIX", "SKI", "SKY", "SOY", "SPA", "SPY", "SUN", "TAB", "TAG", "TAN", "TAP",
  "TAR", "TEA", "TEN", "TIE", "TIN", "TIP", "TOE", "TON", "TOP", "TOY", "TUB", "TUG", "TWO", "URN", "VAN", "VAT",
  "VET", "WAX", "WEB", "WIG", "WIN", "WOK", "YAK", "YAM", "YEW", "ZIP", "ZOO",
];
const MAX_GUESTS = 8; // the host refuses those it has no seat for
const ROOM_HOURS = 12;
const HOST_AWAY_MINUTES = 10;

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
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    const parts = url.pathname.split("/").filter((p) => p.length > 0);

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

    return new Response("Androminion relay", { status: 404 });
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
