package estrategiasAsignacion;

import Almacenamiento.FCB;
import Almacenamiento.discoVirtual;
import java.io.IOException;

/*
 * Interfaz que define las operaciones comunes de las estrategias de asignación
 * de bloques (secuencial, enlazada e indexada).
 */
public interface EstrategiaAsignacion {

    /*
     * funcion: calcula cuántos bloques se necesitan para almacenar una longitud dada.
     * Salida: la cantidad de bloques necesarios.
     */
        int calcularBloques(
                        int longitud,
                        int tamañoBloque);

    /*
     * funcion: reserva una cantidad de bloques libres en el disco.
     * Salida: el primer bloque asignado, o -1 cuando la cantidad es cero.
     */
        long reservar(
                        discoVirtual disco,
                        int cantidad) throws IOException;

    /*
     * funcion: escribe los datos en los bloques previamente reservados.
     * Salida: sin salida.
     */
        void escribir(
                        discoVirtual disco,
                        long primerBloque,
                        int cantidad,
                        byte[] datos) throws IOException;

    /*
     * funcion: lee el contenido de un archivo o directorio a partir de su FCB.
     * Salida: los bytes almacenados en los bloques del FCB.
     */
        byte[] leer(
                        discoVirtual disco,
                        FCB fcb) throws IOException;

    /*
     * funcion: libera los bloques ocupados por un archivo o directorio.
     * Salida: sin salida.
     */
        void liberar(
                        discoVirtual disco,
                        long primerBloque,
                        int cantidad) throws IOException;
}
