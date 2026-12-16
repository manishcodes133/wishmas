/**
 * Append-only audit trail (Phase 16): {@link com.wishmas.audit.AuditLog} writes inside the audited
 * action's transaction; {@link com.wishmas.audit.AuditReader} serves the platform admin viewer and
 * moderation case histories. Never stores secrets, tokens, contents or assignment pairs.
 */
package com.wishmas.audit;
