#!/bin/sh
# Requires JDK 17+ (javac + jar)
cd "$(dirname "$0")"
rm -rf build/classes && mkdir -p build/classes
javac --release 17 -encoding UTF-8 -d build/classes $(find src/main/java -name "*.java") || exit 1
cp -r src/main/resources/web build/classes/web
printf 'Main-Class: com.supplyflow.Main\n' > build/manifest.txt
jar cfm SupplyFlow.jar build/manifest.txt -C build/classes . && echo "Built SupplyFlow.jar"
