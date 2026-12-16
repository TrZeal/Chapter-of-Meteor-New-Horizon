@echo off
set MIN_RAM=4G
set MAX_RAM=10G

java -Xms%MIN_RAM% -Xmx%MAX_RAM% ^
-jar PRTS-neoforge-1.21.1-0.1.0-SNAPSHOT.jar -nogui
pause
