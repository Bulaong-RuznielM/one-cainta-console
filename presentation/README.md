# Presentation Launcher

This folder is the classroom kit for One Cainta Console. Copy the whole folder
to the presentation PC, not just the `.bat` file.

## Run

Double-click `run-presentation.bat`.

The launcher looks for Java in this order:

1. `runtime\bin\java.exe` — a portable JRE you copy here
2. `jre\bin\java.exe` or `jdk\bin\java.exe`
3. `JAVA_HOME`
4. `java.exe` on `PATH` (the Windows Store alias is ignored)
5. Common Java, Adoptium, Microsoft, Zulu and Corretto folders

## If Java is missing

The launcher offers to download a temporary Temurin JRE 8 into `%TEMP%`.
That needs internet and takes about a minute. It does not install anything
system-wide and does not need administrator rights.

For an offline classroom, copy a portable JRE into `runtime` before class so
`runtime\bin\java.exe` exists. The launcher uses that first.

## Files

- `run-presentation.bat` — launcher
- `OneCaintaConsole.jar` — compiled program, Java 8 target
- `runtime\` — optional portable JRE
- `README.md` — this file

The jar is built from the current `OneCaintaConsole.java`. Rebuild it after
code changes.
