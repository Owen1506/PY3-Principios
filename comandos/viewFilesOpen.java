package comandos;

import Almacenamiento.TablaArchivosAbiertos;
import java.io.IOException;
import java.util.List;

public class viewFilesOpen implements Comando {

    private final ContextoTerminal contexto;

    public viewFilesOpen(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos != null && argumentos.length != 0) {
            throw new IOException("Uso: viewFilesOpen");
        }

        TablaArchivosAbiertos tabla =
                contexto.getDisco().getTablaArchivosAbiertos();
        List<TablaArchivosAbiertos.Entrada> entradas = tabla.listar();

        System.out.println("FCB\tSesión\tModo");
        for (TablaArchivosAbiertos.Entrada entrada : entradas) {
            System.out.println(entrada.fcb() + "\t"
                    + entrada.sesion() + "\t"
                    + entrada.modo().getNombre());
        }

        System.out.println("Total de archivos abiertos: " + tabla.total());
    }
}
