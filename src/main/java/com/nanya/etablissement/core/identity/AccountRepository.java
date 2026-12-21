package com.nanya.etablissement.core.identity;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {
    Optional<Account> findByEmailIgnoreCase(String email);

    Optional<Account> findByPhone(String phone);

    boolean existsBySuperAdminTrue();

    long countBySuperAdminTrue();

    java.util.List<Account> findBySuperAdminTrueOrderByNameAsc();
}
