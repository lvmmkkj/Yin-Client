// Gerado a partir de Art.java e Pano.java do client (versões novas): o mesmo desenho do jogo.
// Origem no pescoço, y para baixo, costas em +z; medidas em pixels do modelo.
import { Slot, type Loadout } from "./catalog";
import { Recorder, Solid } from "./recorder";

let sink: Recorder;

const floorMod = (a: number, b: number) => ((a % b) + b) % b;

const COLUMNS = 10;
const ROWS = 16;

const HEART = [
        "..........", ".##....##.", "####..####", "##########", "##########", ".########.", "..######..",
        "...####...", "....##...."];
const BOLT = [
        "......###.", ".....###..", "....###...", "...###....", "..######..", "....###...", "...###....",
        "..##......", ".#........"];
const STAR = [
        "....##....", "....##....", "...####...", "##########", ".########.", "..######..", "..######..",
        ".###..###.", ".##....##."];

/** @param style índice em {@link Slot#CAPE}, a partir de 1 */
function panoColor(style: number, base: number, detail: number, column: number, row: number, age: number) {
    switch (style) {
        case 2:
            return Solid.shade(base, 1.15 - 0.85 * row / ROWS);
        case 3:
            return Math.floor((column + row) / 3) % 2 == 0 ? base : Solid.shade(base, 0.4);
        case 4:
            return yinYang(base, column, row);
        case 5: {
            let seed = column * 73 + row * 151;
            if (seed % 11 == 0) {
                let twinkle = 0.6 + 0.4 * Math.sin(age * 0.15 + seed);
                return Solid.shade(0xFFFFFFFF, twinkle);
            }
            return Solid.shade(base, 0.2 + 0.25 * (seed % 5) / 5.0);
        }
        case 6:
            return (Math.floor(column / 2) + Math.floor(row / 2)) % 2 == 0 ? base : detail;
        case 7: {
            let height = 7 + 3 * Math.sin(column * 1.7 + age * 0.18)
                    + 2 * Math.sin(column * 0.9 - age * 0.11);
            let depth = row - (ROWS - height);
            if (depth < 0) {
                return Solid.shade(base, 0.18);
            }
            return Solid.blend(base, 0xFFFFE27A, depth / height);
        }
        case 8: {
            let wave = row + Math.sin(column * 0.8 + age * 0.12) * 1.5;
            return floorMod(Math.floor(wave), 5) < 2 ? detail : base;
        }
        case 9: {
            let shift = Math.sin(column * 0.55 + row * 0.2 + age * 0.07);
            return Solid.shade(Solid.blend(base, detail, 0.5 + 0.5 * shift), 0.45 + 0.55 * (1 - row / ROWS));
        }
        case 10:
            return stamp(HEART, column, row, 3) ? detail : base;
        case 11:
            return stamp(BOLT, column, row, 3) ? detail : base;
        case 12: {
            let track = column == 2 && row > 2 || column == 7 && row < 13 || row == 4 && column < 7
                    || row == 11 && column > 2;
            if (!track) {
                return Solid.shade(base, 0.22);
            }
            let pulse = Math.sin((column + row) * 0.6 - age * 0.25);
            return Solid.shade(base, 0.8 + 0.4 * Math.max(0, pulse));
        }
        case 13: {
            if (row >= 11) {
                return row % 2 == 0 ? 0xFF2A1B4A : 0xFF1C1233;
            }
            let sun = Math.hypot(column + 0.5 - 5, row + 0.5 - 11);
            return sun < 3.6 ? 0xFFFFD36B : Solid.blend(0xFF3B2A77, base, row / 10.0);
        }
        case 14:
            return Solid.hue((row / ROWS + age * 0.006) % 1.0);
        case 15:
            return column >= 4 && column <= 5 ? detail : column == 3 || column == 6 ? Solid.shade(base, 0.55) : base;
        case 16:
            return column == 0 || column == COLUMNS - 1 || row == 0 || row == ROWS - 1 ? detail : base;
        case 17:
            return stamp(STAR, column, row, 3) ? detail : base;
        default:
            return base;
    }
}

function stamp(art: string[], column: number, row: number, top: number) {
    let line = row - top;
    return line >= 0 && line < art.length && art[line].charAt(column) == '#';
}

/** Símbolo centrado: duas metades curvas e um ponto da cor oposta em cada. */
function yinYang(base: number, column: number, row: number) {
    let dx = column + 0.5 - 5;
    let dy = row + 0.5 - 7;
    if (Math.hypot(dx, dy) > 4.2) {
        return base;
    }
    let light = dx < 0;
    if (Math.hypot(dx, dy + 2.1) < 2.1) {
        light = Math.hypot(dx, dy + 2.1) >= 0.8;
    } else if (Math.hypot(dx, dy - 2.1) < 2.1) {
        light = Math.hypot(dx, dy - 2.1) < 0.8;
    }
    return light ? 0xFFF2F3F7 : 0xFF14151C;
}


export function drawCosmetics(recorder: Recorder, loadout: Loadout, sneaking: boolean, swing: number, headYaw: number, headPitch: number, age: number) {
    sink = recorder;
    Solid.use(recorder);
        if (loadout.item(Slot.CAPE) != 0) {
            back(sneaking);
            cape(loadout, swing, sneaking, age);
            sink.pop();
        }
        if (loadout.item(Slot.WINGS) != 0) {
            back(sneaking);
            wings(loadout, age);
            sink.pop();
        }
        if (loadout.item(Slot.BODY) != 0) {
            back(sneaking);
            scaleAround(0, 6, 2, loadout.bodySize);
            body(loadout, swing, age);
            sink.pop();
        }
        if (loadout.item(Slot.HEAD) != 0 || loadout.item(Slot.FACE) != 0) {
            sink.push();
            sink.translate(0, sneaking ? 0.0625 : 0, 0);
            sink.rotate(headYaw, 0, 1, 0);
            sink.rotate(headPitch, 1, 0, 0);
            sink.push();
            sink.translate(0, -loadout.headLift * 0.0625, 0);
            scaleAround(0, -4, 0, loadout.headSize);
            head(loadout, age);
            sink.pop();
            sink.translate(0, -loadout.faceLift * 0.0625, 0);
            face(loadout, age);
            sink.pop();
        }
        if (loadout.item(Slot.AURA) != 0) {
            sink.push();
            scaleAround(0, 11, 0, loadout.auraSize);
            aura(loadout, age * loadout.auraSpeed / 100.0);
            sink.pop();
        }
}

/** Aumenta ou diminui o que vier depois, mantendo parado o ponto dado em pixels do modelo. */
function scaleAround(x: number, y: number, z: number, percent: number) {
    let factor = percent / 100.0;
    sink.translate(x * 0.0625, y * 0.0625, z * 0.0625);
    sink.scale(factor, factor, factor);
    sink.translate(-x * 0.0625, -y * 0.0625, -z * 0.0625);
}

/** Abre uma matriz presa ao tronco, acompanhando o agachar. */
function back(sneaking: boolean) {
    sink.push();
    if (sneaking) {
        sink.translate(0, 0.2, 0);
        sink.rotate(28.6, 1, 0, 0);
    }
}

function cape(loadout: Loadout, swing: number, sneaking: boolean, age: number) {
    sink.translate(0, 0, 0.145);
    let lift = 6 + (Math.min(1.0, swing) * 55 + Math.sin(age * 0.08) * 2) * loadout.capeFlow / 100;
    sink.rotate(sneaking ? lift * 0.5 : lift, 1, 0, 0);
    let columns = COLUMNS;
    let rows = ROWS;
    let width = 10.0 / columns;
    let height = 16.0 / rows;
    for (let row = 0; row < rows; row++) {
        let top = ripple(row, swing, age, loadout.capeFlow);
        let bottom = ripple(row + 1, swing, age, loadout.capeFlow);
        for (let column = 0; column < columns; column++) {
            let x = -5 + column * width;
            let y = row * height;
            let color = panoColor(loadout.item(Slot.CAPE), loadout.color(Slot.CAPE), loadout.capeDetail,
                    column, row, age);
            Solid.quad(color, x, y, top, x + width, y, top, x + width, y + height, bottom, x, y + height, bottom);
        }
    }
}

/** Onda que desce pela capa: leve parado, mais forte correndo. Zero no ombro. */
function ripple(row: number, swing: number, age: number, flow: number) {
    return Math.sin(age * 0.25 - row * 0.45) * (0.15 + Math.min(1.0, swing) * 0.9) * (flow / 100) * (row / ROWS);
}

function wings(loadout: Loadout, age: number) {
    let size = loadout.wingSize / 100.0;
    // Quanto menor o ângulo, mais abertas.
    let flap = 28 - (loadout.wingSpread - 100) * 0.4
            + Math.sin(age * 0.12 * loadout.wingFlap / 100) * 16;
    for (let side = -1; side <= 1; side += 2) {
        sink.push();
        // Um corpo vestindo mochila ou katana empurra as asas um pouco para trás.
        sink.translate(side * 0.07, 0.14, loadout.item(Slot.BODY) == 0 ? 0.15 : 0.2);
        sink.rotate(-side * flap, 0, 1, 0);
        sink.scale(side * size, size, size);
        wing(loadout, age);
        sink.pop();
    }
}

function wing(loadout: Loadout, age: number) {
    let color = loadout.color(Slot.WINGS);
    let style = loadout.item(Slot.WINGS);
    if (style == 1) {
        // Anjo: penas compridas, médias e curtas presas a um braço curvo.
        for (let layer = 0; layer < 3; layer++) {
            let count = 10 - layer;
            for (let i = 0; i < count; i++) {
                let t = i / (count - 1.0);
                let angle = 1.78 - t * (layer == 0 ? 1.0 : 0.72);
                let length = layer == 0 ? 8 + t * 7 : layer == 1 ? 6 + t * 2.5 : 3.4 + t;
                let tone = Solid.shade(color, (0.8 + layer * 0.13 + (i % 2) * 0.07));
                feather(tone, bez(1, 7, 20, t), bez(0, -11, -9, t), angle, length, 3.5 - layer * 0.3,
                        layer * 0.14 + i * 0.006);
            }
        }
        arm(Solid.shade(color, 1.12), 20, -9, -11);
    } else if (style == 2) {
        // Dragão: membrana de borda recortada, dedos grossos e garras.
        let tips = [23, -11, 22, 2, 16, 10, 8, 12, 1, 7];
        membrane(color, 8, -6, tips, 0.34, 0);
        Solid.triangle(Solid.alpha(Solid.shade(color, 0.5), 0.94), 0, 0, 0, 8, -6, 0, 1, 7, 0);
        for (let side = -1; side <= 1; side += 2) {
            let bone = Solid.shade(color, 1.15);
            stroke(bone, 0, 0, 8, -6, 2.4, 1.8, side * 0.14);
            for (let i = 0; i < 4; i++) {
                stroke(bone, 8, -6, tips[i * 2], tips[i * 2 + 1], 1.4, 0.3, side * 0.14);
            }
            Solid.triangle(0xFFF1E7D2, 7.2, -6.4, side * 0.16, 9, -6.2, side * 0.16, 9.6, -11, side * 0.16);
        }
    } else if (style == 3) {
        // Energia: fitas de luz curvas, com um halo em volta.
        for (let i = 0; i < 6; i++) {
            let pulse = 0.55 + 0.45 * Math.sin(age * 0.2 - i);
            let angle = -0.9 + i * 0.36;
            let reach = 23 - Math.abs(i - 1.5) * 2.4;
            let px = 0;
            let py = 0;
            let pw = 1;
            for (let s = 1; s <= 7; s++) {
                let t = s / 7.0;
                let qx = bez(0, Math.cos(angle - 0.4) * reach * 0.6, Math.cos(angle) * reach, t);
                let qy = bez(0, Math.sin(angle - 0.4) * reach * 0.6, Math.sin(angle) * reach, t);
                let qw = 0.2 + 2.4 * Math.sin(Math.PI * t);
                stroke(Solid.alpha(color, 0.18 + 0.14 * pulse), px, py, qx, qy, pw * 1.8, qw * 1.8, 0);
                stroke(Solid.alpha(Solid.blend(color, 0xFFFFFFFF, 0.5), 0.55 + 0.4 * pulse), px, py, qx, qy,
                        pw * 0.55, qw * 0.55, 0.08);
                px = qx;
                py = qy;
                pw = qw;
            }
            dot(Solid.alpha(0xFFFFFFFF, 0.5 + 0.4 * pulse), px, py, 0.6, 0.12);
        }
    } else if (style == 4) {
        // Fada: duas pétalas translúcidas com borda e nervuras claras.
        let upper = petal(0, 0, -0.68, 23, 12);
        let lower = petal(0, 1, 0.8, 15, 8.5);
        shape(Solid.alpha(color, 0.4), upper, 0.1);
        shape(Solid.alpha(Solid.shade(color, 0.85), 0.4), lower, 0);
        let line = Solid.alpha(Solid.blend(color, 0xFFFFFFFF, 0.55), 0.9);
        rim(line, upper, 0.55, 0.1);
        rim(line, lower, 0.5, 0);
        stroke(line, 0, 0, 17, -13.8, 0.6, 0.15, 0.18);
        stroke(line, 6, -4.9, 16, -7, 0.35, 0.1, 0.18);
        stroke(line, 5, -4, 8, -11.5, 0.35, 0.1, 0.18);
        stroke(line, 0, 1, 9, 10.2, 0.5, 0.12, 0.08);
        stroke(line, 4, 5, 10, 7, 0.3, 0.1, 0.08);
        dot(Solid.alpha(0xFFFFFFFF, 0.85), 15, -9.5, 0.9, 0.22);
        dot(Solid.alpha(0xFFFFFFFF, 0.7), 7, 7, 0.6, 0.22);
    } else if (style == 5) {
        // Morcego: membrana escura bem recortada.
        let tips = [22, -12, 21, 0, 15, 5, 9, 7, 2, 8];
        membrane(Solid.shade(color, 0.7), 7, -8, tips, 0.45, 0);
        Solid.triangle(Solid.alpha(Solid.shade(color, 0.35), 0.94), 0, 0, 0, 7, -8, 0, 2, 8, 0);
        for (let side = -1; side <= 1; side += 2) {
            let bone = Solid.shade(color, 0.85);
            stroke(bone, 0, 0, 7, -8, 1.9, 1.4, side * 0.14);
            for (let i = 0; i < 4; i++) {
                stroke(bone, 7, -8, tips[i * 2], tips[i * 2 + 1], 1, 0.25, side * 0.14);
            }
            Solid.triangle(bone, 6.3, -8.2, side * 0.16, 7.9, -8.4, side * 0.16, 6, -11.8, side * 0.16);
        }
    } else if (style == 6) {
        // Borboleta: duas pétalas cheias, borda escura, miolo claro e pintas.
        let upper = petal(0, -0.5, -0.66, 23, 15);
        let lower = petal(0, 1, 0.82, 16, 11.5);
        shape(color, upper, 0.1);
        shape(Solid.shade(color, 0.75), lower, 0);
        shape(Solid.blend(color, 0xFFFFFFFF, 0.3), petal(1, -1.2, -0.66, 15, 7.5), 0.14);
        shape(Solid.blend(color, 0xFFFFFFFF, 0.2), petal(1, 2, 0.82, 10, 5.5), 0.04);
        rim(0xFF1B1C27, upper, 1.3, 0.12);
        rim(0xFF1B1C27, lower, 1.1, 0.02);
        dot(0xFF1B1C27, 13.5, -10.5, 2.3, 0.22);
        dot(0xFFF4F5F9, 13.5, -10.5, 1.1, 0.26);
        dot(0xFF1B1C27, 8.2, 9, 1.6, 0.12);
        dot(0xFFF4F5F9, 8.2, 9, 0.75, 0.16);
        dot(0xFFF4F5F9, 17.8, -11.4, 0.55, 0.22);
        dot(0xFFF4F5F9, 17, -7.4, 0.45, 0.22);
        stroke(0xFF1B1C27, 0, 0, 10, -7.8, 0.9, 0.2, 0.2);
    } else if (style == 7) {
        // Mecânica: lâminas de metal em dois tons, filete luminoso e um eixo.
        for (let i = 0; i < 5; i++) {
            let angle = -0.85 + i * 0.34 + Math.sin(age * 0.06) * 0.05;
            let reach = 23 - i * 2.3;
            let dx = Math.cos(angle);
            let dy = Math.sin(angle);
            let nx = -dy;
            let ny = dx;
            let z = 0.5 - i * 0.1;
            let bx = dx * reach * 0.82 - nx * 1.9;
            let by = dy * reach * 0.82 - ny * 1.9;
            let cx = dx * reach * 0.7 + nx * 1.7;
            let cy = dy * reach * 0.7 + ny * 1.7;
            let tx = dx * reach;
            let ty = dy * reach;
            Solid.quad(Solid.shade(0xFFD3D8E4, 1 - i * 0.05), dx * 3, dy * 3, z, dx * 5 - nx * 1.7,
                    dy * 5 - ny * 1.7, z, bx, by, z, tx, ty, z);
            Solid.quad(Solid.shade(0xFF8A91A5, 1 - i * 0.05), dx * 3, dy * 3, z, tx, ty, z, cx, cy, z,
                    dx * 5 + nx * 1.5, dy * 5 + ny * 1.5, z);
            for (let side = -1; side <= 1; side += 2) {
                stroke(color, dx * 5, dy * 5, dx * reach * 0.84, dy * reach * 0.84, 0.75, 0.3, z + side * 0.04);
                stroke(0xFF3E4355, dx * reach * 0.45 - nx * 1.6, dy * reach * 0.45 - ny * 1.6,
                        dx * reach * 0.45 + nx * 1.4, dy * reach * 0.45 + ny * 1.4, 0.45, 0.45, z + side * 0.05);
            }
        }
        dot(0xFF3E4355, 2, 0, 3.4, 0.62);
        dot(0xFFB9BFCC, 2, 0, 2.5, 0.66);
        dot(color, 2, 0, 1.6, 0.7);
        dot(0xFFFFFFFF, 1.5, -0.5, 0.5, 0.74);
    } else if (style == 8) {
        // Cristal: lascas facetadas que flutuam.
        for (let i = 0; i < 7; i++) {
            let angle = -1.1 + i * 0.35;
            let bob = Math.sin(age * 0.1 + i) * 0.8;
            let from = 4 + i % 2 * 3;
            let to = 22 - i % 3 * 3.4;
            let dx = Math.cos(angle);
            let dy = Math.sin(angle);
            let middle = from + (to - from) * 0.6;
            let half = 1.5 + (to - from) * 0.07;
            let ax = dx * from;
            let ay = dy * from + bob;
            let tx = dx * to;
            let ty = dy * to + bob;
            Solid.triangle(Solid.alpha(Solid.blend(color, 0xFFFFFFFF, 0.25), 0.9), ax, ay, 0,
                    dx * middle - dy * half, dy * middle + dx * half + bob, 0, tx, ty, 0);
            Solid.triangle(Solid.alpha(Solid.shade(color, 0.68), 0.9), ax, ay, 0, tx, ty, 0,
                    dx * middle + dy * half, dy * middle - dx * half + bob, 0);
            stroke(Solid.alpha(0xFFFFFFFF, 0.8), ax, ay, tx, ty, 0.15, 0.35, 0.07);
            stroke(Solid.alpha(0xFFFFFFFF, 0.8), ax, ay, tx, ty, 0.15, 0.35, -0.07);
        }
    } else {
        // Fênix: três camadas de penas em fogo, com chamas que tremem nas pontas.
        for (let layer = 0; layer < 3; layer++) {
            let count = 10 - layer;
            for (let i = 0; i < count; i++) {
                let t = i / (count - 1.0);
                let x = bez(1, 7, 20, t);
                let y = bez(0, -12, -11, t);
                let angle = 1.74 - t * (layer == 0 ? 1.05 : 0.75);
                let length = layer == 0 ? 7.5 + t * 6 : layer == 1 ? 5.5 + t * 2.5 : 3.4 + t;
                let z = layer * 0.14 + i * 0.006;
                let tone = layer == 0 ? Solid.blend(color, 0xFFE8362C, (0.35 + t * 0.55))
                        : layer == 1 ? Solid.blend(color, 0xFFF58A27, 0.55) : Solid.blend(color, 0xFFFFD84A, 0.5);
                feather(Solid.shade(tone, 1 + (i % 2) * 0.08), x, y, angle, length, 3.4 - layer * 0.3, z);
                if (layer == 0) {
                    let flame = length + 2.8 + Math.sin(age * 0.25 + i) * 1.4;
                    feather(Solid.alpha(0xFFFFC93C, 0.85), x + Math.cos(angle) * length * 0.72,
                            y + Math.sin(angle) * length * 0.72, angle - 0.12, flame - length * 0.72, 1.7,
                            z + 0.03);
                }
            }
        }
        arm(Solid.blend(color, 0xFFFFD84A, 0.3), 20, -11, -12);
    }
}

/** Ponto de uma curva de Bézier quadrática. */
function bez(a: number, b: number, c: number, t: number) {
    return (1 - t) * (1 - t) * a + 2 * (1 - t) * t * b + t * t * c;
}

/** Traço de espessura variável no plano das asas. */
function stroke(color: number, ax: number, ay: number, bx: number, by: number, wa: number, wb: number, z: number) {
    let length = Math.max(0.001, Math.hypot(bx - ax, by - ay));
    let nx = -(by - ay) / length / 2;
    let ny = (bx - ax) / length / 2;
    Solid.quad(color, ax + nx * wa, ay + ny * wa, z, bx + nx * wb, by + ny * wb, z, bx - nx * wb, by - ny * wb, z,
            ax - nx * wa, ay - ny * wa, z);
}

/** O braço curvo de onde saem as penas, visível dos dois lados. */
function arm(color: number, endX: number, endY: number, bend: number) {
    for (let i = 0; i < 8; i++) {
        let t = i / 8.0;
        let u = (i + 1) / 8.0;
        for (let side = -1; side <= 1; side += 2) {
            stroke(color, bez(0.5, 6, endX, t), bez(0, bend, endY, t), bez(0.5, 6, endX, u), bez(0, bend, endY, u),
                    2.4 - t * 1.6, 2.4 - u * 1.6, side < 0 ? -0.1 : 0.46);
        }
    }
}

/** Pena de ponta redonda, com os dois lados da haste em tons diferentes. */
function feather(color: number, x: number, y: number, angle: number, length: number, width: number, z: number) {
    let dx = Math.cos(angle);
    let dy = Math.sin(angle);
    for (let side = -1; side <= 1; side += 2) {
        let tone = Solid.shade(color, side < 0 ? 1.0 : 0.84);
        let sx = -dy * width / 2 * side;
        let sy = dx * width / 2 * side;
        let mx = x + dx * length * 0.76;
        let my = y + dy * length * 0.76;
        Solid.quad(tone, x, y, z, x + dx * length * 0.28 + sx, y + dy * length * 0.28 + sy, z, mx + sx * 0.9,
                my + sy * 0.9, z, mx, my, z);
        Solid.quad(tone, mx, my, z, mx + sx * 0.9, my + sy * 0.9, z, x + dx * length * 0.95 + sx * 0.5,
                y + dy * length * 0.95 + sy * 0.5, z, x + dx * length, y + dy * length, z);
    }
}

/** Contorno {x, y, x, y...} de uma pétala: fina na raiz e cheia na ponta. */
function petal(x: number, y: number, angle: number, length: number, width: number) {
    let p = new Array<number>(32);
    for (let i = 0; i < 16; i++) {
        let a = Math.PI * 2 * i / 16;
        let along = (1 - Math.cos(a)) / 2;
        let across = Math.sin(a) * width / 2 * (0.4 + 0.6 * Math.sqrt(along));
        p[i * 2] = x + Math.cos(angle) * along * length - Math.sin(angle) * across;
        p[i * 2 + 1] = y + Math.sin(angle) * along * length + Math.cos(angle) * across;
    }
    return p;
}

/** Polígono cheio, em leque a partir do centro. */
function shape(color: number, p: number[], z: number) {
    let n = p.length / 2;
    let cx = 0;
    let cy = 0;
    for (let i = 0; i < n; i++) {
        cx += p[i * 2] / n;
        cy += p[i * 2 + 1] / n;
    }
    for (let i = 0; i < n; i++) {
        let j = (i + 1) % n;
        Solid.triangle(color, cx, cy, z, p[i * 2], p[i * 2 + 1], z, p[j * 2], p[j * 2 + 1], z);
    }
}

/** Contorno de um polígono, visível dos dois lados. */
function rim(color: number, p: number[], width: number, z: number) {
    let n = p.length / 2;
    for (let i = 0; i < n; i++) {
        let j = (i + 1) % n;
        stroke(color, p[i * 2], p[i * 2 + 1], p[j * 2], p[j * 2 + 1], width, width, z + 0.06);
        stroke(color, p[i * 2], p[i * 2 + 1], p[j * 2], p[j * 2 + 1], width, width, z - 0.06);
    }
}

/** Membrana entre as pontas dos dedos, com a borda curvada para dentro. */
function membrane(color: number, ex: number, ey: number, tips: number[], bend: number, z: number) {
    for (let i = 0; i + 1 < tips.length / 2; i++) {
        let ax = tips[i * 2];
        let ay = tips[i * 2 + 1];
        let bx = tips[i * 2 + 2];
        let by = tips[i * 2 + 3];
        let mx = (ax + bx) / 2 * (1 - bend) + ex * bend;
        let my = (ay + by) / 2 * (1 - bend) + ey * bend;
        let px = ax;
        let py = ay;
        for (let s = 1; s <= 5; s++) {
            let t = s / 5.0;
            let qx = bez(ax, mx, bx, t);
            let qy = bez(ay, my, by, t);
            Solid.triangle(Solid.alpha(Solid.shade(color, (0.52 + 0.1 * (i % 2) + t * 0.12)), 0.94), ex, ey, z,
                    px, py, z, qx, qy, z);
            stroke(Solid.shade(color, 0.9), px, py, qx, qy, 0.5, 0.5, z + 0.07);
            px = qx;
            py = qy;
        }
    }
}

/** Disco nas asas, desenhado dos dois lados. */
function dot(color: number, x: number, y: number, radius: number, z: number) {
    for (let i = 0; i < 10; i++) {
        let a = Math.PI * 2 * i / 10;
        let b = Math.PI * 2 * (i + 1) / 10;
        for (let side = -1; side <= 1; side += 2) {
            Solid.triangle(color, x, y, side * z, x + Math.cos(a) * radius, y + Math.sin(a) * radius, side * z,
                    x + Math.cos(b) * radius, y + Math.sin(b) * radius, side * z);
        }
    }
}

/** Parede redonda entre duas alturas (cilindro, cone ou um pedaço torto de um deles). */
function tube(color: number, sides: number, x0: number, y0: number, z0: number, r0: number, x1: number, y1: number, z1: number, r1: number) {
    for (let i = 0; i < sides; i++) {
        let a = Math.PI * 2 * i / sides;
        let b = Math.PI * 2 * (i + 1) / sides;
        let tone = Solid.shade(color, (0.82 + 0.22 * Math.cos((a + b) / 2 - 4.2)));
        Solid.quad(tone, x0 + Math.cos(a) * r0, y0, z0 + Math.sin(a) * r0, x0 + Math.cos(b) * r0, y0,
                z0 + Math.sin(b) * r0, x1 + Math.cos(b) * r1, y1, z1 + Math.sin(b) * r1,
                x1 + Math.cos(a) * r1, y1, z1 + Math.sin(a) * r1);
    }
}

/** Arruela deitada; com raio de dentro zero, um disco. */
function washer(color: number, y: number, inner: number, outer: number) {
    for (let i = 0; i < 20; i++) {
        let a = Math.PI * 2 * i / 20;
        let b = Math.PI * 2 * (i + 1) / 20;
        Solid.quad(color, Math.cos(a) * inner, y, Math.sin(a) * inner, Math.cos(a) * outer, y, Math.sin(a) * outer,
                Math.cos(b) * outer, y, Math.sin(b) * outer, Math.cos(b) * inner, y, Math.sin(b) * inner);
    }
}

function ball(color: number, x: number, y: number, z: number, radius: number) {
    for (let i = 0; i < 6; i++) {
        let a = -Math.PI / 2 + Math.PI * i / 6;
        let b = -Math.PI / 2 + Math.PI * (i + 1) / 6;
        tube(Solid.shade(color, 1.14 - i * 0.07), 10, x, y + Math.sin(a) * radius, z, Math.cos(a) * radius, x,
                y + Math.sin(b) * radius, z, Math.cos(b) * radius);
    }
}

/** Placa de contorno {x, y...} com espessura, entre as profundidades z0 (frente) e z1. */
function prism(color: number, p: number[], z0: number, z1: number) {
    shape(color, p, z0);
    shape(Solid.shade(color, 0.82), p, z1);
    let n = p.length / 2;
    for (let i = 0; i < n; i++) {
        let j = (i + 1) % n;
        Solid.quad(Solid.shade(color, 0.68), p[i * 2], p[i * 2 + 1], z0, p[j * 2], p[j * 2 + 1], z0, p[j * 2],
                p[j * 2 + 1], z1, p[i * 2], p[i * 2 + 1], z1);
    }
}

function pyramid(color: number, x: number, y: number, z: number, half: number, height: number) {
    Solid.triangle(color, x - half, y, z - half, x + half, y, z - half, x, y - height, z);
    Solid.triangle(Solid.shade(color, 0.78), x + half, y, z - half, x + half, y, z + half, x, y - height, z);
    Solid.triangle(Solid.shade(color, 0.9), x + half, y, z + half, x - half, y, z + half, x, y - height, z);
    Solid.triangle(Solid.shade(color, 0.7), x - half, y, z + half, x - half, y, z - half, x, y - height, z);
}

function head(loadout: Loadout, age: number) {
    let color = loadout.color(Slot.HEAD);
    switch (loadout.item(Slot.HEAD)) {
        case 1: {
            let y = -11.6 + Math.sin(age * 0.1) * 0.4;
            tube(color, 20, 0, y, 0, 4.8, 0, y - 0.8, 0, 4.8);
            tube(Solid.shade(color, 0.8), 20, 0, y, 0, 3.7, 0, y - 0.8, 0, 3.7);
            washer(Solid.blend(color, 0xFFFFFFFF, 0.45), y - 0.8, 3.7, 4.8);
            washer(Solid.shade(color, 0.7), y, 3.7, 4.8);
            washer(Solid.alpha(color, 0.28), y - 0.4, 2.8, 5.9);
            break;
        }
        case 2: {
            Solid.box(color, -4.5, -10, -4.5, 9, 1.6, 0.7);
            Solid.box(color, -4.5, -10, 3.8, 9, 1.6, 0.7);
            Solid.box(color, -4.5, -10, -3.8, 0.7, 1.6, 7.6);
            Solid.box(color, 3.8, -10, -3.8, 0.7, 1.6, 7.6);
            let shine = Solid.blend(color, 0xFFFFFFFF, 0.4);
            Solid.box(shine, -4.65, -8.8, -4.65, 9.3, 0.4, 0.2);
            for (let x = -1; x <= 1; x++) {
                for (let z = -1; z <= 1; z++) {
                    if (x != 0 || z != 0) {
                        let corner = x != 0 && z != 0;
                        let height = corner ? 2.7 : 1.9;
                        pyramid(color, x * 3.85, -10, z * 3.85, corner ? 0.85 : 1.15, height);
                        Solid.box(shine, x * 3.85 - 0.35, -10.6 - height, z * 3.85 - 0.35, 0.7, 0.7, 0.7);
                    }
                }
            }
            Solid.box(0xFFE0455A, -0.7, -9.9, -4.75, 1.4, 1.3, 0.3);
            Solid.box(0xFF4C8DF0, -3.1, -9.6, -4.7, 0.9, 0.8, 0.25);
            Solid.box(0xFF4C8DF0, 2.2, -9.6, -4.7, 0.9, 0.8, 0.25);
            Solid.box(0xFF4C8DF0, -0.6, -9.6, 4.45, 1.2, 0.9, 0.25);
            break;
        }
        case 3: {
            let brim = Solid.shade(color, 0.82);
            tube(brim, 20, 0, -8.5, 0, 6.4, 0, -9.2, 0, 6.4);
            washer(brim, -9.2, 0, 6.4);
            washer(Solid.shade(color, 0.6), -8.5, 0, 6.4);
            tube(color, 20, 0, -9.2, 0, 4, 0, -15.6, 0, 4.4);
            washer(Solid.shade(color, 1.12), -15.6, 0, 4.4);
            tube(Solid.shade(color, 0.36), 20, 0, -9.2, 0, 4.12, 0, -10.9, 0, 4.18);
            Solid.box(0xFFF5E6B0, -1, -10.8, -4.4, 2, 1.5, 0.3);
            Solid.box(Solid.shade(color, 0.36), -0.5, -10.4, -4.45, 1, 0.7, 0.2);
            break;
        }
        case 4:
            for (let side = -1; side <= 1; side += 2) {
                for (let i = 0; i < 8; i++) {
                    let t = i / 8.0;
                    let u = (i + 1) / 8.0;
                    tube(Solid.shade(color, (0.72 + t * 0.55)), 8, side * bez(2.6, 6.6, 5.4, t),
                            bez(-8.3, -9, -13.8, t), -1, 1.4 - t * 1.25, side * bez(2.6, 6.6, 5.4, u),
                            bez(-8.3, -9, -13.8, u), -1, 1.4 - u * 1.25);
                }
            }
            break;
        case 5:
            for (let side = -1; side <= 1; side += 2) {
                prism(color, [side * 0.9, -8.4, side * 2.5, -11.3, side * 3.9, -12.6,
                        side * 4.4, -11.2, side * 4.6, -8.4], -1.8, -0.4);
                shape(0xFFF2A7B8, [side * 1.9, -8.8, side * 3, -10.8, side * 3.8, -11.5,
                        side * 4, -8.8], -1.86);
            }
            break;
        case 6: {
            Solid.box(color, -4.7, -9.4, -4.7, 9.4, 2, 9.4);
            Solid.box(Solid.shade(color, 1.06), -4.1, -10.4, -4.1, 8.2, 1, 8.2);
            Solid.box(Solid.shade(color, 1.12), -3, -11, -3, 6, 0.6, 6);
            ball(Solid.shade(color, 0.75), 0, -11.1, 0, 0.8);
            let visor = Solid.shade(color, 0.72);
            Solid.quad(visor, -4.3, -7.9, -4.7, 4.3, -7.9, -4.7, 3.4, -7.6, -7.4, -3.4, -7.6, -7.4);
            Solid.quad(Solid.shade(visor, 0.85), -3.4, -7.6, -7.4, 3.4, -7.6, -7.4, 1.7, -7.5, -8.5, -1.7, -7.5, -8.5);
            Solid.box(Solid.blend(color, 0xFFFFFFFF, 0.75), -1.2, -9.3, -4.85, 2.4, 1.4, 0.2);
            break;
        }
        case 7: {
            for (let i = 0; i < 4; i++) {
                let t = i / 4.0;
                let u = (i + 1) / 4.0;
                tube(Solid.shade(color, 1 - i * 0.04), 16, bez(0, 0, 6.2, t), bez(-9.4, -17.5, -13.6, t), 0,
                        4.5 - t * 3.8, bez(0, 0, 6.2, u), bez(-9.4, -17.5, -13.6, u), 0, 4.5 - u * 3.8);
            }
            for (let i = 0; i < 20; i++) {
                let a = Math.PI * 2 * i / 20;
                Solid.box(Solid.shade(0xFFF7F8FC, 1 - (i % 2) * 0.07), Math.cos(a) * 4.5 - 1, -9.9 + (i % 2) * 0.3,
                        Math.sin(a) * 4.5 - 1, 2, 1.8, 2);
            }
            ball(0xFFF7F8FC, 6.4, -13.2, 0, 1.6);
            break;
        }
        case 8: {
            let brim = Solid.shade(color, 0.7);
            tube(brim, 20, 0, -8.5, 0, 7.4, 0, -9, 0, 7.4);
            washer(brim, -9, 0, 7.4);
            washer(Solid.shade(color, 0.5), -8.5, 0, 7.4);
            for (let i = 0; i < 6; i++) {
                let t = i / 6.0;
                let u = (i + 1) / 6.0;
                tube(Solid.shade(color, 1 - i * 0.03), 16, bez(0, -0.6, 4.8, t), bez(-9, -17.5, -17, t),
                        bez(0, 0, 2, t), 4.5 - t * 4.35, bez(0, -0.6, 4.8, u), bez(-9, -17.5, -17, u),
                        bez(0, 0, 2, u), 4.5 - u * 4.35);
            }
            tube(0xFF6B4A86, 20, 0, -9, 0, 4.75, 0, -10.4, 0, 4.4);
            Solid.box(0xFFF5C84C, -1.1, -10.5, -4.75, 2.2, 1.5, 0.3);
            Solid.box(0xFF6B4A86, -0.5, -10.1, -4.8, 1, 0.7, 0.2);
            break;
        }
        case 9:
            for (let i = 0; i < 12; i++) {
                let a = Math.PI * i / 12;
                let b = Math.PI * (i + 1) / 12;
                let ax = Math.cos(a) * 4.9;
                let ay = -5 - Math.sin(a) * 4.5;
                let bx = Math.cos(b) * 4.9;
                let by = -5 - Math.sin(b) * 4.5;
                prism(0xFF2B2E3A, [ax, ay, bx, by, bx * 1.12, by - Math.sin(b) * 0.5,
                        ax * 1.12, ay - Math.sin(a) * 0.5], -0.8, 0.8);
            }
            for (let side = -1; side <= 1; side += 2) {
                Solid.box(0xFF2B2E3A, side * 4.7 - 0.5, -6.6, -2.2, 1, 4.6, 4.4);
                Solid.box(color, side * 5.5 - 0.5, -6.2, -1.8, 1, 3.8, 3.6);
                Solid.box(Solid.blend(color, 0xFFFFFFFF, 0.45), side * 6.05 - 0.1, -5.2, -0.8, 0.2, 1.8, 1.6);
            }
            stroke(0xFF2B2E3A, -5.2, -2.6, -4.4, -2, 0.7, 0.5, -3.2);
            Solid.box(0xFF2B2E3A, -5.2, -2.7, -5, 0.5, 0.5, 3);
            ball(color, -4.7, -2.4, -5.2, 0.75);
            break;
        case 10:
            for (let side = -1; side <= 1; side += 2) {
                let sway = Math.sin(age * 0.07 + side) * 0.35;
                prism(color, [side * 1.2, -8.4, side * 0.8, -11.6, side * 1.1 + sway, -14.8,
                        side * 2.1 + sway, -16.4, side * 3.2 + sway, -15, side * 3.5, -11.6, side * 3,
                        -8.4], -0.9, 0.3);
                shape(0xFFF2A7B8, [side * 1.8, -9, side * 1.6, -11.8, side * 1.8 + sway, -14.4,
                        side * 2.2 + sway, -15.1, side * 2.7 + sway, -14.4, side * 2.8, -11.8, side * 2.5,
                        -9], -0.96);
            }
            break;
        case 11:
            for (let side = -1; side <= 1; side += 2) {
                prism(Solid.shade(color, 0.82), [2.4, -8.4, 2.4 + side * 1.2, -6.2,
                        2.4 + side * 2.6, -6.4, 2.4 + side * 1, -8.8], -2.9, -2.5);
                prism(color, [2.4, -9.4, 2.4 + side * 1.8, -11.4, 2.4 + side * 3.5, -11.2,
                        2.4 + side * 3.9, -9.6, 2.4 + side * 3.3, -7.9, 2.4 + side * 1.8, -8], -3.4, -2.4);
                shape(Solid.shade(color, 0.72), [2.4 + side * 0.6, -9.2, 2.4 + side * 2.6, -10.1,
                        2.4 + side * 2.4, -9], -3.46);
            }
            ball(Solid.shade(color, 0.85), 2.4, -9, -3, 1.1);
            break;
        case 12:
            for (let i = 0; i < 4; i++) {
                let along = i < 2 ? 0 : 1;
                let at = i % 2 == 0 ? -4.4 : 4.4;
                Solid.box(0xFF3E7C4A, along == 0 ? -4.6 : at - 0.25, -8.9, along == 0 ? at - 0.25 : -4.6,
                        along == 0 ? 9.2 : 0.5, 0.5, along == 0 ? 0.5 : 9.2);
            }
            for (let i = 0; i < 12; i++) {
                let a = Math.PI * 2 * i / 12;
                let reach = 4.55 / Math.max(Math.abs(Math.cos(a)), Math.abs(Math.sin(a)));
                let x = Math.cos(a) * reach;
                let z = Math.sin(a) * reach;
                if (i % 2 == 1) {
                    Solid.box(0xFF5DA864, x - 0.8, -8.9, z - 0.8, 1.6, 0.4, 1.6);
                } else {
                    let petals = i % 4 == 0 ? color : Solid.blend(color, 0xFFFFFFFF, 0.65);
                    let size = i == 8 || i == 10 ? 1.25 : 1;
                    Solid.box(petals, x - size * 1.1, -9.3 - size * 0.4, z - 0.45, size * 2.2, size * 0.8, 0.9);
                    Solid.box(petals, x - 0.45, -9.3 - size * 0.4, z - size * 1.1, 0.9, size * 0.8, size * 2.2);
                    Solid.box(petals, x - 0.45, -9.3 - size * 1.1, z - 0.45, 0.9, size * 2.2, 0.9);
                    ball(0xFFFFD84A, x * 1.1, -9.3, z * 1.1, 0.55);
                }
            }
            break;
        case 13:
            for (let side = -1; side <= 1; side += 2) {
                let bob = Math.sin(age * 0.18 + side * 1.5) * 0.7;
                for (let i = 0; i < 5; i++) {
                    let t = i / 5.0;
                    let u = (i + 1) / 5.0;
                    tube(0xFF4A4E5E, 6, side * bez(1.6, 1.4, 3.4, t) + bob * t, bez(-8.4, -12, -13.4, t), 0,
                            0.28, side * bez(1.6, 1.4, 3.4, u) + bob * u, bez(-8.4, -12, -13.4, u), 0, 0.28);
                }
                ball(color, side * 3.4 + bob, -13.9, 0, 1.15);
                ball(Solid.alpha(color, 0.25), side * 3.4 + bob, -13.9, 0, 1.8);
            }
            break;
        default:
            break;
    }
}

/** Itens presos à frente do rosto, que fica em z = -4. */
function face(loadout: Loadout, age: number) {
    let color = loadout.color(Slot.FACE);
    switch (loadout.item(Slot.FACE)) {
        case 1:
        case 2: {
            let dark = loadout.item(Slot.FACE) == 2;
            for (let side = -1; side <= 1; side += 2) {
                let left = side * 2.1 - 1.5;
                if (dark) {
                    Solid.box(0xF0121319, left, -4.9, -4.35, 3, 1.9, 0.2);
                    Solid.box(0x60FFFFFF, left + 0.3, -4.7, -4.4, 0.7, 0.4, 0.05);
                } else {
                    Solid.box(0x50A9D8FF, left + 0.3, -4.8, -4.3, 2.4, 1.7, 0.1);
                }
                Solid.box(color, left, -5.2, -4.5, 3, 0.35, 0.35);
                Solid.box(color, left, -3.1, -4.5, 3, 0.35, 0.35);
                Solid.box(color, left, -5.2, -4.5, 0.35, 2.4, 0.35);
                Solid.box(color, left + 2.65, -5.2, -4.5, 0.35, 2.4, 0.35);
                Solid.box(color, side * 4.25 - 0.15, -4.7, -4.4, 0.3, 0.35, 4.4);
            }
            Solid.box(color, -0.6, -4.7, -4.5, 1.2, 0.35, 0.35);
            break;
        }
        case 3: {
            let scan = Math.sin(age * 0.15);
            Solid.box(Solid.alpha(color, 0.65), -4.5, -5.2, -4.55, 9, 2.1, 0.35);
            Solid.box(0xE0FFFFFF, scan * 3.6 - 0.35, -5.2, -4.65, 0.7, 2.1, 0.1);
            for (let side = -1; side <= 1; side += 2) {
                Solid.box(Solid.shade(color, 0.5), side * 4.45 - 0.2, -5.2, -4.4, 0.4, 2.1, 4);
            }
            break;
        }
        case 4:
            Solid.box(color, -4.3, -3, -4.4, 8.6, 3, 0.35);
            Solid.box(Solid.shade(color, 0.75), -4.3, -1.7, -4.45, 8.6, 0.35, 0.1);
            for (let side = -1; side <= 1; side += 2) {
                Solid.box(Solid.shade(color, 0.8), side * 4.2 - 0.15, -2.6, -4.2, 0.3, 0.5, 4.4);
            }
            break;
        case 5:
            Solid.box(color, 0.7, -5.3, -4.5, 3, 0.35, 0.35);
            Solid.box(color, 0.7, -3.1, -4.5, 3, 0.35, 0.35);
            Solid.box(color, 0.7, -5.3, -4.5, 0.35, 2.5, 0.35);
            Solid.box(color, 3.35, -5.3, -4.5, 0.35, 2.5, 0.35);
            Solid.box(0x50A9D8FF, 1, -5, -4.35, 2.4, 2, 0.1);
            for (let i = 0; i < 5; i++) {
                Solid.box(color, 3.5 + i * 0.2, -2.7 + i * 0.75, -4.45, 0.25, 0.5, 0.25);
            }
            break;
        case 6:
            for (let side = -1; side <= 1; side += 2) {
                Solid.box(color, side * 0.9 - 0.9, -2.5, -4.5, 1.8, 0.8, 0.5);
                Solid.box(color, side * 2.2 - 0.6, -2.2, -4.45, 1.2, 0.7, 0.45);
                Solid.box(color, side * 3 - 0.35, -2.9, -4.4, 0.7, 0.8, 0.4);
            }
            break;
        default:
            break;
    }
}

/** Itens do tronco: a frente fica em z = -2 e as costas em z = +2. */
function body(loadout: Loadout, swing: number, age: number) {
    let color = loadout.color(Slot.BODY);
    switch (loadout.item(Slot.BODY)) {
        case 1:
            Solid.box(color, -3.4, 1.4, 2.2, 6.8, 8.4, 2.8);
            Solid.box(Solid.shade(color, 0.7), -2.6, 5.4, 5.05, 5.2, 3.6, 1);
            Solid.box(Solid.shade(color, 0.85), -3.5, 1.3, 2.1, 7, 1.8, 3);
            Solid.box(0xFFD9DCE4, -0.5, 5.7, 6.1, 1, 0.7, 0.2);
            for (let side = -1; side <= 1; side += 2) {
                Solid.box(Solid.shade(color, 0.55), side * 2.8 - 0.5, 0, -2.4, 1, 8, 0.35);
                Solid.box(Solid.shade(color, 0.55), side * 2.8 - 0.5, -0.4, -2.2, 1, 0.5, 4.6);
            }
            break;
        case 2:
            sink.push();
            sink.translate(0, 6 * 0.0625, 2.9 * 0.0625);
            sink.rotate(38, 0, 0, 1);
            Solid.box(0xFFD9DEE8, -0.5, -4, -0.2, 1, 13, 0.4);
            Solid.triangle(0xFFD9DEE8, -0.5, 9, 0, 0.5, 9, 0, 0.5, 10.6, 0);
            Solid.box(0xFFF5C84C, -1.6, -4.8, -0.5, 3.2, 0.8, 1);
            for (let i = 0; i < 5; i++) {
                Solid.box(i % 2 == 0 ? color : Solid.shade(color, 0.45), -0.6, -9.8 + i, -0.45, 1.2, 1, 0.9);
            }
            sink.pop();
            break;
        case 3:
            fanShield(Solid.shade(0xFFB9BFCC, 0.9), 4.6, 2.45);
            fanShield(color, 3.8, 2.6);
            Solid.box(0xFFF2F3F7, -0.5, 3.2, 2.7, 1, 4.6, 0.15);
            Solid.box(0xFFF2F3F7, -2.2, 4.6, 2.7, 4.4, 1, 0.15);
            break;
        case 4: {
            let sway = Math.sin(age * 0.09) * 0.5 + swing * 2;
            Solid.box(color, -4.5, -0.6, -3, 9, 2.2, 1.1);
            Solid.box(color, -4.5, -0.6, 1.9, 9, 2.2, 1.1);
            for (let side = -1; side <= 1; side += 2) {
                Solid.box(color, side * 4.5 - 0.5, -0.6, -2, 1, 2, 4);
            }
            for (let i = 0; i < 5; i++) {
                let stripe = i % 2 == 0 ? Solid.shade(color, 0.9) : Solid.shade(color, 0.6);
                Solid.box(stripe, 1.2 + sway * i * 0.12, 1.6 + i * 1.5, -3.1 - i * 0.05, 2.4, 1.55, 0.6);
            }
            break;
        }
        case 5:
            Solid.box(0xFFF2F3F7, -2.4, 0, -2.2, 4.8, 1, 0.15);
            Solid.box(color, -0.8, 0.5, -2.45, 1.6, 1.3, 0.35);
            Solid.quad(Solid.shade(color, 0.9), -0.55, 1.8, -2.4, 0.55, 1.8, -2.4, 1.3, 7.6, -2.4, -1.3, 7.6, -2.4);
            Solid.triangle(Solid.shade(color, 0.9), -1.3, 7.6, -2.4, 1.3, 7.6, -2.4, 0, 9.4, -2.4);
            break;
        case 6:
            for (let i = 0; i < 9; i++) {
                let sway = Math.sin(age * 0.1 - i * 0.55) * i * 0.35;
                let thick = 1.9 - i * 0.1;
                Solid.box(i >= 7 ? Solid.shade(color, 1.35) : color, sway - thick / 2,
                        10.4 + i * 0.35 - Math.max(0, i - 5) * 1.1, 2 + i * 1.15, thick, thick, 1.3);
            }
            break;
        default:
            break;
    }
}

function fanShield(color: number, half: number, z: number) {
    Solid.quad(color, -half, 1.4, z, half, 1.4, z, half, 6.4, z, -half, 6.4, z);
    Solid.triangle(color, -half, 6.4, z, half, 6.4, z, 0, 6.4 + half * 1.1, z);
}

function aura(loadout: Loadout, age: number) {
    let color = loadout.color(Slot.AURA);
    switch (loadout.item(Slot.AURA)) {
        case 1:
            for (let i = 0; i < 4; i++) {
                let angle = age * 0.07 + i * Math.PI / 2;
                let y = 8 + Math.sin(age * 0.1 + i * 1.7) * 6;
                Solid.box(color, Math.cos(angle) * 11 - 0.8, y, Math.sin(angle) * 11 - 0.8, 1.6, 1.6, 1.6);
            }
            break;
        case 2:
            Solid.ring(color, 22.5, 10, 0.9, 40, age * 0.03);
            break;
        case 3:
            for (let i = 0; i < 14; i++) {
                let fall = (age * 0.35 + i * 5.3) % 34;
                let angle = i * 2.4 + age * 0.01;
                let radius = 7 + i % 4 * 2;
                Solid.box(Solid.alpha(color, 0.85), Math.cos(angle) * radius, -10 + fall,
                        Math.sin(angle) * radius, 0.7, 0.7, 0.7);
            }
            break;
        case 4:
            for (let i = 0; i < 6; i++) {
                let rise = (age * 0.22 + i * 5.7) % 34;
                let angle = i * 1.05 + age * 0.015;
                let x = Math.cos(angle) * 10;
                let y = 22 - rise;
                let z = Math.sin(angle) * 10;
                let tone = Solid.alpha(color, (1 - rise / 38));
                Solid.box(tone, x - 1.2, y, z - 0.4, 1.1, 1.1, 0.8);
                Solid.box(tone, x + 0.1, y, z - 0.4, 1.1, 1.1, 0.8);
                Solid.box(tone, x - 0.9, y + 0.9, z - 0.4, 1.8, 0.8, 0.8);
                Solid.box(tone, x - 0.4, y + 1.7, z - 0.4, 0.8, 0.7, 0.8);
            }
            break;
        case 5:
            for (let i = 0; i < 22; i++) {
                let rise = (age * 0.45 + i * 3.1) % 12;
                let angle = i * 0.2856 + Math.sin(age * 0.05 + i) * 0.2;
                let radius = 7.5 - rise * 0.2;
                let size = 1.7 * (1 - rise / 13);
                let tone = Solid.blend(0xFFFFE27A, color, (rise / 9));
                Solid.box(Solid.alpha(tone, (1 - rise / 14)), Math.cos(angle) * radius - size / 2,
                        23 - rise, Math.sin(angle) * radius - size / 2, size, size, size);
            }
            break;
        case 6:
            for (let i = 0; i < 9; i++) {
                let angle = i * 2.4 + age * 0.012;
                let radius = 9 + i % 3 * 2.2;
                let x = Math.cos(angle) * radius;
                let y = -9 + i * 3.8 % 31;
                let z = Math.sin(angle) * radius;
                let size = Math.max(0.15, 1.5 * Math.abs(Math.sin(age * 0.09 + i * 1.9)));
                Solid.box(color, x - size, y - 0.2, z - 0.2, size * 2, 0.4, 0.4);
                Solid.box(color, x - 0.2, y - size, z - 0.2, 0.4, size * 2, 0.4);
                Solid.box(color, x - 0.2, y - 0.2, z - size, 0.4, 0.4, size * 2);
            }
            break;
        case 7:
            for (let strand = 0; strand < 2; strand++) {
                for (let i = 0; i < 18; i++) {
                    let angle = age * 0.09 + i * 0.5 + strand * Math.PI;
                    let size = 1.3 - i * 0.05;
                    let tone = strand == 0 ? color : Solid.shade(color, 0.6);
                    Solid.box(tone, Math.cos(angle) * 9.5 - size / 2, 22 - i * 1.75, Math.sin(angle) * 9.5
                            - size / 2, size, size, size);
                }
            }
            break;
        case 8:
            for (let i = 0; i < 10; i++) {
                let rise = (age * 0.18 + i * 3.7) % 32;
                let angle = i * 2.1 + Math.sin(age * 0.04 + i) * 0.5;
                let size = 1 + i % 3 * 0.6;
                Solid.box(Solid.alpha(color, 0.35), Math.cos(angle) * 10 - size / 2, 22 - rise,
                        Math.sin(angle) * 10 - size / 2, size, size, size);
                Solid.box(0xA0FFFFFF, Math.cos(angle) * 10 - size / 2, 22 - rise, Math.sin(angle) * 10 - size / 2,
                        size * 0.3, size * 0.3, size * 0.3);
            }
            break;
        default:
            break;
    }
}
