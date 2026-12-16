package com.nanya.etablissement.core.org;

import java.util.Set;

/**
 * The modules an establishment can switch on. The server refuses requests to a module
 * that is off (see RequiresModule); the interfaces hide it too.
 */
public enum ModuleKey {

    // Nanya Établissement
    SCHOOL("Administration et apprenants", "Années, cycles, niveaux, classes, salles, élèves, parents, personnel", Set.of()),
    ACADEMICS("Pédagogie", "Matières, emplois du temps, présences, notes, bulletins, délibérations", Set.of("SCHOOL")),
    FINANCE("Finances", "Frais, factures, échéanciers, paiements, impayés, rapprochement bancaire", Set.of("SCHOOL")),
    UNIVERSITY("Université (LMD)", "Facultés, filières, UE et crédits, semestres, jurys", Set.of("SCHOOL", "ACADEMICS")),
    PRESCHOOL("Préscolaire", "Suivi du développement et des compétences", Set.of("SCHOOL")),
    ACCESS("Badges et contrôle d'accès", "Badges à QR code, scanners aux entrées, accès refusé aux élèves en retard de paiement (si activé)", Set.of("SCHOOL")),

    // NECE
    LEARNING("Contenus pédagogiques", "Catalogue, cours, leçons, exercices, évaluations en ligne, progression", Set.of()),
    TUTOR("Tuteur IA", "Assistant pédagogique par IA, avec garde-fous pour les mineurs", Set.of("LEARNING")),

    // Optional back-office modules from NANYA Gestion
    HR("Ressources humaines et paie", "Dossiers du personnel, congés, paie", Set.of()),
    ACCOUNTING("Comptabilité", "Plan SYSCOHADA, écritures, grand livre, balance", Set.of());

    private final String label;
    private final String description;
    private final Set<String> requires;

    ModuleKey(String label, String description, Set<String> requires) {
        this.label = label;
        this.description = description;
        this.requires = requires;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }

    public Set<ModuleKey> requires() {
        return requires.stream().map(ModuleKey::valueOf).collect(java.util.stream.Collectors.toSet());
    }
}
