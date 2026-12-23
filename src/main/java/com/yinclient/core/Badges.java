package com.yinclient.core;

import com.yinclient.module.impl.pvp.TabEditor;
import com.yinclient.module.impl.visual.cosmetics.CosmeticAccess;
import com.yinclient.render.NameBadge;
import com.yinclient.render.RoleBadge;
import com.yinclient.staff.client.StaffService;
import com.yinclient.staff.client.TeamList;
import com.yinclient.staff.common.Role;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

import java.util.UUID;

/** O ícone de cada jogador, no Tab e acima da cabeça: suspensão, cargo ou usuário do client. */
final class Badges {

    private final StaffService staff;
    private final TeamList team;
    private final CosmeticAccess access;
    private final TabEditor tabEditor;

    Badges(StaffService staff, TeamList team, CosmeticAccess access, TabEditor tabEditor) {
        this.staff = staff;
        this.team = team;
        this.access = access;
        this.tabEditor = tabEditor;
    }

    /** O ícone de um jogador na lista do Tab, ou {@code null}. */
    NameBadge.Icon tabBadge(NetworkPlayerInfo info) {
        return badge(info.getGameProfile().getName(), info.getGameProfile().getId());
    }

    /** O ícone da própria conta, ou {@code null}. */
    NameBadge.Icon ownBadge() {
        net.minecraft.util.Session session = Minecraft.getMinecraft().getSession();
        return badge(session.getUsername(), session.getProfile().getId());
    }

    /** A suspensão vem antes do cargo, e o cargo antes do ícone de quem usa o client. */
    private NameBadge.Icon badge(String name, UUID id) {
        boolean own = name.equalsIgnoreCase(Minecraft.getMinecraft().getSession().getUsername());
        if (team.isBlocked(name, id) || own && access.isSuspended()) {
            return RoleBadge::drawSuspended;
        }
        final Role role = role(name, id);
        if (role != null) {
            return (x, y) -> RoleBadge.draw(role, x, y);
        }
        if (tabEditor.showsIcon(name)) {
            return (x, y) -> RoleBadge.drawClient(x, y, tabEditor.iconTint());
        }
        return null;
    }

    private Role role(String name, UUID id) {
        if (name.equalsIgnoreCase(Minecraft.getMinecraft().getSession().getUsername()) && staff.getSelf() != null) {
            return staff.getSelf().role;
        }
        StaffService.Member member = staff.find(name);
        if (member == null) {
            member = team.find(id);
        }
        return member == null ? null : member.role;
    }

    /** Depois de o jogo desenhar um nome: acrescenta o ícone do jogador. */
    void onNameLabel(Entity entity, String text, double x, double y, double z, int maxDistance) {
        if (!(entity instanceof EntityPlayer)
                || !text.equals(entity.getDisplayName().getFormattedText())) {
            return;
        }
        Entity viewer = Minecraft.getMinecraft().getRenderManager().livingPlayer;
        if (viewer == null || entity.getDistanceSqToEntity(viewer) > (double) maxDistance * maxDistance) {
            return;
        }
        EntityPlayer player = (EntityPlayer) entity;
        NameBadge.Icon icon = badge(player.getName(), player.getUniqueID());
        if (icon != null) {
            NameBadge.draw(entity, text, x, y, z, icon);
        }
    }
}
