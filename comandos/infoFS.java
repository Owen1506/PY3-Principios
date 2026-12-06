package comandos;

import Almacenamiento.VolumeControlBlock;
import java.io.IOException;
import java.util.Locale;

public class infoFS implements Comando {

        private final ContextoTerminal contexto;

        public infoFS(ContextoTerminal contexto) {
                this.contexto = contexto;
        }

        @Override
        public void ejecutar(String[] argumentos) throws IOException {
                if (argumentos != null && argumentos.length != 0) {
                        throw new IOException("Uso: infoFS");
                }

                VolumeControlBlock volumen = contexto.getDisco().leerVCB();
                long tamañoDatos = (volumen.getTotalBloques() - volumen.getInicioDatos())
                                * volumen.getTamañoBloque();
                long espacioLibre = volumen.getBloquesLibres()
                                * volumen.getTamañoBloque();
                long espacioUsado = tamañoDatos - espacioLibre;
                double mebibytes = 1024.0 * 1024.0;

                System.out.println("Nombre del FileSystem: " + volumen.getNombreFS());
                System.out.printf(Locale.ROOT, "Tamaño del disco: %.2f MiB%n",
                                contexto.getDisco().getTamaño() / mebibytes);
                System.out.printf(Locale.ROOT, "Capacidad de datos: %.2f MiB%n",
                                tamañoDatos / mebibytes);
                System.out.printf(Locale.ROOT, "Espacio utilizado: %.2f MiB%n",
                                espacioUsado / mebibytes);
                System.out.printf(Locale.ROOT, "Disponible: %.2f MiB%n",
                                espacioLibre / mebibytes);
                System.out.println("Tamaño de bloque: "
                                + volumen.getTamañoBloque() + " bytes");
                String nombreEstrategia = switch (volumen.getEstrategiaAsignacion()) {
                        case 1 -> "secuencial";
                        case 2 -> "enlazada";
                        case 3 -> "indexada";
                        default -> "desconocida";
                };
                System.out.println("Estrategia de asignación: " + nombreEstrategia);
        }
}
