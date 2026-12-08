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
        // Penas em três camadas, cada vez menores e mais claras.
        for (let layer = 0; layer < 3; layer++) {
            for (let i = 0; i < 7; i++) {
                let x = i * (2.6 - layer * 0.5);
                let y = -i * (0.9 - layer * 0.2) + layer * 0.6;
                let length = (6 + i * 1.5) * (1 - layer * 0.28);
                Solid.quad(Solid.shade(color, 0.72 + layer * 0.14 + (i % 2) * 0.05), x, y, layer * 0.12,
                        x + 2.8, y - 0.8, layer * 0.12, x + 4.2, y + length, layer * 0.12, x + 2.2,
                        y + length + 1.5, layer * 0.12);
            }
        }
    } else if (style == 2) {
        const tips = [[19, -8], [22, 1], [17, 9], [9, 13], [1, 9]];
        for (let i = 0; i + 1 < tips.length; i++) {
            Solid.triangle(Solid.alpha(Solid.shade(color, 0.55 + 0.08 * (i % 2)), 0.92), 6, -3, 0,
                    tips[i][0], tips[i][1], 0, tips[i + 1][0], tips[i + 1][1], 0);
        }
        Solid.triangle(Solid.alpha(Solid.shade(color, 0.5), 0.92), 0, 0, 0, 6, -3, 0, 1, 9, 0);
        bone(color, 0, 0, 6, -3);
        for (let i = 0; i < 4; i++) {
            bone(color, 6, -3, tips[i][0], tips[i][1]);
        }
    } else if (style == 3) {
        for (let i = 0; i < 6; i++) {
            let pulse = 0.55 + 0.45 * Math.sin(age * 0.2 - i);
            let angle = -0.75 + i * 0.35;
            let endX = Math.cos(angle) * (21 - i);
            let endY = Math.sin(angle) * (21 - i);
            Solid.triangle(Solid.alpha(color, 0.35 + 0.5 * pulse), 0, 0, 0, endX, endY, 0,
                    endX * 0.9, endY * 0.9 + 2.4, 0);
        }
    } else if (style == 4) {
        // Fada: duas lâminas translúcidas em cada lado.
        fan(Solid.alpha(color, 0.45), 0.1, 0, 0, [[4, -8], [11, -13], [18, -12], [19, -7],
                [12, -2], [0, 0]]);
        fan(Solid.alpha(Solid.shade(color, 0.85), 0.45), 0, 0, 1, [[9, 3], [13, 8], [11, 13],
                [6, 11], [0, 1]]);
        bone(Solid.shade(color, 1.2), 0, 0, 17, -11);
        bone(Solid.shade(color, 1.2), 0, 1, 11, 11);
    } else if (style == 5) {
        fan(Solid.shade(color, 0.4), 0, 0, 0, [[7, -9], [20, -11], [18, -2], [15, -4], [13, 3],
                [10, 0], [8, 6], [5, 2], [1, 6]]);
        bone(Solid.shade(color, 0.75), 0, 0, 7, -9);
        bone(Solid.shade(color, 0.75), 7, -9, 20, -11);
        bone(Solid.shade(color, 0.75), 7, -9, 13, 3);
        bone(Solid.shade(color, 0.75), 7, -9, 8, 6);
    } else if (style == 6) {
        fan(color, 0, 0, 0, [[3, -9], [10, -14], [18, -13], [20, -6], [15, -1], [0, 1]]);
        fan(Solid.shade(color, 0.7), 0, 1, 0, [[13, 2], [15, 8], [11, 13], [5, 11], [0, 3]]);
        dot(0xFF15161E, 13, -8, 3.2);
        dot(0xFFF4F5F9, 13, -8, 1.4);
        dot(0xFF15161E, 9, 6, 2.2);
        dot(0xFFF4F5F9, 9, 6, 0.9);
    } else if (style == 7) {
        // Lâminas metálicas em leque, com um núcleo luminoso.
        for (let i = 0; i < 5; i++) {
            let angle = -0.8 + i * 0.36 + Math.sin(age * 0.06) * 0.05;
            let reach = 21 - i * 2;
            let dx = Math.cos(angle);
            let dy = Math.sin(angle);
            Solid.triangle(Solid.shade(0xFFB9BFCC, 1 - i * 0.09), dx * 3 - dy, dy * 3 + dx, 0.05 * i,
                    dx * reach, dy * reach, 0.05 * i, dx * 4 + dy * 1.6, dy * 4 - dx * 1.6, 0.05 * i);
            bone(color, dx * 5, dy * 5, dx * reach * 0.8, dy * reach * 0.8);
        }
        dot(color, 1.5, 0, 1.8);
    } else if (style == 8) {
        for (let i = 0; i < 6; i++) {
            let angle = -1.0 + i * 0.38;
            let bob = Math.sin(age * 0.1 + i) * 0.8;
            let from = 5 + i % 2 * 2;
            let to = 19 - i % 3 * 3;
            let dx = Math.cos(angle);
            let dy = Math.sin(angle);
            let middle = (from + to) / 2;
            let tone = Solid.alpha(Solid.shade(color, 0.8 + 0.1 * (i % 3)), 0.8);
            Solid.quad(tone, dx * from, dy * from + bob, 0, dx * middle - dy * 1.6, dy * middle + dx * 1.6 + bob,
                    0, dx * to, dy * to + bob, 0, dx * middle + dy * 1.6, dy * middle - dx * 1.6 + bob, 0);
        }
    } else {
        // Fênix: penas de fogo que oscilam do vermelho ao amarelo.
        for (let i = 0; i < 9; i++) {
            let x = i * 2.1;
            let y = -i * 1.1;
            let length = 8 + i * 1.2 + Math.sin(age * 0.25 + i) * 1.6;
            let root = Solid.blend(color, 0xFFE8482C, i / 9.0);
            Solid.quad(root, x, y, 0.02 * i, x + 2.4, y - 1, 0.02 * i, x + 3, y + length * 0.55, 0.02 * i,
                    x + 1, y + length * 0.6, 0.02 * i);
            Solid.triangle(Solid.alpha(0xFFFFC93C, 0.85), x + 1, y + length * 0.55, 0.02 * i, x + 3,
                    y + length * 0.5, 0.02 * i, x + 3.4, y + length, 0.02 * i);
        }
    }
}

/** Leque de triângulos a partir da raiz. */
function fan(color: number, rootX: number, rootY: number, layer: number, points: number[][]) {
    let z = layer * 0.1;
    for (let i = 0; i + 1 < points.length; i++) {
        Solid.triangle(Solid.shade(color, 1 - 0.05 * (i % 2)), rootX, rootY, z, points[i][0], points[i][1], z,
                points[i + 1][0], points[i + 1][1], z);
    }
}

/** Disco pequeno desenhado à frente das asas. */
function dot(color: number, x: number, y: number, radius: number) {
    for (let i = 0; i < 10; i++) {
        let a = Math.PI * 2 * i / 10;
        let b = Math.PI * 2 * (i + 1) / 10;
        Solid.triangle(color, x, y, 0.3 + radius * 0.02, x + Math.cos(a) * radius, y + Math.sin(a) * radius,
                0.3 + radius * 0.02, x + Math.cos(b) * radius, y + Math.sin(b) * radius, 0.3 + radius * 0.02);
    }
}

function bone(color: number, fromX: number, fromY: number, toX: number, toY: number) {
    let length = Math.max(0.001, Math.hypot(toX - fromX, toY - fromY));
    let offsetX = -(toY - fromY) / length * 0.5;
    let offsetY = (toX - fromX) / length * 0.5;
    Solid.quad(Solid.shade(color, 0.95), fromX + offsetX, fromY + offsetY, 0.15, toX, toY, 0.15, toX, toY, 0.15,
            fromX - offsetX, fromY - offsetY, 0.15);
}

function head(loadout: Loadout, age: number) {
    let color = loadout.color(Slot.HEAD);
    switch (loadout.item(Slot.HEAD)) {
        case 1:
            Solid.ring(color, -12 + Math.sin(age * 0.1) * 0.4, 4, 1, 28, 0);
            break;
        case 2:
            Solid.box(color, -4.4, -9.4, -4.4, 8.8, 1.6, 0.6);
            Solid.box(color, -4.4, -9.4, 3.8, 8.8, 1.6, 0.6);
            Solid.box(color, -4.4, -9.4, -3.8, 0.6, 1.6, 7.6);
            Solid.box(color, 3.8, -9.4, -3.8, 0.6, 1.6, 7.6);
            for (let x = -1; x <= 1; x++) {
                for (let z = -1; z <= 1; z++) {
                    if (x != 0 || z != 0) {
                        let px = x * 3.9;
                        let pz = z * 3.9;
                        Solid.box(color, px - 0.5, -11.8, pz - 0.5, 1, 2.4, 1);
                    }
                }
            }
            break;
        case 3:
            Solid.box(Solid.shade(color, 0.8), -6, -9.2, -6, 12, 0.7, 12);
            Solid.box(color, -3.6, -16, -3.6, 7.2, 6.8, 7.2);
            Solid.box(Solid.shade(color, 0.35), -3.75, -11, -3.75, 7.5, 1.5, 7.5);
            break;
        case 4:
            for (let side = -1; side <= 1; side += 2) {
                for (let i = 0; i < 4; i++) {
                    let width = 2 - i * 0.4;
                    Solid.box(Solid.shade(color, 1 - i * 0.1), side * (2.6 + i * 0.7) - width / 2,
                            -9.2 - i * 1.3, -2, width, 1.4, width);
                }
            }
            break;
        case 5:
            for (let side = -1; side <= 1; side += 2) {
                Solid.triangle(color, side * 1.2, -8.1, -1, side * 4.4, -8.1, -1, side * 3.9, -12, -1);
                Solid.triangle(0xFFF2A7B8, side * 2, -8.4, -1.05, side * 3.8, -8.4, -1.05, side * 3.6, -10.8,
                        -1.05);
            }
            break;
        case 6:
            Solid.box(color, -4.5, -9.8, -4.5, 9, 2.3, 9);
            Solid.box(Solid.shade(color, 0.75), -3.5, -8.1, -7.6, 7, 0.6, 3.2);
            Solid.box(Solid.shade(color, 1.3), -0.8, -10.4, -0.8, 1.6, 0.6, 1.6);
            break;
        case 7:
            Solid.box(0xFFF4F5F9, -4.6, -9.3, -4.6, 9.2, 1.7, 9.2);
            for (let i = 0; i < 4; i++) {
                let half = 3.7 - i * 0.8;
                Solid.box(Solid.shade(color, 1 - i * 0.05), -half + i * 0.9, -10.8 - i * 1.5, -half, half * 2, 1.6,
                        half * 2);
            }
            Solid.box(0xFFF4F5F9, 2.6, -15.6, -1.3, 2.6, 2.6, 2.6);
            break;
        case 8:
            Solid.box(Solid.shade(color, 0.75), -6.5, -9, -6.5, 13, 0.6, 13);
            for (let i = 0; i < 6; i++) {
                let half = 3.8 - i * 0.62;
                Solid.box(Solid.shade(color, 1 - i * 0.04), -half + i * i * 0.1, -10.6 - i * 1.6, -half, half * 2,
                        1.7, half * 2);
            }
            Solid.box(0xFFF5C84C, -3.9, -10.4, -3.9, 7.8, 1, 7.8);
            break;
        case 9:
            Solid.box(0xFF23252E, -4.6, -9.4, -0.8, 9.2, 0.9, 1.6);
            for (let side = -1; side <= 1; side += 2) {
                Solid.box(0xFF23252E, side * 4.6 - 0.35, -9.2, -0.8, 0.7, 4, 1.6);
                Solid.box(color, side * 4.9 - 0.7, -6, -1.9, 1.4, 3.8, 3.8);
            }
            Solid.box(0xFF23252E, -5.2, -2.6, -4.6, 0.5, 0.5, 3);
            Solid.box(color, -5.4, -2.9, -5.4, 0.9, 1.1, 1);
            break;
        case 10:
            for (let side = -1; side <= 1; side += 2) {
                let sway = Math.sin(age * 0.07 + side) * 0.35;
                Solid.box(color, side * 2.2 - 0.9, -12.5, -0.6, 1.8, 4.2, 1.2);
                Solid.box(color, side * 2.2 - 0.9 + sway, -16, -0.6, 1.8, 3.6, 1.2);
                Solid.box(0xFFF2A7B8, side * 2.2 - 0.4, -12, -0.75, 0.8, 3.4, 0.2);
                Solid.box(0xFFF2A7B8, side * 2.2 - 0.4 + sway, -15.2, -0.75, 0.8, 2.8, 0.2);
            }
            break;
        case 11:
            for (let side = -1; side <= 1; side += 2) {
                Solid.triangle(color, 2.4, -8.6, -2.6, 2.4 + side * 3.2, -11, -2.6, 2.4 + side * 3.2, -7.8, -2.6);
            }
            Solid.box(Solid.shade(color, 0.7), 1.7, -9.4, -3.1, 1.4, 1.4, 1);
            break;
        case 12:
            for (let i = 0; i < 12; i++) {
                let angle = Math.PI * 2 * i / 12;
                let petal = i % 3 == 0 ? 0xFFF4F5F9 : i % 3 == 1 ? color : Solid.shade(color, 0.65);
                Solid.box(petal, Math.cos(angle) * 4.5 - 0.8, -8.9, Math.sin(angle) * 4.5 - 0.8, 1.6, 1.4, 1.6);
            }
            Solid.ring(0xFF3E7C4A, -7.8, 4.4, 0.6, 28, 0);
            break;
        case 13:
            for (let side = -1; side <= 1; side += 2) {
                let bob = Math.sin(age * 0.18 + side * 1.5) * 0.7;
                for (let i = 0; i < 4; i++) {
                    Solid.box(0xFF3A3D49, side * (1.6 + i * 0.35 + bob * i * 0.18) - 0.2, -9 - i, -0.2, 0.4, 1.1,
                            0.4);
                }
                Solid.box(color, side * 3.1 + bob * 0.7 - 0.9, -13.9, -0.9, 1.8, 1.8, 1.8);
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
