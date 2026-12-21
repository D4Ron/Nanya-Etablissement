package com.nanya.etablissement.core.admin;

import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

/**
 * The areas an administrator can be put in charge of. Each one is a set of permissions;
 * an administrator gets the union of their areas, plus seeing the establishment and its
 * dashboard. Permissions that belong to no area (learning modules, the family portal)
 * stay with the super administrator and the school roles.
 */
public enum AdminDomain {

    ADMINISTRATION("Administration", "Établissement, années et classes, salles, personnel, comptes et rôles",
            Set.of("establishment.update", "campuses.manage", "structure.view", "structure.manage",
                    "staff.view", "staff.manage", "members.view", "members.manage")),
    ENROLMENT("Scolarité", "Élèves, admissions, import, présences, données personnelles",
            Set.of("structure.view", "students.view", "students.manage", "admissions.manage",
                    "attendance.view", "attendance.record", "privacy.manage")),
    ACADEMICS("Pédagogie", "Programmes, emplois du temps, notes, résultats, bulletins, université",
            Set.of("structure.view", "students.view", "curriculum.manage", "timetable.manage", "attendance.view",
                    "grades.view", "grades.enter", "grades.publish", "results.deliberate", "reports.print",
                    "teachers.presence", "university.manage", "university.jury")),
    FINANCE("Finances", "Frais, échéances, caisse, bordereaux, relevés bancaires, rapports",
            Set.of("students.view", "billing.view", "fees.manage", "payments.record", "bank.reconcile", "finance.reports")),
    ACCESS("Badges et entrées", "Badges, scanners, contrôle et journal des entrées",
            Set.of("students.view", "access.manage", "access.view", "access.scan")),
    SUPERVISION("Supervision (lecture seule)", "Tout consulter sans rien modifier, et le journal des actions",
            Set.of("audit.view", "finance.reports"), p -> p.endsWith(".view"));

    /** What every administrator has wherever they work. */
    public static final Set<String> BASE = Set.of("establishment.view", "dashboard.view");

    private final String label;
    private final String description;
    private final Set<String> permissions;
    private final Predicate<String> also;

    AdminDomain(String label, String description, Set<String> permissions) {
        this(label, description, permissions, p -> false);
    }

    AdminDomain(String label, String description, Set<String> permissions, Predicate<String> also) {
        this.label = label;
        this.description = description;
        this.permissions = permissions;
        this.also = also;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }

    /** The permissions this area gives, among those that exist. */
    public Set<String> permissions(Set<String> existing) {
        Set<String> out = new TreeSet<>();
        for (String p : existing) {
            if (permissions.contains(p) || also.test(p)) {
                out.add(p);
            }
        }
        return out;
    }
}
