package com.wishmas.organizations;

/** Shared validation patterns. A blank optional value is treated as "not set" by the service. */
final class OrganizationInput {

    /** Single-line text without control characters or angle brackets (defence in depth against markup). */
    static final String TEXT = "^[^\\p{Cntrl}<>]*$";

    /** Like {@link #TEXT} but allows line breaks. */
    static final String MULTILINE = "^[^<>\\p{Cntrl}]*(?:[\\r\\n]+[^<>\\p{Cntrl}]*)*$";

    /** https only, no credentials in the URL, no whitespace or markup characters. */
    static final String HTTPS_URL = "^$|^https://[A-Za-z0-9](?:[A-Za-z0-9.-]*[A-Za-z0-9])?(?::[0-9]{1,5})?(?:[/?#][^\\s<>\"'\\\\@]*)?$";

    private OrganizationInput() {}
}
