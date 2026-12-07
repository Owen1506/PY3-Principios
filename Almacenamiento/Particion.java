package Almacenamiento;

public class Particion {

    private long inicioLBA;// LBA de inicio de la particion lba es 
    private long cantidadSectores;
    private int tipo;
    private boolean activa;

    /*
     * funcion: crea una partición con su inicio, cantidad de sectores, tipo y estado.
     * Salida: sin salida.
     */
    public Particion(long inicioLBA, long cantidadSectores,
            int tipo, boolean activa) {

        if (inicioLBA < 1 || cantidadSectores <= 0) {
            throw new IllegalArgumentException(
                    "La particion tiene posiciones invalidas");
        }

        this.inicioLBA = inicioLBA;
        this.cantidadSectores = cantidadSectores;
        this.tipo = tipo;
        this.activa = activa;
    }

    /*
     * funcion: devuelve el LBA de inicio de la partición.
     * Salida: el LBA de inicio.
     */
    public long getInicioLBA() {
        return inicioLBA;
    }

    /*
     * funcion: devuelve la cantidad de sectores de la partición.
     * Salida: la cantidad de sectores.
     */
    public long getCantidadSectores() {
        return cantidadSectores;
    }

    /*
     * funcion: devuelve el tipo de partición.
     * Salida: el tipo de partición.
     */
    public int getTipo() {
        return tipo;
    }

    /*
     * funcion: indica si la partición está activa.
     * Salida: true si está activa, false en caso contrario.
     */
    public boolean isActiva() {
        return activa;
    }

    /*
     * funcion: calcula la posición de inicio de la partición en bytes.
     * Salida: el inicio de la partición en bytes.
     */
    public long getInicioBytes() {
        return inicioLBA * 512L;
    }

    /*
     * funcion: calcula el tamaño de la partición en bytes.
     * Salida: el tamaño de la partición en bytes.
     */
    public long getTamañoBytes() {
        return cantidadSectores * 512L;
    }

    /*
     * funcion: calcula la posición final de la partición en bytes.
     * Salida: el fin de la partición en bytes.
     */
    public long getFinBytes() {
        return getInicioBytes() + getTamañoBytes();
    }
}
