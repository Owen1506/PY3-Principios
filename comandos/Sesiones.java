package comandos;

import Almacenamiento.discoVirtual;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Scanner;

public class Sesiones {

    private final discoVirtual disco;
    private final Scanner entrada;
    private final Map<Integer, ContextoTerminal> abiertas = new LinkedHashMap<>();

    private int siguienteId = 1;
    private int idActivo = 0;

    public Sesiones(discoVirtual disco, Scanner entrada) {
        this.disco = disco;
        this.entrada = entrada;
    }

    public ContextoTerminal actual() {
        return abiertas.get(idActivo);
    }

    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos == null || argumentos.length == 0) {
            throw new IOException("Uso: sesion nueva [usuario|cerrar");
        }

        switch (argumentos[0]) {
            case "nueva" -> {
                if (argumentos.length > 2) {
                    throw new IOException("Uso: sesion nueva [usuario]");
                }

                String nombre;
                if (argumentos.length == 2) {
                    nombre = argumentos[1];
                } else {
                    System.out.print("Usuario: ");
                    if (!entrada.hasNextLine()) {
                        throw new IOException("Entrada cancelada");
                    }
                    nombre = entrada.nextLine().strip();
                }

                abrir(nombre);
            }
            case "cerrar" -> {
                if (argumentos.length != 1) {
                    throw new IOException("Uso: sesion cerrar");
                }
                if (actual() == null) {
                    throw new IOException("No hay una sesión activa");
                }

                disco.getTablaArchivosAbiertos().liberarSesion(idActivo);
                abiertas.remove(idActivo);
                idActivo = 0;
                System.out.println("Sesión cerrada");
            }

            default -> throw new IOException(
                    "Uso: sesion nueva [usuario | cerrar");
        }
    }

    private void abrir(String nombre) throws IOException {
        if (nombre.isBlank()) {
            throw new IOException("Debe indicar un usuario");
        }

        // El contexto solo se registra si su logra autenticar al usuario.
        ContextoTerminal nueva = new ContextoTerminal(disco, -1, -1, -1, entrada);
        new su(nueva).ejecutar(new String[] { nombre });

        int id = siguienteId++;
        nueva.setIdSesion(id);
        abiertas.put(id, nueva);
        idActivo = id;

        System.out.println("Sesión activa: " + id);
    }

}
