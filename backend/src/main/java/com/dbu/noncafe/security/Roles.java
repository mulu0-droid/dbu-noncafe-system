package com.dbu.noncafe.security;

/** The five roles. Student is a separate kind of login (university ID + email code); the other four are staff. */
public final class Roles {
    private Roles() {}

    public static final String STUDENT = "STUDENT";
    public static final String CAFE_EMPLOYEE = "CAFE_EMPLOYEE";
    public static final String CAFE_MANAGER = "CAFE_MANAGER";
    public static final String FINANCE_EMPLOYEE = "FINANCE_EMPLOYEE";
    public static final String ICT_ADMIN = "ICT_ADMIN";

    public static boolean isStaffRole(String role) {
        return CAFE_EMPLOYEE.equals(role) || CAFE_MANAGER.equals(role)
                || FINANCE_EMPLOYEE.equals(role) || ICT_ADMIN.equals(role);
    }
}
