<script lang="ts">
  import { onMount } from "svelte";
  import { Play, ChevronDown, ArrowRight, Layers, Heart } from "@lucide/svelte";
  import { api, type InstalledModView, type ReleaseItem, type YinStatusView } from "../lib/bridge";
  import { errorText, formatPlaytime, LOADER_LABEL, instanceLabel } from "../lib/util";
  import { go } from "../lib/nav";
  import { accounts, chosenAccount, chosenInstance, instances, playChosen, refreshPlay } from "../lib/play";
  import { running } from "../lib/running";
  import { progress } from "../lib/progress";
  import { settings } from "../lib/settings";
  import { highlights, monthName } from "../lib/release";
  import { instanceLoader, YIN_VERSIONS } from "../lib/yin";
  import { showToast } from "../lib/toast";
  import hero from "../assets/hero.jpg";
  import banner from "../assets/banner.jpg";

  let yin = $state<YinStatusView | null>(null);
  let release = $state<ReleaseItem | null>(null);
  let online = $state<number | null>(null);
  let mods = $state<InstalledModView[]>([]);
  let busy = $state(false);
  let notes = $state<string[]>([]);
  let error = $state<string | null>(null);

  onMount(() => {
    void api.yinStatus().then((s) => (yin = s)).catch(() => undefined);
    void api.releases().then((r) => (release = r.items[0] ?? null)).catch(() => undefined);
    const count = () => void api.yinOnline().then((o) => (online = o?.online ?? null)).catch(() => (online = null));
    count();
    const timer = window.setInterval(count, 60_000);
    return () => window.clearInterval(timer);
  });

  const selected = $derived($instances?.find((i) => i.id === $chosenInstance));
  const yinVersion = $derived(selected ? YIN_VERSIONS[selected.minecraftVersion] : undefined);
  const useYin = $derived(selected?.useYin ?? $settings?.installYin ?? true);
  const loaderName = $derived(selected ? LOADER_LABEL[selected.loader] : "Vanilla");
  const inGame = $derived($running.has($chosenInstance));
  const minutes = $derived($instances?.reduce((sum, i) => sum + i.playtimeMinutes, 0) ?? 0);
  const clientVersion = $derived(yin && yin.kind !== "unavailable" ? yin.version : release?.version ?? null);
  const items = $derived(release ? highlights(release.body).slice(0, 4) : []);
  const percent = $derived($progress && $progress.total > 0 ? Math.min(100, Math.round(($progress.done / $progress.total) * 100)) : null);

  $effect(() => {
    const id = $chosenInstance;
    mods = [];
    if (!id) return;
    let cancelled = false;
    api.installedMods(id).then((list) => { if (!cancelled) mods = list; }).catch(() => undefined);
    return () => { cancelled = true; };
  });

  async function setYin(on: boolean): Promise<void> {
    if (!selected) return;
    try {
      await api.updateInstance(selected.id, { useYin: on });
      await refreshPlay();
      showToast(on ? "Yin Client ligado neste perfil" : "Yin Client desligado neste perfil");
    } catch (e) {
      error = errorText(e);
    }
  }

  async function play(): Promise<void> {
    if (!selected) return go("versions");
    if (!$chosenAccount) return go("accounts");
    busy = true;
    error = null;
    notes = [];
    try {
      notes = await playChosen();
    } catch (e) {
      error = errorText(e);
    } finally {
      busy = false;
    }
  }

  const chip = (on: boolean) => `px-3 py-1 rounded-lg text-[11px] font-semibold border transition ${on ? "accent-border accent-bg-soft text-white" : "border-white/15 bg-black/30 text-slate-300 hover:text-white"}`;
</script>

<section class="space-y-5">
  <div class="relative rounded-2xl overflow-hidden border border-white/10 min-h-[320px] flex flex-col justify-end p-7">
    <img src={hero} alt="" class="absolute inset-0 w-full h-full object-cover" />
    <div class="absolute inset-0" style="background: linear-gradient(180deg, rgba(8,10,16,0.20) 0%, rgba(8,10,16,0.68) 55%, rgba(8,10,16,0.95) 100%);"></div>

    <div class="relative z-10 flex flex-col md:flex-row md:items-end justify-between gap-5">
      <div class="max-w-lg">
        {#if clientVersion}
          <div class="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-white/10 backdrop-blur border border-white/15 text-[10px] font-mono-num uppercase tracking-widest accent-text mb-3">
            <span class="w-1.5 h-1.5 rounded-full bg-emerald-400"></span>
            <span>Yin Client {clientVersion}</span>
          </div>
        {/if}
        <h1 class="text-4xl font-extrabold tracking-tight text-white">Pronto para jogar?</h1>
        <p class="text-sm text-slate-300 mt-1.5 leading-relaxed">Performance otimizada, HUD minimalista e módulos PvP prontos em segundos.</p>

        <div class="flex flex-wrap items-center gap-2 mt-4">
          {#if yinVersion}
            <button type="button" class={chip(useYin)} aria-pressed={useYin} onclick={() => void setYin(true)}>Yin Client</button>
            <button type="button" class={chip(!useYin)} aria-pressed={!useYin} onclick={() => void setYin(false)}>{loaderName}</button>
          {:else if selected}
            <span class={chip(true)}>{loaderName}</span>
          {/if}
          {#if selected && instanceLoader(selected) && yinVersion && useYin}<span class={chip(false)}>{loaderName}</span>{/if}
        </div>
      </div>

      <div class="w-full md:w-[270px] space-y-2.5 shrink-0" data-tour="play">
        <div class="relative">
          <select aria-label="Perfil" bind:value={$chosenInstance} disabled={!$instances?.length}
            class="w-full appearance-none bg-[#0b0e16]/90 border border-white/15 hover:border-white/30 rounded-xl px-3.5 py-2.5 pr-9 text-xs font-semibold text-white outline-none cursor-pointer transition">
            {#each $instances ?? [] as i (i.id)}<option value={i.id}>{instanceLabel(i)}</option>{/each}
            {#if $instances?.length === 0}<option value="">Nenhum perfil ainda</option>{/if}
          </select>
          <ChevronDown class="w-4 h-4 text-slate-400 absolute right-3 top-1/2 -translate-y-1/2 pointer-events-none" />
        </div>

        <button type="button" class="btn-play w-full py-3.5 rounded-xl font-extrabold text-sm tracking-[0.14em] uppercase flex items-center justify-center gap-2.5" disabled={busy || inGame || $instances === null} onclick={() => void play()}>
          <Play class="w-4 h-4 fill-current" />
          <span>{inGame && !busy ? "Em jogo" : busy ? "Iniciando..." : !selected && $instances ? "Escolher versão" : $accounts?.length === 0 ? "Entrar" : "Jogar"}</span>
        </button>

        {#if busy || $progress}
          <div class="space-y-1">
            <div class="flex justify-between gap-2 text-[10px] font-mono-num text-slate-300">
              <span class="truncate">{$progress?.stage ?? "Preparando..."}</span>
              <span>{percent !== null ? `${percent}%` : "…"}</span>
            </div>
            <div class="w-full h-1.5 rounded-full bg-white/10 overflow-hidden">
              <div class="h-full rounded-full transition-all duration-200" class:animate-pulse={percent === null} style="width: {percent ?? 100}%; background: var(--accent);"></div>
            </div>
          </div>
        {/if}
      </div>
    </div>
  </div>

  {#if error}<p class="notice notice-error select-text">{error}</p>{/if}
  {#each notes as note}<p class="notice notice-info">{note}</p>{/each}

  <div class="grid grid-cols-2 sm:grid-cols-4 gap-3">
    <div class="glass-card rounded-xl p-3.5">
      <div class="text-[10px] uppercase tracking-wider text-slate-400">Tempo de Jogo</div>
      <div class="text-lg font-mono-num font-bold text-white mt-0.5">{formatPlaytime(minutes)}</div>
    </div>
    <div class="glass-card rounded-xl p-3.5">
      <div class="text-[10px] uppercase tracking-wider text-slate-400">Versão Ativa</div>
      <div class="text-lg font-mono-num font-bold accent-text mt-0.5">{selected?.minecraftVersion ?? "—"}</div>
    </div>
    <div class="glass-card rounded-xl p-3.5">
      <div class="text-[10px] uppercase tracking-wider text-slate-400">Addons Ativos</div>
      <div class="text-lg font-mono-num font-bold text-white mt-0.5">{mods.filter((m) => m.enabled !== false).length}</div>
    </div>
    <div class="glass-card rounded-xl p-3.5">
      <div class="text-[10px] uppercase tracking-wider text-slate-400">Jogadores Online</div>
      <div class="text-lg font-mono-num font-bold text-emerald-400 mt-0.5">{online ?? "—"}</div>
    </div>
  </div>

  <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
    <div class="glass-card rounded-2xl overflow-hidden flex flex-col">
      <div class="relative h-40">
        <img src={banner} alt="" class="w-full h-full object-cover" />
        <div class="absolute inset-0 bg-gradient-to-t from-[#0d0f16] via-transparent to-transparent"></div>
        <span class="absolute top-3 left-3 text-[10px] font-mono-num uppercase px-2 py-0.5 rounded bg-black/60 backdrop-blur border border-white/15 accent-text">Destaque</span>
      </div>
      <div class="p-4 flex-1 flex flex-col justify-between gap-3">
        <div>
          <h3 class="text-sm font-bold text-white">Cosméticos Yin</h3>
          <p class="text-xs text-slate-400 mt-1">Capas com física, asas, acessórios e auras para vestir no seu personagem.</p>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <button type="button" class="btn-ghost px-3 py-2 rounded-lg text-xs font-semibold text-white w-fit flex items-center gap-1.5" onclick={() => go("cosmetics")}>
            <span>Ver Cosméticos</span><ArrowRight class="w-3.5 h-3.5" />
          </button>
          <button type="button" class="btn-ghost px-3 py-2 rounded-lg text-xs font-semibold text-slate-300 w-fit flex items-center gap-1.5" title="Qualquer Pix ajuda" onclick={() => void api.openSupport().catch((e: unknown) => (error = errorText(e)))}>
            <Heart class="w-3.5 h-3.5" /> <span>Apoie o Yin</span>
          </button>
        </div>
      </div>
    </div>

    <div class="glass-card rounded-2xl p-4 flex flex-col justify-between gap-3">
      <div>
        <div class="flex items-center justify-between mb-3">
          <h3 class="text-sm font-bold text-white">Notas da Versão {release ? `v${release.version}` : ""}</h3>
          <span class="text-[10px] font-mono-num text-slate-400">{release ? monthName(release.date) : ""}</span>
        </div>
        <ul class="space-y-2.5 text-xs text-slate-300 leading-relaxed">
          {#each items as item}
            <li class="flex gap-2"><span class="text-emerald-400 font-bold">+</span><span class="line-clamp-2">{#if item.title}<strong>{item.title}</strong>{" "}{/if}{item.text}</span></li>
          {:else}
            <li class="text-slate-500">As notas aparecem quando houver conexão.</li>
          {/each}
        </ul>
      </div>
      <button type="button" class="btn-ghost px-3 py-2 rounded-lg text-xs font-semibold text-white w-fit flex items-center gap-1.5" onclick={() => go("versions")}>
        <span>Gerenciar Versões</span><Layers class="w-3.5 h-3.5" />
      </button>
    </div>
  </div>
</section>
