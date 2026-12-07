package Almacenamiento;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class Usuarios {

    public static final int ROOT = 0;
    private static final int MAGIC = 0x55535232;
    private static final int ITERACIONES = 600_000;
    private static final int BYTES_SAL = 16;
    private static final int BYTES_HASH = 32;

    public record Cuenta(int id, String nombre, String nombreCompleto,
            int grupo, int home, byte[] sal, byte[] hash) {
        /*
         * funcion: verifica si una contraseña corresponde a la cuenta.
         * Salida: true si la contraseña es correcta, false en caso contrario.
         */
        public boolean verificarContraseña(char[] contraseña) throws IOException {
            return MessageDigest.isEqual(hash, derivar(contraseña, sal));
        }
    }

    /*
     * funcion: crea el contenido inicial del registro de usuarios con la cuenta root.
     * Salida: los bytes serializados del registro de usuarios.
     */
    static byte[] crearRoot(char[] contraseña) throws IOException {
        return serializar(List.of(crearCuenta(
                ROOT, "root", "root", Grupos.ROOT, FCB.HOME_ROOT, contraseña)));
    }

    /*
     * funcion: lista las cuentas de usuario registradas en el disco virtual.
     * Salida: la lista de cuentas.
     */
    public static List<Cuenta> listar(discoVirtual disco) throws IOException {

        byte[] contenido = Contenido.leer(disco, FCB.USUARIOS);
        if (contenido.length == 0) {
            throw new IOException("El registro de usuarios está vacío");
        }

        List<Cuenta> cuentas = new ArrayList<>();
        try (DataInputStream datos = new DataInputStream(
                new ByteArrayInputStream(contenido))) {
            int primerCampo = datos.readInt();
            if (primerCampo == MAGIC) {
                while (datos.available() > 0) {
                    cuentas.add(leerCuenta(datos, true));
                }
            } else {
                int id = primerCampo;
                while (true) {
                    cuentas.add(leerCuentaAntigua(datos, id));
                    if (datos.available() == 0) {
                        break;
                    }
                    id = datos.readInt();
                }
            }
        } catch (IOException error) {
            throw new IOException("Registro de usuarios inválido", error);
        }
        return cuentas;
    }

    /*
     * funcion: lee una cuenta desde el flujo de datos actual.
     * Salida: la cuenta leída.
     */
    private static Cuenta leerCuenta(DataInputStream datos, boolean conNombreCompleto)
            throws IOException {
        int id = datos.readInt();
        String nombre = datos.readUTF();
        String nombreCompleto = conNombreCompleto ? datos.readUTF() : nombre;
        int grupo = datos.readInt();
        int home = datos.readInt();
        byte[] sal = new byte[BYTES_SAL];
        byte[] hash = new byte[BYTES_HASH];
        datos.readFully(sal);
        datos.readFully(hash);
        return new Cuenta(id, nombre, nombreCompleto, grupo, home, sal, hash);
    }

    /*
     * funcion: lee una cuenta con el formato antiguo del registro.
     * Salida: la cuenta leída.
     */
    private static Cuenta leerCuentaAntigua(DataInputStream datos, int id)
            throws IOException {
        String nombre = datos.readUTF();
        int grupo = datos.readInt();
        int home = datos.readInt();
        byte[] sal = new byte[BYTES_SAL];
        byte[] hash = new byte[BYTES_HASH];
        datos.readFully(sal);
        datos.readFully(hash);
        return new Cuenta(id, nombre, nombre, grupo, home, sal, hash);
    }

    /*
     * funcion: busca una cuenta por su nombre de usuario.
     * Salida: la cuenta encontrada.
     */
    public static Cuenta buscar(discoVirtual disco, String nombre) throws IOException {
        if (nombre == null) {
            throw new IOException("Nombre de usuario inválido");
        }
        for (Cuenta cuenta : listar(disco)) {
            if (cuenta.nombre().equalsIgnoreCase(nombre)) {
                return cuenta;
            }
        }
        throw new IOException("Usuario inexistente: " + nombre);
    }

    /*
     * funcion: indica si existe un usuario con el nombre indicado.
     * Salida: true si existe, false en caso contrario.
     */
    public static boolean contiene(discoVirtual disco, String nombre)
            throws IOException {
        if (nombre == null) {
            return false;
        }
        for (Cuenta cuenta : listar(disco)) {
            if (cuenta.nombre().equalsIgnoreCase(nombre)) {
                return true;
            }
        }
        return false;
    }

    /*
     * funcion: busca una cuenta por su identificador.
     * Salida: la cuenta encontrada.
     */
    public static Cuenta buscarPorId(discoVirtual disco, int id) throws IOException {
        for (Cuenta cuenta : listar(disco)) {
            if (cuenta.id() == id) {
                return cuenta;
            }
        }
        throw new IOException("Usuario inexistente: " + id);
    }

    /*
     * funcion: obtiene el nombre de usuario a partir de su identificador.
     * Salida: el nombre del usuario.
     */
    public static String nombre(discoVirtual disco, int id) throws IOException {
        return buscarPorId(disco, id).nombre();
    }

    /*
     * funcion: crea una nueva cuenta validando sus datos.
     * Salida: la cuenta creada.
     */
    public static Cuenta nuevaCuenta(
            int id,
            String nombre,
            String nombreCompleto,
            int grupo,
            int home,
            char[] contraseña) throws IOException {

        validarNombre(nombre);
        if (nombreCompleto == null || nombreCompleto.isBlank()) {
            throw new IOException("El nombre completo es obligatorio");
        }
        if (contraseña == null || contraseña.length == 0) {
            throw new IOException("La contraseña no puede estar vacía");
        }
        return crearCuenta(
                id,
                nombre,
                nombreCompleto.strip(),
                grupo,
                home,
                contraseña);
    }

    /*
     * funcion: construye una cuenta generando su sal y su hash de contraseña.
     * Salida: la cuenta creada.
     */
    private static Cuenta crearCuenta(
            int id,
            String nombre,
            String nombreCompleto,
            int grupo,
            int home,
            char[] contraseña) throws IOException {

        byte[] sal = new byte[BYTES_SAL];
        new SecureRandom().nextBytes(sal);
        return new Cuenta(
                id,
                nombre,
                nombreCompleto,
                grupo,
                home,
                sal,
                derivar(contraseña, sal));
    }

    /*
     * funcion: calcula el siguiente identificador de usuario disponible.
     * Salida: el siguiente id de usuario.
     */
    public static int siguienteId(discoVirtual disco) throws IOException {
        int maximo = ROOT;
        for (Cuenta cuenta : listar(disco)) {
            maximo = Math.max(maximo, cuenta.id());
        }
        if (maximo == Integer.MAX_VALUE) {
            throw new IOException("No hay identificadores de usuario disponibles");
        }
        return maximo + 1;
    }

    /*
     * funcion: agrega una nueva cuenta al registro de usuarios.
     * Salida: sin salida.
     */
    public static void agregar(discoVirtual disco, Cuenta nueva) throws IOException {
        synchronized (disco) {
            List<Cuenta> cuentas = listar(disco);
            for (Cuenta cuenta : cuentas) {
                if (cuenta.id() == nueva.id()
                        || cuenta.nombre().equalsIgnoreCase(nueva.nombre())) {
                    throw new IOException("El usuario ya existe: " + nueva.nombre());
                }
            }
            Grupos.nombre(disco, nueva.grupo());
            FCB home = FCB.leer(disco, nueva.home());
            if (home.tipo() != FCB.DIRECTORIO) {
                throw new IOException("El HOME del usuario no es un directorio");
            }
            cuentas.add(nueva);
            Contenido.guardar(disco, FCB.USUARIOS, serializar(cuentas));
        }
    }

    /*
     * funcion: actualiza la contraseña de una cuenta generando una nueva sal y hash.
     * Salida: sin salida.
     */
    public static void actualizarContraseña(
            discoVirtual disco,
            int id,
            char[] contraseña) throws IOException {

        synchronized (disco) {
            if (contraseña == null || contraseña.length == 0) {
                throw new IOException("La contraseña no puede estar vacía");
            }
            List<Cuenta> cuentas = listar(disco);
            boolean encontrado = false;
            List<Cuenta> actualizadas = new ArrayList<>(cuentas.size());
            for (Cuenta cuenta : cuentas) {
                if (cuenta.id() == id) {
                    byte[] sal = new byte[BYTES_SAL];
                    new SecureRandom().nextBytes(sal);
                    actualizadas.add(new Cuenta(
                            cuenta.id(),
                            cuenta.nombre(),
                            cuenta.nombreCompleto(),
                            cuenta.grupo(),
                            cuenta.home(),
                            sal,
                            derivar(contraseña, sal)));
                    encontrado = true;
                } else {
                    actualizadas.add(cuenta);
                }
            }
            if (!encontrado) {
                throw new IOException("Usuario inexistente: " + id);
            }
            Contenido.guardar(disco, FCB.USUARIOS, serializar(actualizadas));
        }
    }

    /*
     * funcion: indica si algún usuario pertenece al grupo indicado.
     * Salida: true si el grupo tiene usuarios, false en caso contrario.
     */
    public static boolean usaGrupo(discoVirtual disco, int idGrupo)
            throws IOException {
        for (Cuenta cuenta : listar(disco)) {
            if (cuenta.grupo() == idGrupo) {
                return true;
            }
        }
        return false;
    }

    /*
     * funcion: valida que el nombre de un usuario sea correcto.
     * Salida: sin salida.
     */
    public static void validarNombre(String nombre) throws IOException {
        if (nombre == null
                || !nombre.matches("[A-Za-z_][A-Za-z0-9._-]{0,31}")) {
            throw new IOException(
                    "El usuario debe iniciar con letra o _ y contener hasta 32 caracteres válidos");
        }
    }

    /*
     * funcion: serializa una lista de cuentas en bytes.
     * Salida: los bytes que representan las cuentas.
     */
    private static byte[] serializar(List<Cuenta> cuentas) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream datos = new DataOutputStream(bytes)) {
            datos.writeInt(MAGIC);
            for (Cuenta cuenta : cuentas) {
                datos.writeInt(cuenta.id());
                datos.writeUTF(cuenta.nombre());
                datos.writeUTF(cuenta.nombreCompleto());
                datos.writeInt(cuenta.grupo());
                datos.writeInt(cuenta.home());
                datos.write(cuenta.sal());
                datos.write(cuenta.hash());
            }
        }
        return bytes.toByteArray();
    }

    /*
     * funcion: deriva el hash de una contraseña usando PBKDF2 con la sal indicada.
     * Salida: el hash derivado.
     */
    private static byte[] derivar(char[] contraseña, byte[] sal) throws IOException {
        PBEKeySpec parametros = new PBEKeySpec(
                contraseña, sal, ITERACIONES, BYTES_HASH * 8);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(parametros).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IOException("No se pudo procesar la contraseña", e);
        } finally {
            parametros.clearPassword();
        }
    }
}
