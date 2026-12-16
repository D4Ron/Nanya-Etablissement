package com.nanya.etablissement.core.tenancy;

import com.nanya.etablissement.core.identity.Role;
import com.nanya.etablissement.core.org.ModuleKey;

import java.util.Set;
import java.util.UUID;

/** The establishment a request works in, and what the caller is there. */
public record CurrentTenant(UUID id, String slug, String countryCode, Set<ModuleKey> modules, Set<Role> roles) {

    public boolean has(ModuleKey module) {
        return modules.contains(module);
    }
}
