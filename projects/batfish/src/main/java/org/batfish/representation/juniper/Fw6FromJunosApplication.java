package org.batfish.representation.juniper;

import javax.annotation.Nonnull;

/**
 * {@code match application} of a security policy with a predefined ICMPv6 application. Like the
 * application members of a term, it is an alternative to the others.
 */
public record Fw6FromJunosApplication(@Nonnull JunosApplication junosApplication)
    implements Fw6From {}
