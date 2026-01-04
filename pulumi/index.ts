import * as pulumi from "@pulumi/pulumi";
import * as gcp from "@pulumi/gcp";
import { createFirestore } from "./src/firestore";
import { createFirebaseAuth } from "./src/firebase-auth";
import { createStorageBucket } from "./src/storage";
import { createCloudFunctions } from "./src/cloud-functions";
import { createApiGateway } from "./src/api-gateway";

// Get configuration
const config = new pulumi.Config();
const gcpConfig = new pulumi.Config("gcp");
const projectId = gcpConfig.require("project");
const region = gcpConfig.get("region") || "us-central1";

// Create Firestore database
const firestore = createFirestore(projectId);

// Setup Firebase Authentication
const firebaseAuth = createFirebaseAuth(projectId);

// Create Cloud Storage bucket
const bucket = createStorageBucket(projectId);

// Create Cloud Functions
const functions = createCloudFunctions({
  bucket,
  projectId,
  region,
});

// Create API Gateway
const apiGateway = createApiGateway({
  projectId,
  region,
  functions: {
    createUserFunction: functions.createUserFunction,
    getUserFunction: functions.getUserFunction,
    listUsersFunction: functions.listUsersFunction,
    deleteUserFunction: functions.deleteUserFunction,
    uploadFileFunction: functions.uploadFileFunction,
  },
});

// Export important values
export const apiUrl = apiGateway.gatewayUrl;
export const bucketName = bucket.name;
export const firestoreDatabase = firestore.database.name;
export const sourceArchiveBucket = functions.sourceArchiveBucket.name;
export const createUserFunctionUrl = functions.createUserFunction.serviceConfig.apply(
  (config) => config.uri
);
export const getUserFunctionUrl = functions.getUserFunction.serviceConfig.apply(
  (config) => config.uri
);
export const listUsersFunctionUrl = functions.listUsersFunction.serviceConfig.apply(
  (config) => config.uri
);
export const deleteUserFunctionUrl = functions.deleteUserFunction.serviceConfig.apply(
  (config) => config.uri
);
export const uploadFileFunctionUrl = functions.uploadFileFunction.serviceConfig.apply(
  (config) => config.uri
);
export const firebaseProjectId = firebaseAuth.projectId;
export const firebaseAuthDomain = firebaseAuth.authDomain;
