# Proyecto #3 Sistema de Archivos 

Proyecto académico desarrollado en Java. Implementa un disco virtual como un archivo `.fs` y permite administrarlo desde una terminal con comandos similares a los de un sistema operativo.

## Integrantes

- **Owen Caleb Smith Cerdas** — Carnet **2024083328**.
- **Elder Leon Perez** — Carnet **2023166120**.

## Descripción

El sistema crea o abre una imagen de disco y organiza su contenido en estructuras de bajo nivel. Incluye un MBR con una partición, información de arranque y del volumen, un bitmap para controlar bloques libres y ocupados, una tabla de FCB para los metadatos de archivos y directorios, y un área para sus datos.

Una vez abierto el volumen, el usuario inicia sesión y trabaja desde una terminal interactiva. Los comandos pasan por un contexto que conserva el usuario, grupo y directorio actuales. Para almacenar el contenido de archivos, el sistema usa una estrategia de asignación de bloques configurada al formatear el disco.

## Objetivos alcanzados

- Crear, formatear y abrir discos virtuales `.fs`.
- Representar y validar estructuras del disco, incluyendo MBR, partición, BCB, VCB, bitmap y FCB.
- Crear y administrar archivos y directorios, con operaciones como listar, cambiar de directorio, leer, mover, enlazar y eliminar.
- Gestionar usuarios, grupos, contraseñas, propietarios y permisos.
- Mantener sesiones de usuario y archivos abiertos.
- Implementar estrategias de asignación secuencial, enlazada e indexada mediante una interfaz común.
- Consultar información del sistema de archivos y sus estructuras con comandos de inspección.

## Objetivos no alcanzados o pendientes

- No se configuró un sistema de construcción automatizado como Maven o Gradle; la compilación se realiza directamente con `javac`.
- Se utiliza unicamente una terminal.

## Requisitos

- JDK instalado y disponible desde la terminal (`java` y `javac`).
- PowerShell o una terminal compatible.

Para comprobar la instalación:

```powershell
java -version
javac -version
```

## Compilar

Abre una terminal en la carpeta raíz del proyecto, donde están `Main.java` y `terminal.java`. En PowerShell ejecuta:

```powershell
$sources = Get-ChildItem -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac -encoding UTF-8 -d out $sources
```

Esto compila las clases y coloca los archivos `.class` dentro de la carpeta `out`.

## Ejecutar

Desde la raíz del proyecto:

```powershell
java -cp out Main
```

Al iniciar, el programa permite crear y formatear un disco o abrir uno existente. Para abrir directamente un archivo de disco:

```powershell
java -cp out Main .\mi_disco.fs
```

Al crear un disco, el programa solicita el tamaño, el tamaño de bloque, la estrategia de asignación y la contraseña inicial de `root`. Después de abrir el volumen, solicita iniciar una sesión. La ayuda de comandos se consulta escribiendo:

```text
help
```

Para cerrar el programa:

```text
exit
```

## Comandos disponibles

### Archivos y directorios

`mkdir`, `ls`, `cd`, `pwd`, `touch`, `cat`, `less`, `ln`, `rm`, `mv`, `whereis`, `note`.

### Usuarios, grupos y permisos

`useradd`, `groupadd`, `passwd`, `su`, `whoami`, `chmod`, `chown`, `chgrp`.

### Inspección del sistema de archivos

`infoFS`, `viewMBR`, `viewVCB`, `viewBitmap`, `viewFCB`, `viewFCBs`, `viewFilesOpen`, `viewBlock`, `viewFileBlocks`, `viewUsers`, `viewGroups`.

También están disponibles `clear`, `help` y los comandos de sesión: `sesion nueva`, `sesion listar`, `sesion usar <id>` y `sesion cerrar`.

## Estructura del proyecto

```text
.
├── Main.java
├── terminal.java
├── Almacenamiento/       # Disco virtual y estructuras del sistema de archivos
├── comandos/             # Comandos de terminal, sesiones y formato
├── estrategiasAsignacion/ # Estrategias para almacenar archivos en bloques
└── *.fs                  # Imágenes de disco de prueba
```
