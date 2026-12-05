package comandos;

import Almacenamiento.FCB;
import Almacenamiento.Grupos;
import Almacenamiento.Usuarios;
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
        Usuarios.Cuenta cuenta = Usuarios.buscar(contexto.getDisco(), nombre);
        char[] contraseña = contexto.leerContraseña("Contraseña");
        boolean autenticado;
        try {
            autenticado = cuenta.verificarContraseña(contraseña);
        } finally {
            Arrays.fill(contraseña, '\0');
        }
        if (!autenticado) {
            throw new IOException("Contraseña incorrecta");
        }

        Grupos.nombre(contexto.getDisco(), cuenta.grupo());
        FCB home = FCB.leer(contexto.getDisco(), cuenta.home());
        if (home.tipo() != FCB.DIRECTORIO) {
            throw new IOException("El HOME del usuario no es un directorio");
        }

        contexto.iniciarSesion(cuenta.id(), cuenta.grupo(), cuenta.home());
        System.out.println("Sesión iniciada como " + cuenta.nombre());
    }
}
