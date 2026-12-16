package com.nanya.etablissement.core.org;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SchoolGroupRepository extends JpaRepository<SchoolGroup, UUID> {
}
