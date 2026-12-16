package com.nanya.etablissement.learning;

import com.nanya.etablissement.core.common.ForbiddenException;
import com.nanya.etablissement.core.identity.Membership;
import com.nanya.etablissement.core.identity.MembershipRepository;
import com.nanya.etablissement.core.org.ModuleKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Who may open what. A course is open when it is free, when the learner has an active
 * subscription to its product (commerce), or when it belongs to (or is offered through) an
 * establishment the learner is a member of and that has the Learning module.
 */
@Component
@RequiredArgsConstructor
public class LearningAccess {

    /** Implemented by commerce: active subscriptions. */
    public interface Entitlements {
        boolean entitled(UUID accountId, Product product);
    }

    private final MembershipRepository memberships;
    private final List<Entitlements> entitlements;

    /** Establishments of the learner that have the Learning module. */
    public Set<UUID> schools(UUID accountId) {
        if (accountId == null) {
            return Set.of();
        }
        return memberships.findByAccountIdAndActiveTrue(accountId).stream().map(Membership::getEstablishment)
                .filter(e -> e.has(ModuleKey.LEARNING)).map(e -> e.getId()).collect(Collectors.toSet());
    }

    public boolean canOpen(UUID accountId, Course course) {
        if (course.isFree() && course.getEstablishmentId() == null) {
            return true;
        }
        if (accountId == null) {
            return false;
        }
        Set<UUID> schools = schools(accountId);
        if (course.getEstablishmentId() != null) {
            return schools.contains(course.getEstablishmentId());
        }
        if (course.getProduct() == Product.SCHOOL && !schools.isEmpty()) {
            return true;
        }
        return entitlements.stream().anyMatch(e -> e.entitled(accountId, course.getProduct()));
    }

    /** Any paid feature of a product (recordings, revision plans...): subscribers, or school members for Nanya School. */
    public boolean canOpenProduct(UUID accountId, Product product) {
        if (accountId == null) {
            return false;
        }
        if (product == Product.SCHOOL && !schools(accountId).isEmpty()) {
            return true;
        }
        return entitlements.stream().anyMatch(e -> e.entitled(accountId, product));
    }

    public boolean canUse(UUID accountId, Quiz quiz) {
        if (quiz.getCourse() != null) {
            return canOpen(accountId, quiz.getCourse());
        }
        if (quiz.getEstablishmentId() != null) {
            return schools(accountId).contains(quiz.getEstablishmentId());
        }
        return quiz.getType() == QuizType.ORIENTATION || quiz.getType() == QuizType.LEVEL_TEST
                || entitlements.stream().anyMatch(e -> e.entitled(accountId, quiz.getProduct()));
    }

    public void require(boolean allowed) {
        if (!allowed) {
            throw new ForbiddenException("Contenu réservé aux abonnés. Choisissez une offre pour y accéder.");
        }
    }
}
