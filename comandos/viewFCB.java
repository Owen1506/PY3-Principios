package comandos;

import Almacenamiento.Directorios;
import Almacenamiento.FCB;
import Almacenamiento.Grupos;
import Almacenamiento.Rutas;
import Almacenamiento.Usuarios;
import Almacenamiento.discoVirtual;
import java.io.IOException;
import java.util.Map;

public class viewFCB implements Comando {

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
        String ruta = obtenerRuta(disco, id, fcb);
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
        System.out.println("Fecha de creación: no almacenada");
        System.out.println("Estado abierto/cerrado: no gestionado");
    }

    private static String obtenerRuta(discoVirtual disco, int id, FCB fcb)
            throws IOException {
        if (id == FCB.RAIZ) {
            return "/";
        }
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
