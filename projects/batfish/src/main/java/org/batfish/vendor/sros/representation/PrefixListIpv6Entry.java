package org.batfish.vendor.sros.representation;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.Prefix6;

/**
 * An IPv6 entry of an SR-OS {@code prefix-list}. The match types and their fields are those of
 * {@link PrefixListEntry}, with lengths up to 128. IPv6 entries are not converted.
 */
public final class PrefixListIpv6Entry implements Serializable {

  public PrefixListIpv6Entry(Prefix6 prefix, PrefixListEntry.Type type) {
    _prefix = prefix;
    _type = type;
  }

  public @Nonnull Prefix6 getPrefix() {
    return _prefix;
  }

  public @Nonnull PrefixListEntry.Type getType() {
    return _type;
  }

  /** The {@code through-length} bound for a {@code through}-type entry, or {@code null}. */
  public @Nullable Integer getThroughLength() {
    return _throughLength;
  }

  public void setThroughLength(@Nullable Integer throughLength) {
    _throughLength = throughLength;
  }

  /** The {@code start-length} bound for a {@code range}-type entry, or {@code null}. */
  public @Nullable Integer getStartLength() {
    return _startLength;
  }

  public void setStartLength(@Nullable Integer startLength) {
    _startLength = startLength;
  }

  /** The {@code end-length} bound for a {@code range}-type entry, or {@code null}. */
  public @Nullable Integer getEndLength() {
    return _endLength;
  }

  public void setEndLength(@Nullable Integer endLength) {
    _endLength = endLength;
  }

  /** The {@code to-prefix}es for a {@code to}-type entry. Empty for other types. */
  public @Nonnull List<Prefix6> getToPrefixes() {
    return _toPrefixes;
  }

  /** The {@code mask-pattern}s for an {@code address-mask}-type entry. Empty for other types. */
  public @Nonnull List<Ip6> getMaskPatterns() {
    return _maskPatterns;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof PrefixListIpv6Entry that)) {
      return false;
    }
    return _prefix.equals(that._prefix)
        && _type == that._type
        && Objects.equals(_throughLength, that._throughLength)
        && Objects.equals(_startLength, that._startLength)
        && Objects.equals(_endLength, that._endLength)
        && _toPrefixes.equals(that._toPrefixes)
        && _maskPatterns.equals(that._maskPatterns);
  }

  @Override
  public int hashCode() {
    return Objects.hash(
        _prefix,
        _type.ordinal(),
        _throughLength,
        _startLength,
        _endLength,
        _toPrefixes,
        _maskPatterns);
  }

  private final @Nonnull Prefix6 _prefix;
  private final @Nonnull PrefixListEntry.Type _type;
  private @Nullable Integer _throughLength;
  private @Nullable Integer _startLength;
  private @Nullable Integer _endLength;
  private final @Nonnull List<Prefix6> _toPrefixes = new ArrayList<>();
  private final @Nonnull List<Ip6> _maskPatterns = new ArrayList<>();
}
