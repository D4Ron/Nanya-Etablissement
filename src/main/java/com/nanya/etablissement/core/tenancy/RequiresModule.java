package com.nanya.etablissement.core.tenancy;

import com.nanya.etablissement.core.org.ModuleKey;

import java.lang.annotation.*;

/** The controller (or method) only works in an establishment where this module is on. */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequiresModule {
    ModuleKey value();
}
