import { useEffect, useState } from "react";
import { api, subscribeLauncherEvents, type AccountView, type MsLoginStart } from "../bridge";
import { errorText } from "../util";

const USERNAME_RE = /^[A-Za-z0-9_]{3,16}$/;

export function AccountsPage() {
  const [accounts, setAccounts] = useState<AccountView[]>([]);
  const [nick, setNick] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [login, setLogin] = useState<MsLoginStart | null>(null);
  const [loginStatus, setLoginStatus] = useState<string | null>(null);
  const [starting, setStarting] = useState(false);
  const [copied, setCopied] = useState(false);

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

  async function addOffline(): Promise<void> {
    if (!USERNAME_RE.test(nick)) {
      setError("O nome deve ter de 3 a 16 caracteres: letras, números ou _.");
      return;
    }
    try {
      const account = await api.addOfflineAccount(nick);
      setAccounts((list) => [...list, account]);
      setNick("");
      setError(null);
    } catch (e) {
      setError(errorText(e));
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
          <p>Use a sua conta original ou uma conta offline para jogar em singleplayer e LAN.</p>
        </div>
      </header>

      <div className="cards">
        <article className="card">
          <h2>Conta Microsoft</h2>
          <p className="muted">
            Entre com a sua conta original para usar o seu nick e a sua skin em qualquer servidor.
          </p>
          {login ? (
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
            <button className="btn btn-primary" onClick={() => void startMicrosoft()} disabled={starting}>
              {starting ? "Gerando código…" : "Entrar com a Microsoft"}
            </button>
          )}
          {loginStatus && <p className="alert info">{loginStatus}</p>}
        </article>

        <article className="card">
          <h2>Conta offline</h2>
          <p className="muted">Funciona em singleplayer, LAN e servidores com online-mode=false. Não entra em servidores oficiais.</p>
          <div className="inline">
            <input
              value={nick}
              onChange={(e) => setNick(e.target.value)}
              placeholder="Nick (3–16 caracteres)"
              maxLength={16}
              aria-label="Nick offline"
            />
            <button className="btn btn-primary" onClick={() => void addOffline()}>Adicionar</button>
          </div>
        </article>
      </div>

      {error && <p className="alert error">{error}</p>}

      <h2>Suas contas</h2>
      {accounts.length === 0 && <p className="muted">Nenhuma conta adicionada.</p>}
      <ul className="list">
        {accounts.map((a) => (
          <li key={a.uuid} className="row">
            <div className="row-main">
              <span className={`avatar ${a.kind === "offline" ? "offline" : ""}`} aria-hidden>
                {a.username.slice(0, 1).toUpperCase()}
              </span>
              <div>
                <strong>{a.username}</strong>
                <div className="inline" style={{ marginTop: 4 }}>
                  <span className={`badge ${a.kind === "offline" ? "fallback" : "ok"}`}>
                    {a.kind === "offline" ? "Offline" : "Microsoft"}
                  </span>
                  {a.ownsGame === false && <span className="badge unavailable">Sem Minecraft</span>}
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
