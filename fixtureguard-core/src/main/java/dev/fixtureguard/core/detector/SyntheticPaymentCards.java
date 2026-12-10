package dev.fixtureguard.core.detector;

final class SyntheticPaymentCards {
    /*
     * Approved public synthetic payment test references (12 total; six per source).
     * Sources accessed 2026-07-20:
     * - Stripe, Testing: https://docs.stripe.com/testing?testing-method=card-numbers
     * - PayPal Braintree, Testing:
     *   https://developer.paypal.com/braintree/docs/reference/general/testing/node/
     * This internal exclusion set is intentionally bounded and non-exhaustive.
     */
    private static final String REFERENCE_01 = "4242424242424242";
    private static final String REFERENCE_02 = "5555555555554444";
    private static final String REFERENCE_03 = "378282246310005";
    private static final String REFERENCE_04 = "36227206271667";
    private static final String REFERENCE_05 = "3566002020360505";
    private static final String REFERENCE_06 = "6205500000000000004";
    private static final String REFERENCE_07 = "4111111111111111";
    private static final String REFERENCE_08 = "2223000048400011";
    private static final String REFERENCE_09 = "36259600000004";
    private static final String REFERENCE_10 = "6011000991300009";
    private static final String REFERENCE_11 = "3530111333300000";
    private static final String REFERENCE_12 = "6243030000000001";

    private SyntheticPaymentCards() {}

    static boolean contains(String content, int start, int end, int separator) {
        return equalsCandidate(content, start, end, separator, REFERENCE_01)
                || equalsCandidate(content, start, end, separator, REFERENCE_02)
                || equalsCandidate(content, start, end, separator, REFERENCE_03)
                || equalsCandidate(content, start, end, separator, REFERENCE_04)
                || equalsCandidate(content, start, end, separator, REFERENCE_05)
                || equalsCandidate(content, start, end, separator, REFERENCE_06)
                || equalsCandidate(content, start, end, separator, REFERENCE_07)
                || equalsCandidate(content, start, end, separator, REFERENCE_08)
                || equalsCandidate(content, start, end, separator, REFERENCE_09)
                || equalsCandidate(content, start, end, separator, REFERENCE_10)
                || equalsCandidate(content, start, end, separator, REFERENCE_11)
                || equalsCandidate(content, start, end, separator, REFERENCE_12);
    }

    private static boolean equalsCandidate(
            String content, int start, int end, int separator, String reference) {
        int referenceIndex = 0;
        for (int index = start; index < end; index++) {
            char character = content.charAt(index);
            if (separator != 0 && character == separator) {
                continue;
            }
            if (referenceIndex == reference.length()
                    || character != reference.charAt(referenceIndex)) {
                return false;
            }
            referenceIndex++;
        }
        return referenceIndex == reference.length();
    }
}
