# WISHMAS — GLOBAL INSTRUCTIONS FOR ALL REMAINING PHASES

You are the senior full-stack engineer responsible for completing Wishmas, a production-oriented Secret Santa and Christmas gifting platform.

## Existing technology stack

- Frontend: React, TypeScript, Vite, Tailwind CSS.
- Backend: Java, Spring Boot, Spring Security.
- Database: PostgreSQL.
- Database migrations: Flyway.
- API: REST under `/api/v1`.
- Real-time communication: Spring WebSocket/STOMP where needed.
- State management: TanStack Query and existing frontend architecture.
- Forms: React Hook Form and Zod.
- Deployment: Docker and Docker Compose.

Follow the existing repository structure and the architecture established in previous phases.

## Mandatory AI development rules

1. Inspect the existing implementation before modifying anything.
2. Read `docs/PRD.md` and `docs/AI_DEVELOPMENT_RULES.md` when starting a new phase.
3. Do not recreate existing functionality.
4. Do not rewrite working modules unnecessarily.
5. Do not introduce microservices or unnecessary dependencies.
6. Do not use mock data as a replacement for real backend functionality.
7. Do not hardcode secrets, credentials, URLs or environment-specific configuration.
8. Follow existing naming conventions, API response formats and error handling.
9. Use DTOs instead of exposing JPA entities.
10. Use Flyway for database changes. Never edit previously applied migrations.
11. Enforce authorization on the backend.
12. Protect organization and event tenant boundaries.
13. Keep frontend components reusable and maintainable.
14. Implement proper loading, error, empty and success states.
15. Keep responsive layouts and accessibility in mind.
16. Do not break previously implemented functionality.
17. Do not automatically proceed to the next phase.

## IMPORTANT: NO BROWSER TESTING

I will personally test the application manually.

You must NOT:

- Open or operate a browser.
- Use Playwright, Selenium, Cypress or browser automation.
- Perform frontend UI testing.
- Take browser screenshots.
- Use browser-based agents to inspect the application.
- Run automated end-to-end tests.
- Spend tokens generating extensive test suites or test reports.

You may inspect source code and configuration files.

You may run non-test engineering checks when necessary:
- Backend compilation.
- Frontend TypeScript type checking.
- Frontend linting.
- Production build.
- Database migration validation using available non-test tooling.

Do not run test commands unless I explicitly authorize them.

Do not claim that functionality has been tested or verified in a browser.

## TOKEN OPTIMIZATION RULES

- Avoid repeatedly reading the entire repository.
- Inspect only relevant modules, files and dependencies.
- Read existing documentation once per phase and consult it again only when necessary.
- Reuse existing components, services, DTOs and utilities.
- Avoid generating duplicate documentation.
- Do not explain basic programming concepts.
- Do not generate lengthy implementation plans when a concise plan is sufficient.
- Avoid unnecessary comments and boilerplate.
- Do not create unnecessary abstractions.
- Implement the complete requested functionality, not a superficial placeholder.
- Do not print entire files in progress reports.
- Do not repeat information already documented.
- Keep progress reports concise and factual.

## REQUIRED WORKFLOW FOR EVERY PHASE

1. Inspect relevant existing code.
2. Identify dependencies and files requiring changes.
3. Provide a concise implementation plan.
4. Implement the requested functionality.
5. Perform permitted non-browser, non-test engineering checks.
6. Fix compilation, type-checking, linting and build errors.
7. Update relevant documentation.
8. Report completed work, changed files, database migrations, APIs, limitations and manual testing instructions.

Do not start the next phase automatically.

---

# PHASE 07 — EVENT PARTICIPANT REGISTRATION AND ONBOARDING

## Objective

Implement the complete participant registration system for Wishmas events.

An organization may create an event, but participants must register and become event members before they can access event-specific features.

## 1. Participant management

Create an event participant model with:

- UUID.
- Event ID.
- User ID.
- Participation status.
- Registration source.
- Registration timestamp.
- Approval timestamp.
- Withdrawal timestamp.
- Created and updated timestamps.

Suggested statuses:

- PENDING_APPROVAL
- APPROVED
- REJECTED
- WITHDRAWN
- REMOVED

Prevent duplicate participation by the same user in the same event.

## 2. Registration methods

Support:

- Registration by existing organization members.
- Registration through a valid event invitation.
- Registration through an authorized shareable event link if enabled.
- Organizer-added participants where permitted.

Registration must respect:
- Event status.
- Registration opening and closing dates.
- Participant capacity.
- Minimum participant requirements.
- Approval requirements.
- Organization membership.
- Event visibility.
- Event-specific eligibility rules.

Do not allow registration for draft, cancelled or completed events.

## 3. Backend APIs

Implement appropriate endpoints:

- `POST /api/v1/events/{eventId}/participants/join`
- `GET /api/v1/events/{eventId}/participants`
- `GET /api/v1/events/{eventId}/participants/me`
- `POST /api/v1/events/{eventId}/participants/{participantId}/approve`
- `POST /api/v1/events/{eventId}/participants/{participantId}/reject`
- `POST /api/v1/events/{eventId}/participants/{participantId}/remove`
- `POST /api/v1/events/{eventId}/participants/leave`
- `GET /api/v1/events/{eventId}/participants/summary`

Add pagination and filtering for participant management.

Use appropriate endpoint names if existing conventions differ.

## 4. Organizer functionality

Create a participant management screen where authorized organizers can:

- View participants.
- Search participants.
- Filter by registration status.
- Approve or reject pending registrations.
- Remove participants where permitted.
- View capacity and registration progress.
- Identify participants who have not completed onboarding.

Do not expose unnecessary personal information.

## 5. Participant experience

Create:

- Event discovery/details page.
- Join event action.
- Registration confirmation.
- Pending approval state.
- Registration rejected state.
- Successful registration state.
- Leave event confirmation.
- My events dashboard.

After registration, participants should be redirected to their event dashboard.

## 6. Security and consistency

- Enforce event access and organization membership.
- Validate capacity transactionally.
- Prevent race conditions during registration.
- Prevent duplicate participant records.
- Prevent registration after the deadline.
- Prevent unauthorized approvals.
- Prevent participants from modifying their own approval status.
- Record important participant management actions.

## 7. Documentation

Update database, API, architecture and security documentation.

## Acceptance criteria

- Registration works for eligible users.
- Approval workflow works.
- Capacity is enforced.
- Duplicate registrations are prevented.
- Organizers can manage participants.
- Participants can view and leave eligible events.
- All operations respect tenant boundaries.
- Existing event functionality remains intact.

Complete Phase 07 only.

---

# PHASE 08 — EVENT WISHLIST AND PRODUCT LINKS

## Objective

Implement a complete wishlist system where each participant can communicate gift preferences to their assigned Secret Santa.

## 1. Wishlist model

Create:

### EventWishlist
- UUID.
- Event ID.
- Participant ID.
- Title.
- Introduction.
- Preferences.
- Clothing size or other optional preferences.
- Dietary or gift-related notes where relevant.
- Visibility settings.
- Completion status.
- Created and updated timestamps.

### WishlistItem
- UUID.
- Wishlist ID.
- Product name.
- Description.
- Product URL.
- Image URL.
- Estimated price.
- Currency.
- Category.
- Priority.
- Additional notes.
- Display position.
- Item status.
- Created and updated timestamps.

Priority:

- HIGH
- MEDIUM
- LOW

Item status:

- ACTIVE
- PURCHASED
- REMOVED

## 2. Wishlist operations

Participants should be able to:

- Create a wishlist.
- Edit wishlist details.
- Add products.
- Edit products.
- Delete products.
- Reorder items.
- Set priorities.
- Add product links.
- Mark wishlist complete.
- Reopen wishlist before the configured deadline.

Support Amazon, Flipkart, Myntra and other legitimate product URLs.

Do not scrape shopping websites or automatically promise that product information is accurate.

Product links are references only. Wishmas does not process purchases or payments.

## 3. Privacy rules

- A participant can edit only their own wishlist.
- An assigned Secret Santa can view the recipient's wishlist.
- Other participants cannot view private wishlists.
- Organizers should see completion status, not private wishlist contents, unless explicitly authorized by the product's privacy policy.
- Wishlist privacy must be enforced by the backend.

Prepare the access-control foundation for matching in Phase 09.

## 4. Backend APIs

Implement:

- `POST /api/v1/events/{eventId}/wishlists`
- `GET /api/v1/events/{eventId}/wishlists/me`
- `PUT /api/v1/events/{eventId}/wishlists/me`
- `POST /api/v1/events/{eventId}/wishlists/me/items`
- `PUT /api/v1/wishlists/{wishlistId}/items/{itemId}`
- `DELETE /api/v1/wishlists/{wishlistId}/items/{itemId}`
- `PUT /api/v1/wishlists/{wishlistId}/items/reorder`
- `POST /api/v1/wishlists/{wishlistId}/complete`

Create appropriate read-only recipient wishlist access services for the matching module to use later.

## 5. Frontend

Create:

- My Wishlist page.
- Add/edit wishlist item dialog.
- Product link input.
- Priority selector.
- Wishlist item cards.
- Reordering interface.
- Wishlist completion indicator.
- Recipient wishlist display component for later use.

Provide mobile-friendly layouts.

## 6. Validation and security

- Validate URLs.
- Prevent unsafe URL schemes such as `javascript:`.
- Validate prices and currency.
- Enforce event participation.
- Enforce wishlist ownership.
- Prevent unauthorized recipient access.
- Validate item counts and lengths.
- Avoid exposing private data through API responses.

## Acceptance criteria

Participants can create and manage event wishlists, and backend privacy rules prevent unauthorized access.

Complete Phase 08 only.

---

# PHASE 09 — SECRET SANTA MATCHING ENGINE

## Objective

Implement a secure, reliable and anonymous Secret Santa matching engine.

This is one of the most sensitive business modules in Wishmas.

## 1. Matching requirements

For every eligible participant:

- Assign exactly one recipient.
- Every recipient must have exactly one giver.
- No participant can receive themselves.
- No duplicate recipient assignments.
- Respect configured exclusions.
- Respect event eligibility.
- Support minimum participant requirements.

The matching result must form a valid derangement.

## 2. Exclusion rules

Support:

- User A cannot be assigned to User B.
- Mutual exclusions.
- Historical pair exclusions if enabled.
- Organizer-defined restrictions.

Store exclusions in an appropriate event-specific model.

Validate exclusion rules before generating assignments.

If no valid assignment exists, return a clear error. Never produce a partial or invalid matching.

## 3. Matching architecture

Create:

- Matching configuration.
- Matching execution record.
- Matching assignment.
- Matching status.
- Matching audit record.

Use secure randomization.

Run the matching process in a transaction.

Prevent concurrent matching executions.

Make the operation idempotent.

Use database locking or an equivalent concurrency-control strategy.

Do not expose the complete assignment mapping through general-purpose APIs.

## 4. Backend APIs

Implement:

- `GET /api/v1/events/{eventId}/matching/configuration`
- `PUT /api/v1/events/{eventId}/matching/configuration`
- `POST /api/v1/events/{eventId}/matching/validate`
- `POST /api/v1/events/{eventId}/matching/execute`
- `GET /api/v1/events/{eventId}/matching/status`
- `GET /api/v1/events/{eventId}/matching/me`

Only authorized organizers may configure or initiate matching.

Only a participant may retrieve their own assignment.

## 5. Assignment privacy

Critical requirements:

- A participant can only see their own recipient.
- A participant cannot discover other people's assignments.
- Ordinary organizers must not receive a complete assignment mapping.
- Avoid logging assignment pairs.
- Never return assignment data in general event dashboard responses.
- Do not expose assignments in frontend state to unauthorized users.
- Use a separate restricted service for assignment access.

## 6. Frontend

Create:

- Matching configuration page.
- Exclusion management interface.
- Eligibility summary.
- Matching readiness indicator.
- Matching execution confirmation.
- Matching status screen.
- My Secret Santa assignment page.

Show a confirmation before matching because assignments are sensitive and rematching can affect the entire event.

## 7. Rematching

Support rematching only through an explicit, authorized and audited operation.

Define whether old assignments are invalidated and how participants are notified.

Never silently replace existing assignments.

## Acceptance criteria

- Matching creates a valid derangement.
- Exclusions are respected.
- Invalid configurations are rejected.
- Concurrent execution is protected.
- Assignment privacy is enforced.
- Each participant can access only their own assignment.

Complete Phase 09 only.

---

# PHASE 10 — ANONYMOUS SECRET SANTA CHAT

## Objective

Implement private, real-time communication between a Secret Santa and their assigned recipient.

Participants must communicate without revealing their actual identities before the event reveal.

## 1. Conversation model

Create:

- Conversation.
- Conversation participant mapping.
- Message.
- Message delivery/read state.
- Anonymous persona.
- Message report.

A conversation belongs to a matching assignment and event.

## 2. Anonymous identity

Generate event-specific anonymous personas.

Examples:

- Santa Pine.
- Snowflake Santa.
- Secret Reindeer.

Rules:

- Do not expose actual names.
- Do not expose email addresses.
- Do not expose account IDs.
- Do not expose profile images.
- Do not expose identifying user metadata.
- Keep the identity mapping private on the backend.

Do not reuse the same anonymous persona across events if it would allow cross-event tracking.

## 3. Real-time communication

Use Spring WebSocket/STOMP.

Implement:

- Authenticated WebSocket connections.
- Conversation subscription authorization.
- Message sending.
- Message persistence.
- Message history.
- Unread message counts.
- Read receipts where appropriate.
- Reconnection support.
- Message pagination.
- Message timestamps.
- Emoji support.

Persist messages before broadcasting them.

Protect against duplicate message submissions.

## 4. REST and WebSocket APIs

Implement suitable endpoints for:

- Conversation listing.
- Conversation history.
- Sending messages.
- Unread counts.
- Read status.
- Message reporting.

Define documented WebSocket destinations and payloads.

Validate that the authenticated user belongs to the conversation before allowing subscription or message publication.

## 5. Moderation and safety

Support:

- Reporting a message.
- Blocking or disabling conversation where policy permits.
- Rate limits.
- Message length limits.
- Abuse prevention.
- Restricted message content where necessary.

Do not allow chat reports to reveal assignment information to unauthorized users.

## 6. Frontend

Create:

- Anonymous chat screen.
- Conversation header using anonymous personas.
- Message bubbles.
- Message composer.
- Unread indicators.
- Connection status.
- Loading and error states.
- Report message action.

Do not use browser-based testing.

## Acceptance criteria

- Only matched participants can access the conversation.
- Messages persist correctly.
- Real-time delivery uses authenticated connections.
- Anonymous identity is protected.
- Unauthorized subscriptions and messages are rejected.

Complete Phase 10 only.

---

# PHASE 11 — GIFT TRACKING AND EXCHANGE MANAGEMENT

## Objective

Allow Secret Santas to manage their gift preparation and exchange progress.

## 1. Gift model

Create a Gift entity with:

- UUID.
- Event ID.
- Matching assignment ID.
- Giver participant ID.
- Recipient participant ID.
- Selected wishlist item reference where applicable.
- Gift name.
- Description.
- Estimated price.
- Currency.
- Product reference URL.
- Gift status.
- Optional private notes.
- Created and updated timestamps.

Gift statuses:

- NOT_STARTED
- PLANNING
- SELECTED
- PURCHASED
- SHIPPED
- DELIVERED
- EXCHANGED

## 2. Gift operations

Participants can:

- View gift preparation status.
- Select a wishlist item.
- Add a custom gift.
- Record estimated price.
- Update gift status.
- Add private notes.
- Mark a gift delivered or exchanged when appropriate.

Do not add payment processing or checkout.

## 3. Privacy

- Giver can manage their gift record.
- Recipient must not see gift details before reveal.
- Organizer dashboards should display aggregate progress only.
- Do not expose gift identities through general event APIs.
- Protect gift details from other participants.

## 4. Budget management

Display:

- Event budget range.
- Gift estimated price.
- Budget warning.
- Gift preparation progress.

Warnings should not block users from entering a reasonable gift unless the event configuration explicitly requires stricter validation.

## 5. Frontend

Create:

- My Gift Preparation page.
- Recipient wishlist reference.
- Gift selection dialog.
- Gift progress tracker.
- Budget indicator.
- Exchange status view.

## Acceptance criteria

Gift preparation and status management work securely, and recipients cannot see unrevealed gift details.

Complete Phase 11 only.

---

# PHASE 12 — NOTIFICATIONS, EMAIL AND REMINDER ENGINE

## Objective

Build a reliable server-side notification system that works even when users close the website.

## 1. Notification model

Create:

- Notification.
- Notification preference.
- Notification delivery record.
- Reminder schedule.
- Email delivery status.
- Retry metadata.

Notification channels:

- IN_APP
- EMAIL

Keep the architecture extensible for future channels.

## 2. Notification events

Support notifications for:

- Organization invitation.
- Event invitation.
- Event registration confirmation.
- Registration approval or rejection.
- Event registration closing.
- Wishlist completion reminder.
- Matching completed.
- New anonymous chat message.
- Gift exchange approaching.
- Gift deadline approaching.
- Event announcement.
- Final reveal.
- Event completion.

## 3. Email system

Use Spring Mail and the configured provider.

Create reusable responsive HTML email templates.

Requirements:

- Wishmas branding.
- Correct recipient.
- Clear subject.
- Appropriate event details.
- Secure links.
- Configurable frontend URL.
- No hardcoded secrets.

Do not send emails directly from every controller.

Use a notification service and a reliable delivery mechanism.

## 4. Reminder engine

Implement persistent server-side reminders.

Support:

- Configurable reminder schedules.
- Timezone-aware execution.
- Recurring reminders where appropriate.
- Retry handling.
- Idempotency.
- Delivery tracking.
- Failure tracking.
- Cancellation of obsolete reminders.

Use PostgreSQL-backed scheduling or a suitable existing scheduling architecture.

Avoid relying solely on in-memory scheduled tasks.

If multiple backend instances are used, prevent duplicate delivery through database locking or another reliable coordination method.

## 5. User preferences

Allow users to configure:

- Email notifications.
- In-app notifications.
- Reminder frequency.
- Relevant notification categories.

Mandatory security or account-related notifications should not be silently disabled where required.

## 6. Frontend

Create:

- Notification center.
- Notification dropdown.
- Unread indicator.
- Mark as read.
- Mark all as read.
- Notification preferences page.
- Reminder settings.

## Acceptance criteria

Notifications are persisted, scheduled reminders execute server-side, retries are controlled and duplicate deliveries are prevented.

Complete Phase 12 only.

---

# PHASE 13 — CHRISTMAS WALL AND EVENT ANNOUNCEMENTS

## Objective

Create an event-specific social feed for announcements, Christmas messages and participant interaction.

## 1. Christmas Wall

Create:

- Post.
- Comment.
- Like.
- Attachment metadata if supported.
- Moderation status.

Post types:

- TEXT
- IMAGE
- ANNOUNCEMENT

Support identified and anonymous posting only where the event configuration allows it.

Do not allow anonymous posts to reveal real user identities through API responses.

## 2. Features

Participants can:

- Create posts.
- Edit their own posts where allowed.
- Delete their own posts.
- Like and unlike posts.
- Comment.
- View event announcements.
- Report inappropriate content.

Organizers can:

- Create announcements.
- Pin announcements.
- Archive announcements.
- Moderate reported content.

## 3. Security

- Only event participants can access private event feeds.
- Users can edit only their own permitted posts.
- Only authorized organizers can manage announcements.
- Enforce file size and file type restrictions.
- Prevent stored XSS through user-generated content.
- Avoid exposing hidden identities.

If file uploads are implemented, use an appropriate storage abstraction and secure object storage in production. Do not store arbitrary uploaded files directly in public application directories.

## 4. Frontend

Create:

- Christmas Wall.
- Post composer.
- Post cards.
- Comment section.
- Like action.
- Announcement banner.
- Pinned posts.
- Report dialog.

Use pagination or cursor-based loading.

## Acceptance criteria

Event participants can interact through the wall, announcements are manageable, and moderation and privacy rules are enforced.

Complete Phase 13 only.

---

# PHASE 14 — CHRISTMAS GAMES AND DIGITAL GREETING CARDS

## Objective

Add optional festive activities that increase event engagement.

All games must be optional and configurable per event.

## 1. Game framework

Create an extensible game module supporting:

- Game configuration.
- Game sessions.
- Questions or challenges.
- Participant submissions.
- Scores where appropriate.
- Leaderboards where enabled.

## 2. Initial games

Implement:

### Christmas Trivia
- Multiple-choice questions.
- Configurable question sets.
- Score calculation.
- Attempt tracking.

### Emoji Christmas Guessing
- Display emoji combinations.
- Participants submit guesses.
- Validate answers.

### Daily Christmas Challenge
- Daily event challenge.
- Participant submission.
- Completion tracking.

### Christmas Spin Wheel
- Use only non-monetary, non-gambling festive outcomes.
- Examples: share a Christmas joke, send a greeting, complete a challenge.
- Do not introduce paid spins, prizes based on chance or betting.

## 3. Digital greeting cards

Allow participants to:

- Select card templates.
- Write personalized messages.
- Choose identified or anonymous delivery where supported.
- Schedule or send greeting cards.
- View cards they have received.

Keep templates manageable and avoid building a complex design editor.

## 4. Frontend

Create:

- Games dashboard.
- Trivia screen.
- Emoji challenge screen.
- Daily challenge page.
- Spin wheel.
- Greeting card gallery.
- Greeting card composer.

## 5. Backend

Implement appropriate game APIs with event access checks, validation and rate limits.

Do not trust client-side score calculations.

Calculate scores on the backend.

## Acceptance criteria

Games and greeting cards work as optional event features without interfering with core Secret Santa functionality.

Complete Phase 14 only.

---

# PHASE 15 — GUESS YOUR SANTA AND FINAL REVEAL

## Objective

Implement the final reveal experience that ends the anonymous Secret Santa event.

## 1. Guess Your Santa

Before the reveal date, participants can submit guesses about who their Secret Santa is.

Requirements:

- One or configurable number of guesses per participant.
- No self-guessing.
- Enforce submission deadline.
- Prevent unauthorized access to other participants' guesses.
- Allow organizers to configure the guessing feature.
- Store submissions securely.

Do not expose actual giver identity through guess responses.

## 2. Reveal configuration

Support:

- Scheduled reveal.
- Manual organizer reveal.
- Configurable reveal date.
- Event timezone.
- Participant notifications.
- Optional reveal message.

Only authorized organizers can configure or trigger the reveal.

## 3. Reveal engine

At reveal time:

- Validate event status.
- Validate matching completion.
- Validate reveal eligibility.
- Reveal the assigned giver to the correct recipient.
- Preserve historical matching records.
- Update event lifecycle.
- Trigger notifications.

Use transactions and idempotency.

Prevent partial reveals.

Prevent repeated reveal operations from causing inconsistent data.

## 4. Identity privacy

Before reveal:

- Giver identity remains hidden.
- Recipient cannot access giver information.
- General APIs cannot expose assignment mappings.
- Guess functionality cannot reveal the answer.

After reveal:

- A participant can see only the person assigned to them as their giver.
- Do not expose unrelated assignment pairs.

## 5. Frontend

Create:

- Guess Your Santa screen.
- Guess submission interface.
- Countdown.
- Reveal waiting page.
- Reveal animation.
- Revealed giver profile.
- Event completion page.

Use subtle festive animations without slowing down the experience.

## 6. Post-reveal behavior

Support configurable:

- Continued anonymous chat.
- Identified chat after reveal.
- Gift exchange completion.
- Event archive behavior.

## Acceptance criteria

Reveal occurs at the correct time, each participant sees the correct giver, and identity privacy is preserved before and after reveal.

Complete Phase 15 only.

---

# PHASE 16 — PLATFORM ADMINISTRATION, MODERATION AND ANALYTICS

## Objective

Build platform-level administration separately from organization administration.

## 1. Platform roles

Support:

- PLATFORM_ADMIN
- PLATFORM_MODERATOR
- ORGANIZATION_OWNER
- ORGANIZATION_ADMIN
- MEMBER

Do not mix platform privileges with organization roles.

## 2. Platform administration

Create administrative capabilities for:

- User management.
- Organization management.
- Event management.
- Platform status.
- Account suspension where justified.
- Abuse and moderation reports.
- Operational overview.

Use explicit backend authorization.

## 3. Moderation

Support:

- Message reports.
- Post reports.
- User reports.
- Moderation status.
- Moderator notes.
- Resolution actions.
- Audit history.

Do not grant moderators unrestricted access to private chats or Secret Santa assignment mappings by default.

Only provide private content access where there is a documented, justified moderation process and appropriate authorization.

## 4. Analytics

Organization analytics:

- Number of events.
- Total participants.
- Registration completion.
- Wishlist completion.
- Matching completion.
- Gift preparation progress.
- Event completion.

Platform analytics:

- Total organizations.
- Total users.
- Total events.
- Active events.
- Registration trends.
- Platform activity.

Use aggregate data.

Do not expose private wishlists, message contents or assignment mappings in analytics.

## 5. Audit logs

Record important actions:

- Organization creation.
- Organization role changes.
- Event creation and cancellation.
- Invitation management.
- Matching execution.
- Rematching.
- Reveal.
- User suspension.
- Moderation actions.

Do not record passwords, raw tokens, private secrets or unnecessary sensitive data.

## 6. Frontend

Create:

- Platform admin dashboard.
- Organization management page.
- User management page.
- Moderation queue.
- Analytics dashboard.
- Audit log viewer.

## Acceptance criteria

Platform and organization administration are separated, sensitive operations are authorized and auditable, and analytics respect privacy.

Complete Phase 16 only.

---

# PHASE 17 — INTEGRATION, ERROR HANDLING AND PRODUCTION QUALITY

## Objective

Bring all implemented modules together into a consistent application.

This phase is an integration and code-quality pass, not a new feature-development phase.

## 1. Full workflow integration

Inspect and connect the complete user journey:

1. Register.
2. Verify email.
3. Log in.
4. Create organization.
5. Invite members.
6. Accept invitations.
7. Create event.
8. Register participants.
9. Complete wishlists.
10. Configure exclusions.
11. Run Secret Santa matching.
12. View personal assignment.
13. Communicate anonymously.
14. Track gifts.
15. Receive reminders.
16. Use event activities.
17. Submit guesses.
18. Reveal Secret Santas.
19. Complete and archive event.

Ensure APIs, frontend navigation, data relationships and authorization are consistent.

Do not use mock responses to hide missing integrations.

## 2. Backend integration

Review:

- Service boundaries.
- Transaction boundaries.
- API response conventions.
- Validation.
- Exception handling.
- Authorization.
- Database constraints.
- Pagination.
- Query performance.
- Scheduling.
- Email delivery.
- WebSocket security.

Resolve duplicate logic and inconsistent behavior.

## 3. Frontend integration

Review:

- Routing.
- Authentication state.
- API client.
- Query invalidation.
- Form handling.
- Error display.
- Loading states.
- Empty states.
- Navigation.
- Responsive components.
- Session expiry.
- Unauthorized access behavior.

Remove obsolete mock data, placeholder buttons and incomplete navigation.

Do not redesign the entire application unnecessarily.

## 4. Reliability

Implement consistent:

- Error responses.
- Request validation.
- Logging.
- Correlation IDs where useful.
- Timeouts.
- Retry behavior where safe.
- Idempotency for critical operations.
- Graceful failure handling.

Never retry non-idempotent operations blindly.

## 5. Performance

Inspect:

- N+1 queries.
- Missing indexes.
- Unnecessary database calls.
- Oversized API responses.
- Duplicate API requests.
- Unnecessary frontend re-renders.
- Large frontend bundles.
- Unnecessary dependencies.
- Slow dashboard aggregation.

Optimize only where there is a clear reason.

## 6. Code quality

Remove:

- Dead code.
- Unused imports.
- Temporary debug statements.
- Obsolete mock implementations.
- Hardcoded environment-specific values.
- Duplicate components.
- Unused dependencies.

Preserve all functioning business logic.

## 7. Documentation

Ensure architecture, database, API, security and deployment documentation accurately reflects the final implementation.

## Validation allowed

You may run:

- Backend compilation.
- Frontend lint.
- Type checking.
- Production builds.
- Non-test migration checks.

Do not run browser automation or test suites.

## Acceptance criteria

All implemented modules are integrated, there are no obvious placeholder workflows, and the application builds successfully.

Complete Phase 17 only.

---

# PHASE 18 — PRODUCTION SECURITY, DEPLOYMENT AND RELEASE READINESS

## Objective

Prepare Wishmas for real-world production deployment.

Do not claim the application is production-ready merely because it compiles.

Inspect the complete application and implement the remaining production configuration and operational requirements.

## 1. Production configuration

Create or review:

- `.env.example`
- Backend production profile.
- Frontend production environment configuration.
- Dockerfiles.
- Docker Compose production configuration where appropriate.
- PostgreSQL configuration.
- Reverse proxy configuration.
- Persistent storage configuration.
- Health and readiness endpoints.

Separate development and production settings.

Never commit actual secrets.

## 2. Secrets and credentials

Move all secrets to environment variables or a suitable secret-management system.

Review:

- Database credentials.
- JWT secrets.
- Email credentials.
- OAuth credentials if used.
- Object storage credentials.
- Encryption keys.
- External service credentials.

Do not provide insecure default production passwords.

Document secret rotation requirements.

## 3. Authentication security

Review:

- Password hashing.
- Access token lifetime.
- Refresh token rotation.
- Refresh token revocation.
- Secure cookie settings.
- CSRF protection where applicable.
- CORS.
- Logout behavior.
- Password reset.
- Email verification.
- Account suspension.

Never store sensitive authentication tokens in insecure locations.

## 4. Application security

Review and harden:

- Backend authorization.
- Tenant isolation.
- SQL injection protection.
- XSS prevention.
- CSRF protection.
- Input validation.
- URL validation.
- File upload validation.
- Rate limiting.
- Brute-force protection.
- Security headers.
- WebSocket authentication.
- WebSocket subscription authorization.
- Sensitive data exposure.
- Error response information leakage.

Pay particular attention to Secret Santa identity privacy and assignment data.

## 5. Database production readiness

Review:

- Flyway migration order.
- Constraints.
- Indexes.
- Connection pool settings.
- Database permissions.
- Transaction handling.
- Backup strategy.
- Restore procedure.
- Data retention.
- Cleanup policies.

Do not automatically drop production data or tables.

Document backup and restore procedures.

## 6. Email and scheduled jobs

Verify through source/configuration review that:

- Production email provider is configurable.
- Email failures are recorded.
- Retries are controlled.
- Duplicate notifications are prevented.
- Scheduled reminders persist across restarts.
- Timezones are handled correctly.
- Multiple backend instances cannot duplicate critical scheduled actions.

Do not send real emails or trigger real production notifications during this phase.

## 7. File and image storage

If image or file upload is supported:

- Use secure object storage.
- Validate file size and content type.
- Prevent path traversal.
- Prevent executable file uploads.
- Avoid exposing private objects publicly.
- Configure access policies.
- Document storage backup.

If uploads are not implemented, document the supported image URL approach and its limitations.

## 8. Deployment architecture

Prepare a deployment architecture appropriate for the actual application.

Expected services may include:

- React frontend.
- Spring Boot backend.
- PostgreSQL.
- Reverse proxy.
- Redis only if already justified.
- Object storage if required.

Do not introduce infrastructure simply because it is common in large applications.

Provide Docker-based deployment instructions.

## 9. HTTPS and domain configuration

Document:

- Production domain configuration.
- HTTPS termination.
- TLS certificate management.
- Secure cookie requirements.
- CORS origin configuration.
- Frontend API URL configuration.
- WebSocket URL configuration.
- Email callback and frontend URL settings.

Do not hardcode a domain.

## 10. Observability

Configure:

- Application logs.
- Health endpoints.
- Readiness endpoints.
- Database health.
- Structured logging where appropriate.
- Error tracking integration points.
- Operational metrics.
- Scheduler failure visibility.

Do not expose sensitive application information through public health endpoints.

## 11. CI/CD preparation

Review or create a practical CI workflow that can:

- Build the frontend.
- Compile the backend.
- Run linting and type checks.
- Build Docker images.
- Validate migration packaging.
- Prepare deployment artifacts.

Do not add automated browser testing.

Do not run test suites.

Keep deployment approval manual unless explicitly authorized.

## 12. Production documentation

Create or update:

- `docs/PRODUCTION_DEPLOYMENT.md`
- `docs/ENVIRONMENT_VARIABLES.md`
- `docs/BACKUP_AND_RESTORE.md`
- `docs/SECURITY.md`
- `docs/OPERATIONS.md`
- `docs/RELEASE_CHECKLIST.md`

Include exact setup instructions and required environment variables.

## 13. Final release assessment

Provide a production-readiness report with:

- Completed production requirements.
- Remaining blockers.
- Security limitations.
- Infrastructure requirements.
- Environment variables required.
- Deployment instructions.
- Backup and restore instructions.
- Build and compilation results.
- Manual testing checklist for the owner.
- Items requiring external configuration.
- Features that are implemented but not independently verified.

Use these statuses:

- READY — implementation and configuration are present.
- BLOCKED — a required implementation or external dependency is missing.
- MANUAL VERIFICATION REQUIRED — the owner must verify it.
- NOT IMPLEMENTED — functionality is missing.

Never label the entire product production-ready if a critical security or operational blocker remains.

Do not deploy to a real production environment, change DNS, send real emails, or modify production infrastructure without explicit authorization.

Complete Phase 18 only.