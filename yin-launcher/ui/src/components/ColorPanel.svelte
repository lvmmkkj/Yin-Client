<script lang="ts">
  import { EFFECTS, SLOTS, type Look } from "../lib/skin/catalog";
  import { shades } from "../lib/palette";
  import ColorRow from "./ColorRow.svelte";

  /** Cor, tons, efeito e segunda cor do lugar escolhido. */
  let { look, slot, onchange }: { look: Look; slot: number; onchange: (change: Partial<Look>) => void } = $props();
  const at = <T,>(list: T[], value: T) => list.map((old, i) => (i === slot ? value : old));
  const color = $derived(look.colors[slot]!);
  const effect = $derived(look.effects[slot]!);
  const pick = (value: string) => onchange({ colors: at(look.colors, value) });
</script>

<div class="panel">
  <div class="color-row">
    <span class="small muted">Efeito</span>
    <div class="choices">
      <div class="segmented">
        {#each EFFECTS as name (name)}
          <button type="button" aria-pressed={effect === name} onclick={() => onchange({ effects: at(look.effects, name) })}>{name}</button>
        {/each}
      </div>
    </div>
  </div>

  {#if effect !== "Arco-íris"}
    <ColorRow label="Cor" value={color} onpick={pick} />
    <div class="color-row">
      <span class="small muted">Tons</span>
      <div class="choices">
        {#each shades(color) as tone, i (i)}
          <button type="button" class="swatch" style:background={tone} onclick={() => pick(tone)} aria-label={`Tom ${tone}`} title={tone}></button>
        {/each}
      </div>
    </div>
  {/if}
  {#if effect === "Duas cores"}<ColorRow label="2ª cor" value={look.seconds[slot]!} onpick={(value) => onchange({ seconds: at(look.seconds, value) })} />{/if}
  {#if slot === 0}<ColorRow label="Desenho" value={look.detail} onpick={(detail) => onchange({ detail })} />{/if}

  <div class="inline">
    <button type="button" class="btn sm" onclick={() => onchange({
      colors: SLOTS.map(() => color),
      effects: SLOTS.map(() => effect),
      seconds: SLOTS.map(() => look.seconds[slot]!),
    })}>Usar esta cor em tudo</button>
    <button type="button" class="btn sm" onclick={() => onchange({
      colors: at(look.colors, SLOTS[slot]!.initialColor),
      effects: at(look.effects, "Fixa"),
    })}>Cor original</button>
  </div>
</div>

<style>
  .panel { display: flex; flex-direction: column; gap: var(--s-2); }
  .panel :global(.color-row) { display: grid; grid-template-columns: 5rem 1fr; align-items: center; gap: var(--s-2); }
  .panel :global(.choices) { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; }
  .panel :global(.swatch) {
    width: 1.5rem; height: 1.5rem; border-radius: 50%; padding: 0; cursor: pointer;
    border: 2px solid var(--line-strong); transition: transform var(--t-fast);
  }
  .panel :global(.swatch:hover) { transform: scale(1.12); }
  .panel :global(.swatch.selected) { border-color: var(--accent); box-shadow: 0 0 0 2px var(--accent-soft); }
  .panel :global(.swatch.custom) { background: conic-gradient(red, yellow, lime, cyan, blue, magenta, red); }
  .panel :global(.swatch.custom::-webkit-color-swatch) { opacity: 0; }
  .panel :global(.hex) { width: 6rem !important; height: 1.8rem !important; font-size: var(--fs-xs); }
</style>
