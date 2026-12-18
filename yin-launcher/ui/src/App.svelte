<script lang="ts">
  import { onMount, type Component } from "svelte";
  import { getCurrentWindow } from "@tauri-apps/api/window";
  import { api, applyLauncherUpdate, launcherUpdate, setMinimized, subscribeLauncherEvents } from "./lib/bridge";
  import { applyAppearance } from "./lib/appearance";
  import { startLogs } from "./lib/logs";
  import { startRunning } from "./lib/running";
  import { progress, startProgress } from "./lib/progress";
  import { go, nav as route, type Page } from "./lib/nav";
  import { accounts, chosenAccount, refreshPlay } from "./lib/play";
  import Icon, { type IconName } from "./components/Icon.svelte";
  import Face from "./components/Face.svelte";
  import PlayDock from "./components/PlayDock.svelte";
  import YinMark from "./components/YinMark.svelte";
  import Home from "./pages/Home.svelte";

  // Só o Início entra na abertura; as outras telas são carregadas quando visitadas.
  const LAZY: Partial<Record<Page, () => Promise<{ default: Component<any> }>>> = {
    instances: () => import("./pages/Instances.svelte"),
    instance: () => import("./pages/Instance.svelte"),
    new: () => import("./pages/NewInstance.svelte"),
    mods: () => import("./pages/Mods.svelte"),
    news: () => import("./pages/News.svelte"),
    cosmetics: () => import("./pages/Cosmetics.svelte"),
    accounts: () => import("./pages/Accounts.svelte"),
    console: () => import("./pages/Console.svelte"),
    settings: () => import("./pages/Settings.svelte"),
  };

  const MAIN: { id: Page; label: string; icon: IconName }[] = [
    { id: "home", label: "Início", icon: "home" },
    { id: "instances", label: "Versões", icon: "layers" },
    { id: "mods", label: "Mods", icon: "puzzle" },
    { id: "cosmetics", label: "Cosméticos", icon: "shirt" },
    { id: "news", label: "Novidades", icon: "news" },
  ];
  const EXTRA: { id: Page; label: string; icon: IconName }[] = [
    { id: "console", label: "Console", icon: "terminal" },
    { id: "settings", label: "Configurações", icon: "gear" },
  ];

  // Nova instância e Configurar ficam dentro de Versões, então a aba continua marcada.
  const active = $derived($route.page === "instance" || $route.page === "new" ? "instances" : $route.page);
  const me = $derived($accounts?.find((a) => a.uuid === $chosenAccount));

  let update = $state<{ version: string; busy: boolean; error?: string } | null>(null);
  function install(version: string): void {
    update = { version, busy: true };
    void applyLauncherUpdate().catch((e) => (update = { version, busy: false, error: String(e) }));
  }

  // Botões da barra própria (a janela não tem a barra do Windows).
  const win = () => getCurrentWindow();

  // Os 4 temas de destaque da barra, como no protótipo. Cada um vira um acento salvo nas configurações.
  const THEME_DOTS: { id: string; label: string; color: string }[] = [
    { id: "mono", label: "Yin Mono", color: "#e2e8f0" },
    { id: "sky", label: "Moonlight Cyan", color: "#38bdf8" },
    { id: "violet", label: "Void Amethyst", color: "#a78bfa" },
    { id: "ruby", label: "Crimson Eclipse", color: "#fb7185" },
  ];
  let accent = $state("mono");
  async function setAccent(id: string): Promise<void> {
    const s = await api.getSettings();
    const next = await api.saveSettings({ ...s, accent: id as typeof s.accent });
    accent = next.accent;
    applyAppearance(next);
  }

  onMount(() => {
    startLogs();
    startRunning();
    startProgress();
    void api.getSettings().then((s) => { applyAppearance(s); accent = s.accent; }).catch(() => undefined);
    void refreshPlay().catch(() => undefined);

    // Atualização do próprio launcher: instala sozinho na abertura.
    void launcherUpdate().then((found) => {
      if (!found) return;
      if (found.auto) install(found.version);
      else update = { version: found.version, busy: false };
    }).catch(() => undefined);

    // O que fazer com a janela quando o jogo abre e fecha (Configurações → Jogo).
    let stop: () => void = () => undefined;
    let cancelled = false;
    let minimized = false;
    void subscribeLauncherEvents((event) => {
      if (event === "started") {
        void api.getSettings().then(async (s) => {
          if (s.consoleOnPlay) go("console");
          if (s.minimizeOnPlay) {
            minimized = true;
            await setMinimized(true);
          }
        });
      } else if (event === "exited" && minimized) {
        minimized = false;
        void setMinimized(false);
      }
    }).then((off) => (cancelled ? off() : (stop = off)));
    return () => { cancelled = true; stop(); };
  });

  // Ao trocar de tela, instâncias e contas podem ter mudado.
  $effect(() => { void $route.page; void refreshPlay().catch(() => undefined); });

  const percent = $derived($progress && $progress.total > 0 ? Math.min(100, Math.round(($progress.done / $progress.total) * 100)) : null);
</script>

<div class="backdrop" aria-hidden="true">
  <div class="photo"></div>
</div>

<div class="shell">
  <header class="titlebar" data-tauri-drag-region>
    <div class="brand" data-tauri-drag-region>
      <YinMark size="1rem" /><span>Yin Launcher</span>
      <span class="badge">v{__APP_VERSION__}</span>
    </div>
    <div class="right-bar">
      <div class="themes" title="Tema do Launcher">
        {#each THEME_DOTS as t (t.id)}
          <button class="dot" class:on={accent === t.id} style:background={t.color} title={t.label} aria-label={t.label} aria-pressed={accent === t.id} onclick={() => void setAccent(t.id)}></button>
        {/each}
      </div>
    <div class="window-controls">
      <button class="wc" onclick={() => void win().minimize()} aria-label="Minimizar" title="Minimizar"><Icon name="minus" /></button>
      <button class="wc" onclick={() => void win().toggleMaximize()} aria-label="Maximizar" title="Maximizar"><Icon name="square" /></button>
      <button class="wc close" onclick={() => void win().close()} aria-label="Fechar" title="Fechar"><Icon name="x" /></button>
    </div>
    </div>
  </header>

  <aside class="side" aria-label="Navegação">
    <nav>
      {#each MAIN as tab (tab.id)}
        <button class="item" class:active={active === tab.id} aria-current={active === tab.id ? "page" : undefined} onclick={() => go(tab.id)}>
          <Icon name={tab.icon} /><span>{tab.label}</span>
        </button>
      {/each}
      <div class="sep" aria-hidden="true"></div>
      {#each EXTRA as tab (tab.id)}
        <button class="item" class:active={active === tab.id} aria-current={active === tab.id ? "page" : undefined} onclick={() => go(tab.id)}>
          <Icon name={tab.icon} /><span>{tab.label}</span>
        </button>
      {/each}
    </nav>

    <button class="account" class:active={active === "accounts"} onclick={() => go("accounts")} title={me ? `${me.username} · Contas` : "Contas"}>
      {#if me}<Face uuid={me.uuid} revision={0} name={me.username} />{:else}<span class="avatar-empty"><Icon name="user" /></span>{/if}
      <span class="who">
        <b>{me ? me.username : "Entrar"}</b>
        <small>{me ? "Conta ativa" : "Adicionar conta"}</small>
      </span>
    </button>
  </aside>

  <main class="content">
    {#if update}
      <div class="alert info update" role="status">
        <span class="grow">
          {update.busy ? `Atualizando o Yin Launcher para a ${update.version}… ele reabre sozinho.` : update.error ?? `O Yin Launcher ${update.version} está disponível.`}
        </span>
        {#if !update.busy}<button class="btn sm primary" onclick={() => install(update!.version)}>Atualizar agora</button>{/if}
      </div>
    {/if}

    {#key $route}
      <div class="page">
        {#if $route.page === "home"}
          <Home />
        {:else}
          {#await LAZY[$route.page]!()}
            <div class="loading"><div class="skeleton" style="height:4rem"></div><div class="skeleton" style="height:14rem"></div></div>
          {:then mod}
            <mod.default instanceId={$route.instanceId} />
          {:catch e}
            <p class="alert error">Não foi possível abrir esta tela: {String(e)}</p>
          {/await}
        {/if}
      </div>
    {/key}
  </main>

  <div class="dock-slot"><PlayDock /></div>
</div>

{#if $progress}
  <div class="progress" role="progressbar" aria-valuenow={percent ?? undefined} aria-valuemin="0" aria-valuemax="100" aria-label={$progress.stage}>
    <div class="between small">
      <span class="grow ellipsis">{$progress.stage}</span>
      <span class="mono">{percent !== null ? `${percent}%` : "…"}</span>
    </div>
    <div class="bar"><div class="fill" class:indeterminate={percent === null} style:width={percent !== null ? `${percent}%` : undefined}></div></div>
  </div>
{/if}

<style>
  /* Fundo: o símbolo gigante girando devagar, quase invisível, e um grão leve */
  .backdrop { position: fixed; inset: 0; z-index: -1; overflow: hidden; background: var(--bg); }
  .photo { position: absolute; inset: -40px; display: none; background: var(--bg-image) center / cover; filter: blur(26px); opacity: 0.4; }
  :global(:root[data-bg="image"]) .photo { display: block; }

  /* Grade: barra do título no topo, sidebar à esquerda, conteúdo ao lado */
  .shell {
    height: 100%; display: grid;
    grid-template-columns: var(--sidebar) minmax(0, 1fr);
    grid-template-rows: var(--titlebar) minmax(0, 1fr);
    grid-template-areas: "title title" "side main";
  }

  /* Barra do título: arrastável, com os controles da janela */
  .titlebar {
    grid-area: title; display: flex; align-items: center; justify-content: space-between;
    padding-left: var(--s-4); border-bottom: 1px solid var(--line); background: var(--bg-2);
    -webkit-app-region: drag;
  }
  .brand { display: flex; align-items: center; gap: var(--s-2); font-size: var(--fs-sm); font-weight: 600; letter-spacing: 0.02em; color: var(--text-2); }
  .badge { font-family: var(--mono); font-size: var(--fs-xs); padding: 0.1rem 0.4rem; border-radius: var(--r-sm); background: var(--layer-hover); color: var(--text-2); font-weight: 500; }
  .right-bar { display: flex; align-items: center; height: 100%; gap: var(--s-3); -webkit-app-region: no-drag; }
  .themes { display: flex; align-items: center; gap: var(--s-2); padding-right: var(--s-3); border-right: 1px solid var(--line); }
  .dot { width: 0.8rem; height: 0.8rem; border-radius: 50%; border: 0; padding: 0; cursor: pointer; opacity: 0.55; transition: opacity var(--t-fast), transform var(--t-fast) var(--ease); }
  .dot:hover { opacity: 1; transform: scale(1.12); }
  .dot.on { opacity: 1; box-shadow: 0 0 0 2px var(--bg-2), 0 0 0 3px var(--text); }
  .window-controls { display: flex; height: 100%; -webkit-app-region: no-drag; }
  .wc { width: 2.9rem; height: 100%; display: grid; place-items: center; border: 0; background: none; color: var(--text-2); cursor: pointer; transition: background var(--t-fast), color var(--t-fast); }
  .wc :global(svg) { width: 0.9rem; height: 0.9rem; }
  .wc:hover { background: var(--layer-hover); color: var(--text); }
  .wc.close:hover { background: var(--danger); color: #fff; }

  /* Sidebar com ícone e rótulo; a ativa ganha o fundo de camada */
  .side {
    grid-area: side; display: flex; flex-direction: column; justify-content: space-between;
    padding: var(--s-4) var(--s-3); border-right: 1px solid rgba(255, 255, 255, 0.08); background: #090b10; min-height: 0;
  }
  .side nav { display: flex; flex-direction: column; gap: var(--s-1); }
  .item {
    display: flex; align-items: center; gap: var(--s-3); height: 2.4rem; padding: 0 var(--s-3);
    border: 0; border-radius: var(--r-md); background: none; color: var(--text-2); cursor: pointer;
    font-size: var(--fs-sm); font-weight: 500; text-align: left; white-space: nowrap;
    transition: background var(--t-fast) var(--ease), color var(--t-fast) var(--ease);
  }
  .item :global(svg) { width: 1.05rem; height: 1.05rem; }
  .item:hover { background: var(--layer-hover); color: var(--text); }
  .item.active { background: var(--layer-active); color: var(--text); box-shadow: var(--highlight); }
  .sep { height: 1px; margin: var(--s-2) var(--s-3); background: var(--line); }

  /* Rodapé da sidebar: conta ativa */
  .account {
    display: flex; align-items: center; gap: var(--s-3); padding: var(--s-2); border: 1px solid var(--line);
    border-radius: var(--r-lg); background: var(--layer); color: var(--text); cursor: pointer; text-align: left;
    transition: border-color var(--t-fast) var(--ease), background var(--t-fast) var(--ease);
  }
  .account:hover, .account.active { border-color: var(--line-strong); background: var(--layer-hover); }
  .account :global(.face) { width: 32px; height: 32px; flex-shrink: 0; background-size: 256px auto; background-position: -160px -32px, -32px -32px; }
  .avatar-empty { width: 32px; height: 32px; display: grid; place-items: center; border-radius: var(--r-md); background: var(--layer-hover); color: var(--text-2); flex-shrink: 0; }
  .who { display: flex; flex-direction: column; min-width: 0; line-height: 1.25; }
  .who b { font-size: var(--fs-sm); font-weight: 600; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .who small { font-size: var(--fs-xs); color: var(--text-3); }

  .content { grid-area: main; min-width: 0; min-height: 0; overflow-y: auto; padding: clamp(1rem, 2vw, 2rem); scrollbar-gutter: stable; }
  .page { max-width: 92rem; margin: 0 auto; animation: rise var(--t-slow) var(--ease); padding-bottom: 6rem; }
  .update { max-width: 92rem; margin: 0 auto var(--s-3); }
  .loading { display: flex; flex-direction: column; gap: var(--s-3); }

  /* Jogar: grande, no canto inferior direito, sempre a um clique */
  .dock-slot { position: fixed; right: var(--s-5); bottom: var(--s-5); z-index: 30; }
  .dock-slot :global(.play) { height: 3rem; padding: 0 var(--s-6); font-size: var(--fs-md); border-radius: var(--r-lg); }
  .dock-slot :global(.note) { top: auto; bottom: calc(100% + 0.6rem); right: 0; }

  .progress {
    position: fixed; right: var(--s-5); bottom: 5.8rem; z-index: 40;
    width: min(22rem, calc(100% - 2rem)); padding: var(--s-3) var(--s-4);
    background: var(--ink); color: var(--ink-text); border-radius: var(--r-md);
    box-shadow: var(--shadow); animation: rise var(--t-base) var(--ease);
  }
  .ellipsis { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .bar { height: 3px; margin-top: var(--s-2); border-radius: var(--r-pill); background: color-mix(in srgb, var(--ink-text) 15%, transparent); overflow: hidden; }
  .fill { height: 100%; background: var(--accent); border-radius: inherit; transition: width var(--t-base) var(--ease); }
  .fill.indeterminate { width: 35%; animation: slide 1.1s ease-in-out infinite; }
  @keyframes slide { from { transform: translateX(-100%); } to { transform: translateX(300%); } }

  /* Janela estreita: a sidebar vira só ícones */
  @media (max-width: 960px) {
    .shell { grid-template-columns: 4.2rem minmax(0, 1fr); }
    .item span, .who, .brand span, .sep { display: none; }
    .item { justify-content: center; padding: 0; }
    .account { justify-content: center; padding: var(--s-1); }
  }
</style>
