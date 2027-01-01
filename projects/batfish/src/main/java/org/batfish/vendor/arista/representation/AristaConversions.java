package org.batfish.vendor.arista.representation;

import static com.google.common.base.MoreObjects.firstNonNull;
import static org.batfish.datamodel.Names.generatedBgpCommonExportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpPeerEvpnExportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpPeerEvpnImportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpPeerExportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpPeerImportPolicyName;
import static org.batfish.datamodel.bgp.AllowRemoteAsOutMode.ALWAYS;
import static org.batfish.datamodel.routing_policy.Common.DEFAULT_UNDERSCORE_REPLACEMENT;
import static org.batfish.datamodel.routing_policy.Common.generateSuppressionPolicy;
import static org.batfish.datamodel.routing_policy.communities.CommunitySetExprs.toMatchExpr;
import static org.batfish.datamodel.routing_policy.statement.Statements.ExitAccept;
import static org.batfish.datamodel.routing_policy.statement.Statements.RemovePrivateAs;
import static org.batfish.vendor.arista.representation.AristaConfiguration.DEFAULT_VRF_NAME;
import static org.batfish.vendor.arista.representation.AristaConfiguration.MAX_ADMINISTRATIVE_COST;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableList.Builder;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedMap;
import com.google.common.collect.ImmutableSortedSet;
import com.google.common.collect.Iterables;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.stream.Collectors;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.common.Warnings;
import org.batfish.datamodel.BgpActivePeerConfig;
import org.batfish.datamodel.BgpPassivePeerConfig;
import org.batfish.datamodel.BgpPeerConfig;
import org.batfish.datamodel.BgpProcess;
import org.batfish.datamodel.BgpRoute;
import org.batfish.datamodel.BgpUnnumberedPeerConfig;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConnectedRouteMetadata;
import org.batfish.datamodel.GeneratedRoute;
import org.batfish.datamodel.Interface;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.LongSpace;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.Vrf;
import org.batfish.datamodel.bgp.AddressFamilyCapabilities;
import org.batfish.datamodel.bgp.BgpAggregate;
import org.batfish.datamodel.bgp.EvpnAddressFamily;
import org.batfish.datamodel.bgp.Ipv4UnicastAddressFamily;
import org.batfish.datamodel.bgp.Layer2VniConfig;
import org.batfish.datamodel.bgp.Layer3VniConfig;
import org.batfish.datamodel.bgp.community.Community;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.routing_policy.Common;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.datamodel.routing_policy.communities.ColonSeparatedRendering;
import org.batfish.datamodel.routing_policy.communities.CommunityAcl;
import org.batfish.datamodel.routing_policy.communities.CommunityAclLine;
import org.batfish.datamodel.routing_policy.communities.CommunityIn;
import org.batfish.datamodel.routing_policy.communities.CommunityIs;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchExpr;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchRegex;
import org.batfish.datamodel.routing_policy.communities.CommunitySet;
import org.batfish.datamodel.routing_policy.communities.CommunitySetAcl;
import org.batfish.datamodel.routing_policy.communities.CommunitySetAclLine;
import org.batfish.datamodel.routing_policy.communities.CommunitySetMatchAll;
import org.batfish.datamodel.routing_policy.communities.CommunitySetMatchExpr;
import org.batfish.datamodel.routing_policy.communities.HasCommunity;
import org.batfish.datamodel.routing_policy.communities.LiteralCommunitySet;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.CallExpr;
import org.batfish.datamodel.routing_policy.expr.Conjunction;
import org.batfish.datamodel.routing_policy.expr.DestinationNetwork;
import org.batfish.datamodel.routing_policy.expr.IntComparator;
import org.batfish.datamodel.routing_policy.expr.IpNextHop;
import org.batfish.datamodel.routing_policy.expr.LiteralInt;
import org.batfish.datamodel.routing_policy.expr.LiteralLong;
import org.batfish.datamodel.routing_policy.expr.LiteralOrigin;
import org.batfish.datamodel.routing_policy.expr.MatchBgpSessionType;
import org.batfish.datamodel.routing_policy.expr.MatchBgpSessionType.Type;
import org.batfish.datamodel.routing_policy.expr.MatchLocalPreference;
import org.batfish.datamodel.routing_policy.expr.MatchPrefixSet;
import org.batfish.datamodel.routing_policy.expr.MatchProtocol;
import org.batfish.datamodel.routing_policy.expr.MatchSourceProtocol;
import org.batfish.datamodel.routing_policy.expr.NamedPrefixSet;
import org.batfish.datamodel.routing_policy.expr.Not;
import org.batfish.datamodel.routing_policy.expr.SelfNextHop;
import org.batfish.datamodel.routing_policy.expr.UnchangedNextHop;
import org.batfish.datamodel.routing_policy.statement.If;
import org.batfish.datamodel.routing_policy.statement.SetLocalPreference;
import org.batfish.datamodel.routing_policy.statement.SetNextHop;
import org.batfish.datamodel.routing_policy.statement.SetOrigin;
import org.batfish.datamodel.routing_policy.statement.SetWeight;
import org.batfish.datamodel.routing_policy.statement.Statement;
import org.batfish.datamodel.routing_policy.statement.Statements;
import org.batfish.vendor.arista.representation.eos.AristaBgpAggregateNetwork;
import org.batfish.vendor.arista.representation.eos.AristaBgpConcreteNeighbor;
import org.batfish.vendor.arista.representation.eos.AristaBgpDefaultOriginate;
import org.batfish.vendor.arista.representation.eos.AristaBgpInterfaceNeighbor;
import org.batfish.vendor.arista.representation.eos.AristaBgpNeighbor;
import org.batfish.vendor.arista.representation.eos.AristaBgpNeighbor.RemovePrivateAsMode;
import org.batfish.vendor.arista.representation.eos.AristaBgpNeighborAddressFamily;
import org.batfish.vendor.arista.representation.eos.AristaBgpPeerFilter;
import org.batfish.vendor.arista.representation.eos.AristaBgpProcess;
import org.batfish.vendor.arista.representation.eos.AristaBgpV4DynamicNeighbor;
import org.batfish.vendor.arista.representation.eos.AristaBgpV4Neighbor;
import org.batfish.vendor.arista.representation.eos.AristaBgpVlan;
import org.batfish.vendor.arista.representation.eos.AristaBgpVlanAwareBundle;
import org.batfish.vendor.arista.representation.eos.AristaBgpVrf;
import org.batfish.vendor.arista.representation.eos.AristaBgpVrfEvpnAddressFamily;
import org.batfish.vendor.arista.representation.eos.AristaBgpVrfIpv4UnicastAddressFamily;
import org.batfish.vendor.arista.representation.eos.AristaEosVxlan;

/**
 * A utility class for converting between Arista EOS configurations and the Batfish
 * vendor-independent {@link org.batfish.datamodel}.
 */
@ParametersAreNonnullByDefault
final class AristaConversions {
  /** Convert a set of import route targets to the community-match patterns used by VniConfig. */
  private static @Nonnull SortedSet<String> toImportRtPatterns(Set<ExtendedCommunity> rts) {
    return rts.stream()
        .map(ExtendedCommunity::matchString)
        .collect(ImmutableSortedSet.toImmutableSortedSet(Comparator.naturalOrder()));
  }

  /** Computes the router ID. */
  static @Nonnull Ip getBgpRouterId(
      AristaBgpVrf vrfConfig, String vrfName, Map<String, Interface> vrfInterfaces, Warnings w) {
    // If Router ID is configured in the VRF-Specific BGP config, it always wins.
    if (vrfConfig.getRouterId() != null) {
      return vrfConfig.getRouterId();
    }

    String messageBase =
        String.format("Router-id is not manually configured for BGP process in VRF %s", vrfName);

    // Otherwise, Router ID is defined based on the interfaces in the VRF that have IP addresses.
    // EOS does NOT use shutdown interfaces to configure router-id.
    Map<String, Interface> interfaceMap =
        vrfInterfaces.entrySet().stream()
            .filter(e -> e.getValue().getActive())
            .filter(e -> e.getValue().getConcreteAddress() != null)
            .collect(Collectors.toMap(Entry::getKey, Entry::getValue));
    if (interfaceMap.isEmpty()) {
      w.redFlagf(
          "%s. Unable to infer default router-id as no interfaces have IP addresses", messageBase);
      // With no interfaces in the VRF that have IP addresses, show ip bgp vrf all reports 0.0.0.0
      // as the router ID. Of course, this is not really relevant as no routes will be exchanged.
      return Ip.ZERO;
    }

    // Next, EOS prefers highest loopback IP.
    Collection<Interface> interfaces = interfaceMap.values();
    Optional<Ip> highestLoopback =
        interfaces.stream()
            .filter(i -> i.getName().startsWith("Loopback"))
            .map(Interface::getConcreteAddress)
            .map(ConcreteInterfaceAddress::getIp)
            .max(Comparator.naturalOrder());
    if (highestLoopback.isPresent()) {
      return highestLoopback.get();
    }

    // Finally, EOS uses the highest non-loopback interface IP defined in the vrf.
    Optional<Ip> highestIp =
        interfaces.stream()
            .map(Interface::getConcreteAddress)
            .map(ConcreteInterfaceAddress::getIp)
            .max(Comparator.naturalOrder());
    assert highestIp.isPresent(); // This cannot happen if interfaces is non-empty.
    return highestIp.get();
  }

  private static @Nonnull String generatedAggregateAttributePolicyName(
      @Nullable String attributeMap) {
    return String.format("~BGP_AGGREGATE_ATTRIBUTE_MAP:%s~", attributeMap);
  }

  /**
   * Generates a routing policy for Arista BGP aggregate routes that sets vendor-specific defaults
   * (origin type incomplete) and optionally wraps a user-provided attribute-map.
   */
  static @Nonnull String generateAggregateAttributePolicy(
      @Nullable String attributeMap, Configuration c) {
    String name = generatedAggregateAttributePolicyName(attributeMap);
    if (c.getRoutingPolicies().containsKey(name)) {
      return name;
    }
    RoutingPolicy.Builder p = RoutingPolicy.builder().setName(name).setOwner(c);
    // Arista EOS uses origin type incomplete for aggregate routes.
    p.addStatement(new SetOrigin(new LiteralOrigin(OriginType.INCOMPLETE, null)));
    // Arista EOS gives locally-originated paths weight 0, not the 32768 used by other vendors.
    p.addStatement(new SetWeight(new LiteralInt(0)));
    if (attributeMap != null) {
      p.addStatement(new If(new CallExpr(attributeMap), ImmutableList.of()));
    }
    p.addStatement(ExitAccept.toStaticStatement());
    RoutingPolicy rp = p.build();
    c.getRoutingPolicies().put(rp.getName(), rp);
    return name;
  }

  static @Nonnull BgpAggregate toBgpAggregate(
      Prefix prefix, AristaBgpAggregateNetwork vsAggregate, Configuration c, Warnings w) {
    // TODO: handle match-map
    // TODO: verify undefined attribute-map can be treated as omitted
    String attributeMap = vsAggregate.getAttributeMap();
    if (attributeMap != null && !c.getRoutingPolicies().containsKey(attributeMap)) {
      w.redFlagf("Ignoring undefined aggregate-address attribute-map %s", attributeMap);
      attributeMap = null;
    }
    String attributePolicy = generateAggregateAttributePolicy(attributeMap, c);
    // advertise-only generates the aggregate for advertisement to peers but does not install it in
    // the main RIB.
    boolean installInMainRib = !Boolean.TRUE.equals(vsAggregate.getAdvertiseOnly());
    // EOS builds the aggregate's AS_PATH from the common leading AS_SEQUENCE of its contributors,
    // with or without the as-set keyword.
    // TODO: when as-set is set, model the divergent tail as an AS_SET segment (AsPathMode.AS_SET)
    // instead of dropping it. Needs a device-observed lab to confirm the as-set rendering.
    return BgpAggregate.of(
        prefix,
        generateSuppressionPolicy(vsAggregate.getSummaryOnlyEffective(), c),
        // TODO: put match-map here
        null,
        attributePolicy,
        installInMainRib,
        BgpAggregate.AsPathMode.COMMON_SEQUENCE);
  }

  static @Nonnull Map<Ip, BgpActivePeerConfig> getNeighbors(
      AristaConfiguration vsConfig,
      Configuration c,
      Vrf vrf,
      BgpProcess proc,
      AristaBgpProcess bgpConfig,
      AristaBgpVrf bgpVrf,
      @Nullable AristaEosVxlan vxlan,
      @Nullable Ip vxlanSourceInterfaceIp,
      Warnings warnings) {
    bgpVrf.getV4neighbors().values().forEach(n -> n.inherit(bgpConfig, bgpVrf, warnings));
    return bgpVrf.getV4neighbors().entrySet().stream()
        .filter(e -> e.getValue().isActive(vrf, bgpVrf, warnings))
        .collect(
            ImmutableMap.toImmutableMap(
                Entry::getKey,
                e ->
                    (BgpActivePeerConfig)
                        AristaConversions.toBgpNeighbor(
                            vsConfig,
                            c,
                            vrf,
                            proc,
                            e.getKey().toPrefix(),
                            bgpConfig,
                            bgpVrf,
                            e.getValue(),
                            false,
                            vxlan,
                            vxlanSourceInterfaceIp,
                            ImmutableMap.of(), // peer filters not needed for non-dynamic peers
                            warnings)));
  }

  /** Placeholder local IP for unnumbered peers, mirroring FRR/Cumulus convention. */
  private static final Ip ARISTA_BGP_UNNUMBERED_IP = Ip.parse("169.254.0.1");

  static @Nonnull Map<String, BgpUnnumberedPeerConfig> getInterfaceNeighbors(
      AristaConfiguration vsConfig,
      Configuration c,
      Vrf vrf,
      BgpProcess proc,
      AristaBgpProcess bgpConfig,
      AristaBgpVrf bgpVrf,
      @Nullable AristaEosVxlan vxlan,
      @Nullable Ip vxlanSourceInterfaceIp,
      Map<String, AristaBgpPeerFilter> peerFilters,
      Warnings warnings) {
    bgpVrf.getInterfaceNeighbors().values().forEach(n -> n.inherit(bgpConfig, bgpVrf, warnings));
    return bgpVrf.getInterfaceNeighbors().entrySet().stream()
        .filter(e -> interfaceExists(c, e.getKey(), warnings))
        .filter(e -> e.getValue().isActive(vrf, bgpVrf, warnings))
        .collect(
            ImmutableMap.toImmutableMap(
                Entry::getKey,
                e ->
                    (BgpUnnumberedPeerConfig)
                        AristaConversions.toBgpNeighbor(
                            vsConfig,
                            c,
                            vrf,
                            proc,
                            null,
                            bgpConfig,
                            bgpVrf,
                            e.getValue(),
                            false,
                            vxlan,
                            vxlanSourceInterfaceIp,
                            peerFilters,
                            warnings)));
  }

  private static boolean interfaceExists(Configuration c, String ifaceName, Warnings w) {
    if (c.getAllInterfaces().containsKey(ifaceName)) {
      return true;
    }
    w.redFlagf("BGP interface neighbor %s refers to a non-existent interface", ifaceName);
    return false;
  }

  static @Nonnull Map<Prefix, BgpPassivePeerConfig> getPassiveNeighbors(
      AristaConfiguration vsConfig,
      Configuration c,
      Vrf vrf,
      BgpProcess proc,
      AristaBgpProcess bgpConfig,
      AristaBgpVrf bgpVrf,
      @Nullable AristaEosVxlan vxlan,
      @Nullable Ip vxlanSourceInterfaceIp,
      Map<String, AristaBgpPeerFilter> peerFilters,
      Warnings warnings) {
    bgpVrf.getV4DynamicNeighbors().values().forEach(n -> n.inherit(bgpConfig, bgpVrf, warnings));
    return bgpVrf.getV4DynamicNeighbors().entrySet().stream()
        .filter(e -> e.getValue().isActive(vrf, bgpVrf, warnings))
        .collect(
            ImmutableMap.toImmutableMap(
                Entry::getKey,
                e ->
                    (BgpPassivePeerConfig)
                        AristaConversions.toBgpNeighbor(
                            vsConfig,
                            c,
                            vrf,
                            proc,
                            e.getKey(),
                            bgpConfig,
                            bgpVrf,
                            e.getValue(),
                            true,
                            vxlan,
                            vxlanSourceInterfaceIp,
                            peerFilters,
                            warnings)));
  }

  private static @Nullable Ip computeUpdateSource(
      String vrfName,
      Map<String, Interface> vrfInterfaces,
      Prefix prefix,
      AristaBgpNeighbor neighbor,
      boolean dynamic,
      Warnings warnings) {
    String updateSourceInterface = neighbor.getUpdateSource();
    if (updateSourceInterface != null) {
      Interface iface = vrfInterfaces.get(updateSourceInterface);
      if (iface == null) {
        return null;
      }
      ConcreteInterfaceAddress address = iface.getConcreteAddress();
      if (address == null) {
        warnings.redFlagf(
            "BGP neighbor %s in vrf %s: configured update-source %s has no IP address",
            dynamic ? prefix : prefix.getStartIp(), vrfName, updateSourceInterface);
        return null;
      }
      return address.getIp();
    } else if (dynamic) {
      return null;
    }
    Optional<Ip> firstMatchingInterfaceAddress =
        vrfInterfaces.values().stream()
            .flatMap(i -> i.getAllConcreteAddresses().stream().filter(ia -> !isVirtual(i, ia)))
            .filter(ia -> ia.getPrefix().containsIp(prefix.getStartIp()))
            .map(ConcreteInterfaceAddress::getIp)
            .findFirst();
    if (firstMatchingInterfaceAddress.isPresent()) {
      /* TODO: Warn here? Seems like this may be standard practice, e.g., for a /31. */
      return firstMatchingInterfaceAddress.get();
    }
    return null;
  }

  /**
   * The {@code ip address virtual source-nat} address to source the session from, if the neighbor
   * has no update-source and {@code interfaceAddress}, the address otherwise used, is on an
   * interface with such an address. Null if not.
   */
  private static @Nullable Ip computeVirtualSourceNatAddress(
      AristaConfiguration vsConfig,
      Map<String, Interface> vrfInterfaces,
      AristaBgpNeighbor neighbor,
      @Nullable Ip interfaceAddress) {
    if (neighbor.getUpdateSource() != null || interfaceAddress == null) {
      return null;
    }
    return vrfInterfaces.values().stream()
        .filter(i ->
            i.getAllConcreteAddresses().stream().anyMatch(a -> a.getIp().equals(interfaceAddress)))
        .map(i -> vsConfig.getVirtualSourceNatAddress(i.getName()))
        .filter(Objects::nonNull)
        .findFirst()
        .orElse(null);
  }

  /** Whether {@code address} is a VARP address, the only kind with no connected route. */
  private static boolean isVirtual(Interface iface, ConcreteInterfaceAddress address) {
    ConnectedRouteMetadata metadata = iface.getAddressMetadata().get(address);
    return metadata != null && Boolean.FALSE.equals(metadata.getGenerateConnectedRoute());
  }

  /** Compute the remote AS space for a dynamic BGP neighbor */
  @VisibleForTesting
  static @Nonnull LongSpace getAsnSpace(
      AristaBgpV4DynamicNeighbor neighbor, Map<String, AristaBgpPeerFilter> peerFilters) {
    return getAsnSpace(neighbor.getRemoteAs(), neighbor.getPeerFilter(), peerFilters);
  }

  /** Compute the remote AS space for a BGP unnumbered neighbor */
  @VisibleForTesting
  static @Nonnull LongSpace getAsnSpace(
      AristaBgpInterfaceNeighbor neighbor, Map<String, AristaBgpPeerFilter> peerFilters) {
    return getAsnSpace(neighbor.getRemoteAs(), neighbor.getPeerFilter(), peerFilters);
  }

  private static @Nonnull LongSpace getAsnSpace(
      @Nullable Long remoteAs,
      @Nullable String peerFilterName,
      Map<String, AristaBgpPeerFilter> peerFilters) {
    if (remoteAs != null) {
      return LongSpace.of(remoteAs);
    } else if (peerFilterName != null) {
      AristaBgpPeerFilter peerFilter = peerFilters.get(peerFilterName);
      if (peerFilter == null) {
        // If the filter does not exist, accept any ASN:
        // http://www.arista.com/en/um-eos/eos-section-33-2-configuring-bgp#ww1319501
        return BgpPeerConfig.ALL_AS_NUMBERS;
      }
      return peerFilter.toLongSpace();
    } else {
      return LongSpace.EMPTY;
    }
  }

  private static @Nonnull BgpPeerConfig toBgpNeighbor(
      AristaConfiguration vsConfig,
      Configuration c,
      Vrf vrf,
      BgpProcess proc,
      @Nullable Prefix prefix,
      AristaBgpProcess bgpConfig,
      AristaBgpVrf vrfConfig,
      AristaBgpConcreteNeighbor neighbor,
      boolean dynamic,
      @Nullable AristaEosVxlan vxlan,
      @Nullable Ip vxlanSourceInterfaceIp,
      Map<String, AristaBgpPeerFilter> peerFilters,
      Warnings warnings) {
    String peerStrRepr = neighbor.getPeerString();

    BgpPeerConfig.Builder<?, ?> newNeighborBuilder;
    LongSpace remoteAsns;
    if (neighbor instanceof AristaBgpInterfaceNeighbor unnumbered) {
      remoteAsns = getAsnSpace(unnumbered, peerFilters);
      if (remoteAsns.isEmpty()) {
        warnings.redFlagf("No acceptable remote-as for %s", neighbor.getTextDesc(vrf));
      }
      newNeighborBuilder =
          BgpUnnumberedPeerConfig.builder()
              .setRemoteAsns(remoteAsns)
              .setPeerInterface(unnumbered.getInterfaceName());
    } else if (dynamic) {
      assert neighbor instanceof AristaBgpV4DynamicNeighbor;
      remoteAsns = getAsnSpace((AristaBgpV4DynamicNeighbor) neighbor, peerFilters);
      if (remoteAsns.isEmpty()) {
        warnings.redFlagf("No acceptable remote-as for %s", neighbor.getTextDesc(vrf));
      }
      newNeighborBuilder =
          BgpPassivePeerConfig.builder().setRemoteAsns(remoteAsns).setPeerPrefix(prefix);
    } else {
      assert neighbor instanceof AristaBgpV4Neighbor;
      assert prefix != null;
      remoteAsns =
          Optional.ofNullable(neighbor.getRemoteAs()).map(LongSpace::of).orElse(LongSpace.EMPTY);
      if (remoteAsns.isEmpty()) {
        warnings.redFlagf("No remote-as configured for %s", neighbor.getTextDesc(vrf));
      }
      newNeighborBuilder =
          BgpActivePeerConfig.builder()
              .setRemoteAsns(remoteAsns)
              .setPeerAddress(prefix.getStartIp());
    }

    newNeighborBuilder.setClusterId(
        firstNonNull(vrfConfig.getClusterId(), proc.getRouterId()).asLong());

    newNeighborBuilder.setDescription(neighbor.getDescription());

    newNeighborBuilder.setEbgpMultihop(firstNonNull(neighbor.getEbgpMultihop(), 0) > 1);

    newNeighborBuilder.setEnforceFirstAs(
        firstNonNull(
            neighbor.getEnforceFirstAs(),
            firstNonNull(vrfConfig.getEnforceFirstAs(), Boolean.TRUE)));

    if (neighbor.getPeerGroup() != null) {
      newNeighborBuilder.setGroup(neighbor.getPeerGroup());
    }

    long localAs =
        firstNonNull(
            neighbor.getLocalAs(), firstNonNull(vrfConfig.getLocalAs(), bgpConfig.getAsn()));
    newNeighborBuilder.setLocalAs(localAs);
    long routerAs = firstNonNull(vrfConfig.getLocalAs(), bgpConfig.getAsn());
    MatchAsSession importSession = MatchAsSession.in(remoteAsns, localAs, routerAs);
    // Toward a neighbor outside its confederation, the router's AS is the confederation identifier.
    Long confederation = vrfConfig.getConfederationIdentifier();
    boolean leavesConfederation =
        neighbor.getLocalAs() == null
            && confederation != null
            && remoteAsns
                .intersection(AristaConfiguration.confederationMembers(bgpConfig, vrfConfig))
                .isEmpty();
    MatchAsSession exportSession =
        MatchAsSession.out(remoteAsns, leavesConfederation ? confederation : localAs, routerAs);
    newNeighborBuilder.setConfederation(vrfConfig.getConfederationIdentifier());

    // Set when the session is sourced from a source-nat address: EOS still uses the interface's own
    // address as the next hop.
    Ip sourceNattedInterfaceAddress = null;
    if (neighbor instanceof AristaBgpInterfaceNeighbor) {
      newNeighborBuilder.setLocalIp(ARISTA_BGP_UNNUMBERED_IP);
    } else {
      Map<String, Interface> vrfInterfaces = c.getAllInterfaces(vrf.getName());
      Ip localIp =
          computeUpdateSource(vrf.getName(), vrfInterfaces, prefix, neighbor, dynamic, warnings);
      Ip sourceNatIp = computeVirtualSourceNatAddress(vsConfig, vrfInterfaces, neighbor, localIp);
      if (sourceNatIp != null) {
        sourceNattedInterfaceAddress = localIp;
        localIp = sourceNatIp;
      }
      newNeighborBuilder.setLocalIp(localIp);
    }

    @Nullable AristaBgpVrfIpv4UnicastAddressFamily af4 = vrfConfig.getV4UnicastAf();
    @Nullable
    AristaBgpNeighborAddressFamily naf4 = af4 == null ? null : neighbor.getAfSettings(af4);
    Ipv4UnicastAddressFamily.Builder ipv4FamilyBuilder = Ipv4UnicastAddressFamily.builder();
    boolean v4Enabled = naf4 != null && firstNonNull(naf4.getActivate(), Boolean.FALSE);
    if (v4Enabled) {
      ipv4FamilyBuilder.setAddressFamilyCapabilities(
          AddressFamilyCapabilities.builder()
              .setAdvertiseInactive(firstNonNull(vrfConfig.getAdvertiseInactive(), Boolean.FALSE))
              .setAllowLocalAsIn(
                  firstNonNull(neighbor.getAllowAsIn(), firstNonNull(vrfConfig.getAllowAsIn(), 0))
                      > 0)
              .setAllowRemoteAsOut(ALWAYS) // no outgoing remote-as check on Arista
              .setSendCommunity(firstNonNull(neighbor.getSendCommunity(), Boolean.FALSE))
              .setSendExtendedCommunity(
                  firstNonNull(neighbor.getSendExtendedCommunity(), Boolean.FALSE))
              .build());

      String inboundMap = naf4.getRouteMapIn();
      String inboundPrefixList = naf4.getPrefixListIn();
      String policy = null;
      BooleanExpr prefixListFilter = null;
      if (inboundMap != null
          && inboundPrefixList != null
          && c.getRoutingPolicies().containsKey(inboundMap)
          && c.getRouteFilterLists().containsKey(inboundPrefixList)) {
        warnings.redFlagf(
            "Inbound prefix list %s + route map %s not supported for neighbor %s. Preferring"
                + " route map.",
            inboundPrefixList, inboundMap, peerStrRepr);
        policy = vsConfig.toNeighborRoutingPolicy(c, inboundMap, importSession);
      } else if (inboundMap != null && c.getRoutingPolicies().containsKey(inboundMap)) {
        policy = vsConfig.toNeighborRoutingPolicy(c, inboundMap, importSession);
      } else if (inboundPrefixList != null
          && c.getRouteFilterLists().containsKey(inboundPrefixList)) {
        prefixListFilter =
            new MatchPrefixSet(
                DestinationNetwork.instance(), new NamedPrefixSet(inboundPrefixList));
      }
      Long importLocalPref = getImportLocalPref(neighbor);
      if (prefixListFilter != null || importLocalPref != null) {
        BooleanExpr filter = policy != null ? new CallExpr(policy) : prefixListFilter;
        policy = generatedBgpPeerImportPolicyName(vrf.getName(), peerStrRepr);
        generatePeerImportPolicy(policy, importLocalPref, filter, c);
      }
      ipv4FamilyBuilder
          .setImportPolicy(policy)
          .setRouteReflectorClient(firstNonNull(neighbor.getRouteReflectorClient(), Boolean.FALSE));
    }

    // Export policy
    List<Statement> exportStatements = new LinkedList<>();

    // First, change unset local preference for local (non-learned) routes to (neighbor-specific)
    // default value. Only applies to IBGP peers.
    If overrideUnsetLocalPref =
        new If(
            new Conjunction(
                ImmutableList.of(
                    // This is an IBGP session.
                    new MatchBgpSessionType(Type.IBGP),
                    // The route being exported is not learned.
                    new Not(new MatchSourceProtocol(RoutingProtocol.BGP, RoutingProtocol.IBGP)),
                    // The route being exported has the default local preference (since
                    // we can't yet model unset explicitly). Locally-originated routes
                    // inherit the BGP default (100) from the pipeline when no explicit
                    // SetLocalPreference is applied in the redistribution policy.
                    new MatchLocalPreference(
                        IntComparator.EQ, new LiteralLong(BgpRoute.DEFAULT_LOCAL_PREFERENCE)))),
            ImmutableList.of(
                new SetLocalPreference(
                    new LiteralLong(
                        firstNonNull(
                            neighbor.getExportLocalPref(),
                            AristaBgpNeighbor.SYSTEM_DEFAULT_LOCALPREF)))));
    exportStatements.add(overrideUnsetLocalPref);

    @Nullable
    AristaBgpDefaultOriginate defaultOriginate =
        // bgp default-originate: address-family, per-neighbor binding wins first.
        Optional.ofNullable(naf4)
            .map(AristaBgpNeighborAddressFamily::getDefaultOriginate)
            // but if not present, then per-neighbor binding wins
            .orElse(neighbor.getDefaultOriginate());
    if (v4Enabled && defaultOriginate != null && defaultOriginate.getEnabled()) {
      // TODO: fix the export pipeline in VI so that setting the attribute policy is sufficient.
      //   Similarly, "new MatchProtocol(RoutingProtocol.AGGREGATE)" below should go away
      //   https://github.com/batfish/batfish/issues/5375

      // 1. Unconditionally generate a default route that is sent directly to this neighbor, without
      // going through the export policy.
      GeneratedRoute defaultRoute =
          GeneratedRoute.builder()
              .setNetwork(Prefix.ZERO)
              .setAdmin(MAX_ADMINISTRATIVE_COST)
              .setAttributePolicy(defaultOriginate.getRouteMap())
              .build();
      newNeighborBuilder.setGeneratedRoutes(ImmutableSet.of(defaultRoute));

      // 2. Do not export any other default route to this neighbor, since the generated route should
      // dominate.
      exportStatements.add(
          new If(
              Common.matchDefaultRoute(), // we are exporting some default route
              ImmutableList.of(
                  new If(
                      new MatchProtocol(RoutingProtocol.AGGREGATE),
                      // default-originate (we generated it): let it through.
                      ImmutableList.of(Statements.ReturnTrue.toStaticStatement()),
                      // not default-originate: deny.
                      ImmutableList.of(Statements.ReturnFalse.toStaticStatement())))));
    }
    if (firstNonNull(neighbor.getNextHopSelf(), Boolean.FALSE)) {
      exportStatements.add(new SetNextHop(SelfNextHop.getInstance()));
    }
    boolean ebgp = !remoteAsns.contains(localAs);
    if (sourceNattedInterfaceAddress != null
        && (ebgp || firstNonNull(neighbor.getNextHopSelf(), Boolean.FALSE))) {
      exportStatements.add(
          new SetNextHop(new IpNextHop(ImmutableList.of(sourceNattedInterfaceAddress))));
    }
    if (firstNonNull(neighbor.getRemovePrivateAsMode(), RemovePrivateAsMode.NONE)
        != RemovePrivateAsMode.NONE) {
      // TODO(handle different types of RemovePrivateAs)
      exportStatements.add(RemovePrivateAs.toStaticStatement());
    }
    if (firstNonNull(
        v4Enabled ? naf4.getNextHopUnchanged() : null,
        firstNonNull(
            neighbor.getNextHopUnchanged(),
            firstNonNull(
                af4 == null ? null : af4.getNextHopUnchanged(),
                firstNonNull(vrfConfig.getNextHopUnchanged(), Boolean.FALSE))))) {
      exportStatements.add(new SetNextHop(UnchangedNextHop.getInstance()));
    }

    // Peer-specific export policy, after matching default-originate route.
    Conjunction peerExportGuard = new Conjunction();
    List<BooleanExpr> peerExportConditions = peerExportGuard.getConjuncts();
    exportStatements.add(
        new If(
            "peer-export policy main conditional: exitAccept if true / exitReject if false",
            peerExportGuard,
            ImmutableList.of(Statements.ExitAccept.toStaticStatement()),
            ImmutableList.of(Statements.ExitReject.toStaticStatement())));
    peerExportConditions.add(new CallExpr(generatedBgpCommonExportPolicyName(vrf.getName())));

    if (v4Enabled) {
      String outboundMap = naf4.getRouteMapOut();
      String outboundPrefixList = naf4.getPrefixListOut();
      if (outboundMap != null
          && outboundPrefixList != null
          && c.getRoutingPolicies().containsKey(outboundMap)
          && c.getRouteFilterLists().containsKey(outboundPrefixList)) {
        warnings.redFlagf(
            "Outbound prefix list %s + route map %s not supported for neighbor %s. Preferring"
                + " route map.",
            outboundPrefixList, outboundMap, peerStrRepr);
        peerExportConditions.add(
            new CallExpr(vsConfig.toNeighborRoutingPolicy(c, outboundMap, exportSession)));
      } else if (outboundMap != null && c.getRoutingPolicies().containsKey(outboundMap)) {
        peerExportConditions.add(
            new CallExpr(vsConfig.toNeighborRoutingPolicy(c, outboundMap, exportSession)));
      } else if (outboundPrefixList != null
          && c.getRouteFilterLists().containsKey(outboundPrefixList)) {
        peerExportConditions.add(
            new MatchPrefixSet(
                DestinationNetwork.instance(), new NamedPrefixSet(outboundPrefixList)));
      }
    }

    RoutingPolicy exportPolicy =
        new RoutingPolicy(generatedBgpPeerExportPolicyName(vrf.getName(), peerStrRepr), c);
    exportPolicy.setStatements(exportStatements);
    c.getRoutingPolicies().put(exportPolicy.getName(), exportPolicy);
    if (v4Enabled) {
      ipv4FamilyBuilder.setExportPolicy(exportPolicy.getName());
      newNeighborBuilder.setIpv4UnicastAddressFamily(ipv4FamilyBuilder.build());
    }

    @Nullable AristaBgpVrfEvpnAddressFamily evpnAf = vrfConfig.getEvpnAf();
    @Nullable
    AristaBgpNeighborAddressFamily nEvpn = evpnAf == null ? null : neighbor.getAfSettings(evpnAf);
    boolean evpnEnabled = nEvpn != null && firstNonNull(nEvpn.getActivate(), Boolean.FALSE);
    if (evpnEnabled) {
      EvpnAddressFamily.Builder evpnFamilyBuilder = EvpnAddressFamily.builder();

      evpnFamilyBuilder
          .setNveIp(vxlanSourceInterfaceIp)
          .setPropagateUnmatched(true)
          .setAddressFamilyCapabilities(
              AddressFamilyCapabilities.builder()
                  .setAdvertiseInactive(
                      firstNonNull(vrfConfig.getAdvertiseInactive(), Boolean.FALSE))
                  .setAllowLocalAsIn(
                      firstNonNull(
                              neighbor.getAllowAsIn(), firstNonNull(vrfConfig.getAllowAsIn(), 0))
                          > 0)
                  .setAllowRemoteAsOut(ALWAYS) // no outgoing remote-as check on Arista
                  .setSendCommunity(firstNonNull(neighbor.getSendCommunity(), Boolean.FALSE))
                  .setSendExtendedCommunity(
                      firstNonNull(neighbor.getSendExtendedCommunity(), Boolean.FALSE))
                  .build());

      ImmutableSet.Builder<Layer2VniConfig> l2vnis = ImmutableSet.builder();
      SortedMap<Integer, Integer> vlanToVni =
          vxlan == null ? ImmutableSortedMap.of() : vxlan.getVlanVnis();
      for (AristaBgpVlan vlanConfig : bgpConfig.getVlans().values()) {
        if (vlanConfig.getRd() == null
            || vlanConfig.getRtImports().isEmpty()
            || vlanConfig.getRtExports().isEmpty()) {
          continue;
        }
        Integer vni = vlanToVni.get(vlanConfig.getVlan());
        if (vni == null) {
          continue;
        }
        l2vnis.add(
            Layer2VniConfig.builder()
                .setVni(vni)
                .setImportRouteTargets(toImportRtPatterns(vlanConfig.getRtImports()))
                .setRouteTargets(ImmutableSortedSet.copyOf(vlanConfig.getRtExports()))
                .setRouteDistinguisher(vlanConfig.getRd())
                // An L2-only VLAN has no SVI.
                .setVrf(
                    getVrfForVlan(c, vlanConfig.getVlan())
                        .map(Vrf::getName)
                        .orElse(DEFAULT_VRF_NAME))
                .build());
      }
      for (AristaBgpVlanAwareBundle bundle : bgpConfig.getVlanAwareBundles().values()) {
        if (bundle.getVlans() == null
            || bundle.getRd() == null
            || bundle.getRtExports().isEmpty()
            || bundle.getRtImports().isEmpty()) {
          continue;
        }
        for (Integer vlan : bundle.getVlans().enumerate()) {
          Integer vni = vlanToVni.get(vlan);
          if (vni == null) {
            continue;
          }
          l2vnis.add(
              Layer2VniConfig.builder()
                  .setVni(vni)
                  .setImportRouteTargets(toImportRtPatterns(bundle.getRtImports()))
                  .setRouteTargets(ImmutableSortedSet.copyOf(bundle.getRtExports()))
                  .setRouteDistinguisher(bundle.getRd())
                  // TODO: remove vrf from Layer2Vni
                  .setVrf(DEFAULT_VRF_NAME)
                  .build());
        }
      }
      evpnFamilyBuilder.setL2Vnis(l2vnis.build());

      ImmutableSet.Builder<Layer3VniConfig> l3vnis = ImmutableSet.builder();
      Map<String, Integer> vrfToVni = vxlan == null ? ImmutableMap.of() : vxlan.getVrfToVni();
      for (Entry<String, Integer> entry : vrfToVni.entrySet()) {
        String vrfName = entry.getKey();
        if (!c.getVrfs().containsKey(vrfName) || !bgpConfig.getVrfs().containsKey(vrfName)) {
          continue;
        }
        AristaBgpVrf bgpVrf = bgpConfig.getVrfs().get(vrfName);
        if (bgpVrf.getRouteDistinguisher() == null
            || bgpVrf.getImportRouteTargets().isEmpty()
            || bgpVrf.getExportRouteTargets().isEmpty()) {
          continue;
        }
        l3vnis.add(
            Layer3VniConfig.builder()
                .setAdvertiseV4Unicast(true)
                .setVni(entry.getValue())
                .setImportRouteTargets(toImportRtPatterns(bgpVrf.getImportRouteTargets()))
                .setRouteTargets(ImmutableSortedSet.copyOf(bgpVrf.getExportRouteTargets()))
                .setRouteDistinguisher(bgpVrf.getRouteDistinguisher())
                .setVrf(vrfName)
                .build());
      }
      evpnFamilyBuilder.setL3Vnis(l3vnis.build());
      // Peer-specific export policy for EVPN
      String policyName = generatedBgpPeerEvpnExportPolicyName(vrfConfig.getName(), peerStrRepr);

      // TODO: handle other modifiers (next-hop-self, etc.) and outbound prefix list
      Builder<Statement> exportStatementsBuilder = ImmutableList.builder();
      if (firstNonNull(
          nEvpn.getNextHopUnchanged(),
          firstNonNull(
              neighbor.getNextHopUnchanged(),
              firstNonNull(
                  evpnAf.getNextHopUnchanged(),
                  firstNonNull(vrfConfig.getNextHopUnchanged(), Boolean.FALSE))))) {
        exportStatementsBuilder.add(new SetNextHop(UnchangedNextHop.getInstance()));
      }
      exportStatementsBuilder.add(Statements.ExitAccept.toStaticStatement());
      Conjunction evpnExportGuard = new Conjunction();
      evpnExportGuard
          .getConjuncts()
          .add(new MatchProtocol(RoutingProtocol.BGP, RoutingProtocol.IBGP));
      String evpnOutboundMap = nEvpn.getRouteMapOut();
      if (evpnOutboundMap != null && c.getRoutingPolicies().containsKey(evpnOutboundMap)) {
        evpnExportGuard
            .getConjuncts()
            .add(new CallExpr(vsConfig.toNeighborRoutingPolicy(c, evpnOutboundMap, exportSession)));
      }
      RoutingPolicy.builder()
          .addStatement(
              new If(
                  "peer-export policy main conditional: exitAccept if true / exitReject if false",
                  evpnExportGuard,
                  exportStatementsBuilder.build(),
                  ImmutableList.of(Statements.ExitReject.toStaticStatement())))
          .setName(policyName)
          .setOwner(c)
          .build();
      evpnFamilyBuilder.setExportPolicy(policyName);
      String importPolicyName = nEvpn.getRouteMapIn();
      String evpnImportPolicy = null;
      if (importPolicyName != null && c.getRoutingPolicies().get(importPolicyName) != null) {
        evpnImportPolicy = vsConfig.toNeighborRoutingPolicy(c, importPolicyName, importSession);
      }
      Long importLocalPref = getImportLocalPref(neighbor);
      if (importLocalPref != null) {
        BooleanExpr filter = evpnImportPolicy != null ? new CallExpr(evpnImportPolicy) : null;
        evpnImportPolicy = generatedBgpPeerEvpnImportPolicyName(vrf.getName(), peerStrRepr);
        generatePeerImportPolicy(evpnImportPolicy, importLocalPref, filter, c);
      }
      evpnFamilyBuilder.setImportPolicy(evpnImportPolicy);
      evpnFamilyBuilder.setRouteReflectorClient(
          firstNonNull(neighbor.getRouteReflectorClient(), Boolean.FALSE));
      newNeighborBuilder.setEvpnAddressFamily(evpnFamilyBuilder.build());
    }

    return newNeighborBuilder.build();
  }

  /** Returns the local preference to assign to routes received from this neighbor, if any. */
  private static @Nullable Long getImportLocalPref(AristaBgpNeighbor neighbor) {
    Long localPref = neighbor.getImportLocalPref();
    return localPref == null || localPref == AristaBgpNeighbor.NO_IMPORT_LOCALPREF
        ? null
        : localPref;
  }

  /**
   * Generates a neighbor's import policy, which accepts routes matching {@code filter} (all routes
   * if null). The local preference is set before the filter runs, so that a route-map's {@code set
   * local-preference} overrides it.
   */
  private static void generatePeerImportPolicy(
      String name, @Nullable Long localPref, @Nullable BooleanExpr filter, Configuration c) {
    RoutingPolicy.Builder policy = RoutingPolicy.builder().setOwner(c).setName(name);
    if (localPref != null) {
      policy.addStatement(new SetLocalPreference(new LiteralLong(localPref)));
    }
    if (filter == null) {
      policy.addStatement(Statements.ReturnTrue.toStaticStatement());
    } else {
      policy.addStatement(
          new If(
              filter,
              ImmutableList.of(Statements.ReturnTrue.toStaticStatement()),
              ImmutableList.of(Statements.ReturnFalse.toStaticStatement())));
    }
    policy.build();
  }

  static @Nonnull Optional<Ip> getSourceInterfaceIp(
      @Nullable AristaEosVxlan vxlan,
      Map<String, org.batfish.vendor.arista.representation.Interface> interfaces) {
    return Optional.ofNullable(vxlan)
        .map(AristaEosVxlan::getSourceInterface)
        .map(interfaces::get)
        .map(org.batfish.vendor.arista.representation.Interface::getAddress)
        .map(ConcreteInterfaceAddress::getIp);
  }

  static @Nonnull Optional<Vrf> getVrfForVlan(Configuration c, int vlan) {
    return c.getVrfs().values().stream()
        .filter(vrf -> c.getAllInterfaces(vrf.getName()).containsKey(String.format("Vlan%d", vlan)))
        .findFirst();
  }

  static @Nonnull CommunitySetMatchExpr toCommunitySetMatchExpr(
      ExpandedCommunityList ipCommunityListExpanded) {
    return CommunitySetAcl.acl(
        ipCommunityListExpanded.getLines().stream()
            .map(AristaConversions::toCommunitySetAclLine)
            .collect(ImmutableList.toImmutableList()));
  }

  static @Nonnull CommunitySetMatchExpr toCommunitySetMatchExpr(
      StandardCommunityList ipCommunityListStandard) {
    return CommunitySetAcl.acl(
        ipCommunityListStandard.getLines().stream()
            .map(AristaConversions::toCommunitySetAclLine)
            .collect(ImmutableList.toImmutableList()));
  }

  static @Nonnull CommunitySetMatchExpr toCommunitySetMatchExpr(ExtcommunityList list) {
    return CommunitySetAcl.acl(
        list.getLines().stream()
            .map(AristaConversions::toCommunitySetAclLine)
            .collect(ImmutableList.toImmutableList()));
  }

  private static @Nonnull CommunitySetAclLine toCommunitySetAclLine(ExtcommunityListLine line) {
    return new CommunitySetAclLine(
        line.getAction(),
        CommunitySetMatchAll.matchAll(
            line.getCommunities().stream()
                .map(community -> new HasCommunity(new CommunityIs(community)))
                .collect(ImmutableList.toImmutableList())));
  }

  private static @Nonnull CommunitySetAclLine toCommunitySetAclLine(
      StandardCommunityListLine line) {
    return new CommunitySetAclLine(
        line.getAction(),
        CommunitySetMatchAll.matchAll(
            line.getCommunities().stream()
                .map(community -> new HasCommunity(new CommunityIs(community)))
                .collect(ImmutableSet.toImmutableSet())));
  }

  static @Nonnull CommunityMatchExpr toCommunityMatchExpr(
      ExpandedCommunityList ipCommunityListExpanded) {
    return CommunityAcl.acl(
        ipCommunityListExpanded.getLines().stream()
            .map(AristaConversions::toCommunityAclLine)
            .collect(ImmutableList.toImmutableList()));
  }

  private static @Nonnull CommunityAclLine toCommunityAclLine(ExpandedCommunityListLine line) {
    return new CommunityAclLine(
        line.getAction(), AristaConversions.toCommunityMatchRegex(line.getRegex()));
  }

  static @Nonnull CommunityMatchExpr toCommunityMatchExpr(
      StandardCommunityList ipCommunityListStandard) {
    Set<Community> whitelist = new HashSet<>();
    Set<Community> blacklist = new HashSet<>();
    for (StandardCommunityListLine line : ipCommunityListStandard.getLines()) {
      if (line.getCommunities().size() != 1) {
        continue;
      }
      Community community = Iterables.getOnlyElement(line.getCommunities());
      if (line.getAction() == LineAction.PERMIT) {
        if (!blacklist.contains(community)) {
          whitelist.add(community);
        }
      } else {
        // DENY
        if (!whitelist.contains(community)) {
          blacklist.add(community);
        }
      }
    }
    return new CommunityIn(new LiteralCommunitySet(CommunitySet.of(whitelist)));
  }

  static @Nonnull CommunityMatchRegex toCommunityMatchRegex(String regex) {
    return new CommunityMatchRegex(ColonSeparatedRendering.instance(), toJavaRegex(regex));
  }

  static @Nonnull CommunitySetAclLine toCommunitySetAclLine(ExpandedCommunityListLine line) {
    return new CommunitySetAclLine(line.getAction(), toMatchExpr(toJavaRegex(line.getRegex())));
  }

  static @Nonnull String toJavaRegex(String ciscoRegex) {
    String withoutQuotes;
    if (ciscoRegex.charAt(0) == '"' && ciscoRegex.charAt(ciscoRegex.length() - 1) == '"') {
      withoutQuotes = ciscoRegex.substring(1, ciscoRegex.length() - 1);
    } else {
      withoutQuotes = ciscoRegex;
    }
    String output = withoutQuotes.replaceAll("_", DEFAULT_UNDERSCORE_REPLACEMENT);
    return output;
  }

  static @Nonnull CommunitySet toCommunitySet(StandardCommunityList list) {
    return CommunitySet.of(
        list.getLines().stream()
            .filter(
                line -> line.getAction() == LineAction.PERMIT && line.getCommunities().size() == 1)
            .flatMap(line -> line.getCommunities().stream())
            .collect(ImmutableList.toImmutableList()));
  }

  static @Nonnull CommunitySet toCommunitySet(ExpandedCommunityList list) {
    // Cannot use expanded list for setting communities
    return CommunitySet.empty();
  }

  static @Nonnull Collection<RoutingProtocol> toOspfRedistributionProtocols(
      RedistributionSourceProtocol protocol) {
    return switch (protocol) {
      case BGP_ANY ->
          ImmutableList.of(RoutingProtocol.AGGREGATE, RoutingProtocol.BGP, RoutingProtocol.IBGP);
      case CONNECTED -> ImmutableList.of(RoutingProtocol.CONNECTED);
      case ISIS_ANY ->
          ImmutableList.of(
              RoutingProtocol.ISIS_EL1,
              RoutingProtocol.ISIS_EL2,
              RoutingProtocol.ISIS_L1,
              RoutingProtocol.ISIS_L2);
      case STATIC -> ImmutableList.of(RoutingProtocol.STATIC);
      case ISIS_L1 ->
          throw new IllegalArgumentException(
              "Unknown/invalid redistribution source protocol for OSPF" + protocol);
    };
  }

  private AristaConversions() {} // prevent instantiation of utility class.
}
