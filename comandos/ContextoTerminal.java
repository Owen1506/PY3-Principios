package comandos;

import Almacenamiento.discoVirtual;

public class ContextoTerminal {

    private final discoVirtual disco;

    private int usuarioActual;
    private int grupoActual;
    private int directorioActual;

    public ContextoTerminal(discoVirtual disco,
            int usuario, int grupo, int directorio) {

        this.disco = disco;
        this.usuarioActual = usuario;
        this.grupoActual = grupo;
        this.directorioActual = directorio;
    }

    public discoVirtual getDisco() {
        return disco;
    }

    public int getUsuarioActual() {
        return usuarioActual;
    }

    public int getGrupoActual() {
        return grupoActual;
    }

    public int getDirectorioActual() {
        return directorioActual;
    }

    public void setDirectorioActual(int directorio) {
        this.directorioActual = directorio;
    }
}
