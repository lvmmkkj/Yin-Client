import { useEffect, useState } from "react";
import { api } from "../bridge";
import { errorText } from "../util";

export function NewInstancePage({ onCreated }: { onCreated: () => void }) {
  const [versions, setVersions] = useState<string[]>([]);
  const [name, setName] = useState("");
  const [version, setVersion] = useState("1.8.9");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api.availableVersions().then((list) => {
      setVersions(list);
      setVersion((current) => (list.includes(current) ? current : list[0] ?? ""));
    }).catch((e: unknown) => setError(errorText(e)));
  }, []);

  async function create(): Promise<void> {
    const trimmed = name.trim();
    if (!trimmed) {
      setError("Dê um nome para a instância.");
      return;
    }
    setBusy(true);
    setError(null);
    try {
      await api.createInstance(trimmed, version);
      onCreated();
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusy(false);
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
        <button className="btn btn-primary btn-lg" onClick={() => void create()} disabled={busy}>
          {busy ? "Criando…" : "Criar instância"}
        </button>
      </div>
    </section>
  );
}
