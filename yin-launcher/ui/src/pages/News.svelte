<script lang="ts">
  import { onMount } from "svelte";
  import { api, type NewsItem, type NewsResult, type ReleaseItem } from "../lib/bridge";
  import { errorText } from "../lib/util";
  import { ago, change, highlights, longDate, monthName } from "../lib/release";
  import { YIN_VERSIONS } from "../lib/yin";
  import Icon, { type IconName } from "../components/Icon.svelte";
  import Notes from "../components/Notes.svelte";
  import PageHead from "../components/PageHead.svelte";
  import shotInicio from "../assets/inicio.jpg";
  import shotMenu from "../assets/menu.jpg";

  let releases = $state<{ items: ReleaseItem[]; error?: string } | null>(null);
  let commits = $state<NewsResult | null>(null);
  let tab = $state<"client" | "launcher">("client");
  let open = $state(-1);

  onMount(() => {
    void api.releases().then((r) => (releases = r)).catch((e: unknown) => (releases = { items: [], error: errorText(e) }));
    void api.news().then((r) => (commits = r)).catch((e: unknown) => (commits = { items: [], error: errorText(e) }));
  });

  /** A descrição vem logo depois do nome em negrito; vira uma frase com maiúscula. */
  const sentence = (text: string) => text.charAt(0).toUpperCase() + text.slice(1);

  /** Um ícone pelo assunto da mudança. */
  function iconFor(text: string): IconName {
    const subjects: Array<[RegExp, IconName]> = [
      [/^cosm|capa|asa/i, "shirt"],
      [/skin|personagem|conta/i, "user"],
      [/vers(ão|ões)/i, "download"],
      [/menu|tela|hud|painel/i, "layers"],
      [/borda|cor|visual|tema/i, "palette"],
      [/fps|desempenho|trav|potion|efeito/i, "bolt"],
    ];
    return subjects.find(([pattern]) => pattern.test(text))?.[1] ?? "sliders";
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

  const latest = $derived(releases?.items[0]);
  const points = $derived(latest ? highlights(latest.body) : []);
  const lastChange = $derived(commits?.items[0]);
</script>

<section class="stack">
  <PageHead title="Novidades" text="O que mudou no Yin Client e no launcher." hue={285} seed={33} image={shotInicio} />

  {#if releases === null}<div class="skeleton" style="height:16rem"></div>{/if}
  {#if releases?.error}<p class="alert error">{releases.error}</p>{/if}

  {#if latest}
    <div class="layout">
      <article class="card stack">
        <header class="head">
          <span class="tag">{latest.version}</span>
          <div class="grow"><h2>O que há de novo</h2><small class="muted">{latest.title} · {longDate(latest.date)}</small></div>
          <span class="chip ok">{ago(latest.date)}</span>
        </header>
        {#if points.length > 0}
          <ul class="list">
            {#each points as p, i (i)}
              <li>
                <span class="icon" aria-hidden="true"><Icon name={iconFor(`${p.title} ${p.text}`)} /></span>
                <div><strong>{p.title || p.text}</strong>{#if p.title}<p class="small muted">{sentence(p.text)}</p>{/if}</div>
              </li>
            {/each}
          </ul>
        {:else}<Notes body={latest.body} />{/if}
      </article>

      <aside class="stack">
        <figure class="card shot">
          <img src={shotMenu} alt="Menu de módulos do Yin Client" />
          <figcaption class="xs muted">Menu de módulos dentro do jogo</figcaption>
        </figure>
        <div class="card stack">
          <h3>Agora</h3>
          <dl class="facts">
            <div><dt>Client</dt><dd>{latest.version}</dd></div>
            <div><dt>Publicado</dt><dd>{ago(latest.date)}</dd></div>
            {#if lastChange}<div><dt>Launcher atualizado</dt><dd>{ago(lastChange.date)}</dd></div>{/if}
          </dl>
          <h3>Minecraft com Yin Client</h3>
          <div class="inline">
            {#each Object.entries(YIN_VERSIONS) as [v, loader] (v)}<span class="chip" title={loader === "forge" ? "Forge" : "Fabric"}>{v}</span>{/each}
          </div>
        </div>
      </aside>
    </div>
  {/if}

  <div class="segmented" role="tablist">
    <button role="tab" aria-selected={tab === "client"} onclick={() => (tab = "client")}>Versões anteriores</button>
    <button role="tab" aria-selected={tab === "launcher"} onclick={() => (tab = "launcher")}>Launcher</button>
  </div>

  {#if tab === "client"}
    <div class="stack">
      {#if releases && !releases.error && releases.items.length < 2}<p class="muted">Não há versões anteriores publicadas.</p>{/if}
      {#each releases?.items.slice(1) ?? [] as r, i (r.version)}
        <article class="card release">
          <button class="release-head" onclick={() => (open = open === i ? -1 : i)} aria-expanded={open === i}>
            <span class="tag">{r.version}</span>
            <span class="grow"><strong>{r.title}</strong><small class="muted">{longDate(r.date)} · {highlights(r.body).length} mudanças</small></span>
            <span class="arrow" class:turned={open === i}><Icon name="chevron" /></span>
          </button>
          {#if open === i}<div class="release-body"><Notes body={r.body} /></div>{/if}
        </article>
      {/each}
    </div>
  {:else}
    <div class="stack">
      {#if commits === null}<div class="skeleton" style="height:10rem"></div>{/if}
      {#if commits?.error}<p class="muted small">{commits.error}</p>{/if}
      {#each byMonth(commits?.items ?? []) as [month, items] (month)}
        <div class="card">
          <h3 class="month">{month}</h3>
          <ol class="timeline">
            {#each items as c (c.sha)}
              {@const entry = change(c.message)}
              <li>
                <span><span class="chip" class:ok={!entry.fix}>{entry.fix ? "Correção" : "Atualização"}</span> {entry.text}</span>
                <small class="faint">{longDate(c.date)}</small>
              </li>
            {/each}
          </ol>
        </div>
      {/each}
    </div>
  {/if}
</section>

<style>
  .layout { display: grid; grid-template-columns: minmax(0, 1.6fr) minmax(0, 1fr); gap: var(--s-3); align-items: start; }
  .head { display: flex; align-items: center; gap: var(--s-3); }
  .tag { padding: var(--s-1) var(--s-3); border-radius: var(--r-sm); background: var(--accent-soft); color: var(--accent); font-weight: 600; font-size: var(--fs-sm); white-space: nowrap; }
  .list { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--s-3); }
  .list li { display: flex; gap: var(--s-3); }
  .icon { width: 2rem; height: 2rem; border-radius: var(--r-sm); display: grid; place-items: center; background: var(--layer); color: var(--accent); flex-shrink: 0; }
  .icon :global(svg) { width: 1rem; height: 1rem; }
  .shot { margin: 0; padding: var(--s-2); }
  .shot img { border-radius: var(--r-md); }
  .shot figcaption { padding: var(--s-2) var(--s-1) 0; }
  .facts { margin: 0; display: grid; gap: var(--s-1); }
  .facts div { display: flex; justify-content: space-between; font-size: var(--fs-sm); }
  .facts dt { color: var(--text-2); }
  .facts dd { margin: 0; font-weight: 500; }
  .release { padding: 0; overflow: hidden; }
  .release-head { width: 100%; display: flex; align-items: center; gap: var(--s-3); padding: var(--s-3) var(--s-4); background: none; border: 0; cursor: pointer; text-align: left; }
  .release-head:hover { background: var(--layer); }
  .release-head small { display: block; }
  .arrow { transition: transform var(--t-base) var(--ease); color: var(--text-2); }
  .arrow :global(svg) { width: 1.1rem; height: 1.1rem; }
  .arrow.turned { transform: rotate(180deg); }
  .release-body { padding: 0 var(--s-4) var(--s-4); animation: rise var(--t-base) var(--ease); }
  .month { margin-bottom: var(--s-2); text-transform: capitalize; }
  .timeline { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--s-2); }
  .timeline li { display: flex; justify-content: space-between; gap: var(--s-3); font-size: var(--fs-sm); }
  .timeline small { white-space: nowrap; }
  @media (max-width: 860px) { .layout { grid-template-columns: 1fr; } }
</style>
