<script lang="ts">
  import { onMount } from "svelte";
  import { api, type AccountView, type CosmeticsView, type InstanceView } from "../lib/bridge";
  import { errorText } from "../lib/util";
  import { go } from "../lib/nav";
  import { ACCOUNT_CAPES, defaultLook, lookFromSettings, OUTFITS, settingsFromLook, Slot, SLOTS, STYLES, type Look } from "../lib/skin/catalog";
  import { PALETTE } from "../lib/palette";
  import { skinFor } from "../lib/skin/view";
  import type { Skin } from "../lib/skin/render";
  import ColorPanel from "../components/ColorPanel.svelte";
  import CosmeticThumb from "../components/CosmeticThumb.svelte";
  import Icon from "../components/Icon.svelte";
  import PageHead from "../components/PageHead.svelte";
  import SkinViewer from "../components/SkinViewer.svelte";
  import shot from "../assets/cosmeticos.jpg";

  let { instanceId: initialInstance = "" }: { instanceId?: string } = $props();
  const MOTIONS = [["Parado", 0], ["Andando", 0.5], ["Correndo", 1]] as const;

  let instances = $state<InstanceView[] | null>(null);
  let accounts = $state<AccountView[]>([]);
  let instanceId = $state("");
  let accountUuid = $state("");
  let data = $state<CosmeticsView | null>(null);
  let saved = $state<Look>(defaultLook());
  let look = $state<Look>(defaultLook());
  let slot = $state(0);
  let swing = $state(0.5);
  let busy = $state(false);
  let error = $state<string | null>(null);
  let touched = $state(false);
  let yinDefault = $state(true);
  let skin = $state<Skin | null>(null);
  /** Gravação ainda esperando; é feita na hora se a tela ou a instância mudar. */
  let pending: (() => void) | null = null;

  onMount(() => {
    api.listInstances().then((list) => {
      instances = list;
      // Sem uma pedida, abre na que foi jogada por último.
      const latest = [...list].sort((a, b) => (b.lastPlayed ?? 0) - (a.lastPlayed ?? 0))[0];
      instanceId = list.some((i) => i.id === initialInstance) ? initialInstance : latest?.id ?? "";
    }).catch((e: unknown) => (error = errorText(e)));
    api.listAccounts().then((list) => {
      accounts = list;
      accountUuid = list[0]?.uuid ?? "";
    }).catch((e: unknown) => (error = errorText(e)));
    api.getSettings().then((s) => (yinDefault = s.installYin)).catch(() => undefined);
    return () => pending?.();
  });

  $effect(() => {
    const uuid = accountUuid;
    let cancelled = false;
    void skinFor(uuid).then((s) => { if (!cancelled) skin = s; });
    return () => { cancelled = true; };
  });

  $effect(() => {
    const id = instanceId;
    if (!id) return;
    let cancelled = false;
    data = null;
    error = null;
    touched = false;
    api.getCosmetics(id).then((found) => {
      if (cancelled) return;
      const worn = lookFromSettings(found.settings);
      data = found;
      saved = worn;
      look = worn;
    }).catch((e: unknown) => { if (!cancelled) error = errorText(e); });
    return () => { cancelled = true; };
  });

  const info = $derived(SLOTS[slot]!);
  function set(change: Partial<Look>): void {
    look = { ...look, ...change };
    touched = true;
    error = null;
  }
  const at = <T,>(list: T[], value: T) => list.map((old, i) => (i === slot ? value : old));
  const changes = $derived(settingsFromLook(look, saved));
  // Um perfil que ainda não tem os cosméticos precisa ser salvo mesmo sem mudanças na tela.
  const dirty = $derived(Object.keys(changes).length > 0 || (data !== null && !data.enabled && look.items.some(Boolean)));

  async function save(): Promise<void> {
    busy = true;
    error = null;
    try {
      // Esconder a capa da conta também precisa dos cosméticos ligados.
      const wearing = look.items.some(Boolean) || look.accountCape === "Escondida";
      // O que o perfil ainda não tem vai junto, para o jogo mostrar o mesmo que a prévia.
      const all = settingsFromLook(look, { items: [], colors: [], adjust: [], detail: "", effects: [], seconds: [], styles: [], accountCape: "" as Look["accountCape"] });
      const send = Object.fromEntries(Object.entries(all).filter(([key]) => key in changes || !(key in (data?.settings ?? {}))));
      await api.saveCosmetics(instanceId, wearing, send);
      saved = look;
      if (data) data = { ...data, enabled: wearing, settings: { ...data.settings, ...send } };
    } catch (e) {
      error = errorText(e);
    } finally {
      busy = false;
    }
  }

  // Cada escolha é gravada sozinha, logo depois.
  $effect(() => {
    void look;
    if (!touched || !dirty || busy || error || !data || data.suspended) return;
    const run = () => {
      pending = null;
      void save();
    };
    pending = run;
    const timer = setTimeout(run, 350);
    return () => clearTimeout(timer);
  });

  const instance = $derived(instances?.find((i) => i.id === instanceId));
  const yinOff = $derived(instance !== undefined && !(instance.useYin ?? yinDefault));
  async function enableYin(): Promise<void> {
    try {
      const updated = await api.updateInstance(instanceId, { useYin: true });
      instances = instances?.map((i) => (i.id === updated.id ? updated : i)) ?? null;
    } catch (e) {
      error = errorText(e);
    }
  }

  const wear = (items: number[], colors: (string | null)[]) =>
    set({ items: [...items], colors: look.colors.map((c, i) => colors[i] ?? c), effects: look.effects.map((e, i) => (items[i] ? "Fixa" : e)) });

  const shuffle = () => set({
    items: SLOTS.map((s, i) => (i !== 0 && Math.random() < 0.35 ? 0 : 1 + Math.floor(Math.random() * (s.options.length - 1)))),
    colors: SLOTS.map(() => PALETTE[Math.floor(Math.random() * PALETTE.length)]!),
    effects: SLOTS.map(() => "Fixa" as const),
  });
</script>

<section class="stack">
  <PageHead title="Cosméticos" text="Capas, asas e acessórios por instância. Salvos sozinhos." hue={320} seed={5} image={shot} />
  {#if error}<p class="alert error">{error}</p>{/if}

  {#if instances?.length === 0}
    <div class="empty card">
      <div class="empty-icon"><Icon name="box" /></div>
      <h2>Crie uma instância primeiro</h2>
      <p>Cada instância guarda o próprio visual.</p>
      <button class="btn primary" onclick={() => go("new")}><Icon name="plus" /> Nova instância</button>
    </div>
  {:else}
    <div class="wardrobe">
      <div class="card stage">
        <div class="viewer"><SkinViewer {skin} {look} back label="Prévia dos cosméticos" {swing} /></div>
        <div class="segmented" role="group" aria-label="Movimento na prévia">
          {#each MOTIONS as [label, value] (label)}
            <button type="button" aria-pressed={swing === value} onclick={() => (swing = value)}>{label}</button>
          {/each}
        </div>
        <label class="field">Instância
          <select value={instanceId} onchange={(e) => { pending?.(); instanceId = e.currentTarget.value; }}>
            {#each instances ?? [] as i (i.id)}<option value={i.id}>{i.name} · {i.minecraftVersion}</option>{/each}
          </select>
        </label>
        {#if accounts.length > 0}
          <label class="field">Skin da conta
            <select bind:value={accountUuid}>
              {#each accounts as a (a.uuid)}<option value={a.uuid}>{a.username}</option>{/each}
            </select>
          </label>
        {/if}
        {#if data?.suspended}<p class="alert error">Os cosméticos estão suspensos nesta instalação.</p>{/if}
      </div>

      <div class="card stack">
        {#if yinOff}
          <div class="alert warn">
            <span class="grow">O Yin Client está desligado em <b>{instance!.name}</b>: os cosméticos não aparecem no jogo.</span>
            <button type="button" class="btn sm" onclick={() => void enableYin()}>Ligar o Yin Client</button>
          </div>
        {:else}
          <p class="xs muted" role="status">
            {#if busy || (touched && dirty && !error)}<span class="spinner"></span> Salvando…
            {:else}{touched && !error ? "✓ Salvo em" : "Mudanças são salvas sozinhas em"} {instance?.name ?? "…"}. Vale na próxima vez que o jogo abrir.{/if}
          </p>
        {/if}

        <div class="inline">
          <span class="xs muted">Conjuntos</span>
          {#each OUTFITS as o (o.title)}<button class="btn sm" onclick={() => wear(o.items, o.colors)}>{o.title}</button>{/each}
          <button class="btn sm" onclick={shuffle}><Icon name="shuffle" /> Sortear</button>
          <button class="btn sm ghost" onclick={() => set({ items: SLOTS.map(() => 0) })}><Icon name="trash" /> Tirar tudo</button>
        </div>

        <div class="segmented" role="tablist">
          {#each SLOTS as s, i (s.title)}
            <button role="tab" aria-selected={slot === i} onclick={() => (slot = i)}>{s.title}{#if look.items[i]}<span class="dot"></span>{/if}</button>
          {/each}
        </div>

        {#if slot === Slot.CAPE}
          <div class="row">
            <span class="xs muted">Capa da Mojang</span>
            <div class="segmented" role="group" aria-label="Capa da Mojang">
              {#each ACCOUNT_CAPES as choice (choice)}
                <button type="button" aria-pressed={look.accountCape === choice} onclick={() => set({ accountCape: choice })}>{choice}</button>
              {/each}
            </div>
            <span class="xs faint">Com uma capa do client, ela nunca aparece.</span>
          </div>
        {:else}
          <div class="row">
            <span class="xs muted">Estilo</span>
            <div class="segmented" role="group" aria-label="Estilo do desenho">
              {#each STYLES as style (style)}
                <button type="button" aria-pressed={look.styles[slot] === style} onclick={() => set({ styles: at(look.styles, style) })}>{style}</button>
              {/each}
            </div>
          </div>
        {/if}

        <ColorPanel {look} {slot} onchange={set} />

        <label class="field">
          {info.adjust.label}: {look.adjust[slot]}{info.adjust.max > 10 ? "%" : ""}
          <input type="range" min={info.adjust.min} max={info.adjust.max} step={info.adjust.step} value={look.adjust[slot]} oninput={(e) => set({ adjust: at(look.adjust, Number(e.currentTarget.value)) })} />
          {#if slot === 0}<span class="xs faint">Quanto a capa levanta e ondula quando você se mexe. Em 0% fica parada.</span>{/if}
        </label>

        <div class="items">
          {#each info.options as option, i (option)}
            <button class="item tile" class:selected={look.items[slot] === i} onclick={() => set({ items: at(look.items, i) })} aria-pressed={look.items[slot] === i}>
              {#if i === 0}<span class="none" aria-hidden="true">∅</span>
              {:else}<CosmeticThumb {slot} item={i} style={look.styles[slot]!} color={look.colors[slot]!} detail={look.detail} {skin} />{/if}
              <span class="xs">{option}</span>
            </button>
          {/each}
        </div>
      </div>
    </div>
  {/if}
</section>

<style>
  .wardrobe { display: grid; grid-template-columns: minmax(14rem, 20rem) minmax(0, 1fr); gap: var(--s-3); align-items: start; }
  .stage { position: sticky; top: 0; display: flex; flex-direction: column; align-items: stretch; gap: var(--s-3); }
  .viewer { aspect-ratio: 4 / 5; border-radius: var(--r-md); background: radial-gradient(60% 55% at 50% 45%, var(--accent-soft), transparent); }
  .stage .segmented { align-self: center; }
  .row { display: flex; flex-wrap: wrap; align-items: center; gap: var(--s-2); }
  .dot { width: 6px; height: 6px; border-radius: 50%; background: var(--ok); margin-left: var(--s-1); display: inline-block; }
  .items { display: grid; grid-template-columns: repeat(auto-fill, minmax(6.5rem, 1fr)); gap: var(--s-2); }
  .item { display: flex; flex-direction: column; align-items: center; gap: var(--s-1); padding: var(--s-2); cursor: pointer; color: inherit; text-align: center; }
  .item.selected { border-color: var(--accent); background: var(--accent-soft); }
  .none { display: grid; place-items: center; width: 100%; aspect-ratio: 1; font-size: 2rem; color: var(--text-3); }
  @media (max-width: 860px) { .wardrobe { grid-template-columns: 1fr; } .stage { position: static; } .viewer { max-height: 16rem; aspect-ratio: auto; height: 16rem; } }
</style>
