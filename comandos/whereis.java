package comandos;

import Almacenamiento.Directorios;
import Almacenamiento.FCB;
import Almacenamiento.Rutas;
import Almacenamiento.discoVirtual;
import Almacenamiento.permisos;
import java.io.IOException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class whereis implements Comando {

    private final ContextoTerminal contexto;

    public whereis(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos == null || argumentos.length < 1 || argumentos.length > 2) {
            throw new IOException("Uso: whereis <nombre> [ruta]");
        }

        String buscado = Directorios.normalizarNombre(argumentos[0]);
        int inicio = Rutas.resolver(
                contexto,
                argumentos.length == 2 ? argumentos[1] : "/");
        FCB fcbInicio = FCB.leer(contexto.getDisco(), inicio);
        if (fcbInicio.tipo() != FCB.DIRECTORIO) {
            throw new IOException("La ruta inicial no es un directorio");
        }

        Set<Integer> visitados = new HashSet<>();
        int encontrados = buscar(
                contexto.getDisco(),
                inicio,
                Rutas.obtenerRuta(contexto.getDisco(), inicio),
                buscado,
                visitados);
        if (encontrados == 0) {
            throw new IOException("No se encontró: " + argumentos[0]);
        }
    }

    private int buscar(
            discoVirtual disco,
            int idDirectorio,
            String rutaDirectorio,
            String buscado,
            Set<Integer> visitados) throws IOException {

        if (!visitados.add(idDirectorio)) {
            return 0;
        }
        FCB directorio = FCB.leer(disco, idDirectorio);
        if (!permisos.tienePermiso(
                directorio,
                contexto.getUsuarioActual(),
                contexto.getGrupoActual(),
                permisos.LECTURA | permisos.EJECUCION)) {
            // whereis debe poder buscar archivos de otros usuarios: los
            // directorios sin permisos se omiten en lugar de abortar.
            return 0;
        }

        int encontrados = 0;
        for (Map.Entry<String, Integer> entrada
                : Directorios.leer(disco, idDirectorio).entrySet()) {
            String ruta = rutaDirectorio.equals("/")
                    ? "/" + entrada.getKey()
                    : rutaDirectorio + "/" + entrada.getKey();
            if (entrada.getKey().toUpperCase(Locale.ROOT).equals(buscado)) {
                System.out.println(ruta);
                encontrados++;
            }

            FCB hijo = FCB.leer(disco, entrada.getValue());
            if (hijo.tipo() == FCB.DIRECTORIO) {
                encontrados += buscar(
                        disco,
                        entrada.getValue(),
                        ruta,
                        buscado,
                        visitados);
            }
        }
        return encontrados;
    }
}
