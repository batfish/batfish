package org.batfish.representation.fortios;

import static com.google.common.base.MoreObjects.firstNonNull;

import java.io.Serializable;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** FortiOS datamodel component containing BGP redistribution settings for one protocol. */
public final class BgpRedistribution implements Serializable {
  /** Protocols that can be redistributed into BGP. */
  public enum Protocol {
    CONNECTED,
    ISIS,
    OSPF,
    RIP,
    STATIC
  }

  public static final boolean DEFAULT_STATUS = false;

  public BgpRedistribution(Protocol protocol) {
    _protocol = protocol;
  }

  public @Nonnull Protocol getProtocol() {
    return _protocol;
  }

  public @Nullable String getRouteMap() {
    return _routeMap;
  }

  public @Nullable Boolean getStatus() {
    return _status;
  }

  public boolean getStatusEffective() {
    return firstNonNull(_status, DEFAULT_STATUS);
  }

  public void setRouteMap(String routeMap) {
    _routeMap = routeMap;
  }

  public void setStatus(boolean status) {
    _status = status;
  }

  private final @Nonnull Protocol _protocol;
  private @Nullable String _routeMap;
  private @Nullable Boolean _status;
}
