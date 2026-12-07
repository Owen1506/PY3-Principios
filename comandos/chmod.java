package comandos;

import Almacenamiento.FCB;
import Almacenamiento.Rutas;
import Almacenamiento.permisos;
import java.io.IOException;

public class chmod implements ComandoConPermisos {

    private final ContextoTerminal contexto;

    public chmod(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public ContextoTerminal getContexto() {
        return contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos == null || argumentos.length != 2) {
            throw new IOException("Uso: chmod <permisos> <ruta>");
        }
        int modo = parsearModo(argumentos[0]);
        var disco = contexto.getDisco();

        synchronized (disco) {
            int id = Rutas.resolver(contexto, argumentos[1]);

            if (id < 4) {
                throw new IOException(
                        "No se pueden cambiar permisos de estructuras protegidas");
            }

            FCB fcb = FCB.leer(disco, id);
            int usuario = contexto.getUsuarioActual();

            if (!permisos.esRoot(usuario)
                    && !permisos.esPropietario(fcb, usuario)) {
                throw new IOException(
                        "Solo root o el propietario pueden cambiar permisos");
            }

            fcb.actualizarPermisos(modo).guardar(disco, id);
        }

        System.out.printf("Permisos actualizados: %03o%n", modo);
    }

    private static int parsearModo(String valor) throws IOException {
        if (valor == null || (valor.length() != 2 && valor.length() != 3)) {
            throw new IOException("Use dos dígitos (dueño/grupo) o tres dígitos octales");
        }
        for (int i = 0; i < valor.length(); i++) {
            if (valor.charAt(i) < '0' || valor.charAt(i) > '7') {
                throw new IOException("Los permisos deben estar en octal (0-7)");
            }
        }
        int modo = Integer.parseInt(valor, 8);
        return valor.length() == 2 ? modo << 3 : modo;
    }
}
