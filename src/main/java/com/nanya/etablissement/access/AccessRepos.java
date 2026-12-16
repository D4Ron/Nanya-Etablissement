package com.nanya.etablissement.access;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class AccessRepos {
    private AccessRepos() {
    }

    public interface Badges extends JpaRepository<Badge, UUID> {
        @EntityGraph(attributePaths = "student")
        Optional<Badge> findByCode(String code);

        List<Badge> findByStudentIdOrderByIssuedOnDesc(UUID studentId);

        Optional<Badge> findFirstByStudentIdAndActiveTrue(UUID studentId);

        @EntityGraph(attributePaths = "student")
        List<Badge> findByActiveTrue();
    }

    public interface Devices extends JpaRepository<AccessDevice, UUID> {
        Optional<AccessDevice> findByKeyHash(String keyHash);

        List<AccessDevice> findAllByOrderByName();
    }

    public interface Events extends JpaRepository<AccessEvent, UUID> {
        @EntityGraph(attributePaths = {"device"})
        List<AccessEvent> findAllByOrderByScannedAtDesc(Pageable page);
    }
}
