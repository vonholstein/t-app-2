# User Management Service - GCP Edition

A serverless user management service built with Pulumi, Cloud Functions (Java 17), Firestore, Firebase Authentication, and Cloud Storage on Google Cloud Platform.

## Architecture

- **Infrastructure**: Pulumi (TypeScript)
- **Compute**: Google Cloud Functions (Java 17)
- **API**: Google Cloud API Gateway
- **Database**: Google Cloud Firestore (Native Mode)
- **Authentication**: Firebase Authentication with JWT tokens
- **Storage**: Google Cloud Storage
- **Build Tool**: Maven

## Features

- Firebase Authentication with JWT tokens
- Role-based authorization (guest, user, superuser, globaladmin)
- Create users with username, password, and role
- Get user details by ID
- List all users with pagination
- Delete users with role-based permissions
- File upload to Cloud Storage
- Username uniqueness enforcement
- CORS enabled for browser access
- Comprehensive error handling

## Authentication & Authorization

### Authentication Method
This service uses **Firebase Authentication** with JWT tokens.

- **Public Endpoint**: `POST /users` (for user registration)
- **Protected Endpoints**: All other endpoints require a valid JWT token in the `Authorization` header

### Authorization Roles

| Role | POST /users | GET /users | GET /users/{id} | DELETE /users/{id} |
|------|-------------|------------|-----------------|---------------------|
| **guest** | Public registration | Read all | Read any | ❌ Cannot delete |
| **user** | Own entry only | Read all | Read any | ❌ Cannot delete |
| **superuser** | Create any | Read all | Read any | ✅ Own entry only |
| **globaladmin** | Create any | Read all | Read any | ✅ Delete any |

### Getting a JWT Token

After registering, authenticate using Firebase Auth REST API or SDK:

```bash
# Using Firebase Auth REST API
curl -X POST "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=YOUR_FIREBASE_API_KEY" \
  -H "Content-Type: application/json" \
  -d '{
    "email": "username@userservice.app",
    "password": "YourPass123!",
    "returnSecureToken": true
  }'
```

Extract the `idToken` from the response and use it in the `Authorization` header:
```
Authorization: Bearer YOUR_JWT_TOKEN
```

## API Endpoints

### 1. Create User (PUBLIC)
**POST** `/users`

**Authentication**: None required (public registration)

Request body:
```json
{
  "username": "john",
  "password": "SecurePass123!",
  "role": "user"
}
```

Valid roles: `guest`, `user`, `superuser`, `globaladmin`

Response (201 Created):
```json
{
  "userId": "550e8400-e29b-41d4-a716-446655440000",
  "username": "john",
  "role": "user",
  "createdAt": 1704067200000,
  "updatedAt": 1704067200000
}
```

### 2. Get User (PROTECTED)
**GET** `/users/{userId}`

**Authentication**: Required - Bearer token

Headers:
```
Authorization: Bearer YOUR_JWT_TOKEN
```

Response (200 OK):
```json
{
  "userId": "550e8400-e29b-41d4-a716-446655440000",
  "username": "john",
  "role": "user",
  "createdAt": 1704067200000,
  "updatedAt": 1704067200000
}
```

### 3. List Users (PROTECTED)
**GET** `/users?limit=20&lastEvaluatedKey={key}`

**Authentication**: Required - Bearer token

Query parameters:
- `limit` (optional): Number of users to return (1-100, default: 20)
- `lastEvaluatedKey` (optional): Pagination token from previous response

Response (200 OK):
```json
{
  "users": [
    {
      "userId": "550e8400-e29b-41d4-a716-446655440000",
      "username": "john",
      "role": "user",
      "createdAt": 1704067200000,
      "updatedAt": 1704067200000
    }
  ],
  "count": 1,
  "lastEvaluatedKey": "550e8400-e29b-41d4-a716-446655440000"
}
```

### 4. Delete User (PROTECTED)
**DELETE** `/users/{userId}`

**Authentication**: Required - Bearer token
**Authorization**: Requires `superuser` (own entry only) or `globaladmin` role

Response (200 OK):
```json
{
  "message": "User deleted successfully",
  "userId": "550e8400-e29b-41d4-a716-446655440000"
}
```

### 5. Upload File (PROTECTED)
**PUT** `/files/{filename}`

**Authentication**: Required - Bearer token

Headers:
```
Authorization: Bearer YOUR_JWT_TOKEN
Content-Type: application/octet-stream
```

Response (201 Created):
```json
{
  "message": "File uploaded successfully",
  "filename": "document.pdf",
  "objectName": "uploads/john/document.pdf",
  "size": 12345,
  "contentType": "application/pdf"
}
```

## Error Responses

All errors follow this format:
```json
{
  "error": "Error message"
}
```

HTTP Status Codes:
- `400` - Bad Request (invalid input)
- `401` - Unauthorized (missing or invalid authentication token)
- `403` - Forbidden (authenticated but insufficient permissions)
- `404` - Not Found (user doesn't exist)
- `409` - Conflict (username already exists)
- `500` - Internal Server Error

## Prerequisites

- Google Cloud Account with billing enabled
- GCP Project created
- Node.js 18+ and npm
- Java 17 (or Java 21)
- Maven 3.8+
- Google Cloud SDK (`gcloud` CLI) installed and configured
- Pulumi CLI installed (`npm install -g @pulumi/pulumi`)

## Project Structure

```
app-2/
├── pulumi/                         # Infrastructure as Code
│   ├── package.json
│   ├── Pulumi.yaml
│   ├── tsconfig.json
│   ├── index.ts                    # Main Pulumi program
│   └── src/
│       ├── firestore.ts
│       ├── firebase-auth.ts
│       ├── cloud-functions.ts
│       ├── api-gateway.ts
│       └── storage.ts
├── functions/                       # Cloud Functions (Java)
│   ├── pom.xml
│   └── src/main/java/com/userservice/
│       ├── handler/                 # Function handlers
│       ├── model/                   # Data models
│       ├── auth/                    # Authentication & authorization
│       ├── service/                 # Services (Firebase Auth)
│       └── util/                    # Utilities
├── scripts/
│   ├── build-functions.sh          # Build Java functions
│   └── deploy.sh                   # Deploy to GCP
└── README.md
```

## Installation and Deployment

### 1. Install Dependencies

Install Node.js dependencies for Pulumi:
```bash
cd pulumi
npm install
cd ..
```

### 2. Configure GCP Project

Authenticate with Google Cloud:
```bash
gcloud auth login
gcloud auth application-default login
```

Set your GCP project:
```bash
gcloud config set project YOUR_PROJECT_ID
```

Configure Pulumi:
```bash
cd pulumi
pulumi login  # Use local or Pulumi Cloud
pulumi stack init dev
pulumi config set gcp:project YOUR_PROJECT_ID
pulumi config set gcp:region us-central1
cd ..
```

### 3. Enable Required GCP APIs

```bash
gcloud services enable \
  cloudfunctions.googleapis.com \
  firestore.googleapis.com \
  firebase.googleapis.com \
  identitytoolkit.googleapis.com \
  storage.googleapis.com \
  apigateway.googleapis.com \
  servicemanagement.googleapis.com \
  servicecontrol.googleapis.com
```

### 4. Build Cloud Functions

Build the Java function JAR:
```bash
./scripts/build-functions.sh
```

Or manually:
```bash
cd functions
mvn clean package
cd ..
```

This creates `functions/target/user-service-functions.jar`.

### 5. Deploy to GCP

Deploy everything with one command:
```bash
./scripts/deploy.sh
```

Or manually:
```bash
# Build functions
./scripts/build-functions.sh

# Build Pulumi infrastructure
cd pulumi
npm run build

# Deploy with Pulumi
pulumi up

cd ..
```

You'll see a preview of resources to be created. Type `yes` to proceed.

After deployment, Pulumi will output important URLs:
```
Outputs:
  apiUrl: "https://gateway-xxxxx.uc.gateway.dev"
  bucketName: "your-project-user-files"
  firebaseProjectId: "your-project-id"
```

## Testing the API

Save the deployment outputs:
```bash
cd pulumi
export API_URL=$(pulumi stack output apiUrl)
export FIREBASE_PROJECT_ID=$(pulumi stack output firebaseProjectId)
cd ..
```

### Step 1: Register a New User (Public)
```bash
curl -X POST https://$API_URL/users \
  -H "Content-Type: application/json" \
  -d '{
    "username": "alice",
    "password": "SecurePass123!",
    "role": "user"
  }'
```

### Step 2: Authenticate and Get JWT Token

Using Firebase Auth REST API:
```bash
# Get your Firebase API Key from Firebase Console
export FIREBASE_API_KEY="your-api-key"

curl -X POST "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=$FIREBASE_API_KEY" \
  -H "Content-Type: application/json" \
  -d '{
    "email": "alice@userservice.app",
    "password": "SecurePass123!",
    "returnSecureToken": true
  }' | jq -r '.idToken'
```

Save the token:
```bash
export JWT_TOKEN="eyJhbGc..."  # Your idToken from above
```

### Step 3: Use Protected Endpoints

Get a user (requires authentication):
```bash
curl https://$API_URL/users/{userId} \
  -H "Authorization: Bearer $JWT_TOKEN"
```

List all users (requires authentication):
```bash
curl https://$API_URL/users \
  -H "Authorization: Bearer $JWT_TOKEN"
```

List with pagination:
```bash
curl "https://$API_URL/users?limit=10" \
  -H "Authorization: Bearer $JWT_TOKEN"
```

Delete a user (requires superuser or globaladmin role):
```bash
curl -X DELETE https://$API_URL/users/{userId} \
  -H "Authorization: Bearer $JWT_TOKEN"
```

Upload a file:
```bash
curl -X PUT https://$API_URL/files/test.txt \
  -H "Authorization: Bearer $JWT_TOKEN" \
  -H "Content-Type: text/plain" \
  --data "Hello, Cloud Storage!"
```

## Development

### Watch Mode

Run Pulumi TypeScript in watch mode:
```bash
cd pulumi
npm run watch
```

### View Stack Outputs

```bash
cd pulumi
pulumi stack output
```

### View Cloud Functions Logs

```bash
gcloud logging read "resource.type=cloud_function" --limit=50
```

### Update After Code Changes

1. Rebuild functions:
```bash
./scripts/build-functions.sh
```

2. Upload new JAR to Cloud Storage:
```bash
cd pulumi
SOURCE_BUCKET=$(pulumi stack output sourceArchiveBucket)
gsutil cp ../functions/target/user-service-functions.jar gs://$SOURCE_BUCKET/user-service-functions.jar
cd ..
```

3. Update Cloud Functions:
```bash
cd pulumi
pulumi up
cd ..
```

## Firestore Schema

**Collection Name**: users

**Document Structure**:
```json
{
  "userId": "string (UUID)",
  "username": "string",
  "role": "string (guest|user|superuser|globaladmin)",
  "firebaseUid": "string (Firebase UID)",
  "email": "string ({username}@userservice.app)",
  "createdAt": "Timestamp",
  "updatedAt": "Timestamp"
}
```

Firestore automatically indexes all fields, so queries on `username` work without manual index creation.

## Cloud Functions

All Cloud Functions use:
- **Runtime**: Java 17
- **Memory**: 512 MB (1024 MB for upload function)
- **Timeout**: 60 seconds (120 for upload)
- **Handler Pattern**: `com.userservice.handler.{HandlerName}`

Functions:
1. **CreateUserHandler** - Create new users
2. **GetUserHandler** - Retrieve user by ID
3. **ListUsersHandler** - List all users with pagination
4. **DeleteUserHandler** - Delete user by ID
5. **UploadFileHandler** - Upload files to Cloud Storage

## Security

- CORS enabled for all origins (customize in Pulumi config)
- API Gateway with Firebase JWT validation
- IAM permissions follow least privilege principle
- Firestore automatic encryption at rest
- Cloud Storage with uniform bucket-level access
- Cloud Functions logging enabled

## Cost Considerations

This service uses GCP services with generous free tiers:
- **Cloud Functions**: First 2M invocations/month free
- **Firestore**: 50K reads, 20K writes, 20K deletes per day free
- **Firebase Auth**: Unlimited users (free)
- **Cloud Storage**: 5 GB storage free
- **API Gateway**: First 2M calls/month free

Estimated cost for low traffic: $0-5/month

## Cleanup

To delete all GCP resources:
```bash
cd pulumi
pulumi destroy
cd ..
```

Note: Firestore database and Firebase Auth configuration may need manual cleanup in the Firebase Console.

## Troubleshooting

### Build Errors

If Maven build fails:
```bash
cd functions
mvn clean install -U
cd ..
```

### Deployment Errors

Check Pulumi version:
```bash
pulumi version
```

View detailed logs:
```bash
cd pulumi
pulumi up --debug
cd ..
```

### Cloud Function Errors

Check logs:
```bash
gcloud logging read "resource.type=cloud_function" \
  --limit=50 \
  --format=json
```

### Firebase Authentication Issues

Verify Firebase is enabled:
```bash
gcloud services list --enabled | grep firebase
```

## Additional Resources

- [Pulumi Documentation](https://www.pulumi.com/docs/)
- [Google Cloud Functions Java Documentation](https://cloud.google.com/functions/docs/concepts/java-runtime)
- [Firestore Documentation](https://cloud.google.com/firestore/docs)
- [Firebase Authentication](https://firebase.google.com/docs/auth)
- [Cloud Storage Documentation](https://cloud.google.com/storage/docs)

## Migration from AWS

This service was migrated from AWS (CDK, Lambda, DynamoDB, Cognito, S3) to GCP. Key mappings:

| AWS | GCP |
|-----|-----|
| AWS CDK | Pulumi |
| Lambda | Cloud Functions |
| DynamoDB | Firestore |
| Cognito | Firebase Auth |
| S3 | Cloud Storage |
| API Gateway | API Gateway |

## License

ISC
