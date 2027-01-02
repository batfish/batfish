package org.batfish.representation.juniper;

import javax.annotation.Nonnull;
import org.batfish.datamodel.Ip6Wildcard;

/** {@code from source-address}. */
public record Fw6FromSourceAddress(@Nonnull Ip6Wildcard ip6Wildcard, boolean except)
    implements Fw6From {}
