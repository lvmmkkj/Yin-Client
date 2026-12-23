package com.yinclient.staff.server;

import com.google.gson.JsonObject;
import com.yinclient.staff.common.Role;
import com.yinclient.staff.common.Wire;
import java.io.IOException;
import java.util.Locale;

/** Pedidos que dependem da conta da equipe: entrada, cargos, etiqueta e nick. */
final class StaffRequests {

    private final StaffServer server;
    private final Connection c;

    StaffRequests(StaffServer server, Connection c) {
        this.server = server;
        this.c = c;
    }

    /** O cargo é da conta, não do nick: a primeira entrada fixa o id e outra conta é recusada. */
    private boolean owns(Account account) {
        synchronized (server.lock) {
            try {
                if (account.uuid == null || account.uuid.isEmpty()) {
                    account.uuid = c.uuid;
                    server.store.save();
                }
                if (account.uuid.equals(c.uuid)) {
                    return true;
                }
                server.store.audit("recusado: o nick " + account.name + " agora é de outra conta");
            } catch (IOException e) {
                System.err.println("Falha ao gravar a equipe: " + e.getMessage());
            }
            return false;
        }
    }

    /** Conta original da equipe entra como equipe sem senha: a Mojang já provou quem é. */
    void autoStaff(String user) {
        Account account;
        synchronized (server.lock) {
            account = server.store.find(user);
        }
        if (account == null || !owns(account)) {
            return;
        }
        Role current;
        try {
            current = server.effectiveRole(account);
        } catch (IOException e) {
            System.err.println("Falha ao consultar o cargo: " + e.getMessage());
            return;
        }
        if (!current.isStaff()) {
            return;
        }
        Connection previous = server.online(account.name);
        if (previous != null && previous != c) {
            previous.name = null;
        }
        c.role = current;
        c.tag = account.tag;
        c.name = account.name;
        c.send(c.self("staff_auto"));
        server.broadcastStaff();
    }

    /** Só o Dono promove e rebaixa, e o anúncio da promoção sai no Global. */
    void promote(String target, String roleText, boolean up) throws IOException {
        if (c.name == null || c.role != Role.DONO) {
            c.chatNote("Só o Administrador pode promover ou rebaixar.");
            return;
        }
        if (!Wire.validName(target)) {
            c.chatNote(up ? "Uso: /promover <nick> <suporte|moderador|gerente|desenvolvedor>" : "Uso: /rebaixar <nick> [cargo]");
            return;
        }
        Role wanted = roleText.trim().isEmpty() && !up ? Role.MEMBRO : Role.parse(roleText);
        if (up && (!wanted.isStaff() || wanted == Role.DONO)) {
            c.chatNote("Cargos para promover: suporte, moderador, gerente, desenvolvedor.");
            return;
        }
        if (wanted == Role.DONO) {
            c.chatNote("O cargo de Administrador só muda pela variável YIN_EQUIPE.");
            return;
        }
        if (target.equalsIgnoreCase(c.name)) {
            c.chatNote("Você não pode mudar o próprio cargo.");
            return;
        }
        if (server.fixed.contains(target.toLowerCase(Locale.ROOT))) {
            c.chatNote(target + " está na variável YIN_EQUIPE da Discloud; mude o cargo por lá.");
            return;
        }
        if (up) {
            try {
                if (!server.isOriginal(target)) {
                    c.chatNote(target + " não é uma conta original; conta pirata não pode ser da equipe.");
                    return;
                }
            } catch (IOException e) {
                c.chatNote("A Mojang não respondeu. Tente de novo.");
                return;
            }
        }
        String shown = target;
        for (Connection connection : server.connections) {
            if (target.equalsIgnoreCase(connection.verified) && !connection.offline) {
                shown = connection.verified;
            }
        }
        Account account;
        synchronized (server.lock) {
            account = server.store.find(target);
            Role before = account == null ? Role.MEMBRO : account.role;
            if (account != null && account.role == Role.DONO) {
                c.chatNote(target + " é Dono.");
                return;
            }
            if (up ? before.compareTo(wanted) >= 0 : before.compareTo(wanted) <= 0) {
                c.chatNote(target + " já é " + before.name() + (up ? "; use /rebaixar para diminuir." : "."));
                return;
            }
            if (wanted == Role.MEMBRO) {
                server.store.remove(account.name);
            } else if (account == null) {
                account = new Account(shown, wanted, "");
                account.password = "";
                account.promoted = true;
                server.store.add(account);
            } else {
                account.role = wanted;
                account.promoted = true;
                server.store.save();
            }
            server.store.audit(c.name + (up ? " promoveu " : " rebaixou ") + shown + " para " + wanted);
        }
        for (Connection connection : server.connections) {
            if (shown.equalsIgnoreCase(connection.verified) && !connection.offline) {
                if (wanted.isStaff()) {
                    connection.role = wanted;
                    connection.tag = account.tag;
                    connection.name = account.name;
                    connection.send(connection.self("staff_auto"));
                } else if (connection.name != null) {
                    connection.name = null;
                    connection.role = Role.MEMBRO;
                    connection.send(Wire.packet("expired", "text", "Você não faz mais parte da equipe do Yin."));
                }
            }
        }
        server.broadcastStaff();
        if (up) {
            server.chat.announcePromotion(shown, wanted);
            c.chatNote(shown + " promovido a " + wanted.name() + ".");
        } else {
            server.chat.tellStaffPublic("§7" + shown + " foi rebaixado para " + (wanted.isStaff() ? wanted.name() : "membro")
                    + " por " + c.name + ".");
        }
    }

    void nick(String target, String wanted) throws IOException {
        String alias = wanted.trim().isEmpty() || "off".equalsIgnoreCase(wanted.trim()) ? null : wanted.trim();
        if (alias != null) {
            if (!Wire.validName(alias) || alias.length() < 3) {
                c.chatNote("Nick inválido: 3 a 16 letras, números ou _.");
                return;
            }
            try {
                if (server.isOriginal(alias)) {
                    c.chatNote("Esse nick é de uma conta original; escolha um que não seja de ninguém.");
                    return;
                }
            } catch (IOException e) {
                c.chatNote("A Mojang não respondeu. Tente de novo.");
                return;
            }
        }
        server.chat.nick(c, target.trim().isEmpty() ? null : target.trim(), alias);
    }

    void authenticate(boolean resume, JsonObject packet) throws IOException {
        long now = System.currentTimeMillis();
        String user = c.claimed;
        String serverNonce = c.nonce;
        c.claimed = null;
        c.nonce = null;
        String clientNonce = Wire.text(packet, "nonce");
        if (user == null || !Wire.validNonce(clientNonce)) {
            c.error("Pedido de entrada fora de ordem.");
            return;
        }
        if (!c.allowed(server.attemptsByAddress, server.attemptsUnknown, now)) {
            c.error("Muitas tentativas. Espere um minuto.");
            return;
        }
        // Primeiro a identidade: só o dono da conta do jogo chega a testar a senha.
        try {
            c.uuid = server.identity.confirms(user, Wire.proofId(serverNonce, clientNonce));
            if (c.uuid == null) {
                c.error("Não foi possível confirmar sua conta do Minecraft.");
                return;
            }
        } catch (IOException e) {
            c.error("A Mojang não respondeu. Tente de novo.");
            return;
        }
        c.offline = false;
        c.verified = user;
        if ("1".equals(Wire.text(packet, "listed"))) {
            c.list(user);
        }
        server.chat.ready(c);
        c.perks(user);
        Account account;
        synchronized (server.lock) {
            account = server.store.find(user);
        }
        String refusal = "Acesso de equipe recusado.";
        if (account == null || !owns(account)) {
            c.error(refusal);
            return;
        }
        if (resume) {
            if (account.tokenExpires < now || !Secrets.matches(Wire.text(packet, "token"), account.tokenDigest)) {
                c.send(Wire.packet("expired", "text", "Sessão de equipe expirada. Use /loginstaff."));
                return;
            }
        } else {
            if (!server.attemptsByAccount.allow(account.name, now)) {
                c.error("Muitas tentativas nesta conta. Espere dez minutos.");
                return;
            }
            String password = Wire.text(packet, "pass");
            if (password.length() > 128 || !Secrets.verifyPassword(password, account.password)) {
                synchronized (server.lock) {
                    server.store.audit("senha recusada para " + account.name + " de " + c.address);
                }
                c.error(refusal);
                return;
            }
        }
        Role current;
        try {
            current = server.effectiveRole(account);
        } catch (IOException e) {
            System.err.println("Falha ao consultar o cargo: " + e.getMessage());
            c.error("Não foi possível consultar seu cargo. Tente de novo.");
            return;
        }
        if (!current.isStaff()) {
            c.error("Sua conta vinculada não tem um cargo de equipe ativo.");
            return;
        }
        String token = Secrets.newToken();
        Connection previous = server.online(account.name);
        if (previous != null && previous != c) {
            previous.name = null;
            previous.send(Wire.packet("error", "text", "Sua conta de equipe entrou em outro lugar."));
        }
        synchronized (server.lock) {
            // A conta pode ter sido removida durante as consultas.
            if (server.store.find(account.name) != account) {
                c.error(refusal);
                return;
            }
            account.tokenDigest = Secrets.digest(token);
            account.tokenExpires = now + StaffServer.TOKEN_MILLIS;
            server.store.save();
            server.store.audit("entrada de " + account.name + " como " + current);
            c.role = current;
            c.tag = account.tag;
            c.name = account.name;
        }
        JsonObject ok = c.self("auth_ok");
        ok.addProperty("token", token);
        c.send(ok);
        server.broadcastStaff();
    }

    void changeTag(String text) throws IOException {
        synchronized (server.lock) {
            Account account = c.name == null ? null : server.store.find(c.name);
            if (account == null) {
                c.error("Só a equipe autenticada tem etiqueta personalizada.");
                return;
            }
            account.tag = text;
            c.tag = text;
            server.store.save();
            server.store.audit(account.name + " mudou a etiqueta para \"" + text + "\"");
        }
        c.send(c.self("role"));
        server.broadcastStaff();
    }

    void logout() throws IOException {
        synchronized (server.lock) {
            Account account = c.name == null ? null : server.store.find(c.name);
            if (account != null) {
                account.tokenDigest = "";
                server.store.save();
            }
            c.name = null;
        }
        server.broadcastStaff();
    }
}
