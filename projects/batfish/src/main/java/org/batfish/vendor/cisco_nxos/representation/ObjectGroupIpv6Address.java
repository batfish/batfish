package org.batfish.vendor.cisco_nxos.representation;

import java.io.Serializable;
import java.util.SortedMap;
import java.util.TreeMap;
import javax.annotation.Nonnull;

/** A named group of IPv6 addresses, configured by {@code object-group ipv6 address}. */
public final class ObjectGroupIpv6Address implements Serializable {

  public ObjectGroupIpv6Address(String name) {
    _name = name;
    _lines = new TreeMap<>();
  }

  public @Nonnull String getName() {
    return _name;
  }

  /** The lines of this group, keyed by sequence number. */
  public @Nonnull SortedMap<Long, ObjectGroupIpv6AddressLine> getLines() {
    return _lines;
  }

  private final @Nonnull String _name;
  private final @Nonnull SortedMap<Long, ObjectGroupIpv6AddressLine> _lines;
}
