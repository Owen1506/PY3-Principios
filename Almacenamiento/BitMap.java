package Almacenamiento;

public final class BitMap {
    /*
     * funcion: impide crear instancias de la clase utilitaria BitMap.
     * Salida: sin salida.
     */
    private BitMap() {
    }

    /*
     * funcion: consulta si un bloque está ocupado en el mapa de bits.
     * Salida: true si el bloque está ocupado, false si está libre.
     */
    public static boolean ocupado(
            byte[] mapa,
            long bloque) {

        return (mapa[(int) (bloque / 8)]
                & mascara(bloque)) != 0;
    }

    /*
     * funcion: marca un rango de bloques como ocupados o libres en el mapa de bits.
     * Salida: sin salida.
     */
    public static void marcar(
            byte[] mapa,
            long inicio,
            long cantidad,
            boolean ocupado) {

        for (long bloque = inicio; bloque < inicio + cantidad; bloque++) {

            int indice = (int) (bloque / 8);

            if (ocupado) {

                mapa[indice] |= mascara(bloque);

            } else {

                mapa[indice] &= ~mascara(bloque);
            }
        }
    }

    /*
     * funcion: calcula la máscara del bit que representa un bloque.
     * Salida: la máscara del bit correspondiente.
     */
    private static int mascara(long bloque) {

        return 0x80 >>> (bloque % 8);
    }
}
