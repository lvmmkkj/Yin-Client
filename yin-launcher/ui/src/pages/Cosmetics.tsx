import { useEffect, useRef, useState } from "react";
import { api, type AccountView, type CosmeticsView, type InstanceView } from "../bridge";
import { errorText } from "../util";
import type { Page } from "../App";
import { Banner } from "../components/Art";
import { IconBox, IconPlus, IconShuffle, IconTrash } from "../components/Icons";
import { ACCOUNT_CAPES, defaultLook, lookFromSettings, OUTFITS, settingsFromLook, Slot, SLOTS, STYLES, type Look } from "../skin/catalog";
import { ColorPanel, PALETTE } from "../components/ColorPanel";
import { CosmeticThumb, SkinViewer, useSkin } from "../skin/SkinViewer";
import shot from "../assets/cosmeticos.jpg";

const MOTIONS = [["Parado", 0], ["Andando", 0.5], ["Correndo", 1]] as const;

export function CosmeticsPage({ initialInstance, onNavigate }: { initialInstance: string; onNavigate: (p: Page) => void }) {
  const [instances, setInstances] = useState<InstanceView[] | null>(null);
  const [accounts, setAccounts] = useState<AccountView[]>([]);
  const [instanceId, setInstanceId] = useState("");
  const [accountUuid, setAccountUuid] = useState("");
  const [data, setData] = useState<CosmeticsView | null>(null);
  const [saved, setSaved] = useState<Look>(defaultLook);
  const [look, setLook] = useState<Look>(defaultLook);
  const [slot, setSlot] = useState(0);
  const [swing, setSwing] = useState(0.5);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [touched, setTouched] = useState(false);
  const [yinDefault, setYinDefault] = useState(true);
  /** Gravação ainda esperando; é feita na hora se a tela ou a instância mudar. */
  const pending = useRef<(() => void) | null>(null);
  const skin = useSkin(accountUuid);

  useEffect(() => {
    api.listInstances().then((list) => {
      setInstances(list);
      // Sem uma pedida, abre na que foi jogada por último.
      const latest = [...list].sort((a, b) => (b.lastPlayed ?? 0) - (a.lastPlayed ?? 0))[0];
      setInstanceId(list.some((i) => i.id === initialInstance) ? initialInstance : latest?.id ?? "");
    }).catch((e: unknown) => setError(errorText(e)));
    api.listAccounts().then((list) => {
      setAccounts(list);
      setAccountUuid(list[0]?.uuid ?? "");
    }).catch((e: unknown) => setError(errorText(e)));
    api.getSettings().then((s) => setYinDefault(s.installYin)).catch(() => undefined);
  }, [initialInstance]);

  useEffect(() => {
    if (!instanceId) return;
    let cancelled = false;
    setData(null);
    setError(null);
    setTouched(false);
    api.getCosmetics(instanceId).then((found) => {
      if (cancelled) return;
      const worn = lookFromSettings(found.settings);
      setData(found);
      setSaved(worn);
      setLook(worn);
    }).catch((e: unknown) => { if (!cancelled) setError(errorText(e)); });
    return () => { cancelled = true; };
  }, [instanceId]);

  const info = SLOTS[slot]!;
  const set = (change: Partial<Look>) => {
    setLook((current) => ({ ...current, ...change }));
    setTouched(true);
    setError(null);
  };
  const at = <T,>(list: T[], value: T) => list.map((old, i) => (i === slot ? value : old));
  const changes = settingsFromLook(look, saved);
  // Um perfil que ainda não tem os cosméticos precisa ser salvo mesmo sem mudanças na tela.
  const dirty = Object.keys(changes).length > 0 || (data !== null && !data.enabled && look.items.some(Boolean));

  async function save(): Promise<void> {
    setBusy(true);
    setError(null);
    try {
      // Esconder a capa da conta também precisa dos cosméticos ligados.
      const wearing = look.items.some(Boolean) || look.accountCape === "Escondida";
      // O que o perfil ainda não tem vai junto, para o jogo mostrar o mesmo que a prévia.
      const all = settingsFromLook(look, { items: [], colors: [], adjust: [], detail: "", effects: [], seconds: [], styles: [], accountCape: "" as Look["accountCape"] });
      const send = Object.fromEntries(Object.entries(all).filter(([key]) => key in changes || !(key in (data?.settings ?? {}))));
      await api.saveCosmetics(instanceId, wearing, send);
      setSaved(look);
      setData((d) => (d ? { ...d, enabled: wearing, settings: { ...d.settings, ...send } } : d));
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusy(false);
    }
  }

  // Cada escolha é gravada sozinha, logo depois.
  useEffect(() => {
    if (!touched || !dirty || busy || error || !data || data.suspended) return;
    const run = () => {
      pending.current = null;
      void save();
    };
    pending.current = run;
    const timer = setTimeout(run, 350);
    return () => clearTimeout(timer);
  }, [look, data, busy, error, touched]);
  useEffect(() => () => pending.current?.(), []);

  const instance = instances?.find((i) => i.id === instanceId);
  const yinOff = instance !== undefined && !(instance.useYin ?? yinDefault);
  async function enableYin(): Promise<void> {
    try {
      const updated = await api.updateInstance(instanceId, { useYin: true });
      setInstances((list) => list?.map((i) => (i.id === updated.id ? updated : i)) ?? null);
    } catch (e) {
      setError(errorText(e));
    }
  }

  const wear = (items: number[], colors: (string | null)[]) =>
    set({ items: [...items], colors: look.colors.map((c, i) => colors[i] ?? c), effects: look.effects.map((e, i) => (items[i] ? "Fixa" : e)) });

  const shuffle = () => set({
    items: SLOTS.map((s, i) => (i !== 0 && Math.random() < 0.35 ? 0 : 1 + Math.floor(Math.random() * (s.options.length - 1)))),
    colors: SLOTS.map(() => PALETTE[Math.floor(Math.random() * PALETTE.length)]!),
    effects: SLOTS.map(() => "Fixa" as const),
  });

  return (
    <section className="page">
      <Banner title="Cosméticos" hue={320} seed={5} image={shot} />
      {error && <p className="alert error">{error}</p>}

      {instances?.length === 0 ? (
        <div className="empty">
          <div className="empty-icon"><IconBox /></div>
          <h2>Crie uma instância primeiro</h2>
          <p>Cada instância guarda o próprio visual.</p>
          <button className="btn btn-primary" onClick={() => onNavigate("new")}><IconPlus /> Nova instância</button>
        </div>
      ) : (
        <div className="wardrobe">
          <div className="card stage">
            <SkinViewer skin={skin} look={look} back label="Prévia dos cosméticos" swing={swing} />
            <div className="segmented motion" role="group" aria-label="Movimento na prévia">
              {MOTIONS.map(([label, value]) => (
                <button key={label} type="button" aria-pressed={swing === value} className={swing === value ? "active" : ""} onClick={() => setSwing(value)}>{label}</button>
              ))}
            </div>
            <div className="form-row">
              <label>
                Instância
                <select value={instanceId} onChange={(e) => { pending.current?.(); setInstanceId(e.target.value); }}>
                  {instances?.map((i) => <option key={i.id} value={i.id}>{i.name} · {i.minecraftVersion}</option>)}
                </select>
              </label>
              {accounts.length > 0 && (
                <label>
                  Skin da conta
                  <select value={accountUuid} onChange={(e) => setAccountUuid(e.target.value)}>
                    {accounts.map((a) => <option key={a.uuid} value={a.uuid}>{a.username}</option>)}
                  </select>
                </label>
              )}
            </div>
            {data?.suspended && <p className="alert error">Os cosméticos estão suspensos nesta instalação.</p>}
          </div>

          <div className="card stack">
            {yinOff ? (
              <div className="alert error yin-off">
                <span>O Yin Client está desligado em <b>{instance.name}</b>: os cosméticos não aparecem no jogo.</span>
                <button type="button" className="btn" onClick={() => void enableYin()}>Ligar o Yin Client</button>
              </div>
            ) : (
              <p className="small muted" role="status">
                {busy || (touched && dirty && !error)
                  ? "Salvando…"
                  : `${touched && !error ? "✓ Salvo em" : "Mudanças são salvas sozinhas em"} ${instance?.name ?? "…"}. Vale na próxima vez que o jogo abrir.`}
              </p>
            )}
            <div className="chips-row">
              <span className="small muted">Conjuntos</span>
              {OUTFITS.map((o) => <button key={o.title} className="pill" onClick={() => wear(o.items, o.colors)}>{o.title}</button>)}
              <button className="pill" onClick={shuffle}><IconShuffle /> Sortear</button>
              <button className="pill" onClick={() => set({ items: SLOTS.map(() => 0) })}><IconTrash /> Tirar tudo</button>
            </div>

            <div className="segmented" role="tablist">
              {SLOTS.map((s, i) => (
                <button key={s.title} role="tab" aria-selected={slot === i} className={slot === i ? "active" : ""} onClick={() => setSlot(i)}>
                  {s.title}{look.items[i] ? <span className="dot ok" /> : null}
                </button>
              ))}
            </div>

            {slot === Slot.CAPE && (
              <div className="style-row">
                <span className="small muted">Capa da Mojang</span>
                <div className="segmented" role="group" aria-label="Capa da Mojang">
                  {ACCOUNT_CAPES.map((choice) => (
                    <button key={choice} type="button" aria-pressed={look.accountCape === choice} className={look.accountCape === choice ? "active" : ""} onClick={() => set({ accountCape: choice })}>{choice}</button>
                  ))}
                </div>
                <span className="small muted">Com uma capa do client, ela nunca aparece.</span>
              </div>
            )}

            {slot !== Slot.CAPE && (
              <div className="style-row">
                <span className="small muted">Estilo</span>
                <div className="segmented" role="group" aria-label="Estilo do desenho">
                  {STYLES.map((style) => (
                    <button key={style} type="button" aria-pressed={look.styles[slot] === style} className={look.styles[slot] === style ? "active" : ""} onClick={() => set({ styles: at(look.styles, style) })}>{style}</button>
                  ))}
                </div>
              </div>
            )}

            <ColorPanel look={look} slot={slot} onChange={set} />

            <label className="range">
              {info.adjust.label}: {look.adjust[slot]}{info.adjust.max > 10 ? "%" : ""}
              <input type="range" min={info.adjust.min} max={info.adjust.max} step={info.adjust.step} value={look.adjust[slot]} onChange={(e) => set({ adjust: at(look.adjust, Number(e.target.value)) })} />
              {slot === 0 && <span className="small muted">Quanto a capa levanta e ondula quando você se mexe. Em 0% fica parada.</span>}
            </label>

            <div className="item-grid">
              {info.options.map((option, i) => (
                <button key={option} className={`item${look.items[slot] === i ? " selected" : ""}`} onClick={() => set({ items: at(look.items, i) })} aria-pressed={look.items[slot] === i}>
                  {i === 0 ? <span className="item-none" aria-hidden>∅</span> : <CosmeticThumb slot={slot} item={i} style={look.styles[slot]!} color={look.colors[slot]!} detail={look.detail} skin={skin} />}
                  <span>{option}</span>
                </button>
              ))}
            </div>
          </div>
        </div>
      )}
    </section>
  );
}
