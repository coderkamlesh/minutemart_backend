-- Customer preference table

CREATE TABLE customer.customer_preference
(
    id                  UUID                     NOT NULL,
    customer_id         UUID                     NOT NULL,
    preferred_language  VARCHAR(16)              NOT NULL DEFAULT 'en',
    marketing_opt_in    BOOLEAN                  NOT NULL DEFAULT FALSE,
    dietary_preferences JSONB                    NOT NULL DEFAULT '[]'::jsonb,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_customer_preference PRIMARY KEY (id),
    CONSTRAINT uq_customer_preference_customer_id UNIQUE (customer_id),
    CONSTRAINT fk_customer_preference_customer FOREIGN KEY (customer_id)
        REFERENCES customer.customer (id) ON DELETE CASCADE,
    CONSTRAINT chk_customer_preference_language CHECK (preferred_language ~ '^[a-z]{2}(-[A-Z]{2})?$'),
    CONSTRAINT chk_customer_preference_dietary_array CHECK (jsonb_typeof(dietary_preferences) = 'array')
);
