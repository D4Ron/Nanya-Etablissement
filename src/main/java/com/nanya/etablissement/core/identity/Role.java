package com.nanya.etablissement.core.identity;

/** What a person is in one establishment. A person can hold several roles, in several establishments. */
public enum Role {
    /** Head of the establishment (directeur général, recteur): sees and manages everything there. */
    DIRECTOR("Direction", true),
    /** Academic service: programmes, timetables, grades, report cards, exams. */
    ACADEMIC_OFFICER("Service académique", true),
    HEAD_OF_DEPARTMENT("Chef de département", true),
    STUDENT_AFFAIRS("Affaires estudiantines", true),
    HR_OFFICER("Chargé du personnel", true),
    QUALITY_OFFICER("Assurance qualité", true),
    /** Board of directors, owners: read-only view of the figures. */
    BOARD_MEMBER("Conseil d'administration", true),
    SECRETARY("Secrétariat", true),
    ACCOUNTANT("Comptabilité", true),
    CASHIER("Caisse", true),
    /** Reception or gate staff: scans badges, nothing else. */
    GATEKEEPER("Accueil et contrôle d'accès", true),
    TEACHER("Enseignant", false),
    PARENT("Parent", false),
    STUDENT("Élève ou étudiant", false);

    private final String label;
    private final boolean office;

    Role(String label, boolean office) {
        this.label = label;
        this.office = office;
    }

    public String label() {
        return label;
    }

    /** Administrative staff (the back-office). */
    public boolean isOffice() {
        return office;
    }
}
