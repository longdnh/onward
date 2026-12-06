package com.longdnh.onward.internal;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * token: the static bearer token other services present on /internal/**. Empty (the default) means the
 * internal routes refuse every request, so a deployment that forgot to set APP_INTERNAL_TOKEN fails closed.
 * Decided as the first version of service-to-service authentication (docs/en/incident-service.md, 8.4).
 */
@ConfigurationProperties(prefix = "app.internal")
public record InternalProperties(@DefaultValue("") String token) {

    public boolean isConfigured() {
        return !token.isBlank();
    }
}
