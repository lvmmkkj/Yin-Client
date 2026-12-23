<script lang="ts">
  import { onMount, type Component } from "svelte";
  import { getCurrentWindow } from "@tauri-apps/api/window";
  import { House, Newspaper, UserRound, Layers, Blocks, Sparkles, Users, Settings as Cog, Minus, Square, X, ChevronsUpDown, FolderOpen, Terminal, CircleHelp } from "@lucide/svelte";
  import { api, applyLauncherUpdate, inTauri, launcherUpdate, setMinimized, subscribeLauncherEvents } from "./lib/bridge";
  import { startLogs } from "./lib/logs";
  import { startRunning } from "./lib/running";
  import { startProgress } from "./lib/progress";
  import { go, nav as route, type Page } from "./lib/nav";
  import { accounts, chosenAccount, chosenInstance, instances, refreshPlay } from "./lib/play";
  import { loadSettings, patchSettings, settings } from "./lib/settings";
  import { themeOf, THEMES } from "./lib/theme";
  import { friends } from "./lib/friends";
  import { showToast, toast } from "./lib/toast";
  import { LOADER_LABEL } from "./lib/util";
  import Logo from "./components/Logo.svelte";
  import Face from "./components/Face.svelte";
  import Tour from "./components/Tour.svelte";
  import Home from "./pages/Home.svelte";

  // Só o Início entra na abertura; as outras telas são carregadas quando visitadas.
  const LAZY: Partial<Record<Page, () => Promise<{ default: Component }>>> = {
    news: () => import("./pages/News.svelte"),
    profiles: () => import("./pages/Profiles.svelte"),
    versions: () => import("./pages/Versions.svelte"),
    addons: () => import("./pages/Addons.svelte"),
    cosmetics: () => import("./pages/Cosmetics.svelte"),
    friends: () => import("./pages/Friends.svelte"),
    settings: () => import("./pages/Settings.svelte"),
    accounts: () => import("./pages/Accounts.svelte"),
    console: () => import("./pages/Console.svelte"),
  };

  const TABS: { id: Page; label: string; icon: typeof House }[] = [
    { id: "home", label: "Início", icon: House },
    { id: "news", label: "Notícias", icon: Newspaper },
    { id: "profiles", label: "Perfis", icon: UserRound },
    { id: "versions", label: "Versões", icon: Layers },
    { id: "addons", label: "Addons & Mods", icon: Blocks },
    { id: "cosmetics", label: "Cosméticos", icon: Sparkles },
    { id: "friends", label: "Amigos", icon: Users },
    { id: "settings", label: "Configurações", icon: Cog },
  ];

  const me = $derived($accounts?.find((a) => a.uuid === $chosenAccount));
  const selected = $derived($instances?.find((i) => i.id === $chosenInstance));
  const theme = $derived(themeOf($settings?.accent ?? "mono"));
  const ram = $derived(Math.round((selected?.maxMemoryMb ?? $settings?.defaultMemoryMb ?? 2048) / 102.4) / 10);

  // O tour abre sozinho só até ser concluído ou pulado uma vez.
  let tour = $state(localStorage.getItem("yin.tour") === null);
  function closeTour(): void {
    localStorage.setItem("yin.tour", "done");
    tour = false;
  }

  let online = $state<boolean | null>(null);
  let update = $state<{ version: string; busy: boolean; error?: string } | null>(null);

  function install(version: string): void {
    update = { version, busy: true };
    void applyLauncherUpdate().catch((e) => (update = { version, busy: false, error: String(e) }));
  }

  const win = (action: "minimize" | "toggleMaximize" | "close") => {
    if (inTauri) void getCurrentWindow()[action]();
  };

  onMount(() => {
    startLogs();
    startRunning();
    startProgress();
    void loadSettings().catch(() => undefined);
    void refreshPlay().catch(() => undefined);
    void api.yinOnline().then((o) => (online = o !== null)).catch(() => (online = false));

    // Atualização do próprio launcher: instala sozinho na abertura.
    void launcherUpdate().then((found) => {
      if (!found) return;
      if (found.auto) install(found.version);
      else update = { version: found.version, busy: false };
    }).catch(() => undefined);

    // O que fazer com a janela quando o jogo abre e fecha (Configurações).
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

  function pickTheme(id: (typeof THEMES)[number]["id"], label: string): void {
    void patchSettings({ accent: id }).then(() => showToast(`Tema aplicado: ${label}`)).catch((e: unknown) => showToast(String(e)));
  }
</script>

<div class="h-full flex flex-col" style="background: rgba(10, 12, 18, 0.88)">
  <header class="h-11 pl-4 pr-2 border-b border-white/[0.08] bg-[#080a0f]/90 flex items-center justify-between gap-3 shrink-0 select-none" data-tauri-drag-region>
    <div class="flex items-center gap-2.5" data-tauri-drag-region>
      <Logo />
      <span class="text-xs font-extrabold tracking-[0.2em] uppercase text-white pointer-events-none">Yin Launcher</span>
      <span class="text-[10px] font-mono-num px-1.5 py-0.5 rounded bg-white/10 text-slate-300">v{__APP_VERSION__}</span>
      {#if online !== null}
        <span class="hidden md:flex items-center gap-1.5 text-[11px] ml-2 {online ? 'text-emerald-400' : 'text-slate-500'}">
          <span class="w-1.5 h-1.5 rounded-full {online ? 'bg-emerald-400' : 'bg-slate-500'}"></span>
          <span>{online ? "Servidores online" : "Servidor do Yin fora do ar"}</span>
        </span>
      {/if}
    </div>

    <div class="flex items-center gap-3">
      <div class="flex items-center gap-1.5 pr-3 border-r border-white/10" title="Tema do Launcher">
        {#each THEMES as t (t.id)}
          <button type="button" class="w-3.5 h-3.5 rounded-full transition hover:scale-110 {theme.id === t.id ? 'ring-2 ring-white/80' : 'opacity-60 hover:opacity-100'}"
            style="background:{t.accent}" title={t.label} aria-label={t.label} onclick={() => pickTheme(t.id, t.label)}></button>
        {/each}
      </div>
      <div class="flex items-center gap-1">
        <button type="button" class="w-7 h-7 rounded-md hover:bg-white/10 flex items-center justify-center text-slate-400 hover:text-white transition" aria-label="Minimizar" onclick={() => win("minimize")}><Minus class="w-3.5 h-3.5" /></button>
        <button type="button" class="w-7 h-7 rounded-md hover:bg-white/10 flex items-center justify-center text-slate-400 hover:text-white transition" aria-label="Maximizar" onclick={() => win("toggleMaximize")}><Square class="w-3 h-3" /></button>
        <button type="button" class="w-7 h-7 rounded-md hover:bg-rose-500/80 flex items-center justify-center text-slate-400 hover:text-white transition" aria-label="Fechar" onclick={() => win("close")}><X class="w-3.5 h-3.5" /></button>
      </div>
    </div>
  </header>

  <div class="flex-1 flex min-h-0">
    <aside class="w-[228px] bg-[#090b10]/85 border-r border-white/[0.08] p-3 flex flex-col justify-between gap-3 shrink-0" aria-label="Navegação">
      <nav class="flex flex-col gap-1 min-h-0 overflow-y-auto">
        <div class="px-2.5 pt-1 pb-2 text-[10px] font-mono-num uppercase tracking-widest text-slate-500">Navegação</div>
        {#each TABS as tab (tab.id)}
          <button type="button" class="sidebar-btn px-3 py-2.5 rounded-xl text-xs font-semibold text-slate-300 flex items-center gap-2.5 whitespace-nowrap" class:active={$route.page === tab.id} data-tour={tab.id}
            aria-current={$route.page === tab.id ? "page" : undefined} onclick={() => go(tab.id)}>
            <tab.icon class="w-4 h-4 shrink-0" />
            <span>{tab.label}</span>
            {#if tab.id === "friends" && $friends.length > 0}<span class="ml-auto text-[10px] font-mono-num text-emerald-400">{$friends.length}</span>{/if}
          </button>
        {/each}
      </nav>

      <div class="flex flex-col gap-2 pt-3 border-t border-white/[0.08]">
        <button type="button" class="glass-card rounded-xl p-2.5 flex items-center gap-2.5 text-left w-full" class:accent-border={$route.page === "accounts"} data-tour="account" onclick={() => go("accounts")}>
          <Face uuid={me?.uuid ?? ""} name={me?.username ?? "?"} />
          <div class="min-w-0 flex-1 leading-tight">
            <div class="text-xs font-bold text-white truncate">{me?.username ?? "Entrar"}</div>
            <div class="text-[10px] text-slate-400 truncate">{me ? (me.kind === "microsoft" ? "Microsoft" : "Offline") : "Adicionar conta"}</div>
          </div>
          <ChevronsUpDown class="w-3.5 h-3.5 text-slate-400 shrink-0" />
        </button>
        <div class="flex items-center justify-between px-1 text-[10px] text-slate-500">
          <span>RAM: <span class="font-mono-num text-slate-300">{ram} GB</span></span>
          <span class="font-mono-num">{selected?.minecraftVersion === "1.8.9" ? "Java 8" : "Java auto"}</span>
        </div>
      </div>
    </aside>

    <main class="flex-1 overflow-y-auto p-6 min-h-0 min-w-0 relative">
      {#if update}
        <div class="notice notice-info mb-4 flex items-center justify-between gap-3" role="status">
          <span>{update.busy ? `Atualizando o Yin Launcher para a ${update.version}… ele reabre sozinho.` : update.error ?? `O Yin Launcher ${update.version} está disponível.`}</span>
          {#if !update.busy}<button type="button" class="btn-play px-3 py-1.5 rounded-lg text-xs font-bold" onclick={() => install(update!.version)}>Atualizar agora</button>{/if}
        </div>
      {/if}

      {#key $route}
        {#if $route.page === "home"}
          <Home />
        {:else}
          {#await LAZY[$route.page]!() then mod}
            <mod.default />
          {:catch e}
            <p class="notice notice-error">Não foi possível abrir esta tela: {String(e)}</p>
          {/await}
        {/if}
      {/key}
    </main>
  </div>

  <footer class="h-10 px-4 border-t border-white/[0.08] bg-[#07090d]/95 flex items-center justify-between gap-2 text-[11px] text-slate-400 shrink-0">
    <span class="truncate">
      {#if selected}
        Selecionado: <strong class="text-white font-mono-num">{selected.minecraftVersion}</strong> ({LOADER_LABEL[selected.loader]} · {selected.name})
      {:else}Nenhum perfil selecionado{/if}
    </span>
    <div class="flex items-center gap-3 shrink-0">
      <button type="button" class="hover:text-white transition flex items-center gap-1" onclick={() => go("console")}><Terminal class="w-3.5 h-3.5" /> Console</button>
      <button type="button" class="hover:text-white transition flex items-center gap-1" onclick={() => (tour = true)}><CircleHelp class="w-3.5 h-3.5" /> Tutorial</button>
      <span class="hidden sm:inline">Pasta do launcher</span>
      <button type="button" class="hover:text-white transition flex items-center gap-1" onclick={() => void api.openDataFolder().catch((e: unknown) => showToast(String(e)))}><FolderOpen class="w-3.5 h-3.5" /> Abrir</button>
    </div>
  </footer>
</div>

<div class="fixed bottom-14 right-5 z-50 pointer-events-none transition-all duration-200 {$toast.shown ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-2'}" role="status">
  <div class="bg-[#0e111a]/95 border border-white/15 backdrop-blur-xl rounded-xl px-4 py-2.5 flex items-center gap-2.5 text-xs text-white shadow-2xl max-w-sm">
    <span class="w-2 h-2 rounded-full shrink-0" style="background: var(--accent)"></span>
    <span>{$toast.text}</span>
  </div>
</div>


{#if tour}<Tour onclose={closeTour} />{/if}
