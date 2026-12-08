import { useEffect, useState } from "react";
import { api, type InstalledModView, type InstanceView, type ModHit } from "../bridge";
import { errorText } from "../util";
import { IconBox } from "../components/Icons";

type Tab = "installed" | "search";

/** Mods de uma instância, pelo Modrinth. Exige Fabric ou Forge instalado na instância. */
export function ModsPage({ instanceId, onBack }: { instanceId: string; onBack: () => void }) {
  const [instance, setInstance] = useState<InstanceView | null>(null);
  const [installed, setInstalled] = useState<InstalledModView[]>([]);
  const [tab, setTab] = useState<Tab>("installed");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState<string | null>(null);

  useEffect(() => {
    api.listInstances()
      .then((list) => setInstance(list.find((i) => i.id === instanceId) ?? null))
      .catch((e: unknown) => setError(errorText(e)));
    api.installedMods(instanceId).then(setInstalled).catch((e: unknown) => setError(errorText(e)));
  }, [instanceId]);

  async function installLoader(kind: "fabric" | "forge"): Promise<void> {
    setBusy(kind);
    setError(null);
    try {
      setInstance(kind === "fabric" ? await api.installFabric(instanceId) : await api.installForge(instanceId));
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusy(null);
    }
  }

  if (!instance) {
    return (
      <section className="page narrow">
        <button className="link small" onClick={onBack}>← Voltar para instâncias</button>
        {error ? <p className="alert error">{error}</p> : <p className="muted">Carregando…</p>}
      </section>
    );
  }

  const hasFabric = Boolean(instance.fabricLoaderVersion);
  const hasForge = Boolean(instance.forgeVersionId);
  const hasLoader = hasFabric || hasForge;
  const loaderLabel = hasFabric ? `Fabric ${instance.fabricLoaderVersion}` : hasForge ? "Forge" : "sem loader de mods";
  const enabledCount = installed.filter((m) => m.enabled !== false).length;

  return (
    <section className="page">
      <button className="link small" onClick={onBack}>← Voltar para instâncias</button>
      <header className="page-head" style={{ marginTop: 10 }}>
        <div>
          <h1>Mods · {instance.name}</h1>
          <p>Minecraft {instance.minecraftVersion} · {loaderLabel}</p>
        </div>
      </header>

      {error && <p className="alert error">{error}</p>}

      {!hasLoader ? (
        <div className="empty">
          <div className="empty-icon"><IconBox /></div>
          <h2>Instale um loader para usar mods</h2>
          <p>Fabric ou Forge carregam os mods do Modrinth. Ficam só nesta instância e não mudam o Minecraft oficial.</p>
          <div className="loader-picker">
            <button className="choice" onClick={() => void installLoader("fabric")} disabled={busy !== null}>
              <span className="choice-badge">F</span>
              <strong>{busy === "fabric" ? "Instalando Fabric…" : "Instalar Fabric"}</strong>
              <span className="small muted">Leve e rápido. Versões a partir do 1.14.</span>
            </button>
            <button className="choice" onClick={() => void installLoader("forge")} disabled={busy !== null}>
              <span className="choice-badge">Fo</span>
              <strong>{busy === "forge" ? "Instalando Forge…" : "Instalar Forge"}</strong>
              <span className="small muted">Clássico, com a maior biblioteca de mods.</span>
            </button>
          </div>
        </div>
      ) : (
        <>
          <div className="mods-tabs" role="tablist">
            <button role="tab" aria-selected={tab === "installed"} className={tab === "installed" ? "active" : ""} onClick={() => setTab("installed")}>
              Instalados <span className="count">{installed.length}</span>
            </button>
            <button role="tab" aria-selected={tab === "search"} className={tab === "search" ? "active" : ""} onClick={() => setTab("search")}>
              Buscar no Modrinth
            </button>
          </div>

          {tab === "installed" ? (
            <InstalledList
              instanceId={instanceId}
              mods={installed}
              enabledCount={enabledCount}
              onChanged={setInstalled}
              onError={setError}
              onSearch={() => setTab("search")}
            />
          ) : (
            <ModSearch
              instanceId={instanceId}
              installedIds={installed.map((m) => m.projectId)}
              onInstalled={setInstalled}
              onError={setError}
            />
          )}
        </>
      )}
    </section>
  );
}

/** Ícone do mod: a imagem do Modrinth, ou a inicial se não houver ou se falhar ao carregar. */
function ModIcon({ url, title }: { url?: string | null; title: string }) {
  const [failed, setFailed] = useState(false);
  return (
    <div className="mod-icon" aria-hidden>
      {url && !failed ? <img src={url} alt="" loading="lazy" onError={() => setFailed(true)} /> : title.slice(0, 1).toUpperCase()}
    </div>
  );
}

function InstalledList({
  instanceId,
  mods,
  enabledCount,
  onChanged,
  onError,
  onSearch,
}: {
  instanceId: string;
  mods: InstalledModView[];
  enabledCount: number;
  onChanged: (list: InstalledModView[]) => void;
  onError: (message: string | null) => void;
  onSearch: () => void;
}) {
  const [pending, setPending] = useState<string | null>(null);

  async function run(projectId: string, action: () => Promise<InstalledModView[]>): Promise<void> {
    setPending(projectId);
    onError(null);
    try {
      onChanged(await action());
    } catch (e) {
      onError(errorText(e));
    } finally {
      setPending(null);
    }
  }

  if (mods.length === 0) {
    return (
      <div className="empty" style={{ marginTop: 16 }}>
        <div className="empty-icon"><IconBox /></div>
        <h2>Nenhum mod instalado</h2>
        <p>Busque mods no Modrinth e instale na instância. Eles aparecem aqui para você ativar, desativar ou remover.</p>
        <button className="btn btn-primary" onClick={onSearch}>Buscar mods</button>
      </div>
    );
  }

  return (
    <section style={{ marginTop: 14 }}>
      <p className="muted small" style={{ marginBottom: 8 }}>{enabledCount} de {mods.length} ativos. Mods desativados ficam na pasta, mas não entram no jogo.</p>
      <ul className="mod-list">
        {mods.map((m) => {
          const off = m.enabled === false;
          return (
            <li key={m.projectId} className={`mod-row${off ? " is-off" : ""}`}>
              <ModIcon url={m.iconUrl} title={m.title} />
              <div className="mod-row-main">
                <strong>{m.title}</strong>
                <div className="inline small muted" style={{ marginTop: 4, gap: 6 }}>
                  <span>versão {m.versionNumber}</span>
                  {m.dependency && <span className="chip">dependência</span>}
                  {off && <span className="chip chip-off">desativado</span>}
                </div>
              </div>
              <div className="mod-row-actions">
                <button
                  className="btn"
                  disabled={pending !== null}
                  onClick={() => void run(m.projectId, () => api.setModEnabled(instanceId, m.projectId, off))}
                >
                  {off ? "Ativar" : "Desativar"}
                </button>
                <button
                  className="btn btn-danger"
                  disabled={pending !== null}
                  onClick={() => void run(m.projectId, () => api.removeMod(instanceId, m.projectId))}
                >
                  Remover
                </button>
              </div>
            </li>
          );
        })}
      </ul>
    </section>
  );
}

function formatDownloads(n: number): string {
  return new Intl.NumberFormat("pt-BR", { notation: "compact", maximumFractionDigits: 1 }).format(n);
}

function ModSearch({
  instanceId,
  installedIds,
  onInstalled,
  onError,
}: {
  instanceId: string;
  installedIds: string[];
  onInstalled: (list: InstalledModView[]) => void;
  onError: (message: string | null) => void;
}) {
  const [query, setQuery] = useState("");
  const [hits, setHits] = useState<ModHit[] | null>(null);
  const [searching, setSearching] = useState(false);
  const [installing, setInstalling] = useState<string | null>(null);

  useEffect(() => {
    // Lista inicial: os mods mais baixados para a versão. Refaz a busca a cada pausa na digitação.
    let cancelled = false;
    const timer = setTimeout(() => {
      setSearching(true);
      api.searchMods(instanceId, query)
        .then((list) => { if (!cancelled) setHits(list); })
        .catch((e: unknown) => { if (!cancelled) onError(errorText(e)); })
        .finally(() => { if (!cancelled) setSearching(false); });
    }, 350);
    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [query, instanceId, onError]);

  async function install(hit: ModHit): Promise<void> {
    setInstalling(hit.projectId);
    onError(null);
    try {
      onInstalled(await api.installMod(instanceId, hit.projectId));
    } catch (e) {
      onError(errorText(e));
    } finally {
      setInstalling(null);
    }
  }

  return (
    <section style={{ marginTop: 14 }}>
      <div className="mod-search">
        <input
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Buscar por nome, por exemplo: Sodium, JEI, Xaero…"
          aria-label="Buscar mods"
        />
        <span className="small muted">{searching ? "Buscando…" : hits ? `${hits.length} resultados` : ""}</span>
      </div>

      <div className="mod-grid">
        {hits?.map((hit) => {
          const done = installedIds.includes(hit.projectId);
          return (
            <article key={hit.projectId} className="mod-card">
              <div className="mod-card-top">
                <ModIcon url={hit.iconUrl} title={hit.title} />
                <div className="mod-card-title">
                  <strong>{hit.title}</strong>
                  <span className="small muted">por {hit.author}</span>
                </div>
              </div>
              <p className="small mod-desc">{hit.description}</p>
              <div className="mod-card-foot">
                <span className="small muted">{formatDownloads(hit.downloads)} downloads</span>
                <button
                  className={done ? "btn" : "btn btn-primary"}
                  disabled={done || installing !== null}
                  onClick={() => void install(hit)}
                >
                  {done ? "Instalado" : installing === hit.projectId ? "Instalando…" : "Instalar"}
                </button>
              </div>
            </article>
          );
        })}
      </div>
      {hits?.length === 0 && <p className="muted">Nenhum mod encontrado para esta versão.</p>}
    </section>
  );
}
