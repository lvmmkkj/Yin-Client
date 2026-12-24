<script lang="ts">
  import { api, type AccountView, type CapeImagesView, type MojangCape } from "../lib/bridge";
  import { errorText } from "../lib/util";

  /** Capa da própria imagem e capas da Mojang: só daqui, antes de abrir o jogo. */
  let { instanceId, account, onpick }: { instanceId: string; account: AccountView | undefined; onpick: () => void } = $props();

  const RULES = "Imagens vulgares, pornográficas, violentas, de ódio ou que exponham alguém são proibidas. Quem agir de má-fé perde para sempre o acesso a todos os cosméticos e passa a aparecer com um ícone de X ao lado do nick.";

  let own = $state<CapeImagesView | null>(null);
  let capes = $state<MojangCape[] | null>(null);
  let error = $state<string | null>(null);

  const run = async (work: () => Promise<void>) => {
    error = null;
    try { await work(); } catch (e) { error = errorText(e); }
  };
  const reload = async (id: string) => { own = await api.capeImages(id); };

  $effect(() => {
    const id = instanceId;
    own = null;
    if (id) void run(() => reload(id));
  });

  const microsoft = $derived(account?.kind === "microsoft");

  async function loadCapes(): Promise<void> {
    await run(async () => { capes = await api.mojangCapes(account!.uuid); });
  }
  $effect(() => {
    capes = null;
    if (account?.kind === "microsoft") void loadCapes();
  });

  async function wear(name: string): Promise<void> {
    await run(async () => {
      await api.saveCosmetics(instanceId, true, { "Imagem da capa": name });
      await reload(instanceId);
      if (name) onpick();
    });
  }

  /** Recorta no formato da capa (10 x 16) antes de mandar para o launcher. */
  async function send(input: HTMLInputElement): Promise<void> {
    const file = input.files?.[0];
    input.value = "";
    if (!file) return;
    await run(async () => {
      const image = await createImageBitmap(file).catch(() => { throw new Error("Não deu para ler a imagem."); });
      const canvas = document.createElement("canvas");
      canvas.width = 160;
      canvas.height = 256;
      const scale = Math.max(160 / image.width, 256 / image.height);
      const [w, h] = [image.width * scale, image.height * scale];
      canvas.getContext("2d")!.drawImage(image, (160 - w) / 2, (256 - h) / 2, w, h);
      await wear(await api.addCapeImage(instanceId, file.name, canvas.toDataURL("image/png")));
    });
  }

  const thumb = (on: boolean) => `rounded-md overflow-hidden border ${on ? "accent-border" : "border-white/10"}`;
</script>

<div class="space-y-2">
  <div class="text-[11px] text-slate-400">Sua imagem</div>
  {#if own && !own.accepted}
    <p class="text-[11px] text-slate-400">{RULES}</p>
    <button type="button" class="btn-ghost px-2.5 py-1 rounded-lg text-[11px] text-white" onclick={() => void run(async () => { await api.acceptCapeRules(instanceId); await reload(instanceId); })}>Li e aceito as regras</button>
  {:else if own}
    <label class="btn-ghost inline-block px-2.5 py-1 rounded-lg text-[11px] text-white cursor-pointer">
      Escolher imagem...
      <input type="file" accept="image/png,image/jpeg,image/gif,image/bmp" class="sr-only" onchange={(e) => void send(e.currentTarget)} />
    </label>
    {#if own.images.length}
      <div class="flex flex-wrap gap-1.5">
        {#each own.images as image (image.name)}
          <button type="button" class={thumb(own.chosen === image.name)} title={image.name} aria-label={image.name} aria-pressed={own.chosen === image.name} onclick={() => void wear(own!.chosen === image.name ? "" : image.name)}><img src={image.url} alt="" class="w-10 h-16 object-cover" /></button>
        {/each}
      </div>
    {/if}
  {/if}

  <div class="text-[11px] text-slate-400 pt-1">Capas da sua conta Mojang</div>
  {#if !microsoft}
    <p class="text-[11px] text-slate-500">Escolha uma conta Microsoft para ver as capas dela.</p>
  {:else if capes === null}
    <p class="text-[11px] text-slate-500">{error ? "Não foi possível carregar." : "Carregando..."}</p>
  {:else if capes.length === 0}
    <p class="text-[11px] text-slate-500">Esta conta não tem capas.</p>
  {:else}
    <div class="flex flex-wrap gap-1.5">
      {#each capes as cape (cape.id)}
        <button type="button" class="{thumb(cape.active)} px-2 py-1 text-[11px] text-white" aria-pressed={cape.active} onclick={() => void run(async () => { await api.setMojangCape(account!.uuid, cape.active ? "" : cape.id); capes = await api.mojangCapes(account!.uuid); })}>{cape.name}</button>
      {/each}
    </div>
  {/if}
  {#if error}<p class="notice notice-error">{error}</p>{/if}
</div>
