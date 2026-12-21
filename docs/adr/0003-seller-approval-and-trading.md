# ADR 0003 — Seller approval and trading authorization

## Decision

Seller owns approval and trading eligibility. Identity owns account roles. Seller already depends on Identity for applicant sessions. To avoid the reverse dependency, a seller-side listener consumes the committed SellerApprovedEvent and invokes identity::api through SellerRoleApi. The approval transaction writes the status, history and persistent event publication. The listener transaction writes only Identity business data.

The seller row serializes decisions with onboarding edits. The expected version rejects stale requests. Approval and reactivation require an administrator classification, registered address, current applicable KYC, bank verification with its exact cheque, and an active agreement. The checklist is informational; decisions recheck the authoritative records while locked.

## Delivery and recovery

The listener locks the account before granting SELLER, preserving all existing roles. Repeated delivery is safe. Every five minutes, incomplete approval publications at least five minutes old are eligible for resubmission. Investigate repeatedly failing publications against the owner account and resolve the underlying issue before retry. A committed approval can precede the role grant; refresh the session after the grant to obtain the claim.

## Authorization consequences

SELLER identifies an account that completed approval. Suspension does not revoke the role or terminate unrelated customer sessions. A delayed grant cannot bypass suspension. Seller-initiated trading requires the claim, owner match, current APPROVED status and live eligibility. Internal purchases require the same status and eligibility checks by seller ID. Hold the seller lock in the transaction that makes the decision. Never treat an earlier checklist, approval event or JWT alone as permission to trade.
