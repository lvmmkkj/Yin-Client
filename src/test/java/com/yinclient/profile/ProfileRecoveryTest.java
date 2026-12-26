package com.yinclient.profile;

import com.yinclient.module.ModuleManager;
import com.yinclient.module.impl.utility.HypixelAddress;
import com.yinclient.module.impl.utility.WaypointList;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/** Perfil corrompido volta do backup sem apagar nada; e as contas das marcações. */
final class ProfileRecoveryTest {

    private static final Charset UTF_8 = Charset.forName("UTF-8");

    static void run() throws Exception {
        File dir = Files.createTempDirectory("yin-corrompido").toFile();
        ProfileManager profiles = new ProfileManager(dir, new ModuleManager());
        profiles.load();
        profiles.save();
        profiles.save();
        File main = find(dir, "default.json");
        check(main != null && find(dir, "default.json.bak") != null, "não gerou o perfil e o backup");

        Files.write(main.toPath(), "{ quebrado".getBytes(UTF_8));
        new ProfileManager(dir, new ModuleManager()).load();
        check(new String(Files.readAllBytes(main.toPath()), UTF_8).trim().endsWith("}"), "não voltou do backup");
        check(find(dir, "default.json.corrupt-") != null, "o arquivo quebrado foi apagado");

        Files.write(main.toPath(), "lixo".getBytes(UTF_8));
        Files.write(find(dir, "default.json.bak").toPath(), "lixo".getBytes(UTF_8));
        new ProfileManager(dir, new ModuleManager()).load();
        check(main.exists(), "sem backup bom, devia recriar o padrão");

        String place = WaypointList.place("MC.Exemplo.com", "0");
        String data = WaypointList.add(WaypointList.add("", place, 0, 64, 10), place, 0, 64, 100);
        check(WaypointList.at(data, place).size() == 2, "não guardou as duas marcações");
        check("P1 10m ↑".equals(WaypointList.describe(WaypointList.at(data, place).get(0), 0.5, 0.5, 0)),
                "distância ou direção erradas");
        check(WaypointList.describe(WaypointList.at(data, place).get(0), 0.5, 0.5, -90).endsWith("→"),
                "olhando para leste, o sul fica à direita");
        data = WaypointList.removeNearest(data, place, 0, 0);
        check("P2".equals(WaypointList.at(data, place).get(0).name), "apagou a errada");
        check(WaypointList.at(data, WaypointList.place("mc.exemplo.com", "-1")).isEmpty(), "misturou dimensões");
        check(WaypointList.at("a|b;|||;", place).isEmpty(), "texto estragado");

        check(HypixelAddress.matches("mc.hypixel.net:25565"), "Hypixel não reconhecido");
        check(!HypixelAddress.matches("hypixel.net.falso.com"), "endereço falso aceito");
        check("Ana_1".equals(com.yinclient.module.impl.utility.FriendRequest.sender("Friend request from [VIP+] Ana_1")),
                "pedido de amizade não reconhecido");
        check(com.yinclient.module.impl.utility.FriendRequest.sender("Bob: Friend request from Eve") == null,
                "fala no chat aceita como pedido");
        check("Ana".equals(com.yinclient.module.impl.utility.FriendRequest.sender(
                "-----\nFriend request from [MVP+] Ana\n[ACCEPT] - [DENY]\n-----")), "pedido de várias linhas");
        File folder = Files.createTempDirectory("yin-marcas").toFile();
        com.yinclient.module.impl.utility.WaypointStore store =
                new com.yinclient.module.impl.utility.WaypointStore(folder);
        check(store.command("/warp casa", place, 0, 0, 0) == null, "comando alheio interceptado");
        store.command("/wp add Base", place, 1, 2, 3);
        store.command("/wp add Base", place, 4, 5, 6);
        store.command("/wp add Mina", place, 7, 8, 9);
        store.command("/wp rename Base Mina", place, 0, 0, 0);
        check(WaypointList.at(store.data(), place).size() == 2, "duplicou ou renomeou por cima");
        store.command("/wp rename Base Casa", place, 0, 0, 0);
        store.command("/wp del mina", place, 0, 0, 0);
        String saved = new com.yinclient.module.impl.utility.WaypointStore(folder).data();
        check(WaypointList.at(saved, place).size() == 1 && "Casa".equals(WaypointList.at(saved, place).get(0).name),
                "não gravou em disco");
        String once = WaypointList.add("", place, 1, 2, 3);
        check(WaypointList.merge(once, once).equals(once) && WaypointList.merge("", once).equals(once), "marcação repetida");
        check(WaypointList.cell(1000, 0, 48) == 47 && WaypointList.cell(0, 0.5, 48) == 24, "célula do minimapa");
        check(WaypointList.inArrow(0, 5, 0, 0) && !WaypointList.inArrow(0, -4, 0, 0), "seta virada para o sul");
        check(WaypointList.inArrow(-5, 0, 90, 0) && !WaypointList.inArrow(5, 0, 90, 0), "seta virada para o oeste");
        com.google.gson.JsonObject old = new com.google.gson.JsonObject();
        old.addProperty("X (%)", 1);
        old.addProperty("Y (%)", 23);
        old.addProperty("Escala", 1.0);
        old.addProperty("Cantos arredondados", 5);
        com.yinclient.module.hud.OldLooks.forget("CPS Counter", old);
        check(!old.has("Escala") && !old.has("X (%)") && old.has("Cantos arredondados"),
                "perfil antigo ganha o visual novo sem perder escolhas");
        com.google.gson.JsonObject colors = new com.google.gson.JsonObject();
        colors.addProperty("Cor de destaque", "Yin Mono");
        colors.addProperty("Cor do fundo", "#66000000");
        colors.addProperty("Cor do feixe", "#FF112233");
        com.yinclient.module.hud.OldLooks.recolor(colors);
        check(!colors.has("Cor de destaque") && !colors.has("Cor do fundo") && colors.has("Cor do feixe"),
                "perfil antigo fica azul sem perder a cor escolhida");
        check(Math.abs(com.yinclient.module.hud.HudPosition.crisp(0.8, 3) * 3 - 2) < 1e-9, "escala em pixels inteiros");
        System.out.println("Recuperação de perfil e marcações: ok");
    }

    private static File find(File dir, String prefix) {
        File[] files = dir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isDirectory()) {
                    File found = find(file, prefix);
                    if (found != null) {
                        return found;
                    }
                } else if (prefix.endsWith("-") ? file.getName().startsWith(prefix) : file.getName().equals(prefix)) {
                    return file;
                }
            }
        }
        return null;
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }
}
