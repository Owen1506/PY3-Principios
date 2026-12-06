package comandos;

import Almacenamiento.FCB;
import Almacenamiento.Grupos;
import Almacenamiento.Usuarios;
import java.io.IOException;
import java.util.List;

/*
 * ¿Qué hace?
 * Muestra el contenido del registro interno de usuarios: identificadores,
 * nombres, grupo, HOME y las credenciales almacenadas (sal y hash).
 *
 * ¿Quién lo llama?
 * terminal.java mediante el comando viewUsers.
 */
public class viewUsers implements Comando {

    private final ContextoTerminal contexto;

    public viewUsers(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos != null && argumentos.length != 0) {
            throw new IOException("Uso: viewUsers");
        }

        List<Usuarios.Cuenta> cuentas = Usuarios.listar(contexto.getDisco());

        System.out.println("=== Registro de usuarios (FCB "
                + FCB.USUARIOS + ") ===");
        System.out.println("Total de usuarios: " + cuentas.size());

        for (Usuarios.Cuenta cuenta : cuentas) {
            String grupo;
            try {
                grupo = Grupos.nombre(contexto.getDisco(), cuenta.grupo())
                        + " (ID " + cuenta.grupo() + ")";
            } catch (IOException error) {
                grupo = "ID " + cuenta.grupo();
            }

            System.out.println();
            System.out.println("ID: " + cuenta.id());
            System.out.println("  Usuario: " + cuenta.nombre());
            System.out.println("  Nombre completo: " + cuenta.nombreCompleto());
            System.out.println("  Grupo: " + grupo);
            System.out.println("  HOME: FCB " + cuenta.home());
            System.out.println("  Sal (" + cuenta.sal().length + " B): "
                    + hexadecimal(cuenta.sal()));
            System.out.println("  Hash (" + cuenta.hash().length + " B): "
                    + hexadecimal(cuenta.hash()));
        }
    }

    private static String hexadecimal(byte[] datos) {
        StringBuilder texto = new StringBuilder(datos.length * 2);
        for (byte dato : datos) {
            texto.append(String.format(java.util.Locale.ROOT,
                    "%02X", dato & 0xFF));
        }
        return texto.toString();
    }
}
