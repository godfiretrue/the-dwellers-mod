Write-Host "=== The Dwellers Mod - Setup ===" -ForegroundColor Cyan
Write-Host ""

$BaseDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$WrapperDir = Join-Path $BaseDir "gradle\wrapper"
$WrapperJar = Join-Path $WrapperDir "gradle-wrapper.jar"

# Download gradle-wrapper.jar
if (-not (Test-Path $WrapperJar)) {
    Write-Host "[1/3] Downloading Gradle wrapper..." -ForegroundColor Yellow
    try {
        # Try primary download source
        $urls = @(
            "https://raw.githubusercontent.com/gradle/gradle/v8.5.0/gradle/wrapper/gradle-wrapper.jar",
            "https://github.com/gradle/gradle/releases/download/v8.5.0/gradle-8.5-wrapper.jar"
        )
        $downloaded = $false
        foreach ($url in $urls) {
            try {
                Invoke-WebRequest -Uri $url -OutFile $WrapperJar -UseBasicParsing
                if ((Get-Item $WrapperJar).Length -gt 50000) {
                    $downloaded = $true
                    Write-Host "  Downloaded from $url" -ForegroundColor Green
                    break
                }
            } catch {
                continue
            }
        }
        if (-not $downloaded) {
            Write-Host "  Failed to download automatically." -ForegroundColor Red
            Write-Host "  Please download the Forge MDK from:" -ForegroundColor Yellow
            Write-Host "  https://files.minecraftforge.net/net/minecraftforge/forge/1.20.1-47.2.0/forge-1.20.1-47.2.0-mdk.zip" -ForegroundColor Yellow
            Write-Host "  Extract 'gradle/wrapper/gradle-wrapper.jar' to: $WrapperJar" -ForegroundColor Yellow
            exit 1
        }
    } catch {
        Write-Host "  Error downloading wrapper: $_" -ForegroundColor Red
        exit 1
    }
} else {
    Write-Host "[1/3] Gradle wrapper already exists" -ForegroundColor Green
}

# Generate gradlew.bat
Write-Host "[2/3] Creating gradlew.bat..." -ForegroundColor Yellow
$gradlewBat = @"
@rem
@rem Copyright 2015 the original author or authors.
@rem
@rem Licensed under the Apache License, Version 2.0 (the "License");
@rem you may not use this file except in compliance with the License.
@rem You may obtain a copy of the License at
@rem
@rem      https://www.apache.org/licenses/LICENSE-2.0
@rem
@rem Unless required by applicable law or agreed to in writing, software
@rem distributed under the License is distributed on an "AS IS" BASIS,
@rem WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
@rem See the License for the specific language governing permissions and
@rem limitations under the License.
@rem

@@if "%%DEBUG%%" == "" @echo off
@rem Set local scope for the variables
setlocal enabledelayedexpansion

set DIRNAME=%%~dp0
if "%%DIRNAME%%" == "" set DIRNAME=.
set APP_BASE_NAME=%%~n0
set APP_HOME=%%DIRNAME%%

@rem Resolve any "." and ".." in APP_HOME to make it shorter.
for %%i in ("%%APP_HOME%%") do set APP_HOME=%%~fi

@rem Add default JVM options here. You can also use JAVA_OPTS and GRADLE_OPTS
set DEFAULT_JVM_OPTS="-Xmx64m" "-Xms64m"

@rem Find java.exe
if defined JAVA_HOME goto findJavaFromJavaHome
set JAVA_EXE=java.exe
%%JAVA_EXE%% -version >NUL 2>&1
if "%%ERRORLEVEL%%" == "0" goto execute
echo.
echo ERROR: JAVA_HOME is not set and no 'java' command could be found.
echo.
echo Please set the JAVA_HOME variable in your environment to match the
echo location of your Java installation.
goto fail

:findJavaFromJavaHome
set JAVA_HOME=%%JAVA_HOME%%:""=""
set JAVA_EXE=%%JAVA_HOME%%/bin/java.exe
if exist "%%JAVA_EXE%%" goto execute
goto fail

:execute
@rem Setup the command line
set CLASSPATH=%%APP_HOME%%\gradle\wrapper\gradle-wrapper.jar

@rem Execute Gradle
%%JAVA_EXE%% %%DEFAULT_JVM_OPTS%% %%JAVA_OPTS%% %%GRADLE_OPTS%% "-Dorg.gradle.appname=%%APP_BASE_NAME%%" -classpath "%%CLASSPATH%%" org.gradle.wrapper.GradleWrapperMain %%*

:end
@rem End local scope for the variables
endlocal
"@
Set-Content -Path (Join-Path $BaseDir "gradlew.bat") -Value $gradlewBat -Encoding ASCII

# Setup Forge
Write-Host "[3/3] Running Gradle setup..." -ForegroundColor Yellow
Set-Location -LiteralPath $BaseDir
& "$env:windir\system32\cmd.exe" /c "gradlew.bat --version"

if ($?) {
    Write-Host ""
    Write-Host "=== Setup complete! ===" -ForegroundColor Green
    Write-Host ""
    Write-Host "Next steps:" -ForegroundColor Cyan
    Write-Host "  1. Place your texture PNGs in: src/main/resources/assets/the_dwellers/textures/entity/" -ForegroundColor White
    Write-Host "  2. Replace geo models in: src/main/resources/assets/the_dwellers/geo/" -ForegroundColor White
    Write-Host "  3. Run: gradlew genEclipseRuns (for Eclipse)" -ForegroundColor White
    Write-Host "     OR: gradlew genIntellijRuns (for IntelliJ IDEA)" -ForegroundColor White
    Write-Host "  4. Run: gradlew build (to build the mod JAR)" -ForegroundColor White
} else {
    Write-Host ""
    Write-Host "Gradle setup might have issues. Run 'gradlew.bat --version' manually." -ForegroundColor Red
    Write-Host "Make sure you have JDK 17+ installed and JAVA_HOME is set." -ForegroundColor Red
}
