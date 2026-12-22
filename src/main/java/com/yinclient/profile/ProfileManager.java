package com.yinclient.profile;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.yinclient.module.ModuleManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Perfis gravados em {@code <raiz>/profiles/<nome>.json}. Cada gravação mantém uma cópia
 * {@code .bak}; arquivos corrompidos são renomeados, nunca apagados.
 *
 * <p>Operações inválidas lançam {@link IllegalArgumentException}; falhas de disco,
 * {@link IOException}.
 */
public class ProfileManager {

    public static final String DEFAULT_PROFILE = "default";

    private static final int SAVE_DELAY_TICKS = 40;
    private static final int RETRY_DELAY_TICKS = 200;
    private static final String EXTENSION = ".json";
    private static final String BACKUP = ".bak";
    private static final long MAX_IMPORT_BYTES = 1024 * 1024;
    private static final String[] OFF_ON_IMPORT = {"AutoGG", "AutoTexto", "AutoText", "Discord RPC"};
    private static final Charset UTF_8 = Charset.forName("UTF-8");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Pattern VALID_NAME = Pattern.compile("[\\p{L}\\p{N} _-]{1,32}");
    private static final Pattern RESERVED_NAME = Pattern.compile("(?i)con|prn|aux|nul|com\\d|lpt\\d");
    private static final Logger LOGGER = LogManager.getLogger("YinClient");

    private final Path profilesDir;
    private final Path stateFile;
    private final Path sharedDir;
    private final ModuleManager modules;
    private String activeName = DEFAULT_PROFILE;
    /** Endereço do servidor para o perfil que entra sozinho nele. */
    private final Map<String, String> servers = new HashMap<String, String>();
    /** Falso até o perfil ativo ser lido, para nunca sobrescrever o que não foi carregado. */
    private boolean writable;
    private boolean applying;
    /** Ticks até o salvamento automático; zero quando não há alterações pendentes. */
    private int saveCountdown;

    public ProfileManager(File rootDir, ModuleManager modules) {
        this.profilesDir = rootDir.toPath().resolve("profiles");
        this.stateFile = rootDir.toPath().resolve("client.json");
        this.sharedDir = rootDir.toPath().resolve("compartilhados");
        this.modules = modules;
        modules.setChangeListener(new Runnable() {
            @Override
            public void run() {
                markDirty();
            }
        });
    }

    /** Carrega o último perfil usado. Chamar depois de registrar todos os módulos. */
    public void load() {
        String stored = readActiveName();
        try {
            String name = stored == null ? null : find(stored);
            activeName = name == null ? DEFAULT_PROFILE : name;
            apply(read(activeName));
            writable = true;
            writeState();
        } catch (IOException e) {
            LOGGER.error("Não foi possível carregar o perfil " + activeName
                    + "; as alterações desta sessão não serão salvas nele", e);
        }
    }

    /** O perfil que entra sozinho neste servidor, ou {@code null}. */
    public String profileFor(String address) {
        return servers.get(serverKey(address));
    }

    /** @param name perfil a usar no servidor, ou {@code null} para desfazer. */
    public void bindServer(String address, String name) throws IOException {
        String key = serverKey(address);
        if (name == null) {
            servers.remove(key);
        } else {
            servers.put(key, require(name));
        }
        writeState();
    }

    /** "Host", "host" e "host:25565" são o mesmo servidor. */
    private static String serverKey(String address) {
        return address.trim().toLowerCase(Locale.ROOT).replaceFirst(":25565$", "");
    }

    public String getActiveName() {
        return activeName;
    }

    /** Nomes dos perfis em ordem alfabética, sempre incluindo o padrão. */
    public List<String> list() throws IOException {
        Set<String> names = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        names.add(DEFAULT_PROFILE);
        String[] files = profilesDir.toFile().list();
        if (files == null) {
            if (Files.exists(profilesDir)) {
                throw new IOException("Não foi possível listar " + profilesDir);
            }
        } else {
            for (String file : files) {
                String base = file.endsWith(BACKUP) ? file.substring(0, file.length() - BACKUP.length()) : file;
                if (base.endsWith(EXTENSION)) {
                    names.add(base.substring(0, base.length() - EXTENSION.length()));
                }
            }
        }
        return new ArrayList<String>(names);
    }

    /** Quando o perfil foi gravado pela última vez, em milissegundos; zero se nunca. */
    public long lastModified(String name) {
        return file(name).toFile().lastModified();
    }

    public void markDirty() {
        if (!applying) {
            saveCountdown = SAVE_DELAY_TICKS;
        }
    }

    public void tick() {
        if (saveCountdown > 0 && --saveCountdown == 0) {
            save();
        }
    }

    /** Grava o perfil ativo agora. Chamar ao sair de menus e ao fechar o jogo. */
    public boolean save() {
        if (!writable) {
            return false;
        }
        try {
            write(file(activeName), Profile.capture(modules));
            saveCountdown = 0;
            return true;
        } catch (IOException e) {
            LOGGER.error("Falha ao salvar o perfil " + activeName, e);
            saveCountdown = RETRY_DELAY_TICKS;
            return false;
        }
    }

    public void switchTo(String name) throws IOException {
        String target = require(name);
        if (target.equals(activeName) && writable) {
            return;
        }
        if (writable && !save()) {
            throw new IOException("O perfil atual não pôde ser salvo; troca cancelada");
        }
        Profile profile = read(target);
        apply(profile);
        activeName = target;
        writable = true;
        saveCountdown = 0;
        writeState();
    }

    /** @param fromCurrent copia o estado atual; caso contrário cria um perfil limpo. */
    public void create(String name, boolean fromCurrent) throws IOException {
        String newName = validateNewName(name);
        write(file(newName), fromCurrent ? Profile.capture(modules) : Profile.empty());
    }

    /**
     * Entra em um perfil pronto, criando-o na primeira vez. Depois disso ele é um perfil
     * comum: os ajustes feitos nele são mantidos.
     */
    public String usePreset(Preset preset) throws IOException {
        String existing = find(preset.title());
        if (existing == null) {
            if (writable && !save()) {
                throw new IOException("O perfil atual não pôde ser salvo; troca cancelada");
            }
            existing = preset.title();
            write(file(existing), preset.build(modules));
        }
        switchTo(existing);
        return existing;
    }

    public void duplicate(String source, String name) throws IOException {
        Profile profile = snapshot(require(source));
        write(file(validateNewName(name)), profile);
    }

    public void rename(String oldName, String name) throws IOException {
        String source = requireRemovable(oldName);
        String target = cleanName(name);
        String existing = find(target);
        if (existing != null && !existing.equals(source)) {
            throw new IllegalArgumentException("Já existe um perfil chamado " + existing);
        }
        if (target.equals(source)) {
            return;
        }
        boolean active = source.equals(activeName);
        if (active && writable && !save()) {
            throw new IOException("O perfil atual não pôde ser salvo; renomeação cancelada");
        }
        renameFile(file(source), file(target));
        renameFile(backup(file(source)), backup(file(target)));
        if (active) {
            activeName = target;
        }
        for (Map.Entry<String, String> server : servers.entrySet()) {
            if (server.getValue().equals(source)) {
                server.setValue(target);
            }
        }
        writeState();
    }

    public void delete(String name) throws IOException {
        String target = requireRemovable(name);
        if (target.equals(activeName)) {
            switchTo(DEFAULT_PROFILE);
        }
        Files.deleteIfExists(file(target));
        Files.deleteIfExists(backup(file(target)));
        if (servers.values().removeAll(Collections.singleton(target))) {
            writeState();
        }
    }

    public void exportProfile(String name, File destination) throws IOException {
        write(destination.toPath().toAbsolutePath(), snapshot(require(name)));
    }

    public void importProfile(File source, String name) throws IOException {
        if (source.length() > MAX_IMPORT_BYTES) {
            throw new IllegalArgumentException("Arquivo grande demais para ser um perfil");
        }
        Profile profile = parse(source.toPath());
        // Um perfil de outra pessoa não pode começar enviando mensagens nem publicando por você.
        profile.disable(OFF_ON_IMPORT);
        write(file(validateNewName(name)), profile);
    }

    /** Pasta usada para trocar perfis com outras pessoas. */
    public File sharedDirectory() throws IOException {
        Files.createDirectories(sharedDir);
        return sharedDir.toFile();
    }

    /** Arquivos de perfil na pasta compartilhada, em ordem alfabética. */
    public List<String> listShared() throws IOException {
        Set<String> names = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        String[] files = sharedDirectory().list();
        if (files == null) {
            throw new IOException("Não foi possível listar " + sharedDir);
        }
        for (String file : files) {
            if (file.endsWith(EXTENSION)) {
                names.add(file);
            }
        }
        return new ArrayList<String>(names);
    }

    /** @return o nome do arquivo gravado na pasta compartilhada, sem sobrescrever outro. */
    public String share(String name) throws IOException {
        String source = require(name);
        File directory = sharedDirectory();
        File target = new File(directory, source + EXTENSION);
        for (int i = 2; target.exists(); i++) {
            target = new File(directory, source + " " + i + EXTENSION);
        }
        exportProfile(source, target);
        return target.getName();
    }

    /** @return o nome do perfil criado a partir do arquivo da pasta compartilhada. */
    public String importShared(String fileName) throws IOException {
        if (!listShared().contains(fileName)) {
            throw new IllegalArgumentException("Arquivo não encontrado: " + fileName);
        }
        String base = fileName.substring(0, fileName.length() - EXTENSION.length())
                .replaceAll("[^\\p{L}\\p{N} _-]", " ").trim();
        if (base.isEmpty()) {
            base = "importado";
        }
        base = base.substring(0, Math.min(26, base.length())).trim();
        String name = base;
        for (int i = 2; find(name) != null || RESERVED_NAME.matcher(name).matches(); i++) {
            name = base + " " + i;
        }
        importProfile(new File(sharedDirectory(), fileName), name);
        return name;
    }

    private Profile snapshot(String name) throws IOException {
        return name.equals(activeName) && writable ? Profile.capture(modules) : read(name);
    }

    private void apply(Profile profile) {
        applying = true;
        try {
            profile.apply(modules);
        } finally {
            applying = false;
        }
    }

    /** Lê um perfil, recuperando do backup ou recriando o padrão se estiver corrompido. */
    private Profile read(String name) throws IOException {
        Path main = file(name);
        for (Path candidate : new Path[]{main, backup(main)}) {
            if (!Files.exists(candidate)) {
                continue;
            }
            try {
                Profile profile = parse(candidate);
                if (!candidate.equals(main)) {
                    LOGGER.warn("Perfil " + name + " recuperado do backup");
                    write(main, profile);
                }
                return profile;
            } catch (IllegalArgumentException e) {
                quarantine(candidate, e);
            }
        }
        Profile profile = Profile.empty();
        write(main, profile);
        return profile;
    }

    private static Profile parse(Path path) throws IOException {
        String text = new String(Files.readAllBytes(path), UTF_8);
        try {
            return Profile.fromJson(new JsonParser().parse(text));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Perfil inválido: " + path.getFileName(), e);
        }
    }

    private static void quarantine(Path path, Exception cause) throws IOException {
        Path target = path.resolveSibling(path.getFileName() + ".corrupt-" + System.currentTimeMillis());
        LOGGER.error("Arquivo corrompido movido para " + target.getFileName(), cause);
        Files.move(path, target);
    }

    private static void write(Path path, Profile profile) throws IOException {
        if (Files.exists(path)) {
            try {
                parse(path);
                Files.copy(path, backup(path), StandardCopyOption.REPLACE_EXISTING);
            } catch (IllegalArgumentException e) {
                // Um arquivo inválido não pode substituir o último backup bom.
                quarantine(path, e);
            }
        }
        writeAtomically(path, GSON.toJson(profile.toJson()));
    }

    private static void writeAtomically(Path path, String text) throws IOException {
        Files.createDirectories(path.getParent());
        Path temp = path.resolveSibling(path.getFileName() + ".tmp");
        Files.write(temp, text.getBytes(UTF_8));
        try {
            Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void renameFile(Path source, Path target) throws IOException {
        if (Files.exists(source)) {
            // O passo intermediário permite mudar apenas maiúsculas e minúsculas no Windows.
            Path temp = source.resolveSibling(source.getFileName() + ".renaming");
            Files.move(source, temp);
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private String readActiveName() {
        if (!Files.exists(stateFile)) {
            return null;
        }
        try {
            String text = new String(Files.readAllBytes(stateFile), UTF_8);
            JsonObject state = new JsonParser().parse(text).getAsJsonObject();
            if (state.has("servers")) {
                for (Map.Entry<String, JsonElement> server : state.getAsJsonObject("servers").entrySet()) {
                    servers.put(server.getKey(), server.getValue().getAsString());
                }
            }
            return state.get("activeProfile").getAsString();
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("client.json ilegível; usando o perfil padrão", e);
            return null;
        }
    }

    /** Falhar aqui só afeta qual perfil abre na próxima vez, então apenas registra. */
    private void writeState() {
        JsonObject state = new JsonObject();
        state.addProperty("activeProfile", activeName);
        state.add("servers", GSON.toJsonTree(servers));
        try {
            writeAtomically(stateFile, GSON.toJson(state));
        } catch (IOException e) {
            LOGGER.error("Falha ao gravar client.json", e);
        }
    }

    private String find(String name) throws IOException {
        for (String existing : list()) {
            if (existing.equalsIgnoreCase(name)) {
                return existing;
            }
        }
        return null;
    }

    private String require(String name) throws IOException {
        String existing = find(name);
        if (existing == null) {
            throw new IllegalArgumentException("Perfil inexistente: " + name);
        }
        return existing;
    }

    private String requireRemovable(String name) throws IOException {
        String existing = require(name);
        if (existing.equalsIgnoreCase(DEFAULT_PROFILE)) {
            throw new IllegalArgumentException("O perfil padrão não pode ser excluído nem renomeado");
        }
        return existing;
    }

    private String validateNewName(String name) throws IOException {
        String clean = cleanName(name);
        if (find(clean) != null) {
            throw new IllegalArgumentException("Já existe um perfil chamado " + clean);
        }
        return clean;
    }

    private static String cleanName(String name) {
        String clean = name == null ? "" : name.trim();
        if (!VALID_NAME.matcher(clean).matches() || RESERVED_NAME.matcher(clean).matches()) {
            throw new IllegalArgumentException("Nome de perfil inválido: use até 32 letras, números, espaços, _ ou -");
        }
        return clean;
    }

    private Path file(String name) {
        return profilesDir.resolve(name + EXTENSION);
    }

    private static Path backup(Path path) {
        return path.resolveSibling(path.getFileName() + BACKUP);
    }
}
