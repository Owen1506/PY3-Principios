package comandos;

import Almacenamiento.Directorios;
import Almacenamiento.FCB;
import Almacenamiento.Rutas;
import Almacenamiento.Usuarios;
import java.io.IOException;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class chown implements ComandoConPermisos {

    private final ContextoTerminal contexto;

    public chown(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public ContextoTerminal getContexto() {
        return contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        boolean recursivo = argumentos != null
                && argumentos.length > 0
                && argumentos[0].equals("-R");
        int inicio = recursivo ? 1 : 0;
        if (argumentos == null || argumentos.length != inicio + 2) {
            throw new IOException("Uso: chown [-R] <usuario> <ruta>");
        }
        verificarRoot();

        int propietario = Usuarios.buscar(
                contexto.getDisco(), argumentos[inicio]).id();
        int id = Rutas.resolver(contexto, argumentos[inicio + 1]);
        Set<Integer> visitados = new HashSet<>();
        actualizar(id, propietario, recursivo, visitados);
        System.out.println("Propietario actualizado");
    }

    private void actualizar(
            int id,
            int propietario,
            boolean recursivo,
            Set<Integer> visitados) throws IOException {
        if (id < 4) {
            throw new IOException("No se puede cambiar una estructura protegida");
        }

        FCB fcb = FCB.leer(contexto.getDisco(), id);
        if (fcb.tipo() != FCB.ARCHIVO && fcb.tipo() != FCB.DIRECTORIO) {
            throw new IOException("Tipo de elemento no compatible");
        }
        /*
         * Solo los directorios se marcan como visitados. Varios enlaces duros
         * pueden compartir el mismo FCB y eso no es un ciclo; para un archivo
         * basta con actualizar el FCB una vez por cada nombre.
         */
        if (fcb.tipo() == FCB.DIRECTORIO) {
            if (!visitados.add(id)) {
                throw new IOException("Ciclo detectado en la estructura de directorios");
            }
            if (recursivo) {
                for (Map.Entry<String, Integer> entrada
                        : Directorios.leer(contexto.getDisco(), id).entrySet()) {
                    actualizar(entrada.getValue(), propietario, true, visitados);
                }
            }
        }
        fcb.actualizarPropietario(propietario)
                .guardar(contexto.getDisco(), id);
    }
}
