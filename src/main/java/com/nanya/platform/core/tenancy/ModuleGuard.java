package com.nanya.platform.core.tenancy;

import com.nanya.platform.core.common.BadRequestException;
import com.nanya.platform.core.common.ForbiddenException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/** Refuses requests to a module that is switched off for the establishment. */
@Component
public class ModuleGuard implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        RequiresModule required = AnnotatedElementUtils.findMergedAnnotation(method.getMethod(), RequiresModule.class);
        if (required == null) {
            required = AnnotatedElementUtils.findMergedAnnotation(method.getBeanType(), RequiresModule.class);
        }
        if (required == null) {
            return true;
        }
        CurrentTenant tenant = TenantContext.current()
                .orElseThrow(() -> new BadRequestException(new TenantContext.NoTenantException().getMessage()));
        if (!tenant.has(required.value())) {
            throw new ForbiddenException("Le module « " + required.value().label() + " » n'est pas activé pour cet établissement.");
        }
        return true;
    }
}
