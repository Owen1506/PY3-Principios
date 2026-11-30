package Almacenamiento;

import comandos.format;
import java.nio.file.Path;
import java.util.Scanner;

public class Main {

        public static void main(String[] args) {

                Scanner entrada = new Scanner(System.in);

                try {

                        format.ejecutar(
                                        entrada,
                                        Path.of("prueba_format.fs"),
                                        false);

                } catch (Exception e) {

                        System.out.println(
                                        "Error: " + e.getMessage());
                }
        }
}
