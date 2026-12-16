package com.nanya.etablissement.core.identity;

/**
 * Roles on the platform itself, outside any establishment (NECE).
 * CONTENT_EDITOR writes courses, quizzes and question banks; PARTNER_UNIVERSITY co-signs
 * certificates and follows its programmes; SUPPORT answers establishments' tickets;
 * RECRUITER posts opportunities and freelance missions.
 */
public enum PlatformRole {
    CONTENT_EDITOR, PARTNER_UNIVERSITY, SUPPORT, RECRUITER
}
