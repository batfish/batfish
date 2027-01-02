package org.batfish.representation.juniper;

import javax.annotation.Nonnull;
import org.batfish.datamodel.Ip6Wildcard;

/** {@code from address}: matches the source or the destination address. */
public record Fw6FromAddress(@Nonnull Ip6Wildcard ip6Wildcard, boolean except) implements Fw6From {}
