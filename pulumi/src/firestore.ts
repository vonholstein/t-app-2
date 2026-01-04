import * as gcp from "@pulumi/gcp";
import * as pulumi from "@pulumi/pulumi";

export function createFirestore(projectId: string) {
  // Enable Firestore API
  const firestoreApi = new gcp.projects.Service("firestore-api", {
    service: "firestore.googleapis.com",
    project: projectId,
    disableOnDestroy: false,
  });

  // Create Firestore database in Native mode
  const database = new gcp.firestore.Database("users-database", {
    project: projectId,
    name: "(default)",
    locationId: "nam5", // North America multi-region
    type: "FIRESTORE_NATIVE",
    concurrencyMode: "OPTIMISTIC",
    appEngineIntegrationMode: "DISABLED",
    pointInTimeRecoveryEnablement: "POINT_IN_TIME_RECOVERY_ENABLED",
  }, { dependsOn: [firestoreApi] });

  return {
    database,
    collectionName: "users",
  };
}
