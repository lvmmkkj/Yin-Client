import { useEffect, useState, type ReactNode } from "react";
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
      <header className="page-head">
        <div>
          <h1>Configurações</h1>
          <p>Ajustes que valem para todas as instâncias. Mudanças entram no próximo Jogar.</p>
        </div>
      </header>

      <div className="settings-section">
        <h2>Downloads</h2>
        <p className="muted">Como o launcher baixa arquivos do Minecraft e do Java.</p>
        <div className="settings-group">
          <Row label="Downloads simultâneos" hint="Arquivos baixados ao mesmo tempo (1 a 32).">
            <input type="number" min={1} max={32} value={s.downloadConcurrency}
              onChange={(e) => update("downloadConcurrency", clamp(Number(e.target.value), 1, 32))} />
          </Row>
          <Row label="Tentativas em caso de falha" hint="Quantas vezes repetir um download que falhou.">
            <input type="number" min={0} max={10} value={s.retries}
              onChange={(e) => update("retries", clamp(Number(e.target.value), 0, 10))} />
          </Row>
          <Row label="Tempo limite de rede" hint="Segundos antes de desistir de uma conexão (5 a 120).">
            <input type="number" min={5} max={120} value={s.networkTimeoutSec}
              onChange={(e) => update("networkTimeoutSec", clamp(Number(e.target.value), 5, 120))} />
          </Row>
        </div>
      </div>

      <div className="settings-section">
        <h2>Jogo</h2>
        <p className="muted">Padrões aplicados a todas as instâncias.</p>
        <div className="settings-group">
          <Row label="Argumentos JVM padrão" hint="Opções extras para o Java, separadas por espaço.">
            <input value={s.defaultJvmArgs} placeholder="-XX:+UseG1GC" onChange={(e) => update("defaultJvmArgs", e.target.value)} />
          </Row>
        </div>
      </div>

      <div className="settings-section">
        <h2>Aparência</h2>
        <p className="muted">Cor de destaque da interface.</p>
        <div className="settings-group">
          <Row label="Acento" hint="Usado em botões e no item selecionado.">
            <select value={s.accent} onChange={(e) => update("accent", e.target.value as Settings["accent"])}>
              <option value="mono">Monocromático (Yin)</option>
              <option value="ember">Âmbar</option>
              <option value="jade">Jade</option>
            </select>
          </Row>
        </div>
      </div>

      {error && <p className="alert error">{error}</p>}
      <div className="savebar">
        <button className="btn btn-primary" onClick={() => void save()}>Salvar alterações</button>
        {saved && <span className="status">Salvo</span>}
      </div>
    </section>
  );
}

function Row({ label, hint, children }: { label: string; hint: string; children: ReactNode }) {
  return (
    <div className="settings-row">
      <div className="label">
        <strong>{label}</strong>
        <span>{hint}</span>
      </div>
      {children}
    </div>
  );
}

function clamp(n: number, min: number, max: number): number {
  return Number.isFinite(n) ? Math.min(max, Math.max(min, n)) : min;
}
