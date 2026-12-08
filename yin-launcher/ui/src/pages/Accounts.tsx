import { useEffect, useState } from "react";
import { api, type AccountView } from "../bridge";
import { errorText } from "../util";

const USERNAME_RE = /^[A-Za-z0-9_]{3,16}$/;

export function AccountsPage() {
  const [accounts, setAccounts] = useState<AccountView[]>([]);
  const [nick, setNick] = useState("");
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api.listAccounts().then(setAccounts).catch((e: unknown) => setError(errorText(e)));
  }, []);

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
      <h1>Contas</h1>

      <div className="cards">
        <article className="card">
          <h2>Conta Microsoft</h2>
          <p className="muted">
            O login Microsoft ainda não está ligado neste launcher. Até lá, use uma conta offline
            ou entre pelo PrismLauncher.
          </p>
          <button className="link" disabled>Entrar com a Microsoft (em breve)</button>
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
            <button className="play" onClick={() => void addOffline()}>Adicionar</button>
          </div>
        </article>
      </div>

      {error && <p className="alert error">{error}</p>}

      <h2>Suas contas</h2>
      {accounts.length === 0 && <p className="muted">Nenhuma conta adicionada.</p>}
      <ul className="list">
        {accounts.map((a) => (
          <li key={a.uuid} className="row">
            <div>
              <strong>{a.username}</strong>
              <span className={`badge ${a.kind === "offline" ? "fallback" : "ok"}`}>
                {a.kind === "offline" ? "Offline" : "Microsoft"}
              </span>
              <p className="muted small mono">{a.uuid}</p>
            </div>
            <button className="link danger" onClick={() => void remove(a.uuid)}>Remover</button>
          </li>
        ))}
      </ul>
    </section>
  );
}
