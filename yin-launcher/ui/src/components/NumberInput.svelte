<script lang="ts">
  /** Deixa digitar livremente e só ajusta aos limites ao sair do campo. */
  let { label, value, min, max, onchange }: { label: string; value: number; min: number; max: number; onchange: (value: number) => void } = $props();
  let text = $state("");
  $effect(() => { text = String(value); });
</script>

<input type="number" class="num" aria-label={label} {min} {max} bind:value={text}
  oninput={() => {
    const n = Number(text);
    if (String(text) !== "" && n >= min && n <= max) onchange(Math.round(n));
  }}
  onblur={() => {
    const n = Math.round(Math.min(max, Math.max(min, Number(text) || min)));
    text = String(n);
    if (n !== value) onchange(n);
  }} />

<style>
  .num { width: 6.5rem !important; }
</style>
