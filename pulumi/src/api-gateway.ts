import * as gcp from "@pulumi/gcp";
import * as pulumi from "@pulumi/pulumi";

interface CloudFunction {
  serviceConfig: pulumi.Output<{
    uri?: string;
    [key: string]: any;
  }>;
}

interface ApiGatewayConfig {
  projectId: string;
  region: string;
  functions: {
    createUserFunction: CloudFunction;
    getUserFunction: CloudFunction;
    listUsersFunction: CloudFunction;
    deleteUserFunction: CloudFunction;
    uploadFileFunction: CloudFunction;
  };
}

export function createApiGateway(config: ApiGatewayConfig) {
  const { projectId, region, functions } = config;

  // Enable API Gateway API
  const apiGatewayApi = new gcp.projects.Service("apigateway-api", {
    service: "apigateway.googleapis.com",
    project: projectId,
    disableOnDestroy: false,
  });

  const serviceManagementApi = new gcp.projects.Service("servicemanagement-api", {
    service: "servicemanagement.googleapis.com",
    project: projectId,
    disableOnDestroy: false,
  });

  const serviceControlApi = new gcp.projects.Service("servicecontrol-api", {
    service: "servicecontrol.googleapis.com",
    project: projectId,
    disableOnDestroy: false,
  });

  // Create OpenAPI specification for API Gateway
  const openapiSpec = pulumi.all([
    functions.createUserFunction.serviceConfig,
    functions.getUserFunction.serviceConfig,
    functions.listUsersFunction.serviceConfig,
    functions.deleteUserFunction.serviceConfig,
    functions.uploadFileFunction.serviceConfig,
    projectId,
  ]).apply(([createUser, getUser, listUsers, deleteUser, uploadFile, pid]) => {
    return JSON.stringify({
      swagger: "2.0",
      info: {
        title: "User Service API",
        description: "API for User Management Service on GCP",
        version: "1.0.0",
      },
      schemes: ["https"],
      produces: ["application/json"],
      paths: {
        "/users": {
          post: {
            summary: "Create a new user",
            operationId: "createUser",
            "x-google-backend": {
              address: createUser.uri,
              protocol: "h2",
            },
            responses: {
              "201": {
                description: "User created successfully",
              },
            },
          },
          get: {
            summary: "List all users",
            operationId: "listUsers",
            "x-google-backend": {
              address: listUsers.uri,
              protocol: "h2",
            },
            security: [{ firebase: [] }],
            responses: {
              "200": {
                description: "List of users",
              },
            },
          },
        },
        "/users/{userId}": {
          get: {
            summary: "Get user by ID",
            operationId: "getUser",
            parameters: [
              {
                name: "userId",
                in: "path",
                required: true,
                type: "string",
              },
            ],
            "x-google-backend": {
              address: getUser.uri,
              protocol: "h2",
            },
            security: [{ firebase: [] }],
            responses: {
              "200": {
                description: "User details",
              },
            },
          },
          delete: {
            summary: "Delete user",
            operationId: "deleteUser",
            parameters: [
              {
                name: "userId",
                in: "path",
                required: true,
                type: "string",
              },
            ],
            "x-google-backend": {
              address: deleteUser.uri,
              protocol: "h2",
            },
            security: [{ firebase: [] }],
            responses: {
              "200": {
                description: "User deleted",
              },
            },
          },
        },
        "/files/{filename}": {
          put: {
            summary: "Upload file",
            operationId: "uploadFile",
            parameters: [
              {
                name: "filename",
                in: "path",
                required: true,
                type: "string",
              },
            ],
            "x-google-backend": {
              address: uploadFile.uri,
              protocol: "h2",
            },
            security: [{ firebase: [] }],
            responses: {
              "201": {
                description: "File uploaded",
              },
            },
          },
        },
      },
      securityDefinitions: {
        firebase: {
          authorizationUrl: "",
          flow: "implicit",
          type: "oauth2",
          "x-google-issuer": `https://securetoken.google.com/${pid}`,
          "x-google-jwks_uri":
            "https://www.googleapis.com/service_accounts/v1/metadata/x509/securetoken@system.gserviceaccount.com",
          "x-google-audiences": pid,
        },
      },
    });
  });

  // Create API
  const api = new gcp.apigateway.Api(
    "user-service-api",
    {
      apiId: "user-service-api",
      project: projectId,
    },
    { dependsOn: [apiGatewayApi, serviceManagementApi, serviceControlApi] }
  );

  // Create API Config
  const apiConfig = new gcp.apigateway.ApiConfig("user-service-api-config", {
    api: api.apiId,
    apiConfigId: "user-service-api-config",
    project: projectId,
    openapiDocuments: [
      {
        document: {
          path: "spec.json",
          contents: openapiSpec,
        },
      },
    ],
    gatewayConfig: {
      backendConfig: {
        googleServiceAccount: pulumi.interpolate`projects/${projectId}/serviceAccounts/compute@developer.gserviceaccount.com`,
      },
    },
  });

  // Create Gateway
  const gateway = new gcp.apigateway.Gateway("user-service-gateway", {
    apiConfig: apiConfig.id,
    gatewayId: "user-service-gateway",
    region: region,
    project: projectId,
  });

  return {
    api,
    apiConfig,
    gateway,
    gatewayUrl: gateway.defaultHostname,
  };
}
