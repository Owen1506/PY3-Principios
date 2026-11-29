package comandos;

import java.io.IOException;

public interface Comando {

    void ejecutar(String[] argumentos)
            throws IOException;
}
