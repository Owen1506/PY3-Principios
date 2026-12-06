package comandos;

import Almacenamiento.discoVirtual;
import java.io.Console;
import java.io.IOException;
import java.util.Arrays;
import java.util.Scanner;

public class ContextoTerminal {

    private final discoVirtual disco;

    private int usuarioActual;
    private int grupoActual;
    private int directorioActual;
    private int idSesion;
    private final Scanner entrada;

    public ContextoTerminal(discoVirtual disco,
            int usuario, int grupo, int directorio) {
        this(disco, usuario, grupo, directorio, new Scanner(System.in));
    }

    public ContextoTerminal(discoVirtual disco,
            int usuario, int grupo, int directorio, Scanner entrada) {

        this.disco = disco;
        this.usuarioActual = usuario;
        this.grupoActual = grupo;
        this.directorioActual = directorio;
        this.entrada = entrada;
    }

    public discoVirtual getDisco() {
        return disco;
    }

    public int getUsuarioActual() {
        return usuarioActual;
    }

    public int getGrupoActual() {
        return grupoActual;
    }

    public int getDirectorioActual() {
        return directorioActual;
    }

    public Scanner getEntrada() {
        return entrada;
    }

    public int getIdSesion() {
        return idSesion;
    }

    public void setIdSesion(int idSesion) {
        this.idSesion = idSesion;
    }

    public void setDirectorioActual(int directorio) {
        this.directorioActual = directorio;
    }

    public void iniciarSesion(int usuario, int grupo, int directorio) {
        this.usuarioActual = usuario;
        this.grupoActual = grupo;
        this.directorioActual = directorio;
    }

    public char[] leerContraseña(String mensaje) throws IOException {
        Console consola = System.console();
        if (consola != null) {
            char[] contraseña = consola.readPassword("%s: ", mensaje);
            if (contraseña == null) {
                throw new IOException("Entrada cancelada");
            }
            return contraseña;
        }

        System.out.print(mensaje + ": ");
        if (!entrada.hasNextLine()) {
            throw new IOException("Entrada cancelada");
        }
        return entrada.nextLine().toCharArray();
    }

    public char[] leerContraseñaConfirmada(String mensaje) throws IOException {
        while (true) {
            char[] contraseña = leerContraseña(mensaje);
            if (contraseña.length == 0) {
                Arrays.fill(contraseña, '\0');
                System.out.println("La contraseña no puede estar vacía");
                continue;
            }

            char[] confirmacion = null;
            boolean coincide = false;
            try {
                confirmacion = leerContraseña("Confirme la contraseña");
                coincide = Arrays.equals(contraseña, confirmacion);
                if (coincide) {
                    return contraseña;
                }
                System.out.println("Las contraseñas no coinciden");
            } finally {
                if (confirmacion != null) {
                    Arrays.fill(confirmacion, '\0');
                }
                if (!coincide) {
                    Arrays.fill(contraseña, '\0');
                }
            }
        }
    }
}
