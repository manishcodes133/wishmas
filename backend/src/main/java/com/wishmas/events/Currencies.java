package com.wishmas.events;

import java.util.Set;

/**
 * Currencies offered for the suggested gift budget: common ISO 4217 codes. A budget is a guideline
 * shown to participants, never a payment, so no exchange or rounding rules apply. Keep in sync with
 * {@code frontend/src/features/events/currencies.ts}.
 */
public final class Currencies {

    public static final Set<String> SUPPORTED = Set.of(
            "USD", "EUR", "GBP", "INR", "CAD", "AUD", "NZD", "JPY", "CNY", "HKD", "SGD", "CHF", "SEK", "NOK", "DKK",
            "PLN", "CZK", "HUF", "RON", "ZAR", "BRL", "MXN", "ARS", "CLP", "COP", "AED", "SAR", "ILS", "TRY", "KRW",
            "IDR", "MYR", "PHP", "THB", "VND", "PKR", "BDT", "LKR", "NPR", "NGN", "KES", "EGP");

    private Currencies() {}
}
