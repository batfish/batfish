package org.batfish.representation.cisco_asa;

import javax.annotation.Nonnull;
import org.batfish.datamodel.Ip6;

/** A network object that contains a range of IPv6 addresses. */
public final class RangeIpv6NetworkObject implements Ipv6NetworkObject {

  private final @Nonnull Ip6 _start;
  private final @Nonnull Ip6 _end;

  public RangeIpv6NetworkObject(Ip6 start, Ip6 end) {
    _start = start;
    _end = end;
  }

  public @Nonnull Ip6 getStart() {
    return _start;
  }

  public @Nonnull Ip6 getEnd() {
    return _end;
  }
}
