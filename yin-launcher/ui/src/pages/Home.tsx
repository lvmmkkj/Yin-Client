import { launch, useRunning } from "../running";
import { useEffect, useRef, useState, type ReactNode } from "react";
import { api, type AccountView, type HomeSection, type InstanceView, type NewsItem, type ReleaseItem, type ServerStatusView, type ServerView, type SettingsView, type YinStatusView } from "../bridge";
import { ago, change, highlights, longDate } from "../release";
import { errorText, formatLastPlayed, formatPlaytime, LOADER_LABEL, versionHue } from "../util";
import type { Page } from "../App";
import { SceneArt } from "../components/Art";
import { IconClock, IconDownload, IconLayers, IconPlay, IconPlus, IconServer, IconShirt, IconSliders, IconTrash, IconUser } from "../components/Icons";
import { SkinViewer, useSkin } from "../skin/SkinViewer";
import { lookFromSettings, type Look } from "../skin/catalog";
import shotMenu from "../assets/menu.jpg";

/** Os servidores mais jogados pelo launcher, no máximo 5. Empate: o que foi jogado por último vem primeiro. */
function topServers(list: ServerView[]): ServerView[] {
  return [...list]
    .sort((a, b) => (b.playCount ?? 0) - (a.playCount ?? 0) || (b.lastPlayedAt ?? 0) - (a.lastPlayedAt ?? 0))
    .slice(0, 5);
}

export function HomePage({ onNavigate, onConfigure }: { onNavigate: (p: Page) => void; onConfigure: (instanceId: string) => void }) {
  const [yin, setYin] = useState<YinStatusView | null>(null);
  const [instances, setInstances] = useState<InstanceView[] | null>(null);
  const [accounts, setAccounts] = useState<AccountView[] | null>(null);
  const [servers, setServers] = useState<ServerView[]>([]);
  const [release, setRelease] = useState<ReleaseItem | null>(null);
  const [online, setOnline] = useState<{ online: number; recorde: number } | null>(null);
  const [instanceId, setInstanceId] = useState("");
  const [look, setLook] = useState<Look | null>(null);
  const [accountUuid, setAccountUuid] = useState("");
  const [busy, setBusy] = useState(false);
  const [notes, setNotes] = useState<string[]>([]);
  const [error, setError] = useState<string | null>(null);
  const skin = useSkin(accountUuid);

  // O personagem do início veste os cosméticos da instância escolhida, se estiverem ligados nela.
  useEffect(() => {
    setLook(null);
    if (!instanceId) return;
    let cancelled = false;
    api.getCosmetics(instanceId).then((found) => {
      if (!cancelled) setLook(found.enabled ? lookFromSettings(found.settings) : null);
    }).catch(() => undefined);
    return () => { cancelled = true; };
  }, [instanceId]);
  const [layout, setLayout] = useState<SettingsView | null>(null);
  const [editing, setEditing] = useState(false);
  const [changes, setChanges] = useState<NewsItem[]>([]);
  const [statuses, setStatuses] = useState<Record<string, ServerStatusView>>({});
  const asked = useRef(new Set<string>());

  useEffect(() => {
    void api.getSettings().then(setLayout).catch((e: unknown) => setError(errorText(e)));
    void api.news().then((r) => setChanges(r.items.slice(0, 4))).catch(() => undefined);
  }, []);

  // Pergunta uma vez a cada servidor mostrado: ícone e quantas pessoas estão jogando.
  useEffect(() => {
    for (const server of topServers(servers)) {
      if (asked.current.has(server.id)) continue;
      asked.current.add(server.id);
      void api.serverStatus(server.id)
        .then((status) => setStatuses((all) => ({ ...all, [server.id]: status })))
        .catch(() => undefined);
    }
  }, [servers]);

  function arrange(next: Pick<SettingsView, "homeOrder" | "homeHidden">): void {
    if (!layout) return;
    const settings = { ...layout, ...next };
    setLayout(settings);
    // Lê de novo antes de gravar, para não desfazer o que mudou nas Configurações.
    void api.getSettings()
      .then((current) => api.saveSettings({ ...current, ...next }))
      .catch((e: unknown) => setError(errorText(e)));
  }

  function move(index: number, step: number): void {
    if (!layout) return;
    const order = [...layout.homeOrder];
    const [item] = order.splice(index, 1);
    order.splice(index + step, 0, item!);
    arrange({ homeOrder: order, homeHidden: layout.homeHidden });
  }

  function toggle(id: HomeSection): void {
    if (!layout) return;
    const hidden = layout.homeHidden.includes(id) ? layout.homeHidden.filter((x) => x !== id) : [...layout.homeHidden, id];
    arrange({ homeOrder: layout.homeOrder, homeHidden: hidden });
  }

  useEffect(() => {
    void api.yinStatus().then(setYin).catch((e: unknown) => setYin({ kind: "unavailable", reason: errorText(e) }));
    void api.listInstances().then((list) => {
      const recent = [...list].sort((a, b) => (b.lastPlayed ?? 0) - (a.lastPlayed ?? 0));
      setInstances(recent);
      setInstanceId((current) => current || recent[0]?.id || "");
    }).catch((e: unknown) => setError(errorText(e)));
    void api.listAccounts().then((list) => {
      setAccounts(list);
      setAccountUuid((current) => current || list[0]?.uuid || "");
    }).catch((e: unknown) => setError(errorText(e)));
    void api.listServers().then(setServers).catch((e: unknown) => setError(errorText(e)));
    void api.releases().then((r) => setRelease(r.items[0] ?? null)).catch(() => undefined);
    const countOnline = () => void api.yinOnline().then(setOnline).catch(() => setOnline(null));
    countOnline();
    const timer = window.setInterval(countOnline, 60_000);
    return () => window.clearInterval(timer);
  }, []);

  async function play(id = instanceId, serverId?: string): Promise<void> {
    setBusy(true);
    setError(null);
    setNotes([]);
    try {
      setNotes((await launch(id, () => api.play(id, accountUuid, serverId))).notes);
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusy(false);
    }
  }

  const noInstances = instances !== null && instances.length === 0;
  const noAccounts = accounts !== null && accounts.length === 0;
  const running = useRunning();
  const inGame = running.has(instanceId);
  const canPlay = Boolean(instanceId && accountUuid) && !busy && !inGame;
  const selected = instances?.find((i) => i.id === instanceId);
  const account = accounts?.find((a) => a.uuid === accountUuid);
  const minutes = instances?.reduce((sum, i) => sum + i.playtimeMinutes, 0) ?? 0;
  const clientVersion = yin && yin.kind !== "unavailable" ? yin.version : release?.version ?? "—";
  const notable = release ? highlights(release.body) : [];

  const sections: Record<HomeSection, ReactNode> = {
    stats: (
      <div className="stats">
        <Stat icon={<IconClock />} value={formatPlaytime(minutes)} label="de jogo" />
        <Stat icon={<IconLayers />} value={String(instances?.length ?? "—")} label="instâncias" />
        <Stat icon={<IconServer />} value={String(servers.length)} label="servidores salvos" />
        <Stat icon={<IconDownload />} value={clientVersion} label={selected ? `client para ${selected.minecraftVersion}` : "versão do client"} />
        {online && online.online > 0 && (
          <Stat icon={<IconUser />} value={String(online.online)}
            label={`online agora · recorde ${online.recorde}`} />
        )}
        <button type="button" className="stat stat-pix" onClick={() => void api.openSupport()}>
          <span className="stat-icon">♥</span>
          <div><strong>Apoie o Yin</strong><small>qualquer Pix ajuda 💚</small></div>
        </button>
      </div>
    ),
    news: (
      <>
        <div className="section-head">
          <h2>Novidades</h2>
          <button className="link small" onClick={() => onNavigate("news")}>Ver tudo →</button>
        </div>
        <div className={changes.length === 0 ? "home-news single" : "home-news"}>
          <button className="home-release" onClick={() => onNavigate("news")}>
            <img src={shotMenu} alt="" />
            <span className="home-release-body">
              <small>{release ? `Última versão · ${ago(release.date)}` : "Yin Client"}</small>
              <strong>{release?.title ?? "Sem notas de versão no momento"}</strong>
              {notable.slice(0, 3).map((h, i) => (
                <span key={i} className="home-point">{h.title || h.text}</span>
              ))}
              {notable.length > 3 && <em>e mais {notable.length - 3} mudanças</em>}
            </span>
          </button>
          {changes.length > 0 && <div className="card home-changes">
            <h3>No launcher</h3>
            <ul>
              {changes.map((c) => (
                <li key={c.sha}>
                  <span>{change(c.message).text}</span>
                  <small>{longDate(c.date)}</small>
                </li>
              ))}
            </ul>
          </div>}
        </div>
      </>
    ),
    recent: instances && instances.length > 0 ? (
      <>
        <div className="section-head">
          <h2>Continue jogando</h2>
          <button className="link small" onClick={() => onNavigate("instances")}>Ver todas →</button>
        </div>
        <div className="recent">
          {instances.slice(0, 3).map((i) => (
            <article key={i.id} className="recent-card">
              <div className="recent-art"><SceneArt seed={versionHue(i.minecraftVersion) + i.name.length} hue={versionHue(i.minecraftVersion)} /></div>
              <button className="recent-info" onClick={() => onConfigure(i.id)} title="Configurar">
                <strong>{i.name}</strong>
                <small>{i.minecraftVersion} · {LOADER_LABEL[i.loader]} · {formatLastPlayed(i.lastPlayed)}</small>
              </button>
              <button className="btn btn-primary" onClick={() => void play(i.id)} disabled={busy || !accountUuid || running.has(i.id)} aria-label={running.has(i.id) ? `${i.name} em jogo` : `Jogar ${i.name}`}><IconPlay /></button>
            </article>
          ))}
        </div>
      </>
    ) : <p className="muted small">Crie uma instância para ela aparecer aqui.</p>,
    servers: (
      <>
        <div className="section-head">
          <h2>Servidores mais jogados</h2>
        </div>
        <div className="server-grid">
          {topServers(servers).map((s) => {
            const status = statuses[s.id];
            const icon = status?.favicon ?? s.favicon;
            return (
              <article key={s.id} className="server-card">
                <div className="server-top">
                  <div className="server-icon" aria-hidden>{icon ? <img src={icon} alt="" /> : <IconServer />}</div>
                  <div className="server-body">
                    <strong>{s.name}</strong>
                    <span className="small muted mono">{s.port === 25565 ? s.host : `${s.host}:${s.port}`}</span>
                    <span className={`small server-state${status?.reachable ? " up" : ""}`}>
                      {!status ? "Verificando…" : status.reachable ? `${status.online.toLocaleString("pt-BR")} jogando` : "Sem resposta"}
                    </span>
                  </div>
                </div>
                <div className="server-actions">
                  <button className="btn btn-primary" onClick={() => void play(instanceId, s.id)} disabled={!canPlay}><IconPlay /> Entrar</button>
                  <button
                    className="btn btn-ghost"
                    onClick={() => void api.removeServer(s.id).then(() => setServers((list) => list.filter((x) => x.id !== s.id))).catch((e: unknown) => setError(errorText(e)))}
                    aria-label={`Remover ${s.name}`}
                    title="Remover"
                  >
                    <IconTrash />
                  </button>
                </div>
              </article>
            );
          })}
          <AddServer onAdded={(server) => setServers((list) => [...list, server])} onError={setError} />
        </div>
      </>
    ),
  };

  return (
    <section className="page">
      <header className="hero">
        <SceneArt seed={11} hue={255} />
        <div className="hero-main">
          <h1>{account ? `Olá, ${account.username}` : "Yin Client"}</h1>

          {noInstances || noAccounts ? (
            <div className="play-dock">
              <button className="btn" onClick={() => onNavigate("accounts")} disabled={!noAccounts}>{noAccounts ? "1. Adicionar uma conta" : "✓ Conta pronta"}</button>
              <button className="btn" onClick={() => onNavigate("new")} disabled={!noInstances}>{noInstances ? "2. Criar uma instância" : "✓ Instância pronta"}</button>
            </div>
          ) : (
            <div className="play-dock">
              <label className="dock-field">
                <span>Instância</span>
                <select value={instanceId} onChange={(e) => setInstanceId(e.target.value)}>
                  {instances?.map((i) => <option key={i.id} value={i.id}>{i.name} · {i.minecraftVersion}</option>)}
                </select>
              </label>
              <label className="dock-field">
                <span>Conta</span>
                <select value={accountUuid} onChange={(e) => setAccountUuid(e.target.value)}>
                  {accounts?.map((a) => <option key={a.uuid} value={a.uuid}>{a.username} · {a.kind === "offline" ? "pirata" : "Microsoft"}</option>)}
                </select>
              </label>
              <button className="btn-play" onClick={() => void play()} disabled={!canPlay}>
                <IconPlay /> {busy ? "PREPARANDO…" : inGame ? "EM JOGO" : "JOGAR"}
              </button>
            </div>
          )}
        </div>
        <div className="hero-skin">
          <SkinViewer skin={skin} look={look} label="Seu personagem" />
          <button className="btn small-btn" onClick={() => onNavigate("cosmetics")}><IconShirt /> Cosméticos</button>
        </div>
      </header>

      {error && <p className="alert error">{error}</p>}
      {notes.length > 0 && <ul className="alert info">{notes.map((n) => <li key={n}>{n}</li>)}</ul>}

      <div className="home-tools">
        {editing && <span className="muted small">Use as setas para mudar a ordem. O olho esconde ou mostra a seção.</span>}
        <button className={`btn small-btn${editing ? " btn-primary" : ""}`} onClick={() => setEditing((on) => !on)} disabled={!layout}>
          <IconSliders /> {editing ? "Concluir" : "Organizar o Início"}
        </button>
      </div>

      {layout?.homeOrder.map((id, index) => {
        const hidden = layout.homeHidden.includes(id);
        if (!editing && hidden) return null;
        return (
          <section key={id} className={editing ? `home-edit${hidden ? " is-hidden" : ""}` : undefined}>
            {editing && (
              <div className="home-edit-bar">
                <strong>{SECTION_NAME[id]}{hidden ? " (escondida)" : ""}</strong>
                <button className="btn small-btn" onClick={() => move(index, -1)} disabled={index === 0} aria-label={`Subir ${SECTION_NAME[id]}`}>↑</button>
                <button className="btn small-btn" onClick={() => move(index, 1)} disabled={index === layout.homeOrder.length - 1} aria-label={`Descer ${SECTION_NAME[id]}`}>↓</button>
                <button className="btn small-btn" onClick={() => toggle(id)}>{hidden ? "Mostrar" : "Esconder"}</button>
              </div>
            )}
            {!hidden && sections[id]}
          </section>
        );
      })}
    </section>
  );
}

const SECTION_NAME: Record<HomeSection, string> = {
  stats: "Resumo",
  news: "Novidades",
  recent: "Continue jogando",
  servers: "Servidores mais jogados",
};

function Stat({ icon, value, label }: { icon: ReactNode; value: string; label: string }) {
  return (
    <div className="stat">
      <span className="stat-icon">{icon}</span>
      <div><strong>{value}</strong><small>{label}</small></div>
    </div>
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
      onAdded(await api.addServer(name.trim(), address.trim()));
      setName("");
      setAddress("");
      setOpen(false);
      onError(null);
    } catch (e) {
      onError(errorText(e));
    }
  }

  if (!open) {
    return <button className="server-add" onClick={() => setOpen(true)}><IconPlus /> Adicionar servidor</button>;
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
