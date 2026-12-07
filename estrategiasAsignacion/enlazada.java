package estrategiasAsignacion;

import Almacenamiento.BitMap;
import Almacenamiento.FCB;
import Almacenamiento.VolumeControlBlock;
import Almacenamiento.discoVirtual;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

public class enlazada implements EstrategiaAsignacion {

    private static final long FIN = -1;
    // Despues de que contenido.guardar lo invoca resta los 8 espacios para el
    // enlace y calcula el tamanio de bloque

    @Override
    public int calcularBloques(int longitud, int tamañoBloque) {
        int capacidad = tamañoBloque - Long.BYTES;

        if (longitud < 0 || capacidad <= 0) {
            throw new IllegalArgumentException("Dimensiones inválidas");
        }

        return (int) ((longitud + (long) capacidad - 1) / capacidad);
    }

    // se encarga de recorrer el bitmap buscando donde cabe el archivo luego de
    // encontrarlo lo registra corrextamente en el bloque padre
    @Override
    public long reservar(discoVirtual disco, int cantidad) throws IOException {
        synchronized (disco) {
            VolumeControlBlock volumen = disco.leerVCB();

            if (cantidad < 0 || cantidad > volumen.getBloquesLibres()) {
                throw new IOException("Cantidad inválida o espacio insuficiente");
            }
            if (cantidad == 0) {
                return FIN;
            }

            byte[] mapa = disco.leerBitMap();
            List<Long> libres = new ArrayList<>();

            for (long bloque = volumen.getInicioDatos(); bloque < volumen.getTotalBloques(); bloque++) {

                if (!BitMap.ocupado(mapa, bloque)) {
                    libres.add(bloque);
                    if (libres.size() == cantidad) {
                        break;
                    }
                }
            }

            if (libres.size() != cantidad) {
                throw new IOException("No hay suficientes bloques libres");
            }

            for (int i = 0; i < cantidad; i++) {
                long bloque = libres.get(i);
                long siguiente = i + 1 < cantidad ? libres.get(i + 1) : FIN;

                byte[] enlace = ByteBuffer.allocate(Long.BYTES)
                        .putLong(siguiente)
                        .array();

                disco.escribir(disco.posicionBloque(bloque), enlace);
                BitMap.marcar(mapa, bloque, 1, true);
            }

            disco.actualizarBitmap(mapa, -cantidad);// marca ocupados los bloque que corresponda
            return libres.get(0);
        }
    }
     public List<Long> bloquesDe(discoVirtual disco, FCB fcb) throws IOException {
        synchronized (disco) {
            return cadena(
                    disco,
                    fcb.primerBloque(),
                    fcb.cantidadBloques(),
                    disco.leerBitMap());
        }
    }

    // valida que los encales sean validos
    private List<Long> cadena(discoVirtual disco, long primero,
            int cantidad, byte[] mapa) throws IOException {

        VolumeControlBlock volumen = disco.leerVCB();

        if (cantidad < 0
                || cantidad > volumen.getTotalBloques() - volumen.getInicioDatos()) {
            throw new IOException("Cantidad de bloques inválida");
        }

        LinkedHashSet<Long> visitados = new LinkedHashSet<>();
        long actual = primero;

        for (int i = 0; i < cantidad; i++) {
            if (actual < volumen.getInicioDatos()
                    || actual >= volumen.getTotalBloques()
                    || !BitMap.ocupado(mapa, actual)
                    || !visitados.add(actual)) {
                throw new IOException("Cadena enlazada inválida");
            }

            byte[] enlace = disco.leer(disco.posicionBloque(actual), Long.BYTES);
            actual = ByteBuffer.wrap(enlace).getLong();
        }

        if (actual != FIN) {
            throw new IOException("Fin de cadena inválido");
        }

        return new ArrayList<>(visitados);
    }

    /** Devuelve los bloques de datos en el orden de la cadena del archivo. */
    public List<Long> bloquesArchivo(discoVirtual disco, long primero,
            int cantidad) throws IOException {
        return List.copyOf(cadena(disco, primero, cantidad, disco.leerBitMap()));
    }

    // escribe en el disco
    @Override
    public void escribir(discoVirtual disco, long primero, int cantidad,
            byte[] datos) throws IOException {

        synchronized (disco) {
            int tamaño = disco.leerVCB().getTamañoBloque();

            if (datos == null || calcularBloques(datos.length, tamaño) != cantidad) {
                throw new IOException("Los datos no corresponden a la reserva");
            }

            int offset = 0;
            for (long bloque : cadena(disco, primero, cantidad, disco.leerBitMap())) {
                int bytes = Math.min(tamaño - Long.BYTES, datos.length - offset);

                // Los primeros 8 bytes ya contienen el enlace.
                disco.escribir(
                        disco.posicionBloque(bloque) + Long.BYTES,
                        Arrays.copyOfRange(datos, offset, offset + bytes));

                offset += bytes;
            }
        }
    }

    @Override
    public byte[] leer(discoVirtual disco, FCB fcb) throws IOException {
        synchronized (disco) {
            int tamaño = disco.leerVCB().getTamañoBloque();

            if (fcb.longitud() < 0
                    || calcularBloques(fcb.longitud(), tamaño) != fcb.cantidadBloques()) {
                throw new IOException("Longitud inválida en el FCB");
            }

            List<Long> bloques = cadena(disco, fcb.primerBloque(),
                    fcb.cantidadBloques(), disco.leerBitMap());

            byte[] datos = new byte[fcb.longitud()];
            int offset = 0;

            for (long bloque : bloques) {
                int bytes = Math.min(tamaño - Long.BYTES, datos.length - offset);
                byte[] parte = disco.leer(
                        disco.posicionBloque(bloque) + Long.BYTES, bytes);

                System.arraycopy(parte, 0, datos, offset, bytes);
                offset += bytes;
            }

            return datos;
        }
    }

    @Override
    public void liberar(discoVirtual disco, long primero, int cantidad)
            throws IOException {

        synchronized (disco) {
            byte[] mapa = disco.leerBitMap();

            // Validar toda la cadena antes de marcar sus bloques como libres.
            List<Long> bloques = cadena(disco, primero, cantidad, mapa);

            for (long bloque : bloques) {
                BitMap.marcar(mapa, bloque, 1, false);
            }

            if (cantidad > 0) {
                disco.actualizarBitmap(mapa, cantidad);
            }
        }
    }
}
