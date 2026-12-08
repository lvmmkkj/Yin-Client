import { useEffect, useState } from "react";
import { api, type InstanceView } from "../bridge";
import { errorText, formatLastPlayed, formatPlaytime } from "../util";

type Page = "home" | "instances" | "new" | "accounts" | "console" | "settings";

export function InstancesPage({ onNavigate }: { onNavigate: (p: Page) => void }) {
  const [instances, setInstances] = useState<InstanceView[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api.listInstances().then(setInstances).catch((e: unknown) => setError(errorText(e)));
  }, []);

  return (
    <section className="page">
      <header className="page-head">
        <h1>Minhas instâncias</h1>
        <button className="link" onClick={() => onNavigate("new")}>+ Nova instância</button>
      </header>
      {error && <p className="alert error">{error}</p>}
      {instances === null && !error && <p className="muted">Carregando…</p>}
      {instances?.length === 0 && (
        <div className="empty">
          <p>Nenhuma instância ainda.</p>
          <button className="play" onClick={() => onNavigate("new")}>Criar a primeira</button>
        </div>
      )}
      <div className="grid">
        {instances?.map((inst) => (
          <article key={inst.id} className="tile">
            <div className="tile-art" aria-hidden>{inst.minecraftVersion}</div>
            <h2>{inst.name}</h2>
            <p className="muted">
              {inst.loader === "vanilla" ? "Vanilla" : inst.loader === "forge" ? "Forge" : "Fabric"} · {formatPlaytime(inst.playtimeMinutes)}
            </p>
            <p className="muted small">{formatLastPlayed(inst.lastPlayed)}</p>
          </article>
        ))}
      </div>
    </section>
  );
}
