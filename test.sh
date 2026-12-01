#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build/tests
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -d build/tests \
  app/src/main/java/org/beamcheck/tv/WifiStartup.java \
  app/src/test/java/org/beamcheck/tv/WifiStartupTest.java
java -cp build/tests org.beamcheck.tv.WifiStartupTest
