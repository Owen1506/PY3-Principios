package comandos;

import Almacenamiento.Directorios;
import Almacenamiento.FCB;
import Almacenamiento.Rutas;
import Almacenamiento.discoVirtual;
import Almacenamiento.permisos;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public class rm implements ComandoConPermisos {

    private record Objetivo(int idPadre, String nombre, int id) {
    }

    private final ContextoTerminal contexto;

    public rm(ContextoTerminal contexto) {
        this.contexto = contexto;
    }

    @Override
    public ContextoTerminal getContexto() {
        return contexto;
    }

    @Override
    public void ejecutar(String[] argumentos) throws IOException {
        if (argumentos == null || argumentos.length == 0) {
            throw new IOException("Uso: rm [-R] <ruta> [ruta...]");
        }

        boolean recursivo = false;
        List<String> rutas = new ArrayList<>();
        for (String argumento : argumentos) {
            if (argumento.equals("-R")) {
                recursivo = true;
            } else {
                rutas.add(argumento);
            }
        }
        if (rutas.isEmpty()) {
            throw new IOException("Uso: rm [-R] <ruta> [ruta...]");
        }

        discoVirtual disco = contexto.getDisco();
        synchronized (disco) {
            List<Objetivo> plan = new ArrayList<>();
            Set<String> planificados = new HashSet<>();
            for (String ruta : rutas) {
                recolectarRuta(ruta, recursivo, plan, planificados);
            }

            for (Objetivo objetivo : plan) {
                Directorios.eliminarEntrada(
                        disco, objetivo.idPadre(), objetivo.nombre());
            }
        }
    }

    private void recolectarRuta(
            String ruta,
            boolean recursivo,
            List<Objetivo> plan,
            Set<String> planificados) throws IOException {

        if (ruta == null || ruta.isBlank()) {
            throw new IOException("Ruta inválida");
        }

        String limpia = ruta;
        while (limpia.length() > 1 && limpia.endsWith("/")) {
            limpia = limpia.substring(0, limpia.length() - 1);
        }
        int separador = limpia.lastIndexOf('/');
        String nombre = separador < 0
                ? limpia
                : limpia.substring(separador + 1);
        String rutaPadre = separador < 0
                ? "."
                : separador == 0 ? "/" : limpia.substring(0, separador);

        if (nombre.isBlank() || nombre.equals(".") || nombre.equals("..")) {
            throw new IOException("No se puede eliminar la ruta indicada");
        }

        int idPadre = Rutas.resolver(contexto, rutaPadre);
        FCB padre = FCB.leer(contexto.getDisco(), idPadre);
        if (padre.tipo() != FCB.DIRECTORIO) {
            throw new IOException("El elemento padre no es un directorio");
        }
        verificarPermiso(
                padre, permisos.ESCRITURA | permisos.EJECUCION);

        Map<String, Integer> entradas = Directorios.leer(
                contexto.getDisco(), idPadre);
        List<Map.Entry<String, Integer>> coincidencias = new ArrayList<>();
        if (nombre.indexOf('*') >= 0 || nombre.indexOf('?') >= 0) {
            Pattern patron = crearPatron(nombre);
            for (Map.Entry<String, Integer> entrada : entradas.entrySet()) {
                if (patron.matcher(entrada.getKey()).matches()) {
                    coincidencias.add(Map.entry(
                            entrada.getKey(), entrada.getValue()));
                }
            }
            if (coincidencias.isEmpty()) {
                throw new IOException("No hay elementos que coincidan con: " + ruta);
            }
        } else {
            String normalizado = Directorios.normalizarNombre(nombre);
            Integer id = entradas.get(normalizado);
            if (id == null) {
                throw new IOException("No existe el elemento: " + nombre);
            }
            coincidencias.add(Map.entry(normalizado, id));
        }

        for (Map.Entry<String, Integer> coincidencia : coincidencias) {
            recolectarElemento(
                    idPadre,
                    coincidencia.getKey(),
                    coincidencia.getValue(),
                    recursivo,
                    plan,
                    planificados);
        }
    }

    private void recolectarElemento(
            int idPadre,
            String nombre,
            int id,
            boolean recursivo,
            List<Objetivo> plan,
            Set<String> planificados) throws IOException {

        if (id < 4) {
            throw new IOException("No se puede eliminar una estructura protegida");
        }

        /*
         * La clave es el par (directorio, nombre), no el FCB: dos enlaces
         * duros pueden compartir el mismo FCB y ambos deben poder borrarse.
         */
        String clave = idPadre + "\u0000" + nombre;
        if (!planificados.add(clave)) {
            return;
        }

        FCB elemento = FCB.leer(contexto.getDisco(), id);
        if (elemento.tipo() == FCB.DIRECTORIO) {
            if (esDirectorioActualOAncestro(id)) {
                throw new IOException(
                        "No se puede eliminar el directorio actual ni uno de sus padres");
            }

            Map<String, Integer> hijos = Directorios.leer(
                    contexto.getDisco(), id);
            if (!hijos.isEmpty() && !recursivo) {
                throw new IOException("El directorio no está vacío; use rm -R");
            }
            for (Map.Entry<String, Integer> hijo : hijos.entrySet()) {
                FCB directorio = FCB.leer(contexto.getDisco(), id);
                if (!permisos.tienePermiso(
                        directorio,
                        contexto.getUsuarioActual(),
                        contexto.getGrupoActual(),
                        permisos.ESCRITURA | permisos.EJECUCION)) {
                    throw new IOException("Permiso denegado");
                }
                recolectarElemento(
                        id,
                        hijo.getKey(),
                        hijo.getValue(),
                        true,
                        plan,
                        planificados);
            }
        } else if (elemento.tipo() != FCB.ARCHIVO) {
            throw new IOException("No se puede eliminar este tipo de elemento");
        }

        plan.add(new Objetivo(idPadre, nombre, id));
    }

    private boolean esDirectorioActualOAncestro(int objetivo) throws IOException {
        int actual = contexto.getDirectorioActual();
        Set<Integer> visitados = new HashSet<>();
        while (visitados.add(actual)) {
            if (actual == objetivo) {
                return true;
            }
            if (actual == FCB.RAIZ) {
                return false;
            }
            actual = Rutas.buscarPadre(contexto.getDisco(), actual);
        }
        throw new IOException("Ciclo detectado en la ruta actual");
    }

    private static Pattern crearPatron(String nombre) throws IOException {
        String normalizado = Directorios.normalizarNombre(nombre);
        StringBuilder regex = new StringBuilder("^");
        for (int i = 0; i < normalizado.length(); i++) {
            char caracter = normalizado.charAt(i);
            if (caracter == '*') {
                regex.append(".*");
            } else if (caracter == '?') {
                regex.append('.');
            } else {
                regex.append(Pattern.quote(String.valueOf(caracter)));
            }
        }
        return Pattern.compile(regex.append('$').toString());
    }
}
