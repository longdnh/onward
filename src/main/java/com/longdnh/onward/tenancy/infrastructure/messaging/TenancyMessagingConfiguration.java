package com.longdnh.onward.tenancy.infrastructure.messaging;

import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import lombok.extern.slf4j.Slf4j;

/**
 * Account owns the membership exchange and declares it; consumers declare their own queues and bindings.
 * Unlike the auth exchange this one is unconditional: membership events always go through the outbox, and
 * publishing to an exchange that does not exist makes the broker close the channel, so the outbox would stall.
 * As a bean the exchange is also re-declared by Spring AMQP on every new connection, e.g. after a broker restart.
 */
@Slf4j
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(TenancyMessagingProperties.class)
public class TenancyMessagingConfiguration {

    @Bean
    TopicExchange accountExchange(TenancyMessagingProperties properties) {
        return ExchangeBuilder.topicExchange(properties.exchange()).durable(true).build();
    }

    /** Declares at startup rather than on the first connection, so a misconfigured broker shows in the log early. */
    @Bean
    ApplicationRunner declareAccountExchange(AmqpAdmin amqpAdmin, TopicExchange accountExchange) {
        return args -> {
            try {
                amqpAdmin.declareExchange(accountExchange);
                log.info("Declared RabbitMQ exchange '{}'", accountExchange.getName());
            } catch (AmqpException exception) {
                // Not fatal: unpublished rows wait in the outbox, and the exchange is declared on the next connection.
                log.warn("RabbitMQ unavailable at startup; exchange '{}' not declared yet: {}",
                        accountExchange.getName(), exception.getClass().getName());
            }
        };
    }
}
