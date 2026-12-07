package Almacenamiento;

import java.io.IOException;
import java.nio.ByteBuffer;
// Representa un registro de control de archivo (FCB) en el sistema de archivos
//sirve para almacenar metadatos sobre archivos y directorios, como permisos, propietario, grupo, ubicación de datos, etc.

public record FCB(int tipo, int propietario, int grupo, int permisos,
        long primerBloque, int cantidadBloques, int longitud, int padre,
        long fechaCreacion, int enlaces) {

    public static final int RAIZ = 0;
    public static final int HOME_ROOT = 1;
    public static final int USUARIOS = 2;
    public static final int GRUPOS = 3;
    public static final int ARCHIVO = 0;
    public static final int DIRECTORIO = 1;
    public static final int REGISTRO_INTERNO = 2;
    private static final int FIRMA = 0x46434231;// "FCB1" en ASCII
    public static final int TAM_REGISTRO = 64;  // tamaño en bytes de un registro FCB
    /*
     * funcion: escribe los datos del FCB en la posición correspondiente a su id.
     * Salida: sin salida.
     */
    void escribir(discoVirtual disco, VolumeControlBlock volumen, long particion, int id)
            throws IOException {
        ByteBuffer datos = ByteBuffer.allocate(TAM_REGISTRO);
        datos.putInt(FIRMA).putInt(tipo).putInt(propietario).putInt(grupo)
                .putInt(permisos).putLong(primerBloque).putInt(cantidadBloques)
                .putInt(longitud).putInt(padre).putLong(fechaCreacion)
                .putInt(enlaces);
        datos.put(("#" + id).getBytes(java.nio.charset.StandardCharsets.US_ASCII));// guarda el if del fcb creado
        disco.escribir(posicion(volumen, particion, id), datos.array());
    }
    /*
     * funcion: lee y valida el FCB correspondiente a un id.
     * Salida: el FCB leído.
     */
    public static FCB leer(discoVirtual disco, int id) throws IOException {
        VolumeControlBlock volumen = disco.leerVCB();
        long particion = disco.leerMBR().getParticion().getInicioBytes();
        ByteBuffer datos = ByteBuffer.wrap(
                disco.leer(posicion(volumen, particion, id), TAM_REGISTRO));
        if (datos.getInt() != FIRMA) {
            throw new IOException("FCB inexistente o inválido: " + id);
        }
        return deserializar(datos);
    }

    /*
     * funcion: lee un FCB si existe, devolviendo null cuando está libre.
     * Salida: el FCB leído o null si el registro está vacío.
     */
    public static FCB leerSiExiste(discoVirtual disco, int id)
            throws IOException {

        VolumeControlBlock volumen = disco.leerVCB();
        long particion = disco.leerMBR().getParticion().getInicioBytes();
        ByteBuffer datos = ByteBuffer.wrap(disco.leer(posicion(volumen, particion, id), TAM_REGISTRO));
        int firma = datos.getInt();
        if (firma == 0) {
            return null;
        }
        if (firma != FIRMA) {// si la firma no es la esperada, lanza una excepcion
            throw new IOException("FCB inexistente o inválido: " + id);
        }
        return deserializar(datos);// devuelve el FCB deserializado
    }
    /*
     * funcion: convierte los bytes de un registro en un objeto FCB.
     * Salida: el FCB construido con los datos del buffer.
     */
    private static FCB deserializar(ByteBuffer datos) {
        return new FCB(
                datos.getInt(), // tipo
                datos.getInt(), // propietario
                datos.getInt(), // grupo
                datos.getInt(), // permisos
                datos.getLong(), // primerBloque
                datos.getInt(), // cantidadBloques
                datos.getInt(), // longitud
                datos.getInt(), // padre
                datos.getLong(), // fechaCreacion
                normalizarEnlaces(datos.getInt()) // enlaces
        );
    }

   /*
     * funcion: calcula el total de registros FCB disponibles en el volumen.
     * Salida: la cantidad total de registros FCB.
     */
    public static int totalRegistros(VolumeControlBlock volumen) {
        long total = (long) volumen.getCantidadBloquesFCB()
                * volumen.getTamañoBloque() / TAM_REGISTRO;
        if (total > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(
                    "La tabla de FCB es demasiado grande");
        }
        return (int) total;
    }

    /*
     * funcion: normaliza la cantidad de enlaces duros interpretando cero como uno.
     * Salida: la cantidad de enlaces normalizada.
     */
    private static int normalizarEnlaces(int enlaces) {
        return enlaces <= 0 ? 1 : enlaces;
    }
/*
     * funcion: lee el contenido asociado al FCB usando la estrategia de asignación.
     * Salida: los bytes almacenados en el archivo o directorio.
     */
    public byte[] leerContenido(discoVirtual disco)
            throws IOException {

        synchronized (disco) {

            return disco.obtenerEstrategia()
                    .leer(disco, this);
        }
    }
    /*
     * funcion: calcula en qué byte del archivo .fs comienza el FCB indicado.
     * Salida: la posición del FCB en el archivo .fs.
     */
    private static long posicion(VolumeControlBlock volumen, long particion, int id) {
        long desplazamiento = (long) id * TAM_REGISTRO;
        if (id < 0 || desplazamiento >= volumen.getCantidadBloquesFCB() * volumen.getTamañoBloque()) {
            throw new IllegalArgumentException("Identificador de FCB fuera de rango");
        }
        return particion + volumen.getInicioFCB() * volumen.getTamañoBloque() + desplazamiento;
    }

    /*
     * funcion: busca el primer id de FCB libre a partir del id 4.
     * Salida: el id del FCB libre encontrado.
     */
    public static int buscarLibre(discoVirtual disco)
            throws IOException {

        VolumeControlBlock vcb = disco.leerVCB();

        long particion = disco.leerMBR().getParticion().getInicioBytes();// obtienen la particion del disco

        long totalFCB = vcb.getCantidadBloquesFCB()// obtienen la cantidad de bloques del FCB y lo dividen entre el
                                                   // tamaño del bloque para obtener el total de FCB
                * vcb.getTamañoBloque()
                / TAM_REGISTRO;

        for (int id = 4; id < totalFCB; id++) {// recorre desde el id 4 hasta el total de FCB para buscar un FCB libre

            long ubicacion = posicion(vcb, particion, id);

            byte[] registro = disco.leer(ubicacion, TAM_REGISTRO);

            ByteBuffer buffer = ByteBuffer.wrap(registro);// envuelve el registro en un ByteBuffer para poder leerlo

            int firma = buffer.getInt();

            if (firma == 0) {
                return id;
            }

            if (firma != FIRMA) {
                throw new IOException(
                        "FCB corrupto: " + id);
            }
        }

        throw new IOException("No hay FCB disponibles");
    }

    /*
     * funcion: limpia el registro de un FCB escribiendo bytes en cero.
     * Salida: sin salida.
     */
    public static void limpiar(discoVirtual disco, int id)
            throws IOException {

        if (id < 4) {
            throw new IOException("FCB protegido");// no se puede limpiar los FCB protegidos (raiz, home_root, usuarios,
                                                   // grupos)
        }

        VolumeControlBlock vcb = disco.leerVCB();

        long particion = disco.leerMBR().getParticion().getInicioBytes();

        long ubicacion = posicion(vcb, particion, id);

        disco.escribir(ubicacion, new byte[TAM_REGISTRO]);
    }

    /*
     * funcion: crea una copia del FCB con nuevos datos de contenido.
     * Salida: el FCB actualizado.
     */
    public FCB actualizarContenido(
            long bloque,
            int cantidad,
            int longitud) {

        return new FCB(
                tipo(),
                propietario(),
                grupo(),
                permisos(),
                bloque,
                cantidad,
                longitud,
                padre(),
                fechaCreacion(),
                enlaces());
    }

    /*
     * funcion: crea una copia del FCB con un nuevo directorio padre.
     * Salida: el FCB actualizado.
     */
    public FCB actualizarPadre(int nuevoPadre) {
        return new FCB(
                tipo(),
                propietario(),
                grupo(),
                permisos(),
                primerBloque(),
                cantidadBloques(),
                longitud(),
                nuevoPadre,
                fechaCreacion(),
                enlaces());
    }

    /*
     * funcion: crea una copia del FCB con nuevos permisos.
     * Salida: el FCB actualizado.
     */
    public FCB actualizarPermisos(int nuevosPermisos) {
        if (nuevosPermisos < 0 || nuevosPermisos > 0777) {
            throw new IllegalArgumentException("Permisos fuera de rango");
        }
        return new FCB(
                tipo(),
                propietario(),
                grupo(),
                nuevosPermisos,
                primerBloque(),
                cantidadBloques(),
                longitud(),
                padre(),
                fechaCreacion(),
                enlaces());
    }

    /*
     * funcion: crea una copia del FCB con un nuevo propietario.
     * Salida: el FCB actualizado.
     */
    public FCB actualizarPropietario(int nuevoPropietario) {
        return new FCB(
                tipo(),
                nuevoPropietario,
                grupo(),
                permisos(),
                primerBloque(),
                cantidadBloques(),
                longitud(),
                padre(),
                fechaCreacion(),
                enlaces());
    }

    /*
     * funcion: crea una copia del FCB con un nuevo grupo.
     * Salida: el FCB actualizado.
     */
    public FCB actualizarGrupo(int nuevoGrupo) {
        return new FCB(
                tipo(),
                propietario(),
                nuevoGrupo,
                permisos(),
                primerBloque(),
                cantidadBloques(),
                longitud(),
                padre(),
                fechaCreacion(),
                enlaces());
    }

    /*
     * funcion: crea una copia del FCB con una nueva cantidad de enlaces.
     * Salida: el FCB actualizado.
     */
    public FCB actualizarEnlaces(int nuevosEnlaces) {
        if (nuevosEnlaces < 1) {
            throw new IllegalArgumentException("Cantidad de enlaces inválida");
        }
        return new FCB(
                tipo(),
                propietario(),
                grupo(),
                permisos(),
                primerBloque(),
                cantidadBloques(),
                longitud(),
                padre(),
                fechaCreacion(),
                nuevosEnlaces);
    }

    /*
     * funcion: guarda el FCB en el disco y sincroniza los cambios.
     * Salida: sin salida.
     */
    public void guardar(discoVirtual disco, int id) throws IOException {
        synchronized (disco) {
            VolumeControlBlock volumen = disco.leerVCB();
            long particion = disco.leerMBR().getParticion().getInicioBytes();
            escribir(disco, volumen, particion, id);
            disco.sincronizar();
        }
    }

}
