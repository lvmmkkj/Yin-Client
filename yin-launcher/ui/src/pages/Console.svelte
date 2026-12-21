<script lang="ts">
  import { Copy, Trash2 } from "@lucide/svelte";
  import type { LogEntry } from "../lib/bridge";
  import { clearLogs, logs } from "../lib/logs";
  import { showToast } from "../lib/toast";
  import Head from "../components/Head.svelte";

  const FILTERS = [["all", "Tudo"], ["launcher", "Launcher"], ["game-out", "Jogo"], ["game-err", "Erros"]] as const;
  let filter = $state<"all" | LogEntry["source"]>("all");
  let query = $state("");
  let box = $state<HTMLPreElement>();
  let follow = true;

  const visible = $derived($logs.filter((l) => (filter === "all" || l.source === filter) && l.text.toLowerCase().includes(query.toLowerCase())));

  // Acompanha o fim do log enquanto a pessoa não rolar para cima.
  $effect(() => {
    void visible.length;
    if (follow) queueMicrotask(() => box && (box.scrollTop = box.scrollHeight));
  });

  const copy = () => navigator.clipboard.writeText(visible.map((l) => l.text).join("\n")).then(() => showToast("Log copiado"), () => showToast("Não foi possível copiar"));
</script>

<section class="h-full flex flex-col gap-4">
  <Head title="Console" text="Log do launcher e do jogo.">
    <div class="flex items-center gap-1.5 flex-wrap">
      {#each FILTERS as [id, label] (id)}
        <button type="button" class="px-3 py-1.5 rounded-lg text-xs font-semibold {filter === id ? 'accent-bg-soft border accent-border text-white' : 'btn-ghost text-slate-300'}" onclick={() => (filter = id)}>{label}</button>
      {/each}
      <input bind:value={query} placeholder="Buscar..." class="field-input !w-36" />
      <button type="button" class="btn-ghost p-2 rounded-lg text-white" aria-label="Copiar" onclick={copy}><Copy class="w-3.5 h-3.5" /></button>
      <button type="button" class="btn-ghost p-2 rounded-lg text-white" aria-label="Limpar" onclick={clearLogs}><Trash2 class="w-3.5 h-3.5" /></button>
    </div>
  </Head>
  <pre bind:this={box} class="flex-1 min-h-0 overflow-auto rounded-2xl border border-white/10 bg-black/40 p-4 text-[11px] leading-relaxed font-mono-num whitespace-pre-wrap select-text"
    onscroll={() => { if (box) follow = box.scrollHeight - box.scrollTop - box.clientHeight < 40; }}>{#each visible as l}<div class={l.source === "game-err" ? "text-rose-300" : l.source === "launcher" ? "accent-text" : "text-slate-300"}>{l.text}</div>{:else}<div class="text-slate-500">Nada por aqui ainda.</div>{/each}</pre>
</section>
