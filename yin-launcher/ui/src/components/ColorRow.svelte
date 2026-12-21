<script lang="ts">
  import { PALETTE } from "../lib/palette";

  let { label, value, onpick }: { label: string; value: string; onpick: (color: string) => void } = $props();
</script>

<div>
  <span class="text-[11px] text-slate-300 block mb-1.5">{label}</span>
  <div class="flex flex-wrap gap-1.5">
    {#each PALETTE as color (color)}
      <button type="button" class="w-5 h-5 rounded-full border border-white/20 transition hover:scale-110 {value === color ? 'ring-2 ring-white' : ''}" style="background:{color}" aria-label="{label} {color}" title={color} onclick={() => onpick(color)}></button>
    {/each}
    <input type="color" class="w-5 h-5 bg-transparent border-0 p-0 cursor-pointer" value={value.toLowerCase()} title="Outra cor" aria-label="{label}: outra cor" oninput={(e) => onpick(e.currentTarget.value.toUpperCase())} />
  </div>
</div>
