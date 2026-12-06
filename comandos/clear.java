package comandos;

import java.io.IOException;

/*
 * ¿Qué hace?
 * Limpia la pantalla de la consola con la secuencia ANSI de borrado.
 *
 * ¿Quién lo llama?
 * terminal.java mediante el comando clear.
 */
public class clear implements Comando {

    public clear(ContextoTerminal contexto) {
        // El contexto no se usa, pero se recibe para seguir el mismo
        // contrato que el resto de comandos.
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos != null && argumentos.length != 0) {
            throw new IOException("Uso: clear");
        }

        System.out.print("\033[H\033[2J");
        System.out.flush();
    }
}
