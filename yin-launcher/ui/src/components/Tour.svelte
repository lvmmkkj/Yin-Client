<script lang="ts">
  import { onMount, tick } from "svelte";
  import { go, type Page } from "../lib/nav";

  let { onclose }: { onclose: () => void } = $props();

  // `target` é o valor de data-tour do elemento destacado; sem ele o cartão fica no meio.
  const STEPS: { title: string; text: string; page: Page; target?: string }[] = [
    { page: "home", title: "Bem-vindo ao Yin Launcher", text: "Em menos de um minuto você aprende onde fica cada coisa. Pode pular quando quiser." },
    { page: "accounts", target: "account", title: "1. Entre na sua conta", text: "Adicione sua conta Microsoft (original) ou uma conta offline. A conta escolhida aparece sempre aqui embaixo." },
    { page: "versions", target: "versions", title: "2. Escolha a versão", text: "Crie um perfil com a versão do Minecraft que quiser jogar. O Java certo é baixado sozinho." },
    { page: "home", target: "play", title: "3. Aperte Jogar", text: "Selecione o perfil, ligue ou desligue o Yin Client e clique em Jogar. A primeira vez demora mais, porque baixa o jogo." },
    { page: "profiles", target: "profiles", title: "Perfis", text: "Organize seus perfis: cada um guarda a própria versão, mods e memória." },
    { page: "addons", target: "addons", title: "Addons & Mods", text: "Instale e desligue mods, texturas e shaders do perfil escolhido." },
    { page: "cosmetics", target: "cosmetics", title: "Cosméticos", text: "Capas, asas, acessórios e auras. Experimente no seu personagem antes de equipar." },
    { page: "friends", target: "friends", title: "Amigos", text: "Veja quem dos seus amigos está online." },
    { page: "settings", target: "settings", title: "Configurações", text: "Memória RAM, janela do jogo e o que o launcher faz ao abrir o Minecraft." },
    { page: "home", title: "Tudo pronto!", text: "Dentro do jogo, aperte Right Shift para abrir o menu do Yin Client. Para rever este tour, clique em Tutorial no rodapé." },
  ];

  const CARD = 320;
  const GAP = 14;

  let dialog: HTMLDialogElement;
  let card = $state<HTMLDivElement>();
  let index = $state(0);
  let spot = $state<{ x: number; y: number; w: number; h: number } | null>(null);
  let pos = $state({ x: 0, y: 0 });

  const step = $derived(STEPS[index]!);
  const last = $derived(index === STEPS.length - 1);

  async function place(): Promise<void> {
    await tick();
    const el = step.target ? document.querySelector(`[data-tour="${step.target}"]`) : null;
    el?.scrollIntoView({ block: "nearest" });
    const r = el?.getBoundingClientRect();
    spot = r ? { x: r.x - 6, y: r.y - 6, w: r.width + 12, h: r.height + 12 } : null;
    const h = card?.offsetHeight ?? 200;
    const clamp = (v: number, max: number) => Math.max(GAP, Math.min(v, max - GAP));
    let x = (innerWidth - CARD) / 2;
    let y = (innerHeight - h) / 2;
    if (spot) {
      // À direita do destaque (menu lateral); sem espaço, à esquerda (botão Jogar).
      x = spot.x + spot.w + GAP + CARD <= innerWidth ? spot.x + spot.w + GAP : spot.x - GAP - CARD;
      y = spot.y + spot.h / 2 - h / 2;
    }
    pos = { x: clamp(x, innerWidth - CARD), y: clamp(y, innerHeight - h) };
  }

  function show(i: number): void {
    index = i;
    go(STEPS[i]!.page);
    void place();
    // A tela recém-aberta pode mudar de tamanho ao terminar de carregar.
    setTimeout(() => void place(), 250);
  }

  function keys(e: KeyboardEvent): void {
    if (e.key === "ArrowRight" && !last) show(index + 1);
    else if (e.key === "ArrowLeft" && index > 0) show(index - 1);
  }

  function finish(): void {
    go("home");
    onclose();
  }

  onMount(() => {
    dialog.showModal();
    show(0);
  });
</script>

<svelte:window onresize={() => void place()} />

<!-- <dialog> modal: prende o foco, bloqueia os cliques atrás e fecha no Esc. -->
<dialog bind:this={dialog} class="tour" aria-labelledby="tour-title" aria-describedby="tour-text" oncancel={(e) => { e.preventDefault(); finish(); }} onkeydown={keys}>
  {#if spot}
    <div class="spot" style="left:{spot.x}px; top:{spot.y}px; width:{spot.w}px; height:{spot.h}px"></div>
  {:else}
    <div class="absolute inset-0 bg-black/70"></div>
  {/if}

  <div bind:this={card} class="absolute rounded-2xl border border-white/15 bg-[#0e111a] p-4 shadow-2xl" style="left:{pos.x}px; top:{pos.y}px; width:{CARD}px">
    <div class="text-[10px] font-mono-num text-slate-500">{index + 1} / {STEPS.length}</div>
    <h2 id="tour-title" class="text-sm font-bold text-white mt-1">{step.title}</h2>
    <p id="tour-text" class="text-xs text-slate-300 leading-relaxed mt-1.5" aria-live="polite">{step.text}</p>
    <div class="flex items-center justify-between gap-2 mt-4">
      <button type="button" class="text-[11px] text-slate-400 hover:text-white transition" class:invisible={last} onclick={finish}>Pular tutorial</button>
      <div class="flex gap-2">
        {#if index > 0}<button type="button" class="btn-ghost px-3 py-1.5 rounded-lg text-xs font-semibold text-white" onclick={() => show(index - 1)}>Voltar</button>{/if}
        <!-- svelte-ignore a11y_autofocus -->
        <button type="button" autofocus class="btn-play px-3 py-1.5 rounded-lg text-xs font-bold" onclick={() => (last ? finish() : show(index + 1))}>{last ? "Começar" : "Próximo"}</button>
      </div>
    </div>
  </div>
</dialog>

<style>
  .tour { position: fixed; inset: 0; width: 100%; height: 100%; max-width: none; max-height: none; margin: 0; padding: 0; border: 0; background: transparent; color: inherit; overflow: hidden; }
  .tour::backdrop { background: transparent; }
  .spot { position: absolute; border-radius: 14px; border: 2px solid var(--accent); box-shadow: 0 0 0 100vmax rgba(0, 0, 0, 0.7), 0 0 24px var(--accent-glow); transition: all 0.2s ease; }
</style>
