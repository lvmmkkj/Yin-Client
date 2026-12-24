/**
 * Itens, conjuntos e opções dos cosméticos, com os mesmos nomes do client: são eles que vão
 * gravados no perfil da instância (Slot.java, Outfit.java e YinCosmetics.java).
 */
export const Slot = { CAPE: 0, WINGS: 1, HEAD: 2, FACE: 3, BODY: 4, AURA: 5 } as const;

export interface SlotInfo {
  title: string;
  setting: string;
  colorSetting: string;
  initialItem: number;
  initialColor: string;
  options: string[];
  /** Quantas opções não são Pixel; as versões em blocos vêm depois. */
  real: number;
  adjust: { setting: string; label: string; min: number; max: number; step: number; initial: number };
}

const BASE: Omit<SlotInfo, "real">[] = [
  {
    title: "Capas", setting: "Capa", colorSetting: "Cor da capa", initialItem: 4, initialColor: "#8B7BFF",
    options: ["Nenhuma", "Lisa", "Degradê", "Listras", "Yin-Yang", "Galáxia", "Xadrez", "Chamas", "Ondas", "Aurora", "Coração", "Raio", "Circuito", "Pôr do sol", "Arco-íris", "Faixa central", "Moldura", "Estrela", "Bolinhas", "Tijolos", "Diagonal", "Lua", "Matrix", "Horizonte", "Nebulosa VIP", "Ouro VIP", "Diamante VIP", "Neon VIP", "Losangos", "Escamas", "Camuflagem", "Melancia", "Zebra", "Oceano", "Lava VIP", "Holograma VIP"],
    adjust: { setting: "Balanço da capa (%)", label: "Movimento da capa", min: 0, max: 150, step: 10, initial: 100 },
  },
  {
    title: "Asas", setting: "Asas", colorSetting: "Cor das asas", initialItem: 0, initialColor: "#ECEEF4",
    options: ["Nenhuma", "Anjo", "Dragão", "Energia", "Fada", "Morcego", "Borboleta", "Mecânica", "Cristal", "Fênix", "Folhagem", "Ossos", "Gelo VIP", "Arco-íris VIP"],
    adjust: { setting: "Tamanho das asas (%)", label: "Tamanho", min: 60, max: 160, step: 10, initial: 100 },
  },
  {
    title: "Cabeça", setting: "Acessório", colorSetting: "Cor do acessório", initialItem: 0, initialColor: "#F5C84C",
    options: ["Nenhum", "Auréola", "Coroa", "Cartola", "Chifres", "Orelhas de gato", "Boné", "Gorro de Natal", "Chapéu de bruxo", "Headset", "Orelhas de coelho", "Laço", "Tiara de flores", "Antenas", "Orelhas de raposa", "Chapéu de palha", "Coroa de gelo VIP", "Chapéu de chef", "Capacete viking", "Chapéu de festa", "Cogumelo", "Aro arco-íris VIP"],
    adjust: { setting: "Tamanho do acessório (%)", label: "Tamanho", min: 70, max: 150, step: 5, initial: 100 },
  },
  {
    title: "Rosto", setting: "Rosto", colorSetting: "Cor do rosto", initialItem: 0, initialColor: "#23252E",
    options: ["Nenhum", "Óculos", "Thug Life", "Visor", "Máscara", "Monóculo", "Bigode", "Tapa-olho", "Óculos de coração", "Visor neon VIP", "Nariz de palhaço", "Barba", "Óculos 3D", "Bigodes de gato", "Olhos laser VIP"],
    adjust: { setting: "Altura do item do rosto", label: "Altura", min: -3, max: 3, step: 0.5, initial: 0 },
  },
  {
    title: "Corpo", setting: "Corpo", colorSetting: "Cor do corpo", initialItem: 0, initialColor: "#C8474F",
    options: ["Nenhum", "Mochila", "Katana", "Escudo", "Cachecol", "Gravata", "Cauda", "Jetpack", "Prancha", "Violão", "Laço gigante", "Aljava"],
    adjust: { setting: "Tamanho do item do corpo (%)", label: "Tamanho", min: 70, max: 140, step: 5, initial: 100 },
  },
  {
    title: "Auras", setting: "Aura", colorSetting: "Cor da aura", initialItem: 0, initialColor: "#7CE7FF",
    options: ["Nenhuma", "Orbes", "Anel", "Neve", "Corações", "Chamas", "Estrelas", "Espiral", "Bolhas", "Folhas", "Notas musicais", "Raios VIP", "Galáxia VIP", "Chuva", "Vaga-lumes", "Confete", "Cubos", "Tornado VIP"],
    adjust: { setting: "Tamanho da aura (%)", label: "Tamanho", min: 60, max: 160, step: 10, initial: 100 },
  },
];

/** Os primeiros itens de cada lugar que também têm versão Pixel, como em Slot.java. */
const BLOCKS = [0, 9, 13, 6, 6, 8];
export const SLOTS: SlotInfo[] = BASE.map((slot, i) => ({
  ...slot,
  real: slot.options.length,
  // O Thug Life já é feito de quadradinhos: não tem versão Pixel.
  options: [...slot.options, ...slot.options.slice(1, BLOCKS[i]! + 1).filter((name) => name !== "Thug Life").map((name) => `${name} Pixel`)],
}));
export const drawnItem = (slot: number, index: number) => {
  const { real, options } = SLOTS[slot]!;
  return index >= real ? options.indexOf(options[index]!.replace(/ Pixel$/, "")) : index;
};

export const OUTFITS: { title: string; items: number[]; colors: (string | null)[] }[] = [
  { title: "Realeza", items: [16, 0, 2, 0, 0, 6], colors: ["#8B2C4A", "#ECEEF4", "#F5C84C", null, null, "#F5C84C"] },
  { title: "Anjo", items: [0, 1, 1, 0, 0, 6], colors: [null, "#ECEEF4", "#FFE27A", null, null, "#FFF3C4"] },
  { title: "Dragão", items: [7, 2, 4, 4, 6, 5], colors: ["#3A1416", "#B7322F", "#2A2428", "#23252E", "#B7322F", "#F29A4B"] },
  { title: "Cyber", items: [12, 7, 9, 3, 2, 7], colors: ["#16202E", "#4CD3F0", "#4CD3F0", "#4CD3F0", "#9AA4B8", "#4CD3F0"] },
  { title: "Inverno", items: [5, 8, 7, 0, 4, 3], colors: ["#2D4A7A", "#BFE6FF", "#D9434B", null, "#D9434B", "#FFFFFF"] },
  { title: "Natureza", items: [8, 6, 12, 0, 1, 4], colors: ["#2F6B4A", "#F29A4B", "#F272B6", null, "#7A5C3A", "#F272B6"] },
];

export const HEAD_LIFT = { setting: "Altura do acessório", min: -3, max: 5, step: 0.5 };
const DETAIL = "Cor do desenho da capa";
/** Efeitos de cor do client. O arco-íris é gravado junto da cor principal (":RGB"). */
export const EFFECTS = ["Fixa", "Pulsar", "Duas cores", "Arco-íris"] as const;
export type Effect = (typeof EFFECTS)[number];
const RAINBOW: Effect = "Arco-íris";
const SECOND = "#4CD3F0";
const effectSetting = (slot: SlotInfo) => `Efeito da cor: ${slot.title.toLowerCase()}`;
const secondSetting = (slot: SlotInfo) => `Segunda cor: ${slot.title.toLowerCase()}`;

/** A capa da conta quando não há capa do client; os mesmos valores do client. */
export const ACCOUNT_CAPES = ["Escondida", "Visível"] as const;
export type AccountCape = (typeof ACCOUNT_CAPES)[number];
const ACCOUNT_CAPE = "Capa da Mojang";

export interface Look {
  accountCape: AccountCape;
  items: number[];
  /** "#RRGGBB" por lugar. */
  colors: string[];
  detail: string;
  adjust: number[];
  headLift: number;
  effects: Effect[];
  seconds: string[];
}

const argb = (hex: string): number => (0xff000000 | parseInt(hex.slice(1), 16)) >>> 0;

export class Loadout {
  readonly capeDetail: number;
  readonly capeFlow: number;
  readonly wingSize: number;
  readonly headSize: number;
  readonly faceLift: number;
  readonly bodySize: number;
  readonly auraSize: number;
  readonly wingFlap = 100;
  readonly wingSpread = 100;
  readonly headLift: number;
  readonly auraSpeed = 100;

  constructor(private readonly look: Look) {
    this.capeDetail = argb(look.detail);
    this.headLift = look.headLift;
    [this.capeFlow, this.wingSize, this.headSize, this.faceLift, this.bodySize, this.auraSize] =
      look.adjust as [number, number, number, number, number, number];
  }

  pixel(slot: number): boolean {
    return (this.look.items[slot] ?? 0) >= SLOTS[slot]!.real;
  }

  item(slot: number): number {
    return drawnItem(slot, this.look.items[slot] ?? 0);
  }

  /** Até onde vai, em z, o item das costas (Loadout.java). */
  backDepth(): number {
    const depths = this.pixel(Slot.BODY) ? [0, 6.4, 3.5, 2.9, 0, 0, 0] : [0, 6.4, 3.9, 4.7, 0, 0, 0, 5.5, 3.8, 4.6, 4.2, 4.3];
    const depth = depths[this.item(Slot.BODY)] ?? 0;
    return depth === 0 ? 0 : 2 + (depth - 2) * this.bodySize / 100;
  }

  color(slot: number): number {
    return argb(this.look.colors[slot] ?? "#FFFFFF");
  }
}

export function defaultLook(): Look {
  return {
    items: SLOTS.map((s) => s.initialItem),
    colors: SLOTS.map((s) => s.initialColor),
    detail: "#F2F3F7",
    adjust: SLOTS.map((s) => s.adjust.initial),
    effects: SLOTS.map(() => "Fixa" as Effect),
    seconds: SLOTS.map(() => SECOND),
    headLift: 0,
    accountCape: "Escondida",
  };
}

/** A cor a desenhar neste instante, com o mesmo cálculo do client. */
export function toneAt(effect: Effect, base: string, second: string, millis: number): string {
  const rgb = (hex: string) => [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16));
  const hex = (parts: number[]) => `#${parts.map((p) => Math.round(Math.min(255, Math.max(0, p))).toString(16).padStart(2, "0")).join("")}`;
  const wave = (period: number) => 0.5 - 0.5 * Math.cos(((millis % period) / period) * 2 * Math.PI);
  if (effect === "Pulsar") {
    const factor = 0.62 + 0.38 * wave(2200);
    return hex(rgb(base).map((p) => p * factor));
  }
  if (effect === "Duas cores") {
    const t = wave(3200);
    const other = rgb(second);
    return hex(rgb(base).map((p, i) => p + (other[i]! - p) * t));
  }
  if (effect === RAINBOW) {
    // HSB com saturação 0,75 e brilho 1, uma volta a cada 4 s.
    const hue = (millis % 4000) / 4000;
    return hex([0, 4, 2].map((offset) => {
      const k = (offset + hue * 6) % 6;
      const channel = Math.min(1, Math.max(0, Math.abs(k - 3) - 1));
      return 255 * (1 - 0.75 + 0.75 * channel);
    }));
  }
  return base;
}

/** Lê as opções do perfil. O client grava cores como "#AARRGGBB" (às vezes com ":RGB"). */
export function lookFromSettings(settings: Record<string, string | number | boolean>): Look {
  const look = defaultLook();
  const color = (name: string, fallback: string) => {
    const match = /^#[0-9a-f]{2}([0-9a-f]{6})/i.exec(String(settings[name] ?? ""));
    return match ? `#${match[1]!.toUpperCase()}` : fallback;
  };
  SLOTS.forEach((slot, i) => {
    const index = slot.options.indexOf(String(settings[slot.setting] ?? "").replace("Óculos escuros", "Thug Life").replace("Thug Life Pixel", "Thug Life"));
    if (index >= 0) look.items[i] = index;
    // Perfis antigos guardavam o estilo à parte; o item vira a versão Pixel.
    if (index > 0 && settings[`Estilo: ${slot.title.toLowerCase()}`] === "Pixel") {
      const pixel = slot.options.indexOf(`${slot.options[index]} Pixel`);
      if (pixel >= 0) look.items[i] = pixel;
    }
    look.colors[i] = color(slot.colorSetting, look.colors[i]!);
    const adjust = Number(settings[slot.adjust.setting]);
    if (settings[slot.adjust.setting] !== undefined && Number.isFinite(adjust)) {
      look.adjust[i] = Math.min(slot.adjust.max, Math.max(slot.adjust.min, adjust));
    }
  });
  const lift = Number(settings[HEAD_LIFT.setting]);
  if (Number.isFinite(lift)) look.headLift = Math.min(HEAD_LIFT.max, Math.max(HEAD_LIFT.min, lift));
  look.detail = color(DETAIL, look.detail);
  if (settings[ACCOUNT_CAPE] === "Visível") look.accountCape = "Visível";
  SLOTS.forEach((slot, i) => {
    const effect = String(settings[effectSetting(slot)] ?? "") as Effect;
    if (String(settings[slot.colorSetting] ?? "").endsWith(":RGB")) look.effects[i] = RAINBOW;
    else if (EFFECTS.includes(effect)) look.effects[i] = effect;
    look.seconds[i] = color(secondSetting(slot), SECOND);
  });
  return look;
}

/** Só o que mudou em relação ao que veio do perfil, para não apagar o que foi escolhido no jogo. */
export function settingsFromLook(look: Look, before: Look): Record<string, string | number> {
  const out: Record<string, string | number> = {};
  const full = (hex: string) => `#FF${hex.slice(1).toUpperCase()}`;
  SLOTS.forEach((slot, i) => {
    if (before.items[i] !== look.items[i]) out[slot.setting] = slot.options[look.items[i]!]!;
    const rainbow = look.effects[i] === RAINBOW;
    if (before.colors[i] !== look.colors[i] || rainbow !== (before.effects[i] === RAINBOW)) {
      out[slot.colorSetting] = full(look.colors[i]!) + (rainbow ? ":RGB" : "");
    }
    if (before.effects[i] !== look.effects[i]) out[effectSetting(slot)] = rainbow ? "Fixa" : look.effects[i]!;
    if (before.seconds[i] !== look.seconds[i]) out[secondSetting(slot)] = full(look.seconds[i]!);
    if (before.adjust[i] !== look.adjust[i]) out[slot.adjust.setting] = look.adjust[i]!;
  });
  if (before.headLift !== look.headLift) out[HEAD_LIFT.setting] = look.headLift;
  if (before.detail !== look.detail) out[DETAIL] = full(look.detail);
  if (before.accountCape !== look.accountCape) out[ACCOUNT_CAPE] = look.accountCape;
  return out;
}
