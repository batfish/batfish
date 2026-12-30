package org.batfish.representation.juniper;

import java.io.Serializable;
import java.util.LinkedList;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.BgpAuthenticationAlgorithm;
import org.batfish.datamodel.IntegerSpace;
import org.batfish.datamodel.Ip;

public class BgpGroup implements Serializable {

  public enum BgpGroupType {
    EXTERNAL,
    INTERNAL
  }

  public enum BgpKeepType {
    ALL,
    NONE
  }

  private @Nullable Boolean _acceptRemoteNexthop;
  private @Nullable AddPath _addPath;
  private Boolean _advertiseExternal;
  private Boolean _advertiseInactive;
  private Boolean _advertisePeerAs;
  private BgpAuthenticationAlgorithm _authenticationAlgorithm;
  private String _authenticationKey;
  private String _authenticationKeyChainName;
  private Ip _clusterId;
  private String _description;
  private @Nullable Boolean _disable;
  private @Nullable Boolean _disableLinkLocalAddress;
  private @Nonnull IntegerSpace _dropPathAttributes;
  private boolean _dynamic;
  private Boolean _ebgpMultihop;
  private Boolean _enforceFirstAs;
  private @Nullable Boolean _errorTolerance;
  private @Nullable Boolean _evpnAf;
  private final List<String> _exportPolicies;
  private @Nullable String _forwardingContext;
  protected String _groupName;
  private final List<String> _importPolicies;
  protected transient boolean _inherited;
  private @Nullable Boolean _inetUnicastAf;
  private boolean _ipv6;
  private @Nullable BgpKeepType _keep;
  private Ip _localAddress;
  private Long _localAs;
  private @Nullable Long _localPreference;
  private Integer _loops;
  private @Nullable Long _malformedRouteLimit;
  private @Nullable Integer _malformedUpdateLogInterval;
  private Boolean _multipath;
  private Boolean _multipathMultipleAs;
  private @Nullable Boolean _noMalformedRouteLimit;
  private Boolean _noPrependGlobalAs;
  private BgpGroup _parent;
  private Long _peerAs;
  private @Nullable Integer _preference;
  private @Nullable Long _receiveBufferBytes;
  private Boolean _removePrivate;
  private boolean _removePrivateAll;
  private boolean _removePrivateNearest;
  private boolean _removePrivateNoPeerLoopCheck;
  private boolean _removePrivateReplace;
  private @Nullable String _ribGroup;
  private @Nullable String _ribGroup6;
  private @Nullable Long _sendBufferBytes;
  private @Nullable Integer _ttl;
  private BgpGroupType _type;
  private @Nullable Boolean _vpnApplyExport;

  public BgpGroup() {
    _dropPathAttributes = IntegerSpace.EMPTY;
    _exportPolicies = new LinkedList<>();
    _importPolicies = new LinkedList<>();
  }

  public final void cascadeInheritance() {
    if (_inherited) {
      return;
    }
    _inherited = true;
    if (_parent != null) {
      _parent.cascadeInheritance();
      if (_acceptRemoteNexthop == null) {
        _acceptRemoteNexthop = _parent._acceptRemoteNexthop;
      }
      if (_addPath == null) {
        _addPath = _parent._addPath;
      }
      if (_advertiseExternal == null) {
        _advertiseExternal = _parent._advertiseExternal;
      }
      if (_advertiseInactive == null) {
        _advertiseInactive = _parent._advertiseInactive;
      }
      if (_advertisePeerAs == null) {
        _advertisePeerAs = _parent._advertisePeerAs;
      }
      if (_authenticationAlgorithm == null) {
        _authenticationAlgorithm = _parent._authenticationAlgorithm;
      }
      if (_authenticationKey == null) {
        _authenticationKey = _parent._authenticationKey;
      }
      if (_authenticationKeyChainName == null) {
        _authenticationKeyChainName = _parent._authenticationKeyChainName;
      }
      if (_clusterId == null) {
        _clusterId = _parent._clusterId;
      }
      // Deliberately do not inherit description
      if (_disable == null) {
        _disable = _parent._disable;
      }
      if (_disableLinkLocalAddress == null) {
        _disableLinkLocalAddress = _parent._disableLinkLocalAddress;
      }
      // Deliberately do not inherit drop-path-attributes (protocol-level only)
      if (_enforceFirstAs == null) {
        _enforceFirstAs = _parent._enforceFirstAs;
      }
      if (_errorTolerance == null) {
        _errorTolerance = _parent._errorTolerance;
      }
      // A level with any family statement replaces every family of the levels above it. Such a
      // level has a non-null _inetUnicastAf.
      if (_inetUnicastAf == null) {
        _inetUnicastAf = _parent._inetUnicastAf;
        _evpnAf = _parent._evpnAf;
      }
      if (_forwardingContext == null) {
        _forwardingContext = _parent._forwardingContext;
      }
      if (_ebgpMultihop == null) {
        _ebgpMultihop = _parent._ebgpMultihop;
      }
      if (_exportPolicies.isEmpty()) {
        _exportPolicies.addAll(_parent._exportPolicies);
      }
      if (_groupName == null) {
        _groupName = _parent._groupName;
      }
      if (_importPolicies.isEmpty()) {
        _importPolicies.addAll(_parent._importPolicies);
      }
      if (_keep == null) {
        _keep = _parent._keep;
      }
      if (_localAs == null) {
        _localAs = _parent._localAs;
      }
      if (_localPreference == null) {
        _localPreference = _parent._localPreference;
      }
      if (_loops == null) {
        _loops = _parent._loops;
      }
      if (_malformedRouteLimit == null && _noMalformedRouteLimit == null) {
        _malformedRouteLimit = _parent._malformedRouteLimit;
        _noMalformedRouteLimit = _parent._noMalformedRouteLimit;
      }
      if (_localAddress == null) {
        _localAddress = _parent._localAddress;
      }
      if (_malformedUpdateLogInterval == null) {
        _malformedUpdateLogInterval = _parent._malformedUpdateLogInterval;
      }
      if (_multipath == null) {
        _multipath = _parent._multipath;
      }
      if (_multipathMultipleAs == null) {
        _multipathMultipleAs = _parent._multipathMultipleAs;
      }
      if (_noPrependGlobalAs == null) {
        _noPrependGlobalAs = _parent._noPrependGlobalAs;
      }
      if (_peerAs == null) {
        _peerAs = _parent._peerAs;
      }
      if (_preference == null) {
        _preference = _parent._preference;
      }
      if (_receiveBufferBytes == null) {
        _receiveBufferBytes = _parent._receiveBufferBytes;
      }
      if (_removePrivate == null) {
        _removePrivate = _parent._removePrivate;
        _removePrivateAll = _parent._removePrivateAll;
        _removePrivateNearest = _parent._removePrivateNearest;
        _removePrivateNoPeerLoopCheck = _parent._removePrivateNoPeerLoopCheck;
        _removePrivateReplace = _parent._removePrivateReplace;
      }
      if (_ribGroup == null) {
        _ribGroup = _parent._ribGroup;
      }
      if (_ribGroup6 == null) {
        _ribGroup6 = _parent._ribGroup6;
      }
      if (_sendBufferBytes == null) {
        _sendBufferBytes = _parent._sendBufferBytes;
      }
      if (_ttl == null) {
        _ttl = _parent._ttl;
      }
      if (_type == null) {
        _type = _parent._type;
      }
      if (_vpnApplyExport == null) {
        _vpnApplyExport = _parent._vpnApplyExport;
      }
    }
  }

  public @Nullable Boolean getAcceptRemoteNexthop() {
    return _acceptRemoteNexthop;
  }

  /** Returns add-path configuration for family inet unicast. */
  public @Nullable AddPath getAddPath() {
    return _addPath;
  }

  public @Nonnull AddPath getOrInitAddPath() {
    if (_addPath == null) {
      _addPath = new AddPath();
    }
    return _addPath;
  }

  public Boolean getAdvertiseExternal() {
    return _advertiseExternal;
  }

  public Boolean getAdvertiseInactive() {
    return _advertiseInactive;
  }

  public Boolean getAdvertisePeerAs() {
    return _advertisePeerAs;
  }

  public BgpAuthenticationAlgorithm getAuthenticationAlgorithm() {
    return _authenticationAlgorithm;
  }

  public String getAuthenticationKey() {
    return _authenticationKey;
  }

  public String getAuthenticationKeyChainName() {
    return _authenticationKeyChainName;
  }

  public Ip getClusterId() {
    return _clusterId;
  }

  public final String getDescription() {
    return _description;
  }

  public @Nullable Boolean getDisable() {
    return _disable;
  }

  public @Nullable Boolean getDisableLinkLocalAddress() {
    return _disableLinkLocalAddress;
  }

  public @Nonnull IntegerSpace getDropPathAttributes() {
    return _dropPathAttributes;
  }

  public boolean getDynamic() {
    return _dynamic;
  }

  public Boolean getEbgpMultihop() {
    return _ebgpMultihop;
  }

  public Boolean getEnforceFirstAs() {
    return _enforceFirstAs;
  }

  public @Nullable Boolean getErrorTolerance() {
    return _errorTolerance;
  }

  public @Nullable Boolean getEvpnAf() {
    return _evpnAf;
  }

  public void setEvpnAf(@Nullable Boolean evpnAf) {
    _evpnAf = evpnAf;
  }

  /**
   * Whether the {@code family} statements that apply include IPv4 unicast. {@code null} if there
   * are no {@code family} statements, in which case IPv4 unicast is active.
   */
  public @Nullable Boolean getInetUnicastAf() {
    return _inetUnicastAf;
  }

  public void setInetUnicastAf(@Nullable Boolean inetUnicastAf) {
    _inetUnicastAf = inetUnicastAf;
  }

  public @Nullable String getForwardingContext() {
    return _forwardingContext;
  }

  public void setForwardingContext(@Nullable String forwardingContext) {
    _forwardingContext = forwardingContext;
  }

  public final List<String> getExportPolicies() {
    return _exportPolicies;
  }

  public String getGroupName() {
    return _groupName;
  }

  public final List<String> getImportPolicies() {
    return _importPolicies;
  }

  public boolean getIpv6() {
    return _ipv6;
  }

  public BgpKeepType getKeep() {
    return _keep;
  }

  public final Ip getLocalAddress() {
    return _localAddress;
  }

  public final Long getLocalAs() {
    return _localAs;
  }

  public Integer getLoops() {
    return _loops;
  }

  public @Nullable Long getMalformedRouteLimit() {
    return _malformedRouteLimit;
  }

  public @Nullable Integer getMalformedUpdateLogInterval() {
    return _malformedUpdateLogInterval;
  }

  public Boolean getMultipath() {
    return _multipath;
  }

  public Boolean getMultipathMultipleAs() {
    return _multipathMultipleAs;
  }

  public @Nullable Boolean getNoMalformedRouteLimit() {
    return _noMalformedRouteLimit;
  }

  public final BgpGroup getParent() {
    return _parent;
  }

  public Long getPeerAs() {
    return _peerAs;
  }

  public @Nullable Integer getPreference() {
    return _preference;
  }

  public void setPreference(@Nullable Integer preference) {
    _preference = preference;
  }

  public @Nullable Long getReceiveBufferBytes() {
    return _receiveBufferBytes;
  }

  /**
   * Local preference value to set on routes advertised to this group/neighbor. Distinct from
   * preference (admin distance) and from local-preference manipulated via routing policy.
   *
   * @see <a
   *     href="https://www.juniper.net/documentation/us/en/software/junos/bgp/topics/ref/statement/local-preference-edit-protocols-bgp.html">local-preference
   *     (Protocols BGP)</a>
   */
  public @Nullable Long getLocalPreference() {
    return _localPreference;
  }

  public void setLocalPreference(@Nullable Long localPreference) {
    _localPreference = localPreference;
  }

  public Boolean getRemovePrivate() {
    return _removePrivate;
  }

  public boolean getRemovePrivateAll() {
    return _removePrivateAll;
  }

  public boolean getRemovePrivateNearest() {
    return _removePrivateNearest;
  }

  public boolean getRemovePrivateNoPeerLoopCheck() {
    return _removePrivateNoPeerLoopCheck;
  }

  public boolean getRemovePrivateReplace() {
    return _removePrivateReplace;
  }

  /** Whether {@code remove-private} is configured with no modifiers. */
  public boolean isRemovePrivateBare() {
    return Boolean.TRUE.equals(_removePrivate)
        && !_removePrivateAll
        && !_removePrivateNoPeerLoopCheck
        && !_removePrivateNearest
        && !_removePrivateReplace;
  }

  public boolean isRemovePrivateAllNoPeerLoopCheck() {
    return Boolean.TRUE.equals(_removePrivate)
        && _removePrivateAll
        && _removePrivateNoPeerLoopCheck
        && !_removePrivateNearest
        && !_removePrivateReplace;
  }

  public @Nullable String getRibGroup() {
    return _ribGroup;
  }

  public @Nullable String getRibGroup6() {
    return _ribGroup6;
  }

  public @Nullable Long getSendBufferBytes() {
    return _sendBufferBytes;
  }

  public @Nullable Integer getTtl() {
    return _ttl;
  }

  public final BgpGroupType getType() {
    return _type;
  }

  public @Nullable Boolean getVpnApplyExport() {
    return _vpnApplyExport;
  }

  public void setAcceptRemoteNexthop(boolean acceptRemoteNexthop) {
    _acceptRemoteNexthop = acceptRemoteNexthop;
  }

  public void setAdvertiseExternal(boolean advertiseExternal) {
    _advertiseExternal = advertiseExternal;
  }

  public void setAdvertiseInactive(boolean advertiseInactive) {
    _advertiseInactive = advertiseInactive;
  }

  public void setAdvertisePeerAs(boolean advertisePeerAs) {
    _advertisePeerAs = advertisePeerAs;
  }

  public void setAuthenticationAlgorithm(BgpAuthenticationAlgorithm authenticationAlgorithm) {
    _authenticationAlgorithm = authenticationAlgorithm;
  }

  public void setAuthenticationKey(String authenticationKey) {
    _authenticationKey = authenticationKey;
  }

  public void setAuthenticationKeyChainName(String authenticationKeyChainName) {
    _authenticationKeyChainName = authenticationKeyChainName;
  }

  public void setClusterId(Ip clusterId) {
    _clusterId = clusterId;
  }

  public final void setDescription(String description) {
    _description = description;
  }

  public void setDisable(boolean disable) {
    _disable = disable;
  }

  public void setDisableLinkLocalAddress(boolean disableLinkLocalAddress) {
    _disableLinkLocalAddress = disableLinkLocalAddress;
  }

  public void setDropPathAttributes(@Nonnull IntegerSpace dropPathAttributes) {
    _dropPathAttributes = dropPathAttributes;
  }

  public void setDynamic(boolean dynamic) {
    _dynamic = dynamic;
  }

  public void setEbgpMultihop(boolean ebgpMultihop) {
    _ebgpMultihop = ebgpMultihop;
  }

  public void setEnforceFirstAs(Boolean enforceFirstAs) {
    _enforceFirstAs = enforceFirstAs;
  }

  public void setErrorTolerance(boolean errorTolerance) {
    _errorTolerance = errorTolerance;
  }

  public void setIpv6(boolean ipv6) {
    _ipv6 = ipv6;
  }

  public void setKeep(@Nullable BgpKeepType keep) {
    _keep = keep;
  }

  public final void setLocalAddress(Ip localAddress) {
    _localAddress = localAddress;
  }

  public final void setLocalAs(@Nullable Long localAs) {
    _localAs = localAs;
  }

  public void setLoops(int loops) {
    _loops = loops;
  }

  public void setMalformedRouteLimit(long malformedRouteLimit) {
    _malformedRouteLimit = malformedRouteLimit;
    _noMalformedRouteLimit = null;
  }

  public void setMalformedUpdateLogInterval(int malformedUpdateLogInterval) {
    _malformedUpdateLogInterval = malformedUpdateLogInterval;
  }

  public void setMultipath(Boolean multipath) {
    _multipath = multipath;
  }

  public void setMultipathMultipleAs(Boolean multipathMultipleAs) {
    _multipathMultipleAs = multipathMultipleAs;
  }

  public void setNoMalformedRouteLimit(boolean noMalformedRouteLimit) {
    _noMalformedRouteLimit = noMalformedRouteLimit;
    _malformedRouteLimit = null;
  }

  public @Nullable Boolean getNoPrependGlobalAs() {
    return _noPrependGlobalAs;
  }

  public void setNoPrependGlobalAs(@Nullable Boolean noPrependGlobalAs) {
    _noPrependGlobalAs = noPrependGlobalAs;
  }

  public final void setParent(BgpGroup parent) {
    _parent = parent;
  }

  public void setPeerAs(long peerAs) {
    _peerAs = peerAs;
  }

  public void setReceiveBufferBytes(long receiveBufferBytes) {
    _receiveBufferBytes = receiveBufferBytes;
  }

  public void setRemovePrivate(boolean removePrivate) {
    _removePrivate = removePrivate;
  }

  public void setRemovePrivateAll(boolean removePrivateAll) {
    _removePrivateAll = removePrivateAll;
  }

  public void setRemovePrivateNearest(boolean removePrivateNearest) {
    _removePrivateNearest = removePrivateNearest;
  }

  public void setRemovePrivateNoPeerLoopCheck(boolean removePrivateNoPeerLoopCheck) {
    _removePrivateNoPeerLoopCheck = removePrivateNoPeerLoopCheck;
  }

  public void setRemovePrivateReplace(boolean removePrivateReplace) {
    _removePrivateReplace = removePrivateReplace;
  }

  public void setRibGroup(@Nullable String ribGroup) {
    _ribGroup = ribGroup;
  }

  public void setRibGroup6(@Nullable String ribGroup6) {
    _ribGroup6 = ribGroup6;
  }

  public void setSendBufferBytes(long sendBufferBytes) {
    _sendBufferBytes = sendBufferBytes;
  }

  public void setTtl(@Nullable Integer ttl) {
    _ttl = ttl;
  }

  public final void setType(BgpGroupType type) {
    _type = type;
  }

  public void setVpnApplyExport(boolean vpnApplyExport) {
    _vpnApplyExport = vpnApplyExport;
  }
}
