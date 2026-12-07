package comandos;

import Almacenamiento.FCB;
import Almacenamiento.Rutas;
import Almacenamiento.VolumeControlBlock;
import Almacenamiento.discoVirtual;
import estrategiasAsignacion.enlazada;
import estrategiasAsignacion.indexada;
import java.io.IOException;
import java.util.List;
import estrategiasAsignacion.enlazada;
import java.util.ArrayList;

/*
 * ¿Qué hace?
 * Muestra el mapa de bloques de un archivo y vuelca el contenido de cada
 * bloque. Une las referencias del FCB con los datos reales del disco.
 *
 * ¿Quién lo llama?
 * terminal.java mediante el comando viewFileBlocks.
 */
public class viewFileBlocks implements Comando {

    private final ContextoTerminal contexto;

    public viewFileBlocks(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos == null || argumentos.length != 1) {
            throw new IOException("Uso: viewFileBlocks <archivo>");
        }

        discoVirtual disco = contexto.getDisco();
        synchronized (disco) {
            int id = Rutas.resolver(contexto, argumentos[0]);
            FCB fcb = FCB.leer(disco, id);

            if (fcb.tipo() != FCB.ARCHIVO) {
                throw new IOException("La ruta no corresponde a un archivo");
            }

            VolumeControlBlock vcb = disco.leerVCB();

            System.out.println("Archivo: " + argumentos[0]);
            System.out.println("FCB: " + id);
            System.out.println("Longitud: " + fcb.longitud() + " bytes");
            System.out.println("Bloques asignados: " + fcb.cantidadBloques());
            System.out.println("Primer bloque: " + fcb.primerBloque());

            if (fcb.cantidadBloques() == 0) {
                System.out.println(
                        "El archivo no ocupa bloques de datos.");
                return;
            }

            int tamaño = vcb.getTamañoBloque();
            List<Long> bloques;

            switch (vcb.getEstrategiaAsignacion()) {
                case 1 -> {
                    bloques = new ArrayList<>();
                    for (int i = 0; i < fcb.cantidadBloques(); i++) {
                        bloques.add(fcb.primerBloque() + i);
                    }
                }
                    for (int i = 0; i < fcb.cantidadBloques(); i++) {
                        bloques.add(fcb.primerBloque() + i);
                    }
                }
                case 2 -> bloques = new enlazada().bloquesDe(disco, fcb);
                case 3 -> bloques = new indexada().bloquesArchivo(
                        disco, fcb.primerBloque(), fcb.cantidadBloques());
                default -> throw new IOException("Estrategia de asignación desconocida");
            }

            for (int i = 0; i < bloques.size(); i++) {
                long bloque = bloques.get(i);
                byte[] datos = disco.leer(
                        disco.posicionBloque(bloque), tamaño);
                String etiqueta = vcb.getEstrategiaAsignacion() == 3 && i == 0
                        ? " (índice)" : "";
                System.out.println("--- Bloque " + bloque + etiqueta + " ---");
                viewBlock.volcar(datos);
            }
        }
    }

   
}
