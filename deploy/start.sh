#!/bin/bash
# Start script for on-premise Linux deployment (ADR-0009: fat JAR, no Docker).
# Place this file alongside the JAR in /opt/java-boilerplate/.

APP_JAR="java-boilerplate-1.0.0-SNAPSHOT.jar"
APP_ENV="${APP_ENV:-prod}"

JAVA_OPTS="\
  -XX:+UseG1GC \
  -XX:MaxRAMPercentage=75.0 \
  -XX:MaxGCPauseMillis=200 \
  -XX:StartFlightRecording=filename=app.jfr,maxsize=100m \
  -Xlog:gc*:file=gc.log:time,uptime"

SPRING_OPTS="\
  --spring.profiles.active=${APP_ENV} \
  --spring.config.location=file:./application-${APP_ENV}.yml"

exec java $JAVA_OPTS -jar "$APP_JAR" $SPRING_OPTS
