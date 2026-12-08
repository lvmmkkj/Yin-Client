import { useEffect, useState, type ReactNode } from "react";
import { api, type AccountView, type InstanceView, type ReleaseItem, type ServerView, type YinStatusView } from "../bridge";
import { errorText, formatLastPlayed, formatPlaytime, LOADER_LABEL, versionHue } from "../util";
import type { Page } from "../App";
import { SceneArt } from "../components/Art";
import { IconClock, IconDownload, IconLayers, IconPlay, IconPlus, IconServer, IconShirt, IconTrash } from "../components/Icons";
import { SkinViewer, useSkin } from "../skin/SkinViewer";
import shotMenu from "../assets/menu.jpg";
import shotHud from "../assets/hud.jpg";
import shotCosmetics from "../assets/cosmeticos.jpg";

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
  const [instanceId, setInstanceId] = useState("");
  const [accountUuid, setAccountUuid] = useState("");
  const [busy, setBusy] = useState(false);
  const [notes, setNotes] = useState<string[]>([]);
  const [error, setError] = useState<string | null>(null);
  const skin = useSkin(accountUuid);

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
  }, []);

  async function play(id = instanceId, serverId?: string): Promise<void> {
    setBusy(true);
    setError(null);
    setNotes([]);
    try {
      setNotes((await api.play(id, accountUuid, serverId)).notes);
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
  const account = accounts?.find((a) => a.uuid === accountUuid);
  const minutes = instances?.reduce((sum, i) => sum + i.playtimeMinutes, 0) ?? 0;
  const clientVersion = yin && yin.kind !== "unavailable" ? yin.version : release?.version ?? "—";

  return (
    <section className="page">
      <header className="hero">
        <SceneArt seed={11} hue={255} />
        <div className="hero-main">
          <p className="eyebrow">Yin Client</p>
          <h1>{account ? `Bora jogar, ${account.username}?` : "Bora jogar?"}</h1>
          <p className="hero-text">Escolha a instância e a conta. O launcher baixa o que falta e prepara o Java.</p>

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
                <IconPlay /> {busy ? "PREPARANDO…" : "JOGAR"}
              </button>
            </div>
          )}
        </div>
        <div className="hero-skin">
          <SkinViewer skin={skin} label="Seu personagem" />
          <button className="btn small-btn" onClick={() => onNavigate("cosmetics")}><IconShirt /> Cosméticos</button>
        </div>
      </header>

      {error && <p className="alert error">{error}</p>}
      {notes.length > 0 && <ul className="alert info">{notes.map((n) => <li key={n}>{n}</li>)}</ul>}

      <div className="stats">
        <Stat icon={<IconClock />} value={formatPlaytime(minutes)} label="jogados pelo launcher" />
        <Stat icon={<IconLayers />} value={String(instances?.length ?? "—")} label="instâncias" />
        <Stat icon={<IconServer />} value={String(servers.length)} label="servidores salvos" />
        <Stat icon={<IconDownload />} value={clientVersion} label={selected ? `client para ${selected.minecraftVersion}` : "versão do client"} />
      </div>

      <div className="features">
        <button className="feature wide" onClick={() => onNavigate("news")}>
          <img src={shotMenu} alt="" loading="lazy" />
          <span><small>Novidades</small><strong>{release?.title ?? "Veja o que mudou"}</strong></span>
        </button>
        <button className="feature" onClick={() => onNavigate("cosmetics")}>
          <img src={shotCosmetics} alt="" loading="lazy" />
          <span><small>Cosméticos</small><strong>Monte o seu visual</strong></span>
        </button>
        <button className="feature" onClick={() => onNavigate("instances")}>
          <img src={shotHud} alt="" loading="lazy" />
          <span><small>HUD e módulos</small><strong>Suas instâncias</strong></span>
        </button>
      </div>

      {instances && instances.length > 0 && (
        <section>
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
                <button className="btn btn-primary" onClick={() => void play(i.id)} disabled={busy || !accountUuid} aria-label={`Jogar ${i.name}`}><IconPlay /></button>
              </article>
            ))}
          </div>
        </section>
      )}

      <section>
        <div className="section-head">
          <h2>Servidores mais jogados</h2>
          <span className="small muted">Os 5 que você mais entra pelo launcher</span>
        </div>
        <div className="server-grid">
          {topServers(servers).map((s) => (
            <article key={s.id} className="server-card">
              <div className="server-art" aria-hidden><IconServer /></div>
              <div className="server-body">
                <strong>{s.name}</strong>
                <span className="small muted mono">{s.host}:{s.port}</span>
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
          ))}
          <AddServer onAdded={(server) => setServers((list) => [...list, server])} onError={setError} />
        </div>
      </section>
    </section>
  );
}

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
