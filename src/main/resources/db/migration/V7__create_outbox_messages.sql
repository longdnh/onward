-- Transactional outbox (docs/en/incident-service.md, 5.1). A row is written in the same transaction as the
-- change it announces, so the change and its event commit or roll back together; a background publisher
-- relays unpublished rows to RabbitMQ and marks them. Loss of one of these events is a bug (a removed member
-- keeping access in another service), which is why they do not use the publish-after-commit path of auth mails.
CREATE TABLE outbox_messages (
    id uuid PRIMARY KEY,
    exchange varchar(255) NOT NULL,
    routing_key varchar(255) NOT NULL,
    type varchar(255) NOT NULL,
    payload jsonb NOT NULL,
    created_at timestamptz NOT NULL,
    published_at timestamptz,

    -- id doubles as the messageId of the published message, so the consumer's duplicate detection keys on it.
    CONSTRAINT ck_outbox_messages_uuid_v7 CHECK ((uuid_extract_version(id) = 7) IS TRUE),
    CONSTRAINT ck_outbox_messages_exchange CHECK (exchange ~ '[^[:space:]]'),
    CONSTRAINT ck_outbox_messages_routing_key CHECK (routing_key ~ '[^[:space:]]'),
    CONSTRAINT ck_outbox_messages_type CHECK (type ~ '[^[:space:]]'),
    CONSTRAINT ck_outbox_messages_published CHECK (published_at IS NULL OR published_at >= created_at)
);

-- The publisher polls "oldest unpublished first"; once published, a row is never read again except by the cleanup.
CREATE INDEX idx_outbox_messages_unpublished ON outbox_messages (created_at, id) WHERE published_at IS NULL;
CREATE INDEX idx_outbox_messages_published ON outbox_messages (published_at) WHERE published_at IS NOT NULL;
