package comandos;

import Almacenamiento.FCB;
import Almacenamiento.Grupos;
import Almacenamiento.Usuarios;
import Almacenamiento.VolumeControlBlock;
import Almacenamiento.discoVirtual;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/*
 * ¿Qué hace?
 * Recorre toda la tabla de FCB del volumen y muestra cada registro ocupado
 * con sus campos, además de cuántos registros están libres.
 *
 * ¿Quién lo llama?
 * terminal.java mediante el comando viewFCBs.
 */
public class viewFCBs implements Comando {

    private final ContextoTerminal contexto;

    public viewFCBs(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos != null && argumentos.length != 0) {
            throw new IOException("Uso: viewFCBs");
        }

        discoVirtual disco = contexto.getDisco();
        synchronized (disco) {
            VolumeControlBlock vcb = disco.leerVCB();
            int total = FCB.totalRegistros(vcb);
            Map<Integer, String> usuarios = nombresDeUsuarios(disco);
            Map<Integer, String> grupos = nombresDeGrupos(disco);

            System.out.println("=== Tabla de FCB ===");
            System.out.println("Registros: " + total
                    + " de " + FCB.TAM_REGISTRO + " bytes cada uno");
            System.out.println("ID\tTipo\tPropietario\tGrupo\tPermisos"
                    + "\tPrimer bloque\tBloques\tLongitud\tPadre\tEnlaces");

            int ocupados = 0;
            for (int id = 0; id < total; id++) {
                FCB fcb;
                try {
                    fcb = FCB.leerSiExiste(disco, id);
                } catch (IOException error) {
                    System.out.println(id + "\tCORRUPTO\t" + error.getMessage());
                    continue;
                }
                if (fcb == null) {
                    continue;
                }
                ocupados++;

                System.out.printf(java.util.Locale.ROOT,
                        "%d\t%s\t%s\t%s\t%03o\t%d\t%d\t%d\t%d\t%d%n",
                        id,
                        tipo(fcb.tipo()),
                        usuarios.getOrDefault(fcb.propietario(),
                                "ID " + fcb.propietario()),
                        grupos.getOrDefault(fcb.grupo(),
                                "ID " + fcb.grupo()),
                        fcb.permisos(),
                        fcb.primerBloque(),
                        fcb.cantidadBloques(),
                        fcb.longitud(),
                        fcb.padre(),
                        fcb.enlaces());
            }

            System.out.println("FCB ocupados: " + ocupados + " de " + total);
            System.out.println("FCB libres: " + (total - ocupados));
        }
    }

    private static String tipo(int tipo) {
        return switch (tipo) {
            case FCB.ARCHIVO -> "archivo";
            case FCB.DIRECTORIO -> "directorio";
            case FCB.REGISTRO_INTERNO -> "registro";
            default -> "desconocido";
        };
    }

    private static Map<Integer, String> nombresDeUsuarios(discoVirtual disco) {
        Map<Integer, String> nombres = new HashMap<>();
        try {
            for (Usuarios.Cuenta cuenta : Usuarios.listar(disco)) {
                nombres.put(cuenta.id(), cuenta.nombre());
            }
        } catch (IOException error) {
            // Si el registro no se puede leer se muestran los identificadores.
        }
        return nombres;
    }

    private static Map<Integer, String> nombresDeGrupos(discoVirtual disco) {
        Map<Integer, String> nombres = new HashMap<>();
        try {
            for (Grupos.Grupo grupo : Grupos.listar(disco)) {
                nombres.put(grupo.id(), grupo.nombre());
            }
        } catch (IOException error) {
            // Si el registro no se puede leer se muestran los identificadores.
        }
        return nombres;
    }
}
