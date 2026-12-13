@echo off
setlocal
cd /d "%~dp0"
if "%~1"=="" (
 echo Drag your Your Destiny MP3 file onto this script.
 pause
 exit /b 1
)
where ffmpeg >nul 2>&1 || (
 echo Please put ffmpeg.exe next to this script or add it to PATH.
 pause
 exit /b 1
)
set "pack=YourDestiny"
if not exist "%pack%\assets\twoworlds\sounds" mkdir "%pack%\assets\twoworlds\sounds"
ffmpeg -hide_banner -loglevel error -n -i "%~f1" -vn -c:a libvorbis -q:a 5 "%pack%\assets\twoworlds\sounds\destiny.ogg"
if errorlevel 1 (
 echo Conversion failed. If YourDestiny already exists, rename the folder and retry.
 pause
 exit /b 1
)
> "%pack%\pack.mcmeta" echo {"pack":{"pack_format":34,"description":"Your Destiny - Two Worlds"}}
> "%pack%\assets\twoworlds\sounds.json" echo {"destiny":{"replace":true,"sounds":[{"name":"twoworlds:destiny","stream":true}]}}
echo Move the YourDestiny folder to resourcepacks and enable it in Minecraft.
pause
