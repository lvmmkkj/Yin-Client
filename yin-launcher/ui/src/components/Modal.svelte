<script lang="ts">
  import type { Snippet } from "svelte";
  import Icon from "./Icon.svelte";

  /** Janela sobre a tela. Fecha com Esc e com um clique fora do cartão. */
  let { title, onclose, children }: { title: string; onclose: () => void; children: Snippet } = $props();
</script>

<svelte:window onkeydown={(e) => { if (e.key === "Escape") onclose(); }} />

<!-- svelte-ignore a11y_no_static_element_interactions -->
<div class="backdrop" onmousedown={(e) => { if (e.target === e.currentTarget) onclose(); }}>
  <div class="modal" role="dialog" aria-modal="true" aria-label={title}>
    <header>
      <h2>{title}</h2>
      <button class="btn ghost icon" onclick={onclose} aria-label="Fechar"><Icon name="x" /></button>
    </header>
    <div class="stack">{@render children()}</div>
  </div>
</div>

<style>
  .backdrop {
    position: fixed; inset: 0; z-index: 50;
    display: grid; place-items: center; padding: var(--s-4);
    background: rgba(0, 0, 0, 0.5); backdrop-filter: blur(4px);
    animation: fade var(--t-fast) var(--ease);
  }
  .modal {
    width: min(32rem, 100%); max-height: 85vh; overflow: auto;
    background: var(--glass-strong); backdrop-filter: blur(var(--blur));
    border: 1px solid var(--line); border-radius: var(--r-lg);
    padding: var(--s-5); box-shadow: var(--shadow);
    animation: rise var(--t-base) var(--ease);
  }
  header { display: flex; align-items: center; justify-content: space-between; margin-bottom: var(--s-3); }
</style>
