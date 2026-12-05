package com.yinclient.staff.common;

import java.io.IOException;

/** Uma conexão que troca mensagens de texto de uma linha, qualquer que seja o transporte. */
public interface Channel {

    /** @return a próxima mensagem, ou {@code null} no fim da conexão. */
    String read(int limit) throws IOException;

    /** Envia uma mensagem. Pode ser chamado de mais de uma thread. */
    void write(String message) throws IOException;
}
