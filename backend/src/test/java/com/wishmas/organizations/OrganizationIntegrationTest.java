package com.wishmas.organizations;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.wishmas.auth.AuthIntegrationTest;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Support for organization and membership tests. Invitations do not exist yet (a later phase), so
 * tests place users into organizations directly in the database; everything they then exercise goes
 * through the real HTTP API and security filter chain.
 */
public abstract class OrganizationIntegrationTest extends AuthIntegrationTest {

    /** A registered, verified, signed-in account. */
    public record Account(UUID id, String email, String authorization) {}

    public Account newAccount() throws Exception {
        String email = uniqueEmail();
        MvcResult session = registerVerifyLogin(email);
        UUID id = UUID.fromString(JsonPath.read(session.getResponse().getContentAsString(), "$.user.id"));
        return new Account(id, email, bearer(session));
    }

    public String orgBody(String name, String type, String visibility) {
        return json("name", name, "type", type, "visibility", visibility);
    }

    /** Creates an organization through the API and returns its id. */
    public UUID createOrg(Account owner, String name, String type, String visibility) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/organizations")
                        .header(HttpHeaders.AUTHORIZATION, owner.authorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orgBody(name, type, visibility)))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
    }

    public UUID createPrivateOrg(Account owner) throws Exception {
        return createOrg(owner, "Org " + UUID.randomUUID().toString().substring(0, 8), "COMPANY", "PRIVATE");
    }

    /** Adds {@code user} to the organization with the given role and status, bypassing the (future) invitation flow. */
    public UUID addMember(UUID organizationId, Account user, String role, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                "insert into memberships (id, organization_id, user_id, role, status, joined_at, left_at, created_at, updated_at, version)"
                        + " values (?, ?, ?, ?, ?, now(), case when ? = 'LEFT' then now() end, now(), now(), 0)",
                id, organizationId, user.id(), role, status, status);
        return id;
    }

    public UUID addMember(UUID organizationId, Account user, String role) {
        return addMember(organizationId, user, role, "ACTIVE");
    }

    public UUID membershipId(UUID organizationId, Account user) {
        return jdbc.queryForObject(
                "select id from memberships where organization_id = ? and user_id = ?", UUID.class, organizationId, user.id());
    }

    public String membershipStatus(UUID organizationId, Account user) {
        return jdbc.queryForObject(
                "select status from memberships where organization_id = ? and user_id = ?", String.class, organizationId, user.id());
    }

    public String membershipRole(UUID organizationId, Account user) {
        return jdbc.queryForObject(
                "select role from memberships where organization_id = ? and user_id = ?", String.class, organizationId, user.id());
    }

    public MockHttpServletRequestBuilder getAs(Account account, String path) {
        return get(path).header(HttpHeaders.AUTHORIZATION, account.authorization());
    }

    public MockHttpServletRequestBuilder putAs(Account account, String path, String body) {
        return put(path).header(HttpHeaders.AUTHORIZATION, account.authorization()).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    public MockHttpServletRequestBuilder postAs(Account account, String path, String body) {
        return post(path).header(HttpHeaders.AUTHORIZATION, account.authorization()).contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
