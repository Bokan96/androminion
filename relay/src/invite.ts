/**
 * The invitation to a network game: https://<relay>/join/SUN. On a phone with Cherry Realms, the link opens the app, which
 * joins the game with the code (InviteActivity). For that, Android asks for /.well-known/assetlinks.json, which says that
 * the app may open this address's links. Everywhere else, and in browsers inside other apps, the link shows this page.
 *
 * The page doesn't say whether the room exists, and it doesn't lead to the download: the person who has invited can do that.
 */

/** The app that may open the links: its package and the SHA-256 fingerprint of the certificate it is signed with */
const APP_PACKAGE = "com.mehtank.androminion";
const APP_CERTIFICATE = "6EB0D652BD60B7C91E22113DA04C1A66228C9E7E00E4300B25AAFEA001BCB717";

interface Texts {
  title: string;
  code: string;
  open: string;
  without: string;
}

const TEXTS: Record<string, Texts> = {
  en: {
    title: "You're invited to a game of Cherry Realms",
    code: "The code of the game",
    open: "Open Cherry Realms",
    without: "Nothing happens? Then the app isn't on this phone. It is for Android; ask the person who has invited you for it. In the app, you can also type the code under Join a game.",
  },
  sr: {
    title: "Pozvani ste na partiju igre Cherry Realms",
    code: "Kod igre",
    open: "Otvori Cherry Realms",
    without: "Ništa se ne dešava? Onda aplikacija nije na ovom telefonu. Radi na Androidu; zatražite je od osobe koja vas je pozvala. U aplikaciji možete i da ukucate kod pod Pridruži se igri.",
  },
  de: {
    title: "Du bist zu einem Spiel Cherry Realms eingeladen",
    code: "Der Code des Spiels",
    open: "Cherry Realms öffnen",
    without: "Nichts passiert? Dann ist die App nicht auf diesem Telefon. Sie läuft auf Android; frag die Person danach, die dich eingeladen hat. In der App kannst du den Code auch unter Spiel beitreten eingeben.",
  },
  es: {
    title: "Te han invitado a una partida de Cherry Realms",
    code: "El código de la partida",
    open: "Abrir Cherry Realms",
    without: "¿No pasa nada? Entonces la aplicación no está en este teléfono. Es para Android; pídesela a quien te ha invitado. En la aplicación también puedes escribir el código en Unirse a una partida.",
  },
  fr: {
    title: "Vous êtes invité à une partie de Cherry Realms",
    code: "Le code de la partie",
    open: "Ouvrir Cherry Realms",
    without: "Rien ne se passe ? Alors l'application n'est pas sur ce téléphone. Elle est faite pour Android ; demandez-la à la personne qui vous a invité. Dans l'application, vous pouvez aussi saisir le code sous Rejoindre une partie.",
  },
  ja: {
    title: "Cherry Realms のゲームに招待されました",
    code: "ゲームのコード",
    open: "Cherry Realms を開く",
    without: "何も起こらない場合、この端末にはアプリがありません。Android 用のアプリなので、招待した人に頼んでください。アプリの「ゲームに参加」でコードを入力することもできます。",
  },
  nl: {
    title: "Je bent uitgenodigd voor een spel Cherry Realms",
    code: "De code van het spel",
    open: "Cherry Realms openen",
    without: "Gebeurt er niets? Dan staat de app niet op deze telefoon. Hij is voor Android; vraag erom bij degene die je heeft uitgenodigd. In de app kun je de code ook intypen onder Meedoen met een spel.",
  },
  ru: {
    title: "Вас приглашают в игру Cherry Realms",
    code: "Код игры",
    open: "Открыть Cherry Realms",
    without: "Ничего не происходит? Значит, приложения нет на этом телефоне. Оно для Android; попросите его у того, кто вас пригласил. В приложении можно также ввести код в разделе «Присоединиться к игре».",
  },
  zh: {
    title: "你被邀请参加 Cherry Realms 游戏",
    code: "游戏代码",
    open: "打开 Cherry Realms",
    without: "没有反应？说明这部手机上没有该应用。它适用于 Android，请向邀请你的人索取。你也可以在应用的“加入游戏”中输入代码。",
  },
};

/** The first language of the browser that the app has too, or else English */
function language(request: Request): string {
  for (const part of (request.headers.get("Accept-Language") ?? "").split(",")) {
    const name = part.split(";")[0].trim().slice(0, 2).toLowerCase();
    const known = ["bs", "hr"].includes(name) ? "sr" : name;
    if (known in TEXTS)
      return known;
  }
  return "en";
}

/** @returns the page, or null if this can't be the code of a room */
export function invitePage(request: Request, typed: string): Response | null {
  const code = typed.toUpperCase();
  if (!/^[A-Z]{3}$/.test(code)) // nothing else gets into the page
    return null;
  if (request.method !== "GET" && request.method !== "HEAD")
    return new Response("Not allowed", { status: 405 });
  const lang = language(request);
  const t = TEXTS[lang];
  const page = `<!DOCTYPE html>
<html lang="${lang}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="robots" content="noindex, nofollow">
<meta name="theme-color" content="#1d222b">
<meta property="og:title" content="${t.title}">
<meta property="og:description" content="${t.code}: ${code}">
<title>Cherry Realms: ${code}</title>
<style>
  body { margin: 0; min-height: 100vh; display: flex; align-items: center; justify-content: center; background: #1d222b; color: #ece6d8; font: 17px/1.5 system-ui, sans-serif; }
  main { box-sizing: border-box; width: 100%; max-width: 26rem; padding: 24px; text-align: center; }
  h1 { font-size: 1.4rem; line-height: 1.3; margin: 0 0 28px; }
  p { margin: 0; color: #b9b4a8; }
  .code { margin: 4px 0 28px; font-size: 3.4rem; font-weight: 700; line-height: 1.1; letter-spacing: .12em; text-indent: .12em; color: #e6c06a; }
  a { display: block; padding: 14px; border-radius: 10px; background: #e6c06a; color: #1d222b; font-weight: 700; text-decoration: none; }
  a:focus-visible { outline: 3px solid #ece6d8; outline-offset: 3px; }
  .without { margin-top: 24px; font-size: .92rem; }
</style>
</head>
<body>
<main>
<h1>${t.title}</h1>
<p>${t.code}</p>
<p class="code">${code}</p>
<a href="androminion://join/${code}">${t.open}</a>
<p class="without">${t.without}</p>
</main>
</body>
</html>
`;
  return new Response(request.method === "HEAD" ? null : page, {
    headers: {
      "Content-Type": "text/html; charset=utf-8",
      "Cache-Control": "no-store",
      "Vary": "Accept-Language",
      "X-Robots-Tag": "noindex, nofollow",
      "Referrer-Policy": "no-referrer",
      "Content-Security-Policy": "default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'",
    },
  });
}

/** Android asks for it when it installs the app, and then opens the links without a question */
export function assetLinks(): Response {
  return Response.json([{
    relation: ["delegate_permission/common.handle_all_urls"],
    target: {
      namespace: "android_app",
      package_name: APP_PACKAGE,
      sha256_cert_fingerprints: [APP_CERTIFICATE.match(/../g)!.join(":")],
    },
  }], { headers: { "Cache-Control": "public, max-age=3600" } });
}
