package com.yinclient.staff.server;

import com.yinclient.staff.common.Role;

/** Membro da equipe como é gravado em disco. Só o console do servidor cria. */
final class Account {

    String name;
    /** Id fixo da conta na Mojang, gravado na primeira entrada: o nick pode trocar de dono, o id não. */
    String uuid = "";
    String password;
    Role role = Role.MEMBRO;
    /** Identificador numérico da conta do Discord vinculada, ou vazio. */
    String discordId = "";
    String tag = "";
    String tokenDigest = "";
    long tokenExpires;
    /** Promovido pelo Dono no jogo: o cargo vale como está, sem senha e fora da YIN_EQUIPE. */
    boolean promoted;

    Account() {
    }

    Account(String name, Role role, String discordId) {
        this.name = name;
        this.role = role;
        this.discordId = discordId;
    }
}
