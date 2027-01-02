package org.batfish.vendor.sros.representation;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nonnull;

/**
 * An SR-OS {@code policy-options prefix-list}, keyed by name. Holds its match {@link
 * PrefixListEntry entries} (each a prefix + match type) and its {@link PrefixListIpv6Entry IPv6
 * entries}.
 */
public final class PrefixList implements Serializable {

  public PrefixList(String name) {
    _name = name;
    _entries = new ArrayList<>();
    _ipv6Entries = new ArrayList<>();
  }

  public @Nonnull String getName() {
    return _name;
  }

  /** The IPv4 entries of this prefix-list, in configuration order. */
  public @Nonnull List<PrefixListEntry> getEntries() {
    return _entries;
  }

  /** The IPv6 entries of this prefix-list, in configuration order. */
  public @Nonnull List<PrefixListIpv6Entry> getIpv6Entries() {
    return _ipv6Entries;
  }

  private final @Nonnull String _name;
  private final @Nonnull List<PrefixListEntry> _entries;
  private final @Nonnull List<PrefixListIpv6Entry> _ipv6Entries;
}
