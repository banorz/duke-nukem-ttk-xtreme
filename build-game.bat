@echo off
rem Make the game from your own disc. Drag your .cue onto this file, or just run it.
set "TOOL=%~dp0recomp\tools\local\setup_game.py"
where py >nul 2>nul
if errorlevel 1 (python "%TOOL%" %*) else (py -3 "%TOOL%" %*)
pause
