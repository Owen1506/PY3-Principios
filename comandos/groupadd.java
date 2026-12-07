package comandos;

import Almacenamiento.Grupos;
import java.io.IOException;

public class groupadd implements ComandoConPermisos {

    private final ContextoTerminal contexto;

    public groupadd(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public ContextoTerminal getContexto() {
        return contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos == null || argumentos.length != 1) {
            throw new IOException("Uso: groupadd <grupo>");
        }
        verificarRoot();
        int id = Grupos.agregar(contexto.getDisco(), argumentos[0]);
        System.out.println("Grupo creado: " + argumentos[0] + " (ID " + id + ")");
    }
}
