import { useMemo, useState } from "react";
import type { LogEntry } from "../bridge";

type Filter = "all" | LogEntry["source"];

/**
 * Console com filtro por origem e busca. As linhas ainda não chegam do núcleo: a
 * ligação com o evento de log do Tauri é a próxima parte. Enquanto isso, a lista fica vazia.
 */
export function ConsolePage() {
  const [lines] = useState<LogEntry[]>([]);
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
      <header className="page-head">
        <h1>Console</h1>
        <div className="inline">
          <select value={filter} onChange={(e) => setFilter(e.target.value as Filter)} aria-label="Origem">
            <option value="all">Tudo</option>
            <option value="launcher">Launcher</option>
            <option value="game-out">Jogo (saída)</option>
            <option value="game-err">Jogo (erros)</option>
          </select>
          <input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Buscar…" aria-label="Buscar no console" />
          <button className="link" onClick={() => void copy()} disabled={visible.length === 0}>
            {copied ? "Copiado" : "Copiar"}
          </button>
        </div>
      </header>
      <pre className="console" aria-live="polite">
        {visible.length === 0
          ? "Nenhuma linha. Ao jogar, a saída do launcher e do Minecraft aparece aqui."
          : visible.map((l, i) => (
              <div key={`${l.at}-${i}`} className={`log ${l.source}`}>{l.text}</div>
            ))}
      </pre>
    </section>
  );
}
