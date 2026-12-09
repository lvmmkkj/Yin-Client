import { useEffect, useRef, useState, type ReactNode } from "react";
import { api, type AccountView, type SettingsView, type StorageView } from "../bridge";
import { errorText } from "../util";
import { applyAppearance } from "../appearance";
import { Banner } from "../components/Art";
import { IconBolt, IconDisk, IconDownload, IconKey, IconPalette, IconPlus, IconSave, IconSliders } from "../components/Icons";
import { Modal } from "../components/Modal";

type Settings = SettingsView;
type Update = <K extends keyof Settings>(key: K, value: Settings[K]) => void;
type Tab = "appearance" | "game" | "downloads" | "storage" | "account" | "advanced";

const TABS: { id: Tab; label: string; icon: ReactNode }[] = [
  { id: "appearance", label: "Aparência", icon: <IconPalette /> },
  { id: "game", label: "Jogo", icon: <IconBolt /> },
  { id: "downloads", label: "Downloads", icon: <IconDownload /> },
  { id: "storage", label: "Armazenamento", icon: <IconDisk /> },
  { id: "account", label: "Conta", icon: <IconKey /> },
];

const ACCENTS: { id: Settings["accent"]; label: string; color: string }[] = [
  { id: "violet", label: "Violeta", color: "#8b5cf6" },
  { id: "sky", label: "Céu", color: "#38bdf8" },
  { id: "jade", label: "Jade", color: "#34d399" },
  { id: "ember", label: "Âmbar", color: "#ffb454" },
  { id: "ruby", label: "Rubi", color: "#ef4444" },
  { id: "rose", label: "Rosa", color: "#f472b6" },
  { id: "mono", label: "Monocromático", color: "#d9dbe4" },
];

export function SettingsPage() {
  const [s, setS] = useState<Settings | null>(null);
  const [tab, setTab] = useState<Tab>("appearance");
  const [saved, setSaved] = useState(false);
  const [dirty, setDirty] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [asking, setAsking] = useState<"advanced" | "reset" | null>(null);
  /** O que está gravado: a aparência volta para isto se sair sem salvar. */
  const stored = useRef<Settings | null>(null);

  useEffect(() => {
    api.getSettings().then((loaded) => {
      stored.current = loaded;
      setS(loaded);
    }).catch((e: unknown) => setError(errorText(e)));
    return () => {
      if (stored.current) {
        applyAppearance(stored.current);
      }
    };
  }, []);

  // A aparência aparece na hora, antes de salvar.
  useEffect(() => {
    if (s) {
      applyAppearance(s);
    }
  }, [s]);

  // O aviso de "Salvo" aparece por um instante e a barra sai da frente.
  useEffect(() => {
    if (!saved) return;
    const timer = setTimeout(() => setSaved(false), 1600);
    return () => clearTimeout(timer);
  }, [saved]);

  const update: Update = (key, value) => {
    setS((prev) => (prev ? { ...prev, [key]: value } : prev));
    setSaved(false);
    setDirty(true);
  };

  /** Ligar ou desligar o modo avançado vale na hora, sem mexer no resto que ainda não foi salvo. */
  async function setAdvanced(on: boolean): Promise<void> {
    if (!stored.current) return;
    try {
      const result = await api.saveSettings({ ...stored.current, advancedMode: on, advancedAccepted: true });
      stored.current = result;
      setS((prev) => (prev ? { ...prev, advancedMode: on, advancedAccepted: true } : prev));
      setTab(on ? "advanced" : "appearance");
      setAsking(null);
      setError(null);
    } catch (e) {
      setError(errorText(e));
    }
  }

  async function reset(): Promise<void> {
    try {
      const result = await api.resetSettings();
      stored.current = result;
      setS(result);
      setTab("appearance");
      setAsking(null);
      setDirty(false);
      setSaved(true);
      setError(null);
    } catch (e) {
      setError(errorText(e));
    }
  }

  async function save(): Promise<void> {
    if (!s) {
      return;
    }
    try {
      const result = await api.saveSettings(s);
      stored.current = result;
      setS(result);
      setSaved(true);
      setDirty(false);
      setError(null);
    } catch (e) {
      setError(errorText(e));
    }
  }

  if (!s) {
    return <section className="page narrow">{error ? <p className="alert error">{error}</p> : <p className="muted">Carregando…</p>}</section>;
  }

  return (
    <section className={dirty || saved ? "page narrow with-dock" : "page narrow"}>
      <Banner title="Configurações" hue={265} seed={9}>
        <button className={s.advancedMode ? "btn btn-primary" : "btn"} aria-pressed={s.advancedMode}
          onClick={() => {
            if (s.advancedMode) void setAdvanced(false);
            else if (s.advancedAccepted) void setAdvanced(true);
            else setAsking("advanced");
          }}>
          <IconSliders /> {s.advancedMode ? "Modo Avançado ligado" : "Modo Avançado"}
        </button>
      </Banner>

      <div className="settings-tabs" role="tablist">
        {[...TABS, ...(s.advancedMode ? [{ id: "advanced" as const, label: "Avançado", icon: <IconSliders /> }] : [])].map((t) => (
          <button key={t.id} role="tab" aria-selected={tab === t.id} className={tab === t.id ? "tab active" : "tab"} onClick={() => setTab(t.id)}>
            {t.icon}
            <span>{t.label}</span>
          </button>
        ))}
      </div>

      {tab === "appearance" && <AppearanceSection s={s} update={update} onError={setError} />}
      {tab === "game" && <GameSection s={s} update={update} />}
      {tab === "downloads" && <DownloadsSection s={s} update={update} />}
      {tab === "storage" && <StorageSection />}
      {tab === "account" && <MicrosoftAccountSection />}
      {tab === "advanced" && <AdvancedSection s={s} update={update} />}

      <div className="reset-line">
        <span className="small muted">Algo deu errado?</span>
        <button className="btn btn-ghost" onClick={() => setAsking("reset")}>Restaurar padrões</button>
      </div>

      {error && <p className="alert error">{error}</p>}
      {(dirty || saved) && (
        <div className="savebar">
          <div className="savebar-inner">
            <span className={saved ? "status" : "small muted"}>{saved ? "Salvo" : "Há mudanças não salvas"}</span>
            <button className="btn btn-primary" onClick={() => void save()} disabled={!dirty}><IconSave /> Salvar alterações</button>
          </div>
        </div>
      )}

      {asking === "advanced" && (
        <Modal title="Modo Avançado" onClose={() => setAsking(null)}>
          <p>Estas opções mudam como o Java e o jogo são abertos. Um valor errado pode impedir o jogo de abrir ou deixá-lo instável.</p>
          <p className="muted">Se algo der errado, use <strong>Restaurar padrões</strong> no fim desta tela ou desligue o Modo Avançado.</p>
          <div className="modal-actions">
            <button className="btn btn-ghost" onClick={() => setAsking(null)}>Cancelar</button>
            <button className="btn btn-primary" onClick={() => void setAdvanced(true)}>Entendi, liberar</button>
          </div>
        </Modal>
      )}
      {asking === "reset" && (
        <Modal title="Restaurar padrões" onClose={() => setAsking(null)}>
          <p>Todas as configurações do launcher voltam ao original, inclusive aparência e a ordem do Início.</p>
          <p className="muted">Contas, instâncias, mundos e mods não são apagados.</p>
          <div className="modal-actions">
            <button className="btn btn-ghost" onClick={() => setAsking(null)}>Cancelar</button>
            <button className="btn btn-danger-solid" onClick={() => void reset()}>Restaurar tudo</button>
          </div>
        </Modal>
      )}
    </section>
  );
}

function AppearanceSection({ s, update, onError }: { s: Settings; update: Update; onError: (message: string | null) => void }) {
  const file = useRef<HTMLInputElement>(null);

  async function pickImage(chosen: File | undefined): Promise<void> {
    if (!chosen) {
      return;
    }
    try {
      update("backgroundImage", await shrinkImage(chosen));
      update("background", "image");
      onError(null);
    } catch {
      onError("Não foi possível abrir essa imagem.");
    }
  }

  return (
    <>
      <div className="settings-group">
        <Row label="Tema">
          <Choice value={s.theme} onChange={(v) => update("theme", v)}
            options={[["system", "Sistema"], ["dark", "Escuro"], ["light", "Claro"]]} />
        </Row>
        <Row label="Cor de destaque">
          <div className="swatches">
            {ACCENTS.map((a) => (
              <button key={a.id} type="button" className="swatch" style={{ background: a.color }} title={a.label}
                aria-label={a.label} aria-pressed={s.accent === a.id} onClick={() => update("accent", a.id)} />
            ))}
            <label className="swatch swatch-pick" aria-pressed={s.accent === "custom"} title="Outra cor"
              style={s.accent === "custom" ? { background: s.accentColor } : undefined}>
              <IconPlus />
              <input type="color" value={s.accentColor.toLowerCase()} aria-label="Outra cor"
                onClick={() => update("accent", "custom")}
                onChange={(e) => { update("accentColor", e.target.value); update("accent", "custom"); }} />
            </label>
          </div>
        </Row>
        <Row label="Fundo">
          <Choice value={s.background} onChange={(v) => {
            update("background", v);
            if (v === "image" && !s.backgroundImage) {
              file.current?.click();
            }
          }} options={[["glow", "Brilho"], ["plain", "Liso"], ["image", "Imagem"]]} />
        </Row>
        {s.background === "image" && (
          <Row label="Imagem de fundo" hint={s.backgroundImage ? "Imagem escolhida." : "Nenhuma imagem escolhida."}>
            <button className="btn" onClick={() => file.current?.click()}>{s.backgroundImage ? "Trocar" : "Escolher"}</button>
          </Row>
        )}
        <input ref={file} type="file" accept="image/png,image/jpeg,image/webp" hidden
          onChange={(e) => { void pickImage(e.target.files?.[0]); e.target.value = ""; }} />
        <Row label="Cantos">
          <Choice value={s.corners} onChange={(v) => update("corners", v)}
            options={[["square", "Retos"], ["soft", "Suaves"], ["round", "Redondos"]]} />
        </Row>
        <Row label="Fonte">
          <Choice value={s.font} onChange={(v) => update("font", v)} options={[["launcher", "Yin"], ["system", "Windows"]]} />
        </Row>
        <Row label="Tamanho da interface">
          <select value={s.uiScale} onChange={(e) => update("uiScale", Number(e.target.value))}>
            {[90, 100, 110, 125, 150].map((v) => <option key={v} value={v}>{v}%</option>)}
          </select>
        </Row>
        <Row label="Imagens no topo das páginas">
          <input type="checkbox" checked={s.showBanners} onChange={(e) => update("showBanners", e.target.checked)} />
        </Row>
        <Row label="Reduzir movimento">
          <input type="checkbox" checked={s.reduceMotion} onChange={(e) => update("reduceMotion", e.target.checked)} />
        </Row>
      </div>
    </>
  );
}

function GameSection({ s, update }: { s: Settings; update: Update }) {
  return (
    <div className="settings-group">
      <Row label="Abrir em tela cheia">
        <input type="checkbox" checked={s.fullscreen} onChange={(e) => update("fullscreen", e.target.checked)} />
      </Row>
      {!s.fullscreen && (
        <Row label="Tamanho da janela do jogo">
          <div className="inline">
            <NumberInput label="Largura" value={s.gameWidth} min={640} max={7680} onChange={(v) => update("gameWidth", v)} />
            <span className="muted">×</span>
            <NumberInput label="Altura" value={s.gameHeight} min={360} max={4320} onChange={(v) => update("gameHeight", v)} />
          </div>
        </Row>
      )}
      <Row label="Memória das instâncias novas">
        <select value={s.defaultMemoryMb} onChange={(e) => update("defaultMemoryMb", Number(e.target.value))}>
          {[...new Set([1024, 2048, 3072, 4096, 6144, 8192, 12288, 16384, s.defaultMemoryMb])].sort((a, b) => a - b)
            .map((mb) => <option key={mb} value={mb}>{mb / 1024} GB</option>)}
        </select>
      </Row>
      <Row label="Minimizar o launcher ao jogar" hint="Volta quando o jogo fechar.">
        <input type="checkbox" checked={s.minimizeOnPlay} onChange={(e) => update("minimizeOnPlay", e.target.checked)} />
      </Row>
      <Row label="Abrir o console ao jogar">
        <input type="checkbox" checked={s.consoleOnPlay} onChange={(e) => update("consoleOnPlay", e.target.checked)} />
      </Row>
      <Row label="Yin Client ligado por padrão" hint="Vale para instâncias novas e para as que você não mudou.">
        <input type="checkbox" checked={s.installYin} onChange={(e) => update("installYin", e.target.checked)} />
      </Row>
      <Row label="Mods de desempenho" hint="Sodium, Lithium, FerriteCore e ImmediatelyFast nas versões novas com o Yin Client.">
        <input type="checkbox" checked={s.performanceMods} onChange={(e) => update("performanceMods", e.target.checked)} />
      </Row>
      <Row label="Java otimizado" hint="Menos travadas durante o jogo.">
        <input type="checkbox" checked={s.smoothJava} onChange={(e) => update("smoothJava", e.target.checked)} />
      </Row>
    </div>
  );
}

function AdvancedSection({ s, update }: { s: Settings; update: Update }) {
  return (
    <div className="settings-group">
      <Row label="Java personalizado" hint="Caminho do javaw.exe. Vazio: o launcher escolhe.">
        <input value={s.javaPath} placeholder={"C:\\Java\\bin\\javaw.exe"} spellCheck={false} onChange={(e) => update("javaPath", e.target.value)} />
      </Row>
      <Row label="Memória inicial" hint="Quanto o jogo reserva ao abrir.">
        <select value={s.minMemoryMb} onChange={(e) => update("minMemoryMb", Number(e.target.value))}>
          <option value={0}>Automática</option>
          {[512, 1024, 2048, 4096, 8192].map((mb) => <option key={mb} value={mb}>{mb} MB</option>)}
        </select>
      </Row>
      <Row label="Prioridade do jogo" hint="Quanto o Windows favorece o Minecraft.">
        <select value={s.processPriority} onChange={(e) => update("processPriority", e.target.value as Settings["processPriority"])}>
          <option value="normal">Normal</option>
          <option value="above">Acima do normal</option>
          <option value="high">Alta</option>
        </select>
      </Row>
      <Row label="Argumentos JVM" hint="Separados por espaço.">
        <input value={s.defaultJvmArgs} placeholder="-XX:+UseG1GC" spellCheck={false} onChange={(e) => update("defaultJvmArgs", e.target.value)} />
      </Row>
      <Row label="Argumentos do jogo" hint="Separados por espaço.">
        <input value={s.gameArgs} placeholder="--demo" spellCheck={false} onChange={(e) => update("gameArgs", e.target.value)} />
      </Row>
    </div>
  );
}

function DownloadsSection({ s, update }: { s: Settings; update: Update }) {
  return (
    <div className="settings-group">
      <Row label="Downloads simultâneos" hint="1 a 32.">
        <NumberInput label="Downloads simultâneos" value={s.downloadConcurrency} min={1} max={32} onChange={(v) => update("downloadConcurrency", v)} />
      </Row>
      <Row label="Tentativas em caso de falha" hint="0 a 10.">
        <NumberInput label="Tentativas em caso de falha" value={s.retries} min={0} max={10} onChange={(v) => update("retries", v)} />
      </Row>
      <Row label="Tempo limite de rede" hint="Segundos, de 5 a 120.">
        <NumberInput label="Tempo limite de rede" value={s.networkTimeoutSec} min={5} max={120} onChange={(v) => update("networkTimeoutSec", v)} />
      </Row>
    </div>
  );
}

/** Deixa digitar livremente e só ajusta aos limites ao sair do campo. */
function NumberInput({ label, value, min, max, onChange }: {
  label: string; value: number; min: number; max: number; onChange: (value: number) => void;
}) {
  const [text, setText] = useState(String(value));
  useEffect(() => setText(String(value)), [value]);
  return (
    <input type="number" aria-label={label} min={min} max={max} value={text}
      onChange={(e) => {
        setText(e.target.value);
        const n = Number(e.target.value);
        if (e.target.value !== "" && n >= min && n <= max) {
          onChange(Math.round(n));
        }
      }}
      onBlur={() => {
        const n = Math.round(Math.min(max, Math.max(min, Number(text) || min)));
        setText(String(n));
        if (n !== value) {
          onChange(n);
        }
      }} />
  );
}

function Choice<T extends string>({ value, options, onChange }: {
  value: T; options: [T, string][]; onChange: (value: T) => void;
}) {
  return (
    <div className="segmented">
      {options.map(([id, label]) => (
        <button key={id} type="button" aria-pressed={value === id} onClick={() => onChange(id)}>{label}</button>
      ))}
    </div>
  );
}

function Row({ label, hint, children }: { label: string; hint?: string; children: ReactNode }) {
  return (
    <div className="settings-row">
      <div className="label">
        <strong>{label}</strong>
        {hint && <span>{hint}</span>}
      </div>
      {children}
    </div>
  );
}

/** Reduz a imagem para no máximo 1600 px e a guarda como JPEG, para o arquivo de ajustes ficar leve. */
async function shrinkImage(file: File): Promise<string> {
  const bitmap = await createImageBitmap(file);
  const scale = Math.min(1, 1600 / Math.max(bitmap.width, bitmap.height));
  const canvas = document.createElement("canvas");
  canvas.width = Math.max(1, Math.round(bitmap.width * scale));
  canvas.height = Math.max(1, Math.round(bitmap.height * scale));
  canvas.getContext("2d")!.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
  bitmap.close();
  return canvas.toDataURL("image/jpeg", 0.82);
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
    <>
      <div className="settings-group">
        <div className="settings-row">
          <div className="label">
            {microsoft ? (
              <>
                <strong>{microsoft.username}</strong>
                <span>Conta Microsoft{microsoft.ownsGame === false ? " — sem Minecraft Java" : ""}</span>
              </>
            ) : (
              <>
                <strong>Nenhuma conta Microsoft</strong>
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
    </>
  );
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
    <>
      <div className="settings-group">
        <Row label={usage ? `${formatBytes(usage.totalBytes)} usados` : "Calculando…"} hint={usage?.dataDir}>
          <div className="inline">
            <button className="btn" onClick={() => void api.openDataFolder().catch((e: unknown) => setError(errorText(e)))}>Abrir pasta</button>
            <button className="btn" onClick={refresh} disabled={loading}>{loading ? "Atualizando…" : "Atualizar"}</button>
          </div>
        </Row>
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
      </div>
      {error && <p className="alert error">{error}</p>}
    </>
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
