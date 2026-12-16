package com.nanya.etablissement.core.tenancy;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The establishment the current thread works in. Set per request by TenantFilter;
 * Hibernate reads it (TenantIdentifierResolver) when a session opens, so switch it
 * outside a transaction, never in the middle of one.
 *
 * With no establishment, establishment-owned rows are invisible and cannot be saved.
 * Jobs that must see every establishment (webhooks, scheduled tasks) use asRoot().
 */
public final class TenantContext {

    /** No establishment: matches no row. */
    public static final UUID NONE = new UUID(0L, 1L);
    /** Every establishment: for system jobs only. */
    public static final UUID ROOT = new UUID(0L, 0L);

    private static final ThreadLocal<CurrentTenant> CURRENT = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> ROOT_MODE = ThreadLocal.withInitial(() -> false);

    private TenantContext() {
    }

    public static Optional<CurrentTenant> current() {
        return Optional.ofNullable(CURRENT.get());
    }

    public static CurrentTenant require() {
        return current().orElseThrow(() -> new NoTenantException());
    }

    public static UUID id() {
        return current().map(CurrentTenant::id).orElse(null);
    }

    /** What Hibernate filters on. */
    static UUID hibernateId() {
        if (ROOT_MODE.get()) {
            return ROOT;
        }
        CurrentTenant tenant = CURRENT.get();
        return tenant == null ? NONE : tenant.id();
    }

    public static void set(CurrentTenant tenant) {
        CURRENT.set(tenant);
    }

    public static void clear() {
        CURRENT.remove();
        ROOT_MODE.remove();
    }

    /** Runs code in another establishment, then restores the previous one. */
    public static <T> T run(CurrentTenant tenant, Supplier<T> work) {
        CurrentTenant previous = CURRENT.get();
        CURRENT.set(tenant);
        try {
            return work.get();
        } finally {
            CURRENT.set(previous);
        }
    }

    /** Sees every establishment's rows (reads only: a row saved here would have no establishment). */
    public static <T> T asRoot(Supplier<T> work) {
        boolean previous = ROOT_MODE.get();
        ROOT_MODE.set(true);
        try {
            return work.get();
        } finally {
            ROOT_MODE.set(previous);
        }
    }

    public static class NoTenantException extends RuntimeException {
        public NoTenantException() {
            super("Choisissez un établissement (en-tête X-Establishment).");
        }
    }
}
