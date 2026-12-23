#!/bin/bash
# Starts Spring Boot and nginx; if either one stops, the container stops so the platform restarts it.
set -e
mkdir -p /tmp/ckd
java -XX:MaxRAMPercentage=60 -jar /app/app.jar &
nginx -c /app/nginx.conf -g 'daemon off;' &
wait -n
exit $?
