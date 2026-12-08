import { createHash, randomBytes } from "node:crypto";
import { createServer } from "node:http";
import type { AuthErrorCode, MicrosoftAccount } from "./types.js";

/**
 * Login Microsoft → Xbox Live → XSTS → Minecraft Services, pela página de login (com PKCE)
 * ou por Device Code.
 * client_id do app "Yin Client" registrado no Azure (contas Microsoft pessoais).
 * No Azure, o app precisa ter "Permitir fluxos de cliente público" ativado e a URI de
 * redirecionamento http://localhost na plataforma "Aplicativos móveis e de desktop".
 */
export const DEFAULT_CLIENT_ID = "eeb3097a-6c5e-4437-9e3f-bb8499c51ac8";
const LOGIN = "https://login.microsoftonline.com/consumers/oauth2/v2.0";
const SCOPE = "XboxLive.signin offline_access";
const XBL_AUTH = "https://user.auth.xboxlive.com/user/authenticate";
const XSTS_AUTH = "https://xsts.auth.xboxlive.com/xsts/authorize";
const MC_LOGIN = "https://api.minecraftservices.com/authentication/login_with_xbox";
const MC_PROFILE = "https://api.minecraftservices.com/minecraft/profile";
const MC_ENTITLEMENTS = "https://api.minecraftservices.com/entitlements/mcstore";

export class AuthError extends Error {
  constructor(
    readonly code: AuthErrorCode,
    message: string,
  ) {
    super(message);
    this.name = "AuthError";
  }
}

/** Mensagens em português para cada erro conhecido do fluxo. */
export const AUTH_MESSAGES: Record<AuthErrorCode, string> = {
  NO_XBOX_ACCOUNT: "Esta conta Microsoft não tem perfil Xbox. Crie um em xbox.com e tente de novo.",
  REGION_BLOCKED: "O Xbox Live não está disponível na sua região.",
  ADULT_VERIFICATION: "A conta precisa de verificação de idade no Xbox antes de jogar.",
  CHILD_ACCOUNT: "Conta infantil: um responsável precisa aprovar o acesso no Xbox.",
  NOT_OWNED: "Esta conta Microsoft não possui o Minecraft Java Edition.",
  TOKEN_EXPIRED: "A sessão expirou. Entre com a conta Microsoft novamente.",
  NETWORK: "Não foi possível falar com os servidores da Microsoft. Verifique a conexão.",
  UNKNOWN: "Erro desconhecido durante o login Microsoft.",
};

/** XErr do XSTS → código do launcher. */
const XERR: Record<string, AuthErrorCode> = {
  "2148916233": "NO_XBOX_ACCOUNT",
  "2148916235": "REGION_BLOCKED",
  "2148916236": "ADULT_VERIFICATION",
  "2148916237": "ADULT_VERIFICATION",
  "2148916238": "CHILD_ACCOUNT",
};

export interface DeviceCodePrompt {
  userCode: string;
  verificationUri: string;
  deviceCode: string;
  intervalSec: number;
  expiresAt: number;
}

interface Fetcher {
  (url: string, init?: RequestInit): Promise<Response>;
}

async function postJson<T>(fetcher: Fetcher, url: string, body: unknown, headers: Record<string, string> = {}): Promise<T> {
  let res: Response;
  try {
    res = await fetcher(url, {
      method: "POST",
      headers: { "Content-Type": "application/json", Accept: "application/json", ...headers },
      body: JSON.stringify(body),
    });
  } catch {
    throw new AuthError("NETWORK", AUTH_MESSAGES.NETWORK);
  }
  if (!res.ok) {
    const text = await res.text().catch(() => "");
    throw Object.assign(new Error(`HTTP ${res.status}: ${text.slice(0, 200)}`), { status: res.status, body: text });
  }
  return (await res.json()) as T;
}

/** Passo 1: pede o código de dispositivo ao usuário. */
export async function startDeviceCode(clientId = DEFAULT_CLIENT_ID, fetcher: Fetcher = fetch): Promise<DeviceCodePrompt> {
  const res = await fetcher(`${LOGIN}/devicecode`, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ client_id: clientId, scope: SCOPE }),
  }).catch(() => {
    throw new AuthError("NETWORK", AUTH_MESSAGES.NETWORK);
  });
  if (!res.ok) {
    throw new AuthError("UNKNOWN", AUTH_MESSAGES.UNKNOWN);
  }
  const data = (await res.json()) as {
    user_code: string;
    verification_uri: string;
    device_code: string;
    interval: number;
    expires_in: number;
  };
  return {
    userCode: data.user_code,
    verificationUri: data.verification_uri,
    deviceCode: data.device_code,
    intervalSec: data.interval,
    expiresAt: Date.now() + data.expires_in * 1000,
  };
}

interface TokenSet {
  access_token: string;
  refresh_token: string;
}

/** Passo 2: espera o usuário confirmar o código e recebe os tokens Microsoft. */
export async function pollDeviceToken(
  prompt: DeviceCodePrompt,
  clientId = DEFAULT_CLIENT_ID,
  fetcher: Fetcher = fetch,
  sleep: (ms: number) => Promise<void> = (ms) => new Promise((r) => setTimeout(r, ms)),
): Promise<TokenSet> {
  let interval = prompt.intervalSec;
  while (Date.now() < prompt.expiresAt) {
    await sleep(interval * 1000);
    const res = await fetcher(`${LOGIN}/token`, {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({
        grant_type: "urn:ietf:params:oauth:grant-type:device_code",
        client_id: clientId,
        device_code: prompt.deviceCode,
      }),
    }).catch(() => {
      throw new AuthError("NETWORK", AUTH_MESSAGES.NETWORK);
    });
    const data = (await res.json()) as TokenSet & { error?: string };
    if (res.ok && data.access_token) {
      return data;
    }
    if (data.error === "authorization_pending") {
      continue;
    }
    if (data.error === "slow_down") {
      interval += 5;
      continue;
    }
    throw new AuthError("UNKNOWN", AUTH_MESSAGES.UNKNOWN);
  }
  throw new AuthError("TOKEN_EXPIRED", AUTH_MESSAGES.TOKEN_EXPIRED);
}

export interface BrowserLogin {
  /** Página de login da Microsoft, para abrir em uma janela. */
  url: string;
  tokens: Promise<TokenSet>;
  cancel(): void;
}

function replyPage(text: string): string {
  return `<!doctype html><meta charset="utf-8"><title>Yin Launcher</title><body style="margin:0;height:100vh;display:grid;place-items:center;background:#0b0b10;color:#f5f5f8;font:16px system-ui">${text}`;
}

/**
 * Login direto na página da Microsoft: o launcher ouve em http://localhost numa porta livre,
 * a Microsoft devolve o código para lá e ele é trocado pelos tokens (PKCE, sem segredo).
 */
export async function startBrowserLogin(
  clientId = DEFAULT_CLIENT_ID,
  fetcher: Fetcher = fetch,
  timeoutMs = 10 * 60_000,
): Promise<BrowserLogin> {
  const verifier = randomBytes(32).toString("base64url");
  const state = randomBytes(16).toString("base64url");
  let redirectUri = "";
  let finish!: (tokens: TokenSet) => void;
  let fail!: (error: Error) => void;
  const tokens = new Promise<TokenSet>((resolve, reject) => {
    finish = resolve;
    fail = reject;
  });

  const server = createServer((request, response) => {
    const query = new URL(request.url ?? "/", "http://localhost").searchParams;
    // Só a resposta deste login interessa; qualquer outro pedido é ignorado.
    if (query.get("state") !== state) {
      response.writeHead(404).end();
      return;
    }
    const code = query.get("code");
    response.writeHead(200, { "Content-Type": "text/html; charset=utf-8", Connection: "close" });
    response.end(replyPage(code ? "Pronto! Volte ao launcher." : "Login cancelado."));
    close();
    if (!code) {
      fail(new AuthError("UNKNOWN", "O login foi cancelado."));
      return;
    }
    exchangeCode(code, verifier, redirectUri, clientId, fetcher).then(finish, fail);
  });
  const timer = setTimeout(() => {
    close();
    fail(new AuthError("TOKEN_EXPIRED", "O tempo para entrar acabou. Tente de novo."));
  }, timeoutMs);
  timer.unref();
  function close(): void {
    clearTimeout(timer);
    server.close();
  }

  await new Promise<void>((resolve, reject) => {
    server.once("error", reject);
    server.listen(0, "127.0.0.1", resolve);
  });
  redirectUri = `http://localhost:${(server.address() as { port: number }).port}`;
  const query = new URLSearchParams({
    client_id: clientId,
    response_type: "code",
    redirect_uri: redirectUri,
    scope: SCOPE,
    state,
    code_challenge: createHash("sha256").update(verifier).digest("base64url"),
    code_challenge_method: "S256",
    prompt: "select_account",
  });
  // Quem cancela não quer mais o resultado: close() sem resolver a promessa.
  return { url: `${LOGIN}/authorize?${query}`, tokens, cancel: close };
}

async function exchangeCode(
  code: string,
  verifier: string,
  redirectUri: string,
  clientId: string,
  fetcher: Fetcher,
): Promise<TokenSet> {
  const res = await fetcher(`${LOGIN}/token`, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "authorization_code",
      client_id: clientId,
      code,
      code_verifier: verifier,
      redirect_uri: redirectUri,
      scope: SCOPE,
    }),
  }).catch(() => {
    throw new AuthError("NETWORK", AUTH_MESSAGES.NETWORK);
  });
  if (!res.ok) {
    throw new AuthError("UNKNOWN", AUTH_MESSAGES.UNKNOWN);
  }
  return (await res.json()) as TokenSet;
}

/** Passos 3 a 7: Xbox → XSTS → Minecraft → perfil → posse do jogo. */
export async function completeMinecraftLogin(
  msAccessToken: string,
  msRefreshToken: string,
  fetcher: Fetcher = fetch,
): Promise<MicrosoftAccount> {
  const xbl = await xboxAuthenticate(msAccessToken, fetcher);
  const xsts = await xstsAuthorize(xbl.token, fetcher);
  const mc = await postJson<{ access_token: string; expires_in: number }>(
    fetcher,
    MC_LOGIN,
    { identityToken: `XBL3.0 x=${xsts.uhs};${xsts.token}` },
  ).catch(() => {
    throw new AuthError("UNKNOWN", AUTH_MESSAGES.UNKNOWN);
  });
  const ownsGame = await checkOwnership(mc.access_token, fetcher);
  const profile = await fetchProfile(mc.access_token, fetcher);
  return {
    kind: "microsoft",
    uuid: profile.uuid,
    username: profile.name,
    accessToken: mc.access_token,
    refreshToken: msRefreshToken,
    expiresAt: Date.now() + mc.expires_in * 1000,
    ownsGame,
  };
}

async function xboxAuthenticate(msAccessToken: string, fetcher: Fetcher): Promise<{ token: string }> {
  const data = await postJson<{ Token: string }>(
    fetcher,
    XBL_AUTH,
    {
      Properties: { AuthMethod: "RPS", SiteName: "user.auth.xboxlive.com", RpsTicket: `d=${msAccessToken}` },
      RelyingParty: "http://auth.xboxlive.com",
      TokenType: "JWT",
    },
    { "x-xbl-contract-version": "1" },
  ).catch(() => {
    throw new AuthError("UNKNOWN", AUTH_MESSAGES.UNKNOWN);
  });
  return { token: data.Token };
}

async function xstsAuthorize(xblToken: string, fetcher: Fetcher): Promise<{ token: string; uhs: string }> {
  try {
    const data = await postJson<{ Token: string; DisplayClaims: { xui: { uhs: string }[] } }>(fetcher, XSTS_AUTH, {
      Properties: { SandboxId: "RETAIL", UserTokens: [xblToken] },
      RelyingParty: "rp://api.minecraftservices.com/",
      TokenType: "JWT",
    });
    return { token: data.Token, uhs: data.DisplayClaims.xui[0]!.uhs };
  } catch (error) {
    const body = (error as { body?: string }).body ?? "";
    const xerr = /"XErr"\s*:\s*(\d+)/.exec(body)?.[1];
    const code = (xerr && XERR[xerr]) || "UNKNOWN";
    throw new AuthError(code, AUTH_MESSAGES[code]);
  }
}

async function checkOwnership(accessToken: string, fetcher: Fetcher): Promise<boolean> {
  const res = await fetcher(MC_ENTITLEMENTS, { headers: { Authorization: `Bearer ${accessToken}` } }).catch(() => null);
  if (!res || !res.ok) {
    return false;
  }
  const data = (await res.json()) as { items?: { name: string }[] };
  return (data.items ?? []).some((item) => item.name === "product_minecraft" || item.name === "game_minecraft");
}

async function fetchProfile(accessToken: string, fetcher: Fetcher): Promise<{ uuid: string; name: string }> {
  const res = await fetcher(MC_PROFILE, { headers: { Authorization: `Bearer ${accessToken}` } }).catch(() => {
    throw new AuthError("NETWORK", AUTH_MESSAGES.NETWORK);
  });
  if (res.status === 404) {
    throw new AuthError("NOT_OWNED", AUTH_MESSAGES.NOT_OWNED);
  }
  if (!res.ok) {
    throw new AuthError("UNKNOWN", AUTH_MESSAGES.UNKNOWN);
  }
  // A API devolve o UUID sem hífens em "id".
  const data = (await res.json()) as { id: string; name: string };
  return { uuid: formatUuid(data.id), name: data.name };
}

/** "0123abcd..." (32 hex) → "0123abcd-...-..." no formato com hífens. */
export function formatUuid(raw: string): string {
  const hex = raw.replace(/-/g, "").toLowerCase();
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}

/** Renova a sessão usando o refresh token da Microsoft. Lança TOKEN_EXPIRED se for preciso entrar de novo. */
export async function refreshMicrosoftAccount(
  account: MicrosoftAccount,
  clientId = DEFAULT_CLIENT_ID,
  fetcher: Fetcher = fetch,
): Promise<MicrosoftAccount> {
  if (account.expiresAt - Date.now() > 5 * 60 * 1000) {
    return account;
  }
  const res = await fetcher(`${LOGIN}/token`, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "refresh_token",
      client_id: clientId,
      refresh_token: account.refreshToken,
      scope: SCOPE,
    }),
  }).catch(() => {
    throw new AuthError("NETWORK", AUTH_MESSAGES.NETWORK);
  });
  if (!res.ok) {
    throw new AuthError("TOKEN_EXPIRED", AUTH_MESSAGES.TOKEN_EXPIRED);
  }
  const tokens = (await res.json()) as TokenSet;
  return completeMinecraftLogin(tokens.access_token, tokens.refresh_token, fetcher);
}
