import { useEffect, useState } from "react";
import { api, type SettingsView } from "../bridge";
import { errorText } from "../util";

type Settings = SettingsView;

/** Aplica o acento na página. Chamado ao carregar e ao salvar. */
export function applyAccent(accent: Settings["accent"]): void {
  document.documentElement.dataset.accent = accent;
}

export function SettingsPage() {
  const [s, setS] = useState<Settings | null>(null);
  const [saved, setSaved] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api.getSettings().then((loaded) => {
      setS(loaded);
      applyAccent(loaded.accent);
    }).catch((e: unknown) => setError(errorText(e)));
  }, []);

  function update<K extends keyof Settings>(key: K, value: Settings[K]): void {
    setS((prev) => (prev ? { ...prev, [key]: value } : prev));
    setSaved(false);
  }

  async function save(): Promise<void> {
    if (!s) {
      return;
    }
    try {
      const stored = await api.saveSettings(s);
      setS(stored);
      applyAccent(stored.accent);
      setSaved(true);
      setError(null);
    } catch (e) {
      setError(errorText(e));
    }
  }

  if (!s) {
    return <section className="page narrow">{error ? <p className="alert error">{error}</p> : <p className="muted">Carregando…</p>}</section>;
  }

  return (
    <section className="page narrow">
      <h1>Configurações</h1>

      <label className="field">
        Downloads simultâneos
        <input type="number" min={1} max={32} value={s.downloadConcurrency}
          onChange={(e) => update("downloadConcurrency", clamp(Number(e.target.value), 1, 32))} />
      </label>
      <label className="field">
        Tempo limite de rede (segundos)
        <input type="number" min={5} max={120} value={s.networkTimeoutSec}
          onChange={(e) => update("networkTimeoutSec", clamp(Number(e.target.value), 5, 120))} />
      </label>
      <label className="field">
        Tentativas em caso de falha
        <input type="number" min={0} max={10} value={s.retries}
          onChange={(e) => update("retries", clamp(Number(e.target.value), 0, 10))} />
      </label>
      <label className="field">
        Argumentos JVM padrão
        <input value={s.defaultJvmArgs} placeholder="-XX:+UseG1GC" onChange={(e) => update("defaultJvmArgs", e.target.value)} />
      </label>
      <label className="field">
        Acento
        <select value={s.accent} onChange={(e) => update("accent", e.target.value as Settings["accent"])}>
          <option value="mono">Monocromático (Yin)</option>
          <option value="ember">Âmbar</option>
          <option value="jade">Jade</option>
        </select>
      </label>

      <div className="inline">
        <button className="play" onClick={() => void save()}>Salvar</button>
        {saved && <span className="muted">Salvo.</span>}
        {error && <span className="alert error">{error}</span>}
      </div>
    </section>
  );
}

function clamp(n: number, min: number, max: number): number {
  return Number.isFinite(n) ? Math.min(max, Math.max(min, n)) : min;
}
