package comandos;

import Almacenamiento.Rutas;
import java.io.IOException;

public class pwd implements Comando {

    private final ContextoTerminal contexto;

    public pwd(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos != null && argumentos.length != 0) {
            throw new IOException("Uso: pwd");
        }

        System.out.println(Rutas.obtenerRuta(
                contexto.getDisco(),
                contexto.getDirectorioActual()));
    }
}
