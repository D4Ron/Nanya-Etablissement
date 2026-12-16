package com.nanya.etablissement.school;

import com.nanya.etablissement.core.common.NotFoundException;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.Tenants;
import com.nanya.etablissement.school.Repositories.Admissions;
import com.nanya.etablissement.school.Repositories.Levels;
import com.nanya.etablissement.school.Repositories.RequiredDocuments;
import com.nanya.etablissement.school.Repositories.Years;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Public pre-registration page of an establishment: no account needed. */
@Tag(name = "Pré-inscription en ligne (public)")
@RestController
@RequestMapping("/api/public/{slug}/admissions")
@RequiredArgsConstructor
public class PublicAdmissionController {

    private final Tenants tenants;
    private final Years years;
    private final Levels levels;
    private final RequiredDocuments documents;
    private final AdmissionController admissions;
    private final Admissions applications;

    public record Option(UUID id, String name) {
    }

    public record Form(List<Option> years, List<Option> levels, List<String> documents) {
    }

    public record Receipt(String reference, String message) {
    }

    public record Tracking(String reference, String applicant, String level, String status, String message, LocalDate testOn,
                           List<String> documentsMissing) {
    }

    @Operation(summary = "Suivre sa candidature : référence + e-mail ou téléphone donné à l'inscription")
    @GetMapping("/{reference}")
    public Tracking track(@PathVariable String slug, @PathVariable String reference, @RequestParam String contact) {
        return tenants.inside(tenants.bySlug(slug, ModuleKey.SCHOOL), () -> {
            AdmissionApplication a = applications.findByReference(reference.trim().toUpperCase())
                    .filter(x -> matches(x, contact))
                    // Same answer whether the reference or the contact is wrong: nothing to guess from.
                    .orElseThrow(() -> new NotFoundException("Aucune candidature avec cette référence et ce contact."));
            List<String> missing = documents.findAll().stream().filter(d -> !a.getDocumentsReceived().contains(d))
                    .map(RequiredDocument::getName).toList();
            return new Tracking(a.getReference(), a.getFirstName() + " " + a.getLastName(), a.getLevel().getName(),
                    a.getStatus().name(), label(a.getStatus()), a.getTestOn(), missing);
        });
    }

    private static boolean matches(AdmissionApplication a, String contact) {
        String c = contact == null ? "" : contact.trim();
        if (c.contains("@")) {
            return c.equalsIgnoreCase(nz(a.getGuardianEmail())) || c.equalsIgnoreCase(nz(a.getApplicantEmail()));
        }
        String digits = c.replaceAll("\\D", "");
        if (digits.length() < 8) {
            return false;
        }
        String tail = digits.substring(digits.length() - 8);
        return nz(a.getGuardianPhone()).replaceAll("\\D", "").endsWith(tail) || nz(a.getApplicantPhone()).replaceAll("\\D", "").endsWith(tail);
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static String label(AdmissionStatus s) {
        return switch (s) {
            case SUBMITTED -> "Candidature reçue, en attente d'examen.";
            case UNDER_REVIEW -> "Votre dossier est en cours d'examen.";
            case TEST_SCHEDULED -> "Un test d'entrée est prévu.";
            case ACCEPTED -> "Candidature acceptée. Présentez-vous au secrétariat pour l'inscription.";
            case WAITLISTED -> "Vous êtes sur liste d'attente.";
            case REJECTED -> "Candidature non retenue.";
            case ENROLLED -> "Inscription faite. Bienvenue !";
        };
    }

    @GetMapping
    public Form form(@PathVariable String slug) {
        return tenants.inside(tenants.bySlug(slug, ModuleKey.SCHOOL), () -> new Form(
                years.findAllByOrderByStartsOnDesc().stream().limit(2).map(y -> new Option(y.getId(), y.getName())).toList(),
                levels.findAllByOrderByCyclePositionAscPositionAsc().stream().map(l -> new Option(l.getId(), l.getName())).toList(),
                documents.findAll().stream().map(RequiredDocument::getName).toList()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Receipt submit(@PathVariable String slug, @Valid @RequestBody AdmissionController.ApplicationRequest request) {
        return tenants.inside(tenants.bySlug(slug, ModuleKey.SCHOOL), () -> {
            AdmissionApplication a = admissions.submit(request, true);
            return new Receipt(a.getReference(), "Candidature reçue. Gardez cette référence : " + a.getReference());
        });
    }
}
