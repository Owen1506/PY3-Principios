package Almacenamiento;

public class Main {

        public static void main(String[] args) {

                FCB carpeta = new FCB(
                                FCB.DIRECTORIO,
                                1, // Propietario
                                2, // Grupo
                                0750, // Permisos
                                -1, // Primer bloque
                                0, // Cantidad de bloques
                                0, // Longitud
                                0); // Padre

                probar(carpeta, 0, 0);
                probar(carpeta, 1, 2);
                probar(carpeta, 3, 2);
                probar(carpeta, 3, 4);
        }

        private static void probar(
                        FCB fcb, int usuario, int grupo) {

                System.out.println("\nUsuario: " + usuario);
                System.out.println("Grupo: " + grupo);

                System.out.println("Lectura: "
                                + permisos.puedeLeer(fcb, usuario, grupo));

                System.out.println("Escritura: "
                                + permisos.puedeEscribir(fcb, usuario, grupo));

                System.out.println("Ejecucion: "
                                + permisos.puedeEjecutar(fcb, usuario, grupo));
        }
}
