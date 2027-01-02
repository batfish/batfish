package org.batfish.representation.cisco_xr;

import java.io.Serializable;
import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.Prefix6;

/**
 * An IPv6 static route. As with {@link StaticRoute}, routes are equal if they have the same prefix,
 * next-hop address, and next-hop interface.
 */
@ParametersAreNonnullByDefault
public final class StaticRouteV6 implements Serializable {

  private final int _distance;
  private final @Nullable String _nextHopInterface;
  private final @Nullable Ip6 _nextHopIp;
  private final boolean _permanent;
  private final @Nonnull Prefix6 _prefix;
  private final @Nullable Long _tag;

  public StaticRouteV6(
      Prefix6 prefix,
      @Nullable Ip6 nextHopIp,
      @Nullable String nextHopInterface,
      int distance,
      @Nullable Long tag,
      boolean permanent) {
    _prefix = prefix;
    _nextHopIp = nextHopIp;
    _nextHopInterface = nextHopInterface;
    _distance = distance;
    _tag = tag;
    _permanent = permanent;
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (o == this) {
      return true;
    } else if (!(o instanceof StaticRouteV6)) {
      return false;
    }
    StaticRouteV6 rhs = (StaticRouteV6) o;
    return _prefix.equals(rhs._prefix)
        && Objects.equals(_nextHopIp, rhs._nextHopIp)
        && Objects.equals(_nextHopInterface, rhs._nextHopInterface);
  }

  public int getDistance() {
    return _distance;
  }

  public @Nullable String getNextHopInterface() {
    return _nextHopInterface;
  }

  public @Nullable Ip6 getNextHopIp() {
    return _nextHopIp;
  }

  public boolean getPermanent() {
    return _permanent;
  }

  public @Nonnull Prefix6 getPrefix() {
    return _prefix;
  }

  public @Nullable Long getTag() {
    return _tag;
  }

  @Override
  public int hashCode() {
    return Objects.hash(_prefix, _nextHopIp, _nextHopInterface);
  }
}
