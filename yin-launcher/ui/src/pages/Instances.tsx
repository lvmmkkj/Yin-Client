import { useEffect, useState } from "react";
import { api, type InstanceView } from "../bridge";
import { errorText, formatLastPlayed, formatPlaytime, LOADER_LABEL, playWithDefaultAccount, versionHue } from "../util";
import type { Page } from "../App";
import { Banner, SceneArt } from "../components/Art";
import { LoaderIcon } from "../components/LoaderIcon";
import { IconBox, IconClock, IconPlay, IconPlus, IconSliders } from "../components/Icons";
import { useRunning } from "../running";

export function InstancesPage({ onNavigate, onConfigure }: { onNavigate: (p: Page) => void; onConfigure: (instanceId: string) => void }) {
  const [instances, setInstances] = useState<InstanceView[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [launching, setLaunching] = useState<string | null>(null);
  const running = useRunning();

  useEffect(() => {
    api.listInstances().then(setInstances).catch((e: unknown) => setError(errorText(e)));
  }, []);

  async function launch(inst: InstanceView): Promise<void> {
    setError(null);
    setNotice(null);
    setLaunching(inst.id);
    try {
      const message = await playWithDefaultAccount(inst);
      if (message === null) {
        onNavigate("accounts");
        return;
      }
      setNotice(message);
      setInstances(await api.listInstances());
    } catch (e) {
      setError(errorText(e));
    } finally {
      setLaunching(null);
    }
  }

  return (
    <section className="page">
      <Banner title="Instâncias" hue={215} seed={7}>
        <button className="btn btn-primary btn-lg" onClick={() => onNavigate("new")}><IconPlus /> Nova instância</button>
      </Banner>

      {error && <p className="alert error">{error}</p>}
      {notice && <p className="alert info">{notice}</p>}
      {instances === null && !error && <p className="muted">Carregando…</p>}

      {instances?.length === 0 && (
        <div className="empty">
          <div className="empty-icon"><IconBox /></div>
          <h2>Nenhuma instância ainda</h2>
          <p>Crie uma instância para começar.</p>
          <button className="btn btn-primary" onClick={() => onNavigate("new")}><IconPlus /> Criar a primeira</button>
        </div>
      )}

      <div className="grid">
        {instances?.map((inst) => (
          <article key={inst.id} className="tile">
            <div className="tile-art">
              <SceneArt seed={versionHue(inst.minecraftVersion) + inst.name.length} hue={versionHue(inst.minecraftVersion)} />
              <span className="ver">{inst.minecraftVersion}</span>
              <span className={`chip loader-${inst.loader}`}><LoaderIcon loader={inst.loader} />{LOADER_LABEL[inst.loader]}</span>
            </div>
            <div className="tile-body">
              <h2>{inst.name}</h2>
              <p className="small muted meta"><IconClock /> {formatPlaytime(inst.playtimeMinutes)} · {formatLastPlayed(inst.lastPlayed)}</p>
              <div className="tile-actions">
                <button className="btn btn-primary" onClick={() => void launch(inst)} disabled={launching !== null || running.has(inst.id)}>
                  <IconPlay /> {launching === inst.id ? "Abrindo…" : running.has(inst.id) ? "Em jogo" : "Jogar"}
                </button>
                <button className="btn" onClick={() => onConfigure(inst.id)}><IconSliders /> Configurar</button>
              </div>
            </div>
          </article>
        ))}
      </div>
    </section>
  );
}
