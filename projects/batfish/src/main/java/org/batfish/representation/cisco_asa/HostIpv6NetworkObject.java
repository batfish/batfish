package org.batfish.representation.cisco_asa;

import javax.annotation.Nonnull;
import org.batfish.datamodel.Ip6;

/** A network object that contains an IPv6 host. */
public final class HostIpv6NetworkObject implements Ipv6NetworkObject {

  private final @Nonnull Ip6 _host;

  public HostIpv6NetworkObject(Ip6 host) {
    _host = host;
  }

  public @Nonnull Ip6 getHost() {
    return _host;
  }
}
