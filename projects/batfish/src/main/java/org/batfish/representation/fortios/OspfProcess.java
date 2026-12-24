package org.batfish.representation.fortios;

import static com.google.common.base.MoreObjects.firstNonNull;

import java.io.Serializable;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip;

/** FortiOS datamodel component containing OSPF configuration */
public final class OspfProcess implements Serializable {
  /** Default metric for redistributed routes. */
  public static final long DEFAULT_DEFAULT_METRIC = 10L;

  /** Default reference bandwidth for auto-cost, in Mbps. */
  public static final long DEFAULT_AUTO_COST_REF_BANDWIDTH = 1000L;

  public OspfProcess() {
    _areas = new HashSet<>();
    _networks = new HashMap<>();
    _ospfInterfaces = new HashMap<>();
    _passiveInterfaces = new HashSet<>();
    _redistributions = new EnumMap<>(OspfRedistribution.Protocol.class);
  }

  /** IDs of the configured areas. */
  public @Nonnull Set<Long> getAreas() {
    return _areas;
  }

  public @Nullable Long getAutoCostRefBandwidth() {
    return _autoCostRefBandwidth;
  }

  /** Reference bandwidth for auto-cost, in Mbps. */
  public long getAutoCostRefBandwidthEffective() {
    return firstNonNull(_autoCostRefBandwidth, DEFAULT_AUTO_COST_REF_BANDWIDTH);
  }

  public @Nullable Long getDefaultMetric() {
    return _defaultMetric;
  }

  public long getDefaultMetricEffective() {
    return firstNonNull(_defaultMetric, DEFAULT_DEFAULT_METRIC);
  }

  public @Nonnull Map<Long, OspfNetwork> getNetworks() {
    return _networks;
  }

  /** OSPF interface settings, keyed by the name of the {@code ospf-interface} edit block. */
  public @Nonnull Map<String, OspfInterface> getOspfInterfaces() {
    return _ospfInterfaces;
  }

  public @Nonnull Set<String> getPassiveInterfaces() {
    return _passiveInterfaces;
  }

  /** Redistribution settings, keyed by the source protocol. */
  public @Nonnull Map<OspfRedistribution.Protocol, OspfRedistribution> getRedistributions() {
    return _redistributions;
  }

  public @Nullable Ip getRouterId() {
    return _routerId;
  }

  public void setAutoCostRefBandwidth(long autoCostRefBandwidth) {
    _autoCostRefBandwidth = autoCostRefBandwidth;
  }

  public void setDefaultMetric(long defaultMetric) {
    _defaultMetric = defaultMetric;
  }

  public void setRouterId(Ip routerId) {
    _routerId = routerId;
  }

  private final @Nonnull Set<Long> _areas;
  private @Nullable Long _autoCostRefBandwidth;
  private @Nullable Long _defaultMetric;
  private final @Nonnull Map<Long, OspfNetwork> _networks;
  private final @Nonnull Map<String, OspfInterface> _ospfInterfaces;
  private final @Nonnull Set<String> _passiveInterfaces;
  private final @Nonnull Map<OspfRedistribution.Protocol, OspfRedistribution> _redistributions;
  private @Nullable Ip _routerId;
}
