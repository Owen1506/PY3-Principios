package Almacenamiento;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

// Mantiene los archivos abiertos de un disco virtual, indicando el FCB,
// la sesión que lo abrió y el modo de acceso.
public final class TablaArchivosAbiertos {

    public enum Modo {
        LECTURA("Lectura"),
        EDICION("Edición");

        private final String nombre;

        /*
         * funcion: asigna el nombre legible al modo de acceso.
         * Salida: sin salida.
         */
        Modo(String nombre) {
            this.nombre = nombre;
        }

        /*
         * funcion: devuelve el nombre legible del modo de acceso.
         * Salida: el nombre del modo.
         */
        public String getNombre() {
            return nombre;
        }
    }

    public record Entrada(int fcb, int sesion, Modo modo) {
    }

    private final List<Entrada> entradas = new ArrayList<>();

    /*
     * funcion: registra la apertura de un FCB por una sesión en un modo de acceso.
     * Salida: sin salida.
     */
    public synchronized void abrir(int fcb, int sesion, Modo modo)
            throws IOException {

        if (modo == null) {
            throw new IllegalArgumentException("El modo de acceso es obligatorio");
        }

        if (modo == Modo.EDICION) {
            for (Entrada entrada : entradas) {
                if (entrada.fcb() == fcb && entrada.modo() == Modo.EDICION) {
                    throw new IOException(
                            "El archivo ya está abierto para edición en la sesión "
                                    + entrada.sesion());
                }
            }
        } else {
            // Evita duplicar la misma lectura si la sesión vuelve a abrir el FCB.
            entradas.removeIf(entrada -> entrada.fcb() == fcb
                    && entrada.sesion() == sesion
                    && entrada.modo() == Modo.LECTURA);
        }

        entradas.add(new Entrada(fcb, sesion, modo));
    }

    /*
     * funcion: elimina el registro de una apertura concreta.
     * Salida: sin salida.
     */
    public synchronized void cerrar(int fcb, int sesion, Modo modo) {
        entradas.removeIf(entrada -> entrada.fcb() == fcb
                && entrada.sesion() == sesion
                && entrada.modo() == modo);
    }

    /*
     * funcion: elimina todos los registros de apertura de una sesión.
     * Salida: sin salida.
     */
    public synchronized void liberarSesion(int sesion) {
        entradas.removeIf(entrada -> entrada.sesion() == sesion);
    }

    /*
     * funcion: devuelve una copia de las aperturas registradas.
     * Salida: la lista de aperturas.
     */
    public synchronized List<Entrada> listar() {
        return List.copyOf(entradas);
    }

    /*
     * funcion: cuenta las aperturas registradas.
     * Salida: el total de aperturas.
     */
    public synchronized int total() {
        return entradas.size();
    }

    /*
     * funcion: indica si un FCB está abierto por alguna sesión.
     * Salida: true si está abierto, false en caso contrario.
     */
    public synchronized boolean estaAbierto(int fcb) {
        return entradas.stream().anyMatch(entrada -> entrada.fcb() == fcb);
    }

    /*
     * funcion: obtiene las aperturas de un FCB concreto.
     * Salida: la lista de aperturas de ese FCB.
     */
    public synchronized List<Entrada> entradasDe(int fcb) {
        return entradas.stream()
                .filter(entrada -> entrada.fcb() == fcb)
                .toList();
    }
}
