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
    { id: "cosmetics", label: "Visual", icon: "shirt" },
    { id: "news", label: "Novo", icon: "news" },
  ];
  const EXTRA: { id: Page; label: string; icon: IconName }[] = [
    { id: "console", label: "Console", icon: "terminal" },
    { id: "settings", label: "Ajustes", icon: "gear" },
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
  <div class="mark"><YinMark spin /></div>
  <div class="photo"></div>
  <div class="grain"></div>
</div>

<div class="shell">
  <aside class="rail">
    <button class="logo" onclick={() => go("home")} aria-label="Yin Launcher, início"><YinMark size="2.3rem" /></button>

    <nav aria-label="Principal">
      {#each MAIN as tab (tab.id)}
        <button class="item" class:active={active === tab.id} aria-current={active === tab.id ? "page" : undefined} onclick={() => go(tab.id)} title={tab.label}>
          <span class="glyph"><Icon name={tab.icon} /></span><span class="label">{tab.label}</span>
        </button>
      {/each}
    </nav>

    <div class="bottom">
      {#each EXTRA as tab (tab.id)}
        <button class="item small" class:active={active === tab.id} aria-current={active === tab.id ? "page" : undefined} onclick={() => go(tab.id)} title={tab.label}>
          <span class="glyph"><Icon name={tab.icon} /></span>
        </button>
      {/each}
      <button class="me" class:active={active === "accounts"} onclick={() => go("accounts")} title={me ? `${me.username} · Contas` : "Contas"}>
        {#if me}<Face uuid={me.uuid} revision={0} name={me.username} />{:else}<span class="glyph"><Icon name="user" /></span>{/if}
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
  .mark {
    position: absolute; width: 150vh; height: 150vh; right: -55vh; top: -25vh; opacity: 0.045;
    --yin-dark: transparent; --yin-light: var(--text); --yin-line: var(--text); --yin-eye: var(--text);
  }
  .photo { position: absolute; inset: -40px; display: none; background: var(--bg-image) center / cover; filter: blur(26px); opacity: 0.4; }
  .grain {
    position: absolute; inset: 0; opacity: 0.05; mix-blend-mode: overlay;
    background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='160' height='160'%3E%3Cfilter id='n'%3E%3CfeTurbulence baseFrequency='.9' numOctaves='2'/%3E%3C/filter%3E%3Crect width='100%25' height='100%25' filter='url(%23n)'/%3E%3C/svg%3E");
  }
  :global(:root[data-bg="plain"]) .mark { display: none; }
  :global(:root[data-bg="image"]) .mark { display: none; }
  :global(:root[data-bg="image"]) .photo { display: block; }

  .shell { height: 100%; display: grid; grid-template-columns: var(--sidebar) minmax(0, 1fr); }

  /* Trilho: só ícones e rótulos curtos; o item ativo inverte as cores, como as metades do símbolo */
  .rail {
    display: flex; flex-direction: column; align-items: center; gap: var(--s-4);
    padding: var(--s-4) var(--s-2); border-right: 1px solid var(--line); min-height: 0;
  }
  .logo { border: 0; background: none; padding: var(--s-1); cursor: pointer; border-radius: 50%; transition: transform var(--t-slow) var(--ease); }
  .logo:hover { transform: rotate(180deg); }
  nav { display: flex; flex-direction: column; align-items: center; gap: var(--s-1); flex: 1; overflow-y: auto; min-height: 0; width: 100%; }
  .bottom { display: flex; flex-direction: column; align-items: center; gap: var(--s-2); width: 100%; }
  .item {
    display: flex; flex-direction: column; align-items: center; gap: 3px; width: 100%;
    padding: var(--s-2) 0; border: 0; background: none; color: var(--text-3); cursor: pointer;
    transition: color var(--t-fast);
  }
  .glyph { width: 2.6rem; height: 2.3rem; display: grid; place-items: center; border-radius: var(--r-md); transition: background var(--t-fast), color var(--t-fast); }
  .glyph :global(svg) { width: 1.2rem; height: 1.2rem; }
  .label { font-size: 0.66rem; font-weight: 500; letter-spacing: 0.02em; }
  .item:hover { color: var(--text); }
  .item:hover .glyph { background: var(--layer-hover); }
  .item.active { color: var(--text); }
  .item.active .glyph { background: var(--ink); color: var(--ink-text); }
  .item.small { padding: 0; }
  .me { border: 0; padding: 2px; border-radius: var(--r-md); background: none; cursor: pointer; outline: 1px solid transparent; transition: outline-color var(--t-fast); }
  .me:hover, .me.active { outline-color: var(--line-strong); }
  .me :global(.face) { width: 34px; height: 34px; background-size: 272px auto; background-position: -170px -34px, -34px -34px; }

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

  @media (max-height: 560px) { .label { display: none; } .item { padding: 2px 0; } }
</style>
