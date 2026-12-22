package com.yinclient.staff.server;

import com.yinclient.staff.common.Role;
import com.yinclient.staff.common.Wire;

import javax.net.ServerSocketFactory;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Locale;

/**
 * Partida do servidor de equipe.
 *
 * <p>Argumentos: {@code --porta N}, {@code --dados <pasta>}, {@code --keystore <arquivo.p12>}
 * (senha em {@code YIN_KEYSTORE_PASSWORD}), {@code --web} e {@code --teste-local}. Sem
 * certificado nem {@code --web} o servidor atende só o próprio computador. Com {@code --web}
 * ele atende por WebSocket atrás de uma hospedagem de sites, que cuida do certificado. Com
 * {@code discord.json} na pasta de dados, os cargos vêm do Discord; com a variável
 * {@code YIN_EQUIPE}, os membros vêm dela.
 */
public final class ServerMain {

    private static final String HELP = "Comandos: adicionar <nick> <cargo> [idDiscord] | cargo <nick> <cargo> | "
            + "discord <nick> <id> | senha <nick> | remover <nick> | lista | sair\n"
            + "Chat global: chat-silenciar <nick> <tempo> [motivo] | chat-banir <nick> [motivo] | "
            + "chat-liberar <nick> | chat-desbanir <nick> | chat-limpar <canal> | chat-punicoes | chat-log\n"
            + "Cargos: ajudante, moderador, desenvolvedor, dono";

    private static final int WEB_PORT = 8080;

    private ServerMain() {
    }

    public static void main(String[] args) throws Exception {
        int port = 0;
        boolean web = false;
        File data = new File("equipe-dados");
        File keystore = null;
        boolean localTest = false;
        for (int i = 0; i < args.length; i++) {
            if ("--teste-local".equals(args[i])) {
                localTest = true;
            } else if ("--web".equals(args[i])) {
                web = true;
            } else if ("--porta".equals(args[i]) && i + 1 < args.length) {
                port = Integer.parseInt(args[++i]);
            } else if ("--dados".equals(args[i]) && i + 1 < args.length) {
                data = new File(args[++i]);
            } else if ("--keystore".equals(args[i]) && i + 1 < args.length) {
                keystore = new File(args[++i]);
            } else {
                throw new IllegalArgumentException("Argumento desconhecido: " + args[i]);
            }
        }
        if (localTest && keystore != null) {
            throw new IllegalArgumentException("--teste-local não confirma contas: não pode atender a rede");
        }
        if (web && keystore != null) {
            throw new IllegalArgumentException("--web não usa certificado: quem cuida dele é a hospedagem");
        }
        if (port == 0) {
            port = web ? WEB_PORT : Wire.DEFAULT_PORT;
        }
        File discord = new File(data, "discord.json");
        RoleSource roles = discord.exists()
                ? DiscordRoles.load(discord, System.getenv("YIN_DISCORD_BOT_TOKEN")) : RoleSource.CONSOLE;
        StaffServer server = new StaffServer(data, localTest ? IdentityCheck.LOCAL_TEST : IdentityCheck.MOJANG,
                roles, localTest ? NickCheck.NONE : NickCheck.MOJANG);
        server.perks = DiscordPerks.fromEnvironment();
        String team = System.getenv("YIN_EQUIPE");
        if (team != null && !team.trim().isEmpty()) {
            System.out.println("Equipe lida de YIN_EQUIPE: " + server.syncTeam(team) + " membro(s).");
        }
        if (DiscordBridge.startFromEnvironment(server.chat()) != null) {
            System.out.println("Ponte do Yin Global com o Discord: conectando ao canal...");
        }
        if (DiscordBot.startFromEnvironment(server.chat(), data) != null) {
            System.out.println("Bot do Discord: conectando ao gateway...");
        }
        boolean open = !localTest && (web || keystore != null);
        ServerSocketFactory factory = keystore == null ? ServerSocketFactory.getDefault() : tls(keystore);
        InetAddress address = open ? InetAddress.getByName("0.0.0.0") : InetAddress.getLoopbackAddress();
        if (web) {
            String header = System.getenv("YIN_IP_HEADER");
            // A Discloud passa pela Cloudflare, que informa nele o endereço de quem se conectou.
            server.useWeb(header == null || header.trim().isEmpty() ? "CF-Connecting-IP" : header.trim());
        }
        server.start(factory, address, port);
        System.out.println("Servidor de equipe na porta " + port + (web ? " por WebSocket"
                : keystore == null ? " (somente neste computador; use --keystore para atender a rede)"
                : " com TLS"));
        System.out.println(roles == RoleSource.CONSOLE ? "Cargos definidos neste console (sem discord.json)."
                : "Cargos lidos do Discord.");
        if (localTest) {
            System.out.println("TESTE LOCAL: contas do Minecraft não são confirmadas.");
        }
        System.out.println(HELP);
        console(server);
    }

    private static void console(StaffServer server) throws IOException, InterruptedException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String line;
        while ((line = in.readLine()) != null) {
            String[] parts = line.trim().split("\\s+");
            String command = parts[0].toLowerCase(Locale.ROOT);
            if ("sair".equals(command)) {
                server.stop();
                return;
            }
            try {
                run(server, command, parts);
            } catch (IllegalArgumentException e) {
                System.out.println(e.getMessage());
            }
        }
        // Sem console (serviço em segundo plano), continua atendendo.
        Thread.currentThread().join();
    }

    private static void run(StaffServer server, String command, String[] parts) throws IOException {
        if ("adicionar".equals(command) && (parts.length == 3 || parts.length == 4)) {
            String password = server.add(parts[1], staffRole(parts[2]), parts.length == 4 ? parts[3] : "");
            System.out.println("Senha de " + parts[1] + " (anote, não será mostrada de novo): " + password);
        } else if ("cargo".equals(command) && parts.length == 3) {
            server.setRole(parts[1], staffRole(parts[2]));
            System.out.println("Cargo atualizado.");
        } else if ("discord".equals(command) && parts.length == 3) {
            server.linkDiscord(parts[1], parts[2]);
            System.out.println("Discord vinculado.");
        } else if ("senha".equals(command) && parts.length == 2) {
            System.out.println("Nova senha: " + server.resetPassword(parts[1]));
        } else if ("remover".equals(command) && parts.length == 2) {
            server.remove(parts[1]);
            System.out.println("Removido.");
        } else if (command.startsWith("chat-")) {
            chat(server, command, parts);
        } else if ("lista".equals(command)) {
            System.out.println(server.describe());
        } else if (!command.isEmpty()) {
            System.out.println(HELP);
        }
    }

    private static void chat(StaffServer server, String command, String[] parts) throws IOException {
        String target = parts.length > 1 ? parts[1] : "";
        if ("chat-silenciar".equals(command) && parts.length >= 3) {
            System.out.println(server.chatModerate("mute", target, parts[2], rest(parts, 3), ""));
        } else if ("chat-banir".equals(command) && parts.length >= 2) {
            System.out.println(server.chatModerate("ban", target, "", rest(parts, 2), ""));
        } else if ("chat-liberar".equals(command) && parts.length == 2) {
            System.out.println(server.chatModerate("unmute", target, "", "", ""));
        } else if ("chat-desbanir".equals(command) && parts.length == 2) {
            System.out.println(server.chatModerate("unban", target, "", "", ""));
        } else if ("chat-limpar".equals(command) && parts.length == 2) {
            System.out.println(server.chatModerate("clear", "", "", "", target));
        } else if ("chat-punicoes".equals(command)) {
            System.out.println(server.chatPenalties());
        } else if ("chat-log".equals(command)) {
            System.out.println(server.chatLog());
        } else {
            System.out.println(HELP);
        }
    }

    private static String rest(String[] parts, int from) {
        StringBuilder result = new StringBuilder();
        for (int i = from; i < parts.length; i++) {
            result.append(i == from ? "" : " ").append(parts[i]);
        }
        return result.toString();
    }

    private static Role staffRole(String text) {
        Role role = Role.parse(text);
        if (!role.isStaff()) {
            throw new IllegalArgumentException("Cargo desconhecido: " + text);
        }
        return role;
    }

    private static ServerSocketFactory tls(File file) throws IOException, GeneralSecurityException {
        String password = System.getenv("YIN_KEYSTORE_PASSWORD");
        if (password == null) {
            throw new IllegalStateException("Defina YIN_KEYSTORE_PASSWORD com a senha do certificado");
        }
        KeyStore store = KeyStore.getInstance("PKCS12");
        try (InputStream in = new FileInputStream(file)) {
            store.load(in, password.toCharArray());
        }
        KeyManagerFactory keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        keys.init(store, password.toCharArray());
        SSLContext context = SSLContext.getInstance("TLSv1.2");
        context.init(keys.getKeyManagers(), null, null);
        return context.getServerSocketFactory();
    }
}
