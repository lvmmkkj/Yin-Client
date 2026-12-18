<script lang="ts">
  import type { LogEntry } from "../lib/bridge";
  import { clearLogs, logs } from "../lib/logs";
  import Icon from "../components/Icon.svelte";
  import PageHead from "../components/PageHead.svelte";

  type Filter = "all" | LogEntry["source"];
  let filter = $state<Filter>("all");
  let query = $state("");
  let copied = $state(false);
  let box: HTMLPreElement;
  let follow = $state(true);

  const visible = $derived($logs.filter((l) => (filter === "all" || l.source === filter) && l.text.toLowerCase().includes(query.toLowerCase())));

  // Acompanha o fim do log enquanto a pessoa não rolar para cima.
  $effect(() => {
    void visible.length;
    if (follow && box) queueMicrotask(() => (box.scrollTop = box.scrollHeight));
  });

  async function copy(): Promise<void> {
    try {
      await navigator.clipboard.writeText(visible.map((l) => l.text).join("\n"));
      copied = true;
      setTimeout(() => (copied = false), 1500);
    } catch {
      copied = false;
    }
  }
</script>

<section class="stack">
  <PageHead title="Console" hue={235} seed={2} />
  <div class="toolbar">
    <select bind:value={filter} aria-label="Origem">
      <option value="all">Tudo</option>
      <option value="launcher">Launcher</option>
      <option value="game-out">Jogo (saída)</option>
      <option value="game-err">Jogo (erros)</option>
    </select>
    <input bind:value={query} placeholder="Buscar…" aria-label="Buscar no console" />
    <button class="btn" onclick={() => void copy()} disabled={visible.length === 0}><Icon name="copy" /> {copied ? "Copiado" : "Copiar"}</button>
    <button class="btn ghost" onclick={clearLogs} disabled={$logs.length === 0}><Icon name="trash" /> Limpar</button>
  </div>
  <span class="xs muted">{visible.length} de {$logs.length} linhas</span>
  <pre class="console selectable" bind:this={box} aria-live="polite"
    onscroll={() => (follow = box.scrollTop + box.clientHeight >= box.scrollHeight - 24)}>{#if visible.length === 0}<span class="faint">Nenhuma linha. Ao jogar, a saída do launcher e do Minecraft aparece aqui.</span>{:else}{#each visible as l, i (`${l.at}-${i}`)}<div class="log {l.source}">{l.text}</div>{/each}{/if}</pre>
</section>

<style>
  .toolbar { display: grid; grid-template-columns: 11rem minmax(0, 1fr) auto auto; gap: var(--s-2); }
  .console {
    margin: 0; height: max(18rem, calc(100vh - 20rem)); overflow: auto;
    padding: var(--s-3) var(--s-4); border-radius: var(--r-lg);
    background: var(--glass-strong); border: 1px solid var(--line);
    font-family: var(--mono); font-size: var(--fs-xs); line-height: 1.6; white-space: pre-wrap; word-break: break-word;
  }
  .log.launcher { color: var(--accent); }
  .log.game-err { color: var(--danger); }
  @media (max-width: 700px) { .toolbar { grid-template-columns: 1fr 1fr; } }
</style>
