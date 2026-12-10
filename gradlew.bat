@echo off
setlocal
set "APP_HOME=%~dp0"
if exist "%APP_HOME%.gradle\jdk-home.txt" set /p JAVA_HOME=<"%APP_HOME%.gradle\jdk-home.txt"
if not defined JAVA_HOME (
  echo Run PREPARE-WINDOWS.cmd first to select Java 21.
  exit /b 1
)
set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
if not exist "%JAVA_EXE%" (
  echo Java executable not found. Run PREPARE-WINDOWS.cmd again.
  exit /b 1
)
if not exist "%APP_HOME%gradle\wrapper\gradle-wrapper.jar" (
  powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%APP_HOME%setup-gradle.ps1"
  if errorlevel 1 exit /b 1
)
"%JAVA_EXE%" -Dorg.gradle.appname=gradlew -classpath "%APP_HOME%gradle\wrapper\gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain %*
exit /b %ERRORLEVEL%
