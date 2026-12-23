package com.yinclient.moderno.game;

import com.yinclient.moderno.core.Servers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;

import java.net.UnknownHostException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Lista, ping e entrada em servidores; o que muda entre versões fica no {@link ServerLink}. */
final class ServerBrowser implements Servers {

    private final ServerList list = new ServerList(Minecraft.getInstance());
    private final ServerStatusPinger pinger = new ServerStatusPinger();
    private ExecutorService pool;

    ServerBrowser() {
        list.load();
        refresh();
    }

    @Override
    public int size() {
        return list.size();
    }

    @Override
    public String name(int index) {
        return list.get(index).name;
    }

    @Override
    public String address(int index) {
        return list.get(index).ip;
    }

    @Override
    public String motd(int index) {
        ServerData data = list.get(index);
        return data.motd == null ? "" : data.motd.getString();
    }

    @Override
    public String players(int index) {
        ServerData data = list.get(index);
        return data.status == null ? "" : data.status.getString();
    }

    @Override
    public long ping(int index) {
        return list.get(index).ping;
    }

    @Override
    public void add(String name, String address) {
        list.add(ServerLink.create(name, address), false);
        list.save();
        ping(list.get(list.size() - 1));
    }

    @Override
    public void remove(int index) {
        list.remove(list.get(index));
        list.save();
    }

    @Override
    public void refresh() {
        for (int i = 0; i < list.size(); i++) {
            ping(list.get(i));
        }
    }

    /** A consulta do endereço trava quem chama: roda fora da thread do jogo. */
    private void ping(ServerData data) {
        if (pool == null) {
            pool = Executors.newFixedThreadPool(4, task -> {
                Thread thread = new Thread(task, "Yin Client - ping");
                thread.setDaemon(true);
                return thread;
            });
        }
        data.ping = -2;
        data.motd = net.minecraft.network.chat.Component.empty();
        data.status = net.minecraft.network.chat.Component.empty();
        pool.submit(() -> {
            try {
                ServerLink.ping(pinger, data);
            } catch (UnknownHostException e) {
                data.ping = -1;
                data.motd = net.minecraft.network.chat.Component.literal("Endereço não encontrado");
            } catch (Exception e) {
                data.ping = -1;
                data.motd = net.minecraft.network.chat.Component.literal("Sem resposta");
            }
        });
    }

    @Override
    public void poll() {
        pinger.tick();
    }

    @Override
    public void connect(int index) {
        ServerLink.connect(list.get(index));
    }

    @Override
    public void close() {
        if (pool != null) {
            pool.shutdownNow();
            pool = null;
        }
        pinger.removeAll();
    }
}
