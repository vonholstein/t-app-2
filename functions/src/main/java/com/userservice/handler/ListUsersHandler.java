package com.userservice.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.cloud.functions.HttpFunction;
import com.google.cloud.functions.HttpRequest;
import com.google.cloud.functions.HttpResponse;
import com.google.cloud.firestore.*;
import com.userservice.auth.AuthContext;
import com.userservice.auth.AuthorizationUtil;
import com.userservice.auth.UnauthorizedException;
import com.userservice.model.User;
import com.userservice.util.ResponseUtil;

import java.util.*;
import java.util.logging.Logger;

public class ListUsersHandler implements HttpFunction {
    private static final Logger logger = Logger.getLogger(ListUsersHandler.class.getName());
    private final Firestore firestore;
    private final ObjectMapper objectMapper;
    private final String collectionName;

    public ListUsersHandler() {
        this.firestore = FirestoreOptions.getDefaultInstance().getService();
        this.objectMapper = new ObjectMapper();
        this.collectionName = System.getenv().getOrDefault("FIRESTORE_COLLECTION", "users");
    }

    @Override
    public void service(HttpRequest request, HttpResponse response) throws Exception {
        logger.info("ListUsersHandler - Request received");

        try {
            // Extract auth context (REQUIRED)
            AuthContext authContext;
            try {
                authContext = AuthorizationUtil.extractAuthContext(request);
                if (authContext == null) {
                    ResponseUtil.unauthorized(response, "Authentication required to list users");
                    return;
                }
            } catch (UnauthorizedException e) {
                ResponseUtil.unauthorized(response, e.getMessage());
                return;
            }

            // Check authorization
            if (!AuthorizationUtil.canReadUsers(authContext)) {
                ResponseUtil.forbidden(response, "You are not authorized to list users");
                return;
            }

            // Parse query parameters
            Optional<String> limitParam = request.getFirstQueryParameter("limit");
            Optional<String> lastDocumentIdParam = request.getFirstQueryParameter("lastEvaluatedKey");

            int limit = 20; // Default
            if (limitParam.isPresent()) {
                try {
                    limit = Integer.parseInt(limitParam.get());
                    if (limit < 1 || limit > 100) {
                        ResponseUtil.badRequest(response, "Limit must be between 1 and 100");
                        return;
                    }
                } catch (NumberFormatException e) {
                    ResponseUtil.badRequest(response, "Invalid limit parameter");
                    return;
                }
            }

            // Build Firestore query
            CollectionReference usersRef = firestore.collection(collectionName);
            Query query = usersRef.orderBy("createdAt").limit(limit);

            // Handle pagination
            if (lastDocumentIdParam.isPresent() && !lastDocumentIdParam.get().isEmpty()) {
                DocumentSnapshot lastDoc = usersRef.document(lastDocumentIdParam.get()).get().get();
                if (lastDoc.exists()) {
                    query = query.startAfter(lastDoc);
                }
            }

            // Execute query
            QuerySnapshot querySnapshot = query.get().get();
            List<DocumentSnapshot> documents = querySnapshot.getDocuments();

            // Convert to User objects
            List<User> users = new ArrayList<>();
            for (DocumentSnapshot doc : documents) {
                Map<String, Object> data = doc.getData();
                if (data != null) {
                    User user = new User(
                        data.get("userId").toString(),
                        data.get("username").toString(),
                        data.get("role").toString(),
                        ((com.google.cloud.Timestamp) data.get("createdAt")).toDate().getTime(),
                        ((com.google.cloud.Timestamp) data.get("updatedAt")).toDate().getTime()
                    );
                    users.add(user);
                }
            }

            // Prepare response
            Map<String, Object> responseData = new HashMap<>();
            responseData.put("users", users);
            responseData.put("count", users.size());

            // Add pagination token if there are more results
            if (users.size() == limit && !documents.isEmpty()) {
                String lastDocumentId = documents.get(documents.size() - 1).getId();
                responseData.put("lastEvaluatedKey", lastDocumentId);
            }

            logger.info("Listed " + users.size() + " users");
            ResponseUtil.success(response, responseData);

        } catch (Exception e) {
            logger.severe("Error listing users: " + e.getMessage());
            e.printStackTrace();
            ResponseUtil.internalServerError(response, "Error listing users: " + e.getMessage());
        }
    }
}
