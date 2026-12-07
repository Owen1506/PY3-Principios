package comandos;

import Almacenamiento.Contenido;
import Almacenamiento.FCB;
import Almacenamiento.Rutas;
import Almacenamiento.TablaArchivosAbiertos;
import Almacenamiento.permisos;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class cat implements Comando {

    private final ContextoTerminal contexto;

    public cat(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos == null || argumentos.length != 1) {
            throw new IOException("Uso: cat <archivo>");
        }

        int id;
        int sesion = contexto.getIdSesion();
        TablaArchivosAbiertos tabla = contexto.getDisco().getTablaArchivosAbiertos();

        synchronized (contexto.getDisco()) {
            id = Rutas.resolver(contexto, argumentos[0]);
            FCB archivo = FCB.leer(contexto.getDisco(), id);
            if (archivo.tipo() != FCB.ARCHIVO) {
                throw new IOException("La ruta no corresponde a un archivo");
            }
            if (!permisos.puedeLeer(
                    archivo,
                    contexto.getUsuarioActual(),
                    contexto.getGrupoActual())) {
                throw new IOException("Permiso denegado");
            }

            tabla.abrir(id, sesion, TablaArchivosAbiertos.Modo.LECTURA);
        }

        try {
            String contenido = new String(
                    Contenido.leer(contexto.getDisco(), id),
                    StandardCharsets.UTF_8);
            System.out.print(contenido);
            if (!contenido.isEmpty()
                    && !contenido.endsWith("\n")
                    && !contenido.endsWith("\r")) {
                System.out.println();
            }
        } finally {
            tabla.cerrar(id, sesion, TablaArchivosAbiertos.Modo.LECTURA);
        }
    }
}
