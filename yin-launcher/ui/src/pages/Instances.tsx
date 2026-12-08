import { useEffect, useState, type CSSProperties } from "react";
import { api, type InstanceView } from "../bridge";
import { errorText, formatLastPlayed, formatPlaytime } from "../util";
import type { Page } from "../App";
import { IconBox, IconPlay } from "../components/Icons";
import { Modal } from "../components/Modal";

const LOADER_LABEL: Record<InstanceView["loader"], string> = {
  vanilla: "Vanilla",
  forge: "Forge",
  fabric: "Fabric",
  neoforge: "NeoForge",
  quilt: "Quilt",
};

/** Cor estável por versão, para cada cartão ter identidade própria. */
function versionHue(version: string): number {
  let hash = 0;
  for (const ch of version) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
  return hash % 360;
}

export function InstancesPage({ onNavigate, onOpenMods }: { onNavigate: (p: Page) => void; onOpenMods: (instanceId: string) => void }) {
  const [instances, setInstances] = useState<InstanceView[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [launching, setLaunching] = useState<string | null>(null);
  const [cloneFrom, setCloneFrom] = useState<InstanceView | null>(null);
  const [cloneName, setCloneName] = useState("");
  const [cloning, setCloning] = useState(false);

  /** Duplica a instância: configs, opções e mods vão junto; mundos e capturas ficam na original. */
  async function clone(): Promise<void> {
    if (!cloneFrom || !cloneName.trim()) return;
    setCloning(true);
    setError(null);
    try {
      const copy = await api.cloneInstance(cloneFrom.id, cloneName.trim());
      setInstances(await api.listInstances());
      setNotice(`${copy.name} criada a partir de ${cloneFrom.name} (configs e mods; sem mundos).`);
      setCloneFrom(null);
    } catch (e) {
      setError(errorText(e));
    } finally {
      setCloning(false);
    }
  }

  useEffect(() => {
    api.listInstances().then(setInstances).catch((e: unknown) => setError(errorText(e)));
  }, []);

  async function launch(inst: InstanceView): Promise<void> {
    setError(null);
    setNotice(null);
    setLaunching(inst.id);
    try {
      const accounts = await api.listAccounts();
      const account = accounts.find((a) => a.ownsGame !== false);
      if (!account) {
        setError("Adicione uma conta antes de jogar.");
        onNavigate("accounts");
        return;
      }
      const result = await api.play(inst.id, account.uuid);
      setNotice(result.notes.join(" ") || `${inst.name} iniciada com ${account.username}.`);
      setInstances(await api.listInstances());
    } catch (e) {
      setError(errorText(e));
    } finally {
      setLaunching(null);
    }
  }

  return (
    <section className="page">
      <header className="page-head">
        <div>
          <h1>Instâncias</h1>
          <p>Cada instância tem os próprios mods, configs e mundos.</p>
        </div>
        <button className="btn btn-primary" onClick={() => onNavigate("new")}>+ Nova instância</button>
      </header>

      {error && <p className="alert error">{error}</p>}
      {notice && <p className="alert info">{notice}</p>}
      {instances === null && !error && <p className="muted">Carregando…</p>}

      {instances?.length === 0 && (
        <div className="empty">
          <div className="empty-icon"><IconBox /></div>
          <h2>Nenhuma instância ainda</h2>
          <p>Crie uma instância para começar. Uma 1.8.9 é ótima para PvP.</p>
          <button className="btn btn-primary" onClick={() => onNavigate("new")}>Criar a primeira</button>
        </div>
      )}

      <div className="grid">
        {instances?.map((inst) => (
          <article key={inst.id} className="tile">
            <div className="tile-art" style={{ "--hue": versionHue(inst.minecraftVersion) } as CSSProperties}>
              <span className="ver">{inst.minecraftVersion}</span>
            </div>
            <div className="tile-body">
              <h2>{inst.name}</h2>
              <div className="tile-meta">
                <span className={`chip loader-${inst.loader}`}>{LOADER_LABEL[inst.loader]}</span>
                <span className="chip">{formatPlaytime(inst.playtimeMinutes)}</span>
              </div>
              <div className="tile-foot">
                <span className="small">{formatLastPlayed(inst.lastPlayed)}</span>
                <div className="tile-actions">
                  <button className="btn" onClick={() => onOpenMods(inst.id)}>Mods</button>
                  <button className="btn" onClick={() => { setCloneFrom(inst); setCloneName(`${inst.name} (cópia)`); }}>Duplicar</button>
                  <button className="btn btn-primary" onClick={() => void launch(inst)} disabled={launching !== null}>
                    <IconPlay /> {launching === inst.id ? "Abrindo…" : "Jogar"}
                  </button>
                </div>
              </div>
            </div>
          </article>
        ))}
      </div>

      {cloneFrom && (
        <Modal title={`Duplicar ${cloneFrom.name}`} onClose={() => { if (!cloning) setCloneFrom(null); }}>
          <p className="small muted">Copia configurações, HUD, opções e mods. Mundos, logs e capturas não são copiados.</p>
          <label className="field">
            Nome da cópia
            <input value={cloneName} maxLength={40} onChange={(e) => setCloneName(e.target.value)} autoFocus />
          </label>
          <button className="btn btn-primary" onClick={() => void clone()} disabled={cloning || !cloneName.trim()}>
            {cloning ? "Duplicando…" : "Duplicar instância"}
          </button>
        </Modal>
      )}
    </section>
  );
}
