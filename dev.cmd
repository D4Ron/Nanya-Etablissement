@echo off
rem Starts the server in development mode (H2 in memory, demo data) on PORT (default 8080).
rem Clears a machine-wide SPRING_DATASOURCE_URL so the dev database is used.
set SPRING_DATASOURCE_URL=
set SPRING_DATASOURCE_USERNAME=
set SPRING_DATASOURCE_PASSWORD=
cd /d "%~dp0"
call "%~dp0mvnw.cmd" -q spring-boot:run
