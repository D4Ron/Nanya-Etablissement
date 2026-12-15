package com.nanya.platform.school;

import com.nanya.platform.core.org.ModuleKey;
import com.nanya.platform.core.tenancy.Tenants;
import com.nanya.platform.school.Repositories.Levels;
import com.nanya.platform.school.Repositories.RequiredDocuments;
import com.nanya.platform.school.Repositories.Years;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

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

    public record Option(UUID id, String name) {
    }

    public record Form(List<Option> years, List<Option> levels, List<String> documents) {
    }

    public record Receipt(String reference, String message) {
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
