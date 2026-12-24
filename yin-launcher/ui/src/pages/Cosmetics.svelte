<script lang="ts">
  import { onMount } from "svelte";
  import { api, type AccountView, type CosmeticsView, type InstanceView } from "../lib/bridge";
  import { errorText, instanceLabel } from "../lib/util";
  import { go } from "../lib/nav";
  import { chosenInstance } from "../lib/play";
  import { ACCOUNT_CAPES, defaultLook, lookFromSettings, OUTFITS, settingsFromLook, Slot, SLOTS, type Look, HEAD_LIFT } from "../lib/skin/catalog";
  import { PALETTE } from "../lib/palette";
  import { skinFor } from "../lib/skin/view";
  import type { Skin } from "../lib/skin/render";
  import { Shuffle, Trash2 } from "@lucide/svelte";
  import Head from "../components/Head.svelte";
  import ColorPanel from "../components/ColorPanel.svelte";
  import CosmeticThumb from "../components/CosmeticThumb.svelte";
  import SkinViewer from "../components/SkinViewer.svelte";
  import CapePanel from "../components/CapePanel.svelte";

  const initialInstance = $chosenInstance;
  const MOTIONS = [["Parado", 0], ["Andando", 0.5], ["Correndo", 1]] as const;

  let instances = $state<InstanceView[] | null>(null);
  let accounts = $state<AccountView[]>([]);
  let instanceId = $state("");
  let accountUuid = $state("");
  let data = $state<CosmeticsView | null>(null);
  let saved = $state<Look>(defaultLook());
  let look = $state<Look>(defaultLook());
  let slot = $state(0);
  /** -1 mostra os itens de todos os lugares, como o filtro "Todos" da grade. */
  let shown = $state(-1);
  let swing = $state(0.5);
  const FILTERS = ["Todos", "Normais", "Pixel"] as const;
  let filter = $state<(typeof FILTERS)[number]>("Todos");
  let search = $state("");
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
      const all = settingsFromLook(look, { items: [], colors: [], adjust: [], headLift: NaN, detail: "", effects: [], seconds: [], accountCape: "" as Look["accountCape"] });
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
    // Os VIP ficam de fora: sem apoio ativo o jogo não os desenha.
    items: SLOTS.map((s, i) => {
      const free = s.options.flatMap((name, item) => (item && !name.endsWith(" VIP") ? [item] : []));
      return i !== 0 && Math.random() < 0.35 ? 0 : free[Math.floor(Math.random() * free.length)]!;
    }),
    colors: SLOTS.map(() => PALETTE[Math.floor(Math.random() * PALETTE.length)]!),
    effects: SLOTS.map(() => "Fixa" as const),
  });

  const cards = $derived(SLOTS.flatMap((info, s) => (shown === -1 || shown === s ? info.options.map((name, item) => ({ s, item, name, title: info.title })).filter((c) => c.item > 0 && (filter === "Todos" || (c.item >= info.real) === (filter === "Pixel")) && c.name.toLowerCase().includes(search.trim().toLowerCase())) : [])));

  function equip(s: number, item: number): void {
    slot = s;
    set({ items: look.items.map((old, i) => (i === s ? (old === item ? 0 : item) : old)) });
  }
  const tab = (on: boolean) => `px-3 py-1.5 rounded-lg text-xs font-semibold ${on ? "accent-bg-soft border accent-border text-white" : "btn-ghost text-slate-300"}`;
</script>

<section class="space-y-4">
  <Head title="Cosméticos Yin" text="Capas, asas e acessórios por perfil, salvos sozinhos.">
    <div class="flex items-center gap-1.5 flex-wrap">
      <button type="button" class={tab(shown === -1)} onclick={() => (shown = -1)}>Todos</button>
      {#each SLOTS as info, i (info.title)}<button type="button" class={tab(shown === i)} onclick={() => { shown = i; slot = i; }}>{info.title}</button>{/each}
    </div>
  </Head>
  {#if error}<p class="notice notice-error">{error}</p>{/if}
  {#if data?.suspended}<p class="notice notice-error">Os cosméticos estão suspensos nesta instalação.</p>{/if}

  {#if instances?.length === 0}
    <p class="notice notice-info">Crie um perfil em <button type="button" class="underline" onclick={() => go("versions")}>Versões</button> para usar cosméticos.</p>
  {:else}
    {#if yinOff}
      <div class="notice notice-warn flex items-center justify-between gap-3">
        <span>O Yin Client está desligado em <b>{instance!.name}</b>: os cosméticos não aparecem no jogo.</span>
        <button type="button" class="btn-ghost px-3 py-1.5 rounded-lg text-xs font-semibold text-white shrink-0" onclick={() => void enableYin()}>Ligar o Yin Client</button>
      </div>
    {/if}
    <div class="grid grid-cols-[minmax(0,1fr)_250px] gap-3.5 items-start">
      <div class="space-y-3.5">
        <div class="flex items-center gap-1.5 flex-wrap">
          {#each FILTERS as f (f)}<button type="button" class={tab(filter === f)} onclick={() => (filter = f)}>{f}</button>{/each}
          <input type="search" class="field-input !w-52" placeholder="Procurar cosmético" aria-label="Procurar cosmético" bind:value={search} />
        </div>
      <div class="grid grid-cols-2 lg:grid-cols-3 gap-3.5">
        {#each cards as c (`${c.s}-${c.item}`)}
          {@const on = look.items[c.s] === c.item}
          <div class="glass-card rounded-2xl overflow-hidden flex flex-col" class:accent-border={on}>
            <div class="h-32 bg-gradient-to-br from-slate-800/80 to-black flex items-center justify-center overflow-hidden">
              <div class="w-28"><CosmeticThumb slot={c.s} item={c.item} color={look.colors[c.s]!} detail={look.detail} /></div>
            </div>
            <div class="p-3.5 flex flex-wrap items-center justify-between gap-2">
              <div class="min-w-0">
                <div class="text-xs font-bold text-white">{c.name}</div>
                <div class="text-[10px] text-slate-400">{c.title}</div>
              </div>
              <button type="button" class="{on ? 'accent-bg-soft border accent-border accent-text' : 'btn-ghost text-white'} px-3 py-1.5 rounded-lg text-[11px] font-semibold shrink-0" aria-pressed={on} onclick={() => equip(c.s, c.item)}>{on ? "Equipado" : "Equipar"}</button>
            </div>
          </div>
        {/each}
      </div>
        {#if cards.length === 0}<p class="text-xs text-slate-400">Nenhum cosmético com esse filtro.</p>{/if}
      </div>

      <div class="glass-card rounded-2xl p-4 space-y-3 sticky top-0 max-h-[calc(100vh-9rem)] overflow-y-auto">
        <div class="h-56"><SkinViewer {skin} {look} back label="Prévia dos cosméticos" {swing} /></div>
        <div class="flex gap-1.5">{#each MOTIONS as [label, value] (label)}<button type="button" class="flex-1 {tab(swing === value)} !px-1" onclick={() => (swing = value)}>{label}</button>{/each}</div>
        <select class="field-input" aria-label="Perfil" value={instanceId} onchange={(e) => { pending?.(); instanceId = e.currentTarget.value; chosenInstance.set(instanceId); }}>
          {#each instances ?? [] as i (i.id)}<option value={i.id}>{instanceLabel(i)}</option>{/each}
        </select>
        {#if accounts.length > 1}
          <select class="field-input" aria-label="Skin da conta" bind:value={accountUuid}>{#each accounts as a (a.uuid)}<option value={a.uuid}>{a.username}</option>{/each}</select>
        {/if}
        <p class="text-[11px] text-slate-500" role="status">{busy || (touched && dirty && !error) ? "Salvando..." : touched ? "Salvo. Vale na próxima vez que o jogo abrir." : "Mudanças são salvas sozinhas."}</p>

        <div class="border-t border-white/10 pt-3 text-[10px] uppercase tracking-widest accent-text font-semibold">{info.title}</div>
        {#if slot === Slot.CAPE}
          <div class="text-[11px] text-slate-400">Capa da Mojang</div>
          <div class="flex gap-1.5">{#each ACCOUNT_CAPES as choice (choice)}<button type="button" class="flex-1 {tab(look.accountCape === choice)}" onclick={() => set({ accountCape: choice })}>{choice}</button>{/each}</div>
          <CapePanel {instanceId} account={accounts.find((a) => a.uuid === accountUuid)} onpick={() => { if (!look.items[Slot.CAPE]) equip(Slot.CAPE, 1); }} />
        {/if}
        <ColorPanel {look} {slot} onchange={set} />
        <label class="block">
          <span class="flex justify-between text-[11px] text-slate-300 mb-1.5"><span>{info.adjust.label}</span><span class="font-mono-num">{look.adjust[slot]}{info.adjust.max > 10 ? "%" : ""}</span></span>
          <input type="range" class="yin-slider" min={info.adjust.min} max={info.adjust.max} step={info.adjust.step} value={look.adjust[slot]} oninput={(e) => set({ adjust: at(look.adjust, Number(e.currentTarget.value)) })} />
        </label>
        {#if slot === Slot.HEAD}
          <label class="block">
            <span class="flex justify-between text-[11px] text-slate-300 mb-1.5"><span>Altura</span><span class="font-mono-num">{look.headLift}</span></span>
            <input type="range" class="yin-slider" min={HEAD_LIFT.min} max={HEAD_LIFT.max} step={HEAD_LIFT.step} value={look.headLift} oninput={(e) => set({ headLift: Number(e.currentTarget.value) })} />
          </label>
        {/if}

        <div class="border-t border-white/10 pt-3 text-[11px] text-slate-400">Conjuntos</div>
        <div class="flex flex-wrap gap-1.5">
          {#each OUTFITS as o (o.title)}<button type="button" class="btn-ghost px-2.5 py-1 rounded-lg text-[11px] text-white" onclick={() => wear(o.items, o.colors)}>{o.title}</button>{/each}
          <button type="button" class="btn-ghost px-2.5 py-1 rounded-lg text-[11px] text-white flex items-center gap-1" onclick={shuffle}><Shuffle class="w-3 h-3" /> Sortear</button>
          <button type="button" class="btn-ghost px-2.5 py-1 rounded-lg text-[11px] text-slate-300 flex items-center gap-1" onclick={() => set({ items: SLOTS.map(() => 0) })}><Trash2 class="w-3 h-3" /> Tirar tudo</button>
        </div>
      </div>
    </div>
  {/if}
</section>
