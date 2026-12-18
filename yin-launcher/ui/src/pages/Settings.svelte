<script lang="ts">
  import { onMount, type Snippet } from "svelte";
  import { api, type AccountView, type SettingsView, type StorageView } from "../lib/bridge";
  import { errorText } from "../lib/util";
  import { applyAppearance } from "../lib/appearance";
  import { refreshPlay } from "../lib/play";
  import Icon, { type IconName } from "../components/Icon.svelte";
  import Modal from "../components/Modal.svelte";
  import NumberInput from "../components/NumberInput.svelte";
  import PageHead from "../components/PageHead.svelte";

  type Settings = SettingsView;
  type Tab = "appearance" | "game" | "downloads" | "storage" | "account" | "advanced";

  const TABS: { id: Tab; label: string; icon: IconName }[] = [
    { id: "appearance", label: "Aparência", icon: "palette" },
    { id: "game", label: "Jogo", icon: "bolt" },
    { id: "downloads", label: "Downloads", icon: "download" },
    { id: "storage", label: "Armazenamento", icon: "disk" },
    { id: "account", label: "Conta", icon: "key" },
  ];
  const ACCENTS: { id: Settings["accent"]; label: string; color: string }[] = [
    { id: "sky", label: "Ciano", color: "#22d3ee" },
    { id: "violet", label: "Violeta", color: "#8b5cf6" },
    { id: "jade", label: "Jade", color: "#5fc39d" },
    { id: "ember", label: "Dourado", color: "#c9a46a" },
    { id: "ruby", label: "Rubi", color: "#e5484d" },
    { id: "rose", label: "Rosa", color: "#ec5fa8" },
    { id: "mono", label: "Preto e branco", color: "#e8eaf0" },
  ];
  const MEMORY = [1024, 2048, 3072, 4096, 6144, 8192, 12288, 16384];

  let s = $state<Settings | null>(null);
  let tab = $state<Tab>("appearance");
  let saved = $state(false);
  let dirty = $state(false);
  let error = $state<string | null>(null);
  let asking = $state<"advanced" | "reset" | null>(null);
  let file = $state<HTMLInputElement>();
  /** O que está gravado: a aparência volta para isto se sair sem salvar. */
  let stored: Settings | null = null;

  onMount(() => {
    api.getSettings().then((loaded) => {
      stored = loaded;
      s = loaded;
    }).catch((e: unknown) => (error = errorText(e)));
    loadStorage();
    api.listAccounts().then((list) => (microsoft = list.find((a) => a.kind === "microsoft") ?? null)).catch((e: unknown) => (error = errorText(e)));
    return () => { if (stored) applyAppearance(stored); };
  });

  // A aparência aparece na hora, antes de salvar.
  $effect(() => { if (s) applyAppearance($state.snapshot(s) as Settings); });

  // O aviso de "Salvo" aparece por um instante e a barra sai da frente.
  $effect(() => {
    if (!saved) return;
    const timer = setTimeout(() => (saved = false), 1600);
    return () => clearTimeout(timer);
  });

  function update<K extends keyof Settings>(key: K, value: Settings[K]): void {
    if (!s) return;
    s[key] = value;
    saved = false;
    dirty = true;
  }

  /** Ligar ou desligar o modo avançado vale na hora, sem mexer no resto que ainda não foi salvo. */
  async function setAdvanced(on: boolean): Promise<void> {
    if (!stored || !s) return;
    try {
      stored = await api.saveSettings({ ...stored, advancedMode: on, advancedAccepted: true });
      s.advancedMode = on;
      s.advancedAccepted = true;
      tab = on ? "advanced" : "appearance";
      asking = null;
      error = null;
    } catch (e) {
      error = errorText(e);
    }
  }

  async function reset(): Promise<void> {
    try {
      const result = await api.resetSettings();
      stored = result;
      s = result;
      tab = "appearance";
      asking = null;
      dirty = false;
      saved = true;
      error = null;
    } catch (e) {
      error = errorText(e);
    }
  }

  async function save(): Promise<void> {
    if (!s) return;
    try {
      const result = await api.saveSettings($state.snapshot(s) as Settings);
      stored = result;
      s = result;
      saved = true;
      dirty = false;
      error = null;
    } catch (e) {
      error = errorText(e);
    }
  }

  /** Reduz a imagem para no máximo 1600 px e a guarda como JPEG, para o arquivo de ajustes ficar leve. */
  async function shrinkImage(chosen: File): Promise<string> {
    const bitmap = await createImageBitmap(chosen);
    const scale = Math.min(1, 1600 / Math.max(bitmap.width, bitmap.height));
    const canvas = document.createElement("canvas");
    canvas.width = Math.max(1, Math.round(bitmap.width * scale));
    canvas.height = Math.max(1, Math.round(bitmap.height * scale));
    canvas.getContext("2d")!.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
    bitmap.close();
    return canvas.toDataURL("image/jpeg", 0.82);
  }

  async function pickImage(chosen: File | undefined): Promise<void> {
    if (!chosen) return;
    try {
      update("backgroundImage", await shrinkImage(chosen));
      update("background", "image");
      error = null;
    } catch {
      error = "Não foi possível abrir essa imagem.";
    }
  }

  // Armazenamento: quanto espaço o launcher usa, por pasta. Só mostra; apagar é feito pelas próprias pastas.
  let usage = $state<StorageView | null>(null);
  let loadingStorage = $state(false);
  function loadStorage(): void {
    loadingStorage = true;
    api.storageUsage()
      .then((data) => (usage = data))
      .catch((e: unknown) => (error = errorText(e)))
      .finally(() => (loadingStorage = false));
  }
  function formatBytes(bytes: number): string {
    if (bytes < 1024) return `${bytes} B`;
    const units = ["KB", "MB", "GB", "TB"];
    let value = bytes / 1024;
    let unit = 0;
    while (value >= 1024 && unit < units.length - 1) {
      value /= 1024;
      unit += 1;
    }
    return `${value.toFixed(value >= 100 ? 0 : 1)} ${units[unit]}`;
  }

  // Conta original: a aba Contas some enquanto houver uma conta Microsoft, então a desconexão fica aqui.
  let microsoft = $state<AccountView | null>(null);
  let confirming = $state(false);
  async function disconnect(): Promise<void> {
    if (!microsoft) return;
    try {
      await api.removeAccount(microsoft.uuid);
      microsoft = null;
      confirming = false;
      error = null;
      void refreshPlay().catch(() => undefined);
    } catch (e) {
      error = errorText(e);
    }
  }
</script>

{#snippet row(label: string, control: Snippet, hint?: string)}
  <div class="srow">
    <div class="label"><strong>{label}</strong>{#if hint}<span>{hint}</span>{/if}</div>
    <div class="control">{@render control()}</div>
  </div>
{/snippet}

{#snippet choice<T extends string>(value: T, options: [T, string][], onpick: (v: T) => void)}
  <div class="segmented">
    {#each options as [id, label] (id)}<button type="button" aria-pressed={value === id} onclick={() => onpick(id)}>{label}</button>{/each}
  </div>
{/snippet}

{#snippet toggle(key: "showBanners" | "reduceMotion" | "fullscreen" | "minimizeOnPlay" | "consoleOnPlay" | "installYin" | "performanceMods" | "smoothJava")}
  <span class="switch"><input type="checkbox" role="switch" checked={s![key]} onchange={(e) => update(key, e.currentTarget.checked)} /><span></span></span>
{/snippet}

<section class="stack" class:with-bar={dirty || saved}>
  {#if !s}
    {#if error}<p class="alert error">{error}</p>{:else}<div class="skeleton" style="height:7.5rem"></div><div class="skeleton" style="height:20rem"></div>{/if}
  {:else}
    {@const st = s}
    <PageHead title="Configurações" hue={265} seed={9}>
      <button class="btn" class:primary={st.advancedMode} aria-pressed={st.advancedMode}
        onclick={() => { if (st.advancedMode) void setAdvanced(false); else if (st.advancedAccepted) void setAdvanced(true); else asking = "advanced"; }}>
        <Icon name="sliders" /> {st.advancedMode ? "Modo Avançado ligado" : "Modo Avançado"}
      </button>
    </PageHead>

    <div class="layout">
      <div class="tabs" role="tablist">
        {#each [...TABS, ...(st.advancedMode ? [{ id: "advanced" as const, label: "Avançado", icon: "sliders" as const }] : [])] as t (t.id)}
          <button role="tab" aria-selected={tab === t.id} class:active={tab === t.id} onclick={() => (tab = t.id)}><Icon name={t.icon} /><span>{t.label}</span></button>
        {/each}
      </div>

      <div class="card group">
        {#if tab === "appearance"}
          {#snippet theme()}{@render choice(st.theme, [["system", "Sistema"], ["dark", "Escuro"], ["light", "Claro"]], (v) => update("theme", v))}{/snippet}
          {@render row("Tema", theme)}
          {#snippet accents()}
            <div class="swatches">
              {#each ACCENTS as a (a.id)}
                <button type="button" class="swatch" style:background={a.color} title={a.label} aria-label={a.label} aria-pressed={st.accent === a.id} onclick={() => update("accent", a.id)}></button>
              {/each}
              <label class="swatch pick" aria-pressed={st.accent === "custom"} title="Outra cor" style:background={st.accent === "custom" ? st.accentColor : undefined}>
                <Icon name="plus" />
                <input type="color" value={st.accentColor.toLowerCase()} aria-label="Outra cor" onclick={() => update("accent", "custom")}
                  oninput={(e) => { update("accentColor", e.currentTarget.value); update("accent", "custom"); }} />
              </label>
            </div>
          {/snippet}
          {@render row("Cor de destaque", accents)}
          {#snippet bg()}{@render choice(st.background, [["glow", "Padrão"], ["plain", "Liso"], ["image", "Imagem"]], (v) => { update("background", v); if (v === "image" && !st.backgroundImage) file?.click(); })}{/snippet}
          {@render row("Fundo", bg, "Liso, ou uma imagem sua (um print do jogo fica ótimo).")}
          {#if st.background === "image"}
            {#snippet pickBg()}<button class="btn" onclick={() => file?.click()}>{st.backgroundImage ? "Trocar" : "Escolher"}</button>{/snippet}
            {@render row("Imagem de fundo", pickBg, st.backgroundImage ? "Imagem escolhida." : "Nenhuma imagem escolhida.")}
          {/if}
          <input bind:this={file} type="file" accept="image/png,image/jpeg,image/webp" hidden onchange={(e) => { void pickImage(e.currentTarget.files?.[0]); e.currentTarget.value = ""; }} />
          {#snippet corners()}{@render choice(st.corners, [["square", "Retos"], ["soft", "Suaves"], ["round", "Redondos"]], (v) => update("corners", v))}{/snippet}
          {@render row("Cantos", corners)}
          {#snippet font()}{@render choice(st.font, [["launcher", "Yin"], ["system", "Windows"]], (v) => update("font", v))}{/snippet}
          {@render row("Fonte", font)}
          {#snippet scale()}
            <select value={st.uiScale} onchange={(e) => update("uiScale", Number(e.currentTarget.value))}>
              {#each [90, 100, 110, 125, 150] as v (v)}<option value={v}>{v}%</option>{/each}
            </select>
          {/snippet}
          {@render row("Tamanho da interface", scale, "Além do ajuste automático pela janela.")}
          {#snippet banners()}{@render toggle("showBanners")}{/snippet}
          {@render row("Imagens no topo das páginas", banners)}
          {#snippet motion()}{@render toggle("reduceMotion")}{/snippet}
          {@render row("Reduzir movimento", motion)}
        {:else if tab === "game"}
          {#snippet full()}{@render toggle("fullscreen")}{/snippet}
          {@render row("Abrir em tela cheia", full)}
          {#if !st.fullscreen}
            {#snippet size()}
              <div class="inline">
                <NumberInput label="Largura" value={st.gameWidth} min={640} max={7680} onchange={(v) => update("gameWidth", v)} />
                <span class="muted">×</span>
                <NumberInput label="Altura" value={st.gameHeight} min={360} max={4320} onchange={(v) => update("gameHeight", v)} />
              </div>
            {/snippet}
            {@render row("Tamanho da janela do jogo", size)}
          {/if}
          {#snippet mem()}
            <select value={st.defaultMemoryMb} onchange={(e) => update("defaultMemoryMb", Number(e.currentTarget.value))}>
              {#each [...new Set([...MEMORY, st.defaultMemoryMb])].sort((a, b) => a - b) as mb (mb)}<option value={mb}>{mb / 1024} GB</option>{/each}
            </select>
          {/snippet}
          {@render row("Memória das instâncias novas", mem)}
          {#snippet minimize()}{@render toggle("minimizeOnPlay")}{/snippet}
          {@render row("Minimizar o launcher ao jogar", minimize, "Volta quando o jogo fechar.")}
          {#snippet consoleOn()}{@render toggle("consoleOnPlay")}{/snippet}
          {@render row("Abrir o console ao jogar", consoleOn)}
          {#snippet yin()}{@render toggle("installYin")}{/snippet}
          {@render row("Yin Client ligado por padrão", yin, "Vale para instâncias novas e para as que você não mudou.")}
          {#snippet perf()}{@render toggle("performanceMods")}{/snippet}
          {@render row("Mods de desempenho", perf, "Mais FPS nas versões novas com o Yin Client.")}
          {#snippet java()}{@render toggle("smoothJava")}{/snippet}
          {@render row("Java otimizado", java, "Menos travadas durante o jogo.")}
        {:else if tab === "downloads"}
          {#snippet conc()}<NumberInput label="Downloads simultâneos" value={st.downloadConcurrency} min={1} max={32} onchange={(v) => update("downloadConcurrency", v)} />{/snippet}
          {@render row("Downloads simultâneos", conc, "1 a 32.")}
          {#snippet retries()}<NumberInput label="Tentativas em caso de falha" value={st.retries} min={0} max={10} onchange={(v) => update("retries", v)} />{/snippet}
          {@render row("Tentativas em caso de falha", retries, "0 a 10.")}
          {#snippet timeout()}<NumberInput label="Tempo limite de rede" value={st.networkTimeoutSec} min={5} max={120} onchange={(v) => update("networkTimeoutSec", v)} />{/snippet}
          {@render row("Tempo limite de rede", timeout, "Segundos, de 5 a 120.")}
        {:else if tab === "storage"}
          {#snippet storageActions()}
            <div class="inline">
              <button class="btn sm" onclick={() => void api.openDataFolder().catch((e: unknown) => (error = errorText(e)))}><Icon name="folder" /> Abrir pasta</button>
              <button class="btn sm" onclick={loadStorage} disabled={loadingStorage}>{loadingStorage ? "Atualizando…" : "Atualizar"}</button>
            </div>
          {/snippet}
          {@render row(usage ? `${formatBytes(usage.totalBytes)} usados` : "Calculando…", storageActions, usage?.dataDir)}
          {#each usage?.items ?? [] as item (item.name)}
            <div class="srow">
              <div class="label grow">
                <strong>{item.label}</strong>
                <div class="bar" aria-hidden="true"><div class="fill" style:width={`${usage!.totalBytes ? (item.bytes / usage!.totalBytes) * 100 : 0}%`}></div></div>
              </div>
              <span class="mono small">{formatBytes(item.bytes)}</span>
            </div>
          {/each}
          {#if usage && usage.items.length === 0}<div class="srow"><span class="muted">Nada salvo ainda.</span></div>{/if}
        {:else if tab === "account"}
          <div class="srow">
            <div class="label">
              {#if microsoft}
                <strong>{microsoft.username}</strong><span>Conta Microsoft{microsoft.ownsGame === false ? " — sem Minecraft Java" : ""}</span>
              {:else}
                <strong>Nenhuma conta Microsoft</strong><span>Conecte pela tela Contas.</span>
              {/if}
            </div>
            {#if microsoft && !confirming}<button class="btn danger" onclick={() => (confirming = true)}>Desconectar</button>{/if}
            {#if microsoft && confirming}
              <div class="inline">
                <button class="btn danger" onclick={() => void disconnect()}>Confirmar</button>
                <button class="btn ghost" onclick={() => (confirming = false)}>Cancelar</button>
              </div>
            {/if}
          </div>
        {:else if tab === "advanced"}
          {#snippet javaPath()}<input value={st.javaPath} placeholder={"C:\\Java\\bin\\javaw.exe"} spellcheck="false" oninput={(e) => update("javaPath", e.currentTarget.value)} />{/snippet}
          {@render row("Java personalizado", javaPath, "Caminho do javaw.exe. Vazio: o launcher escolhe.")}
          {#snippet minMem()}
            <select value={st.minMemoryMb} onchange={(e) => update("minMemoryMb", Number(e.currentTarget.value))}>
              <option value={0}>Automática</option>
              {#each [512, 1024, 2048, 4096, 8192] as mb (mb)}<option value={mb}>{mb} MB</option>{/each}
            </select>
          {/snippet}
          {@render row("Memória inicial", minMem, "Quanto o jogo reserva ao abrir.")}
          {#snippet prio()}
            <select value={st.processPriority} onchange={(e) => update("processPriority", e.currentTarget.value as Settings["processPriority"])}>
              <option value="normal">Normal</option>
              <option value="above">Acima do normal</option>
              <option value="high">Alta</option>
            </select>
          {/snippet}
          {@render row("Prioridade do jogo", prio, "Quanto o Windows favorece o Minecraft.")}
          {#snippet jvmArgs()}<input value={st.defaultJvmArgs} placeholder="-XX:+UseG1GC" spellcheck="false" oninput={(e) => update("defaultJvmArgs", e.currentTarget.value)} />{/snippet}
          {@render row("Argumentos JVM", jvmArgs, "Separados por espaço.")}
          {#snippet gameArgs()}<input value={st.gameArgs} placeholder="--demo" spellcheck="false" oninput={(e) => update("gameArgs", e.currentTarget.value)} />{/snippet}
          {@render row("Argumentos do jogo", gameArgs, "Separados por espaço.")}
        {/if}
      </div>
    </div>

    <div class="reset">
      <span class="xs muted">Algo deu errado?</span>
      <button class="btn ghost sm" onclick={() => (asking = "reset")}>Restaurar padrões</button>
    </div>

    {#if error}<p class="alert error">{error}</p>{/if}
  {/if}
</section>

{#if dirty || saved}
  <div class="savebar glass">
    <span class="small" class:ok={saved} class:muted={!saved}>{saved ? "✓ Salvo" : "Há mudanças não salvas"}</span>
    <button class="btn primary" onclick={() => void save()} disabled={!dirty}><Icon name="save" /> Salvar alterações</button>
  </div>
{/if}

{#if asking === "advanced"}
  <Modal title="Modo Avançado" onclose={() => (asking = null)}>
    <p>Estas opções mudam como o Java e o jogo são abertos. Um valor errado pode impedir o jogo de abrir ou deixá-lo instável.</p>
    <p class="muted small">Se algo der errado, use <strong>Restaurar padrões</strong> no fim desta tela ou desligue o Modo Avançado.</p>
    <div class="inline end">
      <button class="btn ghost" onclick={() => (asking = null)}>Cancelar</button>
      <button class="btn primary" onclick={() => void setAdvanced(true)}>Entendi, liberar</button>
    </div>
  </Modal>
{/if}
{#if asking === "reset"}
  <Modal title="Restaurar padrões" onclose={() => (asking = null)}>
    <p>Todas as configurações do launcher voltam ao original, inclusive aparência e a ordem do Início.</p>
    <p class="muted small">Contas, instâncias, mundos e mods não são apagados.</p>
    <div class="inline end">
      <button class="btn ghost" onclick={() => (asking = null)}>Cancelar</button>
      <button class="btn danger-solid" onclick={() => void reset()}>Restaurar tudo</button>
    </div>
  </Modal>
{/if}

<style>
  .with-bar { padding-bottom: 4.5rem; }
  .layout { display: grid; grid-template-columns: 12rem minmax(0, 1fr); gap: var(--s-3); align-items: start; }
  .tabs { display: flex; flex-direction: column; gap: 2px; }
  .tabs button {
    display: flex; align-items: center; gap: var(--s-2); padding: var(--s-2) var(--s-3);
    border: 0; border-radius: var(--r-md); background: transparent; color: var(--text-2); cursor: pointer; text-align: left;
    transition: background var(--t-fast), color var(--t-fast);
  }
  .tabs button :global(svg) { width: 1rem; height: 1rem; }
  .tabs button:hover { background: var(--layer); color: var(--text); }
  .tabs button.active { background: var(--glass); color: var(--text); }
  .tabs button.active :global(svg) { color: var(--accent); }
  .group { padding: var(--s-2) var(--s-4); }
  .srow { display: flex; align-items: center; justify-content: space-between; gap: var(--s-4); padding: var(--s-3) 0; border-bottom: 1px solid var(--line); }
  .srow:last-of-type { border-bottom: 0; }
  .label { display: flex; flex-direction: column; min-width: 0; }
  .label span { color: var(--text-2); font-size: var(--fs-xs); overflow-wrap: anywhere; }
  .control { flex-shrink: 0; max-width: 60%; }
  .control :global(select), .control :global(input:not([type])) { min-width: 12rem; }
  .swatches { display: flex; flex-wrap: wrap; gap: var(--s-2); }
  .swatch { position: relative; width: 1.7rem; height: 1.7rem; border-radius: 50%; border: 2px solid var(--line-strong); padding: 0; cursor: pointer; display: grid; place-items: center; transition: transform var(--t-fast); }
  .swatch:hover { transform: scale(1.1); }
  .swatch[aria-pressed="true"] { border-color: var(--text); box-shadow: 0 0 0 3px var(--accent-soft); }
  .swatch.pick { background: var(--layer); color: var(--text-2); overflow: hidden; }
  .swatch.pick :global(svg) { width: 0.9rem; height: 0.9rem; }
  .swatch.pick input { position: absolute; inset: 0; opacity: 0; cursor: pointer; }
  .bar { height: 5px; margin-top: var(--s-1); border-radius: var(--r-pill); background: var(--layer-active); overflow: hidden; }
  .fill { height: 100%; background: var(--accent); }
  .reset { display: flex; align-items: center; justify-content: flex-end; gap: var(--s-2); }
  .end { justify-content: flex-end; }
  .ok { color: var(--ok); }
  .savebar {
    position: fixed; z-index: 30; left: calc(var(--sidebar) + var(--s-3) * 2); right: var(--s-4); bottom: var(--s-3);
    display: flex; align-items: center; justify-content: space-between; gap: var(--s-3);
    padding: var(--s-2) var(--s-2) var(--s-2) var(--s-4); border-radius: var(--r-pill); box-shadow: var(--shadow);
    animation: rise var(--t-base) var(--ease);
  }
  @media (max-width: 900px) {
    .layout { grid-template-columns: 1fr; }
    .tabs { flex-direction: row; flex-wrap: wrap; }
    .savebar { left: calc(4.6rem + var(--s-3) * 2); }
    .srow { flex-wrap: wrap; }
    .control { max-width: 100%; }
  }
</style>
