package comandos;

import Almacenamiento.*;
import java.io.IOException;

public interface ComandoConPermisos extends Comando {


    ContextoTerminal getContexto();

    default void verificarPermiso(
            FCB fcb,
            int permiso) throws IOException {

        ContextoTerminal contexto = getContexto();

        if (!permisos.tienePermiso(
                fcb,
                contexto.getUsuarioActual(),
                contexto.getGrupoActual(),
                permiso)) {

            throw new IOException("Permiso denegado");
        }
    }

    default void verificarPropietario(
            FCB fcb) throws IOException {

        int usuario = getContexto().getUsuarioActual();

        if (!permisos.esRoot(usuario)
                && !permisos.esPropietario(fcb, usuario)) {

            throw new IOException("Permiso denegado");
        }
    }


    default void verificarRoot() throws IOException {

        int usuario = getContexto().getUsuarioActual();

        if (!permisos.esRoot(usuario)) {

            throw new IOException(
                    "Esta operación requiere permisos de root");
        }
    }
}
