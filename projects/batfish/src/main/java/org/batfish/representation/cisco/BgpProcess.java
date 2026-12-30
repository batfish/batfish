package org.batfish.representation.cisco;

import java.io.Serializable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.BgpTieBreaker;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.Prefix6;

public class BgpProcess implements Serializable {

  private static final int DEFAULT_BGP_DEFAULT_METRIC = 0;

  private Map<String, NamedBgpPeerGroup> _afGroups;

  private Map<Prefix6, BgpAggregateIpv6Network> _aggregateIpv6Networks;

  private Map<Prefix, BgpAggregateIpv4Network> _aggregateNetworks;

  private Set<BgpPeerGroup> _allPeerGroups;

  private @Nullable Boolean _alwaysCompareMed;
  private @Nullable Boolean _bestpathAigpIgnore;
  private @Nullable Boolean _bestpathAsPathIgnore;
  private @Nullable Boolean _bestpathCostCommunityIgnore;
  private @Nullable Boolean _bestpathMedConfed;
  private @Nullable Boolean _bestpathMedMissingAsWorst;
  private @Nullable BgpBestpathPrefixValidate _bestpathPrefixValidate;

  private @Nullable Boolean _asPathMultipathRelax;

  private Ip _clusterId;
  private @Nullable Long _confederation;
  private final @Nonnull Set<Long> _confederationMembers;
  // TODO Make default-information originate specific to address-family
  private boolean _defaultInformationOriginate;
  private boolean _defaultIpv4Activate;

  private boolean _defaultIpv6Activate;

  private Map<Prefix, DynamicIpBgpPeerGroup> _dynamicIpPeerGroups;

  private Map<Prefix6, DynamicIpv6BgpPeerGroup> _dynamicIpv6PeerGroups;

  private @Nullable Boolean _enforceFirstAs;

  private Map<Prefix, BgpNetwork> _ipNetworks;

  private Map<Ip, IpBgpPeerGroup> _ipPeerGroups;

  private Map<Prefix6, BgpNetwork6> _ipv6Networks;

  private Map<Ip6, Ipv6BgpPeerGroup> _ipv6PeerGroups;

  private MasterBgpPeerGroup _masterBgpPeerGroup;

  private @Nullable Integer _maxasLimit;
  private @Nullable Long _defaultLocalPreference;

  private Integer _maximumPaths;

  private Integer _maximumPathsEbgp;

  private Integer _maximumPathsIbgp;

  private Map<String, NamedBgpPeerGroup> _namedPeerGroups;

  private Map<String, NamedBgpPeerGroup> _peerSessions;

  private final long _procnum;

  private boolean _redistributeInternal;

  private final Map<RoutingProtocolInstance, BgpRedistributionPolicy> _redistributionPolicies;

  private Ip _routerId;

  private @Nullable Integer _ebgpAdminCost;

  private @Nullable Integer _ibgpAdminCost;

  private @Nullable Integer _localAdminCost;

  private BgpTieBreaker _tieBreaker;

  public BgpProcess(long procnum) {
    _afGroups = new HashMap<>();
    _aggregateNetworks = new HashMap<>();
    _aggregateIpv6Networks = new HashMap<>();
    _allPeerGroups = new HashSet<>();
    _confederationMembers = new TreeSet<>();
    _defaultIpv4Activate = true;
    _dynamicIpPeerGroups = new HashMap<>();
    _dynamicIpv6PeerGroups = new HashMap<>();
    _namedPeerGroups = new HashMap<>();
    _ipNetworks = new LinkedHashMap<>();
    _ipPeerGroups = new HashMap<>();
    _ipv6Networks = new LinkedHashMap<>();
    _ipv6PeerGroups = new HashMap<>();
    _peerSessions = new HashMap<>();
    _procnum = procnum;
    _redistributionPolicies = new HashMap<>();
    _masterBgpPeerGroup = new MasterBgpPeerGroup();
    _masterBgpPeerGroup.setDefaultMetric(DEFAULT_BGP_DEFAULT_METRIC);
  }

  public @Nonnull DynamicIpBgpPeerGroup addDynamicIpPeerGroup(Prefix prefix) {
    DynamicIpBgpPeerGroup pg = new DynamicIpBgpPeerGroup(prefix);
    if (_defaultIpv4Activate) {
      pg.setActive(true);
    }
    _dynamicIpPeerGroups.put(prefix, pg);
    _allPeerGroups.add(pg);
    return pg;
  }

  public @Nonnull DynamicIpv6BgpPeerGroup addDynamicIpv6PeerGroup(Prefix6 prefix6) {
    DynamicIpv6BgpPeerGroup pg = new DynamicIpv6BgpPeerGroup(prefix6);
    if (_defaultIpv6Activate) {
      pg.setActive(true);
    }
    _dynamicIpv6PeerGroups.put(prefix6, pg);
    _allPeerGroups.add(pg);
    return pg;
  }

  public @Nonnull IpBgpPeerGroup addIpPeerGroup(Ip ip) {
    IpBgpPeerGroup pg = new IpBgpPeerGroup(ip);
    if (_defaultIpv4Activate) {
      pg.setActive(true);
    }
    _ipPeerGroups.put(ip, pg);
    _allPeerGroups.add(pg);
    return pg;
  }

  public @Nonnull Ipv6BgpPeerGroup addIpv6PeerGroup(Ip6 ip6) {
    Ipv6BgpPeerGroup pg = new Ipv6BgpPeerGroup(ip6);
    if (_defaultIpv6Activate) {
      pg.setActive(true);
    }
    _ipv6PeerGroups.put(ip6, pg);
    _allPeerGroups.add(pg);
    return pg;
  }

  public @Nonnull NamedBgpPeerGroup addNamedPeerGroup(String name) {
    NamedBgpPeerGroup pg = new NamedBgpPeerGroup(name);
    _namedPeerGroups.put(name, pg);
    _allPeerGroups.add(pg);
    return pg;
  }

  public void addPeerSession(String name) {
    NamedBgpPeerGroup pg = new NamedBgpPeerGroup(name);
    _peerSessions.put(name, pg);
    _allPeerGroups.add(pg);
  }

  public Map<String, NamedBgpPeerGroup> getAfGroups() {
    return _afGroups;
  }

  public Map<Prefix6, BgpAggregateIpv6Network> getAggregateIpv6Networks() {
    return _aggregateIpv6Networks;
  }

  public Map<Prefix, BgpAggregateIpv4Network> getAggregateNetworks() {
    return _aggregateNetworks;
  }

  public Set<BgpPeerGroup> getAllPeerGroups() {
    return _allPeerGroups;
  }

  /**
   * {@code bgp always-compare-med} or {@code bgp bestpath med always}, or {@code null} if not
   * configured.
   */
  public @Nullable Boolean getAlwaysCompareMed() {
    return _alwaysCompareMed;
  }

  /** {@code bgp bestpath aigp ignore}, or {@code null} if not configured. */
  public @Nullable Boolean getBestpathAigpIgnore() {
    return _bestpathAigpIgnore;
  }

  /** {@code bgp bestpath as-path ignore}, or {@code null} if not configured. */
  public @Nullable Boolean getBestpathAsPathIgnore() {
    return _bestpathAsPathIgnore;
  }

  /** {@code bgp bestpath cost-community ignore}, or {@code null} if not configured. */
  public @Nullable Boolean getBestpathCostCommunityIgnore() {
    return _bestpathCostCommunityIgnore;
  }

  /** {@code bgp bestpath prefix-validate}, or {@code null} if not configured. */
  public @Nullable BgpBestpathPrefixValidate getBestpathPrefixValidate() {
    return _bestpathPrefixValidate;
  }

  /** {@code bgp bestpath med confed}, or {@code null} if not configured. */
  public @Nullable Boolean getBestpathMedConfed() {
    return _bestpathMedConfed;
  }

  /** {@code bgp bestpath med missing-as-worst}, or {@code null} if not configured. */
  public @Nullable Boolean getBestpathMedMissingAsWorst() {
    return _bestpathMedMissingAsWorst;
  }

  /** {@code bgp bestpath as-path multipath-relax}, or {@code null} if not configured. */
  public @Nullable Boolean getAsPathMultipathRelax() {
    return _asPathMultipathRelax;
  }

  public Ip getClusterId() {
    return _clusterId;
  }

  public @Nullable Long getConfederation() {
    return _confederation;
  }

  public void setConfederation(@Nullable Long confederation) {
    _confederation = confederation;
  }

  public @Nonnull Set<Long> getConfederationMembers() {
    return _confederationMembers;
  }

  public boolean getDefaultInformationOriginate() {
    return _defaultInformationOriginate;
  }

  public void setDefaultInformationOriginate(boolean defaultInformationOriginate) {
    _defaultInformationOriginate = defaultInformationOriginate;
  }

  public int getDefaultMetric() {
    return _masterBgpPeerGroup.getDefaultMetric();
  }

  public Map<Prefix, DynamicIpBgpPeerGroup> getDynamicIpPeerGroups() {
    return _dynamicIpPeerGroups;
  }

  public Map<Prefix6, DynamicIpv6BgpPeerGroup> getDynamicIpv6PeerGroups() {
    return _dynamicIpv6PeerGroups;
  }

  public @Nullable Boolean getEnforceFirstAs() {
    return _enforceFirstAs;
  }

  public void setEnforceFirstAs(@Nullable Boolean enforceFirstAs) {
    _enforceFirstAs = enforceFirstAs;
  }

  public Map<Prefix, BgpNetwork> getIpNetworks() {
    return _ipNetworks;
  }

  public Map<Ip, IpBgpPeerGroup> getIpPeerGroups() {
    return _ipPeerGroups;
  }

  public Map<Prefix6, BgpNetwork6> getIpv6Networks() {
    return _ipv6Networks;
  }

  public Map<Ip6, Ipv6BgpPeerGroup> getIpv6PeerGroups() {
    return _ipv6PeerGroups;
  }

  public MasterBgpPeerGroup getMasterBgpPeerGroup() {
    return _masterBgpPeerGroup;
  }

  /** The {@code bgp default local-preference} value, if configured. */
  public @Nullable Long getDefaultLocalPreference() {
    return _defaultLocalPreference;
  }

  public void setDefaultLocalPreference(@Nullable Long defaultLocalPreference) {
    _defaultLocalPreference = defaultLocalPreference;
  }

  /** The longest AS path accepted from a neighbor, from {@code bgp maxas-limit}. */
  public @Nullable Integer getMaxasLimit() {
    return _maxasLimit;
  }

  public void setMaxasLimit(@Nullable Integer maxasLimit) {
    _maxasLimit = maxasLimit;
  }

  public Integer getMaximumPaths() {
    return _maximumPaths;
  }

  public Integer getMaximumPathsEbgp() {
    return _maximumPathsEbgp;
  }

  public Integer getMaximumPathsIbgp() {
    return _maximumPathsIbgp;
  }

  public Map<String, NamedBgpPeerGroup> getNamedPeerGroups() {
    return _namedPeerGroups;
  }

  public Map<String, NamedBgpPeerGroup> getPeerSessions() {
    return _peerSessions;
  }

  public long getProcnum() {
    return _procnum;
  }

  /** Whether {@code bgp redistribute-internal} lets IGPs redistribute iBGP routes. */
  public boolean getRedistributeInternal() {
    return _redistributeInternal;
  }

  public void setRedistributeInternal(boolean redistributeInternal) {
    _redistributeInternal = redistributeInternal;
  }

  /** The distance of eBGP routes set by {@code distance bgp}. */
  public @Nullable Integer getEbgpAdminCost() {
    return _ebgpAdminCost;
  }

  public void setEbgpAdminCost(int ebgpAdminCost) {
    _ebgpAdminCost = ebgpAdminCost;
  }

  /** The distance of iBGP routes set by {@code distance bgp}. */
  public @Nullable Integer getIbgpAdminCost() {
    return _ibgpAdminCost;
  }

  public void setIbgpAdminCost(int ibgpAdminCost) {
    _ibgpAdminCost = ibgpAdminCost;
  }

  /** The distance of locally generated BGP routes set by {@code distance bgp}. */
  public @Nullable Integer getLocalAdminCost() {
    return _localAdminCost;
  }

  public void setLocalAdminCost(int localAdminCost) {
    _localAdminCost = localAdminCost;
  }

  public Map<RoutingProtocolInstance, BgpRedistributionPolicy> getRedistributionPolicies() {
    return _redistributionPolicies;
  }

  public Ip getRouterId() {
    return _routerId;
  }

  public BgpTieBreaker getTieBreaker() {
    return _tieBreaker;
  }

  public void setAlwaysCompareMed(@Nullable Boolean alwaysCompareMed) {
    _alwaysCompareMed = alwaysCompareMed;
  }

  public void setBestpathAigpIgnore(@Nullable Boolean bestpathAigpIgnore) {
    _bestpathAigpIgnore = bestpathAigpIgnore;
  }

  public void setBestpathAsPathIgnore(@Nullable Boolean bestpathAsPathIgnore) {
    _bestpathAsPathIgnore = bestpathAsPathIgnore;
  }

  public void setBestpathCostCommunityIgnore(@Nullable Boolean bestpathCostCommunityIgnore) {
    _bestpathCostCommunityIgnore = bestpathCostCommunityIgnore;
  }

  public void setBestpathPrefixValidate(
      @Nullable BgpBestpathPrefixValidate bestpathPrefixValidate) {
    _bestpathPrefixValidate = bestpathPrefixValidate;
  }

  public void setBestpathMedConfed(@Nullable Boolean bestpathMedConfed) {
    _bestpathMedConfed = bestpathMedConfed;
  }

  public void setBestpathMedMissingAsWorst(@Nullable Boolean bestpathMedMissingAsWorst) {
    _bestpathMedMissingAsWorst = bestpathMedMissingAsWorst;
  }

  public void setAsPathMultipathRelax(@Nullable Boolean asPathMultipathRelax) {
    _asPathMultipathRelax = asPathMultipathRelax;
  }

  public void setClusterId(Ip clusterId) {
    _clusterId = clusterId;
  }

  public void setMaximumPaths(Integer maximumPaths) {
    _maximumPaths = maximumPaths;
  }

  public void setMaximumPathsEbgp(Integer maximumPathsEbgp) {
    _maximumPathsEbgp = maximumPathsEbgp;
  }

  public void setMaximumPathsIbgp(Integer maximumPathsIbgp) {
    _maximumPathsIbgp = maximumPathsIbgp;
  }

  public void setRouterId(Ip routerId) {
    _routerId = routerId;
  }

  public void setTieBreaker(BgpTieBreaker tieBreaker) {
    _tieBreaker = tieBreaker;
  }
}
