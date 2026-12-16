CREATE SCHEMA IF NOT EXISTS notification;

CREATE TABLE notification.notification_message (
    id UUID NOT NULL,
    order_id UUID NOT NULL,
    milestone VARCHAR(32) NOT NULL,
    recipient VARCHAR(32) NOT NULL,
    channel VARCHAR(16) NOT NULL,
    body TEXT NOT NULL,
    status VARCHAR(16) NOT NULL,
    attempts INTEGER NOT NULL,
    next_attempt_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    sent_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT pk_notification_message PRIMARY KEY (id),
    CONSTRAINT uq_notification_message UNIQUE (order_id, milestone, recipient, channel),
    CONSTRAINT chk_notification_milestone CHECK (milestone IN ('ORDER_CONFIRMED', 'ORDER_READY', 'REFUND_COMPLETED')),
    CONSTRAINT chk_notification_channel CHECK (channel IN ('LOG')),
    CONSTRAINT chk_notification_status CHECK (status IN ('PENDING', 'SENT', 'ABANDONED')),
    CONSTRAINT chk_notification_attempts CHECK (attempts BETWEEN 0 AND 5),
    CONSTRAINT chk_notification_state CHECK (
        (status = 'PENDING') = (next_attempt_at IS NOT NULL)
        AND (status = 'SENT') = (sent_at IS NOT NULL))
);

CREATE INDEX idx_notification_due ON notification.notification_message (next_attempt_at)
    WHERE status = 'PENDING';
CREATE INDEX idx_notification_retention ON notification.notification_message (created_at)
    WHERE status IN ('SENT', 'ABANDONED');
