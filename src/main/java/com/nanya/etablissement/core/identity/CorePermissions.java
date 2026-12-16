package com.nanya.etablissement.core.identity;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

@Component
public class CorePermissions implements PermissionContributor {

    public static final String ESTABLISHMENT_VIEW = "establishment.view";
    public static final String ESTABLISHMENT_UPDATE = "establishment.update";
    public static final String CAMPUSES_MANAGE = "campuses.manage";
    public static final String MEMBERS_VIEW = "members.view";
    public static final String MEMBERS_MANAGE = "members.manage";
    public static final String AUDIT_VIEW = "audit.view";

    @Override
    public Map<String, String> permissions() {
        return Map.of(
                ESTABLISHMENT_VIEW, "Voir les informations de l'établissement",
                ESTABLISHMENT_UPDATE, "Modifier les informations de l'établissement",
                CAMPUSES_MANAGE, "Gérer les campus",
                MEMBERS_VIEW, "Voir le personnel et ses rôles",
                MEMBERS_MANAGE, "Donner ou retirer des accès",
                AUDIT_VIEW, "Consulter le journal d'activité");
    }

    @Override
    public Map<Role, Set<String>> grants() {
        Set<String> view = Set.of(ESTABLISHMENT_VIEW);
        return Map.ofEntries(
                Map.entry(Role.DIRECTOR, Set.of(ESTABLISHMENT_VIEW, ESTABLISHMENT_UPDATE, CAMPUSES_MANAGE, MEMBERS_VIEW, MEMBERS_MANAGE, AUDIT_VIEW)),
                Map.entry(Role.SECRETARY, Set.of(ESTABLISHMENT_VIEW, MEMBERS_VIEW)),
                Map.entry(Role.HR_OFFICER, Set.of(ESTABLISHMENT_VIEW, MEMBERS_VIEW)),
                Map.entry(Role.QUALITY_OFFICER, Set.of(ESTABLISHMENT_VIEW, AUDIT_VIEW)),
                Map.entry(Role.BOARD_MEMBER, Set.of(ESTABLISHMENT_VIEW, AUDIT_VIEW)),
                Map.entry(Role.ACADEMIC_OFFICER, view),
                Map.entry(Role.HEAD_OF_DEPARTMENT, view),
                Map.entry(Role.STUDENT_AFFAIRS, view),
                Map.entry(Role.ACCOUNTANT, view),
                Map.entry(Role.CASHIER, view),
                Map.entry(Role.TEACHER, view));
    }
}
