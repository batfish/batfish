package org.batfish.representation.frr;

import com.google.common.collect.ImmutableMap;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.common.util.CollectionUtil;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.Prefix;

/** BGP configuration for a particular VRF. */
public class BgpVrf implements Serializable {

  private @Nullable Boolean _alwaysCompareMed;
  private @Nullable Boolean _bestpathMedConfed;
  private @Nullable Boolean _bestpathMedMissingAsWorst;
  private boolean _defaultIpv4Unicast;
  private @Nullable Long _autonomousSystem;
  private @Nullable Boolean _asPathMultipathRelax;
  private final @Nonnull Map<String, BgpNeighbor> _neighbors;
  private @Nonnull Map<Prefix, BgpNetwork> _networks;
  private @Nullable BgpIpv4UnicastAddressFamily _ipv4Unicast;
  private @Nullable BgpL2vpnEvpnAddressFamily _l2VpnEvpn;
  private @Nullable Ip _routerId;
  private @Nullable Ip _clusterId;
  private final @Nonnull String _vrfName;
  private @Nullable Long _confederationId;
  private final @Nonnull Set<Long> _confederationPeers = new TreeSet<>();
  private @Nullable Long _maxMedAdministrative;
  private @Nullable String _tableMap;
  private final @Nonnull Map<FrrRoutingProtocol, BgpRedistributionPolicy> _redistributionPolicies;

  public BgpVrf(String vrfName) {
    // the default is true unless explicitly disabled (via "no bgp default ipv4-unicast")
    _defaultIpv4Unicast = true;
    _vrfName = vrfName;
    _neighbors = new HashMap<>();
    _networks = ImmutableMap.of();
    _redistributionPolicies = new TreeMap<>();
  }

  public boolean isIpv4UnicastActive() {
    return _defaultIpv4Unicast || (_ipv4Unicast != null);
  }

  public boolean getDefaultIpv4Unicast() {
    return _defaultIpv4Unicast;
  }

  public void setDefaultIpv4Unicast(boolean defaultIpv4Unicast) {
    _defaultIpv4Unicast = defaultIpv4Unicast;
  }

  public @Nullable Boolean getAsPathMultipathRelax() {
    return _asPathMultipathRelax;
  }

  public void setAsPathMultipathRelax(@Nullable Boolean asPathMultipathRelax) {
    _asPathMultipathRelax = asPathMultipathRelax;
  }

  /** {@code bgp always-compare-med}, or {@code null} if not configured. */
  public @Nullable Boolean getAlwaysCompareMed() {
    return _alwaysCompareMed;
  }

  public void setAlwaysCompareMed(@Nullable Boolean alwaysCompareMed) {
    _alwaysCompareMed = alwaysCompareMed;
  }

  /** {@code bgp bestpath med confed}, or {@code null} if not configured. */
  public @Nullable Boolean getBestpathMedConfed() {
    return _bestpathMedConfed;
  }

  public void setBestpathMedConfed(@Nullable Boolean bestpathMedConfed) {
    _bestpathMedConfed = bestpathMedConfed;
  }

  /** {@code bgp bestpath med missing-as-worst}, or {@code null} if not configured. */
  public @Nullable Boolean getBestpathMedMissingAsWorst() {
    return _bestpathMedMissingAsWorst;
  }

  public void setBestpathMedMissingAsWorst(@Nullable Boolean bestpathMedMissingAsWorst) {
    _bestpathMedMissingAsWorst = bestpathMedMissingAsWorst;
  }

  public @Nullable Long getMaxMedAdministrative() {
    return _maxMedAdministrative;
  }

  public void setMaxMedAdministrative(@Nullable Long maxMedAdministrative) {
    _maxMedAdministrative = maxMedAdministrative;
  }

  public @Nullable Long getAutonomousSystem() {
    return _autonomousSystem;
  }

  public @Nonnull Map<String, BgpNeighbor> getNeighbors() {
    return _neighbors;
  }

  public @Nullable BgpIpv4UnicastAddressFamily getIpv4Unicast() {
    return _ipv4Unicast;
  }

  public BgpIpv4UnicastAddressFamily getOrCreateIpv4Unicast() {
    if (_ipv4Unicast != null) {
      return _ipv4Unicast;
    }
    _ipv4Unicast = new BgpIpv4UnicastAddressFamily();
    return _ipv4Unicast;
  }

  public @Nullable BgpL2vpnEvpnAddressFamily getL2VpnEvpn() {
    return _l2VpnEvpn;
  }

  public @Nullable Ip getRouterId() {
    return _routerId;
  }

  public @Nullable Ip getClusterId() {
    return _clusterId;
  }

  public @Nonnull String getVrfName() {
    return _vrfName;
  }

  public void setAutonomousSystem(@Nullable Long autonomousSystem) {
    _autonomousSystem = autonomousSystem;
  }

  public void setIpv4Unicast(@Nullable BgpIpv4UnicastAddressFamily ipv4Unicast) {
    _ipv4Unicast = ipv4Unicast;
  }

  public void setL2VpnEvpn(@Nullable BgpL2vpnEvpnAddressFamily l2VpnEvpn) {
    _l2VpnEvpn = l2VpnEvpn;
  }

  public void setRouterId(@Nullable Ip routerId) {
    _routerId = routerId;
  }

  public void setClusterId(@Nullable Ip clusterId) {
    _clusterId = clusterId;
  }

  public @Nullable Long getConfederationId() {
    return _confederationId;
  }

  public void setConfederationId(@Nullable Long confederationId) {
    _confederationId = confederationId;
  }

  /** Member ASes of the confederation configured with {@code bgp confederation peers}. */
  public @Nonnull Set<Long> getConfederationPeers() {
    return _confederationPeers;
  }

  public void addConfederationPeer(long asn) {
    _confederationPeers.add(asn);
  }

  public @Nullable BgpNeighborIpv4UnicastAddressFamily getIpv4UnicastConfiguration(
      String neighbor) {
    return _ipv4Unicast == null ? null : _ipv4Unicast.getNeighbors().get(neighbor);
  }

  public @Nullable BgpNeighborL2vpnEvpnAddressFamily getL2EvpnConfiguration(String neighbor) {
    return _l2VpnEvpn == null ? null : _l2VpnEvpn.getNeighbors().get(neighbor);
  }

  public @Nonnull Map<Prefix, BgpNetwork> getNetworks() {
    return _networks;
  }

  public void addNetwork(BgpNetwork network) {
    _networks = CollectionUtil.copyMapAndAdd(_networks, network.getNetwork(), network);
  }

  public @Nonnull Map<FrrRoutingProtocol, BgpRedistributionPolicy> getRedistributionPolicies() {
    return _redistributionPolicies;
  }

  public @Nullable String getTableMap() {
    return _tableMap;
  }

  public void setTableMap(@Nullable String tableMap) {
    _tableMap = tableMap;
  }
}
