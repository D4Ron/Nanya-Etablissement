package com.nanya.etablissement.academics;

import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.ForbiddenException;
import com.nanya.etablissement.school.Repositories.Staff;
import com.nanya.etablissement.school.StaffProfile;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** A teacher works only on their own classes and subjects; the academic office works on all. */
@Component
@RequiredArgsConstructor
public class TeacherScope {

    private final Staff staff;

    public static boolean can(String permission) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).anyMatch(permission::equals);
    }

    public Optional<StaffProfile> me() {
        return AuthenticatedAccount.current().flatMap(a -> staff.findByAccountId(a.id()));
    }

    public void requireTeaches(TeachingAssignment assignment) {
        if (can(AcademicsPermissions.CURRICULUM_MANAGE)) {
            return;
        }
        boolean mine = assignment.getTeacher() != null && me().map(p -> p.getId().equals(assignment.getTeacher().getId())).orElse(false);
        if (!mine) {
            throw new ForbiddenException("Ce cours n'est pas le vôtre.");
        }
    }
}
