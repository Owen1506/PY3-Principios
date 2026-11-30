package Almacenamiento;

public final class BitMap {

    private BitMap() {
    }

    public static boolean ocupado(
            byte[] mapa,
            long bloque) {

        return (mapa[(int) (bloque / 8)]
                & mascara(bloque)) != 0;
    }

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

    private static int mascara(long bloque) {

        return 0x80 >>> (bloque % 8);
    }
}
