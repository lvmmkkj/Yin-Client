/** Matriz 4x4 por colunas e a lista de quadriláteros já posicionados, como o Recorder do client. */
type Matrix = number[];

const identity = (): Matrix => [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1];

function multiply(a: Matrix, b: Matrix): Matrix {
  const out = new Array<number>(16);
  for (let c = 0; c < 4; c++) {
    for (let r = 0; r < 4; r++) {
      out[c * 4 + r] = a[r]! * b[c * 4]! + a[4 + r]! * b[c * 4 + 1]! + a[8 + r]! * b[c * 4 + 2]! + a[12 + r]! * b[c * 4 + 3]!;
    }
  }
  return out;
}

export interface Quad {
  /** Quatro vértices x, y, z em pixels do modelo. */
  p: number[];
  /** Cor ARGB. */
  color: number;
}

const UNIT = 0.0625;

export class Recorder {
  readonly quads: Quad[] = [];
  private current = identity();
  private readonly stack: Matrix[] = [];

  push(): void {
    this.stack.push(this.current);
  }

  pop(): void {
    this.current = this.stack.pop() ?? identity();
  }

  // Como no client, os deslocamentos vêm em blocos (16 pixels do modelo).
  translate(x: number, y: number, z: number): void {
    this.current = multiply(this.current, [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, x, y, z, 1]);
  }

  rotate(degrees: number, x: number, y: number, z: number): void {
    const a = (degrees * Math.PI) / 180;
    const c = Math.cos(a);
    const s = Math.sin(a);
    const t = 1 - c;
    this.current = multiply(this.current, [
      t * x * x + c, t * x * y + s * z, t * x * z - s * y, 0,
      t * x * y - s * z, t * y * y + c, t * y * z + s * x, 0,
      t * x * z + s * y, t * y * z - s * x, t * z * z + c, 0,
      0, 0, 0, 1,
    ]);
  }

  scale(x: number, y: number, z: number): void {
    this.current = multiply(this.current, [x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0, 0, 0, 0, 1]);
  }

  /** Vértices em pixels do modelo, antes da matriz. */
  add(color: number, v: number[]): void {
    const m = this.current;
    const p = new Array<number>(12);
    for (let i = 0; i < 4; i++) {
      const x = v[i * 3]! * UNIT;
      const y = v[i * 3 + 1]! * UNIT;
      const z = v[i * 3 + 2]! * UNIT;
      p[i * 3] = (m[0]! * x + m[4]! * y + m[8]! * z + m[12]!) / UNIT;
      p[i * 3 + 1] = (m[1]! * x + m[5]! * y + m[9]! * z + m[13]!) / UNIT;
      p[i * 3 + 2] = (m[2]! * x + m[6]! * y + m[10]! * z + m[14]!) / UNIT;
    }
    this.quads.push({ p, color: color >>> 0 });
  }
}

let target: Recorder;

const channel = (argb: number, shift: number) => (argb >>> shift) & 0xff;

/** Cores e formas básicas dos cosméticos (Solid.java). */
export const Solid = {
  use(recorder: Recorder): void {
    target = recorder;
  },
  shade(argb: number, factor: number): number {
    let result = argb & 0xff000000;
    for (let shift = 0; shift <= 16; shift += 8) {
      result |= Math.min(255, Math.round(channel(argb, shift) * factor)) << shift;
    }
    return result >>> 0;
  },
  alpha(argb: number, factor: number): number {
    return ((argb & 0x00ffffff) | (Math.min(255, Math.round((argb >>> 24) * factor)) << 24)) >>> 0;
  },
  blend(from: number, to: number, amount: number): number {
    const t = Math.max(0, Math.min(1, amount));
    let result = 0;
    for (let shift = 0; shift <= 24; shift += 8) {
      const a = channel(from, shift);
      result |= Math.round(a + (channel(to, shift) - a) * t) << shift;
    }
    return result >>> 0;
  },
  /** Cor viva no ponto do arco-íris (HSB com saturação 0,75 e brilho 1). */
  hue(at: number): number {
    const h = (at - Math.floor(at)) * 6;
    const f = (n: number) => {
      const k = (n + h) % 6;
      return Math.round(255 * (1 - 0.75 * Math.max(0, Math.min(k, 4 - k, 1))));
    };
    return (0xff000000 | (f(5) << 16) | (f(3) << 8) | f(1)) >>> 0;
  },
  quad(argb: number, ...p: number[]): void {
    target.add(argb, p);
  },
  triangle(argb: number, ax: number, ay: number, az: number, bx: number, by: number, bz: number, cx: number, cy: number, cz: number): void {
    target.add(argb, [ax, ay, az, bx, by, bz, cx, cy, cz, cx, cy, cz]);
  },
  box(argb: number, x: number, y: number, z: number, width: number, height: number, depth: number): void {
    const x2 = x + width;
    const y2 = y + height;
    const z2 = z + depth;
    Solid.quad(argb, x, y, z, x2, y, z, x2, y, z2, x, y, z2);
    Solid.quad(Solid.shade(argb, 0.55), x, y2, z, x2, y2, z, x2, y2, z2, x, y2, z2);
    Solid.quad(Solid.shade(argb, 0.85), x, y, z, x2, y, z, x2, y2, z, x, y2, z);
    Solid.quad(Solid.shade(argb, 0.85), x, y, z2, x2, y, z2, x2, y2, z2, x, y2, z2);
    Solid.quad(Solid.shade(argb, 0.7), x, y, z, x, y, z2, x, y2, z2, x, y2, z);
    Solid.quad(Solid.shade(argb, 0.7), x2, y, z, x2, y, z2, x2, y2, z2, x2, y2, z);
  },
  ring(argb: number, y: number, radius: number, thickness: number, pieces: number, spin: number): void {
    for (let i = 0; i < pieces; i++) {
      const angle = spin + (2 * Math.PI * i) / pieces;
      Solid.box(argb, Math.cos(angle) * radius - thickness / 2, y, Math.sin(angle) * radius - thickness / 2, thickness, thickness, thickness);
    }
  },
};
