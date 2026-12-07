package comandos;

import Almacenamiento.Directorios;
import Almacenamiento.FCB;
import Almacenamiento.Rutas;
import Almacenamiento.discoVirtual;
import Almacenamiento.permisos;
import java.io.IOException;
import java.util.Map;

public class ln implements Comando {

    private record Destino(int idPadre, String nombre) {
    }

    private final ContextoTerminal contexto;

    public ln(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    /*
     * ¿Qué hace? Crea un enlace duro entre un archivo existente y un nombre
     * nuevo. Ambos nombres comparten el mismo FCB y el mismo contenido: los
     * cambios realizados desde uno se ven desde el otro. Al eliminar uno de
     * los nombres, el archivo permanece mientras queden enlaces.
     */
    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos == null || argumentos.length != 2) {
            throw new IOException("Uso: ln <archivo> <nuevo_enlace>");
        }

        discoVirtual disco = contexto.getDisco();

        synchronized (disco) {
            int idOrigen = Rutas.resolver(contexto, argumentos[0]);
            FCB origen = FCB.leer(disco, idOrigen);
            if (origen.tipo() != FCB.ARCHIVO) {
                throw new IOException("ln solo admite archivos");
            }
            if (!permisos.puedeLeer(
                    origen,
                    contexto.getUsuarioActual(),
                    contexto.getGrupoActual())) {
                throw new IOException("Permiso denegado");
            }

            Destino destino = validarDestino(argumentos[1]);
            Map<String, Integer> entradas = Directorios.leer(
                    disco, destino.idPadre());
            if (entradas.containsKey(destino.nombre())) {
                throw new IOException("El destino ya existe: " + argumentos[1]);
            }

            // Primero se incrementa el contador; si falla el alta del nombre,
            // se restaura para no dejar un enlace fantasma.
            origen.actualizarEnlaces(origen.enlaces() + 1)
                    .guardar(disco, idOrigen);
            try {
                entradas.put(destino.nombre(), idOrigen);
                Directorios.guardar(disco, destino.idPadre(), entradas);
            } catch (IOException error) {
                origen.guardar(disco, idOrigen);
                throw error;
            }

            disco.sincronizar();
            System.out.println("Enlace creado: " + argumentos[1]
                    + " -> " + argumentos[0]);
        }
    }

    private Destino validarDestino(String ruta) throws IOException {
        if (ruta == null || ruta.isBlank() || ruta.endsWith("/")) {
            throw new IOException("Ruta de enlace inválida");
        }

        int separador = ruta.lastIndexOf('/');
        String nombre = separador < 0
                ? ruta
                : ruta.substring(separador + 1);
        String rutaPadre = separador < 0
                ? null
                : separador == 0 ? "/" : ruta.substring(0, separador);

        if (nombre.isBlank() || nombre.equals(".") || nombre.equals("..")) {
            throw new IOException("Nombre de enlace inválido");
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

        return new Destino(idPadre, Directorios.normalizarNombre(nombre));
    }
}
