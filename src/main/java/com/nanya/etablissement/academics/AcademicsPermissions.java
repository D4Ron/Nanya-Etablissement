package com.nanya.etablissement.academics;

import com.nanya.etablissement.core.identity.Grants;
import com.nanya.etablissement.core.identity.PermissionContributor;
import com.nanya.etablissement.core.identity.Role;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

import static com.nanya.etablissement.core.identity.Grants.MANAGEMENT;
import static com.nanya.etablissement.core.identity.Grants.OVERSIGHT;

@Component
public class AcademicsPermissions implements PermissionContributor {
    public static final String CURRICULUM_MANAGE = "curriculum.manage";
    public static final String TIMETABLE_MANAGE = "timetable.manage";
    public static final String ATTENDANCE_RECORD = "attendance.record";
    public static final String ATTENDANCE_VIEW = "attendance.view";
    public static final String TEACHER_PRESENCE = "teachers.presence";
    public static final String GRADES_ENTER = "grades.enter";
    public static final String GRADES_VIEW = "grades.view";
    public static final String GRADES_PUBLISH = "grades.publish";
    public static final String DELIBERATE = "results.deliberate";
    public static final String REPORTS_PRINT = "reports.print";

    @Override
    public Map<String, String> permissions() {
        return Map.of(
                CURRICULUM_MANAGE, "Matières, programmes, coefficients et affectations",
                TIMETABLE_MANAGE, "Emplois du temps et réservation des salles",
                ATTENDANCE_RECORD, "Faire l'appel, cahier de textes",
                ATTENDANCE_VIEW, "Voir les absences et retards",
                TEACHER_PRESENCE, "Pointer la présence des enseignants",
                GRADES_ENTER, "Saisir les notes de ses cours",
                GRADES_VIEW, "Voir toutes les notes et moyennes",
                GRADES_PUBLISH, "Publier les notes aux familles",
                DELIBERATE, "Délibérations et décisions de fin d'année",
                REPORTS_PRINT, "Imprimer bulletins et relevés");
    }

    @Override
    public Map<Role, Set<String>> grants() {
        return Grants.of()
                .to(MANAGEMENT, ATTENDANCE_RECORD, ATTENDANCE_VIEW, GRADES_VIEW, REPORTS_PRINT)
                .to(Set.of(Role.DIRECTOR, Role.ACADEMIC_OFFICER, Role.HEAD_OF_DEPARTMENT), CURRICULUM_MANAGE, TIMETABLE_MANAGE,
                        GRADES_ENTER, GRADES_PUBLISH, DELIBERATE, TEACHER_PRESENCE)
                .to(Role.STUDENT_AFFAIRS, TEACHER_PRESENCE)
                .to(Role.HR_OFFICER, TEACHER_PRESENCE)
                .to(OVERSIGHT, ATTENDANCE_VIEW, GRADES_VIEW)
                .to(Role.TEACHER, ATTENDANCE_RECORD, GRADES_ENTER)
                .build();
    }
}
