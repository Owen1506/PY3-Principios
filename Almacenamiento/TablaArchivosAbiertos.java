package Almacenamiento;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/*
 * ¿Qué hace?
 * Mantiene los archivos que están abiertos en un disco virtual.
 * Cada registro indica el FCB, la sesión que lo abrió y el modo de acceso.
 *
 * ¿Quién la usa?
 * discoVirtual conserva una tabla por disco; note, cat, viewFilesOpen,
 * viewFCB y Sesiones consultan o modifican esa misma tabla.
 */
public final class TablaArchivosAbiertos {

    public enum Modo {
        LECTURA("Lectura"),
        EDICION("Edición");

        private final String nombre;

        Modo(String nombre) {
            this.nombre = nombre;
        }

        public String getNombre() {
            return nombre;
        }
    }

    public record Entrada(int fcb, int sesion, Modo modo) {
    }

    private final List<Entrada> entradas = new ArrayList<>();

    /*
     * ¿Qué hace?
     * Registra una apertura. Para edición comprueba y registra en la misma
     * operación, de modo que dos sesiones no puedan editar el mismo FCB.
     *
     * ¿Quién lo llama?
     * note (edición) y cat (lectura).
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
     * ¿Qué hace?
     * Elimina el registro de una apertura concreta.
     *
     * ¿Quién lo llama?
     * note y cat al terminar.
     */
    public synchronized void cerrar(int fcb, int sesion, Modo modo) {
        entradas.removeIf(entrada -> entrada.fcb() == fcb
                && entrada.sesion() == sesion
                && entrada.modo() == modo);
    }

    /*
     * ¿Qué hace?
     * Elimina todos los registros de una sesión.
     *
     * ¿Quién lo llama?
     * Sesiones al cerrar una sesión.
     */
    public synchronized void liberarSesion(int sesion) {
        entradas.removeIf(entrada -> entrada.sesion() == sesion);
    }

    public synchronized List<Entrada> listar() {
        return List.copyOf(entradas);
    }

    public synchronized int total() {
        return entradas.size();
    }

    public synchronized boolean estaAbierto(int fcb) {
        return entradas.stream().anyMatch(entrada -> entrada.fcb() == fcb);
    }

    public synchronized List<Entrada> entradasDe(int fcb) {
        return entradas.stream()
                .filter(entrada -> entrada.fcb() == fcb)
                .toList();
    }
}
