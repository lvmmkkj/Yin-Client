<script lang="ts">
  import Icon from "./Icon.svelte";
  import { accounts, chosenAccount, chosenInstance, instances, playChosen } from "../lib/play";
  import { running } from "../lib/running";
  import { go } from "../lib/nav";
  import { errorText } from "../lib/util";

  /** O Jogar de todas as telas: escolha de instância e conta e o botão, sempre a um clique. */
  let busy = $state(false);
  let message = $state<{ text: string; error: boolean } | null>(null);
  const inGame = $derived($running.has($chosenInstance));
  const ready = $derived(Boolean($chosenInstance && $chosenAccount));

  async function play(): Promise<void> {
    if (!$chosenAccount) return go("accounts");
    if (!$chosenInstance) return go("new");
    busy = true;
    message = null;
    try {
      const notes = await playChosen();
      if (notes.length) message = { text: notes.join(" "), error: false };
    } catch (e) {
      message = { text: errorText(e), error: true };
    } finally {
      busy = false;
    }
  }
</script>

<div class="dock">
  {#if $instances && $instances.length > 0}
    <select bind:value={$chosenInstance} aria-label="Instância">
      {#each $instances as i (i.id)}<option value={i.id}>{i.name} · {i.minecraftVersion}</option>{/each}
    </select>
  {/if}
  {#if $accounts && $accounts.length > 1}
    <select bind:value={$chosenAccount} aria-label="Conta">
      {#each $accounts as a (a.uuid)}<option value={a.uuid}>{a.username}</option>{/each}
    </select>
  {/if}
  <button class="play" onclick={() => void play()} disabled={busy || inGame} class:waiting={busy}>
    {#if busy}<span class="spinner"></span> Preparando…
    {:else if inGame}<Icon name="play" /> Em jogo
    {:else if !ready}<Icon name="plus" /> {$accounts?.length === 0 ? "Adicionar conta" : "Criar instância"}
    {:else}<Icon name="play" /> Jogar{/if}
  </button>
  {#if message}
    <button class="note" class:error={message.error} onclick={() => (message = null)} title="Fechar">{message.text}</button>
  {/if}
</div>

<style>
  .dock { display: flex; flex-direction: column; gap: var(--s-2); }
  select { height: 2.1rem !important; font-size: var(--fs-xs); border-radius: var(--r-sm); }
  .play {
    display: flex; align-items: center; justify-content: center; gap: var(--s-2);
    height: 3rem; border: 0; border-radius: var(--r-pill); cursor: pointer;
    background: var(--accent); color: var(--accent-text);
    font-size: var(--fs-lg); font-weight: 600; letter-spacing: 0.02em;
    box-shadow: 0 6px 20px var(--accent-soft);
    transition: background var(--t-fast), transform var(--t-fast) var(--ease), opacity var(--t-fast);
  }
  .play :global(svg) { width: 1.1em; height: 1.1em; }
  .play:hover:not(:disabled) { background: var(--accent-hover); transform: translateY(-1px); }
  .play:active:not(:disabled) { transform: scale(0.97); }
  .play:disabled { opacity: 0.6; cursor: default; }
  .play.waiting { opacity: 0.85; }
  .note {
    border: 0; text-align: left; cursor: pointer; font-size: var(--fs-xs);
    padding: var(--s-2); border-radius: var(--r-sm); background: var(--accent-soft); color: var(--text);
    animation: rise var(--t-base) var(--ease);
  }
  .note.error { background: var(--danger-soft); color: var(--danger); }
</style>
