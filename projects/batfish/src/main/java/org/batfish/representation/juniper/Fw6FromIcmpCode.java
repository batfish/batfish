package org.batfish.representation.juniper;

import javax.annotation.Nonnull;
import org.batfish.datamodel.SubRange;

/** {@code from icmp-code} or {@code icmp-code-except}: ICMPv6 codes. */
public record Fw6FromIcmpCode(@Nonnull SubRange codes, boolean except) implements Fw6From {}
