package comandos;

import Almacenamiento.discoVirtual;
import java.io.Console;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.Scanner;

public class format {

    /*
     * funcion: solicita los datos del disco y ejecuta el formateo del archivo .fs.
     * Salida: sin salida.
     */
    public static void ejecutar(
            Scanner entrada,
            Path archivo,
            boolean reemplazar) throws IOException {

        validarArchivo(archivo, reemplazar);

        long tamaño = solicitarTamaño(entrada);

        int bloque = solicitarBloque(entrada);

        int estrategia = elegirEstrategia(entrada);

        char[] contraseña = solicitarContraseña(entrada);

        try {

            discoVirtual.formatear(
                    archivo,
                    tamaño,
                    bloque,
                    estrategia,
                    contraseña,
                    reemplazar);

            System.out.println(
                    "Disco formateado correctamente");

            System.out.println(
                    "HOME de root: /ROOT");

        } finally {

            Arrays.fill(contraseña, '\0');
        }
    }

    /*
     * funcion: valida el nombre, la extensión y la existencia del archivo del disco.
     * Salida: sin salida.
     */
    private static void validarArchivo(
            Path archivo,
            boolean reemplazar) throws IOException {

        if (archivo == null
                || archivo.getFileName() == null) {

            throw new IOException(
                    "Nombre de archivo inválido");
        }

        String nombre = archivo.getFileName().toString();

        if (nombre.isBlank()
                || nombre.getBytes(
                        StandardCharsets.UTF_8).length > 64) {

            throw new IOException(
                    "Nombre de archivo inválido");
        }

        if (!nombre.toLowerCase(Locale.ROOT)
                .endsWith(".fs")
                || nombre.length() <= 3) {

            throw new IOException(
                    "El archivo debe tener extensión .fs");
        }

        if (Files.isDirectory(archivo)) {

            throw new IOException(
                    "La ruta corresponde a un directorio");
        }

        if (Files.exists(archivo) && !reemplazar) {

            throw new IOException(
                    "El archivo ya existe");
        }
    }

    /*
     * funcion: lee un número entero desde la entrada, repitiendo hasta que sea válido.
     * Salida: el número entero leído.
     */
    private static long leerEntero(
            Scanner entrada) throws IOException {

        while (true) {

            if (!entrada.hasNextLine()) {

                throw new IOException(
                        "Entrada cancelada");
            }

            try {

                return Long.parseLong(
                        entrada.nextLine().strip());

            } catch (NumberFormatException e) {

                System.out.println(
                        "Error: Debe ingresar un número entero");

                System.out.print("Intente nuevamente: ");
            }
        }
    }

    /*
     * funcion: solicita y valida el tamaño del disco en MiB.
     * Salida: el tamaño del disco en MiB.
     */
    private static long solicitarTamaño(
            Scanner entrada) throws IOException {

        while (true) {

            System.out.print(
                    "Tamaño del disco en MiB: ");

            long tamaño = leerEntero(entrada);

            if (tamaño <= 0) {

                System.out.println(
                        "Error: El tamaño debe ser mayor que cero");

                continue;
            }

            try {

                Math.multiplyExact(
                        tamaño, 1024L * 1024L);

                return tamaño;

            } catch (ArithmeticException e) {

                System.out.println(
                        "Error: Tamaño demasiado grande");
            }
        }
    }

    /*
     * funcion: solicita y valida el tamaño de bloque permitido.
     * Salida: el tamaño de bloque elegido.
     */
    private static int solicitarBloque(
            Scanner entrada) throws IOException {

        while (true) {

            System.out.println(
                    "Tamaño de bloque (512, 1024, 2048 o 4096):");

            long bloque = leerEntero(entrada);

            if (bloque == 512
                    || bloque == 1024
                    || bloque == 2048
                    || bloque == 4096) {

                return (int) bloque;
            }

            System.out.println(
                    "Error: Tamaño de bloque inválido");
        }
    }

    /*
     * funcion: solicita y valida la estrategia de asignación.
     * Salida: el código de la estrategia elegida.
     */
    private static int elegirEstrategia(Scanner entrada) throws IOException {
        while (true) {
            System.out.println("Estrategia de asignación:");
            System.out.println("1. Secuencial");
            System.out.println("2. Enlazada");
            System.out.println("3. Indexada");

            long opcion = leerEntero(entrada);

            if (opcion >= 1 && opcion <= 3) {
                return (int) opcion;
            }
            System.out.println("Error: estrategia inválida");
        }
    }

    /*
     * funcion: solicita la contraseña de root y su confirmación.
     * Salida: la contraseña de root confirmada.
     */
    private static char[] solicitarContraseña(
            Scanner entrada) throws IOException {

        while (true) {

            char[] contraseña = leerContraseña(
                    entrada, "Contraseña de root");

            if (contraseña == null) {

                throw new IOException(
                        "Formateo cancelado");
            }

            if (contraseña.length == 0) {

                System.out.println(
                        "Error: La contraseña es obligatoria");

                continue;
            }

            char[] confirmacion = null;

            boolean coinciden = false;

            try {

                confirmacion = leerContraseña(
                        entrada, "Confirme la contraseña");

                if (confirmacion == null) {

                    throw new IOException(
                            "Formateo cancelado");
                }

                coinciden = Arrays.equals(
                        contraseña, confirmacion);

                if (coinciden) {

                    return contraseña;
                }

                System.out.println(
                        "Error: Las contraseñas no coinciden");

            } finally {

                if (confirmacion != null) {

                    Arrays.fill(confirmacion, '\0');
                }

                if (!coinciden) {

                    Arrays.fill(contraseña, '\0');
                }
            }
        }
    }

    /*
     * funcion: lee una contraseña desde la consola sin mostrarla en pantalla.
     * Salida: los caracteres de la contraseña leída.
     */
    private static char[] leerContraseña(
            Scanner entrada,
            String mensaje) {

        Console consola = System.console();

        if (consola != null) {

            return consola.readPassword(
                    "%s: ", mensaje);
        }

        System.out.print(mensaje + ": ");

        return entrada.hasNextLine()
                ? entrada.nextLine().toCharArray()
                : null;
    }
}
