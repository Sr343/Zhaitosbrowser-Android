#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 --release 17 -d "$out" app/src/main/java/com/zhaitos/mobile/Address.java tests/AddressTest.java
java -cp "$out" AddressTest
