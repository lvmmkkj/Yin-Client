package com.yinclient.staff.common;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;

/** Conexão direta: uma mensagem por linha. */
public final class LineChannel implements Channel {

    private final BufferedReader in;
    private final OutputStream out;

    public LineChannel(Socket socket) throws IOException {
        this.in = new BufferedReader(new InputStreamReader(socket.getInputStream(), Wire.UTF_8));
        this.out = socket.getOutputStream();
    }

    @Override
    public String read(int limit) throws IOException {
        return Wire.readLine(in, limit);
    }

    @Override
    public synchronized void write(String message) throws IOException {
        out.write((message + "\n").getBytes(Wire.UTF_8));
        out.flush();
    }
}
