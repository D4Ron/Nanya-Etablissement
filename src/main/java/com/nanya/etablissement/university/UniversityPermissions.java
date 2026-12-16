package com.nanya.etablissement.university;

import com.nanya.etablissement.core.identity.Grants;
import com.nanya.etablissement.core.identity.PermissionContributor;
import com.nanya.etablissement.core.identity.Role;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

@Component
public class UniversityPermissions implements PermissionContributor {
    public static final String MANAGE = "university.manage";
    public static final String JURY = "university.jury";

    @Override
    public Map<String, String> permissions() {
        return Map.of(MANAGE, "Facultés, instituts, départements, filières, UE",
                JURY, "Jurys de semestre et relevés de notes");
    }

    @Override
    public Map<Role, Set<String>> grants() {
        return Grants.of().to(Set.of(Role.DIRECTOR, Role.ACADEMIC_OFFICER), MANAGE, JURY)
                .to(Role.HEAD_OF_DEPARTMENT, JURY).build();
    }
}
