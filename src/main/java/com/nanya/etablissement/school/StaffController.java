package com.nanya.etablissement.school;

import com.nanya.etablissement.core.identity.*;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.RequiresModule;
import com.nanya.etablissement.school.Repositories.Staff;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.nanya.etablissement.core.common.Lookup.get;

/** Staff files: teachers (permanent or part-time), educators, agents. Access rights stay in /api/members. */
@Tag(name = "Personnel")
@RestController
@RequestMapping("/api/school/staff")
@RequiresModule(ModuleKey.SCHOOL)
@RequiredArgsConstructor
@Transactional
public class StaffController {

    private final Staff staff;
    private final MemberController members;

    public record StaffDto(UUID id, UUID accountId, String name, String email, String phone, String employeeNumber, StaffPosition position,
                           ContractType contractType, String qualification, LocalDate hiredOn, Integer maxWeeklyHours, String availability,
                           boolean active) {
        static StaffDto from(StaffProfile s) {
            Account a = s.getAccount();
            return new StaffDto(s.getId(), a.getId(), a.getName(), a.getEmail(), a.getPhone(), s.getEmployeeNumber(), s.getPosition(),
                    s.getContractType(), s.getQualification(), s.getHiredOn(), s.getMaxWeeklyHours(), s.getAvailability(), s.isActive());
        }
    }

    public record StaffRequest(@NotBlank String name, String email, String phone, StaffPosition position, ContractType contractType,
                               String employeeNumber, String qualification, LocalDate hiredOn, Integer maxWeeklyHours, String availability) {
    }

    /** temporaryPassword is set only when an account was created. */
    public record CreatedStaff(StaffDto staff, String temporaryPassword) {
    }

    @GetMapping
    @PreAuthorize("hasAuthority('staff.view')")
    public List<StaffDto> list() {
        return staff.findAllByOrderByAccountName().stream().map(StaffDto::from).toList();
    }

    @Operation(summary = "Créer un dossier : crée aussi le compte et l'accès (enseignant ou personnel)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('staff.manage') and hasAuthority('members.manage')")
    public CreatedStaff create(@Valid @RequestBody StaffRequest request) {
        StaffPosition position = request.position() == null ? StaffPosition.TEACHER : request.position();
        Role role = position == StaffPosition.TEACHER ? Role.TEACHER : Role.STUDENT_AFFAIRS;
        MemberController.AddResponse access = members.add(new MemberController.AddRequest(request.name(), request.email(), request.phone(), role, null));
        UUID accountId = access.member().accountId();
        StaffProfile profile = staff.findByAccountId(accountId).orElseGet(StaffProfile::new);
        apply(profile, request, position);
        profile.setAccount(members.account(accountId));
        return new CreatedStaff(StaffDto.from(staff.save(profile)), access.temporaryPassword());
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('staff.manage')")
    public StaffDto update(@PathVariable UUID id, @Valid @RequestBody StaffRequest request) {
        StaffProfile profile = get(staff, id, "Dossier");
        apply(profile, request, request.position() == null ? profile.getPosition() : request.position());
        return StaffDto.from(profile);
    }

    private void apply(StaffProfile p, StaffRequest r, StaffPosition position) {
        p.setPosition(position);
        p.setContractType(r.contractType() == null ? ContractType.PERMANENT : r.contractType());
        p.setEmployeeNumber(r.employeeNumber());
        p.setQualification(r.qualification());
        p.setHiredOn(r.hiredOn());
        p.setMaxWeeklyHours(r.maxWeeklyHours());
        p.setAvailability(r.availability());
    }
}
