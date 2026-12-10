Portable Java runtime for offline presentations.

If runtime\bin\java.exe exists, run-presentation.bat uses it before JAVA_HOME,
PATH and common installs. Put the JRE contents directly in this folder, so the
path is runtime\bin\java.exe. A subfolder such as runtime\jdk8u...\bin is not
detected.

This folder is excluded from git except for this note, because a JRE is about
100 MB. After staging it, copy the whole presentation folder to the USB.
