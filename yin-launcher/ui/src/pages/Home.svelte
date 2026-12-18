<script lang="ts">
  import { onMount } from "svelte";
  import { api, type HomeSection, type NewsItem, type ReleaseItem, type ServerStatusView, type ServerView, type SettingsView, type YinStatusView } from "../lib/bridge";
  import { ago, change, highlights, longDate } from "../lib/release";
  import { errorText, formatLastPlayed, formatPlaytime, LOADER_LABEL } from "../lib/util";
  import { go } from "../lib/nav";
  import { accounts, chosenAccount, chosenInstance, instances, playChosen } from "../lib/play";
  import { running } from "../lib/running";
  import { lookFromSettings, type Look } from "../lib/skin/catalog";
  import { skinFor } from "../lib/skin/view";
  import type { Skin } from "../lib/skin/render";
  import Icon, { type IconName } from "../components/Icon.svelte";
  import Cover from "../components/Cover.svelte";
  import SkinViewer from "../components/SkinViewer.svelte";
  import shotMenu from "../assets/menu.jpg";

  const SECTION_NAME: Record<HomeSection, string> = {
    stats: "Resumo",
    news: "Novidades",
    recent: "Continue jogando",
    servers: "Servidores mais jogados",
  };

  /** Os servidores mais jogados pelo launcher, no máximo 5. Empate: o que foi jogado por último vem primeiro. */
  const topServers = (list: ServerView[]) => [...list]
    .sort((a, b) => (b.playCount ?? 0) - (a.playCount ?? 0) || (b.lastPlayedAt ?? 0) - (a.lastPlayedAt ?? 0))
    .slice(0, 5);

  let yin = $state<YinStatusView | null>(null);
  let servers = $state<ServerView[]>([]);
  let release = $state<ReleaseItem | null>(null);
  let online = $state<{ online: number; recorde: number } | null>(null);
  let look = $state<Look | null>(null);
  let skin = $state<Skin | null>(null);
  let busy = $state(false);
  let notes = $state<string[]>([]);
  let error = $state<string | null>(null);
  let layout = $state<SettingsView | null>(null);
  let editing = $state(false);
  let changes = $state<NewsItem[]>([]);
  let statuses = $state<Record<string, ServerStatusView>>({});
  const asked = new Set<string>();

  // Formulário de servidor novo
  let adding = $state(false);
  let serverName = $state("");
  let serverAddress = $state("");

  // O personagem do início veste os cosméticos da instância escolhida, se estiverem ligados nela.
  $effect(() => {
    const id = $chosenInstance;
    look = null;
    if (!id) return;
    let cancelled = false;
    api.getCosmetics(id).then((found) => { if (!cancelled) look = found.enabled ? lookFromSettings(found.settings) : null; }).catch(() => undefined);
    return () => { cancelled = true; };
  });

  $effect(() => {
    const uuid = $chosenAccount;
    let cancelled = false;
    void skinFor(uuid).then((s) => { if (!cancelled) skin = s; });
    return () => { cancelled = true; };
  });

  // Pergunta uma vez a cada servidor mostrado: ícone e quantas pessoas estão jogando.
  $effect(() => {
    for (const server of topServers(servers)) {
      if (asked.has(server.id)) continue;
      asked.add(server.id);
      void api.serverStatus(server.id).then((status) => (statuses[server.id] = status)).catch(() => undefined);
    }
  });

  onMount(() => {
    void api.getSettings().then((s) => (layout = s)).catch((e: unknown) => (error = errorText(e)));
    void api.news().then((r) => (changes = r.items.slice(0, 4))).catch(() => undefined);
    void api.yinStatus().then((s) => (yin = s)).catch((e: unknown) => (yin = { kind: "unavailable", reason: errorText(e) }));
    void api.listServers().then((s) => (servers = s)).catch((e: unknown) => (error = errorText(e)));
    void api.releases().then((r) => (release = r.items[0] ?? null)).catch(() => undefined);
    const countOnline = () => void api.yinOnline().then((o) => (online = o)).catch(() => (online = null));
    countOnline();
    const timer = window.setInterval(countOnline, 60_000);
    return () => window.clearInterval(timer);
  });

  function arrange(next: Pick<SettingsView, "homeOrder" | "homeHidden">): void {
    if (!layout) return;
    layout = { ...layout, ...next };
    // Lê de novo antes de gravar, para não desfazer o que mudou nas Configurações.
    void api.getSettings().then((current) => api.saveSettings({ ...current, ...next })).catch((e: unknown) => (error = errorText(e)));
  }
  function move(index: number, step: number): void {
    if (!layout) return;
    const order = [...layout.homeOrder];
    const [item] = order.splice(index, 1);
    order.splice(index + step, 0, item!);
    arrange({ homeOrder: order, homeHidden: layout.homeHidden });
  }
  function toggle(id: HomeSection): void {
    if (!layout) return;
    const hidden = layout.homeHidden.includes(id) ? layout.homeHidden.filter((x) => x !== id) : [...layout.homeHidden, id];
    arrange({ homeOrder: layout.homeOrder, homeHidden: hidden });
  }

  async function play(id = $chosenInstance, serverId?: string): Promise<void> {
    busy = true;
    error = null;
    notes = [];
    try {
      notes = await playChosen(id, serverId);
    } catch (e) {
      error = errorText(e);
    } finally {
      busy = false;
    }
  }

  async function saveServer(): Promise<void> {
    if (!serverName.trim() || !serverAddress.trim()) {
      error = "Informe um nome e um endereço para o servidor.";
      return;
    }
    try {
      servers = [...servers, await api.addServer(serverName.trim(), serverAddress.trim())];
      serverName = "";
      serverAddress = "";
      adding = false;
      error = null;
    } catch (e) {
      error = errorText(e);
    }
  }

  const noInstances = $derived($instances !== null && $instances.length === 0);
  const noAccounts = $derived($accounts !== null && $accounts.length === 0);
  const inGame = $derived($running.has($chosenInstance));
  const canPlay = $derived(Boolean($chosenInstance && $chosenAccount) && !busy && !inGame);
  const selected = $derived($instances?.find((i) => i.id === $chosenInstance));
  const account = $derived($accounts?.find((a) => a.uuid === $chosenAccount));
  const minutes = $derived($instances?.reduce((sum, i) => sum + i.playtimeMinutes, 0) ?? 0);
  const clientVersion = $derived(yin && yin.kind !== "unavailable" ? yin.version : release?.version ?? "—");
  const notable = $derived(release ? highlights(release.body) : []);
  const stats = $derived<{ icon: IconName; value: string; label: string }[]>([
    { icon: "clock", value: formatPlaytime(minutes), label: "de jogo" },
    { icon: "layers", value: String($instances?.length ?? "—"), label: "instâncias" },
    { icon: "server", value: String(servers.length), label: "servidores salvos" },
    { icon: "download", value: clientVersion, label: selected ? `client para ${selected.minecraftVersion}` : "versão do client" },
    ...(online && online.online > 0 ? [{ icon: "user" as const, value: String(online.online), label: `online agora · recorde ${online.recorde}` }] : []),
  ]);
</script>

<section class="stack home">
  <header class="hero">
    <svg class="curve" viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true">
      <path d="M62 0 C 44 22, 44 40, 56 52 C 68 64, 70 82, 54 100 L 100 100 L 100 0 Z" />
    </svg>
    <span class="eye eye-dark" aria-hidden="true"></span>
    <span class="eye eye-light" aria-hidden="true"></span>
    <span class="watermark" aria-hidden="true">YIN</span>

    <div class="hero-main">
      <span class="eyebrow">Yin Client {clientVersion !== "—" ? clientVersion : ""}</span>
      <h1><span class="hi">Olá,</span> {account ? account.username : "jogador"}<span class="dot">.</span></h1>

      {#if noInstances || noAccounts}
        <p class="lead">Dois passos e você entra no jogo.</p>
        <div class="steps">
          <button class="btn" class:primary={noAccounts} onclick={() => go("accounts")} disabled={!noAccounts}>{noAccounts ? "1. Adicionar uma conta" : "✓ Conta pronta"}</button>
          <button class="btn" class:primary={!noAccounts && noInstances} onclick={() => go("new")} disabled={!noInstances}>{noInstances ? "2. Criar uma instância" : "✓ Instância pronta"}</button>
        </div>
      {:else}
        <div class="versions" role="radiogroup" aria-label="Instância">
          {#each ($instances ?? []).slice(0, 4) as i (i.id)}
            <button role="radio" aria-checked={$chosenInstance === i.id} class:on={$chosenInstance === i.id} onclick={() => chosenInstance.set(i.id)} title={i.name}>
              <strong>{i.minecraftVersion}</strong><small>{i.name}</small>
            </button>
          {/each}
          {#if ($instances?.length ?? 0) > 4}
            <select bind:value={$chosenInstance} aria-label="Outras instâncias">
              {#each $instances ?? [] as i (i.id)}<option value={i.id}>{i.name} · {i.minecraftVersion}</option>{/each}
            </select>
          {/if}
        </div>
        <div class="launch">
          <button class="big-play" onclick={() => void play()} disabled={!canPlay}>
            <span class="ring"></span>
            {#if busy}<span class="spinner"></span> Preparando{:else}<Icon name="play" /> {inGame ? "Em jogo" : "Jogar"}{/if}
          </button>
          <div class="meta">
            <span>{selected ? `${LOADER_LABEL[selected.loader]} · ${formatLastPlayed(selected.lastPlayed)}` : ""}</span>
            {#if ($accounts?.length ?? 0) > 1}
              <select bind:value={$chosenAccount} aria-label="Conta">
                {#each $accounts ?? [] as a (a.uuid)}<option value={a.uuid}>{a.username}</option>{/each}
              </select>
            {:else}
              <span>{account?.username} · {account?.kind === "offline" ? "offline" : "Microsoft"}</span>
            {/if}
          </div>
        </div>
      {/if}
    </div>

    <div class="hero-skin">
      <div class="viewer"><SkinViewer {skin} {look} label="Seu personagem" /></div>
      <button class="wear" onclick={() => go("cosmetics")}><Icon name="shirt" /> Cosméticos</button>
    </div>
  </header>

  {#if error}<p class="alert error">{error}</p>{/if}
  {#if notes.length > 0}<ul class="alert info">{#each notes as n (n)}<li>{n}</li>{/each}</ul>{/if}

  <div class="tools">
    {#if editing}<span class="muted small grow">Use as setas para mudar a ordem. Esconder tira a seção do Início.</span>{/if}
    <button class="btn sm" class:primary={editing} onclick={() => (editing = !editing)} disabled={!layout}>
      <Icon name="sliders" /> {editing ? "Concluir" : "Organizar o Início"}
    </button>
  </div>

  {#each layout?.homeOrder ?? [] as id, index (id)}
    {@const hidden = layout!.homeHidden.includes(id)}
    {#if editing || !hidden}
      <section class:edit={editing} class:is-hidden={hidden}>
        {#if editing}
          <div class="edit-bar">
            <strong class="grow">{SECTION_NAME[id]}{hidden ? " (escondida)" : ""}</strong>
            <button class="btn sm icon" onclick={() => move(index, -1)} disabled={index === 0} aria-label={`Subir ${SECTION_NAME[id]}`}>↑</button>
            <button class="btn sm icon" onclick={() => move(index, 1)} disabled={index === layout!.homeOrder.length - 1} aria-label={`Descer ${SECTION_NAME[id]}`}>↓</button>
            <button class="btn sm" onclick={() => toggle(id)}>{hidden ? "Mostrar" : "Esconder"}</button>
          </div>
        {/if}
        {#if !hidden}
          {#if id === "stats"}
            <div class="stats">
              {#each stats as st (st.label)}
                <div class="stat"><span class="stat-icon"><Icon name={st.icon} /></span><div><strong>{st.value}</strong><small>{st.label}</small></div></div>
              {/each}
              <button type="button" class="stat pix" onclick={() => void api.openSupport()}>
                <span class="stat-icon"><Icon name="heart" /></span><div><strong>Apoie o Yin</strong><small>qualquer Pix ajuda</small></div>
              </button>
            </div>
          {:else if id === "news"}
            <div class="section-head"><h2>Novidades</h2><button class="link" onclick={() => go("news")}>Ver tudo →</button></div>
            <div class="news" class:single={changes.length === 0}>
              <button class="release glass" onclick={() => go("news")}>
                <img src={shotMenu} alt="" />
                <span class="release-body">
                  <small class="muted">{release ? `Última versão · ${ago(release.date)}` : "Yin Client"}</small>
                  <strong>{release?.title ?? "Sem notas de versão no momento"}</strong>
                  {#each notable.slice(0, 3) as h, i (i)}<span class="point small">{h.title || h.text}</span>{/each}
                  {#if notable.length > 3}<em class="xs muted">e mais {notable.length - 3} mudanças</em>{/if}
                </span>
              </button>
              {#if changes.length > 0}
                <div class="card changes">
                  <h3>No launcher</h3>
                  <ul>
                    {#each changes as c (c.sha)}<li><span>{change(c.message).text}</span><small class="faint">{longDate(c.date)}</small></li>{/each}
                  </ul>
                </div>
              {/if}
            </div>
          {:else if id === "recent"}
            {#if $instances && $instances.length > 0}
              <div class="section-head"><h2>Continue jogando</h2><button class="link" onclick={() => go("instances")}>Ver todas →</button></div>
              <div class="recent">
                {#each $instances.slice(0, 3) as i (i.id)}
                  <article class="recent-card">
                    <Cover version={i.minecraftVersion} />
                    <button class="recent-info" onclick={() => go("instance", i.id)} title="Configurar">
                      <strong>{i.name}</strong>
                      <small class="muted">{i.minecraftVersion} · {LOADER_LABEL[i.loader]} · {formatLastPlayed(i.lastPlayed)}</small>
                    </button>
                    <button class="btn play icon" onclick={() => void play(i.id)} disabled={busy || !$chosenAccount || $running.has(i.id)} aria-label={$running.has(i.id) ? `${i.name} em jogo` : `Jogar ${i.name}`}><Icon name="play" /></button>
                  </article>
                {/each}
              </div>
            {:else}
              <p class="muted small">Crie uma instância para ela aparecer aqui.</p>
            {/if}
          {:else if id === "servers"}
            <div class="section-head"><h2>Servidores mais jogados</h2></div>
            <div class="servers">
              {#each topServers(servers) as s (s.id)}
                {@const status = statuses[s.id]}
                {@const icon = status?.favicon ?? s.favicon}
                <article class="server glass">
                  <div class="server-top">
                    <div class="server-icon" aria-hidden="true">{#if icon}<img src={icon} alt="" />{:else}<Icon name="server" />{/if}</div>
                    <div class="server-body">
                      <strong>{s.name}</strong>
                      <span class="xs muted mono">{s.port === 25565 ? s.host : `${s.host}:${s.port}`}</span>
                      <span class="xs" class:up={status?.reachable} class:muted={!status?.reachable}>
                        {!status ? "Verificando…" : status.reachable ? `${status.online.toLocaleString("pt-BR")} jogando` : "Sem resposta"}
                      </span>
                    </div>
                  </div>
                  <div class="inline">
                    <button class="btn sm play grow" onclick={() => void play($chosenInstance, s.id)} disabled={!canPlay}><Icon name="play" /> Entrar</button>
                    <button class="btn sm ghost icon" aria-label={`Remover ${s.name}`} title="Remover"
                      onclick={() => void api.removeServer(s.id).then(() => (servers = servers.filter((x) => x.id !== s.id))).catch((e: unknown) => (error = errorText(e)))}>
                      <Icon name="trash" />
                    </button>
                  </div>
                </article>
              {/each}
              {#if adding}
                <div class="server glass stack">
                  <input bind:value={serverName} placeholder="Nome" maxlength="40" aria-label="Nome do servidor" />
                  <input bind:value={serverAddress} placeholder="endereço ou endereço:porta" aria-label="Endereço do servidor" onkeydown={(e) => { if (e.key === "Enter") void saveServer(); }} />
                  <div class="inline">
                    <button class="btn sm primary" onclick={() => void saveServer()}>Salvar</button>
                    <button class="btn sm ghost" onclick={() => (adding = false)}>Cancelar</button>
                  </div>
                </div>
              {:else}
                <button class="server add" onclick={() => (adding = true)}><Icon name="plus" /> Adicionar servidor</button>
              {/if}
            </div>
          {/if}
        {/if}
      </section>
    {/if}
  {/each}
</section>

<style>
  .home { gap: var(--s-6); }
  .home :global(.section-head h2) { font-size: clamp(1.3rem, 2vw, 1.9rem); font-weight: 700; letter-spacing: -0.04em; }
  /* O hero é o símbolo aberto: lado escuro com o texto, lado claro em curva com o personagem. */
  .hero {
    position: relative; overflow: hidden; isolation: isolate;
    display: grid; grid-template-columns: minmax(0, 1.3fr) minmax(0, 1fr); align-items: stretch;
    min-height: clamp(19rem, 56vh, 34rem);
    border-radius: var(--r-lg); border: 1px solid var(--line); background: var(--bg-2);
  }
  .curve { position: absolute; inset: 0; width: 100%; height: 100%; z-index: -1; fill: var(--ink); animation: sweep 700ms var(--ease) both; }
  .eye { position: absolute; z-index: -1; width: clamp(2.4rem, 5vw, 4.2rem); aspect-ratio: 1; border-radius: 50%; animation: pop 500ms 350ms var(--ease) both; }
  .eye-dark { right: 9%; top: 12%; background: var(--bg-2); }
  .eye-light { left: 44%; bottom: 10%; background: var(--accent); box-shadow: 0 0 40px color-mix(in srgb, var(--accent) 60%, transparent); }
  .watermark {
    position: absolute; z-index: -1; left: -0.04em; bottom: -0.22em;
    font-size: clamp(9rem, 22vw, 20rem); font-weight: 700; line-height: 1; letter-spacing: -0.06em;
    color: transparent; -webkit-text-stroke: 1px var(--line-strong); pointer-events: none;
    animation: fade 900ms var(--ease) both;
  }
  .hero-main { display: flex; flex-direction: column; justify-content: center; gap: var(--s-4); padding: clamp(1.75rem, 4vw, 3.75rem); animation: rise 500ms 100ms var(--ease) both; }
  .hero h1 { font-size: clamp(2.6rem, 6vw, 5.4rem); font-weight: 700; letter-spacing: -0.05em; line-height: 0.95; overflow-wrap: anywhere; }
  .hi { display: block; font-size: 0.38em; font-weight: 500; letter-spacing: -0.02em; color: var(--text-2); margin-bottom: 0.2em; }
  .dot { color: var(--accent); }
  .lead { color: var(--text-2); }
  .steps { display: flex; gap: var(--s-2); flex-wrap: wrap; }

  .versions { display: flex; flex-wrap: wrap; gap: var(--s-2); }
  .versions button {
    display: flex; flex-direction: column; align-items: flex-start; min-width: 6.5rem; max-width: 11rem;
    padding: var(--s-2) var(--s-3); border-radius: var(--r-md); cursor: pointer; text-align: left;
    background: transparent; border: 1px solid var(--line-strong); color: var(--text-2);
    transition: background var(--t-fast), color var(--t-fast), border-color var(--t-fast), transform var(--t-fast) var(--ease);
  }
  .versions button:hover { color: var(--text); border-color: var(--text-3); transform: translateY(-1px); }
  .versions button.on { background: var(--ink); color: var(--ink-text); border-color: var(--ink); }
  .versions strong { font-size: var(--fs-lg); letter-spacing: -0.02em; }
  .versions small { font-size: var(--fs-xs); opacity: 0.7; max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .versions select { width: auto; align-self: stretch; height: auto; }

  .launch { display: flex; flex-wrap: wrap; align-items: center; gap: var(--s-4); }
  .meta { display: flex; flex-direction: column; gap: 2px; font-size: var(--fs-xs); color: var(--text-3); }
  .meta select { height: 1.9rem; font-size: var(--fs-xs); width: auto; background: transparent; }
  .big-play {
    position: relative; display: inline-flex; align-items: center; gap: var(--s-3);
    height: 4.4rem; padding: 0 3rem; border: 0; border-radius: var(--r-md); cursor: pointer;
    background: var(--accent); color: var(--accent-text);
    font-size: var(--fs-xl); font-weight: 700; letter-spacing: 0.2em; text-transform: uppercase;
    box-shadow: 0 16px 40px color-mix(in srgb, var(--accent) 40%, transparent);
    transition: background var(--t-fast), transform var(--t-fast) var(--ease);
  }
  .ring { position: absolute; inset: -5px; border-radius: calc(var(--r-md) + 5px); border: 1px solid color-mix(in srgb, var(--accent) 55%, transparent); animation: breathe 2.4s ease-in-out infinite; pointer-events: none; }
  .big-play :global(svg) { width: 1em; height: 1em; }
  .big-play:hover:not(:disabled) { background: var(--accent-hover); transform: translateY(-2px); }
  .big-play:active:not(:disabled) { transform: scale(0.97); }
  .big-play:disabled { opacity: 0.6; cursor: default; }
  .big-play:disabled .ring { display: none; }

  .hero-skin { position: relative; display: flex; flex-direction: column; align-items: center; justify-content: flex-end; padding: var(--s-5) var(--s-4) var(--s-4) 14%; animation: rise 600ms 250ms var(--ease) both; }
  .hero-skin::before { content: ""; position: absolute; left: 32%; right: 14%; bottom: 3rem; height: 1.3rem; border-radius: 50%; background: radial-gradient(closest-side, rgba(0, 0, 0, 0.35), transparent); }
  .viewer { position: relative; width: 100%; flex: 1; min-height: 14rem; max-height: 26rem; }
  .wear { display: inline-flex; align-items: center; gap: var(--s-1); border: 0; background: none; cursor: pointer; font-size: var(--fs-xs); color: var(--ink-2); letter-spacing: 0.08em; text-transform: uppercase; }
  .wear :global(svg) { width: 1em; height: 1em; }
  .wear:hover { color: var(--ink-text); }

  @keyframes sweep { from { clip-path: inset(0 0 0 100%); } to { clip-path: inset(0 0 0 0); } }
  @keyframes pop { from { transform: scale(0); } to { transform: scale(1); } }
  @keyframes breathe { 0%, 100% { opacity: 0.2; transform: scale(1); } 50% { opacity: 0.9; transform: scale(1.04); } }
  :global(:root[data-motion="reduced"]) .ring { animation: none; }

  .tools { display: flex; align-items: center; justify-content: flex-end; gap: var(--s-3); }
  .edit { padding: var(--s-3); border: 1px dashed var(--line-strong); border-radius: var(--r-lg); }
  .edit.is-hidden { opacity: 0.6; }
  .edit-bar { display: flex; align-items: center; gap: var(--s-2); margin-bottom: var(--s-3); }

  /* Faixa invertida: o lado claro do símbolo, com números grandes */
  .stats {
    display: grid; grid-template-columns: repeat(auto-fit, minmax(9rem, 1fr));
    background: var(--ink); color: var(--ink-text); border-radius: var(--r-lg); padding: var(--s-2);
  }
  .stat { display: flex; align-items: flex-end; padding: var(--s-4); text-align: left; border: 0; background: none; color: inherit; position: relative; }
  .stat + .stat::before { content: ""; position: absolute; left: 0; top: 20%; bottom: 20%; width: 1px; background: color-mix(in srgb, var(--ink-text) 12%, transparent); }
  .stat > div { min-width: 0; }
  .stat strong { display: block; font-size: clamp(1.5rem, 2.6vw, 2.4rem); font-weight: 700; letter-spacing: -0.05em; line-height: 1.05; white-space: nowrap; }
  .stat small { display: block; margin-top: 2px; color: var(--ink-2); font-size: 0.66rem; letter-spacing: 0.12em; text-transform: uppercase; }
  .stat-icon { display: none; }
  .pix { cursor: pointer; border-radius: var(--r-md); transition: background var(--t-fast); }
  .pix:hover { background: color-mix(in srgb, var(--ink-text) 7%, transparent); }
  .pix strong { color: var(--accent); font-size: clamp(1.1rem, 1.8vw, 1.6rem); white-space: normal; }

  .news { display: grid; grid-template-columns: minmax(0, 1.4fr) minmax(0, 1fr); gap: var(--s-3); }
  .news.single { grid-template-columns: 1fr; }
  .release { display: grid; grid-template-columns: 40% 1fr; overflow: hidden; padding: 0; color: inherit; text-align: left; cursor: pointer; transition: background var(--t-fast); }
  .release:hover { background: var(--glass-strong); }
  .release img { width: 100%; height: 100%; object-fit: cover; }
  .release-body { display: flex; flex-direction: column; gap: var(--s-1); padding: var(--s-4); }
  .point::before { content: "• "; color: var(--accent); }
  .changes ul { list-style: none; margin: var(--s-2) 0 0; padding: 0; display: grid; gap: var(--s-2); }
  .changes li { display: flex; flex-direction: column; font-size: var(--fs-sm); }

  .recent { display: grid; grid-template-columns: repeat(auto-fill, minmax(14rem, 1fr)); gap: var(--s-3); }
  .recent-card {
    position: relative; overflow: hidden; display: flex; align-items: center; gap: var(--s-3); flex-wrap: wrap;
    border-radius: var(--r-lg); border: 1px solid var(--line); background: var(--glass);
    transition: transform var(--t-base) var(--ease), border-color var(--t-fast);
  }
  .recent-card:hover { transform: translateY(-3px); border-color: var(--line-strong); }
  .recent-card :global(.cover) { width: 100%; }
  .recent-info { flex: 1; min-width: 0; display: flex; flex-direction: column; background: none; border: 0; text-align: left; cursor: pointer; padding: var(--s-3) 0 var(--s-3) var(--s-4); }
  .recent-info strong, .recent-info small { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .recent-info:hover strong { color: var(--accent); }
  .recent-card > .btn { margin-right: var(--s-3); }

  .servers { display: grid; grid-template-columns: repeat(auto-fill, minmax(13.5rem, 1fr)); gap: var(--s-3); }
  .server { display: flex; flex-direction: column; gap: var(--s-3); padding: var(--s-3); border-radius: var(--r-md); }
  .server-top { display: flex; gap: var(--s-3); min-width: 0; }
  .server-icon { width: 2.6rem; height: 2.6rem; border-radius: var(--r-sm); overflow: hidden; display: grid; place-items: center; background: var(--layer); flex-shrink: 0; image-rendering: pixelated; }
  .server-icon img { width: 100%; height: 100%; }
  .server-body { display: flex; flex-direction: column; min-width: 0; }
  .server-body > * { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .up { color: var(--ok); }
  .server.add {
    align-items: center; justify-content: center; flex-direction: row; min-height: 7rem;
    background: transparent; border: 1px dashed var(--line-strong); color: var(--text-2); cursor: pointer;
    transition: color var(--t-fast), border-color var(--t-fast);
  }
  .server.add :global(svg) { width: 1.1rem; height: 1.1rem; }
  .server.add:hover { color: var(--accent); border-color: var(--accent); }

  @media (max-width: 760px) {
    .hero { grid-template-columns: 1fr; min-height: 0; }
    .curve, .eye, .hero-skin { display: none; }
    .hero-skin { display: none; }
    .news { grid-template-columns: 1fr; }
  }
</style>
