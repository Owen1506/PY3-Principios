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
            // Validar el nombre del directorio.
            if (nombre == null
                    || nombre.isBlank()
                    || nombre.contains("/")
                    || nombre.equals(".")
                    || nombre.equals("..")
                    || nombre.indexOf('\0') >= 0) {

                throw new IOException("Nombre inválido");
            }

            // Obtener las entradas del directorio padre.
            Map<String, Integer> entradas = leer(disco, idPadre);

            // Comprobar que el nombre no exista.
            if (entradas.containsKey(nombre)) {
                throw new IOException(
                        "El directorio ya existe");
            }

            // Buscar un FCB disponible.
            int nuevoID = FCB.buscarLibre(disco);

            // Obtener la información del disco.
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
                    0,idPadre);

            // Guardar el nuevo FCB en el disco.
            nuevo.escribir(
                    disco, vcb, particion, nuevoID);

            // Agregar la referencia al directorio padre.
            entradas.put(nombre, nuevoID);

            // Guardar el directorio padre actualizado.
            guardar(disco, idPadre, entradas);

            return nuevoID;
        }
    }

    // Decodifica un arreglo de bytes en un mapa de entradas de directorio.
    public static Map<String, Integer> leer(discoVirtual disco, int id) throws IOException {
        FCB directorio = FCB.leer(disco, id);
        if (directorio.tipo() != FCB.DIRECTORIO) {
            throw new IOException("El FCB indicado no es un directorio");
        }
        Map<String, Integer> entradas = new LinkedHashMap<>();
        try (DataInputStream datos = new DataInputStream(
                new ByteArrayInputStream(directorio.leerContenido(disco)))) {
            while (datos.available() > 0) {
                entradas.put(datos.readUTF(), datos.readInt());
            }
        }
        return entradas;
    }

    // se encarga de guardar si hay nuevo contenido reserva mas
    public static void guardar(discoVirtual disco, int id, Map<String, Integer> entradas)
            throws IOException {
        FCB anterior = FCB.leer(disco, id);// recupera la info de la carpeta

        if (anterior.tipo() != FCB.DIRECTORIO) {
            throw new IOException(anterior + "  No es un directorio valido");

        }
        VolumeControlBlock vcb = disco.leerVCB();
        long particion = disco.leerMBR().getParticion().getInicioBytes();
        byte[] contenido = codificar(entradas);// convierte la entrada en bytes

        int tamañoBloque = vcb.getTamañoBloque();

        int cantidadBloques = (int) ((contenido.length + (long) tamañoBloque - 1)
                / tamañoBloque);

        long primerBloque = -1;
        // Se reservan nuevos bloques si hay contenido.
        if (cantidadBloques > 0) {

            primerBloque = disco.reservarBloques(
                    cantidadBloques);

            disco.escribir(
                    disco.posicionBloque(primerBloque),
                    contenido);
        }
        // Se construye el FCB actualizado si hay nuevo contenido
        FCB actualizado = new FCB(
                anterior.tipo(),
                anterior.propietario(),
                anterior.grupo(),
                anterior.permisos(),
                primerBloque,
                cantidadBloques,
                contenido.length, anterior.padre()
            );

        actualizado.escribir(disco, vcb, particion, id);

        // Se liberan los bloques anteriores.
        if (anterior.cantidadBloques() > 0) {

            disco.liberarBloques(
                    anterior.primerBloque(),
                    anterior.cantidadBloques());
        }

    }

}
