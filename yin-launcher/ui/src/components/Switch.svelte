<script lang="ts">
  let { checked = $bindable(false), disabled = false, label, onchange }: {
    checked?: boolean; disabled?: boolean; label?: string; onchange?: (on: boolean) => void;
  } = $props();
</script>

<span class="switch">
  <input type="checkbox" role="switch" bind:checked {disabled} aria-label={label} onchange={() => onchange?.(checked)} />
  <span></span>
</span>
