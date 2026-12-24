import { YIN_VERSIONS } from "./yin";
import type { InstanceView, LoaderId } from "./bridge";

/**
 * Mods que mexem no mesmo que o Yin Client. A lista vem do que o client altera no jogo;
 * as combinações não foram testadas uma a uma.
 */
export interface Conflict {
  name: string;
  /** Comparado com o título e o arquivo do mod, só com letras. */
  match: RegExp;
  why: string;
}

const ACCOUNT_SWITCHER: Conflict = {
  name: "Troca de conta",
  match: /accountswitcher|^ias(fabric|forge)|authme|^reauth/,
  why: "Depois de trocar de conta, reinicie o jogo: o chat global, o selo e a equipe podem seguir com a anterior. Use só de fonte confiável, pois o mod lê o token da conta.",
};

const CLASSIC: Conflict[] = [
  ACCOUNT_SWITCHER,
  { name: "OptiFine", match: /optifine|optifabric/, why: "Altera o mesmo desenho do jogo: zoom, FOV e fonte." },
  { name: "Patcher", match: /^(poly)?patcher/, why: "Altera a fonte e o que é desenhado." },
  { name: "Old Animations", match: /oldanimations|orangesanimations/, why: "Disputa o balanço da visão e o efeito de dano." },
  { name: "Mods de zoom ou perspectiva", match: /zoom|perspective|freelook/, why: "Já existe Zoom e Freelook no client." },
  { name: "AutoGG", match: /autogg/, why: "O GG sai duas vezes." },
  { name: "Keystrokes, CPS e ToggleSprint", match: /keystrokes|cpsmod|togglesprint|togglesneak/, why: "HUD repetido e teclas em conflito." },
  { name: "Mods de chat", match: /betterchat|scrollablechat/, why: "Disputa o fundo do chat." },
  { name: "Mods de capa", match: /^capes|cosmetica|essential/, why: "A capa pode sumir ou aparecer em dobro." },
];

const FABRIC: Conflict[] = [
  ACCOUNT_SWITCHER,
  { name: "Entity Culling", match: /^entityculling/, why: "Já existe Entity Culling no client: deixe só um ligado." },
  { name: "Keystrokes, CPS e ToggleSprint", match: /keystrokes|cpsmod|togglesprint|togglesneak/, why: "HUD repetido e teclas em conflito." },
  { name: "Mods de mira", match: /crosshair/, why: "Já existe Crosshair no client." },
  { name: "Nick Hider", match: /nickhider/, why: "Já existe Nick Hider no client." },
  { name: "Discord RPC", match: /discordrpc|craftpresence/, why: "O status do Discord fica em disputa." },
  { name: "OptiFine (OptiFabric)", match: /optifine|optifabric/, why: "Não funciona junto com os mods de desempenho do launcher." },
  { name: "Mods de zoom", match: /zoom/, why: "Disputa o zoom e a rolagem do mouse." },
  { name: "Mods de perspectiva livre", match: /perspective|freelook/, why: "Já existe Freelook no client." },
  { name: "Mods de tela inicial", match: /fancymenu|custommainmenu/, why: "O client troca a tela inicial." },
  { name: "Mods de capa", match: /^capes|waveycapes|cosmetica|essential/, why: "A capa pode sumir ou aparecer em dobro." },
  { name: "Fullbright e Gamma Utils", match: /fullbright|gammautils/, why: "Disputa o brilho." },
  { name: "AutoGG", match: /autogg/, why: "O GG sai duas vezes." },
];

/** Versões com edição Fabric do client (pasta moderno/), da mesma lista do botão do Yin. */
const FABRIC_VERSIONS = Object.keys(YIN_VERSIONS).filter((v) => YIN_VERSIONS[v] === "fabric");

export function conflictList(instance: InstanceView, loader: LoaderId): Conflict[] | null {
  if (instance.minecraftVersion === "1.8.9" && loader === "forge") return CLASSIC;
  if (loader === "fabric" && FABRIC_VERSIONS.includes(instance.minecraftVersion)) return FABRIC;
  return null;
}

const letters = (text: string) => text.toLowerCase().replace(/[^a-z]/g, "");

export function conflictFor(instance: InstanceView, loader: LoaderId, ...names: string[]): Conflict | undefined {
  return conflictList(instance, loader)?.find((c) => names.some((n) => c.match.test(letters(n))));
}
