import { useEffect, useState } from "react";
import { api, subscribeLauncherEvents, type AccountView, type MsLoginStart } from "../bridge";
import { errorText } from "../util";

const USERNAME_RE = /^[A-Za-z0-9_]{3,16}$/;

export function AccountsPage() {
  const [accounts, setAccounts] = useState<AccountView[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [login, setLogin] = useState<MsLoginStart | null>(null);
  const [loginStatus, setLoginStatus] = useState<string | null>(null);
  const [starting, setStarting] = useState(false);
  const [copied, setCopied] = useState(false);

  const microsoft = accounts.filter((a) => a.kind === "microsoft");
  const offline = accounts.filter((a) => a.kind === "offline");

  useEffect(() => {
    api.listAccounts().then(setAccounts).catch((e: unknown) => setError(errorText(e)));
  }, []);

  // Resultado do login Microsoft chega como evento, quando o usuário confirma no navegador.
  useEffect(() => {
    let stop: (() => void) | undefined;
    let cancelled = false;
    void subscribeLauncherEvents((event, data) => {
      if (event !== "ms-login") {
        return;
      }
      const result = data as { status: "ok" | "error"; username?: string; ownsGame?: boolean; message?: string };
      if (result.status === "ok") {
        setLogin(null);
        setLoginStatus(result.ownsGame === false
          ? `Entrou como ${result.username}, mas esta conta não possui o Minecraft Java.`
          : `Conta Microsoft ${result.username} adicionada.`);
        void api.listAccounts().then(setAccounts);
      } else {
        setLogin(null);
        setLoginStatus(result.message ?? "O login Microsoft falhou.");
      }
    }).then((fn) => {
      if (cancelled) {
        fn();
      } else {
        stop = fn;
      }
    });
    return () => {
      cancelled = true;
      stop?.();
    };
  }, []);

  async function startMicrosoft(): Promise<void> {
    setStarting(true);
    setLoginStatus(null);
    setError(null);
    try {
      setLogin(await api.startMicrosoftLogin());
    } catch (e) {
      setError(errorText(e));
    } finally {
      setStarting(false);
    }
  }

  async function copyCode(code: string): Promise<void> {
    try {
      await navigator.clipboard.writeText(code);
      setCopied(true);
      setTimeout(() => setCopied(false), 1500);
    } catch {
      setCopied(false);
    }
  }

  async function remove(uuid: string): Promise<void> {
    try {
      await api.removeAccount(uuid);
      setAccounts((list) => list.filter((a) => a.uuid !== uuid));
    } catch (e) {
      setError(errorText(e));
    }
  }

  return (
    <section className="page">
      <header className="page-head">
        <div>
          <h1>Contas</h1>
          <p>Conta original para jogar em qualquer servidor, ou conta pirata para singleplayer, LAN e servidores offline.</p>
        </div>
      </header>

      {error && <p className="alert error">{error}</p>}

      <div className="accounts-grid">
        <section className="card account-panel">
          <p className="eyebrow">Original</p>
          <h2>Conta Microsoft</h2>
          {microsoft.length > 0 ? (
            <p className="muted">
              Conectada como <strong>{microsoft[0]?.username}</strong>. Para trocar de conta, desconecte em Configurações.
            </p>
          ) : login ? (
            <div className="login-code">
              <p>1. Abra <a href={login.verificationUri} target="_blank" rel="noreferrer">{login.verificationUri}</a></p>
              <p>2. Digite o código:</p>
              <p className="code mono">{login.userCode}</p>
              <div className="inline">
                <button className="btn" onClick={() => void copyCode(login.userCode)}>
                  {copied ? "Copiado" : "Copiar código"}
                </button>
                <span className="muted small">Aguardando a confirmação… expira em {Math.ceil(login.expiresInSec / 60)} min.</span>
              </div>
            </div>
          ) : (
            <>
              <p className="muted">Use o seu nick e a sua skin em qualquer servidor.</p>
              <button className="btn btn-primary" onClick={() => void startMicrosoft()} disabled={starting}>
                {starting ? "Gerando código…" : "Entrar com a Microsoft"}
              </button>
            </>
          )}
          {loginStatus && <p className="alert info">{loginStatus}</p>}
        </section>

        <OfflinePanel accounts={offline} onChanged={setAccounts} onError={setError} />
        <SkinPanel accounts={offline} onError={setError} />
      </div>

      <h2 className="section-title">Contas piratas</h2>
      {offline.length === 0 && <p className="muted">Nenhuma conta offline adicionada.</p>}
      <ul className="list">
        {offline.map((a) => (
          <li key={a.uuid} className="row">
            <div className="row-main">
              <span className="avatar offline" aria-hidden>{a.username.slice(0, 1).toUpperCase()}</span>
              <div>
                <strong>{a.username}</strong>
                <div className="inline" style={{ marginTop: 4 }}>
                  <span className="badge fallback">Offline</span>
                </div>
              </div>
            </div>
            <button className="btn btn-danger" onClick={() => void remove(a.uuid)}>Remover</button>
          </li>
        ))}
      </ul>
    </section>
  );
}

function OfflinePanel({
  accounts,
  onChanged,
  onError,
}: {
  accounts: AccountView[];
  onChanged: (update: (list: AccountView[]) => AccountView[]) => void;
  onError: (message: string | null) => void;
}) {
  const [nick, setNick] = useState("");
  const [target, setTarget] = useState("");
  const [newNick, setNewNick] = useState("");

  const selectedUuid = accounts.some((a) => a.uuid === target) ? target : accounts[0]?.uuid ?? "";

  async function add(): Promise<void> {
    if (!USERNAME_RE.test(nick)) {
      onError("O nome deve ter de 3 a 16 caracteres: letras, números ou _.");
      return;
    }
    try {
      const account = await api.addOfflineAccount(nick);
      onChanged((list) => [...list, account]);
      setNick("");
      onError(null);
    } catch (e) {
      onError(errorText(e));
    }
  }

  async function rename(): Promise<void> {
    if (!selectedUuid) {
      return;
    }
    if (!USERNAME_RE.test(newNick)) {
      onError("O novo nick deve ter de 3 a 16 caracteres: letras, números ou _.");
      return;
    }
    try {
      const renamed = await api.renameOfflineAccount(selectedUuid, newNick);
      onChanged((list) => list.map((a) => (a.uuid === selectedUuid ? renamed : a)));
      setTarget(renamed.uuid);
      setNewNick("");
      onError(null);
    } catch (e) {
      onError(errorText(e));
    }
  }

  return (
    <section className="card account-panel">
      <p className="eyebrow">Pirata</p>
      <h2>Trocar nick rápido</h2>
      {accounts.length > 0 ? (
        <div className="stack">
          <label>
            Conta
            <select value={selectedUuid} onChange={(e) => setTarget(e.target.value)}>
              {accounts.map((a) => <option key={a.uuid} value={a.uuid}>{a.username}</option>)}
            </select>
          </label>
          <div className="inline">
            <input
              value={newNick}
              onChange={(e) => setNewNick(e.target.value)}
              placeholder="Novo nick (3–16 caracteres)"
              maxLength={16}
              aria-label="Novo nick"
            />
            <button className="btn btn-primary" onClick={() => void rename()} disabled={!newNick}>Trocar</button>
          </div>
        </div>
      ) : (
        <p className="muted">Adicione uma conta pirata para trocar o nick aqui.</p>
      )}

      <h2 className="section-title small-title">Adicionar conta pirata</h2>
      <p className="muted small">Funciona em singleplayer, LAN e servidores com online-mode=false. Não entra em servidores oficiais.</p>
      <div className="inline" style={{ marginTop: 8 }}>
        <input
          value={nick}
          onChange={(e) => setNick(e.target.value)}
          placeholder="Nick (3–16 caracteres)"
          maxLength={16}
          aria-label="Nick offline"
        />
        <button className="btn" onClick={() => void add()}>Adicionar</button>
      </div>
    </section>
  );
}

/** Skin de uma conta pirata. O arquivo fica no launcher; o Minecraft oficial não mostra skin offline para outros jogadores. */
function SkinPanel({ accounts, onError }: { accounts: AccountView[]; onError: (message: string | null) => void }) {
  const [target, setTarget] = useState("");
  const [skinUrl, setSkinUrl] = useState<string | null>(null);
  const [maxBytes, setMaxBytes] = useState(64 * 1024);
  const [busy, setBusy] = useState(false);

  const selectedUuid = accounts.some((a) => a.uuid === target) ? target : accounts[0]?.uuid ?? "";
  const selected = accounts.find((a) => a.uuid === selectedUuid);

  useEffect(() => {
    setSkinUrl(null);
    if (!selectedUuid) {
      return;
    }
    let cancelled = false;
    api.getOfflineSkin(selectedUuid)
      .then((skin) => { if (!cancelled && skin) { setSkinUrl(skin.dataUrl); setMaxBytes(skin.maxBytes); } })
      .catch((e: unknown) => { if (!cancelled) onError(errorText(e)); });
    return () => { cancelled = true; };
  }, [selectedUuid, onError]);

  function readFile(file: File): Promise<string> {
    return new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => {
        const result = String(reader.result ?? "");
        resolve(result.slice(result.indexOf(",") + 1));
      };
      reader.onerror = () => reject(new Error("Não foi possível ler o arquivo."));
      reader.readAsDataURL(file);
    });
  }

  async function upload(file: File | undefined): Promise<void> {
    if (!file || !selectedUuid) {
      return;
    }
    if (file.size > maxBytes) {
      onError("A skin deve ter no máximo 64 KB.");
      return;
    }
    setBusy(true);
    try {
      const skin = await api.setOfflineSkin(selectedUuid, await readFile(file));
      setSkinUrl(skin.dataUrl);
      onError(null);
    } catch (e) {
      onError(errorText(e));
    } finally {
      setBusy(false);
    }
  }

  async function remove(): Promise<void> {
    setBusy(true);
    try {
      await api.removeOfflineSkin(selectedUuid);
      setSkinUrl(null);
      onError(null);
    } catch (e) {
      onError(errorText(e));
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="card account-panel">
      <p className="eyebrow">Pirata</p>
      <h2>Skin</h2>
      {accounts.length === 0 ? (
        <p className="muted">Adicione uma conta pirata para configurar a skin.</p>
      ) : (
        <div className="skin-row">
          <div className="skin-head" aria-label={`Skin de ${selected?.username ?? ""}`} style={skinUrl ? { backgroundImage: `url(${skinUrl}), url(${skinUrl})` } : undefined} />
          <div className="stack">
            <label>
              Conta
              <select value={selectedUuid} onChange={(e) => setTarget(e.target.value)}>
                {accounts.map((a) => <option key={a.uuid} value={a.uuid}>{a.username}</option>)}
              </select>
            </label>
            <p className="muted small">PNG de 64x64 (ou 64x32), até 64 KB.</p>
            <div className="inline">
              <label className="btn btn-primary" style={{ cursor: busy ? "default" : "pointer" }}>
                {busy ? "Salvando…" : "Enviar PNG"}
                <input type="file" accept="image/png" disabled={busy} style={{ display: "none" }} onChange={(e) => void upload(e.target.files?.[0])} />
              </label>
              <button className="btn btn-danger" onClick={() => void remove()} disabled={busy || !skinUrl}>Remover skin</button>
            </div>
            <p className="muted small">Fica salva no launcher. Para outros jogadores verem sua skin, use um client ou mod que a leia.</p>
          </div>
        </div>
      )}
    </section>
  );
}
