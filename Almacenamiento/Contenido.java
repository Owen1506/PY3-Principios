package Almacenamiento;

import estrategiasAsignacion.EstrategiaAsignacion;
import java.io.IOException;

public class Contenido {

    public static byte[] leer(
            discoVirtual disco,
            int id) throws IOException {

        synchronized (disco) {

            FCB fcb = FCB.leer(disco, id);

            EstrategiaAsignacion estrategia = disco.obtenerEstrategia();

            return estrategia.leer(disco, fcb);
        }
    }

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

    public static void liberar(
            discoVirtual disco,
            int id) throws IOException {

        guardar(disco, id, new byte[0]);
    }
}
