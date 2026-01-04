package com.userservice.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.cloud.functions.HttpFunction;
import com.google.cloud.functions.HttpRequest;
import com.google.cloud.functions.HttpResponse;
import com.google.cloud.firestore.*;
import com.google.firebase.auth.UserRecord;
import com.userservice.auth.AuthContext;
import com.userservice.auth.AuthorizationUtil;
import com.userservice.auth.UnauthorizedException;
import com.userservice.model.CreateUserRequest;
import com.userservice.model.User;
import com.userservice.service.FirebaseAuthService;
import com.userservice.util.ResponseUtil;

import java.io.BufferedReader;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class CreateUserHandler implements HttpFunction {
    private static final Logger logger = Logger.getLogger(CreateUserHandler.class.getName());
    private final Firestore firestore;
    private final ObjectMapper objectMapper;
    private final FirebaseAuthService firebaseAuthService;
    private final String collectionName;

    public CreateUserHandler() {
        this.firestore = FirestoreOptions.getDefaultInstance().getService();
        this.objectMapper = new ObjectMapper();
        this.firebaseAuthService = new FirebaseAuthService();
        this.collectionName = System.getenv().getOrDefault("FIRESTORE_COLLECTION", "users");
    }

    @Override
    public void service(HttpRequest request, HttpResponse response) throws Exception {
        logger.info("CreateUserHandler - Request received");

        try {
            // Extract auth context (optional - endpoint is public for registration)
            AuthContext authContext = null;
            try {
                authContext = AuthorizationUtil.extractAuthContext(request);
            } catch (UnauthorizedException e) {
                ResponseUtil.unauthorized(response, e.getMessage());
                return;
            }

            // Check if user is allowed to create users
            if (!AuthorizationUtil.canCreateUser(authContext)) {
                ResponseUtil.forbidden(response, "You are not authorized to create users");
                return;
            }

            // Parse request body
            BufferedReader reader = request.getReader();
            String body = reader.lines().collect(Collectors.joining(System.lineSeparator()));

            if (body == null || body.trim().isEmpty()) {
                ResponseUtil.badRequest(response, "Request body is required");
                return;
            }

            CreateUserRequest req = objectMapper.readValue(body, CreateUserRequest.class);

            // Validate input
            try {
                req.validate();
            } catch (IllegalArgumentException e) {
                ResponseUtil.badRequest(response, e.getMessage());
                return;
            }

            // Check if authenticated user can create this specific username
            if (!AuthorizationUtil.canCreateUsername(authContext, req.getUsername())) {
                ResponseUtil.forbidden(response, "You can only create your own user entry");
                return;
            }

            // Check if username already exists in Firestore
            if (usernameExists(req.getUsername())) {
                ResponseUtil.conflict(response, "Username '" + req.getUsername() + "' already exists");
                return;
            }

            logger.info("Creating Firebase user: " + req.getUsername());

            // Create Firebase user FIRST
            UserRecord firebaseUser;
            try {
                firebaseUser = firebaseAuthService.createUser(req.getUsername(), req.getRole(), req.getPassword());
            } catch (Exception e) {
                logger.severe("Error creating Firebase user: " + e.getMessage());
                ResponseUtil.internalServerError(response, "Error creating authentication: " + e.getMessage());
                return;
            }

            // Generate UUID for userId
            String userId = UUID.randomUUID().toString();
            long currentTime = System.currentTimeMillis();

            // Create user document in Firestore
            Map<String, Object> userData = new HashMap<>();
            userData.put("userId", userId);
            userData.put("username", req.getUsername());
            userData.put("role", req.getRole());
            userData.put("firebaseUid", firebaseUser.getUid());
            userData.put("email", firebaseUser.getEmail());
            userData.put("createdAt", FieldValue.serverTimestamp());
            userData.put("updatedAt", FieldValue.serverTimestamp());

            try {
                // Put document in Firestore
                firestore.collection(collectionName)
                    .document(userId)
                    .set(userData)
                    .get(); // Wait for completion

            } catch (Exception e) {
                // Rollback: Delete Firebase user if Firestore creation fails
                logger.severe("Firestore creation failed, rolling back Firebase user: " + e.getMessage());
                try {
                    firebaseAuthService.deleteUser(firebaseUser.getUid());
                } catch (Exception rollbackEx) {
                    logger.severe("Error rolling back Firebase user: " + rollbackEx.getMessage());
                }
                throw new RuntimeException("Error creating user in database: " + e.getMessage());
            }

            // Create response (without password)
            User user = new User(userId, req.getUsername(), req.getRole(), currentTime, currentTime);

            logger.info("User created successfully: " + userId);
            ResponseUtil.created(response, user);

        } catch (Exception e) {
            logger.severe("Error creating user: " + e.getMessage());
            e.printStackTrace();
            ResponseUtil.internalServerError(response, "Error creating user: " + e.getMessage());
        }
    }

    private boolean usernameExists(String username) {
        try {
            QuerySnapshot querySnapshot = firestore.collection(collectionName)
                .whereEqualTo("username", username)
                .limit(1)
                .get()
                .get();

            return !querySnapshot.isEmpty();
        } catch (Exception e) {
            throw new RuntimeException("Error checking username uniqueness: " + e.getMessage(), e);
        }
    }
}
