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
 * (senha em {@code YIN_KEYSTORE_PASSWORD}) e {@code --teste-local}. Sem certificado o servidor
 * atende só o próprio computador. Com {@code discord.json} na pasta de dados, os cargos vêm
 * do Discord.
 */
public final class ServerMain {

    private static final String HELP = "Comandos: adicionar <nick> <cargo> [idDiscord] | cargo <nick> <cargo> | "
            + "discord <nick> <id> | senha <nick> | remover <nick> | lista | sair\n"
            + "Cargos: ajudante, moderador, desenvolvedor, dono";

    private ServerMain() {
    }

    public static void main(String[] args) throws Exception {
        int port = Wire.DEFAULT_PORT;
        File data = new File("equipe-dados");
        File keystore = null;
        boolean localTest = false;
        for (int i = 0; i < args.length; i++) {
            if ("--teste-local".equals(args[i])) {
                localTest = true;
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
        File discord = new File(data, "discord.json");
        RoleSource roles = discord.exists()
                ? DiscordRoles.load(discord, System.getenv("YIN_DISCORD_BOT_TOKEN")) : RoleSource.CONSOLE;
        StaffServer server = new StaffServer(data, localTest ? IdentityCheck.LOCAL_TEST : IdentityCheck.MOJANG,
                roles);
        ServerSocketFactory factory = keystore == null ? ServerSocketFactory.getDefault() : tls(keystore);
        InetAddress address = keystore == null ? InetAddress.getLoopbackAddress() : InetAddress.getByName("0.0.0.0");
        server.start(factory, address, port);
        System.out.println("Servidor de equipe na porta " + port + (keystore == null
                ? " (somente neste computador; use --keystore para atender a rede)" : " com TLS"));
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
        } else if ("lista".equals(command)) {
            System.out.println(server.describe());
        } else if (!command.isEmpty()) {
            System.out.println(HELP);
        }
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
