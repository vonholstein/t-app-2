import * as gcp from "@pulumi/gcp";
import * as pulumi from "@pulumi/pulumi";

interface CloudFunctionsConfig {
  bucket: gcp.storage.Bucket;
  projectId: string;
  region: string;
}

export function createCloudFunctions(config: CloudFunctionsConfig) {
  const { bucket, projectId, region } = config;

  // Create a bucket for Cloud Function source code
  const sourceArchiveBucket = new gcp.storage.Bucket("function-source-bucket", {
    name: `${projectId}-function-source`,
    location: "US",
    uniformBucketLevelAccess: true,
    forceDestroy: true,
  });

  // Common environment variables for all functions
  const commonEnv = {
    FIRESTORE_COLLECTION: "users",
    BUCKET_NAME: bucket.name,
    GCP_PROJECT: projectId,
  };

  // Helper function to create a Cloud Function
  const createFunction = (
    name: string,
    entryPoint: string,
    memory: string = "512M",
    timeout: number = 60
  ) => {
    return new gcp.cloudfunctionsv2.Function(`${name}-function`, {
      name: `userservice-${name}`,
      location: region,
      description: `User Service - ${name}`,
      buildConfig: {
        runtime: "java17",
        entryPoint: entryPoint,
        source: {
          storageSource: {
            bucket: sourceArchiveBucket.name,
            object: "user-service-functions.jar", // Will be uploaded separately
          },
        },
      },
      serviceConfig: {
        maxInstanceCount: 100,
        minInstanceCount: 0,
        availableMemory: memory,
        timeoutSeconds: timeout,
        environmentVariables: commonEnv,
        ingressSettings: "ALLOW_ALL",
        allTrafficOnLatestRevision: true,
      },
    });
  };

  // Create Cloud Functions for each handler
  const createUserFunction = createFunction(
    "create-user",
    "com.userservice.handler.CreateUserHandler"
  );

  const getUserFunction = createFunction(
    "get-user",
    "com.userservice.handler.GetUserHandler"
  );

  const listUsersFunction = createFunction(
    "list-users",
    "com.userservice.handler.ListUsersFunction"
  );

  const deleteUserFunction = createFunction(
    "delete-user",
    "com.userservice.handler.DeleteUserHandler"
  );

  const uploadFileFunction = createFunction(
    "upload-file",
    "com.userservice.handler.UploadFileHandler",
    "1024M",
    120
  );

  // Make functions publicly accessible (API Gateway will handle auth)
  const makePublic = (func: gcp.cloudfunctionsv2.Function, name: string) => {
    return new gcp.cloudfunctionsv2.FunctionIamMember(`${name}-invoker`, {
      project: func.project,
      location: func.location,
      cloudFunction: func.name,
      role: "roles/cloudfunctions.invoker",
      member: "allUsers",
    });
  };

  makePublic(createUserFunction, "create-user");
  makePublic(getUserFunction, "get-user");
  makePublic(listUsersFunction, "list-users");
  makePublic(deleteUserFunction, "delete-user");
  makePublic(uploadFileFunction, "upload-file");

  return {
    sourceArchiveBucket,
    createUserFunction,
    getUserFunction,
    listUsersFunction,
    deleteUserFunction,
    uploadFileFunction,
  };
}
