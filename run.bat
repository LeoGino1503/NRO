@echo off
setlocal
pushd "%~dp0" || exit /b 1

if exist "dist\Arriety.pending.jar" (
    move /Y "dist\Arriety.pending.jar" "dist\Arriety.jar" >nul
    if errorlevel 1 (
        echo Khong the cap nhat server. Hay dung server dang chay roi mo lai run.bat.
        popd
        exit /b 1
    )
)

if exist "dist\Arriety.jar" (
    java "-Dfile.encoding=UTF-8" -jar "dist\Arriety.jar"
) else if exist ".nro-run\free-bot-classes\com\girlkun\server\ServerManager.class" (
    java "-Dfile.encoding=UTF-8" -cp ".nro-run\free-bot-classes;lib/*" com.girlkun.server.ServerManager
) else (
    echo Khong tim thay ban server da bien dich.
    echo Chay ant jar de tao dist\Arriety.jar.
    popd
    pause
    exit /b 1
)

set "NRO_EXIT_CODE=%ERRORLEVEL%"
popd
if not "%NRO_EXIT_CODE%"=="0" (
    echo Server dung voi ma loi %NRO_EXIT_CODE%.
    pause
)
exit /b %NRO_EXIT_CODE%
