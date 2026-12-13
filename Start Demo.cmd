@echo off
setlocal
cd /d "%~dp0"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "PATH=%JAVA_HOME%\bin;%PATH%"
where java >nul 2>&1
if errorlevel 1 if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" set "PATH=%ProgramFiles%\Android\Android Studio\jbr\bin;%PATH%"

where java >nul 2>&1
if errorlevel 1 (
    echo Install JDK 17 or newer, or set JAVA_HOME to the JDK used by Android Studio.
    pause
    exit /b 1
)
where npx.cmd >nul 2>&1
if errorlevel 1 (
    echo Install Node.js 20 or newer with npm to start the Campus Taxi demo.
    pause
    exit /b 1
)

if /i "%~1"=="--manual" (
    call npx.cmd --yes firebase-tools@14.27.0 emulators:start --project demo-campustaxi --only auth,database
) else (
    call npx.cmd --yes firebase-tools@14.27.0 emulators:exec --project demo-campustaxi --only auth,database "node tools/demo-dispatch.mjs"
)
set "demoExit=%ERRORLEVEL%"
if not "%demoExit%"=="0" pause
exit /b %demoExit%
