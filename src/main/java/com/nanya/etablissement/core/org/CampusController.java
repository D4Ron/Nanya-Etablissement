package com.nanya.etablissement.core.org;

import com.nanya.etablissement.core.common.NotFoundException;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Campuses of the current establishment. Other establishments' campuses are invisible here. */
@Tag(name = "Campus")
@RestController
@RequestMapping("/api/campuses")
@RequiredArgsConstructor
public class CampusController {

    private final CampusRepository campuses;

    public record CampusDto(UUID id, String name, String city, String address) {
        static CampusDto from(Campus c) {
            return new CampusDto(c.getId(), c.getName(), c.getCity(), c.getAddress());
        }
    }

    public record CampusRequest(@NotBlank String name, String city, String address) {
    }

    @GetMapping
    @PreAuthorize("hasAuthority('establishment.view')")
    public List<CampusDto> list() {
        return campuses.findAllByOrderByNameAsc().stream().map(CampusDto::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('campuses.manage')")
    public CampusDto create(@Valid @RequestBody CampusRequest request) {
        Campus campus = new Campus(request.name().trim(), request.city());
        campus.setAddress(request.address());
        return CampusDto.from(campuses.save(campus));
    }

    @PutMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAuthority('campuses.manage')")
    public CampusDto update(@PathVariable UUID id, @Valid @RequestBody CampusRequest request) {
        Campus campus = campuses.findById(id).orElseThrow(() -> new NotFoundException("Campus introuvable"));
        campus.setName(request.name().trim());
        campus.setCity(request.city());
        campus.setAddress(request.address());
        return CampusDto.from(campus);
    }
}
