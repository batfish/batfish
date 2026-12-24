package org.batfish.representation.fortios;

import static com.google.common.base.MoreObjects.firstNonNull;

import java.io.Serializable;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** FortiOS datamodel component containing OSPF redistribution settings for one protocol. */
public final class OspfRedistribution implements Serializable {
  /** Protocols that can be redistributed into OSPF. */
  public enum Protocol {
    BGP,
    CONNECTED,
    ISIS,
    RIP,
    STATIC
  }

  public enum MetricType {
    E1,
    E2
  }

  public static final boolean DEFAULT_STATUS = false;
  public static final MetricType DEFAULT_METRIC_TYPE = MetricType.E2;

  public OspfRedistribution(Protocol protocol) {
    _protocol = protocol;
  }

  /** Metric of redistributed routes, or {@code null} to use the process's default metric. */
  public @Nullable Long getMetric() {
    return _metric;
  }

  public @Nullable MetricType getMetricType() {
    return _metricType;
  }

  public @Nonnull MetricType getMetricTypeEffective() {
    return firstNonNull(_metricType, DEFAULT_METRIC_TYPE);
  }

  public @Nonnull Protocol getProtocol() {
    return _protocol;
  }

  public @Nullable String getRoutemap() {
    return _routemap;
  }

  public @Nullable Boolean getStatus() {
    return _status;
  }

  public boolean getStatusEffective() {
    return firstNonNull(_status, DEFAULT_STATUS);
  }

  public void setMetric(long metric) {
    _metric = metric;
  }

  public void setMetricType(MetricType metricType) {
    _metricType = metricType;
  }

  public void setRoutemap(String routemap) {
    _routemap = routemap;
  }

  public void setStatus(boolean status) {
    _status = status;
  }

  private final @Nonnull Protocol _protocol;
  private @Nullable Long _metric;
  private @Nullable MetricType _metricType;
  private @Nullable String _routemap;
  private @Nullable Boolean _status;
}
