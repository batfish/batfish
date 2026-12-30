package org.batfish.representation.frr;

import static org.batfish.representation.frr.FrrConversions.DEFAULT_STATIC_ROUTE_ADMINISTRATIVE_DISTANCE;
import static org.batfish.representation.frr.FrrConversions.DEFAULT_STATIC_ROUTE_METRIC;

import com.google.common.base.MoreObjects;
import java.io.Serializable;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.route.nh.NextHop;
import org.batfish.datamodel.route.nh.NextHopDiscard;

/** A statically-configured route */
public class StaticRoute implements Serializable {

  private static final Pattern NULL_INTERFACE_PATTERN =
      Pattern.compile("Null0|blackhole|reject", Pattern.CASE_INSENSITIVE);

  private final @Nonnull Prefix _network;
  private final @Nullable Ip _nextHopIp;
  private final @Nullable String _nextHopInterface;
  private final @Nullable Integer _distance;

  public StaticRoute(
      Prefix network,
      @Nullable Ip nextHopIp,
      @Nullable String nextHopInterface,
      @Nullable Integer distance) {
    assert nextHopInterface != null || nextHopIp != null; // grammar invariant
    _network = network;
    _nextHopIp = nextHopIp;
    _nextHopInterface = nextHopInterface;
    _distance = distance;
  }

  public @Nonnull Prefix getNetwork() {
    return _network;
  }

  public @Nullable Ip getNextHopIp() {
    return _nextHopIp;
  }

  public @Nullable String getNextHopInterface() {
    return _nextHopInterface;
  }

  public @Nullable Integer getDistance() {
    return _distance;
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) {
      return true;
    }
    if (!(obj instanceof StaticRoute rhs)) {
      return false;
    }
    return _network.equals(rhs._network)
        && Objects.equals(_nextHopIp, rhs._nextHopIp)
        && Objects.equals(_nextHopInterface, rhs._nextHopInterface)
        && Objects.equals(_distance, rhs._distance);
  }

  @Override
  public int hashCode() {
    return Objects.hash(_network, _nextHopIp, _nextHopInterface, _distance);
  }

  /**
   * Returns whether FRR treats {@code other} as the same route as this one, so that configuring one
   * replaces the other. The distance is not part of a route's identity, and all the discard next
   * hops are the same next hop.
   */
  private boolean isSameRoute(StaticRoute other) {
    return _network.equals(other._network)
        && Objects.equals(_nextHopIp, other._nextHopIp)
        && Objects.equals(getCanonicalNextHopInterface(), other.getCanonicalNextHopInterface());
  }

  /** Adds {@code route} to {@code routes}, replacing any route that FRR treats as the same one. */
  public static void addOrReplace(Set<StaticRoute> routes, StaticRoute route) {
    routes.removeIf(route::isSameRoute);
    routes.add(route);
  }

  /** Convert this static route to a VI static route */
  public @Nonnull org.batfish.datamodel.StaticRoute convert() {
    String nhInt = getCanonicalNextHopInterface();
    return org.batfish.datamodel.StaticRoute.builder()
        .setAdmin(_distance != null ? _distance : DEFAULT_STATIC_ROUTE_ADMINISTRATIVE_DISTANCE)
        .setMetric(DEFAULT_STATIC_ROUTE_METRIC)
        .setNetwork(_network)
        .setNextHop(
            org.batfish.datamodel.Interface.NULL_INTERFACE_NAME.equals(nhInt)
                ? NextHopDiscard.instance()
                : NextHop.legacyConverter(nhInt, _nextHopIp))
        .build();
  }

  /**
   * Returns the next hop interface, with the many FRR discard interface names canonicalized into
   * just the standard one supported by the Batfish VI model - "null_interface"
   */
  private @Nullable String getCanonicalNextHopInterface() {
    if (_nextHopInterface != null && NULL_INTERFACE_PATTERN.matcher(_nextHopInterface).matches()) {
      return org.batfish.datamodel.Interface.NULL_INTERFACE_NAME;
    }
    return _nextHopInterface;
  }

  @Override
  public String toString() {
    return MoreObjects.toStringHelper(this)
        .omitNullValues()
        .add("_network", _network)
        .add("_nextHopIp", _nextHopIp)
        .add("_nextHopInterface", _nextHopInterface)
        .add("_distance", _distance)
        .toString();
  }
}
