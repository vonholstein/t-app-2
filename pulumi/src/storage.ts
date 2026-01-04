import * as gcp from "@pulumi/gcp";
import * as pulumi from "@pulumi/pulumi";

export function createStorageBucket(projectId: string) {
  // Create Cloud Storage bucket for file uploads
  const bucket = new gcp.storage.Bucket("user-files-bucket", {
    name: `${projectId}-user-files`,
    location: "US",
    uniformBucketLevelAccess: true,
    versioning: {
      enabled: false,
    },
    publicAccessPrevention: "enforced",
    forceDestroy: true, // Allow deletion even if bucket contains objects
  });

  return bucket;
}
