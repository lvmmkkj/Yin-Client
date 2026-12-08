import { useEffect, useState } from "react";
import { api, type InstalledModView, type InstanceView, type ModHit } from "../bridge";
import { errorText } from "../util";
import { IconBox } from "../components/Icons";

/** Mods de uma instância, pelo Modrinth. Exige Fabric ou Forge instalado na instância. */
export function ModsPage({ instanceId, onBack }: { instanceId: string; onBack: () => void }) {
  const [instance, setInstance] = useState<InstanceView | null>(null);
  const [installed, setInstalled] = useState<InstalledModView[]>([]);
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
          <div className="inline" style={{ justifyContent: "center", gap: 10 }}>
            <button className="btn btn-primary" onClick={() => void installLoader("fabric")} disabled={busy !== null}>
              {busy === "fabric" ? "Instalando Fabric…" : "Instalar Fabric"}
            </button>
            <button className="btn" onClick={() => void installLoader("forge")} disabled={busy !== null}>
              {busy === "forge" ? "Instalando Forge…" : "Instalar Forge"}
            </button>
          </div>
        </div>
      ) : (
        <>
          <ModSearch instanceId={instanceId} installedIds={installed.map((m) => m.projectId)} onInstalled={setInstalled} onError={setError} />

          <h2 className="section-title">Instalados ({installed.length})</h2>
          {installed.length === 0 && <p className="muted">Nenhum mod instalado por aqui ainda.</p>}
          <ul className="list">
            {installed.map((m) => (
              <li key={m.projectId} className="row">
                <div className="row-main">
                  <span className="avatar offline" aria-hidden>{m.title.slice(0, 1).toUpperCase()}</span>
                  <div>
                    <strong>{m.title}</strong>
                    <div className="inline small muted" style={{ marginTop: 4 }}>
                      <span>{m.versionNumber}</span>
                      {m.dependency && <span className="chip">dependência</span>}
                    </div>
                  </div>
                </div>
                <button
                  className="btn btn-danger"
                  onClick={() => void api.removeMod(instanceId, m.projectId).then(setInstalled).catch((e: unknown) => setError(errorText(e)))}
                >
                  Remover
                </button>
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  );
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
    <section>
      <div className="toolbar">
        <input
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Buscar mods no Modrinth…"
          aria-label="Buscar mods"
          style={{ flex: 1, minWidth: 240 }}
        />
        {searching && <span className="small muted">Buscando…</span>}
      </div>

      <div className="mod-grid">
        {hits?.map((hit) => {
          const done = installedIds.includes(hit.projectId);
          return (
            <article key={hit.projectId} className="mod-card">
              <div className="mod-icon" aria-hidden>
                {hit.iconUrl ? <img src={hit.iconUrl} alt="" /> : hit.title.slice(0, 1).toUpperCase()}
              </div>
              <div className="mod-body">
                <strong>{hit.title}</strong>
                <span className="small muted">por {hit.author}</span>
                <p className="small">{hit.description}</p>
              </div>
              <button
                className={done ? "btn" : "btn btn-primary"}
                disabled={done || installing !== null}
                onClick={() => void install(hit)}
              >
                {done ? "Instalado" : installing === hit.projectId ? "Instalando…" : "Instalar"}
              </button>
            </article>
          );
        })}
      </div>
      {hits?.length === 0 && <p className="muted">Nenhum mod encontrado para esta versão.</p>}
    </section>
  );
}
