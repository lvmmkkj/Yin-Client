package com.yinclient.account;

/** Conta original autenticada. O token fica somente em memória e nunca é escrito em log. */
public final class MinecraftAccount {

    private final String name;
    private final String id;
    private final String token;

    MinecraftAccount(String name, String id, String token) {
        this.name = name;
        this.id = id;
        this.token = token;
    }

    public String getName() {
        return name;
    }

    public String getId() {
        return id;
    }

    public String getToken() {
        return token;
    }

    @Override
    public String toString() {
        return "MinecraftAccount[" + name + "]";
    }
}
