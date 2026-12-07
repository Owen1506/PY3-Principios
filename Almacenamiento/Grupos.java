package Almacenamiento;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class Grupos {

    public static final int ROOT = 0;

    public record Grupo(int id, String nombre) {
    }

    /*
     * funcion: crea el contenido inicial del registro de grupos con el grupo root.
     * Salida: los bytes serializados del registro de grupos.
     */
    static byte[] crearRoot() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream datos = new DataOutputStream(bytes)) {
            datos.writeInt(ROOT);
            datos.writeUTF("root");
        }
        return bytes.toByteArray();
    }

    /*
     * funcion: obtiene el nombre de un grupo por su id.
     * Salida: el nombre del grupo.
     */
    public static String nombre(discoVirtual disco, int id) throws IOException {
        for (Grupo grupo : listar(disco)) {
            if (grupo.id() == id) {
                return grupo.nombre();
            }
        }
        throw new IOException("Grupo inexistente: " + id);
    }

    /*
     * funcion: busca el id de un grupo por su nombre.
     * Salida: el id del grupo encontrado.
     */
    public static int buscarId(discoVirtual disco, String nombre) throws IOException {
        if (nombre == null || nombre.isBlank()) {
            throw new IOException("Nombre de grupo inválido");
        }
        for (Grupo grupo : listar(disco)) {
            if (grupo.nombre().equalsIgnoreCase(nombre)) {
                return grupo.id();
            }
        }
        throw new IOException("Grupo inexistente: " + nombre);
    }

    /*
     * funcion: lista los grupos registrados en el disco virtual.
     * Salida: la lista de grupos.
     */
    public static List<Grupo> listar(discoVirtual disco) throws IOException {

        byte[] contenido = Contenido.leer(disco, FCB.GRUPOS);
        List<Grupo> grupos = new ArrayList<>();
        try (DataInputStream datos = new DataInputStream(new ByteArrayInputStream(contenido))) {
            while (datos.available() > 0) {
                int id = datos.readInt();
                grupos.add(new Grupo(id, datos.readUTF()));
            }
        }
        return grupos;
    }

    /*
     * funcion: agrega un nuevo grupo al registro de grupos.
     * Salida: el id del grupo creado.
     */
    public static int agregar(discoVirtual disco, String nombre) throws IOException {
        validarNombre(nombre);
        synchronized (disco) {
            List<Grupo> grupos = listar(disco);
            int maximo = ROOT;
            for (Grupo grupo : grupos) {
                if (grupo.nombre().equalsIgnoreCase(nombre)) {
                    throw new IOException("El grupo ya existe: " + nombre);
                }
                maximo = Math.max(maximo, grupo.id());
            }
            if (maximo == Integer.MAX_VALUE) {
                throw new IOException("No hay identificadores de grupo disponibles");
            }

            int id = maximo + 1;
            grupos.add(new Grupo(id, nombre));
            Contenido.guardar(disco, FCB.GRUPOS, serializar(grupos));
            return id;
        }
    }

    /*
     * funcion: elimina un grupo del registro si no tiene usuarios asociados.
     * Salida: sin salida.
     */
    public static void eliminar(discoVirtual disco, int id) throws IOException {
        if (id == ROOT) {
            throw new IOException("No se puede eliminar el grupo root");
        }
        synchronized (disco) {
            if (Usuarios.usaGrupo(disco, id)) {
                throw new IOException("El grupo todavía tiene usuarios");
            }
            List<Grupo> grupos = listar(disco);
            boolean eliminado = grupos.removeIf(grupo -> grupo.id() == id);
            if (!eliminado) {
                throw new IOException("Grupo inexistente: " + id);
            }
            Contenido.guardar(disco, FCB.GRUPOS, serializar(grupos));
        }
    }

    /*
     * funcion: valida que el nombre de un grupo sea correcto.
     * Salida: sin salida.
     */
    public static void validarNombre(String nombre) throws IOException {
        if (nombre == null
                || !nombre.matches("[A-Za-z_][A-Za-z0-9._-]{0,31}")) {
            throw new IOException(
                    "El grupo debe iniciar con letra o _ y contener hasta 32 caracteres válidos");
        }
    }

    /*
     * funcion: serializa una lista de grupos en bytes.
     * Salida: los bytes que representan los grupos.
     */
    private static byte[] serializar(List<Grupo> grupos) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream datos = new DataOutputStream(bytes)) {
            for (Grupo grupo : grupos) {
                datos.writeInt(grupo.id());
                datos.writeUTF(grupo.nombre());
            }
        }
        return bytes.toByteArray();
    }
}
