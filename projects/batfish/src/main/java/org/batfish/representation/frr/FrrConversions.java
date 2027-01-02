package org.batfish.representation.frr;

import static com.google.common.base.MoreObjects.firstNonNull;
import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkState;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static org.batfish.datamodel.Configuration.DEFAULT_VRF_NAME;
import static org.batfish.datamodel.MultipathEquivalentAsPathMatchMode.EXACT_PATH;
import static org.batfish.datamodel.MultipathEquivalentAsPathMatchMode.PATH_LENGTH;
import static org.batfish.datamodel.Names.generatedBgpCommonExportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpDefaultRouteExportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpMainRibIndependentNetworkPolicyName;
import static org.batfish.datamodel.Names.generatedBgpPeerEvpnExportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpPeerExportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpPeerImportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpRedistributionPolicyName;
import static org.batfish.datamodel.Names.generatedEvpnToBgpv4VrfLeakPolicyName;
import static org.batfish.datamodel.bgp.AllowRemoteAsOutMode.ALWAYS;
import static org.batfish.datamodel.bgp.LocalOriginationTypeTieBreaker.NO_PREFERENCE;
import static org.batfish.datamodel.bgp.NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP;
import static org.batfish.datamodel.bgp.VniConfig.importRtPatternForAnyAs;
import static org.batfish.datamodel.routing_policy.Common.DEFAULT_UNDERSCORE_REPLACEMENT;
import static org.batfish.datamodel.routing_policy.Common.generateSuppressionPolicy;
import static org.batfish.datamodel.routing_policy.Common.initDenyAllBgpRedistributionPolicy;
import static org.batfish.datamodel.routing_policy.communities.CommunitySetExprs.toMatchExpr;
import static org.batfish.datamodel.routing_policy.statement.Statements.RemovePrivateAs;
import static org.batfish.representation.frr.BgpProcess.BGP_UNNUMBERED_IP;
import static org.batfish.representation.frr.FrrConfiguration.LINK_LOCAL_ADDRESS;
import static org.batfish.representation.frr.FrrConfiguration.LOOPBACK_INTERFACE_NAME;
import static org.batfish.representation.frr.FrrRoutingProtocol.VI_PROTOCOLS_MAP;
import static org.batfish.representation.frr.OspfInterface.DEFAULT_OSPF_DEAD_INTERVAL;
import static org.batfish.representation.frr.OspfInterface.DEFAULT_OSPF_HELLO_INTERVAL;
import static org.batfish.representation.frr.OspfProcess.DEFAULT_OSPF_PROCESS_NAME;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedMap;
import com.google.common.collect.Iterables;
import com.google.common.collect.Sets;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.common.Warnings;
import org.batfish.common.util.CommonUtil;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.AsPathAccessList;
import org.batfish.datamodel.AsPathAccessListLine;
import org.batfish.datamodel.BgpActivePeerConfig;
import org.batfish.datamodel.BgpPassivePeerConfig;
import org.batfish.datamodel.BgpPeerConfig;
import org.batfish.datamodel.BgpUnnumberedPeerConfig;
import org.batfish.datamodel.Bgpv4ToEvpnVrfLeakConfig;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConnectedRouteMetadata;
import org.batfish.datamodel.EvpnToBgpv4VrfLeakConfig;
import org.batfish.datamodel.GeneratedRoute;
import org.batfish.datamodel.Interface;
import org.batfish.datamodel.InterfaceAddress;
import org.batfish.datamodel.InterfaceType;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.PrefixRange;
import org.batfish.datamodel.PrefixSpace;
import org.batfish.datamodel.RouteFilterLine;
import org.batfish.datamodel.RouteFilterList;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.VrfLeakConfig;
import org.batfish.datamodel.bgp.AddressFamilyCapabilities;
import org.batfish.datamodel.bgp.BgpAggregate;
import org.batfish.datamodel.bgp.BgpConfederation;
import org.batfish.datamodel.bgp.EvpnAddressFamily;
import org.batfish.datamodel.bgp.Ipv4UnicastAddressFamily;
import org.batfish.datamodel.bgp.Layer2VniConfig;
import org.batfish.datamodel.bgp.Layer3VniConfig;
import org.batfish.datamodel.bgp.MedComparisonScope;
import org.batfish.datamodel.bgp.RouteDistinguisher;
import org.batfish.datamodel.bgp.SessionVrfScope.AnyVrf;
import org.batfish.datamodel.bgp.community.Community;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.ospf.OspfAddresses;
import org.batfish.datamodel.ospf.OspfArea;
import org.batfish.datamodel.ospf.OspfAreaSummary;
import org.batfish.datamodel.ospf.OspfAreaSummary.SummaryRouteBehavior;
import org.batfish.datamodel.ospf.OspfInterfaceSettings;
import org.batfish.datamodel.ospf.OspfMetricType;
import org.batfish.datamodel.routing_policy.Common;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.datamodel.routing_policy.as_path.AsPathMatchRegex;
import org.batfish.datamodel.routing_policy.as_path.InputAsPath;
import org.batfish.datamodel.routing_policy.as_path.MatchAsPath;
import org.batfish.datamodel.routing_policy.communities.ColonSeparatedRendering;
import org.batfish.datamodel.routing_policy.communities.CommunityAcl;
import org.batfish.datamodel.routing_policy.communities.CommunityAclLine;
import org.batfish.datamodel.routing_policy.communities.CommunityIn;
import org.batfish.datamodel.routing_policy.communities.CommunityIs;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchAll;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchExpr;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchRegex;
import org.batfish.datamodel.routing_policy.communities.CommunitySet;
import org.batfish.datamodel.routing_policy.communities.CommunitySetAcl;
import org.batfish.datamodel.routing_policy.communities.CommunitySetAclLine;
import org.batfish.datamodel.routing_policy.communities.CommunitySetDifference;
import org.batfish.datamodel.routing_policy.communities.CommunitySetMatchAll;
import org.batfish.datamodel.routing_policy.communities.CommunitySetMatchExpr;
import org.batfish.datamodel.routing_policy.communities.ExtendedCommunityLocalAdministratorMatch;
import org.batfish.datamodel.routing_policy.communities.HasCommunity;
import org.batfish.datamodel.routing_policy.communities.InputCommunities;
import org.batfish.datamodel.routing_policy.communities.LiteralCommunitySet;
import org.batfish.datamodel.routing_policy.communities.MatchCommunities;
import org.batfish.datamodel.routing_policy.communities.RouteTargetExtendedCommunities;
import org.batfish.datamodel.routing_policy.communities.SetCommunities;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.CallExpr;
import org.batfish.datamodel.routing_policy.expr.Conjunction;
import org.batfish.datamodel.routing_policy.expr.DestinationNetwork;
import org.batfish.datamodel.routing_policy.expr.DiscardNextHop;
import org.batfish.datamodel.routing_policy.expr.Disjunction;
import org.batfish.datamodel.routing_policy.expr.ExplicitAs;
import org.batfish.datamodel.routing_policy.expr.ExplicitPrefixSet;
import org.batfish.datamodel.routing_policy.expr.IntComparator;
import org.batfish.datamodel.routing_policy.expr.LiteralAsList;
import org.batfish.datamodel.routing_policy.expr.LiteralInt;
import org.batfish.datamodel.routing_policy.expr.LiteralLong;
import org.batfish.datamodel.routing_policy.expr.LiteralOrigin;
import org.batfish.datamodel.routing_policy.expr.LongComparison;
import org.batfish.datamodel.routing_policy.expr.MatchPrefixSet;
import org.batfish.datamodel.routing_policy.expr.MatchProtocol;
import org.batfish.datamodel.routing_policy.expr.NamedPrefixSet;
import org.batfish.datamodel.routing_policy.expr.Not;
import org.batfish.datamodel.routing_policy.expr.SelfNextHop;
import org.batfish.datamodel.routing_policy.statement.If;
import org.batfish.datamodel.routing_policy.statement.PrependAsPath;
import org.batfish.datamodel.routing_policy.statement.SetMetric;
import org.batfish.datamodel.routing_policy.statement.SetNextHop;
import org.batfish.datamodel.routing_policy.statement.SetOrigin;
import org.batfish.datamodel.routing_policy.statement.SetOspfMetricType;
import org.batfish.datamodel.routing_policy.statement.SetWeight;
import org.batfish.datamodel.routing_policy.statement.Statement;
import org.batfish.datamodel.routing_policy.statement.Statements;
import org.batfish.datamodel.vxlan.Layer3Vni;
import org.batfish.representation.frr.BgpNeighborIpv4UnicastAddressFamily.RemovePrivateAsMode;
import org.batfish.vendor.VendorStructureId;

/** Utilities that convert Cumulus-specific representations to vendor-independent model. */
@ParametersAreNonnullByDefault
public final class FrrConversions {

  public static final int DEFAULT_EBGP_ADMIN = 20;
  public static final int DEFAULT_IBGP_ADMIN = 200;
  public static final int DEFAULT_LOCAL_ADMIN = 200;

  public static final int DEFAULT_STATIC_ROUTE_ADMINISTRATIVE_DISTANCE = 1;
  public static final int DEFAULT_STATIC_ROUTE_METRIC = 0;

  // https://docs.frrouting.org/en/latest/bgp.html#administrative-distance-metrics
  // distance (1-255)
  private static final int MAX_ADMINISTRATIVE_COST = 255;

  private static final Long DEFAULT_REDISTRIBUTE_METRIC = 20L;
  private static final OspfMetricType DEFAULT_REDISTRIBUTE_METRIC_TYPE = OspfMetricType.E2;

  public static final long DEFAULT_MAX_MED = 4294967294L;
  public static final long DEFAULT_OSPF_MAX_METRIC = 0xFFFF;
  public static final long DEFAULT_OSPF_MAX_METRIC_SUMMARY = 0xFF0000;

  /** Locally-generated BGP routes have a default weight of 32768. */
  public static final int BGP_LOCAL_WEIGHT = 32768;

  @VisibleForTesting
  static final Statement REJECT_DEFAULT_ROUTE =
      new If(
          Common.matchDefaultRoute(), ImmutableList.of(Statements.ReturnFalse.toStaticStatement()));

  /**
   * Conversion factor for interface speed units. In the config Mbps are used, VI model expects bps
   */
  public static final double SPEED_CONVERSION_FACTOR = 1e6;

  // TODO: need to verify this
  public static final double DEFAULT_LOOPBACK_BANDWIDTH = 8e9;

  /**
   * Bandwidth cannot be determined from name alone, so we choose the following made-up plausible
   * value in absence of explicit information.
   */
  public static final double DEFAULT_PORT_BANDWIDTH = 10E9D;

  public static final int DEFAULT_LOOPBACK_MTU = 65536;

  /**
   * Bandwidth cannot be determined from name alone, so we choose the following made-up plausible
   * value in absence of explicit information.
   */
  public static final int DEFAULT_PORT_MTU = 1500;

  public static String computeMatchSuppressedSummaryOnlyPolicyName(String vrfName) {
    return String.format("~MATCH_SUPPRESSED_SUMMARY_ONLY:%s~", vrfName);
  }

  public static String computeOspfExportPolicyName(String vrfName) {
    return String.format("~OSPF_EXPORT_POLICY:%s~", vrfName);
  }

  public static String computeOspfAreaRangeFilterName(String vrfName, long area) {
    return String.format("~OSPF_AREA_RANGE:%s:%s~", vrfName, area);
  }

  /**
   * The entry point for converting FRR part of the configuration.
   *
   * <p>Pre-conditions at the time this function is called:
   *
   * <ul>
   *   <li>All interfaces must have been created and properly configured in {@code c}, including
   *       those defined exclusively in the frr.conf file.
   *   <li>All VRFs must have been created in {@code c}, including those defined exclusively in the
   *       frr.conf file.
   *   <li>All L2 and L3 VNIs must have been added to the VI VRFs.
   * </ul>
   */
  public static void convertFrr(Configuration c, FrrVendorConfiguration vc) {

    FrrConfiguration frrConfiguration = vc.getFrrConfiguration();

    // FRR does not generate local routes for connected routes.
    c.getAllInterfaces()
        .values()
        .forEach(i -> {
          ImmutableSortedMap.Builder<ConcreteInterfaceAddress, ConnectedRouteMetadata> metadata =
              ImmutableSortedMap.naturalOrder();
          for (InterfaceAddress a : i.getAllAddresses()) {
            if (!(a instanceof ConcreteInterfaceAddress address)) {
              continue;
            }
            metadata.put(
                address, ConnectedRouteMetadata.builder().setGenerateLocalRoute(false).build());
          }
          i.setAddressMetadata(metadata.build());
        });

    convertStaticRoutes(c, frrConfiguration); // static routes in the FRR file
    convertBgpAsPathAccessLists(c, frrConfiguration.getBgpAsPathAccessLists());
    convertIpPrefixLists(c, frrConfiguration.getIpPrefixLists(), vc.getFilename());
    convertBgpCommunityLists(c, frrConfiguration.getBgpCommunityLists());
    convertRouteMaps(c, frrConfiguration, vc.getFilename(), vc.getWarnings());

    convertOspfProcess(c, vc, frrConfiguration, vc.getWarnings());
    addOspfUnnumberedLLAs(c);

    addBgpUnnumberedLLAs(c, frrConfiguration);
    convertBgpProcess(c, vc, frrConfiguration, vc.getWarnings());
  }

  /**
   * For interfaces that didn't get an address via either OutOfBand or FRR, give them a link-local
   * address if they are being used for BGP unnumbered.
   */
  private static void addBgpUnnumberedLLAs(Configuration c, FrrConfiguration frrConfiguration) {
    c.getAllInterfaces()
        .forEach((iname, iface) -> {
          if (iface.getAllAddresses().isEmpty()
              && isUsedForBgpUnnumbered(iface.getName(), frrConfiguration.getBgpProcess())) {
            iface.setAddress(LINK_LOCAL_ADDRESS);
            iface.setAllAddresses(ImmutableSet.of(LINK_LOCAL_ADDRESS));
          }
        });
  }

  /**
   * For interfaces that didn't get an address via either OutOfBand or FRR, give them a link-local
   * address if they are being used for OSPF unnumbered.
   */
  private static void addOspfUnnumberedLLAs(Configuration c) {
    c.getAllInterfaces()
        .forEach((iname, iface) -> {
          if (iface.getInterfaceType() != InterfaceType.LOOPBACK
              && iface.getOspfEnabled()
              && !iface.getOspfPassive()
              && iface.getOspfSettings().getNetworkType()
                  == org.batfish.datamodel.ospf.OspfNetworkType.POINT_TO_POINT
              && !iface.getOspfSettings().getOspfAddresses().getAddresses().isEmpty()
              && iface.getAllLinkLocalAddresses().isEmpty()) {
            if (iface.getAddress() == null) {
              iface.setAddress(LINK_LOCAL_ADDRESS);
            }
            iface.setAllAddresses(
                ImmutableSet.<InterfaceAddress>builderWithExpectedSize(
                        iface.getAllAddresses().size() + 1)
                    .addAll(iface.getAllAddresses())
                    .add(LINK_LOCAL_ADDRESS)
                    .build());
          }
        });
  }

  /**
   * Convert the static routes in the frr.conf file.
   *
   * <p>The VRFs must have been created in {@code c} before calling this function.
   */
  private static void convertStaticRoutes(Configuration c, FrrConfiguration frr) {
    // default vrf static routes
    org.batfish.datamodel.Vrf defVrf = c.getVrfs().get(DEFAULT_VRF_NAME);
    frr.getStaticRoutes().forEach(sr -> defVrf.getStaticRoutes().add(sr.convert()));

    // other vrf static routes
    frr.getVrfs()
        .values()
        .forEach(frrVrf ->
            frrVrf
                .getStaticRoutes()
                .forEach(
                    sr -> c.getVrfs().get(frrVrf.getName()).getStaticRoutes().add(sr.convert())));
  }

  /**
   * Infers the peer Ip for the interface. This is doable only if the interface has exactly one
   * (primary) address that is a /30 or /31. For a /30, the address must NOT be the first or last
   * address in the range.
   *
   * @return the inferred Ip or empty optional if that is not possible.
   */
  @VisibleForTesting
  static @Nonnull Optional<Ip> inferPeerIp(Interface viIface) {
    // one concrete interface address
    if (viIface.getAllAddresses().size() != 1
        || viIface.getAddress() == null
        || !(viIface.getAddress() instanceof ConcreteInterfaceAddress)) {
      return Optional.empty();
    }
    ConcreteInterfaceAddress ifaceAddress =
        (ConcreteInterfaceAddress) viIface.getAllAddresses().iterator().next();
    Prefix prefix = ifaceAddress.getPrefix();

    if (ifaceAddress.getNetworkBits() == Prefix.MAX_PREFIX_LENGTH - 1) { // 31
      return Optional.of(
          ifaceAddress.getIp().equals(prefix.getStartIp())
              ? prefix.getEndIp()
              : prefix.getStartIp());
    }
    if (ifaceAddress.getNetworkBits() == Prefix.MAX_PREFIX_LENGTH - 2) { // 30
      if (ifaceAddress.getIp().equals(prefix.getStartIp())
          || ifaceAddress.getIp().equals(prefix.getEndIp())) {
        return Optional.empty();
      }
      return Optional.of(
          ifaceAddress.getIp().equals(prefix.getFirstHostIp())
              ? prefix.getLastHostIp()
              : prefix.getFirstHostIp());
    }

    return Optional.empty();
  }

  /** Creates BGP aggregates aggregate routes for the input vrf. */
  private static void generateBgpAggregates(
      Configuration c,
      org.batfish.datamodel.BgpProcess proc,
      Map<Prefix, BgpVrfAddressFamilyAggregateNetworkConfiguration> aggregateNetworks) {
    aggregateNetworks.entrySet().stream()
        .map(aggregateByPrefixEntry ->
            toBgpAggregate(aggregateByPrefixEntry.getKey(), aggregateByPrefixEntry.getValue(), c))
        .forEach(proc::addAggregate);
  }

  private static @Nonnull BgpAggregate toBgpAggregate(
      Prefix prefix,
      BgpVrfAddressFamilyAggregateNetworkConfiguration vsAggregate,
      Configuration c) {
    // TODO: handle as-set
    // TODO: handle matching-MED-only
    // TODO: handle origin
    // TODO: handle suppress-map
    // TODO: verify undefined route-map can be treated as omitted
    // TODO: verify route-map option is same as attribute-map
    String routeMap =
        Optional.ofNullable(vsAggregate.getRouteMap())
            .filter(c.getRoutingPolicies()::containsKey)
            .orElse(null);
    return BgpAggregate.of(
        prefix, generateSuppressionPolicy(vsAggregate.isSummaryOnly(), c), null, routeMap);
  }

  /**
   * Generates and returns a {@link Statement} that suppresses routes that are summarized by the
   * given set of {@link Prefix prefixes} configured as {@code summary-only}.
   *
   * <p>Returns {@code null} if {@code prefixesToSuppress} has no entries.
   *
   * <p>If any Batfish-generated structures are generated, does the bookkeeping in the provided
   * {@link Configuration} to ensure they are available and tracked.
   */
  @VisibleForTesting
  static @Nullable If suppressSummarizedPrefixes(
      Configuration c, String vrfName, Stream<Prefix> summaryOnlyPrefixes) {
    Iterator<Prefix> prefixesToSuppress = summaryOnlyPrefixes.iterator();
    if (!prefixesToSuppress.hasNext()) {
      return null;
    }
    // Create a RouteFilterList that matches any network longer than a prefix marked summary only.
    String name = computeMatchSuppressedSummaryOnlyPolicyName(vrfName);
    ImmutableList.Builder<RouteFilterLine> lines = ImmutableList.builder();
    prefixesToSuppress.forEachRemaining(
        p -> lines.add(new RouteFilterLine(LineAction.PERMIT, PrefixRange.moreSpecificThan(p))));
    RouteFilterList matchLonger = new RouteFilterList(name, lines.build());
    // Bookkeeping: record that we created this RouteFilterList to match longer networks.
    c.getRouteFilterLists().put(name, matchLonger);

    return new If(
        "Suppress more specific networks for summary-only aggregate-address networks",
        new MatchPrefixSet(
            DestinationNetwork.instance(), new NamedPrefixSet(matchLonger.getName())),
        ImmutableList.of(Statements.Suppress.toStaticStatement()),
        ImmutableList.of());
  }

  private static void convertBgpProcess(
      Configuration c, FrrVendorConfiguration vc, FrrConfiguration frr, Warnings w) {
    BgpProcess bgpProcess = frr.getBgpProcess();
    if (bgpProcess == null) {
      return;
    }
    // First pass: only core processes
    c.getDefaultVrf()
        .setBgpProcess(toBgpProcess(c, frr, DEFAULT_VRF_NAME, bgpProcess.getDefaultVrf(), w));
    // We make one VI process per VRF because our current datamodel requires it
    bgpProcess
        .getVrfs()
        .forEach((vrfName, bgpVrf) ->
            c.getVrfs().get(vrfName).setBgpProcess(toBgpProcess(c, frr, vrfName, bgpVrf, w)));

    // Create dud processes for other VRFs that use VNIs, so we can have proper RIBs
    c.getVrfs()
        .forEach((vrfName, vrf) -> {
          if ((!vrf.getLayer2Vnis().isEmpty() || !vrf.getLayer3Vnis().isEmpty()) // VRF has some VNI
              && vrf.getBgpProcess() == null // process does not already exist
              && c.getDefaultVrf().getBgpProcess() != null) { // there is a default BGP proc
            vrf.setBgpProcess(
                bgpProcessBuilder()
                    .setRouterId(c.getDefaultVrf().getBgpProcess().getRouterId())
                    .setRedistributionPolicy(initDenyAllBgpRedistributionPolicy(c))
                    .build());
          }
        });

    /*
     * Second pass: Add neighbors.
     * Requires all VRFs & bgp processes in a VRF to be set in VI so that we can initialize address families
     * that access other VRFs (e.g., EVPN)
     */
    Iterables.concat(ImmutableSet.of(bgpProcess.getDefaultVrf()), bgpProcess.getVrfs().values())
        .forEach(bgpVrf -> {
          bgpVrf.getNeighbors().values().stream()
              .filter(neighbor -> !(neighbor instanceof BgpPeerGroupNeighbor))
              .forEach(neighbor -> addBgpNeighbor(c, vc, frr, bgpVrf, neighbor, w));
        });

    convertEvpnLeakConfigs(c, vc, frr);
  }

  private static @Nonnull org.batfish.datamodel.BgpProcess.Builder bgpProcessBuilder() {
    return org.batfish.datamodel.BgpProcess.builder()
        .setEbgpAdminCost(DEFAULT_EBGP_ADMIN)
        .setIbgpAdminCost(DEFAULT_IBGP_ADMIN)
        .setLocalAdminCost(DEFAULT_LOCAL_ADMIN)
        .setLocalOriginationTypeTieBreaker(NO_PREFERENCE)
        .setNetworkNextHopIpTieBreaker(HIGHEST_NEXT_HOP_IP)
        .setRedistributeNextHopIpTieBreaker(HIGHEST_NEXT_HOP_IP);
  }

  /**
   * Returns {@link org.batfish.datamodel.BgpProcess} for named {@code bgpVrf} if valid, or else
   * {@code null}.
   */
  @VisibleForTesting
  static @Nonnull org.batfish.datamodel.BgpProcess toBgpProcess(
      Configuration c, FrrConfiguration frr, String vrfName, BgpVrf bgpVrf, Warnings w) {
    BgpProcess bgpProcess = frr.getBgpProcess();
    Ip routerId = bgpVrf.getRouterId();
    if (routerId == null) {
      routerId = inferRouterId(c);
    }
    // TODO: customizable admin costs
    org.batfish.datamodel.BgpProcess newProc = bgpProcessBuilder().setRouterId(routerId).build();
    newProc.setMultipathEquivalentAsPathMatchMode(EXACT_PATH);
    /*
      BGP multipath enabled by default
      https://docs.cumulusnetworks.com/cumulus-linux/Layer-3/Border-Gateway-Protocol-BGP/#maximum-paths
    */
    newProc.setMultipathEbgp(true);
    newProc.setMultipathIbgp(true);
    if (firstNonNull(bgpVrf.getAsPathMultipathRelax(), Boolean.FALSE)) {
      newProc.setMultipathEquivalentAsPathMatchMode(PATH_LENGTH);
    }
    /*
    Cluster List Length functions like IGP cost in FRR/Quagga
    */
    newProc.setClusterListAsIbgpCost(true);
    // By default, FRR also compares the MEDs of paths with no AS outside the confederation, and of
    // paths that begin with the same confederation sub-AS. `bgp bestpath med confed` adds nothing.
    newProc.setMedComparisonScope(
        firstNonNull(bgpVrf.getAlwaysCompareMed(), false)
            ? MedComparisonScope.ALWAYS
            : MedComparisonScope.NEIGHBOR_AS_OR_CONFEDERATION_OR_SUB_AS);

    Long confederationId = bgpProcess.getDefaultVrf().getConfederationId();
    Long asn = bgpProcess.getDefaultVrf().getAutonomousSystem();
    if (confederationId != null && asn != null) {
      newProc.setConfederation(
          new BgpConfederation(
              confederationId,
              ImmutableSet.<Long>builder()
                  .add(asn)
                  .addAll(bgpProcess.getDefaultVrf().getConfederationPeers())
                  .build()));
    }

    if (bgpVrf.isIpv4UnicastActive()) {
      BgpIpv4UnicastAddressFamily ipv4Unicast =
          firstNonNull(bgpVrf.getIpv4Unicast(), new BgpIpv4UnicastAddressFamily());

      // Add networks from network statements to new process's origination space
      Sets.union(bgpVrf.getNetworks().keySet(), ipv4Unicast.getNetworks().keySet())
          .forEach(newProc::addToOriginationSpace);

      Sets.union(bgpVrf.getNetworks().keySet(), ipv4Unicast.getNetworks().keySet())
          .forEach(newProc::addUnconditionalNetworkStatements);

      // Generate aggregate routes
      generateBgpAggregates(c, newProc, ipv4Unicast.getAggregateNetworks());
    }

    generateBgpCommonExportPolicy(c, vrfName, bgpVrf);
    newProc.setRedistributionPolicy(
        generateBgpRedistributionPolicy(c, vrfName, bgpVrf, frr.getRouteMaps()));

    // http://docs.frrouting.org/en/latest/bgp.html#clicmd-network-A.B.C.D-M
    // TODO: Investigate when we shouldn't set this policy for FRR - ex, specific syntax or
    // defaults.
    newProc.setMainRibIndependentNetworkPolicy(
        generateBgpNetworkPolicy(c, vrfName, bgpVrf, frr.getRouteMaps()));

    // table-map: filter BGP routes before installation into the main RIB
    convertBgpTableMap(bgpVrf, frr, newProc, w);

    return newProc;
  }

  @VisibleForTesting
  static void convertBgpTableMap(
      BgpVrf bgpVrf, FrrConfiguration frr, org.batfish.datamodel.BgpProcess newProc, Warnings w) {
    String tableMapName = bgpVrf.getTableMap();
    if (tableMapName == null) {
      return;
    }
    RouteMap routeMap = frr.getRouteMaps().get(tableMapName);
    if (routeMap == null) {
      return;
    }
    newProc.setTableMapPolicy(tableMapName);

    // Emit RISKY warnings for set clauses in permit entries. In the table-map context, only
    // metric and next-hop set operations have any effect on the router; all others are no-ops.
    // We currently only implement deny/permit (nonRouting), not metric/next-hop modification.
    for (RouteMapEntry entry : routeMap.getEntries().values()) {
      if (entry.getAction() != LineAction.PERMIT) {
        continue;
      }
      entry
          .getSets()
          .forEach(set -> {
            if (set instanceof RouteMapSetMetric || set instanceof RouteMapSetIpNextHopLiteral) {
              w.redFlagf(
                  "table-map %s: set %s modification not yet modeled"
                      + " (route will be installed without modification)",
                  tableMapName, set.getClass().getSimpleName());
            } else {
              w.riskyRedFlag(
                  "table-map %s: set %s has no effect"
                      + " (only metric and next-hop are supported in table-map context)",
                  tableMapName, set.getClass().getSimpleName());
            }
          });
    }
  }

  @VisibleForTesting
  static void addBgpNeighbor(
      Configuration c,
      FrrVendorConfiguration vc,
      FrrConfiguration frr,
      BgpVrf bgpVrf,
      BgpNeighbor neighbor,
      Warnings w) {
    checkArgument(
        !(neighbor instanceof BgpPeerGroupNeighbor),
        "addBgpNeighbor should not be called on BgpPeerGroupNeighbor");

    org.batfish.datamodel.BgpProcess viBgpProcess =
        c.getVrfs().get(bgpVrf.getVrfName()).getBgpProcess();
    neighbor.inheritFrom(bgpVrf);
    Long localAs = null;
    if (neighbor.getLocalAs() != null) {
      localAs = neighbor.getLocalAs();
    } else if (bgpVrf.getAutonomousSystem() != null) {
      localAs = bgpVrf.getAutonomousSystem();
    }

    if (neighbor.getRemoteAs() == null) {
      w.redFlag(
          "Skipping BGP neighbor " + neighbor.getName() + ": missing remote-as configuration");
      return;
    }
    if (neighbor.getRemoteAs().getRemoteAs(localAs).isEmpty()) {
      w.redFlag(
          "Skipping BGP neighbor "
              + neighbor.getName()
              + ": unable to determine remote-as without local-as configured");
      return;
    }

    if (neighbor instanceof BgpInterfaceNeighbor interfaceNeighbor) {
      addInterfaceBgpNeighbor(c, vc, frr, interfaceNeighbor, localAs, bgpVrf, viBgpProcess, w);
    } else if (neighbor instanceof BgpIpNeighbor ipNeighbor) {
      addIpv4BgpNeighbor(c, vc, frr, ipNeighbor, localAs, bgpVrf, viBgpProcess, w);
    } else if (neighbor instanceof BgpDynamicNeighbor passiveNeighbor) {
      addPassiveBgpNeighbor(c, vc, frr, passiveNeighbor, localAs, bgpVrf, viBgpProcess, w);
    } else if (!(neighbor instanceof BgpIpv6Neighbor || neighbor instanceof BgpDynamic6Neighbor)) {
      throw new IllegalArgumentException(
          "Unsupported BGP neighbor type: " + neighbor.getClass().getSimpleName());
    }
  }

  private static void addInterfaceBgpNeighbor(
      Configuration c,
      FrrVendorConfiguration vc,
      FrrConfiguration frr,
      BgpInterfaceNeighbor neighbor,
      @Nullable Long localAs,
      BgpVrf bgpVrf,
      org.batfish.datamodel.BgpProcess newProc,
      Warnings w) {
    BgpPeerConfig.Builder<?, ?> peerConfigBuilder;

    // if an interface neighbor has only one address and that address is a /31, it gets treated as
    // numbered peer
    Interface viIface = c.getAllInterfaces().get(neighbor.getName());

    // if this interface is not defined warn and move on
    if (viIface == null) {
      w.redFlagf(
          "BGP interface neighbor is defined on %s, but the interface does not exist on the"
              + " device",
          neighbor.getName());
      return;
    }

    Optional<Ip> inferredIp = inferPeerIp(viIface);
    if (inferredIp.isPresent()) {
      InterfaceAddress localAddress = viIface.getAddress();
      // consequence of inferredIp
      assert localAddress instanceof ConcreteInterfaceAddress;
      peerConfigBuilder =
          BgpActivePeerConfig.builder()
              // https://github.com/FRRouting/frr/commit/8ed9dca7fb2b06834d7effeba94676ad928b1ce9
              .setCheckLocalIpOnAccept(false)
              .setLocalIp(((ConcreteInterfaceAddress) localAddress).getIp())
              .setPeerAddress(inferredIp.get());
    } else {
      peerConfigBuilder =
          BgpUnnumberedPeerConfig.builder()
              .setLocalIp(BGP_UNNUMBERED_IP)
              .setPeerInterface(neighbor.getName());
    }
    generateBgpCommonPeerConfig(
        c, vc, frr, neighbor, localAs, bgpVrf, newProc, peerConfigBuilder, w);
  }

  @VisibleForTesting
  static void generateBgpCommonPeerConfig(
      Configuration c,
      FrrVendorConfiguration vc,
      FrrConfiguration frr,
      BgpNeighbor neighbor,
      @Nullable Long localAs,
      BgpVrf bgpVrf,
      org.batfish.datamodel.BgpProcess newProc,
      BgpPeerConfig.Builder<?, ?> peerConfigBuilder,
      Warnings w) {
    assert neighbor.getRemoteAs() != null; // precondition

    RoutingPolicy exportRoutingPolicy =
        computeBgpNeighborExportRoutingPolicy(c, neighbor, bgpVrf, localAs, w);
    @Nullable
    RoutingPolicy importRoutingPolicy =
        computeBgpNeighborImportRoutingPolicy(c, neighbor, bgpVrf, localAs);

    @Nullable
    BgpNeighborIpv4UnicastAddressFamily ipv4u =
        bgpVrf.getIpv4UnicastConfiguration(neighbor.getName());
    // FRR/Cumulus/SONiC run BGP over a listening socket that is not bound to a particular VRF and
    // rely on the kernel sysctl tcp_l3mdev_accept=1 to accept connections arriving on any VRF.
    peerConfigBuilder.setSessionVrfScope(AnyVrf.instance());
    @Nullable
    EvpnAddressFamily evpnAddressFamily =
        toEvpnAddressFamily(c, vc, frr, neighbor, localAs, bgpVrf, newProc, w);
    peerConfigBuilder
        .setBgpProcess(newProc)
        .setClusterId(inferClusterId(bgpVrf, newProc.getRouterId(), neighbor, localAs))
        .setConfederation(bgpVrf.getConfederationId())
        .setDescription(neighbor.getDescription())
        .setGroup(neighbor.getPeerGroup())
        .setLocalAs(localAs)
        .setRemoteAsns(neighbor.getRemoteAs().getRemoteAs(localAs))
        .setEbgpMultihop(firstNonNull(neighbor.getEbgpMultihop(), false))
        .setGeneratedRoutes(
            bgpDefaultOriginate(ipv4u)
                ? ImmutableSet.of(getGeneratedDefaultRoute(ipv4u.getDefaultOriginateRouteMap()))
                : null)
        // Ipv4 unicast is enabled by default
        .setIpv4UnicastAddressFamily(
            convertIpv4UnicastAddressFamily(
                ipv4u, bgpVrf.getDefaultIpv4Unicast(), exportRoutingPolicy, importRoutingPolicy))
        .setEvpnAddressFamily(evpnAddressFamily)
        .build();
  }

  @VisibleForTesting
  static @Nullable Ipv4UnicastAddressFamily convertIpv4UnicastAddressFamily(
      @Nullable BgpNeighborIpv4UnicastAddressFamily ipv4UnicastAddressFamily,
      boolean defaultIpv4Unicast,
      RoutingPolicy exportRoutingPolicy,
      @Nullable RoutingPolicy importRoutingPolicy) {

    // check if address family should be activated
    boolean explicitActivationSetting =
        ipv4UnicastAddressFamily != null && ipv4UnicastAddressFamily.getActivated() != null;
    if ((explicitActivationSetting && !ipv4UnicastAddressFamily.getActivated())
        || (!explicitActivationSetting && !defaultIpv4Unicast)) {
      return null;
    }

    // According to the docs, the neighbor must have been explicitly activated for
    // route-reflector-client to take effect:
    // https://docs.cumulusnetworks.com/display/DOCS/Border+Gateway+Protocol+-+BGP#BorderGatewayProtocol-BGP-RouteReflectors
    //
    // The docs appear to be wrong: explicit activation is not enforced by FRR, and we have tested
    // that route reflection works without it.
    boolean routeReflectorClient =
        Optional.ofNullable(ipv4UnicastAddressFamily)
            .map(af -> Boolean.TRUE.equals(af.getRouteReflectorClient()))
            .orElse(false);

    return Ipv4UnicastAddressFamily.builder()
        .setAddressFamilyCapabilities(
            AddressFamilyCapabilities.builder()
                .setSendCommunity(true)
                .setSendExtendedCommunity(true)
                .setAllowLocalAsIn(
                    (ipv4UnicastAddressFamily != null
                        && (firstNonNull(ipv4UnicastAddressFamily.getAllowAsIn(), 0) > 0)))
                .setAllowRemoteAsOut(ALWAYS) // no outgoing remote-as check on Cumulus
                // Based on result from https://github.com/batfish/batfish/issues/8588
                .setAdvertiseInactive(true)
                .build())
        .setExportPolicy(exportRoutingPolicy.getName())
        .setImportPolicy(importRoutingPolicy == null ? null : importRoutingPolicy.getName())
        .setRouteReflectorClient(routeReflectorClient)
        .build();
  }

  private static void addIpv4BgpNeighbor(
      Configuration c,
      FrrVendorConfiguration vc,
      FrrConfiguration frr,
      BgpIpNeighbor neighbor,
      @Nullable Long localAs,
      BgpVrf bgpVrf,
      org.batfish.datamodel.BgpProcess newProc,
      Warnings w) {
    BgpActivePeerConfig.Builder peerConfigBuilder =
        BgpActivePeerConfig.builder()
            // https://github.com/FRRouting/frr/commit/8ed9dca7fb2b06834d7effeba94676ad928b1ce9
            .setCheckLocalIpOnAccept(false)
            .setLocalIp(
                Optional.ofNullable(
                        resolveLocalIpFromUpdateSource(neighbor.getBgpNeighborSource(), c, w))
                    .orElse(
                        computeLocalIpForBgpNeighbor(neighbor.getPeerIp(), c, bgpVrf.getVrfName())))
            .setPeerAddress(neighbor.getPeerIp());
    generateBgpCommonPeerConfig(
        c, vc, frr, neighbor, localAs, bgpVrf, newProc, peerConfigBuilder, w);
  }

  private static void addPassiveBgpNeighbor(
      Configuration c,
      FrrVendorConfiguration vc,
      FrrConfiguration frr,
      BgpDynamicNeighbor neighbor,
      @Nullable Long localAs,
      BgpVrf bgpVrf,
      org.batfish.datamodel.BgpProcess newProc,
      Warnings w) {
    BgpPassivePeerConfig.Builder peerConfigBuilder =
        BgpPassivePeerConfig.builder()
            // https://github.com/FRRouting/frr/commit/8ed9dca7fb2b06834d7effeba94676ad928b1ce9
            .setCheckLocalIpOnAccept(false)
            .setLocalIp(resolveLocalIpFromUpdateSource(neighbor.getBgpNeighborSource(), c, w))
            .setPeerPrefix(neighbor.getListenRange());
    generateBgpCommonPeerConfig(
        c, vc, frr, neighbor, localAs, bgpVrf, newProc, peerConfigBuilder, w);
  }

  private static @Nonnull RoutingPolicy computeBgpNeighborExportRoutingPolicy(
      Configuration c, BgpNeighbor neighbor, BgpVrf bgpVrf, @Nullable Long localAs, Warnings w) {
    String vrfName = bgpVrf.getVrfName();

    RoutingPolicy.Builder peerExportPolicy =
        RoutingPolicy.builder()
            .setOwner(c)
            .setName(generatedBgpPeerExportPolicyName(vrfName, neighbor.getName()));

    RemovePrivateAsMode removePrivateAsMode = ipv4UnicastRemovePrivateAsMode(neighbor, bgpVrf);

    // If default originate is set for a neighbor, we will send it a "fresh" default route is not
    // subjected to the neighbor's outgoing route map. We will drop other default routes.
    @Nullable
    BgpNeighborIpv4UnicastAddressFamily ipv4u =
        bgpVrf.getIpv4UnicastConfiguration(neighbor.getName());
    if (bgpDefaultOriginate(ipv4u)) {
      initBgpDefaultRouteExportPolicy(c);
      peerExportPolicy.addStatement(
          new If(
              "Export default route from peer with default-originate configured",
              new CallExpr(generatedBgpDefaultRouteExportPolicyName()),
              ImmutableList.<Statement>builder()
                  .addAll(prependProcessAsOnExport(neighbor, bgpVrf, localAs, removePrivateAsMode))
                  .add(Statements.ReturnTrue.toStaticStatement())
                  .build(),
              ImmutableList.of()));

      peerExportPolicy.addStatement(REJECT_DEFAULT_ROUTE);
    }

    // remove private as if set
    // TODO(handle different types of RemovePrivateAs)
    if (removePrivateAsMode == RemovePrivateAsMode.REPLACE_AS
        || removePrivateAsMode == RemovePrivateAsMode.ALL_REPLACE_AS) {
      // FRR replaces each private AS with the local AS, which keeps the AS path length. Removing
      // them instead would export a shorter path than the device does, so leave the path alone.
      w.redFlagf(
          "neighbor %s: remove-private-AS replace-AS is not yet modeled"
              + " (private ASes will be left in exported AS paths)",
          neighbor.getName());
    } else if (removePrivateAsMode != null && removePrivateAsMode != RemovePrivateAsMode.NONE) {
      peerExportPolicy.addStatement(RemovePrivateAs.toStaticStatement());
    }

    BooleanExpr peerExportConditions = computePeerExportConditions(neighbor, bgpVrf, c);
    List<Statement> acceptStmts = getAcceptStatements(neighbor, bgpVrf, localAs);

    peerExportPolicy.addStatement(
        new If(
            "peer-export policy main conditional: exitAccept if true / exitReject if false",
            peerExportConditions,
            acceptStmts,
            ImmutableList.of(Statements.ExitReject.toStaticStatement())));

    return peerExportPolicy.build();
  }

  /**
   * Initializes export policy for IPv4 default routes if it doesn't already exist. This policy is
   * the same across BGP processes, so only one is created for each configuration.
   */
  private static void initBgpDefaultRouteExportPolicy(Configuration c) {
    String policyName = generatedBgpDefaultRouteExportPolicyName();
    if (c.getRoutingPolicies().containsKey(policyName)) {
      return;
    }

    // TODO Check if this is the correct origin type
    SetOrigin setOrigin = new SetOrigin(new LiteralOrigin(OriginType.INCOMPLETE, null));
    RoutingPolicy.builder()
        .setOwner(c)
        .setName(policyName)
        .addStatement(
            new If(
                new Conjunction(
                    ImmutableList.of(
                        Common.matchDefaultRoute(), new MatchProtocol(RoutingProtocol.AGGREGATE))),
                ImmutableList.of(setOrigin, Statements.ReturnTrue.toStaticStatement())))
        .addStatement(Statements.ReturnFalse.toStaticStatement())
        .build();
  }

  @VisibleForTesting
  static @Nullable RoutingPolicy computeBgpNeighborImportRoutingPolicy(
      Configuration c, BgpNeighbor neighbor, BgpVrf bgpVrf, @Nullable Long localAs) {
    BgpNeighborIpv4UnicastAddressFamily ipv4u =
        bgpVrf.getIpv4UnicastConfiguration(neighbor.getName());
    BooleanExpr peerImportConditions = getBgpNeighborImportPolicyCallExpr(ipv4u, c);
    If rejectExcessLocalAs = rejectExcessLocalAs(ipv4u, localAs);
    boolean prependLocalAs = prependsLocalAsOnImport(neighbor);
    if (peerImportConditions == null && rejectExcessLocalAs == null && !prependLocalAs) {
      return null;
    }

    String vrfName = bgpVrf.getVrfName();

    RoutingPolicy.Builder peerImportPolicy =
        RoutingPolicy.builder()
            .setOwner(c)
            .setName(generatedBgpPeerImportPolicyName(vrfName, neighbor.getName()));

    if (prependLocalAs) {
      // FRR prepends the local-as when it parses the update, so allowas-in and the inbound
      // route-map see it. Both read the intermediate attributes.
      peerImportPolicy
          .addStatement(Statements.SetWriteIntermediateBgpAttributes.toStaticStatement())
          .addStatement(prependAs(neighbor.getLocalAs()))
          .addStatement(Statements.SetReadIntermediateBgpAttributes.toStaticStatement());
    }
    if (rejectExcessLocalAs != null) {
      peerImportPolicy.addStatement(rejectExcessLocalAs);
    }
    if (peerImportConditions == null) {
      peerImportPolicy.addStatement(Statements.ExitAccept.toStaticStatement());
    } else {
      peerImportPolicy.addStatement(
          new If(
              "peer-import policy main conditional: exitAccept if true / exitReject if false",
              peerImportConditions,
              ImmutableList.of(Statements.ExitAccept.toStaticStatement()),
              ImmutableList.of(Statements.ExitReject.toStaticStatement())));
    }

    return peerImportPolicy.build();
  }

  /**
   * With {@code allowas-in N}, FRR drops a received path that has the local AS more than N times.
   * The VI model can only allow or disallow the local AS, so the count is checked in the import
   * policy. Returns {@code null} if there is no count to check.
   */
  private static @Nullable If rejectExcessLocalAs(
      @Nullable BgpNeighborIpv4UnicastAddressFamily ipv4u, @Nullable Long localAs) {
    int allowAsIn = ipv4u == null ? 0 : firstNonNull(ipv4u.getAllowAsIn(), 0);
    if (allowAsIn == 0 || localAs == null) {
      return null;
    }
    // Matches allowAsIn + 1 or more occurrences, including members of AS sets. Avoids \b, which
    // the symbolic route analysis does not support.
    String regex =
        String.format(
            "(^|[^0-9])%d([^0-9](.*[^0-9])?%d){%d}($|[^0-9])", localAs, localAs, allowAsIn);
    return new If(
        "reject paths with more occurrences of the local AS than allowas-in permits",
        MatchAsPath.of(InputAsPath.instance(), AsPathMatchRegex.of(regex)),
        ImmutableList.of(Statements.ExitReject.toStaticStatement()));
  }

  private static BooleanExpr computePeerExportConditions(
      BgpNeighbor neighbor, BgpVrf bgpVrf, Configuration c) {
    BooleanExpr commonCondition =
        new CallExpr(generatedBgpCommonExportPolicyName(bgpVrf.getVrfName()));
    BooleanExpr peerCondition =
        getBgpNeighborExportPolicyCallExpr(
            bgpVrf.getIpv4UnicastConfiguration(neighbor.getName()), c);

    return peerCondition == null
        ? commonCondition
        : new Conjunction(ImmutableList.of(commonCondition, peerCondition));
  }

  private static List<Statement> getAcceptStatements(
      BgpNeighbor neighbor, BgpVrf bgpVrf, @Nullable Long localAs) {
    ImmutableList.Builder<Statement> acceptStatements = ImmutableList.builder();
    Statement setNextHop =
        getSetNextHop(neighbor, bgpVrf.getIpv4UnicastConfiguration(neighbor.getName()), localAs);
    SetMetric setMaxMedMetric = getSetMaxMedMetric(bgpVrf);

    if (setNextHop != null) {
      acceptStatements.add(setNextHop);
    }
    if (setMaxMedMetric != null) {
      acceptStatements.add(setMaxMedMetric);
    }
    acceptStatements.addAll(
        prependProcessAsOnExport(
            neighbor, bgpVrf, localAs, ipv4UnicastRemovePrivateAsMode(neighbor, bgpVrf)));
    acceptStatements.add(Statements.ExitAccept.toStaticStatement());

    return acceptStatements.build();
  }

  /**
   * On an eBGP session with {@code local-as} and without {@code replace-as}, FRR prepends the
   * process AS and then the local-as to advertised paths. The data plane prepends the session's
   * local AS, so the export policy only has to prepend the process AS.
   */
  private static @Nonnull List<Statement> prependProcessAsOnExport(
      BgpNeighbor neighbor,
      BgpVrf bgpVrf,
      @Nullable Long localAs,
      @Nullable RemovePrivateAsMode removePrivateAsMode) {
    Long processAs = bgpVrf.getAutonomousSystem();
    if (neighbor.getLocalAs() == null
        || neighbor.getLocalAsReplaceAs()
        || processAs == null
        || processAs.equals(localAs)
        || bgpVrf.getConfederationId() != null
        || neighbor.getRemoteAs() == null
        || !neighbor.getRemoteAs().isKnownEbgp(localAs)) {
      return ImmutableList.of();
    }
    // FRR does not add a private process AS to a neighbor configured with remove-private-AS.
    if (AsPath.isPrivateAs(processAs)
        && removePrivateAsMode != null
        && removePrivateAsMode != RemovePrivateAsMode.NONE) {
      return ImmutableList.of();
    }
    return ImmutableList.of(prependAs(processAs));
  }

  private static @Nullable RemovePrivateAsMode ipv4UnicastRemovePrivateAsMode(
      BgpNeighbor neighbor, BgpVrf bgpVrf) {
    BgpNeighborIpv4UnicastAddressFamily ipv4u =
        bgpVrf.getIpv4UnicastConfiguration(neighbor.getName());
    return ipv4u == null ? null : ipv4u.getRemovePrivateAsMode();
  }

  private static @Nonnull PrependAsPath prependAs(long as) {
    return new PrependAsPath(new LiteralAsList(ImmutableList.of(new ExplicitAs(as))));
  }

  /** Whether FRR prepends the neighbor's {@code local-as} to the paths received from it. */
  private static boolean prependsLocalAsOnImport(BgpNeighbor neighbor) {
    return neighbor.getLocalAs() != null && !neighbor.getLocalAsNoPrepend();
  }

  private static @Nullable CallExpr getBgpNeighborExportPolicyCallExpr(
      @Nullable BgpNeighborIpv4UnicastAddressFamily ipv4u, Configuration c) {
    return Optional.ofNullable(ipv4u)
        .map(BgpNeighborIpv4UnicastAddressFamily::getRouteMapOut)
        // Already warned on undefined reference, ignore
        .filter(c.getRoutingPolicies()::containsKey)
        .map(CallExpr::new)
        .orElse(null);
  }

  private static @Nullable CallExpr getBgpNeighborImportPolicyCallExpr(
      @Nullable BgpNeighborIpv4UnicastAddressFamily ipv4u, Configuration c) {
    return Optional.ofNullable(ipv4u)
        .map(BgpNeighborIpv4UnicastAddressFamily::getRouteMapIn)
        // Already warned on undefined reference, ignore
        .filter(c.getRoutingPolicies()::containsKey)
        .map(CallExpr::new)
        .orElse(null);
  }

  @VisibleForTesting
  static @Nullable Statement getSetNextHop(
      BgpNeighbor neighbor,
      @Nullable BgpNeighborIpv4UnicastAddressFamily ipv4u,
      @Nullable Long localAs) {
    if (neighbor.getRemoteAs() == null || localAs == null) {
      return null;
    }

    // TODO: Need to handle dynamic neighbors.
    boolean nextHopSelf =
        Optional.ofNullable(ipv4u)
            .map(BgpNeighborIpv4UnicastAddressFamily::getNextHopSelf)
            .orElse(false);
    if (!nextHopSelf) {
      return null;
    }
    SetNextHop setNextHopSelf = new SetNextHop(SelfNextHop.getInstance());

    // Note that since localAs != null, this is authoritative.
    boolean isIBgp = neighbor.getRemoteAs().isKnownIbgp(localAs);
    // TODO: Handle v6 AFI.
    boolean force = ipv4u != null && Boolean.TRUE.equals(ipv4u.getNextHopSelfAll());
    if (!isIBgp || force) {
      return setNextHopSelf;
    }
    // Without "force", FRR leaves the next hop of routes from one iBGP peer to another unchanged,
    // but still rewrites it for routes learned via eBGP (subgroup_announce_check).
    return new If(
        "next-hop-self without force: keep the next hop of routes learned via iBGP",
        new Not(new MatchProtocol(RoutingProtocol.IBGP)),
        ImmutableList.of(setNextHopSelf),
        ImmutableList.of());
  }

  @VisibleForTesting
  static @Nullable SetMetric getSetMaxMedMetric(BgpVrf bgpVrf) {
    return bgpVrf.getMaxMedAdministrative() != null
        ? new SetMetric(new LiteralLong(bgpVrf.getMaxMedAdministrative()))
        : null;
  }

  @VisibleForTesting
  static @Nullable Ip resolveLocalIpFromUpdateSource(
      @Nullable BgpNeighborSource source, Configuration c, Warnings warnings) {
    if (source == null) {
      return null;
    }

    BgpNeighborSourceVisitor<Ip> visitor =
        new BgpNeighborSourceVisitor<Ip>() {

          @Override
          public Ip visitBgpNeighborSourceAddress(BgpNeighborSourceAddress updateSourceAddress) {
            return updateSourceAddress.getAddress();
          }

          @Override
          public @Nullable Ip visitBgpNeighborSourceInterface(
              BgpNeighborSourceInterface updateSourceInterface) {
            org.batfish.datamodel.Interface iface =
                c.getAllInterfaces().get(updateSourceInterface.getInterface());

            if (iface == null) {
              warnings.redFlagf(
                  "cannot find interface named %s for update-source",
                  updateSourceInterface.getInterface());
              return null;
            }

            ConcreteInterfaceAddress concreteAddress = iface.getConcreteAddress();
            if (concreteAddress == null) {
              warnings.redFlagf(
                  "cannot find an address for interface named %s for update-source",
                  updateSourceInterface.getInterface());
              return null;
            }

            return iface.getConcreteAddress().getIp();
          }
        };

    return source.accept(visitor);
  }

  /** Scan all interfaces, find first that contains given remote IP */
  @VisibleForTesting
  static @Nullable Ip computeLocalIpForBgpNeighbor(Ip remoteIp, Configuration c, String vrfName) {
    org.batfish.datamodel.Vrf vrf = c.getVrfs().get(vrfName);
    if (vrf == null) {
      return null;
    }
    return c.getAllInterfaces(vrf.getName()).values().stream()
        .flatMap(i ->
            i.getAllConcreteAddresses().stream()
                .filter(addr ->
                    addr.getPrefix().containsIp(remoteIp) && !addr.getIp().equals(remoteIp)))
        .findFirst()
        .map(ConcreteInterfaceAddress::getIp)
        .orElse(null);
  }

  /**
   * Create common BGP export policy. This policy denies contributing routes to summary-only
   * aggregates and permits everything else.
   */
  private static void generateBgpCommonExportPolicy(
      Configuration c, String vrfName, BgpVrf bgpVrf) {
    RoutingPolicy.Builder bgpCommonExportPolicy =
        RoutingPolicy.builder().setOwner(c).setName(generatedBgpCommonExportPolicyName(vrfName));

    // If there are any ipv4 summary only networks, do not export the more specific routes.
    if (bgpVrf.getIpv4Unicast() != null) {
      Stream<Prefix> summarizedPrefixes =
          bgpVrf.getIpv4Unicast().getAggregateNetworks().entrySet().stream()
              .filter(e -> e.getValue().isSummaryOnly())
              .map(Entry::getKey);
      Optional.ofNullable(suppressSummarizedPrefixes(c, vrfName, summarizedPrefixes))
          .ifPresent(bgpCommonExportPolicy::addStatement);
    }

    // Permit everything else
    bgpCommonExportPolicy.addStatement(Statements.ReturnTrue.toStaticStatement()).build();
  }

  /**
   * Create BGP redistribution policy to add main RIB routes to BGP. This policy permits:
   *
   * <ul>
   *   <li>routes whose network matches a configured network statement
   *   <li>routes that match a configured redistribution statement
   * </ul>
   *
   * <p>All other routes are denied.
   *
   * @return Name of the generated redistribution policy
   */
  private static String generateBgpRedistributionPolicy(
      Configuration c, String vrfName, BgpVrf bgpVrf, Map<String, RouteMap> routeMaps) {
    String redistPolicyName = generatedBgpRedistributionPolicyName(vrfName);
    RoutingPolicy.Builder bgpRedistributionPolicy =
        RoutingPolicy.builder().setOwner(c).setName(redistPolicyName);

    // TODO Does FRR clear next hop info when redistributing a route into BGP? If so, do:
    //     bgpRedistributionPolicy.addStatement(new SetNextHop(DiscardNextHop.INSTANCE));

    // locally originated routes have a default weight of 32768. Set it first so that a
    // redistribution route-map can override it.
    bgpRedistributionPolicy.addStatement(new SetWeight(new LiteralInt(BGP_LOCAL_WEIGHT)));

    // Add redistribution conditions
    addRedistributionStatements(bgpVrf, routeMaps, bgpRedistributionPolicy);

    // Reject all other routes
    bgpRedistributionPolicy.addStatement(Statements.ExitReject.toStaticStatement()).build();
    return redistPolicyName;
  }

  /**
   * Create BGP network policy to add network statement routes unconditionally to BGP. This policy
   * permits routes whose network matches a configured network statement.
   *
   * <p>All other routes are denied.
   *
   * @return Name of the generated main rib independent network policy
   */
  private static String generateBgpNetworkPolicy(
      Configuration c, String vrfName, BgpVrf bgpVrf, Map<String, RouteMap> routeMaps) {
    String networkPolicyName = generatedBgpMainRibIndependentNetworkPolicyName(vrfName);
    RoutingPolicy.Builder bgpNetworkPolicy =
        RoutingPolicy.builder().setOwner(c).setName(networkPolicyName);

    bgpNetworkPolicy.addStatement(new SetNextHop(DiscardNextHop.INSTANCE));
    // local routes have a default weight of 32768.
    bgpNetworkPolicy.addStatement(new SetWeight(new LiteralInt(BGP_LOCAL_WEIGHT)));

    addNetworkStatementsToPolicy(bgpVrf, routeMaps, bgpNetworkPolicy);

    // Reject all other routes
    bgpNetworkPolicy.addStatement(Statements.ExitReject.toStaticStatement()).build();
    return networkPolicyName;
  }

  private static void addNetworkStatementsToPolicy(
      BgpVrf bgpVrf, Map<String, RouteMap> routeMaps, RoutingPolicy.Builder policyBuilder) {
    if (!bgpVrf.isIpv4UnicastActive()) {
      return;
    }
    BgpIpv4UnicastAddressFamily bgpIpv4UnicastAddressFamily =
        firstNonNull(bgpVrf.getIpv4Unicast(), new BgpIpv4UnicastAddressFamily());

    // Each disjunct in this list represents the conditions for exporting a different network.
    ImmutableList.Builder<BooleanExpr> networkDisjuncts = ImmutableList.builder();
    Iterables.concat(
            bgpVrf.getNetworks().values(), bgpIpv4UnicastAddressFamily.getNetworks().values())
        .forEach(network -> {
          @Nullable String routeMapName = network.getRouteMap();
          ImmutableList.Builder<BooleanExpr> matchNetworkConjuncts = ImmutableList.builder();
          /* Match network prefix */
          matchNetworkConjuncts.add(
              new MatchPrefixSet(
                  DestinationNetwork.instance(),
                  new ExplicitPrefixSet(
                      new PrefixSpace(PrefixRange.fromPrefix(network.getNetwork())))));
          matchNetworkConjuncts.add(
              new Not(
                  new MatchProtocol(
                      RoutingProtocol.BGP, RoutingProtocol.IBGP, RoutingProtocol.AGGREGATE)));
          if (routeMapName != null && routeMaps.containsKey(routeMapName)) {
            matchNetworkConjuncts.add(new CallExpr(routeMapName));
          }
          networkDisjuncts.add(new Conjunction(matchNetworkConjuncts.build()));
        });
    policyBuilder.addStatement(
        new If(
            "Add network statement routes to BGP",
            new Disjunction(networkDisjuncts.build()),
            ImmutableList.of(
                new SetOrigin(new LiteralOrigin(OriginType.IGP, null)),
                Statements.ExitAccept.toStaticStatement())));
  }

  private static void addRedistributionStatements(
      BgpVrf bgpVrf, Map<String, RouteMap> routeMaps, RoutingPolicy.Builder redistributionPolicy) {
    // we don't need to process redist policies (inside v4 address family or
    // bgp-vrf-level) if v4 address family is not active
    if (!bgpVrf.isIpv4UnicastActive()) {
      return;
    }

    BgpIpv4UnicastAddressFamily bgpIpv4UnicastAddressFamily =
        firstNonNull(bgpVrf.getIpv4Unicast(), new BgpIpv4UnicastAddressFamily());

    // Add conditions to redistribute other protocols. Each disjunct in this list represents the
    // conditions for exporting a different protocol.
    ImmutableList.Builder<BooleanExpr> redistributionDisjuncts = ImmutableList.builder();
    Stream.concat(
            bgpVrf.getRedistributionPolicies().values().stream(),
            bgpIpv4UnicastAddressFamily.getRedistributionPolicies().values().stream())
        .forEach(redistributeProtocolPolicy -> {
          // Get a match expression for the protocol to be redistributed
          FrrRoutingProtocol protocol = redistributeProtocolPolicy.getProtocol();
          MatchProtocol matchProtocol = new MatchProtocol(VI_PROTOCOLS_MAP.get(protocol));
          BooleanExpr exportProtocolConditions = matchProtocol;

          // Filter by redistribution route-map, if one is defined
          String mapName = redistributeProtocolPolicy.getRouteMap();
          if (mapName != null && routeMaps.containsKey(mapName)) {
            exportProtocolConditions =
                new Conjunction(ImmutableList.of(matchProtocol, new CallExpr(mapName)));
          }

          exportProtocolConditions.setComment(
              String.format("Redistribute %s routes into BGP", protocol));
          redistributionDisjuncts.add(exportProtocolConditions);
        });
    redistributionPolicy.addStatement(
        new If(
            new Disjunction(redistributionDisjuncts.build()),
            ImmutableList.of(Statements.ExitAccept.toStaticStatement())));
  }

  /** Returns whether we originate default toward a neighbor with this configuration */
  private static boolean bgpDefaultOriginate(@Nullable BgpNeighborIpv4UnicastAddressFamily ipv4u) {
    return ipv4u != null && Boolean.TRUE.equals(ipv4u.getDefaultOriginate());
  }

  /** Returns the name of the neighbor's EVPN import policy, or {@code null} if it needs none. */
  private static @Nullable String toEvpnImportPolicy(
      Configuration c, BgpNeighbor neighbor, BgpVrf bgpVrf) {
    if (!prependsLocalAsOnImport(neighbor)) {
      return null;
    }
    String name =
        generatedBgpPeerImportPolicyName(bgpVrf.getVrfName(), neighbor.getName()) + "~EVPN";
    RoutingPolicy.builder()
        .setOwner(c)
        .setName(name)
        .addStatement(prependAs(neighbor.getLocalAs()))
        .addStatement(Statements.ExitAccept.toStaticStatement())
        .build();
    return name;
  }

  /**
   * Returns the name of the neighbor's EVPN export policy. FRR configures route-maps,
   * default-originate, next-hop-self, and remove-private-AS per address family, so the ones under
   * {@code address-family ipv4 unicast} do not apply to EVPN.
   */
  private static @Nonnull String toEvpnExportPolicy(
      Configuration c, BgpNeighbor neighbor, BgpVrf bgpVrf, @Nullable Long localAs) {
    String vrfName = bgpVrf.getVrfName();
    String name = generatedBgpPeerEvpnExportPolicyName(vrfName, neighbor.getName());
    ImmutableList.Builder<Statement> acceptStatements = ImmutableList.builder();
    SetMetric setMaxMedMetric = getSetMaxMedMetric(bgpVrf);
    if (setMaxMedMetric != null) {
      acceptStatements.add(setMaxMedMetric);
    }
    acceptStatements.addAll(prependProcessAsOnExport(neighbor, bgpVrf, localAs, null));
    acceptStatements.add(Statements.ExitAccept.toStaticStatement());
    RoutingPolicy.builder()
        .setOwner(c)
        .setName(name)
        .addStatement(
            new If(
                new CallExpr(generatedBgpCommonExportPolicyName(vrfName)),
                acceptStatements.build(),
                ImmutableList.of(Statements.ExitReject.toStaticStatement())))
        .build();
    return name;
  }

  private static @Nullable EvpnAddressFamily toEvpnAddressFamily(
      Configuration c,
      FrrVendorConfiguration vc,
      FrrConfiguration frr,
      BgpNeighbor neighbor,
      @Nullable Long localAs,
      BgpVrf bgpVrf,
      org.batfish.datamodel.BgpProcess newProc,
      Warnings w) {
    BgpL2vpnEvpnAddressFamily evpnConfig = bgpVrf.getL2VpnEvpn();
    BgpNeighborL2vpnEvpnAddressFamily l2evpn = bgpVrf.getL2EvpnConfiguration(neighbor.getName());
    // sadly, we allow localAs == null in VI datamodel
    if (evpnConfig == null
        || localAs == null
        || l2evpn == null
        // l2vpn evpn AF must be explicitly activated for neighbor
        || !firstNonNull(l2evpn.getActivated(), Boolean.FALSE)) {
      return null;
    }
    ImmutableSet.Builder<Layer2VniConfig> l2Vnis = ImmutableSet.builder();
    ImmutableSet.Builder<Layer3VniConfig> l3Vnis = ImmutableSet.builder();
    Map<Integer, Integer> vniToIndex = computeVniToIndex(vc);

    if (evpnConfig.getAdvertiseAllVni()) {
      c.getDefaultVrf()
          .getLayer2Vnis()
          .values()
          .forEach(vxlan -> {
            RouteDistinguisher rd =
                RouteDistinguisher.from(newProc.getRouterId(), vniToIndex.get(vxlan.getVni()));
            ExtendedCommunity rt = toRouteTarget(localAs, vxlan.getVni());
            // Advertise L2 VNIs
            l2Vnis.add(
                Layer2VniConfig.builder()
                    .setVni(vxlan.getVni())
                    .setVrf(DEFAULT_VRF_NAME)
                    .setRouteDistinguisher(rd)
                    .setRouteTarget(rt)
                    .build());
          });
    }
    BgpProcess bgpProcess = frr.getBgpProcess();
    // Advertise the L3 VNI per vrf if one is configured
    assert bgpProcess != null; // Since we are in neighbor conversion, this must be true
    // Iterate over ALL vrfs, because even if the vrf doesn't appear in bgp process config, we
    // must be aware of the fact that it has a VNI and advertise it.
    c.getVrfs()
        .values()
        .forEach(innerVrf -> {
          String innerVrfName = innerVrf.getName();
          Vrf vsVrf = frr.getVrfs().get(innerVrfName);
          if (vsVrf == null) {
            return;
          }
          Integer l3Vni = vsVrf.getVni();
          if (l3Vni == null) {
            return;
          }
          if (!vniToIndex.containsKey(l3Vni)) {
            w.redFlagf("vni %s for vrf %s does not exist", l3Vni, innerVrfName);
            return;
          }
          RouteDistinguisher rd =
              RouteDistinguisher.from(
                  Optional.ofNullable(c.getVrfs().get(innerVrfName).getBgpProcess())
                      .map(org.batfish.datamodel.BgpProcess::getRouterId)
                      .orElse(bgpVrf.getRouterId()),
                  vniToIndex.get(l3Vni));
          ExtendedCommunity rt = toRouteTarget(localAs, l3Vni);
          // Grab the BgpVrf for the innerVrf, if it exists
          @Nullable
          BgpVrf innerBgpVrf =
              (innerVrfName.equals(DEFAULT_VRF_NAME)
                  ? bgpProcess.getDefaultVrf()
                  : bgpProcess.getVrfs().get(innerVrfName));
          l3Vnis.add(
              Layer3VniConfig.builder()
                  .setVni(l3Vni)
                  .setVrf(innerVrfName)
                  .setRouteDistinguisher(rd)
                  .setRouteTarget(rt)
                  .setImportRouteTarget(importRtPatternForAnyAs(l3Vni))
                  .setAdvertiseV4Unicast(
                      Optional.ofNullable(innerBgpVrf)
                          .map(BgpVrf::getL2VpnEvpn)
                          .map(BgpL2vpnEvpnAddressFamily::getAdvertiseIpv4Unicast)
                          .isPresent())
                  .build());
        });

    return EvpnAddressFamily.builder()
        .setL2Vnis(l2Vnis.build())
        .setL3Vnis(l3Vnis.build())
        .setNveIp(computeNveIp(c))
        .setPropagateUnmatched(true)
        .setAddressFamilyCapabilities(
            AddressFamilyCapabilities.builder()
                .setSendCommunity(true)
                .setSendExtendedCommunity(true)
                .setAllowRemoteAsOut(ALWAYS) // no outgoing remote-as check on Cumulus
                .build())
        .setRouteReflectorClient(firstNonNull(l2evpn.getRouteReflectorClient(), Boolean.FALSE))
        .setImportPolicy(toEvpnImportPolicy(c, neighbor, bgpVrf))
        .setExportPolicy(toEvpnExportPolicy(c, neighbor, bgpVrf, localAs))
        .build();
  }

  /**
   * Returns the VTEP address for type-5 routes, or {@code null} if no L3 VNI has one. The data
   * model has one per neighbor, so this is the local tunnel address of the lowest L3 VNI.
   */
  private static @Nullable Ip computeNveIp(Configuration c) {
    return c.getVrfs().values().stream()
        .flatMap(vrf -> vrf.getLayer3Vnis().values().stream())
        .sorted(Comparator.comparing(Layer3Vni::getVni))
        .map(Layer3Vni::getSourceAddress)
        .filter(Objects::nonNull)
        .findFirst()
        .orElse(null);
  }

  /** Returns the index of each VNI, used to derive its route distinguisher. */
  private static @Nonnull Map<Integer, Integer> computeVniToIndex(FrrVendorConfiguration vc) {
    ImmutableMap.Builder<Integer, Integer> vniToIndex = ImmutableMap.builder();
    CommonUtil.forEachWithIndex(
        // Keep indices in deterministic order
        ImmutableList.sortedCopyOf(
            Comparator.nullsLast(Comparator.naturalOrder()),
            vc.getVxlans().values().stream()
                .map(Vxlan::getId)
                .collect(ImmutableSet.toImmutableSet())),
        (index, vni) -> {
          if (vni == null) {
            return;
          }
          vniToIndex.put(vni, index);
        });
    return vniToIndex.build();
  }

  /**
   * Leaks routes between each VRF with an L3 VNI and the default VRF's EVPN RIB, as type-5 routes.
   *
   * <p>A VRF imports the type-5 routes that carry the route target of its VNI. It exports its BGP
   * routes only with {@code advertise ipv4 unicast}, through the route-map on that line.
   */
  private static void convertEvpnLeakConfigs(
      Configuration c, FrrVendorConfiguration vc, FrrConfiguration frr) {
    BgpProcess bgpProcess = frr.getBgpProcess();
    assert bgpProcess != null;
    Long defaultAs = bgpProcess.getDefaultVrf().getAutonomousSystem();
    if (c.getDefaultVrf().getBgpProcess() == null || defaultAs == null) {
      return;
    }
    Map<Integer, Integer> vniToIndex = computeVniToIndex(vc);
    for (Vrf vsVrf : frr.getVrfs().values()) {
      String vrfName = vsVrf.getName();
      Integer vni = vsVrf.getVni();
      org.batfish.datamodel.Vrf vrf = c.getVrfs().get(vrfName);
      if (vni == null
          || vrfName.equals(DEFAULT_VRF_NAME)
          || !vniToIndex.containsKey(vni)
          || !vrf.getLayer3Vnis().containsKey(vni)
          || vrf.getBgpProcess() == null) {
        continue;
      }
      RouteDistinguisher rd =
          RouteDistinguisher.from(vrf.getBgpProcess().getRouterId(), vniToIndex.get(vni));
      // The data plane does not import into a VRF the routes that carry the VRF's own RD.
      vrf.setRouteDistinguisher(rd);
      getOrInitVrfLeakConfig(vrf)
          .addEvpnToBgpv4VrfLeakConfig(
              EvpnToBgpv4VrfLeakConfig.builder()
                  .setImportFromVrf(DEFAULT_VRF_NAME)
                  .setImportPolicy(generateEvpnImportRtPolicy(c, vrfName, vni))
                  .build());

      BgpVrf bgpVrf = bgpProcess.getVrfs().get(vrfName);
      if (bgpVrf == null
          || bgpVrf.getL2VpnEvpn() == null
          || bgpVrf.getL2VpnEvpn().getAdvertiseIpv4Unicast() == null) {
        continue;
      }
      // FRR filters nothing through an undefined route-map.
      String routeMap = bgpVrf.getL2VpnEvpn().getAdvertiseIpv4Unicast().getRouteMap();
      long asn = firstNonNull(bgpVrf.getAutonomousSystem(), defaultAs);
      getOrInitVrfLeakConfig(c.getDefaultVrf())
          .addBgpv4ToEvpnVrfLeakConfig(
              Bgpv4ToEvpnVrfLeakConfig.builder()
                  .setImportFromVrf(vrfName)
                  .setSrcVrfRouteDistinguisher(rd)
                  .setAttachRouteTargets(toRouteTarget(asn, vni))
                  .setExportPolicy(
                      routeMap != null && frr.getRouteMaps().containsKey(routeMap)
                          ? routeMap
                          : null)
                  .build());
    }
  }

  /**
   * Creates a policy that accepts the routes with a route target for {@code vni}, from any AS, and
   * returns its name. Like FRR, it removes the route targets from the routes it accepts.
   */
  private static @Nonnull String generateEvpnImportRtPolicy(
      Configuration c, String vrfName, int vni) {
    return RoutingPolicy.builder()
        .setOwner(c)
        .setName(generatedEvpnToBgpv4VrfLeakPolicyName(vrfName))
        .addStatement(
            new If(
                new MatchCommunities(
                    InputCommunities.instance(),
                    new HasCommunity(
                        new CommunityMatchAll(
                            ImmutableList.of(
                                RouteTargetExtendedCommunities.instance(),
                                new ExtendedCommunityLocalAdministratorMatch(
                                    new LongComparison(IntComparator.EQ, new LiteralLong(vni))))))),
                ImmutableList.of(
                    new SetCommunities(
                        new CommunitySetDifference(
                            InputCommunities.instance(),
                            RouteTargetExtendedCommunities.instance())),
                    Statements.ReturnTrue.toStaticStatement())))
        .addStatement(Statements.ReturnFalse.toStaticStatement())
        .build()
        .getName();
  }

  private static @Nonnull VrfLeakConfig getOrInitVrfLeakConfig(org.batfish.datamodel.Vrf vrf) {
    if (vrf.getVrfLeakConfig() == null) {
      vrf.setVrfLeakConfig(new VrfLeakConfig(true));
    }
    return vrf.getVrfLeakConfig();
  }

  /**
   * Convert AS number and VXLAN ID to an extended route target community. If the AS number is a
   * 4-byte as, only the lower 2 bytes are used.
   *
   * <p>See <a
   * href="https://docs.cumulusnetworks.com/display/DOCS/Ethernet+Virtual+Private+Network+-+EVPN#EthernetVirtualPrivateNetwork-EVPN-RD-auto-derivationAuto-derivationofRDsandRTs">
   * cumulus documentation</a> for detailed explanation.
   */
  @VisibleForTesting
  static @Nonnull ExtendedCommunity toRouteTarget(long asn, long vxlanId) {
    return ExtendedCommunity.target(asn & 0xFFFFL, vxlanId);
  }

  static boolean isUsedForBgpUnnumbered(
      @Nonnull String ifaceName, @Nullable BgpProcess bgpProcess) {
    return bgpProcess != null
        && Stream.concat(
                Stream.of(bgpProcess.getDefaultVrf()), bgpProcess.getVrfs().values().stream())
            .flatMap(vrf -> vrf.getNeighbors().keySet().stream())
            .anyMatch(Predicate.isEqual(ifaceName));
  }

  public static void convertOspfProcess(
      Configuration c, FrrVendorConfiguration vc, FrrConfiguration frr, Warnings w) {
    @Nullable OspfProcess ospfProcess = frr.getOspfProcess();
    if (ospfProcess == null) {
      return;
    }

    convertOspfVrf(c, vc, frr, ospfProcess.getDefaultVrf(), c.getDefaultVrf(), w);

    ospfProcess
        .getVrfs()
        .values()
        .forEach(ospfVrf -> {
          org.batfish.datamodel.Vrf vrf = c.getVrfs().get(ospfVrf.getVrfName());

          if (vrf == null) {
            w.redFlagf("Vrf %s is not found.", ospfVrf.getVrfName());
            return;
          }

          convertOspfVrf(c, vc, frr, ospfVrf, vrf, w);
        });
  }

  private static void convertOspfVrf(
      Configuration c,
      FrrVendorConfiguration vc,
      FrrConfiguration frr,
      OspfVrf ospfVrf,
      org.batfish.datamodel.Vrf vrf,
      Warnings w) {
    org.batfish.datamodel.ospf.OspfProcess ospfProcess =
        toOspfProcess(c, vc, frr, ospfVrf, c.getAllInterfaces(vrf.getName()), w);
    vrf.addOspfProcess(ospfProcess);
  }

  @VisibleForTesting
  static org.batfish.datamodel.ospf.OspfProcess toOspfProcess(
      Configuration c,
      FrrVendorConfiguration vc,
      FrrConfiguration frr,
      OspfVrf ospfVrf,
      Map<String, org.batfish.datamodel.Interface> vrfInterfaces,
      Warnings w) {
    Ip routerId = ospfVrf.getRouterId();
    if (routerId == null) {
      routerId = inferRouterId(c);
    }

    org.batfish.datamodel.ospf.OspfProcess.Builder builder =
        org.batfish.datamodel.ospf.OspfProcess.builder();

    org.batfish.datamodel.ospf.OspfProcess proc =
        builder
            .setRouterId(routerId)
            .setProcessId(DEFAULT_OSPF_PROCESS_NAME)
            .setReferenceBandwidth(OspfProcess.DEFAULT_REFERENCE_BANDWIDTH)
            .build();

    // Configure any interfaces grabbed by the network statement
    for (OspfNetworkArea na : frr.getOspfProcess().getNetworkAreas().values()) {
      Prefix network = na.getPrefix();
      long area = na.getArea();
      for (Interface i : vrfInterfaces.values()) {
        if (i.getAllConcreteAddresses().stream()
            .noneMatch(ip -> network.containsPrefix(ip.getPrefix()))) {
          // Skip i unless it has a concrete address that is fully contained in the OSPF network.
          continue;
        }

        // Make sure it has OSPF Interface settings, creating one if not.
        FrrInterface iface = frr.getInterfaces().get(i.getName());
        checkState(iface != null, "Internal error: interface in VI but not in FRR");
        OspfInterface ospfInterface = iface.getOrCreateOspf();

        // If area was not already set at the interface level, set it here.
        if (ospfInterface.getOspfArea() == null) {
          ospfInterface.setOspfArea(area);
        }
      }
    }

    addOspfInterfaces(vc, frr, vrfInterfaces, proc.getProcessId(), w);
    proc.setAreas(computeOspfAreas(c, frr, ospfVrf, vrfInterfaces.keySet()));

    // Handle Max Metric Router LSA
    if (firstNonNull(frr.getOspfProcess().getMaxMetricRouterLsa(), Boolean.FALSE)) {
      proc.setMaxMetricTransitLinks(DEFAULT_OSPF_MAX_METRIC);
      // FRR also advertises inter-area networks (type 3 summary LSAs) with max metric, but not
      // routes to ASBRs (type 4 summary LSAs).
      proc.setMaxMetricInterAreaNetworks(DEFAULT_OSPF_MAX_METRIC_SUMMARY);
    }

    // Handle Redistribution
    String ospfExportPolicyName = computeOspfExportPolicyName(ospfVrf.getVrfName());
    RoutingPolicy ospfExportPolicy = new RoutingPolicy(ospfExportPolicyName, c);
    c.getRoutingPolicies().put(ospfExportPolicyName, ospfExportPolicy);
    List<Statement> ospfExportStatements = ospfExportPolicy.getStatements();
    proc.setExportPolicy(ospfExportPolicyName);

    // In FRR, default metric-type is E2 and metric value is 20.
    ospfExportStatements.add(new SetOspfMetricType(DEFAULT_REDISTRIBUTE_METRIC_TYPE));
    ospfExportStatements.add(new SetMetric(new LiteralLong(DEFAULT_REDISTRIBUTE_METRIC)));

    for (RedistributionPolicy policy : frr.getOspfProcess().getRedistributionPolicies().values()) {
      // Set the redistribute line's values before calling the route-map, which can override them.
      toOspfRedistributionAttributes(policy).ifPresent(ospfExportStatements::add);
      ospfExportStatements.add(convertOspfRedistributionPolicy(policy, frr.getRouteMaps()));
    }

    return proc;
  }

  /**
   * Returns a statement that applies the {@code metric} and {@code metric-type} of a redistribute
   * line to the routes of its protocol, if the line has either.
   */
  private static @Nonnull Optional<Statement> toOspfRedistributionAttributes(
      RedistributionPolicy policy) {
    ImmutableList.Builder<Statement> statements = ImmutableList.builder();
    if (policy.getMetricType() != null) {
      statements.add(new SetOspfMetricType(policy.getMetricType()));
    }
    if (policy.getMetric() != null) {
      statements.add(new SetMetric(new LiteralLong(policy.getMetric())));
    }
    List<Statement> trueStatements = statements.build();
    if (trueStatements.isEmpty()) {
      return Optional.empty();
    }
    FrrRoutingProtocol protocol = policy.getCumulusRoutingProtocol();
    return Optional.of(
        new If(
            "OSPF export attributes for " + protocol.name(),
            new MatchProtocol(VI_PROTOCOLS_MAP.get(protocol)),
            trueStatements,
            ImmutableList.of()));
  }

  @VisibleForTesting
  static @Nonnull If convertOspfRedistributionPolicy(
      RedistributionPolicy policy, Map<String, RouteMap> routeMaps) {
    FrrRoutingProtocol protocol = policy.getCumulusRoutingProtocol();

    // All redistribution must match the specified protocol.
    Conjunction ospfExportConditions = new Conjunction();
    ospfExportConditions.getConjuncts().add(new MatchProtocol(VI_PROTOCOLS_MAP.get(protocol)));
    ImmutableList.Builder<Statement> ospfExportStatements = ImmutableList.builder();

    // If a route-map filter is present, honor it.
    String exportRouteMapName = policy.getRouteMap();
    if (exportRouteMapName != null) {
      RouteMap exportRouteMap = routeMaps.get(exportRouteMapName);
      if (exportRouteMap != null) {
        ospfExportConditions.getConjuncts().add(new CallExpr(exportRouteMapName));
      }
    }

    ospfExportStatements.add(Statements.ExitAccept.toStaticStatement());

    // Construct the policy and add it before returning.
    return new If(
        "OSPF export routes for " + protocol.name(),
        ospfExportConditions,
        ospfExportStatements.build(),
        ImmutableList.of());
  }

  /**
   * Logic of inferring router ID for Zebra based system
   * (https://github.com/coreswitch/zebra/blob/master/docs/router-id.md):
   *
   * <p>If the loopback is configured with an IP address NOT in 127.0.0.0/8, the numerically largest
   * such IP is used. Otherwise, the numerically largest IP configured on any interface on the
   * device is used. Otherwise, 0.0.0.0 is used.
   */
  @VisibleForTesting
  static @Nonnull Ip inferRouterId(Configuration c) {
    if (c.getAllInterfaces().containsKey(LOOPBACK_INTERFACE_NAME)) {
      Optional<ConcreteInterfaceAddress> maxLoIp =
          c.getAllInterfaces().get(LOOPBACK_INTERFACE_NAME).getAllConcreteAddresses().stream()
              .filter(addr -> !Prefix.LOOPBACKS.containsIp(addr.getIp()))
              .max(ConcreteInterfaceAddress::compareTo);
      if (maxLoIp.isPresent()) {
        return maxLoIp.get().getIp();
      }
    }

    Optional<ConcreteInterfaceAddress> biggestInterfaceIp =
        c.getAllInterfaces().values().stream()
            .filter(iface -> !iface.getName().equals(LOOPBACK_INTERFACE_NAME))
            .flatMap(iface -> iface.getAllConcreteAddresses().stream())
            .max(InterfaceAddress::compareTo);

    return biggestInterfaceIp
        .map(ConcreteInterfaceAddress::getIp)
        .orElseGet(() -> Ip.parse("0.0.0.0"));
  }

  /**
   * REF:
   * https://github.com/FRRouting/frr/blob/b4b1d1ebdbee99664c0607cf4abac977dfc896b6/bgpd/bgp_attr.c#L3851
   * If FRR has a cluster-id set it will use that, otherwise it will use router-id.
   *
   * @param bgpVrf BGP vrf for which to infer cluster ID
   * @param routerId router ID of the {@code bgpVrf} (already inferred if needed)
   */
  @VisibleForTesting
  static @Nullable Long inferClusterId(
      BgpVrf bgpVrf, Ip routerId, BgpNeighbor neighbor, @Nullable Long localAs) {
    assert neighbor.getRemoteAs() != null; // precondition
    // Do not set cluster Id if peer is eBGP
    if (neighbor.getRemoteAs().isKnownEbgp(localAs)) {
      return null;
    }
    // Return clusterId if set in the config, otherwise return routerId as default.
    return bgpVrf.getClusterId() != null ? bgpVrf.getClusterId().asLong() : routerId.asLong();
  }

  private static final Pattern FRR_VERSION = Pattern.compile("^(\\d+)\\.(\\d+)(?:\\.(\\d+))?");

  /**
   * Whether this FRR version advertises a loopback with its configured {@code ip ospf cost}.
   *
   * <p>A loopback's cost defaults to 0. Before 8.5.2, FRR also advertised 0 when a cost was
   * configured (https://github.com/FRRouting/frr/issues/2922). FRRouting/frr#13485 changed that in
   * 9.0, backported to 8.5.2. An unparseable or missing version gets the old behavior.
   */
  @VisibleForTesting
  static boolean advertisesConfiguredLoopbackCost(@Nullable String version) {
    if (version == null) {
      return false;
    }
    Matcher m = FRR_VERSION.matcher(version);
    if (!m.find()) {
      return false;
    }
    int major = Integer.parseInt(m.group(1));
    int minor = Integer.parseInt(m.group(2));
    int patch = m.group(3) == null ? 0 : Integer.parseInt(m.group(3));
    return major > 8 || (major == 8 && (minor > 5 || (minor == 5 && patch >= 2)));
  }

  @VisibleForTesting
  static void addOspfInterfaces(
      FrrVendorConfiguration vc,
      FrrConfiguration frr,
      Map<String, org.batfish.datamodel.Interface> viIfaces,
      String processId,
      Warnings w) {
    viIfaces.forEach((ifaceName, iface) -> {
      Optional<OspfInterface> ospfOpt = getOspfInterface(frr, ifaceName);
      if (!ospfOpt.isPresent() || ospfOpt.get().getOspfArea() == null) {
        return;
      }

      OspfInterface ospfInterface = ospfOpt.get();
      @Nullable Integer ospfCost = ospfInterface.getCost();
      if (iface.getInterfaceType() == InterfaceType.LOOPBACK
          && (ospfCost == null || !advertisesConfiguredLoopbackCost(frr.getVersion()))) {
        ospfCost = 0;
      }
      iface.setOspfSettings(
          OspfInterfaceSettings.builder()
              .setPassive(
                  Optional.ofNullable(ospfInterface.getPassive())
                      .orElse(frr.getOspfProcess().getDefaultPassiveInterface()))
              .setAreaName(ospfInterface.getOspfArea())
              .setNetworkType(toOspfNetworkType(ospfInterface.getNetwork()))
              .setDeadInterval(
                  Optional.ofNullable(ospfInterface.getDeadInterval())
                      .orElse(DEFAULT_OSPF_DEAD_INTERVAL))
              .setHelloInterval(
                  Optional.ofNullable(ospfInterface.getHelloInterval())
                      .orElse(DEFAULT_OSPF_HELLO_INTERVAL))
              .setProcess(processId)
              .setCost(ospfCost)
              .setOspfAddresses(getOspfAddresses(vc, frr, ifaceName))
              .build());
    });
  }

  private static @Nonnull OspfAddresses getOspfAddresses(
      FrrVendorConfiguration vc, FrrConfiguration frr, String ifaceName) {
    // use ImmutableSet to preserve order and remove duplicates
    ImmutableSet.Builder<ConcreteInterfaceAddress> addressesBuilder = ImmutableSet.builder();
    if (vc.hasInterface(ifaceName)) {
      addressesBuilder.addAll(vc.getInterfaceAddresses(ifaceName));
    }
    Optional.ofNullable(frr.getInterfaces().get(ifaceName))
        .map(FrrInterface::getIpAddresses)
        .ifPresent(addressesBuilder::addAll);
    return OspfAddresses.of(addressesBuilder.build());
  }

  @VisibleForTesting
  static @Nonnull SortedMap<Long, OspfArea> computeOspfAreas(
      Configuration c,
      FrrConfiguration vsConfig,
      OspfVrf ospfVrf,
      Collection<String> vrfIfaceNames) {
    Map<Long, List<String>> areaInterfaces =
        vrfIfaceNames.stream()
            .filter(iface -> {
              Optional<OspfInterface> ospfOpt = getOspfInterface(vsConfig, iface);
              return ospfOpt.isPresent() && ospfOpt.get().getOspfArea() != null;
            })
            .collect(
                groupingBy(
                    iface -> getOspfInterface(vsConfig, iface).get().getOspfArea(),
                    mapping(Function.identity(), Collectors.toList())));

    // Ensure that the VRF-level OSPF config has each area used.
    areaInterfaces.keySet().forEach(ospfVrf::getOrCreateArea);

    // Now convert each area
    ImmutableSortedMap.Builder<Long, OspfArea> areas = ImmutableSortedMap.naturalOrder();
    ospfVrf
        .getAreas()
        .values()
        .forEach(vrfArea -> {
          long num = vrfArea.getArea();
          List<String> interfaces = areaInterfaces.get(num);
          if (interfaces.isEmpty()) {
            // No interfaces, skip area.
            return;
          }
          OspfArea area = convertArea(c, ospfVrf.getVrfName(), vrfArea, interfaces);
          areas.put(area.getAreaNumber(), area);
        });
    return areas.build();
  }

  private static @Nonnull OspfArea convertArea(
      Configuration c,
      String vrfName,
      org.batfish.representation.frr.OspfArea vsArea,
      Collection<String> interfaces) {
    OspfArea.Builder ret = OspfArea.builder().setNumber(vsArea.getArea()).addInterfaces(interfaces);

    // Handle OSPF Area Range conversion into VI OspfAreaSummary. It has two steps:
    // 1. convert OspfAreaRange to OspfAreaSummary
    // 2. add a RouteFilterList to force summarization and block more specific routes.
    if (!vsArea.getRanges().isEmpty()) {
      ImmutableList.Builder<RouteFilterLine> lines =
          ImmutableList.builderWithExpectedSize(vsArea.getRanges().size() + 1);
      for (OspfAreaRange range : vsArea.getRanges().values()) {
        // OSPF costs are only 16-bit, but the VI metric is a long, for other protocols that support
        // that. Upconvert if not null.
        Prefix prefix = range.getRange();
        Long cost = range.getCost() == null ? null : range.getCost().longValue();
        OspfAreaSummary summary =
            new OspfAreaSummary(SummaryRouteBehavior.ADVERTISE_AND_INSTALL_DISCARD, cost);
        ret.addSummary(prefix, summary);
        lines.add(new RouteFilterLine(LineAction.DENY, PrefixRange.moreSpecificThan(prefix)));
      }
      // Anything not summarized is permitted.
      lines.add(new RouteFilterLine(LineAction.PERMIT, PrefixRange.ALL));
      RouteFilterList summaryFilter =
          new RouteFilterList(
              computeOspfAreaRangeFilterName(vrfName, vsArea.getArea()), lines.build());
      c.getRouteFilterLists().put(summaryFilter.getName(), summaryFilter);
      ret.setSummaryFilter(summaryFilter.getName());
    }

    return ret.build();
  }

  private static @Nullable org.batfish.datamodel.ospf.OspfNetworkType toOspfNetworkType(
      @Nullable OspfNetworkType type) {
    if (type == null) {
      return null;
    }
    return switch (type) {
      case BROADCAST -> org.batfish.datamodel.ospf.OspfNetworkType.BROADCAST;
      case POINT_TO_POINT -> org.batfish.datamodel.ospf.OspfNetworkType.POINT_TO_POINT;
    };
  }

  public static void convertBgpCommunityLists(
      Configuration c, Map<String, BgpCommunityList> bgpCommunityLists) {
    // create CommunitySetMatchExpr for route-map match community
    bgpCommunityLists.forEach((name, list) -> {
      if (list instanceof BgpCommunityListStandard bgpCommunityListStandard) {
        c.getCommunitySetMatchExprs().put(name, toCommunitySetMatchExpr(bgpCommunityListStandard));
      } else if (list instanceof BgpCommunityListExpanded bgpCommunityListExpanded) {
        c.getCommunitySetMatchExprs().put(name, toCommunitySetMatchExpr(bgpCommunityListExpanded));
      }
    });

    // The following code-block is only for "set comm-list delete" statements.
    bgpCommunityLists.forEach((name, list) -> {
      if (list instanceof BgpCommunityListStandard bgpCommunityListStandard) {
        c.getCommunityMatchExprs().put(name, toCommunityMatchExpr(bgpCommunityListStandard));
      } else if (list instanceof BgpCommunityListExpanded bgpCommunityListExpanded) {
        c.getCommunityMatchExprs().put(name, toCommunityMatchExpr(bgpCommunityListExpanded));
      }
    });
  }

  @VisibleForTesting
  static @Nonnull CommunityMatchExpr toCommunityMatchExpr(
      BgpCommunityListStandard bgpCommunityListStandard) {
    Set<Community> whitelist = new HashSet<>();
    Set<Community> blacklist = new HashSet<>();

    // TODO: support set comm-list delete semantics for line with more than one community
    for (BgpCommunityListStandardLine line : bgpCommunityListStandard.getLines().values()) {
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

  @VisibleForTesting
  static @Nonnull CommunityMatchExpr toCommunityMatchExpr(
      BgpCommunityListExpanded bgpCommunityListExpanded) {
    return CommunityAcl.acl(
        bgpCommunityListExpanded.getLines().values().stream()
            .map(FrrConversions::toCommunityAclLine)
            .collect(ImmutableList.toImmutableList()));
  }

  private static @Nonnull CommunitySetMatchExpr toCommunitySetMatchExpr(
      BgpCommunityListStandard bgpCommunityListStandard) {
    return CommunitySetAcl.acl(
        bgpCommunityListStandard.getLines().values().stream()
            .map(FrrConversions::toCommunitySetAclLine)
            .collect(ImmutableList.toImmutableList()));
  }

  private static @Nonnull CommunitySetMatchExpr toCommunitySetMatchExpr(
      BgpCommunityListExpanded bgpCommunityListExpanded) {
    return CommunitySetAcl.acl(
        bgpCommunityListExpanded.getLines().values().stream()
            .map(FrrConversions::toCommunitySetAclLine)
            .collect(ImmutableList.toImmutableList()));
  }

  private static @Nonnull CommunitySetAclLine toCommunitySetAclLine(
      BgpCommunityListStandardLine line) {
    return new CommunitySetAclLine(
        line.getAction(),
        CommunitySetMatchAll.matchAll(
            line.getCommunities().stream()
                .map(community -> new HasCommunity(new CommunityIs(community)))
                .collect(ImmutableSet.toImmutableSet())));
  }

  private static @Nonnull CommunitySetAclLine toCommunitySetAclLine(
      BgpCommunityListExpandedLine line) {
    return new CommunitySetAclLine(line.getAction(), toMatchExpr(toJavaRegex(line.getRegex())));
  }

  private static @Nonnull CommunityAclLine toCommunityAclLine(BgpCommunityListExpandedLine line) {
    return new CommunityAclLine(
        line.getAction(),
        new CommunityMatchRegex(ColonSeparatedRendering.instance(), toJavaRegex(line.getRegex())));
  }

  static @Nonnull String toJavaRegex(String cumulusRegex) {
    String withoutQuotes;
    if (cumulusRegex.charAt(0) == '"' && cumulusRegex.charAt(cumulusRegex.length() - 1) == '"') {
      withoutQuotes = cumulusRegex.substring(1, cumulusRegex.length() - 1);
    } else {
      withoutQuotes = cumulusRegex;
    }
    String output = withoutQuotes.replaceAll("_", DEFAULT_UNDERSCORE_REPLACEMENT);
    return output;
  }

  private static void convertBgpAsPathAccessLists(
      Configuration c, Map<String, BgpAsPathAccessList> bgpAsPathAccessLists) {
    bgpAsPathAccessLists.forEach((name, asPathAccessList) ->
        c.getAsPathAccessLists().put(name, toAsPathAccessList(asPathAccessList)));
  }

  @VisibleForTesting
  static @Nonnull AsPathAccessList toAsPathAccessList(BgpAsPathAccessList asPathAccessList) {
    String name = asPathAccessList.getName();
    List<AsPathAccessListLine> lines =
        asPathAccessList.getLines().values().stream()
            .map(line -> new AsPathAccessListLine(line.getAction(), toJavaRegex(line.getRegex())))
            .collect(ImmutableList.toImmutableList());
    return new AsPathAccessList(name, lines);
  }

  private static void convertIpPrefixLists(
      Configuration c, Map<String, IpPrefixList> ipPrefixLists, String vendorConfigFilename) {
    ipPrefixLists.forEach((name, ipPrefixList) ->
        c.getRouteFilterLists().put(name, toRouteFilterList(ipPrefixList, vendorConfigFilename)));
  }

  @VisibleForTesting
  static @Nonnull RouteFilterList toRouteFilterList(
      IpPrefixList ipPrefixList, String vendorConfigFilename) {
    List<RouteFilterLine> lines =
        ipPrefixList.getLines().values().stream()
            .map(FrrConversions::toRouteFilterLine)
            .collect(ImmutableList.toImmutableList());
    return new RouteFilterList(
        ipPrefixList.getName(),
        lines,
        new VendorStructureId(
            vendorConfigFilename,
            FrrStructureType.IP_PREFIX_LIST.getDescription(),
            ipPrefixList.getName()));
  }

  @VisibleForTesting
  static @Nonnull RouteFilterLine toRouteFilterLine(IpPrefixListLine ipPrefixListLine) {
    return new RouteFilterLine(
        ipPrefixListLine.getAction(),
        ipPrefixListLine.getPrefix(),
        ipPrefixListLine.getLengthRange());
  }

  private static void convertRouteMaps(
      Configuration c, FrrConfiguration vc, String filename, Warnings w) {
    vc.getRouteMaps()
        .forEach(
            (name, routeMap) -> new RouteMapConvertor(c, vc, routeMap, filename, w).toRouteMap());
  }

  public static @Nonnull String computeRouteMapEntryName(String routeMapName, int sequence) {
    return String.format("%s %d", routeMapName, sequence);
  }

  private static Optional<OspfInterface> getOspfInterface(
      FrrConfiguration frrConfiguration, String ifaceName) {
    if (!frrConfiguration.getInterfaces().containsKey(ifaceName)) {
      return Optional.empty();
    }
    return Optional.ofNullable(frrConfiguration.getInterfaces().get(ifaceName).getOspf());
  }

  @VisibleForTesting
  static GeneratedRoute getGeneratedDefaultRoute(@Nullable String routeMapName) {
    // On FRR, the default-originate route-map is used to determine both if a route should be
    // generated and what attributes to set.
    return GeneratedRoute.builder()
        .setNetwork(Prefix.ZERO)
        .setAdmin(MAX_ADMINISTRATIVE_COST)
        .setGenerationPolicy(routeMapName)
        .build();
  }
}
