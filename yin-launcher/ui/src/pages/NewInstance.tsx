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
      <h1>Nova instância</h1>
      <p className="muted">Cada instância tem a própria pasta de mods, configs e mundos.</p>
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
      {error && <p className="alert error">{error}</p>}
      <button className="play" onClick={() => void create()} disabled={busy}>
        {busy ? "Criando…" : "Criar instância"}
      </button>
    </section>
  );
}
