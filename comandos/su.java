package comandos;

import Almacenamiento.FCB;
import Almacenamiento.Grupos;
import Almacenamiento.Usuarios;
import Almacenamiento.permisos;
import java.io.IOException;
import java.util.Arrays;

public class su implements Comando {

    private final ContextoTerminal contexto;

    public su(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos != null && argumentos.length > 1) {
            throw new IOException("Uso: su [usuario]");
        }

        String nombre = argumentos == null || argumentos.length == 0
                ? "root"
                : argumentos[0];

        Usuarios.Cuenta cuenta = autenticar(contexto, nombre);

        Grupos.nombre(contexto.getDisco(), cuenta.grupo());
        FCB home = FCB.leer(contexto.getDisco(), cuenta.home());

        if (home.tipo() != FCB.DIRECTORIO) {
            throw new IOException("El HOME del usuario no es un directorio");
        }

        if (!permisos.puedeEjecutar(home, cuenta.id(), cuenta.grupo())) {
            throw new IOException("El usuario no tiene permiso para entrar a su HOME");
        }

        contexto.iniciarSesion(cuenta.id(), cuenta.grupo(), cuenta.home());
        System.out.println("Sesión iniciada como " + cuenta.nombre());
    }

    /*
     * ¿Qué hace? Comprueba la contraseña de la cuenta indicada.
     * ¿Quién lo llama? su y Sesiones al retomar una sesión existente.
     */
    public static Usuarios.Cuenta autenticar(
            ContextoTerminal contexto, String nombre) throws IOException {

        Usuarios.Cuenta cuenta = Usuarios.buscar(contexto.getDisco(), nombre);
        char[] clave = contexto.leerContraseña("Contraseña");

        try {
            if (!cuenta.verificarContraseña(clave)) {
                throw new IOException("Contraseña incorrecta");
            }
            return cuenta;
        } finally {
            Arrays.fill(clave, '\0');
        }
    }
}
