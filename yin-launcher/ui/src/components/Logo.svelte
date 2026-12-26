<script lang="ts">
  let { size = "w-5 h-5" }: { size?: string } = $props();
</script>

<svg viewBox="0 0 64 64" class="{size} shrink-0" aria-hidden="true">
  <circle cx="32" cy="32" r="30" fill="#0b0e15" stroke="var(--accent)" stroke-width="2.5" />
  <path d="M32 2a30 30 0 0 1 0 60 15 15 0 0 1 0-30 15 15 0 0 0 0-30z" fill="var(--accent)" />
  <circle cx="32" cy="17" r="4.5" fill="var(--accent)" />
  <circle cx="32" cy="47" r="4.5" fill="#0b0e15" />
</svg>
