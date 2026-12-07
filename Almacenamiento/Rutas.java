package Almacenamiento;

import comandos.ContextoTerminal;
import java.io.IOException;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class Rutas {

    /*
     * funcion: busca una entrada por nombre dentro de un directorio.
     * Salida: el ID del elemento encontrado.
     */
    // se encarga de buscar la entrada en un directorio unicamente busca dentro de
    // una carpeta .

    public static int buscarEntrada(
            discoVirtual disco,
            int directorio,
            String nombre, int usuario, int grupo) throws IOException {

        synchronized (disco) {

            Map<String, Integer> entradas = Directorios.leer(disco, directorio);

            String nombreNormalizado = Directorios.normalizarNombre(nombre);

            for (Map.Entry<String, Integer> entrada : entradas.entrySet()) {

                if (Directorios.normalizarNombre(entrada.getKey())
                        .equals(nombreNormalizado)) {

                    return entrada.getValue();
                }
            }

            throw new IOException(
                    "No existe el elemento: " + nombre);
        }
    }

    /*
     * funcion: resuelve una ruta y devuelve el ID del elemento final.
     * Salida: el ID del archivo o directorio resuelto.
     */
    // Implmenta buscar entrada n veces para hallar la ruta
    public static int resolver(
            ContextoTerminal contexto,
            String ruta) throws IOException {

        discoVirtual disco = contexto.getDisco();

        int directorioActual = contexto.getDirectorioActual();
        int usuario = contexto.getUsuarioActual();
        int grupo = contexto.getGrupoActual();

        synchronized (disco) {

            if (ruta == null || ruta.isBlank()) {
                throw new IOException("Ruta inválida");
            }

            int actual;

            if (ruta.startsWith("/")) {
                actual = FCB.RAIZ;
            } else {
                actual = directorioActual;
            }

            String[] partes = ruta.split("/");

            for (String parte : partes) {

                if (parte.isEmpty()) {
                    continue;
                }

                FCB fcb = FCB.leer(disco, actual);

                if (fcb.tipo() != FCB.DIRECTORIO) {
                    throw new IOException(
                            "El elemento no es un directorio");
                }

                if (!permisos.puedeEjecutar(fcb, usuario, grupo)) {
                    throw new IOException("Permiso denegado");
                }

                if (parte.equals(".")) {
                    continue;
                }

                if (parte.equals("..")) {
                    actual = buscarPadre(disco, actual);
                } else {
                    actual = buscarEntrada(
                            disco, actual, parte, usuario, grupo);
                }
            }

            FCB encontrado = FCB.leer(disco, actual);

            if (ruta.endsWith("/")
                    && encontrado.tipo() != FCB.DIRECTORIO) {
                throw new IOException(
                        "La ruta no corresponde a un directorio");
            }

            return actual;
        }
    }

    /*
     * funcion: recupera directamente el padre de un directorio.
     * Salida: el ID del directorio padre.
     */
    public static int buscarPadre(
            discoVirtual disco,
            int objetivo) throws IOException {

        synchronized (disco) {

            FCB fcb = FCB.leer(disco, objetivo);

            if (fcb.tipo() != FCB.DIRECTORIO) {
                throw new IOException(
                        "El elemento no es un directorio");
            }

            int padre = fcb.padre();

            if (padre < 0) {
                throw new IOException("Padre inválido");
            }

            if (FCB.leer(disco, padre).tipo() != FCB.DIRECTORIO) {
                throw new IOException(
                        "El padre no es un directorio");
            }

            return padre;
        }
    }

    /*
     * funcion: construye la ruta absoluta de un directorio subiendo por sus padres.
     * Salida: la ruta absoluta del directorio.
     */
    public static String obtenerRuta(
            discoVirtual disco,
            int directorio) throws IOException {

        synchronized (disco) {

            String ruta = "";

            int actual = directorio;

            Set<Integer> visitados = new HashSet<>();

            while (actual != FCB.RAIZ) {

                if (!visitados.add(actual)) {
                    throw new IOException(
                            "Ciclo entre directorios");
                }

                int padre = buscarPadre(disco, actual);

                Map<String, Integer> entradas = Directorios.leer(disco, padre);

                String nombre = null;

                for (var entrada : entradas.entrySet()) {

                    if (entrada.getValue() == actual) {

                        nombre = entrada.getKey();
                        break;
                    }
                }

                if (nombre == null) {
                    throw new IOException(
                            "No se encontró el nombre");
                }

                ruta = "/" + nombre + ruta;

                actual = padre;
            }

            return ruta.isEmpty() ? "/" : ruta;
        }
    }

}
