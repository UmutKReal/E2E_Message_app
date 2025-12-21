#!/bin/bash
# Compile first (optional but good practice)
javac -cp "lib/sqlite-jdbc-3.51.1.0.jar" app/src/*.java

# Run Server
java -cp "app/src:lib/sqlite-jdbc-3.51.1.0.jar" Server
