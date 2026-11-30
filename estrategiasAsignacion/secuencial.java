package estrategiasAsignacion;

import Almacenamiento.BitMap;
import Almacenamiento.FCB;
import Almacenamiento.VolumeControlBlock;
import Almacenamiento.discoVirtual;
import java.io.IOException;

public class secuencial implements EstrategiaAsignacion {

    @Override
    public int calcularBloques(
            int longitud,
            int tamañoBloque) {

        if (longitud < 0 || tamañoBloque <= 0) {
            throw new IllegalArgumentException(
                    "Dimensiones inválidas");
        }

        return (int) ((longitud + (long) tamañoBloque - 1)
                / tamañoBloque);
    }

    @Override
    public long reservar(
            discoVirtual disco,
            int cantidad) throws IOException {

        synchronized (disco) {

            if (cantidad < 0) {
                throw new IOException("Cantidad inválida");
            }

            if (cantidad == 0) {
                return -1;
            }

            VolumeControlBlock vcb = disco.leerVCB();

            byte[] mapa = disco.leerBitMap();

            if (cantidad > vcb.getBloquesLibres()) {
                throw new IOException("Espacio insuficiente");
            }

            int seguidos = 0;

            for (long bloque = vcb.getInicioDatos(); bloque < vcb.getTotalBloques(); bloque++) {

                seguidos = BitMap.ocupado(mapa, bloque)
                        ? 0
                        : seguidos + 1;

                if (seguidos == cantidad) {

                    long inicio = bloque - cantidad + 1;

                    BitMap.marcar(
                            mapa, inicio, cantidad, true);

                    disco.actualizarBitmap(mapa, -cantidad);

                    return inicio;
                }
            }

            throw new IOException(
                    "No hay suficientes bloques contiguos");
        }
    }

    @Override
    public void escribir(
            discoVirtual disco,
            long primerBloque,
            int cantidad,
            byte[] datos) throws IOException {

        synchronized (disco) {

            if (datos == null) {
                throw new IOException("Contenido inválido");
            }

            VolumeControlBlock vcb = disco.leerVCB();

            int necesarios = calcularBloques(
                    datos.length,
                    vcb.getTamañoBloque());

            if (necesarios != cantidad) {
                throw new IOException(
                        "Cantidad de bloques incorrecta");
            }

            if (cantidad == 0) {
                return;
            }

            if (primerBloque < vcb.getInicioDatos()
                    || primerBloque > vcb.getTotalBloques() - cantidad) {

                throw new IOException(
                        "Rango de bloques inválido");
            }

            disco.escribir(
                    disco.posicionBloque(primerBloque),
                    datos);
        }
    }

    @Override
    public byte[] leer(
            discoVirtual disco,
            FCB fcb) throws IOException {

        synchronized (disco) {

            if (fcb.longitud() < 0) {
                throw new IOException("Longitud inválida");
            }

            if (fcb.longitud() == 0
                    && fcb.cantidadBloques() == 0) {

                return new byte[0];
            }

            VolumeControlBlock vcb = disco.leerVCB();

            int necesarios = calcularBloques(
                    fcb.longitud(),
                    vcb.getTamañoBloque());

            if (necesarios <= 0
                    || necesarios != fcb.cantidadBloques()
                    || fcb.primerBloque() < vcb.getInicioDatos()
                    || fcb.primerBloque() > vcb.getTotalBloques() - necesarios) {

                throw new IOException(
                        "Referencias del FCB inválidas");
            }

            return disco.leer(
                    disco.posicionBloque(fcb.primerBloque()),
                    fcb.longitud());
        }
    }

    @Override
    public void liberar(
            discoVirtual disco,
            long primerBloque,
            int cantidad) throws IOException {

        synchronized (disco) {

            if (cantidad == 0) {
                return;
            }

            VolumeControlBlock vcb = disco.leerVCB();

            byte[] mapa = disco.leerBitMap();

            if (cantidad < 0
                    || primerBloque < vcb.getInicioDatos()
                    || primerBloque > vcb.getTotalBloques() - cantidad) {

                throw new IOException(
                        "Rango de liberación inválido");
            }

            for (long bloque = primerBloque; bloque < primerBloque + cantidad; bloque++) {

                if (!BitMap.ocupado(mapa, bloque)) {

                    throw new IOException(
                            "El rango contiene bloques libres");
                }
            }

            BitMap.marcar(
                    mapa, primerBloque, cantidad, false);

            disco.actualizarBitmap(mapa, cantidad);
        }
    }
}
