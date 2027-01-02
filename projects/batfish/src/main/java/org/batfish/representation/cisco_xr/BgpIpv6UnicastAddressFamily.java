package org.batfish.representation.cisco_xr;

import java.io.Serializable;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * What a BGP neighbor or group has in {@code address-family ipv6 unicast}. Its presence means that
 * the address family is enabled. A {@code null} setting is not configured.
 */
public class BgpIpv6UnicastAddressFamily implements BgpAddressFamilySettings, Serializable {

  private @Nullable Boolean _allowAsIn;
  private @Nullable Boolean _defaultOriginate;
  private @Nullable String _defaultOriginateMap;
  private @Nullable String _inboundRouteMap;
  private @Nullable Boolean _nextHopSelf;
  private @Nullable String _outboundRouteMap;
  private @Nullable Boolean _removePrivateAs;
  private @Nullable Boolean _routeReflectorClient;
  private @Nullable Boolean _sendCommunity;
  private @Nullable Boolean _sendExtendedCommunity;

  public @Nullable Boolean getAllowAsIn() {
    return _allowAsIn;
  }

  public @Nullable Boolean getDefaultOriginate() {
    return _defaultOriginate;
  }

  public @Nullable String getDefaultOriginateMap() {
    return _defaultOriginateMap;
  }

  public @Nullable String getInboundRouteMap() {
    return _inboundRouteMap;
  }

  public @Nullable Boolean getNextHopSelf() {
    return _nextHopSelf;
  }

  public @Nullable String getOutboundRouteMap() {
    return _outboundRouteMap;
  }

  public @Nullable Boolean getRemovePrivateAs() {
    return _removePrivateAs;
  }

  public @Nullable Boolean getRouteReflectorClient() {
    return _routeReflectorClient;
  }

  public @Nullable Boolean getSendCommunity() {
    return _sendCommunity;
  }

  public @Nullable Boolean getSendExtendedCommunity() {
    return _sendExtendedCommunity;
  }

  @Override
  public void setAllowAsIn(boolean allowAsIn) {
    _allowAsIn = allowAsIn;
  }

  @Override
  public void setDefaultOriginate(boolean defaultOriginate) {
    _defaultOriginate = defaultOriginate;
  }

  public void setDefaultOriginateMap(@Nonnull String defaultOriginateMap) {
    _defaultOriginateMap = defaultOriginateMap;
  }

  @Override
  public void setInboundRouteMap(@Nonnull String inboundRouteMap) {
    _inboundRouteMap = inboundRouteMap;
  }

  @Override
  public void setNextHopSelf(boolean nextHopSelf) {
    _nextHopSelf = nextHopSelf;
  }

  @Override
  public void setOutboundRouteMap(@Nonnull String outboundRouteMap) {
    _outboundRouteMap = outboundRouteMap;
  }

  @Override
  public void setRemovePrivateAs(boolean removePrivateAs) {
    _removePrivateAs = removePrivateAs;
  }

  @Override
  public void setRouteReflectorClient(boolean routeReflectorClient) {
    _routeReflectorClient = routeReflectorClient;
  }

  @Override
  public void setSendCommunity(boolean sendCommunity) {
    _sendCommunity = sendCommunity;
  }

  @Override
  public void setSendExtendedCommunity(boolean sendExtendedCommunity) {
    _sendExtendedCommunity = sendExtendedCommunity;
  }

  /** Fills in the settings that are not configured here from those of {@code parent}. */
  void inheritUnsetFields(BgpIpv6UnicastAddressFamily parent) {
    if (_allowAsIn == null) {
      _allowAsIn = parent._allowAsIn;
    }
    if (_defaultOriginate == null) {
      _defaultOriginate = parent._defaultOriginate;
    }
    if (_defaultOriginateMap == null) {
      _defaultOriginateMap = parent._defaultOriginateMap;
    }
    if (_inboundRouteMap == null) {
      _inboundRouteMap = parent._inboundRouteMap;
    }
    if (_nextHopSelf == null) {
      _nextHopSelf = parent._nextHopSelf;
    }
    if (_outboundRouteMap == null) {
      _outboundRouteMap = parent._outboundRouteMap;
    }
    if (_removePrivateAs == null) {
      _removePrivateAs = parent._removePrivateAs;
    }
    if (_routeReflectorClient == null) {
      _routeReflectorClient = parent._routeReflectorClient;
    }
    if (_sendCommunity == null) {
      _sendCommunity = parent._sendCommunity;
    }
    if (_sendExtendedCommunity == null) {
      _sendExtendedCommunity = parent._sendExtendedCommunity;
    }
  }
}
