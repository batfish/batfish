package org.batfish.representation.fortios;

import static com.google.common.base.MoreObjects.firstNonNull;

import java.io.Serializable;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip;

/** FortiOS datamodel component containing BGP neighbor configuration */
public class BgpNeighbor implements Serializable {
  public static final boolean DEFAULT_NEXT_HOP_SELF = false;

  public BgpNeighbor(Ip ip) {
    _ip = ip;
  }

  public @Nonnull Ip getIp() {
    return _ip;
  }

  public @Nullable Boolean getNextHopSelf() {
    return _nextHopSelf;
  }

  public boolean getNextHopSelfEffective() {
    return firstNonNull(_nextHopSelf, DEFAULT_NEXT_HOP_SELF);
  }

  public @Nullable Long getRemoteAs() {
    return _remoteAs;
  }

  public @Nullable String getRouteMapIn() {
    return _routeMapIn;
  }

  public @Nullable String getRouteMapOut() {
    return _routeMapOut;
  }

  public @Nullable String getUpdateSource() {
    return _updateSource;
  }

  public void setNextHopSelf(boolean nextHopSelf) {
    _nextHopSelf = nextHopSelf;
  }

  public void setRemoteAs(Long remoteAs) {
    _remoteAs = remoteAs;
  }

  public void setRouteMapIn(String routeMapIn) {
    _routeMapIn = routeMapIn;
  }

  public void setRouteMapOut(String routeMapOut) {
    _routeMapOut = routeMapOut;
  }

  public void setUpdateSource(String updateSource) {
    _updateSource = updateSource;
  }

  private final @Nonnull Ip _ip;
  private @Nullable Boolean _nextHopSelf;
  private @Nullable Long _remoteAs;
  private @Nullable String _routeMapIn;
  private @Nullable String _routeMapOut;
  private @Nullable String _updateSource;
}
