package Almacenamiento;

import estrategiasAsignacion.EstrategiaAsignacion;
import java.io.IOException;

public class Contenido {

    /*
     * funcion: lee el contenido asociado a un FCB usando la estrategia de asignación del disco.
     * Salida: los bytes almacenados en el archivo o directorio.
     */
    public static byte[] leer(
            discoVirtual disco,
            int id) throws IOException {

        synchronized (disco) {

            FCB fcb = FCB.leer(disco, id);

            EstrategiaAsignacion estrategia = disco.obtenerEstrategia();

            return estrategia.leer(disco, fcb);
        }
    }

    /*
     * funcion: guarda el contenido de un archivo o directorio, reservando bloques y actualizando su FCB.
     * Salida: sin salida.
     */
    public static void guardar(
            discoVirtual disco,
            int id,
            byte[] datos) throws IOException {

        synchronized (disco) {

            if (datos == null) {
                throw new IOException("Contenido inválido");
            }

            FCB anterior = FCB.leer(disco, id);

            VolumeControlBlock vcb = disco.leerVCB();

            long particion = disco.leerMBR()
                    .getParticion().getInicioBytes();

            EstrategiaAsignacion estrategia = disco.obtenerEstrategia();

            int cantidad = estrategia.calcularBloques(
                    datos.length,
                    vcb.getTamañoBloque());

            long primerBloque = -1;

            if (cantidad > 0) {

                primerBloque = estrategia.reservar(
                        disco, cantidad);

                try {

                    estrategia.escribir(
                            disco,
                            primerBloque,
                            cantidad,
                            datos);

                    disco.sincronizar();

                } catch (IOException e) {

                    try {

                        estrategia.liberar(
                                disco,
                                primerBloque,
                                cantidad);

                    } catch (IOException errorLiberacion) {

                        e.addSuppressed(errorLiberacion);
                    }

                    throw e;
                }
            }

            // Construir el nuevo FCB.
            FCB actualizado = anterior.actualizarContenido(
                    primerBloque,
                    cantidad,
                    datos.length);

            // Guardar el FCB actualizado.
            actualizado.escribir(
                    disco, vcb, particion, id);

            disco.sincronizar();

            // Liberar el contenido anterior.
            if (anterior.cantidadBloques() > 0) {

                estrategia.liberar(
                        disco,
                        anterior.primerBloque(),
                        anterior.cantidadBloques());
            }
        }
    }

    /*
     * funcion: libera todo el contenido asociado a un FCB.
     * Salida: sin salida.
     */
    public static void liberar(
            discoVirtual disco,
            int id) throws IOException {

        guardar(disco, id, new byte[0]);
    }
}
