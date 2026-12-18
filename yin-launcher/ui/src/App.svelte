<script lang="ts">
  import { onMount, type Component } from "svelte";
  import { api, applyLauncherUpdate, launcherUpdate, setMinimized, subscribeLauncherEvents } from "./lib/bridge";
  import { applyAppearance } from "./lib/appearance";
  import { startLogs } from "./lib/logs";
  import { startRunning } from "./lib/running";
  import { progress, startProgress } from "./lib/progress";
  import { go, nav as route, type Page } from "./lib/nav";
  import { accounts, chosenAccount, refreshPlay } from "./lib/play";
  import Icon, { type IconName } from "./components/Icon.svelte";
  import PlayDock from "./components/PlayDock.svelte";
  import Face from "./components/Face.svelte";
  import Home from "./pages/Home.svelte";
  import logo from "./assets/logo.svg";
  import panorama from "./assets/inicio.jpg";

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
    { id: "settings", label: "Configurações", icon: "gear" },
  ];
  const EXTRA: { id: Page; label: string; icon: IconName }[] = [
    { id: "news", label: "Novidades", icon: "news" },
    { id: "accounts", label: "Contas", icon: "user" },
    { id: "console", label: "Console", icon: "terminal" },
  ];

  // Nova instância e Configurar ficam dentro de Versões, então a aba continua marcada.
  const active = $derived($route.page === "instance" || $route.page === "new" ? "instances" : $route.page);
  const me = $derived($accounts?.find((a) => a.uuid === $chosenAccount));
  const hasMicrosoft = $derived($accounts?.some((a) => a.kind === "microsoft") ?? false);

  let update = $state<{ version: string; busy: boolean; error?: string } | null>(null);
  function install(version: string): void {
    update = { version, busy: true };
    void applyLauncherUpdate().catch((e) => (update = { version, busy: false, error: String(e) }));
  }

  onMount(() => {
    startLogs();
    startRunning();
    startProgress();
    void api.getSettings().then(applyAppearance).catch(() => undefined);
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
  <div class="pano" style:background-image={`url(${panorama})`}></div>
  <div class="photo"></div>
  <div class="tint"></div>
</div>

<div class="shell">
  <aside class="sidebar glass">
    <div class="brand">
      <img src={logo} alt="" />
      <span class="word"><strong>YIN</strong><small>Launcher</small></span>
    </div>

    <nav aria-label="Principal">
      {#each MAIN as tab (tab.id)}
        <button class="nav" class:active={active === tab.id} aria-current={active === tab.id ? "page" : undefined} onclick={() => go(tab.id)}>
          <Icon name={tab.icon} /><span>{tab.label}</span>
        </button>
      {/each}
      <div class="sep"></div>
      {#each EXTRA.filter((t) => t.id !== "accounts" || !hasMicrosoft || active === "accounts") as tab (tab.id)}
        <button class="nav minor" class:active={active === tab.id} aria-current={active === tab.id ? "page" : undefined} onclick={() => go(tab.id)}>
          <Icon name={tab.icon} /><span>{tab.label}</span>
        </button>
      {/each}
    </nav>

    <div class="foot">
      <button class="me" onclick={() => go("accounts")} title="Contas">
        {#if me}<Face uuid={me.uuid} revision={0} name={me.username} />{:else}<span class="me-empty"><Icon name="user" /></span>{/if}
        <span class="me-text"><strong>{me?.username ?? "Sem conta"}</strong><small>{me ? (me.kind === "microsoft" ? "Microsoft" : "Offline") : "Adicionar conta"}</small></span>
      </button>
      <PlayDock />
    </div>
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
            <div class="loading"><div class="skeleton" style="height:7.5rem"></div><div class="skeleton" style="height:14rem"></div></div>
          {:then mod}
            <mod.default instanceId={$route.instanceId} />
          {:catch e}
            <p class="alert error">Não foi possível abrir esta tela: {String(e)}</p>
          {/await}
        {/if}
      </div>
    {/key}
  </main>
</div>

{#if $progress}
  <div class="progress glass" role="progressbar" aria-valuenow={percent ?? undefined} aria-valuemin="0" aria-valuemax="100" aria-label={$progress.stage}>
    <div class="between small">
      <span class="grow ellipsis">{$progress.stage}</span>
      <span class="muted mono">{percent !== null ? `${percent}%` : "…"}</span>
    </div>
    <div class="bar"><div class="fill" class:indeterminate={percent === null} style:width={percent !== null ? `${percent}%` : undefined}></div></div>
  </div>
{/if}

<style>
  /* Fundo panorâmico desfocado atrás do vidro */
  .backdrop { position: fixed; inset: 0; z-index: -1; overflow: hidden; background: var(--bg); }
  .pano, .photo { position: absolute; inset: -60px; background-position: center; background-size: cover; filter: blur(28px) saturate(1.25); opacity: 0.55; transform: scale(1.05); }
  .photo { display: none; background-image: var(--bg-image); }
  .tint {
    position: absolute; inset: 0;
    background:
      radial-gradient(60% 50% at 85% 0%, var(--accent-soft), transparent 70%),
      radial-gradient(50% 60% at 0% 100%, var(--accent-soft), transparent 70%),
      linear-gradient(180deg, color-mix(in srgb, var(--bg) 40%, transparent), var(--bg) 95%);
  }
  :global(:root[data-bg="plain"]) .pano { display: none; }
  :global(:root[data-bg="image"]) .pano { display: none; }
  :global(:root[data-bg="image"]) .photo { display: block; }
  :global(:root[data-theme="light"]) .pano, :global(:root[data-theme="light"]) .photo { opacity: 0.25; }

  .shell {
    height: 100%; display: grid; grid-template-columns: var(--sidebar) minmax(0, 1fr);
    gap: var(--s-3); padding: var(--s-3);
  }
  .sidebar { display: flex; flex-direction: column; gap: var(--s-4); padding: var(--s-4) var(--s-3); min-height: 0; }
  .brand { display: flex; align-items: center; gap: var(--s-3); padding: var(--s-1) var(--s-2) var(--s-2); }
  .brand img { width: 2.2rem; height: 2.2rem; filter: drop-shadow(0 4px 12px var(--accent-soft)); }
  .word { display: flex; flex-direction: column; line-height: 1.05; }
  .word strong { font-size: var(--fs-lg); letter-spacing: 0.22em; }
  .word small { font-size: var(--fs-xs); color: var(--text-3); letter-spacing: 0.08em; }
  .foot { display: flex; flex-direction: column; gap: var(--s-3); padding-top: var(--s-3); border-top: 1px solid var(--line); }
  .me { display: flex; align-items: center; gap: var(--s-2); padding: var(--s-1); border: 0; border-radius: var(--r-md); background: transparent; cursor: pointer; text-align: left; transition: background var(--t-fast); }
  .me:hover { background: var(--layer); }
  .me :global(.face) { width: 34px; height: 34px; background-size: 272px auto; background-position: -170px -34px, -34px -34px; }
  .me-empty { width: 34px; height: 34px; border-radius: var(--r-sm); display: grid; place-items: center; background: var(--layer); color: var(--text-2); }
  .me-empty :global(svg) { width: 1rem; height: 1rem; }
  .me-text { display: flex; flex-direction: column; min-width: 0; }
  .me-text strong { font-size: var(--fs-sm); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .me-text small { font-size: var(--fs-xs); color: var(--text-3); }
  nav { display: flex; flex-direction: column; gap: 2px; flex: 1; overflow-y: auto; min-height: 0; }
  .nav {
    position: relative;
    display: flex; align-items: center; gap: var(--s-3);
    padding: var(--s-2) var(--s-3); border: 0; border-radius: var(--r-md);
    background: transparent; color: var(--text-2); cursor: pointer; text-align: left;
    font-size: var(--fs-md); font-weight: 500;
    transition: background var(--t-fast) var(--ease), color var(--t-fast) var(--ease);
  }
  .nav :global(svg) { width: 1.15rem; height: 1.15rem; }
  .nav:hover { background: var(--layer); color: var(--text); }
  .nav.active { background: linear-gradient(90deg, var(--accent-soft), transparent 90%); color: var(--text); }
  .nav.active::before { content: ""; position: absolute; left: -0.75rem; top: 22%; bottom: 22%; width: 3px; border-radius: 0 3px 3px 0; background: var(--accent); }
  .nav.active :global(svg) { color: var(--accent); }
  .nav.minor { font-size: var(--fs-sm); padding-top: 6px; padding-bottom: 6px; }
  .sep { height: 1px; background: var(--line); margin: var(--s-2) var(--s-3); }

  .content { min-width: 0; min-height: 0; overflow-y: auto; border-radius: var(--r-lg); scrollbar-gutter: stable; }
  .page { animation: rise var(--t-slow) var(--ease); padding-bottom: var(--s-6); }
  .update { margin-bottom: var(--s-3); }
  .loading { display: flex; flex-direction: column; gap: var(--s-3); }

  .progress {
    position: fixed; right: var(--s-4); bottom: var(--s-4); z-index: 40;
    width: min(22rem, calc(100% - 2rem)); padding: var(--s-3) var(--s-4);
    box-shadow: var(--shadow); animation: rise var(--t-base) var(--ease);
  }
  .ellipsis { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .bar { height: 5px; margin-top: var(--s-2); border-radius: var(--r-pill); background: var(--layer-active); overflow: hidden; }
  .fill { height: 100%; background: var(--accent); border-radius: inherit; transition: width var(--t-base) var(--ease); }
  .fill.indeterminate { width: 35%; animation: slide 1.1s ease-in-out infinite; }
  @keyframes slide { from { transform: translateX(-100%); } to { transform: translateX(300%); } }

  /* Janela pequena: a barra lateral vira só ícones */
  @media (max-width: 900px) {
    .shell { --sidebar: 4.6rem; }
    .brand span, .nav span, .me-text { display: none; }
    .me { justify-content: center; }
    .nav { justify-content: center; padding: var(--s-2); }
    .brand { justify-content: center; padding: 0; }
    .sidebar :global(.dock select) { display: none; }
    .sidebar :global(.dock .play) { font-size: 0; height: 2.8rem; gap: 0; }
    .sidebar :global(.dock .play svg), .sidebar :global(.dock .play .spinner) { font-size: 1.1rem; }
  }
</style>
