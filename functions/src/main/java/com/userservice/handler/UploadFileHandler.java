package com.userservice.handler;

import com.google.cloud.functions.HttpFunction;
import com.google.cloud.functions.HttpRequest;
import com.google.cloud.functions.HttpResponse;
import com.google.cloud.storage.*;
import com.userservice.auth.AuthContext;
import com.userservice.auth.AuthorizationUtil;
import com.userservice.auth.UnauthorizedException;
import com.userservice.util.ResponseUtil;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

public class UploadFileHandler implements HttpFunction {
    private static final Logger logger = Logger.getLogger(UploadFileHandler.class.getName());
    private final Storage storage;
    private final String bucketName;

    // Maximum file size: 10MB (API Gateway limit)
    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024;

    public UploadFileHandler() {
        this.storage = StorageOptions.getDefaultInstance().getService();
        this.bucketName = System.getenv("BUCKET_NAME");
    }

    @Override
    public void service(HttpRequest request, HttpResponse response) throws Exception {
        logger.info("UploadFileHandler - Request received");

        try {
            // AUTHENTICATION: Extract auth context (REQUIRED)
            AuthContext authContext;
            try {
                authContext = AuthorizationUtil.extractAuthContext(request);
                if (authContext == null) {
                    ResponseUtil.unauthorized(response, "Authentication required to upload files");
                    return;
                }
            } catch (UnauthorizedException e) {
                ResponseUtil.unauthorized(response, e.getMessage());
                return;
            }

            // AUTHORIZATION: Check if user can upload files
            if (!canUploadFile(authContext)) {
                ResponseUtil.forbidden(response, "You are not authorized to upload files");
                return;
            }

            // EXTRACT FILENAME from path
            String path = request.getPath();
            String[] pathParts = path.split("/");
            String filename = null;

            // Path should be like /files/{filename}
            for (int i = 0; i < pathParts.length; i++) {
                if ("files".equals(pathParts[i]) && i + 1 < pathParts.length) {
                    filename = pathParts[i + 1];
                    break;
                }
            }

            if (filename == null || filename.trim().isEmpty()) {
                ResponseUtil.badRequest(response, "filename is required in path");
                return;
            }

            // VALIDATE FILENAME (security: prevent path traversal)
            if (!isValidFilename(filename)) {
                ResponseUtil.badRequest(response, "Invalid filename. Filename cannot contain path separators or special characters");
                return;
            }

            // GET REQUEST BODY
            InputStream inputStream = request.getInputStream();
            byte[] fileBytes = inputStream.readAllBytes();

            if (fileBytes.length == 0) {
                ResponseUtil.badRequest(response, "File is empty");
                return;
            }

            // VALIDATE FILE SIZE
            if (fileBytes.length > MAX_FILE_SIZE) {
                ResponseUtil.badRequest(response,
                    String.format("File size exceeds maximum limit of %d MB", MAX_FILE_SIZE / (1024 * 1024))
                );
                return;
            }

            // EXTRACT CONTENT-TYPE from headers
            String contentType = request.getContentType().orElse("application/octet-stream");

            // CONSTRUCT OBJECT NAME (using username as prefix for organization)
            String objectName = constructObjectName(authContext.getUsername(), filename);

            logger.info(String.format(
                "Uploading file: %s (size: %d bytes, content-type: %s) to object: %s",
                filename, fileBytes.length, contentType, objectName
            ));

            // UPLOAD TO CLOUD STORAGE
            try {
                BlobId blobId = BlobId.of(bucketName, objectName);

                Map<String, String> metadata = new HashMap<>();
                metadata.put("uploaded-by", authContext.getUsername());
                metadata.put("user-role", authContext.getRole().toString());
                metadata.put("original-filename", filename);

                BlobInfo blobInfo = BlobInfo.newBuilder(blobId)
                    .setContentType(contentType)
                    .setMetadata(metadata)
                    .build();

                storage.create(blobInfo, fileBytes);

                logger.info("File uploaded successfully to Cloud Storage: " + objectName);

                // RETURN SUCCESS RESPONSE
                Map<String, Object> responseData = new HashMap<>();
                responseData.put("message", "File uploaded successfully");
                responseData.put("filename", filename);
                responseData.put("objectName", objectName);
                responseData.put("size", fileBytes.length);
                responseData.put("contentType", contentType);

                ResponseUtil.created(response, responseData);

            } catch (StorageException e) {
                logger.severe("Cloud Storage upload error: " + e.getMessage());
                ResponseUtil.internalServerError(response, "Failed to upload file to storage: " + e.getMessage());
            }

        } catch (Exception e) {
            logger.severe("Unexpected error: " + e.getMessage());
            e.printStackTrace();
            ResponseUtil.internalServerError(response, "Error uploading file: " + e.getMessage());
        }
    }

    /**
     * Check if user can upload files
     * Authorization rules:
     * - guest: Cannot upload
     * - user: Can upload
     * - superuser: Can upload
     * - globaladmin: Can upload
     */
    private boolean canUploadFile(AuthContext authContext) {
        if (authContext == null) {
            return false;
        }
        // All authenticated users except guests can upload
        return !authContext.isGuest();
    }

    /**
     * Validate filename to prevent path traversal and other security issues
     */
    private boolean isValidFilename(String filename) {
        if (filename == null || filename.isEmpty()) {
            return false;
        }

        // Reject path traversal attempts
        if (filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            return false;
        }

        // Reject control characters
        if (filename.matches(".*[\\x00-\\x1F\\x7F].*")) {
            return false;
        }

        // Length check
        if (filename.length() > 255) {
            return false;
        }

        return true;
    }

    /**
     * Construct object name with username prefix for organization
     * Pattern: uploads/{username}/{filename}
     */
    private String constructObjectName(String username, String filename) {
        return String.format("uploads/%s/%s", username, filename);
    }
}
