@echo off
echo ========================================
echo    Bitcoin Price Monitor - Tempo Real
echo ========================================
echo.

set JAVAFX_PATH = "your-javafx-path"

REM Verificar se Java está instalado
java -version >nul 2>&1
if %errorlevel% neq 0 (
    echo ERRO: Java não encontrado!
    echo.
    echo Por favor, instale o Java 17 ou superior:
    echo https://www.oracle.com/java/technologies/downloads/
    echo.
    pause
    exit /b 1
)

echo Iniciando Bitcoin Price Monitor...
echo.

REM Executar o aplicativo com módulos JavaFX
java --module-path "%JAVAFX_PATH%" br.com.bitcoingraph.BitcoinGraphApp

if %errorlevel% neq 0 (
    echo.
    echo ERRO: Falha ao executar o aplicativo!
    echo.
    echo Possíveis soluções:
    echo 1. Verifique se o arquivo BitcoinPriceMonitor.jar existe
    echo 2. Execute: mvn package
    echo 3. Verifique se o Java 17+ está instalado
    echo 4. Verifique se o JavaFX está instalado
    echo.
    pause
    exit /b 1
)

echo.
echo Aplicativo encerrado.
pause
