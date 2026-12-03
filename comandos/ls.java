package comandos;

import Almacenamiento.Directorios;
import Almacenamiento.FCB;
import Almacenamiento.Rutas;
import Almacenamiento.discoVirtual;
import Almacenamiento.permisos;
import java.io.IOException;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class ls implements Comando {

    private final ContextoTerminal contexto;

    public ls(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        boolean recursivo = false;
        String ruta = null;

        if (argumentos != null) {
            for (String argumento : argumentos) {
                if (argumento.equals("-R")) {
                    recursivo = true;
                } else if (ruta == null) {
                    ruta = argumento;
                } else {
                    throw new IOException("Uso: ls [-R] [ruta]");
                }
            }
        }

        if (ruta == null) {
            ruta = ".";
        }

        int id = Rutas.resolver(contexto, ruta);
        FCB elemento = FCB.leer(contexto.getDisco(), id);
        if (elemento.tipo() != FCB.DIRECTORIO) {
            System.out.println("[F] " + nombreFinal(ruta));
            return;
        }

        String rutaReal = Rutas.obtenerRuta(contexto.getDisco(), id);
        listarDirectorio(
                contexto.getDisco(),
                id,
                rutaReal,
                recursivo,
                new HashSet<>());
    }

    private void listarDirectorio(
            discoVirtual disco,
            int id,
            String ruta,
            boolean recursivo,
            Set<Integer> visitados) throws IOException {

        if (!visitados.add(id)) {
            throw new IOException("Ciclo detectado en los directorios");
        }

        FCB directorio = FCB.leer(disco, id);
        int usuario = contexto.getUsuarioActual();
        int grupo = contexto.getGrupoActual();
        if (directorio.tipo() != FCB.DIRECTORIO) {
            throw new IOException("El elemento no es un directorio");
        }
        if (!permisos.tienePermiso(
                directorio, usuario, grupo,
                permisos.LECTURA | permisos.EJECUCION)) {
            throw new IOException("Permiso denegado");
        }

        if (recursivo) {
            System.out.println(ruta + ":");
        }

        Map<String, Integer> entradas = Directorios.leer(disco, id);
        for (Map.Entry<String, Integer> entrada : entradas.entrySet()) {
            FCB hijo = FCB.leer(disco, entrada.getValue());
            if (hijo.tipo() == FCB.DIRECTORIO) {
                System.out.println("[D] " + entrada.getKey() + "/");
                if (recursivo) {
                    listarDirectorio(
                            disco,
                            entrada.getValue(),
                            ruta.equals("/") ? "/" + entrada.getKey()
                                    : ruta + "/" + entrada.getKey(),
                            true,
                            visitados);
                }
            } else if (hijo.tipo() == FCB.ARCHIVO) {
                System.out.println("[F] " + entrada.getKey());
            } else {
                System.out.println("[?] " + entrada.getKey());
            }
        }
    }

    private static String nombreFinal(String ruta) {
        int separador = ruta.lastIndexOf('/');
        return separador < 0 ? ruta : ruta.substring(separador + 1);
    }
}
