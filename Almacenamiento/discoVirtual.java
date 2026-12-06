package Almacenamiento;

import estrategiasAsignacion.EstrategiaAsignacion;
import estrategiasAsignacion.secuencial;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;

public class discoVirtual implements AutoCloseable {

    private String Nombre;
    private long Tamaño;
    private RandomAccessFile disco;

    // Tabla compartida por todas las terminales que usan este disco.
    private final TablaArchivosAbiertos tablaArchivosAbiertos = new TablaArchivosAbiertos();

    private static final int TAMAÑO_SECTOR = 512;
    private static final int INICIO_PARTICION_LBA = 8;
    private static final int BLOQUES_FCB = 32;

    public void crearDisco(String Nombre, long TamañoMB)
            throws IOException {
        crearDisco(Nombre, TamañoMB, null);
    }

    /*
     * ¿Qué hace?
     * Crea el archivo físico que representa
     * la unidad de almacenamiento virtual.
     *
     * ¿Quién lo llama?
     * crearDisco() y formatear().
     */
    private synchronized void crearDisco(
            String Nombre,
            long TamañoMB,
            Path directorio) throws IOException {

        if (disco != null) {
            throw new IllegalStateException(
                    "Ya existe un disco abierto");
        }

        if (Nombre == null || Nombre.isBlank()) {
            throw new IllegalArgumentException(
                    "El nombre del disco es obligatorio");
        }

        if (TamañoMB <= 0) {
            throw new IllegalArgumentException(
                    "El tamaño debe ser mayor que cero");
        }

        Path archivo = directorio == null
                ? Path.of(Nombre)
                : directorio.resolve(Nombre);

        long tamañoBytes;

        try {

            tamañoBytes = Math.multiplyExact(
                    TamañoMB, 1024L * 1024L);

        } catch (ArithmeticException e) {

            throw new IllegalArgumentException(
                    "El tamaño del disco es demasiado grande", e);
        }

        // Crear únicamente si el archivo no existe.
        Files.createFile(archivo);

        RandomAccessFile nuevo = null;

        try {

            nuevo = new RandomAccessFile(
                    archivo.toFile(), "rw");

            nuevo.setLength(tamañoBytes);

        } catch (IOException | RuntimeException e) {

            if (nuevo != null) {

                try {
                    nuevo.close();
                } catch (IOException error) {
                    e.addSuppressed(error);
                }
            }

            try {

                Files.deleteIfExists(archivo);

            } catch (IOException error) {

                e.addSuppressed(error);
            }

            throw e;
        }

        this.Nombre = Nombre;
        this.Tamaño = tamañoBytes;
        this.disco = nuevo;
    }

    public void abrirDisco(String nombre)
            throws IOException {

        if (disco != null) {
            throw new IllegalStateException(
                    "Ya existe un disco abierto");
        }

        File archivo = new File(nombre);

        if (!archivo.isFile()) {
            throw new IOException(
                    "El disco virtual no existe");
        }

        RandomAccessFile abierto = new RandomAccessFile(archivo, "rw");

        try {
            // Comprobar que contiene un MBR reconocible.
            MBR mbr = MBR.leer(abierto);

            if (mbr.getParticion().getFinBytes() > abierto.length()) {
                throw new IOException(
                        "La particion supera el tamaño del disco");
            }

            // Comprobar el VCB del File System.
            long inicio = mbr.getParticion().getInicioBytes();

            VolumeControlBlock.leer(
                    abierto, inicio + TAMAÑO_SECTOR);

        } catch (IOException | RuntimeException e) {
            abierto.close();
            throw e;
        }

        this.Nombre = nombre;
        this.Tamaño = abierto.length();
        this.disco = abierto;
    }

    public void formatear(String nombre,
            long tamañoMB,
            int tamañoBloque,
            int estrategia) throws IOException {
        formatear(nombre, tamañoMB, tamañoBloque, estrategia, null, null);
    }

    // secuencial por defecto
    public static void formatear(Path archivo, long tamañoMB, int tamañoBloque,
            char[] contraseña, boolean reemplazar) throws IOException {

        formatear(archivo, tamañoMB, tamañoBloque, 1, contraseña, reemplazar);
    }

    // sobrecarga para indicar la enlazada
    public static void formatear(Path archivo, long tamañoMB, int tamañoBloque,
            int estrategia, char[] contraseña, boolean reemplazar) throws IOException {

        if (contraseña == null || contraseña.length == 0) {
            throw new IllegalArgumentException("La contraseña de root es obligatoria");
        }

        prepararImagen(archivo, tamañoMB, tamañoBloque,
                estrategia, contraseña, reemplazar);
    }

    public static void reformatear(Path archivo, long tamañoMB,
            int tamañoBloque, int estrategia) throws IOException {
        prepararImagen(archivo, tamañoMB, tamañoBloque, estrategia, null, true);
    }

    private static void prepararImagen(Path archivo, long tamañoMB, int tamañoBloque,
            int estrategia, char[] contraseña, boolean reemplazar) throws IOException {
        Path destino = archivo.toAbsolutePath();
        if (!reemplazar && Files.exists(destino)) {
            throw new FileAlreadyExistsException(archivo.toString());
        }
        String nombre = destino.getFileName().toString();
        Path directorio = Files.createTempDirectory(destino.getParent(), ".format-");
        Path nuevo = directorio.resolve(nombre);
        try {
            try (discoVirtual disco = new discoVirtual()) {
                disco.formatear(nombre, tamañoMB, tamañoBloque, estrategia, directorio, contraseña);
            }
            if (reemplazar) {
                Files.move(nuevo, destino, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } else {
                Files.move(nuevo, destino);
            }
        } finally {
            Files.deleteIfExists(nuevo);
            Files.deleteIfExists(directorio);
        }
    }

    private void formatear(String nombre, long tamañoMB, int tamañoBloque,
            int estrategia, Path directorio, char[] contraseña) throws IOException {

        if (tamañoBloque != 512 &&
                tamañoBloque != 1024 &&
                tamañoBloque != 2048 &&
                tamañoBloque != 4096) {

            throw new IllegalArgumentException(
                    "Tamaño de bloque no permitido");
        }

        // 1 = contigua, 2 = enlazada, 3 = indexada.
        if (estrategia < 1 || estrategia > 3) {
            throw new IllegalArgumentException(
                    "Estrategia de asignacion invalida");
        }
        if (estrategia < 1 || estrategia > 3) {

            throw new IOException(
                    "La estrategia seleccionada "
                            + "todavía no está implementada");
        }

        if (nombre == null ||
                nombre.getBytes(StandardCharsets.UTF_8).length > 64) {

            throw new IllegalArgumentException(
                    "Nombre del File System invalido");
        }

        // Calcular primero el espacio necesario.
        long tamañoBytes;

        try {
            tamañoBytes = Math.multiplyExact(
                    tamañoMB, 1024L * 1024L);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(
                    "Tamaño demasiado grande");
        }

        long inicioParticion = INICIO_PARTICION_LBA * 512L;

        long sectores = (tamañoBytes - inicioParticion) / 512L;

        if (sectores <= 0 || sectores > 0xFFFFFFFFL) {
            throw new IllegalArgumentException(
                    "Capacidad incompatible con este MBR");
        }

        long totalBloques = (sectores * 512L) / tamañoBloque;

        // Cada bit del bitmap representa un bloque.
        long bitsPorBloqueBitmap = tamañoBloque * 8L;

        long bloquesBitmap = (totalBloques + bitsPorBloqueBitmap - 1)
                / bitsPorBloqueBitmap;

        // Bloque 0: arranque.
        // Bloque 1: reservado (incluye el VCB si aplica).
        long inicioBitmap = 2;

        long inicioFCB = inicioBitmap + bloquesBitmap;
        long inicioDatos = inicioFCB + BLOQUES_FCB;

        if (inicioDatos >= totalBloques) {
            throw new IllegalArgumentException(
                    "No queda espacio para almacenar archivos");
        }

        long tamañoBitmap = bloquesBitmap * tamañoBloque;
        if (tamañoBitmap > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("El bitmap es demasiado grande");
        }
        byte[] bitmap = new byte[(int) tamañoBitmap];

        BitMap.marcar(bitmap, 0, inicioDatos, true);

        long libres = totalBloques - inicioDatos;

        // Crear el archivo físico.
        crearDisco(nombre, tamañoMB, directorio);

        // Crear la única partición.
        Particion particion = new Particion(
                INICIO_PARTICION_LBA,
                sectores,
                0x7F,
                false);

        // Registrar el MBR.
        MBR mbr = new MBR(particion);
        mbr.escribir(disco);

        // Inicializar el Boot Control Block.
        BootControlBlock boot = new BootControlBlock(false);

        boot.escribir(disco, particion);

        // Crear la información general del volumen.
        VolumeControlBlock vcb = new VolumeControlBlock(
                nombre,
                tamañoBloque,
                estrategia,
                totalBloques,
                libres,
                inicioBitmap,
                bloquesBitmap,
                inicioFCB,
                BLOQUES_FCB,
                inicioDatos);

        // El VCB comienza 512 bytes después del
        // inicio de la partición.
        vcb.escribir(
                disco,
                particion.getInicioBytes() + TAMAÑO_SECTOR);

        long posicionBitmap = particion.getInicioBytes()
                + inicioBitmap * tamañoBloque;

        disco.seek(posicionBitmap);
        disco.write(bitmap);
        if (contraseña != null) {
            inicializarRaiz(
                    vcb,
                    particion.getInicioBytes(),
                    contraseña);
        }
        disco.getFD().sync();
    }

    /*
     * ¿Qué hace?
     * Inicializa los FCB y contenidos necesarios
     * para el funcionamiento del sistema de archivos.
     *
     * ¿Quién lo llama?
     * formatear().
     */
    private void inicializarRaiz(
            VolumeControlBlock vcb,
            long particion,
            char[] contraseña) throws IOException {

        escribirRegistroInicial(
                vcb,
                particion,
                FCB.RAIZ,
                FCB.DIRECTORIO,
                0755,
                FCB.RAIZ);

        escribirRegistroInicial(
                vcb,
                particion,
                FCB.HOME_ROOT,
                FCB.DIRECTORIO,
                0700,
                FCB.RAIZ);

        escribirRegistroInicial(
                vcb,
                particion,
                FCB.USUARIOS,
                FCB.REGISTRO_INTERNO,
                0600,
                -1);

        escribirRegistroInicial(
                vcb,
                particion,
                FCB.GRUPOS,
                FCB.REGISTRO_INTERNO,
                0600,
                -1);

        // Guardar contenido del directorio raíz.
        Contenido.guardar(
                this,
                FCB.RAIZ,
                Directorios.codificar(
                        Map.of("ROOT", FCB.HOME_ROOT)));

        // Guardar el registro de usuarios.
        Contenido.guardar(
                this,
                FCB.USUARIOS,
                Usuarios.crearRoot(contraseña));

        // Guardar el registro de grupos.
        Contenido.guardar(
                this,
                FCB.GRUPOS,
                Grupos.crearRoot());
    }

    /*
     * ¿Qué hace?
     * Crea un FCB inicial sin bloques asignados.
     *
     * ¿Quién lo llama?
     * inicializarRaiz().
     */
    private void escribirRegistroInicial(
            VolumeControlBlock vcb,
            long particion,
            int id,
            int tipo,
            int permisos,
            int padre) throws IOException {

        FCB nuevo = new FCB(
                tipo,
                Usuarios.ROOT,
                Grupos.ROOT,
                permisos,
                -1,
                0,
                0,
                padre,
                System.currentTimeMillis(),
                1);

        nuevo.escribir(
                this, vcb, particion, id);
    }

    public MBR leerMBR() throws IOException {
        verificarAbierto();
        return MBR.leer(disco);
    }

    public BootControlBlock leerBootControlBlock()
            throws IOException {

        verificarAbierto();

        Particion particion = leerMBR().getParticion();

        return BootControlBlock.leer(disco, particion);
    }

    public VolumeControlBlock leerVCB()
            throws IOException {

        verificarAbierto();

        Particion particion = leerMBR().getParticion();

        return VolumeControlBlock.leer(
                disco,
                particion.getInicioBytes() + TAMAÑO_SECTOR);
    }

    public synchronized byte[] leer(
            long posicion,
            int cantidad) throws IOException {

        verificarRango(posicion, cantidad);

        byte[] datos = new byte[cantidad];

        disco.seek(posicion);
        disco.readFully(datos);

        return datos;
    }

    public synchronized void escribir(
            long posicion,
            byte[] datos) throws IOException {

        if (datos == null) {

            throw new IllegalArgumentException(
                    "No hay datos para escribir");
        }

        verificarRango(posicion, datos.length);

        disco.seek(posicion);
        disco.write(datos);
    }

    private void verificarAbierto() {
        if (disco == null) {
            throw new IllegalStateException(
                    "No existe un disco abierto");
        }
    }

    private void verificarRango(long posicion, long cantidad) {

        verificarAbierto();

        if (posicion < 0 ||
                cantidad < 0 ||
                posicion > Tamaño ||
                cantidad > Tamaño - posicion) {

            throw new IllegalArgumentException(
                    "Acceso fuera de los limites del disco");
        }
    }

    public String getNombre() {
        return Nombre;
    }

    public long getTamaño() {
        return Tamaño;
    }

    public TablaArchivosAbiertos getTablaArchivosAbiertos() {
        return tablaArchivosAbiertos;
    }

    @Override
    public void close() throws IOException {
        if (disco != null) {
            disco.close();
            disco = null;
        }
    }

    // se encarga de leer el bitmap del disco virutal, para reconocer bloques
    // ocupados y libres
    public byte[] leerBitMap() throws IOException {
        VolumeControlBlock vcb = leerVCB();
        long inicioParticion = leerMBR().getParticion().getInicioBytes();// se obtiene la posicion de inicio de la
                                                                         // particion
        long posicionBitmap = inicioParticion + vcb.getInicioBitmap() * vcb.getTamañoBloque();// se obtiene la posicion
                                                                                              // del bitmap en el disco
                                                                                              // virtual
        int cantidadBytes = (int) (vcb.getCantidadBloquesBitmap() * vcb.getTamañoBloque());// se obtiene la cantidad de
                                                                                           // bytes que ocupa el bitmap

        return leer(posicionBitmap, cantidadBytes);
    }

    public void guardarBitmap(byte[] datos) throws IOException {
        VolumeControlBlock vcb = leerVCB();// se obtiene el VCB del disco virtual
        long inicioParticion = leerMBR().getParticion().getInicioBytes();// se obtiene la posicion de inicio de la
                                                                         // particion
        long posicionBitmap = inicioParticion + vcb.getInicioBitmap() * vcb.getTamañoBloque();
        long tamanioEsperado = vcb.getCantidadBloquesBitmap() * vcb.getTamañoBloque();// se obtiene el tamaño esperado
                                                                                      // del bitmap para verificar que
                                                                                      // el tamaño del bitmap que se
                                                                                      // quiere guardar es correcto
        if (datos.length != tamanioEsperado) {
            throw new IOException("El tamaño del bitmap no coincide con el esperado");
        }
        escribir(posicionBitmap, datos);
    }

    // se encarga de guardar el VCB en el disco virtual
    private void GuardarVCB(VolumeControlBlock vcb) throws IOException {
        verificarAbierto();// se verifica que el disco virtual este abierto para poder escribir en el
                           // disco virtual
        long inicioParticion = leerMBR().getParticion().getInicioBytes();
        long posicionVCB = inicioParticion + TAMAÑO_SECTOR;
        vcb.escribir(disco, posicionVCB);
    }

    /*
     * ¿Qué hace?
     * Reserva bloques contiguos y actualiza el disco.
     *
     * ¿Quién lo llama?
     * La creación o modificación de archivos y directorios.
     */
    public synchronized long reservarBloques(int cantidad)
            throws IOException {

        return obtenerEstrategia().reservar(this, cantidad);
    }

    public synchronized void sincronizar()
            throws IOException {

        verificarAbierto();

        disco.getFD().sync();
    }

    // Se encarga de liberar bloque contiguos y actualizar el disco virtual
    public synchronized void liberarBloques(
            long inicio,
            int cantidad) throws IOException {

        obtenerEstrategia().liberar(this, inicio, cantidad);
    }

    // Se encarga de calcular la posición de un bloque en el disco virtual
    public long posicionBloque(long bloque)
            throws IOException {

        VolumeControlBlock vcb = leerVCB();

        if (bloque < 0 || bloque >= vcb.getTotalBloques()) {
            throw new IOException("Bloque fuera de rango");
        }

        long inicioParticion = leerMBR().getParticion().getInicioBytes();

        return inicioParticion
                + bloque * vcb.getTamañoBloque();
    }

    /*
     * ¿Qué hace?
     * Guarda el bitmap y actualiza el contador
     * de bloques libres del volumen.
     *
     * ¿Quién lo llama?
     * Las estrategias de asignación.
     */
    public synchronized void actualizarBitmap(
            byte[] mapa,
            int variacion) throws IOException {

        VolumeControlBlock vcb = leerVCB();

        long libres = vcb.getBloquesLibres() + variacion;

        if (libres < 0
                || libres > vcb.getTotalBloques()
                        - vcb.getInicioDatos()) {

            throw new IOException(
                    "Cantidad de bloques libres inválida");
        }

        vcb.setBloquesLibres(libres);

        guardarBitmap(mapa);

        GuardarVCB(vcb);

        sincronizar();
    }

    /*
     * ¿Qué hace?
     * Selecciona la estrategia configurada en el VCB.
     *
     * ¿Quién lo llama?
     * Contenido y FCB.
     */
    public EstrategiaAsignacion obtenerEstrategia() throws IOException {
        switch (leerVCB().getEstrategiaAsignacion()) {
            case 1:
                return new secuencial();

            case 2:
                return new estrategiasAsignacion.enlazada();

            case 3:
                return new estrategiasAsignacion.indexada();

            default:
                throw new IOException("Estrategia todavía no implementada");
        }
    }

}
