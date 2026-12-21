# ADR 0010 — Physical counts and corrections

Only the assigned keeper records quantities. Snapshot known balances when starting a location or bin count; serialize overlapping scopes at the site. Zero must be explicit. Check the complete balance set and versions on submit and approval. Cancel or reject stale work and recount. No long-lived database lock spans human work.

A different site manager reviews. Approval creates and posts each nonzero count variance once in the count transaction. Standalone corrections require an existing stock ID and a reason. Damage, wastage and expiry are removals; expiry requires an expired lot. Never consume reserved packs. Blocking alone is not disposal. Use original lot volume and ADR 0009 for signed occupancy; the dispatch watermark remains independent. Every action advances history.
