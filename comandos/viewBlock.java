package comandos;

import Almacenamiento.VolumeControlBlock;
import Almacenamiento.discoVirtual;
import java.io.IOException;
import java.util.Locale;

/*
 * ¿Qué hace?
 * Vuelca el contenido crudo de uno o varios bloques en hexadecimal y ASCII.
 * Es la forma directa de comprobar qué hay almacenado en el disco virtual.
 *
 * ¿Quién lo llama?
 * terminal.java mediante el comando viewBlock.
 */
public class viewBlock implements Comando {

    private final ContextoTerminal contexto;

    public viewBlock(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos == null
                || argumentos.length < 1
                || argumentos.length > 2) {
            throw new IOException("Uso: viewBlock <bloque> [cantidad]");
        }

        long bloque = parsear(argumentos[0], "bloque");
        long cantidad = argumentos.length == 2
                ? parsear(argumentos[1], "cantidad")
                : 1;

        discoVirtual disco = contexto.getDisco();
        synchronized (disco) {
            VolumeControlBlock vcb = disco.leerVCB();
            long total = vcb.getTotalBloques();

            if (bloque < 0 || bloque >= total) {
                throw new IOException("Bloque fuera de rango: " + bloque);
            }
            if (cantidad < 1 || bloque + cantidad > total) {
                throw new IOException(
                        "Cantidad de bloques inválida: " + cantidad);
            }

            int tamaño = vcb.getTamañoBloque();
            for (long actual = bloque; actual < bloque + cantidad; actual++) {
                long posicion = disco.posicionBloque(actual);
                byte[] datos = disco.leer(posicion, tamaño);
                System.out.println("=== Bloque " + actual
                        + " (" + region(vcb, actual)
                        + ", posición " + posicion + ") ===");
                volcar(datos);
            }
        }
    }

    private static String region(VolumeControlBlock vcb, long bloque) {
        if (bloque < vcb.getInicioBitmap()) {
            return "arranque";
        }
        if (bloque < vcb.getInicioFCB()) {
            return "bitmap";
        }
        if (bloque < vcb.getInicioDatos()) {
            return "tabla de FCB";
        }
        return "datos";
    }

    /*
     * ¿Qué hace?
     * Imprime un bloque en líneas de 16 bytes: desplazamiento, hexadecimal y
     * representación ASCII. Lo reutiliza viewFileBlocks.
     */
    static void volcar(byte[] datos) {
        for (int desplazamiento = 0; desplazamiento < datos.length;
                desplazamiento += 16) {
            StringBuilder hexadecimal = new StringBuilder();
            StringBuilder ascii = new StringBuilder();

            for (int i = 0; i < 16; i++) {
                int posicion = desplazamiento + i;
                if (posicion < datos.length) {
                    int valor = datos[posicion] & 0xFF;
                    hexadecimal.append(String.format(Locale.ROOT,
                            "%02X ", valor));
                    ascii.append(valor >= 32 && valor < 127
                            ? (char) valor
                            : '.');
                } else {
                    hexadecimal.append("   ");
                    ascii.append(' ');
                }
            }

            System.out.printf(Locale.ROOT, "%08X  %s |%s|%n",
                    desplazamiento, hexadecimal, ascii);
        }
    }

    private static long parsear(String texto, String campo) throws IOException {
        try {
            return Long.parseLong(texto);
        } catch (NumberFormatException error) {
            throw new IOException(
                    "Valor inválido para " + campo + ": " + texto);
        }
    }
}
