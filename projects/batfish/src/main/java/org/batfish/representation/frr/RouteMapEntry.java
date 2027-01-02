package org.batfish.representation.frr;

import java.io.Serializable;
import java.util.Objects;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.LineAction;

/** Entry in a route-map supplying match conditions and transformations for a route */
@ParametersAreNonnullByDefault
public final class RouteMapEntry implements Serializable {

  private final @Nonnull LineAction _action;
  private @Nullable RouteMapCall _call;
  private @Nullable RouteMapContinue _continue;
  private @Nullable RouteMapMatchAsPath _matchAsPath;
  private @Nullable RouteMapMatchCommunity _matchCommunity;
  private @Nullable RouteMapMatchInterface _matchInterface;
  private @Nullable RouteMapMatchIpAddressPrefixLen _matchIpAddressPrefixLen;
  private @Nullable RouteMapMatchIpAddressPrefixList _matchIpAddressPrefixList;
  private @Nullable Integer _matchIpv6AddressPrefixLen;
  private @Nullable String _matchIpv6AddressPrefixList;
  private @Nullable RouteMapMatchSourceProtocol _matchSourceProtocol;
  private @Nullable RouteMapMatchTag _matchTag;
  private final int _number;
  private @Nullable String _description;

  private @Nullable RouteMapSetPrependAsPath _setAsPath;
  private @Nullable RouteMapSetExcludeAsPath _setExcludeAsPath;
  private @Nullable RouteMapSetMetric _setMetric;
  private @Nullable RouteMapSetMetricType _setMetricType;
  private @Nullable RouteMapSetIpNextHopLiteral _setIpNextHop;
  private @Nullable Ip6 _setIpv6NextHopGlobal;
  private @Nullable Ip6 _setIpv6NextHopLocal;
  private boolean _setIpv6NextHopPeerAddress;
  private boolean _setIpv6NextHopPreferGlobal;
  private @Nullable RouteMapSetCommListDelete _setCommListDelete;
  private @Nullable RouteMapSetCommunity _setCommunity;
  private @Nullable RouteMapSetExtcommunityRt _setExtcommunityRt;
  private @Nullable RouteMapSetLocalPreference _setLocalPreference;
  private @Nullable RouteMapSetOrigin _setOrigin;
  private @Nullable RouteMapSetTag _setTag;
  private @Nullable RouteMapSetWeight _setWeight;

  public RouteMapEntry(int number, LineAction action) {
    _number = number;
    _action = action;
  }

  public @Nonnull LineAction getAction() {
    return _action;
  }

  public @Nullable RouteMapCall getCall() {
    return _call;
  }

  public void setCall(@Nullable RouteMapCall call) {
    _call = call;
  }

  /** Return stream of match statements for this entry. */
  public @Nonnull Stream<RouteMapMatch> getMatches() {
    return Stream.of(
            _matchAsPath,
            _matchInterface,
            _matchCommunity,
            _matchIpAddressPrefixLen,
            _matchIpAddressPrefixList,
            _matchSourceProtocol,
            _matchTag)
        .filter(Objects::nonNull);
  }

  public @Nullable RouteMapMatchAsPath getMatchAsPath() {
    return _matchAsPath;
  }

  public @Nullable RouteMapMatchInterface getMatchInterface() {
    return _matchInterface;
  }

  public @Nullable RouteMapMatchCommunity getMatchCommunity() {
    return _matchCommunity;
  }

  public @Nullable RouteMapMatchIpAddressPrefixLen getMatchIpAddressPrefixLen() {
    return _matchIpAddressPrefixLen;
  }

  public void setMatchIpAddressPrefixLen(
      @Nullable RouteMapMatchIpAddressPrefixLen matchIpAddressPrefixLen) {
    _matchIpAddressPrefixLen = matchIpAddressPrefixLen;
  }

  public @Nullable RouteMapMatchIpAddressPrefixList getMatchIpAddressPrefixList() {
    return _matchIpAddressPrefixList;
  }

  /** The prefix length of {@code match ipv6 address prefix-len}. Not converted. */
  public @Nullable Integer getMatchIpv6AddressPrefixLen() {
    return _matchIpv6AddressPrefixLen;
  }

  public void setMatchIpv6AddressPrefixLen(@Nullable Integer matchIpv6AddressPrefixLen) {
    _matchIpv6AddressPrefixLen = matchIpv6AddressPrefixLen;
  }

  /** The IPv6 prefix list of {@code match ipv6 address prefix-list}. Not converted. */
  public @Nullable String getMatchIpv6AddressPrefixList() {
    return _matchIpv6AddressPrefixList;
  }

  public void setMatchIpv6AddressPrefixList(@Nullable String matchIpv6AddressPrefixList) {
    _matchIpv6AddressPrefixList = matchIpv6AddressPrefixList;
  }

  public @Nullable RouteMapMatchSourceProtocol getMatchSourceProtocol() {
    return _matchSourceProtocol;
  }

  public void setMatchSourceProtocol(@Nullable RouteMapMatchSourceProtocol matchSourceProtocol) {
    _matchSourceProtocol = matchSourceProtocol;
  }

  public @Nullable RouteMapMatchTag getMatchTag() {
    return _matchTag;
  }

  public void setMatchTag(@Nullable RouteMapMatchTag matchTag) {
    _matchTag = matchTag;
  }

  public int getNumber() {
    return _number;
  }

  public @Nullable String getDescription() {
    return _description;
  }

  /** Return stream of set statements for this entry. */
  public @Nonnull Stream<RouteMapSet> getSets() {
    return Stream.of(
            _setAsPath,
            _setExcludeAsPath,
            _setCommListDelete,
            _setMetric,
            _setMetricType,
            _setIpNextHop,
            _setCommunity,
            _setExtcommunityRt,
            _setLocalPreference,
            _setOrigin,
            _setTag,
            _setWeight)
        .filter(Objects::nonNull);
  }

  public @Nullable RouteMapSetPrependAsPath getSetAsPath() {
    return _setAsPath;
  }

  public @Nullable RouteMapSetExcludeAsPath getSetExcludeAsPath() {
    return _setExcludeAsPath;
  }

  public @Nullable RouteMapSetMetric getSetMetric() {
    return _setMetric;
  }

  public @Nullable RouteMapSetMetricType getSetMetricType() {
    return _setMetricType;
  }

  public @Nullable RouteMapSetIpNextHopLiteral getSetIpNextHop() {
    return _setIpNextHop;
  }

  /** The address of {@code set ipv6 next-hop global}. Not converted. */
  public @Nullable Ip6 getSetIpv6NextHopGlobal() {
    return _setIpv6NextHopGlobal;
  }

  public void setSetIpv6NextHopGlobal(@Nullable Ip6 setIpv6NextHopGlobal) {
    _setIpv6NextHopGlobal = setIpv6NextHopGlobal;
  }

  /** The address of {@code set ipv6 next-hop local}. Not converted. */
  public @Nullable Ip6 getSetIpv6NextHopLocal() {
    return _setIpv6NextHopLocal;
  }

  public void setSetIpv6NextHopLocal(@Nullable Ip6 setIpv6NextHopLocal) {
    _setIpv6NextHopLocal = setIpv6NextHopLocal;
  }

  /** Whether {@code set ipv6 next-hop peer-address} is configured. Not converted. */
  public boolean getSetIpv6NextHopPeerAddress() {
    return _setIpv6NextHopPeerAddress;
  }

  public void setSetIpv6NextHopPeerAddress(boolean setIpv6NextHopPeerAddress) {
    _setIpv6NextHopPeerAddress = setIpv6NextHopPeerAddress;
  }

  /** Whether {@code set ipv6 next-hop prefer-global} is configured. Not converted. */
  public boolean getSetIpv6NextHopPreferGlobal() {
    return _setIpv6NextHopPreferGlobal;
  }

  public void setSetIpv6NextHopPreferGlobal(boolean setIpv6NextHopPreferGlobal) {
    _setIpv6NextHopPreferGlobal = setIpv6NextHopPreferGlobal;
  }

  public @Nullable RouteMapSetCommListDelete getSetCommListDelete() {
    return _setCommListDelete;
  }

  public @Nullable RouteMapSetCommunity getSetCommunity() {
    return _setCommunity;
  }

  public @Nullable RouteMapSetExtcommunityRt getSetExtcommunityRt() {
    return _setExtcommunityRt;
  }

  public @Nullable RouteMapSetWeight getSetWeight() {
    return _setWeight;
  }

  public void setMatchAsPath(@Nullable RouteMapMatchAsPath matchAsPath) {
    _matchAsPath = matchAsPath;
  }

  public void setMatchInterface(@Nullable RouteMapMatchInterface matchInterface) {
    _matchInterface = matchInterface;
  }

  public void setMatchCommunity(@Nullable RouteMapMatchCommunity matchCommunity) {
    _matchCommunity = matchCommunity;
  }

  public void setMatchIpAddressPrefixList(
      @Nullable RouteMapMatchIpAddressPrefixList matchIpAddressPrefixList) {
    _matchIpAddressPrefixList = matchIpAddressPrefixList;
  }

  public void setDescription(@Nullable String description) {
    _description = description;
  }

  public void setSetAsPath(@Nullable RouteMapSetPrependAsPath setAsPath) {
    _setAsPath = setAsPath;
  }

  public void setSetExcludeAsPath(@Nullable RouteMapSetExcludeAsPath setExcludeAsPath) {
    _setExcludeAsPath = setExcludeAsPath;
  }

  public void setSetIpNextHop(@Nullable RouteMapSetIpNextHopLiteral setIpNextHop) {
    _setIpNextHop = setIpNextHop;
  }

  public void setSetMetric(@Nullable RouteMapSetMetric setMetric) {
    _setMetric = setMetric;
  }

  public void setSetMetricType(RouteMapSetMetricType setMetricType) {
    _setMetricType = setMetricType;
  }

  public void setSetWeight(@Nullable RouteMapSetWeight setWeight) {
    _setWeight = setWeight;
  }

  public void setSetCommListDelete(@Nullable RouteMapSetCommListDelete setCommListDelete) {
    _setCommListDelete = setCommListDelete;
  }

  public void setSetCommunity(@Nullable RouteMapSetCommunity setCommunity) {
    _setCommunity = setCommunity;
  }

  public void setSetExtcommunityRt(@Nullable RouteMapSetExtcommunityRt setExtcommunityRt) {
    _setExtcommunityRt = setExtcommunityRt;
  }

  public @Nullable RouteMapSetLocalPreference getSetLocalPreference() {
    return _setLocalPreference;
  }

  public void setSetLocalPreference(@Nullable RouteMapSetLocalPreference setLocalPreference) {
    _setLocalPreference = setLocalPreference;
  }

  public @Nullable RouteMapSetTag getSetTag() {
    return _setTag;
  }

  public void setSetTag(@Nullable RouteMapSetTag setTag) {
    _setTag = setTag;
  }

  public @Nullable RouteMapContinue getContinue() {
    return _continue;
  }

  public void setContinue(@Nullable RouteMapContinue aContinue) {
    _continue = aContinue;
  }

  public @Nullable RouteMapSetOrigin getSetOrigin() {
    return _setOrigin;
  }

  public void setSetOrigin(RouteMapSetOrigin setOrigin) {
    _setOrigin = setOrigin;
  }
}
