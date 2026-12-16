package com.nanya.etablissement.core.identity;

import java.util.*;

/** Small builder for PermissionContributor.grants(): Grants.of().to(Role.DIRECTOR, "a", "b").build(). */
public final class Grants {
    private final Map<Role, Set<String>> grants = new EnumMap<>(Role.class);

    public static Grants of() {
        return new Grants();
    }

    public Grants to(Role role, String... permissions) {
        grants.computeIfAbsent(role, r -> new TreeSet<>()).addAll(List.of(permissions));
        return this;
    }

    public Grants to(Collection<Role> roles, String... permissions) {
        roles.forEach(r -> to(r, permissions));
        return this;
    }

    public Map<Role, Set<String>> build() {
        return Collections.unmodifiableMap(grants);
    }

    /** Roles that run the office side of an establishment. */
    public static final Set<Role> MANAGEMENT = EnumSet.of(Role.DIRECTOR, Role.ACADEMIC_OFFICER, Role.HEAD_OF_DEPARTMENT, Role.STUDENT_AFFAIRS, Role.SECRETARY);
    public static final Set<Role> OVERSIGHT = EnumSet.of(Role.BOARD_MEMBER, Role.QUALITY_OFFICER);
}
