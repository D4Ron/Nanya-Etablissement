package com.nanya.etablissement.core.org;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * What this installation offers, fixed in the server configuration and never in an interface.
 *
 * <ul>
 *   <li>{@code nanya.edition}: ETABLISSEMENT (default; school, academics, finance, university,
 *   preschool, badges and access) or SCHOOL (the NECE learning platform: content, tutor, offers).</li>
 *   <li>{@code nanya.modules.add} / {@code nanya.modules.remove}: modules added to or taken
 *   out of the edition, comma-separated (e.g. {@code add=LEARNING,TUTOR}).</li>
 * </ul>
 * A module outside the installation does not exist for anyone: it is not listed, cannot be
 * switched on, and its endpoints answer 404.
 */
@Component
public class Installation {

    public enum Edition {
        ETABLISSEMENT(EnumSet.of(ModuleKey.SCHOOL, ModuleKey.ACADEMICS, ModuleKey.FINANCE, ModuleKey.UNIVERSITY, ModuleKey.PRESCHOOL, ModuleKey.ACCESS)),
        SCHOOL(EnumSet.of(ModuleKey.LEARNING, ModuleKey.TUTOR));

        private final Set<ModuleKey> modules;

        Edition(Set<ModuleKey> modules) {
            this.modules = modules;
        }
    }

    private final Edition edition;
    private final Set<ModuleKey> modules;

    public Installation(@Value("${nanya.edition:ETABLISSEMENT}") Edition edition,
                        @Value("${nanya.modules.add:}") String add,
                        @Value("${nanya.modules.remove:}") String remove) {
        this.edition = edition;
        Set<ModuleKey> set = EnumSet.copyOf(edition.modules);
        set.addAll(parse(add));
        // Dependencies come along with what is added...
        boolean grew = true;
        while (grew) {
            grew = false;
            for (ModuleKey m : Set.copyOf(set)) {
                grew |= set.addAll(m.requires());
            }
        }
        // ...and what is removed takes away the modules that need it.
        Set<ModuleKey> removed = parse(remove);
        boolean shrank = true;
        while (shrank) {
            shrank = set.removeIf(m -> removed.contains(m) || m.requires().stream().anyMatch(r -> !set.contains(r)));
        }
        this.modules = Collections.unmodifiableSet(set);
    }

    private static Set<ModuleKey> parse(String csv) {
        Set<ModuleKey> set = EnumSet.noneOf(ModuleKey.class);
        if (csv != null) {
            Arrays.stream(csv.split(",")).map(String::trim).filter(s -> !s.isEmpty()).map(s -> ModuleKey.valueOf(s.toUpperCase())).forEach(set::add);
        }
        return set;
    }

    public Edition edition() {
        return edition;
    }

    /** Modules this installation offers. */
    public Set<ModuleKey> modules() {
        return modules;
    }

    public boolean offers(ModuleKey module) {
        return modules.contains(module);
    }

    /** The NECE learning platform (catalogue, tutor, offers, Langues, Success, University online). */
    public boolean learningPlatform() {
        return modules.contains(ModuleKey.LEARNING);
    }

    /** The modules of an establishment that this installation offers. */
    public Set<ModuleKey> visible(Set<ModuleKey> stored) {
        Set<ModuleKey> set = EnumSet.noneOf(ModuleKey.class);
        stored.stream().filter(modules::contains).forEach(set::add);
        return set;
    }
}
