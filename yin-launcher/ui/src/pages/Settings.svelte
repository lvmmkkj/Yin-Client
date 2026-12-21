<script lang="ts">
  import { onMount } from "svelte";
  import { api, type SettingsView, type StorageView } from "../lib/bridge";
  import { errorText } from "../lib/util";
  import { loadSettings, patchSettings, settings } from "../lib/settings";
  import { showToast } from "../lib/toast";
  import Head from "../components/Head.svelte";
  import Toggle from "../components/Toggle.svelte";

  const RESOLUTIONS = [["854 × 480", 854, 480], ["1280 × 720 (HD)", 1280, 720], ["1920 × 1080 (Full HD)", 1920, 1080], ["2560 × 1440 (2K QHD)", 2560, 1440]] as const;
  type Flag = "fullscreen" | "minimizeOnPlay" | "consoleOnPlay" | "installYin" | "performanceMods" | "smoothJava" | "reduceMotion";
  const FLAGS: { key: Flag; title: string; text: string }[] = [
    { key: "fullscreen", title: "Iniciar em Tela Cheia", text: "Abre o jogo em tela cheia." },
    { key: "minimizeOnPlay", title: "Minimizar ao abrir o jogo", text: "O launcher volta quando o jogo fecha." },
    { key: "consoleOnPlay", title: "Abrir o console ao jogar", text: "Mostra o log do jogo enquanto ele roda." },
    { key: "installYin", title: "Yin Client nos perfis novos", text: "Liga o client por padrão nas versões compatíveis." },
    { key: "performanceMods", title: "Mods de desempenho", text: "Instala as otimizações de FPS junto com o client." },
    { key: "smoothJava", title: "Java suave", text: "Ajustes do Java para o jogo travar menos." },
    { key: "reduceMotion", title: "Reduzir animações", text: "Desliga as transições do launcher." },
  ];

  let error = $state<string | null>(null);
  let usage = $state<StorageView | null>(null);
  let confirming = $state(false);

  onMount(() => {
    api.storageUsage().then((u) => (usage = u)).catch(() => undefined);
  });

  function save(change: Partial<SettingsView>): void {
    error = null;
    void patchSettings(change).catch((e: unknown) => {
      error = errorText(e);
      void loadSettings().catch(() => undefined);
    });
  }

  const s = $derived($settings);
  const gigas = $derived(s ? Math.round(s.defaultMemoryMb / 1024) : 2);
  const resolutions = $derived(
    s && !RESOLUTIONS.some(([, w, h]) => w === s.gameWidth && h === s.gameHeight)
      ? [[`${s.gameWidth} × ${s.gameHeight}`, s.gameWidth, s.gameHeight] as const, ...RESOLUTIONS]
      : RESOLUTIONS,
  );

  const size = (bytes: number) => (bytes >= 1e9 ? `${(bytes / 1073741824).toFixed(1)} GB` : `${Math.round(bytes / 1048576)} MB`);

  async function reset(): Promise<void> {
    try {
      await api.resetSettings();
      await loadSettings();
      confirming = false;
      showToast("Configurações restauradas");
    } catch (e) {
      error = errorText(e);
    }
  }
</script>

<section class="space-y-5 max-w-3xl">
  <Head title="Configurações do Launcher" text="Memória, resolução, Java e comportamento da janela. Cada mudança é salva na hora." />
  {#if error}<p class="notice notice-error">{error}</p>{/if}

  {#if s}
    <div class="glass-card rounded-2xl p-5 space-y-5">
      <div>
        <div class="flex items-center justify-between mb-2">
          <div>
            <div class="text-sm font-semibold text-white">Memória Alocada (RAM)</div>
            <div class="text-[11px] text-slate-400">Recomendado: 4 GB para 1.8.9 ou 6–8 GB para shaders e modpacks.</div>
          </div>
          <span class="text-base font-mono-num font-bold accent-text">{gigas} GB</span>
        </div>
        <input type="range" min="1" max="16" step="1" value={gigas} class="yin-slider" aria-label="Memória em GB" onchange={(e) => save({ defaultMemoryMb: Number(e.currentTarget.value) * 1024 })} />
        <div class="flex justify-between text-[10px] font-mono-num text-slate-500 mt-1"><span>1 GB</span><span>4 GB</span><span>8 GB</span><span>12 GB</span><span>16 GB</span></div>
      </div>

      <div class="border-t border-white/10 pt-4">
        <label class="block">
          <span class="text-xs font-semibold text-slate-200 block mb-1.5">Resolução Inicial</span>
          <select class="field-input" value="{s.gameWidth}x{s.gameHeight}" onchange={(e) => { const [w, h] = e.currentTarget.value.split("x").map(Number); save({ gameWidth: w, gameHeight: h }); }}>
            {#each resolutions as [label, w, h] (label)}<option value="{w}x{h}">{label}</option>{/each}
          </select>
        </label>
      </div>

      <div class="border-t border-white/10 pt-4 space-y-3.5">
        {#each FLAGS as f (f.key)}
          <div class="flex items-center justify-between gap-4">
            <div>
              <div class="text-xs font-semibold text-white">{f.title}</div>
              <div class="text-[11px] text-slate-400">{f.text}</div>
            </div>
            <Toggle on={s[f.key]} label={f.title} onchange={(on) => save({ [f.key]: on })} />
          </div>
        {/each}
      </div>

      <label class="block border-t border-white/10 pt-4">
        <span class="text-xs font-semibold text-slate-200 flex justify-between mb-1.5"><span>Escala da interface</span><span class="font-mono-num">{s.uiScale}%</span></span>
        <input type="range" min="80" max="130" step="5" value={s.uiScale} class="yin-slider" onchange={(e) => save({ uiScale: Number(e.currentTarget.value) })} />
      </label>
    </div>

    <div class="glass-card rounded-2xl p-5 space-y-4">
      <div class="flex items-center justify-between gap-4">
        <div>
          <div class="text-sm font-semibold text-white">Modo Avançado</div>
          <div class="text-[11px] text-slate-400">Java, argumentos, memória inicial e prioridade. Desligado, o launcher escolhe sozinho.</div>
        </div>
        <Toggle on={s.advancedMode} label="Modo Avançado" onchange={(on) => save({ advancedMode: on, advancedAccepted: true })} />
      </div>
      <div class="grid grid-cols-2 gap-4">
        {#if s.advancedMode}
        <label class="block"><span class="text-xs text-slate-300 block mb-1.5">Runtime Java</span>
          <input class="field-input font-mono-num" value={s.javaPath} placeholder="Automático (baixado pelo launcher)" onchange={(e) => save({ javaPath: e.currentTarget.value.trim() })} /></label>
        <label class="block"><span class="text-xs text-slate-300 block mb-1.5">Argumentos JVM</span>
          <input class="field-input font-mono-num" value={s.defaultJvmArgs} placeholder="-XX:+UseG1GC" onchange={(e) => save({ defaultJvmArgs: e.currentTarget.value.trim() })} /></label>
        <label class="block"><span class="text-xs text-slate-300 block mb-1.5">Memória inicial (MB, 0 = automático)</span>
          <input type="number" min="0" step="256" class="field-input font-mono-num" value={s.minMemoryMb} onchange={(e) => save({ minMemoryMb: Number(e.currentTarget.value) })} /></label>
        <label class="block"><span class="text-xs text-slate-300 block mb-1.5">Prioridade do processo</span>
          <select class="field-input" value={s.processPriority} onchange={(e) => save({ processPriority: e.currentTarget.value as SettingsView["processPriority"] })}>
            <option value="normal">Normal</option><option value="above">Acima do normal</option><option value="high">Alta</option>
          </select></label>
        <label class="block"><span class="text-xs text-slate-300 block mb-1.5">Argumentos do jogo</span>
          <input class="field-input font-mono-num" value={s.gameArgs} onchange={(e) => save({ gameArgs: e.currentTarget.value.trim() })} /></label>
        {/if}
        <label class="block"><span class="text-xs text-slate-300 block mb-1.5">Downloads ao mesmo tempo</span>
          <input type="number" min="1" max="32" class="field-input font-mono-num" value={s.downloadConcurrency} onchange={(e) => save({ downloadConcurrency: Number(e.currentTarget.value) })} /></label>
        <label class="block"><span class="text-xs text-slate-300 block mb-1.5">Tempo limite da rede (s)</span>
          <input type="number" min="5" max="300" class="field-input font-mono-num" value={s.networkTimeoutSec} onchange={(e) => save({ networkTimeoutSec: Number(e.currentTarget.value) })} /></label>
        <label class="block"><span class="text-xs text-slate-300 block mb-1.5">Tentativas por download</span>
          <input type="number" min="0" max="10" class="field-input font-mono-num" value={s.retries} onchange={(e) => save({ retries: Number(e.currentTarget.value) })} /></label>
      </div>
    </div>

    <div class="glass-card rounded-2xl p-5 space-y-3">
      <div class="flex items-center justify-between gap-3">
        <div class="text-sm font-semibold text-white">Armazenamento</div>
        <span class="font-mono-num text-xs accent-text">{usage ? size(usage.totalBytes) : "Calculando..."}</span>
      </div>
      {#each usage?.items ?? [] as item (item.name)}
        <div class="flex justify-between gap-3 text-xs text-slate-300"><span>{item.label}</span><span class="font-mono-num text-slate-400">{size(item.bytes)}</span></div>
      {/each}
      {#if usage}<p class="text-[11px] text-slate-500 font-mono-num select-text">{usage.dataDir}</p>{/if}
      <div class="flex justify-end gap-2 pt-2">
        {#if confirming}
          <button type="button" class="btn-play px-5 py-2 rounded-xl text-xs font-bold" onclick={() => void reset()}>Confirmar restauração</button>
          <button type="button" class="btn-ghost px-4 py-2 rounded-xl text-xs text-slate-300" onclick={() => (confirming = false)}>Cancelar</button>
        {:else}
          <button type="button" class="btn-ghost px-4 py-2 rounded-xl text-xs font-semibold text-white" onclick={() => (confirming = true)}>Restaurar padrões</button>
        {/if}
      </div>
    </div>
  {/if}
</section>
