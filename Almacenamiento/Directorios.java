package Almacenamiento;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
// aca se guarda la informacion de los directorios y archivos, se encarga de crear, eliminar y mover entradas de directorio
public class Directorios {
    /*
     * funcion: codifica un mapa de entradas de directorio en un arreglo de bytes.
     * Salida: los bytes que representan las entradas del directorio.
     */
    public static byte[] codificar(Map<String, Integer> entradas) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();// Se utiliza un ByteArrayOutputStream para almacenar los datos codificados en memoria.
        try (DataOutputStream datos = new DataOutputStream(bytes)) {
            for (var entrada : entradas.entrySet()) {// Se itera sobre cada entrada del mapa de entradas de directorio y se escribe el nombre y el ID en el DataOutputStream.
                datos.writeUTF(entrada.getKey());
                datos.writeInt(entrada.getValue());
            }
        }
        return bytes.toByteArray();
    }
    /*
     * funcion: normaliza el nombre de un archivo o directorio eliminando espacios y pasándolo a mayúsculas.
     * Salida: el nombre normalizado.
     */
    public static String normalizarNombre(String nombre)
            throws IOException {

        if (nombre == null) {
            throw new IOException("Nombre inválido");
        }

        return nombre.strip().toUpperCase(Locale.ROOT);
    }

    /*
     * funcion: crea un nuevo directorio en el disco virtual y lo registra en el directorio padre.
     * Salida: el ID del nuevo directorio creado.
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
            Map<String, Integer> entradas = leer(disco, idPadre); // para saber quien es el padre del directorio que se va a crear, se lee el directorio padre y se obtiene su ID.

            // Comprobar que no exista.
            if (entradas.containsKey(nombre)) {

                throw new IOException(
                        "El directorio ya existe en el directorio padre: " + nombre);
            }

           //valida que haya espacio libre en el disco virtual para crear un nuevo directorio, si no hay espacio lanza una excepcion
            int nuevoID = FCB.buscarLibre(disco);

            VolumeControlBlock vcb = disco.leerVCB();

            long particion = disco.leerMBR()
                    .getParticion().getInicioBytes();

            // Crear el FCB del directorio vacío.
            FCB nuevo = new FCB(
                    FCB.DIRECTORIO,
                    propietario,
                    grupo,
                    0755,// permisos de lectura, escritura y ejecución para el propietario, y permisos de lectura y ejecución para el grupo y otros usuarios
                    -1,// tamaño inicial del directorio, que es -1 porque no tiene contenido aún
                    0,// cantidad de enlaces inicial del directorio, que es 0 porque no tiene subdirectorios ni archivos aún
                    0,// cantidad de bloques inicial del directorio, que es 0 porque no tiene contenido aún
                    idPadre, // ID del directorio padre, que se pasa como parámetro a la función
                    System.currentTimeMillis(),
                    1);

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
    /*
     * funcion: crea un nuevo archivo en el disco virtual y lo registra en el directorio padre.
     * Salida: el ID del nuevo archivo creado.
     */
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
                    idPadre,
                    System.currentTimeMillis(),
                    1);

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

   /*
     * funcion: lee el contenido de un directorio en el disco virtual.
     * Salida: un mapa con el nombre de cada entrada y su ID correspondiente.
     */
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

    /*
     * funcion: guarda el contenido de un directorio en el disco virtual.
     * Salida: sin salida.
     */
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

    /*
     * funcion: elimina una entrada de un directorio en el disco virtual.
     * Salida: sin salida.
     */
    public static void eliminarEntrada(
            discoVirtual disco,
            int idPadre,
            String nombre) throws IOException {

        synchronized (disco) {
            String normalizado = normalizarNombre(nombre);
            Map<String, Integer> entradas = leer(disco, idPadre);
            Integer id = entradas.get(normalizado);
            if (id == null) {
                throw new IOException("No existe el elemento: " + nombre);
            }
            if (id < 4) {
                throw new IOException("No se puede eliminar una estructura protegida");
            }

            FCB elemento = FCB.leer(disco, id);
            if (elemento.tipo() == FCB.DIRECTORIO
                    && !leer(disco, id).isEmpty()) {
                throw new IOException("El directorio no está vacío");
            }
            if (elemento.tipo() != FCB.ARCHIVO
                    && elemento.tipo() != FCB.DIRECTORIO) {
                throw new IOException("No se puede eliminar este tipo de elemento");
            }

            entradas.remove(normalizado);
            guardar(disco, idPadre, entradas);

            // Si quedan otros enlaces duros, solo se elimina este nombre:
            // el contenido y el FCB siguen siendo accesibles desde los demás.
            if (elemento.tipo() == FCB.ARCHIVO && elemento.enlaces() > 1) {
                elemento.actualizarEnlaces(elemento.enlaces() - 1)
                        .guardar(disco, id);
                disco.sincronizar();
                return;
            }

            Contenido.liberar(disco, id);
            FCB.limpiar(disco, id);
            disco.sincronizar();
        }
    }

    /*
     * funcion: mueve una entrada de un directorio a otro en el disco virtual.
     * Salida: sin salida.
     */
    public static void moverEntrada(
            discoVirtual disco,
            int idPadreOrigen,
            String nombreOrigen,
            int idPadreDestino,
            String nombreDestino) throws IOException {

        synchronized (disco) {
            String origenNormalizado = normalizarNombre(nombreOrigen);
            String destinoNormalizado = normalizarNombre(nombreDestino);
            validarNombreEntrada(destinoNormalizado);

            Map<String, Integer> origen = leer(disco, idPadreOrigen);
            Integer idElemento = origen.get(origenNormalizado);
            if (idElemento == null) {
                throw new IOException("No existe el elemento: " + nombreOrigen);
            }
            if (idElemento < 4) {
                throw new IOException("No se puede mover una estructura protegida");
            }

            Map<String, Integer> destino = idPadreOrigen == idPadreDestino
                    ? origen
                    : leer(disco, idPadreDestino);
            Map<String, Integer> origenOriginal = new LinkedHashMap<>(origen);
            Map<String, Integer> destinoOriginal = idPadreOrigen == idPadreDestino
                    ? origenOriginal
                    : new LinkedHashMap<>(destino);

            if (idPadreOrigen == idPadreDestino
                    && origenNormalizado.equals(destinoNormalizado)) {
                return;
            }
            if (destino.containsKey(destinoNormalizado)) {
                throw new IOException("El destino ya existe: " + nombreDestino);
            }

            FCB elemento = FCB.leer(disco, idElemento);
            if (elemento.tipo() != FCB.ARCHIVO
                    && elemento.tipo() != FCB.DIRECTORIO) {
                throw new IOException("No se puede mover este tipo de elemento a otro directorio");
            }
            if (elemento.tipo() == FCB.DIRECTORIO
                    && contieneDirectorio(disco, idElemento, idPadreDestino)) {
                throw new IOException(
                        "No se puede mover un directorio dentro de sí mismo");
            }
            // aca se guarda el padre anterior del elemento que se va a mover, se actualiza el padre del elemento con el nuevo ID del directorio destino y se guarda el FCB actualizado en el disco virtual. Luego, se actualizan los mapas de entradas de los directorios origen y destino, y se guardan en el disco virtual. Si ocurre algún error durante este proceso, se intenta recuperar el estado original de los directorios y del FCB del elemento movido.
            int padreAnterior = elemento.padre();
            FCB actualizado = elemento.actualizarPadre(idPadreDestino);
            VolumeControlBlock vcb = disco.leerVCB();
            long particion = disco.leerMBR().getParticion().getInicioBytes();

            if (idPadreOrigen == idPadreDestino) {
                origen.remove(origenNormalizado);
                origen.put(destinoNormalizado, idElemento);
                try {
                    guardar(disco, idPadreOrigen, origen);
                } catch (IOException error) {
                    try {
                        guardar(disco, idPadreOrigen, origenOriginal);
                    } catch (IOException errorRecuperacion) {
                        error.addSuppressed(errorRecuperacion);
                    }
                    throw error;
                }
            } else {
                destino.put(destinoNormalizado, idElemento);
                actualizado.escribir(disco, vcb, particion, idElemento);
                try {
                    guardar(disco, idPadreDestino, destino);
                    origen.remove(origenNormalizado);
                    guardar(disco, idPadreOrigen, origen);
                } catch (IOException error) {
                    IOException errorRecuperacion = null;
                    try {
                        guardar(disco, idPadreDestino, destinoOriginal);
                    } catch (IOException fallo) {

                    }
                    try {
                        guardar(disco, idPadreOrigen, origenOriginal);
                    } catch (IOException fallo) {
                        if (errorRecuperacion == null) {
                            errorRecuperacion = fallo;
                        } else {
                            errorRecuperacion.addSuppressed(fallo);
                        }
                    }
                    try {
                        elemento.actualizarPadre(padreAnterior)
                                .escribir(disco, vcb, particion, idElemento);
                        disco.sincronizar();
                    } catch (IOException fallo) {
                        if (errorRecuperacion == null) {
                            errorRecuperacion = fallo;
                        } else {
                            errorRecuperacion.addSuppressed(fallo);
                        }
                    }
                    if (errorRecuperacion != null) {
                        error.addSuppressed(errorRecuperacion);
                    }
                    throw error;
                }
            }

            disco.sincronizar();
        }
    }
      /*
     * funcion: valida que un nombre no sea vacío ni contenga caracteres inválidos.
     * Salida: sin salida.
     */
    private static void validarNombreEntrada(String nombre) throws IOException {
        if (nombre.isBlank()
                || nombre.contains("/")
                || nombre.equals(".")
                || nombre.equals("..")
                || nombre.indexOf('\0') >= 0) {
            throw new IOException("Nombre inválido");
        }
    }
       /*
     * funcion: valida si un directorio contiene a otro dentro de su jerarquía.
     * Salida: true si el directorio contiene al buscado, false en caso contrario.
     */
    private static boolean contieneDirectorio(
            discoVirtual disco,
            int idDirectorio,
            int idBuscado) throws IOException {

        int actual = idBuscado;
        Set<Integer> visitados = new HashSet<>();
        while (true) {
            if (actual == idDirectorio) {
                return true;
            }
            if (actual == FCB.RAIZ) {
                return false;
            }
            if (!visitados.add(actual)) {
                throw new IOException("Ciclo detectado en los directorios");
            }
            FCB fcb = FCB.leer(disco, actual);
            if (fcb.tipo() != FCB.DIRECTORIO || fcb.padre() == actual) {
                throw new IOException("Estructura de directorios inválida");
            }
            actual = fcb.padre();
        }
    }

}
