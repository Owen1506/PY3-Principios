package comandos;

import Almacenamiento.Directorios;
import Almacenamiento.FCB;
import Almacenamiento.Grupos;
import Almacenamiento.Rutas;
import Almacenamiento.TablaArchivosAbiertos;
import Almacenamiento.Usuarios;
import Almacenamiento.discoVirtual;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

public class viewFCB implements Comando {

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")
                    .withZone(ZoneId.systemDefault());

    private final ContextoTerminal contexto;

    public viewFCB(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos == null || argumentos.length != 1) {
            throw new IOException("Uso: viewFCB <ruta>");
        }

        discoVirtual disco = contexto.getDisco();
        int id = Rutas.resolver(contexto, argumentos[0]);
        FCB fcb = FCB.leer(disco, id);
        String ruta = obtenerRuta(contexto, argumentos[0], id, fcb);
        String tipo = switch (fcb.tipo()) {
            case FCB.ARCHIVO -> "archivo";
            case FCB.DIRECTORIO -> "directorio";
            case FCB.REGISTRO_INTERNO -> "registro interno";
            default -> "desconocido";
        };

        System.out.println("Ruta: " + ruta);
        System.out.println("Tipo: " + tipo);
        System.out.println("Propietario: " + Usuarios.nombre(disco, fcb.propietario())
                + " (ID " + fcb.propietario() + ")");
        System.out.println("Grupo: " + Grupos.nombre(disco, fcb.grupo())
                + " (ID " + fcb.grupo() + ")");
        System.out.printf("Permisos: %03o%n", fcb.permisos());
        System.out.println("Tamaño: " + fcb.longitud() + " bytes");
        System.out.println("Bloques asignados: " + fcb.cantidadBloques());
        System.out.println("Primer bloque: " + fcb.primerBloque());
        System.out.println("FCB: " + id);
        System.out.println("Enlaces: " + fcb.enlaces());
        System.out.println("Fecha de creación: " + formatearFecha(fcb.fechaCreacion()));

        if (fcb.tipo() == FCB.DIRECTORIO) {
            Map<String, Integer> entradas = Directorios.leer(disco, id);
            System.out.println("Entradas de directorio:");
            if (entradas.isEmpty()) {
                System.out.println("  (vacío)");
            } else {
                for (Map.Entry<String, Integer> entrada
                        : entradas.entrySet()) {
                    System.out.println("  " + entrada.getKey()
                            + " -> FCB " + entrada.getValue());
                }
            }
        }

        List<TablaArchivosAbiertos.Entrada> abiertos =
                disco.getTablaArchivosAbiertos().entradasDe(id);
        System.out.println("Estado abierto/cerrado: "
                + (abiertos.isEmpty() ? "cerrado" : "abierto"));
        for (TablaArchivosAbiertos.Entrada entrada : abiertos) {
            System.out.println("  Sesión " + entrada.sesion()
                    + ": " + entrada.modo().getNombre());
        }
    }

    private static String formatearFecha(long fechaCreacion) {
        if (fechaCreacion <= 0) {
            return "no almacenada";
        }
        return FORMATO_FECHA.format(Instant.ofEpochMilli(fechaCreacion));
    }

    /*
     * ¿Qué hace?
     * Construye la ruta mostrada a partir del nombre con el que se invocó el
     * comando. Es importante para los enlaces duros: un mismo FCB puede tener
     * varios nombres en directorios distintos y el campo "padre" del FCB no
     * alcanza para representarlos a todos.
     *
     * ¿Quién lo llama?
     * ejecutar().
     */
    private static String obtenerRuta(
            ContextoTerminal contexto,
            String argumento,
            int id,
            FCB fcb) throws IOException {

        discoVirtual disco = contexto.getDisco();

        if (id == FCB.RAIZ) {
            return "/";
        }

        // Obtener el directorio padre y el nombre usados en la invocación.
        String limpia = argumento;
        while (limpia.length() > 1 && limpia.endsWith("/")) {
            limpia = limpia.substring(0, limpia.length() - 1);
        }
        int separador = limpia.lastIndexOf('/');
        String nombre = separador < 0
                ? limpia
                : limpia.substring(separador + 1);

        if (!nombre.isBlank() && !nombre.equals(".") && !nombre.equals("..")) {
            String rutaPadre = separador < 0
                    ? "."
                    : separador == 0 ? "/" : limpia.substring(0, separador);
            int idPadre = Rutas.resolver(contexto, rutaPadre);

            // Buscar el nombre real (con mayúsculas normalizadas) que apunta
            // a este FCB dentro del padre indicado. Se compara también el
            // nombre para no confundir dos enlaces duros del mismo FCB.
            Map<String, Integer> entradasPadre = Directorios.leer(disco, idPadre);
            String clave = Directorios.normalizarNombre(nombre);
            for (Map.Entry<String, Integer> entrada
                    : entradasPadre.entrySet()) {
                if (entrada.getValue().intValue() == id
                        && Directorios.normalizarNombre(entrada.getKey())
                                .equals(clave)) {
                    String rutaPadreReal = Rutas.obtenerRuta(disco, idPadre);
                    return rutaPadreReal.equals("/")
                            ? "/" + entrada.getKey()
                            : rutaPadreReal + "/" + entrada.getKey();
                }
            }
        }

        // Respaldo para rutas especiales y registros internos.
        if (fcb.padre() < 0) {
            return "/<registro-interno-" + id + ">";
        }

        Map<String, Integer> entradas = Directorios.leer(disco, fcb.padre());
        for (Map.Entry<String, Integer> entrada : entradas.entrySet()) {
            if (entrada.getValue() == id) {
                String rutaPadre = Rutas.obtenerRuta(disco, fcb.padre());
                return rutaPadre.equals("/")
                        ? "/" + entrada.getKey()
                        : rutaPadre + "/" + entrada.getKey();
            }
        }
        throw new IOException("No se encontró el nombre asociado al FCB");
    }
}
