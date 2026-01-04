package com.userservice.auth;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;

import java.util.Map;

public class FirebaseTokenValidator {

    /**
     * Verify and decode Firebase JWT token
     */
    public static FirebaseToken verifyToken(String idToken) throws Exception {
        try {
            return FirebaseAuth.getInstance().verifyIdToken(idToken);
        } catch (FirebaseAuthException e) {
            throw new Exception("Invalid or expired token: " + e.getMessage());
        }
    }

    /**
     * Extract email from JWT token
     */
    public static String extractEmail(String idToken) throws Exception {
        FirebaseToken decodedToken = verifyToken(idToken);
        return decodedToken.getEmail();
    }

    /**
     * Extract username from JWT token custom claims
     */
    public static String extractUsername(String idToken) throws Exception {
        FirebaseToken decodedToken = verifyToken(idToken);
        Map<String, Object> claims = decodedToken.getClaims();
        Object username = claims.get("username");
        if (username == null) {
            // Fallback: extract from email
            String email = decodedToken.getEmail();
            if (email != null && email.contains("@")) {
                return email.split("@")[0];
            }
            return null;
        }
        return username.toString();
    }

    /**
     * Extract role from JWT token custom claims
     */
    public static String extractRole(String idToken) throws Exception {
        FirebaseToken decodedToken = verifyToken(idToken);
        Map<String, Object> claims = decodedToken.getClaims();
        Object role = claims.get("role");
        if (role == null) {
            return "guest"; // Default role
        }
        return role.toString();
    }

    /**
     * Extract Firebase UID from JWT token
     */
    public static String extractUid(String idToken) throws Exception {
        FirebaseToken decodedToken = verifyToken(idToken);
        return decodedToken.getUid();
    }

    /**
     * Extract user ID from JWT token (if stored in custom claims)
     */
    public static String extractUserId(String idToken) throws Exception {
        FirebaseToken decodedToken = verifyToken(idToken);
        Map<String, Object> claims = decodedToken.getClaims();
        Object userId = claims.get("userId");
        if (userId != null) {
            return userId.toString();
        }
        // Fallback to Firebase UID if userId not in claims
        return decodedToken.getUid();
    }
}
