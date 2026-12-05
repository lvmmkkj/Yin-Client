package com.yinclient.module.impl.performance;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.BooleanSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.IBossDisplayData;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityEnderChest;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.tileentity.TileEntitySkull;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Não desenha o que está totalmente escondido atrás de blocos inteiros. Jogadores, chefes e
 * tudo o que tem nome visível ficam de fora, porque o jogo mostra o nome através das paredes.
 */
public class EntityCulling extends Module {

    /** Validade de uma resposta antes de olhar de novo. */
    private static final long FRESH = 150_000_000L;
    /** Uma resposta mais velha que isto não esconde nada. */
    private static final long EXPIRED = 600_000_000L;
    /** Quantas verificações cabem em um tick, para o próprio módulo não pesar. */
    private static final int BUDGET = 60;
    private static final double NEAR = 6 * 6;
    private static final double FAR = 64 * 64;

    private static final class Seen {
        private long checkedAt;
        private boolean hidden;
    }

    private final BooleanSetting entities = register(new BooleanSetting("Mobs, itens e objetos", true));
    private final BooleanSetting blocks = register(new BooleanSetting("Baús, placas e cabeças", true));

    private final Map<Object, Seen> answers = new HashMap<Object, Seen>();
    private int left = BUDGET;
    private int sweep;
    private World world;

    private final Occlusion.Opaque opaque = new Occlusion.Opaque() {
        @Override
        public boolean at(int x, int y, int z) {
            return world.getBlockState(new BlockPos(x, y, z)).getBlock().isOpaqueCube();
        }
    };

    public EntityCulling() {
        super("Entity Culling", "Não desenha mobs e baús escondidos atrás de paredes.", Category.PERFORMANCE);
    }

    @Override
    protected void onTick() {
        left = BUDGET;
        Minecraft mc = Minecraft.getMinecraft();
        if (world != mc.theWorld) {
            world = mc.theWorld;
            answers.clear();
        }
        if (++sweep >= 100) {
            sweep = 0;
            long now = System.nanoTime();
            for (Iterator<Seen> it = answers.values().iterator(); it.hasNext(); ) {
                if (now - it.next().checkedAt > EXPIRED) {
                    it.remove();
                }
            }
        }
    }

    @Override
    protected void onDisable() {
        answers.clear();
        world = null;
    }

    @Override
    protected boolean rendersEntity(Entity entity, double distanceSq) {
        if (!entities.get() || distanceSq < NEAR || distanceSq > FAR || entity instanceof EntityPlayer
                || entity instanceof IBossDisplayData || entity.hasCustomName() || entity.riddenByEntity != null) {
            return true;
        }
        AxisAlignedBB box = entity.getEntityBoundingBox();
        return !hidden(entity, box.minX - 0.2, box.minY - 0.1, box.minZ - 0.2,
                box.maxX + 0.2, box.maxY + 0.4, box.maxZ + 0.2);
    }

    @Override
    protected boolean rendersTileEntity(TileEntity tile, double distanceSq) {
        if (!blocks.get() || distanceSq < NEAR || distanceSq > FAR || !(tile instanceof TileEntityChest
                || tile instanceof TileEntityEnderChest || tile instanceof TileEntitySign
                || tile instanceof TileEntitySkull)) {
            return true;
        }
        BlockPos at = tile.getPos();
        // Folga de um bloco para os lados: um baú duplo passa da própria célula.
        return !hidden(tile, at.getX() - 1, at.getY(), at.getZ() - 1, at.getX() + 2, at.getY() + 1.2,
                at.getZ() + 2);
    }

    private boolean hidden(Object key, double minX, double minY, double minZ, double maxX, double maxY,
                           double maxZ) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        // Na terceira pessoa a câmera está fora do olho; nada é escondido.
        if (world == null || world != mc.theWorld || viewer == null || mc.gameSettings.thirdPersonView != 0) {
            return false;
        }
        long now = System.nanoTime();
        Seen seen = answers.get(key);
        if (seen != null && now - seen.checkedAt < FRESH) {
            return seen.hidden;
        }
        if (left <= 0) {
            return seen != null && now - seen.checkedAt < EXPIRED && seen.hidden;
        }
        left--;
        if (seen == null) {
            seen = new Seen();
            answers.put(key, seen);
        }
        Vec3 eye = viewer.getPositionEyes(1.0F);
        seen.hidden = !Occlusion.visible(opaque, eye.xCoord, eye.yCoord, eye.zCoord,
                minX, minY, minZ, maxX, maxY, maxZ);
        seen.checkedAt = now;
        return seen.hidden;
    }
}
