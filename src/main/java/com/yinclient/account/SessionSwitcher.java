package com.yinclient.account;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Session;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

/**
 * Troca a sessão do jogo em memória. Vale a partir da próxima entrada em um mundo ou
 * servidor; contas offline não entram em servidores que exigem autenticação.
 */
public final class SessionSwitcher {

    /** Sessão recebida do launcher, mantida apenas em memória. */
    private final Session original;
    private String kind = "conta do launcher";

    public SessionSwitcher() {
        original = Minecraft.getMinecraft().getSession();
    }

    public String currentName() {
        return Minecraft.getMinecraft().getSession().getUsername();
    }

    /** Origem da conta em uso, para exibição. */
    public String currentKind() {
        return kind;
    }

    public String originalName() {
        return original.getUsername();
    }

    public boolean isOriginal() {
        return Minecraft.getMinecraft().getSession() == original;
    }

    public boolean isUsing(String name, String ofKind) {
        return ofKind.equals(kind) && name.equals(currentName());
    }

    public void useOffline(String name) {
        apply(new Session(name, AccountList.offlineId(name).toString(), "0", "legacy"), "offline");
    }

    public void useMicrosoft(MinecraftAccount account) {
        apply(new Session(account.getName(), account.getId(), account.getToken(), "mojang"), "Microsoft");
    }

    public void restore() {
        apply(original, "conta do launcher");
    }

    private void apply(Session session, String newKind) {
        ReflectionHelper.setPrivateValue(Minecraft.class, Minecraft.getMinecraft(), session,
                "session", "field_71449_j");
        // O jogo guarda a skin da primeira conta que carregou: sem limpar, ela fica na conta nova.
        Minecraft.getMinecraft().getProfileProperties().clear();
        kind = newKind;
    }
}
