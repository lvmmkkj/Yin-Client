import { useState } from "react";

interface Settings {
  downloadConcurrency: number;
  networkTimeoutSec: number;
  retries: number;
  defaultJvmArgs: string;
  accent: "mono" | "ember" | "jade";
}

const DEFAULTS: Settings = {
  downloadConcurrency: 8,
  networkTimeoutSec: 30,
  retries: 3,
  defaultJvmArgs: "",
  accent: "mono",
};
const KEY = "yin-launcher:settings";

/** Lê as configurações da prévia. Na versão Tauri elas vão para o arquivo do launcher. */
function load(): Settings {
  try {
    const raw = window.localStorage.getItem(KEY);
    return raw ? { ...DEFAULTS, ...(JSON.parse(raw) as Partial<Settings>) } : DEFAULTS;
  } catch {
    return DEFAULTS;
  }
}

export function SettingsPage() {
  const [s, setS] = useState<Settings>(load);
  const [saved, setSaved] = useState(false);

  function update<K extends keyof Settings>(key: K, value: Settings[K]): void {
    setS((prev) => ({ ...prev, [key]: value }));
    setSaved(false);
  }

  function save(): void {
    try {
      window.localStorage.setItem(KEY, JSON.stringify(s));
    } catch {
      // Armazenamento indisponível: a configuração vale só nesta sessão.
    }
    document.documentElement.dataset.accent = s.accent;
    setSaved(true);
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
        <button className="play" onClick={save}>Salvar</button>
        {saved && <span className="muted">Salvo.</span>}
      </div>
    </section>
  );
}

function clamp(n: number, min: number, max: number): number {
  return Number.isFinite(n) ? Math.min(max, Math.max(min, n)) : min;
}
