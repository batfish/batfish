package org.batfish.representation.cisco_xr;

import com.google.common.collect.ImmutableSet;
import java.io.Serializable;
import java.util.Collection;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip;

public abstract class BgpPeerGroup implements BgpAddressFamilySettings, Serializable {

  protected Boolean _active;
  protected Boolean _additionalPathsReceive;
  protected Boolean _additionalPathsSelectAll;
  protected Boolean _additionalPathsSend;
  protected Boolean _allowAsIn;
  private Set<Long> _alternateAs;
  protected Ip _clusterId;
  protected Integer _defaultMetric;
  protected Boolean _defaultOriginate;
  protected String _defaultOriginateMap;
  protected String _description;
  protected Boolean _ebgpMultihop;
  private String _groupName;
  protected String _inboundRouteMap;
  private transient boolean _inherited;
  private @Nullable BgpIpv6UnicastAddressFamily _ipv6UnicastAddressFamily;
  private Long _localAs;
  private Integer _maximumPaths;
  private Integer _maximumPathsEbgp;
  private Integer _maximumPathsEibgp;
  private Integer _maximumPathsIbgp;
  private Boolean _nextHopSelf;
  protected String _outboundRouteMap;
  private String _peerSession;
  protected Long _remoteAs;
  protected Boolean _removePrivateAs;
  protected Boolean _routeReflectorClient;
  protected Boolean _sendCommunity;
  private Boolean _sendExtendedCommunity;
  protected Boolean _shutdown;
  protected String _updateSource;

  public BgpPeerGroup() {}

  public Boolean getActive() {
    return _active;
  }

  public Boolean getAdditionalPathsReceive() {
    return _additionalPathsReceive;
  }

  public Boolean getAdditionalPathsSelectAll() {
    return _additionalPathsSelectAll;
  }

  public Boolean getAdditionalPathsSend() {
    return _additionalPathsSend;
  }

  public Boolean getAllowAsIn() {
    return _allowAsIn;
  }

  public Set<Long> getAlternateAs() {
    return _alternateAs;
  }

  public Ip getClusterId() {
    return _clusterId;
  }

  public Integer getDefaultMetric() {
    return _defaultMetric;
  }

  public Boolean getDefaultOriginate() {
    return _defaultOriginate;
  }

  public String getDefaultOriginateMap() {
    return _defaultOriginateMap;
  }

  public String getDescription() {
    return _description;
  }

  public Boolean getEbgpMultihop() {
    return _ebgpMultihop;
  }

  public String getGroupName() {
    return _groupName;
  }

  public String getInboundRouteMap() {
    return _inboundRouteMap;
  }

  public boolean getInherited() {
    return _inherited;
  }

  /** {@code null} if the address family is not enabled. */
  public @Nullable BgpIpv6UnicastAddressFamily getIpv6UnicastAddressFamily() {
    return _ipv6UnicastAddressFamily;
  }

  public @Nonnull BgpIpv6UnicastAddressFamily getOrCreateIpv6UnicastAddressFamily() {
    if (_ipv6UnicastAddressFamily == null) {
      _ipv6UnicastAddressFamily = new BgpIpv6UnicastAddressFamily();
    }
    return _ipv6UnicastAddressFamily;
  }

  public Long getLocalAs() {
    return _localAs;
  }

  public Integer getMaximumPaths() {
    return _maximumPaths;
  }

  public Integer getMaximumPathsEbgp() {
    return _maximumPathsEbgp;
  }

  public Integer getMaximumPathsEibgp() {
    return _maximumPathsEibgp;
  }

  public Integer getMaximumPathsIbgp() {
    return _maximumPathsIbgp;
  }

  public abstract String getName();

  public Boolean getNextHopSelf() {
    return _nextHopSelf;
  }

  public String getOutboundRouteMap() {
    return _outboundRouteMap;
  }

  protected final BgpPeerGroup getParentGroup(BgpProcess proc, CiscoXrConfiguration cv) {
    BgpPeerGroup parent = null;
    if (_groupName != null) {
      parent = proc.getNamedPeerGroups().get(_groupName);
      BgpProcess defaultProc = cv.getDefaultVrf().getBgpProcess();
      if (parent == null) {
        parent = defaultProc.getNamedPeerGroups().get(_groupName);
      }
    }
    return parent;
  }

  protected final BgpPeerGroup getParentSession(BgpProcess proc, CiscoXrConfiguration cv) {
    BgpPeerGroup parent = null;
    if (_peerSession != null) {
      parent = proc.getPeerSessions().get(_peerSession);
      BgpProcess defaultProc = cv.getDefaultVrf().getBgpProcess();
      if (parent == null) {
        parent = defaultProc.getPeerSessions().get(_peerSession);
      }
    }
    if (parent == null) {
      parent = proc.getMasterBgpPeerGroup();
    }
    return parent;
  }

  public String getPeerSession() {
    return _peerSession;
  }

  public Long getRemoteAs() {
    return _remoteAs;
  }

  public Boolean getRemovePrivateAs() {
    return _removePrivateAs;
  }

  public Boolean getRouteReflectorClient() {
    return _routeReflectorClient;
  }

  /** {@code null} if not configured, in which case the default depends on the type of session. */
  public @Nullable Boolean getSendCommunity() {
    return _sendCommunity;
  }

  /** {@code null} if not configured. */
  public @Nullable Boolean getSendExtendedCommunity() {
    return _sendExtendedCommunity;
  }

  public Boolean getShutdown() {
    return _shutdown;
  }

  public String getUpdateSource() {
    return _updateSource;
  }

  private void inheritUnsetFields(BgpPeerGroup pg) {
    if (_active == null) {
      _active = pg.getActive();
    }
    if (_additionalPathsReceive == null) {
      _additionalPathsReceive = pg.getAdditionalPathsReceive();
    }
    if (_additionalPathsSelectAll == null) {
      _additionalPathsSelectAll = pg.getAdditionalPathsSelectAll();
    }
    if (_additionalPathsSend == null) {
      _additionalPathsSend = pg.getAdditionalPathsSend();
    }
    if (_allowAsIn == null) {
      _allowAsIn = pg.getAllowAsIn();
    }
    if (_alternateAs == null) {
      _alternateAs = pg.getAlternateAs();
    }
    if (_clusterId == null) {
      _clusterId = pg.getClusterId();
    }
    if (_defaultOriginate == null) {
      _defaultOriginate = pg.getDefaultOriginate();
    }
    if (_defaultOriginateMap == null) {
      _defaultOriginateMap = pg.getDefaultOriginateMap();
    }
    if (_description == null) {
      _description = pg.getDescription();
    }
    if (_ebgpMultihop == null) {
      _ebgpMultihop = pg.getEbgpMultihop();
    }
    if (_inboundRouteMap == null) {
      _inboundRouteMap = pg.getInboundRouteMap();
    }
    if (pg.getIpv6UnicastAddressFamily() != null) {
      getOrCreateIpv6UnicastAddressFamily().inheritUnsetFields(pg.getIpv6UnicastAddressFamily());
    }
    if (_localAs == null) {
      _localAs = pg.getLocalAs();
    }
    if (_maximumPaths == null) {
      _maximumPaths = pg.getMaximumPaths();
    }
    if (_maximumPathsEbgp == null) {
      _maximumPathsEbgp = pg.getMaximumPathsEbgp();
    }
    if (_maximumPathsEibgp == null) {
      _maximumPathsEibgp = pg.getMaximumPathsEibgp();
    }
    if (_maximumPathsIbgp == null) {
      _maximumPathsIbgp = pg.getMaximumPathsIbgp();
    }
    if (_nextHopSelf == null) {
      _nextHopSelf = pg.getNextHopSelf();
    }
    if (_outboundRouteMap == null) {
      _outboundRouteMap = pg.getOutboundRouteMap();
    }
    if (_remoteAs == null) {
      _remoteAs = pg.getRemoteAs();
    }
    if (_removePrivateAs == null) {
      _removePrivateAs = pg.getRemovePrivateAs();
    }
    if (_routeReflectorClient == null) {
      _routeReflectorClient = pg.getRouteReflectorClient();
    }
    if (_sendCommunity == null) {
      _sendCommunity = pg.getSendCommunity();
    }
    if (_sendExtendedCommunity == null) {
      _sendExtendedCommunity = pg.getSendExtendedCommunity();
    }
    if (_shutdown == null) {
      _shutdown = pg.getShutdown();
    }
    if (_updateSource == null) {
      _updateSource = pg.getUpdateSource();
    }
  }

  public void inheritUnsetFields(BgpProcess proc, CiscoXrConfiguration cv) {
    if (_inherited) {
      return;
    }
    _inherited = true;
    BgpPeerGroup aa = getParentGroup(proc, cv);
    if (aa != null) {
      aa.inheritUnsetFields(proc, cv);
      inheritUnsetFields(aa);
    }
    BgpPeerGroup pg = getParentSession(proc, cv);
    if (pg != null) {
      pg.inheritUnsetFields(proc, cv);
      inheritUnsetFields(pg);
    }
  }

  public void setActive(boolean active) {
    _active = active;
  }

  public void setAdditionalPathsReceive(Boolean additionalPathsReceive) {
    _additionalPathsReceive = additionalPathsReceive;
  }

  public void setAdditionalPathsSelectAll(Boolean additionalPathsSelectAll) {
    _additionalPathsSelectAll = additionalPathsSelectAll;
  }

  public void setAdditionalPathsSend(Boolean additionalPathsSend) {
    _additionalPathsSend = additionalPathsSend;
  }

  @Override
  public void setAllowAsIn(boolean allowAsIn) {
    _allowAsIn = allowAsIn;
  }

  public void setAlternateAs(@Nonnull Collection<Long> alternateAs) {
    _alternateAs = ImmutableSet.copyOf(alternateAs);
  }

  public void setClusterId(Ip ip) {
    _clusterId = ip;
  }

  public void setDefaultMetric(int defaultMetric) {
    _defaultMetric = defaultMetric;
  }

  @Override
  public void setDefaultOriginate(boolean b) {
    _defaultOriginate = b;
  }

  public void setDefaultOriginateMap(String routeMapName) {
    _defaultOriginateMap = routeMapName;
  }

  public void setDescription(String description) {
    _description = description;
  }

  public void setEbgpMultihop(boolean ebgpMultihop) {
    _ebgpMultihop = ebgpMultihop;
  }

  public void setGroupName(String groupName) {
    _groupName = groupName;
  }

  @Override
  public void setInboundRouteMap(String name) {
    _inboundRouteMap = name;
  }

  public void setLocalAs(Long localAs) {
    _localAs = localAs;
  }

  public void setMaximumPaths(Integer maximumPaths) {
    _maximumPaths = maximumPaths;
  }

  public void setMaximumPathsEbgp(Integer maximumPathsEbgp) {
    _maximumPathsEbgp = maximumPathsEbgp;
  }

  public void setMaximumPathsEibgp(Integer maximumPathsEibgp) {
    _maximumPathsEibgp = maximumPathsEibgp;
  }

  public void setMaximumPathsIbgp(Integer maximumPathsIbgp) {
    _maximumPathsIbgp = maximumPathsIbgp;
  }

  @Override
  public void setNextHopSelf(boolean nextHopSelf) {
    _nextHopSelf = nextHopSelf;
  }

  @Override
  public void setOutboundRouteMap(String name) {
    _outboundRouteMap = name;
  }

  public void setPeerSession(String peerSession) {
    _peerSession = peerSession;
  }

  public void setRemoteAs(long remoteAS) {
    _remoteAs = remoteAS;
  }

  @Override
  public void setRemovePrivateAs(boolean removePrivateAs) {
    _removePrivateAs = removePrivateAs;
  }

  @Override
  public void setRouteReflectorClient(boolean b) {
    _routeReflectorClient = b;
  }

  @Override
  public void setSendCommunity(boolean sendCommunity) {
    _sendCommunity = sendCommunity;
  }

  @Override
  public void setSendExtendedCommunity(boolean sendExtendedCommunity) {
    _sendExtendedCommunity = sendExtendedCommunity;
  }

  public void setShutdown(boolean shutdown) {
    _shutdown = shutdown;
  }

  public void setUpdateSource(String updateSource) {
    _updateSource = updateSource;
  }
}
