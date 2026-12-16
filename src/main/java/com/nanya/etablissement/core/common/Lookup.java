package com.nanya.etablissement.core.common;

import org.springframework.data.repository.CrudRepository;

import java.util.UUID;

/** Loads a row of the current establishment or answers 404 (another establishment's id is "not found"). */
public final class Lookup {
    private Lookup() {
    }

    public static <T> T get(CrudRepository<T, UUID> repository, UUID id, String what) {
        if (id == null) {
            throw new BadRequestException(what + " : identifiant manquant");
        }
        return repository.findById(id).orElseThrow(() -> new NotFoundException(what + " introuvable"));
    }

    public static <T> T optional(CrudRepository<T, UUID> repository, UUID id, String what) {
        return id == null ? null : get(repository, id, what);
    }
}
