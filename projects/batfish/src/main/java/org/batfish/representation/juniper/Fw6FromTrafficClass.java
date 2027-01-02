package org.batfish.representation.juniper;

import javax.annotation.Nonnull;

/**
 * {@code from traffic-class} or {@code traffic-class-except}: a number, a range, or the name of a
 * {@code dscp-ipv6} code-point alias.
 */
public record Fw6FromTrafficClass(@Nonnull String spec, boolean except) implements Fw6From {}
