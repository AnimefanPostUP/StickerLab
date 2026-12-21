@echo off
rem FX Tester: pick the anim/ext files in a dialog, then build and run the previewer (Windows).
set "JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot"
call "%~dp0gradlew.bat" :fxtester:run --console=plain %*
