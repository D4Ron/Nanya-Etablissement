package com.nanya.etablissement.core.audit;

import com.nanya.etablissement.core.common.BaseEntity;
import com.nanya.etablissement.core.common.TenantOwned;
import com.nanya.etablissement.core.identity.Membership;
import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityManagerFactory;
import lombok.RequiredArgsConstructor;
import org.hibernate.collection.spi.PersistentCollection;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.event.service.spi.EventListenerRegistry;
import org.hibernate.event.spi.*;
import org.hibernate.persister.entity.EntityPersister;
import org.springframework.stereotype.Component;

import java.util.*;

/** Feeds the audit log from Hibernate for every entity marked @Audited. */
@Component
@RequiredArgsConstructor
public class AuditListener implements PostInsertEventListener, PostUpdateEventListener, PostDeleteEventListener {

    private static final Set<String> SKIPPED = Set.of("createdAt", "updatedAt");

    private final EntityManagerFactory entityManagerFactory;
    private final AuditService audit;

    @PostConstruct
    void register() {
        EventListenerRegistry registry = entityManagerFactory.unwrap(SessionFactoryImplementor.class)
                .getServiceRegistry().getService(EventListenerRegistry.class);
        registry.appendListeners(EventType.POST_INSERT, this);
        registry.appendListeners(EventType.POST_UPDATE, this);
        registry.appendListeners(EventType.POST_DELETE, this);
    }

    @Override
    public void onPostInsert(PostInsertEvent event) {
        if (audited(event.getEntity())) {
            Map<String, Object> changes = new TreeMap<>();
            String[] names = event.getPersister().getPropertyNames();
            for (int i = 0; i < names.length; i++) {
                if (keep(names[i]) && event.getState()[i] != null) {
                    changes.put(names[i], Arrays.asList(null, value(names[i], event.getState()[i])));
                }
            }
            write(event.getEntity(), "created", event.getId(), changes);
        }
    }

    @Override
    public void onPostUpdate(PostUpdateEvent event) {
        if (!audited(event.getEntity()) || event.getOldState() == null) {
            return;
        }
        Map<String, Object> changes = new TreeMap<>();
        String[] names = event.getPersister().getPropertyNames();
        int[] dirty = event.getDirtyProperties();
        if (dirty == null) {
            return;
        }
        for (int i : dirty) {
            if (keep(names[i])) {
                changes.put(names[i], Arrays.asList(value(names[i], event.getOldState()[i]), value(names[i], event.getState()[i])));
            }
        }
        if (!changes.isEmpty()) {
            write(event.getEntity(), "updated", event.getId(), changes);
        }
    }

    @Override
    public void onPostDelete(PostDeleteEvent event) {
        if (audited(event.getEntity())) {
            write(event.getEntity(), "deleted", event.getId(), Map.of());
        }
    }

    @Override
    public boolean requiresPostCommitHandling(EntityPersister persister) {
        return false;
    }

    private void write(Object entity, String event, Object id, Map<String, Object> changes) {
        UUID establishment = null;
        if (entity instanceof TenantOwned owned) {
            establishment = owned.getEstablishmentId();
        } else if (entity instanceof Membership membership) {
            establishment = membership.getEstablishment().getId();
        }
        audit.record(establishment, event, entity.getClass().getSimpleName(), String.valueOf(id), changes);
    }

    private boolean audited(Object entity) {
        return entity.getClass().isAnnotationPresent(Audited.class);
    }

    private boolean keep(String property) {
        return !SKIPPED.contains(property);
    }

    /** Secrets are never written; related rows are written as their id. */
    private Object value(String property, Object value) {
        String name = property.toLowerCase();
        if (name.contains("password") || name.contains("secret") || name.contains("token")) {
            return value == null ? null : "••••";
        }
        if (value instanceof BaseEntity entity) {
            return entity.getId();
        }
        if (value instanceof PersistentCollection<?> || value instanceof Collection<?>) {
            return null;
        }
        if (value instanceof Enum<?> e) {
            return e.name();
        }
        return value instanceof Number || value instanceof Boolean ? value : String.valueOf(value);
    }
}
