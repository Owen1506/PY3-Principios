package estrategiasAsignacion;

import Almacenamiento.BitMap;
import Almacenamiento.FCB;
import Almacenamiento.VolumeControlBlock;
import Almacenamiento.discoVirtual;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Asignación no contigua con un bloque índice por archivo. */
public class indexada implements EstrategiaAsignacion {

    private static final int BYTES_REFERENCIA = Long.BYTES;

    /*
     * funcion: calcula los bloques de datos necesarios más el bloque índice.
     * Salida: la cantidad total de bloques necesarios.
     */
    @Override
    public int calcularBloques(int longitud, int tamañoBloque) {
        validarTamaño(tamañoBloque);
        if (longitud < 0) {
            throw new IllegalArgumentException("Longitud inválida");
        }
        if (longitud == 0) {
            return 0;
        }
        int datos = (int) ((longitud + (long) tamañoBloque - 1) / tamañoBloque);
        if (datos > capacidadIndice(tamañoBloque)) {
            throw new IllegalArgumentException("El archivo supera la capacidad de un bloque índice");
        }
        return datos + 1; // Incluye el bloque índice.
    }

    /*
     * funcion: reserva un bloque índice y los bloques de datos que referenciará.
     * Salida: el bloque índice asignado, o -1 si la cantidad es cero.
     */
    @Override
    public long reservar(discoVirtual disco, int cantidad) throws IOException {
        synchronized (disco) {
            VolumeControlBlock vcb = disco.leerVCB();
            if (cantidad < 0 || cantidad > capacidadIndice(vcb.getTamañoBloque()) + 1) {
                throw new IOException("Cantidad de bloques inválida para asignación indexada");
            }
            if (cantidad == 0) {
                return -1;
            }
            if (cantidad - 1 > capacidadIndice(vcb.getTamañoBloque())) {
                throw new IOException("El archivo supera la capacidad de un bloque índice");
            }
            if (cantidad > vcb.getBloquesLibres()) {
                throw new IOException("Espacio insuficiente");
            }

            byte[] mapa = disco.leerBitMap();
            List<Long> asignados = new ArrayList<>(cantidad);
            for (long bloque = vcb.getInicioDatos(); bloque < vcb.getTotalBloques()
                    && asignados.size() < cantidad; bloque++) {
                if (!BitMap.ocupado(mapa, bloque)) {
                    asignados.add(bloque);
                }
            }
            if (asignados.size() != cantidad) {
                throw new IOException("No hay suficientes bloques libres");
            }

            long indice = asignados.get(0);
            ByteBuffer tabla = ByteBuffer.allocate(vcb.getTamañoBloque());
            for (int i = 1; i < asignados.size(); i++) {
                tabla.putLong(asignados.get(i));
            }
            disco.escribir(disco.posicionBloque(indice), tabla.array());
            for (long bloque : asignados) {
                BitMap.marcar(mapa, bloque, 1, true);
            }
            disco.actualizarBitmap(mapa, -cantidad);
            return indice;
        }
    }

    /*
     * funcion: escribe los datos en los bloques de datos referenciados por el índice.
     * Salida: sin salida.
     */
    @Override
    public void escribir(discoVirtual disco, long indice, int cantidad, byte[] datos)
            throws IOException {
        synchronized (disco) {
            if (datos == null) {
                throw new IOException("Contenido inválido");
            }
            VolumeControlBlock vcb = disco.leerVCB();
            int necesarios;
            try {
                necesarios = calcularBloques(datos.length, vcb.getTamañoBloque());
            } catch (IllegalArgumentException error) {
                throw new IOException(error.getMessage(), error);
            }
            if (necesarios != cantidad) {
                throw new IOException("Cantidad de bloques incorrecta");
            }
            if (cantidad == 0) {
                return;
            }
            List<Long> bloques = bloquesArchivo(disco, indice, cantidad);
            int offset = 0;
            for (int i = 1; i < bloques.size(); i++) {
                int bytes = Math.min(vcb.getTamañoBloque(), datos.length - offset);
                disco.escribir(disco.posicionBloque(bloques.get(i)),
                        java.util.Arrays.copyOfRange(datos, offset, offset + bytes));
                offset += bytes;
            }
        }
    }

    /*
     * funcion: lee los datos usando el bloque índice para ubicar los bloques de datos.
     * Salida: los bytes almacenados en el archivo o directorio.
     */
    @Override
    public byte[] leer(discoVirtual disco, FCB fcb) throws IOException {
        synchronized (disco) {
            VolumeControlBlock vcb = disco.leerVCB();
            int esperados;
            try {
                esperados = calcularBloques(fcb.longitud(), vcb.getTamañoBloque());
            } catch (IllegalArgumentException error) {
                throw new IOException(error.getMessage(), error);
            }
            if (esperados != fcb.cantidadBloques()) {
                throw new IOException("Longitud o cantidad de bloques inválida en el FCB");
            }
            if (esperados == 0) {
                return new byte[0];
            }
            List<Long> bloques = bloquesArchivo(disco, fcb.primerBloque(), esperados);
            byte[] contenido = new byte[fcb.longitud()];
            int offset = 0;
            for (int i = 1; i < bloques.size(); i++) {
                int bytes = Math.min(vcb.getTamañoBloque(), contenido.length - offset);
                byte[] parte = disco.leer(disco.posicionBloque(bloques.get(i)), bytes);
                System.arraycopy(parte, 0, contenido, offset, bytes);
                offset += bytes;
            }
            return contenido;
        }
    }

    /*
     * funcion: libera el bloque índice y los bloques de datos asociados.
     * Salida: sin salida.
     */
    @Override
    public void liberar(discoVirtual disco, long indice, int cantidad) throws IOException {
        synchronized (disco) {
            if (cantidad == 0) {
                return;
            }
            List<Long> bloques = bloquesArchivo(disco, indice, cantidad);
            byte[] mapa = disco.leerBitMap();
            for (long bloque : bloques) {
                BitMap.marcar(mapa, bloque, 1, false);
            }
            disco.actualizarBitmap(mapa, cantidad);
        }
    }

    /*
     * funcion: obtiene y valida los bloques referenciados por el bloque índice.
     * Salida: la lista con el índice seguido de los bloques de datos.
     */
    public List<Long> bloquesArchivo(discoVirtual disco, long indice, int cantidad)
            throws IOException {
        VolumeControlBlock vcb = disco.leerVCB();
        if (cantidad < 1 || cantidad - 1 > capacidadIndice(vcb.getTamañoBloque())
                || indice < vcb.getInicioDatos() || indice >= vcb.getTotalBloques()) {
            throw new IOException("Bloque índice o cantidad inválida");
        }
        byte[] mapa = disco.leerBitMap();
        if (!BitMap.ocupado(mapa, indice)) {
            throw new IOException("El bloque índice aparece libre");
        }
        byte[] bytes = disco.leer(disco.posicionBloque(indice), vcb.getTamañoBloque());
        ByteBuffer tabla = ByteBuffer.wrap(bytes);
        List<Long> resultado = new ArrayList<>(cantidad);
        Set<Long> unicos = new HashSet<>();
        resultado.add(indice);
        unicos.add(indice);
        for (int i = 1; i < cantidad; i++) {
            long bloque = tabla.getLong();
            if (bloque < vcb.getInicioDatos() || bloque >= vcb.getTotalBloques()
                    || !BitMap.ocupado(mapa, bloque) || !unicos.add(bloque)) {
                throw new IOException("Referencia inválida en el bloque índice");
            }
            resultado.add(bloque);
        }
        return List.copyOf(resultado);
    }

    /*
     * funcion: calcula cuántas referencias caben en un bloque índice.
     * Salida: la cantidad de referencias posibles.
     */
    private static int capacidadIndice(int tamañoBloque) {
        validarTamaño(tamañoBloque);
        return tamañoBloque / BYTES_REFERENCIA;
    }

    /*
     * funcion: valida que el tamaño de bloque sea compatible con las referencias.
     * Salida: sin salida.
     */
    private static void validarTamaño(int tamañoBloque) {
        if (tamañoBloque <= 0 || tamañoBloque % BYTES_REFERENCIA != 0) {
            throw new IllegalArgumentException("Tamaño de bloque incompatible con referencias indexadas");
        }
    }
}
