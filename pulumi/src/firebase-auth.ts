import * as gcp from "@pulumi/gcp";
import * as pulumi from "@pulumi/pulumi";

export function createFirebaseAuth(projectId: string) {
  // Enable Firebase Authentication API (Identity Toolkit)
  const identityApi = new gcp.projects.Service("identity-toolkit-api", {
    service: "identitytoolkit.googleapis.com",
    project: projectId,
    disableOnDestroy: false,
  });

  // Enable Firebase Management API
  const firebaseApi = new gcp.projects.Service("firebase-api", {
    service: "firebase.googleapis.com",
    project: projectId,
    disableOnDestroy: false,
  });

  // Return Firebase configuration
  return {
    projectId: projectId,
    authDomain: pulumi.interpolate`${projectId}.firebaseapp.com`,
    apisDependencies: [identityApi, firebaseApi],
  };
}
