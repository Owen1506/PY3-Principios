package comandos;

import Almacenamiento.BootControlBlock;
import Almacenamiento.MBR;
import Almacenamiento.Particion;
import java.io.IOException;
import java.util.Locale;

/*
 * ¿Qué hace?
 * Muestra el contenido del MBR, de la tabla de particiones y del Boot
 * Control Block para que la estructura de almacenamiento sea comprobable.
 *
 * ¿Quién lo llama?
 * terminal.java mediante el comando viewMBR.
 */
public class viewMBR implements Comando {

    private final ContextoTerminal contexto;

    public viewMBR(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos != null && argumentos.length != 0) {
            throw new IOException("Uso: viewMBR");
        }

        MBR mbr = contexto.getDisco().leerMBR();
        Particion particion = mbr.getParticion();
        BootControlBlock boot = contexto.getDisco().leerBootControlBlock();

        System.out.println("=== MBR (sector 0, 512 bytes) ===");
        System.out.println("Firma: 0x55AA");
        System.out.println("Entradas de partición: 1");
        System.out.println("Activa: " + (particion.isActiva() ? "sí" : "no"));
        System.out.printf(Locale.ROOT, "Tipo: 0x%02X%n", particion.getTipo());
        System.out.println("Inicio (LBA): " + particion.getInicioLBA());
        System.out.println("Inicio (bytes): " + particion.getInicioBytes());
        System.out.println("Sectores: " + particion.getCantidadSectores());
        System.out.println("Tamaño (bytes): " + particion.getTamañoBytes());
        System.out.println("Fin (bytes): " + particion.getFinBytes());

        System.out.println();
        System.out.println("=== Boot Control Block (inicio de la partición) ===");
        System.out.println("Firma: BCB1");
        System.out.println("Arrancable: " + (boot.isArrancable() ? "sí" : "no"));
    }
}
