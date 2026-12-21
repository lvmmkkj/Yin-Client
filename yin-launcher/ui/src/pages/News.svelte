<script lang="ts">
  import { onMount } from "svelte";
  import { api, type NewsResult, type ReleaseItem } from "../lib/bridge";
  import { errorText } from "../lib/util";
  import { ago, change, longDate } from "../lib/release";
  import { blocks } from "../lib/notes";
  import Head from "../components/Head.svelte";
  import banner from "../assets/banner.jpg";

  let releases = $state<{ items: ReleaseItem[]; error?: string } | null>(null);
  let commits = $state<NewsResult | null>(null);
  let tab = $state<"client" | "launcher">("client");
  let open = $state(0);

  onMount(() => {
    void api.releases().then((r) => (releases = r)).catch((e: unknown) => (releases = { items: [], error: errorText(e) }));
    void api.news().then((r) => (commits = r)).catch((e: unknown) => (commits = { items: [], error: errorText(e) }));
  });
</script>

<section class="space-y-4">
  <Head title="Notícias" text="Novidades do Yin Client e do launcher.">
    <div class="flex items-center gap-1.5">
      {#each [["client", "Yin Client"], ["launcher", "Launcher"]] as const as [id, label] (id)}
        <button type="button" class="px-3 py-1.5 rounded-lg text-xs font-semibold {tab === id ? 'accent-bg-soft border accent-border text-white' : 'btn-ghost text-slate-300'}" onclick={() => (tab = id)}>{label}</button>
      {/each}
    </div>
  </Head>

  <div class="relative rounded-2xl overflow-hidden border border-white/10 h-40">
    <img src={banner} alt="" class="w-full h-full object-cover" />
    <div class="absolute inset-0 bg-gradient-to-t from-[#0d0f16] to-transparent"></div>
    {#if releases?.items[0]}
      <div class="absolute left-5 bottom-4">
        <div class="text-[10px] font-mono-num uppercase tracking-widest accent-text">Última versão</div>
        <div class="text-xl font-extrabold text-white">{releases.items[0].title}</div>
      </div>
    {/if}
  </div>

  {#if tab === "client"}
    {#if releases?.error}<p class="notice notice-warn">{releases.error}</p>{/if}
    {#if !releases}<p class="text-xs text-slate-500">Carregando...</p>{/if}
    {#each releases?.items ?? [] as r, i (r.version)}
      <article class="glass-card rounded-2xl p-4">
        <button type="button" class="w-full flex items-center justify-between gap-3 text-left" aria-expanded={open === i} onclick={() => (open = open === i ? -1 : i)}>
          <h3 class="text-sm font-bold text-white">{r.title}</h3>
          <span class="text-[10px] font-mono-num text-slate-400 shrink-0">{longDate(r.date)}</span>
        </button>
        {#if open === i}
          <div class="mt-3 space-y-2 text-xs text-slate-300 leading-relaxed select-text">
            {#each blocks(r.body) as b}
              {#if b.kind === "ul"}
                <ul class="space-y-1.5">
                  {#each b.items as parts}<li class="flex gap-2"><span class="text-emerald-400 font-bold">+</span><span>{#each parts as p}{#if p.bold}<strong>{p.text}</strong>{:else}{p.text}{/if}{/each}</span></li>{/each}
                </ul>
              {:else}
                <p class={b.kind === "h" ? "text-white font-bold" : ""}>{#each b.parts as p}{#if p.bold}<strong>{p.text}</strong>{:else}{p.text}{/if}{/each}</p>
              {/if}
            {/each}
          </div>
        {/if}
      </article>
    {/each}
  {:else}
    {#if commits?.error}<p class="notice notice-warn">{commits.error}</p>{/if}
    {#if !commits}<p class="text-xs text-slate-500">Carregando...</p>{/if}
    <div class="space-y-2.5">
      {#each commits?.items ?? [] as item (item.sha)}
        {@const c = change(item.message)}
        <div class="glass-card rounded-xl p-3.5 flex items-center gap-3 text-xs">
          <span class="font-bold {c.fix ? 'text-amber-400' : 'text-emerald-400'}">{c.fix ? "!" : "+"}</span>
          <span class="flex-1 text-slate-200 select-text">{c.text}</span>
          <span class="text-[10px] font-mono-num text-slate-500 shrink-0">{ago(item.date)}</span>
        </div>
      {/each}
    </div>
  {/if}
</section>
