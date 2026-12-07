package comandos;

import Almacenamiento.Contenido;
import Almacenamiento.FCB;
import Almacenamiento.Rutas;
import Almacenamiento.TablaArchivosAbiertos;
import Almacenamiento.discoVirtual;
import Almacenamiento.permisos;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/*
 * funcion: implementa el comando note, un editor de texto para archivos del disco virtual.
 * Salida: sin salida; modifica el contenido del archivo y devuelve el control a la terminal.
 */
public class EditorTexto {

    // Carácter que envía la consola al presionar Ctrl+X.
    private static final char CTRL_X = '\u0018';

    private static final String SEPARADOR = "============================================================";

    private static final String SEPARADOR_FINO = "------------------------------------------------------------";

    /*
     * funcion: abre un archivo, muestra su contenido numerado y permite editarlo
     * línea por línea.
     * Salida: sin salida.
     */
    public static void editar(ContextoTerminal contexto, String[] argumentos)
            throws IOException {

        if (argumentos == null || argumentos.length != 1) {
            throw new IOException("Uso: note <archivo>");
        }

        discoVirtual disco = contexto.getDisco();
        int idArchivo;
        int sesion = contexto.getIdSesion();
        TablaArchivosAbiertos tabla = disco.getTablaArchivosAbiertos();

        synchronized (disco) {
            idArchivo = Rutas.resolver(contexto, argumentos[0]);
            FCB archivo = FCB.leer(disco, idArchivo);

            if (idArchivo < 4 || archivo.tipo() != FCB.ARCHIVO) {
                throw new IOException("Seleccione un archivo de usuario");
            }

            int requeridos = permisos.LECTURA | permisos.ESCRITURA;
            if (!permisos.tienePermiso(
                    archivo,
                    contexto.getUsuarioActual(),
                    contexto.getGrupoActual(),
                    requeridos)) {
                throw new IOException("Permiso denegado");
            }

            // La comprobación de concurrencia y el registro se hacen juntos.
            tabla.abrir(idArchivo, sesion, TablaArchivosAbiertos.Modo.EDICION);
        }

        try {
            String original = new String(
                    Contenido.leer(disco, idArchivo),
                    StandardCharsets.UTF_8);

            StringBuilder borrador = new StringBuilder(original);
            Scanner entrada = contexto.getEntrada();

            mostrarCabecera(argumentos[0], borrador.toString());
            mostrarContenido(borrador.toString());

            while (entrada.hasNextLine()) {
                System.out.print(promptLinea(borrador.toString()));
                String linea = entrada.nextLine();

                if (esSalida(linea)) {
                    boolean hayCambios = !original.contentEquals(borrador);

                    if (hayCambios) {
                        System.out.println();
                        System.out.println(SEPARADOR_FINO);
                        System.out.println(" Hay cambios sin guardar.");
                        System.out.print(" Escriba guardar o descartar: ");

                        if (!entrada.hasNextLine()) {
                            System.out.println();
                            System.out.println(
                                    "[!] Fin de entrada. "
                                            + "Se conserva la última versión guardada.");
                            return;
                        }

                        String decision = entrada.nextLine().strip();

                        if (decision.equalsIgnoreCase("guardar")) {
                            try {
                                byte[] datos = borrador.toString()
                                        .getBytes(StandardCharsets.UTF_8);
                                Contenido.guardar(disco, idArchivo, datos);
                                System.out.printf(
                                        "[OK] Archivo guardado (%d bytes).%n",
                                        datos.length);
                            } catch (IOException error) {
                                System.out.println(
                                        "[!] No se pudo guardar: "
                                                + error.getMessage());
                                System.out.println(
                                        "    El editor sigue abierto.");
                                continue;
                            }
                        } else if (decision.equalsIgnoreCase("descartar")) {
                            System.out.println("[--] Cambios descartados.");
                        } else {
                            System.out.println(
                                    "[!] Decisión inválida. "
                                            + "El editor sigue abierto.");
                            continue;
                        }
                    } else {
                        System.out.println();
                        System.out.println("[OK] Sin cambios. Saliendo del editor.");
                    }

                    return;
                }

                if (linea.equals(":vaciar")) {
                    borrador.setLength(0);
                    System.out.println("[--] Borrador vaciado.");
                    mostrarContenido(borrador.toString());
                    continue;
                }

                if (borrador.length() > 0
                        && borrador.charAt(borrador.length() - 1) != '\n') {
                    borrador.append('\n');
                }
                borrador.append(linea).append('\n');
            }

            System.out.println();
            System.out.println(
                    "[!] Fin de entrada. "
                            + "Se conserva la última versión guardada.");
        } finally {
            tabla.cerrar(idArchivo, sesion, TablaArchivosAbiertos.Modo.EDICION);
        }
    }

    /*
     * funcion: muestra la cabecera del editor con la ruta, el tamaño y las órdenes
     * disponibles.
     * Salida: sin salida.
     */
    private static void mostrarCabecera(String ruta, String contenido) {
        int bytes = contenido.getBytes(StandardCharsets.UTF_8).length;
        int lineas = contarLineas(contenido);

        System.out.println(SEPARADOR);
        System.out.println(" NOTE: " + ruta);
        System.out.printf(" %d bytes | %d linea(s)%n", bytes, lineas);
        System.out.println(" Ctrl+X sale | :vaciar borra el borrador");
        System.out.println(SEPARADOR);
    }

    /*
     * funcion: muestra el contenido del borrador con números de línea.
     * Salida: sin salida.
     */
    private static void mostrarContenido(String contenido) {
        if (contenido.isEmpty()) {
            System.out.println("    (archivo vacío)");
            System.out.println(SEPARADOR_FINO);
            return;
        }

        String[] lineas = contenido.split("\\R", -1);
        int total = lineas.length;

        // El salto final no representa una línea adicional en pantalla.
        if (contenido.endsWith("\n") && total > 0
                && lineas[total - 1].isEmpty()) {
            total--;
        }

        for (int i = 0; i < total; i++) {
            System.out.printf("%4d | %s%n", i + 1, lineas[i]);
        }

        System.out.println(SEPARADOR_FINO);
    }

    /*
     * funcion: construye el prompt de la siguiente línea del borrador.
     * Salida: el texto del prompt.
     */
    private static String promptLinea(String contenido) {
        return String.format("%4d > ", contarLineas(contenido) + 1);
    }

    /*
     * funcion: cuenta las líneas reales de un texto, ignorando el salto final.
     * Salida: el número de líneas.
     */
    private static int contarLineas(String texto) {
        if (texto.isEmpty()) {
            return 0;
        }

        int lineas = 1;
        for (int i = 0; i < texto.length(); i++) {
            if (texto.charAt(i) == '\n') {
                lineas++;
            }
        }

        if (texto.charAt(texto.length() - 1) == '\n') {
            lineas--;
        }

        return lineas;
    }

    /*
     * funcion: reconoce la salida del editor mediante Ctrl+X.
     * Salida: true si debe cerrar el editor, false en caso contrario.
     */
    private static boolean esSalida(String linea) {
        String limpia = linea.strip();
        return linea.indexOf(CTRL_X) >= 0

                || limpia.equalsIgnoreCase("ctrl+x")
                || limpia.equalsIgnoreCase("ctrl-x")
                || limpia.equalsIgnoreCase("^X");
    }
}
