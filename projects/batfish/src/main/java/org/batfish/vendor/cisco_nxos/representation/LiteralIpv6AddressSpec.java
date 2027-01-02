package org.batfish.vendor.cisco_nxos.representation;

import javax.annotation.Nonnull;
import org.batfish.datamodel.Ip6Wildcard;

/** An {@link Ipv6AddressSpec} consisting of a literal {@link Ip6Wildcard}. */
public final class LiteralIpv6AddressSpec implements Ipv6AddressSpec {

  public LiteralIpv6AddressSpec(Ip6Wildcard ipWildcard) {
    _ipWildcard = ipWildcard;
  }

  public @Nonnull Ip6Wildcard getIpWildcard() {
    return _ipWildcard;
  }

  private final @Nonnull Ip6Wildcard _ipWildcard;
}
