#!/bin/bash

# Deploy User Service to Google Cloud Platform
# This script builds the functions and deploys infrastructure with Pulumi

set -e  # Exit on error

echo "========================================="
echo "Deploying User Service to GCP"
echo "========================================="

# Step 1: Build Java functions
echo ""
echo "Step 1: Building Cloud Functions..."
./scripts/build-functions.sh

# Step 2: Upload JAR to Cloud Storage (for Cloud Functions source)
echo ""
echo "Step 2: Uploading function JAR to Cloud Storage..."

# Get values from Pulumi
cd pulumi
SOURCE_BUCKET=$(pulumi stack output sourceArchiveBucket 2>/dev/null || echo "")

if [ -z "$SOURCE_BUCKET" ]; then
    echo "Warning: Source bucket not found. Will be created during deployment."
else
    echo "Uploading to bucket: $SOURCE_BUCKET"
    gsutil cp ../functions/target/user-service-functions.jar gs://$SOURCE_BUCKET/user-service-functions.jar
fi

# Step 3: Deploy infrastructure
echo ""
echo "Step 3: Deploying infrastructure with Pulumi..."
npm run build
pulumi up

cd ..

echo ""
echo "========================================="
echo "Deployment complete!"
echo "========================================="
echo ""
echo "Get your API URL with: cd pulumi && pulumi stack output apiUrl"
