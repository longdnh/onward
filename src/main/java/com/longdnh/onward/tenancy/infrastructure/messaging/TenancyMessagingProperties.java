package com.longdnh.onward.tenancy.infrastructure.messaging;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/**
 * exchange: the durable topic exchange membership events are published to. Consumers (the Incident service) bind
 * their own queues to it; the exchange name and the routing keys in MembershipEventMessages are the contract.
 */
@Validated
@ConfigurationProperties(prefix = "app.messaging.account")
public record TenancyMessagingProperties(@NotBlank @DefaultValue("onward.account") String exchange) {
}
