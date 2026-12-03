package comandos;

import Almacenamiento.FCB;
import Almacenamiento.Rutas;
import Almacenamiento.permisos;
import java.io.IOException;

public class cd implements Comando {

    private final ContextoTerminal contexto;

    public cd(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos == null || argumentos.length != 1) {
            throw new IOException("Uso: cd <directorio>");
        }

        int destino = Rutas.resolver(contexto, argumentos[0]);
        FCB directorio = FCB.leer(contexto.getDisco(), destino);
        if (directorio.tipo() != FCB.DIRECTORIO) {
            throw new IOException("La ruta no corresponde a un directorio");
        }
        if (!permisos.puedeEjecutar(
                directorio,
                contexto.getUsuarioActual(),
                contexto.getGrupoActual())) {
            throw new IOException("Permiso denegado");
        }

        contexto.setDirectorioActual(destino);
    }
}
