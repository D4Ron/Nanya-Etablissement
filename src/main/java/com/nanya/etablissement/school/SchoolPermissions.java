package com.nanya.etablissement.school;

import com.nanya.etablissement.core.identity.Grants;
import com.nanya.etablissement.core.identity.PermissionContributor;
import com.nanya.etablissement.core.identity.Role;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

import static com.nanya.etablissement.core.identity.Grants.MANAGEMENT;
import static com.nanya.etablissement.core.identity.Grants.OVERSIGHT;

@Component
public class SchoolPermissions implements PermissionContributor {
    public static final String STRUCTURE_VIEW = "structure.view";
    public static final String STRUCTURE_MANAGE = "structure.manage";
    public static final String STUDENTS_VIEW = "students.view";
    public static final String STUDENTS_MANAGE = "students.manage";
    public static final String STAFF_VIEW = "staff.view";
    public static final String STAFF_MANAGE = "staff.manage";
    public static final String ADMISSIONS_MANAGE = "admissions.manage";
    public static final String PRIVACY_MANAGE = "privacy.manage";

    @Override
    public Map<String, String> permissions() {
        return Map.of(
                STRUCTURE_VIEW, "Voir années, classes, salles",
                STRUCTURE_MANAGE, "Gérer années, cycles, niveaux, classes, salles",
                STUDENTS_VIEW, "Voir les élèves et leurs parents",
                STUDENTS_MANAGE, "Inscrire et modifier les élèves",
                STAFF_VIEW, "Voir le personnel",
                STAFF_MANAGE, "Gérer les dossiers du personnel",
                ADMISSIONS_MANAGE, "Traiter les candidatures",
                PRIVACY_MANAGE, "Exporter ou effacer les données personnelles");
    }

    @Override
    public Map<Role, Set<String>> grants() {
        return Grants.of()
                .to(Role.DIRECTOR, STRUCTURE_MANAGE, STAFF_MANAGE, PRIVACY_MANAGE)
                .to(MANAGEMENT, STRUCTURE_VIEW, STUDENTS_VIEW, STUDENTS_MANAGE, STAFF_VIEW, ADMISSIONS_MANAGE)
                .to(Role.ACADEMIC_OFFICER, STRUCTURE_MANAGE)
                .to(Role.HR_OFFICER, STRUCTURE_VIEW, STAFF_VIEW, STAFF_MANAGE)
                .to(OVERSIGHT, STRUCTURE_VIEW, STUDENTS_VIEW, STAFF_VIEW)
                .to(Set.of(Role.ACCOUNTANT, Role.CASHIER), STRUCTURE_VIEW, STUDENTS_VIEW)
                .to(Role.TEACHER, STRUCTURE_VIEW)
                .build();
    }
}
