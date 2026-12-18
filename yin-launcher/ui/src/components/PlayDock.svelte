<script lang="ts">
  import Icon from "./Icon.svelte";
  import { accounts, chosenAccount, chosenInstance, instances, playChosen } from "../lib/play";
  import { running } from "../lib/running";
  import { go } from "../lib/nav";
  import { errorText } from "../lib/util";

  /** O Jogar de todas as telas: um círculo no fim do trilho, sempre a um clique. */
  let busy = $state(false);
  let message = $state<{ text: string; error: boolean } | null>(null);
  const inGame = $derived($running.has($chosenInstance));
  const current = $derived($instances?.find((i) => i.id === $chosenInstance));
  const title = $derived(!$chosenAccount ? "Adicionar conta" : !current ? "Criar instância" : inGame ? `${current.name} em jogo` : `Jogar ${current.name}`);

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
  void accounts;
</script>

<div class="dock">
  <button class="play" onclick={() => void play()} disabled={busy || inGame} {title} aria-label={title}>
    {#if busy}<span class="spinner"></span>{:else}<Icon name={!$chosenAccount || !current ? "plus" : "play"} />{/if}
    <span>{!$chosenAccount || !current ? "Começar" : inGame ? "Em jogo" : "Jogar"}</span>
    {#if current}<span class="which">{current.minecraftVersion}</span>{/if}
  </button>
  {#if message}
    <button class="note" class:error={message.error} onclick={() => (message = null)} title="Fechar">{message.text}</button>
  {/if}
</div>

<style>
  .dock { position: relative; }
  .play {
    display: inline-flex; align-items: center; gap: var(--s-2); height: 2.3rem; padding: 0 var(--s-4);
    border: 0; border-radius: var(--r-md); cursor: pointer; background: var(--accent); color: var(--accent-text);
    font-size: var(--fs-sm); font-weight: 600; transition: background var(--t-fast), transform var(--t-fast) var(--ease);
  }
  .play :global(svg) { width: 0.95rem; height: 0.95rem; }
  .play:hover:not(:disabled) { background: var(--accent-hover); }
  .play:active:not(:disabled) { transform: scale(0.96); }
  .play:disabled { opacity: 0.6; cursor: default; }
  .which { font-family: var(--mono); font-size: 0.7rem; opacity: 0.7; font-weight: 500; }
  .note {
    position: absolute; right: 0; top: calc(100% + 0.6rem); z-index: 45; width: 18rem;
    text-align: left; cursor: pointer; font-size: var(--fs-xs);
    padding: var(--s-3); border-radius: var(--r-md); background: var(--glass-strong); color: var(--text); border: 1px solid var(--line); box-shadow: var(--shadow);
    animation: rise var(--t-base) var(--ease);
  }
  .note.error { background: var(--danger); color: #fff; }
</style>
