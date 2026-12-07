package comandos;

import Almacenamiento.FCB;
import Almacenamiento.VolumeControlBlock;
import java.io.IOException;
import java.util.Locale;

/*
 * ¿Qué hace?
 * Muestra todos los campos del Volume Control Block (VCB): tamaño de bloque,
 * estrategia, cantidad de bloques, bitmap, tabla de FCB y región de datos.
 *
 * ¿Quién lo llama?
 * terminal.java mediante el comando viewVCB.
 */
public class viewVCB implements Comando {

        private final ContextoTerminal contexto;

        public viewVCB(ContextoTerminal contexto) {
                this.contexto = contexto;
        }

        @Override
        public void ejecutar(String[] argumentos) throws IOException {
                if (argumentos != null && argumentos.length != 0) {
                        throw new IOException("Uso: viewVCB");
                }

                VolumeControlBlock vcb = contexto.getDisco().leerVCB();
                long tamañoBloque = vcb.getTamañoBloque();
                long bloquesDatos = vcb.getTotalBloques() - vcb.getInicioDatos();
                long usadosDatos = bloquesDatos - vcb.getBloquesLibres();
                long usadosTotales = vcb.getTotalBloques() - vcb.getBloquesLibres();
                System.out.println("Tamaño de bloque: " + tamañoBloque + " bytes");
                String estrategia = switch (vcb.getEstrategiaAsignacion()) {
                    case 1 -> "secuencial";
                    case 2 -> "enlazada";
                    case 3 -> "indexada";
                    default -> "desconocida (" + vcb.getEstrategiaAsignacion() + ")";
                };
                System.out.println("Estrategia de asignación: " + estrategia);
                System.out.println("Total de bloques: " + vcb.getTotalBloques());
                System.out.println("Bloques de metadatos: " + vcb.getInicioDatos());
                System.out.println("Bloques de datos: " + bloquesDatos);
                System.out.println("Bloques libres: " + vcb.getBloquesLibres());
                System.out.println("Bloques usados en datos: " + usadosDatos);
                System.out.println("Bloques usados en total: " + usadosTotales);

                System.out.println("=== Volume Control Block ===");
                System.out.println("Nombre del FileSystem: " + vcb.getNombreFS());
                System.out.println("Tamaño de bloque: " + tamañoBloque + " bytes");
                System.out.println("Estrategia de asignación: "
                                + vcb.getNombreEstrategiaAsignacion());
                System.out.println("Total de bloques: " + vcb.getTotalBloques());
                System.out.println("Bloques de metadatos: " + vcb.getInicioDatos());
                System.out.println("Bloques de datos: " + bloquesDatos);
                System.out.println("Bloques libres: " + vcb.getBloquesLibres());
                System.out.println("Bloques usados en datos: " + usadosDatos);
                System.out.println("Bloques usados en total: " + usadosTotales);

                System.out.println();
                System.out.println("=== Distribución del volumen ===");
                imprimirRegion("Bloque de arranque", 0, 1, tamañoBloque);
                imprimirRegion("Reservado (VCB)", 1, 1, tamañoBloque);
                imprimirRegion("Bitmap", vcb.getInicioBitmap(),
                                vcb.getCantidadBloquesBitmap(), tamañoBloque);
                imprimirRegion("Tabla de FCB", vcb.getInicioFCB(),
                                vcb.getCantidadBloquesFCB(), tamañoBloque);
                imprimirRegion("Datos", vcb.getInicioDatos(),
                                bloquesDatos, tamañoBloque);

                System.out.println();
                System.out.println("Registros de FCB por bloque: "
                                + (tamañoBloque / FCB.TAM_REGISTRO));
                System.out.println("Registros de FCB totales: "
                                + FCB.totalRegistros(vcb));
        }

        private static void imprimirRegion(
                        String nombre,
                        long inicioBloque,
                        long cantidadBloques,
                        long tamañoBloque) {

                long inicioByte = inicioBloque * tamañoBloque;
                long finByte = (inicioBloque + cantidadBloques) * tamañoBloque - 1;
                System.out.printf(Locale.ROOT,
                                "%-18s bloques %d..%d  bytes %d..%d%n",
                                nombre,
                                inicioBloque,
                                inicioBloque + cantidadBloques - 1,
                                inicioByte,
                                finByte);
        }
}
