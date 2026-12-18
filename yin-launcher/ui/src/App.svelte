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
  <div class="glow"></div>
  <div class="grid"></div>
  <div class="photo"></div>
  <div class="grain"></div>
</div>

<div class="shell">
  <header class="top">
    <button class="logo" onclick={() => go("home")} aria-label="Yin Launcher, início"><YinMark size="1.6rem" /><span>Yin</span></button>

    <nav aria-label="Principal">
      {#each MAIN as tab (tab.id)}
        <button class="tab" class:active={active === tab.id} aria-current={active === tab.id ? "page" : undefined} onclick={() => go(tab.id)} title={tab.label}>
          <span class="glyph"><Icon name={tab.icon} /></span><span class="label">{tab.label}</span>
        </button>
      {/each}
    </nav>

    <div class="right">
      {#each EXTRA as tab (tab.id)}
        <button class="icon-btn" class:active={active === tab.id} aria-current={active === tab.id ? "page" : undefined} onclick={() => go(tab.id)} title={tab.label} aria-label={tab.label}><Icon name={tab.icon} /></button>
      {/each}
      <button class="me" class:active={active === "accounts"} onclick={() => go("accounts")} title={me ? `${me.username} · Contas` : "Contas"}>
        {#if me}<Face uuid={me.uuid} revision={0} name={me.username} />{:else}<Icon name="user" />{/if}
      </button>
      <PlayDock />
    </div>
  </header>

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
  /* Fundo: grade de blocos que some para baixo e luz na cor de destaque vindo do topo */
  .glow {
    position: absolute; inset: 0;
    background:
      radial-gradient(60% 55% at 50% -8%, color-mix(in srgb, var(--accent) 38%, transparent), transparent 70%),
      radial-gradient(40% 40% at 100% 100%, color-mix(in srgb, var(--accent) 10%, transparent), transparent 70%);
  }
  .grid {
    position: absolute; inset: 0;
    background-image:
      linear-gradient(color-mix(in srgb, var(--accent) 9%, transparent) 1px, transparent 1px),
      linear-gradient(90deg, color-mix(in srgb, var(--accent) 9%, transparent) 1px, transparent 1px);
    background-size: 44px 44px; background-position: center -1px;
    mask-image: radial-gradient(85% 70% at 50% 0%, #000 20%, transparent 85%);
  }
  .photo { position: absolute; inset: -40px; display: none; background: var(--bg-image) center / cover; filter: blur(26px); opacity: 0.4; }
  .grain {
    position: absolute; inset: 0; opacity: 0.05; mix-blend-mode: overlay;
    background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='160' height='160'%3E%3Cfilter id='n'%3E%3CfeTurbulence baseFrequency='.9' numOctaves='2'/%3E%3C/filter%3E%3Crect width='100%25' height='100%25' filter='url(%23n)'/%3E%3C/svg%3E");
  }
  :global(:root[data-bg="plain"]) .grid, :global(:root[data-bg="plain"]) .glow { display: none; }
  :global(:root[data-bg="image"]) .grid { display: none; }
  :global(:root[data-bg="image"]) .photo { display: block; }

  .shell { height: 100%; display: grid; grid-template-rows: auto minmax(0, 1fr); }

  /* Barra do topo: abas de texto, a ativa sublinhada em jade */
  .top {
    display: flex; align-items: center; gap: var(--s-5); padding: 0 clamp(1rem, 2.2vw, 2.25rem);
    height: 3.6rem; border-bottom: 1px solid var(--line); background: color-mix(in srgb, var(--bg) 70%, transparent); backdrop-filter: blur(10px);
  }
  .logo { display: flex; align-items: center; gap: var(--s-2); border: 0; background: none; color: var(--text); cursor: pointer; font-size: var(--fs-md); font-weight: 600; letter-spacing: 0.02em; }
  .logo :global(svg) { transition: transform var(--t-slow) var(--ease); }
  .logo:hover :global(svg) { transform: rotate(180deg); }
  nav { display: flex; align-items: stretch; gap: var(--s-1); height: 100%; overflow-x: auto; scrollbar-width: none; min-width: 0; }
  .tab {
    position: relative; display: flex; align-items: center; gap: var(--s-2); padding: 0 var(--s-3);
    border: 0; background: none; color: var(--text-3); cursor: pointer; font-size: var(--fs-sm); font-weight: 500; white-space: nowrap;
    transition: color var(--t-fast);
  }
  .tab::after { content: ""; position: absolute; left: var(--s-3); right: var(--s-3); bottom: -1px; height: 2px; border-radius: 2px; background: var(--accent); transform: scaleX(0); transition: transform var(--t-base) var(--ease); }
  .tab:hover, .tab.active { color: var(--text); }
  .tab.active::after { transform: scaleX(1); }
  .glyph { display: none; }
  .glyph :global(svg) { width: 1.1rem; height: 1.1rem; }
  .right { margin-left: auto; display: flex; align-items: center; gap: var(--s-2); }
  .icon-btn { width: 2.2rem; height: 2.2rem; display: grid; place-items: center; border: 0; border-radius: var(--r-md); background: none; color: var(--text-3); cursor: pointer; transition: background var(--t-fast), color var(--t-fast); }
  .icon-btn :global(svg) { width: 1.1rem; height: 1.1rem; }
  .icon-btn:hover, .icon-btn.active { background: var(--layer-hover); color: var(--text); }
  .me { display: grid; place-items: center; width: 2.2rem; height: 2.2rem; border: 0; padding: 0; border-radius: var(--r-md); background: var(--layer); color: var(--text-2); cursor: pointer; overflow: hidden; outline: 1px solid transparent; }
  .me:hover, .me.active { outline-color: var(--accent); }
  .me :global(.face) { width: 28px; height: 28px; background-size: 224px auto; background-position: -140px -28px, -28px -28px; }

  .content { min-width: 0; min-height: 0; overflow-y: auto; padding: clamp(1rem, 2.2vw, 2.25rem); scrollbar-gutter: stable; }
  .page { max-width: 92rem; margin: 0 auto; animation: rise var(--t-slow) var(--ease); padding-bottom: var(--s-6); }
  .update { max-width: 92rem; margin: 0 auto var(--s-3); }
  .loading { display: flex; flex-direction: column; gap: var(--s-3); }

  .progress {
    position: fixed; right: var(--s-4); bottom: var(--s-4); z-index: 40;
    width: min(22rem, calc(100% - 2rem)); padding: var(--s-3) var(--s-4);
    background: var(--ink); color: var(--ink-text); border-radius: var(--r-md);
    box-shadow: var(--shadow); animation: rise var(--t-base) var(--ease);
  }
  .ellipsis { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .bar { height: 3px; margin-top: var(--s-2); border-radius: var(--r-pill); background: color-mix(in srgb, var(--ink-text) 15%, transparent); overflow: hidden; }
  .fill { height: 100%; background: var(--accent); border-radius: inherit; transition: width var(--t-base) var(--ease); }
  .fill.indeterminate { width: 35%; animation: slide 1.1s ease-in-out infinite; }
  @keyframes slide { from { transform: translateX(-100%); } to { transform: translateX(300%); } }

  @media (max-width: 960px) { .tab .label { display: none; } .glyph { display: grid; } .logo span { display: none; } .top { gap: var(--s-3); } }
</style>
