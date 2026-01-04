package com.userservice.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.cloud.functions.HttpFunction;
import com.google.cloud.functions.HttpRequest;
import com.google.cloud.functions.HttpResponse;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import com.userservice.auth.AuthContext;
import com.userservice.auth.AuthorizationUtil;
import com.userservice.auth.UnauthorizedException;
import com.userservice.service.FirebaseAuthService;
import com.userservice.util.ResponseUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

public class DeleteUserHandler implements HttpFunction {
    private static final Logger logger = Logger.getLogger(DeleteUserHandler.class.getName());
    private final Firestore firestore;
    private final ObjectMapper objectMapper;
    private final FirebaseAuthService firebaseAuthService;
    private final String collectionName;

    public DeleteUserHandler() {
        this.firestore = FirestoreOptions.getDefaultInstance().getService();
        this.objectMapper = new ObjectMapper();
        this.firebaseAuthService = new FirebaseAuthService();
        this.collectionName = System.getenv().getOrDefault("FIRESTORE_COLLECTION", "users");
    }

    @Override
    public void service(HttpRequest request, HttpResponse response) throws Exception {
        logger.info("DeleteUserHandler - Request received");

        try {
            // Extract auth context (REQUIRED)
            AuthContext authContext;
            try {
                authContext = AuthorizationUtil.extractAuthContext(request);
                if (authContext == null) {
                    ResponseUtil.unauthorized(response, "Authentication required to delete user");
                    return;
                }
            } catch (UnauthorizedException e) {
                ResponseUtil.unauthorized(response, e.getMessage());
                return;
            }

            // Extract userId from path
            String path = request.getPath();
            String[] pathParts = path.split("/");
            String userId = null;

            // Path should be like /users/{userId}
            for (int i = 0; i < pathParts.length; i++) {
                if ("users".equals(pathParts[i]) && i + 1 < pathParts.length) {
                    userId = pathParts[i + 1];
                    break;
                }
            }

            if (userId == null || userId.trim().isEmpty()) {
                ResponseUtil.badRequest(response, "userId is required in path");
                return;
            }

            // Get user document first
            DocumentSnapshot document = firestore.collection(collectionName)
                .document(userId)
                .get()
                .get();

            if (!document.exists()) {
                ResponseUtil.notFound(response, "User not found");
                return;
            }

            Map<String, Object> data = document.getData();
            String targetUsername = data.get("username").toString();
            String firebaseUid = data.get("firebaseUid").toString();

            // Check authorization
            if (!AuthorizationUtil.canDeleteUser(authContext, targetUsername)) {
                ResponseUtil.forbidden(response, "You are not authorized to delete this user");
                return;
            }

            logger.info("Deleting user: " + userId + " (username: " + targetUsername + ")");

            // Delete from Firebase Auth first
            try {
                firebaseAuthService.deleteUser(firebaseUid);
            } catch (Exception e) {
                logger.warning("Error deleting Firebase user: " + e.getMessage());
                // Continue with Firestore deletion even if Firebase fails
            }

            // Delete from Firestore
            firestore.collection(collectionName)
                .document(userId)
                .delete()
                .get();

            // Prepare response
            Map<String, Object> responseData = new HashMap<>();
            responseData.put("message", "User deleted successfully");
            responseData.put("userId", userId);

            logger.info("User deleted successfully: " + userId);
            ResponseUtil.success(response, responseData);

        } catch (Exception e) {
            logger.severe("Error deleting user: " + e.getMessage());
            e.printStackTrace();
            ResponseUtil.internalServerError(response, "Error deleting user: " + e.getMessage());
        }
    }
}
