<script lang="ts">
  import { PALETTE } from "../lib/palette";

  let { label, value, onpick }: { label: string; value: string; onpick: (color: string) => void } = $props();
  let text = $state("");
  $effect(() => { text = value; });
</script>

<div class="color-row">
  <span class="small muted">{label}</span>
  <div class="choices">
    {#each PALETTE as color (color)}
      <button type="button" class="swatch" class:selected={value === color} style:background={color} onclick={() => onpick(color)} aria-label={`${label} ${color}`} title={color}></button>
    {/each}
    <input type="color" class="swatch custom" value={value.toLowerCase()} oninput={(e) => onpick(e.currentTarget.value.toUpperCase())} aria-label={`${label}: outra cor`} title="Outra cor" />
    <input class="hex mono" bind:value={text} maxlength="7" spellcheck="false" aria-label={`${label}: código`}
      oninput={() => {
        const match = /^#?([0-9a-f]{6})$/i.exec(text.trim());
        if (match) onpick(`#${match[1]!.toUpperCase()}`);
      }}
      onblur={() => (text = value)} />
  </div>
</div>
