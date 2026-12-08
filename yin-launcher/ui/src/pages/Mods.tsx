import { useEffect, useRef, useState } from "react";
import {
  api,
  type InstalledModView,
  type InstanceView,
  type LoaderId,
  type ModHit,
  type ModSort,
  type ModVersionView,
} from "../bridge";
import { errorText } from "../util";
import { IconBox } from "../components/Icons";
import { Modal } from "../components/Modal";

type Tab = "installed" | "search";

const LOADERS: Array<{ id: LoaderId; name: string; badge: string; hint: string }> = [
  { id: "fabric", name: "Fabric", badge: "F", hint: "Leve e rápido. Versões a partir do 1.14." },
  { id: "forge", name: "Forge", badge: "Fo", hint: "Clássico, com a maior biblioteca de mods, inclusive das versões antigas." },
  { id: "neoforge", name: "NeoForge", badge: "Ne", hint: "Sucessor do Forge para versões novas, a partir do 1.20.2." },
  { id: "quilt", name: "Quilt", badge: "Q", hint: "Parecido com o Fabric, com mods próprios." },
];

const LOADER_NAME: Record<LoaderId, string> = { fabric: "Fabric", forge: "Forge", neoforge: "NeoForge", quilt: "Quilt" };

/** Mods de uma instância, pelo Modrinth. Exige um loader instalado na instância. */
export function ModsPage({ instanceId, onBack }: { instanceId: string; onBack: () => void }) {
  const [instance, setInstance] = useState<InstanceView | null>(null);
  const [installed, setInstalled] = useState<InstalledModView[]>([]);
  const [tab, setTab] = useState<Tab>("installed");
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api.listInstances()
      .then((list) => setInstance(list.find((i) => i.id === instanceId) ?? null))
      .catch((e: unknown) => setError(errorText(e)));
    api.installedMods(instanceId).then(setInstalled).catch((e: unknown) => setError(errorText(e)));
  }, [instanceId]);

  if (!instance) {
    return (
      <section className="page narrow">
        <button className="link small" onClick={onBack}>← Voltar para instâncias</button>
        {error ? <p className="alert error">{error}</p> : <p className="muted">Carregando…</p>}
      </section>
    );
  }

  const loader = instanceLoader(instance);
  const loaderLabel = loader ? `${LOADER_NAME[loader]}${loaderVersionOf(instance)}` : "sem loader de mods";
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

      {!loader ? (
        <LoaderInstaller instance={instance} onInstalled={setInstance} onError={setError} />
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
              instance={instance}
              loader={loader}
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

function instanceLoader(instance: InstanceView): LoaderId | null {
  if (instance.fabricLoaderVersion) return "fabric";
  if (instance.quiltLoaderVersion) return "quilt";
  if (instance.neoforgeVersionId) return "neoforge";
  if (instance.forgeVersionId) return "forge";
  return null;
}

function loaderVersionOf(instance: InstanceView): string {
  const v = instance.fabricLoaderVersion ?? instance.quiltLoaderVersion;
  return v ? ` ${v}` : "";
}

/** Escolha do loader e da versão dele, para instalar numa instância sem loader. */
function LoaderInstaller({
  instance,
  onInstalled,
  onError,
}: {
  instance: InstanceView;
  onInstalled: (instance: InstanceView) => void;
  onError: (message: string | null) => void;
}) {
  const [picked, setPicked] = useState<LoaderId | null>(null);
  const [versions, setVersions] = useState<string[] | null>(null);
  const [chosen, setChosen] = useState("");
  const [busy, setBusy] = useState(false);
  const [progress, setProgress] = useState<string | null>(null);

  useEffect(() => {
    if (!picked) return;
    let cancelled = false;
    setVersions(null);
    setChosen("");
    api.listLoaderVersions(picked, instance.minecraftVersion)
      .then((list) => {
        if (cancelled) return;
        setVersions(list.versions);
        setChosen(list.recommended ?? list.versions[0] ?? "");
      })
      .catch((e: unknown) => { if (!cancelled) onError(errorText(e)); });
    return () => { cancelled = true; };
  }, [picked, instance.minecraftVersion, onError]);

  async function install(): Promise<void> {
    if (!picked || !chosen) return;
    setBusy(true);
    onError(null);
    setProgress(`Instalando ${LOADER_NAME[picked]} ${chosen}… isso pode levar alguns minutos.`);
    try {
      const updated = picked === "fabric"
        ? await api.installFabric(instance.id, chosen)
        : picked === "forge"
          ? await api.installForge(instance.id, chosen)
          : picked === "neoforge"
            ? await api.installNeoForge(instance.id, chosen)
            : await api.installQuilt(instance.id, chosen);
      onInstalled(updated);
    } catch (e) {
      onError(errorText(e));
    } finally {
      setBusy(false);
      setProgress(null);
    }
  }

  return (
    <div className="empty loader-empty">
      <div className="empty-icon"><IconBox /></div>
      <h2>Escolha um loader de mods</h2>
      <p>Os mods do Modrinth precisam de um loader. Ele fica só nesta instância e não muda o Minecraft oficial.</p>

      <div className="loader-picker">
        {LOADERS.map((l) => (
          <button
            key={l.id}
            className={`choice${picked === l.id ? " selected" : ""}`}
            disabled={busy}
            onClick={() => setPicked(l.id)}
          >
            <span className="choice-badge">{l.badge}</span>
            <strong>{l.name}</strong>
            <span className="small muted">{l.hint}</span>
          </button>
        ))}
      </div>

      {picked && (
        <div className="loader-version">
          {versions === null && <p className="muted small">Buscando versões do {LOADER_NAME[picked]}…</p>}
          {versions !== null && versions.length === 0 && (
            <p className="alert error">O {LOADER_NAME[picked]} não tem versão para o Minecraft {instance.minecraftVersion}.</p>
          )}
          {versions !== null && versions.length > 0 && (
            <>
              <label className="field">
                Versão do {LOADER_NAME[picked]}
                <select value={chosen} onChange={(e) => setChosen(e.target.value)} disabled={busy}>
                  {versions.map((v) => <option key={v} value={v}>{v}{v === versions[0] ? " (mais nova)" : ""}</option>)}
                </select>
              </label>
              <button className="btn btn-primary btn-lg" onClick={() => void install()} disabled={busy || !chosen}>
                {busy ? "Instalando…" : `Instalar ${LOADER_NAME[picked]} ${chosen}`}
              </button>
            </>
          )}
        </div>
      )}
      {progress && <p className="alert info">{progress}</p>}
    </div>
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

const SORT_OPTIONS: Array<{ value: ModSort; label: string }> = [
  { value: "relevance", label: "Relevância" },
  { value: "downloads", label: "Mais baixados" },
  { value: "follows", label: "Mais seguidos" },
  { value: "updated", label: "Atualizados" },
  { value: "newest", label: "Mais novos" },
];

const CATEGORY_OPTIONS: Array<{ value: string; label: string }> = [
  { value: "", label: "Todas as categorias" },
  { value: "optimization", label: "Otimização" },
  { value: "adventure", label: "Aventura" },
  { value: "technology", label: "Tecnologia" },
  { value: "magic", label: "Magia" },
  { value: "utility", label: "Utilidade" },
  { value: "decoration", label: "Decoração" },
  { value: "worldgen", label: "Geração de mundo" },
  { value: "mobs", label: "Criaturas" },
  { value: "equipment", label: "Equipamentos" },
  { value: "library", label: "Bibliotecas" },
  { value: "cursed", label: "Diversão" },
];

const GAME_VERSIONS = ["1.21.4", "1.21.1", "1.21", "1.20.4", "1.20.1", "1.19.4", "1.18.2", "1.16.5", "1.12.2", "1.8.9"];

function formatCount(n: number): string {
  return new Intl.NumberFormat("pt-BR", { notation: "compact", maximumFractionDigits: 1 }).format(n);
}

/** Números de página para a paginação: a atual e vizinhas, com as pontas sempre visíveis. */
function pageWindow(current: number, total: number): Array<number | "…"> {
  const pages = new Set<number>([1, total, current - 1, current, current + 1]);
  const sorted = [...pages].filter((p) => p >= 1 && p <= total).sort((a, b) => a - b);
  const out: Array<number | "…"> = [];
  sorted.forEach((p, i) => {
    if (i > 0 && p - (sorted[i - 1] ?? p) > 1) out.push("…");
    out.push(p);
  });
  return out;
}

function ModSearch({
  instance,
  loader,
  installedIds,
  onInstalled,
  onError,
}: {
  instance: InstanceView;
  loader: LoaderId;
  installedIds: string[];
  onInstalled: (list: InstalledModView[]) => void;
  onError: (message: string | null) => void;
}) {
  const [query, setQuery] = useState("");
  const [gameVersion, setGameVersion] = useState(instance.minecraftVersion);
  const [modLoader, setModLoader] = useState<string>(loader);
  const [category, setCategory] = useState("");
  const [sort, setSort] = useState<ModSort>("relevance");
  const [page, setPage] = useState(1);
  const [hits, setHits] = useState<ModHit[] | null>(null);
  const [totalHits, setTotalHits] = useState(0);
  const [pageSize, setPageSize] = useState(20);
  const [searching, setSearching] = useState(false);
  const [installing, setInstalling] = useState<string | null>(null);
  const [versionsOf, setVersionsOf] = useState<ModHit | null>(null);
  const requestId = useRef(0);

  // Qualquer filtro muda: volta para a primeira página.
  useEffect(() => { setPage(1); }, [query, gameVersion, modLoader, category, sort]);

  useEffect(() => {
    // Pausa curta na digitação antes de buscar; respostas antigas são descartadas.
    const id = ++requestId.current;
    const timer = setTimeout(() => {
      setSearching(true);
      api.searchMods(instance.id, { query, gameVersion, loader: modLoader, category: category || undefined, sort, page })
        .then((result) => {
          if (id !== requestId.current) return;
          setHits(result.hits);
          setTotalHits(result.totalHits);
          setPageSize(result.pageSize);
        })
        .catch((e: unknown) => { if (id === requestId.current) onError(errorText(e)); })
        .finally(() => { if (id === requestId.current) setSearching(false); });
    }, 300);
    return () => clearTimeout(timer);
  }, [instance.id, query, gameVersion, modLoader, category, sort, page, onError]);

  const totalPages = Math.max(1, Math.ceil(totalHits / pageSize));

  async function install(hit: ModHit, versionId?: string): Promise<void> {
    setInstalling(hit.projectId);
    onError(null);
    try {
      onInstalled(await api.installMod(instance.id, hit.projectId, versionId));
      setVersionsOf(null);
    } catch (e) {
      onError(errorText(e));
    } finally {
      setInstalling(null);
    }
  }

  return (
    <section style={{ marginTop: 14 }}>
      <div className="mod-filters">
        <input
          className="mod-filter-search"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Buscar por nome, por exemplo: Sodium, JEI, Xaero…"
          aria-label="Buscar mods"
        />
        <select value={gameVersion} onChange={(e) => setGameVersion(e.target.value)} aria-label="Versão do Minecraft">
          <option value="">Qualquer versão</option>
          {[...new Set([instance.minecraftVersion, ...GAME_VERSIONS])].map((v) => <option key={v} value={v}>Minecraft {v}</option>)}
        </select>
        <select value={modLoader} onChange={(e) => setModLoader(e.target.value)} aria-label="Loader">
          <option value="">Qualquer loader</option>
          {LOADERS.map((l) => <option key={l.id} value={l.id}>{l.name}</option>)}
        </select>
        <select value={category} onChange={(e) => setCategory(e.target.value)} aria-label="Categoria">
          {CATEGORY_OPTIONS.map((c) => <option key={c.value} value={c.value}>{c.label}</option>)}
        </select>
        <select value={sort} onChange={(e) => setSort(e.target.value as ModSort)} aria-label="Ordenar por">
          {SORT_OPTIONS.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}
        </select>
      </div>

      <div className="mod-results-head small muted">
        <span>{searching ? "Buscando…" : `${formatCount(totalHits)} mods encontrados`}</span>
        <span>Página {page} de {totalPages}</span>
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
                <span className="small muted">{formatCount(hit.downloads)} downloads</span>
                <div className="inline" style={{ gap: 6 }}>
                  <button className="btn btn-ghost small-btn" onClick={() => setVersionsOf(hit)} disabled={installing !== null}>Versões</button>
                  <button
                    className={done ? "btn" : "btn btn-primary"}
                    disabled={done || installing !== null}
                    onClick={() => void install(hit)}
                  >
                    {done ? "Instalado" : installing === hit.projectId ? "Instalando…" : "Instalar"}
                  </button>
                </div>
              </div>
            </article>
          );
        })}
      </div>
      {hits?.length === 0 && <p className="muted" style={{ padding: "18px 4px" }}>Nenhum mod com esses filtros. Tente outra busca ou mude os filtros.</p>}

      {totalPages > 1 && (
        <nav className="pager" aria-label="Páginas de mods">
          <button className="btn" onClick={() => setPage(1)} disabled={page <= 1 || searching}>«</button>
          <button className="btn" onClick={() => setPage((p) => Math.max(1, p - 1))} disabled={page <= 1 || searching}>‹ Anterior</button>
          {pageWindow(page, totalPages).map((p, i) =>
            p === "…" ? (
              <span key={`gap-${i}`} className="pager-gap">…</span>
            ) : (
              <button key={p} className={`pager-num${p === page ? " active" : ""}`} onClick={() => setPage(p)} disabled={searching} aria-current={p === page ? "page" : undefined}>
                {p}
              </button>
            ),
          )}
          <button className="btn" onClick={() => setPage((p) => Math.min(totalPages, p + 1))} disabled={page >= totalPages || searching}>Próxima ›</button>
          <button className="btn" onClick={() => setPage(totalPages)} disabled={page >= totalPages || searching}>»</button>
        </nav>
      )}

      {versionsOf && (
        <VersionsDialog
          instanceId={instance.id}
          hit={versionsOf}
          installing={installing === versionsOf.projectId}
          onClose={() => setVersionsOf(null)}
          onInstall={(versionId) => void install(versionsOf, versionId)}
        />
      )}
    </section>
  );
}

/** Lista as versões de um mod compatíveis com a instância, para instalar a que o jogador quiser. */
function VersionsDialog({
  instanceId,
  hit,
  installing,
  onClose,
  onInstall,
}: {
  instanceId: string;
  hit: ModHit;
  installing: boolean;
  onClose: () => void;
  onInstall: (versionId: string) => void;
}) {
  const [versions, setVersions] = useState<ModVersionView[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api.modVersions(instanceId, hit.projectId).then(setVersions).catch((e: unknown) => setError(errorText(e)));
  }, [instanceId, hit.projectId]);

  return (
    <Modal title={`Versões de ${hit.title}`} onClose={() => { if (!installing) onClose(); }}>
      {error && <p className="alert error">{error}</p>}
      {!versions && !error && <p className="muted">Buscando versões compatíveis…</p>}
      {versions?.length === 0 && <p className="muted">Nenhuma versão compatível com esta instância.</p>}
      <ul className="version-list">
        {versions?.map((v) => (
          <li key={v.id} className="version-row">
            <div>
              <strong>{v.name || v.versionNumber}</strong>
              <div className="inline small muted" style={{ gap: 6, marginTop: 4 }}>
                <span>{v.versionNumber}</span>
                {v.versionType !== "release" && <span className="chip">{v.versionType}</span>}
                {v.datePublished && <span>{new Date(v.datePublished).toLocaleDateString("pt-BR")}</span>}
              </div>
            </div>
            <button className="btn btn-primary" onClick={() => onInstall(v.id)} disabled={installing}>
              {installing ? "Instalando…" : "Instalar esta"}
            </button>
          </li>
        ))}
      </ul>
    </Modal>
  );
}
