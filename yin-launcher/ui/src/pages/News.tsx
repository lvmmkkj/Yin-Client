import { useEffect, useState, type ReactNode } from "react";
import { api, type NewsItem, type NewsResult, type ReleaseItem } from "../bridge";
import { errorText } from "../util";
import { Banner } from "../components/Art";
import { YIN_VERSIONS } from "../components/YinToggle";
import { ago, change, highlights, longDate, monthName } from "../release";
import shotInicio from "../assets/inicio.jpg";
import shotMenu from "../assets/menu.jpg";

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

/** Mudanças do launcher agrupadas por mês, na ordem em que vieram. */
function byMonth(items: NewsItem[]): Array<[string, NewsItem[]]> {
  const groups = new Map<string, NewsItem[]>();
  for (const item of items) {
    const month = monthName(item.date);
    groups.set(month, [...(groups.get(month) ?? []), item]);
  }
  return [...groups];
}

export function NewsPage() {
  const [releases, setReleases] = useState<{ items: ReleaseItem[]; error?: string } | null>(null);
  const [commits, setCommits] = useState<NewsResult | null>(null);
  const [tab, setTab] = useState<"client" | "launcher">("client");
  const [open, setOpen] = useState(-1);

  useEffect(() => {
    void api.releases().then(setReleases).catch((e: unknown) => setReleases({ items: [], error: errorText(e) }));
    void api.news().then(setCommits).catch((e: unknown) => setCommits({ items: [], error: errorText(e) }));
  }, []);

  const latest = releases?.items[0];
  const points = latest ? highlights(latest.body) : [];
  const lastChange = commits?.items[0];

  return (
    <section className="page">
      <Banner title="Novidades" text="O que mudou no Yin Client e no launcher." hue={285} seed={33} image={shotInicio} />

      <div className="stats news-stats">
        <div className="stat"><div><strong>{latest?.version ?? "—"}</strong><small>versão atual do client</small></div></div>
        <div className="stat"><div><strong>{latest ? ago(latest.date) : "—"}</strong><small>última versão publicada</small></div></div>
        <div className="stat"><div><strong>{lastChange ? ago(lastChange.date) : "—"}</strong><small>última mudança no launcher</small></div></div>
        <div className="stat"><div><strong>{Object.keys(YIN_VERSIONS).length}</strong><small>versões do Minecraft</small></div></div>
      </div>

      {releases === null && <p className="muted">Carregando…</p>}
      {releases?.error && <p className="alert error">{releases.error}</p>}

      {latest && (
        <article className="card news-hero">
          <img src={shotMenu} alt="" />
          <div className="news-hero-head">
            <span className="release-tag">{latest.version}</span>
            <div>
              <h2>{latest.title}</h2>
              <small className="muted">{longDate(latest.date)} · {ago(latest.date)}</small>
            </div>
          </div>
          {points.length > 0 && (
            <ul className="news-points">
              {points.map((p, i) => (
                <li key={i}>
                  {p.title && <strong>{p.title}</strong>}
                  <span>{p.text}</span>
                </li>
              ))}
            </ul>
          )}
          {points.length === 0 && <Notes body={latest.body} />}
        </article>
      )}

      <div className="segmented" role="tablist">
        <button role="tab" aria-selected={tab === "client"} className={tab === "client" ? "active" : ""} onClick={() => setTab("client")}>Versões anteriores</button>
        <button role="tab" aria-selected={tab === "launcher"} className={tab === "launcher" ? "active" : ""} onClick={() => setTab("launcher")}>Launcher</button>
      </div>

      {tab === "client" ? (
        <div className="stack">
          {releases && !releases.error && releases.items.length < 2 && <p className="muted">Não há versões anteriores publicadas.</p>}
          {releases?.items.slice(1).map((r, i) => (
            <article key={r.version} className={`card release${open === i ? " open" : ""}`}>
              <button className="release-head" onClick={() => setOpen(open === i ? -1 : i)} aria-expanded={open === i}>
                <span className="release-tag">{r.version}</span>
                <span><strong>{r.title}</strong><small>{longDate(r.date)} · {highlights(r.body).length} mudanças</small></span>
                <span className="release-arrow" aria-hidden>⌄</span>
              </button>
              {open === i && <Notes body={r.body} />}
            </article>
          ))}
        </div>
      ) : (
        <div className="stack">
          {commits === null && <p className="muted">Carregando…</p>}
          {commits?.error && <p className="muted small">{commits.error}</p>}
          {byMonth(commits?.items ?? []).map(([month, items]) => (
            <div key={month} className="card">
              <h3 className="month">{month}</h3>
              <ol className="timeline">
                {items.map((c) => {
                  const entry = change(c.message);
                  return (
                    <li key={c.sha}>
                      <span><span className={`badge${entry.fix ? "" : " ok"}`}>{entry.fix ? "Correção" : "Atualização"}</span> {entry.text}</span>
                      <small>{longDate(c.date)}</small>
                    </li>
                  );
                })}
              </ol>
            </div>
          ))}
        </div>
      )}

      <div className="card">
        <h3>Minecraft com Yin Client</h3>
        <div className="inline">
          {Object.entries(YIN_VERSIONS).map(([v, loader]) => <span key={v} className="chip">{v} · {loader === "forge" ? "Forge" : "Fabric"}</span>)}
        </div>
      </div>
    </section>
  );
}
