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
// clase para manejar el disco virtual, contiene metodos para crear, abrir, formatear, leer y escribir en el disco virtual
public class discoVirtual implements AutoCloseable {

    private String Nombre;
    private long Tamaño;
    private RandomAccessFile disco;

    // Tabla compartida por todas las terminales que usan este disco.
    private final TablaArchivosAbiertos tablaArchivosAbiertos = new TablaArchivosAbiertos();

    private static final int TAMAÑO_SECTOR = 512;
    private static final int INICIO_PARTICION_LBA = 8;
    private static final int BLOQUES_FCB = 32;

    /*
     * funcion: crea un disco virtual con el nombre y tamaño indicados.
     * Salida: sin salida.
     */
    public void crearDisco(String Nombre, long TamañoMB)
            throws IOException {
        crearDisco(Nombre, TamañoMB, null);
    }
    /*
     * funcion: crea el archivo físico del disco virtual con el nombre y tamaño indicados.
     * Salida: sin salida.
     */
    private synchronized void crearDisco(
            String Nombre,
            long TamañoMB,
            Path directorio) throws IOException {

        if (disco != null) {
            throw new IllegalStateException(
                    "Ya existe un disco abierto con este objeto  " + this.Nombre);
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
        try {// Abrir el archivo y establecer su tamaño.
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

            try {// Borrar el archivo si hubo un error.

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

   /*
     * funcion: abre un disco virtual existente y valida su MBR y su VCB.
     * Salida: sin salida.
     */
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

        RandomAccessFile abierto = new RandomAccessFile(archivo, "rw"); // Abrir el disco virtual para lectura y escritura.

        try {
            // Comprobar que contiene un MBR reconocible.
            MBR mbr = MBR.leer(abierto);

            if (mbr.getParticion().getFinBytes() > abierto.length()) {
                throw new IOException(
                        "La particion supera el tamaño del disco virtual");
            }

            // Comprobar el VCB del File System.
            long inicio = mbr.getParticion().getInicioBytes(); // inicio de la particion para leer el VCB, que se encuentra 512 bytes despues del inicio de la particion

            VolumeControlBlock.leer(
                    abierto, inicio + TAMAÑO_SECTOR); //recopila la informacion del VCB para verificar que el disco virtual contiene un VCB valido

        } catch (IOException | RuntimeException e) {
            abierto.close();
            throw e;
        }

        this.Nombre = nombre;
        this.Tamaño = abierto.length();
        this.disco = abierto;
    }
    /*
     * funcion: formatea un disco virtual con el tamaño de bloque y la estrategia indicados.
     * Salida: sin salida.
     */
    public void formatear(String nombre,
            long tamañoMB,
            int tamañoBloque,
            int estrategia) throws IOException {
        formatear(nombre, tamañoMB, tamañoBloque, estrategia, null, null);
    }

    /*
     * funcion: formatea un disco usando la estrategia secuencial por defecto.
     * Salida: sin salida.
     */
    public static void formatear(Path archivo, long tamañoMB, int tamañoBloque,
            char[] contraseña, boolean reemplazar) throws IOException {

        formatear(archivo, tamañoMB, tamañoBloque, 1, contraseña, reemplazar);
    }

    /*
     * funcion: formatea un disco con la estrategia de asignación indicada.
     * Salida: sin salida.
     */
    public static void formatear(Path archivo, long tamañoMB, int tamañoBloque,
            int estrategia, char[] contraseña, boolean reemplazar) throws IOException {

        if (contraseña == null || contraseña.length == 0) {
            throw new IllegalArgumentException("La contraseña de root es obligatoria");
        }

        prepararImagen(archivo, tamañoMB, tamañoBloque,
                estrategia, contraseña, reemplazar);
    }
    /*
     * funcion: prepara la imagen del disco en un archivo temporal y luego la mueve al destino final.
     * Salida: sin salida.
     */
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

    /*
     * funcion: escribe el MBR, el Boot Control Block, el VCB, el bitmap y la raíz del sistema de archivos.
     * Salida: sin salida.
     */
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
                    tamañoMB, 1024L * 1024L); // para convertir de MB a bytes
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
     * funcion: crea los registros iniciales de la raíz, HOME, usuarios y grupos del sistema de archivos.
     * Salida: sin salida.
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
     * funcion: crea y escribe un FCB inicial con los datos indicados.
     * Salida: sin salida.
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
    /*
     * funcion: lee el MBR del disco virtual abierto.
     * Salida: el MBR con la información de la partición.
     */
    public MBR leerMBR() throws IOException {
        verificarAbierto();
        return MBR.leer(disco);
    }
    /*
     * funcion: lee el Boot Control Block del disco virtual abierto.
     * Salida: el Boot Control Block de la partición.
     */
    public BootControlBlock leerBootControlBlock()
            throws IOException {

        verificarAbierto();

        Particion particion = leerMBR().getParticion();

        return BootControlBlock.leer(disco, particion);
    }
      /*
     * funcion: lee el Volume Control Block del disco virtual abierto.
     * Salida: el Volume Control Block del sistema de archivos.
     */
    public VolumeControlBlock leerVCB()
            throws IOException {

        verificarAbierto();

        Particion particion = leerMBR().getParticion();

        return VolumeControlBlock.leer(
                disco,
                particion.getInicioBytes() + TAMAÑO_SECTOR);
    }
    /*
     * funcion: lee una cantidad de bytes desde una posición del disco virtual.
     * Salida: los bytes leídos.
     */
    public synchronized byte[] leer(
            long posicion,// desde donde se quiere leer
            int cantidad) throws IOException {// cuantos bytes se quieren leer

        verificarRango(posicion, cantidad);

        byte[] datos = new byte[cantidad];

        disco.seek(posicion);
        disco.readFully(datos);

        return datos;
    }

    /*
     * funcion: escribe datos en el disco virtual desde una posición indicada.
     * Salida: sin salida.
     */
    public synchronized void escribir(
            long posicion,// desde donde se quiere escribir iniico del bloque
            byte[] datos) throws IOException { // cuantos bytes se quieren escribir

        if (datos == null) {

            throw new IllegalArgumentException(
                    "No hay datos para escribir");
        }

        verificarRango(posicion, datos.length);

        disco.seek(posicion);// se posiciona en el inicio del bloque donde se quiere escribir
        disco.write(datos); // se escriben los datos en el disco virtual
    }
    /*
     * funcion: verifica que el disco virtual esté abierto.
     * Salida: sin salida.
     */
    private void verificarAbierto() {
        if (disco == null) {
            throw new IllegalStateException(
                    "No existe un disco abierto");
        }
    }
    /*
     * funcion: verifica que una posición y cantidad estén dentro de los límites del disco.
     * Salida: sin salida.
     */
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

    /*
     * funcion: devuelve el nombre del disco virtual.
     * Salida: el nombre del disco.
     */
    public String getNombre() {
        return Nombre;
    }

    /*
     * funcion: devuelve el tamaño del disco virtual.
     * Salida: el tamaño en bytes.
     */
    public long getTamaño() {
        return Tamaño;
    }
    /*
     * funcion: devuelve la tabla de archivos abiertos compartida por las terminales.
     * Salida: la tabla de archivos abiertos del disco.
     */
    public TablaArchivosAbiertos getTablaArchivosAbiertos() {
        return tablaArchivosAbiertos;
    }

    /*
     * funcion: cierra el archivo físico del disco virtual.
     * Salida: sin salida.
     */
    @Override
    public void close() throws IOException {
        if (disco != null) {
            disco.close();
            disco = null;
        }
    }

    /*
     * funcion: lee el bitmap del disco virtual para reconocer bloques ocupados y libres.
     * Salida: el arreglo de bytes del bitmap.
     */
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

    /*
     * funcion: guarda el bitmap en el disco virtual validando su tamaño.
     * Salida: sin salida.
     */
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

    /*
     * funcion: guarda el Volume Control Block en el disco virtual.
     * Salida: sin salida.
     */
    // se encarga de guardar el VCB en el disco virtual
    private void GuardarVCB(VolumeControlBlock vcb) throws IOException {
        verificarAbierto();// se verifica que el disco virtual este abierto para poder escribir en el
                           // disco virtual
        long inicioParticion = leerMBR().getParticion().getInicioBytes();
        long posicionVCB = inicioParticion + TAMAÑO_SECTOR;
        vcb.escribir(disco, posicionVCB);
    }

    /*
     * funcion: reserva bloques contiguos y actualiza el disco.
     * Salida: el primer bloque reservado.
     */
    public synchronized long reservarBloques(int cantidad)
            throws IOException {

        return obtenerEstrategia().reservar(this, cantidad);
    }

    /*
     * funcion: fuerza la escritura de los cambios al almacenamiento físico.
     * Salida: sin salida.
     */
    public synchronized void sincronizar()
            throws IOException {

        verificarAbierto();

        disco.getFD().sync();
    }

    /*
     * funcion: libera bloques contiguos y actualiza el disco virtual.
     * Salida: sin salida.
     */
    // Se encarga de liberar bloque contiguos y actualizar el disco virtual
    public synchronized void liberarBloques(
            long inicio,
            int cantidad) throws IOException {

        obtenerEstrategia().liberar(this, inicio, cantidad);
    }

    /*
     * funcion: calcula la posición en bytes de un bloque del disco virtual.
     * Salida: la posición del bloque dentro del archivo .fs.
     */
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
     * funcion: actualiza el bitmap y la cantidad de bloques libres del disco virtual.
     * Salida: sin salida.
     */
    public synchronized void actualizarBitmap(
            byte[] mapa, // bitmap del disco virtual
            int variacion) throws IOException { // variacion puede ser positiva o negativa, si es positiva se suman bloques libres, si es negativa se restan bloques libres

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
     * funcion: devuelve la estrategia de asignación configurada en el VCB.
     * Salida: la estrategia de asignación correspondiente.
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
