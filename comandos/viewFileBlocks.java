package comandos;

import Almacenamiento.FCB;
import Almacenamiento.Rutas;
import Almacenamiento.VolumeControlBlock;
import Almacenamiento.discoVirtual;
import java.io.IOException;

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
            for (int i = 0; i < fcb.cantidadBloques(); i++) {
                long bloque = fcb.primerBloque() + i;
                byte[] datos = disco.leer(
                        disco.posicionBloque(bloque), tamaño);
                System.out.println("--- Bloque " + bloque + " ---");
                viewBlock.volcar(datos);
            }
        }
    }
}
