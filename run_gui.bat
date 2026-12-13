@echo off
chcp 65001 >nul
set "JDK21=%USERPROFILE%\.jdks\jdk-21.0.13.1+2\bin\java.exe"
if exist "%JDK21%" (
    "%JDK21%" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -jar "%~dp0build\libs\MagicRepair-1.0.0-all.jar" %*
) else (
    java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -jar "%~dp0build\libs\MagicRepair-1.0.0-all.jar" %*
)
