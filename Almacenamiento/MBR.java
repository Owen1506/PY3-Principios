package Almacenamiento;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

// Representa el sector o indice 0 del disco, en esta clase guardamos la
// particion
public class MBR {

    public static final int TAMAÑO = 512;

    private Particion particion;

    /*
     * funcion: crea un MBR con la partición indicada.
     * Salida: sin salida.
     */
    public MBR(Particion particion) {
        this.particion = particion;
    }

    /*
     * funcion: devuelve la partición registrada en el MBR.
     * Salida: la partición del MBR.
     */
    public Particion getParticion() {
        return particion;
    }
    /*
     * funcion: convierte los datos de la partición en bytes y los escribe al inicio del archivo .fs.
     * Salida: sin salida.
     */
    public void escribir(RandomAccessFile disco)
            throws IOException {

        byte[] datos = new byte[TAMAÑO];


        int posicion = 446;

        datos[posicion] = (byte)
                (particion.isActiva() ? 0x80 : 0x00);


        datos[posicion + 4] =
                (byte) particion.getTipo();

        ByteBuffer buffer = ByteBuffer.wrap(datos);
        buffer.order(ByteOrder.LITTLE_ENDIAN);

        buffer.putInt(posicion + 8,
                (int) particion.getInicioLBA());

        buffer.putInt(posicion + 12,
                (int) particion.getCantidadSectores());


        datos[510] = 0x55;
        datos[511] = (byte) 0xAA;

        disco.seek(0);
        disco.write(datos);
    }

    /*
     * funcion: lee el sector de arranque y lo convierte en una partición.
     * Salida: el MBR leído.
     */
    public static MBR leer(RandomAccessFile disco)
            throws IOException {

        byte[] datos = new byte[TAMAÑO];

        disco.seek(0);
        disco.readFully(datos);

        if ((datos[510] & 0xFF) != 0x55 ||
            (datos[511] & 0xFF) != 0xAA) {

            throw new IOException("MBR invalido");
        }

        int posicion = 446;

        ByteBuffer buffer = ByteBuffer.wrap(datos);
        buffer.order(ByteOrder.LITTLE_ENDIAN);

        long inicio = Integer.toUnsignedLong(
                buffer.getInt(posicion + 8));

        long cantidad = Integer.toUnsignedLong(
                buffer.getInt(posicion + 12));

        int tipo = datos[posicion + 4] & 0xFF;
        boolean activa = datos[posicion] == (byte) 0x80;

        Particion particion = new Particion(
                inicio, cantidad, tipo, activa);

        return new MBR(particion);
    }
}
