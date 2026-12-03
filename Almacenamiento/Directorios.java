package Almacenamiento;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class Directorios {
    // Codifica un mapa de entradas de directorio en un arreglo de bytes.
    public static byte[] codificar(Map<String, Integer> entradas) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream datos = new DataOutputStream(bytes)) {
            for (var entrada : entradas.entrySet()) {
                datos.writeUTF(entrada.getKey());
                datos.writeInt(entrada.getValue());
            }
        }
        return bytes.toByteArray();
    }

    public static String normalizarNombre(String nombre)
            throws IOException {

        if (nombre == null) {
            throw new IOException("Nombre inválido");
        }

        return nombre.strip().toUpperCase(Locale.ROOT);
    }

    /*
     * ¿Qué hace?
     * Crea un directorio dentro de otro directorio.
     *
     * ¿Quién lo llama?
     * El comando mkdir.
     */
    public static int crearDirectorio(
            discoVirtual disco,
            int idPadre,
            String nombre,
            int propietario,
            int grupo) throws IOException {

        synchronized (disco) {

            nombre = normalizarNombre(nombre);

            // Validar nombre.
            if (nombre.isBlank()
                    || nombre.contains("/")
                    || nombre.equals(".")
                    || nombre.equals("..")
                    || nombre.indexOf('\0') >= 0) {

                throw new IOException("Nombre inválido");
            }

            // Leer el directorio padre.
            Map<String, Integer> entradas = leer(disco, idPadre);

            // Comprobar que no exista.
            if (entradas.containsKey(nombre)) {

                throw new IOException(
                        "El directorio ya existe");
            }

            // Buscar un FCB disponible.
            int nuevoID = FCB.buscarLibre(disco);

            VolumeControlBlock vcb = disco.leerVCB();

            long particion = disco.leerMBR()
                    .getParticion().getInicioBytes();

            // Crear el FCB del directorio vacío.
            FCB nuevo = new FCB(
                    FCB.DIRECTORIO,
                    propietario,
                    grupo,
                    0755,
                    -1,
                    0,
                    0,
                    idPadre);

            // Preparar las nuevas entradas.
            entradas.put(nombre, nuevoID);

            // Comprobar que se puedan codificar.
            byte[] datos = codificar(entradas);

            // Guardar el nuevo FCB.
            nuevo.escribir(
                    disco, vcb, particion, nuevoID);

            disco.sincronizar();

            try {

                // Guardar el directorio padre actualizado.
                Contenido.guardar(disco, idPadre, datos);

            } catch (IOException error) {

                try {

                    // Comprobar el estado real del padre.
                    Map<String, Integer> actuales = leer(disco, idPadre);

                    // Limpiar el FCB si no está referenciado.
                    if (!actuales.containsValue(nuevoID)) {

                        FCB.limpiar(disco, nuevoID);

                        disco.sincronizar();
                    }

                } catch (IOException errorRecuperacion) {

                    error.addSuppressed(errorRecuperacion);
                }

                throw error;
            }

            return nuevoID;
        }
    }

    public static int crearArchivo(
            discoVirtual disco,
            int idPadre,
            String nombre,
            int propietario,
            int grupo) throws IOException {

        synchronized (disco) {
            nombre = normalizarNombre(nombre);
            if (nombre.isBlank()
                    || nombre.contains("/")
                    || nombre.equals(".")
                    || nombre.equals("..")
                    || nombre.indexOf('\0') >= 0) {
                throw new IOException("Nombre inválido");
            }

            Map<String, Integer> entradas = leer(disco, idPadre);
            if (entradas.containsKey(nombre)) {
                throw new IOException("El elemento ya existe: " + nombre);
            }

            int nuevoID = FCB.buscarLibre(disco);
            VolumeControlBlock vcb = disco.leerVCB();
            long particion = disco.leerMBR().getParticion().getInicioBytes();

            FCB nuevo = new FCB(
                    FCB.ARCHIVO,
                    propietario,
                    grupo,
                    0644,
                    -1,
                    0,
                    0,
                    idPadre);

            entradas.put(nombre, nuevoID);
            byte[] datos = codificar(entradas);
            nuevo.escribir(disco, vcb, particion, nuevoID);
            disco.sincronizar();

            try {
                Contenido.guardar(disco, idPadre, datos);
            } catch (IOException error) {
                try {
                    Map<String, Integer> actuales = leer(disco, idPadre);
                    if (!actuales.containsValue(nuevoID)) {
                        FCB.limpiar(disco, nuevoID);
                        disco.sincronizar();
                    }
                } catch (IOException errorRecuperacion) {
                    error.addSuppressed(errorRecuperacion);
                }
                throw error;
            }

            return nuevoID;
        }
    }

    // Decodifica un arreglo de bytes en un mapa de entradas de directorio.
    public static Map<String, Integer> leer(
            discoVirtual disco, int id) throws IOException {

        synchronized (disco) {

            FCB directorio = FCB.leer(disco, id);

            if (directorio.tipo() != FCB.DIRECTORIO) {
                throw new IOException(
                        "El FCB indicado no es un directorio");
            }

            Map<String, Integer> entradas = new LinkedHashMap<>();

            byte[] contenido = Contenido.leer(disco, id);

            try (DataInputStream datos = new DataInputStream(
                    new ByteArrayInputStream(contenido))) {

                while (datos.available() > 0) {

                    entradas.put(
                            datos.readUTF(),
                            datos.readInt());
                }
            }

            return entradas;
        }
    }

    // se encarga de guardar si hay nuevo contenido reserva mas
    public static void guardar(
            discoVirtual disco,
            int id,
            Map<String, Integer> entradas)
            throws IOException {

        synchronized (disco) {

            FCB fcb = FCB.leer(disco, id);

            if (fcb.tipo() != FCB.DIRECTORIO) {

                throw new IOException(
                        "El elemento no es un directorio");
            }

            byte[] datos = codificar(entradas);

            Contenido.guardar(disco, id, datos);
        }
    }

}
