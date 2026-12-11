#!/bin/sh
cd "$(dirname "$0")"
[ -f SupplyFlow.jar ] || { echo "SupplyFlow.jar not found. Run ./build.sh first."; exit 1; }
exec java -jar SupplyFlow.jar "$@"
