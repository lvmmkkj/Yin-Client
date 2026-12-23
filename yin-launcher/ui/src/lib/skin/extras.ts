// Gerado a partir de Adornos.java do client: o mesmo desenho do jogo.
import { Solid } from "./recorder";

export function headExtra(item: number, color: number, age: number): boolean {
    switch (item) {
        case 14: {
            // Orelhas de raposa: degraus que afinam, com o miolo claro e a ponta escura.
            for (let side = -1; side <= 1; side += 2) {
                let x = side * 2.8;
                Solid.box(color, x - 1.6, -9.6, -1.4, 3.2, 1.6, 1.2);
                Solid.box(color, x - 1.1, -11, -1.3, 2.2, 1.4, 1);
                Solid.box(Solid.shade(color, 0.35), x - 0.6, -12.2, -1.2, 1.2, 1.2, 0.8);
                Solid.box(0xFFFFE9D6, x - 0.7, -10.4, -1.6, 1.4, 2.2, 0.3);
            }
            return true;
        }
        case 15: {
            Solid.box(color, -6.5, -8.9, -6.5, 13, 0.9, 13);
            Solid.box(color, -4.4, -11.6, -4.4, 8.8, 2.7, 8.8);
            Solid.box(Solid.shade(color, 0.45), -4.6, -9.9, -4.6, 9.2, 1, 9.2);
            return true;
        }
        case 16: {
            let ice = Solid.blend(color, 0xFFFFFFFF, 0.6);
            Solid.ring(color, -9.4, 4.4, 1.2, 24, 0);
            for (let i = 0; i < 8; i++) {
                let angle = i * Math.PI / 4;
                let height = i % 2 == 0 ? 3.6 : 2.2;
                let x = Math.cos(angle) * 4.4;
                let z = Math.sin(angle) * 4.4;
                Solid.box(ice, x - 0.55, -9.4 - height, z - 0.55, 1.1, height, 1.1);
                let glint = 0.45 + 0.3 * Math.sin(age * 0.12 + i);
                Solid.box(0xFFFFFFFF, x - glint / 2, -10.2 - height - glint, z - glint / 2, glint, glint, glint);
            }
            return true;
        }
        case 17: {
            Solid.box(color, -3.8, -11.2, -3.8, 7.6, 3, 7.6);
            Solid.box(color, -4.8, -14.4, -4.8, 9.6, 3.2, 9.6);
            Solid.box(Solid.shade(color, 0.85), -3.4, -15.6, -3.4, 6.8, 1.2, 6.8);
            return true;
        }
        case 18: {
            Solid.box(color, -4.5, -9.6, -4.5, 9, 2, 9);
            Solid.box(Solid.shade(color, 0.75), -0.8, -10.2, -4.7, 1.6, 2.8, 9.4);
            for (let side = -1; side <= 1; side += 2) {
                Solid.box(0xFFF1E9D6, side * 5.4 - 1.1, -9.6, -1.1, 2.2, 2, 2.2);
                Solid.box(0xFFF1E9D6, side * 6.6 - 0.8, -12, -0.8, 1.6, 2.6, 1.6);
                Solid.box(0xFFFFFFFF, side * 6.8 - 0.45, -13.6, -0.45, 0.9, 1.7, 0.9);
            }
            return true;
        }
        case 19: {
            for (let step = 0; step < 7; step++) {
                let half = 3.2 - step * 0.45;
                let tone = step % 2 == 0 ? color : 0xFFF2F3F7;
                Solid.box(tone, -half, -9.4 - step * 1.2, -half, half * 2, 1.2, half * 2);
            }
            Solid.box(0xFFFFE27A, -0.8, -18.4, -0.8, 1.6, 1.6, 1.6);
            return true;
        }
        case 20: {
            Solid.box(color, -5.8, -10.6, -5.8, 11.6, 2.4, 11.6);
            Solid.box(color, -4.4, -12.4, -4.4, 8.8, 1.8, 8.8);
            Solid.box(color, -2.6, -13.6, -2.6, 5.2, 1.2, 5.2);
            for (let side = -1; side <= 1; side += 2) {
                Solid.box(0xFFF7F8FC, side * 3 - 1, -12.8, -3.6, 2, 0.5, 2);
                Solid.box(0xFFF7F8FC, side * 4.6 - 0.8, -10.9, 1.6, 1.6, 0.4, 1.6);
                Solid.box(0xFFF7F8FC, side * 2.6 - 0.8, -9.8, -6, 1.6, 1, 0.3);
            }
            return true;
        }
        case 21: {
            for (let i = 0; i < 32; i++) {
                let angle = i * Math.PI / 16 + age * 0.03;
                let tone = Solid.hue((i / 32.0 + age * 0.01));
                Solid.box(tone, Math.cos(angle) * 5 - 0.6, -12.4, Math.sin(angle) * 5 - 0.6, 1.2, 0.9, 1.2);
            }
            return true;
        }
        default:
            return false;
    }
}

export function faceExtra(item: number, color: number, age: number): boolean {
    switch (item) {
        case 7: {
            Solid.box(color, -3.4, -5.3, -4.6, 2.8, 2.4, 0.4);
            Solid.box(Solid.shade(color, 0.7), -4.2, -5.6, -4.35, 8.4, 0.45, 0.25);
            Solid.box(Solid.shade(color, 0.7), -4.35, -5.6, -4.2, 0.25, 0.45, 8.4);
            Solid.box(Solid.shade(color, 0.7), 4.1, -5.6, -4.2, 0.25, 0.45, 8.4);
            return true;
        }
        case 8: {
            for (let side = -1; side <= 1; side += 2) {
                let x = side * 2.1;
                Solid.box(color, x - 1.5, -5.4, -4.6, 1.3, 0.7, 0.4);
                Solid.box(color, x + 0.2, -5.4, -4.6, 1.3, 0.7, 0.4);
                Solid.box(color, x - 1.5, -4.7, -4.6, 3, 1, 0.4);
                Solid.box(color, x - 0.9, -3.7, -4.6, 1.8, 0.6, 0.4);
                Solid.box(color, x - 0.35, -3.1, -4.6, 0.7, 0.5, 0.4);
            }
            Solid.box(Solid.shade(color, 0.6), -0.6, -4.9, -4.55, 1.2, 0.35, 0.3);
            return true;
        }
        case 9: {
            Solid.box(0xF0101218, -4.4, -5.4, -4.5, 8.8, 2.4, 0.4);
            let at = Math.sin(age * 0.09) * 3.2;
            Solid.box(color, -4.2, -4.4, -4.65, 8.4, 0.35, 0.15);
            Solid.box(Solid.blend(color, 0xFFFFFFFF, 0.6), at - 0.8, -4.65, -4.75, 1.6, 0.85, 0.15);
            Solid.box(color, -4.55, -5.2, -4.1, 0.3, 1.2, 4.1);
            Solid.box(color, 4.25, -5.2, -4.1, 0.3, 1.2, 4.1);
            return true;
        }
        case 10: {
            Solid.box(color, -0.9, -3.9, -5.6, 1.8, 1.6, 1.6);
            Solid.box(0xFFFFFFFF, -0.6, -3.7, -5.75, 0.5, 0.4, 0.2);
            return true;
        }
        case 11: {
            Solid.box(color, -4.2, -2.2, -4.6, 8.4, 2.4, 0.6);
            Solid.box(color, -3, 0.2, -4.6, 6, 1.4, 0.6);
            Solid.box(color, -1.6, 1.6, -4.6, 3.2, 1.1, 0.6);
            Solid.box(color, -4.4, -4, -4.4, 1, 2, 0.4);
            Solid.box(color, 3.4, -4, -4.4, 1, 2, 0.4);
            Solid.box(0xFF5A2A2A, -1.3, -1.6, -4.75, 2.6, 0.7, 0.2);
            return true;
        }
        case 12: {
            Solid.box(0xFFF2F3F7, -4.3, -5.3, -4.5, 8.6, 2.4, 0.3);
            Solid.box(0xE0E23B3B, -3.6, -4.9, -4.65, 2.8, 1.6, 0.2);
            Solid.box(0xE03B7BE2, 0.8, -4.9, -4.65, 2.8, 1.6, 0.2);
            return true;
        }
        case 13: {
            for (let side = -1; side <= 1; side += 2) {
                for (let line = 0; line < 3; line++) {
                    Solid.box(color, side * 3.2 - 1.5, -3.6 + line * 0.9, -4.45, 3, 0.25, 0.2);
                }
            }
            Solid.box(Solid.shade(color, 0.6), -0.6, -3.5, -4.55, 1.2, 0.8, 0.3);
            return true;
        }
        case 14: {
            for (let side = -1; side <= 1; side += 2) {
                let glow = 1.3 + Math.sin(age * 0.2) * 0.2;
                Solid.box(0xFFFFFFFF, side * 2.1 - 0.6, -4.7, -4.5, 1.2, 0.8, 0.2);
                Solid.box(Solid.alpha(color, 0.55), side * 2.1 - glow, -4.3 - glow / 2, -4.6, glow * 2, glow, 0.2);
                Solid.box(Solid.alpha(color, 0.8), side * 2.1 - 0.35, -4.6, -16, 0.7, 0.6, 11.4);
            }
            return true;
        }
        default:
            return false;
    }
}

export function auraExtra(item: number, color: number, age: number): boolean {
    switch (item) {
        case 9: {
            for (let i = 0; i < 12; i++) {
                let fall = (age * 0.25 + i * 4.3) % 32;
                let angle = i * 2.4 + age * 0.02;
                let sway = Math.sin(age * 0.08 + i) * 1.5;
                let x = Math.cos(angle) * 10 + sway;
                let z = Math.sin(angle) * 10;
                let tone = i % 2 == 0 ? color : Solid.shade(color, 0.65);
                Solid.box(tone, x - 1.5, -9 + fall, z - 0.75, 3, 0.45, 1.5);
                Solid.box(tone, x - 0.75, -9 + fall, z - 1.5, 1.5, 0.45, 3);
            }
            return true;
        }
        case 10: {
            for (let i = 0; i < 6; i++) {
                let rise = (age * 0.2 + i * 5.7) % 34;
                let angle = i * 1.05 + age * 0.02;
                let x = Math.cos(angle) * 10;
                let y = 22 - rise;
                let z = Math.sin(angle) * 10;
                let tone = Solid.alpha(color, (1 - rise / 38));
                Solid.box(tone, x - 1, y, z - 0.5, 1.3, 1, 1);
                Solid.box(tone, x, y - 3, z - 0.2, 0.3, 3.2, 0.4);
                Solid.box(tone, x, y - 3, z - 0.2, 1.3, 0.6, 0.4);
            }
            return true;
        }
        case 11: {
            for (let i = 0; i < 5; i++) {
                // Cada raio pisca e muda de lugar.
                let step = Math.trunc(age * 0.2 + i * 1.7);
                if ((step + i) % 3 == 0) {
                    continue;
                }
                let angle = i * 1.2566 + step * 0.5;
                let x = Math.cos(angle) * 10;
                let z = Math.sin(angle) * 10;
                let y = -6 + (step * 7 + i * 5) % 22;
                let tone = Solid.blend(color, 0xFFFFFFFF, 0.45);
                for (let piece = 0; piece < 4; piece++) {
                    let shift = piece % 2 == 0 ? 0 : 1.2;
                    Solid.box(tone, x + shift, y + piece * 1.6, z, 0.5, 1.8, 0.5);
                    Solid.box(Solid.alpha(color, 0.35), x + shift - 0.35, y + piece * 1.6, z - 0.35, 1.2, 1.8, 1.2);
                }
            }
            return true;
        }
        case 12: {
            for (let i = 0; i < 48; i++) {
                let far = 8 + i % 12 * 0.45;
                let angle = Math.floor(i / 16) * 2.094 + i % 16 * 0.19 + age * 0.04;
                let x = Math.cos(angle) * far;
                let z = Math.sin(angle) * far;
                let y = 9 + Math.sin(angle) * 4 + i % 3 * 0.6;
                let size = 0.35 + i % 5 * 0.14;
                let tone = Solid.blend(color, 0xFFFFFFFF, i % 4 / 3.0);
                Solid.box(tone, x, y, z, size, size, size);
            }
            return true;
        }
        case 13: {
            for (let i = 0; i < 30; i++) {
                let fall = (age * 0.9 + i * 7.3) % 32;
                let angle = i * 2.4;
                let far = 7 + i % 5 * 1.4;
                Solid.box(Solid.alpha(color, 0.8), Math.cos(angle) * far, -9 + fall, Math.sin(angle) * far, 0.3, 2, 0.3);
            }
            return true;
        }
        case 14: {
            for (let i = 0; i < 12; i++) {
                let angle = i * 2.4 + age * (0.01 + i % 3 * 0.006);
                let far = 8 + i % 4 * 1.5;
                let x = Math.cos(angle) * far;
                let y = -4 + i * 2.2 + Math.sin(age * 0.07 + i) * 2;
                let z = Math.sin(angle) * far;
                let glow = (0.5 + 0.5 * Math.sin(age * 0.15 + i * 2));
                Solid.box(Solid.alpha(color, glow * 0.35), x - 1, y - 1, z - 1, 2, 2, 2);
                Solid.box(Solid.blend(color, 0xFFFFFFFF, glow), x - 0.35, y - 0.35, z - 0.35, 0.7, 0.7, 0.7);
            }
            return true;
        }
        case 15: {
            for (let i = 0; i < 36; i++) {
                let fall = (age * 0.3 + i * 5.1) % 33;
                let angle = i * 2.4 + age * 0.015;
                let far = 7 + i % 5 * 1.5;
                let flat = Math.trunc(age * 0.2 + i) % 2 == 0;
                Solid.box(Solid.hue((i * 0.137)), Math.cos(angle) * far, -10 + fall, Math.sin(angle) * far,
                        flat ? 1.1 : 0.35, flat ? 0.35 : 1.1, 0.5);
            }
            return true;
        }
        case 16: {
            for (let i = 0; i < 8; i++) {
                let angle = i * Math.PI / 4 + age * 0.04;
                let size = 1.6 + i % 3 * 0.5;
                let y = 9 + Math.sin(age * 0.08 + i * 1.3) * 7;
                let tone = i % 2 == 0 ? color : Solid.shade(color, 0.7);
                Solid.box(tone, Math.cos(angle) * 11 - size / 2, y, Math.sin(angle) * 11 - size / 2, size, size, size);
            }
            return true;
        }
        case 17: {
            for (let i = 0; i < 70; i++) {
                let up = i / 70.0;
                let angle = i * 0.55 + age * 0.14;
                let far = 5 + (1 - up) * 2 + up * 7;
                let size = 0.6 + up * 1.2;
                Solid.box(Solid.alpha(Solid.blend(color, 0xFFFFFFFF, (up * 0.6)), 0.75), Math.cos(angle) * far,
                        23 - up * 33, Math.sin(angle) * far, size, size, size);
            }
            return true;
        }
        default:
            return false;
    }
}

/** Um lado só, saindo para +x; o outro é o espelho. */
export function wingExtra(item: number, color: number, age: number): boolean {
    switch (item) {
        case 10: {
            // Folhas em leque.
            for (let i = 0; i < 9; i++) {
                let angle = -0.9 + i * 0.27;
                for (let piece = 1; piece <= 5; piece++) {
                    let far = piece * 2.6 - (i % 2) * 0.8;
                    let wide = piece == 5 ? 1.2 : 2.6;
                    Solid.box(Solid.shade(color, (1.1 - i * 0.06)), Math.cos(angle) * far,
                            Math.sin(angle) * far - wide / 2, i * 0.12, 2.6, wide, 0.4);
                }
            }
            return true;
        }
        case 11: {
            // Ossos: um braço e os dedos caindo dele.
            for (let i = 0; i < 12; i++) {
                Solid.box(color, i * 1.2, -i * 0.65, 0, 1.6, 1.2, 1.2);
            }
            for (let finger = 1; finger <= 4; finger++) {
                let x = finger * 3.4;
                for (let i = 0; i < 12 - finger; i++) {
                    Solid.box(Solid.shade(color, 0.85), x + i * 0.35, -finger * 1.8 + i * 1.1, 0.2, 0.8, 1.2, 0.8);
                }
            }
            return true;
        }
        case 12: {
            // Cristais de gelo apontando para fora.
            for (let i = 0; i < 6; i++) {
                let angle = -1 + i * 0.4;
                let length = 16 - Math.abs(i - 1) * 2;
                for (let piece = 2; piece < length; piece += 2) {
                    let wide = 2.4 * (1 - piece / (length + 2));
                    Solid.box(Solid.alpha(Solid.blend(color, 0xFFFFFFFF, (piece / length)), 0.85),
                            Math.cos(angle) * piece, Math.sin(angle) * piece - wide / 2, 0, 2.2, wide, 0.7);
                }
            }
            return true;
        }
        case 13: {
            // Barras de arco-íris que ondulam.
            for (let i = 0; i < 12; i++) {
                let top = -3 - Math.sin(i * 0.32) * 7 + Math.sin(age * 0.1 + i * 0.5) * 0.8;
                let length = 6 + Math.sin(i * 0.3) * 7;
                Solid.box(Solid.hue((i / 14.0 + age * 0.008)), 0.8 + i * 1.35, top, 0, 1.15, length, 0.6);
            }
            return true;
        }
        default:
            return false;
    }
}

export function bodyExtra(item: number, color: number, age: number): boolean {
    switch (item) {
        case 7: {
            for (let side = -1; side <= 1; side += 2) {
                let x = side * 2;
                Solid.box(color, x - 1.5, 1.5, 2.2, 3, 7.5, 3);
                Solid.box(Solid.shade(color, 0.6), x - 1, 0.5, 2.7, 2, 1, 2);
                let flame = 3 + Math.sin(age * 0.8 + side) * 1.2;
                Solid.box(0xE0FF8A2A, x - 1, 9, 2.7, 2, flame, 2);
                Solid.box(0xF0FFE27A, x - 0.5, 9, 3.2, 1, flame * 0.6, 1);
            }
            Solid.box(Solid.shade(color, 0.45), -1, 2.5, 2.1, 2, 4, 1);
            return true;
        }
        case 8: {
            Solid.box(color, -3, -4, 2.3, 6, 20, 1);
            Solid.box(color, -2, -5.2, 2.3, 4, 1.2, 1);
            Solid.box(color, -2, 16, 2.3, 4, 1.2, 1);
            Solid.box(0xFFF2F3F7, -0.5, -4.4, 3.35, 1, 20.8, 0.2);
            return true;
        }
        case 9: {
            Solid.box(color, -3.5, 7, 2.3, 7, 5.5, 1.8);
            Solid.box(color, -2.5, 4.5, 2.3, 5, 2.5, 1.8);
            Solid.box(0xFF23150C, -1.2, 7.2, 4.15, 2.4, 2.4, 0.15);
            Solid.box(0xFF6B4226, -0.7, -5, 2.8, 1.4, 9.5, 0.9);
            Solid.box(0xFF23150C, -1.3, -7, 2.7, 2.6, 2, 1.1);
            Solid.box(0xFFD9DCE4, -0.25, -5, 4.25, 0.5, 15, 0.15);
            return true;
        }
        case 10: {
            for (let side = -1; side <= 1; side += 2) {
                Solid.box(color, side * 2.6 - 1.8, 2, 2.2, 3.6, 4, 1.2);
                Solid.box(color, side * 5 - 1, 1, 2.2, 2, 6, 1.2);
                Solid.box(Solid.shade(color, 0.8), side * 1.8 - 0.8, 5.6, 2.2, 1.6, 5, 0.9);
            }
            Solid.box(Solid.shade(color, 0.65), -1, 3, 2.3, 2, 2.2, 1.6);
            return true;
        }
        case 11: {
            for (let i = 0; i < 11; i++) {
                Solid.box(color, -3.6 + i * 0.55, 10 - i * 0.95, 2.2, 2.4, 1.4, 1.8);
            }
            for (let arrow = 0; arrow < 3; arrow++) {
                let x = 1.8 + arrow * 0.9;
                Solid.box(0xFFC9A26B, x, -3.5 + arrow * 0.5, 2.8, 0.35, 4, 0.35);
                Solid.box(0xFFF2F3F7, x - 0.45, -4.5 + arrow * 0.5, 2.8, 1.25, 1.4, 0.35);
            }
            return true;
        }
        default:
            return false;
    }
}

