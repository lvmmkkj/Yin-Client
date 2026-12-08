import { useEffect, useState } from "react";
import { api } from "../bridge";
import { errorText } from "../util";
import { Modal } from "../components/Modal";

type Loader = "fabric" | "forge";
type Step = "type" | "loader";

/** Fabric só existe a partir do 1.14. Versões mais antigas usam só o Forge. */
function fabricSupports(version: string): boolean {
  const [major = 0, minor = 0] = version.split(".").map((n) => Number(n));
  return major > 1 || (major === 1 && minor >= 14);
}

export function NewInstancePage({ onCreated }: { onCreated: () => void }) {
  const [versions, setVersions] = useState<string[]>([]);
  const [name, setName] = useState("");
  const [version, setVersion] = useState("1.8.9");
  const [busy, setBusy] = useState(false);
  const [progress, setProgress] = useState<string | null>(null);
  const [dialog, setDialog] = useState<Step | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api.availableVersions().then((list) => {
      setVersions(list);
      setVersion((current) => (list.includes(current) ? current : list[0] ?? ""));
    }).catch((e: unknown) => setError(errorText(e)));
  }, []);

  /** Valida o nome e abre a escolha do tipo. A criação acontece na escolha. */
  function review(): void {
    if (!name.trim()) {
      setError("Dê um nome para a instância.");
      return;
    }
    setError(null);
    setDialog("type");
  }

  /** Cria a instância. Sem loader é Yin Client puro; com loader, instala o escolhido. */
  async function create(loader: Loader | null): Promise<void> {
    setBusy(true);
    setError(null);
    let createdId: string | null = null;
    try {
      setProgress("Criando a instância…");
      const instance = await api.createInstance(name.trim(), version);
      createdId = instance.id;
      if (loader === "fabric") {
        setProgress("Baixando o Fabric para esta versão…");
        await api.installFabric(instance.id);
      } else if (loader === "forge") {
        setProgress("Baixando e instalando o Forge. Pode levar alguns minutos.");
        await api.installForge(instance.id);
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
            <button className="choice" disabled={busy} onClick={() => setDialog("loader")}>
              <span className="choice-badge">M</span>
              <strong>Com mods</strong>
              <span className="small muted">Escolha o loader e o launcher baixa a versão certa para o Minecraft {version}.</span>
            </button>
          </div>
          {progress && <p className="alert info">{progress}</p>}
        </Modal>
      )}

      {dialog === "loader" && (
        <Modal title="Qual loader de mods?" onClose={() => { if (!busy) setDialog(null); }}>
          <div className="choice-list">
            <button className="choice" disabled={busy || !fabricSupports(version)} onClick={() => void create("fabric")}>
              <span className="choice-badge">F</span>
              <strong>Fabric</strong>
              <span className="small muted">
                {fabricSupports(version)
                  ? "Leve e rápido, com muitos mods no Modrinth para esta versão."
                  : `Indisponível para ${version}. O Fabric começa na versão 1.14.`}
              </span>
            </button>
            <button className="choice" disabled={busy} onClick={() => void create("forge")}>
              <span className="choice-badge">Fo</span>
              <strong>Forge</strong>
              <span className="small muted">O loader clássico, com a maior biblioteca de mods, inclusive para versões antigas.</span>
            </button>
          </div>
          <button className="btn btn-ghost" onClick={() => setDialog("type")} disabled={busy}>← Voltar</button>
          {progress && <p className="alert info">{progress}</p>}
        </Modal>
      )}
    </section>
  );
}
