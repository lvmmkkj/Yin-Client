package com.yinclient.staff.server;

import com.yinclient.staff.common.Role;

/** Membro da equipe como é gravado em disco. Só o console do servidor cria. */
final class Account {

    String name;
    String password;
    Role role = Role.MEMBRO;
    /** Identificador numérico da conta do Discord vinculada, ou vazio. */
    String discordId = "";
    String tag = "";
    String tokenDigest = "";
    long tokenExpires;

    Account() {
    }

    Account(String name, Role role, String discordId) {
        this.name = name;
        this.role = role;
        this.discordId = discordId;
    }
}
