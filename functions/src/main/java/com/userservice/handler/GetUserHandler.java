package com.userservice.handler;

import com.google.cloud.functions.HttpFunction;
import com.google.cloud.functions.HttpRequest;
import com.google.cloud.functions.HttpResponse;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import com.userservice.auth.AuthContext;
import com.userservice.auth.AuthorizationUtil;
import com.userservice.auth.UnauthorizedException;
import com.userservice.model.User;
import com.userservice.util.ResponseUtil;

import java.util.Map;
import java.util.logging.Logger;

public class GetUserHandler implements HttpFunction {
    private static final Logger logger = Logger.getLogger(GetUserHandler.class.getName());
    private final Firestore firestore;
    private final String collectionName;

    public GetUserHandler() {
        this.firestore = FirestoreOptions.getDefaultInstance().getService();
        this.collectionName = System.getenv().getOrDefault("FIRESTORE_COLLECTION", "users");
    }

    @Override
    public void service(HttpRequest request, HttpResponse response) throws Exception {
        logger.info("GetUserHandler - Request received");

        try {
            // Extract auth context (REQUIRED)
            AuthContext authContext;
            try {
                authContext = AuthorizationUtil.extractAuthContext(request);
                if (authContext == null) {
                    ResponseUtil.unauthorized(response, "Authentication required to get user");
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

            // Path should be like /users/{userId} or might have prefix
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

            // Check authorization
            if (!AuthorizationUtil.canReadUser(authContext, userId)) {
                ResponseUtil.forbidden(response, "You are not authorized to read this user");
                return;
            }

            // Get user from Firestore
            DocumentSnapshot document = firestore.collection(collectionName)
                .document(userId)
                .get()
                .get();

            if (!document.exists()) {
                ResponseUtil.notFound(response, "User not found");
                return;
            }

            // Convert Firestore document to User object
            Map<String, Object> data = document.getData();
            User user = new User(
                data.get("userId").toString(),
                data.get("username").toString(),
                data.get("role").toString(),
                ((com.google.cloud.Timestamp) data.get("createdAt")).toDate().getTime(),
                ((com.google.cloud.Timestamp) data.get("updatedAt")).toDate().getTime()
            );

            logger.info("User retrieved successfully: " + userId);
            ResponseUtil.success(response, user);

        } catch (Exception e) {
            logger.severe("Error getting user: " + e.getMessage());
            e.printStackTrace();
            ResponseUtil.internalServerError(response, "Error getting user: " + e.getMessage());
        }
    }
}
