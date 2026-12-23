package com.yinclient.staff.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.yinclient.staff.common.Role;
import com.yinclient.staff.common.Wire;

import javax.net.ServerSocketFactory;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/**
 * Testes de integração do chat global: sobe o servidor de verdade neste computador (sem
 * consultar a Mojang) e conversa com ele como os clients fazem. Rode com {@code gradlew testeChat}.
 */
public final class ChatServerTest {

    private static int passed;
    private static File data;
    private static StaffServer server;
    private static int port;
    /** Nicks cuja prova na Mojang falha: contas piratas. */
    private static final java.util.Set<String> PIRATES = new java.util.HashSet<String>(
            java.util.Arrays.asList("pirata1", "pirata2", "pirata9", "notch", "fakestaff", "fakealice"));

    public static void main(String[] args) throws Exception {
        data = Files.createTempDirectory("yin-chat-teste").toFile();
        exclusiveCosmetics();
        start();
        String mod = server.add("Moderador1", Role.MODERADOR, "");
        String helper = server.add("Ajudante1", Role.AJUDANTE, "");
        String dev = server.add("Dev1", Role.DESENVOLVEDOR, "");
        String owner = server.add("Dono1", Role.DONO, "");
        server.add("FakeStaff", Role.MODERADOR, "");
        server.add("Ajudante2", Role.AJUDANTE, "");

        // ---------- Autenticação ----------
        Client anonymous = new Client();
        anonymous.send(packet("chat_send", "text", "oi"));
        anonymous.expectNote("confirmar sua conta");
        check("sem prova da Mojang não fala");

        Client alice = Client.member("Alice");
        Client bob = Client.member("Bob");
        alice.join("global");
        bob.join("global");
        check("membro comprovado entra no canal");

        Client legacy = new Client();
        legacy.send(packet("users"));
        legacy.expect("users", p -> true);
        Client old = new Client();
        old.hello("Antigo");
        JsonObject join = packet("join", "nonce", nonce());
        join.addProperty("listed", "1");
        old.send(join);
        legacy.expect("user_add", p -> "antigo".equals(Wire.text(p, "user")));
        check("client antigo continua aparecendo no Tab");

        Client staffLogin = Client.staff("Moderador1", "senha-errada-123");
        staffLogin.expect("error", p -> Wire.text(p, "text").contains("recusado"));
        check("senha de equipe errada é recusada");

        // ---------- Mensagens ----------
        alice.send(packet("chat_send", "text", "&aolá #FF5733mundo <b>x</b>"));
        JsonObject got = bob.expect("chat_msg", p -> "Alice".equals(Wire.text(p, "user")));
        assertTrue(Wire.text(got, "text").equals("&aolá #FF5733mundo x"), "cores mantidas e HTML removido: " + got);
        assertTrue("MEMBRO".equals(Wire.text(got, "role")), "cargo de membro");
        check("mensagem chega com cores e sem HTML");

        Client carol = Client.member("Carol");
        alice.send(packet("chat_send", "text", "só no global"));
        bob.expect("chat_msg", p -> Wire.text(p, "text").equals("só no global"));
        carol.expectNothing("chat_msg");
        check("canais separados");

        Client dave = Client.member("Dave");
        JsonObject history = dave.join("global");
        assertTrue(history.get("list").getAsJsonArray().size() == 2, "histórico com 2 mensagens: " + history);
        check("histórico ao entrar");

        dave.send(packet("chat_online"));
        JsonObject online = dave.expect("chat_online", p -> true);
        assertTrue("3".equals(Wire.text(online, "total")), "3 no global: " + online);
        check("presença por canal");

        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 101; i++) {
            longText.append((char) ('a' + i % 10));
        }
        alice.send(packet("chat_send", "text", longText.toString()));
        alice.expectNote("longa demais");
        alice.send(packet("chat_send", "text", "&a&b&c" + longText.substring(0, 100)));
        bob.expect("chat_msg", p -> Wire.text(p, "text").startsWith("&a&b&c"));
        check("limite de 100 caracteres sem contar cores");

        alice.send(packet("chat_send", "text", "&a&b&c" + longText.substring(0, 100)));
        alice.expectNote("Não repita");
        check("anti-spam de mensagem repetida");

        Client erin = Client.member("Erin");
        erin.join("global");
        for (int i = 0; i < 10; i++) {
            erin.send(packet("chat_send", "text", "mensagem " + i));
            dave.expect("chat_msg", p -> "Erin".equals(Wire.text(p, "user")));
        }
        erin.send(packet("chat_send", "text", "mensagem 11"));
        erin.expectNote("10 mensagens por minuto");
        check("limite de 10 mensagens por minuto");

        alice.send(packet("chat_send", "text", "entra em promo.xyz/gratis"));
        alice.expectNote("Link não permitido");
        alice.send(packet("chat_send", "text", "olha youtube.com/watch?v=1"));
        bob.expect("chat_msg", p -> Wire.text(p, "text").contains("youtube.com"));
        check("links fora da lista liberada são bloqueados");

        Client frank = Client.member("Frank");
        frank.join("global");
        frank.send(packet("chat_send", "text", "seu fdp"));
        frank.expectNote("filtro (1/3)");
        frank.send(packet("chat_send", "text", "p u t a"));
        frank.expectNote("filtro (2/3)");
        frank.send(packet("chat_send", "text", "c4r4lh0"));
        frank.expectNote("silenciado por 10min");
        frank.send(packet("chat_send", "text", "oi gente"));
        frank.expectNote("silenciado por mais");
        check("filtro ofensivo e silêncio automático na 3ª vez");

        // ---------- Moderação ----------
        bob.send(mod("mute", "Alice", "10m", "teste"));
        bob.expectNote("Seu cargo não permite");
        check("membro não modera");

        Client moderator = Client.staff("Moderador1", mod);
        moderator.expect("auth_ok", p -> true);
        moderator.join("global");
        moderator.send(mod("mute", "Alice", "10m", "flood"));
        moderator.expectNote("Alice silenciado por 10min");
        alice.expectNote("Você foi silenciado");
        alice.send(packet("chat_send", "text", "posso falar?"));
        alice.expectNote("silenciado por mais");
        moderator.send(mod("unmute", "Alice", "", ""));
        moderator.expectNote("pode falar de novo");
        alice.send(packet("chat_send", "text", "voltei"));
        bob.expect("chat_msg", p -> Wire.text(p, "text").equals("voltei"));
        check("mute e unmute por moderador");

        Client helperClient = Client.staff("Ajudante1", helper);
        helperClient.expect("auth_ok", p -> true);
        helperClient.send(mod("mute", "Bob", "5m", ""));
        helperClient.expectNote("Seu cargo não permite");
        for (int i = 1; i <= 2; i++) {
            helperClient.send(mod("warn", "Bob", "", "aviso " + i));
            helperClient.expectNote("Aviso " + i + "/3");
            bob.expectNote("Aviso da equipe (" + i + "/3)");
        }
        helperClient.send(mod("warn", "Bob", "", "aviso 3"));
        helperClient.expectNote("silenciado por 1h");
        bob.expectNote("silenciado por 1h");
        bob.send(packet("chat_send", "text", "e agora"));
        bob.expectNote("silenciado por mais");
        check("3 avisos silenciam por 1h");

        Client ownerClient = Client.staff("Dono1", owner);
        ownerClient.expect("auth_ok", p -> true);
        moderator.send(mod("mute", "Dono1", "5m", ""));
        moderator.expectNote("cargo igual ou maior");
        check("moderador não pune cargo igual ou maior");

        ownerClient.send(mod("unmute", "Bob", "", ""));
        ownerClient.expectNote("pode falar de novo");
        ownerClient.send(mod("mute", "Dave", "1h", "dono"));
        ownerClient.expectNote("silenciado");
        moderator.send(mod("unmute", "Dave", "", ""));
        moderator.expectNote("cargo maior");
        ownerClient.send(mod("unmute", "Dave", "", ""));
        ownerClient.expectNote("pode falar de novo");
        check("só o dono (ou quem aplicou) desfaz punição de cargo maior");

        moderator.send(mod("ban", "Carol", "", "spam"));
        moderator.expectNote("Carol banido");
        carol.expectNote("banido do chat global");
        carol.send(packet("chat_join", "ch", "global"));
        carol.expectNote("banido");
        moderator.send(mod("unban", "Carol", "", ""));
        moderator.expectNote("Carol desbanido");
        carol.join("global");
        check("ban e unban");

        moderator.send(mod("clear", "", "", "", "global"));
        moderator.expectNote("Seu cargo não permite");
        Client devClient = Client.staff("Dev1", dev);
        devClient.expect("auth_ok", p -> true);
        devClient.send(mod("clear", "", "", "", "global"));
        devClient.expectNote("limpo");
        bob.expect("chat_clear", p -> "global".equals(Wire.text(p, "ch")));
        JsonObject empty = Client.member("Gina").join("global");
        assertTrue(empty.get("list").getAsJsonArray().size() == 0, "histórico vazio após limpar");
        check("/clear só para ADMIN ou acima");

        bob.send(packet("chat_join", "ch", "staff"));
        bob.expectNote("só da equipe");
        moderator.join("staff");
        bob.drain();
        JsonObject staffSay = packet("chat_send", "text", "reunião");
        staffSay.addProperty("ch", "staff");
        moderator.send(staffSay);
        ownerClient.expect("chat_msg", p -> "staff".equals(Wire.text(p, "ch")));
        helperClient.expect("chat_msg", p -> "staff".equals(Wire.text(p, "ch")));
        bob.expectNothing("chat_msg");
        check("aba Staff para toda a equipe e só para ela");

        // ---------- Equipe sem senha, promoção e /nick ----------
        Client autoHelper = Client.member("Ajudante2");
        autoHelper.expect("staff_auto", p -> "AJUDANTE".equals(Wire.text(p, "role")));
        check("conta original da equipe entra sem senha");

        OTHER_ID.add("Ajudante2");
        Client.member("Ajudante2").expectNothing("staff_auto");
        OTHER_ID.remove("Ajudante2");
        check("nick antigo da equipe em outra conta não herda o cargo");

        moderator.send(promote("Novato", "moderador", true));
        moderator.expectNote("Só o Administrador");
        ownerClient.send(promote("Pirata9", "moderador", true));
        ownerClient.expectNote("não é uma conta original");
        bob.drain();
        ownerClient.send(promote("Novato", "moderador", true));
        ownerClient.expectNote("Novato promovido a MODERADOR");
        bob.expect("chat_announce", p -> "Novato".equals(Wire.text(p, "user")) && "MODERADOR".equals(Wire.text(p, "role")));
        Client novato = Client.member("Novato");
        novato.expect("staff_auto", p -> "MODERADOR".equals(Wire.text(p, "role")));
        check("/promover só do Dono, anúncio no Global e cargo na hora");

        ownerClient.send(promote("Novato", "", false));
        novato.expect("expired", p -> true);
        moderator.expectNote("Novato foi rebaixado");
        check("/rebaixar tira o cargo e avisa a equipe");

        bob.send(nick("", "FakeBob"));
        bob.expectNote("Só a equipe");
        moderator.send(nick("", "Notch"));
        moderator.expectNote("conta original");
        moderator.send(nick("", "FakeNick"));
        moderator.expectNote("Disfarçado como");
        ownerClient.join("global");
        bob.drain();
        ownerClient.drain();
        moderator.send(packet("chat_send", "text", "ninguém me reconhece"));
        JsonObject hidden = bob.expect("chat_msg", p -> Wire.text(p, "text").equals("ninguém me reconhece"));
        assertTrue("FakeNick".equals(Wire.text(hidden, "user")) && "MEMBRO".equals(Wire.text(hidden, "role"))
                && !hidden.has("real"), "disfarce para membro: " + hidden);
        JsonObject seen = ownerClient.expect("chat_msg", p -> Wire.text(p, "text").equals("ninguém me reconhece"));
        assertTrue("Moderador1".equals(Wire.text(seen, "real")), "equipe vê o nick verdadeiro: " + seen);
        moderator.send(nick("", "off"));
        moderator.expectNote("voltou a aparecer");
        check("/nick disfarça a staff, que segue reconhecida pela equipe");

        moderator.send(nick("Alice", "FakeAlice"));
        moderator.expectNote("Alice agora aparece como FakeAlice");
        alice.expectNote("mudou seu nick");
        bob.drain();
        alice.send(packet("chat_send", "text", "nick novo"));
        bob.expect("chat_msg", p -> "FakeAlice".equals(Wire.text(p, "user")));
        moderator.expect("chat_msg", p -> "Alice".equals(Wire.text(p, "real")));
        moderator.send(mod("mute", "FakeAlice", "5m", "teste"));
        moderator.expectNote("Alice silenciado");
        moderator.send(mod("unmute", "Alice", "", ""));
        moderator.expectNote("pode falar de novo");
        Client.pirate("FakeAlice").expectNote("em uso");
        moderator.send(nick("Alice", "off"));
        moderator.expectNote("voltou ao nick verdadeiro");
        check("/nick troca o nick de outro e a moderação acha pelo apelido");

        alice.send(packet("chat_report", "user", "Erin"));
        alice.expectNote("Denúncia registrada");
        moderator.expectNote("Denúncia: ");
        check("denúncia avisa a equipe online");
        bob.send(packet("chat_send", "text", "prova antes da promocao"));
        bob.expect("chat_msg", p -> "prova antes da promocao".equals(Wire.text(p, "text")));
        server.chat().announcePromotion("Bob", Role.AJUDANTE);
        alice.send(packet("chat_report", "user", "Bob"));
        moderator.expectNote("prova antes da promocao");
        check("aviso de promoção não esconde a mensagem denunciada");

        moderator.send(packet("chat_logs"));
        JsonObject logs = moderator.expect("chat_logs", p -> true);
        JsonArray lines = logs.get("list").getAsJsonArray();
        assertTrue(lines.size() >= 8, "registro com as ações: " + lines);
        bob.send(packet("chat_logs"));
        bob.expectNote("Só moderadores");
        assertTrue(new String(Files.readAllBytes(new File(data, "chat.log").toPath()), "UTF-8").contains("baniu Carol"),
                "chat.log em disco");
        check("registro de moderação");

        // ---------- Contas piratas ----------
        Client pirate = Client.pirate("Pirata1");
        JsonObject ready = pirate.expect("chat_ready", p -> "1".equals(Wire.text(p, "off")));
        assertTrue(ready != null, "pronto como pirata");
        pirate.join("global");
        bob.join("global");
        bob.drain();
        pirate.send(packet("chat_send", "text", "sou pirata"));
        JsonObject marked = bob.expect("chat_msg", p -> "Pirata1".equals(Wire.text(p, "user")));
        assertTrue("1".equals(Wire.text(marked, "off")), "mensagem marcada como pirata: " + marked);
        bob.send(packet("chat_online"));
        bob.expect("chat_online", p -> p.toString().contains("~Pirata1"));
        check("conta pirata fala, marcada com ~");

        Client notch = Client.pirate("Notch");
        notch.expectNote("conta original");
        notch.expectNothing("chat_ready");
        check("pirata não usa nick de conta original");

        Client fakeOwner = Client.pirate("FakeStaff");
        fakeOwner.expectNote("da equipe");
        check("pirata não usa nick da equipe");

        Client twin = Client.pirate("pirata1");
        twin.expectNote("Já tem alguém");
        check("pirata não usa nick de quem já está no chat");

        Client silent = new Client();
        silent.hello("Pirata2");
        silent.send(packet("join", "nonce", nonce()));
        silent.expect("unlisted", p -> true);
        silent.expectNothing("chat_ready");
        check("client sem o chat ligado não entra como pirata");

        moderator.send(mod("ban", "Pirata1", "", "evasão"));
        moderator.expectNote("Pirata1 banido");
        Client evader = Client.pirate("Pirata2");
        evader.expectNote("banido do chat global: evasão");
        moderator.send(mod("unban", "Pirata1", "", ""));
        moderator.expectNote("desbanido");
        Client.pirate("Pirata2").expect("chat_ready", p -> true);
        check("ban de pirata vale para o computador, não só o nick");

        // ---------- Discord ----------
        assertTrue(DiscordBot.presence(0, 1, 1, null).contains("1 jogador online"), "um jogador");
        assertTrue(DiscordBot.presence(2, 0, 3, null).contains("Ninguém"), "servidor vazio");
        assertTrue(DiscordBot.presence(1, 2, 5, "1.0").contains("Pico de hoje: 5 jogadores"), "pico");
        assertTrue(DiscordBot.presence(1, 5, 5, "1.0").contains("Versão 1.0"), "sem pico repetido");
        for (int step = 1; step < 20; step += 2) {
            assertTrue(!DiscordBot.presence(step, 0, 0, null).isEmpty(), "sem versão também alterna");
        }
        check("status do bot alterna jogadores e novidades");

        final java.util.List<String> discord = java.util.Collections.synchronizedList(new java.util.ArrayList<String>());
        server.chat().discord(new ChatHub.DiscordSide() {
            @Override
            public void message(JsonObject message) {
                discord.add("msg:" + Wire.text(message, "text"));
            }

            @Override
            public void punished(String action, String user, long until, String reason, String by) {
                discord.add(action + ":" + user);
            }
        });
        Client ivan = Client.member("Ivan");
        ivan.join("global");
        ivan.send(packet("chat_send", "text", "oi discord"));
        ivan.expect("chat_msg", p -> "oi discord".equals(Wire.text(p, "text")));
        assertTrue(discord.contains("msg:oi discord"), "Global vai para o Discord: " + discord);
        check("mensagem do Global vai para o Discord");

        assertTrue(server.chat().fromDiscord("Fulano", "111111111111111111", "olá do discord"), "aceita");
        ivan.expect("chat_discord", p -> "olá do discord".equals(Wire.text(p, "text"))
                && "Fulano".equals(Wire.text(p, "user")));
        check("mensagem do Discord chega ao Global");

        ivan.send(packet("chat_link"));
        String linkNote = Wire.text(ivan.expectNote("!vincular"), "text");
        java.util.regex.Matcher code = java.util.regex.Pattern.compile("(\\d{6})").matcher(linkNote);
        assertTrue(code.find(), "código de vínculo: " + linkNote);
        assertTrue(server.chat().confirmLink("000000".equals(code.group(1)) ? "999999" : "000000",
                "222", "x") == null, "código errado recusado");
        assertTrue("Ivan".equals(server.chat().confirmLink(code.group(1), "222222222222222222", "IvanDC")),
                "código certo vincula");
        ivan.expectNote("Discord vinculado");
        check("vínculo do nick com o Discord por código");
        ivan.send(packet("chat_link"));
        code = java.util.regex.Pattern.compile("(\\d{6})").matcher(Wire.text(ivan.expectNote("!vincular"), "text"));
        assertTrue(code.find(), "segundo código");
        for (int i = 0; i < 5; i++) {
            server.chat().confirmLink("000000".equals(code.group(1)) ? "999999" : "000000", "333333333333333333", "x");
        }
        assertTrue(server.chat().confirmLink(code.group(1), "333333333333333333", "x") == null,
                "depois de cinco erros nem o código certo passa");
        check("adivinhar o código do vínculo é limitado");

        moderator.send(mod("mute", "Ivan", "10m", "teste"));
        moderator.expectNote("silenciado");
        assertTrue(discord.contains("mute:Ivan"), "silêncio vai para o Discord: " + discord);
        assertTrue(!server.chat().fromDiscord("IvanDC", "222222222222222222", "fugindo"), "silenciado não fala pelo Discord");
        check("silêncio no Yin vale no Discord");

        moderator.send(mod("unmute", "Ivan", "", ""));
        moderator.expectNote("pode falar");
        server.chat().moderateFromDiscord("mute", "Ivan", 600000, "castigo", "ModDC");
        ivan.expectNote("silenciado no chat global");
        assertTrue(java.util.Collections.frequency(discord, "mute:Ivan") == 1, "não volta ao Discord: " + discord);
        check("castigo no Discord silencia no Yin sem eco");

        server.chat().moderateFromDiscord("unmute", "Ivan", 0, "", "ModDC");
        assertTrue(server.chat().commandFromDiscord("222222222222222222", "!ban Bob x") == null,
                "membro comum não modera pelo Discord");
        server.chat().discord(null);
        check("comandos do Discord só para a equipe vinculada");

        Client newbie = Client.member("Novato");
        newbie.join("global");
        ownerClient.expect("chat_announce", p -> "welcome".equals(Wire.text(p, "kind"))
                && "Novato".equals(Wire.text(p, "user")));
        newbie.send(packet("chat_leave"));
        Client again = Client.member("Novato");
        again.join("global");
        ownerClient.expectNothing("chat_announce");
        check("aviso de primeira vez no Global, uma vez só");

        JsonObject rename = packet("chat_rolename", "role", "dono");
        rename.addProperty("name", "Fundador");
        moderator.send(rename);
        moderator.expectNote("Só o dono");
        ownerClient.send(rename);
        ownerClient.expect("chat_names", p -> "Fundador".equals(Wire.text(p.getAsJsonObject("names"), "DONO")));
        ownerClient.expectNote("renomeado");
        check("só o dono renomeia cargos e todos recebem o nome");

        // ---------- Persistência ----------
        ownerClient.send(mod("ban", "Hank", "", "persistente"));
        ownerClient.expectNote("Hank banido");
        server.stop();
        start();
        Client hank = Client.member("Hank");
        hank.send(packet("chat_join", "ch", "global"));
        hank.expectNote("banido do chat global: persistente");
        check("banimento continua depois de reiniciar");

        assertTrue(server.chatModerate("unban", "Hank", "", "", "").contains("desbanido"), "console desbane");
        check("console modera como dono");

        final java.util.List<String> said = new java.util.ArrayList<String>();
        com.yinclient.staff.client.StaffService service = new com.yinclient.staff.client.StaffService(
                java.nio.file.Files.createTempDirectory("yin-aviso").toFile(), "127.0.0.1:" + port,
                new com.yinclient.staff.client.StaffService.Game() {
                    public String playerName() {
                        return "Ajudante2";
                    }

                    public void prove(String proofId) {
                    }
                }, new java.util.function.Consumer<String>() {
                    public void accept(String text) {
                        said.add(text);
                    }
                });
        service.setChat(true);
        for (int round = 0; round < 3; round++) {
            for (int i = 0; i < 500 && service.getSelf() == null; i++) {
                service.tick();
                Thread.sleep(10);
            }
            assertTrue(service.getSelf() != null, "reconheceu a equipe na conexão " + (round + 1));
            if (round < 2) {
                service.accountChanged();
            }
        }
        service.shutdown();
        assertTrue(said.size() == 1, "aviso de cargo uma vez só, veio " + said);
        check("reconectar não repete o aviso de cargo");

        skinsAndSession();

        server.stop();
        System.out.println("\nTODOS OS " + passed + " TESTES PASSARAM");
        System.exit(0);
    }

    /** Nicks que passaram a pertencer a outra conta na Mojang. */
    private static final java.util.Set<String> OTHER_ID = new java.util.HashSet<String>();

    private static void start() throws IOException {
        server = new StaffServer(data,
                (name, proof) -> PIRATES.contains(name.toLowerCase(java.util.Locale.ROOT)) ? null
                        : OTHER_ID.contains(name) ? "outra-conta" : "id-" + name.toLowerCase(java.util.Locale.ROOT),
                RoleSource.CONSOLE, name -> !name.toLowerCase(java.util.Locale.ROOT).startsWith("pirata")
                        && !name.toLowerCase(java.util.Locale.ROOT).startsWith("fake"));
        server.relaxLimitsForTests();
        port = server.start(ServerSocketFactory.getDefault(), InetAddress.getLoopbackAddress(), 0);
    }

    /** Os pedidos de skin e a vida de uma sessão de equipe: entrar, etiqueta, voltar e sair. */
    private static void skinsAndSession() throws Exception {
        String password = server.add("FakeMod", Role.MODERADOR, "");
        Client staff = Client.staff("FakeMod", password);
        String token = Wire.text(staff.expect("auth_ok", p -> true), "token");

        java.io.ByteArrayOutputStream png = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(64, 64,
                java.awt.image.BufferedImage.TYPE_INT_ARGB), "png", png);
        Client owner = Client.member("FakeSkin");
        JsonObject set = packet("skin_set", "user", "FakeSkin");
        set.addProperty("key", nonce() + nonce());
        set.addProperty("png", java.util.Base64.getEncoder().encodeToString(png.toByteArray()));
        owner.send(set);
        owner.expect("skin_ok", p -> true);
        owner.send(packet("skin_find", "names", "FakeSkin"));
        JsonArray found = owner.expect("skins", p -> true).get("list").getAsJsonArray();
        assertTrue(found.size() == 1, "skin publicada é encontrada: " + found);
        owner.send(packet("skin_get", "hash", Wire.text(found.get(0).getAsJsonObject(), "hash")));
        owner.expect("skin", p -> !Wire.text(p, "png").isEmpty());
        check("skin é publicada, encontrada e baixada");

        owner.send(packet("skin_report", "user", "FakeSkin"));
        owner.expect("skin_note", p -> Wire.text(p, "text").contains("registrada"));
        staff.expect("skin_note", p -> Wire.text(p, "text").contains("denunciada"));
        owner.send(packet("skin_remove", "user", "FakeSkin"));
        owner.expect("skin_note", p -> Wire.text(p, "text").contains("moderadores"));
        staff.send(packet("skin_remove", "user", "FakeSkin"));
        staff.expect("skin_note", p -> Wire.text(p, "text").contains("removida"));
        check("denúncia avisa a equipe e só moderador remove skin");

        staff.send(packet("tag", "text", "Guarda"));
        staff.expect("role", p -> "Guarda".equals(Wire.text(p, "tag")));
        check("equipe muda a própria etiqueta");

        Client back = resume("FakeMod", token);
        back.expect("auth_ok", p -> "Guarda".equals(Wire.text(p, "tag")));
        check("sessão volta pelo token, sem senha");

        Client again = Client.staff("FakeMod", password);
        String renewed = Wire.text(again.expect("auth_ok", p -> true), "token");
        again.send(packet("logout"));
        again.send(packet("ping"));
        again.expect("pong", p -> true);
        resume("FakeMod", renewed).expect("expired", p -> true);
        check("sair invalida o token");
    }

    private static Client resume(String name, String token) throws IOException {
        Client client = new Client();
        client.hello(name);
        JsonObject resume = packet("resume", "token", token);
        resume.addProperty("nonce", nonce());
        client.send(resume);
        return client;
    }

    private static void exclusiveCosmetics() {
        assertTrue(perks("{\"premium_since\":\"2026-01-01\",\"roles\":[]}"), "booster libera");
        assertTrue(perks("{\"premium_since\":null,\"roles\":[\"1\"]}"), "cargo de apoiador libera");
        assertTrue(!perks("{\"premium_since\":null,\"roles\":[\"2\"]}"), "outro cargo não libera");
        assertTrue(!com.yinclient.module.impl.visual.cosmetics.CosmeticAccess.unlocked("Ouro VIP"), "VIP bloqueado");
        com.google.gson.JsonObject old = new com.google.gson.JsonParser()
                .parse("{\"Asas\":\"Anjo\",\"Estilo: asas\":\"Pixel\"}").getAsJsonObject();
        com.yinclient.module.impl.visual.cosmetics.Slot.migrateStyles(old);
        assertTrue("Anjo Pixel".equals(old.get("Asas").getAsString()), "estilo Pixel antigo mantido");
        check("cosméticos exclusivos só para booster e apoiador");

        assertTrue(com.yinclient.staff.common.ChatText.matches("vip, Loja", "[VIP] oi"), "palavra entra");
        assertTrue(!com.yinclient.staff.common.ChatText.matches("vip, ,", "bom dia"), "vazia não entra");
        check("janela de chat filtra por palavra");
    }

    private static boolean perks(String member) {
        return DiscordPerks.supporter(new com.google.gson.JsonParser().parse(member).getAsJsonObject(), "1");
    }

    private static void check(String name) {
        passed++;
        System.out.println("ok - " + name);
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            fail(message);
        }
    }

    private static void fail(String message) {
        System.out.println("FALHOU: " + message);
        System.exit(1);
    }

    private static JsonObject packet(String type) {
        return Wire.packet(type);
    }

    private static JsonObject packet(String type, String key, String value) {
        return Wire.packet(type, key, value);
    }

    private static JsonObject mod(String action, String user, String time, String reason) {
        return mod(action, user, time, reason, "");
    }

    private static JsonObject mod(String action, String user, String time, String reason, String channel) {
        JsonObject packet = Wire.packet("chat_mod", "action", action);
        packet.addProperty("user", user);
        packet.addProperty("time", time);
        packet.addProperty("reason", reason);
        packet.addProperty("ch", channel);
        return packet;
    }

    private static JsonObject promote(String user, String role, boolean up) {
        JsonObject packet = Wire.packet(up ? "chat_promote" : "chat_demote", "user", user);
        packet.addProperty("role", role);
        return packet;
    }

    private static JsonObject nick(String user, String nick) {
        JsonObject packet = Wire.packet("chat_nick", "user", user);
        packet.addProperty("nick", nick);
        return packet;
    }

    private static String nonce() {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < 32; i++) {
            result.append("0123456789abcdef".charAt((int) (Math.random() * 16)));
        }
        return result.toString();
    }

    /** Um client falando o protocolo de linhas. */
    private static final class Client {

        private final Socket socket;
        private final Writer out;
        final BlockingQueue<JsonObject> inbox = new LinkedBlockingQueue<JsonObject>();

        Client() throws IOException {
            socket = new Socket(InetAddress.getLoopbackAddress(), port);
            out = new OutputStreamWriter(socket.getOutputStream(), Wire.UTF_8);
            final BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), Wire.UTF_8));
            Thread reader = new Thread(() -> {
                try {
                    String line;
                    while ((line = in.readLine()) != null) {
                        JsonObject packet = Wire.parse(line);
                        if (packet != null) {
                            inbox.add(packet);
                        }
                    }
                } catch (IOException ignored) {
                    // Fim do teste.
                }
            });
            reader.setDaemon(true);
            reader.start();
        }

        static Client member(String name) throws IOException {
            Client client = new Client();
            client.hello(name);
            client.send(packet("join", "nonce", nonce()));
            client.expect("chat_ready", p -> name.equals(Wire.text(p, "user")));
            return client;
        }

        /** Sem prova da Mojang, pedindo o chat global. */
        static Client pirate(String name) throws IOException {
            Client client = new Client();
            client.hello(name);
            JsonObject join = packet("join", "nonce", nonce());
            join.addProperty("chat", "1");
            client.send(join);
            return client;
        }

        static Client staff(String name, String password) throws IOException {
            Client client = new Client();
            client.hello(name);
            JsonObject login = packet("login", "pass", password);
            login.addProperty("nonce", nonce());
            client.send(login);
            return client;
        }

        void hello(String name) throws IOException {
            send(packet("hello", "user", name));
            expect("challenge", p -> true);
        }

        JsonObject join(String channel) throws IOException {
            send(packet("chat_join", "ch", channel));
            return expect("chat_history", p -> channel.equals(Wire.text(p, "ch")));
        }

        void send(JsonObject packet) throws IOException {
            out.write(packet.toString() + "\n");
            out.flush();
        }

        JsonObject expectNote(String text) {
            return expect("chat_note", p -> Wire.text(p, "text").contains(text));
        }

        JsonObject expect(String type, Predicate<JsonObject> test) {
            long end = System.currentTimeMillis() + 5000;
            StringBuilder seen = new StringBuilder();
            try {
                while (System.currentTimeMillis() < end) {
                    JsonObject packet = inbox.poll(end - System.currentTimeMillis(), TimeUnit.MILLISECONDS);
                    if (packet == null) {
                        break;
                    }
                    if (type.equals(Wire.text(packet, "t")) && test.test(packet)) {
                        return packet;
                    }
                    seen.append("\n  ").append(packet);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            fail("esperava " + type + "; recebeu:" + seen);
            return null;
        }

        void drain() {
            inbox.clear();
        }

        void expectNothing(String type) throws InterruptedException {
            Thread.sleep(300);
            for (JsonElement element : inbox.toArray(new JsonElement[0])) {
                if (type.equals(Wire.text(element.getAsJsonObject(), "t"))) {
                    fail("não esperava " + type + ": " + element);
                }
            }
            inbox.clear();
        }
    }
}
