@echo off
setlocal
cd /d "%~dp0"
if not defined PGPASSFILE if exist ".pgpass" set "PGPASSFILE=%CD%\.pgpass"
call mvn -q compile exec:java
exit /b %errorlevel%
