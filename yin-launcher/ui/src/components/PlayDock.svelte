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
  </button>
  {#if current}<span class="which" title={current.name}>{current.minecraftVersion}</span>{/if}
  {#if message}
    <button class="note" class:error={message.error} onclick={() => (message = null)} title="Fechar">{message.text}</button>
  {/if}
</div>

<style>
  .dock { position: relative; display: flex; flex-direction: column; align-items: center; gap: 4px; }
  .play {
    width: 3.4rem; height: 3.4rem; border-radius: 50%; border: 0; cursor: pointer;
    display: grid; place-items: center; background: var(--accent); color: var(--accent-text);
    box-shadow: 0 0 0 4px color-mix(in srgb, var(--accent) 18%, transparent), 0 8px 24px color-mix(in srgb, var(--accent) 40%, transparent);
    transition: transform var(--t-fast) var(--ease), background var(--t-fast);
  }
  .play :global(svg) { width: 1.3rem; height: 1.3rem; margin-left: 2px; }
  .play:hover:not(:disabled) { transform: scale(1.06); background: var(--accent-hover); }
  .play:active:not(:disabled) { transform: scale(0.95); }
  .play:disabled { opacity: 0.6; cursor: default; }
  .which { font-size: 0.64rem; color: var(--text-3); font-family: var(--mono); }
  .note {
    position: absolute; left: calc(100% + 0.75rem); bottom: 0; z-index: 45; width: 18rem;
    border: 0; text-align: left; cursor: pointer; font-size: var(--fs-xs);
    padding: var(--s-3); border-radius: var(--r-md); background: var(--ink); color: var(--ink-text); box-shadow: var(--shadow);
    animation: rise var(--t-base) var(--ease);
  }
  .note.error { background: var(--danger); color: #fff; }
</style>
