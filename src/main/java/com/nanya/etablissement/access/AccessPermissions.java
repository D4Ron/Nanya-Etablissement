package com.nanya.etablissement.access;

import com.nanya.etablissement.core.identity.Grants;
import com.nanya.etablissement.core.identity.PermissionContributor;
import com.nanya.etablissement.core.identity.Role;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

@Component
public class AccessPermissions implements PermissionContributor {
    public static final String SCAN = "access.scan";
    public static final String MANAGE = "access.manage";
    public static final String VIEW = "access.view";

    @Override
    public Map<String, String> permissions() {
        return Map.of(SCAN, "Scanner les badges à l'entrée",
                MANAGE, "Délivrer et désactiver les badges, gérer les scanners",
                VIEW, "Consulter le journal des passages");
    }

    @Override
    public Map<Role, Set<String>> grants() {
        return Grants.of()
                .to(Set.of(Role.DIRECTOR, Role.SECRETARY, Role.STUDENT_AFFAIRS), SCAN, MANAGE, VIEW)
                .to(Role.GATEKEEPER, SCAN)
                .to(Grants.OVERSIGHT, VIEW)
                .build();
    }
}
