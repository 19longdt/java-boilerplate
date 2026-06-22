@echo off
REM Start script for on-premise Windows deployment (ADR-0009: fat JAR, no Docker).
REM Place this file alongside the JAR in the application directory.

set APP_JAR=java-boilerplate-1.0.0-SNAPSHOT.jar
if not defined APP_ENV set APP_ENV=prod

set JAVA_OPTS=-XX:+UseG1GC -XX:MaxRAMPercentage=75.0 -XX:MaxGCPauseMillis=200
set SPRING_OPTS=--spring.profiles.active=%APP_ENV% --spring.config.location=file:./application-%APP_ENV%.yml

java %JAVA_OPTS% -jar %APP_JAR% %SPRING_OPTS%
