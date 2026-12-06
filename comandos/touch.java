package comandos;

import Almacenamiento.Directorios;
import Almacenamiento.FCB;
import Almacenamiento.Rutas;
import Almacenamiento.discoVirtual;
import Almacenamiento.permisos;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class touch implements Comando {

    private final ContextoTerminal contexto;

    private record Destino(int idPadre, String nombre, String ruta) {
    }

    public touch(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos == null || argumentos.length == 0) {
            throw new IOException("Uso: touch <archivo> [archivo...]");
        }

        discoVirtual disco = contexto.getDisco();
        synchronized (disco) {
            List<Destino> destinos = new ArrayList<>();

            for (String ruta : argumentos) {
                destinos.add(validarDestino(ruta));
            }

            for (Destino destino : destinos) {
                Directorios.crearArchivo(
                        disco,
                        destino.idPadre(),
                        destino.nombre(),
                        contexto.getUsuarioActual(),
                        contexto.getGrupoActual());

                System.out.println("Archivo creado: " + destino.ruta());

            }
        }
    }

    private Destino validarDestino(String ruta) throws IOException {
        if (ruta == null || ruta.isBlank() || ruta.endsWith("/")) {
            throw new IOException("Ruta de archivo inválida");
        }

        int separador = ruta.lastIndexOf('/');
        String nombre = separador < 0
                ? ruta
                : ruta.substring(separador + 1);
        String rutaPadre = separador < 0
                ? null
                : separador == 0 ? "/" : ruta.substring(0, separador);

        if (nombre.isBlank() || nombre.equals(".") || nombre.equals("..")) {
            throw new IOException("Nombre de archivo inválido");
        }

        int idPadre = rutaPadre == null
                ? contexto.getDirectorioActual()
                : Rutas.resolver(contexto, rutaPadre);
        FCB padre = FCB.leer(contexto.getDisco(), idPadre);
        if (padre.tipo() != FCB.DIRECTORIO) {
            throw new IOException("El destino no es un directorio");
        }
        if (!permisos.tienePermiso(
                padre,
                contexto.getUsuarioActual(),
                contexto.getGrupoActual(),
                permisos.ESCRITURA | permisos.EJECUCION)) {
            throw new IOException("Permiso denegado");
        }

        
        return new Destino(idPadre, nombre, ruta);
    }
}
