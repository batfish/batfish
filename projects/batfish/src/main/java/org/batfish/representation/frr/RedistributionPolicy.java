package org.batfish.representation.frr;

import java.io.Serializable;
import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.ospf.OspfMetricType;

/** Represents a redistribution policy configuration for Cumulus FRR. */
public final class RedistributionPolicy implements Serializable {
  public RedistributionPolicy(
      FrrRoutingProtocol cumulusRoutingProtocol,
      @Nullable String routeMap,
      @Nullable Long metric,
      @Nullable OspfMetricType metricType) {
    _cumulusRoutingProtocol = cumulusRoutingProtocol;
    _routeMap = routeMap;
    _metric = metric;
    _metricType = metricType;
  }

  public @Nonnull FrrRoutingProtocol getCumulusRoutingProtocol() {
    return _cumulusRoutingProtocol;
  }

  public @Nullable String getRouteMap() {
    return _routeMap;
  }

  /** Metric of the redistributed routes, unless the route-map sets one. */
  public @Nullable Long getMetric() {
    return _metric;
  }

  /** Metric type of the redistributed routes, unless the route-map sets one. */
  public @Nullable OspfMetricType getMetricType() {
    return _metricType;
  }

  //////////////////////////////////////////
  ///// Private implementation details /////
  //////////////////////////////////////////

  private final @Nonnull FrrRoutingProtocol _cumulusRoutingProtocol;

  private final @Nullable String _routeMap;

  private final @Nullable Long _metric;

  private final @Nullable OspfMetricType _metricType;

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    } else if (!(o instanceof RedistributionPolicy)) {
      return false;
    }
    RedistributionPolicy that = (RedistributionPolicy) o;
    return Objects.equals(_cumulusRoutingProtocol, that._cumulusRoutingProtocol)
        && Objects.equals(_routeMap, that._routeMap)
        && Objects.equals(_metric, that._metric)
        && _metricType == that._metricType;
  }

  @Override
  public int hashCode() {
    return Objects.hash(
        _cumulusRoutingProtocol.ordinal(),
        _routeMap,
        _metric,
        _metricType == null ? null : _metricType.ordinal());
  }
}
