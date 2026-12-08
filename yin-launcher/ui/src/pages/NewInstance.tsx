import { useEffect, useState } from "react";
import { api } from "../bridge";
import { errorText } from "../util";
import { Modal } from "../components/Modal";

type SetupKind = "yin" | "fabric" | "forge";

const SETUP_OPTIONS: Array<{ kind: SetupKind; title: string; text: string }> = [
  { kind: "yin", title: "Yin Client (vanilla)", text: "Minecraft com o Yin-Client e sem mods externos." },
  { kind: "fabric", title: "Fabric", text: "Instala o Fabric Loader da versão escolhida automaticamente. Pronto para mods do Modrinth." },
  { kind: "forge", title: "Forge", text: "Instala o Forge recomendado para a versão automaticamente. Pronto para mods do Modrinth." },
];

export function NewInstancePage({ onCreated }: { onCreated: () => void }) {
  const [versions, setVersions] = useState<string[]>([]);
  const [name, setName] = useState("");
  const [version, setVersion] = useState("1.8.9");
  const [busy, setBusy] = useState(false);
  const [step, setStep] = useState<string | null>(null);
  const [choosing, setChoosing] = useState(false);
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
    setChoosing(true);
  }

  async function create(kind: SetupKind): Promise<void> {
    setBusy(true);
    setError(null);
    let createdId: string | null = null;
    try {
      setStep("Criando a instância…");
      const instance = await api.createInstance(name.trim(), version);
      createdId = instance.id;
      if (kind === "fabric") {
        setStep("Instalando Fabric…");
        await api.installFabric(instance.id);
      } else if (kind === "forge") {
        setStep("Instalando Forge… isso pode levar alguns minutos.");
        await api.installForge(instance.id);
      }
      setChoosing(false);
      onCreated();
    } catch (e) {
      setChoosing(false);
      setError(createdId
        ? `${errorText(e)} A instância foi criada; instale o loader pela tela de Mods.`
        : errorText(e));
    } finally {
      setBusy(false);
      setStep(null);
    }
  }

  return (
    <section className="page narrow">
      <header className="page-head">
        <div>
          <h1>Nova instância</h1>
          <p>Cada instância tem a própria pasta de mods, configs e mundos.</p>
        </div>
      </header>
      <div className="card" style={{ display: "flex", flexDirection: "column", gap: 4 }}>
      <label className="field">
        Nome
        <input value={name} maxLength={40} onChange={(e) => setName(e.target.value)} placeholder="Ex.: PvP 1.8.9" />
      </label>
      <label className="field">
        Versão do Minecraft
        <select value={version} onChange={(e) => setVersion(e.target.value)}>
          {versions.map((v) => <option key={v} value={v}>{v}</option>)}
        </select>
      </label>
      <p className="field-hint">Usa o Minecraft oficial. O Yin-Client é instalado sozinho quando houver build para a versão.</p>
      </div>
      {error && <p className="alert error">{error}</p>}
      <div style={{ marginTop: 16 }}>
        <button className="btn btn-primary btn-lg" onClick={review} disabled={busy}>
          Criar instância
        </button>
      </div>
      {choosing && (
        <Modal title="Que tipo de instância?" onClose={() => { if (!busy) setChoosing(false); }}>
          <div className="choice-list">
            {SETUP_OPTIONS.map((opt) => (
              <button key={opt.kind} className="choice" disabled={busy} onClick={() => void create(opt.kind)}>
                <strong>{opt.title}</strong>
                <span className="small muted">{opt.text}</span>
              </button>
            ))}
          </div>
          {step && <p className="alert info">{step}</p>}
        </Modal>
      )}
    </section>
  );
}
