package org.batfish.representation.juniper;

import javax.annotation.Nonnull;
import org.batfish.datamodel.Ip6Wildcard;

/** {@code from destination-address}. */
public record Fw6FromDestinationAddress(@Nonnull Ip6Wildcard ip6Wildcard, boolean except)
    implements Fw6From {}
