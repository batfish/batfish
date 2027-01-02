package org.batfish.vendor.cisco_nxos.representation;

import java.io.Serializable;
import javax.annotation.Nonnull;
import org.batfish.datamodel.Ip6Wildcard;

/** A line of an {@link ObjectGroupIpv6Address}. */
public final class ObjectGroupIpv6AddressLine implements Serializable {

  public ObjectGroupIpv6AddressLine(long line, Ip6Wildcard ipWildcard) {
    _line = line;
    _ipWildcard = ipWildcard;
  }

  public @Nonnull Ip6Wildcard getIpWildcard() {
    return _ipWildcard;
  }

  public long getLine() {
    return _line;
  }

  private final @Nonnull Ip6Wildcard _ipWildcard;
  private final long _line;
}
