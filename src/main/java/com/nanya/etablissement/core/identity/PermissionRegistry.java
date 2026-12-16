package com.nanya.etablissement.core.identity;

import org.springframework.stereotype.Component;

import java.util.*;

/** Every module's permissions, and what each role is granted. */
@Component
public class PermissionRegistry {

    private final Map<String, String> permissions = new TreeMap<>();
    private final Map<Role, Set<String>> grants = new EnumMap<>(Role.class);

    public PermissionRegistry(List<PermissionContributor> contributors) {
        for (PermissionContributor contributor : contributors) {
            permissions.putAll(contributor.permissions());
            contributor.grants().forEach((role, granted) -> {
                for (String permission : granted) {
                    if (!contributor.permissions().containsKey(permission)) {
                        throw new IllegalStateException("Permission non déclarée : " + permission);
                    }
                }
                grants.computeIfAbsent(role, r -> new TreeSet<>()).addAll(granted);
            });
        }
    }

    public Map<String, String> all() {
        return Collections.unmodifiableMap(permissions);
    }

    public Set<String> forRoles(Collection<Role> roles) {
        Set<String> result = new TreeSet<>();
        roles.forEach(role -> result.addAll(grants.getOrDefault(role, Set.of())));
        return result;
    }
}
