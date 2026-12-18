<script lang="ts">
  import { blocks, type Inline } from "../lib/notes";
  let { body }: { body: string } = $props();
</script>

{#snippet text(parts: Inline)}{#each parts as p, i (i)}{#if p.bold}<strong>{p.text}</strong>{:else}{p.text}{/if}{/each}{/snippet}

<div class="notes selectable">
  {#each blocks(body) as b, i (i)}
    {#if b.kind === "ul"}<ul>{#each b.items as item, j (j)}<li>{@render text(item)}</li>{/each}</ul>
    {:else if b.kind === "h"}<h3>{@render text(b.parts)}</h3>
    {:else}<p>{@render text(b.parts)}</p>{/if}
  {/each}
</div>

<style>
  .notes { display: flex; flex-direction: column; gap: var(--s-2); font-size: var(--fs-sm); color: var(--text-2); }
  .notes h3 { color: var(--text); margin-top: var(--s-2); }
  ul { margin: 0; padding-left: var(--s-5); display: grid; gap: var(--s-1); }
  strong { color: var(--text); }
</style>
