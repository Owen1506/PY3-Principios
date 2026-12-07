package comandos;

import Almacenamiento.*;
import java.io.IOException;

public class mkdir implements ComandoConPermisos {

    private final ContextoTerminal contexto;

    public mkdir(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public ContextoTerminal getContexto() {
        return contexto;
    }

    @Override
    public void ejecutar(String[] argumentos)
            throws IOException {

        // Validar argumentos.
        if (argumentos == null || argumentos.length == 0) {

            throw new IOException(
                    "Uso: mkdir <nombre> [nombre...]");
        }

        discoVirtual disco = contexto.getDisco();

        synchronized (disco) {

            int idPadre = contexto.getDirectorioActual();

            int usuario = contexto.getUsuarioActual();

            int grupo = contexto.getGrupoActual();

            // Obtener el FCB del directorio padre.
            FCB padre = FCB.leer(disco, idPadre);

            // Verificar que sea un directorio.
            if (padre.tipo() != FCB.DIRECTORIO) {

                throw new IOException(
                        "El elemento actual no es un directorio");
            }

            // Verificar permisos de escritura y ejecución.
            verificarPermiso(
                    padre,
                    permisos.ESCRITURA | permisos.EJECUCION);

            // Crear cada directorio solicitado.
            for (String nombre : argumentos) {

                Directorios.crearDirectorio(
                        disco,
                        idPadre,
                        nombre,
                        usuario,
                        grupo);
            }
        }
    }
}
