@echo off
echo ========================================
echo Bitcoin Price Monitor - JavaFX Desktop
echo ========================================
echo.

echo Compilando o projeto...
call .\mvnw clean compile

if %ERRORLEVEL% neq 0 (
    echo Erro na compilacao. Verifique se o Maven esta instalado.
    pause
    exit /b 1
)

echo.
echo Iniciando aplicacao Bitcoin Price Monitor...
echo NOTA: Apenas UMA janela sera aberta com coleta de dados integrada.
echo.
call .\mvnw javafx:run

echo.
echo ========================================
echo Aplicacao finalizada!
echo ========================================
echo.
echo Os dados foram salvos em:
echo - btc_brl_data.json (Bitcoin em Reais)
echo - btc_usd_data.json (Bitcoin em Dolar)
echo.
echo Pressione qualquer tecla para fechar...
pause > nul
