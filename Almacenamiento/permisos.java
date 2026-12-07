package Almacenamiento;

public class permisos {
    public static final int LECTURA = 4;
    public static final int ESCRITURA = 2;
    public static final int EJECUCION = 1;

    /*
     * funcion: obtiene los permisos de un usuario sobre un FCB según su rol.
     * Salida: los permisos disponibles como valor de tres bits.
     */
    // retorna los permisos de un usario sobre un fcb
    private static int obtenerPermisos(FCB fcb, int usuario, int grupo) {
        // Root tiene acceso completo.
        if (usuario == Usuarios.ROOT) {
            return 7;
        }
        // Permisos del propietario.
        if (usuario == fcb.propietario()) {
            return (fcb.permisos() >> 6) & 7;
        }
        // Permisos del grupo.
        if (grupo == fcb.grupo()) {
            return (fcb.permisos() >> 3) & 7;
        }
        return fcb.permisos() & 7;

    }

    /*
     * funcion: valida si un usuario tiene el permiso solicitado sobre un FCB.
     * Salida: true si tiene el permiso, false en caso contrario.
     */
    // valida si un usario tiene el permiso solicitado.
    public static boolean tienePermiso(
            FCB fcb,
            int usuario,
            int grupo,
            int permiso) {

        if (permiso <= 0 || permiso > 7) {
            throw new IllegalArgumentException(
                    "Permiso solicitado inválido");
        }

        int disponibles = obtenerPermisos(fcb, usuario, grupo);

        return (disponibles & permiso) == permiso;
    }

    /*
     * funcion: valida si un usuario puede leer un FCB.
     * Salida: true si puede leer, false en caso contrario.
     */
    public static boolean puedeLeer(
            FCB fcb, int usuario, int grupo) {

        return tienePermiso(
                fcb, usuario, grupo, LECTURA);
    }

    /*
     * funcion: valida si un usuario puede escribir en un FCB.
     * Salida: true si puede escribir, false en caso contrario.
     */
    public static boolean puedeEscribir(
            FCB fcb, int usuario, int grupo) {

        return tienePermiso(
                fcb, usuario, grupo, ESCRITURA);
    }

    /*
     * funcion: valida si un usuario puede ejecutar un FCB.
     * Salida: true si puede ejecutar, false en caso contrario.
     */
    public static boolean puedeEjecutar(
            FCB fcb, int usuario, int grupo) {

        return tienePermiso(
                fcb, usuario, grupo, EJECUCION);
    }

    /*
     * funcion: valida si un usuario es propietario de un FCB.
     * Salida: true si es propietario, false en caso contrario.
     */
    public static boolean esPropietario(
            FCB fcb, int usuario) {

        return usuario == fcb.propietario();
    }

    /*
     * funcion: valida si un usuario es root.
     * Salida: true si es root, false en caso contrario.
     */
    public static boolean esRoot(int usuario) {

        return usuario == Usuarios.ROOT;
    }
}
