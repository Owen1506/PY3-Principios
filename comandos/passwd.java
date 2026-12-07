package comandos;

import Almacenamiento.Usuarios;
import java.io.IOException;
import java.util.Arrays;

public class passwd implements Comando {

    private final ContextoTerminal contexto;

    public passwd(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos == null || argumentos.length != 1) {
            throw new IOException("Uso: passwd <usuario>");
        }

        Usuarios.Cuenta cuenta = Usuarios.buscar(
                contexto.getDisco(), argumentos[0]);
        if (contexto.getUsuarioActual() != Usuarios.ROOT
                && contexto.getUsuarioActual() != cuenta.id()) {
            throw new IOException("Solo root puede cambiar la contraseña de otro usuario");
        }

        char[] contraseña = contexto.leerContraseñaConfirmada("Nueva contraseña");
        try {
            Usuarios.actualizarContraseña(
                    contexto.getDisco(), cuenta.id(), contraseña);
            System.out.println("Contraseña actualizada");
        } finally {
            Arrays.fill(contraseña, '\0');
        }
    }
}
