package org.batfish.representation.cisco_asa;

import javax.annotation.Nonnull;
import org.batfish.datamodel.Prefix6;

/** A network object that contains an IPv6 subnet. */
public final class SubnetIpv6NetworkObject implements Ipv6NetworkObject {

  private final @Nonnull Prefix6 _subnet;

  public SubnetIpv6NetworkObject(Prefix6 subnet) {
    _subnet = subnet;
  }

  public @Nonnull Prefix6 getSubnet() {
    return _subnet;
  }
}
