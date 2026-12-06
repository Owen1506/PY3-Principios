import Almacenamiento.*;
import comandos.ContextoTerminal;
import comandos.EditorTexto;
import comandos.Sesiones;
import comandos.cat;
import comandos.cd;
import comandos.chgrp;
import comandos.chmod;
import comandos.chown;
import comandos.format;
import comandos.groupadd;
import comandos.infoFS;
import comandos.ls;
import comandos.mkdir;
import comandos.mv;
import comandos.passwd;
import comandos.pwd;
import comandos.rm;
import comandos.su;
import comandos.touch;
import comandos.useradd;
import comandos.viewFCB;
import comandos.viewFilesOpen;
import comandos.whereis;
import comandos.whoami;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Scanner;

public class terminal {

    public static void iniciar(String[] argumentos) throws IOException {
        Scanner entrada = new Scanner(System.in);

        try (discoVirtual disco = iniciarDisco(entrada, argumentos)) {
            Sesiones sesiones = new Sesiones(disco, entrada);
            ejecutarBucle(entrada, sesiones);
        }
    }

    private static discoVirtual iniciarDisco(Scanner entrada, String[] argumentos)
            throws IOException {

        if (argumentos != null && argumentos.length > 0) {
            discoVirtual disco = new discoVirtual();
            disco.abrirDisco(argumentos[0]);
            return disco;
        }

        while (true) {
            System.out.println("1. Crear y formatear disco");
            System.out.println("2. Abrir disco existente");
            System.out.print("Seleccione una opcion: ");

            if (!entrada.hasNextLine()) {
                throw new IOException("Entrada cancelada");
            }

            String opcion = entrada.nextLine().strip();

            if ("1".equals(opcion)) {
                Path archivo = solicitarNombreDisco(entrada);
                format.ejecutar(entrada, archivo, false);

                discoVirtual disco = new discoVirtual();
                disco.abrirDisco(archivo.toString());
                return disco;
            }

            if ("2".equals(opcion)) {
                System.out.print("Archivo del disco: ");
                if (!entrada.hasNextLine()) {
                    throw new IOException("Entrada cancelada");
                }

                Path archivo = Path.of(entrada.nextLine().strip());
                if (!Files.isRegularFile(archivo)) {
                    System.out.println("Error: El disco virtual no existe");
                    continue;
                }

                discoVirtual disco = new discoVirtual();
                disco.abrirDisco(archivo.toString());
                return disco;
            }

            System.out.println("Error: opcion invalida");
        }
    }

    private static Path solicitarNombreDisco(Scanner entrada) throws IOException {
        while (true) {
            System.out.print("Nombre del disco (.fs): ");
            if (!entrada.hasNextLine()) {
                throw new IOException("Entrada cancelada");
            }

            String nombre = entrada.nextLine().strip();
            if (nombre.toLowerCase(Locale.ROOT).endsWith(".fs")) {
                return Path.of(nombre);
            }

            System.out.println("Error: El archivo debe tener extension .fs");
        }
    }

    private static void ejecutarBucle(Scanner entrada, Sesiones sesiones)
        throws IOException {

        while (true) {
            ContextoTerminal contexto = sesiones.actual();

            if (contexto == null) {
                System.out.print("Sin sesión [sesion nueva | sesion listar | sesion usar <id> | exit] > ");
            } else {
                discoVirtual disco = contexto.getDisco();
                VolumeControlBlock vcb = disco.leerVCB();
                String ruta = Rutas.obtenerRuta(disco, contexto.getDirectorioActual());
                String usuario = Usuarios.nombre(disco, contexto.getUsuarioActual());

                System.out.print(usuario + "@" + vcb.getNombreFS() + ":" + ruta + "# ");
            }

            if (!entrada.hasNextLine()) {
                return;
            }

            String linea = entrada.nextLine().strip();
            if (linea.isEmpty()) {
                continue;
            }

            String[] partes = linea.split("\\s+");
            String comando = partes[0].toLowerCase(Locale.ROOT);
            String[] argumentos = new String[partes.length - 1];
            System.arraycopy(partes, 1, argumentos, 0, argumentos.length);

            try {
                if (contexto == null
                        && !comando.equals("sesion")
                        && !comando.equals("help")
                        && !comando.equals("exit")) {
                    throw new IOException("Primero abra o retome una sesión");
                }
                switch (comando) {
                    case "exit" -> {
                        return;
                    }
                    case "clear" ->
                        limpiarPantalla();
                    case "help" ->
                        mostrarAyuda();
                    case "pwd" ->
                        new pwd(contexto).ejecutar(argumentos);
                    case "mkdir" ->
                        new mkdir(contexto).ejecutar(argumentos);
                    case "ls" ->
                        new ls(contexto).ejecutar(argumentos);
                    case "cd" ->
                        new cd(contexto).ejecutar(argumentos);
                    case "touch" ->
                        new touch(contexto).ejecutar(argumentos);
                    case "cat" ->
                        new cat(contexto).ejecutar(argumentos);
                    case "rm" ->
                        new rm(contexto).ejecutar(argumentos);
                    case "mv" ->
                        new mv(contexto).ejecutar(argumentos);
                    case "infofs" ->
                        new infoFS(contexto).ejecutar(argumentos);
                    case "viewfcb" ->
                        new viewFCB(contexto).ejecutar(argumentos);
                    case "viewfilesopen" ->
                        new viewFilesOpen(contexto).ejecutar(argumentos);
                    case "whereis" ->
                        new whereis(contexto).ejecutar(argumentos);
                    case "chmod" ->
                        new chmod(contexto).ejecutar(argumentos);
                    case "chown" ->
                        new chown(contexto).ejecutar(argumentos);
                    case "chgrp" ->
                        new chgrp(contexto).ejecutar(argumentos);
                    case "useradd" ->
                        new useradd(contexto).ejecutar(argumentos);
                    case "groupadd" ->
                        new groupadd(contexto).ejecutar(argumentos);
                    case "passwd" ->
                        new passwd(contexto).ejecutar(argumentos);
                    case "su" ->
                        new su(contexto).ejecutar(argumentos);
                    case "whoami" ->
                        new whoami(contexto).ejecutar(argumentos);
                    case "sesion" -> sesiones.ejecutar(argumentos);

                    case "note" -> {
                        String[] solicitudSesion = EditorTexto.editar(contexto, argumentos);

                        if (solicitudSesion != null) {
                            sesiones.ejecutar(solicitudSesion);
                        }
                    }

                    default ->
                        System.out.println(
                                "Comando no implementado: " + comando);
                }
            } catch (Exception error) {
                System.out.println("Error: " + error.getMessage());
            }
        }
    }

    private static void limpiarPantalla() {
        System.out.print("\033[H\033[2J");
        System.out.flush();
    }

    private static void mostrarAyuda() {
        System.out.println("Comandos disponibles:");
        System.out.println("  mkdir <nombre> [nombre...]");
        System.out.println("  pwd");
        System.out.println("  ls [-R] [ruta]");
        System.out.println("  cd <directorio>");
        System.out.println("  touch <archivo> [archivo...]");
        System.out.println("  cat <archivo>");
        System.out.println("  rm [-R] <ruta> [ruta...]");
        System.out.println("  mv <origen> <destino>");
        System.out.println("  infoFS");
        System.out.println("  viewFCB <ruta>");
        System.out.println("  viewFilesOpen");
        System.out.println("  whereis <nombre> [ruta]");
        System.out.println("  chmod <permisos> <ruta>");
        System.out.println("  chown [-R] <usuario> <ruta>");
        System.out.println("  chgrp [-R] <grupo> <ruta>");
        System.out.println("  useradd <usuario>");
        System.out.println("  groupadd <grupo>");
        System.out.println("  passwd <usuario>");
        System.out.println("  su [usuario]");
        System.out.println("  whoami");
        System.out.println("  clear");
        System.out.println("  help");
        System.out.println("  exit");
        System.out.println("  sesion nueva [usuario] | listar | usar <id> | cerrar");
        System.out.println("  note <archivo>");
    }
}
