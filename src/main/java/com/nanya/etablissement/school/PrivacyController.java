package com.nanya.etablissement.school;

import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.RequiresModule;
import com.nanya.etablissement.school.Repositories.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

import static com.nanya.etablissement.core.common.Lookup.get;

/**
 * Personal data requests. Export gives everything held on a pupil and their family.
 * Erasure removes identity details but keeps marks, decisions and payments under the
 * matricule: results are kept for good, as establishments require.
 */
@Tag(name = "Données personnelles")
@RestController
@RequestMapping("/api/school/students/{id}")
@RequiresModule(ModuleKey.SCHOOL)
@RequiredArgsConstructor
@Transactional
public class PrivacyController {

    private final Students students;
    private final StudentGuardians links;
    private final Pickups pickups;
    private final Enrolments enrolments;

    @Operation(summary = "Exporter toutes les données personnelles de l'élève et de sa famille")
    @GetMapping("/personal-data")
    @PreAuthorize("hasAuthority('privacy.manage')")
    public Map<String, Object> export(@PathVariable UUID id) {
        Student s = get(students, id, "Élève");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("élève", Map.of("matricule", s.getMatricule(), "nom", s.getLastName(), "prénom", s.getFirstName(),
                "sexe", Objects.toString(s.getGender(), ""), "naissance", Objects.toString(s.getBirthDate(), ""),
                "lieu", Objects.toString(s.getBirthPlace(), ""), "santé", Objects.toString(s.getMedicalNotes(), "")));
        out.put("parents", links.findByStudentId(id).stream().map(l -> Map.of("nom", l.getGuardian().fullName(), "téléphone", l.getGuardian().getPhone(),
                "e-mail", Objects.toString(l.getGuardian().getEmail(), ""), "lien", l.getRelationship().name())).toList());
        out.put("personnes autorisées", pickups.findByStudentId(id).stream().map(p -> Map.of("nom", p.getFullName(),
                "téléphone", Objects.toString(p.getPhone(), ""), "pièce", Objects.toString(p.getIdDocumentNumber(), ""))).toList());
        out.put("scolarité", enrolments.findByStudentIdOrderByEnrolledOnDesc(id).stream().map(e -> Map.of("année", e.getAcademicYear().getName(),
                "classe", e.getSchoolClass().getName(), "statut", e.getStatus().name())).toList());
        return out;
    }

    @Operation(summary = "Effacer l'identité de l'élève (les résultats restent, sous son matricule)")
    @PostMapping("/anonymize")
    @PreAuthorize("hasAuthority('privacy.manage')")
    public Map<String, Object> anonymize(@PathVariable UUID id) {
        Student s = get(students, id, "Élève");
        s.setFirstName("Anonyme");
        s.setLastName("ÉLÈVE " + s.getMatricule());
        s.setBirthDate(null);
        s.setBirthPlace(null);
        s.setMedicalNotes(null);
        s.setNationality(null);
        s.setAccount(null);
        s.setStatus(StudentStatus.LEFT);
        s.setAnonymizedAt(Instant.now());
        pickups.deleteAll(pickups.findByStudentId(id));
        links.deleteAll(links.findByStudentId(id));
        return Map.of("matricule", s.getMatricule(), "anonymizedAt", s.getAnonymizedAt());
    }
}
