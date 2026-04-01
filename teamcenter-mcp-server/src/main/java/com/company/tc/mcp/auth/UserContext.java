package com.company.tc.mcp.auth;

import com.company.tc.mcp.model.AuthenticatedUser;

public final class UserContext {

    private static final ThreadLocal<AuthenticatedUser> CURRENT_USER = new ThreadLocal<>();

    private UserContext() {}

    public static void set(AuthenticatedUser user) {
        CURRENT_USER.set(user);
    }

    public static AuthenticatedUser getCurrentUser() {
        AuthenticatedUser user = CURRENT_USER.get();
        if (user == null) {
            throw new IllegalStateException("No authenticated user in current context");
        }
        return user;
    }

    public static AuthenticatedUser getCurrentUserOrNull() {
        return CURRENT_USER.get();
    }

    public static boolean isAuthenticated() {
        return CURRENT_USER.get() != null;
    }

    public static void clear() {
        CURRENT_USER.remove();
    }
}
