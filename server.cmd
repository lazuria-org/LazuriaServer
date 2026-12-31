@echo off
setlocal
pushd "%~dp0" || exit /b 1
if "%~1"=="playtest" (
  if defined PLAYTEST ("%PLAYTEST%" test) else (playtest test)
) else (
  if defined JAVA_HOME ("%JAVA_HOME%\bin\java.exe" build\Build.java %*) else (java build\Build.java %*)
)
set "result=%errorlevel%"
popd
exit /b %result%
