package Almacenamiento;

public class permisos {
    public static final int LECTURA = 4;
    public static final int ESCRITURA = 2;
    public static final int EJECUCION = 1;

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


    
    public static boolean puedeLeer(
            FCB fcb, int usuario, int grupo) {

        return tienePermiso(
                fcb, usuario, grupo, LECTURA);
    }

    public static boolean puedeEscribir(
            FCB fcb, int usuario, int grupo) {

        return tienePermiso(
                fcb, usuario, grupo, ESCRITURA);
    }

    public static boolean puedeEjecutar(
            FCB fcb, int usuario, int grupo) {

        return tienePermiso(
                fcb, usuario, grupo, EJECUCION);
    }

    public static boolean esPropietario(
            FCB fcb, int usuario) {

        return usuario == fcb.propietario();
    }

    public static boolean esRoot(int usuario) {

        return usuario == Usuarios.ROOT;
    }
}
