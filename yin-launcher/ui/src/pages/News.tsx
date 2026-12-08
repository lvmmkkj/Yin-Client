import { useEffect, useState, type ReactNode } from "react";
import { api, type NewsResult, type ReleaseItem } from "../bridge";
import { errorText } from "../util";
import { Banner } from "../components/Art";
import shotInicio from "../assets/inicio.jpg";

const date = (iso: string) => {
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? "" : d.toLocaleDateString("pt-BR", { day: "numeric", month: "long", year: "numeric" });
};

/** Negrito e links do Markdown viram texto; nada do que vem do GitHub é tratado como HTML. */
function inline(text: string): ReactNode[] {
  return text.replace(/\[([^\]]*)\]\([^)]*\)/g, "$1").replace(/`/g, "").split("**")
    .map((part, i) => (i % 2 ? <strong key={i}>{part}</strong> : part));
}

function Notes({ body }: { body: string }) {
  const blocks: ReactNode[] = [];
  let items: string[] = [];
  const flush = () => {
    if (!items.length) return;
    blocks.push(<ul key={blocks.length}>{items.map((item, i) => <li key={i}>{inline(item)}</li>)}</ul>);
    items = [];
  };
  // Linhas quebradas à mão dentro de um item voltam a ser uma só.
  for (const line of body.replace(/\r/g, "").replace(/\n[ \t]+(?=[^\s*-])/g, " ").split("\n")) {
    const item = /^\s*[-*]\s+(.*)/.exec(line);
    const heading = /^#{1,6}\s*(.*)/.exec(line);
    if (item) {
      items.push(item[1]!);
      continue;
    }
    flush();
    if (heading) blocks.push(<h3 key={blocks.length}>{inline(heading[1]!)}</h3>);
    else if (line.trim()) blocks.push(<p key={blocks.length}>{inline(line)}</p>);
  }
  flush();
  return <div className="notes">{blocks}</div>;
}

export function NewsPage() {
  const [releases, setReleases] = useState<{ items: ReleaseItem[]; error?: string } | null>(null);
  const [commits, setCommits] = useState<NewsResult | null>(null);
  const [open, setOpen] = useState(0);

  useEffect(() => {
    void api.releases().then(setReleases).catch((e: unknown) => setReleases({ items: [], error: errorText(e) }));
    void api.news().then(setCommits).catch((e: unknown) => setCommits({ items: [], error: errorText(e) }));
  }, []);

  return (
    <section className="page">
      <Banner title="Novidades" text="O que mudou no Yin Client e no launcher." hue={285} seed={33} image={shotInicio} />
      <div className="split news-split">
        <div className="stack">
          {releases === null && <p className="muted">Carregando…</p>}
          {releases?.error && <p className="alert error">{releases.error}</p>}
          {releases?.items.map((r, i) => (
            <article key={r.version} className={`card release${open === i ? " open" : ""}`}>
              <button className="release-head" onClick={() => setOpen(open === i ? -1 : i)} aria-expanded={open === i}>
                <span className="release-tag">{r.version}</span>
                <span><strong>{r.title}</strong><small>{date(r.date)}</small></span>
                {i === 0 && <span className="badge ok">Mais recente</span>}
                <span className="release-arrow" aria-hidden>⌄</span>
              </button>
              {open === i && <Notes body={r.body} />}
            </article>
          ))}
        </div>
        <aside className="card">
          <h2>No launcher</h2>
          {commits === null && <p className="muted">Carregando…</p>}
          {commits?.error && <p className="muted small">{commits.error}</p>}
          <ol className="timeline">
            {commits?.items.map((c) => (
              <li key={c.sha}>
                <span>{c.message.replace(/^Yin Launcher:\s*/, "")}</span>
                <small>{date(c.date)}</small>
              </li>
            ))}
          </ol>
        </aside>
      </div>
    </section>
  );
}
