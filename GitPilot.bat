@echo off
setlocal
set "APP_DIR=%~dp0"
if exist "%APP_DIR%GitPilot.jar" (
    set "JAR=%APP_DIR%GitPilot.jar"
) else (
    set "JAR=%APP_DIR%target\GitPilot.jar"
)
if not exist "%JAR%" (
    echo Arquivo GitPilot.jar nao encontrado. Execute "mvn package" antes de iniciar.
    pause
    exit /b 1
)
java -Xmx1024m -Dfile.encoding=UTF-8 -jar "%JAR%" %*
endlocal
