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

public class EditorTexto {

    // Carácter que envía la consola al presionar Ctrl+X.
    private static final char CTRL_X = '\u0018';

    /*
     * ¿Qué hace? Edita un archivo de texto existente.
     * ¿Quién lo llama? terminal.java mediante el comando note.
     * Devuelve los argumentos de "sesion" si el usuario solicitó cambiar
     * de sesión desde el editor. Al salir normalmente devuelve null.
     */
    public static String[] editar(ContextoTerminal contexto, String[] argumentos)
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

            System.out.println("Archivo: " + argumentos[0]);
            System.out.println(original);
            System.out.println("Escriba para agregar líneas.");
            System.out.println(":vaciar borra el texto del borrador.");
            System.out.println("Ctrl+X cierra el editor (:salir también es válido).");
            System.out.println(":sesion usar <id> cierra el editor y solicita otra sesión.");

            while (entrada.hasNextLine()) {
                String linea = entrada.nextLine();
                boolean salir = esSalida(linea);

                if (salir || linea.startsWith(":sesion ")) {
                    boolean hayCambios = !original.contentEquals(borrador);

                    if (hayCambios) {
                        System.out.print("Escriba guardar o descartar: ");

                        if (!entrada.hasNextLine()) {
                            break;
                        }

                        String decision = entrada.nextLine().strip();

                        if (decision.equalsIgnoreCase("guardar")) {
                            try {
                                byte[] datos = borrador.toString()
                                        .getBytes(StandardCharsets.UTF_8);
                                Contenido.guardar(disco, idArchivo, datos);
                                System.out.println("Archivo guardado");
                            } catch (IOException error) {
                                System.out.println("No se pudo guardar: " + error.getMessage());
                                System.out.println("El editor sigue abierto.");
                                continue;
                            }
                        } else if (decision.equalsIgnoreCase("descartar")) {
                            System.out.println("Cambios descartados");
                        } else {
                            System.out.println("Decisión inválida. El editor sigue abierto.");
                            continue;
                        }
                    }

                    if (salir) {
                        return null;
                    }

                    return linea.substring(":sesion ".length()).strip().split("\\s+");
                }

                if (linea.equals(":vaciar")) {
                    borrador.setLength(0);
                } else {
                    if (borrador.length() > 0
                            && borrador.charAt(borrador.length() - 1) != '\n') {
                        borrador.append('\n');
                    }
                    borrador.append(linea).append('\n');
                }
            }

            System.out.println("Fin de entrada. Se conserva la última versión guardada.");
            return null;
        } finally {
            tabla.cerrar(idArchivo, sesion, TablaArchivosAbiertos.Modo.EDICION);
        }
    }

    /*
     * ¿Qué hace?
     * Reconoce la salida del editor mediante Ctrl+X. También acepta :salir
     * y las representaciones textuales de la combinación para consolas que
     * no entregan el carácter de control directamente.
     */
    private static boolean esSalida(String linea) {
        String limpia = linea.strip();
        return linea.indexOf(CTRL_X) >= 0
                || limpia.equals(":salir")
                || limpia.equalsIgnoreCase("ctrl+x")
                || limpia.equalsIgnoreCase("ctrl-x")
                || limpia.equalsIgnoreCase("^X");
    }
}
