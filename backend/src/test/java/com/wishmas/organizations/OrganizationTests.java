package com.wishmas.organizations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.transaction.support.TransactionTemplate;

/** Organization creation, listing, visibility and editing rules. */
class OrganizationTests extends OrganizationIntegrationTest {

    @Autowired
    TransactionTemplate tx;

    // ---------------------------------------------------------------- creation

    @Test
    void creatorBecomesOwnerAndTheOwnerMembershipExists() throws Exception {
        Account alice = newAccount();

        mvc.perform(postAs(alice, "/api/v1/organizations", json(
                        "name", "Acme Corp", "type", "COMPANY", "description", "Our team", "visibility", "PRIVATE")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Acme Corp"))
                .andExpect(jsonPath("$.slug").value(startsWith("acme-corp")))
                .andExpect(jsonPath("$.type").value("COMPANY"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.currentUserRole").value("OWNER"))
                .andExpect(jsonPath("$.ownerId").value(alice.id().toString()))
                .andExpect(jsonPath("$.memberCount").value(1))
                .andExpect(jsonPath("$.permissions.canArchive").value(true))
                .andExpect(jsonPath("$.permissions.canLeave").value(false));

        assertThat(jdbc.queryForObject(
                        "select count(*) from memberships m join organizations o on o.id = m.organization_id"
                                + " where o.name = 'Acme Corp' and m.user_id = ? and m.role = 'OWNER' and m.status = 'ACTIVE'",
                        Integer.class, alice.id()))
                .isEqualTo(1);
    }

    @Test
    void theOwnerAndSlugCannotBeChosenByTheClient() throws Exception {
        Account alice = newAccount();
        Account mallory = newAccount();

        // Extra properties naming someone else as owner, or forcing a slug, are not part of the contract.
        mvc.perform(postAs(mallory, "/api/v1/organizations", """
                        {"name":"Hijack Inc","type":"COMPANY","ownerId":"%s","userId":"%s","slug":"admin-panel","role":"OWNER"}
                        """.formatted(alice.id(), alice.id())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ownerId").value(mallory.id().toString()))
                .andExpect(jsonPath("$.slug").value(startsWith("hijack-inc")));

        assertThat(jdbc.queryForObject(
                        "select count(*) from memberships m join organizations o on o.id = m.organization_id where o.name = 'Hijack Inc' and m.user_id = ?",
                        Integer.class, alice.id()))
                .isZero();
    }

    @Test
    void organizationsWithTheSameNameGetDistinctSlugs() throws Exception {
        Account alice = newAccount();
        Account bob = newAccount();
        String name = "Slug Test " + UUID.randomUUID().toString().substring(0, 6);

        UUID first = createOrg(alice, name, "COMPANY", "PRIVATE");
        UUID second = createOrg(bob, name, "COMPANY", "PRIVATE");

        String slugA = jdbc.queryForObject("select slug from organizations where id = ?", String.class, first);
        String slugB = jdbc.queryForObject("select slug from organizations where id = ?", String.class, second);
        assertThat(slugA).isNotEqualTo(slugB);
        assertThat(slugB).startsWith(slugA);
    }

    @Test
    void accentsAndSymbolsProduceASafeSlug() throws Exception {
        Account alice = newAccount();
        mvc.perform(postAs(alice, "/api/v1/organizations", orgBody("Café  Münch!! 2026", "COMMUNITY", "PRIVATE")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value(startsWith("cafe-munch-2026")));
    }

    @Test
    void invalidInputIsRejectedWithFieldErrors() throws Exception {
        Account alice = newAccount();
        for (String body : new String[] {
            "{\"name\":\"x\",\"type\":\"COMPANY\"}",
            "{\"name\":\"Fine name\",\"type\":\"NOT_A_TYPE\"}",
            "{\"type\":\"COMPANY\"}",
            "{\"name\":\"<script>\",\"type\":\"COMPANY\"}",
            "{\"name\":\"Fine name\",\"type\":\"COMPANY\",\"logoUrl\":\"http://insecure.example/logo.png\"}",
            "{\"name\":\"Fine name\",\"type\":\"COMPANY\",\"logoUrl\":\"javascript:alert(1)\"}",
            "{\"name\":\"Fine name\",\"type\":\"COMPANY\",\"websiteUrl\":\"https://user:pass@evil.example\"}",
            "{\"name\":\"Fine name\",\"type\":\"COMPANY\",\"contactEmail\":\"not-an-email\"}",
        }) {
            mvc.perform(postAs(alice, "/api/v1/organizations", body)).andExpect(status().isBadRequest());
        }
        assertThat(jdbc.queryForObject("select count(*) from memberships where user_id = ?", Integer.class, alice.id())).isZero();
    }

    @Test
    void aUserCanOwnOnlyALimitedNumberOfOrganizations() throws Exception {
        Account alice = newAccount();
        for (int i = 0; i < OrganizationService.MAX_OWNED_ORGANIZATIONS; i++) {
            createPrivateOrg(alice);
        }
        mvc.perform(postAs(alice, "/api/v1/organizations", orgBody("One too many", "COMPANY", "PRIVATE")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));
    }

    @Test
    void requestsWithoutAValidTokenAreRejected() throws Exception {
        mvc.perform(post("/api/v1/organizations").contentType(MediaType.APPLICATION_JSON).content(orgBody("No auth", "COMPANY", "PRIVATE")))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/organizations")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/organizations/" + UUID.randomUUID())).andExpect(status().isUnauthorized());
    }

    // ---------------------------------------------------------------- atomicity and database guarantees

    @Test
    void theDatabaseRefusesToCommitAnOrganizationWithoutAnActiveOwner() {
        UUID orphan = UUID.randomUUID();
        assertThatThrownBy(() -> tx.executeWithoutResult(status -> jdbc.update(
                        "insert into organizations (id, name, slug, type, created_at, updated_at) values (?, 'Orphan', ?, 'COMPANY', now(), now())",
                        orphan, "orphan-" + orphan.toString().substring(0, 8))))
                .hasMessageContaining("must have exactly one active owner");
        assertThat(jdbc.queryForObject("select count(*) from organizations where id = ?", Integer.class, orphan)).isZero();
    }

    @Test
    void anOrganizationCanNeverLoseItsOwnerAtTheDatabaseLevel() throws Exception {
        Account alice = newAccount();
        UUID org = createPrivateOrg(alice);

        assertThatThrownBy(() -> tx.executeWithoutResult(s -> jdbc.update(
                        "update memberships set role = 'MEMBER' where organization_id = ? and role = 'OWNER'", org)))
                .hasMessageContaining("must have exactly one active owner");
        assertThatThrownBy(() -> tx.executeWithoutResult(s -> jdbc.update(
                        "update memberships set status = 'LEFT', left_at = now() where organization_id = ? and role = 'OWNER'", org)))
                .hasMessageContaining("must have exactly one active owner");
        assertThat(membershipRole(org, alice)).isEqualTo("OWNER");
    }

    @Test
    void duplicateMembershipsSecondOwnersAndDuplicateSlugsAreRejectedByConstraints() throws Exception {
        Account alice = newAccount();
        Account bob = newAccount();
        UUID org = createPrivateOrg(alice);
        addMember(org, bob, "MEMBER");

        assertThatThrownBy(() -> addMember(org, bob, "MEMBER")).hasMessageContaining("uq_memberships_org_user");
        assertThatThrownBy(() -> addMember(org, alice, "ADMIN")).hasMessageContaining("uq_memberships_org_user");

        Account carol = newAccount();
        assertThatThrownBy(() -> addMember(org, carol, "OWNER")).hasMessageContaining("uq_memberships_single_owner");

        String slug = jdbc.queryForObject("select slug from organizations where id = ?", String.class, org);
        assertThatThrownBy(() -> jdbc.update(
                        "insert into organizations (id, name, slug, type, created_at, updated_at) values (gen_random_uuid(), 'Dup', ?, 'COMPANY', now(), now())",
                        slug))
                .hasMessageContaining("uq_organizations_slug");
        assertThatThrownBy(() -> jdbc.update(
                        "insert into organizations (id, name, slug, type, created_at, updated_at) values (gen_random_uuid(), 'Bad', 'Not A Slug', 'COMPANY', now(), now())"))
                .hasMessageContaining("ck_organizations_slug_format");
    }

    // ---------------------------------------------------------------- listing and multiple memberships

    @Test
    void aUserBelongsToSeveralOrganizationsAndSeesOnlyTheirActiveOnes() throws Exception {
        Account alice = newAccount();
        Account bob = newAccount();
        UUID company = createOrg(alice, "Alice Company", "COMPANY", "PRIVATE");
        UUID friends = createOrg(bob, "Friends " + UUID.randomUUID().toString().substring(0, 4), "PRIVATE_GROUP", "PRIVATE");
        UUID family = createOrg(bob, "Family " + UUID.randomUUID().toString().substring(0, 4), "PRIVATE_GROUP", "PRIVATE");
        UUID suspendedOne = createOrg(bob, "Suspended " + UUID.randomUUID().toString().substring(0, 4), "COMMUNITY", "PRIVATE");
        UUID leftOne = createOrg(bob, "Left " + UUID.randomUUID().toString().substring(0, 4), "COMMUNITY", "PRIVATE");
        UUID strangers = createPrivateOrg(bob);

        addMember(friends, alice, "ADMIN");
        addMember(family, alice, "MEMBER");
        addMember(suspendedOne, alice, "MEMBER", "SUSPENDED");
        addMember(leftOne, alice, "MEMBER", "LEFT");

        mvc.perform(getAs(alice, "/api/v1/organizations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(company.toString(), friends.toString(), family.toString())))
                .andExpect(jsonPath("$[?(@.id == '" + friends + "')].role").value("ADMIN"))
                .andExpect(jsonPath("$[?(@.id == '" + family + "')].role").value("MEMBER"))
                .andExpect(jsonPath("$[?(@.id == '" + friends + "')].memberCount").value(2))
                .andExpect(jsonPath("$[?(@.id == '" + strangers + "')]").isEmpty());
    }

    // ---------------------------------------------------------------- tenant isolation

    @Test
    void aPrivateOrganizationIsInvisibleToOutsidersAndEveryEndpointSaysNotFound() throws Exception {
        Account owner = newAccount();
        Account outsider = newAccount();
        UUID org = createPrivateOrg(owner);
        String base = "/api/v1/organizations/" + org;

        mvc.perform(getAs(outsider, base)).andExpect(status().isNotFound());
        mvc.perform(getAs(outsider, base + "/members")).andExpect(status().isNotFound());
        mvc.perform(getAs(outsider, base + "/members/me")).andExpect(status().isNotFound());
        mvc.perform(putAs(outsider, base, orgBodyFull("Taken Over"))).andExpect(status().isNotFound());
        mvc.perform(putAs(outsider, base + "/status", "{\"status\":\"ARCHIVED\"}")).andExpect(status().isNotFound());
        mvc.perform(postAs(outsider, base + "/leave", "{}")).andExpect(status().isNotFound());

        // Existence is not revealed: unknown and forbidden look identical.
        mvc.perform(getAs(outsider, "/api/v1/organizations/" + UUID.randomUUID())).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select name from organizations where id = ?", String.class, org)).doesNotContain("Taken Over");
    }

    @Test
    void aPublicOrganizationShowsOnlyBasicDetailsToNonMembers() throws Exception {
        Account owner = newAccount();
        Account visitor = newAccount();
        UUID org = createOrg(owner, "Open Community", "COMMUNITY", "PUBLIC");
        jdbc.update("update organizations set contact_email = 'private@example.com' where id = ?", org);

        mvc.perform(getAs(visitor, "/api/v1/organizations/" + org))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Open Community"))
                .andExpect(jsonPath("$.currentUserRole").doesNotExist())
                .andExpect(jsonPath("$.contactEmail").doesNotExist())
                .andExpect(jsonPath("$.ownerId").doesNotExist())
                .andExpect(jsonPath("$.permissions.canUpdateDetails").value(false))
                .andExpect(jsonPath("$.permissions.canViewMembers").value(false));

        mvc.perform(getAs(visitor, "/api/v1/organizations/" + org + "/members")).andExpect(status().isForbidden());
        mvc.perform(putAs(visitor, "/api/v1/organizations/" + org, orgBodyFull("Mine now"))).andExpect(status().isForbidden());
        mvc.perform(getAs(visitor, "/api/v1/organizations")).andExpect(jsonPath("$", hasSize(0)));
    }

    // ---------------------------------------------------------------- updating

    @Test
    void ownerAndAdminCanEditDetailsButOrdinaryMembersCannot() throws Exception {
        Account owner = newAccount();
        Account admin = newAccount();
        Account member = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, admin, "ADMIN");
        addMember(org, member, "MEMBER");
        String path = "/api/v1/organizations/" + org;

        mvc.perform(putAs(member, path, orgBodyFull("Member Edit"))).andExpect(status().isForbidden());

        mvc.perform(putAs(admin, path, orgBodyFull("Admin Edit")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Admin Edit"))
                .andExpect(jsonPath("$.description").value("New description"));

        mvc.perform(putAs(owner, path, orgBodyFull("Owner Edit"))).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Owner Edit"));
        assertThat(jdbc.queryForObject("select name from organizations where id = ?", String.class, org)).isEqualTo("Owner Edit");
    }

    @Test
    void onlyTheOwnerCanChangeTypeAndVisibilityAndTheSlugNeverChanges() throws Exception {
        Account owner = newAccount();
        Account admin = newAccount();
        UUID org = createOrg(owner, "Stable Slug Co", "COMPANY", "PRIVATE");
        addMember(org, admin, "ADMIN");
        String path = "/api/v1/organizations/" + org;
        String slug = jdbc.queryForObject("select slug from organizations where id = ?", String.class, org);

        String toPublic = json("name", "Stable Slug Co", "type", "COMPANY", "visibility", "PUBLIC");
        String toGroup = json("name", "Stable Slug Co", "type", "PRIVATE_GROUP", "visibility", "PRIVATE");
        mvc.perform(putAs(admin, path, toPublic)).andExpect(status().isForbidden());
        mvc.perform(putAs(admin, path, toGroup)).andExpect(status().isForbidden());

        mvc.perform(putAs(owner, path, json("name", "Renamed Entirely", "type", "PRIVATE_GROUP", "visibility", "PUBLIC", "slug", "evil")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("PRIVATE_GROUP"))
                .andExpect(jsonPath("$.visibility").value("PUBLIC"))
                .andExpect(jsonPath("$.slug").value(slug));
    }

    @Test
    void archivedOrganizationsAreReadOnlyUntilTheOwnerRestoresThem() throws Exception {
        Account owner = newAccount();
        Account admin = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, admin, "ADMIN");
        String path = "/api/v1/organizations/" + org;

        mvc.perform(putAs(admin, path + "/status", "{\"status\":\"ARCHIVED\"}")).andExpect(status().isForbidden());
        mvc.perform(putAs(owner, path + "/status", "{\"status\":\"ARCHIVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.permissions.canUpdateDetails").value(false))
                .andExpect(jsonPath("$.permissions.canArchive").value(true));

        mvc.perform(putAs(owner, path, orgBodyFull("Edit while archived"))).andExpect(status().isUnprocessableContent());
        mvc.perform(getAs(admin, path)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ARCHIVED"));

        mvc.perform(putAs(owner, path + "/status", "{\"status\":\"ACTIVE\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));
        mvc.perform(putAs(owner, path, orgBodyFull("Edit after restore"))).andExpect(status().isOk());
    }

    @Test
    void aSuspendedOrganizationCannotBeLiftedByItsOwner() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        jdbc.update("update organizations set status = 'SUSPENDED' where id = ?", org);

        mvc.perform(putAs(owner, "/api/v1/organizations/" + org + "/status", "{\"status\":\"ACTIVE\"}")).andExpect(status().isUnprocessableContent());
        mvc.perform(putAs(owner, "/api/v1/organizations/" + org, orgBodyFull("Nope"))).andExpect(status().isUnprocessableContent());
        mvc.perform(putAs(owner, "/api/v1/organizations/" + org + "/status", "{\"status\":\"SUSPENDED\"}")).andExpect(status().isUnprocessableContent());
    }

    private String orgBodyFull(String name) {
        return json("name", name, "type", "COMPANY", "visibility", "PRIVATE", "description", "New description");
    }
}
