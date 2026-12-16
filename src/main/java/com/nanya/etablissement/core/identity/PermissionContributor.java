package com.nanya.etablissement.core.identity;

import java.util.Map;
import java.util.Set;

/**
 * Each module declares its permissions ("students.create"...) and which roles get them by
 * default. Controllers then use @PreAuthorize("hasAuthority('students.create')").
 */
public interface PermissionContributor {

    /** Permission name → French description. */
    Map<String, String> permissions();

    /** Role → the permissions it gets in an establishment. */
    Map<Role, Set<String>> grants();
}
