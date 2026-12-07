package com.longdnh.onward.outbox;

import java.time.Duration;

import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * The poll interval itself is read by the {@code @Scheduled} annotations in {@link OutboxPublisher} as
 * {@code app.outbox.poll-interval} (ISO-8601, default PT0.5S) and {@code app.outbox.cleanup-cron}.
 *
 * @param batchSize rows taken per poll; one broker round trip confirms the whole batch
 * @param confirmTimeout how long to wait for the broker to confirm a batch before leaving it for the next poll
 * @param retention how long published rows are kept for inspection before the daily cleanup deletes them
 */
@Validated
@ConfigurationProperties(prefix = "app.outbox")
public record OutboxProperties(
        @Min(1) @Max(1000) @DefaultValue("100") int batchSize,
        @NotNull @DurationMin(inclusive = false) @DefaultValue("5s") Duration confirmTimeout,
        @NotNull @DurationMin(inclusive = false) @DefaultValue("7d") Duration retention) {
}
