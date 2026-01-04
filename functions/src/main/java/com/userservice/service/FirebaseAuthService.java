package com.userservice.service;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.UserRecord;
import com.google.firebase.auth.UserRecord.CreateRequest;
import com.google.firebase.auth.UserRecord.UpdateRequest;

import java.util.HashMap;
import java.util.Map;

public class FirebaseAuthService {

    /**
     * Create Firebase user with email, role, and password
     * Maps username to email format: {username}@userservice.app
     */
    public UserRecord createUser(String username, String role, String password) throws Exception {
        try {
            // Map username to email
            String email = username + "@userservice.app";

            // Create user with email and password
            CreateRequest request = new CreateRequest()
                .setEmail(email)
                .setPassword(password)
                .setEmailVerified(true) // Auto-verify since we're using synthetic emails
                .setDisabled(false);

            UserRecord userRecord = FirebaseAuth.getInstance().createUser(request);

            // Set custom claim for role
            Map<String, Object> claims = new HashMap<>();
            claims.put("role", role);
            claims.put("username", username);
            FirebaseAuth.getInstance().setCustomUserClaims(userRecord.getUid(), claims);

            return userRecord;

        } catch (FirebaseAuthException e) {
            if (e.getAuthErrorCode() == com.google.firebase.auth.AuthErrorCode.EMAIL_ALREADY_EXISTS) {
                throw new Exception("Username already exists in Firebase: " + username);
            } else if (e.getAuthErrorCode() == com.google.firebase.auth.AuthErrorCode.WEAK_PASSWORD) {
                throw new Exception("Password does not meet requirements: " + e.getMessage());
            } else {
                throw new Exception("Error creating Firebase user: " + e.getMessage());
            }
        }
    }

    /**
     * Delete Firebase user by UID
     * Silently succeeds if user doesn't exist
     */
    public void deleteUser(String uid) throws Exception {
        try {
            FirebaseAuth.getInstance().deleteUser(uid);
        } catch (FirebaseAuthException e) {
            if (e.getAuthErrorCode() == com.google.firebase.auth.AuthErrorCode.USER_NOT_FOUND) {
                // User doesn't exist in Firebase - that's okay, no error
                return;
            }
            throw new Exception("Error deleting Firebase user: " + e.getMessage());
        }
    }

    /**
     * Update user role in Firebase custom claims
     */
    public void updateUserRole(String uid, String newRole) throws Exception {
        try {
            // Get current user to preserve username claim
            UserRecord user = FirebaseAuth.getInstance().getUser(uid);
            Map<String, Object> currentClaims = user.getCustomClaims();

            // Update role while preserving other claims
            Map<String, Object> claims = new HashMap<>(currentClaims);
            claims.put("role", newRole);

            FirebaseAuth.getInstance().setCustomUserClaims(uid, claims);

        } catch (FirebaseAuthException e) {
            if (e.getAuthErrorCode() == com.google.firebase.auth.AuthErrorCode.USER_NOT_FOUND) {
                throw new Exception("User not found in Firebase: " + uid);
            }
            throw new Exception("Error updating user role: " + e.getMessage());
        }
    }

    /**
     * Get Firebase user by UID
     */
    public UserRecord getUser(String uid) throws Exception {
        try {
            return FirebaseAuth.getInstance().getUser(uid);
        } catch (FirebaseAuthException e) {
            if (e.getAuthErrorCode() == com.google.firebase.auth.AuthErrorCode.USER_NOT_FOUND) {
                throw new Exception("User not found: " + uid);
            }
            throw new Exception("Error retrieving user: " + e.getMessage());
        }
    }
}
