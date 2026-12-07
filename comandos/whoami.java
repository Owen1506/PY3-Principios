package comandos;

import Almacenamiento.Usuarios;
import java.io.IOException;

public class whoami implements Comando {

    private final ContextoTerminal contexto;

    public whoami(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos != null && argumentos.length != 0) {
            throw new IOException("Uso: whoami");
        }

        Usuarios.Cuenta cuenta = Usuarios.buscarPorId(
                contexto.getDisco(), contexto.getUsuarioActual());
        System.out.println("username: " + cuenta.nombre());
        System.out.println("Full name: " + cuenta.nombreCompleto());
    }
}
