package com.nanya.platform.core.audit;

import java.lang.annotation.*;

/** Every creation, change and deletion of this entity is written to the audit log. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Audited {
}
