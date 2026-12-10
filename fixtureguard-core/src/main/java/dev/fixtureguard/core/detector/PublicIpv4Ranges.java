package dev.fixtureguard.core.detector;

final class PublicIpv4Ranges {
    /*
     * Reviewed implementation-time snapshot. Sources accessed 2026-07-20:
     * - IANA IPv4 Special-Purpose Address Space, last updated 2025-10-09:
     *   https://www.iana.org/assignments/iana-ipv4-special-registry/iana-ipv4-special-registry.xhtml
     * - IANA IPv4 Multicast Address Space, last updated 2026-06-26:
     *   https://www.iana.org/assignments/multicast-addresses/multicast-addresses.xhtml
     * - RFC 6890: https://www.rfc-editor.org/rfc/rfc6890.html
     * - RFC 8190: https://www.rfc-editor.org/rfc/rfc8190.html
     * - RFC 1918: https://www.rfc-editor.org/rfc/rfc1918.html
     * - RFC 5737: https://www.rfc-editor.org/rfc/rfc5737.html
     * - RFC 1112: https://www.rfc-editor.org/rfc/rfc1112.html
     *
     * The snapshot excludes special-purpose prefixes whose Globally Reachable
     * field is false, absent, or deprecated. Most-specific globally reachable
     * exceptions are evaluated before broader non-global exclusions. Covered
     * categories are private-use, shared-address, loopback, link-local,
     * protocol-assignment non-global, documentation, deprecated relay,
     * benchmarking, multicast, reserved/future-use, and limited broadcast.
     * This is an offline reviewed snapshot, not a runtime registry client.
     */
    private static final long ADDRESS_MASK = 0xffff_ffffL;
    private static final long MASK_4 = 0xf000_0000L;
    private static final long MASK_8 = 0xff00_0000L;
    private static final long MASK_10 = 0xffc0_0000L;
    private static final long MASK_12 = 0xfff0_0000L;
    private static final long MASK_15 = 0xfffe_0000L;
    private static final long MASK_16 = 0xffff_0000L;
    private static final long MASK_24 = 0xffff_ff00L;

    private static final long GLOBAL_EXCEPTION_ONE = 0xc000_0009L;
    private static final long GLOBAL_EXCEPTION_TWO = 0xc000_000aL;

    private static final long THIS_NETWORK = 0x0000_0000L;
    private static final long PRIVATE_USE_ONE = 0x0a00_0000L;
    private static final long SHARED_ADDRESS = 0x6440_0000L;
    private static final long LOOPBACK = 0x7f00_0000L;
    private static final long LINK_LOCAL = 0xa9fe_0000L;
    private static final long PRIVATE_USE_TWO = 0xac10_0000L;
    private static final long PROTOCOL_ASSIGNMENTS = 0xc000_0000L;
    private static final long DOCUMENTATION_ONE = 0xc000_0200L;
    private static final long DEPRECATED_RELAY = 0xc058_6300L;
    private static final long PRIVATE_USE_THREE = 0xc0a8_0000L;
    private static final long BENCHMARKING = 0xc612_0000L;
    private static final long DOCUMENTATION_TWO = 0xc633_6400L;
    private static final long DOCUMENTATION_THREE = 0xcb00_7100L;
    private static final long MULTICAST = 0xe000_0000L;
    private static final long RESERVED = 0xf000_0000L;

    private PublicIpv4Ranges() {}

    static boolean isEligible(long packedAddress) {
        return isGloballyReachableException(packedAddress) || !isExcluded(packedAddress);
    }

    private static boolean isGloballyReachableException(long packedAddress) {
        return packedAddress == GLOBAL_EXCEPTION_ONE || packedAddress == GLOBAL_EXCEPTION_TWO;
    }

    private static boolean isExcluded(long packedAddress) {
        return packedAddress < 0
                || packedAddress > ADDRESS_MASK
                || hasPrefix(packedAddress, THIS_NETWORK, MASK_8)
                || hasPrefix(packedAddress, PRIVATE_USE_ONE, MASK_8)
                || hasPrefix(packedAddress, SHARED_ADDRESS, MASK_10)
                || hasPrefix(packedAddress, LOOPBACK, MASK_8)
                || hasPrefix(packedAddress, LINK_LOCAL, MASK_16)
                || hasPrefix(packedAddress, PRIVATE_USE_TWO, MASK_12)
                || hasPrefix(packedAddress, PROTOCOL_ASSIGNMENTS, MASK_24)
                || hasPrefix(packedAddress, DOCUMENTATION_ONE, MASK_24)
                || hasPrefix(packedAddress, DEPRECATED_RELAY, MASK_24)
                || hasPrefix(packedAddress, PRIVATE_USE_THREE, MASK_16)
                || hasPrefix(packedAddress, BENCHMARKING, MASK_15)
                || hasPrefix(packedAddress, DOCUMENTATION_TWO, MASK_24)
                || hasPrefix(packedAddress, DOCUMENTATION_THREE, MASK_24)
                || hasPrefix(packedAddress, MULTICAST, MASK_4)
                || hasPrefix(packedAddress, RESERVED, MASK_4);
    }

    private static boolean hasPrefix(long packedAddress, long network, long mask) {
        return (packedAddress & mask) == network;
    }
}
