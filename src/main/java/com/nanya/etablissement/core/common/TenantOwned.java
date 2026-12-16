package com.nanya.etablissement.core.common;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import org.hibernate.annotations.TenantId;

import java.util.UUID;

/**
 * Base for everything that belongs to one establishment (pupils, classes, invoices...).
 *
 * Hibernate fills establishment_id from the current establishment on insert and adds
 * "where establishment_id = ?" to every query, so one establishment can never read or
 * write another's rows, even through a query that forgot the condition. Outside an
 * establishment (no tenant set) these rows cannot be saved at all.
 */
@Getter
@MappedSuperclass
public abstract class TenantOwned extends BaseEntity {

    @TenantId
    @Column(name = "establishment_id", nullable = false, updatable = false)
    private UUID establishmentId;
}
