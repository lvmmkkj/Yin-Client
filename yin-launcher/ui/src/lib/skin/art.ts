// Gerado a partir de Art.java e Pano.java do client (versões novas): o mesmo desenho do jogo.
// Origem no pescoço, y para baixo, costas em +z; medidas em pixels do modelo.
import { Slot, type Loadout } from "./catalog";
import { Recorder, Solid } from "./recorder";
import { auraExtra, bodyExtra, faceExtra, headExtra, wingExtra } from "./extras";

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
        case 18:
            return column % 3 == 1 && row % 3 == 1 ? detail : base;
        case 19:
            return row % 4 == 0 || (column + Math.floor(row / 4) % 2 * 2) % 5 == 0 ? Solid.shade(base, 0.45) : base;
        case 20:
            return floorMod(column - row, 6) < 3 ? detail : base;
        case 21:
            return Math.hypot(column - 4.5, row - 7) < 4.4 && Math.hypot(column - 6.5, row - 5.5) >= 3.4
                    ? detail : Solid.shade(base, 0.25);
        case 22: {
            let drop = (row - age * 0.25 + column * 5.3) % 8;
            return Solid.shade(base, 0.15 + (drop + 8) % 8 / 8);
        }
        case 23:
            return row == 9 ? detail : row > 9 ? Solid.shade(base, 0.35) : Solid.blend(0xFF14151C, base, row / 9);
        case 24: {
            let cloud = Math.sin(column * 0.7 + age * 0.05) + Math.sin(row * 0.45 - age * 0.04);
            return (column * 37 + row * 91) % 23 == 0 ? 0xFFFFFFFF
                    : Solid.blend(0xFF1B1040, base, 0.5 + cloud / 4);
        }
        case 25: {
            let shine = floorMod(column + row - Math.trunc(age * 0.35), 22) < 3;
            return shine ? 0xFFFFF8DC : Solid.blend(0xFFB8860B, 0xFFFFD700, 1 - row / ROWS);
        }
        case 26: {
            let facet = (Math.floor((column + row) / 3) + Math.floor(floorMod(column - row, 16) / 3)) % 4;
            let glint = (column * 7 + row * 13 + Math.trunc(age * 0.15)) % 29 == 0;
            return glint ? 0xFFFFFFFF : Solid.blend(0xFF4CC9F0, 0xFFE0FBFF, facet / 3);
        }
        case 27: {
            let edge = column == 0 || column == COLUMNS - 1 || row == 0 || row == ROWS - 1
                    || column + row == 12 || column - row == -3;
            return edge ? Solid.hue(((column + row) / 26 + age * 0.01) % 1) : 0xFF0D0E14;
        }
        case 28:
            return (column + row) % 4 == 0 || floorMod(column - row, 4) == 0 ? detail : base;
        case 29: {
            let scale = Math.hypot((column + Math.floor(row / 4) % 2 * 2) % 4 - 1.5, row % 4);
            return scale > 1.7 && scale < 3 ? Solid.shade(base, 0.45) : base;
        }
        case 30: {
            let spot = Math.sin(column * 1.3 + row * 0.4) + Math.sin(row * 0.9 - column * 0.6);
            return spot > 0.6 ? Solid.shade(base, 0.4) : spot < -0.6 ? Solid.blend(base, detail, 0.35) : base;
        }
        case 31:
            if (row >= 13) {
                return row == 13 ? 0xFFF2F3F7 : 0xFF2F8A4A;
            }
            return column % 3 == 1 && row % 4 == 2 ? 0xFF14151C : 0xFFE5484D;
        case 32:
            return floorMod(Math.floor(row + Math.sin(column * 0.9) * 2), 4) < 2 ? 0xFF14151C : 0xFFF2F3F7;
        case 33: {
            let swell = row + Math.sin(column * 0.7 + age * 0.1) * 1.6;
            return floorMod(Math.floor(swell), 4) == 0 ? 0xFFE0FBFF
                    : Solid.blend(base, 0xFF06213F, (swell / ROWS));
        }
        case 34: {
            let heat = (Math.sin(column * 0.8 + age * 0.06) + Math.sin(row * 0.6 - age * 0.09)
                    + Math.sin((column + row) * 0.5));
            return heat > 0.8 ? 0xFFFFE27A : heat > -0.4 ? 0xFFF0631F : 0xFF3A0D08;
        }
        case 35: {
            let scan = floorMod(row - Math.trunc(age * 0.3), 5) == 0;
            let tone = Solid.hue((column / 20.0 + age * 0.008));
            return scan ? 0xFFFFFFFF : Solid.shade(tone, (column + row) % 2 == 0 ? 1.0 : 0.7);
        }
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
// Um pouco à frente da camada de cabelo da skin, que cobriria o item.
            sink.translate(0, -loadout.faceLift * 0.0625, -0.015625);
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
    // Com item nas costas, a capa sai dos ombros por cima dele e cai por trás.
    let over = loadout.backDepth() - 2;
    if (over > 0) {
        Solid.quad(Solid.shade(loadout.color(Slot.CAPE), 0.85), -5, 0, 0, 5, 0, 0, 5, 0, over, -5, 0, over);
        sink.translate(0, 0, over * 0.0625);
    }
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

const ANJO = [
        "...........cccc...",
        "........cccccccc..",
        "......ccccccccccc.",
        "....cccccaaaacccc.",
        "...cccaaaaaaaaaac.",
        "..ccaaabaaabaaaaaa",
        ".ccaabaaabaaabaaba",
        "ccaabaabaabaabaaba",
        "caabaabaabaabaa.ba",
        ".abaabaabaab.ab...",
        ".abaabaab.ab......",
        "..baab.ab.........",
        "..bab.............",
        "...b..............",
];

const DRAGAO = [
        "......w...........",
        "......cc..........",
        "......cccccc......",
        ".....ccaaaacccccc.",
        "....ccaacaaaaaaccc",
        "...ccaaacaacaaaaac",
        "..ccaaaacaaacaaaaa",
        "ccccaaaacaaaacaaaa",
        "ccaaaaaacaaaaacaaa",
        ".aaaaaaacaaaaaaca.",
        ".aaaaaa.caaaa.aac.",
        ".aaa.aa.caa.......",
        "..a...a..c........",
];

const ENERGIA = [
        "............a.....",
        "..........aaw.....",
        "........aawa......",
        "......aawa....aaw.",
        "....aawa..aaawa...",
        "...awa.aaawaa.....",
        "..awaaawaa..aaaaw.",
        "awwwwwwwwwwwwwwa..",
        "..awaaawaa..aaaa..",
        "...awa.aaawaa.....",
        "....aawa..aaawa...",
        "......aawa........",
        "........aaw.......",
];

const FADA = [
        "...........cccc...",
        ".........ccaaaac..",
        ".......ccaaaawac..",
        ".....ccaaacaaaac..",
        "...ccaaacaaaaac...",
        "..caaacaaaaacc....",
        ".caacaaaaccc......",
        "cccccccccc........",
        ".caacaaac.........",
        "..caaacaac........",
        "..caaaacaac.......",
        "...caaaacac.......",
        "....caawacc.......",
        ".....cccc.........",
];

const MORCEGO = [
        "....a.............",
        "....aa............",
        "...abbaaaaaaa.....",
        "...abbbbabbbbaaaa.",
        "..abbbbbabbbbbbbaa",
        ".abbbbbbabbbbabbbb",
        "aabbbbbbabbbbbabb.",
        "aabbbbbbbabbbbbbb.",
        ".bbb.bbbbab.bbbbb.",
        ".b....bb.bb...bb..",
        "......b...b....b..",
];

const BORBOLETA = [
        "..........kkkkk...",
        "........kkaaaaak..",
        "......kkaaakkaaak.",
        "....kkaaaakwwkaak.",
        "...kaaccaaakkaaak.",
        "..kacccccaaaaaak..",
        ".kaccaaaaaaakkk...",
        "kkkkkkkkkkkk......",
        ".kaccaaaak........",
        "..kacaaaaak.......",
        "..kaaakkaaak......",
        "...kaakwkaak......",
        "....kaakaakk......",
        ".....kkkkk........",
];

const MECANICA = [
        "................mm",
        "..............mmn.",
        "............mman..",
        "..........mman....",
        "........mman..mmmm",
        "......mman.mmaann.",
        "...nnmmnmmaann....",
        "..nwaammaaaaaammmm",
        "..naammnnaannnnnn.",
        "...nnnmmaann......",
        "......mnnmmaam....",
        ".........nnnmaam..",
        "............nnnn..",
];

const CRISTAL = [
        "..............c...",
        "............cca...",
        "...........caa....",
        "......c....aa.....",
        "......ca......ccc.",
        ".......aa...ccwaa.",
        "...c....a..caaa...",
        "ccaa..............",
        "...aa...ccccwaaaa.",
        ".........aaaaa....",
        "......c...........",
        "......aca...cc....",
        ".......aa....caa..",
        ".........a.....a..",
];

const FENIX = [
        "...........yyyy...",
        "........yyyaaaayy.",
        "......yyaaaaaaaay.",
        "....yyaaaooaaaooa.",
        "...yaaooaooooaoooo",
        "..yaoooorooorooorr",
        ".yaooroorrorrorrrr",
        "yaorrorrorrorrorry",
        "aorrorrorrorry.ry.",
        ".orrorrorry..y...y",
        ".rryrryry.y.......",
        "..ry.ry...........",
        "..y..y............",
];

function wing(loadout: Loadout, age: number) {
    if (wingExtra(loadout.item(Slot.WINGS), loadout.color(Slot.WINGS), age)) {
        return;
    }
    if (!loadout.pixel(Slot.WINGS)) {
        wingReal(loadout, age);
        return;
    }
    let color = loadout.color(Slot.WINGS);
    switch (loadout.item(Slot.WINGS)) {
        case 1:
            sprite(ANJO, color, 1.0, 0);
            break;
        case 2:
            sprite(DRAGAO, color, 1.0, 0);
            break;
        case 3:
            sprite(ENERGIA, color, 0.8, age);
            break;
        case 4:
            sprite(FADA, color, 0.55, 0);
            break;
        case 5:
            sprite(MORCEGO, Solid.shade(color, 0.72), 1.0, 0);
            break;
        case 6:
            sprite(BORBOLETA, color, 1.0, 0);
            break;
        case 7:
            sprite(MECANICA, color, 1.0, 0);
            break;
        case 8:
            sprite(CRISTAL, color, 0.85, 0);
            break;
        default:
            sprite(FENIX, color, 1.0, 0);
            break;
    }
}

/**
 * Asa em blocos com espessura, como um item na mão: as duas faces e só as bordas expostas.
 *
 * @param opacity transparência das cores principais
 * @param pulse relógio do brilho que corre pela asa; zero deixa parada
 */
function sprite(art: string[], color: number, opacity: number, pulse: number) {
    let size = 1.25;
    for (let row = 0; row < art.length; row++) {
        for (let column = 0; column < 18; column++) {
            if (!filled(art, column, row)) {
                continue;
            }
            const key = art[row].charAt(column);
            // Pequena variação de tom por bloco, como nas texturas do jogo.
            let tone = Solid.shade(pixel(key, color), (0.95 + ((column * 7 + row * 13) % 3) * 0.05));
            if (key == 'a' || key == 'b') {
                tone = Solid.alpha(tone, opacity);
            }
            if (pulse > 0) {
                tone = Solid.alpha(tone, (0.72 + 0.28 * Math.sin(pulse * 0.2 - column * 0.45)));
            }
            let x = column * size;
            let y = (row - 7) * size;
            let x2 = x + size;
            let y2 = y + size;
            Solid.quad(tone, x, y, 0.5, x2, y, 0.5, x2, y2, 0.5, x, y2, 0.5);
            Solid.quad(tone, x, y, -0.5, x2, y, -0.5, x2, y2, -0.5, x, y2, -0.5);
            if (!filled(art, column, row - 1)) {
                Solid.quad(Solid.shade(tone, 1.12), x, y, -0.5, x2, y, -0.5, x2, y, 0.5, x, y, 0.5);
            }
            if (!filled(art, column, row + 1)) {
                Solid.quad(Solid.shade(tone, 0.6), x, y2, -0.5, x2, y2, -0.5, x2, y2, 0.5, x, y2, 0.5);
            }
            if (!filled(art, column - 1, row)) {
                Solid.quad(Solid.shade(tone, 0.75), x, y, -0.5, x, y, 0.5, x, y2, 0.5, x, y2, -0.5);
            }
            if (!filled(art, column + 1, row)) {
                Solid.quad(Solid.shade(tone, 0.75), x2, y, -0.5, x2, y, 0.5, x2, y2, 0.5, x2, y2, -0.5);
            }
        }
    }
}

function filled(art: string[], column: number, row: number) {
    return row >= 0 && row < art.length && column >= 0 && column < 18 && art[row].charAt(column) != '.';
}

function pixel(key: string, color: number) {
    switch (key) {
        case 'b':
            return Solid.shade(color, 0.72);
        case 'c':
            return Solid.blend(color, 0xFFFFFFFF, 0.35);
        case 'k':
            return 0xFF1B1C27;
        case 'w':
            return 0xFFF7F8FC;
        case 'm':
            return 0xFFD3D8E4;
        case 'n':
            return 0xFF7C8398;
        case 'y':
            return 0xFFFFC93C;
        case 'o':
            return Solid.blend(color, 0xFFF58A27, 0.6);
        case 'r':
            return Solid.blend(color, 0xFFE8362C, 0.72);
        default:
            return color;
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

function head(loadout: Loadout, age: number) {
    if (headExtra(loadout.item(Slot.HEAD), loadout.color(Slot.HEAD), age)) {
        return;
    }
    if (loadout.pixel(Slot.HEAD)) {
        headBlocks(loadout, age);
        return;
    }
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
        case 2:
            crown(color);
            break;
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

// ==== Estilo Realista (volumes arredondados) e acessórios do estilo Pixel ====

/** Haste entre dois pontos quaisquer, afinando de ra para rb; com 4 lados, é uma barra quadrada. */
function rod(color: number, sides: number, ax: number, ay: number, az: number, bx: number, by: number, bz: number, ra: number, rb: number) {
    let dx = bx - ax;
    let dy = by - ay;
    let dz = bz - az;
    let length = Math.max(0.001, Math.sqrt(dx * dx + dy * dy + dz * dz));
    dx /= length;
    dy /= length;
    dz /= length;
    let flat = Math.abs(dz) > 0.9;
    let ux = flat ? 0 : dy;
    let uy = flat ? dz : -dx;
    let uz = flat ? -dy : 0;
    let norm = Math.max(0.001, Math.sqrt(ux * ux + uy * uy + uz * uz));
    ux /= norm;
    uy /= norm;
    uz /= norm;
    let vx = dy * uz - dz * uy;
    let vy = dz * ux - dx * uz;
    let vz = dx * uy - dy * ux;
    for (let i = 0; i < sides; i++) {
        let a = Math.PI * 2 * i / sides;
        let b = Math.PI * 2 * (i + 1) / sides;
        let ca = Math.cos(a);
        let sa = Math.sin(a);
        let cb = Math.cos(b);
        let sb = Math.sin(b);
        let tone = Solid.shade(color, (0.86 + 0.2 * Math.cos((a + b) / 2 - 0.8)));
        Solid.quad(tone, ax + (ux * ca + vx * sa) * ra, ay + (uy * ca + vy * sa) * ra, az + (uz * ca + vz * sa) * ra,
                ax + (ux * cb + vx * sb) * ra, ay + (uy * cb + vy * sb) * ra, az + (uz * cb + vz * sb) * ra,
                bx + (ux * cb + vx * sb) * rb, by + (uy * cb + vy * sb) * rb, bz + (uz * cb + vz * sb) * rb,
                bx + (ux * ca + vx * sa) * rb, by + (uy * ca + vy * sa) * rb, bz + (uz * ca + vz * sa) * rb);
    }
}

/** Pedra facetada: um octaedro, com a ponta de cima na altura dada. */
function gem(color: number, x: number, y: number, z: number, r: number, up: number) {
    for (let i = 0; i < 4; i++) {
        let a = Math.PI / 2 * i;
        let b = Math.PI / 2 * (i + 1);
        let light = (0.92 + 0.2 * Math.cos(a - 3.6));
        Solid.triangle(Solid.shade(color, light * 1.08), x, y - up, z, x + Math.cos(a) * r, y, z + Math.sin(a) * r,
                x + Math.cos(b) * r, y, z + Math.sin(b) * r);
        Solid.triangle(Solid.shade(color, light * 0.8), x, y + r, z, x + Math.cos(a) * r, y, z + Math.sin(a) * r,
                x + Math.cos(b) * r, y, z + Math.sin(b) * r);
    }
}

/** Pena grossa de ponta arredondada, como as orelhas e os laços: uma placa com espessura. */
function plume(color: number, bx: number, by: number, tx: number, ty: number, width: number, half: number) {
    let dx = tx - bx;
    let dy = ty - by;
    let length = Math.max(0.001, Math.hypot(dx, dy));
    let nx = -dy / length * width / 2;
    let ny = dx / length * width / 2;
    prism(color, [bx + nx * 0.7, by + ny * 0.7, bx + dx * 0.7 + nx, by + dy * 0.7 + ny,
            bx + dx * 0.9 + nx * 0.65, by + dy * 0.9 + ny * 0.65, tx, ty,
            bx + dx * 0.9 - nx * 0.65, by + dy * 0.9 - ny * 0.65, bx + dx * 0.7 - nx, by + dy * 0.7 - ny,
            bx - nx * 0.7, by - ny * 0.7], half, -half);
}

/** O braço da asa: três barras do ombro até a ponta. */
function arm(color: number, ex: number, ey: number, wx: number, wy: number, tx: number, ty: number, radius: number) {
    rod(color, 4, 0.2, 0, 0, ex, ey, 0, radius, radius * 0.9);
    rod(color, 4, ex, ey, 0, wx, wy, 0, radius * 0.9, radius * 0.75);
    rod(color, 4, wx, wy, 0, tx, ty, 0, radius * 0.75, radius * 0.4);
}

/** Asa de penas: uma fileira comprida, uma curta por cima e o braço. */
function bird(color: number, tip: number) {
    for (let i = 0; i < 7; i++) {
        let t = i / 6.0;
        let bx = 2 + t * 17;
        let by = bez(-2, -11.5, -7, t);
        let tx = bez(2, 17, 23, t);
        let ty = bez(7.5, 14, -1.5, t);
        plume(Solid.shade(color, i % 2 == 0 ? 0.9 : 0.82), bx, by, tx, ty, 4.2, 0.3 + i * 0.025);
        plume(tip, bx + (tx - bx) * 0.62, by + (ty - by) * 0.62, tx, ty, 3.1, 0.36 + i * 0.025);
    }
    for (let i = 0; i < 6; i++) {
        let t = i / 5.0;
        let bx = 1.5 + t * 16;
        let by = bez(-1.5, -12, -7.8, t);
        plume(color, bx, by, bx + 1 + t * 1.5, by + 6.8 - t * 1.8, 4, 0.65 + i * 0.025);
    }
    arm(Solid.blend(color, 0xFFFFFFFF, 0.3), 6, -7.5, 14, -10, 21, -7, 1.25);
}

/** Um gomo de couro entre o punho e dois dedos, com a borda recortada. */
function web(color: number, cx: number, cy: number, ax: number, ay: number, bx: number, by: number, sag: number) {
    let mx = (ax + bx) / 2 + (cx - (ax + bx) / 2) * sag;
    let my = (ay + by) / 2 + (cy - (ay + by) / 2) * sag;
    Solid.triangle(color, cx, cy, 0, ax, ay, 0, mx, my, 0);
    Solid.triangle(Solid.shade(color, 0.86), cx, cy, 0, mx, my, 0, bx, by, 0);
}

/** Asa de dragão ou de morcego: poucos gomos e ossos grossos. */
function leather(skin: number, bones: number, claw: number, wx: number, wy: number, sag: number) {
    web(skin, wx, wy, 22.5, -6.5, 20.5, 4, sag);
    web(skin, wx, wy, 20.5, 4, 13, 10.5, sag);
    web(skin, wx, wy, 13, 10.5, 3, 8, sag);
    web(Solid.shade(skin, 0.92), wx, wy, 3, 8, 0.3, 0, 0.1);
    arm(bones, 5.5, -6.5, wx, wy, 22.5, -6.5, 1.15);
    rod(bones, 4, wx, wy, 0, 20.5, 4, 0, 0.6, 0.3);
    rod(bones, 4, wx, wy, 0, 13, 10.5, 0, 0.6, 0.3);
    rod(bones, 4, wx, wy, 0, 3, 8, 0, 0.55, 0.3);
    gem(claw, wx, wy - 0.6, 0, 1, 2.8);
}

function fairy(color: number) {
    let rim = Solid.alpha(Solid.blend(color, 0xFFFFFFFF, 0.55), 0.95);
    let upper = [0.6, -0.5, 5, -7.5, 12, -10.5, 20, -10, 20.5, -5.5, 16, -1.5, 8, 0.5];
    let lower = [0.6, 1, 8, 1.5, 13.5, 5, 13, 10, 8.5, 11.5, 3.5, 7.5];
    shape(Solid.alpha(color, 0.5), upper, 0);
    shape(Solid.alpha(color, 0.4), lower, 0);
    loop(rim, upper, 0, 0.4);
    loop(rim, lower, 0, 0.4);
    gem(0xFFF7F8FC, 16, -6.5, 0.4, 0.9, 0.9);
    gem(0xFFF7F8FC, 9.5, 7, 0.4, 0.7, 0.7);
}

function butterfly(color: number) {
    let dark = 0xFF2A2733;
    prism(dark, [0.5, -0.5, 4, -8, 12, -11, 21, -10.5, 22, -5, 17, 0, 8, 0.8], 0.35, -0.35);
    prism(dark, [0.5, 1, 9, 1, 15.5, 4.5, 14.5, 10.5, 9, 12.5, 3, 8], 0.32, -0.32);
    prism(color, [3, -2, 6, -7, 12.5, -9, 19, -8.8, 19.8, -5, 16, -1.8, 9, -1], 0.5, -0.5);
    prism(Solid.blend(color, 0xFFFFE27A, 0.5), [3, 2.4, 9, 2.8, 13, 5.4, 12.4, 9, 9, 10.4, 5, 7.2],
            0.48, -0.48);
    Solid.box(0xFFF7F8FC, 18.6, -8, -0.6, 1.4, 1.4, 1.2);
    Solid.box(0xFFF7F8FC, 19.4, -5.4, -0.6, 1.1, 1.1, 1.2);
    Solid.box(0xFFF7F8FC, 12.6, 9.4, -0.6, 1.1, 1.1, 1.2);
}

function energy(color: number, age: number) {
    let core = Solid.blend(color, 0xFFFFFFFF, 0.45);
    for (let i = 0; i < 5; i++) {
        let t = i / 4.0;
        let pulse = 0.82 + 0.18 * Math.sin(age * 0.2 - i * 0.8);
        let tx = bez(21, 25, 9, t);
        let ty = bez(-10.5, 3, 12, t);
        plume(Solid.alpha(color, (0.4 * pulse)), 1, -1 + t * 2, tx, ty, 4.6 - t, 0.2 + i * 0.02);
        plume(Solid.alpha(core, pulse), 2, -1 + t * 2, tx * 0.9, ty * 0.9, 2 - t * 0.4, 0.4 + i * 0.02);
    }
    gem(core, 1, -0.4, 0.6, 1.5, 1.5);
}

function mechanical(color: number) {
    let steel = 0xFFC9CFDC;
    for (let i = 0; i < 5; i++) {
        let t = i / 4.0;
        let bx = 4 + t * 15;
        let by = bez(-6, -11, -7.5, t);
        let tx = 4.5 + t * 17.5;
        let ty = bez(9, 12, -0.5, t);
        let half = 0.35 + i * 0.025;
        prism(i % 2 == 0 ? steel : Solid.shade(steel, 0.85), [bx - 1.6, by, bx + 1.6, by, tx + 1.5,
                ty - 2.5, tx, ty, tx - 1.5, ty - 1], half, -half);
        stroke(color, bx, by + 2, tx - 0.1, ty - 3, 1, 0.8, half + 0.08);
        stroke(color, bx, by + 2, tx - 0.1, ty - 3, 1, 0.8, -half - 0.08);
    }
    arm(0xFF6C7388, 6.5, -8, 13, -9.8, 20, -7.5, 1.2);
    Solid.box(color, -0.4, -1.2, -1.4, 2.6, 2.6, 2.8);
    Solid.box(color, 5.4, -9, -1.3, 2.2, 2.2, 2.6);
}

/** Lasca de cristal: duas pirâmides unidas por um losango. */
function shard(color: number, bx: number, by: number, tx: number, ty: number, width: number) {
    let dx = tx - bx;
    let dy = ty - by;
    let length = Math.max(0.001, Math.hypot(dx, dy));
    let nx = -dy / length * width / 2;
    let ny = dx / length * width / 2;
    let mx = bx + dx * 0.35;
    let my = by + dy * 0.35;
    for (let face = -1; face <= 1; face += 2) {
        let mz = face * width * 0.3;
        Solid.triangle(Solid.shade(color, 1.2), tx, ty, 0, mx + nx, my + ny, 0, mx, my, mz);
        Solid.triangle(Solid.shade(color, 0.88), tx, ty, 0, mx - nx, my - ny, 0, mx, my, mz);
        Solid.triangle(Solid.shade(color, 1.0), bx, by, 0, mx + nx, my + ny, 0, mx, my, mz);
        Solid.triangle(Solid.shade(color, 0.7), bx, by, 0, mx - nx, my - ny, 0, mx, my, mz);
    }
}

function crystal(color: number) {
    let glass = Solid.alpha(color, 0.9);
    let pale = Solid.alpha(Solid.blend(color, 0xFFFFFFFF, 0.4), 0.9);
    shard(pale, 3, -2.5, 22.5, -10, 5);
    shard(glass, 3.5, -1, 22, 0.5, 4.6);
    shard(pale, 3, 0.5, 16.5, 8.5, 4.2);
    shard(glass, 2, 1.5, 8, 12, 3.6);
    shard(glass, 1.5, -3, 11, -11, 3.4);
}

function wingReal(loadout: Loadout, age: number) {
    let color = loadout.color(Slot.WINGS);
    switch (loadout.item(Slot.WINGS)) {
        case 1:
            bird(color, Solid.blend(color, 0xFFFFFFFF, 0.2));
            break;
        case 2:
            leather(color, Solid.shade(color, 0.6), 0xFFF1E9D6, 11, -8.5, 0.28);
            break;
        case 3:
            energy(color, age);
            break;
        case 4:
            fairy(color);
            break;
        case 5:
            leather(Solid.shade(color, 0.58), Solid.shade(color, 0.36), Solid.shade(color, 0.85), 9, -7.5, 0.4);
            break;
        case 6:
            butterfly(color);
            break;
        case 7:
            mechanical(color);
            break;
        case 8:
            crystal(color);
            break;
        default:
            bird(Solid.blend(color, 0xFFE8362C, 0.45), Solid.blend(color, 0xFFFFD23C, 0.8));
            break;
    }
}

/** Coroa lisa: quatro paredes com o topo em arcos, rentes à cabeça. */
function crown(color: number) {
    for (let wall = 0; wall < 4; wall++) {
        let light = wall == 0 ? 1.0 : wall == 2 ? 0.86 : 0.76;
        let sign = wall < 2 ? -1 : 1;
        let along = wall % 2 == 0;
        for (let i = 0; i < 12; i++) {
            let u = -4.6 + i * 9.2 / 12;
            let v = u + 9.2 / 12;
            let top = -9.1 - 2.5 * Math.pow(Math.abs(Math.cos(u * Math.PI / 4.6)), 4);
            let next = -9.1 - 2.5 * Math.pow(Math.abs(Math.cos(v * Math.PI / 4.6)), 4);
            let tone = Solid.shade(color, light * (0.94 + 0.1 * Math.sin(i * 0.8)));
            let d = sign * 4.55;
            if (along) {
                Solid.quad(tone, u, top, d, v, next, d, v, -7.7, d, u, -7.7, d);
                rod(Solid.blend(color, 0xFFFFFFFF, 0.5), 4, u, top, d, v, next, d, 0.2, 0.2);
            } else {
                Solid.quad(tone, d, top, u, d, next, v, d, -7.7, v, d, -7.7, u);
                rod(Solid.blend(color, 0xFFFFFFFF, 0.5), 4, d, top, u, d, next, v, 0.2, 0.2);
            }
        }
    }
    for (let x = -1; x <= 1; x++) {
        for (let z = -1; z <= 1; z++) {
            if (x != 0 || z != 0) {
                gem(Solid.blend(color, 0xFFFFFFFF, 0.35), x * 4.55, -11.9, z * 4.55, 0.6, 0.7);
            }
        }
    }
    for (let side = -1; side <= 1; side += 2) {
        rod(Solid.shade(color, 0.7), 5, -4.6, -7.8, side * 4.6, 4.6, -7.8, side * 4.6, 0.3, 0.3);
        rod(Solid.shade(color, 0.7), 5, side * 4.6, -7.8, -4.6, side * 4.6, -7.8, 4.6, 0.3, 0.3);
        gem(0xFF4C8DF0, side * 2.4, -8.7, -4.7, 0.55, 0.7);
    }
    gem(0xFFE0455A, 0, -9.1, -4.75, 0.8, 1);
}

/** Contorno fechado {x, y...} feito de haste, para armações. */
function loop(color: number, p: number[], z: number, radius: number) {
    let n = p.length / 2;
    for (let i = 0; i < n; i++) {
        let j = (i + 1) % n;
        rod(color, 5, p[i * 2], p[i * 2 + 1], z, p[j * 2], p[j * 2 + 1], z, radius, radius);
    }
}

/** Elipse (power 1) ou retângulo arredondado (power menor) em 16 pontos. */
function oval(cx: number, cy: number, rx: number, ry: number, power: number) {
    let p = new Array<number>(32);
    for (let i = 0; i < 16; i++) {
        let a = Math.PI * 2 * (i + 0.5) / 16;
        p[i * 2] = cx + Math.sign(Math.cos(a)) * Math.pow(Math.abs(Math.cos(a)), power) * rx;
        p[i * 2 + 1] = cy + Math.sign(Math.sin(a)) * Math.pow(Math.abs(Math.sin(a)), power) * ry;
    }
    return p;
}

function faceReal(loadout: Loadout, age: number) {
    let color = loadout.color(Slot.FACE);
    switch (loadout.item(Slot.FACE)) {
        case 2:
            thugLife(color);
            break;
        case 1: {
            for (let side = -1; side <= 1; side += 2) {
                let lens = oval(side * 2.1, -4.1, 1.65, 1.25, 1);
                shape(0x48A9D8FF, lens, -4.42);
                loop(color, lens, -4.5, 0.22);
                stroke(0x70FFFFFF, side * 2.1 - 1, -4.2, side * 2.1 - 0.2, -4.9, 0.3, 0.2, -4.52);
                rod(color, 5, side * 3.7, -4.5, -4.5, side * 4.35, -4.7, -4.1, 0.2, 0.2);
                rod(color, 5, side * 4.35, -4.7, -4.1, side * 4.35, -4.5, 0, 0.2, 0.2);
                rod(color, 5, side * 4.35, -4.5, 0, side * 4.25, -3.4, 0.9, 0.2, 0.14);
            }
            rod(color, 5, -0.55, -4.4, -4.55, 0, -4.9, -4.65, 0.18, 0.18);
            rod(color, 5, 0, -4.9, -4.65, 0.55, -4.4, -4.55, 0.18, 0.18);
            break;
        }
        case 3: {
            let scan = Math.sin(age * 0.15) * 3.6;
            for (let i = 0; i < 12; i++) {
                let x = -4.5 + i * 0.75;
                let next = x + 0.75;
                let z = -5.1 + x * x * 0.03;
                let nz = -5.1 + next * next * 0.03;
                let shine = Math.max(0, 1 - Math.abs(x + 0.4 - scan) / 1.4);
                let tone = Solid.blend(Solid.alpha(color, 0.7), 0xFFFFFFFF, shine);
                Solid.quad(Solid.shade(tone, 1.15), x, -5.4, z + 0.25, next, -5.4, nz + 0.25, next, -4.3, nz, x, -4.3, z);
                Solid.quad(Solid.shade(tone, 0.85), x, -4.3, z, next, -4.3, nz, next, -3.1, nz + 0.25, x, -3.1, z + 0.25);
                rod(Solid.shade(color, 0.55), 4, x, -5.4, z + 0.25, next, -5.4, nz + 0.25, 0.22, 0.22);
                rod(Solid.shade(color, 0.55), 4, x, -3.1, z + 0.25, next, -3.1, nz + 0.25, 0.18, 0.18);
            }
            for (let side = -1; side <= 1; side += 2) {
                rod(Solid.shade(color, 0.45), 6, side * 4.5, -4.3, -4.3, side * 4.4, -4.3, -0.4, 0.4, 0.3);
                gem(Solid.blend(color, 0xFFFFFFFF, 0.4), side * 4.75, -4.3, -4.1, 0.5, 0.5);
            }
            break;
        }
        case 4: {
            for (let i = 0; i < 10; i++) {
                let x = -4.25 + i * 0.85;
                let next = x + 0.85;
                let z = -5.15 + x * x * 0.045;
                let nz = -5.15 + next * next * 0.045;
                for (let fold = 0; fold < 3; fold++) {
                    let y = -3.1 + fold * 1.05;
                    let low = y + 1.05;
                    Solid.quad(Solid.shade(color, (1.14 - fold * 0.13)), x, y, z + 0.3, next, y, nz + 0.3, next,
                            low, nz, x, low, z);
                }
            }
            for (let side = -1; side <= 1; side += 2) {
                rod(Solid.shade(color, 1.4), 4, side * 4.2, -2.8, -4.2, side * 4.3, -4, 0.2, 0.14, 0.14);
                rod(Solid.shade(color, 1.4), 4, side * 4.2, -0.2, -4.2, side * 4.3, -3, 0.2, 0.14, 0.14);
            }
            break;
        }
        case 5: {
            let glass = oval(2.1, -4.1, 1.5, 1.5, 1);
            shape(0x48A9D8FF, glass, -4.42);
            loop(color, glass, -4.5, 0.28);
            stroke(0x80FFFFFF, 1.1, -4.1, 2, -5.1, 0.35, 0.2, -4.52);
            for (let i = 0; i < 9; i++) {
                let t = i / 8.0;
                gem(color, bez(3.5, 3.4, 4.4, t), bez(-3.6, 0.4, -0.4, t), -4.45, 0.22, 0.22);
            }
            break;
        }
        case 6:
            for (let side = -1; side <= 1; side += 2) {
                for (let i = 0; i < 8; i++) {
                    let t = i / 8.0;
                    let u = (i + 1) / 8.0;
                    rod(Solid.shade(color, (1.1 - t * 0.2)), 7, side * bez(0, 2.6, 3.3, t),
                            bez(-2.35, -1, -3.3, t), -4.4, side * bez(0, 2.6, 3.3, u), bez(-2.35, -1, -3.3, u),
                            -4.4, 0.68 - t * 0.55, 0.68 - u * 0.55);
                }
            }
            break;
        default:
            break;
    }
}

/** Placa de cantos arredondados com espessura. */
function pad(color: number, cx: number, cy: number, halfW: number, halfH: number, z0: number, z1: number) {
    prism(color, oval(cx, cy, halfW, halfH, 0.45), z0, z1);
}

function katana(color: number) {
    let c = Math.cos(0.663);
    let s = Math.sin(0.663);
    for (let i = 0; i < 14; i++) {
        let b = -3.6 + i;
        let n = b + 1;
        let bend = i * i * 0.006;
        let next = (i + 1) * (i + 1) * 0.006;
        let half = i == 13 ? 0 : 0.6;
        let ax = -b * s + bend * c;
        let ay = 6 + b * c + bend * s;
        let bx = -n * s + next * c;
        let by = 6 + n * c + next * s;
        Solid.quad(0xFFF4F6FB, ax - 0.6 * c, ay - 0.6 * s, 2.9, bx - half * c, by - half * s, 2.9, bx, by, 3.2, ax, ay,
                3.2);
        Solid.quad(0xFFAEB6C6, ax, ay, 3.2, bx, by, 3.2, bx + half * c, by + half * s, 2.9, ax + 0.6 * c, ay + 0.6 * s,
                2.9);
    }
    let gx = 3.9 * s;
    let gy = 6 - 3.9 * c;
    prism(0xFFF5C84C, oval(gx, gy, 1.5, 1.5, 1), 3.4, 2.4);
    for (let i = 0; i < 7; i++) {
        let b = -4.2 - i * 0.82;
        let n = b - 0.82;
        rod(i % 2 == 0 ? color : Solid.shade(color, 0.45), 8, -b * s, 6 + b * c, 2.9, -n * s, 6 + n * c, 2.9, 0.62,
                0.62);
    }
    gem(0xFFF5C84C, 10.2 * s, 6 - 10.2 * c, 2.9, 0.8, 0.8);
}

function shield(color: number) {
    let outline = [-4.6, 1.2, -1.5, 0.8, 0, 1.3, 1.5, 0.8, 4.6, 1.2, 4.5, 5.2, 3.2, 8.6, 0, 11.6,
            -3.2, 8.6, -4.5, 5.2];
    let n = outline.length / 2;
    for (let i = 0; i < n; i++) {
        let j = (i + 1) % n;
        let ax = outline[i * 2];
        let ay = outline[i * 2 + 1];
        let bx = outline[j * 2];
        let by = outline[j * 2 + 1];
        Solid.triangle(Solid.shade(color, (0.9 + 0.2 * Math.cos(i * 0.7 + 1))), 0, 5, 3.7, ax, ay, 2.6, bx, by,
                2.6);
        rod(0xFFC9CFDC, 6, ax, ay, 2.6, bx, by, 2.6, 0.45, 0.45);
        gem(0xFFF2F3F7, ax, ay, 3, 0.35, 0.35);
    }
    shape(0xFF8A92A6, outline, 2.25);
    for (let side = -1; side <= 1; side += 2) {
        rod(0xFFF2F3F7, 5, 0, 5, 3.9, side * 2.6, 2.8, 3.3, 0.4, 0.15);
        rod(0xFFF2F3F7, 5, 0, 5, 3.9, side * 1.8, 8.4, 3.2, 0.4, 0.15);
    }
    ball(0xFFF5C84C, 0, 5, 3.7, 0.9);
}

function bodyReal(loadout: Loadout, swing: number, age: number) {
    let color = loadout.color(Slot.BODY);
    switch (loadout.item(Slot.BODY)) {
        case 1:
            pad(color, 0, 5.6, 3.5, 4.4, 4.5, 2.1);
            pad(Solid.shade(color, 0.78), 0, 7.4, 2.7, 2.2, 5.5, 4.5);
            pad(Solid.shade(color, 1.12), 0, 2.9, 3.6, 1.9, 5, 4.4);
            rod(0xFF2B2E3A, 5, -2.2, 6.2, 5.6, 2.2, 6.2, 5.6, 0.14, 0.14);
            gem(0xFFD9DCE4, 0, 4.5, 5.2, 0.6, 0.6);
            rod(Solid.shade(color, 0.55), 6, -1.2, 1.2, 4.4, 1.2, 1.2, 4.4, 0.35, 0.35);
            for (let side = -1; side <= 1; side += 2) {
                pad(Solid.shade(color, 0.9), side * 3.5, 7.2, 0.8, 1.9, 4, 2.4);
                rod(Solid.shade(color, 0.55), 6, side * 2.8, 1.6, 2.6, side * 2.8, -0.4, 1.6, 0.45, 0.45);
                rod(Solid.shade(color, 0.55), 6, side * 2.8, -0.4, 1.6, side * 2.8, -0.4, -1.8, 0.45, 0.45);
                rod(Solid.shade(color, 0.55), 6, side * 2.8, -0.4, -1.8, side * 2.9, 3, -2.4, 0.45, 0.4);
                rod(Solid.shade(color, 0.55), 6, side * 2.9, 3, -2.4, side * 3.4, 8, -2.2, 0.4, 0.35);
            }
            break;
        case 2:
            katana(color);
            break;
        case 3:
            shield(color);
            break;
        case 4: {
            let sway = Math.sin(age * 0.09) * 0.5 + swing * 2;
            for (let i = 0; i < 16; i++) {
                let a = Math.PI * 2 * i / 16;
                let b = Math.PI * 2 * (i + 1) / 16;
                rod(Solid.shade(color, i % 2 == 0 ? 1.0 : 0.88), 8, Math.cos(a) * 4.1, 0.5 + Math.sin(a) * 0.35,
                        Math.sin(a) * 2.4, Math.cos(b) * 4.1, 0.5 + Math.sin(b) * 0.35, Math.sin(b) * 2.4, 1.15,
                        1.15);
            }
            for (let i = 0; i < 8; i++) {
                let x = 0.8 + sway * i * 0.08;
                let nx = 0.8 + sway * (i + 1) * 0.08;
                let y = 1 + i * 1.05;
                let z = -3.3 - Math.sin(i * 0.8 + age * 0.1) * 0.25;
                let nz = -3.3 - Math.sin((i + 1) * 0.8 + age * 0.1) * 0.25;
                let stripe = Solid.shade(color, i == 5 || i == 6 ? 0.6 : 0.96);
                Solid.quad(Solid.shade(stripe, 1.08), x, y, z, x + 1.3, y, z - 0.35, nx + 1.3, y + 1.05, nz - 0.35, nx,
                        y + 1.05, nz);
                Solid.quad(Solid.shade(stripe, 0.86), x + 1.3, y, z - 0.35, x + 2.6, y, z, nx + 2.6, y + 1.05, nz,
                        nx + 1.3, y + 1.05, nz - 0.35);
            }
            for (let i = 0; i < 5; i++) {
                let x = 1 + sway * 0.64 + i * 0.55;
                rod(Solid.shade(color, 0.75), 4, x, 9.4, -3.3, x + sway * 0.1, 10.8, -3.3, 0.18, 0.1);
            }
            break;
        }
        case 5:
            for (let side = -1; side <= 1; side += 2) {
                Solid.triangle(0xFFF2F3F7, side * 0.3, 0.2, -2.35, side * 2.9, 0, -2.2, side * 1.3, 2.4, -2.3);
            }
            prism(Solid.shade(color, 1.1), [-1.1, 0.4, 1.1, 0.4, 0.7, 2, -0.7, 2], -2.8, -2.3);
            for (let i = 0; i < 6; i++) {
                let y = 2 + i * 1.1;
                let low = y + 1.1;
                let half = 0.65 + i * 0.13;
                let wide = half + 0.13;
                let light = (1.02 - i * 0.025);
                Solid.quad(Solid.shade(color, light * 1.08), -half, y, -2.35, 0, y, -2.75, 0, low, -2.75, -wide, low,
                        -2.35);
                Solid.quad(Solid.shade(color, light * 0.8), 0, y, -2.75, half, y, -2.35, wide, low, -2.35, 0, low, -2.75);
            }
            Solid.triangle(Solid.shade(color, 0.95), -1.43, 8.6, -2.35, 0, 8.6, -2.75, 0, 10.4, -2.4);
            Solid.triangle(Solid.shade(color, 0.72), 0, 8.6, -2.75, 1.43, 8.6, -2.35, 0, 10.4, -2.4);
            rod(0xFFF5C84C, 4, -0.9, 4.2, -2.75, 0.9, 4.2, -2.75, 0.16, 0.16);
            break;
        case 6:
            for (let i = 0; i < 14; i++) {
                let t = i / 14.0;
                let u = (i + 1) / 14.0;
                let ax = Math.sin(age * 0.1 - t * 5) * t * 3;
                let bx = Math.sin(age * 0.1 - u * 5) * u * 3;
                let tone = i >= 11 ? Solid.blend(color, 0xFFFFFFFF, 0.6) : Solid.shade(color, i % 2 == 0 ? 1.0 : 0.94);
                rod(tone, 8, ax, bez(10.4, 16, 7, t), bez(2, 8, 11, t), bx, bez(10.4, 16, 7, u), bez(2, 8, 11, u),
                        0.7 + 0.75 * Math.sin(Math.PI * (0.1 + t * 0.8)), 0.7 + 0.75 * Math.sin(Math.PI * (0.1 + u * 0.8)));
            }
            gem(Solid.blend(color, 0xFFFFFFFF, 0.6), Math.sin(age * 0.1 - 5) * 3, 7, 11, 0.8, 1.6);
            break;
        default:
            break;
    }
}

/** Coração arredondado com espessura. */
function heart(color: number, x: number, y: number, z: number, size: number) {
    let p = new Array<number>(28);
    for (let i = 0; i < 14; i++) {
        let a = Math.PI * 2 * i / 14;
        let s = Math.sin(a);
        p[i * 2] = x + s * s * s * size;
        p[i * 2 + 1] = y - (13 * Math.cos(a) - 5 * Math.cos(2 * a) - 2 * Math.cos(3 * a) - Math.cos(4 * a))
                * size / 16;
    }
    prism(color, p, z - 0.35, z + 0.35);
}

/** Estrela de cinco pontas com espessura. */
function star(color: number, x: number, y: number, z: number, size: number) {
    for (let i = 0; i < 5; i++) {
        let a = Math.PI * 2 * i / 5 - Math.PI / 2;
        let l = a - Math.PI / 5;
        let r = a + Math.PI / 5;
        let tx = x + Math.cos(a) * size;
        let ty = y + Math.sin(a) * size;
        let lx = x + Math.cos(l) * size * 0.42;
        let ly = y + Math.sin(l) * size * 0.42;
        let rx = x + Math.cos(r) * size * 0.42;
        let ry = y + Math.sin(r) * size * 0.42;
        for (let face = -1; face <= 1; face += 2) {
            Solid.triangle(Solid.shade(color, 1.1), x, y, z + face * size * 0.28, lx, ly, z, tx, ty, z);
            Solid.triangle(Solid.shade(color, 0.82), x, y, z + face * size * 0.28, tx, ty, z, rx, ry, z);
        }
    }
}

function auraReal(loadout: Loadout, age: number) {
    let color = loadout.color(Slot.AURA);
    switch (loadout.item(Slot.AURA)) {
        case 1:
            for (let i = 0; i < 4; i++) {
                let angle = age * 0.07 + i * Math.PI / 2;
                let y = 8 + Math.sin(age * 0.1 + i * 1.7) * 6;
                ball(Solid.blend(color, 0xFFFFFFFF, 0.5), Math.cos(angle) * 11, y, Math.sin(angle) * 11, 0.8);
                ball(Solid.alpha(color, 0.3), Math.cos(angle) * 11, y, Math.sin(angle) * 11, 1.5);
                for (let tail = 1; tail <= 3; tail++) {
                    let past = angle - tail * 0.16;
                    let py = 8 + Math.sin(age * 0.1 + i * 1.7 - tail * 0.23) * 6;
                    gem(Solid.alpha(color, (0.6 - tail * 0.14)), Math.cos(past) * 11, py,
                            Math.sin(past) * 11, 0.75 - tail * 0.16, 0.75 - tail * 0.16);
                }
            }
            break;
        case 2:
            washer(Solid.blend(color, 0xFFFFFFFF, 0.55), 22.5, 9.6, 10.4);
            washer(Solid.alpha(color, 0.45), 22.55, 8.8, 11.2);
            washer(Solid.alpha(color, 0.18), 22.6, 7.6, 12.4);
            tube(Solid.alpha(color, 0.35), 20, 0, 22.5, 0, 10, 0, 20.9, 0, 10);
            for (let i = 0; i < 6; i++) {
                let angle = age * 0.05 + i * Math.PI / 3;
                let rise = (age * 0.2 + i * 1.7) % 6;
                gem(Solid.alpha(color, (1 - rise / 6.5)), Math.cos(angle) * 10, 21.5 - rise,
                        Math.sin(angle) * 10, 0.4, 0.8);
            }
            break;
        case 3:
            for (let i = 0; i < 14; i++) {
                let fall = (age * 0.35 + i * 5.3) % 34;
                let angle = i * 2.4 + age * 0.01;
                let radius = 7 + i % 4 * 2;
                let x = Math.cos(angle) * radius;
                let y = -10 + fall;
                let z = Math.sin(angle) * radius;
                let turn = age * 0.04 + i;
                for (let arm = 0; arm < 3; arm++) {
                    let a = turn + Math.PI * arm / 3;
                    let dx = Math.cos(a) * 1.05;
                    let dy = Math.sin(a) * 1.05;
                    rod(Solid.alpha(color, 0.9), 3, x - dx, y - dy, z, x + dx, y + dy, z, 0.13, 0.13);
                }
                gem(0xFFF7F8FC, x, y, z, 0.3, 0.3);
            }
            break;
        case 4:
            for (let i = 0; i < 6; i++) {
                let rise = (age * 0.22 + i * 5.7) % 34;
                let angle = i * 1.05 + age * 0.015;
                heart(Solid.alpha(color, (1 - rise / 38)), Math.cos(angle) * 10, 22 - rise,
                        Math.sin(angle) * 10, 1.45);
            }
            break;
        case 5:
            for (let i = 0; i < 20; i++) {
                let rise = (age * 0.45 + i * 3.1) % 12;
                let angle = i * 0.3142 + Math.sin(age * 0.05 + i) * 0.2;
                let radius = 7.5 - rise * 0.2;
                let size = 1.15 * (1 - rise / 13);
                let tone = Solid.blend(0xFFFFE27A, color, (rise / 9));
                let x = Math.cos(angle) * radius;
                let z = Math.sin(angle) * radius;
                gem(Solid.alpha(tone, (0.75 * (1 - rise / 14))), x, 23 - rise, z, size, size * 3);
                gem(Solid.alpha(0xFFFFF3C4, (1 - rise / 12)), x, 23.2 - rise, z, size * 0.45, size * 1.4);
            }
            break;
        case 6:
            for (let i = 0; i < 9; i++) {
                let angle = i * 2.4 + age * 0.012;
                let radius = 9 + i % 3 * 2.2;
                let size = Math.max(0.3, 1.8 * Math.abs(Math.sin(age * 0.09 + i * 1.9)));
                star(color, Math.cos(angle) * radius, -9 + i * 3.8 % 31, Math.sin(angle) * radius, size);
            }
            break;
        case 7:
            for (let strand = 0; strand < 2; strand++) {
                let tone = strand == 0 ? color : Solid.blend(color, 0xFFFFFFFF, 0.5);
                for (let i = 0; i < 36; i++) {
                    let a = age * 0.09 + i * 0.25 + strand * Math.PI;
                    let b = a + 0.25;
                    let y = 22 - i * 0.875;
                    let ny = y - 0.875;
                    let wide = 1.5 * (1 - i / 40.0);
                    Solid.quad(Solid.alpha(tone, (0.9 - i * 0.019)), Math.cos(a) * 9.5, y, Math.sin(a) * 9.5,
                            Math.cos(b) * 9.5, ny, Math.sin(b) * 9.5, Math.cos(b) * 9.5, ny - wide,
                            Math.sin(b) * 9.5, Math.cos(a) * 9.5, y - wide, Math.sin(a) * 9.5);
                }
            }
            break;
        case 8:
            for (let i = 0; i < 10; i++) {
                let rise = (age * 0.18 + i * 3.7) % 32;
                let angle = i * 2.1 + Math.sin(age * 0.04 + i) * 0.5;
                let size = 0.75 + i % 3 * 0.4;
                let x = Math.cos(angle) * 10;
                let y = 22 - rise;
                let z = Math.sin(angle) * 10;
                for (let ring = 0; ring < 4; ring++) {
                    let a = -Math.PI / 2 + Math.PI * ring / 4;
                    let b = a + Math.PI / 4;
                    tube(Solid.alpha(color, 0.3), 8, x, y + Math.sin(a) * size, z, Math.cos(a) * size, x,
                            y + Math.sin(b) * size, z, Math.cos(b) * size);
                }
                gem(0xC0FFFFFF, x - size * 0.45, y - size * 0.45, z - size * 0.6, size * 0.22, size * 0.22);
            }
            break;
        default:
            break;
    }
}

/** Acessórios em blocos, do estilo Pixel. */
function headBlocks(loadout: Loadout, age: number) {
    let color = loadout.color(Slot.HEAD);
    switch (loadout.item(Slot.HEAD)) {
        case 1:
            Solid.ring(color, -12 + Math.sin(age * 0.1) * 0.4, 4, 1, 28, 0);
            break;
        case 2: {
            // Aro rente à cabeça e pontas em degraus de blocos.
            Solid.box(color, -4.6, -9.2, -4.6, 9.2, 1.6, 0.7);
            Solid.box(color, -4.6, -9.2, 3.9, 9.2, 1.6, 0.7);
            Solid.box(color, -4.6, -9.2, -3.9, 0.7, 1.6, 7.8);
            Solid.box(color, 3.9, -9.2, -3.9, 0.7, 1.6, 7.8);
            let shine = Solid.blend(color, 0xFFFFFFFF, 0.35);
            for (let x = -1; x <= 1; x++) {
                for (let z = -1; z <= 1; z++) {
                    if (x != 0 || z != 0) {
                        let corner = x != 0 && z != 0;
                        let px = x * 3.95;
                        let pz = z * 3.95;
                        Solid.box(color, px - 0.65, -10.4, pz - 0.65, 1.3, 1.2, 1.3);
                        if (corner) {
                            Solid.box(shine, px - 0.4, -11.6, pz - 0.4, 0.8, 1.2, 0.8);
                        }
                    }
                }
            }
            Solid.box(0xFFE0455A, -0.6, -9, -4.8, 1.2, 1.2, 0.3);
            Solid.box(0xFF4C8DF0, -3, -8.8, -4.75, 0.9, 0.8, 0.25);
            Solid.box(0xFF4C8DF0, 2.1, -8.8, -4.75, 0.9, 0.8, 0.25);
            break;
        }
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

/** Os óculos "Thug Life": desenhados em quadradinhos, à frente do cabelo, com o brilho em diagonal. */
function thugLife(color: number) {
    for (const [column, length, row] of [[0, 18, 0], [1, 7, 1], [10, 7, 1], [2, 6, 2], [11, 6, 2], [3, 4, 3], [12, 4, 3]] as const) {
        Solid.box(color, -4.5 + column * 0.5, -4.9 + row * 0.5, -4.8, length * 0.5, 0.5, 0.3);
    }
    for (const [column, row] of [[2, 1], [4, 1], [3, 2], [5, 2], [11, 1], [13, 1], [12, 2], [14, 2]] as const) {
        Solid.box(0xFFFFFFFF, -4.5 + column * 0.5, -4.9 + row * 0.5, -4.85, 0.5, 0.5, 0.05);
    }
    Solid.box(color, -4.85, -4.9, -4.8, 0.35, 0.5, 4.8);
    Solid.box(color, 4.5, -4.9, -4.8, 0.35, 0.5, 4.8);
}

/** Itens presos à frente do rosto, que fica em z = -4. */
function face(loadout: Loadout, age: number) {
    if (faceExtra(loadout.item(Slot.FACE), loadout.color(Slot.FACE), age)) {
        return;
    }
    if (!loadout.pixel(Slot.FACE)) {
        faceReal(loadout, age);
        return;
    }
    let color = loadout.color(Slot.FACE);
    switch (loadout.item(Slot.FACE)) {
        case 2:
            thugLife(color);
            break;
        case 1: {
            for (let side = -1; side <= 1; side += 2) {
                let left = side * 2.1 - 1.5;
                Solid.box(0x50A9D8FF, left + 0.3, -4.8, -4.3, 2.4, 1.7, 0.1);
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
    if (bodyExtra(loadout.item(Slot.BODY), loadout.color(Slot.BODY), age)) {
        return;
    }
    if (!loadout.pixel(Slot.BODY)) {
        bodyReal(loadout, swing, age);
        return;
    }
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
    if (auraExtra(loadout.item(Slot.AURA), loadout.color(Slot.AURA), age)) {
        return;
    }
    if (!loadout.pixel(Slot.AURA)) {
        auraReal(loadout, age);
        return;
    }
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
