package com.rin.sagasia.security;

import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.Role;
import org.springframework.security.access.AccessDeniedException;

import java.util.Objects;
import java.util.UUID;

/**
 * Who may change which record. Mirrors the frontend's lib/permissions.ts, which is the reference:
 * the frontend hides what a user may not do, and this class refuses it when the API is called directly.
 *
 * <ul>
 *   <li>Super Admin: everything.</li>
 *   <li>Admin: records they own or that a Member of their team owns (owner.managerId = the Admin).
 *       Accounts are the exception: any Admin may edit or delete any account.</li>
 *   <li>Member: only records they own. Members can't delete accounts or contacts and can't give
 *       a record to someone else.</li>
 * </ul>
 * Records with no owner follow the frontend too: anyone may edit them, but the owner rules below
 * still decide who they may be given to.
 */
public final class OwnershipPolicy {

    private OwnershipPolicy() {
    }

    public static boolean isSuperAdmin(UserPrincipal actor) {
        return actor != null && actor.getRole() == Role.SUPER_ADMIN;
    }

    /** Admin or Super Admin. */
    public static boolean isAdmin(UserPrincipal actor) {
        return actor != null && (actor.getRole() == Role.ADMIN || actor.getRole() == Role.SUPER_ADMIN);
    }

    private static boolean isSelf(UserPrincipal actor, User user) {
        return user != null && Objects.equals(user.getId(), actor.getId());
    }

    private static boolean isOwnTeam(UserPrincipal actor, User user) {
        return actor.getRole() == Role.ADMIN && user != null && Objects.equals(user.getManagerId(), actor.getId());
    }

    /** contact.edit, contact.close, followup.manage and opportunity.manage, checked against the owner. */
    public static boolean canManage(UserPrincipal actor, User owner) {
        if (actor == null) return false;
        if (isSuperAdmin(actor) || owner == null) return true;
        return isSelf(actor, owner) || isOwnTeam(actor, owner);
    }

    /** account.edit: Admins edit any account, Members only their own. */
    public static boolean canEditAccount(UserPrincipal actor, User owner) {
        if (actor == null) return false;
        return isAdmin(actor) || owner == null || isSelf(actor, owner);
    }

    /** account.delete: Admins and Super Admins only. */
    public static boolean canDeleteAccount(UserPrincipal actor) {
        return isAdmin(actor);
    }

    /** contact.delete: Super Admin any, Admin their own and their team's, Members never. */
    public static boolean canDeleteContact(UserPrincipal actor, User owner) {
        if (isSuperAdmin(actor)) return true;
        if (actor == null || actor.getRole() != Role.ADMIN || owner == null) return false;
        return isSelf(actor, owner) || isOwnTeam(actor, owner);
    }

    /**
     * Giving a record a new owner (contact.reassignOwner and friends). Keeping the current owner is
     * always fine. Otherwise: Super Admin to anyone, Admin to themselves or a Member of their team,
     * Member only to themselves.
     */
    public static boolean canAssignOwner(UserPrincipal actor, User currentOwner, User newOwner) {
        if (actor == null) return false;
        if (Objects.equals(idOf(currentOwner), idOf(newOwner))) return true;
        if (isSuperAdmin(actor)) return true;
        if (newOwner == null) return actor.getRole() == Role.ADMIN;
        return isSelf(actor, newOwner) || isOwnTeam(actor, newOwner);
    }

    public static void require(boolean allowed, String message) {
        if (!allowed) {
            throw new AccessDeniedException(message);
        }
    }

    private static UUID idOf(User user) {
        return user != null ? user.getId() : null;
    }
}
