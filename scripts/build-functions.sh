#!/bin/bash

# Build Cloud Functions for User Service
# This script compiles the Java code and creates a JAR file

set -e  # Exit on error

echo "========================================="
echo "Building User Service Cloud Functions"
echo "========================================="

# Navigate to functions directory
cd functions

# Clean and build with Maven
echo "Running Maven build..."
mvn clean package

# Check if JAR was created
if [ -f "target/user-service-functions.jar" ]; then
    echo "✓ Build successful!"
    echo "JAR location: functions/target/user-service-functions.jar"
    echo "Size: $(du -h target/user-service-functions.jar | cut -f1)"
else
    echo "✗ Build failed - JAR not found"
    exit 1
fi

cd ..

echo "========================================="
echo "Build complete!"
echo "========================================="
