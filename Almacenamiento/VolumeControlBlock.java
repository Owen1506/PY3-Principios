package Almacenamiento;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

public class VolumeControlBlock {

    private static final int MAGIC = 0x4D494653; // MIFS
    private static final int VERSION = 1;

    private String nombreFS;
    private int tamañoBloque;
    private int estrategiaAsignacion;

    private long totalBloques;
    private long bloquesLibres;

    private long inicioBitmap;
    private long cantidadBloquesBitmap;

    private long inicioFCB;
    private long cantidadBloquesFCB;

    private long inicioDatos;

    /*
     * funcion: crea la información general del volumen con sus posiciones y tamaños.
     * Salida: sin salida.
     */
    public VolumeControlBlock(
            String nombreFS,
            int tamañoBloque,
            int estrategiaAsignacion,
            long totalBloques,
            long bloquesLibres,
            long inicioBitmap,
            long cantidadBloquesBitmap,
            long inicioFCB,
            long cantidadBloquesFCB,
            long inicioDatos) {

        this.nombreFS = nombreFS;
        this.tamañoBloque = tamañoBloque;
        this.estrategiaAsignacion = estrategiaAsignacion;
        this.totalBloques = totalBloques;
        this.bloquesLibres = bloquesLibres;
        this.inicioBitmap = inicioBitmap;
        this.cantidadBloquesBitmap = cantidadBloquesBitmap;
        this.inicioFCB = inicioFCB;
        this.cantidadBloquesFCB = cantidadBloquesFCB;
        this.inicioDatos = inicioDatos;
    }

    /*
     * funcion: devuelve el nombre del sistema de archivos.
     * Salida: el nombre del File System.
     */
    public String getNombreFS() {
        return nombreFS;
    }

    /*
     * funcion: devuelve el tamaño de bloque del volumen.
     * Salida: el tamaño de bloque en bytes.
     */
    public int getTamañoBloque() {
        return tamañoBloque;
    }

    /*
     * funcion: devuelve el código de la estrategia de asignación.
     * Salida: el código de la estrategia.
     */
    public int getEstrategiaAsignacion() {
        return estrategiaAsignacion;
    }

    /*
     * funcion: devuelve el nombre legible de la estrategia de asignación.
     * Salida: el nombre de la estrategia.
     */
    public String getNombreEstrategiaAsignacion() {
        return switch (getEstrategiaAsignacion()) {
            case 1 -> "secuencial";
            case 2 -> "enlazada";
            default -> "desconocida (" + getEstrategiaAsignacion() + ")";
        };
    }

    /*
     * funcion: devuelve el total de bloques del volumen.
     * Salida: el total de bloques.
     */
    public long getTotalBloques() {
        return totalBloques;
    }

    /*
     * funcion: devuelve la cantidad de bloques libres del volumen.
     * Salida: la cantidad de bloques libres.
     */
    public long getBloquesLibres() {
        return bloquesLibres;
    }

    /*
     * funcion: devuelve el bloque inicial del bitmap.
     * Salida: el bloque de inicio del bitmap.
     */
    public long getInicioBitmap() {
        return inicioBitmap;
    }

    /*
     * funcion: devuelve la cantidad de bloques que ocupa el bitmap.
     * Salida: la cantidad de bloques del bitmap.
     */
    public long getCantidadBloquesBitmap() {
        return cantidadBloquesBitmap;
    }

    /*
     * funcion: devuelve el bloque inicial de la tabla de FCB.
     * Salida: el bloque de inicio de los FCB.
     */
    public long getInicioFCB() {
        return inicioFCB;
    }

    /*
     * funcion: devuelve la cantidad de bloques que ocupa la tabla de FCB.
     * Salida: la cantidad de bloques de FCB.
     */
    public long getCantidadBloquesFCB() {
        return cantidadBloquesFCB;
    }

    /*
     * funcion: devuelve el bloque inicial de la zona de datos.
     * Salida: el bloque de inicio de datos.
     */
    public long getInicioDatos() {
        return inicioDatos;
    }

    /*
     * funcion: actualiza la cantidad de bloques libres validando el rango.
     * Salida: sin salida.
     */
    public void setBloquesLibres(long bloquesLibres) {
        if (bloquesLibres < 0 || bloquesLibres > totalBloques) {
            throw new IllegalArgumentException(
                    "El número de bloques libres no puede ser negativo ni mayor que el total de bloques");
        }
        this.bloquesLibres = bloquesLibres;
    }

    /*
     * funcion: escribe el Volume Control Block en la posición indicada del disco.
     * Salida: sin salida.
     */
    public void escribir(RandomAccessFile disco,
            long posicion)
            throws IOException {

        // byte[] datos = new byte[tamañoBloque];
        byte[] datos = new byte[512];
        ByteBuffer buffer = ByteBuffer.wrap(datos);

        buffer.putInt(MAGIC);
        buffer.putInt(VERSION);

        buffer.putInt(tamañoBloque);
        buffer.putInt(estrategiaAsignacion);

        buffer.putLong(totalBloques);
        buffer.putLong(bloquesLibres);

        buffer.putLong(inicioBitmap);
        buffer.putLong(cantidadBloquesBitmap);

        buffer.putLong(inicioFCB);
        buffer.putLong(cantidadBloquesFCB);

        buffer.putLong(inicioDatos);

        // Nombre fijo de 64 bytes.
        byte[] nombre = nombreFS.getBytes(
                StandardCharsets.UTF_8);

        if (nombre.length > 64) {
            throw new IOException(
                    "El nombre del File System es demasiado largo");
        }

        byte[] campoNombre = new byte[64];

        System.arraycopy(nombre, 0, campoNombre,
                0, nombre.length);

        buffer.put(campoNombre);

        disco.seek(posicion);
        disco.write(datos);
    }

    /*
     * funcion: lee y valida el Volume Control Block desde una posición del disco.
     * Salida: el Volume Control Block leído.
     */
    public static VolumeControlBlock leer(
            RandomAccessFile disco,
            long posicion) throws IOException {

        byte[] datos = new byte[512];

        disco.seek(posicion);
        disco.readFully(datos);

        ByteBuffer buffer = ByteBuffer.wrap(datos);

        if (buffer.getInt() != MAGIC) {
            throw new IOException("VCB invalido");
        }

        if (buffer.getInt() != VERSION) {
            throw new IOException(
                    "Version del File System incompatible");
        }

        int tamañoBloque = buffer.getInt();
        int estrategia = buffer.getInt();

        long total = buffer.getLong();
        long libres = buffer.getLong();

        long bitmap = buffer.getLong();
        long bloquesBitmap = buffer.getLong();

        long fcb = buffer.getLong();
        long bloquesFCB = buffer.getLong();

        long datosInicio = buffer.getLong();

        byte[] nombreBytes = new byte[64];
        buffer.get(nombreBytes);

        int longitud = 0;

        while (longitud < nombreBytes.length &&
                nombreBytes[longitud] != 0) {
            longitud++;
        }

        String nombreFS = new String(
                nombreBytes, 0, longitud,
                StandardCharsets.UTF_8);

        return new VolumeControlBlock(
                nombreFS,
                tamañoBloque,
                estrategia,
                total,
                libres,
                bitmap,
                bloquesBitmap,
                fcb,
                bloquesFCB,
                datosInicio);
    }
}
