package org.batfish.representation.cisco;

import com.google.common.collect.ImmutableSet;
import java.io.Serializable;
import java.util.Collection;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip;

public abstract class BgpPeerGroup implements Serializable {

  /** Which AS paths {@code remove-private-as} removes private AS numbers from. */
  public enum RemovePrivateAsMode {
    /** Only paths made up entirely of private AS numbers. */
    BASIC,
    /** Every path ({@code remove-private-as all}). */
    ALL
  }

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

  /** Name of the as-path access-list in the inbound {@code filter-list} */
  private @Nullable String _inboundAsPathAccessList;

  /** Name of IPv4 access list used to filter inbound BGP routes to this peer */
  protected String _inboundIpAccessList;

  protected String _inboundPrefixList;
  private String _inboundRoute6Map;
  protected String _inboundRouteMap;
  private transient boolean _inherited;
  private Long _localAs;
  private Integer _maximumPaths;
  private Integer _maximumPathsEbgp;
  private Integer _maximumPathsEibgp;
  private Integer _maximumPathsIbgp;
  private Boolean _nextHopSelf;

  /** Name of the as-path access-list in the outbound {@code filter-list} */
  private @Nullable String _outboundAsPathAccessList;

  /** Name of IPv4 access list used to filter outbound BGP routes from this peer */
  protected String _outboundIpAccessList;

  protected String _outboundPrefixList;
  protected String _outboundRoute6Map;
  protected String _outboundRouteMap;
  private String _peerSession;
  protected Long _remoteAs;
  protected RemovePrivateAsMode _removePrivateAsMode;
  protected Boolean _routeReflectorClient;
  protected Boolean _sendCommunity;
  private @Nullable Boolean _sendExtendedCommunity;
  protected Boolean _shutdown;
  protected Boolean _suppressInactive;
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

  public @Nullable String getInboundAsPathAccessList() {
    return _inboundAsPathAccessList;
  }

  public @Nullable String getInboundIpAccessList() {
    return _inboundIpAccessList;
  }

  public String getInboundPrefixList() {
    return _inboundPrefixList;
  }

  public String getInboundRoute6Map() {
    return _inboundRoute6Map;
  }

  public String getInboundRouteMap() {
    return _inboundRouteMap;
  }

  public boolean getInherited() {
    return _inherited;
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

  public @Nullable String getOutboundAsPathAccessList() {
    return _outboundAsPathAccessList;
  }

  public @Nullable String getOutboundIpAccessList() {
    return _outboundIpAccessList;
  }

  public String getOutboundPrefixList() {
    return _outboundPrefixList;
  }

  public String getOutboundRoute6Map() {
    return _outboundRoute6Map;
  }

  public String getOutboundRouteMap() {
    return _outboundRouteMap;
  }

  protected final BgpPeerGroup getParentGroup(BgpProcess proc, CiscoConfiguration cv) {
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

  protected final BgpPeerGroup getParentSession(BgpProcess proc, CiscoConfiguration cv) {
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

  public @Nullable RemovePrivateAsMode getRemovePrivateAsMode() {
    return _removePrivateAsMode;
  }

  public Boolean getRouteReflectorClient() {
    return _routeReflectorClient;
  }

  public Boolean getSendCommunity() {
    return _sendCommunity;
  }

  public boolean getSendExtendedCommunity() {
    return Boolean.TRUE.equals(_sendExtendedCommunity);
  }

  public Boolean getShutdown() {
    return _shutdown;
  }

  public Boolean getSuppressInactive() {
    return _suppressInactive;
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
    if (_inboundAsPathAccessList == null) {
      _inboundAsPathAccessList = pg.getInboundAsPathAccessList();
    }
    if (_inboundIpAccessList == null) {
      _inboundIpAccessList = pg.getInboundIpAccessList();
    }
    if (_inboundPrefixList == null) {
      _inboundPrefixList = pg.getInboundPrefixList();
    }
    if (_inboundRouteMap == null) {
      _inboundRouteMap = pg.getInboundRouteMap();
    }
    if (_inboundRoute6Map == null) {
      _inboundRoute6Map = pg.getInboundRoute6Map();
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
    if (_outboundAsPathAccessList == null) {
      _outboundAsPathAccessList = pg.getOutboundAsPathAccessList();
    }
    if (_outboundIpAccessList == null) {
      _outboundIpAccessList = pg.getOutboundIpAccessList();
    }
    if (_outboundPrefixList == null) {
      _outboundPrefixList = pg.getOutboundPrefixList();
    }
    if (_outboundRouteMap == null) {
      _outboundRouteMap = pg.getOutboundRouteMap();
    }
    if (_outboundRoute6Map == null) {
      _outboundRoute6Map = pg.getOutboundRoute6Map();
    }
    if (_remoteAs == null) {
      _remoteAs = pg.getRemoteAs();
    }
    if (_removePrivateAsMode == null) {
      _removePrivateAsMode = pg.getRemovePrivateAsMode();
    }
    if (_routeReflectorClient == null) {
      _routeReflectorClient = pg.getRouteReflectorClient();
    }
    if (_sendCommunity == null) {
      _sendCommunity = pg.getSendCommunity();
    }
    if (_sendExtendedCommunity == null) {
      _sendExtendedCommunity = pg._sendExtendedCommunity;
    }
    if (_shutdown == null) {
      _shutdown = pg.getShutdown();
    }
    if (_suppressInactive == null) {
      _suppressInactive = pg.getSuppressInactive();
    }
    if (_updateSource == null) {
      _updateSource = pg.getUpdateSource();
    }
  }

  public void inheritUnsetFields(BgpProcess proc, CiscoConfiguration cv) {
    // TODO: We are not enforcing any inheritance depths limits, e.g., seven for peer-session
    // templates---https://www.cisco.com/c/en/us/td/docs/switches/lan/catalyst3850/software/release/16-11/configuration_guide/rtng/b_1611_rtng_3850_cg/configuring_bgp.html#task_pmr_wsb_fhb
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

  public void setInboundAsPathAccessList(String name) {
    _inboundAsPathAccessList = name;
  }

  public void setInboundIpAccessList(String inboundIpAccessList) {
    _inboundIpAccessList = inboundIpAccessList;
  }

  public void setInboundPrefixList(String inboundPrefixList) {
    _inboundPrefixList = inboundPrefixList;
  }

  public void setInboundRoute6Map(String inboundRoute6Map) {
    _inboundRoute6Map = inboundRoute6Map;
  }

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

  public void setNextHopSelf(boolean nextHopSelf) {
    _nextHopSelf = nextHopSelf;
  }

  public void setOutboundAsPathAccessList(String name) {
    _outboundAsPathAccessList = name;
  }

  public void setOutboundIpAccessList(String outboundIpAccessList) {
    _outboundIpAccessList = outboundIpAccessList;
  }

  public void setOutboundPrefixList(String listName) {
    _outboundPrefixList = listName;
  }

  public void setOutboundRoute6Map(String outboundRoute6Map) {
    _outboundRoute6Map = outboundRoute6Map;
  }

  public void setOutboundRouteMap(String name) {
    _outboundRouteMap = name;
  }

  public void setPeerSession(String peerSession) {
    _peerSession = peerSession;
  }

  public void setRemoteAs(long remoteAS) {
    _remoteAs = remoteAS;
  }

  public void setRemovePrivateAsMode(RemovePrivateAsMode removePrivateAsMode) {
    _removePrivateAsMode = removePrivateAsMode;
  }

  public void setRouteReflectorClient(boolean b) {
    _routeReflectorClient = b;
  }

  public void setSendCommunity(boolean sendCommunity) {
    _sendCommunity = sendCommunity;
  }

  public void setSendExtendedCommunity(boolean sendExtendedCommunity) {
    _sendExtendedCommunity = sendExtendedCommunity;
  }

  public void setShutdown(boolean shutdown) {
    _shutdown = shutdown;
  }

  public void setSuppressInactive(boolean suppressInactive) {
    _suppressInactive = suppressInactive;
  }

  public void setUpdateSource(String updateSource) {
    _updateSource = updateSource;
  }
}
