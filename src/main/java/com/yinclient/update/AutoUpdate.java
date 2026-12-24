package com.yinclient.update;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.function.BooleanSupplier;

/**
 * Procura uma versão nova quando o jogo abre, baixa e confere o arquivo, e deixa a troca
 * para quando o jogo fechar: o Windows não permite substituir um mod em uso.
 */
public final class AutoUpdate {

    private static final String LATEST = "https://api.github.com/repos/lvmmkkj/Yin-Client/releases/latest";
    private static final int MAX_ANSWER = 512 * 1024;
    private static final int MAX_JAR = 30 * 1024 * 1024;
    private static final Logger LOGGER = LogManager.getLogger("YinClient");

    /** Requisição separada para o fluxo poder ser verificado sem rede. */
    interface Fetcher {
        byte[] get(String url, int limit) throws IOException;
    }

    private final File folder;
    private final File installed;
    private final String version;
    private final String prefix;
    private volatile String status = "";

    /**
     * @param folder    onde o arquivo baixado espera
     * @param installed o arquivo do client em uso; fora de um .jar, nada é atualizado
     */
    public AutoUpdate(File folder, File installed, String version) {
        this(folder, installed, version, "yinclient-");
    }

    /** @param prefix o começo do nome do arquivo publicado, que muda no Fabric */
    public AutoUpdate(File folder, File installed, String version, String prefix) {
        this.prefix = prefix;
        this.folder = folder;
        this.installed = installed;
        this.version = version;
    }

    /** Aviso para a tela inicial; vazio quando não há novidade. */
    public String status() {
        return status;
    }

    boolean isSupported() {
        return installed != null && installed.isFile() && Swap.isClientJar(installed.getName());
    }

    /** Verifica em segundo plano; falhas só vão para o log. */
    public void start(final BooleanSupplier enabled) {
        if (!isSupported() || !enabled.getAsBoolean()) {
            return;
        }
        Thread worker = new Thread(() -> {
            try {
                final File fresh = download(HTTP);
                if (fresh != null) {
                    Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                        if (enabled.getAsBoolean()) {
                            apply(fresh);
                        }
                    }, "YinClient-Troca"));
                }
            } catch (IOException | RuntimeException e) {
                LOGGER.warn("Não foi possível procurar atualizações: " + e);
            }
        }, "YinClient-Atualizacao");
        worker.setDaemon(true);
        worker.start();
    }

    /** @return o arquivo novo, já conferido, ou {@code null} se esta é a versão atual */
    File download(Fetcher http) throws IOException {
        Release release = Release.parse(new String(http.get(LATEST, MAX_ANSWER), StandardCharsets.UTF_8), prefix);
        if (!Release.isNewer(release.version, version)) {
            return null;
        }
        byte[] content = http.get(release.address, MAX_JAR);
        if (!release.matches(content)) {
            throw new IOException("O arquivo baixado não confere com o publicado");
        }
        Files.createDirectories(folder.toPath());
        File fresh = new File(folder, release.file);
        Files.write(fresh.toPath(), content);
        status = "Versão " + release.version + " baixada: entra quando você fechar o jogo.";
        LOGGER.info(status);
        return fresh;
    }

    /** Inicia um processo à parte que troca os arquivos depois que o jogo soltar o antigo. */
    private void apply(File fresh) {
        try {
            File helper = new File(folder, "aplicador.jar");
            Files.copy(installed.toPath(), helper.toPath(), StandardCopyOption.REPLACE_EXISTING);
            File bin = new File(System.getProperty("java.home"), "bin");
            File java = new File(bin, "javaw.exe");
            if (!java.isFile()) {
                java = new File(bin, "java");
            }
            File log = new File(folder, "troca.log");
            new ProcessBuilder(java.getAbsolutePath(), "-cp", helper.getAbsolutePath(), Swap.class.getName(),
                    installed.getAbsolutePath(), fresh.getAbsolutePath())
                    .redirectErrorStream(true).redirectOutput(log).start();
        } catch (IOException | RuntimeException e) {
            // Durante o desligamento o registro do jogo já pode ter parado.
            System.err.println("Yin Client: a troca de versão não começou: " + e);
        }
    }

    static final Fetcher HTTP = (url, limit) -> {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setRequestProperty("User-Agent", "YinClient");
        try {
            int status = connection.getResponseCode();
            if (status != 200) {
                throw new IOException("O GitHub respondeu com o código " + status);
            }
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            try (InputStream input = connection.getInputStream()) {
                byte[] buffer = new byte[16384];
                for (int read = input.read(buffer); read >= 0; read = input.read(buffer)) {
                    body.write(buffer, 0, read);
                    if (body.size() > limit) {
                        throw new IOException("Resposta grande demais");
                    }
                }
            }
            return body.toByteArray();
        } finally {
            connection.disconnect();
        }
    };
}
