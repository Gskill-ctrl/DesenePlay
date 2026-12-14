@echo off
REM DesenePlay Gradle wrapper bootstrap for Windows
setlocal

set "GRADLE_VERSION=8.5"
set "GRADLE_DIST_DIR=%USERPROFILE%\.gradle\wrapper\dists"
set "GRADLE_HOME=%GRADLE_DIST_DIR%\gradle-%GRADLE_VERSION%"
set "GRADLE_ZIP=%GRADLE_DIST_DIR%\gradle-%GRADLE_VERSION%-bin.zip"

REM The distribution zip unpacks to dists\gradle-8.5\ — not dists\gradle-8.5-bin\.
if not exist "%GRADLE_HOME%\bin\gradle.bat" (
    echo Downloading Gradle %GRADLE_VERSION%...
    if not exist "%GRADLE_DIST_DIR%" mkdir "%GRADLE_DIST_DIR%"
    powershell -NoProfile -Command "$ErrorActionPreference = 'Stop'; Invoke-WebRequest -Uri 'https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip' -OutFile '%GRADLE_ZIP%'; Expand-Archive -Path '%GRADLE_ZIP%' -DestinationPath '%GRADLE_DIST_DIR%' -Force"
    if errorlevel 1 (
        echo Failed to download or extract Gradle %GRADLE_VERSION%. 1>&2
        exit /b 1
    )
    del "%GRADLE_ZIP%" >nul 2>&1
)

if not exist "%GRADLE_HOME%\bin\gradle.bat" (
    echo Gradle %GRADLE_VERSION% was not found at "%GRADLE_HOME%\bin\gradle.bat". 1>&2
    exit /b 1
)

call "%GRADLE_HOME%\bin\gradle.bat" %*
exit /b %ERRORLEVEL%
