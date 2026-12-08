import { useEffect, useState } from "react";
import { api, type LoaderId } from "../bridge";
import { errorText } from "../util";
import { Modal } from "../components/Modal";

type Step = "type" | "loader";

const LOADERS: Array<{ id: LoaderId; name: string; badge: string; hint: string }> = [
  { id: "fabric", name: "Fabric", badge: "F", hint: "Leve e rápido, com muitos mods no Modrinth." },
  { id: "forge", name: "Forge", badge: "Fo", hint: "O loader clássico, com a maior biblioteca de mods." },
  { id: "neoforge", name: "NeoForge", badge: "Ne", hint: "Sucessor do Forge para versões novas (1.20.2 em diante)." },
  { id: "quilt", name: "Quilt", badge: "Q", hint: "Parecido com o Fabric, com mods próprios." },
];

const LOADER_NAME: Record<LoaderId, string> = { fabric: "Fabric", forge: "Forge", neoforge: "NeoForge", quilt: "Quilt" };

export function NewInstancePage({ onCreated }: { onCreated: () => void }) {
  const [versions, setVersions] = useState<string[]>([]);
  const [name, setName] = useState("");
  const [version, setVersion] = useState("1.8.9");
  const [busy, setBusy] = useState(false);
  const [progress, setProgress] = useState<string | null>(null);
  const [dialog, setDialog] = useState<Step | null>(null);
  const [loader, setLoader] = useState<LoaderId | null>(null);
  const [loaderVersions, setLoaderVersions] = useState<string[] | null>(null);
  const [chosenVersion, setChosenVersion] = useState("");
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api.availableVersions().then((list) => {
      setVersions(list);
      setVersion((current) => (list.includes(current) ? current : list[0] ?? ""));
    }).catch((e: unknown) => setError(errorText(e)));
  }, []);

  // Ao escolher um loader, busca as versões dele para o Minecraft escolhido.
  useEffect(() => {
    if (!loader) return;
    let cancelled = false;
    setLoaderVersions(null);
    setChosenVersion("");
    api.listLoaderVersions(loader, version)
      .then((list) => {
        if (cancelled) return;
        setLoaderVersions(list.versions);
        setChosenVersion(list.recommended ?? list.versions[0] ?? "");
      })
      .catch((e: unknown) => { if (!cancelled) setError(errorText(e)); });
    return () => { cancelled = true; };
  }, [loader, version]);

  /** Valida o nome e abre a escolha do tipo. A criação acontece na escolha. */
  function review(): void {
    if (!name.trim()) {
      setError("Dê um nome para a instância.");
      return;
    }
    setError(null);
    setLoader(null);
    setDialog("type");
  }

  /** Cria a instância. Sem loader é Yin Client puro; com loader, instala o escolhido na versão escolhida. */
  async function create(kind: LoaderId | null): Promise<void> {
    setBusy(true);
    setError(null);
    let createdId: string | null = null;
    try {
      setProgress("Criando a instância…");
      const instance = await api.createInstance(name.trim(), version);
      createdId = instance.id;
      if (kind) {
        setProgress(`Instalando ${LOADER_NAME[kind]} ${chosenVersion}. Pode levar alguns minutos.`);
        const install = {
          fabric: () => api.installFabric(instance.id, chosenVersion),
          forge: () => api.installForge(instance.id, chosenVersion),
          neoforge: () => api.installNeoForge(instance.id, chosenVersion),
          quilt: () => api.installQuilt(instance.id, chosenVersion),
        }[kind];
        await install();
      }
      setDialog(null);
      onCreated();
    } catch (e) {
      setDialog(null);
      setError(createdId
        ? `${errorText(e)} A instância foi criada; você pode instalar o loader na tela de Mods.`
        : errorText(e));
    } finally {
      setBusy(false);
      setProgress(null);
    }
  }

  return (
    <section className="page narrow">
      <header className="page-head">
        <div>
          <h1>Nova instância</h1>
          <p>Cada instância tem a própria pasta de configs, mods e mundos.</p>
        </div>
      </header>

      <div className="card new-instance-form">
        <label className="field">
          Nome
          <input value={name} maxLength={40} onChange={(e) => setName(e.target.value)} placeholder="Ex.: PvP 1.8.9" autoFocus />
        </label>
        <label className="field">
          Versão do Minecraft
          <select value={version} onChange={(e) => setVersion(e.target.value)}>
            {versions.map((v) => <option key={v} value={v}>{v}</option>)}
          </select>
        </label>
      </div>

      {error && <p className="alert error">{error}</p>}

      <div className="new-instance-actions">
        <button className="btn btn-primary btn-lg" onClick={review} disabled={busy}>
          Criar instância
        </button>
      </div>

      {dialog === "type" && (
        <Modal title="Como você quer jogar?" onClose={() => { if (!busy) setDialog(null); }}>
          <div className="choice-list">
            <button className="choice" disabled={busy} onClick={() => void create(null)}>
              <span className="choice-badge">Y</span>
              <strong>Vanilla</strong>
              <span className="small muted">Só o Yin Client, sem mods externos. Ideal para PvP e para jogar limpo.</span>
            </button>
            <button className="choice" disabled={busy} onClick={() => { setLoader("fabric"); setDialog("loader"); }}>
              <span className="choice-badge">M</span>
              <strong>Com mods</strong>
              <span className="small muted">Escolha o loader e a versão dele. O launcher baixa tudo para o Minecraft {version}.</span>
            </button>
          </div>
          {progress && <p className="alert info">{progress}</p>}
        </Modal>
      )}

      {dialog === "loader" && (
        <Modal title="Qual loader e versão?" onClose={() => { if (!busy) setDialog(null); }}>
          <div className="loader-picker loader-picker-4">
            {LOADERS.map((l) => (
              <button key={l.id} className={`choice${loader === l.id ? " selected" : ""}`} disabled={busy} onClick={() => setLoader(l.id)}>
                <span className="choice-badge">{l.badge}</span>
                <strong>{l.name}</strong>
                <span className="small muted">{l.hint}</span>
              </button>
            ))}
          </div>

          {loader && (
            <div className="loader-version">
              {loaderVersions === null && <p className="muted small">Buscando versões do {LOADER_NAME[loader]}…</p>}
              {loaderVersions !== null && loaderVersions.length === 0 && (
                <p className="alert error">O {LOADER_NAME[loader]} não tem versão para o Minecraft {version}.</p>
              )}
              {loaderVersions !== null && loaderVersions.length > 0 && (
                <label className="field">
                  Versão do {LOADER_NAME[loader]}
                  <select value={chosenVersion} onChange={(e) => setChosenVersion(e.target.value)} disabled={busy}>
                    {loaderVersions.map((v) => <option key={v} value={v}>{v}{v === loaderVersions[0] ? " (mais nova)" : ""}</option>)}
                  </select>
                </label>
              )}
            </div>
          )}

          <div className="modal-footer">
            <button className="btn btn-ghost" onClick={() => setDialog("type")} disabled={busy}>← Voltar</button>
            <button
              className="btn btn-primary"
              onClick={() => loader && void create(loader)}
              disabled={busy || !loader || !chosenVersion}
            >
              {busy ? "Criando…" : loader ? `Criar com ${LOADER_NAME[loader]}` : "Escolha um loader"}
            </button>
          </div>
          {progress && <p className="alert info">{progress}</p>}
        </Modal>
      )}
    </section>
  );
}
