package org.batfish.vendor.cisco_nxos.representation;

import static com.google.common.base.MoreObjects.firstNonNull;
import static com.google.common.base.Preconditions.checkNotNull;
import static org.batfish.datamodel.BumTransportMethod.MULTICAST_GROUP;
import static org.batfish.datamodel.BumTransportMethod.UNICAST_FLOOD_GROUP;
import static org.batfish.datamodel.InactiveReason.INVALID;
import static org.batfish.datamodel.InactiveReason.VRF_DOWN;
import static org.batfish.datamodel.IpProtocol.UDP;
import static org.batfish.datamodel.MultipathEquivalentAsPathMatchMode.EXACT_PATH;
import static org.batfish.datamodel.MultipathEquivalentAsPathMatchMode.PATH_LENGTH;
import static org.batfish.datamodel.Names.generatedBgpIndependentNetworkPolicyName;
import static org.batfish.datamodel.Names.generatedBgpRedistributionPolicyName;
import static org.batfish.datamodel.Names.generatedNegatedTrackMethodId;
import static org.batfish.datamodel.acl.AclLineMatchExprs.and;
import static org.batfish.datamodel.acl.AclLineMatchExprs.match;
import static org.batfish.datamodel.acl.AclLineMatchExprs.or;
import static org.batfish.datamodel.bgp.LocalOriginationTypeTieBreaker.PREFER_NETWORK;
import static org.batfish.datamodel.bgp.NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP;
import static org.batfish.datamodel.bgp.NextHopIpTieBreaker.LOWEST_NEXT_HOP_IP;
import static org.batfish.datamodel.routing_policy.Common.DEFAULT_UNDERSCORE_REPLACEMENT;
import static org.batfish.datamodel.routing_policy.Common.initDenyAllBgpRedistributionPolicy;
import static org.batfish.datamodel.routing_policy.Common.matchDefaultRoute;
import static org.batfish.datamodel.routing_policy.Common.suppressSummarizedPrefixes;
import static org.batfish.datamodel.routing_policy.communities.CommunitySetExprs.toMatchExpr;
import static org.batfish.datamodel.tracking.TrackMethods.alwaysTrue;
import static org.batfish.datamodel.tracking.TrackMethods.interfaceActive;
import static org.batfish.datamodel.tracking.TrackMethods.negatedReference;
import static org.batfish.datamodel.tracking.TrackMethods.route;
import static org.batfish.vendor.cisco_nxos.representation.BgpVrfIpAddressFamilyConfiguration.DEFAULT_DISTANCE_EBGP;
import static org.batfish.vendor.cisco_nxos.representation.BgpVrfIpAddressFamilyConfiguration.DEFAULT_DISTANCE_IBGP;
import static org.batfish.vendor.cisco_nxos.representation.BgpVrfIpAddressFamilyConfiguration.DEFAULT_DISTANCE_LOCAL_BGP;
import static org.batfish.vendor.cisco_nxos.representation.Conversions.convertBgpLeakConfigs;
import static org.batfish.vendor.cisco_nxos.representation.Conversions.getVrfForL3Vni;
import static org.batfish.vendor.cisco_nxos.representation.Conversions.inferRouterId;
import static org.batfish.vendor.cisco_nxos.representation.Conversions.toBgpAggregate;
import static org.batfish.vendor.cisco_nxos.representation.Interface.BANDWIDTH_CONVERSION_FACTOR;
import static org.batfish.vendor.cisco_nxos.representation.Interface.defaultDelayTensOfMicroseconds;
import static org.batfish.vendor.cisco_nxos.representation.Interface.getDefaultBandwidth;
import static org.batfish.vendor.cisco_nxos.representation.Interface.getDefaultSpeed;
import static org.batfish.vendor.cisco_nxos.representation.OspfInterface.DEFAULT_DEAD_INTERVAL_S;
import static org.batfish.vendor.cisco_nxos.representation.OspfInterface.DEFAULT_HELLO_INTERVAL_S;
import static org.batfish.vendor.cisco_nxos.representation.OspfInterface.OSPF_DEAD_INTERVAL_HELLO_MULTIPLIER;
import static org.batfish.vendor.cisco_nxos.representation.OspfMaxMetricRouterLsa.DEFAULT_OSPF_MAX_METRIC;
import static org.batfish.vendor.cisco_nxos.representation.OspfProcess.DEFAULT_LOOPBACK_OSPF_COST;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Predicates;
import com.google.common.collect.HashMultimap;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedMap;
import com.google.common.collect.ImmutableSortedMap.Builder;
import com.google.common.collect.ImmutableSortedSet;
import com.google.common.collect.Iterables;
import com.google.common.collect.LinkedListMultimap;
import com.google.common.collect.Maps;
import com.google.common.collect.Multimap;
import com.google.common.collect.Multimaps;
import com.google.common.collect.Range;
import com.google.common.collect.Streams;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.common.BatfishException;
import org.batfish.common.VendorConversionException;
import org.batfish.common.Warnings;
import org.batfish.common.runtime.InterfaceRuntimeData;
import org.batfish.datamodel.AclIpSpace;
import org.batfish.datamodel.AsPathAccessList;
import org.batfish.datamodel.AsPathAccessListLine;
import org.batfish.datamodel.BgpActivePeerConfig;
import org.batfish.datamodel.BgpPassivePeerConfig;
import org.batfish.datamodel.BgpProcess;
import org.batfish.datamodel.BgpTieBreaker;
import org.batfish.datamodel.BumTransportMethod;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.ConnectedRouteMetadata;
import org.batfish.datamodel.DeviceModel;
import org.batfish.datamodel.EmptyIpSpace;
import org.batfish.datamodel.ExprAclLine;
import org.batfish.datamodel.GeneratedRoute;
import org.batfish.datamodel.HeaderSpace;
import org.batfish.datamodel.IntegerSpace;
import org.batfish.datamodel.Interface.Dependency;
import org.batfish.datamodel.Interface.DependencyType;
import org.batfish.datamodel.InterfaceType;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.IpProtocol;
import org.batfish.datamodel.IpSpace;
import org.batfish.datamodel.IpSpaceReference;
import org.batfish.datamodel.IpWildcard;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.LongSpace;
import org.batfish.datamodel.MacAddress;
import org.batfish.datamodel.Names;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.PrefixRange;
import org.batfish.datamodel.PrefixSpace;
import org.batfish.datamodel.RouteFilterLine;
import org.batfish.datamodel.RouteFilterList;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.SubRange;
import org.batfish.datamodel.TcpFlags;
import org.batfish.datamodel.TcpFlagsMatchConditions;
import org.batfish.datamodel.TraceElement;
import org.batfish.datamodel.acl.AclLineMatchExpr;
import org.batfish.datamodel.acl.AclLineMatchExprs;
import org.batfish.datamodel.acl.PermittedByAcl;
import org.batfish.datamodel.bgp.BgpConfederation;
import org.batfish.datamodel.bgp.MedComparisonScope;
import org.batfish.datamodel.bgp.community.Community;
import org.batfish.datamodel.eigrp.ClassicMetric;
import org.batfish.datamodel.eigrp.EigrpInterfaceSettings;
import org.batfish.datamodel.eigrp.EigrpMetric;
import org.batfish.datamodel.eigrp.EigrpMetricValues;
import org.batfish.datamodel.eigrp.EigrpMetricVersion;
import org.batfish.datamodel.eigrp.EigrpProcess;
import org.batfish.datamodel.eigrp.EigrpProcessMode;
import org.batfish.datamodel.isis.IsisInterfaceLevelSettings;
import org.batfish.datamodel.isis.IsisInterfaceMode;
import org.batfish.datamodel.isis.IsisInterfaceSettings;
import org.batfish.datamodel.isis.IsisLevel;
import org.batfish.datamodel.isis.IsisLevelSettings;
import org.batfish.datamodel.isis.IsisMetricType;
import org.batfish.datamodel.ospf.NssaSettings;
import org.batfish.datamodel.ospf.OspfAreaSummary;
import org.batfish.datamodel.ospf.OspfAreaSummary.SummaryRouteBehavior;
import org.batfish.datamodel.ospf.OspfInterfaceSettings;
import org.batfish.datamodel.ospf.OspfMetricType;
import org.batfish.datamodel.ospf.StubSettings;
import org.batfish.datamodel.packet_policy.BoolExpr;
import org.batfish.datamodel.packet_policy.FalseExpr;
import org.batfish.datamodel.packet_policy.FibLookup;
import org.batfish.datamodel.packet_policy.FibLookupOverrideLookupIp;
import org.batfish.datamodel.packet_policy.IngressInterfaceVrf;
import org.batfish.datamodel.packet_policy.PacketMatchExpr;
import org.batfish.datamodel.packet_policy.PacketPolicy;
import org.batfish.datamodel.packet_policy.Return;
import org.batfish.datamodel.packet_policy.TrueExpr;
import org.batfish.datamodel.route.nh.NextHop;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.route.nh.NextHopInterface;
import org.batfish.datamodel.route.nh.NextHopIp;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.datamodel.routing_policy.as_path.HasAsPathLength;
import org.batfish.datamodel.routing_policy.as_path.InputAsPath;
import org.batfish.datamodel.routing_policy.as_path.MatchAsPath;
import org.batfish.datamodel.routing_policy.communities.AllStandardCommunities;
import org.batfish.datamodel.routing_policy.communities.ColonSeparatedRendering;
import org.batfish.datamodel.routing_policy.communities.CommunityAcl;
import org.batfish.datamodel.routing_policy.communities.CommunityAclLine;
import org.batfish.datamodel.routing_policy.communities.CommunityIn;
import org.batfish.datamodel.routing_policy.communities.CommunityIs;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchExpr;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchExprReference;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchRegex;
import org.batfish.datamodel.routing_policy.communities.CommunitySet;
import org.batfish.datamodel.routing_policy.communities.CommunitySetAcl;
import org.batfish.datamodel.routing_policy.communities.CommunitySetAclLine;
import org.batfish.datamodel.routing_policy.communities.CommunitySetDifference;
import org.batfish.datamodel.routing_policy.communities.CommunitySetExpr;
import org.batfish.datamodel.routing_policy.communities.CommunitySetMatchAll;
import org.batfish.datamodel.routing_policy.communities.CommunitySetMatchExpr;
import org.batfish.datamodel.routing_policy.communities.CommunitySetMatchExprReference;
import org.batfish.datamodel.routing_policy.communities.CommunitySetUnion;
import org.batfish.datamodel.routing_policy.communities.HasCommunity;
import org.batfish.datamodel.routing_policy.communities.InputCommunities;
import org.batfish.datamodel.routing_policy.communities.LiteralCommunitySet;
import org.batfish.datamodel.routing_policy.communities.MatchCommunities;
import org.batfish.datamodel.routing_policy.communities.SetCommunities;
import org.batfish.datamodel.routing_policy.expr.AsnValue;
import org.batfish.datamodel.routing_policy.expr.AutoAs;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.BooleanExprs;
import org.batfish.datamodel.routing_policy.expr.CallExpr;
import org.batfish.datamodel.routing_policy.expr.Conjunction;
import org.batfish.datamodel.routing_policy.expr.DestinationNetwork;
import org.batfish.datamodel.routing_policy.expr.DiscardNextHop;
import org.batfish.datamodel.routing_policy.expr.Disjunction;
import org.batfish.datamodel.routing_policy.expr.ExplicitAs;
import org.batfish.datamodel.routing_policy.expr.ExplicitPrefixSet;
import org.batfish.datamodel.routing_policy.expr.IntComparator;
import org.batfish.datamodel.routing_policy.expr.IntComparison;
import org.batfish.datamodel.routing_policy.expr.IpNextHop;
import org.batfish.datamodel.routing_policy.expr.LastAs;
import org.batfish.datamodel.routing_policy.expr.LegacyMatchAsPath;
import org.batfish.datamodel.routing_policy.expr.LiteralAsList;
import org.batfish.datamodel.routing_policy.expr.LiteralEigrpMetric;
import org.batfish.datamodel.routing_policy.expr.LiteralInt;
import org.batfish.datamodel.routing_policy.expr.LiteralLong;
import org.batfish.datamodel.routing_policy.expr.LiteralOrigin;
import org.batfish.datamodel.routing_policy.expr.MatchInterface;
import org.batfish.datamodel.routing_policy.expr.MatchMetric;
import org.batfish.datamodel.routing_policy.expr.MatchPrefixSet;
import org.batfish.datamodel.routing_policy.expr.MatchProcessAsn;
import org.batfish.datamodel.routing_policy.expr.MatchProtocol;
import org.batfish.datamodel.routing_policy.expr.MatchTag;
import org.batfish.datamodel.routing_policy.expr.MultipliedAs;
import org.batfish.datamodel.routing_policy.expr.NamedAsPathSet;
import org.batfish.datamodel.routing_policy.expr.NamedPrefixSet;
import org.batfish.datamodel.routing_policy.expr.Not;
import org.batfish.datamodel.routing_policy.expr.UnchangedNextHop;
import org.batfish.datamodel.routing_policy.statement.If;
import org.batfish.datamodel.routing_policy.statement.PrependAsPath;
import org.batfish.datamodel.routing_policy.statement.SetEigrpMetric;
import org.batfish.datamodel.routing_policy.statement.SetIsisMetricType;
import org.batfish.datamodel.routing_policy.statement.SetLocalPreference;
import org.batfish.datamodel.routing_policy.statement.SetMetric;
import org.batfish.datamodel.routing_policy.statement.SetNextHop;
import org.batfish.datamodel.routing_policy.statement.SetOrigin;
import org.batfish.datamodel.routing_policy.statement.SetOspfMetricType;
import org.batfish.datamodel.routing_policy.statement.SetTag;
import org.batfish.datamodel.routing_policy.statement.SetWeight;
import org.batfish.datamodel.routing_policy.statement.Statement;
import org.batfish.datamodel.routing_policy.statement.Statements;
import org.batfish.datamodel.routing_policy.statement.TraceableStatement;
import org.batfish.datamodel.tracking.DecrementPriority;
import org.batfish.datamodel.vendor_family.cisco_nxos.CiscoNxosFamily;
import org.batfish.datamodel.vendor_family.cisco_nxos.NexusPlatform;
import org.batfish.datamodel.vendor_family.cisco_nxos.NxosMajorVersion;
import org.batfish.datamodel.vxlan.Layer2Vni;
import org.batfish.datamodel.vxlan.Layer3Vni;
import org.batfish.datamodel.vxlan.Vni;
import org.batfish.vendor.VendorConfiguration;
import org.batfish.vendor.VendorStructureId;
import org.batfish.vendor.cisco_nxos.representation.DistributeList.DistributeListFilterType;
import org.batfish.vendor.cisco_nxos.representation.Nve.IngressReplicationProtocol;
import org.batfish.vendor.cisco_nxos.representation.TrackInterface.Mode;

/** Vendor-specific representation of a Cisco NX-OS network configuration */
public final class CiscoNxosConfiguration extends VendorConfiguration {

  /*
   * This map is used to convert interface names to their canonical forms.
   * The entries are visited in insertion order until a key is found of which the name to convert is
   * case-insensitively a prefix. The value corresponding to that key is chosen as the canonical
   * form for that name.
   *
   * NOTE: Entries are sorted by priority. Do not reorder unless you have a good reason.
   */
  private static final Map<String, String> CISCO_NXOS_INTERFACE_PREFIXES;
  private static final Pattern CISCO_NXOS_INTERFACE_PREFIXES_REGEX;

  static {
    CISCO_NXOS_INTERFACE_PREFIXES =
        ImmutableMap.<String, String>builder()
            .put("Ethernet", "Ethernet")
            .put("loopback", "loopback")
            .put("mgmt", "mgmt")
            .put("Null", "Null")
            .put("nve", "nve")
            .put("port-channel", "port-channel")
            .put("Vlan", "Vlan")
            .build();
    CISCO_NXOS_INTERFACE_PREFIXES_REGEX =
        Pattern.compile(
            CISCO_NXOS_INTERFACE_PREFIXES.values().stream()
                .map(String::toLowerCase)
                .collect(Collectors.joining("|")));
  }

  // https://www.cisco.com/c/en/us/td/docs/switches/datacenter/nexus9000/sw/7-x/vxlan/configuration/guide/b_Cisco_Nexus_9000_Series_NX-OS_VXLAN_Configuration_Guide_7x/b_Cisco_Nexus_9000_Series_NX-OS_VXLAN_Configuration_Guide_7x_chapter_0100.html#ariaid-title14
  /** On NX-OS, there is a pre-populated VRF named "default". */
  public static final String DEFAULT_VRF_NAME = "default";

  /** On NX-OS, default VRF has id 1. */
  public static final int DEFAULT_VRF_ID = 1;

  /** On NX-OS, there is a pre-populated VRF named "management". */
  public static final String MANAGEMENT_VRF_NAME = "management";

  /** On NX-OS, management VRF has id 2. */
  public static final int MANAGEMENT_VRF_ID = 2;

  /** NX-OS 10 has a built-in VRF "egress-loadbalance-resolution-" with this id. */
  private static final int EGRESS_LOADBALANCE_RESOLUTION_VRF_ID = 3;

  /** Locally-generated BGP routes have a default weight of 32768. */
  public static final int BGP_LOCAL_WEIGHT = 32768;

  // https://www.cisco.com/c/en/us/td/docs/switches/datacenter/nexus7000/sw/qos/config/cisco_nexus7000_qos_config_guide_8x/configuring_classification.html
  /** On NX-OS, there is an implicit QoS class-map "class-default". */
  public static final String DEFAULT_CLASS_MAP_NAME = "class-default";

  /**
   * On NX-OS, there are implicit policy-maps "default-in-policy" and "default-out-policy" depending
   * on type.
   */
  public static final String DEFAULT_POLICY_MAP_IN = "default-in-policy";

  /**
   * On NX-OS, there are implicit policy-maps "default-in-policy" and "default-out-policy" depending
   * on type.
   */
  public static final String DEFAULT_POLICY_MAP_OUT = "default-out-policy";

  /**
   * Name of the generated static route resolution policy, implementing NX-OS resolution filtering
   */
  public static final String RESOLUTION_POLICY_NAME = "~RESOLUTION_POLICY~";

  private int _currentContextVrfId;

  /** Returns canonical prefix of interface name if valid, else {@code null}. */
  public static @Nullable String getCanonicalInterfaceNamePrefix(String prefix) {
    for (Entry<String, String> e : CISCO_NXOS_INTERFACE_PREFIXES.entrySet()) {
      String matchPrefix = e.getKey();
      String canonicalPrefix = e.getValue();
      if (matchPrefix.toLowerCase().startsWith(prefix.toLowerCase())) {
        return canonicalPrefix;
      }
    }
    return null;
  }

  public static String getAclLineName(String aclName, long lineNum) {
    return String.format("%s:%s", aclName, lineNum);
  }

  private static final IntegerSpace DEFAULT_RESERVED_VLAN_RANGE =
      IntegerSpace.of(Range.closed(3968, 4094));

  /** Default NX-OS IS-IS (wide) interface metric on non-loopback interfaces. */
  private static final long DEFAULT_ISIS_METRIC = 40L;

  /** Default NX-OS IS-IS (wide) interface metric on loopback interfaces. */
  private static final long DEFAULT_LOOPBACK_ISIS_METRIC = 1L;

  private static final int MAX_FRAGMENT_OFFSET = (1 << 13) - 1;
  private static final AclLineMatchExpr MATCH_INITIAL_FRAGMENT_OFFSET =
      match(
          HeaderSpace.builder()
              .setFragmentOffsets(ImmutableList.of(SubRange.singleton(0)))
              .build());
  private static final AclLineMatchExpr MATCH_NON_INITIAL_FRAGMENT_OFFSET =
      match(
          HeaderSpace.builder()
              .setFragmentOffsets(ImmutableList.of(new SubRange(1, MAX_FRAGMENT_OFFSET)))
              .build());

  private static final double OSPF_REFERENCE_BANDWIDTH_CONVERSION_FACTOR = 1E6D; // bps per Mbps

  /** Routing-related constants. */
  private static final int OSPF_ADMIN_COST = 110;

  private static final double SPEED_CONVERSION_FACTOR = 1E6D;
  private static final Statement ROUTE_MAP_PERMIT_STATEMENT =
      new If(
          BooleanExprs.CALL_EXPR_CONTEXT,
          ImmutableList.of(Statements.ReturnTrue.toStaticStatement()),
          ImmutableList.of(Statements.ExitAccept.toStaticStatement()));
  private static final Statement ROUTE_MAP_DENY_STATEMENT =
      new If(
          BooleanExprs.CALL_EXPR_CONTEXT,
          ImmutableList.of(Statements.ReturnFalse.toStaticStatement()),
          ImmutableList.of(Statements.ExitReject.toStaticStatement()));

  private static @Nonnull Statement call(String routingPolicyName) {
    return new If(
        new CallExpr(routingPolicyName),
        ImmutableList.of(Statements.ReturnTrue.toStaticStatement()),
        ImmutableList.of(Statements.ReturnFalse.toStaticStatement()));
  }

  private static @Nonnull Statement callInContext(String routingPolicyName) {
    return new If(
        new CallExpr(routingPolicyName),
        ImmutableList.of(ROUTE_MAP_PERMIT_STATEMENT),
        ImmutableList.of(ROUTE_MAP_DENY_STATEMENT));
  }

  public static @Nonnull String toJavaRegex(String ciscoRegex) {
    String withoutQuotes;
    if (ciscoRegex.charAt(0) == '"' && ciscoRegex.charAt(ciscoRegex.length() - 1) == '"') {
      withoutQuotes = ciscoRegex.substring(1, ciscoRegex.length() - 1);
    } else {
      withoutQuotes = ciscoRegex;
    }
    String output = withoutQuotes.replaceAll("_", DEFAULT_UNDERSCORE_REPLACEMENT);
    return output;
  }

  private static @Nonnull RouteFilterLine toRouteFilterLine(IpPrefixListLine ipPrefixListLine) {
    return new RouteFilterLine(
        ipPrefixListLine.getAction(),
        ipPrefixListLine.getPrefix(),
        ipPrefixListLine.getLengthRange());
  }

  @VisibleForTesting
  static @Nonnull RouteFilterList toRouteFilterList(
      IpPrefixList ipPrefixList, String vendorConfigFilename) {
    String name = ipPrefixList.getName();
    List<RouteFilterLine> lines =
        ipPrefixList.getLines().values().stream()
            .map(CiscoNxosConfiguration::toRouteFilterLine)
            .collect(ImmutableList.toImmutableList());
    return new RouteFilterList(
        name,
        lines,
        new VendorStructureId(
            vendorConfigFilename, CiscoNxosStructureType.IP_PREFIX_LIST.getDescription(), name));
  }

  private transient Configuration _c;
  private transient Multimap<Entry<String, String>, Long> _implicitOspfAreas;

  private @Nullable String _bannerExec;
  private @Nullable String _bannerMotd;
  private final @Nonnull BgpGlobalConfiguration _bgpGlobalConfiguration;
  private @Nullable String _bootKickstartSup1;
  private @Nullable String _bootKickstartSup2;
  private @Nullable String _bootNxosSup1;
  private @Nullable String _bootNxosSup2;
  private @Nullable String _bootSystemSup1;
  private @Nullable String _bootSystemSup2;
  private final @Nonnull Map<String, EigrpProcessConfiguration> _eigrpProcesses;
  private @Nullable Evpn _evpn;
  private @Nullable Integer _fabricForwardingAdminDistance;
  private @Nullable MacAddress _fabricForwardingAnycastGatewayMac;
  private @Nullable String _hostname;
  private @Nullable String _rawHostname;
  private final @Nonnull Map<String, Interface> _interfaces;
  private final @Nonnull Map<String, IpAccessList> _ipAccessLists;
  private final @Nonnull Map<String, IpAsPathAccessList> _ipAsPathAccessLists;
  private final @Nonnull Map<String, IpCommunityList> _ipCommunityLists;
  private @Nullable String _ipDomainName;
  private @Nullable Boolean _dnsLookupEnabled;
  private final @Nonnull List<DnsSourceInterface> _dnsSourceInterfaces;
  private final @Nonnull Map<String, IpPrefixList> _ipPrefixLists;
  private final @Nonnull Map<String, Ipv6AccessList> _ipv6AccessLists;
  private final @Nonnull Map<String, Ipv6PrefixList> _ipv6PrefixLists;
  private final @Nonnull Map<String, IsisProcess> _isisProcesses;
  private final @Nonnull Map<String, LoggingServer> _loggingServers;
  private @Nullable LoggingLogfile _loggingLogfile;
  private @Nullable String _loggingSourceInterface;
  private @Nonnull NxosMajorVersion _majorVersion;
  private boolean _nonSwitchportDefaultShutdown;
  private boolean _ntpAuthenticate;
  private final @Nonnull Map<Integer, NtpAuthenticationKey> _ntpAuthenticationKeys;
  private final @Nonnull Set<Integer> _ntpTrustedKeys;
  private final @Nonnull Map<String, NtpServer> _ntpServers;
  private @Nullable String _ntpSourceInterface;
  private final @Nonnull Map<Integer, Nve> _nves;
  private final @Nonnull Map<String, ObjectGroup> _objectGroups;
  private final @Nonnull Map<String, ObjectGroupIpv6Address> _ipv6ObjectGroups;
  private final @Nonnull Map<String, DefaultVrfOspfProcess> _ospfProcesses;
  private @Nonnull NexusPlatform _platform;
  private transient Multimap<String, String> _portChannelMembers;
  private @Nonnull IntegerSpace _reservedVlanRange;
  private final @Nonnull Map<String, RouteMap> _routeMaps;
  private final @Nonnull Map<String, SnmpCommunity> _snmpCommunities;
  private final @Nonnull Map<String, SnmpServer> _snmpServers;
  private @Nullable String _snmpSourceInterface;
  private boolean _spanningTreePortTypeEdgeDefault;
  private boolean _systemDefaultSwitchport;
  private boolean _systemDefaultSwitchportShutdown;
  private final @Nonnull Map<String, TacacsServer> _tacacsServers;
  private @Nullable String _tacacsSourceInterface;
  private @Nonnull Map<Integer, Track> _tracks;
  private @Nullable String _version;
  private final @Nonnull Map<Integer, Vlan> _vlans;
  private final @Nonnull Map<String, Vrf> _vrfs;

  public CiscoNxosConfiguration() {
    _bgpGlobalConfiguration = new BgpGlobalConfiguration();
    _dnsSourceInterfaces = new ArrayList<>();
    _eigrpProcesses = new HashMap<>();
    _interfaces = new HashMap<>();
    _ipAccessLists = new HashMap<>();
    _ipAsPathAccessLists = new HashMap<>();
    _ipCommunityLists = new HashMap<>();
    _ipPrefixLists = new HashMap<>();
    _ipv6AccessLists = new HashMap<>();
    _ipv6PrefixLists = new HashMap<>();
    _isisProcesses = new HashMap<>();
    _loggingServers = new HashMap<>();
    _majorVersion = NxosMajorVersion.UNKNOWN;
    _ntpAuthenticationKeys = new HashMap<>();
    _ntpTrustedKeys = new HashSet<>();
    _ntpServers = new HashMap<>();
    _nves = new HashMap<>();
    _objectGroups = new HashMap<>();
    _ipv6ObjectGroups = new HashMap<>();
    _ospfProcesses = new HashMap<>();
    _platform = NexusPlatform.UNKNOWN;
    _reservedVlanRange = DEFAULT_RESERVED_VLAN_RANGE;
    _routeMaps = new HashMap<>();
    _snmpCommunities = new HashMap<>();
    _snmpServers = new HashMap<>();
    _tacacsServers = new HashMap<>();
    _tracks = new HashMap<>();
    _vlans = new HashMap<>();
    _vrfs = new HashMap<>();
    // Populate the default VRFs.
    Vrf def = getOrCreateVrf(DEFAULT_VRF_NAME);
    assert def.getId() == DEFAULT_VRF_ID;
    Vrf mgmt = getOrCreateVrf(MANAGEMENT_VRF_NAME);
    assert mgmt.getId() == MANAGEMENT_VRF_ID;
  }

  @Override
  public String canonicalizeInterfaceName(String ifaceName) {
    Matcher matcher = CISCO_NXOS_INTERFACE_PREFIXES_REGEX.matcher(ifaceName.toLowerCase());
    if (!matcher.find()) {
      throw new BatfishException("Invalid interface name: '" + ifaceName + "'");
    }
    String ifacePrefix = matcher.group();
    String canonicalPrefix = getCanonicalInterfaceNamePrefix(ifacePrefix);
    if (canonicalPrefix == null) {
      throw new BatfishException("Invalid interface name: '" + ifaceName + "'");
    }
    String suffix = ifaceName.substring(ifacePrefix.length());
    return canonicalPrefix + suffix;
  }

  private void convertBgp() {
    // Before we process any configuration, execute BGP inheritance.
    _bgpGlobalConfiguration.doInherit(_w);

    _bgpGlobalConfiguration
        .getVrfs()
        .forEach((vrfName, bgpVrfConfig) -> {
          convertBgpVrf(_c, _bgpGlobalConfiguration, bgpVrfConfig, vrfName);
        });
    /*
     * If the VRF has a layer 3 VNI defined (but does not appear under "router bgp" in config),
     * it will still participate in BGP route exchange.
     * So make a dummy BgpProcess in VI land to avoid crashes and setup proper RIBs for that VRF.
     */
    _vrfs.values().stream()
        .filter(vrf -> vrf.getVni() != null)
        .forEach(vrf -> {
          org.batfish.datamodel.Vrf viVrf = _c.getVrfs().get(vrf.getName());
          if (viVrf.getBgpProcess() == null) {
            // If the VI vrf has no BGP process, create a dummy one
            viVrf.setBgpProcess(
                bgpProcessBuilder()
                    .setRouterId(
                        inferRouterId(
                            viVrf.getName(),
                            _c.getAllInterfaces(viVrf.getName()),
                            _w,
                            "BGP process"))
                    .setRedistributionPolicy(initDenyAllBgpRedistributionPolicy(_c))
                    .build());
          }
        });
  }

  private @Nonnull org.batfish.datamodel.BgpProcess.Builder bgpProcessBuilder() {
    return BgpProcess.builder()
        .setEbgpAdminCost(DEFAULT_DISTANCE_EBGP)
        .setIbgpAdminCost(DEFAULT_DISTANCE_IBGP)
        .setLocalAdminCost(DEFAULT_DISTANCE_LOCAL_BGP)
        .setLocalOriginationTypeTieBreaker(PREFER_NETWORK)
        .setNetworkNextHopIpTieBreaker(LOWEST_NEXT_HOP_IP)
        .setRedistributeNextHopIpTieBreaker(HIGHEST_NEXT_HOP_IP);
  }

  private void convertBgpVrf(
      Configuration c,
      BgpGlobalConfiguration nxBgpGlobal,
      BgpVrfConfiguration nxBgpVrf,
      String vrfName) {
    org.batfish.datamodel.Vrf v = c.getVrfs().get(vrfName);
    if (v == null) {
      // Do nothing, but rely on the VRF having an undefined reference warning.
      return;
    }

    // Admin distances are per-AF on NX-OS. Use the v4 unicast values for now.
    Optional<BgpVrfIpv4AddressFamilyConfiguration> ipv4u =
        Optional.ofNullable(nxBgpVrf.getIpv4UnicastAddressFamily());
    int ebgpAdmin =
        ipv4u
            .map(BgpVrfIpAddressFamilyConfiguration::getDistanceEbgp)
            .orElse(DEFAULT_DISTANCE_EBGP);
    int ibgpAdmin =
        ipv4u
            .map(BgpVrfIpAddressFamilyConfiguration::getDistanceIbgp)
            .orElse(DEFAULT_DISTANCE_IBGP);
    int localAdmin =
        ipv4u
            .map(BgpVrfIpAddressFamilyConfiguration::getDistanceLocal)
            .orElse(DEFAULT_DISTANCE_LOCAL_BGP);
    boolean clientToClientReflection =
        ipv4u.map(BgpVrfIpAddressFamilyConfiguration::getClientToClientReflection).orElse(true);
    org.batfish.datamodel.BgpProcess newBgpProcess =
        bgpProcessBuilder()
            .setRouterId(Conversions.getBgpRouterId(nxBgpVrf, _c, v, _w))
            .setEbgpAdminCost(ebgpAdmin)
            .setIbgpAdminCost(ibgpAdmin)
            .setLocalAdminCost(localAdmin)
            .setClientToClientReflection(clientToClientReflection)
            .build();
    Long confederationId = nxBgpVrf.getConfederationIdentifier();
    if (confederationId != null) {
      // The members are the confederation peers and this router's own member AS.
      long localAs = firstNonNull(nxBgpVrf.getLocalAs(), _bgpGlobalConfiguration.getLocalAs());
      newBgpProcess.setConfederation(
          new BgpConfederation(
              confederationId,
              firstNonNull(nxBgpVrf.getConfederationPeers(), LongSpace.EMPTY)
                  .union(LongSpace.of(localAs))));
    }
    newBgpProcess.setClusterListAsIbgpCost(true);
    if (firstNonNull(nxBgpVrf.getBestpathAlwaysCompareMed(), false)) {
      newBgpProcess.setMedComparisonScope(MedComparisonScope.ALWAYS);
    } else if (firstNonNull(nxBgpVrf.getBestpathMedConfed(), false)) {
      newBgpProcess.setMedComparisonScope(MedComparisonScope.NEIGHBOR_AS_OR_CONFEDERATION);
    } else {
      newBgpProcess.setMedComparisonScope(MedComparisonScope.NEIGHBOR_AS);
    }
    if (firstNonNull(nxBgpVrf.getBestpathCompareRouterId(), false)) {
      newBgpProcess.setTieBreaker(BgpTieBreaker.ROUTER_ID);
    }

    // From NX-OS docs for `bestpath as-path multipath-relax`
    //  Allows load sharing across providers with different (but equal-length) autonomous system
    //  paths. Without this option, the AS paths must be identical for load sharing.
    newBgpProcess.setMultipathEquivalentAsPathMatchMode(
        firstNonNull(nxBgpVrf.getBestpathAsPathMultipathRelax(), false) ? PATH_LENGTH : EXACT_PATH);

    // Process vrf-level address family configuration, such as export policy.
    BgpVrfIpv4AddressFamilyConfiguration ipv4af = nxBgpVrf.getIpv4UnicastAddressFamily();
    if (ipv4af != null) {
      // Batfish seems to only track the IPv4 properties for multipath ebgp/ibgp.
      newBgpProcess.setMultipathEbgp(ipv4af.getMaximumPathsEbgp() > 1);
      newBgpProcess.setMultipathIbgp(ipv4af.getMaximumPathsIbgp() > 1);

      // nexthop route-map
      String nhRouteMap = ipv4af.getNexthopRouteMap();
      if (nhRouteMap != null && _routeMaps.containsKey(nhRouteMap)) {
        // Fail open for undefined reference (we warn elsewhere)
        // TODO: verify behavior for undefined nexthop route-map
        newBgpProcess.setNextHopIpResolverRestrictionPolicy(nhRouteMap);
      }
    }

    // Generate aggregate routes.
    if (ipv4af != null) {
      ipv4af.getAggregateNetworks().entrySet().stream()
          .map(aggregateByPrefixEntry ->
              toBgpAggregate(
                  aggregateByPrefixEntry.getKey(),
                  nxBgpGlobal,
                  nxBgpVrf,
                  aggregateByPrefixEntry.getValue(),
                  c,
                  _w))
          .forEach(newBgpProcess::addAggregate);
    }

    /*
     * Create common BGP export policy. This policy's only function is to prevent export of
     * suppressed routes (contributors to summary-only aggregates).
     */
    RoutingPolicy.Builder bgpCommonExportPolicy =
        RoutingPolicy.builder()
            .setOwner(c)
            .setName(Names.generatedBgpCommonExportPolicyName(vrfName));

    // If there are any ipv4 summary only networks, do not export the more specific routes.
    if (ipv4af != null) {
      Stream<Prefix> summaryOnlyNetworks =
          ipv4af.getAggregateNetworks().entrySet().stream()
              .filter(e -> e.getValue().getSummaryOnly())
              .map(Entry::getKey);
      If suppressLonger = suppressSummarizedPrefixes(c, vrfName, summaryOnlyNetworks);
      if (suppressLonger != null) {
        bgpCommonExportPolicy.addStatement(suppressLonger);
      }
    }

    // Finalize common export policy
    bgpCommonExportPolicy.addStatement(Statements.ReturnTrue.toStaticStatement()).build();

    // Create BGP redistribution policies to import main RIB routes into BGP RIB
    processBgpNetworkStatements(c, nxBgpVrf, vrfName, newBgpProcess);
    processBgpRedistributeStatements(c, nxBgpVrf, vrfName, newBgpProcess);

    // Find NVE source address for EVPN routes originated on this device.
    // TODO Support devices multiple NVEs for this context.
    Ip nveIp =
        _nves.values().stream()
            .map(nve ->
                Optional.ofNullable(nve.getSourceInterface())
                    .map(c.getAllInterfaces()::get)
                    .map(org.batfish.datamodel.Interface::getConcreteAddress)
                    .map(ConcreteInterfaceAddress::getIp))
            .filter(Optional::isPresent)
            .map(Optional::get)
            .findFirst()
            .orElse(null);

    // Process active neighbors first.
    Map<Ip, BgpActivePeerConfig> activeNeighbors =
        Conversions.getNeighbors(c, this, v, newBgpProcess, nxBgpGlobal, nxBgpVrf, nveIp, _w);
    newBgpProcess.setNeighbors(ImmutableSortedMap.copyOf(activeNeighbors));

    // Process passive neighbors next
    Map<Prefix, BgpPassivePeerConfig> passiveNeighbors =
        Conversions.getPassiveNeighbors(
            c, this, v, newBgpProcess, nxBgpGlobal, nxBgpVrf, nveIp, _w);
    newBgpProcess.setPassiveNeighbors(ImmutableSortedMap.copyOf(passiveNeighbors));

    v.setBgpProcess(newBgpProcess);
  }

  /**
   * Process BGP {@code network} statements. If there are no ipv4 nor ipv6 network statements, does
   * nothing. Otherwise, creates and attaches independent network policy to process.
   */
  private void processBgpNetworkStatements(
      Configuration c, BgpVrfConfiguration nxBgpVrf, String vrfName, BgpProcess newBgpProcess) {
    BgpVrfIpv4AddressFamilyConfiguration ipv4af = nxBgpVrf.getIpv4UnicastAddressFamily();
    BgpVrfIpv6AddressFamilyConfiguration ipv6af = nxBgpVrf.getIpv6UnicastAddressFamily();
    if ((ipv4af == null || ipv4af.getNetworks().isEmpty())
        && (ipv6af == null || ipv6af.getNetworks().isEmpty())) {
      return;
    }
    // policy for 'network' statements
    String networkPolicyName = generatedBgpIndependentNetworkPolicyName(vrfName);
    RoutingPolicy.Builder networkPolicy =
        RoutingPolicy.builder().setOwner(c).setName(networkPolicyName);

    // For NX-OS, next-hop is cleared on routes redistributed into BGP (though it may be rewritten
    // later in the policy).
    networkPolicy.addStatement(new SetNextHop(DiscardNextHop.INSTANCE));
    // For NX-OS, local routes have a default weight of 32768.
    networkPolicy.addStatement(new SetWeight(new LiteralInt(BGP_LOCAL_WEIGHT)));

    if (ipv4af != null) {
      Multimap<Optional<String>, Prefix> networksByRouteMap =
          ipv4af.getNetworks().stream()
              .collect(
                  Multimaps.toMultimap(
                      n -> Optional.ofNullable(n.getRouteMap()),
                      BgpVrfIpv4AddressFamilyConfiguration.Network::getNetwork,
                      LinkedListMultimap::create));
      networksByRouteMap
          .asMap()
          .forEach((maybeMap, prefixes) -> {
            PrefixSpace exportSpace = new PrefixSpace();
            prefixes.forEach(exportSpace::addPrefix);
            @Nullable String routeMap = maybeMap.orElse(null);
            List<BooleanExpr> exportNetworkConditions =
                ImmutableList.of(
                    new MatchPrefixSet(
                        DestinationNetwork.instance(), new ExplicitPrefixSet(exportSpace)),
                    new Not(
                        new MatchProtocol(
                            RoutingProtocol.BGP, RoutingProtocol.IBGP, RoutingProtocol.AGGREGATE)),
                    routeMap != null && _routeMaps.containsKey(routeMap)
                        ? new CallExpr(routeMap)
                        : BooleanExprs.TRUE);
            newBgpProcess.addToOriginationSpace(exportSpace);
            networkPolicy.addStatement(
                new If(
                    new Conjunction(exportNetworkConditions),
                    ImmutableList.of(
                        new SetOrigin(new LiteralOrigin(OriginType.IGP, null)),
                        Statements.ExitAccept.toStaticStatement())));
          });
    }

    // Finalize 'network' policy and attach to process
    networkPolicy.addStatement(Statements.ExitReject.toStaticStatement()).build();
    newBgpProcess.setIndependentNetworkPolicy(networkPolicyName);
  }

  /**
   * Process BGP {@code redistribute} statements. Creates and attaches redistribution policy to
   * process.
   */
  private void processBgpRedistributeStatements(
      Configuration c, BgpVrfConfiguration nxBgpVrf, String vrfName, BgpProcess newBgpProcess) {
    // policy for 'redistribute' statements
    String redistPolicyName = generatedBgpRedistributionPolicyName(vrfName);
    RoutingPolicy.Builder redistributionPolicy =
        RoutingPolicy.builder().setOwner(c).setName(redistPolicyName);

    // For NX-OS, next-hop is cleared on routes redistributed into BGP (though it may be rewritten
    // later in the policy).
    redistributionPolicy.addStatement(new SetNextHop(DiscardNextHop.INSTANCE));
    // For NX-OS, local routes have a default weight of 32768.
    redistributionPolicy.addStatement(new SetWeight(new LiteralInt(BGP_LOCAL_WEIGHT)));

    BgpVrfIpv4AddressFamilyConfiguration ipv4af = nxBgpVrf.getIpv4UnicastAddressFamily();

    // Only redistribute default route if `default-information originate` is set.
    @Nullable
    BooleanExpr redistributeDefaultRoute =
        ipv4af == null || !ipv4af.getDefaultInformationOriginate()
            ? Conversions.NOT_DEFAULT_ROUTE
            : null;

    // Export RIP routes that should be redistributed.
    List<RedistributionPolicy> ripPolicies =
        ipv4af == null
            ? ImmutableList.of()
            : ipv4af.getRedistributionPolicies(NxosRoutingProtocol.RIP);
    for (RedistributionPolicy ripPolicy : ripPolicies) {
      /* TODO: how do we match on source tag (aka RIP process id)? */
      String routeMap = ripPolicy.getRouteMap();
      List<BooleanExpr> conditions =
          Stream.of(
                  new MatchProtocol(RoutingProtocol.RIP),
                  redistributeDefaultRoute,
                  redistributionRouteMapCondition(routeMap))
              .filter(Objects::nonNull)
              .collect(ImmutableList.toImmutableList());
      BooleanExpr rip = new Conjunction(conditions);
      rip.setComment("Redistribute RIP routes into BGP");
      redistributionPolicy.addStatement(
          new If(rip, ImmutableList.of(Statements.ExitAccept.toStaticStatement())));
    }

    // Export static routes that should be redistributed.
    RedistributionPolicy staticPolicy =
        ipv4af == null ? null : ipv4af.getRedistributionPolicy(RoutingProtocolInstance.staticc());
    if (staticPolicy != null) {
      String routeMap = staticPolicy.getRouteMap();
      List<BooleanExpr> conditions =
          Stream.of(
                  new MatchProtocol(RoutingProtocol.STATIC),
                  redistributeDefaultRoute,
                  redistributionRouteMapCondition(routeMap))
              .filter(Objects::nonNull)
              .collect(ImmutableList.toImmutableList());
      BooleanExpr staticRedist = new Conjunction(conditions);
      staticRedist.setComment("Redistribute static routes into BGP");
      redistributionPolicy.addStatement(
          new If(staticRedist, ImmutableList.of(Statements.ExitAccept.toStaticStatement())));
    }

    // Export connected routes that should be redistributed.
    RedistributionPolicy connectedPolicy =
        ipv4af == null ? null : ipv4af.getRedistributionPolicy(RoutingProtocolInstance.direct());
    if (connectedPolicy != null) {
      String routeMap = connectedPolicy.getRouteMap();
      List<BooleanExpr> conditions =
          Stream.of(
                  new MatchProtocol(RoutingProtocol.CONNECTED),
                  redistributeDefaultRoute,
                  redistributionRouteMapCondition(routeMap))
              .filter(Objects::nonNull)
              .collect(ImmutableList.toImmutableList());
      BooleanExpr connected = new Conjunction(conditions);
      connected.setComment("Redistribute connected routes into BGP");
      redistributionPolicy.addStatement(
          new If(connected, ImmutableList.of(Statements.ExitAccept.toStaticStatement())));
    }

    // Export OSPF routes that should be redistributed.
    List<RedistributionPolicy> ospfPolicies =
        ipv4af == null
            ? ImmutableList.of()
            : ipv4af.getRedistributionPolicies(NxosRoutingProtocol.OSPF);
    for (RedistributionPolicy ospfPolicy : ospfPolicies) {
      /* TODO: how do we match on source tag (aka OSPF process tag)? */
      String routeMap = ospfPolicy.getRouteMap();
      List<BooleanExpr> conditions =
          Stream.of(
                  new MatchProtocol(
                      RoutingProtocol.OSPF,
                      RoutingProtocol.OSPF_IA,
                      RoutingProtocol.OSPF_E1,
                      RoutingProtocol.OSPF_E2),
                  redistributeDefaultRoute,
                  redistributionRouteMapCondition(routeMap))
              .filter(Objects::nonNull)
              .collect(ImmutableList.toImmutableList());
      BooleanExpr ospf = new Conjunction(conditions);
      ospf.setComment("Redistribute OSPF routes into BGP");
      redistributionPolicy.addStatement(
          new If(ospf, ImmutableList.of(Statements.ExitAccept.toStaticStatement())));
    }

    // Export EIGRP routes that should be redistributed.
    List<RedistributionPolicy> eigrpPolicies =
        ipv4af == null
            ? ImmutableList.of()
            : ipv4af.getRedistributionPolicies(NxosRoutingProtocol.EIGRP);
    for (RedistributionPolicy eigrpPolicy : eigrpPolicies) {
      /* TODO: how do we match on source tag (aka EIGRP process tag)? */
      String routeMap = eigrpPolicy.getRouteMap();
      List<BooleanExpr> conditions =
          Stream.of(
                  new MatchProtocol(RoutingProtocol.EIGRP, RoutingProtocol.EIGRP_EX),
                  redistributeDefaultRoute,
                  redistributionRouteMapCondition(routeMap))
              .filter(Objects::nonNull)
              .collect(ImmutableList.toImmutableList());
      BooleanExpr eigrp = new Conjunction(conditions);
      eigrp.setComment("Redistribute EIGRP routes into BGP");
      redistributionPolicy.addStatement(
          new If(eigrp, ImmutableList.of(Statements.ExitAccept.toStaticStatement())));
    }

    // Finalize 'redistribute' policy and attach to process
    redistributionPolicy.addStatement(Statements.ExitReject.toStaticStatement()).build();
    newBgpProcess.setRedistributionPolicy(redistPolicyName);
  }

  /**
   * Returns the condition a route must meet to be redistributed into BGP through the given
   * route-map. NX-OS redistributes nothing through an undefined route-map.
   */
  private @Nonnull BooleanExpr redistributionRouteMapCondition(String routeMap) {
    return _routeMaps.containsKey(routeMap) ? new CallExpr(routeMap) : BooleanExprs.FALSE;
  }

  private static @Nullable ConcreteInterfaceAddress findFirstConcreteAddress(Interface iface) {
    return Stream.concat(
            iface.getAddress() != null ? Stream.of(iface.getAddress()) : Stream.of(),
            iface.getSecondaryAddresses().stream())
        .map(InterfaceAddressWithAttributes::getAddress)
        .filter(ConcreteInterfaceAddress.class::isInstance)
        .map(ConcreteInterfaceAddress.class::cast)
        .findFirst()
        .orElse(null);
  }

  private static void convertHsrp(
      InterfaceHsrp hsrp,
      org.batfish.datamodel.Interface.Builder newIfaceBuilder,
      Set<Integer> trackMethodIds,
      @Nullable ConcreteInterfaceAddress sourceAddress) {
    Optional.ofNullable(hsrp.getVersion())
        .map(Object::toString)
        .ifPresent(newIfaceBuilder::setHsrpVersion);
    newIfaceBuilder.setHsrpGroups(
        hsrp.getIpv4Groups().entrySet().stream()
            .collect(
                ImmutableMap.toImmutableMap(
                    Entry::getKey,
                    hsrpGroupEntry ->
                        toHsrpGroup(hsrpGroupEntry.getValue(), trackMethodIds, sourceAddress))));
  }

  private void convertDomainName() {
    _c.setDomainName(_ipDomainName);
  }

  private void convertEigrp() {
    getEigrpProcesses().forEach(this::convertEigrpProcess);
  }

  /** Convert IS-IS processes. A VRF's IS-IS is modeled only if it specifies a {@code net}. */
  private void convertIsis() {
    _isisProcesses.values().forEach(this::convertIsisProcess);
  }

  private void convertIsisProcess(IsisProcess proc) {
    proc.getVrfs()
        .forEach((vrfName, vrfConfig) -> convertIsisVrf(proc.getTag(), vrfName, vrfConfig));
  }

  private void convertIsisVrf(String procTag, String vrfName, IsisVrfConfiguration vrfConfig) {
    org.batfish.datamodel.Vrf vrf = _c.getVrfs().get(vrfName);
    if (vrf == null) {
      return;
    }
    if (vrfConfig.getNetAddress() == null) {
      _w.redFlagf(
          "Cannot create IS-IS process %s in vrf %s without specifying a net address",
          procTag, vrfName);
      return;
    }
    org.batfish.datamodel.isis.IsisProcess.Builder newProcess =
        org.batfish.datamodel.isis.IsisProcess.builder().setNetAddress(vrfConfig.getNetAddress());
    IsisLevelSettings levelSettings = IsisLevelSettings.builder().build();
    switch (vrfConfig.getLevel()) {
      case LEVEL_1 -> newProcess.setLevel1(levelSettings);
      case LEVEL_2 -> newProcess.setLevel2(levelSettings);
      case LEVEL_1_2 -> {
        newProcess.setLevel1(levelSettings);
        newProcess.setLevel2(levelSettings);
      }
    }
    vrf.setIsisProcess(newProcess.build());
  }

  private void convertEigrpProcess(String procName, EigrpProcessConfiguration processConfig) {
    processConfig
        .getVrfs()
        .forEach((vrfName, vrfConfig) -> {
          convertEigrpProcessVrf(procName, processConfig, vrfName, vrfConfig);
        });
  }

  /** Returns the ASN for the given EIGRP process, or an empty Optional if there is none. */
  private Optional<Integer> getEigrpAsn(@Nullable String procName, @Nullable String vrfName) {
    if (procName == null) {
      // The process must be configured.
      return Optional.empty();
    }
    EigrpProcessConfiguration proc = _eigrpProcesses.get(procName);
    if (proc == null) {
      // The configured process does not exist.
      return Optional.empty();
    }
    return getEigrpAsn(proc, vrfName);
  }

  /** Returns the ASN for the given EIGRP process, or an empty Optional if there is none. */
  private Optional<Integer> getEigrpAsn(EigrpProcessConfiguration proc, @Nullable String vrfName) {
    if (vrfName == null) {
      // The VRF must be configured in the process for this to matter.
      return Optional.empty();
    }
    EigrpVrfConfiguration vrf = proc.getVrf(vrfName);
    if (vrf == null) {
      // The VRF is not configured in the process.
      return Optional.empty();
    }
    return getEigrpAsn(proc, vrf);
  }

  /** Returns the ASN for the given EIGRP process, or an empty Optional if there is none. */
  private Optional<Integer> getEigrpAsn(EigrpProcessConfiguration proc, EigrpVrfConfiguration vrf) {
    if (vrf.getAsn() != null) {
      // VRF ASN overrides process.
      return Optional.of(vrf.getAsn());
    }
    return Optional.ofNullable(proc.getAsn());
  }

  private void convertEigrpProcessVrf(
      String procName,
      EigrpProcessConfiguration processConfig,
      String vrfName,
      EigrpVrfConfiguration vrfConfig) {
    Integer asn = getEigrpAsn(processConfig, vrfConfig).orElse(null);
    if (asn == null) {
      _w.redFlagf(
          "Must configure the EIGRP autonomous-system number for vrf %s in process %s",
          vrfName, procName);
      return;
    }
    org.batfish.datamodel.Vrf v = _c.getVrfs().get(vrfName);
    if (v == null) {
      // Already warned on undefined reference
      _w.redFlagf(
          "Ignoring EIGRP configuration for non-existent vrf %s in process %s", vrfName, procName);
      return;
    }
    if (v.getEigrpProcesses().containsKey(Long.valueOf(asn))) {
      // TODO: figure out what this does and handle it.
      _w.redFlagf(
          "VRF %s already has an EIGRP process for autonomous-system number %s. Skipping %s",
          vrfName, asn, procName);
      return;
    }
    Ip routerId = vrfConfig.getRouterId();
    if (routerId == null) {
      routerId =
          inferRouterId(
              v.getName(), _c.getAllInterfaces(v.getName()), _w, "EIGRP process " + procName);
    }
    EigrpProcess.Builder proc =
        EigrpProcess.builder()
            .setAsNumber(asn)
            .setInternalAdminCost(
                firstNonNull(
                    vrfConfig.getDistanceInternal(),
                    EigrpProcessConfiguration.DEFAULT_DISTANCE_INTERNAL))
            .setExternalAdminCost(
                firstNonNull(
                    vrfConfig.getDistanceExternal(),
                    EigrpProcessConfiguration.DEFAULT_DISTANCE_EXTERNAL))
            .setRouterId(routerId)
            .setMetricVersion(EigrpMetricVersion.V2);
    proc.setMode(EigrpProcessMode.CLASSIC);
    String redistPolicyName = eigrpRedistributionPolicyName(vrfName, asn);
    if (createEigrpRedistributionPolicy(vrfConfig, vrfName, redistPolicyName)) {
      proc.setRedistributionPolicy(redistPolicyName);
    }
    v.addEigrpProcess(proc.build());
  }

  /**
   * Creates an EIGRP redistribution policy for the given {@link EigrpVrfConfiguration} with the
   * given {@code policyName}. Doesn't create a policy if the VRF has no redistribution.
   *
   * @return {@code true} if a policy was created
   */
  private boolean createEigrpRedistributionPolicy(
      EigrpVrfConfiguration vrfConfig, String vrfName, String policyName) {
    Set<NxosRoutingProtocol> supportedProtocols =
        ImmutableSet.of(
            NxosRoutingProtocol.BGP,
            NxosRoutingProtocol.EIGRP,
            NxosRoutingProtocol.OSPF,
            NxosRoutingProtocol.DIRECT,
            NxosRoutingProtocol.STATIC);
    List<RedistributionPolicy> redistPolicies =
        Stream.of(vrfConfig.getV4AddressFamily(), vrfConfig.getVrfIpv4AddressFamily())
            .filter(Objects::nonNull)
            .flatMap(eigrpAf -> eigrpAf.getRedistributionPolicies().stream())
            .filter(redistPolicy -> {
              if (supportedProtocols.contains(redistPolicy.getInstance().getProtocol())) {
                return true;
              }
              _w.redFlagf(
                  "Redistribution from %s into EIGRP is not supported",
                  redistPolicy.getInstance().getProtocol());
              return false;
            })
            .collect(ImmutableList.toImmutableList());
    if (redistPolicies.isEmpty()) {
      return false;
    }
    ImmutableList.Builder<Statement> statements = ImmutableList.builder();
    // Set metric to default value for redistributed route. May be overwritten in called route-maps.
    EigrpMetricValues defaultMetric =
        Stream.of(vrfConfig.getV4AddressFamily(), vrfConfig.getVrfIpv4AddressFamily())
            .filter(Objects::nonNull)
            .map(EigrpVrfIpAddressFamilyConfiguration::getDefaultMetric)
            .filter(Objects::nonNull)
            .map(org.batfish.vendor.cisco_nxos.representation.EigrpMetric::toEigrpMetricValues)
            .findFirst()
            .orElseGet(
                // Default bandwidth and delay found here, and resulting metric verified in GNS3:
                // https://www.cisco.com/c/m/en_us/techdoc/dc/reference/cli/nxos/commands/eigrp/default-metric-eigrp.html
                () -> EigrpMetricValues.builder().setBandwidth(100000).setDelay(1E9).build());
    redistPolicies.stream()
        .filter(policy -> getRouteMaps().containsKey(policy.getRouteMap()))
        .map(policy -> {
          switch (policy.getInstance().getProtocol()) {
            // If adding support for a new protocol, also add it to supportedProtocols above
            case BGP:
              assert policy.getInstance().getTag() != null;
              long asn = Long.parseLong(policy.getInstance().getTag());
              if (_bgpGlobalConfiguration.getLocalAs() != asn) {
                // NXOS won't let you configure multiple BGP processes, but it will let you
                // "redistribute bgp 1" in EIGRP even if there is no BGP process with ASN 1.
                return null;
              }
              BooleanExpr matchBgp = new MatchProtocol(RoutingProtocol.BGP, RoutingProtocol.IBGP);
              return new If(
                  matchBgp,
                  ImmutableList.of(
                      bgpRedistributionTag(policy),
                      new SetEigrpMetric(new LiteralEigrpMetric(defaultMetric)),
                      call(policy.getRouteMap())));
            case EIGRP:
              assert policy.getInstance().getTag() != null;
              Optional<Integer> eigrpAsn = getEigrpAsn(policy.getInstance().getTag(), vrfName);
              if (!eigrpAsn.isPresent()) {
                // There is either no EIGRP process with the given tag, this VRF is not
                // configured in that process, or there is no ASN configured for it.
                return null;
              }
              MatchProtocol matchEigrp =
                  new MatchProtocol(RoutingProtocol.EIGRP, RoutingProtocol.EIGRP_EX);
              String mapName = policy.getRouteMap();
              List<BooleanExpr> matchConjuncts =
                  Stream.of(
                          new MatchProcessAsn(eigrpAsn.get()),
                          matchEigrp,
                          new Not(matchDefaultRoute()),
                          new CallExpr(mapName))
                      .filter(Objects::nonNull)
                      .collect(ImmutableList.toImmutableList());
              Conjunction redistExpr = new Conjunction(matchConjuncts);
              return new If(
                  redistExpr, ImmutableList.of(Statements.ExitAccept.toStaticStatement()));
            case OSPF:
              DefaultVrfOspfProcess ospfProc = _ospfProcesses.get(policy.getInstance().getTag());
              if (ospfProc == null
                  || (!vrfName.equals(DEFAULT_VRF_NAME)
                      && !ospfProc.getVrfs().containsKey(vrfName))) {
                // There is either no OSPF process with the given tag, or this VRF is not
                // configured in that process.
                return null;
              }
              return new If(
                  new MatchProtocol(
                      RoutingProtocol.OSPF,
                      RoutingProtocol.OSPF_IA,
                      RoutingProtocol.OSPF_E1,
                      RoutingProtocol.OSPF_E2),
                  ImmutableList.of(
                      new SetEigrpMetric(new LiteralEigrpMetric(defaultMetric)),
                      call(policy.getRouteMap())));
            case DIRECT:
              return new If(
                  new MatchProtocol(RoutingProtocol.CONNECTED),
                  ImmutableList.of(
                      new SetEigrpMetric(new LiteralEigrpMetric(defaultMetric)),
                      call(policy.getRouteMap())));
            case STATIC:
              return new If(
                  new MatchProtocol(RoutingProtocol.STATIC),
                  ImmutableList.of(
                      new SetEigrpMetric(new LiteralEigrpMetric(defaultMetric)),
                      call(policy.getRouteMap())));
            default:
              return null;
          }
        })
        .filter(Objects::nonNull)
        .forEach(statements::add);
    RoutingPolicy.builder()
        .setName(policyName)
        .setOwner(_c)
        .setStatements(statements.build())
        .build();
    return true;
  }

  /** Whether spanning tree runs the interface as an edge port (portfast). */
  private boolean isSpanningTreeEdgePort(
      @Nullable SpanningTreePortType portType, SwitchportMode switchportMode) {
    if (switchportMode == SwitchportMode.NONE) {
      return false;
    }
    if (portType == null) {
      return _spanningTreePortTypeEdgeDefault && switchportMode == SwitchportMode.ACCESS;
    }
    return switch (portType) {
      // Without "trunk", NX-OS does not apply the edge type to a trunking port.
      case EDGE -> switchportMode != SwitchportMode.TRUNK;
      case EDGE_TRUNK -> true;
      case NETWORK, NORMAL -> false;
    };
  }

  private void convertInterface(Interface iface) {
    String ifaceName = iface.getName();
    org.batfish.datamodel.Interface newIface = toInterface(iface);
    _c.getAllInterfaces().put(ifaceName, newIface);
  }

  private void convertInterfaces() {
    _portChannelMembers = HashMultimap.create();
    // non-port channels
    _interfaces.values().stream()
        .filter(iface -> iface.getType() != CiscoNxosInterfaceType.PORT_CHANNEL)
        .forEach(this::convertInterface);
    // port channels
    _interfaces.values().stream()
        .filter(iface -> iface.getType() == CiscoNxosInterfaceType.PORT_CHANNEL)
        .forEach(this::convertInterface);
  }

  private void convertObjectGroups() {
    _objectGroups
        .values()
        .forEach(objectGroup ->
            objectGroup.accept(
                new ObjectGroupVisitor<Void>() {
                  @Override
                  public Void visitObjectGroupIpAddress(ObjectGroupIpAddress objectGroupIpAddress) {
                    _c.getIpSpaces()
                        .put(objectGroupIpAddress.getName(), toIpSpace(objectGroupIpAddress));
                    return null;
                  }

                  @Override
                  public Void visitObjectGroupIpPort(ObjectGroupIpPort objectGroupIpPort) {
                    // TODO: how do we convert these, if at all?
                    return null;
                  }
                }));
  }

  private @Nonnull IpSpace toIpSpace(ObjectGroupIpAddress objectGroupIpAddress) {
    return AclIpSpace.permitting(
            objectGroupIpAddress.getLines().values().stream()
                .map(ObjectGroupIpAddressLine::getIpWildcard)
                .map(IpWildcard::toIpSpace))
        .build();
  }

  private void convertIpAccessLists() {
    _ipAccessLists.forEach(
        (name, ipAccessList) -> _c.getIpAccessLists().put(name, toIpAccessList(ipAccessList)));
  }

  private void convertIpAsPathAccessLists() {
    _ipAsPathAccessLists.forEach((name, ipAsPathAccessList) ->
        _c.getAsPathAccessLists().put(name, toAsPathAccessList(ipAsPathAccessList)));
  }

  private void convertIpCommunityLists() {
    // create CommunitySetMatchExpr for route-map match community
    _ipCommunityLists.forEach((name, list) ->
        _c.getCommunitySetMatchExprs()
            .put(
                name,
                list.accept(
                    new IpCommunityListVisitor<CommunitySetMatchExpr>() {
                      @Override
                      public CommunitySetMatchExpr visitIpCommunityListExpanded(
                          IpCommunityListExpanded ipCommunityListExpanded) {
                        return toCommunitySetMatchExpr(ipCommunityListExpanded);
                      }

                      @Override
                      public CommunitySetMatchExpr visitIpCommunityListStandard(
                          IpCommunityListStandard ipCommunityListStandard) {
                        return toCommunitySetMatchExpr(ipCommunityListStandard);
                      }
                    })));

    // create CommunityMatchExpr for route-map set comm-list delete
    _ipCommunityLists.forEach((name, list) ->
        _c.getCommunityMatchExprs()
            .put(
                name,
                list.accept(
                    new IpCommunityListVisitor<CommunityMatchExpr>() {
                      @Override
                      public CommunityMatchExpr visitIpCommunityListExpanded(
                          IpCommunityListExpanded ipCommunityListExpanded) {
                        return toCommunityMatchExpr(ipCommunityListExpanded);
                      }

                      @Override
                      public CommunityMatchExpr visitIpCommunityListStandard(
                          IpCommunityListStandard ipCommunityListStandard) {
                        return toCommunityMatchExpr(ipCommunityListStandard);
                      }
                    })));
  }

  private static CommunitySetMatchExpr toCommunitySetMatchExpr(
      IpCommunityListExpanded ipCommunityListExpanded) {
    return CommunitySetAcl.acl(
        ipCommunityListExpanded.getLines().values().stream()
            .map(CiscoNxosConfiguration::toCommunitySetAclLine)
            .collect(ImmutableList.toImmutableList()));
  }

  private static @Nonnull CommunitySetAclLine toCommunitySetAclLine(
      IpCommunityListExpandedLine line) {
    return new CommunitySetAclLine(line.getAction(), toMatchExpr(toJavaRegex(line.getRegex())));
  }

  private static CommunitySetMatchExpr toCommunitySetMatchExpr(
      IpCommunityListStandard ipCommunityListStandard) {
    return CommunitySetAcl.acl(
        ipCommunityListStandard.getLines().values().stream()
            .map(CiscoNxosConfiguration::toCommunitySetAclLine)
            .collect(ImmutableList.toImmutableList()));
  }

  private static @Nonnull CommunitySetAclLine toCommunitySetAclLine(
      IpCommunityListStandardLine line) {
    return new CommunitySetAclLine(
        line.getAction(),
        CommunitySetMatchAll.matchAll(
            line.getCommunities().stream()
                .map(community -> new HasCommunity(new CommunityIs(community)))
                .collect(ImmutableSet.toImmutableSet())));
  }

  private static @Nonnull CommunityMatchExpr toCommunityMatchExpr(
      IpCommunityListExpanded ipCommunityListExpanded) {
    return CommunityAcl.acl(
        ipCommunityListExpanded.getLines().values().stream()
            .map(CiscoNxosConfiguration::toCommunityAclLine)
            .collect(ImmutableList.toImmutableList()));
  }

  private static @Nonnull CommunityAclLine toCommunityAclLine(IpCommunityListExpandedLine line) {
    return new CommunityAclLine(
        line.getAction(),
        new CommunityMatchRegex(ColonSeparatedRendering.instance(), toJavaRegex(line.getRegex())));
  }

  private static @Nonnull CommunityMatchExpr toCommunityMatchExpr(
      IpCommunityListStandard ipCommunityListStandard) {
    Set<Community> whitelist = new HashSet<>();
    Set<Community> blacklist = new HashSet<>();
    for (IpCommunityListStandardLine line : ipCommunityListStandard.getLines().values()) {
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

  private void convertIpNameServers() {
    _c.setDnsServers(
        _vrfs.values().stream()
            .map(Vrf::getNameServers)
            .flatMap(Collection::stream)
            .map(NameServer::getName)
            .collect(ImmutableSortedSet.toImmutableSortedSet(Comparator.naturalOrder())));
  }

  private void convertTacacsServers() {
    _c.setTacacsServers(ImmutableSortedSet.copyOf(_tacacsServers.keySet()));
  }

  private void convertTacacsSourceInterface() {
    _c.setTacacsSourceInterface(_tacacsSourceInterface);
  }

  private void convertTracks() {
    Set<Integer> negatedTracks =
        _interfaces.values().stream()
            .flatMap(i ->
                i.getHsrp() != null ? i.getHsrp().getIpv4Groups().values().stream() : Stream.of())
            .flatMap(ig -> ig.getTracks().keySet().stream())
            .distinct()
            .filter(_tracks::containsKey)
            .collect(ImmutableSet.toImmutableSet());
    _tracks.forEach((num, track) -> {
      _c.getTrackingGroups().put(num.toString(), toTrackMethod(track, _w));
      if (negatedTracks.contains(num)) {
        _c.getTrackingGroups()
            .put(generatedNegatedTrackMethodId(num.toString()), negatedReference(num.toString()));
      }
    });
  }

  private void convertIpPrefixLists() {
    _ipPrefixLists.forEach((name, ipPrefixList) ->
        _c.getRouteFilterLists().put(name, toRouteFilterList(ipPrefixList, _filename)));
  }

  private void convertLoggingServers() {
    _c.setLoggingServers(ImmutableSortedSet.copyOf(_loggingServers.keySet()));
  }

  private void convertLoggingSourceInterface() {
    _c.setLoggingSourceInterface(_loggingSourceInterface);
  }

  private void convertNtpServers() {
    _c.setNtpServers(ImmutableSortedSet.copyOf(_ntpServers.keySet()));
  }

  private void convertNtpSourceInterface() {
    _c.setNtpSourceInterface(_ntpSourceInterface);
  }

  private void convertOspfProcesses() {
    _ospfProcesses
        .values()
        .forEach(proc -> {
          _c.getDefaultVrf().addOspfProcess(toOspfProcess(proc));
          proc.getVrfs()
              .forEach((vrfName, ospfVrf) -> {
                org.batfish.datamodel.Vrf vrf = _c.getVrfs().get(vrfName);
                if (vrf == null) {
                  return;
                }
                vrf.addOspfProcess(toOspfProcess(proc, ospfVrf, vrf));
              });
        });
  }

  private void convertRouteMaps() {
    _routeMaps.values().forEach(this::convertRouteMap);

    // Find which route maps are used for PBR
    _c.getAllInterfaces().values().stream()
        .map(org.batfish.datamodel.Interface::getPacketPolicyName)
        .filter(Objects::nonNull)
        .distinct()
        // Extract route map objects
        .map(_routeMaps::get)
        .filter(Objects::nonNull)
        // Convert PBR route maps to packet policies
        .map(this::toPacketPolicy)
        .forEach(packetPolicy -> _c.getPacketPolicies().put(packetPolicy.getName(), packetPolicy));
  }

  private org.batfish.datamodel.SnmpCommunity convertSnmpCommunity(SnmpCommunity c) {
    org.batfish.datamodel.SnmpCommunity ret =
        new org.batfish.datamodel.SnmpCommunity(c.getCommunity());
    // Compute the SNMP client IpSpace.

    // Prefer the v4 ACL over the generic ACL name.
    IpAccessList acl =
        Optional.ofNullable(c.getAclNameV4() != null ? c.getAclNameV4() : c.getAclName())
            .map(_ipAccessLists::get)
            .orElse(null);
    if (acl != null) {
      AclIpSpace.Builder permittedSpace = AclIpSpace.builder();
      for (IpAccessListLine line : acl.getLines().values()) {
        if (line instanceof RemarkIpAccessListLine) {
          continue;
        }
        assert line instanceof ActionIpAccessListLine;
        ActionIpAccessListLine l = (ActionIpAccessListLine) line;
        if (lineMatchesSnmp(l)) {
          permittedSpace.thenAction(l.getAction(), toIpSpace(l.getSrcAddressSpec()));
        }
      }
      ret.setClientIps(permittedSpace.build());
    }
    return ret;
  }

  private boolean lineMatchesSnmp(ActionIpAccessListLine line) {
    @Nullable IpProtocol protocol = line.getProtocol();
    if (protocol == null) {
      // this is an "any" ip protocol line. Matches UDP and cannot have l4 criteria.
      return true;
    } else if (protocol != UDP) {
      // this does not match UDP
      return false;
    }

    Layer4Options layer4Options = line.getL4Options();
    if (layer4Options == null) {
      // no l4 filtering
      return true;
    } else if (!(layer4Options instanceof UdpOptions)) {
      // should not happen, but :shrug:
      return false;
    }

    UdpOptions udpOptions = (UdpOptions) layer4Options;
    if (udpOptions.getDstPortSpec() == null) {
      return true;
    }

    final int snmpUdpPort = 161;
    return toPorts(udpOptions.getDstPortSpec())
        .map(ports -> ports.contains(snmpUdpPort))
        .orElse(false);
  }

  private void convertSnmp() {
    _c.setSnmpTrapServers(ImmutableSortedSet.copyOf(_snmpServers.keySet()));
    _c.setSnmpSourceInterface(_snmpSourceInterface);
    // NX-OS only stores communities at the device level. Use the default VRF for this.
    org.batfish.datamodel.SnmpServer viServer = new org.batfish.datamodel.SnmpServer();
    _c.getDefaultVrf().setSnmpServer(viServer);
    ImmutableSortedMap.Builder<String, org.batfish.datamodel.SnmpCommunity> viCommunities =
        ImmutableSortedMap.naturalOrder();
    for (SnmpCommunity c : _snmpCommunities.values()) {
      viCommunities.put(c.getCommunity(), convertSnmpCommunity(c));
    }
    viServer.setCommunities(viCommunities.build());
  }

  private void convertStaticRoutes() {
    _vrfs.values().forEach(this::convertStaticRoutes);
  }

  private void convertStaticRoutes(Vrf vrf) {
    _c.getVrfs()
        .get(vrf.getName())
        .setStaticRoutes(
            vrf.getStaticRoutes().values().stream()
                .map(this::toStaticRoute)
                .filter(Objects::nonNull)
                .collect(ImmutableSortedSet.toImmutableSortedSet(Comparator.naturalOrder())));
  }

  private void convertVrfs() {
    // Build static route resolution policy used by VRFs; prevents resolution w/ default-routes
    RoutingPolicy.builder()
        .setOwner(_c)
        .setName(RESOLUTION_POLICY_NAME)
        .setStatements(
            ImmutableList.of(
                new If(
                    matchDefaultRoute(),
                    ImmutableList.of(Statements.ReturnFalse.toStaticStatement()),
                    ImmutableList.of(Statements.ReturnTrue.toStaticStatement()))))
        .build();

    _vrfs.forEach((name, vrf) -> _c.getVrfs().put(name, toVrf(vrf)));
  }

  private void convertNves() {
    _nves
        .values()
        .forEach(nve -> nve.getMemberVnis().values().forEach(vni -> convertNveVni(nve, vni)));
  }

  private void convertNveVni(Nve nve, NveVni nveVni) {
    if (nve.isShutdown()) {
      return;
    }
    Integer vlan = getVlanForVni(nveVni.getVni());
    if (vlan == null) {
      // NX-OS requires all VNIs be associated with a VLAN
      return;
    }
    if (nveVni.isAssociateVrf()) {
      Vrf vsTenantVrfForL3Vni = getVrfForL3Vni(_vrfs, nveVni.getVni());
      if (vsTenantVrfForL3Vni == null || _c.getVrfs().get(vsTenantVrfForL3Vni.getName()) == null) {
        return;
      }
      // NX-OS requires all L3 VNI VLANs have an associated active IRB in the tenant VRF
      if (_c.getAllInterfaces().values().stream()
          .noneMatch(iface ->
              vlan.equals(iface.getVlan())
                  && iface.getActive()
                  && iface.getVrfName().equals(vsTenantVrfForL3Vni.getName()))) {
        return;
      }
      Layer3Vni vniSettings =
          Layer3Vni.builder()
              .setSourceAddress(
                  nve.getSourceInterface() != null
                      ? getInterfaceIp(_c.getAllInterfaces(), nve.getSourceInterface())
                      : null)
              .setUdpPort(Vni.DEFAULT_UDP_PORT)
              .setVni(nveVni.getVni())
              .setSrcVrf(DEFAULT_VRF_NAME)
              .build();
      _c.getVrfs().get(vsTenantVrfForL3Vni.getName()).addLayer3Vni(vniSettings);
    } else {
      BumTransportMethod bumTransportMethod = getBumTransportMethod(nveVni, nve);
      SortedSet<Ip> bumTransportIps;
      if (nveVni.getIngressReplicationProtocol() != IngressReplicationProtocol.STATIC
          && bumTransportMethod == MULTICAST_GROUP) {
        bumTransportIps = ImmutableSortedSet.of(getMultiCastGroupIp(nveVni, nve));
      } else {
        bumTransportIps = ImmutableSortedSet.copyOf(nveVni.getPeerIps());
      }
      Layer2Vni vniSettings =
          Layer2Vni.builder()
              .setBumTransportIps(bumTransportIps)
              .setBumTransportMethod(bumTransportMethod)
              .setSourceAddress(
                  nve.getSourceInterface() != null
                      ? getInterfaceIp(_c.getAllInterfaces(), nve.getSourceInterface())
                      : null)
              .setUdpPort(Vni.DEFAULT_UDP_PORT)
              .setVni(nveVni.getVni())
              .setVlan(vlan)
              .setSrcVrf(DEFAULT_VRF_NAME)
              .build();
      _c.getDefaultVrf().addLayer2Vni(vniSettings);
    }
  }

  /**
   * Gets the {@link org.batfish.datamodel.Vrf} which contains VLAN interface for {@code vlanNumber}
   * as its member
   *
   * @param vlanNumber VLAN number
   * @return {@link org.batfish.datamodel.Vrf} containing VLAN interface of {@code vlanNumber}
   */
  private @Nullable org.batfish.datamodel.Vrf getMemberVrfForVlan(int vlanNumber) {
    String vrfMemberForVlanIface =
        Optional.ofNullable(_interfaces.get(String.format("Vlan%d", vlanNumber)))
            .map(org.batfish.vendor.cisco_nxos.representation.Interface::getVrfMember)
            .orElse(null);

    // interface for this VLAN is not a member of any VRF
    if (vrfMemberForVlanIface == null) {
      return _c.getDefaultVrf();
    }

    // null if VRF member specified but is not valid
    return _c.getVrfs().get(vrfMemberForVlanIface);
  }

  private static @Nonnull BumTransportMethod getBumTransportMethod(NveVni nveVni, Nve nve) {
    if (nveVni.getIngressReplicationProtocol() == IngressReplicationProtocol.STATIC) {
      // since all multicast group commands are ignored in this case
      return UNICAST_FLOOD_GROUP;
    }
    if (nveVni.getMcastGroup() == null
        && nveVni.getIngressReplicationProtocol() == IngressReplicationProtocol.BGP) {
      // the VNI's own ingress-replication protocol takes precedence over a global mcast-group
      return UNICAST_FLOOD_GROUP;
    }
    return nveVni.getMcastGroup() != null
            || !nveVni.isAssociateVrf() && nve.getMulticastGroupL2() != null
            || nveVni.isAssociateVrf() && nve.getMulticastGroupL3() != null
        ? MULTICAST_GROUP
        : UNICAST_FLOOD_GROUP;
  }

  private static @Nonnull Ip getMultiCastGroupIp(NveVni nveVni, Nve nve) {
    if (nveVni.getMcastGroup() != null) {
      return nveVni.getMcastGroup();
    }
    if (nveVni.isAssociateVrf()) {
      assert nve.getMulticastGroupL3() != null;
      return nve.getMulticastGroupL3();
    }
    assert nve.getMulticastGroupL2() != null;
    return nve.getMulticastGroupL2();
  }

  private @Nullable Ip getInterfaceIp(
      Map<String, org.batfish.datamodel.Interface> interfaces, String ifaceName) {
    org.batfish.datamodel.Interface iface = interfaces.get(ifaceName);
    if (iface == null) {
      return null;
    }
    ConcreteInterfaceAddress concreteInterfaceAddress = iface.getConcreteAddress();
    if (concreteInterfaceAddress == null) {
      return null;
    }
    return concreteInterfaceAddress.getIp();
  }

  private @Nullable Integer getVlanForVni(Integer vni) {
    return _vlans.values().stream()
        .filter(vlan -> vni.equals(vlan.getVni()))
        .findFirst()
        .map(Vlan::getId)
        .orElse(null);
  }

  private @Nonnull CiscoNxosFamily createCiscoNxosFamily() {
    return CiscoNxosFamily.builder().setPlatform(_platform).setMajorVersion(_majorVersion).build();
  }

  /** Disable Vlan interfaces without corresponding top-level vlan declaration. */
  private void disableUnregisteredVlanInterfaces() {
    _c.getAllInterfaces().values().stream()
        .filter(iface ->
            iface.getInterfaceType() == InterfaceType.VLAN
                && iface.getActive()
                && !_vlans.containsKey(iface.getVlan()))
        .forEach(iface -> {
          _w.redFlagf(
              "Disabling interface '%s' because it refers to an undefined vlan", iface.getName());
          iface.deactivate(INVALID);
        });
  }

  public @Nullable String getBannerExec() {
    return _bannerExec;
  }

  public void setBannerExec(@Nullable String bannerExec) {
    _bannerExec = bannerExec;
  }

  public @Nullable String getBannerMotd() {
    return _bannerMotd;
  }

  public void setBannerMotd(@Nullable String bannerMotd) {
    _bannerMotd = bannerMotd;
  }

  public @Nonnull BgpGlobalConfiguration getBgpGlobalConfiguration() {
    return _bgpGlobalConfiguration;
  }

  public @Nullable String getBootKickstartSup1() {
    return _bootKickstartSup1;
  }

  public @Nullable String getBootKickstartSup2() {
    return _bootKickstartSup2;
  }

  public @Nullable String getBootNxosSup1() {
    return _bootNxosSup1;
  }

  public @Nullable String getBootNxosSup2() {
    return _bootNxosSup2;
  }

  public @Nullable String getBootSystemSup1() {
    return _bootSystemSup1;
  }

  public @Nullable String getBootSystemSup2() {
    return _bootSystemSup2;
  }

  public @Nonnull Vrf getDefaultVrf() {
    return _vrfs.get(DEFAULT_VRF_NAME);
  }

  public @Nonnull Map<String, EigrpProcessConfiguration> getEigrpProcesses() {
    return Collections.unmodifiableMap(_eigrpProcesses);
  }

  public @Nullable EigrpProcessConfiguration getEigrpProcess(String processTag) {
    return _eigrpProcesses.get(processTag);
  }

  public @Nonnull EigrpProcessConfiguration getOrCreateEigrpProcess(String processTag) {
    return _eigrpProcesses.computeIfAbsent(processTag, name -> new EigrpProcessConfiguration());
  }

  public @Nonnull Map<String, IsisProcess> getIsisProcesses() {
    return Collections.unmodifiableMap(_isisProcesses);
  }

  public @Nullable IsisProcess getIsisProcess(String processTag) {
    return _isisProcesses.get(processTag);
  }

  public @Nonnull IsisProcess getOrCreateIsisProcess(String processTag) {
    return _isisProcesses.computeIfAbsent(processTag, IsisProcess::new);
  }

  public @Nullable Evpn getEvpn() {
    return _evpn;
  }

  public void setEvpn(@Nullable Evpn evpn) {
    _evpn = evpn;
  }

  public @Nullable Integer getFabricForwardingAdminDistance() {
    return _fabricForwardingAdminDistance;
  }

  public void setFabricForwardingAdminDistance(@Nullable Integer fabricForwardingAdminDistance) {
    _fabricForwardingAdminDistance = fabricForwardingAdminDistance;
  }

  public @Nullable MacAddress getFabricForwardingAnycastGatewayMac() {
    return _fabricForwardingAnycastGatewayMac;
  }

  public void setFabricForwardingAnycastGatewayMac(
      @Nullable MacAddress fabricForwardingAnycastGatewayMac) {
    _fabricForwardingAnycastGatewayMac = fabricForwardingAnycastGatewayMac;
  }

  @Override
  public @Nullable String getHostname() {
    return _hostname;
  }

  public @Nonnull Map<String, Interface> getInterfaces() {
    return _interfaces;
  }

  public @Nonnull Map<String, IpAccessList> getIpAccessLists() {
    return _ipAccessLists;
  }

  public @Nonnull Map<String, IpAsPathAccessList> getIpAsPathAccessLists() {
    return _ipAsPathAccessLists;
  }

  public @Nonnull Map<String, IpCommunityList> getIpCommunityLists() {
    return _ipCommunityLists;
  }

  public @Nullable String getIpDomainName() {
    return _ipDomainName;
  }

  public @Nullable Boolean getDnsLookupEnabled() {
    return _dnsLookupEnabled;
  }

  public void setDnsLookupEnabled(@Nullable Boolean dnsLookupEnabled) {
    _dnsLookupEnabled = dnsLookupEnabled;
  }

  public @Nonnull List<DnsSourceInterface> getDnsSourceInterfaces() {
    return _dnsSourceInterfaces;
  }

  public void addDnsSourceInterface(DnsSourceInterface dnsSourceInterface) {
    if (_dnsSourceInterfaces.contains(dnsSourceInterface)) {
      return;
    }
    _dnsSourceInterfaces.add(dnsSourceInterface);
  }

  public @Nonnull Set<String> getAllDnsSourceInterfaces() {
    ImmutableSet.Builder<String> interfaces = ImmutableSet.builder();
    _dnsSourceInterfaces.forEach(
        dnsSourceInterface -> interfaces.add(dnsSourceInterface.getInterface()));
    _vrfs.values().stream()
        .flatMap(vrf -> vrf.getNameServers().stream())
        .map(NameServer::getSourceInterface)
        .filter(Objects::nonNull)
        .forEach(interfaces::add);
    return interfaces.build();
  }

  public @Nonnull Map<String, IpPrefixList> getIpPrefixLists() {
    return _ipPrefixLists;
  }

  public @Nonnull Map<String, Ipv6AccessList> getIpv6AccessLists() {
    return _ipv6AccessLists;
  }

  public @Nonnull Map<String, Ipv6PrefixList> getIpv6PrefixLists() {
    return _ipv6PrefixLists;
  }

  public @Nonnull Map<String, LoggingServer> getLoggingServers() {
    return _loggingServers;
  }

  public @Nullable LoggingLogfile getLoggingLogfile() {
    return _loggingLogfile;
  }

  public void setLoggingLogfile(@Nullable LoggingLogfile loggingLogfile) {
    _loggingLogfile = loggingLogfile;
  }

  public @Nullable String getLoggingSourceInterface() {
    return _loggingSourceInterface;
  }

  public @Nonnull NxosMajorVersion getMajorVersion() {
    return _majorVersion;
  }

  public @Nonnull Map<String, NtpServer> getNtpServers() {
    return _ntpServers;
  }

  public boolean getNtpAuthenticate() {
    return _ntpAuthenticate;
  }

  public void setNtpAuthenticate(boolean ntpAuthenticate) {
    _ntpAuthenticate = ntpAuthenticate;
  }

  public @Nonnull Map<Integer, NtpAuthenticationKey> getNtpAuthenticationKeys() {
    return _ntpAuthenticationKeys;
  }

  public @Nonnull Set<Integer> getNtpTrustedKeys() {
    return _ntpTrustedKeys;
  }

  /**
   * Whether the NTP server with the given hostname is authenticated: NTP authentication is enabled,
   * the server references a key, and that key is both defined via {@code ntp authentication-key}
   * and trusted via {@code ntp trusted-key}.
   */
  public boolean isNtpServerAuthenticated(String hostname) {
    NtpServer server = _ntpServers.get(hostname);
    if (server == null || !_ntpAuthenticate) {
      return false;
    }
    Integer key = server.getKey();
    return key != null && _ntpAuthenticationKeys.containsKey(key) && _ntpTrustedKeys.contains(key);
  }

  public @Nullable String getNtpSourceInterface() {
    return _ntpSourceInterface;
  }

  public @Nonnull Map<Integer, Nve> getNves() {
    return _nves;
  }

  public @Nonnull Map<String, ObjectGroup> getObjectGroups() {
    return _objectGroups;
  }

  /** IPv6 address object-groups, kept apart from {@link #getObjectGroups()}. */
  public @Nonnull Map<String, ObjectGroupIpv6Address> getIpv6ObjectGroups() {
    return _ipv6ObjectGroups;
  }

  public @Nonnull Map<String, DefaultVrfOspfProcess> getOspfProcesses() {
    return _ospfProcesses;
  }

  public @Nonnull NexusPlatform getPlatform() {
    return _platform;
  }

  /** Range of VLAN IDs reserved by the system and therefore unassignable. */
  public @Nonnull IntegerSpace getReservedVlanRange() {
    return _reservedVlanRange;
  }

  public void setReservedVlanRange(IntegerSpace reservedVlanRange) {
    _reservedVlanRange = reservedVlanRange;
  }

  public @Nonnull Map<String, RouteMap> getRouteMaps() {
    return _routeMaps;
  }

  public @Nonnull Map<String, SnmpCommunity> getSnmpCommunities() {
    return _snmpCommunities;
  }

  public @Nonnull Map<String, SnmpServer> getSnmpServers() {
    return _snmpServers;
  }

  public @Nullable String getSnmpSourceInterface() {
    return _snmpSourceInterface;
  }

  public boolean getSystemDefaultSwitchport() {
    return _systemDefaultSwitchport;
  }

  public boolean getSystemDefaultSwitchportShutdown() {
    return _systemDefaultSwitchportShutdown;
  }

  public @Nonnull Map<String, TacacsServer> getTacacsServers() {
    return _tacacsServers;
  }

  public @Nullable String getTacacsSourceInterface() {
    return _tacacsSourceInterface;
  }

  public @Nonnull Map<Integer, Track> getTracks() {
    return _tracks;
  }

  public @Nullable String getVersion() {
    return _version;
  }

  public void setVersion(@Nullable String version) {
    _version = version;
  }

  public @Nonnull Map<Integer, Vlan> getVlans() {
    return _vlans;
  }

  public @Nonnull Vrf getOrCreateVrf(String name) {
    return _vrfs.computeIfAbsent(name, n -> new Vrf(n, nextVrfId()));
  }

  private int nextVrfId() {
    ++_currentContextVrfId;
    if (_majorVersion == NxosMajorVersion.NXOS10
        && _currentContextVrfId == EGRESS_LOADBALANCE_RESOLUTION_VRF_ID) {
      ++_currentContextVrfId;
    }
    return _currentContextVrfId;
  }

  /** Returns a read-only copy of the VRFs. */
  public @Nonnull Map<String, Vrf> getVrfs() {
    return Collections.unmodifiableMap(_vrfs);
  }

  private void markStructures() {
    CiscoNxosStructureType.CONCRETE_STRUCTURES.forEach(this::markConcreteStructure);
    CiscoNxosStructureType.ABSTRACT_STRUCTURES
        .asMap()
        .forEach(this::markAbstractStructureAllUsages);
  }

  public void setBootKickstartSup1(@Nullable String bootKickstartSup1) {
    _bootKickstartSup1 = bootKickstartSup1;
  }

  public void setBootKickstartSup2(@Nullable String bootKickstartSup2) {
    _bootKickstartSup2 = bootKickstartSup2;
  }

  public void setBootNxosSup1(@Nullable String bootNxosSup1) {
    _bootNxosSup1 = bootNxosSup1;
  }

  public void setBootNxosSup2(@Nullable String bootNxosSup2) {
    _bootNxosSup2 = bootNxosSup2;
  }

  public void setBootSystemSup1(@Nullable String bootSystemSup1) {
    _bootSystemSup1 = bootSystemSup1;
  }

  public void setBootSystemSup2(@Nullable String bootSystemSup2) {
    _bootSystemSup2 = bootSystemSup2;
  }

  @Override
  public void setHostname(String hostname) {
    checkNotNull(hostname, "hostname cannot be null");
    _hostname = hostname.toLowerCase();
    _rawHostname = hostname;
  }

  public void setIpDomainName(@Nullable String ipDomainName) {
    _ipDomainName = ipDomainName;
  }

  public void setLoggingSourceInterface(@Nullable String loggingSourceInterface) {
    _loggingSourceInterface = loggingSourceInterface;
  }

  public void setMajorVersion(NxosMajorVersion majorVersion) {
    _majorVersion = majorVersion;
  }

  public void setNonSwitchportDefaultShutdown(boolean nonSwitchportDefaultShutdown) {
    _nonSwitchportDefaultShutdown = nonSwitchportDefaultShutdown;
  }

  public void setNtpSourceInterface(@Nullable String ntpSourceInterface) {
    _ntpSourceInterface = ntpSourceInterface;
  }

  public void setPlatform(NexusPlatform platform) {
    _platform = platform;
  }

  public void setSnmpSourceInterface(@Nullable String snmpSourceInterface) {
    _snmpSourceInterface = snmpSourceInterface;
  }

  public void setTacacsSourceInterface(@Nullable String tacacsSourceInterface) {
    _tacacsSourceInterface = tacacsSourceInterface;
  }

  public void setSpanningTreePortTypeEdgeDefault(boolean spanningTreePortTypeEdgeDefault) {
    _spanningTreePortTypeEdgeDefault = spanningTreePortTypeEdgeDefault;
  }

  public void setSystemDefaultSwitchport(boolean systemDefaultSwitchport) {
    _systemDefaultSwitchport = systemDefaultSwitchport;
  }

  public void setSystemDefaultSwitchportShutdown(boolean systemDefaultSwitchportShutdown) {
    _systemDefaultSwitchportShutdown = systemDefaultSwitchportShutdown;
  }

  @Override
  public void setVendor(ConfigurationFormat format) {}

  private static @Nonnull org.batfish.datamodel.tracking.TrackMethod toTrackMethod(
      @Nonnull Track track, @Nonnull Warnings w) {
    if (track instanceof TrackInterface trackInterface) {
      if (trackInterface.getMode() == Mode.LINE_PROTOCOL) {
        return interfaceActive(trackInterface.getInterface());
      }
      w.redFlagf(
          "Interface track mode %s is not yet supported and will be treated as always"
              + " succeeding.",
          trackInterface.getMode());
    } else if (track instanceof TrackIpRoute trackIpRoute) {
      return route(
          trackIpRoute.getPrefix(),
          trackIpRoute.getHmm() ? ImmutableSet.of(RoutingProtocol.HMM) : ImmutableSet.of(),
          firstNonNull(trackIpRoute.getVrf(), DEFAULT_VRF_NAME));
    }
    // unhandled cases
    return alwaysTrue();
  }

  private static @Nonnull org.batfish.datamodel.hsrp.HsrpGroup toHsrpGroup(
      HsrpGroupIpv4 group,
      Set<Integer> trackMethodIds,
      @Nullable ConcreteInterfaceAddress sourceAddress) {
    Optional<Ip> groupIp = Optional.ofNullable(group.getIp());
    Set<Ip> groupIpSecondary = group.getIpSecondaries();
    ImmutableSet.Builder<Ip> hsrpIps = ImmutableSet.builder();
    groupIp.ifPresent(hsrpIps::add);
    groupIpSecondary.forEach(hsrpIps::add);

    org.batfish.datamodel.hsrp.HsrpGroup.Builder builder =
        org.batfish.datamodel.hsrp.HsrpGroup.builder()
            .setSourceAddress(sourceAddress)
            .setVirtualAddresses(hsrpIps.build())
            .setPreempt(group.getPreempt());
    if (group.getHelloIntervalMs() != null) {
      builder.setHelloTime(group.getHelloIntervalMs());
    }
    if (group.getHoldTimeMs() != null) {
      builder.setHoldTime(group.getHoldTimeMs());
    }
    if (group.getPriority() != null) {
      builder.setPriority(group.getPriority());
    }
    builder.setTrackActions(
        group.getTracks().entrySet().stream()
            .filter(trackById -> trackMethodIds.contains(trackById.getKey()))
            .collect(
                ImmutableSortedMap.toImmutableSortedMap(
                    Comparator.naturalOrder(),
                    trackEntry -> generatedNegatedTrackMethodId(trackEntry.getKey().toString()),
                    trackEntry ->
                        new DecrementPriority(trackEntry.getValue().getDecrementEffective()))));
    return builder.build();
  }

  /** Helper to convert NXOS VS OSPF network type to VI model type. */
  private @Nullable org.batfish.datamodel.ospf.OspfNetworkType toOspfNetworkType(
      @Nullable OspfNetworkType type) {
    if (type == null) {
      return null;
    }
    return switch (type) {
      case BROADCAST -> org.batfish.datamodel.ospf.OspfNetworkType.BROADCAST;
      case POINT_TO_POINT -> org.batfish.datamodel.ospf.OspfNetworkType.POINT_TO_POINT;
    };
  }

  private @Nonnull org.batfish.datamodel.Interface toInterface(Interface iface) {
    String ifaceName = iface.getName();
    org.batfish.datamodel.Interface.Builder newIfaceBuilder =
        org.batfish.datamodel.Interface.builder()
            .setName(ifaceName)
            .setDeclaredNames(iface.getDeclaredNames());

    String parent = iface.getParentInterface();
    if (parent != null) {
      newIfaceBuilder.setDependencies(ImmutableSet.of(new Dependency(parent, DependencyType.BIND)));
    }

    // warn if non-switchport Ethernet without explicit (no) shutdown on Nexus 7000
    if (_platform == NexusPlatform.NEXUS_7000
        && iface.getType() == CiscoNxosInterfaceType.ETHERNET
        && iface.getSwitchportModeEffective(_systemDefaultSwitchport) == SwitchportMode.NONE
        && iface.getShutdown() == null) {
      _w.redFlagf(
          "Non-switchport interface %s missing explicit (no) shutdown, so setting"
              + " administratively active arbitrarily",
          ifaceName);
    }
    boolean shutdownEffective =
        iface.getShutdownEffective(
            _systemDefaultSwitchport,
            _systemDefaultSwitchportShutdown,
            _nonSwitchportDefaultShutdown);
    CiscoNxosInterfaceType type = iface.getType();
    InterfaceType viType = toInterfaceType(type, parent != null);

    newIfaceBuilder.setType(viType).setAdminUp(!shutdownEffective);

    newIfaceBuilder.setDescription(iface.getDescription());

    newIfaceBuilder.setDhcpRelayAddresses(iface.getDhcpRelayAddresses());

    newIfaceBuilder.setMtu(iface.getMtu());

    newIfaceBuilder.setProxyArp(firstNonNull(iface.getIpProxyArp(), Boolean.FALSE));

    if (iface.isFabricForwardingModeAnycastGateway()) {
      // guaranteed by extractor
      assert iface.getType() == CiscoNxosInterfaceType.VLAN;
      if (_fabricForwardingAnycastGatewayMac != null) {
        newIfaceBuilder.setHmm(true);
      } else {
        _w.redFlagf(
            "Could not enable HMM on interface '%s' because fabric forwarding"
                + " anycast-gateway-mac is unset",
            ifaceName);
      }
    }

    // filters
    String ipAccessGroupIn = iface.getIpAccessGroupIn();
    if (ipAccessGroupIn != null) {
      newIfaceBuilder.setIncomingFilter(_c.getIpAccessLists().get(ipAccessGroupIn));
    }
    String ipAccessGroupOut = iface.getIpAccessGroupOut();
    if (ipAccessGroupOut != null) {
      newIfaceBuilder.setOutgoingFilter(_c.getIpAccessLists().get(ipAccessGroupOut));
    }

    // switchport+vlan settings
    SwitchportMode switchportMode = iface.getSwitchportModeEffective(_systemDefaultSwitchport);
    newIfaceBuilder.setSwitchport(switchportMode != SwitchportMode.NONE);
    newIfaceBuilder.setSwitchportMode(switchportMode.toSwitchportMode());
    switch (switchportMode) {
      case ACCESS:
        Integer accessVlan = iface.getAccessVlan();
        if (accessVlan != null && _vlans.containsKey(accessVlan)) {
          newIfaceBuilder.setAccessVlan(accessVlan);
        }
        break;

      case NONE:
        newIfaceBuilder.setEncapsulationVlan(iface.getEncapsulationVlan());
        break;

      case TRUNK:
        IntegerSpace.Builder activeVlans = IntegerSpace.builder();
        _vlans.keySet().forEach(activeVlans::including);
        newIfaceBuilder.setAllowedVlans(iface.getAllowedVlans().intersection(activeVlans.build()));
        newIfaceBuilder.setNativeVlan(iface.getNativeVlan());
        break;

      case DOT1Q_TUNNEL:
      case FEX_FABRIC:
      default:
        // unsupported
        break;
    }

    if (switchportMode == SwitchportMode.NONE) {
      if (!iface.getIpAddressDhcp()) {
        Builder<ConcreteInterfaceAddress, ConnectedRouteMetadata> addressMetadata =
            ImmutableSortedMap.naturalOrder();
        InterfaceAddressWithAttributes addrWithAttr = iface.getAddress();
        if (addrWithAttr != null) {
          newIfaceBuilder.setAddress(addrWithAttr.getAddress());
          if (addrWithAttr.getAddress()
              instanceof ConcreteInterfaceAddress concreteInterfaceAddress) {
            // convert any connected route metadata
            addressMetadata.put(
                concreteInterfaceAddress,
                ConnectedRouteMetadata.builder()
                    .setAdmin(addrWithAttr.getRoutePreference())
                    .setGenerateLocalRoute(true)
                    .setTag(addrWithAttr.getTag())
                    .build());
          }
        }
        newIfaceBuilder.setSecondaryAddresses(
            iface.getSecondaryAddresses().stream()
                .map(InterfaceAddressWithAttributes::getAddress)
                .collect(ImmutableSet.toImmutableSet()));
        iface.getSecondaryAddresses().stream()
            .filter(addr -> addr.getAddress() instanceof ConcreteInterfaceAddress)
            .forEach(addr ->
                addressMetadata.put(
                    (ConcreteInterfaceAddress) addr.getAddress(),
                    ConnectedRouteMetadata.builder()
                        .setAdmin(addr.getRoutePreference())
                        .setGenerateLocalRoute(true)
                        .setTag(addr.getTag())
                        .build()));
        newIfaceBuilder.setAddressMetadata(addressMetadata.build());
      }
      // TODO: handle DHCP

      newIfaceBuilder.setVlan(iface.getVlan());
      newIfaceBuilder.setAutoState(iface.getAutostate());
    }

    Optional<InterfaceRuntimeData> runtimeData =
        Optional.ofNullable(_hostname)
            .map(h -> _runtimeData.getRuntimeData(h))
            .map(d -> d.getInterface(ifaceName));
    Double runtimeBandwidth = runtimeData.map(InterfaceRuntimeData::getBandwidth).orElse(null);
    Double runtimeSpeed = runtimeData.map(InterfaceRuntimeData::getSpeed).orElse(null);

    Double speed;
    @Nullable Integer speedMbps = iface.getSpeedMbps();
    if (speedMbps != null) {
      speed = speedMbps * SPEED_CONVERSION_FACTOR;
      if (runtimeSpeed != null && !speed.equals(runtimeSpeed)) {
        _w.redFlagf(
            "Interface %s:%s has configured speed %.0f bps but runtime data shows speed %.0f"
                + " bps. Configured value will be used.",
            getHostname(), ifaceName, speed, runtimeSpeed);
      }
    } else if (runtimeSpeed != null) {
      speed = runtimeSpeed;
    } else {
      speed = getDefaultSpeed(type);
    }
    newIfaceBuilder.setSpeed(speed);
    Long nxosBandwidth = iface.getBandwidth();
    Double finalBandwidth;
    if (nxosBandwidth != null) {
      finalBandwidth = nxosBandwidth * BANDWIDTH_CONVERSION_FACTOR;
      if (runtimeBandwidth != null && !finalBandwidth.equals(runtimeBandwidth)) {
        _w.redFlagf(
            "Interface %s:%s has configured bandwidth %.0f bps but runtime data shows"
                + " bandwidth %.0f bps. Configured value will be used.",
            getHostname(), ifaceName, finalBandwidth, runtimeBandwidth);
      }
    } else if (speedMbps != null) {
      // Prefer explicitly configured speed over runtime bandwidth
      finalBandwidth = speed;
    } else if (runtimeBandwidth != null) {
      finalBandwidth = runtimeBandwidth;
    } else if (speed != null) {
      finalBandwidth = speed;
    } else {
      finalBandwidth = getDefaultBandwidth(type);
    }
    newIfaceBuilder.setBandwidth(finalBandwidth);

    // port-channel members
    String portChannel = iface.getChannelGroup();
    if (portChannel != null) {
      newIfaceBuilder.setChannelGroup(portChannel);
      _portChannelMembers.put(portChannel, ifaceName);
    }

    // port-channels (and not port-channel subinterfaces)
    if (viType == InterfaceType.AGGREGATED) {
      Collection<String> members = _portChannelMembers.get(ifaceName);
      newIfaceBuilder.setChannelGroupMembers(members);
      newIfaceBuilder.setDependencies(
          members.stream()
              .map(member -> new Dependency(member, DependencyType.AGGREGATE))
              .collect(ImmutableSet.toImmutableSet()));
    }

    if (iface.getHsrp() != null) {
      convertHsrp(
          iface.getHsrp(), newIfaceBuilder, _tracks.keySet(), findFirstConcreteAddress(iface));
    }

    // PBR policy
    String pbrPolicy = iface.getPbrPolicy();
    // Do not convert undefined references
    if (pbrPolicy != null && _routeMaps.get(pbrPolicy) != null) {
      newIfaceBuilder.setPacketPolicy(pbrPolicy);
    }

    org.batfish.datamodel.Interface newIface = newIfaceBuilder.build();
    newIface.setSpanningTreePortfast(
        isSpanningTreeEdgePort(
            iface.getSpanningTreePortType(),
            iface.getSwitchportModeEffective(_systemDefaultSwitchport)));

    String vrfName = firstNonNull(iface.getVrfMember(), DEFAULT_VRF_NAME);
    org.batfish.datamodel.Vrf vrf = _c.getVrfs().get(vrfName);
    // Disable if VRF configuration invalid
    if (vrf == null) {
      // Non-existent VRF set; leave in default VRF and disable if not already down
      vrf = _c.getVrfs().get(DEFAULT_VRF_NAME);
      if (newIface.getAdminUp()) {
        _w.redFlagf(
            "Disabling interface '%s' because it is a member of an undefined vrf", iface.getName());
        newIface.deactivate(INVALID);
      }
    } else if (_vrfs.get(vrfName).getShutdown() && newIface.getAdminUp()) {
      // VRF is shutdown; disable since not already down
      newIface.deactivate(VRF_DOWN);
    }
    newIface.setVrf(vrf);

    String processTag = iface.getEigrp();
    EigrpProcessConfiguration eigrpProcess = _eigrpProcesses.get(processTag);
    if (newIface.getAddress() != null
        && newIface.getAddress() instanceof ConcreteInterfaceAddress concreteInterfaceAddress) {
      // Check if this iface is included in an EIGRP process via a network statement.
      // (Secondary addresses do not count for network statement inclusion.)
      Ip ifaceIp = concreteInterfaceAddress.getIp();
      for (Entry<String, EigrpProcessConfiguration> e : _eigrpProcesses.entrySet()) {
        EigrpProcessConfiguration process = e.getValue();
        if (eigrpProcess == process) {
          // already matched this one based on interface's process tag
          continue;
        }
        EigrpVrfConfiguration eigrpVrf = process.getVrf(vrfName);
        if (eigrpVrf != null
            && Stream.of(eigrpVrf.getV4AddressFamily(), eigrpVrf.getVrfIpv4AddressFamily())
                .filter(Objects::nonNull)
                .flatMap(ipv4Af -> ipv4Af.getNetworks().stream())
                .anyMatch(network -> network.containsIp(ifaceIp))) {
          // Found a process on interface
          if (eigrpProcess != null) {
            // TODO Support interfaces with multiple EIGRP processes
            _w.redFlagf(
                "Interface %s matches multiple EIGRP processes. Only process %s will be used.",
                iface.getName(), processTag);
            break;
          }
          eigrpProcess = process;
          processTag = e.getKey();
        }
      }
    }
    if (eigrpProcess != null) {
      // Find process ASN for this interface. If an ASN is explicitly configured for the interface's
      // VRF, it takes precedence over process ASN (which is just process tag interpreted as ASN).
      Integer asn = getEigrpAsn(eigrpProcess, vrfName).orElse(null);
      if (asn != null) {
        String importPolicyName = eigrpNeighborImportPolicyName(ifaceName, vrfName, asn);
        String exportPolicyName = eigrpNeighborExportPolicyName(ifaceName, vrfName, asn);
        generateEigrpPolicy(_c, this, iface.getEigrpInboundDistributeList(), importPolicyName);
        generateEigrpPolicy(_c, this, iface.getEigrpOutboundDistributeList(), exportPolicyName);

        newIface.setEigrp(
            EigrpInterfaceSettings.builder()
                .setAsn(asn.longValue())
                .setEnabled(true)
                .setImportPolicy(importPolicyName)
                .setExportPolicy(exportPolicyName)
                .setMetric(computeEigrpMetricForInterface(iface))
                .setPassive(iface.getEigrpPassive())
                .build());
      }
    }

    // IS-IS: an interface running `ip router isis <tag>` gets IS-IS settings if its VRF's IS-IS is
    // modeled (i.e. has a net address).
    String isisProcessTag = iface.getIsisProcess();
    if (isisProcessTag != null) {
      IsisProcess isisProcess = _isisProcesses.get(isisProcessTag);
      IsisVrfConfiguration isisVrf = isisProcess == null ? null : isisProcess.getVrf(vrfName);
      if (isisVrf != null && isisVrf.getNetAddress() != null) {
        IsisInterfaceSettings isis = toIsisInterfaceSettings(iface, isisVrf, newIface);
        if (isis != null) {
          newIface.setIsis(isis);
        }
      }
    }

    newIface.setOwner(_c);
    return newIface;
  }

  /**
   * Build VI {@link IsisInterfaceSettings} for an interface enrolled in the given IS-IS VRF {@code
   * config}. The active level is the VRF's {@code is-type} intersected with any per-interface
   * {@code isis circuit-type}. Returns {@code null} if the resulting level set is empty.
   */
  private static @Nullable IsisInterfaceSettings toIsisInterfaceSettings(
      Interface iface, IsisVrfConfiguration config, org.batfish.datamodel.Interface viIface) {
    // The interface circuit-type narrows the process level; when unset, the interface uses the
    // process level directly.
    IsisLevel circuitType = iface.getIsisInterfaceCircuitType();
    IsisLevel level =
        circuitType == null
            ? config.getLevel()
            : IsisLevel.intersection(config.getLevel(), circuitType);
    if (level == null) {
      return null;
    }
    // NX-OS uses wide metrics by default: a default metric of 40 on most interfaces, and 1 on
    // loopbacks.
    long cost = viIface.isLoopback() ? DEFAULT_LOOPBACK_ISIS_METRIC : DEFAULT_ISIS_METRIC;
    IsisInterfaceLevelSettings levelSettings =
        IsisInterfaceLevelSettings.builder()
            .setCost(cost)
            .setMode(IsisInterfaceMode.ACTIVE)
            .build();
    IsisInterfaceSettings.Builder builder =
        IsisInterfaceSettings.builder().setPointToPoint(iface.getIsisNetworkPointToPoint());
    if (level.includes(IsisLevel.LEVEL_1)) {
      builder.setLevel1(levelSettings);
    }
    if (level.includes(IsisLevel.LEVEL_2)) {
      builder.setLevel2(levelSettings);
    }
    return builder.build();
  }

  /**
   * Generate an EIGRP policy from the provided {@link DistributeList distributeList} and add it to
   * the given VI {@link Configuration}. If {@code distributeList} is null, generates a policy that
   * permits all routes.
   *
   * <p>TODO Verify that all routes should be permitted in the absence of a distribute-list
   */
  static void generateEigrpPolicy(
      @Nonnull Configuration c,
      @Nonnull CiscoNxosConfiguration vsConfig,
      @Nullable DistributeList distributeList,
      @Nonnull String name) {
    RoutingPolicy.Builder routingPolicy = RoutingPolicy.builder().setOwner(c).setName(name);
    ImmutableList.Builder<Statement> statements = ImmutableList.builder();
    if (distributeList == null || !sanityCheckEigrpDistributeList(distributeList, vsConfig)) {
      statements.add(Statements.ExitAccept.toStaticStatement());
    } else {
      // only prefix-list-based distribute-lists are supported and will pass sanityCheck
      assert distributeList.getFilterType() == DistributeListFilterType.PREFIX_LIST;
      BooleanExpr matchDistributeList =
          new MatchPrefixSet(
              DestinationNetwork.instance(), new NamedPrefixSet(distributeList.getFilterName()));
      statements.add(
          new If(
              matchDistributeList,
              ImmutableList.of(Statements.ExitAccept.toStaticStatement()),
              ImmutableList.of(Statements.ExitReject.toStaticStatement())));
    }
    // Building routing policy with owner c will add it to c's routing policies
    routingPolicy.setStatements(statements.build()).build();
  }

  /**
   * Checks if the {@link DistributeList distributeList} can be converted to a routing policy.
   * Returns false if it refers to a route-map, which is not yet supported for distribute-lists, or
   * a prefix-list that does not exist.
   *
   * <p>Adds appropriate {@link org.batfish.common.Warning} if the {@link DistributeList
   * distributeList} is not found to be valid for conversion to routing policy.
   *
   * @param distributeList {@link DistributeList distributeList} to be validated
   * @param vsConfig Vendor specific {@link CiscoNxosConfiguration configuration}
   * @return false if the {@link DistributeList distributeList} cannot be converted to a routing
   *     policy
   */
  static boolean sanityCheckEigrpDistributeList(
      @Nonnull DistributeList distributeList, @Nonnull CiscoNxosConfiguration vsConfig) {
    switch (distributeList.getFilterType()) {
      case ROUTE_MAP:
        vsConfig
            .getWarnings()
            .redFlagf(
                "Route-maps are not supported in EIGRP distribute-lists: %s",
                distributeList.getFilterName());
        return false;
      case PREFIX_LIST:
        if (vsConfig.getIpPrefixLists().containsKey(distributeList.getFilterName())) {
          return true;
        }
        vsConfig
            .getWarnings()
            .redFlagf(
                "distribute-list references an undefined prefix-list `%s`, it will not filter"
                    + " anything",
                distributeList.getFilterName());
        return false;
    }
    throw new IllegalStateException("Should be unreachable");
  }

  public static String eigrpNeighborImportPolicyName(String ifaceName, String vrfName, int asn) {
    return String.format("~EIGRP_IMPORT_POLICY_%s_%s_%s~", vrfName, asn, ifaceName);
  }

  public static String eigrpNeighborExportPolicyName(String ifaceName, String vrfName, int asn) {
    return String.format("~EIGRP_EXPORT_POLICY_%s_%s_%s~", vrfName, asn, ifaceName);
  }

  public static String eigrpRedistributionPolicyName(String vrfName, int asn) {
    return String.format("~EIGRP_EXPORT_POLICY:%s:%s~", vrfName, asn);
  }

  private @Nonnull EigrpMetric computeEigrpMetricForInterface(Interface iface) {
    // configuredBw is in kb/s
    Long bw = Optional.ofNullable(iface.getEigrpBandwidth()).orElse(iface.getBandwidth());
    if (bw == null) {
      Double defaultBw = getDefaultBandwidth(iface.getType());
      if (defaultBw != null) {
        // default bandwidth is in bits per second
        bw = (long) (defaultBw / 1000);
      }
    }
    // Bandwidth can be null for port-channels and port-channel subinterfaces (will be calculated
    // later). CiscoNxosInterfaceType.PORT_CHANNEL includes both.
    assert bw != null || iface.getType() == CiscoNxosInterfaceType.PORT_CHANNEL;
    int delayTensOfMicroseconds =
        Stream.of(
                iface.getEigrpDelay(),
                iface.getDelayTensOfMicroseconds(),
                defaultDelayTensOfMicroseconds(iface.getType()))
            .filter(Objects::nonNull)
            .findFirst()
            .orElse(null);
    EigrpMetricValues values =
        EigrpMetricValues.builder()
            .setDelay(delayTensOfMicroseconds * 1e7) // convert to picoseconds
            .setBandwidth(bw)
            .build();
    return ClassicMetric.builder().setValues(values).build();
  }

  private @Nonnull InterfaceType toInterfaceType(
      CiscoNxosInterfaceType type, boolean subinterface) {
    return switch (type) {
      case ETHERNET -> subinterface ? InterfaceType.LOGICAL : InterfaceType.PHYSICAL;
      case LOOPBACK -> InterfaceType.LOOPBACK;
      case MGMT -> InterfaceType.PHYSICAL;
      case PORT_CHANNEL -> subinterface ? InterfaceType.AGGREGATE_CHILD : InterfaceType.AGGREGATED;
      case VLAN -> InterfaceType.VLAN;
    };
  }

  private @Nonnull org.batfish.datamodel.IpAccessList toIpAccessList(IpAccessList list) {
    // TODO: handle and test top-level fragments behavior
    return org.batfish.datamodel.IpAccessList.builder()
        .setName(list.getName())
        .setSourceName(list.getName())
        .setSourceType(CiscoNxosStructureType.IP_ACCESS_LIST.getDescription())
        .setLines(
            list.getLines().values().stream()
                .map(line -> toExprAclLine(list.getName(), line))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(ImmutableList.toImmutableList()))
        .build();
  }

  /**
   * Converts the supplied {@code line} to zero or one vendor-independent {@link ExprAclLine}s
   * depending on semantics.
   */
  private @Nonnull Optional<ExprAclLine> toExprAclLine(String aclName, IpAccessListLine line) {
    return line.accept(
        new IpAccessListLineVisitor<Optional<ExprAclLine>>() {
          @Override
          public Optional<ExprAclLine> visitActionIpAccessListLine(
              ActionIpAccessListLine actionIpAccessListLine) {
            LineAction action = actionIpAccessListLine.getAction();
            return Optional.of(
                ExprAclLine.builder()
                    .setAction(action)
                    .setMatchCondition(toAclLineMatchExpr(actionIpAccessListLine, action))
                    .setName(actionIpAccessListLine.getText())
                    .setVendorStructureId(
                        new VendorStructureId(
                            _filename,
                            CiscoNxosStructureType.IP_ACCESS_LIST_LINE.getDescription(),
                            getAclLineName(aclName, line.getLine())))
                    .build());
          }

          @Override
          public Optional<ExprAclLine> visitRemarkIpAccessListLine(
              RemarkIpAccessListLine remarkIpAccessListLine) {
            return Optional.empty();
          }
        });
  }

  private @Nonnull AclLineMatchExpr toAclLineMatchExpr(
      ActionIpAccessListLine line, LineAction action) {
    /*
     * All rules:
     * - if 'fragments' present in rule
     *   - match only non-initial fragment
     * Also, for L3+L4 rules:
     * - permit rules
     *   - if L3-match and is non-initial-fragment
     *     - permit
     *   - if L3+L4 match and is initial fragment (or fragments not applicable to protocol)
     *     - permit
     * - deny rules
     *   - if L3+L4 match and is initial fragment (or fragments not applicable to protocol)
     *     - deny
     */
    // L3 match condition
    AclLineMatchExpr l3 = matchL3(line);

    // If L3 only, no special handling needed
    if (line.getL4Options() == null) {
      return l3;
    }

    // L4 handling
    AclLineMatchExpr l4 = matchL4(line);
    if (action == LineAction.PERMIT) {
      // permit if either non-initial fragment or l4 conditions match
      return and(l3, or(MATCH_NON_INITIAL_FRAGMENT_OFFSET, l4));
    }

    assert action == LineAction.DENY;
    // deny if initial fragment and l4 conditions match. else do nothing (no match).
    return and(l3, MATCH_INITIAL_FRAGMENT_OFFSET, l4);
  }

  private @Nonnull AclLineMatchExpr matchL3(ActionIpAccessListLine actionIpAccessListLine) {
    HeaderSpace.Builder hs = HeaderSpace.builder();
    if (actionIpAccessListLine.getProtocol() != null) {
      hs.setIpProtocols(ImmutableList.of(actionIpAccessListLine.getProtocol()));
    }
    hs.setSrcIps(toIpSpace(actionIpAccessListLine.getSrcAddressSpec()));
    hs.setDstIps(toIpSpace(actionIpAccessListLine.getDstAddressSpec()));
    Layer3Options l3Options = actionIpAccessListLine.getL3Options();
    if (l3Options.getDscp() != null) {
      hs.setDscps(ImmutableList.of(l3Options.getDscp()));
    }
    if (l3Options.getPacketLength() != null) {
      hs.setPacketLengths(l3Options.getPacketLength().getSubRanges());
    }
    if (l3Options.getPrecedence() != null) {
      // TODO: support precedence matching
      return AclLineMatchExprs.FALSE;
    }
    if (l3Options.getTtl() != null) {
      // TODO: support ttl matching
      return AclLineMatchExprs.FALSE;
    }
    AclLineMatchExpr matchL3ExceptFragmentOffset = match(hs.build());
    return actionIpAccessListLine.getFragments()
        ? and(MATCH_NON_INITIAL_FRAGMENT_OFFSET, matchL3ExceptFragmentOffset)
        : matchL3ExceptFragmentOffset;
  }

  private @Nonnull IpSpace toIpSpace(IpAddressSpec ipAddressSpec) {
    return ipAddressSpec.accept(
        new IpAddressSpecVisitor<IpSpace>() {

          @Override
          public IpSpace visitAddrGroupIpAddressSpec(
              AddrGroupIpAddressSpec addrGroupIpAddressSpec) {
            String name = addrGroupIpAddressSpec.getName();
            return _objectGroups.get(name) instanceof ObjectGroupIpAddress
                ? new IpSpaceReference(name)
                : EmptyIpSpace.INSTANCE;
          }

          @Override
          public IpSpace visitLiteralIpAddressSpec(LiteralIpAddressSpec literalIpAddressSpec) {
            return literalIpAddressSpec.getIpSpace();
          }
        });
  }

  private @Nonnull AclLineMatchExpr matchL4(ActionIpAccessListLine actionIpAccessListLine) {
    return actionIpAccessListLine
        .getL4Options()
        .accept(
            new Layer4OptionsVisitor<AclLineMatchExpr>() {
              @Override
              public AclLineMatchExpr visitIcmpOptions(IcmpOptions icmpOptions) {
                HeaderSpace.Builder hs =
                    HeaderSpace.builder()
                        .setIcmpTypes(ImmutableList.of(SubRange.singleton(icmpOptions.getType())));
                @Nullable Integer code = icmpOptions.getCode();
                if (code != null) {
                  hs.setIcmpCodes(ImmutableList.of(SubRange.singleton(code)));
                }
                return match(hs.build());
              }

              @Override
              public AclLineMatchExpr visitIgmpOptions(IgmpOptions igmpOptions) {
                // TODO: IGMP header field handling
                return AclLineMatchExprs.FALSE;
              }

              @Override
              public AclLineMatchExpr visitSctpOptions(SctpOptions sctpOptions) {
                // Only IPv6 ACL lines have SCTP options, and they are not converted.
                throw new IllegalStateException("IPv4 ACL lines have no SCTP options");
              }

              @Override
              public AclLineMatchExpr visitTcpOptions(TcpOptions tcpOptions) {
                ImmutableList.Builder<AclLineMatchExpr> conjuncts = ImmutableList.builder();
                HeaderSpace.Builder hs = HeaderSpace.builder();
                if (tcpOptions.getEstablished()) {
                  hs.setTcpFlags(
                      ImmutableList.of(
                          TcpFlagsMatchConditions.builder()
                              .setUseAck(true)
                              .setTcpFlags(TcpFlags.builder().setAck(true).build())
                              .build(),
                          TcpFlagsMatchConditions.builder()
                              .setUseRst(true)
                              .setTcpFlags(TcpFlags.builder().setRst(true).build())
                              .build()));
                }
                if (tcpOptions.getDstPortSpec() != null) {
                  conjuncts.add(
                      toPorts(tcpOptions.getDstPortSpec())
                          .map(AclLineMatchExprs::matchDstPort)
                          .orElse(AclLineMatchExprs.FALSE));
                }
                if (tcpOptions.getHttpMethod() != null) {
                  // TODO: support HTTP METHOD matching
                  return AclLineMatchExprs.FALSE;
                }
                if (tcpOptions.getSrcPortSpec() != null) {
                  conjuncts.add(
                      toPorts(tcpOptions.getSrcPortSpec())
                          .map(AclLineMatchExprs::matchSrcPort)
                          .orElse(AclLineMatchExprs.FALSE));
                }
                if (tcpOptions.getTcpFlags() != null) {
                  // TODO: validate logic
                  int tcpFlagsMask = firstNonNull(tcpOptions.getTcpFlagsMask(), 0);
                  hs.setTcpFlags(
                      ImmutableList.of(
                          toTcpFlagsMatchConditions(tcpOptions.getTcpFlags(), tcpFlagsMask)));
                }
                if (tcpOptions.getTcpOptionLength() != null) {
                  // TODO: support TCP option length matching
                  return AclLineMatchExprs.FALSE;
                }
                return and(conjuncts.add(match(hs.build())).build());
              }

              @Override
              public AclLineMatchExpr visitUdpOptions(UdpOptions udpOptions) {
                ImmutableList.Builder<AclLineMatchExpr> conjuncts = ImmutableList.builder();
                if (udpOptions.getDstPortSpec() != null) {
                  conjuncts.add(
                      toPorts(udpOptions.getDstPortSpec())
                          .map(AclLineMatchExprs::matchDstPort)
                          .orElse(AclLineMatchExprs.FALSE));
                }
                if (udpOptions.getSrcPortSpec() != null) {
                  conjuncts.add(
                      toPorts(udpOptions.getSrcPortSpec())
                          .map(AclLineMatchExprs::matchSrcPort)
                          .orElse(AclLineMatchExprs.FALSE));
                }
                return and(conjuncts.build());
              }
            });
  }

  private static @Nonnull TcpFlagsMatchConditions toTcpFlagsMatchConditions(
      TcpFlags tcpFlags, int tcpFlagsMask) {
    // NX-OS only supports lower 6 control bits
    // 0 in mask means use
    int chooseOnes = ~tcpFlagsMask & 0b111111;
    return TcpFlagsMatchConditions.builder()
        .setTcpFlags(tcpFlags)
        .setUseFin((chooseOnes & 0b000001) != 0)
        .setUseSyn((chooseOnes & 0b000010) != 0)
        .setUseRst((chooseOnes & 0b000100) != 0)
        .setUsePsh((chooseOnes & 0b001000) != 0)
        .setUseAck((chooseOnes & 0b010000) != 0)
        .setUseUrg((chooseOnes & 0b100000) != 0)
        .build();
  }

  /**
   * Convert a VS {@link DefaultVrfOspfProcess} to a VI {@link
   * org.batfish.datamodel.ospf.OspfProcess} in the default VRF.
   */
  private @Nonnull org.batfish.datamodel.ospf.OspfProcess toOspfProcess(
      DefaultVrfOspfProcess proc) {
    Ip routerId =
        proc.getRouterId() != null
            ? proc.getRouterId()
            : inferRouterId(
                DEFAULT_VRF_NAME,
                _c.getAllInterfaces(DEFAULT_VRF_NAME),
                _w,
                "OSPF process " + proc.getName());
    return toOspfProcessBuilder(proc, proc.getName(), Configuration.DEFAULT_VRF_NAME)
        .setProcessId(proc.getName())
        .setRouterId(routerId)
        .build();
  }

  /**
   * Convert a VS {@link OspfVrf} to a VI {@link org.batfish.datamodel.ospf.OspfProcess} in a
   * non-default VRF using parent information from the containing VS {@link DefaultVrfOspfProcess}.
   */
  private @Nonnull org.batfish.datamodel.ospf.OspfProcess toOspfProcess(
      DefaultVrfOspfProcess proc, OspfVrf ospfVrf, org.batfish.datamodel.Vrf vrf) {
    String processName = proc.getName();
    Ip routerId =
        ospfVrf.getRouterId() != null
            ? ospfVrf.getRouterId()
            : proc.getRouterId() != null
                ? proc.getRouterId()
                : inferRouterId(
                    vrf.getName(),
                    _c.getAllInterfaces(vrf.getName()),
                    _w,
                    "OSPF process " + proc.getName());
    return toOspfProcessBuilder(ospfVrf, processName, ospfVrf.getVrf())
        .setProcessId(processName)
        .setRouterId(routerId)
        .build();
  }

  private @Nonnull org.batfish.datamodel.ospf.OspfProcess.Builder toOspfProcessBuilder(
      OspfProcess proc, String processName, String vrfName) {
    org.batfish.datamodel.ospf.OspfProcess.Builder builder =
        org.batfish.datamodel.ospf.OspfProcess.builder()
            .setAllAdminCosts(firstNonNull(proc.getDistance(), OSPF_ADMIN_COST));

    // convert areas
    Multimap<Long, IpWildcard> wildcardsByAreaId =
        ImmutableMultimap.copyOf(
            proc.getNetworks().entrySet().stream()
                .map(e -> Maps.immutableEntry(e.getValue(), e.getKey()))
                .collect(ImmutableList.toImmutableList()));
    Stream<OspfArea> implicitAreas =
        _implicitOspfAreas.get(Maps.immutableEntry(processName, vrfName)).stream()
            .filter(Predicates.not(proc.getAreas()::containsKey))
            .distinct()
            .map(OspfArea::new);
    builder
        .setAreas(
            Streams.concat(proc.getAreas().values().stream(), implicitAreas)
                .collect(
                    ImmutableSortedMap.toImmutableSortedMap(
                        Comparator.naturalOrder(),
                        OspfArea::getId,
                        area ->
                            toOspfArea(
                                processName,
                                vrfName,
                                proc,
                                area,
                                wildcardsByAreaId.get(area.getId())))))
        .setReferenceBandwidth(
            OSPF_REFERENCE_BANDWIDTH_CONVERSION_FACTOR * proc.getAutoCostReferenceBandwidthMbps());

    // max-metric settings
    OspfMaxMetricRouterLsa maxMetricSettings = proc.getMaxMetricRouterLsa();
    if (maxMetricSettings != null) {
      builder.setMaxMetricTransitLinks((long) DEFAULT_OSPF_MAX_METRIC);
      Optional.ofNullable(maxMetricSettings.getExternalLsa())
          .map(Integer::longValue)
          .ifPresent(builder::setMaxMetricExternalNetworks);
      builder.setMaxMetricStubNetworks(
          maxMetricSettings.getIncludeStub() ? (long) DEFAULT_OSPF_MAX_METRIC : null);
      Optional.ofNullable(maxMetricSettings.getSummaryLsa())
          .map(Integer::longValue)
          .ifPresent(builder::setMaxMetricSummaryNetworks);
    }

    // export policy
    createOspfExportPolicy(proc, processName, vrfName, builder);

    return builder;
  }

  private @Nonnull OspfAreaSummary toOspfAreaSummary(OspfAreaRange areaRange) {
    // Convert to @Nullable Long from @Nullable Integer
    Long cost = areaRange.getCost() == null ? null : areaRange.getCost().longValue();
    return new OspfAreaSummary(
        areaRange.getNotAdvertise()
            ? SummaryRouteBehavior.NOT_ADVERTISE_AND_NO_DISCARD
            : SummaryRouteBehavior.ADVERTISE_AND_INSTALL_DISCARD,
        cost);
  }

  /** Default metric of routes redistributed into OSPF, other than BGP routes. */
  private static final long OSPF_DEFAULT_REDISTRIBUTION_METRIC = 20L;

  /** Default metric of BGP routes redistributed into OSPF. */
  private static final long OSPF_DEFAULT_BGP_REDISTRIBUTION_METRIC = 1L;

  private void addOspfRedistribution(
      RedistributionPolicy policy,
      MatchProtocol matchProtocol,
      long defaultMetric,
      @Nullable Statement defaultTag,
      ImmutableList.Builder<Statement> exportStatementsBuilder,
      ImmutableSortedSet.Builder<String> exportPolicySourcesBuilder) {
    String routeMapName = policy.getRouteMap();
    if (!_c.getRoutingPolicies().containsKey(routeMapName)) {
      return;
    }
    exportPolicySourcesBuilder.add(routeMapName);
    ImmutableList.Builder<Statement> statements = ImmutableList.builder();
    statements.add(new SetMetric(new LiteralLong(defaultMetric)));
    if (defaultTag != null) {
      statements.add(defaultTag);
    }
    statements.add(call(routeMapName));
    exportStatementsBuilder.add(new If(matchProtocol, statements.build()));
  }

  /**
   * Returns the tag NX-OS assigns to BGP routes redistributed into OSPF or EIGRP: the most recent
   * AS in the AS path, or the local AS if the AS path is empty.
   */
  private static @Nonnull Statement bgpRedistributionTag(RedistributionPolicy policy) {
    long localAs = Long.parseLong(policy.getInstance().getTag());
    return new If(
        MatchAsPath.of(
            InputAsPath.instance(),
            HasAsPathLength.of(new IntComparison(IntComparator.EQ, new LiteralInt(0)))),
        ImmutableList.of(new SetTag(new LiteralLong(localAs))),
        ImmutableList.of(new SetTag(AsnValue.of(LastAs.instance()))));
  }

  private void createOspfExportPolicy(
      OspfProcess proc,
      String processName,
      String vrfName,
      org.batfish.datamodel.ospf.OspfProcess.Builder builder) {
    ImmutableList.Builder<Statement> exportStatementsBuilder = ImmutableList.builder();
    ImmutableSortedSet.Builder<String> exportPolicySourcesBuilder =
        ImmutableSortedSet.naturalOrder();
    OspfDefaultOriginate defaultOriginate = proc.getDefaultOriginate();

    // First try redistributing static routes, which may include default route
    Optional.ofNullable(proc.getRedistributionPolicy(RoutingProtocolInstance.staticc()))
        .map(RedistributionPolicy::getRouteMap)
        .filter(_c.getRoutingPolicies()::containsKey)
        .ifPresent(routeMapName -> {
          exportPolicySourcesBuilder.add(routeMapName);
          exportStatementsBuilder.add(
              new If(
                  new MatchProtocol(RoutingProtocol.STATIC), ImmutableList.of(call(routeMapName))));
        });

    // Then try originating default route (either always or from RIB route not covered above)
    if (defaultOriginate != null) {
      BooleanExpr guard;
      if (defaultOriginate.getAlways()) {
        builder.setGeneratedRoutes(
            ImmutableSortedSet.of(GeneratedRoute.builder().setNetwork(Prefix.ZERO).build()));
        guard =
            new Conjunction(
                ImmutableList.<BooleanExpr>builder()
                    .add(matchDefaultRoute())
                    .add(new MatchProtocol(RoutingProtocol.AGGREGATE))
                    .build());
      } else {
        guard = matchDefaultRoute();
      }
      ImmutableList.Builder<Statement> defaultOriginateStatements = ImmutableList.builder();
      Optional.ofNullable(defaultOriginate.getRouteMap())
          .filter(_c.getRoutingPolicies()::containsKey)
          .ifPresent(defaultOriginateRouteMapName -> {
            exportPolicySourcesBuilder.add(defaultOriginateRouteMapName);
            defaultOriginateStatements.add(call(defaultOriginateRouteMapName));
          });
      defaultOriginateStatements.add(Statements.ExitAccept.toStaticStatement());
      exportStatementsBuilder.add(new If(guard, defaultOriginateStatements.build()));
    }
    // Then try remaining redistribution policies
    Optional.ofNullable(proc.getRedistributionPolicy(RoutingProtocolInstance.direct()))
        .map(RedistributionPolicy::getRouteMap)
        .filter(_c.getRoutingPolicies()::containsKey)
        .ifPresent(routeMapName -> {
          exportPolicySourcesBuilder.add(routeMapName);
          exportStatementsBuilder.add(
              new If(
                  new MatchProtocol(RoutingProtocol.CONNECTED),
                  ImmutableList.of(call(routeMapName))));
        });
    // Redistribute BGP and EIGRP routes. The route-map (if it sets a metric) overrides the default.
    for (RedistributionPolicy policy : proc.getRedistributionPolicies(NxosRoutingProtocol.BGP)) {
      addOspfRedistribution(
          policy,
          new MatchProtocol(RoutingProtocol.BGP, RoutingProtocol.IBGP),
          OSPF_DEFAULT_BGP_REDISTRIBUTION_METRIC,
          bgpRedistributionTag(policy),
          exportStatementsBuilder,
          exportPolicySourcesBuilder);
    }
    for (RedistributionPolicy policy : proc.getRedistributionPolicies(NxosRoutingProtocol.EIGRP)) {
      addOspfRedistribution(
          policy,
          new MatchProtocol(RoutingProtocol.EIGRP, RoutingProtocol.EIGRP_EX),
          OSPF_DEFAULT_REDISTRIBUTION_METRIC,
          null,
          exportStatementsBuilder,
          exportPolicySourcesBuilder);
    }
    List<Statement> exportInnerStatements = exportStatementsBuilder.build();
    if (exportInnerStatements.isEmpty()) {
      // nothing to export
      return;
    }
    String exportPolicyName = computeOspfExportPolicyName(processName, vrfName);
    RoutingPolicy exportPolicy =
        RoutingPolicy.builder()
            .setName(exportPolicyName)
            .setOwner(_c)
            .setStatements(
                ImmutableList.<Statement>builder()
                    .add(new SetOspfMetricType(OspfMetricType.E2))
                    .add(new SetMetric(new LiteralLong(OSPF_DEFAULT_REDISTRIBUTION_METRIC)))
                    .addAll(exportStatementsBuilder.build())
                    .add(Statements.ExitReject.toStaticStatement())
                    .build())
            .build();
    builder.setExportPolicy(exportPolicy);
    builder.setExportPolicySources(exportPolicySourcesBuilder.build());
    return;
  }

  private static @Nonnull String computeOspfExportPolicyName(String processName, String vrfName) {
    return String.format("~OSPF_EXPORT_POLICY~%s~%s~", processName, vrfName);
  }

  private @Nonnull org.batfish.datamodel.ospf.OspfArea toOspfArea(
      String processName,
      String vrfName,
      OspfProcess proc,
      OspfArea area,
      Collection<IpWildcard> wildcards) {
    org.batfish.datamodel.ospf.OspfArea.Builder builder =
        org.batfish.datamodel.ospf.OspfArea.builder().setNumber(area.getId());
    if (area.getTypeSettings() != null) {
      area.getTypeSettings()
          .accept(
              new OspfAreaTypeSettingsVisitor<Void>() {
                @Override
                public Void visitOspfAreaNssa(OspfAreaNssa ospfAreaNssa) {
                  builder.setNssa(toNssaSettings(ospfAreaNssa));
                  return null;
                }

                @Override
                public Void visitOspfAreaStub(OspfAreaStub ospfAreaStub) {
                  builder.setStub(toStubSettings(ospfAreaStub));
                  return null;
                }
              });
    }
    builder.setInterfaces(computeAreaInterfaces(processName, vrfName, proc, area, wildcards));

    Map<Prefix, OspfAreaRange> ranges = area.getRanges();
    // If there are any ospf area range commands, summarize routes leaving this area.
    if (!ranges.isEmpty()) {
      // Will hold the converted OspfAreaSummary objects.
      ImmutableMap.Builder<Prefix, OspfAreaSummary> summaries = ImmutableMap.builder();
      // Will deny all suppressed routes, permitting the rest.
      ImmutableList.Builder<RouteFilterLine> lines = ImmutableList.builder();
      ranges.forEach((network, range) -> {
        summaries.put(network, toOspfAreaSummary(range));
        PrefixRange suppressedNetworks =
            range.getNotAdvertise()
                ? PrefixRange.sameAsOrMoreSpecificThan(network)
                : PrefixRange.moreSpecificThan(network);
        lines.add(new RouteFilterLine(LineAction.DENY, suppressedNetworks));
      });
      lines.add(RouteFilterLine.PERMIT_ALL);

      RouteFilterList summaryFilter =
          new RouteFilterList(
              "~OSPF_SUMMARY_FILTER:" + vrfName + ":" + area.getId() + "~", lines.build());
      _c.getRouteFilterLists().put(summaryFilter.getName(), summaryFilter);
      builder.setSummaryFilter(summaryFilter.getName());
      builder.setSummaries(summaries.build());
    }
    return builder.build();
  }

  private @Nonnull Set<String> computeAreaInterfaces(
      String processName,
      String vrfName,
      OspfProcess proc,
      OspfArea area,
      Collection<IpWildcard> wildcards) {
    org.batfish.datamodel.Vrf vrf = _c.getVrfs().get(vrfName);
    if (vrf == null) {
      return ImmutableSet.of();
    }
    ImmutableSet.Builder<String> interfaces = ImmutableSet.builder();
    long areaId = area.getId();
    _c.getAllInterfaces(vrfName)
        .keySet()
        .forEach(ifaceName -> {
          Interface iface = _interfaces.get(ifaceName);
          OspfInterface ospf = iface.getOspf();
          if (ospf != null && ospf.getArea() != null) {
            // add to this area if interface is explictly configured to be in it.
            if (ospf.getArea().equals(areaId) && ospf.getProcess().equals(processName)) {
              interfaces.add(ifaceName);
              finalizeInterfaceOspfSettings(
                  ifaceName, areaId, processName, proc.getPassiveInterfaceDefault(), ospf);
            }
          } else {
            // Otherwise if OSPF area not explicitly configured on interface, add to this area
            // if interface IP is matched by wildcard.
            Optional<Ip> ipOpt =
                Optional.ofNullable(iface.getAddress())
                    .map(InterfaceAddressWithAttributes::getAddress)
                    .filter(ConcreteInterfaceAddress.class::isInstance)
                    .map(ConcreteInterfaceAddress.class::cast)
                    .map(ConcreteInterfaceAddress::getIp);
            if (!ipOpt.isPresent()) {
              return;
            }
            Ip ip = ipOpt.get();
            if (wildcards.stream().noneMatch(wildcard -> wildcard.containsIp(ip))) {
              return;
            }
            interfaces.add(ifaceName);
            finalizeInterfaceOspfSettings(
                ifaceName,
                areaId,
                processName,
                proc.getPassiveInterfaceDefault(),
                // If interface being added has no explicit OSPF configuration, use defaults
                ospf != null ? ospf : new OspfInterface());
          }
        });
    return interfaces.build();
  }

  private void finalizeInterfaceOspfSettings(
      String ifaceName,
      long areaId,
      String processName,
      boolean passiveInterfaceDefault,
      OspfInterface ospf) {
    org.batfish.datamodel.Interface newIface = _c.getAllInterfaces().get(ifaceName);
    OspfInterfaceSettings.Builder ospfSettings = OspfInterfaceSettings.builder();
    ospfSettings.setCost(ospf.getCost());
    ospfSettings.setEnabled(true);
    ospfSettings.setAreaName(areaId);
    ospfSettings.setProcess(processName);
    ospfSettings.setPassive(
        ospf.getPassive() != null
            ? ospf.getPassive()
            : passiveInterfaceDefault || newIface.getName().startsWith("loopback"));
    org.batfish.datamodel.ospf.OspfNetworkType networkType = toOspfNetworkType(ospf.getNetwork());
    ospfSettings.setNetworkType(networkType);
    if (ospf.getCost() == null
        && newIface.isLoopback()
        && networkType != org.batfish.datamodel.ospf.OspfNetworkType.POINT_TO_POINT) {
      ospfSettings.setCost(DEFAULT_LOOPBACK_OSPF_COST);
    } else {
      ospfSettings.setCost(ospf.getCost());
    }
    ospfSettings.setDeadInterval(toOspfDeadInterval(ospf));
    ospfSettings.setHelloInterval(toOspfHelloInterval(ospf));

    newIface.setOspfSettings(ospfSettings.build());
  }

  /**
   * Helper to infer dead interval from configured OSPF settings on an interface. Check explicitly
   * set dead interval, infer from hello interval, or use default, in that order. See
   * https://www.cisco.com/c/en/us/support/docs/ip/open-shortest-path-first-ospf/13689-17.html for
   * more details.
   */
  @VisibleForTesting
  static int toOspfDeadInterval(OspfInterface ospf) {
    Integer deadInterval = ospf.getDeadIntervalS();
    if (deadInterval != null) {
      return deadInterval;
    }
    Integer helloInterval = ospf.getHelloIntervalS();
    if (helloInterval != null) {
      return OSPF_DEAD_INTERVAL_HELLO_MULTIPLIER * helloInterval;
    }
    return DEFAULT_DEAD_INTERVAL_S;
  }

  /**
   * Helper to infer hello interval from configured OSPF settings on an interface. Check explicitly
   * set hello interval or use default, in that order. See
   * https://www.cisco.com/c/en/us/support/docs/ip/open-shortest-path-first-ospf/13689-17.html for
   * more details.
   */
  @VisibleForTesting
  static int toOspfHelloInterval(OspfInterface ospf) {
    Integer helloInterval = ospf.getHelloIntervalS();
    if (helloInterval != null) {
      return helloInterval;
    }
    return DEFAULT_HELLO_INTERVAL_S;
  }

  private @Nonnull NssaSettings toNssaSettings(OspfAreaNssa ospfAreaNssa) {
    return NssaSettings.builder()
        .setSuppressType3(ospfAreaNssa.getNoSummary())
        .setSuppressType7(ospfAreaNssa.getNoRedistribution())
        .build();
  }

  private @Nonnull StubSettings toStubSettings(OspfAreaStub ospfAreaStub) {
    return StubSettings.builder().setSuppressType3(ospfAreaStub.getNoSummary()).build();
  }

  /**
   * Return an {@link IntegerSpace} of allowed ports if {@code portSpec} is supported, or {@link
   * Optional#empty} if unsupported.
   */
  private @Nonnull Optional<IntegerSpace> toPorts(PortSpec portSpec) {
    // TODO: rewrite to allow for better tracing?
    return portSpec.accept(
        new PortSpecVisitor<Optional<IntegerSpace>>() {
          @Override
          public Optional<IntegerSpace> visitLiteralPortSpec(LiteralPortSpec literalPortSpec) {
            return Optional.of(literalPortSpec.getPorts());
          }

          @Override
          public Optional<IntegerSpace> visitPortGroupPortSpec(
              PortGroupPortSpec portGroupPortSpec) {
            Optional<ObjectGroupIpPort> group =
                Optional.ofNullable(_objectGroups.get(portGroupPortSpec.getName()))
                    .filter(g -> g instanceof ObjectGroupIpPort)
                    .map(g -> ((ObjectGroupIpPort) g));
            if (!group.isPresent()) {
              return Optional.empty();
            }
            IntegerSpace[] ports =
                group.get().getLines().values().stream()
                    .map(ObjectGroupIpPortLine::getPorts)
                    .toArray(IntegerSpace[]::new);
            return Optional.of(IntegerSpace.unionOf(ports));
          }
        });
  }

  private static @Nonnull AsPathAccessList toAsPathAccessList(
      IpAsPathAccessList ipAsPathAccessList) {
    return new AsPathAccessList(
        ipAsPathAccessList.getName(),
        ipAsPathAccessList.getLines().values().stream()
            .map(CiscoNxosConfiguration::toAsPathAccessListLine)
            .collect(ImmutableList.toImmutableList()));
  }

  private static @Nonnull AsPathAccessListLine toAsPathAccessListLine(IpAsPathAccessListLine line) {
    return new AsPathAccessListLine(line.getAction(), toJavaRegex(line.getRegex()));
  }

  private void convertRouteMap(RouteMap routeMap) {
    if (routeMap.getEntries().isEmpty()) {
      // Denies everything
      RoutingPolicy.builder()
          .setName(routeMap.getName())
          .setOwner(_c)
          .setStatements(ImmutableList.of(ROUTE_MAP_DENY_STATEMENT))
          .build();
      return;
    }

    /*
     * High-level overview:
     * - Group route-map entries into disjoint intervals, where each entry that is the target of a
     *   continue statement is the start of an interval.
     * - Generate a RoutingPolicy for each interval.
     * - Convert each entry into an If statement:
     *   - True branch of an entry with a continue statement calls the RoutingPolicy for the
     *     interval started by its target.
     *   - False branch of an entry at the end of an interval calls the RoutingPolicy for the next
     *     interval.
     * - The top-level RoutingPolicy that corresponds to the route-map just calls the first
     *   interval and does a context-appropriate return based on that result.
     */
    String routeMapName = routeMap.getName();

    // sequence -> next sequence if no match, or null if last sequence
    ImmutableMap.Builder<Integer, Integer> noMatchNextBySeqBuilder = ImmutableMap.builder();
    RouteMapEntry lastEntry = null;
    for (RouteMapEntry currentEntry : routeMap.getEntries().values()) {
      if (lastEntry != null) {
        int lastSequence = lastEntry.getSequence();
        noMatchNextBySeqBuilder.put(lastSequence, currentEntry.getSequence());
      }
      lastEntry = currentEntry;
    }

    // sequences that are valid targets of a continue statement
    Set<Integer> continueTargets =
        routeMap.getEntries().values().stream()
            .map(RouteMapEntry::getContinue)
            .filter(Objects::nonNull)
            .filter(routeMap.getEntries().keySet()::contains)
            .collect(ImmutableSet.toImmutableSet());

    // sequence -> next sequence if no match, or null if last sequence
    Map<Integer, Integer> noMatchNextBySeq = noMatchNextBySeqBuilder.build();

    // Build the top-level RoutingPolicy that corresponds to the route-map. All it does is call
    // the first interval and return its result in a context-appropriate way.
    int firstSequence = routeMap.getEntries().firstEntry().getKey();
    String firstSequenceRoutingPolicyName = computeRoutingPolicyName(routeMapName, firstSequence);
    RoutingPolicy.builder()
        .setName(routeMapName)
        .setOwner(_c)
        .setStatements(ImmutableList.of(callInContext(firstSequenceRoutingPolicyName)))
        .build();

    /*
     * Initially:
     * - initialize the statement queue to default deny for the very first statement
     * For each entry in the route-map:
     * - If the current entry is the start of a new interval:
     *   - Build the RoutingPolicy for the previous interval.
     *   - Set the name of the new generated routing policy.
     *   - Clear the statement queue.
     * - After all entries have been processed:
     *   - Build the RoutingPolicy for the final interval.
     *     - If there were no continue statements, the final interval is the single policy for the
     *       whole route-map.
     */
    String currentRoutingPolicyName = firstSequenceRoutingPolicyName;
    ImmutableList.Builder<Statement> currentRoutingPolicyStatements =
        ImmutableList.<Statement>builder()
            .add(Statements.SetLocalDefaultActionReject.toStaticStatement());
    for (RouteMapEntry currentEntry : routeMap.getEntries().values()) {
      int currentSequence = currentEntry.getSequence();
      if (continueTargets.contains(currentSequence)) {
        // Finalize the routing policy consisting of queued statements up to this point. The last
        // statement includes a call to the next statement if not matched.
        RoutingPolicy.builder()
            .setName(currentRoutingPolicyName)
            .setOwner(_c)
            .setStatements(currentRoutingPolicyStatements.build())
            .build();
        // reset statement queue
        currentRoutingPolicyStatements = ImmutableList.builder();
        // generate name for policy that will contain subsequent statements
        currentRoutingPolicyName = computeRoutingPolicyName(routeMapName, currentSequence);
      } // or else undefined reference
      currentRoutingPolicyStatements.add(
          toStatement(routeMapName, currentEntry, noMatchNextBySeq, continueTargets));
    }
    // finalize last routing policy
    currentRoutingPolicyStatements.add(Statements.ReturnLocalDefaultAction.toStaticStatement());
    RoutingPolicy.builder()
        .setName(currentRoutingPolicyName)
        .setOwner(_c)
        .setStatements(currentRoutingPolicyStatements.build())
        .build();
  }

  public static @Nonnull String computeRouteMapEntryName(String routeMapName, int sequence) {
    return String.format("%s %d", routeMapName, sequence);
  }

  @VisibleForTesting
  public static @Nonnull String computeRoutingPolicyName(String routeMapName, int sequence) {
    return String.format("~%s~SEQ:%d~", routeMapName, sequence);
  }

  private @Nonnull PacketPolicy toPacketPolicy(RouteMap routeMap) {
    // TODO: handle continue statements
    return new PacketPolicy(
        routeMap.getName(),
        routeMap.getEntries().values().stream()
            .map(this::toPacketPolicyStatement)
            .collect(ImmutableList.toImmutableList()),
        // Default action is to fall through to the destination-based forwarding pipeline
        new Return(new FibLookup(IngressInterfaceVrf.instance())));
  }

  @VisibleForTesting
  @Nonnull
  Statement toStatement(
      String routeMapName,
      RouteMapEntry entry,
      Map<Integer, Integer> noMatchNextBySeq,
      Set<Integer> continueTargets) {
    ImmutableList.Builder<Statement> trueStatements = ImmutableList.builder();
    ImmutableList.Builder<BooleanExpr> conjuncts = ImmutableList.builder();

    // matches
    entry.getMatches().map(this::toBooleanExpr).forEach(conjuncts::add);

    // sets
    entry.getSets().flatMap(this::toStatements).forEach(trueStatements::add);

    Integer continueTarget = entry.getContinue();
    LineAction action = entry.getAction();

    if (continueTarget == null) {
      // No continue: on match, return the action.
      if (action == LineAction.PERMIT) {
        trueStatements.add(Statements.ReturnTrue.toStaticStatement());
      } else {
        assert action == LineAction.DENY;
        trueStatements.add(Statements.ReturnFalse.toStaticStatement());
      }
    } else {
      // Continue: on match, change the default.
      if (action == LineAction.PERMIT) {
        trueStatements.add(Statements.SetLocalDefaultActionAccept.toStaticStatement());
      } else {
        assert action == LineAction.DENY;
        trueStatements.add(Statements.SetLocalDefaultActionReject.toStaticStatement());
      }
      if (continueTargets.contains(continueTarget)) {
        trueStatements.add(call(computeRoutingPolicyName(routeMapName, continueTarget)));
      } else {
        // invalid continue target, so just deny
        // TODO: verify actual behavior
        trueStatements.add(Statements.ReturnFalse.toStaticStatement());
      }
    }

    // final action if not matched
    Integer noMatchNext = noMatchNextBySeq.get(entry.getSequence());
    List<Statement> noMatchStatements =
        noMatchNext != null && continueTargets.contains(noMatchNext)
            ? ImmutableList.of(call(computeRoutingPolicyName(routeMapName, noMatchNext)))
            : ImmutableList.of();
    return new If(
        new Conjunction(conjuncts.build()),
        ImmutableList.of(
            toTraceableStatement(
                trueStatements.build(), entry.getSequence(), routeMapName, _filename)),
        noMatchStatements);
  }

  @VisibleForTesting
  static TraceableStatement toTraceableStatement(
      ImmutableList<Statement> statements, int sequence, String routeMapName, String filename) {
    return new TraceableStatement(
        TraceElement.builder()
            .add("Matched ")
            .add(
                String.format("route-map %s entry %d", routeMapName, sequence),
                new VendorStructureId(
                    filename,
                    CiscoNxosStructureType.ROUTE_MAP_ENTRY.getDescription(),
                    computeRouteMapEntryName(routeMapName, sequence)))
            .build(),
        statements);
  }

  private @Nonnull org.batfish.datamodel.packet_policy.Statement toPacketPolicyStatement(
      RouteMapEntry entry) {
    // TODO: handle continue statement
    RouteMapMatchVisitor<BoolExpr> matchToBoolExpr =
        new RouteMapMatchVisitor<BoolExpr>() {

          @Override
          public BoolExpr visitRouteMapMatchAsNumber(RouteMapMatchAsNumber routeMapMatchAsNumber) {
            // Not applicable to PBR.
            return null;
          }

          @Override
          public BoolExpr visitRouteMapMatchAsPath(RouteMapMatchAsPath routeMapMatchAsPath) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public BoolExpr visitRouteMapMatchCommunity(
              RouteMapMatchCommunity routeMapMatchCommunity) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public BoolExpr visitRouteMapMatchInterface(
              RouteMapMatchInterface routeMapMatchInterface) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public BoolExpr visitRouteMapMatchIpAddress(
              RouteMapMatchIpAddress routeMapMatchIpAddress) {
            if (_ipAccessLists.containsKey(routeMapMatchIpAddress.getName())) {
              return new PacketMatchExpr(new PermittedByAcl(routeMapMatchIpAddress.getName()));
            } else {
              return FalseExpr.instance(); // fail-closed, match nothing
            }
          }

          @Override
          public BoolExpr visitRouteMapMatchIpAddressPrefixList(
              RouteMapMatchIpAddressPrefixList routeMapMatchIpAddressPrefixList) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public BoolExpr visitRouteMapMatchIpMulticast(
              RouteMapMatchIpMulticast routeMapMatchIpMulticast) {
            // TODO: unimplemented. Likely not applicable to PBR.
            return null;
          }

          @Override
          public BoolExpr visitRouteMapMatchIpv6Address(
              RouteMapMatchIpv6Address routeMapMatchIpv6Address) {
            // incompatible with IPv4 forwarding, so fail-closed, match nothing
            return FalseExpr.instance();
          }

          @Override
          public BoolExpr visitRouteMapMatchIpv6AddressPrefixList(
              RouteMapMatchIpv6AddressPrefixList routeMapMatchIpv6AddressPrefixList) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public BoolExpr visitRouteMapMatchMetric(RouteMapMatchMetric routeMapMatchMetric) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public BoolExpr visitRouteMapMatchRouteType(
              RouteMapMatchRouteType routeMapMatchRouteType) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public BoolExpr visitRouteMapMatchSourceProtocol(
              RouteMapMatchSourceProtocol routeMapMatchSourceProtocol) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public BoolExpr visitRouteMapMatchTag(RouteMapMatchTag routeMapMatchTag) {
            // TODO: somehow applicable to PBR? Documentation and semantics unclear
            _w.redFlag("'match tag' not supported in PBR policies");
            return null;
          }

          @Override
          public BoolExpr visitRouteMapMatchVlan(RouteMapMatchVlan routeMapMatchVlan) {
            // TODO: PBR implementation. Should match traffic coming in on any of specified VLANs.
            return null;
          }
        };
    List<BoolExpr> guardBoolExprs =
        entry
            .getMatches()
            .map(m -> m.accept(matchToBoolExpr))
            .filter(Objects::nonNull)
            .collect(ImmutableList.toImmutableList());

    if (guardBoolExprs.isEmpty()) {
      guardBoolExprs = ImmutableList.of(TrueExpr.instance()); // match anything
    }
    RouteMapSetVisitor<org.batfish.datamodel.packet_policy.Statement> setToStatement =
        new RouteMapSetVisitor<org.batfish.datamodel.packet_policy.Statement>() {
          @Override
          public org.batfish.datamodel.packet_policy.Statement visitRouteMapSetAsPathPrependLastAs(
              RouteMapSetAsPathPrependLastAs routeMapSetAsPathPrependLastAs) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public org.batfish.datamodel.packet_policy.Statement
              visitRouteMapSetAsPathPrependLiteralAs(
                  RouteMapSetAsPathPrependLiteralAs routeMapSetAsPathPrependLiteralAs) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public org.batfish.datamodel.packet_policy.Statement visitRouteMapSetCommListDelete(
              RouteMapSetCommListDelete routeMapSetCommListDelete) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public org.batfish.datamodel.packet_policy.Statement visitRouteMapSetCommunity(
              RouteMapSetCommunity routeMapSetCommunity) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public org.batfish.datamodel.packet_policy.Statement visitRouteMapSetIpNextHopLiteral(
              RouteMapSetIpNextHopLiteral routeMapSetIpNextHopLiteral) {
            // TODO: handle "load-share" modifier
            return new Return(
                FibLookupOverrideLookupIp.builder()
                    .setIps(routeMapSetIpNextHopLiteral.getNextHops())
                    // VRF to lookup in
                    .setVrfExpr(IngressInterfaceVrf.instance())
                    // Default action in case none of the next hops can be resolved
                    .setDefaultAction(new FibLookup(IngressInterfaceVrf.instance()))
                    .setRequireConnected(true)
                    .build());
          }

          @Override
          public org.batfish.datamodel.packet_policy.Statement visitRouteMapSetIpNextHopUnchanged(
              RouteMapSetIpNextHopUnchanged routeMapSetIpNextHopUnchanged) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public org.batfish.datamodel.packet_policy.Statement visitRouteMapSetLocalPreference(
              RouteMapSetLocalPreference routeMapSetLocalPreference) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public org.batfish.datamodel.packet_policy.Statement visitRouteMapSetMetric(
              RouteMapSetMetric routeMapSetMetric) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public org.batfish.datamodel.packet_policy.Statement visitRouteMapSetMetricEigrp(
              RouteMapSetMetricEigrp routeMapSetMetric) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public org.batfish.datamodel.packet_policy.Statement visitRouteMapSetMetricType(
              RouteMapSetMetricType routeMapSetMetricType) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public org.batfish.datamodel.packet_policy.Statement visitRouteMapSetOrigin(
              RouteMapSetOrigin routeMapSetOrigin) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public org.batfish.datamodel.packet_policy.Statement visitRouteMapSetTag(
              RouteMapSetTag routeMapSetTag) {
            // Not applicable to PBR
            return null;
          }

          @Override
          public org.batfish.datamodel.packet_policy.Statement visitRouteMapSetWeight(
              RouteMapSetWeight routeMapSetWeight) {
            // Not applicable to PBR
            return null;
          }
        };
    List<org.batfish.datamodel.packet_policy.Statement> trueStatements =
        entry
            .getSets()
            .map(s -> s.accept(setToStatement))
            .filter(Objects::nonNull)
            .collect(ImmutableList.toImmutableList());
    if (trueStatements.size() > 1) {
      _w.redFlag(
          "Multiple set statements are not allowed in a single route map statement. Choosing the"
              + " first one");
      trueStatements = ImmutableList.of(trueStatements.get(0));
    }
    if (guardBoolExprs.size() > 1) {
      _w.redFlag(
          "Multiple match conditions are not allowed in a single route map statement. Choosing the"
              + " first one");
    }
    return new org.batfish.datamodel.packet_policy.If(guardBoolExprs.get(0), trueStatements);
  }

  private @Nonnull BooleanExpr toBooleanExpr(RouteMapMatch match) {
    return match.accept(
        new RouteMapMatchVisitor<BooleanExpr>() {

          @Override
          public BooleanExpr visitRouteMapMatchAsNumber(
              RouteMapMatchAsNumber routeMapMatchAsNumber) {
            // This clause is only used to identify a set of BGP peers to establish a session with,
            // is ignored in "normal" route-map use.
            return BooleanExprs.TRUE;
          }

          @Override
          public BooleanExpr visitRouteMapMatchAsPath(RouteMapMatchAsPath routeMapMatchAsPath) {
            // TODO: test behavior for undefined reference
            return new Disjunction(
                routeMapMatchAsPath.getNames().stream()
                    .filter(_ipAsPathAccessLists::containsKey)
                    .map(name -> new LegacyMatchAsPath(new NamedAsPathSet(name)))
                    .collect(ImmutableList.toImmutableList()));
          }

          @Override
          public BooleanExpr visitRouteMapMatchCommunity(
              RouteMapMatchCommunity routeMapMatchCommunity) {
            // TODO: test behavior for undefined reference
            return new Disjunction(
                routeMapMatchCommunity.getNames().stream()
                    .filter(_c.getCommunitySetMatchExprs()::containsKey)
                    .map(name ->
                        new MatchCommunities(
                            InputCommunities.instance(), new CommunitySetMatchExprReference(name)))
                    .collect(ImmutableList.toImmutableList()));
          }

          @Override
          public BooleanExpr visitRouteMapMatchInterface(
              RouteMapMatchInterface routeMapMatchInterface) {
            // Matches any routes that have their next hop out one of the configured interfaces.
            // https://www.cisco.com/c/en/us/td/docs/switches/datacenter/nexus9000/sw/6-x/unicast/configuration/guide/l3_cli_nxos/l3_rpm.html
            return new MatchInterface(routeMapMatchInterface.getNames());
          }

          @Override
          public BooleanExpr visitRouteMapMatchIpAddress(
              RouteMapMatchIpAddress routeMapMatchIpAddress) {
            // Ignore, as it only applies to PBR and has no effect on route filtering/redistribution
            return BooleanExprs.TRUE;
          }

          @Override
          public BooleanExpr visitRouteMapMatchIpAddressPrefixList(
              RouteMapMatchIpAddressPrefixList routeMapMatchIpAddressPrefixList) {
            if (!_ipPrefixLists.keySet().containsAll(routeMapMatchIpAddressPrefixList.getNames())) {
              // Lab tests show that this permits all routes:
              //   route-map RM permit 10
              //    match ip address prefix-list UNDEFINED
              // TODO: Explore behavior with multiple prefix-lists configured
              // TODO: Check that match behavior is the same if the term denies
              return BooleanExprs.TRUE;
            }
            return new Disjunction(
                routeMapMatchIpAddressPrefixList.getNames().stream()
                    .map(name ->
                        new MatchPrefixSet(DestinationNetwork.instance(), new NamedPrefixSet(name)))
                    .collect(ImmutableList.toImmutableList()));
          }

          @Override
          public BooleanExpr visitRouteMapMatchIpMulticast(
              RouteMapMatchIpMulticast routeMapMatchIpMulticast) {
            // TODO: unimplemented.
            return BooleanExprs.FALSE;
          }

          @Override
          public BooleanExpr visitRouteMapMatchIpv6Address(
              RouteMapMatchIpv6Address routeMapMatchIpv6Address) {
            // Ignore, as it only applies to PBR and has no effect on route filtering/redistribution
            return BooleanExprs.TRUE;
          }

          @Override
          public BooleanExpr visitRouteMapMatchIpv6AddressPrefixList(
              RouteMapMatchIpv6AddressPrefixList routeMapMatchIpv6AddressPrefixList) {
            // incompatible with IPv4 routing, so fail closed, match nothing.
            return BooleanExprs.FALSE;
          }

          @Override
          public BooleanExpr visitRouteMapMatchMetric(RouteMapMatchMetric routeMapMatchMetric) {
            return new MatchMetric(
                IntComparator.EQ, new LiteralLong(routeMapMatchMetric.getMetric()));
          }

          @Override
          public BooleanExpr visitRouteMapMatchRouteType(
              RouteMapMatchRouteType routeMapMatchRouteType) {
            AtomicBoolean unsupported = new AtomicBoolean(false);
            Set<RoutingProtocol> protocols =
                routeMapMatchRouteType.getTypes().stream()
                    .flatMap(t -> {
                      // https://www.cisco.com/c/m/en_us/techdoc/dc/reference/cli/nxos/commands/bgp/match-route-type.html
                      return switch (t) {
                        case EXTERNAL ->
                            Stream.of(
                                RoutingProtocol.BGP,
                                RoutingProtocol.EIGRP,
                                RoutingProtocol.OSPF_E1,
                                RoutingProtocol.OSPF_E2);
                        case INTERNAL ->
                            Stream.of(
                                RoutingProtocol.IBGP,
                                RoutingProtocol.OSPF,
                                RoutingProtocol.OSPF_IA);
                        case LOCAL -> Stream.of(RoutingProtocol.LOCAL);
                        case TYPE_1 -> Stream.of(RoutingProtocol.OSPF_E1);
                        case TYPE_2 -> Stream.of(RoutingProtocol.OSPF_E2);
                        case NSSA_EXTERNAL -> {
                          unsupported.set(true);
                          yield Stream.of(/* TODO */ );
                        }
                      };
                    })
                    .collect(ImmutableSet.toImmutableSet());
            if (unsupported.get()) {
              return BooleanExprs.FALSE;
            }
            assert !protocols.isEmpty();
            return new MatchProtocol(protocols);
          }

          @Override
          public BooleanExpr visitRouteMapMatchSourceProtocol(
              RouteMapMatchSourceProtocol routeMapMatchSourceProtocol) {
            return routeMapMatchSourceProtocol
                .toRoutingProtocols()
                .<BooleanExpr>map(MatchProtocol::new)
                .orElse(BooleanExprs.FALSE);
          }

          @Override
          public BooleanExpr visitRouteMapMatchTag(RouteMapMatchTag routeMapMatchTag) {
            List<BooleanExpr> matchTags =
                routeMapMatchTag.getTags().stream()
                    .map(LiteralLong::new)
                    .map(ll -> new MatchTag(IntComparator.EQ, ll))
                    .collect(Collectors.toList());
            return new Disjunction(matchTags);
          }

          @Override
          public BooleanExpr visitRouteMapMatchVlan(RouteMapMatchVlan routeMapMatchVlan) {
            // Ignore, as it only applies to PBR and has no effect on route filtering/redistribution
            return BooleanExprs.TRUE;
          }
        });
  }

  private @Nonnull Stream<Statement> toStatements(RouteMapSet routeMapSet) {
    return routeMapSet.accept(
        new RouteMapSetVisitor<Stream<Statement>>() {
          @Override
          public Stream<Statement> visitRouteMapSetAsPathPrependLastAs(
              RouteMapSetAsPathPrependLastAs routeMapSetAsPathPrependLastAs) {
            return Stream.of(
                new PrependAsPath(
                    new MultipliedAs(
                        AutoAs.instance(),
                        new LiteralInt(routeMapSetAsPathPrependLastAs.getNumPrepends()))));
          }

          @Override
          public Stream<Statement> visitRouteMapSetAsPathPrependLiteralAs(
              RouteMapSetAsPathPrependLiteralAs routeMapSetAsPathPrependLiteralAs) {
            return Stream.of(
                new PrependAsPath(
                    new LiteralAsList(
                        routeMapSetAsPathPrependLiteralAs.getAsNumbers().stream()
                            .map(ExplicitAs::new)
                            .collect(ImmutableList.toImmutableList()))));
          }

          @Override
          public Stream<Statement> visitRouteMapSetCommListDelete(
              RouteMapSetCommListDelete routeMapSetCommListDelete) {
            String name = routeMapSetCommListDelete.getName();
            if (!_c.getCommunityMatchExprs().containsKey(name)) {
              return Stream.of();
            }
            return Stream.of(
                new SetCommunities(
                    new CommunitySetDifference(
                        InputCommunities.instance(), new CommunityMatchExprReference(name))));
          }

          @Override
          public Stream<Statement> visitRouteMapSetCommunity(
              RouteMapSetCommunity routeMapSetCommunity) {
            CommunitySetExpr communities =
                new LiteralCommunitySet(CommunitySet.of(routeMapSetCommunity.getCommunities()));
            return Stream.of(
                new SetCommunities(
                    routeMapSetCommunity.getAdditive()
                        ? CommunitySetUnion.of(InputCommunities.instance(), communities)
                        : CommunitySetUnion.of(
                            new CommunitySetDifference(
                                InputCommunities.instance(), AllStandardCommunities.instance()),
                            communities)));
          }

          @Override
          public Stream<Statement> visitRouteMapSetIpNextHopLiteral(
              RouteMapSetIpNextHopLiteral routeMapSetIpNextHopLiteral) {
            List<Ip> nextHopIps = routeMapSetIpNextHopLiteral.getNextHops();
            if (nextHopIps.size() > 1) {
              // Applicable to PBR only (not routing)
              return Stream.empty();
            }
            assert !nextHopIps.isEmpty();
            return Stream.of(new SetNextHop(new IpNextHop(nextHopIps)));
          }

          @Override
          public Stream<Statement> visitRouteMapSetIpNextHopUnchanged(
              RouteMapSetIpNextHopUnchanged routeMapSetIpNextHopUnchanged) {
            return Stream.of(new SetNextHop(UnchangedNextHop.getInstance()));
          }

          @Override
          public Stream<Statement> visitRouteMapSetLocalPreference(
              RouteMapSetLocalPreference routeMapSetLocalPreference) {
            return Stream.of(
                new SetLocalPreference(
                    new LiteralLong(routeMapSetLocalPreference.getLocalPreference())));
          }

          @Override
          public Stream<Statement> visitRouteMapSetMetric(RouteMapSetMetric routeMapSetMetric) {
            return Stream.of(new SetMetric(new LiteralLong(routeMapSetMetric.getMetric())));
          }

          @Override
          public Stream<Statement> visitRouteMapSetMetricEigrp(
              RouteMapSetMetricEigrp routeMapSetMetric) {
            return Stream.of(
                new SetEigrpMetric(
                    new LiteralEigrpMetric(routeMapSetMetric.getMetric().toEigrpMetricValues())));
          }

          @Override
          public Stream<Statement> visitRouteMapSetMetricType(
              RouteMapSetMetricType routeMapSetMetricType) {
            return switch (routeMapSetMetricType.getMetricType()) {
              case EXTERNAL -> Stream.of(new SetIsisMetricType(IsisMetricType.EXTERNAL));
              case INTERNAL -> Stream.of(new SetIsisMetricType(IsisMetricType.INTERNAL));
              case TYPE_1 -> Stream.of(new SetOspfMetricType(OspfMetricType.E1));
              case TYPE_2 -> Stream.of(new SetOspfMetricType(OspfMetricType.E2));
            };
          }

          @Override
          public Stream<Statement> visitRouteMapSetOrigin(RouteMapSetOrigin routeMapSetOrigin) {
            return Stream.of(new SetOrigin(new LiteralOrigin(routeMapSetOrigin.getOrigin(), null)));
          }

          @Override
          public Stream<Statement> visitRouteMapSetTag(RouteMapSetTag routeMapSetTag) {
            return Stream.of(new SetTag(new LiteralLong(routeMapSetTag.getTag())));
          }

          @Override
          public Stream<Statement> visitRouteMapSetWeight(RouteMapSetWeight routeMapSetWeight) {
            return Stream.of(new SetWeight(new LiteralInt(routeMapSetWeight.getWeight())));
          }
        });
  }

  /**
   * Converts the supplied {@code staticRoute} to a a vendor-independent {@link
   * org.batfish.datamodel.StaticRoute} if all options are supported and static route contains no
   * undefined references. Otherwise, returns {@code null}.
   */
  private @Nullable org.batfish.datamodel.StaticRoute toStaticRoute(StaticRoute staticRoute) {
    // TODO: VI and VS support for lookup of next-hop-ip in a different VRF
    if (staticRoute.getNextHopVrf() != null) {
      return null;
    }
    String nextHopInterface = staticRoute.getNextHopInterface();
    NextHop nh;
    if (staticRoute.getDiscard()) {
      nh = NextHopDiscard.instance();
    } else if (nextHopInterface != null) {
      if (!_interfaces.containsKey(nextHopInterface)) {
        // undefined reference
        return null;
      } else if (staticRoute.getNextHopIp() == null) {
        nh = NextHopInterface.of(nextHopInterface);
      } else {
        nh = NextHopInterface.of(nextHopInterface, staticRoute.getNextHopIp());
      }
    } else if (staticRoute.getNextHopIp() != null) {
      nh = NextHopIp.of(staticRoute.getNextHopIp());
    } else {
      // Should be unreachable. Warn just in case.
      _w.redFlagf("Could not determine a next hop for static route: %s", staticRoute.getPrefix());
      return null;
    }
    Integer track = staticRoute.getTrack();
    return org.batfish.datamodel.StaticRoute.builder()
        .setAdministrativeCost(staticRoute.getPreference())
        .setMetric(0L)
        .setNetwork(staticRoute.getPrefix())
        .setNextHop(nh)
        .setTag(staticRoute.getTag())
        // guaranteed to exist by extractor if non-null
        .setTrack(track != null ? track.toString() : null)
        .build();
  }

  private @Nonnull Configuration toVendorIndependentConfiguration() {
    _c = new Configuration(_hostname, ConfigurationFormat.CISCO_NX);
    _c.setHumanName(_rawHostname);
    _c.getVendorFamily().setCiscoNxos(createCiscoNxosFamily());
    _c.setDeviceModel(DeviceModel.CISCO_UNSPECIFIED);
    _c.setDefaultInboundAction(LineAction.PERMIT);
    _c.setDefaultCrossZoneAction(LineAction.PERMIT);
    _c.setExportBgpFromBgpRib(true);
    _c.setMainRibEnforceResolvability(true);

    convertDomainName();
    convertObjectGroups();
    convertIpAccessLists();
    convertIpAsPathAccessLists();
    convertIpPrefixLists();
    convertIpCommunityLists();
    convertVrfs();
    convertInterfaces();
    disableUnregisteredVlanInterfaces();
    convertIpNameServers();
    convertLoggingServers();
    convertLoggingSourceInterface();
    convertNtpServers();
    convertNtpSourceInterface();
    convertSnmp();
    convertTacacsServers();
    convertTacacsSourceInterface();
    convertTracks();
    convertRouteMaps();
    convertStaticRoutes();
    computeImplicitOspfAreas();
    convertOspfProcesses();
    convertNves();
    convertBgp();
    convertEigrp();
    convertIsis();
    makeLeakConfigs();

    markStructures();
    return _c;
  }

  private void makeLeakConfigs() {
    _vrfs.forEach((vrfName, vrf) ->
        convertBgpLeakConfigs(
            vrf,
            _c.getVrfs().get(vrfName),
            _bgpGlobalConfiguration,
            _c.getDefaultVrf().getBgpProcess(),
            _c));
  }

  private void computeImplicitOspfAreas() {
    ImmutableMultimap.Builder<Entry<String, String>, Long> builder = ImmutableMultimap.builder();
    _interfaces
        .values()
        .forEach(iface -> {
          String vrf = firstNonNull(iface.getVrfMember(), Configuration.DEFAULT_VRF_NAME);
          OspfInterface ospf = iface.getOspf();
          if (ospf == null) {
            return;
          }
          String process = ospf.getProcess();
          if (process == null) {
            return;
          }
          builder.put(Maps.immutableEntry(process, vrf), ospf.getArea());
        });
    _implicitOspfAreas = builder.build();
  }

  @Override
  public @Nonnull List<Configuration> toVendorIndependentConfigurations()
      throws VendorConversionException {
    return ImmutableList.of(toVendorIndependentConfiguration());
  }

  private @Nonnull org.batfish.datamodel.Vrf toVrf(Vrf vrf) {
    org.batfish.datamodel.Vrf.Builder newVrfBuilder =
        org.batfish.datamodel.Vrf.builder()
            .setName(vrf.getName())
            .setResolutionPolicy(RESOLUTION_POLICY_NAME);
    return newVrfBuilder.build();
  }
}
