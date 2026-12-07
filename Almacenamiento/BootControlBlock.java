package Almacenamiento;

import java.io.IOException;
import java.io.RandomAccessFile;

/* Boot Control Block : se encarga de gestionar el bloque de control de arranque para las particiones que son arrancables */
public class BootControlBlock {

    private final  boolean arrancable;

    /*
     * funcion: crea el bloque de control de arranque indicando si la partición es arrancable.
     * Salida: sin salida.
     */
    public BootControlBlock(boolean arrancable) {
        this.arrancable = arrancable;
    }

    /*
     * funcion: indica si la partición es arrancable.
     * Salida: true si es arrancable, false en caso contrario.
     */
    public boolean isArrancable() {
        return arrancable;
    }

    /*
     * funcion: escribe el Boot Control Block al inicio de la partición.
     * Salida: sin salida.
     */
    public void escribir(RandomAccessFile disco,
            Particion particion)
            throws IOException {

        byte[] datos = new byte[512];

        // Identificador propio del proyecto.
        datos[0] = 'B';
        datos[1] = 'C';
        datos[2] = 'B';
        datos[3] = '1';

        datos[4] = (byte) (arrancable ? 1 : 0);

        // Firma del sector.
        datos[510] = 0x55;
        datos[511] = (byte) 0xAA;

        disco.seek(particion.getInicioBytes());
        disco.write(datos);
    }

    /*
     * funcion: lee y valida el Boot Control Block de una partición.
     * Salida: el Boot Control Block leído.
     */
    public static BootControlBlock leer(
            RandomAccessFile disco,
            Particion particion) throws IOException {

        byte[] datos = new byte[512];

        disco.seek(particion.getInicioBytes());
        disco.readFully(datos);

        if (datos[0] != 'B' || datos[1] != 'C' ||
                datos[2] != 'B' || datos[3] != '1') {

            throw new IOException(
                    "Boot Control Block invalido");
        }

        if ((datos[510] & 0xFF) != 0x55 ||
                (datos[511] & 0xFF) != 0xAA) {

            throw new IOException(
                    "Firma de arranque invalida");
        }

        return new BootControlBlock(datos[4] == 1);
    }
}
