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

<div class="space-y-3">
  <label class="block">
    <span class="text-[11px] text-slate-300 block mb-1.5">Efeito</span>
    <select class="field-input" value={effect} onchange={(e) => onchange({ effects: at(look.effects, e.currentTarget.value as (typeof EFFECTS)[number]) })}>
      {#each EFFECTS as name (name)}<option value={name}>{name}</option>{/each}
    </select>
  </label>
  {#if effect !== "Arco-íris"}
    <ColorRow label="Cor" value={color} onpick={pick} />
    <div class="flex gap-1.5">
      {#each shades(color) as tone, i (i)}
        <button type="button" class="w-5 h-5 rounded-full border border-white/20" style="background:{tone}" aria-label="Tom {tone}" title={tone} onclick={() => pick(tone)}></button>
      {/each}
    </div>
  {/if}
  {#if effect === "Duas cores"}<ColorRow label="2ª cor" value={look.seconds[slot]!} onpick={(value) => onchange({ seconds: at(look.seconds, value) })} />{/if}
  {#if slot === 0}<ColorRow label="Desenho" value={look.detail} onpick={(detail) => onchange({ detail })} />{/if}
  <div class="flex gap-1.5">
    <button type="button" class="btn-ghost flex-1 py-1.5 rounded-lg text-[11px] text-white" onclick={() => onchange({ colors: SLOTS.map(() => color), effects: SLOTS.map(() => effect), seconds: SLOTS.map(() => look.seconds[slot]!) })}>Usar em tudo</button>
    <button type="button" class="btn-ghost flex-1 py-1.5 rounded-lg text-[11px] text-slate-300" onclick={() => onchange({ colors: at(look.colors, SLOTS[slot]!.initialColor), effects: at(look.effects, "Fixa") })}>Cor original</button>
  </div>
</div>
