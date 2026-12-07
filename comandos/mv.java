package comandos;

import Almacenamiento.Directorios;
import Almacenamiento.FCB;
import Almacenamiento.Rutas;
import Almacenamiento.discoVirtual;
import Almacenamiento.permisos;
import java.io.IOException;
import java.util.Map;

public class mv implements ComandoConPermisos {

    private record RutaElemento(String padre, String nombre) {
    }

    private final ContextoTerminal contexto;

    public mv(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public ContextoTerminal getContexto() {
        return contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos == null || argumentos.length != 2) {
            throw new IOException("Uso: mv <origen> <destino>");
        }

        discoVirtual disco = contexto.getDisco();
        synchronized (disco) {
            RutaElemento origen = separarRuta(argumentos[0]);
            boolean origenTerminaEnSeparador = argumentos[0].endsWith("/");
            int idPadreOrigen = Rutas.resolver(contexto, origen.padre());
            FCB padreOrigen = FCB.leer(disco, idPadreOrigen);
            verificarDirectorio(padreOrigen);
            verificarPermiso(
                    padreOrigen, permisos.ESCRITURA | permisos.EJECUCION);

            Map<String, Integer> entradasOrigen =
                    Directorios.leer(disco, idPadreOrigen);
            String nombreOrigen = Directorios.normalizarNombre(origen.nombre());
            Integer idElemento = entradasOrigen.get(nombreOrigen);
            if (idElemento == null) {
                throw new IOException("No existe el elemento: " + argumentos[0]);
            }
            if (idElemento < 4) {
                throw new IOException("No se puede mover una estructura protegida");
            }
            if (origenTerminaEnSeparador
                    && FCB.leer(disco, idElemento).tipo() != FCB.DIRECTORIO) {
                throw new IOException("La ruta de origen no es un directorio");
            }

            int idPadreDestino;
            String nombreDestino;
            boolean destinoEsDirectorio = false;
            Integer idDestino = null;
            boolean destinoTerminaEnSeparador = argumentos[1].endsWith("/");
            try {
                idDestino = Rutas.resolver(contexto, argumentos[1]);
                destinoEsDirectorio = FCB.leer(disco, idDestino).tipo()
                        == FCB.DIRECTORIO;
            } catch (IOException noResuelto) {
                idDestino = null;
            }

            if (destinoTerminaEnSeparador
                    && idDestino != null
                    && !destinoEsDirectorio) {
                throw new IOException("El destino no es un directorio");
            }
            if (idDestino == null && destinoTerminaEnSeparador) {
                throw new IOException(
                        "El directorio de destino no existe: " + argumentos[1]);
            }
            if (destinoEsDirectorio) {
                idPadreDestino = idDestino;
                nombreDestino = nombreOrigen;
            } else {
                RutaElemento destino = separarRuta(argumentos[1]);
                idPadreDestino = Rutas.resolver(contexto, destino.padre());
                nombreDestino = Directorios.normalizarNombre(destino.nombre());
            }

            FCB padreDestino = FCB.leer(disco, idPadreDestino);
            verificarDirectorio(padreDestino);
            verificarPermiso(
                    padreDestino, permisos.ESCRITURA | permisos.EJECUCION);

            Map<String, Integer> entradasDestino =
                    Directorios.leer(disco, idPadreDestino);
            Integer existente = entradasDestino.get(nombreDestino);
            if (existente != null) {
                if (existente.equals(idElemento)
                        && idPadreOrigen == idPadreDestino) {
                    return;
                }
                throw new IOException("El destino ya existe: " + argumentos[1]);
            }

            Directorios.moverEntrada(
                    disco,
                    idPadreOrigen,
                    nombreOrigen,
                    idPadreDestino,
                    nombreDestino);
            System.out.println("Elemento movido: " + argumentos[0]
                    + " -> " + argumentos[1]);
        }
    }

    private static RutaElemento separarRuta(String ruta) throws IOException {
        if (ruta == null || ruta.isBlank()) {
            throw new IOException("Ruta inválida");
        }
        String limpia = ruta;
        while (limpia.length() > 1 && limpia.endsWith("/")) {
            limpia = limpia.substring(0, limpia.length() - 1);
        }
        int separador = limpia.lastIndexOf('/');
        String nombre = separador < 0
                ? limpia
                : limpia.substring(separador + 1);
        String padre = separador < 0
                ? "."
                : separador == 0 ? "/" : limpia.substring(0, separador);
        if (nombre.isBlank() || nombre.equals(".") || nombre.equals("..")) {
            throw new IOException("Ruta de origen o destino inválida");
        }
        return new RutaElemento(padre, nombre);
    }

    private static void verificarDirectorio(FCB fcb) throws IOException {
        if (fcb.tipo() != FCB.DIRECTORIO) {
            throw new IOException("El destino no es un directorio");
        }
    }
}
