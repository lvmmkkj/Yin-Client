/**
 * Desenha o personagem (skin e cosméticos) em um canvas 2D. Há um único contexto WebGL, fora da
 * tela, reaproveitado por todas as prévias e miniaturas.
 */
import type { Quad } from "./recorder";

export interface Skin {
  image: HTMLCanvasElement;
  slim: boolean;
  /** Formato antigo 64x32: sem as camadas extras. */
  legacy: boolean;
  version: number;
}

export interface Camera {
  yaw: number;
  pitch: number;
  /** Ponto do modelo que fica no centro e quantos pixels do modelo precisam caber. */
  centerY: number;
  spanY: number;
  spanX: number;
  /** Ignora os três valores acima e enquadra exatamente o que for desenhado (miniaturas). */
  fit?: boolean;
}

const FLOATS = 9; // x y z, u v, r g b a

function face(out: number[], corners: number[][], u: number, v: number, w: number, h: number, light: number): void {
  // Cantos na ordem: alto-esquerda, alto-direita, baixo-direita, baixo-esquerda da textura.
  // Um nada para dentro: com a suavização de bordas, a ponta da face pegava o pixel vizinho e virava um risco.
  const e = 0.02;
  const uv = [[u + e, v + e], [u + w - e, v + e], [u + w - e, v + h - e], [u + e, v + h - e]];
  for (const i of [0, 1, 2, 0, 2, 3]) {
    out.push(corners[i]![0]!, corners[i]![1]!, corners[i]![2]!, uv[i]![0]! / 64, uv[i]![1]! / 64, light, light, light, 1);
  }
}

/** Uma caixa do corpo com a textura no desenho padrão das skins. */
function box(out: number[], x: number, y: number, z: number, w: number, h: number, d: number, u: number, v: number, grow: number, mirror = false): void {
  const x0 = x - grow, x1 = x + w + grow, y0 = y - grow, y1 = y + h + grow, z0 = z - grow, z1 = z + d + grow;
  const [l, r] = mirror ? [x1, x0] : [x0, x1];
  face(out, [[l, y0, z0], [r, y0, z0], [r, y1, z0], [l, y1, z0]], u + d, v + d, w, h, 1); // frente
  face(out, [[r, y0, z1], [l, y0, z1], [l, y1, z1], [r, y1, z1]], u + d + w + d, v + d, w, h, 0.84); // costas
  face(out, [[l, y0, z1], [l, y0, z0], [l, y1, z0], [l, y1, z1]], u, v + d, d, h, 0.72);
  face(out, [[r, y0, z0], [r, y0, z1], [r, y1, z1], [r, y1, z0]], u + d + w, v + d, d, h, 0.72);
  face(out, [[l, y0, z1], [r, y0, z1], [r, y0, z0], [l, y0, z0]], u + d, v, w, d, 0.96); // topo
  face(out, [[l, y1, z0], [r, y1, z0], [r, y1, z1], [l, y1, z1]], u + d + w, v, w, d, 0.6);
}

/** Passada do personagem: fase do balanço (radianos) e quanto os membros se movem (0 parado). */
export interface Pose {
  phase: number;
  amount: number;
}

/** Gira em volta do eixo x (ombro ou quadril) o que foi desenhado desde {@code start}; positivo leva para a frente. */
function swingFrom(out: number[], start: number, pivotY: number, angle: number): void {
  if (!angle) return;
  const c = Math.cos(angle), s = Math.sin(angle);
  for (let i = start; i < out.length; i += FLOATS) {
    const dy = out[i + 1]! - pivotY, z = out[i + 2]!;
    out[i + 1] = pivotY + dy * c + z * s;
    out[i + 2] = z * c - dy * s;
  }
}

function player(skin: Skin, headOnly: boolean, pose?: Pose): number[] {
  const out: number[] = [];
  // Como no jogo: braço e perna do mesmo lado vão em sentidos opostos.
  const wave = pose ? Math.cos(pose.phase) * pose.amount : 0;
  const limb = (angle: number, pivotY: number, draw: () => void) => {
    const start = out.length;
    draw();
    swingFrom(out, start, pivotY, angle);
  };
  const arm = skin.slim && !skin.legacy ? 3 : 4;
  box(out, -4, -8, -4, 8, 8, 8, 0, 0, 0);
  if (headOnly) {
    box(out, -4, -8, -4, 8, 8, 8, 32, 0, 0.5);
    return out;
  }
  const rightArm = -wave, leftArm = wave, rightLeg = wave * 1.4, leftLeg = -wave * 1.4;
  box(out, -4, 0, -2, 8, 12, 4, 16, 16, 0);
  limb(rightArm, 2, () => box(out, -4 - arm, 0, -2, arm, 12, 4, 40, 16, 0));
  limb(rightLeg, 12, () => box(out, -4, 12, -2, 4, 12, 4, 0, 16, 0));
  if (skin.legacy) {
    limb(leftArm, 2, () => box(out, 4, 0, -2, 4, 12, 4, 40, 16, 0, true));
    limb(leftLeg, 12, () => box(out, 0, 12, -2, 4, 12, 4, 0, 16, 0, true));
  } else {
    limb(leftArm, 2, () => box(out, 4, 0, -2, arm, 12, 4, 32, 48, 0));
    limb(leftLeg, 12, () => box(out, 0, 12, -2, 4, 12, 4, 16, 48, 0));
    box(out, -4, 0, -2, 8, 12, 4, 16, 32, 0.25);
    limb(rightArm, 2, () => box(out, -4 - arm, 0, -2, arm, 12, 4, 40, 32, 0.25));
    limb(leftArm, 2, () => box(out, 4, 0, -2, arm, 12, 4, 48, 48, 0.25));
    limb(rightLeg, 12, () => box(out, -4, 12, -2, 4, 12, 4, 0, 32, 0.25));
    limb(leftLeg, 12, () => box(out, 0, 12, -2, 4, 12, 4, 0, 48, 0.25));
  }
  box(out, -4, -8, -4, 8, 8, 8, 32, 0, 0.5);
  return out;
}

let versions = 0;

/** Prepara uma skin 64x64 (ou 64x32, antiga). Sem imagem, um manequim neutro. */
export async function loadSkin(dataUrl: string | null, slim?: boolean): Promise<Skin> {
  const canvas = document.createElement("canvas");
  canvas.width = canvas.height = 64;
  const g = canvas.getContext("2d", { willReadFrequently: true })!;
  const image = dataUrl ? await decode(dataUrl).catch(() => null) : null;
  if (image) {
    g.drawImage(image, 0, 0);
  } else {
    paintDefault(g);
  }
  const legacy = image !== null && image.height === 32;
  // Skins de braço fino deixam estas colunas do braço transparentes. Tem de olhar antes do
  // fixLayers, que deixa tudo opaco; e vale o desenho mesmo que a conta diga o contrário,
  // senão o braço largo mostra um risco preto.
  const empty = image !== null && !legacy && g.getImageData(54, 20, 2, 12).data.every((value, i) => i % 4 !== 3 || value === 0);
  const thin = empty || slim === true;
  if (image) fixLayers(g, legacy);
  return { image: canvas, slim: thin, legacy, version: ++versions };
}

function decode(src: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const image = new Image();
    image.onload = () => resolve(image);
    image.onerror = () => reject(new Error("Skin ilegível."));
    image.src = src;
  });
}

/**
 * O mesmo tratamento que o jogo dá às skins: o corpo é sempre opaco, e nas antigas um "chapéu"
 * totalmente preenchido é ignorado (senão vira um cubo em volta da cabeça).
 */
function fixLayers(g: CanvasRenderingContext2D, legacy: boolean): void {
  const opaque = (x: number, y: number, w: number, h: number) => {
    const area = g.getImageData(x, y, w, h);
    for (let i = 3; i < area.data.length; i += 4) area.data[i] = 255;
    g.putImageData(area, x, y);
  };
  opaque(0, 0, 32, 16);
  opaque(0, 16, 64, 16);
  opaque(16, 48, 32, 16);
  if (legacy) {
    const hat = g.getImageData(32, 0, 32, 16).data;
    let seeThrough = false;
    for (let i = 3; i < hat.length; i += 4) seeThrough ||= hat[i]! < 128;
    if (!seeThrough) g.clearRect(32, 0, 32, 16);
  }
}

/** Manequim liso, para quando não há como obter a skin padrão (sem internet). */
/** Personagem padrão do Yin (contas sem skin): moletom roxo, cabelo escuro e rosto simples. */
function paintDefault(g: CanvasRenderingContext2D): void {
  const fill = (color: string, x: number, y: number, w: number, h: number) => {
    g.fillStyle = color;
    g.fillRect(x, y, w, h);
  };
  const skin = "#d6a585", shade = "#c08f70", hair = "#2a2033", hood = "#3b2d66", hoodDark = "#2c2150";
  const accent = "#9b6bff", pants = "#262638", shoes = "#15151f";
  // Cabeça: pele, cabelo em cima, atrás e na franja.
  fill(skin, 0, 0, 32, 16);
  fill(hair, 8, 0, 8, 8);
  fill(hair, 24, 8, 8, 8);
  fill(hair, 0, 8, 8, 3);
  fill(hair, 16, 8, 8, 3);
  fill(hair, 8, 8, 8, 2);
  fill(hair, 8, 10, 1, 1);
  fill(hair, 15, 10, 1, 2);
  fill(shade, 16, 0, 8, 8);
  // Olhos e boca.
  fill("#ffffff", 9, 12, 1, 1);
  fill("#5a3fd1", 10, 12, 1, 1);
  fill("#5a3fd1", 13, 12, 1, 1);
  fill("#ffffff", 14, 12, 1, 1);
  fill("#a8705a", 11, 14, 2, 1);
  // Tronco: moletom com zíper e barra.
  fill(hood, 16, 16, 24, 16);
  fill(hoodDark, 28, 16, 8, 4);
  fill(accent, 23, 21, 2, 10);
  fill(hoodDark, 20, 31, 8, 1);
  fill(hoodDark, 32, 31, 8, 1);
  fill(hoodDark, 22, 20, 4, 1);
  // Braços: mangas e mãos.
  for (const [x, y] of [[40, 16], [32, 48]] as const) {
    fill(hood, x, y, 16, 16);
    fill(hoodDark, x, y + 12, 16, 1);
    fill(skin, x, y + 13, 16, 3);
    fill(skin, x + 8, y, 4, 4);
  }
  // Pernas: calça e tênis.
  for (const [x, y] of [[0, 16], [16, 48]] as const) {
    fill(pants, x, y, 16, 16);
    fill(shoes, x, y + 13, 16, 3);
    fill("#e8e8f0", x, y + 15, 16, 1);
    fill(shoes, x + 8, y, 4, 4);
  }
}

class Renderer {
  private readonly canvas = document.createElement("canvas");
  private readonly gl: WebGLRenderingContext;
  private readonly matrix: WebGLUniformLocation;
  private uploaded = 0;

  constructor() {
    const gl = this.canvas.getContext("webgl", { alpha: true, antialias: true, premultipliedAlpha: true });
    if (!gl) throw new Error("WebGL indisponível.");
    this.gl = gl;
    const compile = (type: number, source: string) => {
      const shader = gl.createShader(type)!;
      gl.shaderSource(shader, source);
      gl.compileShader(shader);
      return shader;
    };
    const program = gl.createProgram()!;
    gl.attachShader(program, compile(gl.VERTEX_SHADER,
      "attribute vec3 p; attribute vec2 t; attribute vec4 c; uniform mat4 m; varying vec2 vt; varying vec4 vc;" +
      "void main(){ vt=t; vc=c; gl_Position=m*vec4(p,1.0); }"));
    gl.attachShader(program, compile(gl.FRAGMENT_SHADER,
      "precision mediump float; uniform sampler2D s; varying vec2 vt; varying vec4 vc;" +
      "void main(){ vec4 k=vc; if(vt.x>=0.0){ k*=texture2D(s,vt); if(k.a<0.1) discard; } gl_FragColor=vec4(k.rgb*k.a,k.a); }"));
    gl.linkProgram(program);
    gl.useProgram(program);
    this.matrix = gl.getUniformLocation(program, "m")!;
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
    for (const [name, size, offset] of [["p", 3, 0], ["t", 2, 3], ["c", 4, 5]] as const) {
      const at = gl.getAttribLocation(program, name);
      gl.enableVertexAttribArray(at);
      gl.vertexAttribPointer(at, size, gl.FLOAT, false, FLOATS * 4, offset * 4);
    }
    gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
    for (const [name, value] of [
      [gl.TEXTURE_MIN_FILTER, gl.NEAREST], [gl.TEXTURE_MAG_FILTER, gl.NEAREST],
      [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE],
    ] as const) gl.texParameteri(gl.TEXTURE_2D, name, value);
    gl.enable(gl.DEPTH_TEST);
    gl.depthFunc(gl.LEQUAL);
    gl.enable(gl.BLEND);
    gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
  }

  draw(target: HTMLCanvasElement, skin: Skin | null, quads: Quad[], camera: Camera, headOnly: boolean, pose?: Pose): void {
    const gl = this.gl;
    const { width, height } = target;
    if (!width || !height) return;
    if (this.canvas.width !== width || this.canvas.height !== height) {
      this.canvas.width = width;
      this.canvas.height = height;
    }
    gl.viewport(0, 0, width, height);
    gl.clearColor(0, 0, 0, 0);
    gl.depthMask(true);
    gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);

    const solid: number[] = skin ? player(skin, headOnly, pose) : [];
    const glass: number[] = [];
    for (const quad of quads) {
      const a = (quad.color >>> 24) / 255;
      const out = a >= 1 ? solid : glass;
      const r = ((quad.color >>> 16) & 255) / 255, g = ((quad.color >>> 8) & 255) / 255, b = (quad.color & 255) / 255;
      for (const i of [0, 1, 2, 0, 2, 3]) {
        out.push(quad.p[i * 3]!, quad.p[i * 3 + 1]!, quad.p[i * 3 + 2]!, -1, -1, r, g, b, a);
      }
    }

    // Modelo (y para baixo, frente em -z) para a tela: meia volta em x, depois o giro e a inclinação.
    const cy = Math.cos(camera.yaw), sy = Math.sin(camera.yaw), cp = Math.cos(camera.pitch), sp = Math.sin(camera.pitch);
    const rotate = (x: number, y: number, z: number): [number, number, number] => {
      const fy = -y, fz = -z;
      const rx = cy * x + sy * fz, rz = -sy * x + cy * fz;
      return [rx, cp * fy - sp * rz, sp * fy + cp * rz];
    };
    let half = Math.max(camera.spanY / 2, (camera.spanX / 2) * (height / width));
    let [midX, midY] = rotate(0, camera.centerY, 0);
    if (camera.fit) {
      let left = Infinity, right = -Infinity, low = Infinity, high = -Infinity;
      for (const data of [solid, glass]) {
        for (let i = 0; i < data.length; i += FLOATS) {
          const [px, py] = rotate(data[i]!, data[i + 1]!, data[i + 2]!);
          left = Math.min(left, px);
          right = Math.max(right, px);
          low = Math.min(low, py);
          high = Math.max(high, py);
        }
      }
      if (left <= right) {
        midX = (left + right) / 2;
        midY = (low + high) / 2;
        // Uma folga para nada encostar na borda.
        half = (Math.max(high - low, (right - left) * (height / width)) / 2) * 1.12;
      }
    }
    const kx = (1 / half) * (height / width), ky = 1 / half, kz = -1 / 80;
    const turn = (x: number, y: number, z: number): [number, number, number] => {
      const [rx, ry, rz] = rotate(x, y, z);
      return [rx * kx, ry * ky, rz * kz];
    };
    gl.uniformMatrix4fv(this.matrix, false, new Float32Array([
      ...turn(1, 0, 0), 0, ...turn(0, 1, 0), 0, ...turn(0, 0, 1), 0, -midX * kx, -midY * ky, 0, 1,
    ]));

    if (skin && this.uploaded !== skin.version) {
      gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, skin.image);
      this.uploaded = skin.version;
    }
    for (const [data, writeDepth] of [[solid, true], [glass, false]] as const) {
      if (!data.length) continue;
      gl.depthMask(writeDepth);
      gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(data), gl.STREAM_DRAW);
      gl.drawArrays(gl.TRIANGLES, 0, data.length / FLOATS);
    }
    const g = target.getContext("2d")!;
    g.clearRect(0, 0, width, height);
    g.drawImage(this.canvas, 0, 0);
  }
}

let renderer: Renderer | null | undefined;

export function drawScene(target: HTMLCanvasElement, skin: Skin | null, quads: Quad[], camera: Camera, headOnly = false, pose?: Pose): void {
  if (renderer === undefined) {
    try {
      renderer = new Renderer();
    } catch {
      renderer = null;
    }
  }
  renderer?.draw(target, skin, quads, camera, headOnly, pose);
}
