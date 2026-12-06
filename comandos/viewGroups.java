package comandos;

import Almacenamiento.FCB;
import Almacenamiento.Grupos;
import Almacenamiento.Usuarios;
import java.io.IOException;
import java.util.List;

/*
 * ¿Qué hace?
 * Muestra el contenido del registro interno de grupos y cuántos usuarios
 * pertenecen a cada uno.
 *
 * ¿Quién lo llama?
 * terminal.java mediante el comando viewGroups.
 */
public class viewGroups implements Comando {

    private final ContextoTerminal contexto;

    public viewGroups(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos != null && argumentos.length != 0) {
            throw new IOException("Uso: viewGroups");
        }

        List<Grupos.Grupo> grupos = Grupos.listar(contexto.getDisco());
        List<Usuarios.Cuenta> usuarios = Usuarios.listar(contexto.getDisco());

        System.out.println("=== Registro de grupos (FCB "
                + FCB.GRUPOS + ") ===");
        System.out.println("ID\tGrupo\tUsuarios");

        for (Grupos.Grupo grupo : grupos) {
            long miembros = usuarios.stream()
                    .filter(cuenta -> cuenta.grupo() == grupo.id())
                    .count();
            System.out.println(grupo.id() + "\t" + grupo.nombre() + "\t"
                    + miembros);
        }

        System.out.println("Total de grupos: " + grupos.size());
    }
}
