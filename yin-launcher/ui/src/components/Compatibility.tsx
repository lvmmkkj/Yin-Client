import { YIN_VERSIONS } from "./YinToggle";
import type { InstalledModView, InstanceView, LoaderId } from "../bridge";

/**
 * Mods que mexem no mesmo que o Yin Client. A lista vem do que o client altera no jogo;
 * as combinações não foram testadas uma a uma.
 */
interface Conflict {
  name: string;
  /** Comparado com o título e o arquivo do mod, só com letras. */
  match: RegExp;
  why: string;
}

const CLASSIC: Conflict[] = [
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
  { name: "OptiFine (OptiFabric)", match: /optifine|optifabric/, why: "Não funciona junto com os mods de desempenho do launcher." },
  { name: "Mods de zoom (Zoomify, Ok Zoomer…)", match: /zoom/, why: "Disputa o zoom e a rolagem do mouse." },
  { name: "Mods de perspectiva livre", match: /perspective|freelook/, why: "Já existe Freelook no client." },
  { name: "FancyMenu e telas iniciais", match: /fancymenu|custommainmenu/, why: "O client troca a tela inicial." },
  { name: "Mods de capa (Wavey Capes, Essential…)", match: /^capes|waveycapes|cosmetica|essential/, why: "A capa pode sumir ou aparecer em dobro." },
  { name: "Fullbright e Gamma Utils", match: /fullbright|gammautils/, why: "Disputa o brilho." },
  { name: "AutoGG", match: /autogg/, why: "O GG sai duas vezes." },
];

/** Versões com edição Fabric do client (pasta moderno/), da mesma lista do botão do Yin. */
const FABRIC_VERSIONS = Object.keys(YIN_VERSIONS).filter((v) => YIN_VERSIONS[v] === "fabric");

function listFor(instance: InstanceView, loader: LoaderId): Conflict[] | null {
  if (instance.minecraftVersion === "1.8.9" && loader === "forge") return CLASSIC;
  if (loader === "fabric" && FABRIC_VERSIONS.includes(instance.minecraftVersion)) return FABRIC;
  return null;
}

const letters = (text: string) => text.toLowerCase().replace(/[^a-z]/g, "");

export function conflictFor(instance: InstanceView, loader: LoaderId, ...names: string[]): Conflict | undefined {
  return listFor(instance, loader)?.find((c) => names.some((n) => c.match.test(letters(n))));
}

export function Compatibility({ instance, loader, mods }: { instance: InstanceView; loader: LoaderId; mods: InstalledModView[] }) {
  const list = listFor(instance, loader);
  if (!list) {
    return <p className="alert info">O Yin Client não tem versão para este loader e esta versão do Minecraft.</p>;
  }
  const found = mods
    .filter((m) => m.enabled !== false)
    .map((m) => ({ mod: m, conflict: conflictFor(instance, loader, m.title, m.fileName) }))
    .filter((entry) => entry.conflict);

  return (
    <>
      {found.map(({ mod, conflict }) => (
        <p key={mod.fileName} className="alert warn"><strong>{mod.title}</strong> pode dar conflito com o Yin Client. {conflict!.why}</p>
      ))}
      <details className="compat">
        <summary>Mods que podem dar conflito com o Yin Client</summary>
        <ul>
          {list.map((c) => <li key={c.name}><strong>{c.name}</strong><span>{c.why}</span></li>)}
        </ul>
        <p className="small muted">Combinações não testadas uma a uma. Mods colocados na pasta à mão não são verificados.</p>
      </details>
    </>
  );
}
