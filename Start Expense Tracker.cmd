@echo off
setlocal EnableExtensions DisableDelayedExpansion
title Student Expense Tracker

rem Keep expenses.db beside the project, even when launched from another folder.
pushd "%~dp0" || exit /b 1

set "trackerSampleData="
if "%~1"=="--sample-data" set "trackerSampleData=yes"
if not "%~1"=="" if not defined trackerSampleData goto badArguments
if not "%~2"=="" goto badArguments

rem Prefer the configured JDK; also recognize IntelliJ's downloaded JDKs.
set "trackerConfiguredJdk=%JAVA_HOME%"
set "JAVA_HOME="
call :tryJdk "%trackerConfiguredJdk%"
if defined JAVA_HOME goto launch
for %%J in (java.exe) do if not "%%~$PATH:J"=="" call :tryJavaOnPath "%%~$PATH:J"
if defined JAVA_HOME goto launch
for /d %%J in ("%USERPROFILE%\.jdks\*") do if not defined JAVA_HOME call :tryJdk "%%~fJ"
if defined JAVA_HOME goto launch
for /d %%J in ("%ProgramFiles%\Java\*" "%ProgramFiles%\Eclipse Adoptium\*") do if not defined JAVA_HOME call :tryJdk "%%~fJ"
if defined JAVA_HOME goto launch

echo A JDK version 17 or later is required to run Expense Tracker.
echo Install one and set JAVA_HOME to its folder, then run this launcher again.
echo JAVA_HOME must point to the JDK folder, not its bin folder.
goto failed

:launch
echo Starting Student Expense Tracker in its own window...
echo The first run may download Maven and project dependencies.
echo Close the app's window or choose Exit to finish.
echo.
if defined trackerSampleData (
    call "%~dp0mvnw.cmd" -B javafx:run "-Djavafx.args=--sample-data"
) else (
    call "%~dp0mvnw.cmd" -B javafx:run
)
if errorlevel 1 goto failed
popd
exit /b 0

:badArguments
echo Usage: "Start Expense Tracker.cmd" [--sample-data]
echo Sample data is added only when the database has no categories or expenses.
goto failed

:failed
echo.
echo Expense Tracker could not start. Review the message above and README.md.
echo Press any key to close this launcher.
pause >nul
popd
exit /b 1

:tryJavaOnPath
for %%J in ("%~dp1..") do call :tryJdk "%%~fJ"
exit /b

:tryJdk
if "%~1"=="" exit /b
if not exist "%~1\bin\java.exe" exit /b
if not exist "%~1\bin\javac.exe" exit /b
if not exist "%~1\release" exit /b
setlocal
set "trackerJavaVersion="
for /f "usebackq tokens=1,* delims==" %%A in ("%~1\release") do if "%%A"=="JAVA_VERSION" set "trackerJavaVersion=%%~B"
if not defined trackerJavaVersion (
    endlocal
    exit /b
)
for /f "tokens=1 delims=." %%V in ("%trackerJavaVersion%") do set "trackerJavaMajor=%%V"
for /f "delims=0123456789" %%V in ("%trackerJavaMajor%") do (
    endlocal
    exit /b
)
if %trackerJavaMajor% LSS 17 (
    endlocal
    exit /b
)
endlocal & set "JAVA_HOME=%~f1"
exit /b
