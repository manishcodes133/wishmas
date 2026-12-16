package com.wishmas.organizations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

/** Roles, member management and what each membership state is allowed to do. */
class MembershipTests extends OrganizationIntegrationTest {

    private String members(UUID org) {
        return "/api/v1/organizations/" + org + "/members";
    }

    private String roleBody(String role) {
        return "{\"role\":\"" + role + "\"}";
    }

    private String statusBody(String status) {
        return "{\"status\":\"" + status + "\"}";
    }

    // ---------------------------------------------------------------- roles

    @Test
    void theOwnerPromotesAndDemotesBetweenAdminAndMember() throws Exception {
        Account owner = newAccount();
        Account bob = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID bobMembership = addMember(org, bob, "MEMBER");

        mvc.perform(putAs(owner, members(org) + "/" + bobMembership + "/role", roleBody("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
        assertThat(membershipRole(org, bob)).isEqualTo("ADMIN");

        mvc.perform(putAs(owner, members(org) + "/" + bobMembership + "/role", roleBody("MEMBER"))).andExpect(status().isOk());
        assertThat(membershipRole(org, bob)).isEqualTo("MEMBER");
    }

    @Test
    void ownershipCannotBeAssignedThroughTheRoleEndpoint() throws Exception {
        Account owner = newAccount();
        Account bob = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID bobMembership = addMember(org, bob, "ADMIN");

        mvc.perform(putAs(owner, members(org) + "/" + bobMembership + "/role", roleBody("OWNER"))).andExpect(status().isUnprocessableContent());
        assertThat(membershipRole(org, bob)).isEqualTo("ADMIN");
        assertThat(membershipRole(org, owner)).isEqualTo("OWNER");
    }

    @Test
    void anAdminCannotChangeAnyRoleAndCannotTouchTheOwner() throws Exception {
        Account owner = newAccount();
        Account admin = newAccount();
        Account member = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID adminMembership = addMember(org, admin, "ADMIN");
        UUID memberMembership = addMember(org, member, "MEMBER");
        UUID ownerMembership = membershipId(org, owner);

        // Demote or "promote" the owner: refused.
        mvc.perform(putAs(admin, members(org) + "/" + ownerMembership + "/role", roleBody("MEMBER"))).andExpect(status().isForbidden());
        // Promote a regular member: owner-only.
        mvc.perform(putAs(admin, members(org) + "/" + memberMembership + "/role", roleBody("ADMIN"))).andExpect(status().isForbidden());
        // Promote or change themselves.
        mvc.perform(putAs(admin, members(org) + "/" + adminMembership + "/role", roleBody("MEMBER"))).andExpect(status().isForbidden());
        // Remove or suspend the owner.
        mvc.perform(delete(members(org) + "/" + ownerMembership).header(HttpHeaders.AUTHORIZATION, admin.authorization()))
                .andExpect(status().isForbidden());
        mvc.perform(putAs(admin, members(org) + "/" + ownerMembership + "/status", statusBody("SUSPENDED"))).andExpect(status().isForbidden());

        assertThat(membershipRole(org, owner)).isEqualTo("OWNER");
        assertThat(membershipStatus(org, owner)).isEqualTo("ACTIVE");
        assertThat(membershipRole(org, member)).isEqualTo("MEMBER");
        assertThat(membershipRole(org, admin)).isEqualTo("ADMIN");
    }

    @Test
    void aMemberCannotPromoteThemselvesOrManageAnyone() throws Exception {
        Account owner = newAccount();
        Account mallory = newAccount();
        Account other = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID malloryMembership = addMember(org, mallory, "MEMBER");
        UUID otherMembership = addMember(org, other, "MEMBER");

        mvc.perform(putAs(mallory, members(org) + "/" + malloryMembership + "/role", roleBody("ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(putAs(mallory, members(org) + "/" + malloryMembership + "/role", roleBody("OWNER"))).andExpect(status().isForbidden());
        mvc.perform(putAs(mallory, members(org) + "/" + otherMembership + "/role", roleBody("ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(delete(members(org) + "/" + otherMembership).header(HttpHeaders.AUTHORIZATION, mallory.authorization()))
                .andExpect(status().isForbidden());
        mvc.perform(putAs(mallory, members(org) + "/" + otherMembership + "/status", statusBody("SUSPENDED"))).andExpect(status().isForbidden());

        assertThat(membershipRole(org, mallory)).isEqualTo("MEMBER");
        assertThat(membershipStatus(org, other)).isEqualTo("ACTIVE");
    }

    @Test
    void theOwnerCannotChangeTheirOwnRole() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        mvc.perform(putAs(owner, members(org) + "/" + membershipId(org, owner) + "/role", roleBody("MEMBER"))).andExpect(status().isForbidden());
        assertThat(membershipRole(org, owner)).isEqualTo("OWNER");
    }

    // ---------------------------------------------------------------- removal

    @Test
    void ownersRemoveAdminsAndMembersAdminsRemoveOnlyMembers() throws Exception {
        Account owner = newAccount();
        Account admin = newAccount();
        Account otherAdmin = newAccount();
        Account member = newAccount();
        Account member2 = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, admin, "ADMIN");
        UUID otherAdminMembership = addMember(org, otherAdmin, "ADMIN");
        UUID memberMembership = addMember(org, member, "MEMBER");
        UUID member2Membership = addMember(org, member2, "MEMBER");

        mvc.perform(delete(members(org) + "/" + otherAdminMembership).header(HttpHeaders.AUTHORIZATION, admin.authorization()))
                .andExpect(status().isForbidden());
        mvc.perform(delete(members(org) + "/" + memberMembership).header(HttpHeaders.AUTHORIZATION, admin.authorization()))
                .andExpect(status().isNoContent());
        assertThat(membershipStatus(org, member)).isEqualTo("LEFT");

        mvc.perform(delete(members(org) + "/" + otherAdminMembership).header(HttpHeaders.AUTHORIZATION, owner.authorization()))
                .andExpect(status().isNoContent());
        mvc.perform(delete(members(org) + "/" + member2Membership).header(HttpHeaders.AUTHORIZATION, owner.authorization()))
                .andExpect(status().isNoContent());

        // Removed people lose all access at once.
        mvc.perform(getAs(member, "/api/v1/organizations/" + org)).andExpect(status().isNotFound());
        mvc.perform(getAs(otherAdmin, members(org))).andExpect(status().isNotFound());
    }

    @Test
    void theOwnerCanNeverBeRemovedAndNobodyRemovesThemselvesThatWay() throws Exception {
        Account owner = newAccount();
        Account admin = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID adminMembership = addMember(org, admin, "ADMIN");

        mvc.perform(delete(members(org) + "/" + membershipId(org, owner)).header(HttpHeaders.AUTHORIZATION, owner.authorization()))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(delete(members(org) + "/" + adminMembership).header(HttpHeaders.AUTHORIZATION, admin.authorization()))
                .andExpect(status().isUnprocessableContent());
        assertThat(membershipStatus(org, owner)).isEqualTo("ACTIVE");
        assertThat(membershipStatus(org, admin)).isEqualTo("ACTIVE");
    }

    @Test
    void membershipsOfAnotherOrganizationCannotBeReachedThroughMyOrganization() throws Exception {
        Account ownerA = newAccount();
        Account ownerB = newAccount();
        Account victim = newAccount();
        UUID orgA = createPrivateOrg(ownerA);
        UUID orgB = createPrivateOrg(ownerB);
        UUID victimMembership = addMember(orgB, victim, "MEMBER");

        // ownerA is an owner, but of a different tenant: the membership id is looked up inside orgA.
        mvc.perform(delete(members(orgA) + "/" + victimMembership).header(HttpHeaders.AUTHORIZATION, ownerA.authorization()))
                .andExpect(status().isNotFound());
        mvc.perform(putAs(ownerA, members(orgA) + "/" + victimMembership + "/role", roleBody("ADMIN"))).andExpect(status().isNotFound());
        mvc.perform(putAs(ownerA, members(orgA) + "/" + victimMembership + "/status", statusBody("SUSPENDED"))).andExpect(status().isNotFound());
        // And ownerA cannot use orgB's path at all.
        mvc.perform(delete(members(orgB) + "/" + victimMembership).header(HttpHeaders.AUTHORIZATION, ownerA.authorization()))
                .andExpect(status().isNotFound());

        assertThat(membershipRole(orgB, victim)).isEqualTo("MEMBER");
        assertThat(membershipStatus(orgB, victim)).isEqualTo("ACTIVE");
    }

    @Test
    void noEndpointLetsAClientCreateAMembershipForAnArbitraryUser() throws Exception {
        Account owner = newAccount();
        Account stranger = newAccount();
        UUID org = createPrivateOrg(owner);

        mvc.perform(postAs(owner, members(org), "{\"userId\":\"" + stranger.id() + "\",\"role\":\"ADMIN\"}"))
                .andExpect(status().is4xxClientError());
        mvc.perform(postAs(stranger, members(org), "{\"userId\":\"" + stranger.id() + "\",\"role\":\"OWNER\"}"))
                .andExpect(status().is4xxClientError());
        assertThat(jdbc.queryForObject(
                        "select count(*) from memberships where organization_id = ? and user_id = ?", Integer.class, org, stranger.id()))
                .isZero();
    }

    // ---------------------------------------------------------------- leaving

    @Test
    void theOwnerCannotLeaveButAMemberCan() throws Exception {
        Account owner = newAccount();
        Account bob = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, bob, "MEMBER");

        mvc.perform(postAs(owner, "/api/v1/organizations/" + org + "/leave", "{}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value(containsString("owner cannot leave")));
        assertThat(membershipStatus(org, owner)).isEqualTo("ACTIVE");
        assertThat(membershipRole(org, owner)).isEqualTo("OWNER");

        mvc.perform(postAs(bob, "/api/v1/organizations/" + org + "/leave", "{}")).andExpect(status().isNoContent());
        assertThat(membershipStatus(org, bob)).isEqualTo("LEFT");
        assertThat(jdbc.queryForObject("select left_at is not null from memberships where organization_id = ? and user_id = ?", Boolean.class, org, bob.id()))
                .isTrue();

        mvc.perform(getAs(bob, "/api/v1/organizations/" + org)).andExpect(status().isNotFound());
        mvc.perform(getAs(bob, "/api/v1/organizations")).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(postAs(bob, "/api/v1/organizations/" + org + "/leave", "{}")).andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------- suspended membership

    @Test
    void aSuspendedMembershipGrantsNoNormalAccess() throws Exception {
        Account owner = newAccount();
        Account bob = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID bobMembership = addMember(org, bob, "ADMIN", "SUSPENDED");
        String path = "/api/v1/organizations/" + org;

        mvc.perform(getAs(bob, path)).andExpect(status().isForbidden());
        mvc.perform(getAs(bob, members(org))).andExpect(status().isForbidden());
        mvc.perform(putAs(bob, path, json("name", "Still admin?", "type", "COMPANY", "visibility", "PRIVATE"))).andExpect(status().isForbidden());
        mvc.perform(putAs(bob, members(org) + "/" + membershipId(org, owner) + "/status", statusBody("SUSPENDED"))).andExpect(status().isForbidden());
        mvc.perform(getAs(bob, "/api/v1/organizations")).andExpect(jsonPath("$", hasSize(0)));

        // They can still see why: their own membership shows the suspension.
        mvc.perform(getAs(bob, members(org) + "/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.membershipId").value(bobMembership.toString()));
    }

    @Test
    void aSuspendedMemberOfAPublicOrganizationGetsNoMemberAccessEither() throws Exception {
        Account owner = newAccount();
        Account bob = newAccount();
        UUID org = createOrg(owner, "Public Suspended", "COMMUNITY", "PUBLIC");
        addMember(org, bob, "MEMBER", "SUSPENDED");

        mvc.perform(getAs(bob, "/api/v1/organizations/" + org)).andExpect(status().isForbidden());
        mvc.perform(getAs(bob, members(org))).andExpect(status().isForbidden());
    }

    @Test
    void ownersAndAdminsSuspendAndReinstateWithinTheirScope() throws Exception {
        Account owner = newAccount();
        Account admin = newAccount();
        Account otherAdmin = newAccount();
        Account member = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, admin, "ADMIN");
        UUID otherAdminMembership = addMember(org, otherAdmin, "ADMIN");
        UUID memberMembership = addMember(org, member, "MEMBER");

        mvc.perform(putAs(admin, members(org) + "/" + otherAdminMembership + "/status", statusBody("SUSPENDED"))).andExpect(status().isForbidden());
        mvc.perform(putAs(admin, members(org) + "/" + memberMembership + "/status", statusBody("SUSPENDED"))).andExpect(status().isOk());
        assertThat(membershipStatus(org, member)).isEqualTo("SUSPENDED");
        mvc.perform(getAs(member, "/api/v1/organizations/" + org)).andExpect(status().isForbidden());

        mvc.perform(putAs(owner, members(org) + "/" + memberMembership + "/status", statusBody("ACTIVE"))).andExpect(status().isOk());
        mvc.perform(getAs(member, "/api/v1/organizations/" + org)).andExpect(status().isOk());
        mvc.perform(putAs(owner, members(org) + "/" + memberMembership + "/status", statusBody("LEFT"))).andExpect(status().isUnprocessableContent());
    }

    @Test
    void membershipChangesAreRefusedWhileTheOrganizationIsArchived() throws Exception {
        Account owner = newAccount();
        Account bob = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID bobMembership = addMember(org, bob, "MEMBER");
        mvc.perform(putAs(owner, "/api/v1/organizations/" + org + "/status", statusBody("ARCHIVED"))).andExpect(status().isOk());

        mvc.perform(putAs(owner, members(org) + "/" + bobMembership + "/role", roleBody("ADMIN"))).andExpect(status().isUnprocessableContent());
        mvc.perform(delete(members(org) + "/" + bobMembership).header(HttpHeaders.AUTHORIZATION, owner.authorization()))
                .andExpect(status().isUnprocessableContent());
        assertThat(membershipRole(org, bob)).isEqualTo("MEMBER");
        assertThat(membershipStatus(org, bob)).isEqualTo("ACTIVE");
    }

    // ---------------------------------------------------------------- reading

    @Test
    void membersSeeTheirOwnMembershipAndRole() throws Exception {
        Account owner = newAccount();
        Account bob = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, bob, "ADMIN");

        mvc.perform(getAs(bob, members(org) + "/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.organizationId").value(org.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void theMemberListIsPaginatedOrderedAndContainsNoPrivateData() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        Account admin = newAccount();
        addMember(org, admin, "ADMIN");
        Account first = newAccount();
        addMember(org, first, "MEMBER");
        Account second = newAccount();
        addMember(org, second, "MEMBER");
        Account suspended = newAccount();
        addMember(org, suspended, "MEMBER", "SUSPENDED");
        Account left = newAccount();
        addMember(org, left, "MEMBER", "LEFT");

        // A plain member sees active members only, the owner first.
        String asMember = mvc.perform(getAs(first, members(org)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(4))
                .andExpect(jsonPath("$.items[0].role").value("OWNER"))
                .andExpect(jsonPath("$.items[1].role").value("ADMIN"))
                .andExpect(jsonPath("$.items[?(@.isCurrentUser == true)]", hasSize(1)))
                .andReturn().getResponse().getContentAsString();
        assertThat(asMember)
                .doesNotContain(owner.email()).doesNotContain(first.email()).doesNotContain(suspended.email())
                .doesNotContainIgnoringCase("email").doesNotContainIgnoringCase("phone").doesNotContainIgnoringCase("password");

        // Admins also see the suspended member (so they can reinstate them), never those who left.
        mvc.perform(getAs(admin, members(org))).andExpect(jsonPath("$.totalItems").value(5));

        mvc.perform(getAs(owner, members(org) + "?size=2&page=0"))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.hasNext").value(true));
        mvc.perform(getAs(owner, members(org) + "?size=2&page=2"))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.hasNext").value(false));
        // Page size is capped.
        mvc.perform(getAs(owner, members(org) + "?size=100000")).andExpect(jsonPath("$.size").value(MemberService.MAX_PAGE_SIZE));
    }

    @Test
    void aMemberOfTwoOrganizationsIsIsolatedBetweenThem() throws Exception {
        Account alice = newAccount();
        Account bob = newAccount();
        UUID aliceOrg = createPrivateOrg(alice);
        UUID bobOrg = createPrivateOrg(bob);
        addMember(bobOrg, alice, "MEMBER");

        // Alice owns one organization and is only a member of the other; her power does not carry over.
        mvc.perform(putAs(alice, "/api/v1/organizations/" + bobOrg, json("name", "Alice takes over", "type", "COMPANY", "visibility", "PRIVATE")))
                .andExpect(status().isForbidden());
        mvc.perform(putAs(alice, "/api/v1/organizations/" + aliceOrg, json("name", "Alice renames hers", "type", "COMPANY", "visibility", "PRIVATE")))
                .andExpect(status().isOk());
        mvc.perform(getAs(bob, "/api/v1/organizations/" + aliceOrg)).andExpect(status().isNotFound());
    }
}
