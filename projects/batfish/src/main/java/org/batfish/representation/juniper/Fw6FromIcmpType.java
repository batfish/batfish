package org.batfish.representation.juniper;

import javax.annotation.Nonnull;
import org.batfish.datamodel.SubRange;

/** {@code from icmp-type} or {@code icmp-type-except}: ICMPv6 types. */
public record Fw6FromIcmpType(@Nonnull SubRange types, boolean except) implements Fw6From {}
