import { useEffect, useState, type ReactNode } from "react";
import { api, type AccountView, type SettingsView, type StorageView } from "../bridge";
import { errorText } from "../util";

type Settings = SettingsView;

/** Aplica o acento na página. Chamado ao carregar e ao salvar. */
export function applyAccent(accent: Settings["accent"]): void {
  document.documentElement.dataset.accent = accent;
}

/** Aplica aparência: acento, tamanho da interface e redução de movimento. */
export function applyAppearance(s: Pick<Settings, "accent" | "uiScale" | "reduceMotion">): void {
  applyAccent(s.accent);
  document.documentElement.style.zoom = String(s.uiScale / 100);
  document.documentElement.dataset.motion = s.reduceMotion ? "reduced" : "normal";
}

/**
 * Conta original conectada. A aba Contas some enquanto houver uma conta Microsoft,
 * então a desconexão precisa existir aqui.
 */
function MicrosoftAccountSection() {
  const [microsoft, setMicrosoft] = useState<AccountView | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [confirming, setConfirming] = useState(false);

  useEffect(() => {
    api.listAccounts().then((list) => setMicrosoft(list.find((a) => a.kind === "microsoft") ?? null))
      .catch((e: unknown) => setError(errorText(e)));
  }, []);

  async function disconnect(): Promise<void> {
    if (!microsoft) {
      return;
    }
    try {
      await api.removeAccount(microsoft.uuid);
      setMicrosoft(null);
      setConfirming(false);
      setError(null);
    } catch (e) {
      setError(errorText(e));
    }
  }

  return (
    <div className="settings-section">
      <h2>Conta Microsoft</h2>
      <p className="muted">Sua conta original. Enquanto ela estiver conectada, a aba Contas fica escondida.</p>
      <div className="settings-group">
        <div className="settings-row">
          <div className="label">
            {microsoft ? (
              <>
                <strong>{microsoft.username}</strong>
                <span>Conectada{microsoft.ownsGame === false ? " — sem Minecraft Java" : ""}</span>
              </>
            ) : (
              <>
                <strong>Nenhuma conta conectada</strong>
                <span>Conecte pela aba Contas.</span>
              </>
            )}
          </div>
          {microsoft && !confirming && (
            <button className="btn btn-danger" onClick={() => setConfirming(true)}>Desconectar</button>
          )}
          {microsoft && confirming && (
            <div className="inline">
              <button className="btn btn-danger" onClick={() => void disconnect()}>Confirmar</button>
              <button className="btn btn-ghost" onClick={() => setConfirming(false)}>Cancelar</button>
            </div>
          )}
        </div>
      </div>
      {error && <p className="alert error">{error}</p>}
    </div>
  );
}

export function SettingsPage() {
  const [s, setS] = useState<Settings | null>(null);
  const [saved, setSaved] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api.getSettings().then((loaded) => {
      setS(loaded);
      applyAppearance(loaded);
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
      applyAppearance(stored);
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

      <MicrosoftAccountSection />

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
        <p className="muted">Cor e tamanho da interface.</p>
        <div className="settings-group">
          <Row label="Acento" hint="Usado em botões e no item selecionado.">
            <select value={s.accent} onChange={(e) => update("accent", e.target.value as Settings["accent"])}>
              <option value="violet">Violeta (padrão)</option>
              <option value="mono">Monocromático (Yin)</option>
              <option value="ember">Âmbar</option>
              <option value="jade">Jade</option>
            </select>
          </Row>
          <Row label="Tamanho da interface" hint="Aumenta ou diminui todo o launcher. Aplica na hora.">
            <select value={s.uiScale} onChange={(e) => update("uiScale", Number(e.target.value))}>
              {[90, 100, 110, 125, 150].map((v) => <option key={v} value={v}>{v}%</option>)}
            </select>
          </Row>
          <Row label="Reduzir movimento" hint="Tira animações e transições da interface.">
            <input type="checkbox" checked={s.reduceMotion} onChange={(e) => update("reduceMotion", e.target.checked)} />
          </Row>
        </div>
      </div>

      <StorageSection />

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

/** Quanto espaço o launcher usa, por pasta. Só mostra; apagar é feito pelas próprias pastas. */
function StorageSection() {
  const [usage, setUsage] = useState<StorageView | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  function refresh(): void {
    setLoading(true);
    api.storageUsage()
      .then((data) => { setUsage(data); setError(null); })
      .catch((e: unknown) => setError(errorText(e)))
      .finally(() => setLoading(false));
  }

  useEffect(refresh, []);

  return (
    <div className="settings-section">
      <h2>Armazenamento</h2>
      <p className="muted">{usage ? `${formatBytes(usage.totalBytes)} usados pelo launcher em ${usage.dataDir}` : "Calculando o espaço usado…"}</p>
      <div className="settings-group">
        {usage?.items.map((item) => (
          <div className="settings-row" key={item.name}>
            <div className="label" style={{ flex: 1 }}>
              <strong>{item.label}</strong>
              <div className="storage-bar" aria-hidden>
                <div className="storage-fill" style={{ width: `${usage.totalBytes ? (item.bytes / usage.totalBytes) * 100 : 0}%` }} />
              </div>
            </div>
            <span className="mono small">{formatBytes(item.bytes)}</span>
          </div>
        ))}
        {usage && usage.items.length === 0 && <div className="settings-row"><span className="muted">Nada salvo ainda.</span></div>}
        <div className="settings-row">
          <span className="muted small">Mundos e mods ficam dentro de cada instância.</span>
          <button className="btn" onClick={refresh} disabled={loading}>{loading ? "Atualizando…" : "Atualizar"}</button>
        </div>
      </div>
      {error && <p className="alert error">{error}</p>}
    </div>
  );
}

function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  const units = ["KB", "MB", "GB", "TB"];
  let value = bytes / 1024;
  let unit = 0;
  while (value >= 1024 && unit < units.length - 1) {
    value /= 1024;
    unit += 1;
  }
  return `${value.toFixed(value >= 100 ? 0 : 1)} ${units[unit]}`;
}
