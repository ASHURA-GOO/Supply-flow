package com.supplyflow.core;

import com.supplyflow.core.Models.Role;

/** Role based access control (RBAC) matrix. */
public final class Perm {
    private Perm() {}

    public static boolean canEditMaster(Role r) { return r == Role.ADMIN || r == Role.MANAGER; }
    public static boolean canPost(Role r) { return r == Role.ADMIN || r == Role.MANAGER || r == Role.STOREKEEPER; }
    public static boolean canCancel(Role r) { return r == Role.ADMIN || r == Role.MANAGER; }
    public static boolean canManageUsers(Role r) { return r == Role.ADMIN; }
    public static boolean canViewAudit(Role r) { return r == Role.ADMIN || r == Role.MANAGER; }
    public static boolean canBackup(Role r) { return r == Role.ADMIN; }
}
