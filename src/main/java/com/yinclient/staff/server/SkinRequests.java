package com.yinclient.staff.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.yinclient.staff.common.Wire;
import java.io.IOException;
import java.util.Base64;

/** Pedidos de skin de uma conexão. */
final class SkinRequests {

    private final StaffServer server;
    private final Connection c;

    SkinRequests(StaffServer server, Connection c) {
        this.server = server;
        this.c = c;
    }

    void handle(String type, JsonObject packet) throws IOException {
        long now = System.currentTimeMillis();
        String user = Wire.text(packet, "user");
        if ("skin_find".equals(type)) {
            find(Wire.text(packet, "names"));
        } else if ("skin_get".equals(type)) {
            String hash = Wire.text(packet, "hash");
            byte[] image = server.skins.read(hash);
            if (image != null) {
                JsonObject reply = Wire.packet("skin", "hash", hash);
                reply.addProperty("png", Base64.getEncoder().encodeToString(image));
                c.send(reply);
            }
        } else if ("skin_set".equals(type)) {
            String refusal;
            if (!c.allowed(server.skinsByAddress, server.skinsUnknown, now)) {
                refusal = "Muitas trocas de skin. Espere alguns minutos.";
            } else {
                byte[] png;
                try {
                    png = Base64.getDecoder().decode(Wire.text(packet, "png"));
                } catch (IllegalArgumentException e) {
                    png = null;
                }
                refusal = server.skins.publish(user, Wire.text(packet, "key"), png, "1".equals(Wire.text(packet, "thin")));
            }
            c.send(refusal == null ? Wire.packet("skin_ok", "user", user)
                    : Wire.packet("skin_refused", "text", refusal));
        } else if ("skin_clear".equals(type)) {
            if (server.skins.withdraw(user, Wire.text(packet, "key"))) {
                c.send(Wire.packet("skin_cleared", "user", user));
            }
        } else if ("skin_report".equals(type)) {
            report(user, now);
        } else if ("skin_remove".equals(type) || "skin_release".equals(type)) {
            moderate(user, "skin_release".equals(type), "1".equals(Wire.text(packet, "ban")));
        }
    }

    private void find(String names) {
        JsonArray list = new JsonArray();
        String[] wanted = names.split(",", Wire.NAMES_PER_QUERY + 1);
        for (int i = 0; i < Math.min(wanted.length, Wire.NAMES_PER_QUERY); i++) {
            SkinRegistry.Skin skin = server.skins.shared(wanted[i]);
            if (skin != null) {
                JsonObject entry = new JsonObject();
                entry.addProperty("user", skin.name);
                entry.addProperty("hash", skin.hash);
                entry.addProperty("thin", skin.thin ? "1" : "");
                list.add(entry);
            }
        }
        JsonObject reply = Wire.packet("skins", "asked", names);
        reply.add("list", list);
        c.send(reply);
    }

    private void report(String user, long now) throws IOException {
        if (!c.allowed(server.reportsByAddress, server.reportsUnknown, now)) {
            c.send(Wire.packet("skin_note", "text", "Muitas denúncias. Espere alguns minutos."));
            return;
        }
        String from = c.address;
        int count = server.skins.report(user, from.isEmpty() ? "conexão " + System.identityHashCode(c) : from);
        if (count == 0) {
            c.send(Wire.packet("skin_note", "text", user + " não está compartilhando skin."));
            return;
        }
        c.send(Wire.packet("skin_note", "text", "Denúncia registrada."));
        String warning = "Skin denunciada: " + user + " (" + count + "). Use /skinremover ou /skinbanir.";
        System.out.println("Skin denunciada: " + user + " (" + count + ")");
        for (Connection connection : server.connections) {
            if (connection.moderates()) {
                connection.send(Wire.packet("skin_note", "text", warning));
            }
        }
    }

    private void moderate(String user, boolean release, boolean ban) throws IOException {
        String staff = c.name;
        if (!c.moderates() || !Wire.validName(user)) {
            c.send(Wire.packet("skin_note", "text", "Só moderadores autenticados podem fazer isso."));
            return;
        }
        boolean done = release ? server.skins.release(user) : server.skins.remove(user, ban);
        if (done) {
            synchronized (server.lock) {
                server.store.audit(staff + (release ? " liberou o nick " : ban ? " bloqueou a skin de "
                        : " removeu a skin de ") + user);
            }
        }
        c.send(Wire.packet("skin_note", "text", !done ? "Não há registro de skin para " + user + "."
                : release ? "Nick " + user + " liberado." : ban ? user + " bloqueado."
                : "Skin de " + user + " removida."));
    }
}
