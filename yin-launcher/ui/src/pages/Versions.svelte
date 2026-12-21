<script lang="ts">
  import { onMount } from "svelte";
  import { Search } from "@lucide/svelte";
  import { api, type VersionCatalogEntry } from "../lib/bridge";
  import { errorText, LOADER_LABEL } from "../lib/util";
  import { chosenInstance, instances, refreshPlay } from "../lib/play";
  import { settings } from "../lib/settings";
  import { YIN_VERSIONS } from "../lib/yin";
  import { showToast } from "../lib/toast";
  import Head from "../components/Head.svelte";

  const ABOUT: Record<string, { tag: string; desc: string }> = {
    "1.8.9": { tag: "PvP Classic", desc: "Combate clássico para BedWars, SkyWars e Duels." },
    "1.16.5": { tag: "Speedrun", desc: "Versão leve, preferida para speedrun e SMPs antigos." },
    "1.20.1": { tag: "Modded", desc: "A base mais usada por modpacks atuais." },
    "1.20.4": { tag: "Estável", desc: "Boa compatibilidade com servidores e modpacks." },
    "1.21.4": { tag: "Atual", desc: "Desempenho alto e recursos modernos." },
  };
  const FILTERS = [["popular", "Populares"], ["release", "Lançamentos"], ["snapshot", "Snapshots"], ["old", "Antigas"]] as const;

  let catalog = $state<VersionCatalogEntry[]>([]);
  let latest = $state("");
  let filter = $state<(typeof FILTERS)[number][0]>("popular");
  let query = $state("");
  let busy = $state<string | null>(null);
  let error = $state<string | null>(null);

  onMount(() => {
    api.versionCatalog().then((r) => {
      catalog = r.versions;
      latest = r.latest.release;
    }).catch((e: unknown) => (error = errorText(e)));
  });

  const selected = $derived($instances?.find((i) => i.id === $chosenInstance));
  const shown = $derived.by(() => {
    const q = query.trim().toLowerCase();
    const list = catalog.filter((v) => {
      if (q) return v.id.toLowerCase().includes(q);
      if (filter === "popular") return v.popular || v.id in YIN_VERSIONS;
      if (filter === "old") return v.type === "old_alpha" || v.type === "old_beta";
      return v.type === filter;
    });
    // Nos populares, a mais nova primeiro e a 1.8.9 logo em seguida.
    if (!q && filter === "popular") {
      const rank = (id: string) => (id === latest ? 0 : id === "1.8.9" ? 1 : 2);
      list.sort((a, b) => rank(a.id) - rank(b.id) || b.id.localeCompare(a.id, "en", { numeric: true }));
    }
    return list.slice(0, 60);
  });

  const about = (v: VersionCatalogEntry) =>
    ABOUT[v.id] ?? {
      tag: v.id === latest ? "Mais recente" : v.type === "release" ? "Lançamento" : v.type === "snapshot" ? "Snapshot" : "Antiga",
      desc: v.id in YIN_VERSIONS ? "Compatível com o Yin Client." : "Minecraft sem o Yin Client.",
    };

  async function use(id: string): Promise<void> {
    const existing = $instances?.find((i) => i.minecraftVersion === id);
    if (existing) {
      chosenInstance.set(existing.id);
      showToast(`Versão ${id} selecionada`);
      return;
    }
    busy = id;
    error = null;
    try {
      const created = await api.createInstance(`Minecraft ${id}`, id, $settings?.installYin ?? true);
      await refreshPlay();
      chosenInstance.set(created.id);
      showToast(`Perfil da ${id} criado. Os arquivos são baixados ao jogar.`);
    } catch (e) {
      error = errorText(e);
    } finally {
      busy = null;
    }
  }
</script>

<section class="space-y-4">
  <Head title="Versões do Minecraft" text="Escolha a build ideal para o seu estilo de jogo.">
    <div class="flex items-center gap-1.5 flex-wrap">
      {#each FILTERS as [id, label] (id)}
        <button type="button" class="px-3 py-1.5 rounded-lg text-xs font-semibold {filter === id ? 'accent-bg-soft border accent-border text-white' : 'btn-ghost text-slate-300'}" onclick={() => (filter = id)}>{label}</button>
      {/each}
      <div class="relative">
        <Search class="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
        <input bind:value={query} placeholder="Buscar versão..." class="field-input !pl-8 !w-40" />
      </div>
    </div>
  </Head>
  {#if error}<p class="notice notice-error">{error}</p>{/if}

  <div class="grid grid-cols-2 lg:grid-cols-3 gap-3.5">
    {#each shown as v (v.id)}
      {@const info = about(v)}
      {@const mine = $instances?.find((i) => i.minecraftVersion === v.id)}
      {@const active = selected?.minecraftVersion === v.id}
      <div class="glass-card rounded-2xl p-4 flex flex-col justify-between gap-4" class:accent-border={active} class:accent-bg-soft={active}>
        <div>
          <div class="flex items-start justify-between gap-2">
            <div>
              <div class="text-lg font-mono-num font-bold text-white">{v.id}</div>
              <span class="text-[10px] font-mono-num uppercase tracking-wider accent-text">{info.tag}</span>
            </div>
            <span class="text-[10px] px-2 py-0.5 rounded-full border {mine ? 'bg-emerald-400/15 text-emerald-300 border-emerald-400/30' : 'bg-white/5 text-slate-400 border-white/10'}">{mine ? "Instalada" : "Disponível"}</span>
          </div>
          <p class="text-xs text-slate-300 mt-2.5 leading-relaxed">{info.desc}</p>
          <div class="flex flex-wrap gap-1.5 mt-3">
            {#if v.id in YIN_VERSIONS}<span class="text-[10px] px-2 py-0.5 rounded bg-black/30 border border-white/10 text-slate-300">Yin Client</span>{/if}
            <span class="text-[10px] px-2 py-0.5 rounded bg-black/30 border border-white/10 text-slate-300">{mine ? LOADER_LABEL[mine.loader] : v.id in YIN_VERSIONS ? (YIN_VERSIONS[v.id] === "forge" ? "Forge" : "Fabric") : "Vanilla"}</span>
          </div>
        </div>
        <button type="button" class="{active ? 'btn-play' : 'btn-ghost text-white'} w-full py-2 rounded-xl text-xs font-bold" disabled={busy !== null} onclick={() => void use(v.id)}>
          {busy === v.id ? "Criando..." : active ? "Selecionada" : mine ? "Usar Versão" : "Baixar & Usar"}
        </button>
      </div>
    {/each}
  </div>
</section>
