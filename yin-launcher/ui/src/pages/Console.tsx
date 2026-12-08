import { useMemo, useState } from "react";
import type { LogEntry } from "../bridge";
import { clearLogs, useLogs } from "../logs";
import { Banner } from "../components/Art";
import { IconCopy, IconTrash } from "../components/Icons";

type Filter = "all" | LogEntry["source"];

/** Console com filtro por origem e busca. */
export function ConsolePage() {
  const lines = useLogs();
  const [filter, setFilter] = useState<Filter>("all");
  const [query, setQuery] = useState("");
  const [copied, setCopied] = useState(false);

  const visible = useMemo(
    () => lines.filter((l) => (filter === "all" || l.source === filter) && l.text.toLowerCase().includes(query.toLowerCase())),
    [lines, filter, query],
  );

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
      <Banner title="Console" text="Saída do launcher e do Minecraft, em tempo real." hue={235} seed={2} />
        <div className="toolbar">
          <select value={filter} onChange={(e) => setFilter(e.target.value as Filter)} aria-label="Origem">
            <option value="all">Tudo</option>
            <option value="launcher">Launcher</option>
            <option value="game-out">Jogo (saída)</option>
            <option value="game-err">Jogo (erros)</option>
          </select>
          <input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Buscar…" aria-label="Buscar no console" />
          <button className="btn" onClick={() => void copy()} disabled={visible.length === 0}>
            <IconCopy /> {copied ? "Copiado" : "Copiar"}
          </button>
          <button className="btn btn-ghost" onClick={clearLogs} disabled={lines.length === 0}><IconTrash /> Limpar</button>
        </div>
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
