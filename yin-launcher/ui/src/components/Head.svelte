<script lang="ts">
  import type { Snippet } from "svelte";
  let { title, text, children }: { title: string; text: string; children?: Snippet } = $props();
</script>

<div class="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
  <div>
    <h2 class="text-lg font-bold text-white">{title}</h2>
    <p class="text-xs text-slate-400">{text}</p>
  </div>
  {@render children?.()}
</div>
