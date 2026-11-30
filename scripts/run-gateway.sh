#!/bin/sh
set -eu

root=$(CDPATH= cd -- "$(dirname "$0")/.." && pwd)
cd "$root/services/gateway"
SPRING_PROFILES_ACTIVE=local ./mvnw spring-boot:run
