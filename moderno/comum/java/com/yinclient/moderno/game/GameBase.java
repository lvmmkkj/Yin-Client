package com.yinclient.moderno.game;

import com.yinclient.moderno.core.ChatButton;
import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.core.Picture;
import com.yinclient.moderno.Pictures;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.io.IOException;
import java.nio.file.Path;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.mixin.BossOverlayAccess;
import com.yinclient.moderno.mixin.OptionAccess;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.yinclient.module.impl.performance.OptionOverride;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.UnaryOperator;

/** A parte da ligação com o jogo que é igual em todas as versões. */
public abstract class GameBase implements Platform {

    private final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();

    static {
        // Copiar imagens usa a área de transferência do Java, que o jogo deixa desligada no Windows.
        if (System.getProperty("os.name", "").startsWith("Windows")) {
            System.setProperty("java.awt.headless", "false");
        }
    }

    protected GameBase() {
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            if (overlay || !taken(message)) {
                return true;
            }
            // Escondida, ela não chega ao evento GAME; AutoGG e afins ainda precisam ver.
            Hooks.chat(message.getString().replaceAll("\u00a7.", ""));
            return false;
        });
        ClientReceiveMessageEvents.MODIFY_GAME.register((message, overlay) -> !overlay && Hooks.highlighted()
                ? Component.literal(com.yinclient.staff.client.ChatWindows.MARK).append(message) : message);
        // As mensagens dos jogadores chegam por outro caminho que os avisos do servidor.
        ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signed, sender, params, at) -> !taken(message));
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) {
                Hooks.chat(message.getString().replaceAll("\u00a7.", ""));
            }
        });
    }

    private static boolean taken(Component message) {
        StringBuilder formatted = new StringBuilder();
        Masks.styled(message, (style, text) -> formatted
                .append(style.getColor() == null ? "\u00a7r"
                        : String.format("\u00a7#%06x", style.getColor().getValue() & 0xFFFFFF))
                .append(style.isBold() ? "\u00a7l" : "").append(style.isItalic() ? "\u00a7o" : "")
                .append(style.isUnderlined() ? "\u00a7n" : "")
                .append(style.isStrikethrough() ? "\u00a7m" : "").append(text));
        return Hooks.takes(message.getString().replaceAll("\u00a7.", ""), formatted.toString());
    }

    /** O estilo de um botão do chat: o clique e a dica mudam entre as versões. */
    protected abstract Style button(Style style, String command, Component help);

    @Override
    public boolean codeDown(int code) {
        return code > 0 && rawKeyDown(code);
    }

    @Override
    public void click() {
        UiSound.click();
    }

    @Override
    public int windowHeight() {
        return Minecraft.getInstance().getWindow().getHeight();
    }

    @Override
    public boolean offlineAccount() {
        net.minecraft.client.User user = Minecraft.getInstance().getUser();
        java.util.UUID id = user.getProfileId();
        String token = user.getAccessToken();
        return id == null || id.version() != 4 || token == null || token.indexOf('.') < 0;
    }

    /** A sessão do launcher e como voltar a ela; só existe depois da primeira troca. */
    private net.minecraft.client.User launcherUser;
    private Runnable launcherSession;
    private String accountKind = "conta do launcher";

    protected abstract net.minecraft.client.User newUser(String name, java.util.UUID id, String token,
                                                         boolean microsoft);

    protected abstract com.mojang.authlib.minecraft.UserApiService userApi(String token);

    /** O serviço de sessão, que mudou de tipo na 26.4. */
    protected abstract Object sessions();

    @Override
    public String accountId() {
        return String.valueOf(Minecraft.getInstance().getUser().getProfileId());
    }

    @Override
    public String accountKind() {
        return accountKind;
    }

    @Override
    public String launcherName() {
        return launcherUser == null ? nickname() : launcherUser.getName();
    }

    @Override
    public boolean launcherAccount() {
        return launcherUser == null || Minecraft.getInstance().getUser() == launcherUser;
    }

    @Override
    public void useOffline(String name) {
        switchTo(newUser(name, com.yinclient.account.AccountList.offlineId(name), "0", false), false);
        accountKind = "offline";
    }

    @Override
    public void useMicrosoft(com.yinclient.account.MinecraftAccount account) {
        java.util.UUID id = java.util.UUID.fromString(account.getId().replaceFirst(
                "^(.{8})-?(.{4})-?(.{4})-?(.{4})-?(.{12})$", "$1-$2-$3-$4-$5"));
        switchTo(newUser(account.getName(), id, account.getToken(), true), true);
        accountKind = "Microsoft";
    }

    @Override
    public void useLauncherAccount() {
        if (launcherSession != null) {
            launcherSession.run();
        }
        accountKind = "conta do launcher";
    }

    private void switchTo(net.minecraft.client.User user, boolean online) {
        Minecraft mc = Minecraft.getInstance();
        com.yinclient.moderno.mixin.AccountAccess access = (com.yinclient.moderno.mixin.AccountAccess) mc;
        if (launcherSession == null) {
            net.minecraft.client.User first = mc.getUser();
            com.mojang.authlib.minecraft.UserApiService api = access.yin$userApi();
            net.minecraft.client.multiplayer.ProfileKeyPairManager keys = access.yin$keys();
            Runnable profile = SessionProfile.save();
            launcherUser = first;
            launcherSession = () -> {
                access.yin$user(first);
                access.yin$userApi(api);
                access.yin$keys(keys);
                profile.run();
            };
        }
        com.mojang.authlib.minecraft.UserApiService api = online ? userApi(user.getAccessToken())
                : com.mojang.authlib.minecraft.UserApiService.OFFLINE;
        access.yin$user(user);
        access.yin$userApi(api);
        // Sem a chave do chat da própria conta, servidores que a exigem recusam a entrada.
        access.yin$keys(online
                ? net.minecraft.client.multiplayer.ProfileKeyPairManager.create(api, user, mc.gameDirectory.toPath())
                : net.minecraft.client.multiplayer.ProfileKeyPairManager.EMPTY_KEY_MANAGER);
        SessionProfile.load(user, api, sessions(), online);
    }

    @Override
    public java.util.Collection<String> offlinePlayers() {
        java.util.List<String> result = new java.util.ArrayList<>();
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null) {
            for (net.minecraft.client.multiplayer.PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
                String name = profileName(info);
                java.util.UUID id = profileId(info);
                if (id != null && id.version() == 3 && name != null && !name.equalsIgnoreCase(nickname())) {
                    result.add(name);
                }
            }
        }
        return result;
    }

    @Override
    public String nickname() {
        return Minecraft.getInstance().getUser().getName();
    }

    @Override
    public float health() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? 0 : player.getHealth();
    }

    @Override
    public String gameVersion() {
        return modVersion("minecraft");
    }

    @Override
    public String clientVersion() {
        return modVersion("yinclient");
    }

    private static String modVersion(String mod) {
        return FabricLoader.getInstance().getModContainer(mod)
                .map(found -> found.getMetadata().getVersion().getFriendlyString()).orElse("?");
    }

    @Override
    public Path gameDirectory() {
        return FabricLoader.getInstance().getGameDir();
    }

    @Override
    public void sendChat(String message) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        Hooks.ownMessage = true;
        try {
            if (message.startsWith("/")) {
                player.connection.sendCommand(message.substring(1));
            } else {
                player.connection.sendChat(message);
            }
        } finally {
            Hooks.ownMessage = false;
        }
    }

    @Override
    public Object rich(String text) {
        MutableComponent line = Component.empty();
        Style style = Style.EMPTY;
        StringBuilder piece = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int icon = c - com.yinclient.staff.client.GlobalChat.FIRST_ICON;
            if (icon >= 0 && icon < 6) {
                if (piece.length() > 0) {
                    line.append(Component.literal(piece.toString()).setStyle(style));
                    piece.setLength(0);
                }
                // Sem cor própria: a imagem sai com as cores dela.
                line.append(com.yinclient.moderno.NameIcon.of(c));
                continue;
            }
            if (c != '\u00a7' || i + 1 >= text.length()) {
                piece.append(c);
                continue;
            }
            char code = Character.toLowerCase(text.charAt(i + 1));
            Style next = style;
            int skip = 1;
            if (code == '#' && i + 8 <= text.length()) {
                try {
                    next = Style.EMPTY.withColor(Integer.parseInt(text.substring(i + 2, i + 8), 16));
                    skip = 7;
                } catch (NumberFormatException e) {
                    next = style;
                }
            } else if (code == 'r') {
                next = Style.EMPTY;
            } else if (code == 'l') {
                next = style.withBold(true);
            } else if (code == 'o') {
                next = style.withItalic(true);
            } else if (code == 'n') {
                next = style.withUnderlined(true);
            } else if (code == 'm') {
                next = style.withStrikethrough(true);
            } else if ("0123456789abcdef".indexOf(code) >= 0) {
                next = Style.EMPTY.withColor(net.minecraft.ChatFormatting.getByCode(code));
            }
            if (piece.length() > 0) {
                line.append(Component.literal(piece.toString()).setStyle(style));
                piece.setLength(0);
            }
            style = next;
            i += skip;
        }
        if (piece.length() > 0) {
            line.append(Component.literal(piece.toString()).setStyle(style));
        }
        return line;
    }

    @Override
    public void ping(float volume) {
        UiSound.ping(volume);
    }

    @Override
    public Object line(String text, ChatButton... buttons) {
        MutableComponent line = Component.literal("[Yin] ").withStyle(style -> style.withColor(0x6C8CFF))
                .append(Component.literal(text).withStyle(style -> style.withColor(0xFFFFFF)));
        for (ChatButton each : buttons) {
            line.append(Component.literal("[" + each.label + "] ").withStyle(style ->
                    button(style.withColor(each.color), each.command, Component.literal(each.help))));
        }
        return line;
    }

    @Override
    public String clipboard() {
        return Minecraft.getInstance().keyboardHandler.getClipboard();
    }

    @Override
    public void clipboard(String text) {
        Minecraft.getInstance().keyboardHandler.setClipboard(text);
    }

    @Override
    public void runLater(Runnable task) {
        Minecraft.getInstance().execute(task);
    }

    @Override
    public Picture picture(byte[] png) throws IOException {
        return Pictures.load(png);
    }

    private static Options options() {
        return Minecraft.getInstance().options;
    }

    /** Troca temporária de uma opção; na gravação o valor é escrito sem os efeitos de uma mudança. */
    protected static <T> OptionOverride<T> override(OptionInstance<T> option, UnaryOperator<T> target) {
        return new OptionOverride<>(option::get, value -> {
            if (Hooks.saving()) {
                ((OptionAccess) (Object) option).yin$setRaw(value);
            } else {
                option.set(value);
            }
        }, target);
    }

    protected static <T> List<OptionOverride<?>> single(OptionInstance<T> option, UnaryOperator<T> target) {
        return Collections.singletonList(override(option, target));
    }

    /** Primeira escolha de uma lista, que nas opções gráficas é a mais leve. */
    protected static <E extends Enum<E>> E lowest(E value) {
        return value.getDeclaringClass().getEnumConstants()[0];
    }

    private static <E extends Enum<E>> E highest(E value) {
        E[] all = value.getDeclaringClass().getEnumConstants();
        return all[all.length - 1];
    }

    /** O ajuste de gráficos muda entre as versões. */
    protected abstract List<OptionOverride<?>> fastGraphics(Options options);

    @Override
    public List<OptionOverride<?>> tweak(Tweak tweak) {
        Options options = options();
        switch (tweak) {
            case CLOUDS:
                return single(options.cloudStatus(), GameBase::lowest);
            case ENTITY_SHADOWS:
                return single(options.entityShadows(), value -> false);
            case SMOOTH_LIGHT:
                return single(options.ambientOcclusion(), value -> false);
            case PARTICLES:
                // A lista de partículas vai de "todas" a "mínimas".
                return single(options.particles(), GameBase::highest);
            case BIOME_BLEND:
                return single(options.biomeBlendRadius(), value -> 0);
            case VSYNC:
                return single(options.enableVsync(), value -> false);
            default:
                return fastGraphics(options);
        }
    }

    @Override
    public OptionOverride<Integer> frameLimit(UnaryOperator<Integer> target) {
        return override(options().framerateLimit(), target);
    }

    @Override
    public OptionOverride<Integer> renderDistance(UnaryOperator<Integer> target) {
        return override(options().renderDistance(), target);
    }

    @Override
    public OptionOverride<Integer> simulationDistance(UnaryOperator<Integer> target) {
        return override(options().simulationDistance(), target);
    }

    @Override
    public boolean windowActive() {
        return Minecraft.getInstance().isWindowActive();
    }

    @Override
    public boolean firstPerson() {
        return options().getCameraType().isFirstPerson();
    }

    @Override
    public String biome() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return null;
        }
        // O texto da chave termina com "minecraft:plains]"; vale para todas as versões.
        String key = mc.level.getBiome(mc.player.blockPosition()).unwrapKey().map(Object::toString).orElse("");
        int end = key.lastIndexOf(']');
        String name = key.substring(key.lastIndexOf(' ') + 1, end < 0 ? key.length() : end);
        return name.isEmpty() ? null : name.substring(name.indexOf(':') + 1);
    }

    /** O horário do dia muda de lugar na versão mais nova. */
    protected abstract long dayTime(net.minecraft.client.multiplayer.ClientLevel level);

    @Override
    public long worldTime() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0 : dayTime(mc.level);
    }

    @Override
    public int difficulty() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 2 : mc.level.getDifficulty().getId();
    }

    @Override
    public int entityCount() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return 0;
        }
        int count = 0;
        for (Entity ignored : mc.level.entitiesForRendering()) {
            count++;
        }
        return count;
    }

    @Override
    public float flySpeed() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !player.getAbilities().instabuild && !player.isSpectator()) {
            return -1;
        }
        return player.getAbilities().getFlyingSpeed();
    }

    @Override
    public void flySpeed(float speed) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            player.getAbilities().setFlyingSpeed(speed);
        }
    }

    @Override
    public boolean holdingPearl() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.getMainHandItem().is(Items.ENDER_PEARL);
    }

    @Override
    public int pearls() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return 0;
        }
        int total = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(Items.ENDER_PEARL)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private final java.util.Map<String, ItemStack> icons = new java.util.HashMap<>();

    @Override
    public Object moduleIcon(String module) {
        ItemStack cached = icons.get(module);
        if (cached != null) {
            return cached;
        }
        try {
            ItemStack stack = new ItemStack(iconItem(module));
            icons.put(module, stack);
            return stack;
        } catch (RuntimeException e) {
            // Os componentes do item podem não estar prontos neste instante (na 26.4, fora de um
            // mundo); a tela desenha outro ícone e tenta de novo no próximo quadro.
            return null;
        }
    }

    private final java.util.Map<String, com.yinclient.moderno.core.Picture> iconPictures = new java.util.HashMap<>();

    @Override
    public boolean canRespawn() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.player != null && mc.player.isDeadOrDying()
                && !mc.level.getLevelData().isHardcore();
    }

    @Override
    public void respawn() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.respawn();
        }
    }

    @Override
    public void mapColors(int left, int top, int size, int[] out) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        // No Nether o teto esconderia tudo: procura a partir da altura do jogador.
        boolean nether = dimension().contains("the_nether");
        int[] above = new int[size];
        net.minecraft.core.BlockPos.MutableBlockPos probe = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int row = -1; row < size; row++) {
            for (int column = 0; column < size; column++) {
                int x = left + column;
                int z = top + row;
                int y = 0;
                int color = 0;
                if (mc.level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
                    y = nether ? (int) Math.floor(mc.player.getY()) + 1 : mc.level.getHeight(
                            net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
                    // shortcut: no máximo 48 blocos para baixo; um vão mais fundo fica vazio no mapa.
                    for (int depth = 0; depth < 48 && color == 0; depth++, y--) {
                        probe.set(x, y - 1, z);
                        color = mc.level.getBlockState(probe).getMapColor(mc.level, probe).col;
                    }
                }
                if (row >= 0) {
                    int factor = y > above[column] ? 255 : y < above[column] ? 180 : 220;
                    out[row * size + column] = color == 0 ? 0 : 0xFF000000 | (color >> 16 & 255) * factor / 255 << 16
                            | (color >> 8 & 255) * factor / 255 << 8 | (color & 255) * factor / 255;
                }
                above[column] = y;
            }
        }
    }

    @Override
    public String resourcePack() {
        String name = "Padrão";
        for (var pack : Minecraft.getInstance().getResourcePackRepository().getSelectedPacks()) {
            if (pack.getId().startsWith("file/")) {
                name = pack.getTitle().getString().replaceAll("(?i)\\.zip$", "");
            }
        }
        return name.length() > 32 ? name.substring(0, 32) : name;
    }

    @Override
    public String dimension() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? "" : mc.level.dimension().toString();
    }

    @Override
    public com.yinclient.moderno.core.Picture moduleIconPicture(String module) {
        if (iconPictures.containsKey(module)) {
            return iconPictures.get(module);
        }
        com.yinclient.moderno.core.Picture picture = null;
        try {
            var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(iconItem(module));
            for (String folder : new String[]{"textures/item/", "textures/block/"}) {
                var file = key.withPath(folder + key.getPath() + ".png");
                var resource = Minecraft.getInstance().getResourceManager().getResource(file);
                if (resource.isPresent()) {
                    try (java.io.InputStream in = resource.get().open()) {
                        picture = picture(in.readAllBytes());
                    }
                    break;
                }
            }
        } catch (Exception e) {
            picture = null;
        }
        iconPictures.put(module, picture);
        return picture;
    }

    private static net.minecraft.world.item.Item iconItem(String name) {
        switch (name) {
            case "ToggleSneak / Sprint": return Items.IRON_BOOTS;
            case "Fullbright": return Items.TORCH;
            case "Keystrokes": return Items.OAK_SIGN;
            case "CPS Counter": return Items.WOODEN_SWORD;
            case "Coordinates": return Items.FILLED_MAP;
            case "ArmorStatus": return Items.DIAMOND_CHESTPLATE;
            case "PotionStatus": return Items.POTION;
            case "Ping Display": return Items.REPEATER;
            case "Session Timer": return Items.CLOCK;
            case "Waypoints": return Items.FILLED_MAP;
            case "AutoTip": return Items.GOLD_INGOT;
            case "AutoFriend": return Items.EMERALD;
            case "Auto Respawn": return Items.TOTEM_OF_UNDYING;
            case "Minimap": return Items.COMPASS;
            case "Pack Display": return Items.BOOK;
            case "AutoWho": return Items.NAME_TAG;
            case "QuickPlay": return Items.ENDER_PEARL;
            case "FOV Changer": return Items.ITEM_FRAME;
            case "Flight Speed": return Items.FIREWORK_STAR;
            case "Screenshot Uploader": return Items.PAINTING;
            case "Zoom": return Items.ENDER_EYE;
            case "Biome Display": return Items.OAK_SAPLING;
            case "Direction HUD": return Items.COMPASS;
            case "Server Address": return Items.NAME_TAG;
            case "Time Changer": return Items.CLOCK;
            case "Weather Changer": return Items.SNOWBALL;
            case "Hurt Cam": return Items.ROTTEN_FLESH;
            case "Block Overlay": return Items.GRASS_BLOCK;
            case "FPS Boost": return Items.REDSTONE;
            case "FPS Display": return Items.COMPARATOR;
            case "Particle Limiter": return Items.BLAZE_POWDER;
            case "Entity Culling": return Items.BRICKS;
            case "Smart Animations": return Items.LAVA_BUCKET;
            case "Render Distance Limiter": return Items.PAINTING;
            case "Reach Display": return Items.FISHING_ROD;
            case "Combo Counter": return Items.IRON_SWORD;
            case "Hitboxes": return Items.GLASS;
            case "Health Tags": return Items.GOLDEN_APPLE;
            case "Crosshair": return Items.ARROW;
            case "Bossbar": return Items.NETHER_STAR;
            case "Scoreboard": return Items.PAPER;
            case "Mouse Strokes": return Items.FEATHER;
            case "Clear Water": return Items.WATER_BUCKET;
            case "Clear Glass": return Items.GLASS_PANE;
            case "Minimal View Bobbing": return Items.LEATHER_BOOTS;
            case "World Info": return Items.BOOK;
            case "AutoGG": return Items.CAKE;
            case "Cosmetics": return Items.LEATHER_CHESTPLATE;
            case "Nick Display": return Items.NAME_TAG;
            case "Chat Background": return Items.WRITABLE_BOOK;
            case "AutoText": return Items.WRITABLE_BOOK;
            case "Cooldowns": return Items.ENDER_PEARL;
            case "Freelook": return Items.SPYGLASS;
            case "Nick Hider": return Items.PLAYER_HEAD;
            case "Skins": return Items.PLAYER_HEAD;
            case "Tab Editor": return Items.GOLDEN_HELMET;
            case "Discord RPC": return Items.JUKEBOX;
            case "Spotify Integration": return Items.MUSIC_DISC_CAT;
            default: return Items.PAPER;
        }
    }

    @Override
    public Object pearlStack() {
        return new ItemStack(Items.ENDER_PEARL);
    }

    @Override
    public void reloadTextures() {
        Minecraft.getInstance().reloadResourcePacks();
    }

    @Override
    public boolean sprinting() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.isSprinting();
    }

    @Override
    public Object world() {
        return Minecraft.getInstance().level;
    }

    @Override
    public EntityKind kind(Object object) {
        Entity entity = (Entity) object;
        if (entity.hasCustomName() || entity.isCurrentlyGlowing() || entity.isVehicle()) {
            return EntityKind.PROTECTED;
        }
        // Pelo nome do registro, que não muda de pacote entre as versões.
        switch (BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath()) {
            case "player":
            case "wither":
            case "ender_dragon":
                return EntityKind.PROTECTED;
            case "item":
            case "experience_orb":
                return EntityKind.DROP;
            case "item_frame":
            case "glow_item_frame":
            case "painting":
                return EntityKind.DECOR;
            default:
                return EntityKind.OTHER;
        }
    }

    @Override
    public double[] bounds(Object entity) {
        AABB box = ((Entity) entity).getBoundingBox();
        return new double[]{box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ};
    }

    @Override
    public boolean opaque(int x, int y, int z) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return false;
        }
        probe.set(x, y, z);
        BlockState state = mc.level.getBlockState(probe);
        return state.canOcclude() && state.isCollisionShapeFullBlock(mc.level, probe);
    }

    /** A consulta de tecla muda de assinatura entre as versões. */
    protected abstract boolean rawKeyDown(int code);

    @Override
    public boolean shiftDown() {
        return rawKeyDown(InputConstants.KEY_LSHIFT) || rawKeyDown(InputConstants.KEY_RSHIFT);
    }

    @Override
    public boolean controlDown() {
        return rawKeyDown(InputConstants.KEY_LCONTROL) || rawKeyDown(InputConstants.KEY_RCONTROL);
    }

    @Override
    public boolean altDown() {
        return rawKeyDown(InputConstants.KEY_LALT) || rawKeyDown(InputConstants.KEY_RALT);
    }

    @Override
    public boolean menuKeyDown() {
        int code = com.yinclient.moderno.module.AppearanceModule.menuCode();
        return rawKeyDown(code > 0 ? code : InputConstants.KEY_RSHIFT);
    }

    @Override
    public int rightShiftCode() {
        return InputConstants.KEY_RSHIFT;
    }

    @Override
    public java.util.function.Supplier<String> startUpdate(java.util.function.BooleanSupplier enabled) {
        java.nio.file.Path jar = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("yinclient")
                .map(mod -> mod.getOrigin().getPaths().get(0)).orElse(null);
        // O nome publicado leva a versão do jogo com que o arquivo foi feito (yinclient-fabric-26.1-x.jar),
        // que nem sempre é a que está rodando: vale a do próprio arquivo instalado.
        String name = jar == null || jar.getFileName() == null ? "" : jar.getFileName().toString();
        com.yinclient.update.AutoUpdate update = new com.yinclient.update.AutoUpdate(
                configDirectory().resolve("yinclient").resolve("atualizacao").toFile(),
                jar == null ? null : jar.toFile(), clientVersion(), name.substring(0, name.lastIndexOf('-') + 1));
        update.start(enabled);
        return update::status;
    }

    @Override
    public boolean hotkeyDown(Hotkey key) {
        switch (key) {
            case Z:
                return rawKeyDown(InputConstants.KEY_Z);
            case X:
                return rawKeyDown(InputConstants.KEY_X);
            case V:
                return rawKeyDown(InputConstants.KEY_V);
            case R:
                return rawKeyDown(InputConstants.KEY_R);
            case G:
                return rawKeyDown(InputConstants.KEY_G);
            case LEFT_ALT:
                return rawKeyDown(InputConstants.KEY_LALT);
            case Y:
                return rawKeyDown(InputConstants.KEY_Y);
            case U:
                return rawKeyDown(InputConstants.KEY_U);
            case J:
                return rawKeyDown(InputConstants.KEY_J);
            default:
                return rawKeyDown(InputConstants.KEY_C);
        }
    }

    private static LocalPlayer self() {
        return Minecraft.getInstance().player;
    }

    private static Equipment piece(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        int max = stack.isDamageableItem() ? stack.getMaxDamage() : 0;
        return new Equipment(stack, max - (max > 0 ? stack.getDamageValue() : 0), max, stack.getCount());
    }

    @Override
    public List<Equipment> equipment(boolean held) {
        LocalPlayer player = self();
        List<Equipment> pieces = new ArrayList<>();
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET, EquipmentSlot.MAINHAND}) {
            if (held || slot != EquipmentSlot.MAINHAND) {
                pieces.add(player == null ? null : piece(player.getItemBySlot(slot)));
            }
        }
        return pieces;
    }

    @Override
    public List<Equipment> sampleEquipment(boolean held) {
        // No menu os itens ainda não têm componentes (só ao entrar num mundo): sem exemplo, em vez de fechar o jogo.
        try {
            return samples(held);
        } catch (RuntimeException e) {
            return new ArrayList<>();
        }
    }

    private List<Equipment> samples(boolean held) {
        List<Equipment> pieces = new ArrayList<>(Arrays.asList(
                piece(new ItemStack(Items.DIAMOND_HELMET)), piece(new ItemStack(Items.DIAMOND_CHESTPLATE)),
                piece(new ItemStack(Items.DIAMOND_LEGGINGS)), piece(new ItemStack(Items.DIAMOND_BOOTS))));
        if (held) {
            pieces.add(piece(new ItemStack(Items.DIAMOND_SWORD)));
        }
        return pieces;
    }

    private static String translated(String key) {
        return Component.translatable(key).getString();
    }

    private static String title(MobEffectInstance effect) {
        String name = translated(effect.getDescriptionId());
        int level = effect.getAmplifier() + 1;
        if (level <= 1) {
            return name;
        }
        String key = "enchantment.level." + level;
        String numeral = translated(key);
        return name + " " + (numeral.equals(key) ? Integer.toString(level) : numeral);
    }

    @Override
    public List<String[]> effects() {
        LocalPlayer player = self();
        if (player == null || player.getActiveEffects().isEmpty()) {
            return Collections.emptyList();
        }
        List<String[]> lines = new ArrayList<>();
        for (MobEffectInstance effect : player.getActiveEffects()) {
            int seconds = effect.getDuration() / 20;
            lines.add(new String[]{title(effect), effect.isInfiniteDuration() ? "Sem fim"
                    : String.format("%d:%02d", seconds / 60, seconds % 60), effect.getDescriptionId()});
        }
        // Ordem fixa para as linhas não trocarem de lugar.
        lines.sort(Comparator.comparing((String[] line) -> line[0]));
        return lines;
    }

    @Override
    public Object player() {
        return self();
    }

    @Override
    public boolean isSelf(Object entity) {
        return entity != null && entity == self();
    }

    @Override
    public int ownHurtTime() {
        return self() == null ? 0 : self().hurtTime;
    }

    @Override
    public int livingId(Object entity) {
        return entity instanceof LivingEntity ? ((LivingEntity) entity).getId() : -1;
    }

    @Override
    public int hurtTime(int id) {
        Minecraft mc = Minecraft.getInstance();
        Entity entity = mc.level == null ? null : mc.level.getEntity(id);
        return entity instanceof LivingEntity ? ((LivingEntity) entity).hurtTime : -1;
    }

    @Override
    public Health health(int id) {
        Minecraft mc = Minecraft.getInstance();
        Entity entity = mc.level == null || id < 0 ? null : mc.level.getEntity(id);
        if (!(entity instanceof LivingEntity) || entity.isRemoved() || entity.isInvisible()
                || entity instanceof net.minecraft.world.entity.decoration.ArmorStand) {
            return null;
        }
        LivingEntity living = (LivingEntity) entity;
        // getName, e não getDisplayName: este passa pelo Health Tags, que chama aqui de novo e fecha o jogo.
        Health health = new Health(living.getName().getString(),
                living instanceof net.minecraft.world.entity.player.Player,
                living.getHealth(), living.getMaxHealth(), living.getAbsorptionAmount());
        health.distance = mc.player == null ? 0 : living.distanceTo(mc.player);
        return health;
    }

    @Override
    public double reachTo(Object entity) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.hitResult instanceof EntityHitResult)
                || ((EntityHitResult) mc.hitResult).getEntity() != entity) {
            return -1;
        }
        return mc.player.getEyePosition().distanceTo(mc.hitResult.getLocation());
    }

    @Override
    public boolean aimingAtLiving() {
        Minecraft mc = Minecraft.getInstance();
        return mc.hitResult instanceof EntityHitResult
                && ((EntityHitResult) mc.hitResult).getEntity() instanceof LivingEntity;
    }

    @Override
    public boolean spectator() {
        return self() != null && self().isSpectator();
    }

    @Override
    public float guiScale() {
        return (float) Minecraft.getInstance().getWindow().getGuiScale();
    }

    @Override
    public float pitch() {
        return self() == null ? 0 : self().getXRot();
    }

    @Override
    public boolean smoothCamera() {
        return options().smoothCamera;
    }

    @Override
    public void smoothCamera(boolean smooth) {
        options().smoothCamera = smooth;
    }

    @Override
    public Runnable thirdPerson() {
        CameraType before = options().getCameraType();
        options().setCameraType(CameraType.THIRD_PERSON_BACK);
        return () -> options().setCameraType(before);
    }

    @Override
    public OptionOverride<Double> gamma(UnaryOperator<Double> target) {
        return raw(options().gamma(), target);
    }

    /** Sempre direto no valor: o jogo recusaria um número fora dos limites do menu. */
    private static <T> OptionOverride<T> raw(OptionInstance<T> option, UnaryOperator<T> target) {
        return new OptionOverride<>(option::get, value -> ((OptionAccess) (Object) option).yin$setRaw(value), target);
    }

    /** Fração do tick já passada neste quadro; a consulta muda entre as versões. */
    protected abstract float partialTick();

    /** As barras de chefe ficam em lugares diferentes conforme a versão. */
    protected abstract BossHealthOverlay bossOverlay();

    @Override
    public boolean lineWidth() {
        return false;
    }

    @Override
    public List<Target> targets() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return Collections.emptyList();
        }
        float partial = partialTick();
        Entity viewer = mc.getCameraEntity();
        List<Target> targets = new ArrayList<>();
        for (Entity entity : mc.level.entitiesForRendering()) {
            String type = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
            if (entity.isInvisible() || "armor_stand".equals(type)
                    || entity == viewer && options().getCameraType().isFirstPerson()) {
                continue;
            }
            Vec3 now = entity.getPosition(partial);
            AABB box = entity.getBoundingBox();
            double dx = now.x - entity.getX();
            double dy = now.y - entity.getY();
            double dz = now.z - entity.getZ();
            Vec3 look = entity.getViewVector(partial);
            targets.add(new Target("player".equals(type), entity instanceof LivingEntity,
                    new double[]{box.minX + dx, box.minY + dy, box.minZ + dz,
                            box.maxX + dx, box.maxY + dy, box.maxZ + dz},
                    new double[]{now.x, now.y + entity.getEyeHeight(), now.z},
                    new double[]{look.x, look.y, look.z}));
        }
        return targets;
    }

    @Override
    public double[] targetBlock() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.getCameraEntity() == null || !(mc.hitResult instanceof BlockHitResult)
                || mc.hitResult.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        BlockPos pos = ((BlockHitResult) mc.hitResult).getBlockPos();
        VoxelShape shape = mc.level.getBlockState(pos)
                .getShape(mc.level, pos, CollisionContext.of(mc.getCameraEntity()));
        if (shape.isEmpty()) {
            return null;
        }
        AABB box = shape.bounds().move(pos);
        return new double[]{box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ};
    }

    @Override
    public Motion motion() {
        LocalPlayer player = self();
        if (player == null) {
            return null;
        }
        Motion motion = new Motion();
        motion.flying = player.getAbilities().flying;
        motion.speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        motion.walkSpeed = player.getAbilities().getWalkingSpeed();
        motion.sprinting = player.isSprinting();
        motion.sneaking = player.isShiftKeyDown();
        motion.bowTicks = player.isUsingItem() && player.getUseItem().getItem() == Items.BOW
                ? player.getTicksUsingItem() : -1;
        motion.scoping = options().getCameraType().isFirstPerson() && player.isScoping();
        motion.effectScale = options().fovEffectScale().get().floatValue();
        return motion;
    }

    @Override
    public OptionOverride<Integer> fieldOfView(UnaryOperator<Integer> target) {
        return raw(options().fov(), target);
    }

    @Override
    public OptionOverride<Boolean> toggleSneak(UnaryOperator<Boolean> target) {
        return override(options().toggleCrouch(), target);
    }

    @Override
    public OptionOverride<Double> damageTilt(UnaryOperator<Double> target) {
        return override(options().damageTiltStrength(), target);
    }

    @Override
    public Sidebar sidebar() {
        return Sidebars.read();
    }

    /** Na ordem das cores do jogo: rosa, azul, vermelho, verde, amarelo, roxo e branco. */
    private static final int[] BOSS_COLORS = {0xFFEC00B8, 0xFF00B7EC, 0xFFEC3500, 0xFF1DEC00,
            0xFFE9EC00, 0xFF7B00EC, 0xFFECECEC};

    @Override
    public List<Boss> bossBars() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return Collections.emptyList();
        }
        List<Boss> bosses = new ArrayList<>();
        for (LerpingBossEvent event : ((BossOverlayAccess) bossOverlay()).yin$events().values()) {
            bosses.add(new Boss(event.getName(), event.getProgress(),
                    BOSS_COLORS[event.getColor().ordinal() % BOSS_COLORS.length]));
        }
        return bosses;
    }

    @Override
    public int particles() {
        try {
            return Integer.parseInt(Minecraft.getInstance().particleEngine.countParticles());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
