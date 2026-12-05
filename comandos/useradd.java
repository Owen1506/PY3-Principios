package comandos;

import Almacenamiento.Directorios;
import Almacenamiento.FCB;
import Almacenamiento.Grupos;
import Almacenamiento.Usuarios;
import Almacenamiento.discoVirtual;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class useradd implements ComandoConPermisos {

    private record SeleccionGrupo(int id, String nuevoNombre) {
    }

    private final ContextoTerminal contexto;

    public useradd(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public ContextoTerminal getContexto() {
        return contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos == null || argumentos.length != 1) {
            throw new IOException("Uso: useradd <usuario>");
        }
        verificarRoot();

        String nombreUsuario = argumentos[0];
        Usuarios.validarNombre(nombreUsuario);
        for (Usuarios.Cuenta cuenta : Usuarios.listar(contexto.getDisco())) {
            if (cuenta.nombre().equalsIgnoreCase(nombreUsuario)) {
                throw new IOException("El usuario ya existe: " + nombreUsuario);
            }
        }

        String nombreCompleto = leerNombreCompleto();
        char[] contraseña = contexto.leerContraseñaConfirmada("Contraseña");
        try {
            crearUsuario(nombreUsuario, nombreCompleto, contraseña);
        } finally {
            Arrays.fill(contraseña, '\0');
        }
    }

    private String leerNombreCompleto() throws IOException {
        while (true) {
            System.out.print("Nombre completo: ");
            if (!contexto.getEntrada().hasNextLine()) {
                throw new IOException("Entrada cancelada");
            }
            String nombre = contexto.getEntrada().nextLine().strip();
            if (!nombre.isEmpty() && nombre.length() <= 128
                    && nombre.indexOf('\0') < 0) {
                return nombre;
            }
            System.out.println("Ingrese un nombre completo válido (máximo 128 caracteres).");
        }
    }

    private void crearUsuario(
            String nombreUsuario,
            String nombreCompleto,
            char[] contraseña) throws IOException {

        discoVirtual disco = contexto.getDisco();
        synchronized (disco) {
            SeleccionGrupo seleccion = seleccionarGrupo();
            int grupo = seleccion.id();
            boolean grupoCreado = false;
            int directorioUsuarios = -1;
            int home = -1;
            boolean directorioUsuariosCreado = false;

            try {
                if (seleccion.nuevoNombre() != null) {
                    grupo = Grupos.agregar(disco, seleccion.nuevoNombre());
                    grupoCreado = true;
                }

                Map<String, Integer> raiz = Directorios.leer(disco, FCB.RAIZ);
                Integer encontrado = raiz.get("USER");
                if (encontrado == null) {
                    directorioUsuarios = Directorios.crearDirectorio(
                            disco, FCB.RAIZ, "USER", Usuarios.ROOT, Grupos.ROOT);
                    directorioUsuariosCreado = true;
                } else {
                    directorioUsuarios = encontrado;
                    if (FCB.leer(disco, directorioUsuarios).tipo() != FCB.DIRECTORIO) {
                        throw new IOException("/USER existe y no es un directorio");
                    }
                }

                int idUsuario = Usuarios.siguienteId(disco);
                home = Directorios.crearDirectorio(
                        disco,
                        directorioUsuarios,
                        nombreUsuario,
                        idUsuario,
                        grupo);
                FCB.leer(disco, home)
                        .actualizarPermisos(0700)
                        .guardar(disco, home);

                Usuarios.Cuenta cuenta = Usuarios.nuevaCuenta(
                        idUsuario,
                        nombreUsuario,
                        nombreCompleto,
                        grupo,
                        home,
                        contraseña);
                Usuarios.agregar(disco, cuenta);
                System.out.println(
                        "Usuario creado: " + nombreUsuario
                                + " (HOME: /USER/" + nombreUsuario + ")");
            } catch (IOException | RuntimeException error) {
                final int idDirectorioUsuarios = directorioUsuarios;
                final int grupoRollback = grupo;
                boolean usuarioGuardado = false;
                try {
                    usuarioGuardado = Usuarios.contiene(disco, nombreUsuario);
                } catch (IOException errorVerificacion) {
                    error.addSuppressed(errorVerificacion);
                    usuarioGuardado = true;
                }

                if (!usuarioGuardado && home >= 0) {
                    intentarLimpiar(
                            error,
                            () -> Directorios.eliminarEntrada(
                                    disco, idDirectorioUsuarios, nombreUsuario));
                }
                if (!usuarioGuardado
                        && directorioUsuariosCreado
                        && directorioUsuarios >= 0) {
                    intentarLimpiar(
                            error,
                            () -> Directorios.eliminarEntrada(
                                    disco, FCB.RAIZ, "USER"));
                }
                if (!usuarioGuardado && grupoCreado) {
                    intentarLimpiar(
                            error, () -> Grupos.eliminar(disco, grupoRollback));
                }

                if (error instanceof IOException ioError) {
                    throw ioError;
                }
                throw new IOException("No se pudo crear el usuario", error);
            }
        }
    }

    private SeleccionGrupo seleccionarGrupo() throws IOException {
        while (true) {
            List<Grupos.Grupo> grupos = Grupos.listar(contexto.getDisco());
            System.out.println("Grupos disponibles:");
            for (int i = 0; i < grupos.size(); i++) {
                Grupos.Grupo grupo = grupos.get(i);
                System.out.println((i + 1) + ". " + grupo.nombre());
            }
            int crearOpcion = grupos.size() + 1;
            System.out.println(crearOpcion + ". Crear un grupo nuevo");
            System.out.print("Seleccione el grupo principal: ");

            if (!contexto.getEntrada().hasNextLine()) {
                throw new IOException("Entrada cancelada");
            }

            int opcion;
            try {
                opcion = Integer.parseInt(contexto.getEntrada().nextLine().strip());
            } catch (NumberFormatException error) {
                System.out.println("Seleccione un número de la lista.");
                continue;
            }

            if (opcion >= 1 && opcion <= grupos.size()) {
                return new SeleccionGrupo(
                        grupos.get(opcion - 1).id(), null);
            }
            if (opcion == crearOpcion) {
                System.out.print("Nombre del nuevo grupo: ");
                if (!contexto.getEntrada().hasNextLine()) {
                    throw new IOException("Entrada cancelada");
                }
                String nombre = contexto.getEntrada().nextLine().strip();
                Grupos.validarNombre(nombre);
                for (Grupos.Grupo grupo : grupos) {
                    if (grupo.nombre().equalsIgnoreCase(nombre)) {
                        System.out.println("El grupo ya existe; selecciónelo de la lista.");
                        nombre = null;
                        break;
                    }
                }
                if (nombre != null) {
                    return new SeleccionGrupo(-1, nombre);
                }
                continue;
            }
            System.out.println("Opción fuera de rango.");
        }
    }

    @FunctionalInterface
    private interface OperacionLimpieza {
        void ejecutar() throws IOException;
    }

    private static void intentarLimpiar(
            Exception causa,
            OperacionLimpieza limpieza) {
        try {
            limpieza.ejecutar();
        } catch (IOException errorLimpieza) {
            causa.addSuppressed(errorLimpieza);
        }
    }
}
