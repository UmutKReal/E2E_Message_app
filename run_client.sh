#!/bin/bash
# Compile first (optional)
javac -cp "lib/sqlite-jdbc-3.51.1.0.jar" app/src/*.java

# Run Client
java -cp "app/src:lib/sqlite-jdbc-3.51.1.0.jar" Client
