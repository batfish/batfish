package org.batfish.representation.cisco_xr;

/** The settings of a BGP neighbor or group that are configured per address family. */
public interface BgpAddressFamilySettings {

  void setAllowAsIn(boolean allowAsIn);

  void setDefaultOriginate(boolean defaultOriginate);

  void setInboundRouteMap(String name);

  void setNextHopSelf(boolean nextHopSelf);

  void setOutboundRouteMap(String name);

  void setRemovePrivateAs(boolean removePrivateAs);

  void setRouteReflectorClient(boolean routeReflectorClient);

  void setSendCommunity(boolean sendCommunity);

  void setSendExtendedCommunity(boolean sendExtendedCommunity);
}
