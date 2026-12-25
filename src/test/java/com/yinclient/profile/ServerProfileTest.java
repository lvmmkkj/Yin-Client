package com.yinclient.profile;

import com.yinclient.module.ModuleManager;

import java.io.File;
import java.nio.file.Files;

/** Perfil por servidor: guardar, reabrir, renomear e excluir. */
public final class ServerProfileTest {

    public static void main(String[] args) throws Exception {
        File dir = Files.createTempDirectory("yin-servidor").toFile();
        ProfileManager profiles = open(dir);
        profiles.create("pvp", false);
        profiles.bindServer("MC.Exemplo.com", "pvp");
        check("pvp".equals(open(dir).profileFor("mc.exemplo.com")), "não guardou o vínculo");
        check("pvp".equals(profiles.profileFor("mc.exemplo.com:25565")), "a porta padrão virou outro servidor");
        check(profiles.profileFor("mc.exemplo.com:25566") == null, "outra porta é outro servidor");
        profiles.rename("pvp", "duelos");
        check("duelos".equals(open(dir).profileFor("mc.exemplo.com")), "renomear perdeu o vínculo");
        profiles.delete("duelos");
        check(open(dir).profileFor("mc.exemplo.com") == null, "excluir deixou o vínculo");
        System.out.println("Perfil por servidor: ok");
        ProfileRecoveryTest.run();
    }

    private static ProfileManager open(File dir) {
        ProfileManager profiles = new ProfileManager(dir, new ModuleManager());
        profiles.load();
        return profiles;
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }
}
