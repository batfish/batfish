package org.batfish.representation.cisco;

import java.io.Serializable;
import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.Prefix6;

/** An {@code ipv6 route} static route. It has a next-hop address, a next-hop interface, or both. */
public final class Ipv6StaticRoute implements Serializable {

  public Ipv6StaticRoute(
      Prefix6 prefix,
      @Nullable Ip6 nextHopIp,
      @Nullable String nextHopInterface,
      int distance,
      @Nullable Long tag,
      @Nullable String name) {
    _prefix = prefix;
    _nextHopIp = nextHopIp;
    _nextHopInterface = nextHopInterface;
    _distance = distance;
    _tag = tag;
    _name = name;
  }

  public int getDistance() {
    return _distance;
  }

  public @Nullable String getName() {
    return _name;
  }

  public @Nullable String getNextHopInterface() {
    return _nextHopInterface;
  }

  public @Nullable Ip6 getNextHopIp() {
    return _nextHopIp;
  }

  public @Nonnull Prefix6 getPrefix() {
    return _prefix;
  }

  public @Nullable Long getTag() {
    return _tag;
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) {
      return true;
    } else if (!(o instanceof Ipv6StaticRoute)) {
      return false;
    }
    Ipv6StaticRoute rhs = (Ipv6StaticRoute) o;
    return _distance == rhs._distance
        && _prefix.equals(rhs._prefix)
        && Objects.equals(_nextHopIp, rhs._nextHopIp)
        && Objects.equals(_nextHopInterface, rhs._nextHopInterface)
        && Objects.equals(_tag, rhs._tag)
        && Objects.equals(_name, rhs._name);
  }

  @Override
  public int hashCode() {
    return Objects.hash(_prefix, _nextHopIp, _nextHopInterface, _distance, _tag, _name);
  }

  private final int _distance;
  private final @Nullable String _name;
  private final @Nullable String _nextHopInterface;
  private final @Nullable Ip6 _nextHopIp;
  private final @Nonnull Prefix6 _prefix;
  private final @Nullable Long _tag;
}
