package Almacenamiento;

import java.io.IOException;
import java.nio.ByteBuffer;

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
    private static final int FIRMA = 0x46434231;
    public static final int TAM_REGISTRO = 64;

    void escribir(discoVirtual disco, VolumeControlBlock volumen, long particion, int id)
            throws IOException {
        ByteBuffer datos = ByteBuffer.allocate(TAM_REGISTRO);
        datos.putInt(FIRMA).putInt(tipo).putInt(propietario).putInt(grupo)
                .putInt(permisos).putLong(primerBloque).putInt(cantidadBloques)
                .putInt(longitud).putInt(padre).putLong(fechaCreacion)
                .putInt(enlaces);
        datos.put(("#" + id).getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        disco.escribir(posicion(volumen, particion, id), datos.array());
    }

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
     * ¿Qué hace?
     * Lee un FCB y devuelve null cuando el registro está libre (firma cero).
     * Así la inspección puede recorrer toda la tabla distinguiendo huecos de
     * registros corruptos.
     *
     * ¿Quién lo llama?
     * viewFCBs.
     */
    public static FCB leerSiExiste(discoVirtual disco, int id)
            throws IOException {

        VolumeControlBlock volumen = disco.leerVCB();
        long particion = disco.leerMBR().getParticion().getInicioBytes();
        ByteBuffer datos = ByteBuffer.wrap(
                disco.leer(posicion(volumen, particion, id), TAM_REGISTRO));

        int firma = datos.getInt();
        if (firma == 0) {
            return null;
        }
        if (firma != FIRMA) {
            throw new IOException("FCB inexistente o inválido: " + id);
        }
        return deserializar(datos);
    }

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
     * ¿Qué hace?
     * Calcula cuántos FCB caben en la región reservada por el VCB.
     *
     * ¿Quién lo llama?
     * viewFCBs.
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
     * Los discos creados antes de incorporar los enlaces duros guardan cero
     * en este campo; se interpretan como un único enlace.
     */
    private static int normalizarEnlaces(int enlaces) {
        return enlaces <= 0 ? 1 : enlaces;
    }

    public byte[] leerContenido(discoVirtual disco)
            throws IOException {

        synchronized (disco) {

            return disco.obtenerEstrategia()
                    .leer(disco, this);
        }
    }

    private static long posicion(VolumeControlBlock volumen, long particion, int id) {
        long desplazamiento = (long) id * TAM_REGISTRO;
        if (id < 0 || desplazamiento >= volumen.getCantidadBloquesFCB() * volumen.getTamañoBloque()) {
            throw new IllegalArgumentException("Identificador de FCB fuera de rango");
        }
        return particion + volumen.getInicioFCB() * volumen.getTamañoBloque() + desplazamiento;
    }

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

    public void guardar(discoVirtual disco, int id) throws IOException {
        synchronized (disco) {
            VolumeControlBlock volumen = disco.leerVCB();
            long particion = disco.leerMBR().getParticion().getInicioBytes();
            escribir(disco, volumen, particion, id);
            disco.sincronizar();
        }
    }

}
