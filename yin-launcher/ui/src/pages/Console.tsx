import { useEffect, useMemo, useState } from "react";
import { subscribeLauncherEvents, type LogEntry } from "../bridge";

type Filter = "all" | LogEntry["source"];
const MAX_LINES = 2000;

/** Console com filtro por origem e busca. Recebe as linhas do núcleo pelos eventos `log`. */
export function ConsolePage() {
  const [lines, setLines] = useState<LogEntry[]>([]);

  useEffect(() => {
    let unlisten: (() => void) | undefined;
    let cancelled = false;
    void subscribeLauncherEvents((event, data) => {
      if (event === "log") {
        setLines((prev) => [...prev, data as LogEntry].slice(-MAX_LINES));
      }
    }).then((stop) => {
      if (cancelled) {
        stop();
      } else {
        unlisten = stop;
      }
    });
    return () => {
      cancelled = true;
      unlisten?.();
    };
  }, []);
  const [filter, setFilter] = useState<Filter>("all");
  const [query, setQuery] = useState("");
  const [copied, setCopied] = useState(false);

  const visible = useMemo(
    () => lines.filter((l) => (filter === "all" || l.source === filter) && l.text.toLowerCase().includes(query.toLowerCase())),
    [lines, filter, query],
  );

  function clear(): void {
    setLines([]);
  }

  async function copy(): Promise<void> {
    try {
      await navigator.clipboard.writeText(visible.map((l) => l.text).join("\n"));
      setCopied(true);
      setTimeout(() => setCopied(false), 1500);
    } catch {
      setCopied(false);
    }
  }

  return (
    <section className="page">
      <header className="page-head">
        <div>
          <h1>Console</h1>
          <p>Saída do launcher e do Minecraft, em tempo real.</p>
        </div>
        <div className="toolbar">
          <select value={filter} onChange={(e) => setFilter(e.target.value as Filter)} aria-label="Origem">
            <option value="all">Tudo</option>
            <option value="launcher">Launcher</option>
            <option value="game-out">Jogo (saída)</option>
            <option value="game-err">Jogo (erros)</option>
          </select>
          <input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Buscar…" aria-label="Buscar no console" />
          <button className="btn" onClick={() => void copy()} disabled={visible.length === 0}>
            {copied ? "Copiado" : "Copiar"}
          </button>
          <button className="btn btn-ghost" onClick={clear} disabled={lines.length === 0}>Limpar</button>
        </div>
      </header>
      <div className="inline" style={{ justifyContent: "space-between", marginTop: 14 }}>
        <span className="console-count">{visible.length} de {lines.length} linhas</span>
      </div>
      <pre className="console" aria-live="polite">
        {visible.length === 0
          ? <span className="console-empty">Nenhuma linha. Ao jogar, a saída do launcher e do Minecraft aparece aqui.</span>
          : visible.map((l, i) => (
              <div key={`${l.at}-${i}`} className={`log ${l.source}`}>{l.text}</div>
            ))}
      </pre>
    </section>
  );
}
