package com.yinclient.account;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Executa o login em segundo plano, sem travar o jogo. As contas autenticadas duram
 * até o jogo fechar: nenhum token é gravado em disco.
 */
public final class MicrosoftLogin {

    private static final Logger LOGGER = LogManager.getLogger("YinClient");

    private final MicrosoftAuth auth = new MicrosoftAuth(Http.DEFAULT);
    private final List<MinecraftAccount> accounts = new CopyOnWriteArrayList<MinecraftAccount>();
    private volatile Thread worker;
    private volatile String status = "";
    private volatile String userCode;
    private volatile String verificationUrl;
    private volatile boolean opened;

    public List<MinecraftAccount> getAccounts() {
        return new ArrayList<MinecraftAccount>(accounts);
    }

    public boolean isRunning() {
        return worker != null;
    }

    /** Andamento ou resultado da última tentativa. */
    public String getStatus() {
        return status;
    }

    /** Código a digitar no site, ou {@code null} enquanto não houver. */
    public String getUserCode() {
        return userCode;
    }

    public String getVerificationUrl() {
        return verificationUrl;
    }

    /** O endereço, uma vez só por código: a tela abre o site sozinha. */
    public synchronized String takeUrlToOpen() {
        if (userCode == null || opened) {
            return null;
        }
        opened = true;
        return verificationUrl;
    }

    public synchronized void start() {
        if (worker != null) {
            return;
        }
        status = "Pedindo um código à Microsoft...";
        Thread thread = new Thread(this::run, "Yin Client - login");
        thread.setDaemon(true);
        worker = thread;
        thread.start();
    }

    public synchronized void cancel() {
        Thread thread = worker;
        if (thread != null) {
            worker = null;
            userCode = null;
            status = "Login cancelado.";
            thread.interrupt();
        }
    }

    public void forget(MinecraftAccount account) {
        accounts.remove(account);
    }

    private void run() {
        try {
            MicrosoftAuth.DeviceCode code = auth.requestCode();
            if (!publish(code.userCode, code.verificationUrl, "Digite o código no site da Microsoft.")) {
                return;
            }
            long deadline = System.currentTimeMillis() + code.expiresSeconds * 1000L;
            int interval = code.intervalSeconds;
            while (System.currentTimeMillis() < deadline) {
                Thread.sleep(interval * 1000L);
                MicrosoftAuth.Poll poll = auth.poll(code);
                if (poll.slowDown) {
                    interval += 5;
                } else if (poll.token != null) {
                    publish(null, null, "Entrando no Minecraft...");
                    add(auth.signIn(poll.token));
                    return;
                }
            }
            finish("O código expirou. Comece de novo.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            LOGGER.warn("Login da Microsoft não concluído: " + e.getMessage());
            finish(e.getMessage());
        } catch (RuntimeException e) {
            LOGGER.warn("Resposta inesperada no login da Microsoft: " + e.getClass().getSimpleName());
            finish("Resposta inesperada no login. Tente de novo.");
        }
    }

    /** Devolve false se esta tentativa foi cancelada. */
    private synchronized boolean publish(String code, String url, String message) {
        if (worker != Thread.currentThread()) {
            return false;
        }
        userCode = code;
        verificationUrl = url;
        opened = false;
        status = message;
        return true;
    }

    private synchronized void add(MinecraftAccount account) {
        if (worker != Thread.currentThread()) {
            return;
        }
        for (MinecraftAccount existing : accounts) {
            if (existing.getId().equals(account.getId())) {
                accounts.remove(existing);
            }
        }
        accounts.add(account);
        finish("Conta " + account.getName() + " adicionada. Clique em Usar.");
    }

    private synchronized void finish(String message) {
        if (worker == Thread.currentThread()) {
            worker = null;
            userCode = null;
            status = message;
        }
    }
}
