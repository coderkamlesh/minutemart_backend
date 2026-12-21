# ADR 0005 — Warehouse staff assignments and identity roles

Warehouse owns assignments, not identity roles. An administrator can assign an account once per warehouse. Deactivation retains the row. Each committed version has a history snapshot and a WarehouseStaffChangedEvent. Assignment writes lock the warehouse before validating the current version. Grants also check the active account through identity::api. There is no cross-module foreign key or atomic business write.

The warehouse listener reconciles identity roles after commit. It locks the identity account before reading all current active assignments, so duplicate, delayed and concurrent deliveries converge without relying on event order. A manager and a non-manager assignment at different warehouses require both roles. Only the last active assignment of each kind removes that role. Other identity roles are untouched. Only identity data is written during reconciliation.

Incomplete publications at least five minutes old are retried every five minutes. Investigate persistent failures against the account and assignment history. If a grant is pending for a blocked account, restore eligibility or deactivate the assignment. Replay computes the current desired roles again.

JWT claims may lag until refresh. Staff operations must use the authenticated account and WarehouseStaffAccess.requireAssignment in their transaction. A global role alone never grants warehouse access. An inactive warehouse prevents operations without destroying assignments. Staff administration remains ADMIN-only.
