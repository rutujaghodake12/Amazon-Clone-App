package com.tka.util;

import jakarta.servlet.http.HttpSession;

/** Small helpers to read the logged-in customer from the HTTP session. */
public final class SessionUtil {

    private SessionUtil() {
    }

    /** @return logged-in user id or null */
    public static Long getUserId(HttpSession session) {
        Object id = session.getAttribute("userId");
        return id == null ? null : Long.valueOf(id.toString());
    }

    public static boolean isLoggedIn(HttpSession session) {
        return getUserId(session) != null;
    }

    public static boolean isAdmin(HttpSession session) {
        return "ADMIN".equals(session.getAttribute("userRole"));
    }
}
