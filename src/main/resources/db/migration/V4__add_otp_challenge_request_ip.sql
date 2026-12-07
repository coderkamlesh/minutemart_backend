-- Add requester IP to otp_challenge for per-source (IP) OTP rate limiting

ALTER TABLE identity.otp_challenge
    ADD COLUMN request_ip VARCHAR(45);

CREATE INDEX idx_otp_challenge_ip_purpose_created
    ON identity.otp_challenge (request_ip, purpose, created_at DESC)
    WHERE request_ip IS NOT NULL;
