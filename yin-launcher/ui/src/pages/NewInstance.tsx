<<<<<<< HEAD
import { useEffect, useState } from "react";
import { api } from "../bridge";
import { errorText } from "../util";
import { Banner } from "../components/Art";
import { IconBack, IconPlus } from "../components/Icons";
import { YinToggle } from "../components/YinToggle";
import { installLoader, LoaderPicker, LOADER_NAME, type LoaderChoice } from "../components/LoaderPicker";

export function NewInstancePage({ onCreated, onBack }: { onCreated: () => void; onBack: () => void }) {
  const [versions, setVersions] = useState<string[]>([]);
=======
import { useEffect, useMemo, useState } from "react";
import { api, type VersionCatalogEntry } from "../bridge";
import { errorText } from "../util";
import { Banner } from "../components/Art";
import { IconBack, IconPlus } from "../components/Icons";
import { YIN_VERSIONS, YinToggle } from "../components/YinToggle";
import { installLoader, LoaderPicker, LOADER_NAME, type LoaderChoice } from "../components/LoaderPicker";

type VersionFilter = "popular" | "release" | "snapshot" | "old" | "all";

const FILTER_LABELS: Array<{ id: VersionFilter; label: string }> = [
  { id: "popular", label: "Populares" },
  { id: "release", label: "Lançamentos" },
  { id: "snapshot", label: "Snapshots" },
  { id: "old", label: "Antigas" },
  { id: "all", label: "Todas" },
];

export function NewInstancePage({ onCreated, onBack }: { onCreated: () => void; onBack: () => void }) {
  const [catalog, setCatalog] = useState<VersionCatalogEntry[]>([]);
  const [filter, setFilter] = useState<VersionFilter>("popular");
  const [query, setQuery] = useState("");
>>>>>>> 1f79848 (Novas versões adicionadas ao launcher)
  const [name, setName] = useState("");
  const [version, setVersion] = useState("1.8.9");
  const [choice, setChoice] = useState<LoaderChoice>({ loader: null, version: "" });
  const [useYin, setUseYin] = useState(true);
  const [progress, setProgress] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const busy = progress !== null;

  useEffect(() => {
<<<<<<< HEAD
    api.availableVersions().then((list) => {
      setVersions(list);
      setVersion((current) => (list.includes(current) ? current : list[0] ?? ""));
=======
    api.versionCatalog().then((res) => {
      setCatalog(res.versions);
      setVersion((current) => (res.versions.some((v) => v.id === current) ? current : res.versions[0]?.id ?? ""));
>>>>>>> 1f79848 (Novas versões adicionadas ao launcher)
    }).catch((e: unknown) => setError(errorText(e)));
  }, []);

  useEffect(() => {
    api.getSettings().then((s) => setUseYin(s.installYin)).catch(() => undefined);
  }, []);

<<<<<<< HEAD
=======
  const filteredVersions = useMemo(() => {
    const q = query.trim().toLowerCase();
    return catalog.filter((entry) => {
      if (q && !entry.id.toLowerCase().includes(q)) {
        return false;
      }
      if (q && filter === "popular") {
        return true;
      }
      if (filter === "popular") return entry.popular || entry.id in YIN_VERSIONS;
      if (filter === "release") return entry.type === "release";
      if (filter === "snapshot") return entry.type === "snapshot";
      if (filter === "old") return entry.type === "old_beta" || entry.type === "old_alpha";
      return true;
    });
  }, [catalog, filter, query]);

  useEffect(() => {
    if (filteredVersions.length > 0 && !filteredVersions.some((v) => v.id === version)) {
      setVersion(filteredVersions[0]!.id);
    }
  }, [filteredVersions, version]);

>>>>>>> 1f79848 (Novas versões adicionadas ao launcher)
  async function create(): Promise<void> {
    if (!name.trim()) {
      setError("Dê um nome para a instância.");
      return;
    }
<<<<<<< HEAD
=======
    if (!version) {
      setError("Escolha uma versão do Minecraft.");
      return;
    }
>>>>>>> 1f79848 (Novas versões adicionadas ao launcher)
    setError(null);
    let created = false;
    try {
      setProgress("Criando a instância…");
      const instance = await api.createInstance(name.trim(), version, useYin);
      created = true;
      if (choice.loader) {
        setProgress(`Instalando ${LOADER_NAME[choice.loader]} ${choice.version}. Pode levar alguns minutos.`);
        await installLoader(instance.id, choice.loader, choice.version);
      }
      onCreated();
    } catch (e) {
      setError(created ? `${errorText(e)} A instância foi criada; instale o loader em Configurar → Mods.` : errorText(e));
    } finally {
      setProgress(null);
    }
  }

  return (
    <section className="page">
      <button className="link back" onClick={onBack} disabled={busy}><IconBack /> Instâncias</button>
      <Banner title="Nova instância" hue={150} seed={21} />

      <div className="card new-form">
        <div className="form-row">
          <label className="field">
            Nome
            <input value={name} maxLength={40} onChange={(e) => setName(e.target.value)} placeholder="Ex.: PvP 1.8.9" autoFocus disabled={busy} />
          </label>
          <label className="field">
            Versão do Minecraft
<<<<<<< HEAD
            <select value={version} onChange={(e) => setVersion(e.target.value)} disabled={busy}>
              {versions.map((v) => <option key={v} value={v}>{v}</option>)}
=======
            <select value={version} onChange={(e) => setVersion(e.target.value)} disabled={busy || filteredVersions.length === 0}>
              {filteredVersions.length === 0
                ? <option value="">Nenhuma versão encontrada</option>
                : filteredVersions.map((v) => (
                    <option key={v.id} value={v.id}>
                      {v.id}{v.id in YIN_VERSIONS ? " · Yin Client" : v.type === "snapshot" ? " (snapshot)" : v.type === "old_beta" ? " (beta)" : v.type === "old_alpha" ? " (alpha)" : ""}
                    </option>
                  ))}
>>>>>>> 1f79848 (Novas versões adicionadas ao launcher)
            </select>
          </label>
        </div>

<<<<<<< HEAD
=======
        <div className="version-tools">
          <div className="chips-row" role="group" aria-label="Filtrar versões">
            {FILTER_LABELS.map((item) => (
              <button
                key={item.id}
                type="button"
                className={`chip chip-btn${filter === item.id ? " active" : ""}`}
                onClick={() => setFilter(item.id)}
                disabled={busy}
              >
                {item.label}
              </button>
            ))}
          </div>
          <input
            type="search"
            className="version-search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Buscar versão (ex.: 1.12.2, 24w14a)"
            disabled={busy}
          />
        </div>

>>>>>>> 1f79848 (Novas versões adicionadas ao launcher)
        <h2>Como você quer jogar?</h2>
        <LoaderPicker minecraftVersion={version} vanilla disabled={busy} value={choice} onChange={setChoice} />
        <YinToggle version={version} loader={choice.loader ?? "vanilla"} checked={useYin} disabled={busy} onChange={setUseYin} />

        {error && <p className="alert error">{error}</p>}
        {progress && <p className="alert info">{progress}</p>}
        <div className="form-foot">
<<<<<<< HEAD
          <button className="btn btn-primary btn-lg" onClick={() => void create()} disabled={busy}>
=======
          <button className="btn btn-primary btn-lg" onClick={() => void create()} disabled={busy || !version}>
>>>>>>> 1f79848 (Novas versões adicionadas ao launcher)
            <IconPlus /> {busy ? "Criando…" : "Criar instância"}
          </button>
        </div>
      </div>
    </section>
  );
}
