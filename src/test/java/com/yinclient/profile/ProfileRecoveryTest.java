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
