package com.nanya.etablissement.school;

import com.nanya.etablissement.core.notify.Notifier;
import com.nanya.etablissement.core.tenancy.TenantContext;
import com.nanya.etablissement.school.Repositories.StudentGuardians;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.Set;

/** Texts a pupil's family: the primary contacts, or every guardian when none is marked. */
@Service
@RequiredArgsConstructor
public class FamilyNotifier {

    private final StudentGuardians links;
    private final Notifier notifier;

    public int notify(Student student, String text, String kind) {
        var all = links.findByStudentId(student.getId());
        var primary = all.stream().filter(StudentGuardian::isPrimaryContact).toList();
        Set<String> phones = new LinkedHashSet<>();
        (primary.isEmpty() ? all : primary).forEach(l -> phones.add(l.getGuardian().getPhone()));
        phones.forEach(phone -> notifier.sms(TenantContext.id(), phone, text, kind));
        return phones.size();
    }
}
