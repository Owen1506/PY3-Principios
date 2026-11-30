package estrategiasAsignacion;

import Almacenamiento.FCB;
import Almacenamiento.discoVirtual;
import java.io.IOException;

public interface EstrategiaAsignacion {

    
        int calcularBloques(
                        int longitud,
                        int tamañoBloque);


        long reservar(
                        discoVirtual disco,
                        int cantidad) throws IOException;


        void escribir(
                        discoVirtual disco,
                        long primerBloque,
                        int cantidad,
                        byte[] datos) throws IOException;


        byte[] leer(
                        discoVirtual disco,
                        FCB fcb) throws IOException;

        void liberar(
                        discoVirtual disco,
                        long primerBloque,
                        int cantidad) throws IOException;
}
