package org.batfish.representation.fortios;

import static com.google.common.base.MoreObjects.firstNonNull;

import java.io.Serializable;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** FortiOS datamodel component containing an {@code ospf-interface} edit block. */
public final class OspfInterface implements Serializable {
  public enum NetworkType {
    BROADCAST,
    NON_BROADCAST,
    POINT_TO_MULTIPOINT,
    POINT_TO_MULTIPOINT_NON_BROADCAST,
    POINT_TO_POINT
  }

  public static final NetworkType DEFAULT_NETWORK_TYPE = NetworkType.BROADCAST;
  public static final int DEFAULT_HELLO_INTERVAL = 10;
  public static final int DEFAULT_DEAD_INTERVAL = 40;
  public static final boolean DEFAULT_STATUS = true;

  public OspfInterface(String name) {
    _name = name;
  }

  public @Nonnull String getName() {
    return _name;
  }

  /** Cost of this interface, or {@code null} to compute it from the interface's bandwidth. */
  public @Nullable Integer getCost() {
    return _cost;
  }

  public @Nullable Integer getDeadInterval() {
    return _deadInterval;
  }

  public int getDeadIntervalEffective() {
    return firstNonNull(_deadInterval, DEFAULT_DEAD_INTERVAL);
  }

  public @Nullable Integer getHelloInterval() {
    return _helloInterval;
  }

  public int getHelloIntervalEffective() {
    return firstNonNull(_helloInterval, DEFAULT_HELLO_INTERVAL);
  }

  /** Name of the interface to which these settings apply. */
  public @Nullable String getInterface() {
    return _interface;
  }

  public @Nullable NetworkType getNetworkType() {
    return _networkType;
  }

  public @Nonnull NetworkType getNetworkTypeEffective() {
    return firstNonNull(_networkType, DEFAULT_NETWORK_TYPE);
  }

  public @Nullable Boolean getStatus() {
    return _status;
  }

  public boolean getStatusEffective() {
    return firstNonNull(_status, DEFAULT_STATUS);
  }

  public void setCost(int cost) {
    _cost = cost;
  }

  public void setDeadInterval(int deadInterval) {
    _deadInterval = deadInterval;
  }

  public void setHelloInterval(int helloInterval) {
    _helloInterval = helloInterval;
  }

  public void setInterface(String iface) {
    _interface = iface;
  }

  public void setNetworkType(NetworkType networkType) {
    _networkType = networkType;
  }

  public void setStatus(boolean status) {
    _status = status;
  }

  private final @Nonnull String _name;
  private @Nullable Integer _cost;
  private @Nullable Integer _deadInterval;
  private @Nullable Integer _helloInterval;
  private @Nullable String _interface;
  private @Nullable NetworkType _networkType;
  private @Nullable Boolean _status;
}
