package Almacenamiento;

import java.io.IOException;
import java.nio.ByteBuffer;

public record FCB(int tipo, int propietario, int grupo, int permisos,
        long primerBloque, int cantidadBloques, int longitud, int padre,
        long fechaCreacion) {

    public static final int RAIZ = 0;
    public static final int HOME_ROOT = 1;
    public static final int USUARIOS = 2;
    public static final int GRUPOS = 3;
    public static final int ARCHIVO = 0;
    public static final int DIRECTORIO = 1;
    public static final int REGISTRO_INTERNO = 2;
    private static final int FIRMA = 0x46434231;
    private static final int TAM_REGISTRO = 64;

    void escribir(discoVirtual disco, VolumeControlBlock volumen, long particion, int id)
            throws IOException {
        ByteBuffer datos = ByteBuffer.allocate(TAM_REGISTRO);
        datos.putInt(FIRMA).putInt(tipo).putInt(propietario).putInt(grupo)
                .putInt(permisos).putLong(primerBloque).putInt(cantidadBloques)
                .putInt(longitud).putInt(padre).putLong(fechaCreacion);
        disco.escribir(posicion(volumen, particion, id), datos.array());
    }

    public static FCB leer(discoVirtual disco, int id) throws IOException {
        VolumeControlBlock volumen = disco.leerVCB();
        long particion = disco.leerMBR().getParticion().getInicioBytes();
        ByteBuffer datos = ByteBuffer.wrap(disco.leer(posicion(volumen, particion, id), TAM_REGISTRO));
        if (datos.getInt() != FIRMA) {
            throw new IOException("FCB inexistente o inválido: " + id);
        }
        return new FCB(
                datos.getInt(), // tipo
                datos.getInt(), // propietario
                datos.getInt(), // grupo
                datos.getInt(), // permisos
                datos.getLong(), // primerBloque
                datos.getInt(), // cantidadBloques
                datos.getInt(), // longitud
                datos.getInt(), // padre
                datos.getLong() // fechaCreacion
        );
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
                fechaCreacion());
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
                fechaCreacion());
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
                fechaCreacion());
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
                fechaCreacion());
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
                fechaCreacion());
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
