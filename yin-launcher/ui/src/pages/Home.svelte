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
    <div class="hero-skin" aria-hidden="true"><SkinViewer {skin} {look} label="Seu personagem" /></div>
    <div class="hero-main">
      {#if noInstances || noAccounts}
        <span class="eyebrow">Yin Client {clientVersion !== "—" ? clientVersion : ""}</span>
        <h1>{account ? `Olá, ${account.username}` : "Bem-vindo ao Yin"}</h1>
        <p class="lead">Dois passos e você entra no jogo.</p>
        <div class="steps">
          <button class="btn" class:primary={noAccounts} onclick={() => go("accounts")} disabled={!noAccounts}>{noAccounts ? "1. Adicionar uma conta" : "✓ Conta pronta"}</button>
          <button class="btn" class:primary={!noAccounts && noInstances} onclick={() => go("new")} disabled={!noInstances}>{noInstances ? "2. Criar uma instância" : "✓ Instância pronta"}</button>
        </div>
      {:else}
        <span class="kicker">{selected ? `Minecraft ${selected.minecraftVersion} · ${LOADER_LABEL[selected.loader]}` : ""}</span>
        <h1>{selected?.name ?? "Yin Client"}</h1>
        <button class="big-play" onclick={() => void play()} disabled={!canPlay}>
          {#if busy}<span class="spinner"></span> Preparando{:else}<Icon name="play" /> {inGame ? "Em jogo" : "Jogar"}{/if}
        </button>
        <div class="versions" role="radiogroup" aria-label="Instância">
          {#each ($instances ?? []).slice(0, 5) as i (i.id)}
            <button role="radio" aria-checked={$chosenInstance === i.id} class:on={$chosenInstance === i.id} onclick={() => chosenInstance.set(i.id)} title={i.name}>{i.minecraftVersion}</button>
          {/each}
          {#if ($instances?.length ?? 0) > 5}
            <select bind:value={$chosenInstance} aria-label="Outras instâncias">
              {#each $instances ?? [] as i (i.id)}<option value={i.id}>{i.name} · {i.minecraftVersion}</option>{/each}
            </select>
          {/if}
        </div>
        <div class="meta">
          {#if ($accounts?.length ?? 0) > 1}
            <select bind:value={$chosenAccount} aria-label="Conta">
              {#each $accounts ?? [] as a (a.uuid)}<option value={a.uuid}>{a.username}</option>{/each}
            </select>
          {:else}
            <span>{account?.username} · {account?.kind === "offline" ? "offline" : "Microsoft"}</span>
          {/if}
          <span>·</span><span>{selected ? formatLastPlayed(selected.lastPlayed) : ""}</span>
          <span>·</span><button class="link" onclick={() => go("cosmetics")}>Cosméticos</button>
        </div>
      {/if}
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
  /* Início ao estilo CheatBreaker: tudo centrado, o Jogar sozinho no meio */
  .hero {
    position: relative; isolation: isolate; overflow: hidden;
    display: grid; place-items: center; text-align: center;
    min-height: clamp(18rem, 52vh, 30rem); padding: clamp(1.5rem, 4vw, 3rem) var(--s-4);
  }
  .hero::before {
    content: ""; position: absolute; z-index: -2; left: 50%; top: 50%; width: min(36rem, 90%); aspect-ratio: 1; transform: translate(-50%, -50%);
    border-radius: 50%; background: radial-gradient(closest-side, var(--accent-soft), transparent);
  }
  .hero-skin { position: absolute; z-index: -1; right: 4%; bottom: 0; width: clamp(8rem, 18vw, 14rem); aspect-ratio: 3 / 4; opacity: 0.55; pointer-events: none; }
  .hero-main { display: flex; flex-direction: column; align-items: center; gap: var(--s-3); animation: rise 500ms var(--ease) both; }
  .kicker { font-size: var(--fs-xs); letter-spacing: 0.2em; text-transform: uppercase; color: var(--text-3); }
  .hero h1 { font-size: clamp(2.4rem, 5vw, 4.2rem); font-weight: 600; letter-spacing: -0.04em; line-height: 1; }
  .lead { color: var(--text-2); }
  .steps { display: flex; gap: var(--s-2); flex-wrap: wrap; justify-content: center; }
  .big-play {
    display: inline-flex; align-items: center; justify-content: center; gap: var(--s-3); margin-top: var(--s-3);
    height: 3.9rem; min-width: 15rem; padding: 0 3rem; border: 0; border-radius: var(--r-md); cursor: pointer;
    background: var(--accent); color: var(--accent-text);
    font-size: var(--fs-lg); font-weight: 600; letter-spacing: 0.16em; text-transform: uppercase;
    box-shadow: 0 0 0 1px color-mix(in srgb, var(--accent-hover) 60%, transparent), 0 10px 40px color-mix(in srgb, var(--accent) 40%, transparent);
    transition: background var(--t-fast), transform var(--t-fast) var(--ease);
  }
  .big-play :global(svg) { width: 1em; height: 1em; }
  .big-play:hover:not(:disabled) { background: var(--accent-hover); transform: translateY(-2px); }
  .big-play:active:not(:disabled) { transform: scale(0.97); }
  .big-play:disabled { opacity: 0.6; cursor: default; }
  .versions { display: flex; flex-wrap: wrap; justify-content: center; gap: var(--s-1); margin-top: var(--s-1); }
  .versions button {
    padding: 0.3rem 0.85rem; border-radius: var(--r-pill); cursor: pointer; font-size: var(--fs-xs); font-family: var(--mono);
    background: var(--layer); border: 1px solid transparent; color: var(--text-3);
    transition: background var(--t-fast), color var(--t-fast), border-color var(--t-fast);
  }
  .versions button:hover { color: var(--text); }
  .versions button.on { color: var(--accent); border-color: color-mix(in srgb, var(--accent) 40%, transparent); background: var(--accent-soft); }
  .versions select { width: auto; height: 1.8rem; font-size: var(--fs-xs); }
  .meta { display: flex; align-items: center; gap: var(--s-2); flex-wrap: wrap; justify-content: center; font-size: var(--fs-xs); color: var(--text-3); }
  .meta select { height: 1.8rem; width: auto; font-size: var(--fs-xs); background: transparent; }

  .tools { display: flex; align-items: center; justify-content: flex-end; gap: var(--s-3); }
  .edit { padding: var(--s-3); border: 1px dashed var(--line-strong); border-radius: var(--r-lg); }
  .edit.is-hidden { opacity: 0.6; }
  .edit-bar { display: flex; align-items: center; gap: var(--s-2); margin-bottom: var(--s-3); }

  /* Resumo: uma linha calma, só números e rótulos */
  .stats {
    display: grid; grid-template-columns: repeat(auto-fit, minmax(9rem, 1fr));
    border-top: 1px solid var(--line); border-bottom: 1px solid var(--line); padding: var(--s-2) 0;
  }
  .stat { display: flex; align-items: flex-end; padding: var(--s-3) var(--s-4); text-align: left; border: 0; background: none; color: inherit; position: relative; }
  .stat + .stat::before { content: ""; position: absolute; left: 0; top: 25%; bottom: 25%; width: 1px; background: var(--line); }
  .stat > div { min-width: 0; }
  .stat strong { display: block; font-size: clamp(1.3rem, 2vw, 1.8rem); font-weight: 500; letter-spacing: -0.03em; line-height: 1.1; white-space: nowrap; }
  .stat small { display: block; margin-top: 3px; color: var(--text-3); font-size: 0.66rem; letter-spacing: 0.12em; text-transform: uppercase; }
  .stat-icon { display: none; }
  .pix { cursor: pointer; border-radius: var(--r-md); transition: background var(--t-fast); }
  .pix:hover { background: var(--layer); }
  .pix strong { color: var(--accent); font-size: clamp(1.05rem, 1.6vw, 1.4rem); white-space: normal; }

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
    .hero-skin { display: none; }
    .news { grid-template-columns: 1fr; }
  }
</style>
