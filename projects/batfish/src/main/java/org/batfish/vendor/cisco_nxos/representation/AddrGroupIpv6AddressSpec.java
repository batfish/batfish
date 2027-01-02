package org.batfish.vendor.cisco_nxos.representation;

import javax.annotation.Nonnull;

/** An {@link Ipv6AddressSpec} delegating to an object-group. */
public final class AddrGroupIpv6AddressSpec implements Ipv6AddressSpec {

  public AddrGroupIpv6AddressSpec(String name) {
    _name = name;
  }

  public @Nonnull String getName() {
    return _name;
  }

  private final @Nonnull String _name;
}
