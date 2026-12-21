<script lang="ts">
  let { on, label, disabled = false, onchange }: { on: boolean; label: string; disabled?: boolean; onchange: (on: boolean) => void } = $props();
</script>

<button type="button" role="switch" aria-checked={on} aria-label={label} class="toggle-track" class:on {disabled} onclick={() => onchange(!on)}>
  <div class="toggle-thumb"></div>
</button>
