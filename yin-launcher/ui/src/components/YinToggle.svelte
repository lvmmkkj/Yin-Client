<script lang="ts">
  import { yinHint } from "../lib/yin";

  /** Chave do Yin Client numa instância. `loader` é o da instância; "vanilla" quando não tem. */
  let { version, loader, checked, disabled = false, onchange }: {
    version: string; loader: string; checked: boolean; disabled?: boolean; onchange: (on: boolean) => void;
  } = $props();
  const info = $derived(yinHint(version, loader));
</script>

<label class="yin" class:off={!info.possible}>
  <span class="switch">
    <input type="checkbox" role="switch" checked={info.possible && checked} disabled={disabled || !info.possible} onchange={(e) => onchange(e.currentTarget.checked)} />
    <span></span>
  </span>
  <span class="text"><strong>Yin Client</strong><small>{info.hint}</small></span>
</label>

<style>
  .yin {
    display: flex; align-items: flex-start; gap: var(--s-3);
    padding: var(--s-3) var(--s-4); border-radius: var(--r-md);
    background: var(--accent-soft); border: 1px solid transparent; cursor: pointer;
  }
  .yin.off { background: var(--layer); cursor: default; }
  .text { display: flex; flex-direction: column; gap: 2px; }
  small { color: var(--text-2); font-size: var(--fs-xs); }
</style>
