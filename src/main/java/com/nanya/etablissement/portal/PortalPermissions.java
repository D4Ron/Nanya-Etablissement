package com.nanya.etablissement.portal;

import com.nanya.etablissement.core.identity.Grants;
import com.nanya.etablissement.core.identity.PermissionContributor;
import com.nanya.etablissement.core.identity.Role;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

@Component
public class PortalPermissions implements PermissionContributor {
    public static final String FAMILY = "portal.family";
    public static final String DASHBOARD = "dashboard.view";

    @Override
    public Map<String, String> permissions() {
        return Map.of(FAMILY, "Espace parent / élève : notes publiées, absences, emploi du temps, factures",
                DASHBOARD, "Tableau de bord de l'établissement");
    }

    @Override
    public Map<Role, Set<String>> grants() {
        return Grants.of().to(Set.of(Role.PARENT, Role.STUDENT), FAMILY)
                .to(Grants.MANAGEMENT, DASHBOARD).to(Grants.OVERSIGHT, DASHBOARD)
                .to(Set.of(Role.ACCOUNTANT, Role.HR_OFFICER), DASHBOARD).build();
    }
}
