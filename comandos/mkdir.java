package comandos;

import Almacenamiento.*;
import java.io.IOException;

public class mkdir implements Comando {

    private final ContextoTerminal contexto;

    public mkdir(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos)
            throws IOException {

        if (argumentos.length != 1) {

            throw new IOException(
                    "Uso: mkdir <nombre>");
        }
        FCB padre = FCB.leer(
                contexto.getDisco(),
                contexto.getDirectorioActual());

        if (!permisos.tienePermiso(
                padre,
                contexto.getUsuarioActual(),
                contexto.getGrupoActual(),
                permisos.ESCRITURA | permisos.EJECUCION)) {

            throw new IOException("Permiso denegado");
        }
        Directorios.crearDirectorio(
                contexto.getDisco(),
                contexto.getDirectorioActual(),
                argumentos[0],
                contexto.getUsuarioActual(),
                contexto.getGrupoActual());
    }
}
