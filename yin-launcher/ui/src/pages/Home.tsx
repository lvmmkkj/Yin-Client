import { useEffect, useState } from "react";
import { api, type AccountView, type InstanceView, type NewsResult, type ServerView, type YinStatusView } from "../bridge";
import { errorText } from "../util";
import type { Page } from "../App";

/** Os servidores mais jogados pelo launcher, no máximo 5. Empate: o que foi jogado por último vem primeiro. */
function topServers(list: ServerView[]): ServerView[] {
  return [...list]
    .sort((a, b) => (b.playCount ?? 0) - (a.playCount ?? 0) || (b.lastPlayedAt ?? 0) - (a.lastPlayedAt ?? 0))
    .slice(0, 5);
}

export function HomePage({ onNavigate }: { onNavigate: (p: Page) => void }) {
  const [yin, setYin] = useState<YinStatusView | null>(null);
  const [instances, setInstances] = useState<InstanceView[] | null>(null);
  const [accounts, setAccounts] = useState<AccountView[] | null>(null);
  const [servers, setServers] = useState<ServerView[]>([]);
  const [news, setNews] = useState<NewsResult | null>(null);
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
    }).catch((e: unknown) => setError(errorText(e)));
    void api.listAccounts().then((list) => {
      setAccounts(list);
      setAccountUuid((current) => current || list[0]?.uuid || "");
    }).catch((e: unknown) => setError(errorText(e)));
    void api.listServers().then(setServers).catch((e: unknown) => setError(errorText(e)));
    void api.news().then(setNews).catch((e: unknown) => setNews({ items: [], error: errorText(e) }));
  }, []);

  async function play(serverId?: string): Promise<void> {
    setBusy(true);
    setError(null);
    setNotes([]);
    try {
      const result = await api.play(instanceId, accountUuid, serverId);
      setNotes(result.notes);
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusy(false);
    }
  }

  const noInstances = instances !== null && instances.length === 0;
  const noAccounts = accounts !== null && accounts.length === 0;
  const canPlay = Boolean(instanceId && accountUuid) && !busy;
  const selected = instances?.find((i) => i.id === instanceId);
  const needsSetup = noInstances || noAccounts;

  return (
    <section className="page">
      <header className="hero">
        <div className="hero-glow" aria-hidden />
        <span className="hero-mark" aria-hidden>☯</span>

        <div className="hero-top">
          <p className="eyebrow">Yin-Client</p>
          <h1>Jogue com o Yin-Client</h1>
          <p className="hero-text">Escolha uma instância e uma conta, e jogue. O launcher baixa o que falta e prepara o Java.</p>
          <div className="inline" style={{ marginTop: 14 }}>
            <YinBadge status={yin} />
            {selected && <span className="chip">{selected.minecraftVersion}</span>}
          </div>
        </div>

        {needsSetup ? (
          <EmptyStart noInstances={noInstances} noAccounts={noAccounts} onNavigate={onNavigate} />
        ) : (
          <div className="play-dock">
            <label className="dock-field">
              <span>Instância</span>
              <select value={instanceId} onChange={(e) => setInstanceId(e.target.value)} disabled={!instances?.length}>
                {instances?.map((i) => (
                  <option key={i.id} value={i.id}>{i.name} · {i.minecraftVersion}</option>
                ))}
              </select>
            </label>
            <label className="dock-field">
              <span>Conta</span>
              <select value={accountUuid} onChange={(e) => setAccountUuid(e.target.value)} disabled={!accounts?.length}>
                {accounts?.map((a) => (
                  <option key={a.uuid} value={a.uuid}>
                    {a.username} · {a.kind === "offline" ? "pirata" : "Microsoft"}
                  </option>
                ))}
              </select>
            </label>
            <button className="btn-play" onClick={() => void play()} disabled={!canPlay}>
              {busy ? "PREPARANDO…" : "JOGAR"}
            </button>
          </div>
        )}
      </header>

      {error && <p className="alert error">{error}</p>}
      {notes.length > 0 && (
        <ul className="alert info">
          {notes.map((n) => <li key={n}>{n}</li>)}
        </ul>
      )}

      <section className="favorites">
        <div className="section-head">
          <h2>Servidores mais jogados</h2>
          <span className="small muted">Os 5 que você mais entra pelo launcher</span>
        </div>
        <div className="server-grid">
          {topServers(servers).map((s) => (
            <article key={s.id} className="server-card">
              <div className="server-art" aria-hidden>{s.name.slice(0, 1).toUpperCase()}</div>
              <div className="server-body">
                <strong>{s.name}</strong>
                <span className="small muted mono">{s.host}:{s.port}</span>
              </div>
              <div className="server-actions">
                <button className="btn btn-primary" onClick={() => void play(s.id)} disabled={!canPlay || needsSetup}>Entrar</button>
                <button
                  className="btn btn-ghost"
                  onClick={() => void api.removeServer(s.id).then(() => setServers((list) => list.filter((x) => x.id !== s.id)))}
                  aria-label={`Remover ${s.name}`}
                >
                  Remover
                </button>
              </div>
            </article>
          ))}
          <AddServer onAdded={(server) => setServers((list) => [...list, server])} onError={setError} />
        </div>
      </section>

      <div className="cards">
        <article className="card">
          <p className="eyebrow">Novidades</p>
          <h2>O que mudou no launcher</h2>
          {news === null && <p className="muted">Carregando…</p>}
          {news?.error && <p className="muted small">{news.error}</p>}
          {news && news.items.length > 0 && (
            <ul className="news">
              {news.items.slice(0, 6).map((item) => (
                <li key={item.sha}>
                  <span className="news-sha mono">{item.sha}</span>
                  <span>{item.message}</span>
                  <span className="small muted">{formatDate(item.date)}</span>
                </li>
              ))}
            </ul>
          )}
        </article>

        <article className="card">
          <p className="eyebrow">Yin-Client</p>
          <h2>Status</h2>
          {yin?.kind === "ok" && <p className="muted">Versão {yin.version} disponível. {yin.notes ?? ""}</p>}
          {yin?.kind === "fallback" && <p className="muted">Versão {yin.version} em cache. {yin.reason}</p>}
          {yin?.kind === "unavailable" && (
            <>
              <p className="muted">O Yin-Client ainda não está publicado. Você joga com o Minecraft oficial por enquanto.</p>
              <p className="small muted" style={{ marginTop: 8 }}>{yin.reason}</p>
            </>
          )}
          {yin === null && <p className="muted">Verificando…</p>}
        </article>

        <article className="card">
          <p className="eyebrow">Próximo passo</p>
          <h2>{noInstances ? "Crie a primeira instância" : "Crie outra versão"}</h2>
          <p className="muted">Uma instância 1.8.9 é ideal para PvP. Versões mais novas trazem outros recursos.</p>
          <div style={{ marginTop: 12 }}>
            <button className="btn" onClick={() => onNavigate("new")}>Nova instância</button>
          </div>
        </article>
      </div>
    </section>
  );
}

function AddServer({ onAdded, onError }: { onAdded: (server: ServerView) => void; onError: (message: string | null) => void }) {
  const [open, setOpen] = useState(false);
  const [name, setName] = useState("");
  const [address, setAddress] = useState("");

  async function save(): Promise<void> {
    if (!name.trim() || !address.trim()) {
      onError("Informe um nome e um endereço para o servidor.");
      return;
    }
    try {
      const server = await api.addServer(name.trim(), address.trim());
      onAdded(server);
      setName("");
      setAddress("");
      setOpen(false);
      onError(null);
    } catch (e) {
      onError(errorText(e));
    }
  }

  if (!open) {
    return (
      <button className="server-add" onClick={() => setOpen(true)}>
        <span aria-hidden>+</span> Adicionar servidor
      </button>
    );
  }

  return (
    <div className="server-add-form">
      <input value={name} onChange={(e) => setName(e.target.value)} placeholder="Nome" maxLength={40} aria-label="Nome do servidor" />
      <input value={address} onChange={(e) => setAddress(e.target.value)} placeholder="endereço ou endereço:porta" aria-label="Endereço do servidor" />
      <div className="inline">
        <button className="btn btn-primary" onClick={() => void save()}>Salvar</button>
        <button className="btn btn-ghost" onClick={() => setOpen(false)}>Cancelar</button>
      </div>
    </div>
  );
}

function formatDate(iso: string): string {
  const date = new Date(iso);
  return Number.isNaN(date.getTime()) ? "" : date.toLocaleDateString("pt-BR");
}

function EmptyStart({ noInstances, noAccounts, onNavigate }: { noInstances: boolean; noAccounts: boolean; onNavigate: (p: Page) => void }) {
  return (
    <div className="play-dock empty-start">
      <ul className="checklist">
        <li className={noAccounts ? "todo" : "done"}>
          <span>{noAccounts ? "○" : "✓"}</span>
          <div>
            <strong>Adicionar uma conta</strong>
            <button className="link small" onClick={() => onNavigate("accounts")}>Ir para contas →</button>
          </div>
        </li>
        <li className={noInstances ? "todo" : "done"}>
          <span>{noInstances ? "○" : "✓"}</span>
          <div>
            <strong>Criar uma instância</strong>
            <button className="link small" onClick={() => onNavigate("new")}>Criar agora →</button>
          </div>
        </li>
      </ul>
    </div>
  );
}

function YinBadge({ status }: { status: YinStatusView | null }) {
  if (!status) {
    return <span className="badge">Verificando…</span>;
  }
  const label = status.kind === "ok" ? "Atualizado" : status.kind === "fallback" ? "Em cache" : "Sem Yin-Client";
  return <span className={`badge ${status.kind}`}>{label}</span>;
}
