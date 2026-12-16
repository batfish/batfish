package org.batfish.representation.palo_alto;

import java.io.Serializable;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** A rule in the collection of import or export policy rules */
public final class PolicyRule implements Serializable {
  public enum Action {
    ALLOW,
    DENY
  }

  private final @Nonnull String _name;
  private @Nullable Action _action;
  private @Nullable Boolean _enable;
  private @Nullable PolicyRuleUpdateOrigin _updateOrigin;
  private @Nullable PolicyRuleUpdateMetric _updateMetric;
  private @Nullable PolicyRuleUpdateWeight _updateWeight;
  private @Nullable PolicyRuleUpdateLocalPreference _updateLocalPreference;
  private @Nullable PolicyRuleUpdateNextHop _updateNextHop;
  private @Nullable PolicyRuleUpdateAsPath _updateAsPath;
  private @Nullable PolicyRuleCommunityUpdate _updateCommunity;
  private @Nullable PolicyRuleCommunityUpdate _updateExtendedCommunity;
  private @Nonnull Set<String> _usedBy;
  private @Nullable PolicyRuleMatchFromPeerSet _matchFromPeerSet;
  private @Nullable PolicyRuleMatchAddressPrefixSet _matchAddressPrefixSet;
  private @Nullable PolicyRuleMatchAsPathRegex _matchAsPathRegex;
  private @Nullable PolicyRuleMatchCommunityRegex _matchCommunityRegex;
  private @Nullable PolicyRuleMatchExtendedCommunityRegex _matchExtendedCommunityRegex;
  private @Nullable PolicyRuleMatchMed _matchMed;
  private @Nullable PolicyRuleMatchNextHop _matchNextHop;
  private @Nullable PolicyRuleMatchRouteTable _matchRouteTable;

  public PolicyRule(String name) {
    _name = name;
    _usedBy = new HashSet<>(1);
  }

  public @Nonnull String getName() {
    return _name;
  }

  public @Nullable Action getAction() {
    return _action;
  }

  public void setAction(@Nullable Action action) {
    _action = action;
  }

  public @Nullable PolicyRuleUpdateOrigin getUpdateOrigin() {
    return _updateOrigin;
  }

  public @Nullable PolicyRuleUpdateMetric getUpdateMetric() {
    return _updateMetric;
  }

  public @Nullable PolicyRuleUpdateWeight getUpdateWeight() {
    return _updateWeight;
  }

  public void setUpdateWeight(@Nullable PolicyRuleUpdateWeight updateWeight) {
    _updateWeight = updateWeight;
  }

  public @Nullable PolicyRuleUpdateLocalPreference getUpdateLocalPreference() {
    return _updateLocalPreference;
  }

  public void setUpdateLocalPreference(
      @Nullable PolicyRuleUpdateLocalPreference updateLocalPreference) {
    _updateLocalPreference = updateLocalPreference;
  }

  public @Nullable PolicyRuleUpdateNextHop getUpdateNextHop() {
    return _updateNextHop;
  }

  public void setUpdateNextHop(@Nullable PolicyRuleUpdateNextHop updateNextHop) {
    _updateNextHop = updateNextHop;
  }

  public @Nullable PolicyRuleUpdateAsPath getUpdateAsPath() {
    return _updateAsPath;
  }

  public void setUpdateAsPath(@Nullable PolicyRuleUpdateAsPath updateAsPath) {
    _updateAsPath = updateAsPath;
  }

  public @Nullable PolicyRuleCommunityUpdate getUpdateCommunity() {
    return _updateCommunity;
  }

  public void setUpdateCommunity(@Nullable PolicyRuleCommunityUpdate updateCommunity) {
    _updateCommunity = updateCommunity;
  }

  public @Nullable PolicyRuleCommunityUpdate getUpdateExtendedCommunity() {
    return _updateExtendedCommunity;
  }

  public void setUpdateExtendedCommunity(
      @Nullable PolicyRuleCommunityUpdate updateExtendedCommunity) {
    _updateExtendedCommunity = updateExtendedCommunity;
  }

  /**
   * The updates of this rule other than its community and extended-community updates, which are
   * read with {@link #getUpdateCommunity()} and {@link #getUpdateExtendedCommunity()}.
   */
  public @Nonnull Stream<PolicyRuleUpdate> getUpdates() {
    return Stream.of(
            _updateOrigin,
            _updateMetric,
            _updateWeight,
            _updateLocalPreference,
            _updateNextHop,
            _updateAsPath)
        .filter(Objects::nonNull);
  }

  public @Nonnull Stream<PolicyRuleMatch> getMatches() {
    return Stream.of(
            _matchAddressPrefixSet,
            _matchFromPeerSet,
            _matchAsPathRegex,
            _matchCommunityRegex,
            _matchExtendedCommunityRegex,
            _matchMed,
            _matchNextHop,
            _matchRouteTable)
        .filter(Objects::nonNull);
  }

  public @Nullable Boolean getEnable() {
    return _enable;
  }

  public void setEnable(@Nullable Boolean enable) {
    _enable = enable;
  }

  public @Nonnull Set<String> getUsedBy() {
    return _usedBy;
  }

  public void addUsedBy(@Nonnull String usedBy) {
    _usedBy.add(usedBy);
  }

  public void setUpdateOrigin(@Nullable PolicyRuleUpdateOrigin updateOrigin) {
    _updateOrigin = updateOrigin;
  }

  public void setUpdateMetric(@Nullable PolicyRuleUpdateMetric updateMetric) {
    _updateMetric = updateMetric;
  }

  public @Nullable PolicyRuleMatchFromPeerSet getMatchFromPeerSet() {
    return _matchFromPeerSet;
  }

  public void setMatchFromPeerSet(@Nullable PolicyRuleMatchFromPeerSet matchFromPeerSet) {
    _matchFromPeerSet = matchFromPeerSet;
  }

  public @Nonnull PolicyRuleMatchAddressPrefixSet getOrCreateMatchAddressPrefixSet() {
    if (_matchAddressPrefixSet == null) {
      _matchAddressPrefixSet = new PolicyRuleMatchAddressPrefixSet();
    }
    return _matchAddressPrefixSet;
  }

  public @Nullable PolicyRuleMatchAddressPrefixSet getMatchAddressPrefixSet() {
    return _matchAddressPrefixSet;
  }

  public @Nullable PolicyRuleMatchAsPathRegex getMatchAsPathRegex() {
    return _matchAsPathRegex;
  }

  public void setMatchAsPathRegex(@Nullable PolicyRuleMatchAsPathRegex matchAsPathRegex) {
    _matchAsPathRegex = matchAsPathRegex;
  }

  public @Nullable PolicyRuleMatchCommunityRegex getMatchCommunityRegex() {
    return _matchCommunityRegex;
  }

  public void setMatchCommunityRegex(@Nullable PolicyRuleMatchCommunityRegex matchCommunityRegex) {
    _matchCommunityRegex = matchCommunityRegex;
  }

  public @Nullable PolicyRuleMatchExtendedCommunityRegex getMatchExtendedCommunityRegex() {
    return _matchExtendedCommunityRegex;
  }

  public void setMatchExtendedCommunityRegex(
      @Nullable PolicyRuleMatchExtendedCommunityRegex matchExtendedCommunityRegex) {
    _matchExtendedCommunityRegex = matchExtendedCommunityRegex;
  }

  public @Nullable PolicyRuleMatchMed getMatchMed() {
    return _matchMed;
  }

  public void setMatchMed(@Nullable PolicyRuleMatchMed matchMed) {
    _matchMed = matchMed;
  }

  public @Nullable PolicyRuleMatchNextHop getMatchNextHop() {
    return _matchNextHop;
  }

  public void setMatchNextHop(@Nullable PolicyRuleMatchNextHop matchNextHop) {
    _matchNextHop = matchNextHop;
  }

  public @Nullable PolicyRuleMatchRouteTable getMatchRouteTable() {
    return _matchRouteTable;
  }

  public void setMatchRouteTable(@Nullable PolicyRuleMatchRouteTable matchRouteTable) {
    _matchRouteTable = matchRouteTable;
  }
}
