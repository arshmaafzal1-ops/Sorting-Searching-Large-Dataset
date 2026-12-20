#!/bin/bash
# Compile and run (Linux / macOS). Run from the project root:  ./run.sh
cd "$(dirname "$0")"
mkdir -p bin
javac -d bin src/*.java || exit 1
java -Xmx2g -cp bin Main "$@"
