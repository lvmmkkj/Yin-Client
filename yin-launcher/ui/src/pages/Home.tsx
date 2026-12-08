import { useEffect, useState } from "react";
import { api, type AccountView, type InstanceView, type YinStatusView } from "../bridge";
import { errorText } from "../util";

type Page = "home" | "instances" | "new" | "accounts" | "console" | "settings";

export function HomePage({ onNavigate }: { onNavigate: (p: Page) => void }) {
  const [yin, setYin] = useState<YinStatusView | null>(null);
  const [instances, setInstances] = useState<InstanceView[]>([]);
  const [accounts, setAccounts] = useState<AccountView[]>([]);
  const [instanceId, setInstanceId] = useState("");
  const [accountUuid, setAccountUuid] = useState("");
  const [busy, setBusy] = useState(false);
  const [notes, setNotes] = useState<string[]>([]);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    void api.yinStatus().then(setYin).catch((e: unknown) => setYin({ kind: "unavailable", reason: errorText(e) }));
    void api.listInstances().then((list) => {
      setInstances(list);
      setInstanceId((current) => current || list[0]?.id || "");
    });
    void api.listAccounts().then((list) => {
      setAccounts(list);
      setAccountUuid((current) => current || list[0]?.uuid || "");
    });
  }, []);

  async function play(): Promise<void> {
    setBusy(true);
    setError(null);
    setNotes([]);
    try {
      const result = await api.play(instanceId, accountUuid);
      setNotes(result.notes);
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusy(false);
    }
  }

  const canPlay = Boolean(instanceId && accountUuid) && !busy;

  return (
    <section className="page">
      <header className="hero">
        <div>
          <p className="eyebrow">Yin-Client</p>
          <h1>Jogue com o Yin-Client</h1>
          <YinBadge status={yin} />
        </div>
        <div className="play-box">
          <label>
            Instância
            <select value={instanceId} onChange={(e) => setInstanceId(e.target.value)} disabled={!instances.length}>
              {instances.length === 0 && <option value="">Nenhuma instância</option>}
              {instances.map((i) => (
                <option key={i.id} value={i.id}>{i.name} · {i.minecraftVersion}</option>
              ))}
            </select>
          </label>
          <label>
            Conta
            <select value={accountUuid} onChange={(e) => setAccountUuid(e.target.value)} disabled={!accounts.length}>
              {accounts.length === 0 && <option value="">Nenhuma conta</option>}
              {accounts.map((a) => (
                <option key={a.uuid} value={a.uuid}>
                  {a.username} ({a.kind === "offline" ? "offline" : "Microsoft"})
                </option>
              ))}
            </select>
          </label>
          <button className="play" onClick={() => void play()} disabled={!canPlay}>
            {busy ? "Preparando…" : "Jogar"}
          </button>
          {!accounts.length && (
            <button className="link" onClick={() => onNavigate("accounts")}>Adicionar uma conta</button>
          )}
        </div>
      </header>

      {error && <p className="alert error">{error}</p>}
      {notes.length > 0 && (
        <ul className="alert info">
          {notes.map((n) => <li key={n}>{n}</li>)}
        </ul>
      )}

      <div className="cards">
        <article className="card">
          <h2>Status do Yin-Client</h2>
          {yin?.kind === "ok" && <p>Versão {yin.version} disponível. {yin.notes ?? ""}</p>}
          {yin?.kind === "fallback" && <p>Versão {yin.version} em cache. {yin.reason}</p>}
          {(yin?.kind === "unavailable" || yin === null) && <p>{yin?.reason ?? "Verificando…"}</p>}
        </article>
        <article className="card">
          <h2>Início rápido</h2>
          <p>Crie uma instância 1.8.9 para PvP ou escolha uma versão mais nova.</p>
          <button className="link" onClick={() => onNavigate("new")}>Nova instância →</button>
        </article>
      </div>
    </section>
  );
}

function YinBadge({ status }: { status: YinStatusView | null }) {
  if (!status) {
    return <span className="badge">Verificando…</span>;
  }
  const label = status.kind === "ok" ? "Atualizado" : status.kind === "fallback" ? "Offline (cache)" : "Indisponível";
  return <span className={`badge ${status.kind}`}>{label}</span>;
}
