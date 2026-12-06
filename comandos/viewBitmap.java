package comandos;

import Almacenamiento.BitMap;
import Almacenamiento.VolumeControlBlock;
import java.io.IOException;
import java.util.Locale;

/*
 * ¿Qué hace?
 * Muestra el bitmap de bloques: cuántos están ocupados y libres, y un mapa
 * visual de los bloques indicados.
 *
 * ¿Quién lo llama?
 * terminal.java mediante el comando viewBitmap.
 */
public class viewBitmap implements Comando {

    private static final int BLOQUES_POR_LINEA = 64;
    private static final int BLOQUES_POR_DEFECTO = 256;

    private final ContextoTerminal contexto;

    public viewBitmap(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos != null && argumentos.length > 2) {
            throw new IOException("Uso: viewBitmap [bloque_inicial] [cantidad]");
        }

        long inicio = argumentos != null && argumentos.length >= 1
                ? parsear(argumentos[0], "bloque inicial")
                : 0;
        VolumeControlBlock vcb = contexto.getDisco().leerVCB();
        long total = vcb.getTotalBloques();
        long cantidad = argumentos != null && argumentos.length == 2
                ? parsear(argumentos[1], "cantidad")
                : Math.min(total, BLOQUES_POR_DEFECTO);

        if (inicio < 0 || inicio >= total) {
            throw new IOException("Bloque inicial fuera de rango: " + inicio);
        }
        if (cantidad < 1 || inicio + cantidad > total) {
            throw new IOException("Cantidad de bloques inválida: " + cantidad);
        }

        byte[] mapa = contexto.getDisco().leerBitMap();
        long ocupados = 0;
        for (long bloque = 0; bloque < total; bloque++) {
            if (BitMap.ocupado(mapa, bloque)) {
                ocupados++;
            }
        }

        System.out.println("=== Bitmap de bloques ===");
        System.out.println("Total de bloques: " + total);
        System.out.println("Ocupados: " + ocupados);
        System.out.println("Libres: " + (total - ocupados));
        System.out.println("Mostrando bloques " + inicio + ".."
                + (inicio + cantidad - 1));

        for (long base = inicio; base < inicio + cantidad;
                base += BLOQUES_POR_LINEA) {
            long fin = Math.min(base + BLOQUES_POR_LINEA, inicio + cantidad);
            StringBuilder linea = new StringBuilder();
            for (long bloque = base; bloque < fin; bloque++) {
                linea.append(BitMap.ocupado(mapa, bloque) ? '#' : '.');
            }
            System.out.printf(Locale.ROOT, "%6d  %s%n", base, linea);
        }
        System.out.println("Leyenda: # ocupado, . libre");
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
