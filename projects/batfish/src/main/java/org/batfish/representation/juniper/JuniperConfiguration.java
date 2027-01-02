package org.batfish.representation.juniper;

import static com.google.common.base.MoreObjects.firstNonNull;
import static java.util.stream.Collectors.groupingBy;
import static org.batfish.datamodel.BgpPeerConfig.ALL_AS_NUMBERS;
import static org.batfish.datamodel.BumTransportMethod.UNICAST_FLOOD_GROUP;
import static org.batfish.datamodel.Configuration.DEFAULT_VRF_NAME;
import static org.batfish.datamodel.Names.escapeNameIfNeeded;
import static org.batfish.datamodel.Names.generatedBgpPeerEvpnExportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpPeerExportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpPeerImportPolicyName;
import static org.batfish.datamodel.Names.generatedFibExportPolicyName;
import static org.batfish.datamodel.Names.zoneToZoneFilter;
import static org.batfish.datamodel.acl.AclLineMatchExprs.and;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchSrcInterface;
import static org.batfish.datamodel.acl.AclLineMatchExprs.not;
import static org.batfish.datamodel.acl.AclLineMatchExprs.or;
import static org.batfish.datamodel.bgp.AllowRemoteAsOutMode.EXCEPT_FIRST;
import static org.batfish.datamodel.bgp.AllowRemoteAsOutMode.EXCEPT_RECEIVED_FROM;
import static org.batfish.datamodel.bgp.LocalOriginationTypeTieBreaker.NO_PREFERENCE;
import static org.batfish.datamodel.bgp.NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP;
import static org.batfish.datamodel.routing_policy.statement.Statements.ReturnFalse;
import static org.batfish.representation.juniper.EthernetSwitching.DEFAULT_VLAN_ID;
import static org.batfish.representation.juniper.EthernetSwitching.DEFAULT_VLAN_MEMBER;
import static org.batfish.representation.juniper.EthernetSwitching.DEFAULT_VLAN_NAME;
import static org.batfish.representation.juniper.JuniperStructureType.ADDRESS_BOOK;
import static org.batfish.representation.juniper.JuniperStructureType.MAC_VRF_VLAN;
import static org.batfish.representation.juniper.JuniperStructureType.POLICY_STATEMENT_TERM;
import static org.batfish.representation.juniper.JuniperStructureType.ROUTING_INSTANCE;
import static org.batfish.representation.juniper.LogicalSystem.MANAGEMENT_ROUTING_INSTANCE_NAME;
import static org.batfish.representation.juniper.NatPacketLocation.interfaceLocation;
import static org.batfish.representation.juniper.NatPacketLocation.routingInstanceLocation;
import static org.batfish.representation.juniper.NatPacketLocation.zoneLocation;
import static org.batfish.representation.juniper.PsFromNeighbor.toBooleanExprMany;
import static org.batfish.representation.juniper.RoutingInformationBase.RIB_IPV4_UNICAST;
import static org.batfish.representation.juniper.RoutingInstance.OSPF_INTERNAL_SUMMARY_DISCARD_METRIC;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedMap;
import com.google.common.collect.ImmutableSortedSet;
import com.google.common.collect.Iterables;
import com.google.common.collect.Lists;
import com.google.common.collect.Ordering;
import com.google.common.collect.Range;
import java.io.Serializable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Queue;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.VendorConversionException;
import org.batfish.common.Warnings;
import org.batfish.common.util.CollectionUtil;
import org.batfish.datamodel.AclAclLine;
import org.batfish.datamodel.AclIpSpace;
import org.batfish.datamodel.AclLine;
import org.batfish.datamodel.AuthenticationKey;
import org.batfish.datamodel.AuthenticationKeyChain;
import org.batfish.datamodel.BgpActivePeerConfig;
import org.batfish.datamodel.BgpAuthenticationAlgorithm;
import org.batfish.datamodel.BgpAuthenticationSettings;
import org.batfish.datamodel.BgpPassivePeerConfig;
import org.batfish.datamodel.BgpPeerConfig.Builder;
import org.batfish.datamodel.BgpProcess;
import org.batfish.datamodel.BgpTieBreaker;
import org.batfish.datamodel.Bgpv4ToEvpnVrfLeakConfig;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.ConnectedRouteMetadata;
import org.batfish.datamodel.DeviceModel;
import org.batfish.datamodel.EvpnToBgpv4VrfLeakConfig;
import org.batfish.datamodel.ExprAclLine;
import org.batfish.datamodel.FirewallSessionInterfaceInfo;
import org.batfish.datamodel.FirewallSessionInterfaceInfo.Action;
import org.batfish.datamodel.IkeKeyType;
import org.batfish.datamodel.IkePhase1Key;
import org.batfish.datamodel.IkePhase1Policy;
import org.batfish.datamodel.IkePhase1Proposal;
import org.batfish.datamodel.InactiveReason;
import org.batfish.datamodel.IntegerSpace;
import org.batfish.datamodel.Interface.Dependency;
import org.batfish.datamodel.Interface.DependencyType;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.IpAccessList;
import org.batfish.datamodel.IpSpace;
import org.batfish.datamodel.IpSpaceMetadata;
import org.batfish.datamodel.IpSpaceReference;
import org.batfish.datamodel.IpWildcard;
import org.batfish.datamodel.IpWildcardSetIpSpace;
import org.batfish.datamodel.IpsecPeerConfig;
import org.batfish.datamodel.IpsecPhase2Policy;
import org.batfish.datamodel.IpsecPhase2Proposal;
import org.batfish.datamodel.IpsecStaticPeerConfig;
import org.batfish.datamodel.IsoAddress;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.LongSpace;
import org.batfish.datamodel.MainRibVrfLeakConfig;
import org.batfish.datamodel.MultipathEquivalentAsPathMatchMode;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.PrefixRange;
import org.batfish.datamodel.PrefixSpace;
import org.batfish.datamodel.Route;
import org.batfish.datamodel.RouteFilterList;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.SnmpCommunity;
import org.batfish.datamodel.SnmpServer;
import org.batfish.datamodel.SubRange;
import org.batfish.datamodel.SwitchportEncapsulationType;
import org.batfish.datamodel.SwitchportMode;
import org.batfish.datamodel.TraceElement;
import org.batfish.datamodel.TunnelConfiguration;
import org.batfish.datamodel.UseConstantIp;
import org.batfish.datamodel.Vrf;
import org.batfish.datamodel.VrfLeakConfig;
import org.batfish.datamodel.acl.AclLineMatchExpr;
import org.batfish.datamodel.acl.MatchSrcInterface;
import org.batfish.datamodel.acl.OriginatingFromDevice;
import org.batfish.datamodel.acl.PermittedByAcl;
import org.batfish.datamodel.acl.TrueExpr;
import org.batfish.datamodel.bgp.AddressFamilyCapabilities;
import org.batfish.datamodel.bgp.BgpConfederation;
import org.batfish.datamodel.bgp.EvpnAddressFamily;
import org.batfish.datamodel.bgp.Ipv4UnicastAddressFamily;
import org.batfish.datamodel.bgp.Layer3VniConfig;
import org.batfish.datamodel.bgp.MedComparisonScope;
import org.batfish.datamodel.bgp.RouteDistinguisher;
import org.batfish.datamodel.bgp.SessionVrfScope.SpecificVrf;
import org.batfish.datamodel.bgp.community.Community;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.dataplane.rib.RibId;
import org.batfish.datamodel.isis.IsisInterfaceMode;
import org.batfish.datamodel.isis.IsisLevel;
import org.batfish.datamodel.isis.IsisProcess;
import org.batfish.datamodel.ospf.OspfMetricType;
import org.batfish.datamodel.ospf.OspfNetworkType;
import org.batfish.datamodel.ospf.OspfProcess;
import org.batfish.datamodel.packet_policy.Drop;
import org.batfish.datamodel.packet_policy.PacketMatchExpr;
import org.batfish.datamodel.packet_policy.PacketPolicy;
import org.batfish.datamodel.packet_policy.Return;
import org.batfish.datamodel.route.nh.NextHop;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.route.nh.NextHopInterface;
import org.batfish.datamodel.route.nh.NextHopIp;
import org.batfish.datamodel.route.nh.NextHopVrf;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.datamodel.routing_policy.as_path.AsPathMatchRegex;
import org.batfish.datamodel.routing_policy.as_path.InputAsPath;
import org.batfish.datamodel.routing_policy.as_path.MatchAsPath;
import org.batfish.datamodel.routing_policy.communities.CommunityIs;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchAny;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchExpr;
import org.batfish.datamodel.routing_policy.communities.CommunityNot;
import org.batfish.datamodel.routing_policy.communities.CommunitySet;
import org.batfish.datamodel.routing_policy.communities.CommunitySetMatchAll;
import org.batfish.datamodel.routing_policy.communities.CommunitySetMatchExpr;
import org.batfish.datamodel.routing_policy.communities.CommunitySetNot;
import org.batfish.datamodel.routing_policy.communities.HasCommunity;
import org.batfish.datamodel.routing_policy.communities.InputCommunities;
import org.batfish.datamodel.routing_policy.communities.LiteralCommunitySet;
import org.batfish.datamodel.routing_policy.communities.MatchCommunities;
import org.batfish.datamodel.routing_policy.communities.SetCommunities;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.BooleanExprs;
import org.batfish.datamodel.routing_policy.expr.CallExpr;
import org.batfish.datamodel.routing_policy.expr.Conjunction;
import org.batfish.datamodel.routing_policy.expr.DestinationNetwork;
import org.batfish.datamodel.routing_policy.expr.Disjunction;
import org.batfish.datamodel.routing_policy.expr.ExplicitAs;
import org.batfish.datamodel.routing_policy.expr.ExplicitPrefixSet;
import org.batfish.datamodel.routing_policy.expr.FirstMatchChain;
import org.batfish.datamodel.routing_policy.expr.LiteralAdministrativeCost;
import org.batfish.datamodel.routing_policy.expr.LiteralAsList;
import org.batfish.datamodel.routing_policy.expr.LiteralLong;
import org.batfish.datamodel.routing_policy.expr.LiteralOrigin;
import org.batfish.datamodel.routing_policy.expr.MatchLocalRouteSourcePrefixLength;
import org.batfish.datamodel.routing_policy.expr.MatchPrefixSet;
import org.batfish.datamodel.routing_policy.expr.MatchProtocol;
import org.batfish.datamodel.routing_policy.expr.MatchSourceProtocol;
import org.batfish.datamodel.routing_policy.expr.NamedPrefixSet;
import org.batfish.datamodel.routing_policy.expr.Not;
import org.batfish.datamodel.routing_policy.expr.TrackSucceeded;
import org.batfish.datamodel.routing_policy.statement.Comment;
import org.batfish.datamodel.routing_policy.statement.If;
import org.batfish.datamodel.routing_policy.statement.PrependAsPath;
import org.batfish.datamodel.routing_policy.statement.SetAdministrativeCost;
import org.batfish.datamodel.routing_policy.statement.SetDefaultPolicy;
import org.batfish.datamodel.routing_policy.statement.SetLocalPreference;
import org.batfish.datamodel.routing_policy.statement.SetOrigin;
import org.batfish.datamodel.routing_policy.statement.SetOspfMetricType;
import org.batfish.datamodel.routing_policy.statement.Statement;
import org.batfish.datamodel.routing_policy.statement.Statements;
import org.batfish.datamodel.routing_policy.statement.TraceableStatement;
import org.batfish.datamodel.tracking.TrackMethod;
import org.batfish.datamodel.tracking.TrackMethods;
import org.batfish.datamodel.transformation.Transformation;
import org.batfish.datamodel.vxlan.Layer2Vni;
import org.batfish.datamodel.vxlan.Layer3Vni;
import org.batfish.datamodel.vxlan.Vni;
import org.batfish.representation.juniper.BgpGroup.BgpGroupType;
import org.batfish.representation.juniper.BgpGroup.BgpKeepType;
import org.batfish.representation.juniper.FwTerm.Field;
import org.batfish.representation.juniper.Interface.InterfaceType;
import org.batfish.representation.juniper.Interface.VlanTaggingMode;
import org.batfish.representation.juniper.OspfInterfaceSettings.OspfInterfaceType;
import org.batfish.representation.juniper.Zone.AddressBookType;
import org.batfish.vendor.VendorConfiguration;
import org.batfish.vendor.VendorStructureId;

public final class JuniperConfiguration extends VendorConfiguration {

  public static final String ACL_NAME_COMBINED_INCOMING = "~COMBINED_INCOMING_FILTER~";

  private static final long OSPF_MAX_METRIC = 0xFFFFL;

  public static final String ACL_NAME_GLOBAL_POLICY = "~GLOBAL_SECURITY_POLICY~";

  public static final String ACL_NAME_SCREEN = "~SCREEN~";

  public static final String ACL_NAME_SCREEN_INTERFACE = "~SCREEN_INTERFACE~";

  public static final String ACL_NAME_SCREEN_ZONE = "~SCREEN_ZONE~";

  public static final String ACL_NAME_SECURITY_POLICY = "~SECURITY_POLICIES_TO~";

  /** Juniper uses AD 170 for both EBGP and IBGP routes. */
  public static final int DEFAULT_BGP_ADMIN_DISTANCE = 170;

  /** Juniper's default routing instance is called "master". */
  public static final @Nonnull String DEFAULT_ROUTING_INSTANCE_NAME = "master";

  /**
   * Junos reserves the word "default" to mean the default routing instance where a routing instance
   * is referenced, e.g. {@code firewall filter ... then routing-instance default}. It cannot be the
   * name of a configured routing instance.
   */
  public static final @Nonnull String DEFAULT_ROUTING_INSTANCE_ALIAS = "default";

  /** Normalize to VI VRF name. */
  public static @Nonnull String toVrfName(String routingInstanceName) {
    if (routingInstanceName.equals(DEFAULT_ROUTING_INSTANCE_NAME)) {
      // TODO: preserve Junos name, which is tricky. There's too much in Batfish that relies on
      // default vrf being this default.
      return Configuration.DEFAULT_VRF_NAME;
    }
    return routingInstanceName;
  }

  private static final ConnectedRouteMetadata JUNIPER_CONNECTED_ROUTE_METADATA =
      ConnectedRouteMetadata.builder().setGenerateLocalNullRouteIfDown(true).build();

  /** Do not generate any routes for a loopback address. */
  private static final ConnectedRouteMetadata JUNIPER_CONNECTED_ROUTE_METADATA_LOOPBACKS =
      ConnectedRouteMetadata.builder()
          .setGenerateLocalNullRouteIfDown(false)
          .setGenerateConnectedRoute(false)
          .setGenerateLocalRoute(false)
          .build();

  @VisibleForTesting
  static @Nonnull ConnectedRouteMetadata getJuniperConnectedRouteMetadata(
      ConcreteInterfaceAddress addr) {
    if (Prefix.LOOPBACKS.containsIp(addr.getIp())) {
      return JUNIPER_CONNECTED_ROUTE_METADATA_LOOPBACKS;
    }
    return JUNIPER_CONNECTED_ROUTE_METADATA;
  }

  public static @Nonnull String computeFirewallFilterTermName(
      @Nonnull String filterName, @Nonnull String termName) {
    return String.format("%s %s", filterName, termName);
  }

  public static @Nonnull String computeSecurityPolicyTermName(
      @Nonnull String policyName, @Nonnull String termName) {
    return String.format("%s %s", policyName, termName);
  }

  public static @Nonnull String computePolicyStatementTermName(
      @Nonnull String policyStatementName, @Nonnull String termName) {
    return String.format("%s term %s", policyStatementName, termName);
  }

  @VisibleForTesting
  public static @Nonnull String computeConditionTrackName(@Nonnull String conditionName) {
    return String.format("~CONDITION~%s", conditionName);
  }

  @VisibleForTesting
  public static TraceElement matchingFirewallFilter(String filename, String filterName) {
    return TraceElement.builder()
        .add("Matched ")
        .add(
            String.format(
                "%s %s", JuniperStructureType.FIREWALL_FILTER.getDescription(), filterName),
            firewallFilterVendorStructureId(filename, filterName))
        .build();
  }

  /** Returns a trace element for a firewall filter term for the given test config. */
  @VisibleForTesting
  public static TraceElement matchingFirewallFilterTerm(
      String filename, String filterName, String termName) {
    return matchedTraceElement(
        termName, firewallFilterTermVendorStructureId(filename, filterName, termName));
  }

  private static VendorStructureId firewallFilterVendorStructureId(
      String filename, String filterName) {
    return new VendorStructureId(
        filename, JuniperStructureType.FIREWALL_FILTER.getDescription(), filterName);
  }

  public static TraceElement matchedTraceElement(String name, VendorStructureId vsId) {
    return TraceElement.builder().add("Matched ").add(name, vsId).build();
  }

  public static VendorStructureId firewallFilterTermVendorStructureId(
      String filename, String filterName, String termName) {
    return new VendorStructureId(
        filename,
        JuniperStructureType.FIREWALL_FILTER_TERM.getDescription(),
        computeFirewallFilterTermName(filterName, termName));
  }

  /** Returns a trace element for a security policy term for the given test config. */
  @VisibleForTesting
  public static TraceElement matchingSecurityPolicyTerm(
      String filename, String policyName, String termName) {
    return matchedTraceElement(
        termName, securityPolicyTermVendorStructureId(filename, policyName, termName));
  }

  public static VendorStructureId securityPolicyTermVendorStructureId(
      String filename, String policyName, String termName) {
    return new VendorStructureId(
        filename,
        JuniperStructureType.SECURITY_POLICY_TERM.getDescription(),
        computeSecurityPolicyTermName(policyName, termName));
  }

  private static TraceElement matchingAbstractTerm(
      JuniperStructureType aclType, String filename, String filterName, String termName) {
    return matchedTraceElement(
        termName, abstractTermVendorStructureId(aclType, filename, filterName, termName));
  }

  private static VendorStructureId abstractTermVendorStructureId(
      JuniperStructureType aclType, String filename, String filterName, String termName) {
    if (aclType == JuniperStructureType.FIREWALL_FILTER) {
      return firewallFilterTermVendorStructureId(filename, filterName, termName);
    }
    assert aclType == JuniperStructureType.SECURITY_POLICY;
    return securityPolicyTermVendorStructureId(filename, filterName, termName);
  }

  // See
  // https://www.juniper.net/documentation/en_US/junos/topics/reference/configuration-statement/hello-interval-edit-protocols-ospf.html
  static final int DEFAULT_NBMA_HELLO_INTERVAL = 30;

  static final int DEFAULT_HELLO_INTERVAL = 10;

  // Default dead interval is hello interval times 4
  static int OSPF_DEAD_INTERVAL_HELLO_MULTIPLIER = 4;

  // See
  // https://www.juniper.net/documentation/en_US/junos/topics/reference/configuration-statement/dead-interval-edit-protocols-ospf.html
  static final int DEFAULT_NBMA_DEAD_INTERVAL =
      OSPF_DEAD_INTERVAL_HELLO_MULTIPLIER * DEFAULT_NBMA_HELLO_INTERVAL;

  static final int DEFAULT_DEAD_INTERVAL =
      OSPF_DEAD_INTERVAL_HELLO_MULTIPLIER * DEFAULT_HELLO_INTERVAL;

  private static final BgpAuthenticationAlgorithm DEFAULT_BGP_AUTHENTICATION_ALGORITHM =
      BgpAuthenticationAlgorithm.HMAC_SHA_1_96;

  private static final String DEFAULT_BGP_EXPORT_POLICY_NAME = "~DEFAULT_BGP_EXPORT_POLICY~";

  private static final String DEFAULT_BGP_IMPORT_POLICY_NAME = "~DEFAULT_BGP_IMPORT_POLICY~";

  private static final String DEFAULT_PSEUDO_PROTOCOL_IMPORT_POLICY_NAME =
      "~DEFAULT_PSEUDO_PROTOCOL_IMPORT_POLICY~";

  private static final String DEFAULT_ACCEPT_POLICY_NAME = "~DEFAULT_ACCEPT_POLICY~";

  /** The media MTU of an irb, which is also its protocol MTU when its VLAN has no port. */
  private static final int DEFAULT_IRB_MTU = 1514;

  private static final int ETHERNET_HEADER_BYTES = 14;

  private static final String DEFAULT_REJECT_POLICY_NAME = "~DEFAULT_REJECT_POLICY~";

  private static final Map<RoutingProtocol, String> DEFAULT_IMPORT_POLICIES =
      ImmutableMap.<RoutingProtocol, String>builder()
          .put(RoutingProtocol.CONNECTED, DEFAULT_PSEUDO_PROTOCOL_IMPORT_POLICY_NAME)
          .put(RoutingProtocol.LOCAL, DEFAULT_PSEUDO_PROTOCOL_IMPORT_POLICY_NAME)
          .put(RoutingProtocol.AGGREGATE, DEFAULT_PSEUDO_PROTOCOL_IMPORT_POLICY_NAME)
          .put(RoutingProtocol.STATIC, DEFAULT_PSEUDO_PROTOCOL_IMPORT_POLICY_NAME)
          .put(RoutingProtocol.BGP, DEFAULT_BGP_IMPORT_POLICY_NAME)
          .put(RoutingProtocol.IBGP, DEFAULT_BGP_IMPORT_POLICY_NAME)
          .build();

  private static final IntegerSpace ALL_VLANS = IntegerSpace.of(Range.closed(1, 4094));

  @VisibleForTesting public static final int DEFAULT_ISIS_COST = 10;
  // Junos defaults on point-to-point interfaces and on LAN interfaces that are not the DIS. The DIS
  // uses 3s and 9s, which conversion cannot apply since it does not know which router is the DIS.
  // https://www.juniper.net/documentation/us/en/software/junos/cli-reference/topics/ref/statement/hold-time-edit-protocols-isis.html
  private static final int DEFAULT_ISIS_HELLO_INTERVAL = 9;
  private static final int DEFAULT_ISIS_HOLD_TIME = 27;

  /** Maximum IS-IS route cost if wide-metrics-only is not set */
  @VisibleForTesting static final int MAX_ISIS_COST_WITHOUT_WIDE_METRICS = 63;

  private static final String FIRST_LOOPBACK_INTERFACE_NAME = "lo0";

  Configuration _c;

  /** Map of policy name to routing instances referenced in the policy, in the order they appear */
  private transient Map<String, List<String>> _vrfReferencesInPolicies;

  private transient Set<String> _namedCommunitiesUsedForSet;

  private final Map<String, NodeDevice> _nodeDevices;

  private ConfigurationFormat _vendor;

  private Map<String, LogicalSystem> _logicalSystems;

  private LogicalSystem _masterLogicalSystem;

  private final Map<String, VlanReference> _indirectAccessPorts;

  /** A VLAN name in the {@code vlan members} of {@code port}, a unit or a unit of a range. */
  private record PortVlanNameReference(Interface port, VlanReference vlan, int line)
      implements Serializable {}

  private final List<PortVlanNameReference> _portVlanNameReferences;

  public JuniperConfiguration() {
    _logicalSystems = new TreeMap<>();
    _masterLogicalSystem = new LogicalSystem("");
    _nodeDevices = new TreeMap<>();
    _indirectAccessPorts = new HashMap<>();
    _portVlanNameReferences = new ArrayList<>();
    // Create and then self-reference the default routing instance.
    defineSingleLineStructure(ROUTING_INSTANCE, DEFAULT_ROUTING_INSTANCE_NAME, 0);
    referenceStructure(
        ROUTING_INSTANCE,
        DEFAULT_ROUTING_INSTANCE_NAME,
        JuniperStructureUsage.ROUTING_INSTANCE_SELF_REFERENCE,
        0);
  }

  public void addPortVlanNameReference(Interface port, VlanReference vlan, int line) {
    _portVlanNameReferences.add(new PortVlanNameReference(port, vlan, line));
  }

  /**
   * Records the references of ports to VLAN names. A name refers to the VLAN of the port's routing
   * instance if the instance has one so named, and otherwise to a global VLAN. A member of an
   * interface range is in the routing instance of each port that inherits it, so this must run
   * after the ranges are expanded.
   */
  private void referencePortVlanNames() {
    Map<VlanReference, Set<RoutingInstance>> portInstances = new IdentityHashMap<>();
    Stream.concat(Stream.of(_masterLogicalSystem), _logicalSystems.values().stream())
        .flatMap(ls -> ls.getInterfaces().values().stream())
        .flatMap(iface -> iface.getUnits().values().stream())
        .filter(unit -> unit.getEthernetSwitching() != null)
        .forEach(unit -> {
          for (VlanMember member : unit.getEthernetSwitching().getVlanMembers()) {
            if (member instanceof VlanReference vlan) {
              portInstances
                  .computeIfAbsent(vlan, v -> new HashSet<>())
                  .add(unit.getRoutingInstance());
            }
          }
        });
    for (PortVlanNameReference reference : _portVlanNameReferences) {
      String name = reference.vlan().getName();
      // A range may have no ports, and a port's own `vlan members` override those of a range.
      Set<RoutingInstance> instances =
          portInstances.getOrDefault(
              reference.vlan(), ImmutableSet.of(reference.port().getRoutingInstance()));
      for (RoutingInstance instance : instances) {
        if (instance.getMacVrfVlans().containsKey(name)) {
          referenceStructure(
              MAC_VRF_VLAN,
              String.format("%s %s", instance.getName(), name),
              JuniperStructureUsage.INTERFACE_VLAN,
              reference.line());
        } else {
          referenceStructure(
              JuniperStructureType.VLAN,
              name,
              JuniperStructureUsage.INTERFACE_VLAN,
              reference.line());
        }
      }
    }
  }

  @Nonnull
  Set<String> getOrCreateNamedCommunitiesUsedForSet() {
    if (_namedCommunitiesUsedForSet == null) {
      _namedCommunitiesUsedForSet = new HashSet<>();
    }
    return _namedCommunitiesUsedForSet;
  }

  private NavigableMap<String, AuthenticationKeyChain> convertAuthenticationKeyChains(
      Map<String, JuniperAuthenticationKeyChain> juniperAuthenticationKeyChains) {
    NavigableMap<String, AuthenticationKeyChain> authenticationKeyChains = new TreeMap<>();
    for (Entry<String, JuniperAuthenticationKeyChain> keyChainEntry :
        juniperAuthenticationKeyChains.entrySet()) {
      JuniperAuthenticationKeyChain juniperAuthenticationKeyChain = keyChainEntry.getValue();
      AuthenticationKeyChain authenticationKeyChain =
          new AuthenticationKeyChain(juniperAuthenticationKeyChain.getName());
      authenticationKeyChain.setDescription(juniperAuthenticationKeyChain.getDescription());
      authenticationKeyChain.setTolerance(juniperAuthenticationKeyChain.getTolerance());
      for (Entry<String, JuniperAuthenticationKey> keyEntry :
          juniperAuthenticationKeyChain.getKeys().entrySet()) {
        JuniperAuthenticationKey juniperAuthenticationKey = keyEntry.getValue();
        AuthenticationKey authenticationKey =
            new AuthenticationKey(juniperAuthenticationKey.getName());
        authenticationKey.setIsisAuthenticationAlgorithm(
            juniperAuthenticationKey.getIsisAuthenticationAlgorithm());
        authenticationKey.setIsisOption(juniperAuthenticationKey.getIsisOption());
        authenticationKey.setSecret(juniperAuthenticationKey.getSecret());
        authenticationKey.setStartTime(juniperAuthenticationKey.getStartTime());
        authenticationKeyChain.getKeys().put(keyEntry.getKey(), authenticationKey);
      }
      authenticationKeyChains.put(keyChainEntry.getKey(), authenticationKeyChain);
    }
    return authenticationKeyChains;
  }

  private static @Nonnull org.batfish.datamodel.BgpProcess.Builder bgpProcessBuilder() {
    return org.batfish.datamodel.BgpProcess.builder()
        .setEbgpAdminCost(DEFAULT_BGP_ADMIN_DISTANCE)
        .setIbgpAdminCost(DEFAULT_BGP_ADMIN_DISTANCE)
        .setLocalAdminCost(DEFAULT_BGP_ADMIN_DISTANCE) /* local admin not relevant for JunOS. */
        // following most likely not relevant for JunOS.
        .setLocalOriginationTypeTieBreaker(NO_PREFERENCE)
        .setNetworkNextHopIpTieBreaker(HIGHEST_NEXT_HOP_IP)
        .setRedistributeNextHopIpTieBreaker(HIGHEST_NEXT_HOP_IP);
  }

  private @Nullable BgpProcess createBgpProcess(RoutingInstance routingInstance) {
    BgpGroup mg = routingInstance.getMasterBgpGroup();
    if (firstNonNull(mg.getDisable(), Boolean.FALSE)) {
      return null;
    }
    initDefaultBgpExportPolicy();
    initDefaultBgpImportPolicy();
    // On Junos, BGP routes only have one administrative distance.
    int bgpAdmin = firstNonNull(mg.getPreference(), DEFAULT_BGP_ADMIN_DISTANCE);
    BgpProcess proc =
        bgpProcessBuilder()
            .setRouterId(getRouterId(routingInstance))
            .setEbgpAdminCost(bgpAdmin)
            .setIbgpAdminCost(bgpAdmin)
            .build();
    // Junos compares the MEDs of paths with no AS outside the confederation by default.
    proc.setMedComparisonScope(
        routingInstance.getBgpAlwaysCompareMed()
            ? MedComparisonScope.ALWAYS
            : MedComparisonScope.NEIGHBOR_AS_OR_CONFEDERATION);
    if (routingInstance.getBgpCompareClusterLengthBeforeOriginatorId()) {
      proc.setTieBreaker(BgpTieBreaker.CLUSTER_LIST_LENGTH);
    } else if (routingInstance.getBgpExternalRouterId()) {
      proc.setTieBreaker(BgpTieBreaker.ROUTER_ID);
    }

    // https://www.juniper.net/documentation/us/en/software/junos/bgp/topics/topic-map/basic-routing-policies.html#id-conditional-advertisement-and-import-policy-routing-table-with-certain-match-conditions
    // TODO: To avoid unnecessary route re-evaluation, only record conditions actually used by BGP
    //       export policies. In practice, though, conditions are unlikely to be defined unless they
    //       are used in some export policy.
    if (!_masterLogicalSystem.getConditions().isEmpty()) {
      proc.setTracks(
          _masterLogicalSystem.getConditions().keySet().stream()
              .map(JuniperConfiguration::computeConditionTrackName)
              .collect(ImmutableSet.toImmutableSet()));
    }

    boolean multipathEbgp = false;
    boolean multipathIbgp = false;
    boolean multipathMultipleAs = false;
    boolean multipathEbgpSet = false;
    boolean multipathIbgpSet = false;
    boolean multipathMultipleAsSet = false;

    if (mg.getLocalAs() == null) {
      Long routingInstanceAs = routingInstance.getAs();
      if (routingInstanceAs == null) {
        routingInstanceAs = _masterLogicalSystem.getDefaultRoutingInstance().getAs();
      }
      if (routingInstanceAs != null) {
        mg.setLocalAs(routingInstanceAs);
      }
    }

    // Global confederation config
    Long confederation = routingInstance.getConfederation();
    if (confederation != null && !routingInstance.getConfederationMembers().isEmpty()) {
      proc.setConfederation(
          new BgpConfederation(confederation, routingInstance.getConfederationMembers()));
    }

    // Set default authentication algorithm if missing
    if (mg.getAuthenticationAlgorithm() == null) {
      mg.setAuthenticationAlgorithm(DEFAULT_BGP_AUTHENTICATION_ALGORITHM);
    }
    for (IpBgpGroup ig : routingInstance.getIpBgpGroups().values()) {
      ig.cascadeInheritance();
    }

    /*
     * For new BGP advertisements, i.e. those that are created from non-BGP
     * routes, an origin code must be set. By default, Juniper sets the origin
     * code to IGP.
     */
    If setOriginForNonBgp =
        new If(
            new MatchProtocol(RoutingProtocol.BGP, RoutingProtocol.IBGP),
            ImmutableList.of(),
            ImmutableList.of(new SetOrigin(new LiteralOrigin(OriginType.IGP, null))));

    /*
     * Juniper allows setting BGP communities for static routes. Rather than add communities to VI
     * routes, add statements to peer export policies that set the appropriate communities.
     */
    List<If> staticRouteCommunitySetters = getStaticRouteCommunitySetters(routingInstance);
    // Likewise, VI static routes have no AS path: prepend it on export.
    List<If> staticRouteAsPathSetters = getStaticRouteAsPathSetters(routingInstance);

    String evpnImportPolicyName = buildEvpnRouteTargetImportPolicy(routingInstance);

    for (Entry<Prefix, IpBgpGroup> e : routingInstance.getIpBgpGroups().entrySet()) {
      Prefix prefix = e.getKey();
      IpBgpGroup ig = e.getValue();
      Builder<?, ?> neighbor;
      Ipv4UnicastAddressFamily.Builder ipv4AfBuilder = Ipv4UnicastAddressFamily.builder();

      boolean ibgp;
      if (ig.getType() == BgpGroupType.EXTERNAL) {
        ibgp = false;
        if (ig.getPeerAs() != null && ig.getPeerAs().equals(ig.getLocalAs())) {
          _w.fatalRedFlag(
              "Error in neighbor %s of group %s. External peer's AS (%s) must not be the same as"
                  + " the local AS (%s).",
              prefix.getStartIp(), ig.getGroupName(), ig.getPeerAs(), ig.getLocalAs());
        }
      } else if (ig.getType() == BgpGroupType.INTERNAL) {
        ibgp = true;
        if (ig.getPeerAs() != null && !ig.getPeerAs().equals(ig.getLocalAs())) {
          _w.fatalRedFlag(
              "Error in neighbor %s of group %s. Internal peer's AS (%s) must be the same as local"
                  + " AS (%s).",
              prefix.getStartIp(), ig.getGroupName(), ig.getPeerAs(), ig.getLocalAs());
        }
      } else {
        if (ig.getPeerAs() == null) {
          // type is external by default unless a peer-as is defined
          ibgp = false;
        } else {
          ibgp = ig.getPeerAs().equals(ig.getLocalAs());
        }
      }

      if (!ibgp && ig.getPeerAs() == null) {
        _w.fatalRedFlag(
            "Error in neighbor %s of group %s. Peer AS number must be configured for an external"
                + " peer.",
            prefix.getStartIp(), ig.getGroupName());
      }

      Long remoteAs = ibgp ? ig.getLocalAs() : ig.getPeerAs();

      if (ig.getDynamic()) {
        neighbor =
            BgpPassivePeerConfig.builder()
                .setPeerPrefix(prefix)
                .setRemoteAsns(
                    Optional.ofNullable(remoteAs).map(LongSpace::of).orElse(ALL_AS_NUMBERS));
      } else {
        neighbor =
            BgpActivePeerConfig.builder()
                .setPeerAddress(prefix.getStartIp())
                .setRemoteAsns(
                    Optional.ofNullable(remoteAs).map(LongSpace::of).orElse(LongSpace.EMPTY));
      }
      neighbor.setDescription(ig.getDescription());

      // route reflection
      Ip declaredClusterId = ig.getClusterId();
      if (declaredClusterId != null) {
        ipv4AfBuilder.setRouteReflectorClient(true);
        neighbor.setClusterId(declaredClusterId.asLong());
      } else {
        neighbor.setClusterId(getRouterId(routingInstance).asLong());
      }

      neighbor.setConfederation(routingInstance.getConfederation());

      // multipath multiple-as
      if (!ibgp) {
        // Do not include iBGP peer [groups] in this computation: multiple-as only matters for
        // eBGP multipath (in iBGP, the next AS is always the same, and iBGP routes are always
        // worse than eBGP routes).
        //
        // As the iBGP setting does not matter, don't look for conflicts with it. We have seen
        // it set 'inconsistently' in real configs.
        boolean currentGroupMultipathMultipleAs = ig.getMultipathMultipleAs();
        if (multipathMultipleAsSet && currentGroupMultipathMultipleAs != multipathMultipleAs) {
          _w.redFlag(
              "Currently do not support mixed multipath-multiple-as/non-multipath-multiple-as bgp"
                  + "groups on Juniper - FORCING NON-MULTIPATH-MULTIPLE-AS");
          multipathMultipleAs = false;
        } else {
          multipathMultipleAs = currentGroupMultipathMultipleAs;
          multipathMultipleAsSet = true;
        }
      }

      String authenticationKeyChainName = ig.getAuthenticationKeyChainName();
      if (ig.getAuthenticationKeyChainName() != null) {
        if (!_c.getAuthenticationKeyChains().containsKey(authenticationKeyChainName)) {
          authenticationKeyChainName = null;
        } else if (ig.getAuthenticationKey() != null) {
          _w.redFlag(
              "Both authentication-key and authentication-key-chain specified for neighbor "
                  + ig.getRemoteAddress());
        }
      }
      BgpAuthenticationSettings bgpAuthenticationSettings = new BgpAuthenticationSettings();
      bgpAuthenticationSettings.setAuthenticationAlgorithm(ig.getAuthenticationAlgorithm());
      bgpAuthenticationSettings.setAuthenticationKey(ig.getAuthenticationKey());
      bgpAuthenticationSettings.setAuthenticationKeyChainName(authenticationKeyChainName);
      neighbor.setAuthenticationSettings(bgpAuthenticationSettings);
      Boolean ebgpMultihop = ig.getEbgpMultihop();
      if (ebgpMultihop == null) {
        ebgpMultihop = false;
      }
      neighbor.setEbgpMultihop(ebgpMultihop);
      neighbor.setEnforceFirstAs(firstNonNull(ig.getEnforceFirstAs(), Boolean.FALSE));

      // Check for loops in the following order:
      Integer loops =
          Stream.of(
                  ig.getLoops(),
                  routingInstance.getLoops(),
                  _masterLogicalSystem.getDefaultRoutingInstance().getLoops(),
                  0)
              .filter(Objects::nonNull)
              .findFirst()
              .get();

      boolean allowLocalAsIn = loops > 0;
      AddressFamilyCapabilities.Builder ipv4AfSettingsBuilder = AddressFamilyCapabilities.builder();

      // add-path
      AddPath addPath = ig.getAddPath();
      if (addPath != null) {
        ipv4AfSettingsBuilder.setAdditionalPathsReceive(addPath.getReceive());
        AddPathSend send = addPath.getSend();
        if (send != null) {
          if (send.getPathCount() != null) {
            // path count must be set for add-path send to be enabled on Juniper
            ipv4AfSettingsBuilder.setAdditionalPathsSend(true);
            // TODO: Datamodel property additionalPathsSelectAll needs to be split into at least:
            //       1. select all paths
            //       - use if Juniper path-selection-mode is ALL_PATHS, or neither
            // path-selection-mode
            //         nor multipath is set
            //       2. select all ECMP-best paths
            //       - use if Juniper path-selection-mode is EQUAL_COST_PATHS, or multipath is set
            ipv4AfSettingsBuilder.setAdditionalPathsSelectAll(true);
            // TODO: implement max additional-paths to send in datamodel and populate here
          } else {
            _w.redFlagf(
                "add-path send disabled because add-path send path-count not configured for"
                    + " neighbor %s",
                prefix);
          }
        }
      }
      // `then add-path send-count` in an export policy is silently ignored by Junos unless add-path
      // send is enabled at the BGP group/neighbor level. Warn if an export policy uses it but this
      // neighbor does not have add-path send enabled (path-count set).
      boolean addPathSendEnabled =
          addPath != null && addPath.getSend() != null && addPath.getSend().getPathCount() != null;
      if (!addPathSendEnabled) {
        warnUnreachableAddPathSendCount(ig.getExportPolicies(), prefix);
      }
      ipv4AfSettingsBuilder.setAllowLocalAsIn(allowLocalAsIn);
      Boolean advertisePeerAs = ig.getAdvertisePeerAs();
      if (advertisePeerAs == null) {
        advertisePeerAs = false;
      }
      ipv4AfSettingsBuilder.setAllowRemoteAsOut(
          advertisePeerAs ? EXCEPT_RECEIVED_FROM : EXCEPT_FIRST);
      Boolean advertiseExternal = ig.getAdvertiseExternal();
      if (advertiseExternal == null) {
        advertiseExternal = false;
      }
      ipv4AfSettingsBuilder.setAdvertiseExternal(advertiseExternal);
      Boolean advertiseInactive = ig.getAdvertiseInactive();
      if (advertiseInactive == null) {
        advertiseInactive = false;
      }
      ipv4AfSettingsBuilder.setAdvertiseInactive(advertiseInactive);
      neighbor.setGroup(ig.getGroupName());

      // import policies
      String peerImportPolicyName =
          generatedBgpPeerImportPolicyName(
              routingInstance.getName(), ig.getRemoteAddress().toString());
      ipv4AfBuilder.setImportPolicy(peerImportPolicyName);
      RoutingPolicy peerImportPolicy = new RoutingPolicy(peerImportPolicyName, _c);
      _c.getRoutingPolicies().put(peerImportPolicyName, peerImportPolicy);
      // default import policy is to accept
      peerImportPolicy.getStatements().add(new SetDefaultPolicy(DEFAULT_BGP_IMPORT_POLICY_NAME));
      peerImportPolicy.getStatements().add(Statements.SetDefaultActionAccept.toStaticStatement());
      if (ig.getPreference() != null && ig.getPreference() != bgpAdmin) {
        peerImportPolicy
            .getStatements()
            .add(new SetAdministrativeCost(new LiteralAdministrativeCost(ig.getPreference())));
      }
      List<BooleanExpr> importPolicyCalls = new ArrayList<>();
      ig.getImportPolicies()
          .forEach(importPolicyName -> {
            PolicyStatement importPolicy =
                _masterLogicalSystem.getPolicyStatements().get(importPolicyName);
            if (importPolicy != null) {
              BooleanExpr callPolicy = toPolicyCall(importPolicyName);
              importPolicyCalls.add(callPolicy);
            }
          });
      If peerImportPolicyConditional = new If();
      FirstMatchChain importPolicyChain = new FirstMatchChain(importPolicyCalls);
      peerImportPolicyConditional.setGuard(importPolicyChain);
      peerImportPolicy.getStatements().add(peerImportPolicyConditional);
      peerImportPolicyConditional
          .getTrueStatements()
          .add(Statements.ExitAccept.toStaticStatement());
      peerImportPolicyConditional
          .getFalseStatements()
          .add(Statements.ExitReject.toStaticStatement());

      // Apply rib groups
      if (ig.getRibGroup() != null
          && _masterLogicalSystem.getRibGroups().containsKey(ig.getRibGroup())) {
        neighbor.setAppliedRibGroup(
            toRibGroup(
                _masterLogicalSystem.getRibGroups().get(ig.getRibGroup()),
                ibgp ? RoutingProtocol.IBGP : RoutingProtocol.BGP,
                _c,
                routingInstance.getName(),
                _w));
      }

      // export policies
      String peerExportPolicyName =
          generatedBgpPeerExportPolicyName(
              routingInstance.getName(), ig.getRemoteAddress().toString());
      ipv4AfBuilder.setExportPolicy(peerExportPolicyName);
      RoutingPolicy peerExportPolicy = new RoutingPolicy(peerExportPolicyName, _c);
      _c.getRoutingPolicies().put(peerExportPolicyName, peerExportPolicy);
      peerExportPolicy.getStatements().add(new SetDefaultPolicy(DEFAULT_BGP_EXPORT_POLICY_NAME));
      applyLocalRoutePolicy(routingInstance, peerExportPolicy);

      // Add route modifier statements
      peerExportPolicy.getStatements().add(setOriginForNonBgp);
      peerExportPolicy.getStatements().addAll(staticRouteCommunitySetters);
      peerExportPolicy.getStatements().addAll(staticRouteAsPathSetters);
      if (ig.getLocalPreference() != null) {
        peerExportPolicy
            .getStatements()
            .add(new SetLocalPreference(new LiteralLong(ig.getLocalPreference())));
      }
      if (ig.isRemovePrivateAllNoPeerLoopCheck()) {
        peerExportPolicy.getStatements().add(Statements.RemovePrivateAs.toStaticStatement());
      } else if (ig.isRemovePrivateBare()) {
        peerExportPolicy.getStatements().add(Statements.RemoveLeadingPrivateAs.toStaticStatement());
      }

      List<BooleanExpr> exportPolicyCalls = new ArrayList<>();
      ig.getExportPolicies()
          .forEach(exportPolicyName -> {
            PolicyStatement exportPolicy =
                _masterLogicalSystem.getPolicyStatements().get(exportPolicyName);
            if (exportPolicy != null) {
              BooleanExpr callPolicy = toPolicyCall(exportPolicyName);
              exportPolicyCalls.add(callPolicy);
            }
          });
      If peerExportPolicyConditional = new If();
      FirstMatchChain exportPolicyChain = new FirstMatchChain(exportPolicyCalls);
      peerExportPolicyConditional.setGuard(exportPolicyChain);
      peerExportPolicyConditional
          .getTrueStatements()
          .add(Statements.ExitAccept.toStaticStatement());
      peerExportPolicyConditional
          .getFalseStatements()
          .add(Statements.ExitReject.toStaticStatement());
      peerExportPolicy.getStatements().add(peerExportPolicyConditional);

      // inherit local-as
      neighbor.setLocalAs(ig.getLocalAs());
      if (ig.getLocalAs() == null) {
        _w.redFlag("Missing local-as for neighbor: " + ig.getRemoteAddress());
        continue;
      }
      // A group's own local-as that is neither the instance's AS, a member AS, nor the
      // confederation AS takes the session out of the confederation: it is a plain eBGP session
      // from that AS, so a peer-as equal to the confederation AS must not read as iBGP across the
      // boundary.
      Long confederationAsn = routingInstance.getConfederation();
      Long instanceAs =
          routingInstance.getAs() != null
              ? routingInstance.getAs()
              : _masterLogicalSystem.getDefaultRoutingInstance().getAs();
      if (confederationAsn != null
          && !Objects.equals(ig.getLocalAs(), instanceAs)
          && !ig.getLocalAs().equals(confederationAsn)
          && !routingInstance.getConfederationMembers().contains(ig.getLocalAs())) {
        neighbor.setConfederation(null);
      }

      // Warn if configured to prepend global-as, plus global-as and local-as both exist
      boolean prependGlobalAs = !ibgp && !firstNonNull(ig.getNoPrependGlobalAs(), Boolean.FALSE);
      if (prependGlobalAs
          && mg.getLocalAs() != null
          && mg.getLocalAs().longValue() != ig.getLocalAs().longValue()) {
        _w.redFlag("Unimplemented: prepending both local-as and global-as for BGP routes");
      }

      /* Inherit multipath */
      if (ibgp) {
        boolean currentGroupMultipathIbgp = ig.getMultipath();
        if (multipathIbgpSet && currentGroupMultipathIbgp != multipathIbgp) {
          _w.redFlag(
              "Currently do not support mixed iBGP multipath/non-multipath bgp groups on Juniper "
                  + "- FORCING NON-MULTIPATH IBGP");
          multipathIbgp = false;
        } else {
          multipathIbgp = currentGroupMultipathIbgp;
          multipathIbgpSet = true;
        }
      } else {
        boolean currentGroupMultipathEbgp = ig.getMultipath();
        if (multipathEbgpSet && currentGroupMultipathEbgp != multipathEbgp) {
          _w.redFlag(
              "Currently do not support mixed eBGP multipath/non-multipath bgp groups on Juniper "
                  + "- FORCING NON-MULTIPATH EBGP");
          multipathEbgp = false;
        } else {
          multipathEbgp = currentGroupMultipathEbgp;
          multipathEbgpSet = true;
        }
      }

      // TODO: implement better behavior than setting default metric to 0
      neighbor.setDefaultMetric(0);

      // TODO: find out if there is a juniper equivalent of cisco
      // send-community
      ipv4AfSettingsBuilder.setSendCommunity(true).setSendExtendedCommunity(true);

      // inherit update-source
      neighbor.setLocalIp(ig.getLocalAddress());
      // forwarding-context: resolve the VRF from which the BGP TCP session is sourced
      String forwardingContext = ig.getForwardingContext();
      if (forwardingContext != null) {
        neighbor.setSessionVrfScope(
            new SpecificVrf(
                forwardingContext.equals(DEFAULT_ROUTING_INSTANCE_NAME)
                    ? Configuration.DEFAULT_VRF_NAME
                    : forwardingContext));
      }
      neighbor.setBgpProcess(proc);
      // IPv4 unicast is active unless 'family' statements apply and none of them includes it
      if (!Boolean.FALSE.equals(ig.getInetUnicastAf())) {
        neighbor.setIpv4UnicastAddressFamily(
            ipv4AfBuilder.setAddressFamilyCapabilities(ipv4AfSettingsBuilder.build()).build());
      }

      // EVPN address family — set when 'family evpn signaling' applies to the neighbor
      if (Boolean.TRUE.equals(ig.getEvpnAf())) {
        EvpnAddressFamily.Builder evpnAfBuilder =
            EvpnAddressFamily.builder()
                .setPropagateUnmatched(true)
                .setAddressFamilyCapabilities(
                    AddressFamilyCapabilities.builder()
                        .setSendCommunity(true)
                        .setSendExtendedCommunity(true)
                        .build())
                .setL2Vnis(convertL2VniConfigs(routingInstance))
                .setL3Vnis(convertL3VniConfigs())
                .setExportPolicy(
                    evpnPeerExportPolicy(routingInstance, ig, ibgp, peerExportPolicyName))
                .setRouteReflectorClient(
                    firstNonNull(ig.getClusterId(), routingInstance.getRouterId()) != null
                        && ig.getClusterId() != null);
        // NVE IP from vtep-source-interface
        SwitchOptions so = _masterLogicalSystem.getSwitchOptions();
        if (so != null && so.getVtepSourceInterface() != null) {
          org.batfish.datamodel.Interface viIface =
              _c.getAllInterfaces().get(so.getVtepSourceInterface());
          if (viIface != null && viIface.getConcreteAddress() != null) {
            evpnAfBuilder.setNveIp(viIface.getConcreteAddress().getIp());
          }
        }
        if (ig.getKeep() != BgpKeepType.ALL) {
          evpnAfBuilder.setImportPolicy(evpnImportPolicyName);
        }
        neighbor.setEvpnAddressFamily(evpnAfBuilder.build());
      }

      neighbor.build();
    }
    proc.setMultipathEbgp(multipathEbgp);
    proc.setMultipathIbgp(multipathIbgp);
    MultipathEquivalentAsPathMatchMode multipathEquivalentAsPathMatchMode =
        multipathMultipleAs
            ? MultipathEquivalentAsPathMatchMode.PATH_LENGTH
            : MultipathEquivalentAsPathMatchMode.FIRST_AS;
    proc.setMultipathEquivalentAsPathMatchMode(multipathEquivalentAsPathMatchMode);

    return proc;
  }

  /**
   * Returns the source address used for outgoing packets.
   *
   * <p>Assumes that VI interfaces have been created in {@code c}.
   */
  // Docs:
  // https://www.juniper.net/documentation/us/en/software/junos/transport-ip/topics/ref/statement/default-address-selection-edit-system.html
  // 1. Use lo0 interfaces (in the same VRF) if the address is NOT 127.0.0.1
  // 2. Use primary interface
  @VisibleForTesting
  static @Nonnull Optional<Ip> getDefaultSourceAddress(
      RoutingInstance routingInstance, Configuration c) {
    Optional<Interface> loopback =
        routingInstance.getInterfaces().values().stream()
            .filter(iface ->
                iface.isUnit()
                    && c.getAllInterfaces().get(iface.getName()).getActive()
                    && iface.getName().startsWith(FIRST_LOOPBACK_INTERFACE_NAME))
            // should be at most one: Junos has only lo0 (no lo1) and only one unit in a
            // routing instance
            .findAny();

    if (loopback.isPresent()) {
      Optional<Ip> primaryAddress = getDefaultSourceAddress(loopback.get());
      if (primaryAddress.isPresent()) {
        return primaryAddress;
      }
    }

    Optional<Interface> primaryInterface = getPrimaryInterface(routingInstance, c);
    if (primaryInterface.isPresent()) {
      Optional<Ip> primaryAddress = getDefaultSourceAddress(primaryInterface.get());
      if (primaryAddress.isPresent()) {
        return primaryAddress;
      }
    }
    return Optional.empty();
  }

  /**
   * Returns the primary interface of this routing instance.
   *
   * <p>Assumes that VI interfaces have been created in {@code c}.
   */
  @VisibleForTesting
  static @Nonnull Optional<Interface> getPrimaryInterface(
      RoutingInstance routingInstance, Configuration c) {
    Optional<Interface> explicitPrimary =
        routingInstance.getInterfaces().values().stream()
            .filter(iface ->
                iface.isUnit()
                    && firstNonNull(iface.getPrimary(), false)
                    && c.getAllInterfaces().get(iface.getName()).getActive())
            .min(
                Comparator.comparing(
                    Interface::getName)); // there should be only one; sorting just in case
    if (explicitPrimary.isPresent()) {
      return explicitPrimary;
    }

    // In the absence an explicit primary, Junos method for picking the primary relies on unmodeled
    // properties (and rules aren't clear either). Doc:
    // https://www.juniper.net/documentation/us/en/software/junos/interfaces-fundamentals/topics/ref/statement/primary-edit-interfaces-family.html
    // By default, the multicast-capable interface with the lowest-index address is chosen as the
    // primary interface. If there is no such interface, the point-to-point interface with the
    // lowest-index address is chosen. Otherwise, any interface with an address can be picked. In
    // practice, this means that, on the device, the fxp0 or em0 interface is picked by default.

    // We first try mgmt interfaces (fxp, em), then rest
    // Lexicographical sorting should suffice
    Optional<Interface> mgmtInterfaceWithAddress =
        routingInstance.getInterfaces().values().stream()
            .filter(iface ->
                iface.getType() == InterfaceType.MANAGEMENT_UNIT
                    && c.getAllInterfaces().get(iface.getName()).getActive()
                    && !iface.getAllAddresses().isEmpty())
            .min(Comparator.comparing(Interface::getName));
    if (mgmtInterfaceWithAddress.isPresent()) {
      return mgmtInterfaceWithAddress;
    }

    return routingInstance.getInterfaces().values().stream()
        .filter(iface ->
            iface.isUnit()
                && c.getAllInterfaces().get(iface.getName()).getActive()
                && !iface.getAllAddresses().isEmpty())
        .min(Comparator.comparing(Interface::getName));
  }

  /** Returns the default source address for this interface. */
  // Docs:
  // https://www.juniper.net/documentation/us/en/software/junos/interfaces-ethernet-switches/topics/ref/statement/primary-edit-interfaces.html
  // The primary address may be explicitly configured. If not, pick the lowest
  // preferred address. Else, pick the lowest address. In each case, 127.0.0.1 is ignored.
  @VisibleForTesting
  static @Nonnull Optional<Ip> getDefaultSourceAddress(Interface iface) {
    Ip ignoredIp = Ip.parse("127.0.0.1");

    Optional<Ip> explicitPrimary =
        Optional.ofNullable(iface.getPrimaryAddress())
            .map(ConcreteInterfaceAddress::getIp)
            .filter(ip -> !ip.equals(ignoredIp));
    if (explicitPrimary.isPresent()) {
      return explicitPrimary;
    }

    Optional<Ip> preferred =
        Optional.ofNullable(iface.getPreferredAddress())
            .filter(addr -> addr instanceof ConcreteInterfaceAddress)
            .map(addr -> ((ConcreteInterfaceAddress) addr).getIp())
            .filter(ip -> !ip.equals(ignoredIp));
    if (preferred.isPresent()) {
      return preferred;
    }

    return iface.getAllAddresses().stream()
        .map(ConcreteInterfaceAddress::getIp)
        .filter(ip -> !ip.equals(ignoredIp))
        .sorted()
        .findFirst();
  }

  /**
   * For each static route in the given {@link RoutingInstance} that has at least one community set,
   * creates an {@link If} that matches that route and sets communities for matching exported
   * routes.
   */
  private static @Nonnull List<If> getStaticRouteCommunitySetters(@Nonnull RoutingInstance ri) {
    return ri
        .getRibs()
        .get(RoutingInformationBase.RIB_IPV4_UNICAST)
        .getStaticRoutes()
        .values()
        .stream()
        .filter(route -> !route.getCommunities().isEmpty())
        .map(route ->
            new If(
                matchStaticRoute(route),
                ImmutableList.of(
                    new SetCommunities(
                        new LiteralCommunitySet(CommunitySet.of(route.getCommunities()))))))
        .collect(ImmutableList.toImmutableList());
  }

  /**
   * For each static route in the given {@link RoutingInstance} that has an {@code as-path path},
   * creates an {@link If} that matches that route and prepends that path to matching exported
   * routes.
   */
  private static @Nonnull List<If> getStaticRouteAsPathSetters(@Nonnull RoutingInstance ri) {
    return ri
        .getRibs()
        .get(RoutingInformationBase.RIB_IPV4_UNICAST)
        .getStaticRoutes()
        .values()
        .stream()
        .filter(route -> !route.getAsPath().isEmpty())
        .map(route ->
            new If(
                matchStaticRoute(route),
                ImmutableList.of(
                    new PrependAsPath(
                        new LiteralAsList(
                            route.getAsPath().stream()
                                .map(ExplicitAs::new)
                                .collect(ImmutableList.toImmutableList()))))))
        .collect(ImmutableList.toImmutableList());
  }

  /** Matches static routes with the given route's destination network. */
  private static @Nonnull BooleanExpr matchStaticRoute(StaticRouteV4 route) {
    return new Conjunction(
        ImmutableList.of(
            new MatchProtocol(RoutingProtocol.STATIC),
            new MatchPrefixSet(
                DestinationNetwork.instance(),
                new ExplicitPrefixSet(
                    new PrefixSpace(PrefixRange.fromPrefix(route.getPrefix()))))));
  }

  private void convertNamedCommunities() {
    /*
     * Each NamedCommunity is converted into three structures for different usages:
     * - CommunitySet for setting
     * - CommunityMatchExpr for deleting
     * - CommunitySetMatchExpr for matching
     */
    _masterLogicalSystem
        .getNamedCommunities()
        .forEach((name, namedCommunity) -> {
          assert name.equals(namedCommunity.getName());
          @Nullable CommunitySet communitySet = toCommunitySet(namedCommunity);
          if (communitySet != null) {
            _c.getCommunitySets().put(name, communitySet);
          }
          _c.getCommunityMatchExprs().put(name, toCommunityMatchExpr(namedCommunity));
          _c.getCommunitySetMatchExprs().put(name, toCommunitySetMatchExpr(namedCommunity));
        });
  }

  private static class CommunityMemberToCommunity implements CommunityMemberVisitor<Community> {
    @Override
    public Community visitLiteralCommunityMember(LiteralCommunityMember literalCommunityMember) {
      return literalCommunityMember.getCommunity();
    }

    @Override
    public Community visitRegexCommunityMember(RegexCommunityMember regexCommunityMember) {
      return null;
    }

    private static final CommunityMemberToCommunity INSTANCE = new CommunityMemberToCommunity();
  }

  /**
   * Returns a {@link CommunitySet} containing each {@link LiteralCommunityMember} of {@code
   * namedCommunity}, or {@code null} if {@code namedCommunity} doesn't contain any.
   *
   * <p>Note that the value of {@link NamedCommunity#getInvertMatch()} does not affect behavior when
   * using a {@link NamedCommunity} as a {@link CommunitySet}.
   */
  private static @Nullable CommunitySet toCommunitySet(NamedCommunity namedCommunity) {
    Set<Community> communities =
        namedCommunity.getMembers().stream()
            .map(member -> member.accept(CommunityMemberToCommunity.INSTANCE))
            .filter(Objects::nonNull)
            .collect(ImmutableSet.toImmutableSet());
    if (communities.isEmpty()) {
      return null;
    }
    return CommunitySet.of(communities);
  }

  private static class CommunityMemberToCommunityMatchExpr
      implements CommunityMemberVisitor<CommunityMatchExpr> {
    @Override
    public CommunityMatchExpr visitLiteralCommunityMember(
        LiteralCommunityMember literalCommunityMember) {
      return new CommunityIs(literalCommunityMember.getCommunity());
    }

    @Override
    public CommunityMatchExpr visitRegexCommunityMember(RegexCommunityMember regexCommunityMember) {
      return regexCommunityMember.toCommunityMatchExpr();
    }

    private static final CommunityMemberToCommunityMatchExpr INSTANCE =
        new CommunityMemberToCommunityMatchExpr();
  }

  /**
   * Returns a {@link CommunityMatchExpr} that matches an individual {@link Community} if it is
   * matched by any {@link CommunityMember} of {@code namedCommunity}.
   */
  private static @Nonnull CommunityMatchExpr toCommunityMatchExpr(NamedCommunity namedCommunity) {
    CommunityMatchExpr match =
        CommunityMatchAny.matchAny(
            namedCommunity.getMembers().stream()
                .map(member -> member.accept(CommunityMemberToCommunityMatchExpr.INSTANCE))
                .collect(ImmutableSet.toImmutableSet()));
    if (namedCommunity.getInvertMatch()) {
      return CommunityNot.not(match);
    }
    return match;
  }

  /**
   * Returns a {@link CommunitySetMatchExpr} that matches a route's {@link CommunitySet} if every
   * {@link CommunityMember} of {@code namedCommunity} matches at least one {@link Community} of the
   * {@link CommunitySet}.
   */
  private static @Nonnull CommunitySetMatchExpr toCommunitySetMatchExpr(
      NamedCommunity namedCommunity) {
    CommunitySetMatchExpr match =
        CommunitySetMatchAll.matchAll(
            namedCommunity.getMembers().stream()
                .map(member -> member.accept(CommunityMemberToCommunityMatchExpr.INSTANCE))
                .map(HasCommunity::new)
                .collect(ImmutableSet.toImmutableSet()));
    if (namedCommunity.getInvertMatch()) {
      return CommunitySetNot.not(match);
    }
    return match;
  }

  private void applyLocalRoutePolicy(RoutingInstance routingInstance, RoutingPolicy targetPolicy) {
    boolean lan = routingInstance.getExportLocalRoutesLan();
    boolean ptp = routingInstance.getExportLocalRoutesPointToPoint();
    if (lan && ptp) {
      // All local routes are allowed, so no need for filter
      return;
    }
    BooleanExpr matchProtocol = new MatchProtocol(RoutingProtocol.LOCAL);
    BooleanExpr match;
    if (!lan && !ptp) {
      // No need to check length, since all local routes will be rejected
      match = matchProtocol;
    } else {
      SubRange rejectedLength =
          !lan
              ? new SubRange(0, Prefix.MAX_PREFIX_LENGTH - 2)
              : SubRange.singleton(Prefix.MAX_PREFIX_LENGTH - 1);
      match =
          new Conjunction(
              ImmutableList.of(
                  matchProtocol, new MatchLocalRouteSourcePrefixLength(rejectedLength)));
    }
    targetPolicy
        .getStatements()
        .add(new If(match, ImmutableList.of(Statements.ExitReject.toStaticStatement())));
  }

  private IsisProcess createIsisProcess(RoutingInstance routingInstance, IsoAddress netAddress) {
    IsisProcess.Builder newProc = IsisProcess.builder();
    newProc.setNetAddress(netAddress);
    IsisSettings settings = _masterLogicalSystem.getDefaultRoutingInstance().getIsisSettings();
    if (!settings.getExportPolicies().isEmpty()) {
      // Process has export policies for redistribution. Create process export policy
      List<Statement> statements = new ArrayList<>();

      // If a route falls through all the specified export policies, it should be rejected.
      // FirstMatchChain applies environment's default policy in this scenario, so set it to reject.
      initDefaultRejectPolicy();
      statements.add(new SetDefaultPolicy(DEFAULT_REJECT_POLICY_NAME));

      // Apply the specified export policies
      List<BooleanExpr> callExprs =
          settings.getExportPolicies().stream()
              .map(calledPolicyName -> {
                PolicyStatement importPolicy =
                    _masterLogicalSystem.getPolicyStatements().get(calledPolicyName);
                if (importPolicy != null) {
                  return toPolicyCall(calledPolicyName);
                }
                return null;
              })
              .filter(Objects::nonNull)
              .collect(ImmutableList.toImmutableList());
      statements.add(
          new If(
              new FirstMatchChain(callExprs),
              ImmutableList.of(Statements.ReturnTrue.toStaticStatement())));

      String exportPolicyName = computeIsisExportPolicyName(routingInstance.getName());
      newProc.setExportPolicy(exportPolicyName);
      RoutingPolicy.builder()
          .setOwner(_c)
          .setName(exportPolicyName)
          .setStatements(statements)
          .build();
    }
    boolean level1 = settings.getLevel1Settings().getEnabled();
    boolean level2 = settings.getLevel2Settings().getEnabled();
    if (!level1 && !level2) {
      return null;
    }
    if (level1) {
      newProc.setLevel1(toIsisLevelSettings(settings.getLevel1Settings()));
    }
    if (level2) {
      newProc.setLevel2(toIsisLevelSettings(settings.getLevel2Settings()));
    }

    // Process interface settings. Enabled levels in the IS-IS process should be limited to union of
    // enabled levels on non-loopback interfaces.
    IsisLevel allEnabledLevels = processIsisInterfaceSettings(routingInstance, level1, level2);
    if (allEnabledLevels == null || !allEnabledLevels.includes(IsisLevel.LEVEL_1)) {
      newProc.setLevel1(null);
    }
    if (allEnabledLevels == null || !allEnabledLevels.includes(IsisLevel.LEVEL_2)) {
      newProc.setLevel2(null);
    }

    // If overload is set with a timeout, just pretend overload isn't set at all
    if (settings.getOverload() && settings.getOverloadTimeout() == null) {
      newProc.setOverload(true);
    }
    newProc.setReferenceBandwidth(settings.getReferenceBandwidth());
    return newProc.build();
  }

  /** Returns union of IS-IS levels enabled on non-loopback interfaces in {@code routingInstance} */
  @VisibleForTesting
  IsisLevel processIsisInterfaceSettings(
      RoutingInstance routingInstance, boolean level1, boolean level2) {
    return _c.getAllInterfaces(routingInstance.getName()).entrySet().stream()
        .map(e -> {
          String ifaceName = e.getKey();
          org.batfish.datamodel.Interface newIface = e.getValue();
          org.batfish.datamodel.isis.IsisInterfaceSettings settings =
              toIsisInterfaceSettings(
                  routingInstance.getIsisSettings(),
                  routingInstance.getInterfaces().get(ifaceName),
                  level1,
                  level2,
                  newIface.isLoopback());
          newIface.setIsis(settings);
          if (settings == null || newIface.isLoopback()) {
            return null;
          }
          return settings.getEnabledLevels();
        })
        .filter(Objects::nonNull)
        .reduce(IsisLevel::union) // will not return null as long as parameters are not null
        .orElse(null);
  }

  private org.batfish.datamodel.isis.IsisInterfaceSettings toIsisInterfaceSettings(
      @Nonnull IsisSettings settings,
      Interface iface,
      boolean level1,
      boolean level2,
      boolean isLoopback) {
    IsisInterfaceSettings interfaceSettings = iface.getEffectiveIsisSettings();
    if (interfaceSettings == null || !interfaceSettings.getEnabled()) {
      return null;
    }
    // If a reference bandwidth is set, calculate default cost as (reference bandwidth) / (interface
    // bandwidth). This will get overridden later if IS-IS level settings have cost set explicitly.
    long defaultCost = DEFAULT_ISIS_COST;
    if (settings.getReferenceBandwidth() != null) {
      if (iface.getBandwidth() == 0) {
        _w.pedantic(
            String.format(
                "Cannot use IS-IS reference bandwidth for interface '%s' because interface"
                    + " bandwidth is 0.",
                iface.getName()));
      } else {
        defaultCost = Math.max((long) (settings.getReferenceBandwidth() / iface.getBandwidth()), 1);
      }
    }
    org.batfish.datamodel.isis.IsisInterfaceSettings.Builder newInterfaceSettingsBuilder =
        org.batfish.datamodel.isis.IsisInterfaceSettings.builder();
    if (level1) {
      newInterfaceSettingsBuilder.setLevel1(
          toIsisInterfaceLevelSettings(
              settings.getLevel1Settings(),
              interfaceSettings,
              interfaceSettings.getLevel1Settings(),
              defaultCost,
              isLoopback));
    }
    if (level2) {
      newInterfaceSettingsBuilder.setLevel2(
          toIsisInterfaceLevelSettings(
              settings.getLevel2Settings(),
              interfaceSettings,
              interfaceSettings.getLevel2Settings(),
              defaultCost,
              isLoopback));
    }
    return newInterfaceSettingsBuilder
        .setBfdLivenessDetectionMinimumInterval(
            interfaceSettings.getBfdLivenessDetectionMinimumInterval())
        .setBfdLivenessDetectionMultiplier(interfaceSettings.getBfdLivenessDetectionMultiplier())
        .setIsoAddress(iface.getIsoAddress())
        .setPointToPoint(interfaceSettings.getPointToPoint())
        .build();
  }

  private @Nullable org.batfish.datamodel.isis.IsisInterfaceLevelSettings
      toIsisInterfaceLevelSettings(
          IsisLevelSettings levelSettings,
          IsisInterfaceSettings interfaceSettings,
          IsisInterfaceLevelSettings interfaceLevelSettings,
          long defaultCost,
          boolean isLoopback) {
    // Process and interface settings have already been checked to ensure IS-IS is enabled on iface
    if (!interfaceLevelSettings.getEnabled()) {
      return null;
    }
    long cost = firstNonNull(interfaceLevelSettings.getMetric(), defaultCost);
    if (!levelSettings.getWideMetricsOnly()) {
      cost = Math.min(cost, MAX_ISIS_COST_WITHOUT_WIDE_METRICS);
    }
    return org.batfish.datamodel.isis.IsisInterfaceLevelSettings.builder()
        .setCost(cost)
        .setHelloAuthenticationKey(interfaceLevelSettings.getHelloAuthenticationKey())
        .setHelloAuthenticationType(interfaceLevelSettings.getHelloAuthenticationType())
        .setHelloInterval(
            firstNonNull(interfaceLevelSettings.getHelloInterval(), DEFAULT_ISIS_HELLO_INTERVAL))
        .setHoldTime(firstNonNull(interfaceLevelSettings.getHoldTime(), DEFAULT_ISIS_HOLD_TIME))
        .setMode(
            // Loopbacks are always passive regardless of whether it is explicitly configured
            isLoopback || interfaceSettings.getPassive() || interfaceLevelSettings.getPassive()
                ? IsisInterfaceMode.PASSIVE
                : IsisInterfaceMode.ACTIVE)
        .build();
  }

  private org.batfish.datamodel.isis.IsisLevelSettings toIsisLevelSettings(
      IsisLevelSettings levelSettings) {
    return org.batfish.datamodel.isis.IsisLevelSettings.builder()
        .setWideMetricsOnly(levelSettings.getWideMetricsOnly())
        .build();
  }

  private @Nullable OspfProcess createOspfProcess(RoutingInstance routingInstance) {
    if (firstNonNull(routingInstance.getOspfDisable(), Boolean.FALSE)) {
      return null;
    }
    Ip ospfRouterId = getRouterId(routingInstance);
    Map<RoutingProtocol, Long> adminCosts =
        new EnumMap<>(
            org.batfish.datamodel.ospf.OspfProcess.computeDefaultAdminCosts(
                _c.getConfigurationFormat()));
    Long ospfPreference = routingInstance.getOspfPreference();
    if (ospfPreference != null) {
      adminCosts.put(RoutingProtocol.OSPF, ospfPreference);
      adminCosts.put(RoutingProtocol.OSPF_IA, ospfPreference);
      adminCosts.put(RoutingProtocol.OSPF_IS, ospfPreference);
    }
    Long ospfExternalPreference = routingInstance.getOspfExternalPreference();
    if (ospfExternalPreference != null) {
      adminCosts.put(RoutingProtocol.OSPF_E1, ospfExternalPreference);
      adminCosts.put(RoutingProtocol.OSPF_E2, ospfExternalPreference);
    }
    OspfProcess newProc =
        OspfProcess.builder()
            // Use routing instance name since OSPF processes are not named
            .setProcessId(routingInstance.getName())
            .setReferenceBandwidth(routingInstance.getOspfReferenceBandwidth())
            .setAdminCosts(adminCosts)
            .setSummaryAdminCost(
                ospfPreference != null
                    ? ospfPreference
                    : RoutingProtocol.OSPF_IA.getSummaryAdministrativeCost(
                        _c.getConfigurationFormat()))
            .setRouterId(ospfRouterId)
            .setSummaryDiscardMetric(OSPF_INTERNAL_SUMMARY_DISCARD_METRIC)
            .build();
    // As for IS-IS, overload with a timeout ends after the timeout, so ignore it.
    if (routingInstance.getOspfOverloadedTopologies().contains("default")
        || (routingInstance.getOspfOverload()
            && routingInstance.getOspfOverloadTimeout() == null)) {
      newProc.setMaxMetricTransitLinks(OSPF_MAX_METRIC);
    }
    String vrfName = routingInstance.getName();
    // export policies
    String ospfExportPolicyName = computeOspfExportPolicyName(vrfName);
    RoutingPolicy ospfExportPolicy = new RoutingPolicy(ospfExportPolicyName, _c);
    applyLocalRoutePolicy(routingInstance, ospfExportPolicy);
    _c.getRoutingPolicies().put(ospfExportPolicyName, ospfExportPolicy);
    newProc.setExportPolicy(ospfExportPolicyName);
    If ospfExportPolicyConditional = new If();
    // TODO: set default metric-type for special cases based on ospf process
    // settings
    ospfExportPolicy.getStatements().add(new SetOspfMetricType(OspfMetricType.E2));
    // A route that no export policy accepts or rejects is rejected
    initDefaultRejectPolicy();
    ospfExportPolicy.getStatements().add(new SetDefaultPolicy(DEFAULT_REJECT_POLICY_NAME));
    ospfExportPolicy.getStatements().add(ospfExportPolicyConditional);
    List<BooleanExpr> exportPolicyCalls = new ArrayList<>();
    ospfExportPolicyConditional.getTrueStatements().add(Statements.ExitAccept.toStaticStatement());
    ospfExportPolicyConditional.getFalseStatements().add(Statements.ExitReject.toStaticStatement());
    routingInstance
        .getOspfExportPolicies()
        .forEach(exportPolicyName -> {
          PolicyStatement exportPolicy =
              _masterLogicalSystem.getPolicyStatements().get(exportPolicyName);
          if (exportPolicy != null) {
            BooleanExpr callPolicy = toPolicyCall(exportPolicyName);
            exportPolicyCalls.add(callPolicy);
          }
        });
    ospfExportPolicyConditional.setGuard(new FirstMatchChain(exportPolicyCalls));
    // areas
    Map<Long, org.batfish.datamodel.ospf.OspfArea.Builder> newAreaBuilders =
        CollectionUtil.toImmutableMap(
            routingInstance.getOspfAreas(),
            Entry::getKey,
            e -> {
              String summaryFilterName =
                  "~OSPF_SUMMARY_FILTER:" + vrfName + ":" + e.getValue().getName() + "~";
              return toOspfAreaBuilder(e.getValue(), summaryFilterName);
            });
    // place interfaces into areas
    for (Entry<String, Interface> e : routingInstance.getInterfaces().entrySet()) {
      String name = e.getKey();
      Interface iface = e.getValue();
      placeInterfaceIntoArea(newAreaBuilders, name, iface, vrfName);
    }

    // Build areas
    newProc.setAreas(
        newAreaBuilders.entrySet().stream()
            .collect(
                ImmutableSortedMap.toImmutableSortedMap(
                    Comparator.naturalOrder(), Entry::getKey, entry -> entry.getValue().build())));

    // update interface OSPF properties (including pointers to their parent areas and process)
    newProc
        .getAreas()
        .values()
        .forEach(area ->
            area.getInterfaces()
                .forEach(ifaceName -> {
                  org.batfish.datamodel.Interface iface =
                      _c.getAllInterfaces(vrfName).get(ifaceName);
                  Interface vsIface = routingInstance.getInterfaces().get(ifaceName);
                  finalizeOspfInterfaceSettings(iface, vsIface, newProc, area.getAreaNumber());
                }));
    return newProc;
  }

  /**
   * Update VI interface OSPF properties based on the specified VS interface, optional OSPF process,
   * and optional OSPF area number
   */
  private void finalizeOspfInterfaceSettings(
      org.batfish.datamodel.Interface iface,
      Interface vsIface,
      @Nullable OspfProcess proc,
      @Nullable Long areaNum) {
    org.batfish.datamodel.ospf.OspfInterfaceSettings.Builder ospfSettings =
        org.batfish.datamodel.ospf.OspfInterfaceSettings.builder();
    OspfInterfaceSettings vsOspfSettings = vsIface.getEffectiveOspfSettings();
    if (vsOspfSettings == null) {
      return;
    }
    ospfSettings.setEnabled(!firstNonNull(vsOspfSettings.getOspfDisable(), Boolean.FALSE));
    ospfSettings.setPassive(vsOspfSettings.getOspfPassive());
    Integer ospfCost = vsOspfSettings.getOspfCost();
    if (ospfCost == null && iface.isLoopback()) {
      ospfCost = 0;
    }
    ospfSettings.setCost(ospfCost);
    ospfSettings.setAreaName(areaNum);
    if (proc != null) {
      ospfSettings.setProcess(proc.getProcessId());
    }
    ospfSettings.setDeadInterval(toOspfDeadInterval(vsOspfSettings));
    ospfSettings.setHelloInterval(toOspfHelloInterval(vsOspfSettings));
    // TODO infer interface type based on physical interface: "the software
    // chooses the correct
    // interface type...you should never have to set the interface type" (see
    // https://www.juniper.net/documentation/en_US/junos/topics/reference/configuration-statement/interface-type-edit-protocols-ospf.html)
    ospfSettings.setNetworkType(toOspfNetworkType(vsOspfSettings.getOspfInterfaceTypeOrDefault()));

    if (vsOspfSettings.getOspfInterfaceTypeOrDefault() == OspfInterfaceType.NBMA) {
      // neighbors only for NBMA mode:
      // https://www.juniper.net/documentation/en_US/junos/topics/reference/configuration-statement/neighbor-edit-protocols-ospf.html
      ospfSettings.setNbmaNeighbors(
          vsOspfSettings.getOspfNeighbors().stream()
              .map(InterfaceOspfNeighbor::getIp)
              .collect(ImmutableSet.toImmutableSet()));
    }

    iface.setOspfSettings(ospfSettings.build());
  }

  /**
   * Helper to infer dead interval from configured OSPF settings on an interface. Check explicitly
   * set dead interval, infer from hello interval, or infer from OSPF interface type, in that order.
   * See
   * https://www.juniper.net/documentation/en_US/junos/topics/reference/configuration-statement/dead-interval-edit-protocols-ospf.html
   * for more details.
   */
  @VisibleForTesting
  static int toOspfDeadInterval(OspfInterfaceSettings vsOspfSettings) {
    Integer deadInterval = vsOspfSettings.getOspfDeadInterval();
    if (deadInterval != null) {
      return deadInterval;
    }
    Integer helloInterval = vsOspfSettings.getOspfHelloInterval();
    if (helloInterval != null) {
      return OSPF_DEAD_INTERVAL_HELLO_MULTIPLIER * helloInterval;
    }
    if (vsOspfSettings.getOspfInterfaceTypeOrDefault() == OspfInterfaceType.NBMA) {
      return DEFAULT_NBMA_DEAD_INTERVAL;
    }
    return DEFAULT_DEAD_INTERVAL;
  }

  /**
   * Helper to infer hello interval from configured OSPF settings on an interface. Check explicitly
   * set hello interval or infer from OSPF interface type, in that order. See
   * https://www.juniper.net/documentation/en_US/junos/topics/reference/configuration-statement/hello-interval-edit-protocols-ospf.html
   * for more details.
   */
  @VisibleForTesting
  static int toOspfHelloInterval(OspfInterfaceSettings vsOspfSettings) {
    Integer helloInterval = vsOspfSettings.getOspfHelloInterval();
    if (helloInterval != null) {
      return helloInterval;
    }
    if (vsOspfSettings.getOspfInterfaceTypeOrDefault() == OspfInterfaceType.NBMA) {
      return DEFAULT_NBMA_HELLO_INTERVAL;
    }
    return DEFAULT_HELLO_INTERVAL;
  }

  private org.batfish.datamodel.ospf.OspfArea.Builder toOspfAreaBuilder(
      OspfArea area, String summaryFilterName) {
    org.batfish.datamodel.ospf.OspfArea.Builder newAreaBuilder =
        org.batfish.datamodel.ospf.OspfArea.builder();
    newAreaBuilder.setNumber(area.getName());
    newAreaBuilder.setNssaSettings(toNssaSettings(area.getNssaSettings()));
    newAreaBuilder.setStubSettings(toStubSettings(area.getStubSettings()));
    newAreaBuilder.setStubType(area.getStubType());
    newAreaBuilder.addSummaries(area.getSummaries());
    newAreaBuilder.setInjectDefaultRoute(area.getInjectDefaultRoute());
    newAreaBuilder.setMetricOfDefaultRoute(area.getMetricOfDefaultRoute());

    // Add summary filters for each area summary
    ImmutableList.Builder<org.batfish.datamodel.RouteFilterLine> summaryLines =
        ImmutableList.builder();
    for (Prefix prefix : area.getSummaries().keySet()) {
      // The range suppresses every route within it, including one for the range's own prefix.
      summaryLines.add(
          new org.batfish.datamodel.RouteFilterLine(
              LineAction.DENY,
              IpWildcard.create(prefix),
              new SubRange(prefix.getPrefixLength(), Prefix.MAX_PREFIX_LENGTH)));
    }
    summaryLines.add(
        new org.batfish.datamodel.RouteFilterLine(
            LineAction.PERMIT,
            IpWildcard.create(Prefix.ZERO),
            new SubRange(0, Prefix.MAX_PREFIX_LENGTH)));
    RouteFilterList summaryFilter = new RouteFilterList(summaryFilterName, summaryLines.build());
    _c.getRouteFilterLists().put(summaryFilterName, summaryFilter);
    newAreaBuilder.setSummaryFilter(summaryFilterName);
    return newAreaBuilder;
  }

  private org.batfish.datamodel.ospf.NssaSettings toNssaSettings(NssaSettings nssaSettings) {
    if (nssaSettings == null) {
      return null;
    }
    return org.batfish.datamodel.ospf.NssaSettings.builder()
        .setDefaultOriginateType(nssaSettings.getDefaultLsaType())
        .setSuppressType3(nssaSettings.getNoSummaries())
        .build();
  }

  private org.batfish.datamodel.ospf.StubSettings toStubSettings(StubSettings stubSettings) {
    if (stubSettings == null) {
      return null;
    }
    return org.batfish.datamodel.ospf.StubSettings.builder()
        .setSuppressType3(stubSettings.getNoSummaries())
        .build();
  }

  public static String computeOspfExportPolicyName(String vrfName) {
    return "~OSPF_EXPORT_POLICY:" + vrfName + "~";
  }

  /**
   * Generate a {@link RoutingPolicy} for use when importing routes from pseudo-protocols (direct,
   * static, aggregate, generated)
   */
  @VisibleForTesting
  static RoutingPolicy generateDefaultPseudoProtocolImportPolicy(@Nonnull Configuration c) {
    return RoutingPolicy.builder()
        .setOwner(c)
        .setName(DEFAULT_PSEUDO_PROTOCOL_IMPORT_POLICY_NAME)
        .setStatements(
            ImmutableList.of(
                new If(
                    new MatchProtocol(
                        RoutingProtocol.CONNECTED,
                        RoutingProtocol.LOCAL,
                        RoutingProtocol.STATIC,
                        RoutingProtocol.AGGREGATE),
                    ImmutableList.of(Statements.ReturnTrue.toStaticStatement()),
                    ImmutableList.of(ReturnFalse.toStaticStatement()))))
        .build();
  }

  public Map<String, NodeDevice> getNodeDevices() {
    return _nodeDevices;
  }

  private void initDefaultBgpExportPolicy() {
    if (_c.getRoutingPolicies().containsKey(DEFAULT_BGP_EXPORT_POLICY_NAME)) {
      return;
    }
    // set up default export policy (accept bgp routes)
    RoutingPolicy defaultBgpExportPolicy = new RoutingPolicy(DEFAULT_BGP_EXPORT_POLICY_NAME, _c);
    _c.getRoutingPolicies().put(DEFAULT_BGP_EXPORT_POLICY_NAME, defaultBgpExportPolicy);

    If defaultBgpExportPolicyConditional = new If();
    defaultBgpExportPolicy.getStatements().add(defaultBgpExportPolicyConditional);

    // guard
    MatchProtocol isBgp = new MatchProtocol(RoutingProtocol.BGP, RoutingProtocol.IBGP);
    defaultBgpExportPolicyConditional.setGuard(isBgp);

    PsThenAccept.INSTANCE.applyTo(
        defaultBgpExportPolicyConditional.getTrueStatements(), this, _c, _w);
    PsThenReject.INSTANCE.applyTo(
        defaultBgpExportPolicyConditional.getFalseStatements(), this, _c, _w);
  }

  private void initDefaultBgpImportPolicy() {
    if (_c.getRoutingPolicies().containsKey(DEFAULT_BGP_IMPORT_POLICY_NAME)) {
      return;
    }
    // set up default import policy (accept all routes)
    RoutingPolicy defaultBgpImportPolicy = new RoutingPolicy(DEFAULT_BGP_IMPORT_POLICY_NAME, _c);
    _c.getRoutingPolicies().put(DEFAULT_BGP_IMPORT_POLICY_NAME, defaultBgpImportPolicy);
    PsThenAccept.INSTANCE.applyTo(defaultBgpImportPolicy.getStatements(), this, _c, _w);
  }

  /**
   * Initialize default pseudo-protocol import policy (if it does not exist) in the
   * vendor-independent {@link Configuration}.
   *
   * @return the name of the initialized policy
   */
  private void initDefaultPseudoProtocolImportPolicy() {
    if (!_c.getRoutingPolicies().containsKey(DEFAULT_PSEUDO_PROTOCOL_IMPORT_POLICY_NAME)) {
      generateDefaultPseudoProtocolImportPolicy(_c);
    }
  }

  /**
   * Returns the name of a policy that accepts or rejects every route, creating it if needed. `then
   * default-action accept|reject` makes it the default policy, which decides a route when the
   * policy chain or a `from policy` subroutine ends without a terminal action.
   */
  String defaultActionPolicyName(boolean accept) {
    if (!accept) {
      initDefaultRejectPolicy();
      return DEFAULT_REJECT_POLICY_NAME;
    }
    if (!_c.getRoutingPolicies().containsKey(DEFAULT_ACCEPT_POLICY_NAME)) {
      RoutingPolicy defaultAcceptPolicy = new RoutingPolicy(DEFAULT_ACCEPT_POLICY_NAME, _c);
      _c.getRoutingPolicies().put(DEFAULT_ACCEPT_POLICY_NAME, defaultAcceptPolicy);
      PsThenAccept.INSTANCE.applyTo(defaultAcceptPolicy.getStatements(), this, _c, _w);
    }
    return DEFAULT_ACCEPT_POLICY_NAME;
  }

  private void initDefaultRejectPolicy() {
    if (!_c.getRoutingPolicies().containsKey(DEFAULT_REJECT_POLICY_NAME)) {
      RoutingPolicy defaultRejectPolicy = new RoutingPolicy(DEFAULT_REJECT_POLICY_NAME, _c);
      _c.getRoutingPolicies().put(DEFAULT_REJECT_POLICY_NAME, defaultRejectPolicy);
      PsThenReject.INSTANCE.applyTo(defaultRejectPolicy.getStatements(), this, _c, _w);
    }
  }

  private void initDefaultAcceptPolicy() {
    if (!_c.getRoutingPolicies().containsKey(DEFAULT_ACCEPT_POLICY_NAME)) {
      RoutingPolicy defaultAcceptPolicy = new RoutingPolicy(DEFAULT_ACCEPT_POLICY_NAME, _c);
      _c.getRoutingPolicies().put(DEFAULT_ACCEPT_POLICY_NAME, defaultAcceptPolicy);
      PsThenAccept.INSTANCE.applyTo(defaultAcceptPolicy.getStatements(), this, _c, _w);
    }
  }

  private void placeInterfaceIntoArea(
      Map<Long, org.batfish.datamodel.ospf.OspfArea.Builder> newAreas,
      String interfaceName,
      Interface iface,
      String vrfName) {
    org.batfish.datamodel.Interface newIface = _c.getAllInterfaces(vrfName).get(interfaceName);
    if (newIface == null) {
      // No VI interface was created. This can happen, for example, for irb; only irb.N are
      // populated in VI.
      return;
    }
    OspfInterfaceSettings ospfInterfaceSettings = iface.getEffectiveOspfSettings();
    if (ospfInterfaceSettings == null) {
      return;
    }
    Ip ospfArea = ospfInterfaceSettings.getOspfArea();
    if (newIface.getConcreteAddress() == null) {
      _w.redFlagf(
          "Cannot assign interface %s to area %s because it has no IP address.",
          interfaceName, ospfArea);
      return;
    }
    long ospfAreaLong = ospfArea.asLong();
    org.batfish.datamodel.ospf.OspfArea.Builder newArea = newAreas.get(ospfAreaLong);
    newArea.addInterface(interfaceName);
  }

  @Override
  public void setVendor(ConfigurationFormat format) {
    _vendor = format;
  }

  private org.batfish.datamodel.GeneratedRoute toGeneratedRoute(GeneratedRoute route) {
    org.batfish.datamodel.GeneratedRoute.Builder newRoute =
        org.batfish.datamodel.GeneratedRoute.builder();

    newRoute.setGenerationPolicy(computeGenerationPolicy(route));
    newRoute.setAdmin(route.getPreference());
    if (route.getAsPath() != null) {
      newRoute.setAsPath(route.getAsPath());
    }
    newRoute.setCommunities(CommunitySet.of(route.getCommunities()));
    newRoute.setMetric(route.getMetric());
    newRoute.setNetwork(route.getPrefix());
    if (route.getTag() != null) {
      newRoute.setTag(route.getTag());
    }

    newRoute.setDiscard(firstNonNull(route.getDrop(), Boolean.FALSE));

    return newRoute.build();
  }

  private org.batfish.datamodel.GeneratedRoute toAggregateRoute(AggregateRoute route) {
    org.batfish.datamodel.GeneratedRoute.Builder newRoute =
        org.batfish.datamodel.GeneratedRoute.builder();

    newRoute.setGenerationPolicy(computeGenerationPolicy(route));
    newRoute.setAdmin(route.getPreference());
    if (route.getAsPath() != null) {
      newRoute.setAsPath(route.getAsPath());
    }
    newRoute.setCommunities(CommunitySet.of(route.getCommunities()));
    newRoute.setMetric(route.getMetric());
    newRoute.setNetwork(route.getPrefix());
    if (route.getTag() != null) {
      newRoute.setTag(route.getTag());
    }

    // sole semantic difference from generated route: aggregate routes are "reject" by default.
    // Note that this can be overridden to "discard", but we model both as discard in Batfish
    // semantics since the sole difference is whether ICMP unreachables are sent.
    newRoute.setDiscard(true);

    return newRoute.build();
  }

  private @Nullable String computeGenerationPolicy(AbstractAggregateRoute<Prefix> route) {
    // passive means it is installed whether or not there is a more specific route; active means the
    // more specific route must be present, and policy should also be checked if present.
    // https://www.juniper.net/documentation/en_US/junos/topics/reference/configuration-statement/active-edit-routing-options.html

    if (!route.getActive()) {
      return null;
    }
    Prefix prefix = route.getPrefix();
    String generationPolicyName = computeRouteGenerationPolicyName(route);
    RoutingPolicy generationPolicy = new RoutingPolicy(generationPolicyName, _c);
    _c.getRoutingPolicies().put(generationPolicyName, generationPolicy);

    // route filter list to match more specific contributing route
    String rflName = computeContributorRouteFilterListName(prefix);
    MatchPrefixSet isContributingRoute =
        new MatchPrefixSet(DestinationNetwork.instance(), new NamedPrefixSet(rflName));
    RouteFilterList rfList =
        new RouteFilterList(
            rflName,
            ImmutableList.of(
                new org.batfish.datamodel.RouteFilterLine(
                    LineAction.PERMIT,
                    prefix,
                    new SubRange(prefix.getPrefixLength() + 1, Prefix.MAX_PREFIX_LENGTH))));
    _c.getRouteFilterLists().put(rflName, rfList);

    // contributor check that exits for non-contributing routes
    If contributorCheck = new If();
    contributorCheck.setGuard(isContributingRoute);
    contributorCheck.setFalseStatements(
        ImmutableList.of(Statements.ExitReject.toStaticStatement()));
    generationPolicy.getStatements().add(contributorCheck);

    // The policies are a chain, and the route is generated unless the chain rejects it. A policy
    // can change that default with `default-action`.
    initDefaultAcceptPolicy();
    generationPolicy.getStatements().add(new SetDefaultPolicy(DEFAULT_ACCEPT_POLICY_NAME));
    List<BooleanExpr> policyCalls = new ArrayList<>();
    route
        .getPolicies()
        .forEach(policyName -> {
          if (_masterLogicalSystem.getPolicyStatements().containsKey(policyName)) {
            policyCalls.add(toPolicyCall(policyName));
          } else {
            generationPolicy
                .getStatements()
                .add(new Comment(String.format("Undefined reference to: %s", policyName)));
          }
        });
    generationPolicy
        .getStatements()
        .add(
            new If(
                new FirstMatchChain(policyCalls),
                ImmutableList.of(Statements.ReturnTrue.toStaticStatement()),
                ImmutableList.of(ReturnFalse.toStaticStatement())));
    return generationPolicyName;
  }

  public static String computeContributorRouteFilterListName(Prefix prefix) {
    return String.format("~CONTRIBUTOR_TO_%s~", prefix);
  }

  private static String computeRouteGenerationPolicyName(AbstractAggregateRoute<Prefix> route) {
    Prefix prefix = route.getPrefix();
    return route instanceof AggregateRoute
        ? computeAggregatedRouteGenerationPolicyName(prefix)
        : computeGeneratedRouteGenerationPolicyName(prefix);
  }

  public static String computeAggregatedRouteGenerationPolicyName(Prefix prefix) {
    return String.format("~AGGREGATE_ROUTE_POLICY:%s~", prefix);
  }

  public static String computeGeneratedRouteGenerationPolicyName(Prefix prefix) {
    return String.format("~GENERATED_ROUTE_POLICY:%s~", prefix);
  }

  public static String computeIsisExportPolicyName(String routingInstanceName) {
    return String.format("~ISIS_EXPORT_POLICY:%s~", routingInstanceName);
  }

  /**
   * Converts {@link IkePolicy} to {@link IkePhase1Policy} and puts the used pre-shared key as a
   * {@link IkePhase1Key} in the passed-in {@code ikePhase1Keys}
   */
  private static IkePhase1Policy toIkePhase1Policy(
      IkePolicy ikePolicy, ImmutableSortedMap.Builder<String, IkePhase1Key> ikePhase1Keys) {
    String name = ikePolicy.getName();
    IkePhase1Policy ikePhase1Policy = new IkePhase1Policy(name);

    IkePhase1Key ikePhase1Key = new IkePhase1Key();
    if (ikePolicy.getLocalCertificates().isEmpty()) {
      ikePhase1Key.setKeyType(IkeKeyType.PRE_SHARED_KEY_UNENCRYPTED);
      ikePhase1Key.setKeyHash(ikePolicy.getPreSharedKeyHash());
    } else {
      ikePhase1Key.setKeyType(IkeKeyType.RSA_PUB_KEY);
      ikePhase1Key.setKeyHash(ikePolicy.getLocalCertificates().get(0));
    }

    ikePhase1Keys.put(String.format("~IKE_PHASE1_KEY_%s~", ikePolicy.getName()), ikePhase1Key);

    ikePhase1Policy.setIkePhase1Key(ikePhase1Key);
    ImmutableList.Builder<String> ikePhase1ProposalBuilder = ImmutableList.builder();
    // ike proposals
    ikePolicy.getProposals().forEach(ikePhase1ProposalBuilder::add);
    ikePhase1Policy.setIkePhase1Proposals(ikePhase1ProposalBuilder.build());

    return ikePhase1Policy;
  }

  private IkePhase1Proposal toIkePhase1Proposal(IkeProposal ikeProposal) {
    IkePhase1Proposal ikePhase1Proposal = new IkePhase1Proposal(ikeProposal.getName());
    ikePhase1Proposal.setDiffieHellmanGroup(ikeProposal.getDiffieHellmanGroup());
    ikePhase1Proposal.setAuthenticationMethod(ikeProposal.getAuthenticationMethod());
    ikePhase1Proposal.setEncryptionAlgorithm(ikeProposal.getEncryptionAlgorithm());
    ikePhase1Proposal.setLifetimeSeconds(ikeProposal.getLifetimeSeconds());
    ikePhase1Proposal.setHashingAlgorithm(ikeProposal.getAuthenticationAlgorithm());
    return ikePhase1Proposal;
  }

  /** Whether this is a unit of a generic routing encapsulation (GRE) interface. */
  private static boolean isGreUnit(String name) {
    return name.startsWith("gr-") && name.contains(".");
  }

  /**
   * Returns the VI tunnel settings of a GRE unit, or {@code null} if the tunnel cannot be modeled.
   */
  private @Nullable TunnelConfiguration toTunnelConfiguration(Interface unit) {
    Ip source = unit.getTunnelSource();
    Ip destination = unit.getTunnelDestination();
    if (source == null && destination == null) {
      return null;
    }
    if (source == null || destination == null) {
      _w.redFlagf("%s: tunnel requires both source and destination", unit.getName());
      return null;
    }
    // Junos looks up the destination in the master instance unless configured otherwise. The VI
    // model sends the tunneled packet from the VRF of the tunnel interface.
    String transportInstance =
        firstNonNull(unit.getTunnelDestinationRoutingInstance(), Configuration.DEFAULT_VRF_NAME);
    String instance = unit.getRoutingInstance().getName();
    if (!transportInstance.equals(instance)) {
      _w.redFlagf(
          "%s: tunnel destination in routing instance %s for an interface in routing instance %s"
              + " is not supported",
          unit.getName(), transportInstance, instance);
      return null;
    }
    return TunnelConfiguration.builder()
        .setSourceAddress(source)
        .setDestinationAddress(destination)
        .build();
  }

  private static org.batfish.datamodel.InterfaceType computeJuniperInterfaceType(String name) {
    if (name.startsWith("st") || isGreUnit(name)) {
      return org.batfish.datamodel.InterfaceType.TUNNEL;
    } else if (name.startsWith("reth") && name.contains(".")) {
      return org.batfish.datamodel.InterfaceType.REDUNDANT_CHILD;
    } else if (name.startsWith("reth")) {
      return org.batfish.datamodel.InterfaceType.REDUNDANT;
    } else if (name.startsWith("ae") && name.contains(".")) {
      return org.batfish.datamodel.InterfaceType.AGGREGATE_CHILD;
    } else if (name.startsWith("ae")) {
      return org.batfish.datamodel.InterfaceType.AGGREGATED;
    } else if (name.startsWith("lo")) {
      return org.batfish.datamodel.InterfaceType.LOOPBACK;
    } else if (name.startsWith("irb")) {
      return org.batfish.datamodel.InterfaceType.VLAN;
    } else if (name.contains(".")) {
      return org.batfish.datamodel.InterfaceType.LOGICAL;
    } else {
      return org.batfish.datamodel.InterfaceType.PHYSICAL;
    }
  }

  /**
   * Convert a non-unit interface to the VI {@link org.batfish.datamodel.Interface}. Returns null if
   * the interface is not eligible for conversion
   *
   * <p>Note that bulk of the configuration is stored at the logical interface level, see {@link
   * #toInterface(Interface)} for those conversions. Here we convert aggregation and bandwidth
   * settings; track VRF membership.
   */
  private @Nullable org.batfish.datamodel.Interface toInterfaceNonUnit(Interface iface) {
    if (!iface.isDefined()) {
      // if this is false then it definitely means interface was created only because it was
      // referred somewhere but never defined so skipping conversion
      return null;
    }
    String name = iface.getName();
    org.batfish.datamodel.Interface newIface =
        org.batfish.datamodel.Interface.builder()
            .setName(name)
            .setType(computeJuniperInterfaceType(name))
            .build();
    newIface.setDeclaredNames(ImmutableSortedSet.of(name));
    newIface.setDescription(iface.getDescription());

    // 802.3ad link aggregation
    if (iface.get8023adInterface() != null) {
      newIface.setChannelGroup(iface.get8023adInterface());
    }
    // Redundant ethernet
    if (iface.getRedundantParentInterface() != null) {
      newIface.setChannelGroup(iface.getRedundantParentInterface());
    }
    if (!iface.getActive()) {
      newIface.adminDown();
    }
    newIface.setBandwidth(iface.getBandwidth());
    if (iface.getMtu() != null) {
      newIface.setMtu(iface.getMtu());
    }
    newIface.setNativeVlan(iface.getNativeVlan());
    newIface.setSpanningTreePortfast(iface.getSpanningTreeEdge());
    newIface.setVrf(_c.getVrfs().get(iface.getRoutingInstance().getName()));
    return newIface;
  }

  /**
   * Converts an Interface unit to VI model. If the interface is not eligible for conversion (is
   * only referred by never defined in the config) then null is returned
   *
   * @param iface a {@link Interface}
   * @return {@link org.batfish.datamodel.Interface}
   */
  private @Nullable org.batfish.datamodel.Interface toInterface(Interface iface) {
    if (!iface.isDefined()) {
      // if this is false then it definitely means interface was created only because it was
      // referred somewhere but never defined so skipping conversion
      return null;
    }
    String name = iface.getName();
    if (iface.getParent().getRedundantParentInterface() != null) {
      _w.redFlagf(
          "Refusing to convert illegal unit '%s' on parent that is a member of a redundant"
              + " ethernet group '%s'",
          name, iface.getParent().getRedundantParentInterface());
      return null;
    }
    org.batfish.datamodel.Interface newIface =
        org.batfish.datamodel.Interface.builder()
            .setName(name)
            .setOwner(_c)
            .setType(computeJuniperInterfaceType(name))
            .build();
    newIface.setDeclaredNames(ImmutableSortedSet.of(name));
    newIface.setDescription(iface.getDescription());
    Integer mtu = iface.getProtocolMtu();
    if (mtu != null) {
      newIface.setMtu(mtu);
    }
    newIface.setVrrpGroups(convertVrrpGroups(iface.getName(), iface.getVrrpGroups()));
    newIface.setVrf(_c.getVrfs().get(iface.getRoutingInstance().getName()));
    newIface.setAdditionalArpIps(
        AclIpSpace.union(
            Stream.concat(
                    iface.getAdditionalArpIps().stream().map(Ip::toIpSpace),
                    _masterLogicalSystem
                        .getNatProxyArp()
                        .getOrDefault(iface.getName(), ImmutableSet.of())
                        .stream())
                .collect(Collectors.toList())));
    Zone zone = _masterLogicalSystem.getInterfaceZones().get(iface.getName());
    if (zone != null) {
      // filter for interface in zone
      FirewallFilter zoneInboundInterfaceFilter =
          zone.getInboundInterfaceFilters().get(iface.getName());
      if (zoneInboundInterfaceFilter != null) {
        String zoneInboundInterfaceFilterName = zoneInboundInterfaceFilter.getName();
        IpAccessList zoneInboundInterfaceFilterList =
            _c.getIpAccessLists().get(zoneInboundInterfaceFilterName);
        newIface.setInboundFilter(zoneInboundInterfaceFilterList);
      } else {
        // filter for zone
        FirewallFilter zoneInboundFilter = zone.getInboundFilter();
        String zoneInboundFilterName = zoneInboundFilter.getName();
        IpAccessList zoneInboundFilterList = _c.getIpAccessLists().get(zoneInboundFilterName);
        newIface.setInboundFilter(zoneInboundFilterList);
      }

      // create session info
      newIface.setFirewallSessionInterfaceInfo(
          new FirewallSessionInterfaceInfo(
              Action.FORWARD_OUT_IFACE,
              zone.getInterfaces(),
              iface.getIncomingFilter(),
              iface.getOutgoingFilter()));
    }

    String incomingFilterName = iface.getIncomingFilter();
    if (incomingFilterName != null) {
      IpAccessList inAcl = _c.getIpAccessLists().get(incomingFilterName);
      if (inAcl != null) {
        FirewallFilter inFilter = _masterLogicalSystem.getFirewallFilters().get(incomingFilterName);
        if (inFilter.isUsedForFBF()) {
          PacketPolicy routingPolicy = _c.getPacketPolicies().get(incomingFilterName);
          if (routingPolicy != null) {
            newIface.setPacketPolicy(incomingFilterName);
          } else {
            newIface.setPacketPolicy(null);
            _w.redFlagf(
                "Interface %s: cannot resolve applied filter %s, defaulting to no filter",
                name, incomingFilterName);
          }
        }
      }
    }
    IpAccessList composedInAcl = buildIncomingFilter(iface);
    newIface.setIncomingFilter(composedInAcl);

    newIface.setIncomingTransformation(buildIncomingTransformation(iface));

    // Assume the config will need security policies only if it has zones
    if (!_masterLogicalSystem.getZones().isEmpty()) {
      String securityPolicyAclName = ACL_NAME_SECURITY_POLICY + iface.getName();
      IpAccessList securityPolicyAcl = buildSecurityPolicyAcl(securityPolicyAclName, zone);
      if (securityPolicyAcl != null) {
        _c.getIpAccessLists().put(securityPolicyAclName, securityPolicyAcl);
        newIface.setPreTransformationOutgoingFilter(securityPolicyAcl);
      }
    }

    // Set outgoing filter
    String outAclName = iface.getOutgoingFilter();
    IpAccessList outAcl = null;
    if (outAclName != null) {
      outAcl = _c.getIpAccessLists().get(outAclName);
    }
    newIface.setOutgoingFilter(outAcl);

    if (iface.getPrimaryAddress() != null) {
      newIface.setAddress(iface.getPrimaryAddress());
    }
    newIface.setAllAddresses(iface.getAllAddresses());
    newIface.setAddressMetadata(
        iface.getAllAddresses().stream()
            .collect(
                ImmutableSortedMap.toImmutableSortedMap(
                    Ordering.natural(),
                    a -> a,
                    JuniperConfiguration::getJuniperConnectedRouteMetadata)));
    if (!iface.getActive()) {
      newIface.adminDown();
    }
    EthernetSwitching es = iface.getEthernetSwitching();
    BridgeSwitching bs = iface.getBridgeSwitching();
    // family ethernet-switching and family bridge are mutually exclusive L2 switching families;
    // both map to the same VI switchport attributes.
    SwitchportMode switchingMode =
        es != null ? es.getSwitchportMode() : bs != null ? bs.getSwitchportMode() : null;
    List<VlanMember> switchingVlanMembers =
        es != null ? es.getVlanMembers() : bs != null ? bs.getVlanMembers() : ImmutableList.of();
    Integer switchingNativeVlan = es != null ? es.getNativeVlan() : null;
    if (_indirectAccessPorts.containsKey(name)) {
      newIface.setSwitchport(true);
      newIface.setSwitchportMode(SwitchportMode.ACCESS);
      newIface.setAccessVlan(
          _masterLogicalSystem
              .getNamedVlans()
              .get(_indirectAccessPorts.get(name).getName())
              .getVlanId());
    } else if (es != null || bs != null) {
      if (switchingMode == null || switchingMode == SwitchportMode.ACCESS) {
        Integer accessVlan =
            es != null && isInImplicitDefaultVlan(iface, es)
                ? Integer.valueOf(DEFAULT_VLAN_ID)
                : computeAccessVlan(iface, switchingVlanMembers);
        newIface.setAccessVlan(accessVlan);
        if (accessVlan != null) {
          newIface.setSwitchport(true);
          newIface.setSwitchportMode(SwitchportMode.ACCESS);
        } else {
          newIface.setSwitchport(false);
          newIface.setSwitchportMode(SwitchportMode.NONE);
        }
      }
      if (switchingMode == SwitchportMode.TRUNK) {
        newIface.setSwitchportTrunkEncapsulation(SwitchportEncapsulationType.DOT1Q);
        newIface.setAllowedVlans(
            vlanMembersToIntegerSpace(switchingVlanMembers, iface.getRoutingInstance()));
        // default is no native vlan, untagged are dropped.
        // https://www.juniper.net/documentation/en_US/junos/topics/reference/configuration-statement/native-vlan-id-edit-interfaces-qfx-series.html
        newIface.setNativeVlan(switchingNativeVlan);
        newIface.setSwitchport(true);
        newIface.setSwitchportMode(SwitchportMode.TRUNK);
      }
    } else {
      newIface.setSwitchportMode(SwitchportMode.NONE);
      newIface.setSwitchport(false);
      if (iface.getVlanId() != null) {
        if (iface.getParent().getVlanTagging() == VlanTaggingMode.NONE) {
          _w.redFlagf(
              "%s: VLAN-ID can only be specified on tagged ethernet interfaces, but %s is not"
                  + " configured with vlan-tagging or flexible-vlan-tagging",
              iface.getName(), iface.getParent().getName());
        } else {
          newIface.setEncapsulationVlan(iface.getVlanId());
        }
      }
    }
    newIface.setBandwidth(iface.getBandwidth());
    if (isGreUnit(name)) {
      newIface.setTunnelConfig(toTunnelConfiguration(iface));
    }
    return newIface;
  }

  private @Nonnull SortedMap<Integer, org.batfish.datamodel.VrrpGroup> convertVrrpGroups(
      String ifaceName, Map<Integer, VrrpGroup> vrrpGroups) {
    ImmutableSortedMap.Builder<Integer, org.batfish.datamodel.VrrpGroup> groupsBuilder =
        ImmutableSortedMap.naturalOrder();
    vrrpGroups.forEach((vrid, vrrpGroup) -> {
      Set<Ip> virtualAddresses = vrrpGroup.getVirtualAddresses();
      if (virtualAddresses.isEmpty()) {
        _w.fatalRedFlag(
            "Cannot create VRRP group for vrid %d on interface '%s' because no virtual-address"
                + " is assigned.",
            vrid, ifaceName);
        return;
      }
      groupsBuilder.put(
          vrid,
          org.batfish.datamodel.VrrpGroup.builder()
              .setPreempt(vrrpGroup.getPreempt())
              .setPriority(vrrpGroup.getPriority())
              .setSourceAddress(vrrpGroup.getSourceAddress())
              .setVirtualAddresses(ifaceName, virtualAddresses)
              .build());
    });
    return groupsBuilder.build();
  }

  private void convertVxlan() {
    for (Vlan vxlan : _masterLogicalSystem.getNamedVlans().values()) {
      if (vxlan.getVniId() == null) {
        continue;
      }
      if (vxlan.getVlanId() == null) {
        continue;
      }
      String vtepSource = _masterLogicalSystem.getSwitchOptions().getVtepSourceInterface();
      if (vtepSource == null) {
        continue;
      }
      Interface iface =
          _masterLogicalSystem.getDefaultRoutingInstance().getInterfaces().get(vtepSource);
      if (iface == null) {
        continue;
      }
      ConcreteInterfaceAddress sourceAddress = iface.getPrimaryAddress();
      if (sourceAddress == null) {
        _w.redFlagf(
            "Cannot create VXLAN VNIs because VTEP source interface '%s' has no primary address",
            vtepSource);
        return;
      }

      // Should be a l2vni
      Layer2Vni vniSettings =
          Layer2Vni.builder()
              .setVni(vxlan.getVniId())
              .setVlan(vxlan.getVlanId())
              .setUdpPort(Vni.DEFAULT_UDP_PORT)
              .setBumTransportMethod(UNICAST_FLOOD_GROUP)
              .setSrcVrf(_masterLogicalSystem.getDefaultRoutingInstance().getName())
              .setSourceAddress(sourceAddress.getIp())
              .build();
      _c.getDefaultVrf().addLayer2Vni(vniSettings);
    }
  }

  /**
   * Whether a {@code family ethernet-switching} access port is in the VLAN {@code default} that the
   * device creates without configuration.
   */
  private boolean isInImplicitDefaultVlan(Interface iface, EthernetSwitching es) {
    // Extraction drops the VLAN settings of other units, so only unit 0 can be known to have none.
    if (!iface.getName().endsWith(".0")
        || !es.getVlanMembers().isEmpty()
        || !iface.getRoutingInstance().getName().equals(Configuration.DEFAULT_VRF_NAME)
        || _masterLogicalSystem.getNamedVlans().containsKey(DEFAULT_VLAN_NAME)) {
      return false;
    }
    // A port may instead join a VLAN through `vlans <name> interface`.
    return _masterLogicalSystem.getNamedVlans().values().stream()
        .flatMap(vlan -> vlan.getInterfaces().stream())
        .noneMatch(name ->
            name.equals(iface.getName())
                || (iface.getParent() != null && name.equals(iface.getParent().getName())));
  }

  private @Nullable Integer computeAccessVlan(Interface iface, List<VlanMember> vlanMembers) {
    String ifaceName = iface.getName();
    List<VlanMember> effectiveMembers =
        !vlanMembers.isEmpty() ? vlanMembers : ImmutableList.of(DEFAULT_VLAN_MEMBER);
    if (effectiveMembers.size() > 1) {
      _w.redFlagf(
          "Cannot assign access vlan to interface %s: more than one member declared %s",
          ifaceName, effectiveMembers);
      return null;
    }

    VlanMember member = effectiveMembers.get(0);
    IntegerSpace members = vlanMembersToIntegerSpace(effectiveMembers, iface.getRoutingInstance());
    if (members.isSingleton()) {
      // This is the expected case. One member, with one vlan assigned.
      return members.singletonValue();
    } else if (members.isEmpty()) {
      _w.redFlagf(
          "Cannot assign access vlan to interface %s: no vlan-id is assigned to vlan %s",
          ifaceName, member);
      return null;
    }
    _w.redFlagf("Cannot assign more than one access vlan to interface %s: %s", ifaceName, member);
    return null;
  }

  private @Nonnull IntegerSpace vlanMembersToIntegerSpace(
      Collection<VlanMember> vlanMembers, RoutingInstance routingInstance) {
    IntegerSpace.Builder builder = IntegerSpace.builder();
    vlanMembers.stream()
        .map(member -> toIntegerSpace(member, routingInstance))
        .forEach(builder::including);
    return builder.build();
  }

  /** The VLANs of a member of a port in {@code routingInstance}. */
  private @Nonnull IntegerSpace toIntegerSpace(
      VlanMember vlanMember, RoutingInstance routingInstance) {
    if (vlanMember instanceof VlanReference vlanReference) {
      MacVrfVlan instanceVlan = routingInstance.getMacVrfVlans().get(vlanReference.getName());
      if (instanceVlan != null) {
        return instanceVlan.getVlanId() == null
            ? IntegerSpace.EMPTY
            : IntegerSpace.of(instanceVlan.getVlanId());
      }
      Vlan vlan = _masterLogicalSystem.getNamedVlans().get(vlanReference.getName());
      if (vlan == null || (vlan.getVlanId() == null && vlan.getVlanIdList() == null)) {
        return IntegerSpace.EMPTY;
      }
      // At most one of vlanId and vlanListId can be defined; setting one clears the other
      return vlan.getVlanId() != null
          ? IntegerSpace.of(vlan.getVlanId())
          : IntegerSpace.unionOfSubRanges(vlan.getVlanIdList());
    } else if (vlanMember instanceof VlanRange vlanRange) {
      return vlanRange.getRange();
    } else if (vlanMember instanceof AllVlans) {
      return ALL_VLANS;
    } else {
      _w.redFlagf("Unsupported vlan member type: %s", vlanMember.getClass().getCanonicalName());
      return IntegerSpace.EMPTY;
    }
  }

  private @Nullable OspfNetworkType toOspfNetworkType(
      OspfInterfaceSettings.OspfInterfaceType type) {
    switch (type) {
      case BROADCAST:
        return OspfNetworkType.BROADCAST;
      case P2P:
        return OspfNetworkType.POINT_TO_POINT;
      case NBMA:
        return OspfNetworkType.NON_BROADCAST_MULTI_ACCESS;
      case P2MP:
        return OspfNetworkType.POINT_TO_MULTIPOINT;
      default:
        _w.redFlagf(
            "Conversion of Juniper OSPF network type '%s' is not handled.", type.toString());
        return null;
    }
  }

  @Nullable
  Transformation buildOutgoingTransformation(
      Interface iface,
      Nat nat,
      List<NatRuleSet> orderedRuleSetList,
      Map<NatPacketLocation, AclLineMatchExpr> matchFromLocationExprs,
      @Nullable Transformation orElse) {
    if (orderedRuleSetList == null) {
      return orElse;
    }

    String name = iface.getName();
    String zone =
        Optional.ofNullable(_masterLogicalSystem.getInterfaceZones().get(name))
            .map(Zone::getName)
            .orElse(null);
    String routingInstance = iface.getRoutingInstance().getName();

    List<NatRuleSet> ruleSets =
        orderedRuleSetList.stream()
            .filter(ruleSet -> {
              NatPacketLocation toLocation = ruleSet.getToLocation();
              return name.equals(toLocation.getInterface())
                  || (zone != null && zone.equals(toLocation.getZone()))
                  || (routingInstance.equals(toLocation.getRoutingInstance()));
            })
            .collect(Collectors.toList());

    if (ruleSets.isEmpty()) {
      return orElse;
    }

    if (iface.getPrimaryAddress() == null) {
      _w.redFlag(
          "Cannot build incoming transformation without an interface IP. Interface name = " + name);
      return orElse;
    }
    Ip interfaceIp = iface.getPrimaryAddress().getIp();

    Transformation transformation = orElse;
    for (NatRuleSet ruleSet : Lists.reverse(ruleSets)) {
      transformation =
          ruleSet
              .toOutgoingTransformation(
                  nat,
                  _masterLogicalSystem
                      .getAddressBooks()
                      .get(LogicalSystem.GLOBAL_ADDRESS_BOOK_NAME)
                      .getEntries(),
                  interfaceIp,
                  matchFromLocationExprs,
                  null,
                  transformation,
                  _w)
              .orElse(transformation);
    }
    return transformation;
  }

  @VisibleForTesting
  Map<NatPacketLocation, AclLineMatchExpr> fromNatPacketLocationMatchExprs() {
    ImmutableMap.Builder<NatPacketLocation, AclLineMatchExpr> builder = ImmutableMap.builder();
    _masterLogicalSystem
        .getInterfaces()
        .values()
        .forEach(iface ->
            iface
                .getUnits()
                .keySet()
                .forEach(ifaceUnit ->
                    builder.put(interfaceLocation(ifaceUnit), matchSrcInterface(ifaceUnit))));
    _masterLogicalSystem
        .getZones()
        .values()
        .forEach(zone ->
            builder.put(zoneLocation(zone.getName()), new MatchSrcInterface(zone.getInterfaces())));
    _masterLogicalSystem
        .getRoutingInstances()
        .values()
        .forEach(routingInstance ->
            builder.put(
                routingInstanceLocation(routingInstance.getName()),
                matchSrcInterface(
                    routingInstance.getInterfaces().values().stream()
                        .map(Interface::getName)
                        .toArray(String[]::new))));
    return builder.build();
  }

  @VisibleForTesting
  static @Nullable IpAccessList buildScreen(@Nullable Screen screen, String aclName) {
    if (screen == null || screen.getAction() == ScreenAction.ALARM_WITHOUT_DROP) {
      return null;
    }

    List<AclLineMatchExpr> matches =
        screen.getScreenOptions().stream()
            .map(ScreenOption::getAclLineMatchExpr)
            .filter(Objects::nonNull)
            .collect(Collectors.toList());

    if (matches.isEmpty()) {
      return null;
    }

    return IpAccessList.builder()
        .setName(aclName)
        .setLines(ImmutableList.of(ExprAclLine.rejecting(or(matches)), ExprAclLine.ACCEPT_ALL))
        .build();
  }

  @VisibleForTesting
  @Nullable
  IpAccessList buildScreensPerZone(@Nonnull Zone zone, String aclName) {
    List<AclLineMatchExpr> matches =
        zone.getScreens().stream()
            .map(screenName -> {
              Screen screen = _masterLogicalSystem.getScreens().get(screenName);
              String screenAclName = ACL_NAME_SCREEN + screenName;
              IpAccessList screenAcl = _c.getIpAccessLists().get(screenAclName);
              if (screenAcl == null) {
                screenAcl = buildScreen(screen, screenAclName);
                if (screenAcl != null) {
                  _c.getIpAccessLists().put(screenAclName, screenAcl);
                }
              }
              return screenAcl != null ? new PermittedByAcl(screenAcl.getName()) : null;
            })
            .filter(Objects::nonNull)
            .collect(Collectors.toList());

    return matches.isEmpty()
        ? null
        : IpAccessList.builder()
            .setName(aclName)
            .setLines(ImmutableList.of(ExprAclLine.accepting(and(matches))))
            .build();
  }

  @VisibleForTesting
  @Nullable
  IpAccessList buildScreensPerInterface(Interface iface) {
    Zone zone = _masterLogicalSystem.getInterfaceZones().get(iface.getName());
    if (zone == null) {
      return null;
    }

    // build a acl for each zone
    String zoneAclName = ACL_NAME_SCREEN_ZONE + zone.getName();
    IpAccessList zoneAcl = _c.getIpAccessLists().get(zoneAclName);
    if (zoneAcl == null) {
      zoneAcl = buildScreensPerZone(zone, zoneAclName);
      if (zoneAcl != null) {
        _c.getIpAccessLists().put(zoneAclName, zoneAcl);
      }
    }

    return zoneAcl == null
        ? null
        : IpAccessList.builder()
            .setName(ACL_NAME_SCREEN_INTERFACE + iface.getName())
            .setLines(ImmutableList.of(ExprAclLine.accepting(new PermittedByAcl(zoneAclName))))
            .build();
  }

  @Nullable
  IpAccessList buildIncomingFilter(Interface iface) {
    String screenAclName = ACL_NAME_SCREEN_INTERFACE + iface.getName();
    IpAccessList screenAcl = _c.getIpAccessLists().get(screenAclName);
    if (screenAcl == null) {
      screenAcl = buildScreensPerInterface(iface);
      if (screenAcl != null) {
        _c.getIpAccessLists().put(screenAclName, screenAcl);
      }
    }
    // merge screen options to incoming filter
    // but keep both original filters in the config, so we can run search filter queries on them
    String inAclName = iface.getIncomingFilter();
    IpAccessList inAcl = inAclName != null ? _c.getIpAccessLists().get(inAclName) : null;

    Set<AclLineMatchExpr> aclConjunctList;
    if (screenAcl == null) {
      return inAcl;
    } else if (inAcl == null) {
      aclConjunctList = ImmutableSet.of(new PermittedByAcl(screenAcl.getName()));
    } else {
      aclConjunctList =
          ImmutableSet.of(new PermittedByAcl(screenAcl.getName()), new PermittedByAcl(inAclName));
    }

    String combinedAclName = ACL_NAME_COMBINED_INCOMING + iface.getName();
    IpAccessList combinedAcl =
        IpAccessList.builder()
            .setName(combinedAclName)
            .setLines(ImmutableList.of(ExprAclLine.accepting(and(aclConjunctList))))
            .build();

    _c.getIpAccessLists().put(combinedAclName, combinedAcl);
    return combinedAcl;
  }

  private @Nullable Transformation buildIncomingTransformation(
      Nat nat, Interface iface, Transformation orElse) {
    if (nat == null) {
      return orElse;
    }

    String ifaceName = iface.getName();
    String zone =
        Optional.ofNullable(_masterLogicalSystem.getInterfaceZones().get(ifaceName))
            .map(Zone::getName)
            .orElse(null);
    String routingInstance = iface.getRoutingInstance().getName();

    /*
     * Precedence of rule set is by fromLocation: interface > zone > routing instance
     */
    NatRuleSet ifaceLocationRuleSet = null;
    NatRuleSet zoneLocationRuleSet = null;
    NatRuleSet routingInstanceRuleSet = null;
    for (Entry<String, NatRuleSet> entry : nat.getRuleSets().entrySet()) {
      NatRuleSet ruleSet = entry.getValue();
      NatPacketLocation fromLocation = ruleSet.getFromLocation();
      if (ifaceName.equals(fromLocation.getInterface())) {
        ifaceLocationRuleSet = ruleSet;
      } else if (zone != null && zone.equals(fromLocation.getZone())) {
        zoneLocationRuleSet = ruleSet;
      } else if (routingInstance.equals(fromLocation.getRoutingInstance())) {
        routingInstanceRuleSet = ruleSet;
      }
    }

    Transformation transformation = orElse;
    List<NatRuleSet> ruleSets =
        Stream.of(routingInstanceRuleSet, zoneLocationRuleSet, ifaceLocationRuleSet)
            .filter(Objects::nonNull)
            .collect(Collectors.toList());

    if (ruleSets.isEmpty()) {
      return transformation;
    }

    if (iface.getPrimaryAddress() == null) {
      _w.redFlag(
          "Cannot build incoming transformation without an interface IP. Interface name = "
              + iface.getName());
      return null;
    }
    Ip interfaceIp = iface.getPrimaryAddress().getIp();

    for (NatRuleSet ruleSet : ruleSets) {
      transformation =
          ruleSet
              .toIncomingTransformation(
                  nat,
                  _masterLogicalSystem
                      .getAddressBooks()
                      .get(LogicalSystem.GLOBAL_ADDRESS_BOOK_NAME)
                      .getEntries(),
                  interfaceIp,
                  null,
                  transformation,
                  _w)
              .orElse(transformation);
    }
    return transformation;
  }

  private @Nullable Transformation buildIncomingTransformation(Interface iface) {
    Nat dnat = _masterLogicalSystem.getNatDestination();
    Transformation dstTransformation = buildIncomingTransformation(dnat, iface, null);
    Nat staticNat = _masterLogicalSystem.getNatStatic();
    return buildIncomingTransformation(staticNat, iface, dstTransformation);
  }

  /** Generate IpAccessList from the specified to-zone's security policies. */
  @VisibleForTesting
  IpAccessList buildSecurityPolicyAcl(String name, @Nullable Zone zone) {
    List<AclLine> zoneAclLines = new LinkedList<>();

    /* Default policy allows traffic originating from the device to be accepted */
    zoneAclLines.add(
        new ExprAclLine(
            LineAction.PERMIT,
            OriginatingFromDevice.INSTANCE,
            "HOST_OUTBOUND",
            TraceElement.of("Matched Juniper semantics on traffic originated from device"),
            null));

    /* Zone specific policies */
    if (zone != null && !zone.getFromZonePolicies().isEmpty()) {
      String toZone = zone.getName();
      for (Entry<String, FirewallFilter> e : zone.getFromZonePolicies().entrySet()) {
        String filterName = e.getKey();
        FirewallFilter filter = e.getValue();

        // The config is "from-zone junos-host", but we choose to only print "zone" when it's not
        // the host.
        String fromDesc =
            filter.getFromZone().map(s -> String.format("zone %s", s)).orElse("junos-host");
        String policyDesc = String.format("security policy from %s to zone %s", fromDesc, toZone);

        String policyName = zoneToZoneFilter(filter.getFromZone().orElse("junos-host"), toZone);
        VendorStructureId vendorStructureId =
            new VendorStructureId(
                _filename, JuniperStructureType.SECURITY_POLICY.getDescription(), policyName);
        TraceElement traceElement =
            TraceElement.builder().add("Matched ").add(policyDesc, vendorStructureId).build();

        zoneAclLines.add(
            new AclAclLine("Match " + policyDesc, filterName, traceElement, vendorStructureId));
      }
    }

    /* Global policy if applicable */
    ConcreteFirewallFilter globalPolicy =
        _masterLogicalSystem.getSecurityPolicies().get(ACL_NAME_GLOBAL_POLICY);
    if (globalPolicy != null) {
      /* Handle explicit accept/deny lines for global policy, unmatched lines fall-through to next. */
      VendorStructureId vendorStructureId =
          new VendorStructureId(
              _filename,
              JuniperStructureType.SECURITY_POLICY.getDescription(),
              ACL_NAME_GLOBAL_POLICY);
      zoneAclLines.add(
          new AclAclLine(
              "Match global security policy",
              getOrCreateGlobalPolicyAclForToZone(
                  globalPolicy, zone == null ? null : zone.getName()),
              TraceElement.builder()
                  .add("Matched ")
                  .add("global security policy", vendorStructureId)
                  .build(),
              vendorStructureId));
    }

    /* Add catch-all line with default action */
    zoneAclLines.add(
        new ExprAclLine(
            _masterLogicalSystem.getDefaultCrossZoneAction(),
            TrueExpr.INSTANCE,
            "DEFAULT_POLICY",
            TraceElement.of("Matched default policy"),
            null));

    IpAccessList zoneAcl = IpAccessList.builder().setName(name).setLines(zoneAclLines).build();
    _c.getIpAccessLists().put(name, zoneAcl);
    return zoneAcl;
  }

  private static boolean hasToZoneConstraints(ConcreteFirewallFilter globalPolicy) {
    return globalPolicy.getTerms().values().stream().anyMatch(FwTerm::hasToZoneConstraint);
  }

  /**
   * Returns the name of the ACL for the global security policy as applied to traffic going to the
   * given zone. Terms with {@code match to-zone} only apply to traffic going to those zones, so a
   * dedicated ACL is created per to-zone when any such terms exist.
   */
  private @Nonnull String getOrCreateGlobalPolicyAclForToZone(
      ConcreteFirewallFilter globalPolicy, @Nullable String toZone) {
    if (!hasToZoneConstraints(globalPolicy)) {
      return ACL_NAME_GLOBAL_POLICY;
    }
    String aclName =
        toZone == null
            ? ACL_NAME_GLOBAL_POLICY + "no-zone~"
            : String.format("%sto~%s~", ACL_NAME_GLOBAL_POLICY, toZone);
    if (!_c.getIpAccessLists().containsKey(aclName)) {
      ConcreteFirewallFilter toZonePolicy =
          new ConcreteFirewallFilter(ACL_NAME_GLOBAL_POLICY, globalPolicy.getFamily());
      globalPolicy.getTerms().values().stream()
          .filter(t -> t.matchesToZone(toZone))
          .forEach(t -> toZonePolicy.getTerms().put(t.getName(), t));
      _c.getIpAccessLists()
          .put(
              aclName,
              fwTermsToIpAccessList(
                  aclName, toZonePolicy, null, JuniperStructureType.SECURITY_POLICY));
    }
    return aclName;
  }

  private void warnUndefinedGlobalPolicyZones(ConcreteFirewallFilter globalPolicy) {
    Set<String> zones = _masterLogicalSystem.getZones().keySet();
    for (FwTerm term : globalPolicy.getTerms().values()) {
      Stream.concat(
              term.getFroms().stream()
                  .filter(FwFromZone.class::isInstance)
                  .map(f -> ((FwFromZone) f).getZoneName())
                  .filter(Objects::nonNull),
              term.getToZones().stream())
          .distinct()
          .filter(zone -> !zones.contains(zone))
          .forEach(zone ->
              _w.redFlagf(
                  "Global security policy %s references undefined zone %s", term.getName(), zone));
    }
  }

  /**
   * Convert firewallFilter terms (headerSpace matching) and optional conjunctMatchExpr into a
   * single ACL.
   */
  @VisibleForTesting
  @Nonnull
  IpAccessList fwTermsToIpAccessList(
      String createdAclName,
      ConcreteFirewallFilter filter,
      @Nullable AclLineMatchExpr conjunctMatchExpr,
      JuniperStructureType aclType)
      throws VendorConversionException {

    List<AclLine> lines = new ArrayList<>();
    for (FwTerm term : filter.getTerms().values()) {
      if (term.getFilter() != null) {
        String nestedFilter = term.getFilter();
        FirewallFilter nested = _masterLogicalSystem.getFirewallFilters().get(nestedFilter);
        if (nested == null || nested.getFamily() != filter.getFamily()) {
          continue;
        }
        TraceElement traceElement = matchingFirewallFilter(_filename, nestedFilter);
        VendorStructureId vendorStructureId =
            firewallFilterVendorStructureId(_filename, nestedFilter);
        lines.add(
            conjunctMatchExpr == null
                ? new AclAclLine(term.getName(), nestedFilter, traceElement, vendorStructureId)
                : ExprAclLine.builder()
                    .accepting()
                    .setName(term.getName())
                    .setMatchCondition(
                        and(conjunctMatchExpr, new PermittedByAcl(nestedFilter, traceElement)))
                    .setTraceElement(traceElement)
                    .setVendorStructureId(vendorStructureId)
                    .build());
        continue;
      }
      Optional<ExprAclLine> line = convertFwTermToExprAclLine(filter.getName(), term, aclType);
      if (line.isEmpty()) {
        continue;
      }
      ExprAclLine exprLine = line.get();
      lines.add(
          conjunctMatchExpr == null
              ? exprLine
              : new ExprAclLine(
                  exprLine.getAction(),
                  and(exprLine.getMatchCondition(), conjunctMatchExpr),
                  exprLine.getName(),
                  exprLine.getTraceElement(),
                  exprLine.getVendorStructureId().orElse(null)));
    }

    return IpAccessList.builder()
        .setName(createdAclName)
        .setLines(lines)
        .setSourceName(filter.getName())
        .setSourceType(aclType.getDescription())
        .build();
  }

  private Optional<ExprAclLine> convertFwTermToExprAclLine(
      String aclName, FwTerm term, JuniperStructureType aclType) {
    LineAction action = getLineAction(aclName, term);
    if (action == null) {
      return Optional.empty();
    }

    // We do not support ip options for now. Simply return an empty list assuming this term is
    // unmatchable
    if (term.getFromIpOptions() != null) {
      assert term.getFromHostProtocols().isEmpty()
          && term.getFromHostServices().isEmpty()
          && term.getFromApplicationSetMembers().isEmpty();
      // TODO: implement
      // For now, assume line is unmatchable.
      return Optional.empty();
    }

    List<AclLineMatchExpr> fwFromAndApplicationConjuncts = new ArrayList<>();
    if (!term.getFroms().isEmpty()) {
      fwFromAndApplicationConjuncts.add(toAclLineMatchExpr(term, null));
    }
    if (!term.getFromApplicationSetMembers().isEmpty()) {
      fwFromAndApplicationConjuncts.add(
          or(
              term.getFromApplicationSetMembers().stream()
                  .map(from -> from.toAclLineMatchExpr(this, _w))
                  .collect(ImmutableList.toImmutableList())));
    }

    List<AclLineMatchExpr> fwFromProtocolAndServiceDisjuncts = new ArrayList<>();
    for (HostProtocol from : term.getFromHostProtocols()) {
      from.getMatchExpr().ifPresent(fwFromProtocolAndServiceDisjuncts::add);
    }
    for (HostSystemService from : term.getFromHostServices()) {
      from.getMatchExpr().ifPresent(fwFromProtocolAndServiceDisjuncts::add);
    }

    if (!(term.getFromHostProtocols().isEmpty() && term.getFromHostServices().isEmpty())) {
      assert term.getFroms().isEmpty() && term.getFromApplicationSetMembers().isEmpty();
      return fwFromProtocolAndServiceDisjuncts.isEmpty()
          ? Optional.empty()
          : Optional.of(
              ExprAclLine.builder()
                  .setAction(action)
                  .setMatchCondition(or(fwFromProtocolAndServiceDisjuncts))
                  .setName(term.getName())
                  .setTraceElement(
                      matchingAbstractTerm(aclType, _filename, aclName, term.getName()))
                  .setVendorStructureId(
                      abstractTermVendorStructureId(aclType, _filename, aclName, term.getName()))
                  .build());
    }

    return Optional.of(
        ExprAclLine.builder()
            .setAction(action)
            .setMatchCondition(and(fwFromAndApplicationConjuncts))
            .setName(term.getName())
            .setTraceElement(matchingAbstractTerm(aclType, _filename, aclName, term.getName()))
            .setVendorStructureId(
                abstractTermVendorStructureId(aclType, _filename, aclName, term.getName()))
            .build());
  }

  private @Nullable LineAction getLineAction(String aclName, FwTerm term) {
    if (term.getThens().contains(FwThenAccept.INSTANCE)) {
      return LineAction.PERMIT;
    }

    if (term.getThens().contains(FwThenDiscard.INSTANCE)) {
      return LineAction.DENY;
    }

    if (term.getThens().contains(FwThenNextTerm.INSTANCE)) {
      // TODO: throw error if any transformation is being done
      return null;
    }

    if (term.getThens().contains(FwThenNop.INSTANCE)) {
      // we assume for now that any 'nop' operations imply acceptance
      return LineAction.PERMIT;
    }

    if (term.getThens().stream()
        .map(Object::getClass)
        .anyMatch(Predicate.isEqual(FwThenRoutingInstance.class))) {
      // Should be handled by packet policy, not applicable to ACLs
      return null;
    }

    for (FwThen then : term.getThens()) {
      if (then instanceof FwThenDecapsulate) {
        // Unsupported action already reported during parsing.
        return null;
      }
    }

    _w.redFlag(
        "missing action in firewall filter: '" + aclName + "', term: '" + term.getName() + "'");
    return LineAction.DENY;
  }

  /** Merge the list of lines with the specified conjunct match expression. */
  @VisibleForTesting
  static List<AclLine> mergeIpAccessListLines(
      List<ExprAclLine> lines, @Nullable AclLineMatchExpr conjunctMatchExpr) {
    if (conjunctMatchExpr == null) {
      return ImmutableList.copyOf(lines);
    }

    return lines.stream()
        .map(l ->
            new ExprAclLine(
                l.getAction(),
                and(l.getMatchCondition(), conjunctMatchExpr),
                l.getName(),
                l.getTraceElement(),
                l.getVendorStructureId().orElse(null)))
        .collect(ImmutableList.toImmutableList());
  }

  /** Convert a firewallFilter into an equivalent ACL. */
  @VisibleForTesting
  IpAccessList filterToIpAccessList(FirewallFilter f) throws VendorConversionException {
    String name = f.getName();

    if (f instanceof ConcreteFirewallFilter filter) {
      assert !filter.getFromZone().isPresent(); // not a security policy

      /* Return an ACL that is the logical AND of srcInterface filter and headerSpace filter */
      return fwTermsToIpAccessList(name, filter, null, JuniperStructureType.FIREWALL_FILTER);
    } else {
      assert f instanceof CompositeFirewallFilter;
      CompositeFirewallFilter filter = (CompositeFirewallFilter) f;
      ImmutableList.Builder<AclLine> lines = ImmutableList.builder();
      for (FirewallFilter inner : filter.getInner()) {
        String filterName = inner.getName();
        lines.add(
            new AclAclLine(
                filterName,
                filterName,
                matchingFirewallFilter(_filename, filterName),
                firewallFilterVendorStructureId(_filename, filterName)));
      }
      return IpAccessList.builder().setName(filter.getName()).setLines(lines.build()).build();
    }
  }

  /** Convert a security policy into an equivalent ACL. */
  @VisibleForTesting
  IpAccessList securityPolicyToIpAccessList(ConcreteFirewallFilter filter)
      throws VendorConversionException {
    // For cross-zone policies, create an ACL that contains purely the policy without the from-zone
    // check. This is not used in the forwarding pipeline, but rather is for policy analysis only.
    if (filter.getName().startsWith("zone~")) {
      IpAccessList purelyPolicy =
          fwTermsToIpAccessList(
              String.format("~%s~pure", filter.getName()),
              filter,
              null,
              JuniperStructureType.SECURITY_POLICY);
      _c.getIpAccessLists().put(purelyPolicy.getName(), purelyPolicy);
    }

    // From zone is present if this is not a global security policy and if the from-zone is not
    // junos-host.
    AclLineMatchExpr matchSrcInterface =
        filter
            .getFromZone()
            .map(zoneName ->
                new MatchSrcInterface(
                    _masterLogicalSystem.getZones().get(zoneName).getInterfaces()))
            .orElse(null);

    // In the forwarding pipeline, the returned ACL has a logical AND of srcInterface filter and
    // headerSpace filter.
    return fwTermsToIpAccessList(
        filter.getName(), filter, matchSrcInterface, JuniperStructureType.SECURITY_POLICY);
  }

  private @Nullable IpsecPeerConfig toIpsecPeerConfig(IpsecVpn ipsecVpn) {
    IpsecStaticPeerConfig.Builder ipsecStaticConfigBuilder = IpsecStaticPeerConfig.builder();
    ipsecStaticConfigBuilder.setTunnelInterface(ipsecVpn.getBindInterface());
    if (ipsecVpn.getGateway() == null) {
      _w.redFlagf("No IKE gateway configured for ipsec vpn %s", ipsecVpn.getName());
      return null;
    }

    IkeGateway ikeGateway = _masterLogicalSystem.getIkeGateways().get(ipsecVpn.getGateway());
    if (ikeGateway == null) {
      _w.redFlagf(
          "Cannot find the IKE gateway %s for ipsec vpn %s",
          ipsecVpn.getGateway(), ipsecVpn.getName());
      return null;
    }
    ipsecStaticConfigBuilder.setDestinationAddress(ikeGateway.getAddress());

    String externalIfaceName = ikeGateway.getExternalInterface();
    String masterIfaceName = interfaceUnitMasterName(externalIfaceName);
    if (masterIfaceName == null) {
      _w.redFlagf(
          "Incorrect non-unit external-interface %s for ipsec vpn %s gateway %s",
          externalIfaceName, ipsecVpn.getName(), ipsecVpn.getGateway());
      return null;
    }
    Interface masterIface = _masterLogicalSystem.getInterfaces().get(masterIfaceName);
    if (masterIface == null) {
      _w.redFlagf(
          "Cannot find the IKE gateway interface %s for ipsec vpn %s gateway %s",
          externalIfaceName, ipsecVpn.getName(), ipsecVpn.getGateway());
      return null;
    }

    Interface externalIface = masterIface.getUnits().get(externalIfaceName);

    ipsecStaticConfigBuilder.setSourceInterface(externalIfaceName);

    Ip localAddress = null;
    if (ikeGateway.getLocalAddress() != null) {
      localAddress = ikeGateway.getLocalAddress();
    } else if (externalIface != null && externalIface.getPrimaryAddress() != null) {
      localAddress = externalIface.getPrimaryAddress().getIp();
    }
    if (localAddress == null) {
      _w.redFlagf(
          "External interface %s configured on IKE Gateway %s does not have any IP",
          externalIfaceName, ikeGateway.getName());
      return null;
    }
    ipsecStaticConfigBuilder.setLocalAddress(localAddress);

    ipsecStaticConfigBuilder.setIpsecPolicy(ipsecVpn.getIpsecPolicy());
    ipsecStaticConfigBuilder.setIkePhase1Policy(ikeGateway.getIkePolicy());
    return ipsecStaticConfigBuilder.build();
  }

  private static IpsecPhase2Policy toIpsecPhase2Policy(IpsecPolicy ipsecPolicy) {
    IpsecPhase2Policy ipsecPhase2Policy = new IpsecPhase2Policy();
    ipsecPhase2Policy.setPfsKeyGroup(ipsecPolicy.getPfsKeyGroup());
    ipsecPhase2Policy.setProposals(ImmutableList.copyOf(ipsecPolicy.getProposals()));

    return ipsecPhase2Policy;
  }

  private static IpsecPhase2Proposal toIpsecPhase2Proposal(IpsecProposal oldIpsecProposal) {
    IpsecPhase2Proposal ipsecPhase2Proposal = new IpsecPhase2Proposal();
    ipsecPhase2Proposal.setAuthenticationAlgorithm(oldIpsecProposal.getAuthenticationAlgorithm());
    ipsecPhase2Proposal.setEncryptionAlgorithm(oldIpsecProposal.getEncryptionAlgorithm());
    ipsecPhase2Proposal.setProtocols(oldIpsecProposal.getProtocols());
    ipsecPhase2Proposal.setIpsecEncapsulationMode(oldIpsecProposal.getIpsecEncapsulationMode());

    return ipsecPhase2Proposal;
  }

  /** Convert address book into corresponding IpSpaces */
  private Map<String, IpSpace> toIpSpaces(String bookName, AddressBook book) {
    Map<String, IpSpace> ipSpaces = new TreeMap<>();
    book.getEntries()
        .forEach((n, entry) -> {
          String entryName = bookName + "~" + n;

          // If this address book references other entries, add them to an AclIpSpace
          if (!entry.getEntries().isEmpty()) {
            AclIpSpace.Builder aclIpSpaceBuilder = AclIpSpace.builder();
            entry
                .getEntries()
                .keySet()
                .forEach(name -> {
                  String subEntryName = bookName + "~" + name;
                  aclIpSpaceBuilder.thenPermitting(new IpSpaceReference(subEntryName));
                });
            ipSpaces.put(entryName, aclIpSpaceBuilder.build());
          } else {
            ipSpaces.put(
                entryName,
                IpWildcardSetIpSpace.builder().including(entry.getIpWildcards(_w)).build());
          }
        });
    return ipSpaces;
  }

  /**
   * Given a list of policy names, returns a list of the VRFs referenced in those policies, in the
   * order in which they appear (within each policy and within the list of policies). The list will
   * not have duplicates if a VRF is referenced multiple times, nor will it include undefined VRFs.
   *
   * <p>Used for generating the list of VRFs to be imported for instance-import policies.
   */
  private @Nonnull List<String> getVrfsReferencedByPolicies(List<String> instanceImportPolicies) {
    return instanceImportPolicies.stream()
        .filter(pName -> _c.getRoutingPolicies().containsKey(pName))
        .flatMap(pName -> _vrfReferencesInPolicies.getOrDefault(pName, ImmutableList.of()).stream())
        .distinct()
        .filter(vrfName -> _c.getVrfs().containsKey(vrfName))
        .collect(ImmutableList.toImmutableList());
  }

  private static @Nonnull RoutingPolicy buildInstanceImportRoutingPolicy(
      RoutingInstance ri, Configuration c, String vrfName) {
    String policyName = generateInstanceImportPolicyName(vrfName);
    List<BooleanExpr> policyCalls =
        ri.getInstanceImports().stream()
            .filter(c.getRoutingPolicies()::containsKey)
            .map(CallExpr::new)
            .collect(Collectors.toList());
    return RoutingPolicy.builder()
        .setOwner(c)
        .setName(policyName)
        .setStatements(
            ImmutableList.of(
                // TODO implement default policy for instance-import. For now default reject.
                // Once this is fixed, can throw away default reject policy infrastructure.
                new SetDefaultPolicy(DEFAULT_REJECT_POLICY_NAME),
                // Construct a policy chain based on defined instance-import policies
                new If(
                    new FirstMatchChain(policyCalls),
                    ImmutableList.of(Statements.ReturnTrue.toStaticStatement()),
                    ImmutableList.of(ReturnFalse.toStaticStatement()))))
        .build();
  }

  public static String generateInstanceImportPolicyName(String vrfName) {
    return String.format("~INSTANCE_IMPORT_POLICY_%s~", vrfName);
  }

  private static @Nonnull org.batfish.datamodel.dataplane.rib.RibGroup toRibGroup(
      RibGroup rg, RoutingProtocol protocol, Configuration c, String vrfName, Warnings w) {
    ImmutableList<RibId> importRibs =
        rg.getImportRibs().stream()
            .map(rib -> toRibId(c.getHostname(), rib, w))
            .filter(Objects::nonNull)
            // Filter out the primary rib for this rib group, since it's special and bypasses the
            // policy
            .filter(rib ->
                !(rib.getRibName().equals(RibId.DEFAULT_RIB_NAME)
                    && rib.getVrfName().equals(vrfName)))
            .collect(ImmutableList.toImmutableList());

    RibId exportRib =
        rg.getExportRib() != null ? toRibId(c.getHostname(), rg.getExportRib(), w) : null;
    // Already warned on undefined reference, ignore
    List<BooleanExpr> policyCalls =
        rg.getImportPolicies().stream()
            .filter(c.getRoutingPolicies()::containsKey)
            .map(CallExpr::new)
            .collect(ImmutableList.toImmutableList());

    String policyName = generateRibGroupImportPolicyName(rg, protocol);
    RoutingPolicy.builder()
        .setOwner(c)
        .setName(policyName)
        .setStatements(
            ImmutableList.of(
                // Add default policy
                new SetDefaultPolicy(DEFAULT_IMPORT_POLICIES.get(protocol)),
                // Construct a policy chain based on defined import policies
                new If(
                    new FirstMatchChain(policyCalls),
                    ImmutableList.of(Statements.ReturnTrue.toStaticStatement()),
                    ImmutableList.of(ReturnFalse.toStaticStatement()))))
        .build();
    return new org.batfish.datamodel.dataplane.rib.RibGroup(
        rg.getName(), importRibs, policyName, exportRib);
  }

  private static String generateRibGroupImportPolicyName(RibGroup rg, RoutingProtocol protocol) {
    return String.format("~RIB_GROUP_IMPORT_POLICY_%s_%s~", rg.getName(), protocol);
  }

  @VisibleForTesting
  public static @Nonnull String generateResolutionRibImportPolicyName(String routingInstanceName) {
    return String.format("~RESOLUTION_IMPORT_POLICY_%s~", routingInstanceName);
  }

  @VisibleForTesting
  static @Nullable RibId toRibId(String hostname, String rib, @Nullable Warnings w) {
    String[] parts = rib.split("\\.");
    if (parts.length < 2 || parts.length > 3) {
      throw new VendorConversionException(String.format("Invalid RIB identifier %s", rib));
    }
    String vrfName;
    String addressFamily;
    String ribNumber;
    if (parts.length == 3) {
      vrfName = parts[0];
      addressFamily = parts[1];
      ribNumber = parts[2];
    } else { // length == 2
      vrfName = Configuration.DEFAULT_VRF_NAME;
      addressFamily = parts[0];
      ribNumber = parts[1];
    }

    String ribName = addressFamily + "." + ribNumber;
    // Normalize the common case into vendor-independent language
    if (ribName.equals(RIB_IPV4_UNICAST)) {
      ribName = RibId.DEFAULT_RIB_NAME;
    }

    // We only support IPv4 unicast
    if (!addressFamily.equals("inet") && w != null) {
      w.unimplementedf("Rib name conversion: %s address family is not supported", addressFamily);
      return null;
    }
    return new RibId(hostname, vrfName, ribName);
  }

  /**
   * Convert a firewall filter into a policy that can be used for policy-based routing (or
   * filter-based forwarding, in Juniper parlance).
   */
  private PacketPolicy toPacketPolicy(FirewallFilter filter) {
    if (filter instanceof ConcreteFirewallFilter concreteFirewallFilter) {
      return toPacketPolicy(concreteFirewallFilter);
    } else {
      assert filter instanceof CompositeFirewallFilter;
      return toPacketPolicy((CompositeFirewallFilter) filter);
    }
  }

  /**
   * Makes a composite {@link PacketPolicy} by (recursively) flattening the statements from all
   * inner packet policies.
   */
  private PacketPolicy toPacketPolicy(CompositeFirewallFilter filter) {
    List<org.batfish.datamodel.packet_policy.Statement> concatenatedStatememnts =
        filter.getInner().stream()
            .map(this::toPacketPolicy)
            .flatMap(p -> p.getStatements().stream())
            .collect(ImmutableList.toImmutableList());
    // Make the policy, with an implicit deny all at the end as the default action
    return new PacketPolicy(filter.getName(), concatenatedStatememnts, new Return(Drop.instance()));
  }

  private AclLineMatchExpr toAclLineMatchExpr(FwTerm term, TraceElement traceElement) {
    List<AclLineMatchExpr> conjuncts =
        term.getFroms().stream()
            // EnumMap is sorted, which gives us deterministic ordering of the And conjuncts
            .collect(
                groupingBy(FwFrom::getField, () -> new EnumMap<>(Field.class), Collectors.toList()))
            .entrySet()
            .stream()
            .map(e -> {
              Field field = e.getKey();
              List<FwFrom> froms = e.getValue();
              List<AclLineMatchExpr> inner =
                  froms.stream()
                      .map(fwFromDisjunct -> fwFromDisjunct.toAclLineMatchExpr(this, _c, _w))
                      .collect(ImmutableList.toImmutableList());
              switch (field) {
                case DESTINATION_EXCEPT:
                case DSCP_EXCEPT:
                case FRAGMENT_OFFSET_EXCEPT:
                case ICMP_CODE_EXCEPT:
                case ICMP_TYPE_EXCEPT:
                case PACKET_LENGTH_EXCEPT:
                case SOURCE_EXCEPT:
                case TTL_EXCEPT:
                  // FOO_EXCEPT is already compiled to a list of (Not(MatchFoo),
                  // so combining them needs an AND.
                  return and(inner);
                case DESTINATION:
                  return term.getDestinationAddressExcluded()
                      ? not("Matched destination-address-excluded", or(inner))
                      : or(inner);
                case SOURCE:
                  return term.getSourceAddressExcluded()
                      ? not("Matched source-address-excluded", or(inner))
                      : or(inner);
                default:
                  return or(inner);
              }
            })
            .collect(ImmutableList.toImmutableList());
    return and(conjuncts, traceElement);
  }

  private PacketPolicy toPacketPolicy(ConcreteFirewallFilter filter) {
    ImmutableList.Builder<org.batfish.datamodel.packet_policy.Statement> builder =
        ImmutableList.builder();
    for (Entry<String, FwTerm> e : filter.getTerms().entrySet()) {
      FwTerm term = e.getValue();

      AclLineMatchExpr matchFwFroms =
          toAclLineMatchExpr(
              term, TraceElement.of(String.format("Firewall filter term %s", term.getName())));

      // A term will become an If statement. If (matchCondition) -> execute "then" statements
      builder.add(
          new org.batfish.datamodel.packet_policy.If(
              new PacketMatchExpr(matchFwFroms), TermFwThenToPacketPolicyStatement.convert(term)));
    }

    // Make the policy, with an implicit deny all at the end as the default action
    return new PacketPolicy(filter.getName(), builder.build(), new Return(Drop.instance()));
  }

  private @Nonnull BooleanExpr toBooleanExpr(@Nonnull Condition condition) {
    return new TrackSucceeded(computeConditionTrackName(condition.getName()));
  }

  @VisibleForTesting
  RoutingPolicy toRoutingPolicy(PolicyStatement ps) {
    detectMisplacedTerminalActions(ps);
    detectCommunityActionOverlaps(ps);

    // Ensure map of VRFs referenced in routing policies is initialized
    if (_vrfReferencesInPolicies == null) {
      _vrfReferencesInPolicies = new TreeMap<>();
    }
    String name = ps.getName();
    RoutingPolicy routingPolicy = new RoutingPolicy(name, _c);
    List<Statement> statements = routingPolicy.getStatements();
    boolean hasDefaultTerm =
        ps.getDefaultTerm().hasAtLeastOneFrom() || !ps.getDefaultTerm().getThens().isEmpty();
    List<PsTerm> terms = new ArrayList<>(ps.getTerms().values());
    if (hasDefaultTerm) {
      terms.add(ps.getDefaultTerm());
    }
    for (PsTerm term : terms) {
      if (term.getTos().getToPolicyStatement() != null) {
        continue;
      }
      List<Statement> thens = toStatements(term.getThens().getAllThens());
      if (term.hasAtLeastOneFrom()) {
        If ifStatement = new If();
        ifStatement.setComment(term.getName());
        PsFroms froms = term.getFroms();

        if (froms.getFromInstance() != null) {
          _vrfReferencesInPolicies
              .computeIfAbsent(name, n -> new ArrayList<>())
              .add(toVrfName(froms.getFromInstance().getRoutingInstanceName()));
        }
        List<LongestMatchFilter.Entry> filterEntries = toFilterEntries(froms);
        String filterName = toFilterListName(name, term.getName(), froms, filterEntries);
        ifStatement.setGuard(toGuard(froms, filterName));
        ifStatement.setTrueStatements(
            ImmutableList.of(
                toTraceableStatement(
                    applyFilterActions(filterName, filterEntries, thens),
                    term.getName(),
                    ps.getName(),
                    _filename)));
        statements.add(ifStatement);
      } else {
        statements.add(toTraceableStatement(thens, term.getName(), ps.getName(), _filename));
      }
    }
    If endOfPolicy = new If();
    endOfPolicy.setGuard(BooleanExprs.CALL_EXPR_CONTEXT);
    endOfPolicy.setFalseStatements(
        Collections.singletonList(Statements.Return.toStaticStatement()));
    statements.add(endOfPolicy);
    return routingPolicy;
  }

  /**
   * Returns the expression that calls the named policy statement. A synthetic policy statement for
   * a policy expression is inlined, so that the result of the expression's last evaluated policy,
   * including falling through, reaches the caller.
   */
  BooleanExpr toPolicyCall(String policyName) {
    PolicyStatement ps = _masterLogicalSystem.getPolicyStatements().get(policyName);
    if (ps != null && ps.getExpression() != null) {
      return ps.getExpression().toBooleanExpr(this, _c, _w);
    }
    return new CallExpr(policyName);
  }

  /** The term's route-filter and prefix-list-filter statements, as one longest-match lookup. */
  private @Nonnull List<LongestMatchFilter.Entry> toFilterEntries(PsFroms froms) {
    ImmutableList.Builder<LongestMatchFilter.Entry> entries = ImmutableList.builder();
    for (PsFromRouteFilter from : froms.getFromRouteFilters()) {
      RouteFilter rf = _masterLogicalSystem.getRouteFilters().get(from.getRouteFilterName());
      if (rf.getIpv4()) {
        entries.addAll(rf.toEntries());
      }
    }
    for (PsFromPrefixListFilter from : froms.getFromPrefixListFilters()) {
      entries.addAll(from.toEntries(this, _w));
    }
    return entries.build();
  }

  /**
   * Returns the name of the {@link RouteFilterList} that matches the term's filter lookup, creating
   * it if needed, or {@code null} if the term has nothing to look up.
   */
  private @Nullable String toFilterListName(
      String policyName,
      String termName,
      PsFroms froms,
      List<LongestMatchFilter.Entry> filterEntries) {
    if (filterEntries.isEmpty()) {
      return null;
    }
    if (froms.getFromPrefixListFilters().isEmpty()) {
      // The term's route filter has already been converted.
      return Iterables.getOnlyElement(froms.getFromRouteFilters()).getRouteFilterName();
    }
    String listName = String.format("~%s:%s~FILTERS~", policyName, termName);
    _c.getRouteFilterLists()
        .put(
            listName,
            new RouteFilterList(
                listName, LongestMatchFilter.toRouteFilterLines(filterEntries, entry -> true)));
    return listName;
  }

  /**
   * Returns the statements of a term that matched. The actions of the filter chosen by the lookup
   * replace the term's {@code then} if they include flow control, and run before it otherwise.
   */
  private @Nonnull List<Statement> applyFilterActions(
      @Nullable String filterName,
      List<LongestMatchFilter.Entry> filterEntries,
      List<Statement> termStatements) {
    // Entries of one statement share its PsThens, which is compared by identity.
    Set<PsThens> actions =
        filterEntries.stream()
            .map(LongestMatchFilter.Entry::thens)
            .filter(thens -> !thens.isEmpty())
            .collect(ImmutableSet.toImmutableSet());
    List<Statement> statements = termStatements;
    int i = actions.size();
    for (PsThens thens : ImmutableList.copyOf(actions).reverse()) {
      String listName = String.format("%s~ACTION~%d~", filterName, i--);
      _c.getRouteFilterLists()
          .put(
              listName,
              new RouteFilterList(
                  listName,
                  LongestMatchFilter.toRouteFilterLines(
                      filterEntries, entry -> entry.thens() == thens)));
      List<Statement> trueStatements = new ArrayList<>(toStatements(thens.getAllThens()));
      if (thens.getAllThens().stream().noneMatch(JuniperConfiguration::isFlowControlThen)) {
        trueStatements.addAll(termStatements);
      }
      statements =
          ImmutableList.of(
              new If(
                  new MatchPrefixSet(DestinationNetwork.instance(), new NamedPrefixSet(listName)),
                  trueStatements,
                  statements));
    }
    return statements;
  }

  private static boolean isFlowControlThen(PsThen then) {
    return then instanceof PsThenAccept
        || then instanceof PsThenReject
        || then instanceof PsThenNextTerm
        || then instanceof PsThenNextPolicy;
  }

  private BooleanExpr toGuard(PsFroms froms, @Nullable String filterName) {
    if (froms.getFromUnsupported() != null) {
      // Unsupported line will evaluate to BooleanExprs.FALSE. Don't bother continuing
      return froms.getFromUnsupported().toBooleanExpr(this, _c, _w);
    }

    Conjunction conj = new Conjunction();
    List<BooleanExpr> subroutines = new ArrayList<>();
    if (froms.getFromFamily() != null) {
      conj.getConjuncts().add(froms.getFromFamily().toBooleanExpr(this, _c, _w));
    }
    if (!froms.getFromAsPaths().isEmpty()) {
      conj.getConjuncts().add(new Disjunction(toBooleanExprs(froms.getFromAsPaths())));
    }
    if (!froms.getFromAsPathGroups().isEmpty()) {
      // TODO: Figure out how it works when both as-path and as-path-group present
      conj.getConjuncts().add(new Disjunction(toBooleanExprs(froms.getFromAsPathGroups())));
    }
    if (froms.getFromColor() != null) {
      conj.getConjuncts().add(froms.getFromColor().toBooleanExpr(this, _c, _w));
    }
    if (froms.getFromColor2() != null) {
      conj.getConjuncts().add(froms.getFromColor2().toBooleanExpr(this, _c, _w));
    }
    if (!froms.getFromCommunities().isEmpty()) {
      conj.getConjuncts()
          .add(PsFromCommunity.groupToMatchCommunities(_c, froms.getFromCommunities()));
    }
    if (froms.getFromCommunityCount() != null) {
      conj.getConjuncts().add(froms.getFromCommunityCount().toBooleanExpr(this, _c, _w));
    }
    if (!froms.getFromConditions().isEmpty()) {
      // TODO: verify these are disjoined
      conj.getConjuncts().add(new Disjunction(toBooleanExprs(froms.getFromConditions())));
    }
    if (froms.getFromInstance() != null) {
      conj.getConjuncts().add(froms.getFromInstance().toBooleanExpr(this, _c, _w));
    }
    if (!froms.getFromInterfaces().isEmpty()) {
      conj.getConjuncts().add(new Disjunction(toBooleanExprs(froms.getFromInterfaces())));
    }
    if (froms.getFromLocalPreference() != null) {
      conj.getConjuncts().add(froms.getFromLocalPreference().toBooleanExpr(this, _c, _w));
    }
    if (froms.getFromMetric() != null) {
      conj.getConjuncts().add(froms.getFromMetric().toBooleanExpr(this, _c, _w));
    }
    if (!froms.getFromNeighbor().isEmpty()) {
      conj.getConjuncts().add(toBooleanExprMany(froms.getFromNeighbor()));
    }
    if (!froms.getFromNextHops().isEmpty()) {
      conj.getConjuncts().add(new Disjunction(toBooleanExprs(froms.getFromNextHops())));
    }
    if (!froms.getFromNlriRouteTypes().isEmpty()) {
      conj.getConjuncts().add(new Disjunction(toBooleanExprs(froms.getFromNlriRouteTypes())));
    }
    for (PsFromPolicyStatement from : froms.getFromPolicyStatements()) {
      subroutines.add(from.toBooleanExpr(this, _c, _w));
    }
    for (PsFromPolicyExpression from : froms.getFromPolicyExpressions()) {
      subroutines.add(from.toBooleanExpr(this, _c, _w));
    }
    if (!froms.getFromPrefixLists().isEmpty()
        || !froms.getFromPrefixListFilters().isEmpty()
        || !froms.getFromRouteFilters().isEmpty()) {
      Disjunction prefixListDisjunction = new Disjunction();
      prefixListDisjunction.getDisjuncts().addAll(toBooleanExprs(froms.getFromPrefixLists()));
      if (filterName != null) {
        prefixListDisjunction
            .getDisjuncts()
            .add(new MatchPrefixSet(DestinationNetwork.instance(), new NamedPrefixSet(filterName)));
      }
      conj.getConjuncts().add(prefixListDisjunction);
    }
    if (!froms.getFromProtocols().isEmpty()) {
      conj.getConjuncts().add(new Disjunction(toBooleanExprs(froms.getFromProtocols())));
    }
    if (froms.getFromExternal() != null) {
      conj.getConjuncts().add(froms.getFromExternal().toBooleanExpr(this, _c, _w));
    }
    if (froms.getFromRouteType() != null) {
      conj.getConjuncts().add(froms.getFromRouteType().toBooleanExpr(this, _c, _w));
    }
    if (froms.getFromState() != null) {
      conj.getConjuncts().add(froms.getFromState().toBooleanExpr(this, _c, _w));
    }
    if (!froms.getFromTags().isEmpty()) {
      conj.getConjuncts().add(new Disjunction(toBooleanExprs(froms.getFromTags())));
    }
    if (!froms.getFromTag2s().isEmpty()) {
      conj.getConjuncts().add(new Disjunction(toBooleanExprs(froms.getFromTag2s())));
    }
    if (froms.getFromValidationDatabase() != null) {
      conj.getConjuncts().add(froms.getFromValidationDatabase().toBooleanExpr(this, _c, _w));
    }

    if (!subroutines.isEmpty()) {
      // `from policy [ A B ]` takes the first subroutine result that is accept or reject. If every
      // subroutine falls through, the default policy decides. Junos evaluates the subroutines even
      // when another condition does not match, and keeps their side effects, so they come first.
      conj.getConjuncts().add(0, new FirstMatchChain(subroutines));
    }
    return conj.simplify();
  }

  private List<BooleanExpr> toBooleanExprs(Collection<? extends PsFrom> froms) {
    return froms.stream()
        .map(f -> f.toBooleanExpr(this, _c, _w))
        .collect(ImmutableList.toImmutableList());
  }

  private static boolean isFinalThen(PsThen then) {
    return then instanceof PsThenAccept
        || then instanceof PsThenReject
        || then instanceof PsThenDefaultActionAccept
        || then instanceof PsThenDefaultActionReject
        || then instanceof PsThenNextPolicy;
  }

  private static boolean isDefaultActionThen(PsThen then) {
    return then instanceof PsThenDefaultActionAccept || then instanceof PsThenDefaultActionReject;
  }

  private List<Statement> toStatements(List<PsThen> thens) {
    // If `next term` or `next policy` is present, it suppresses any `accept`/`reject` in the
    // same term: both lines are retained at commit, but at runtime the `accept`/`reject` does
    // not fire. default-action is unaffected.
    boolean hasNextTermOrPolicy =
        thens.stream().anyMatch(t -> t instanceof PsThenNextTerm || t instanceof PsThenNextPolicy);
    Stream<PsThen> filtered =
        hasNextTermOrPolicy
            ? thens.stream()
                .filter(t -> !(t instanceof PsThenAccept) && !(t instanceof PsThenReject))
            : thens.stream();
    List<PsThen> all = filtered.collect(ImmutableList.toImmutableList());
    List<Statement> thenStatements = new ArrayList<>();
    // default-action does not decide the route here: it sets what happens if the policy chain later
    // ends undecided, so accept or reject in the same term still wins. The statements for accept,
    // reject, and next policy end the term, so default-action must come before them to run at all.
    Stream.of(
            all.stream().filter(then -> !isFinalThen(then)),
            all.stream().filter(JuniperConfiguration::isDefaultActionThen),
            all.stream().filter(then -> isFinalThen(then) && !isDefaultActionThen(then)))
        .flatMap(stream -> stream)
        .forEach(then -> then.applyTo(thenStatements, this, _c, _w));
    return thenStatements;
  }

  @VisibleForTesting
  static TraceableStatement toTraceableStatement(
      List<Statement> statements, String termName, String policyName, String fileName) {
    return new TraceableStatement(
        TraceElement.builder()
            .add("Matched ")
            .add(
                String.format(
                    "policy-statement %s term %s",
                    escapeNameIfNeeded(policyName), escapeNameIfNeeded(termName)),
                new VendorStructureId(
                    fileName,
                    POLICY_STATEMENT_TERM.getDescription(),
                    computePolicyStatementTermName(policyName, termName)))
            .build(),
        statements);
  }

  private Set<org.batfish.datamodel.StaticRoute> toStaticRoutes(StaticRouteV4 route) {
    String nextTable = route.getNextTable();
    Prefix prefix = route.getPrefix();
    String nextVrf = null;
    if (nextTable != null) {
      RibId ribId = toRibId(getHostname(), nextTable, _w);
      if (ribId == null) {
        _w.redFlagf(
            "Static route for prefix %s contains illegal next-table value: %s", prefix, nextTable);
        return ImmutableSet.of();
      }
      if (!ribId.getRibName().equals(RibId.DEFAULT_RIB_NAME)) {
        _w.unimplementedf("next-table support is currently limited to %s", RIB_IPV4_UNICAST);
        return ImmutableSet.of();
      }
      nextVrf = ribId.getVrfName();
    }
    if (nextVrf != null && !route.getQualifiedNextHops().isEmpty()) {
      _w.redFlagf(
          "Static route for prefix %s illegally contains both next-table and"
              + " qualified-next-hop",
          prefix);
      return ImmutableSet.of();
    }
    if (route.getDrop() && !route.getQualifiedNextHops().isEmpty()) {
      _w.redFlagf(
          "Static route for prefix %s cannot contain both discard nexthop and"
              + " qualified-next-hop. Ignoring this route.",
          prefix);
      return ImmutableSet.of();
    }
    ImmutableSet.Builder<org.batfish.datamodel.StaticRoute> viStaticRoutes = ImmutableSet.builder();

    // static route corresponding to the next hop
    boolean noInstall = !firstNonNull(route.getInstall(), Boolean.TRUE);
    // TOOD: return routing-instance-level default setting instead of false
    boolean resolve = firstNonNull(route.getResolve(), Boolean.FALSE);

    org.batfish.datamodel.StaticRoute.Builder rBuilder =
        org.batfish.datamodel.StaticRoute.builder()
            .setNetwork(prefix)
            .setAdministrativeCost(route.getDistance())
            .setMetric(route.getMetric())
            .setTag(firstNonNull(route.getTag(), Route.UNSET_ROUTE_TAG))
            .setNonForwarding(noInstall)
            .setRecursive(resolve);
    if (route.getDrop() || noInstall) {
      viStaticRoutes.add(rBuilder.setNextHop(NextHopDiscard.instance()).build());
    } else if (nextVrf != null) {
      viStaticRoutes.add(rBuilder.setNextHop(NextHopVrf.of(nextVrf)).build());
    } else if (!route.getNextHopInterface().isEmpty() || !route.getNextHopIp().isEmpty()) {
      for (String nhInt : route.getNextHopInterface()) {
        viStaticRoutes.add(rBuilder.setNextHop(NextHopInterface.of(nhInt)).build());
      }
      for (Ip nhIp : route.getNextHopIp()) {
        if (nhIp.equals(Ip.ZERO)) {
          // next-hop 0.0.0.0 is not a valid next-hop IP, treat as discard.
          viStaticRoutes.add(rBuilder.setNextHop(NextHopDiscard.instance()).build());
        } else {
          viStaticRoutes.add(rBuilder.setNextHop(NextHopIp.of(nhIp)).build());
        }
      }
    }

    // populating static routes from each qualified next hop while overriding applicable properties
    for (QualifiedNextHop qualNextHop : route.getQualifiedNextHops().values()) {
      org.batfish.datamodel.StaticRoute.Builder qrBuilder =
          org.batfish.datamodel.StaticRoute.builder()
              .setNetwork(prefix)
              .setAdministrativeCost(route.getDistance())
              .setMetric(route.getMetric())
              .setTag(firstNonNull(route.getTag(), Route.UNSET_ROUTE_TAG))
              .setNonForwarding(noInstall)
              .setRecursive(resolve);

      qrBuilder.setNextHop(
          noInstall
              ? NextHopDiscard.instance()
              : NextHop.legacyConverter(
                  qualNextHop.getNextHop().getNextHopInterface(),
                  qualNextHop.getNextHop().getNextHopIp()));
      Optional.ofNullable(qualNextHop.getPreference()).ifPresent(qrBuilder::setAdministrativeCost);
      Optional.ofNullable(qualNextHop.getMetric()).ifPresent(qrBuilder::setMetric);
      Optional.ofNullable(qualNextHop.getTag()).ifPresent(qrBuilder::setTag);
      viStaticRoutes.add(qrBuilder.build());
    }
    return viStaticRoutes.build();
  }

  @VisibleForTesting
  static RouteFilterList toRouteFilterList(PrefixList prefixList, String vendorConfigFilename) {
    List<org.batfish.datamodel.RouteFilterLine> lines =
        prefixList.getPrefixes().stream()
            .map(prefix ->
                new org.batfish.datamodel.RouteFilterLine(
                    LineAction.PERMIT, prefix, SubRange.singleton(prefix.getPrefixLength())))
            .collect(ImmutableList.toImmutableList());
    return new RouteFilterList(
        prefixList.getName(),
        lines,
        new VendorStructureId(
            vendorConfigFilename,
            JuniperStructureType.PREFIX_LIST.getDescription(),
            prefixList.getName()));
  }

  @Override
  public List<Configuration> toVendorIndependentConfigurations() throws VendorConversionException {
    ImmutableList.Builder<Configuration> outputConfigurations = ImmutableList.builder();
    _logicalSystems.keySet().stream()
        .map(this::toVendorIndependentConfiguration)
        .forEach(outputConfigurations::add);
    outputConfigurations.add(toVendorIndependentConfiguration());
    return outputConfigurations.build();
  }

  /** Creates and returns a vendor-independent configuration for the named logical-system. */
  private Configuration toVendorIndependentConfiguration(@Nullable String logicalSystemName) {
    JuniperConfiguration lsConfig = cloneConfiguration();
    lsConfig.processLogicalSystemConfiguration(logicalSystemName, this);
    return lsConfig.toVendorIndependentConfiguration();
  }

  private void processLogicalSystemConfiguration(
      @Nonnull String logicalSystemName, @Nonnull JuniperConfiguration masterConfiguration) {
    // Note that 'this' is the cloned configuration

    LogicalSystem ls = _logicalSystems.get(logicalSystemName);

    // Delete logical systems since they are no longer in scope
    _logicalSystems.clear();

    // Apply logical system settings onto cloned master
    // TODO: review which structures are shadowed, and which replaced entirely.
    _masterLogicalSystem.getApplications().putAll(ls.getApplications());
    _masterLogicalSystem.getApplicationSets().putAll(ls.getApplicationSets());
    _masterLogicalSystem.getAsPathGroups().putAll(ls.getAsPathGroups());
    // inherited?
    _masterLogicalSystem.getAuthenticationKeyChains().putAll(ls.getAuthenticationKeyChains());
    _masterLogicalSystem
        .getChassisFpcAutoSpeedDetection()
        .putAll(ls.getChassisFpcAutoSpeedDetection());
    _masterLogicalSystem.getChassisPicPortCounts().putAll(ls.getChassisPicPortCounts());
    _masterLogicalSystem.getChassisPicSpeeds().putAll(ls.getChassisPicSpeeds());
    _masterLogicalSystem
        .getChassisPicTunnelServiceBandwidths()
        .putAll(ls.getChassisPicTunnelServiceBandwidths());
    _masterLogicalSystem.getChassisPortSubPortCounts().putAll(ls.getChassisPortSubPortCounts());
    _masterLogicalSystem.getChassisPortSpeeds().putAll(ls.getChassisPortSpeeds());
    _masterLogicalSystem.getNamedCommunities().putAll(ls.getNamedCommunities());
    _masterLogicalSystem.setDefaultAddressSelection(ls.getDefaultAddressSelection());
    if (ls.getDefaultCrossZoneAction() != null) {
      _masterLogicalSystem.setDefaultCrossZoneAction(ls.getDefaultCrossZoneAction());
    }
    if (ls.getDefaultInboundAction() != null) {
      _masterLogicalSystem.setDefaultInboundAction(ls.getDefaultInboundAction());
    }
    _masterLogicalSystem.setManagementInstance(ls.getManagementInstance());
    _masterLogicalSystem.setDefaultRoutingInstance(ls.getDefaultRoutingInstance());
    _masterLogicalSystem.getDnsServers().clear();
    _masterLogicalSystem.getDnsServers().addAll(ls.getDnsServers());
    _masterLogicalSystem.getDnsForwarders().clear();
    _masterLogicalSystem.getDnsForwarders().addAll(ls.getDnsForwarders());
    _masterLogicalSystem.getDnsProxyInterfaces().clear();
    _masterLogicalSystem.getDnsProxyInterfaces().addAll(ls.getDnsProxyInterfaces());
    _masterLogicalSystem.getFirewallFilters().putAll(ls.getFirewallFilters());
    _masterLogicalSystem.getFirewallFilters6().putAll(ls.getFirewallFilters6());
    _masterLogicalSystem.getSecurityPolicies().putAll(ls.getSecurityPolicies());
    _masterLogicalSystem.getAddressBooks().putAll(ls.getAddressBooks());
    _masterLogicalSystem.getIkeGateways().clear();
    _masterLogicalSystem.getIkeGateways().putAll(ls.getIkeGateways());
    _masterLogicalSystem.getIkePolicies().clear();
    _masterLogicalSystem.getIkePolicies().putAll(ls.getIkePolicies());
    _masterLogicalSystem.getIkeProposals().clear();
    _masterLogicalSystem.getIkeProposals().putAll(ls.getIkeProposals());
    ls.getInterfaces()
        .forEach((ifaceName, lsMasterIface) -> {
          Interface masterPhysicalInterface = _masterLogicalSystem.getInterfaces().get(ifaceName);
          if (masterPhysicalInterface == null) {
            // the physical interface is not mentioned globally, so just copy the whole thing
            // from the logical system
            _masterLogicalSystem.getInterfaces().put(ifaceName, lsMasterIface);
            return;
          }
          // copy units from logical system
          masterPhysicalInterface.getUnits().putAll(lsMasterIface.getUnits());
          // delete unassigned units
          masterPhysicalInterface.getUnits().keySet().retainAll(lsMasterIface.getUnits().keySet());
          // reset parent on copied units to master physical interface
          masterPhysicalInterface
              .getUnits()
              .values()
              .forEach(unit -> unit.setParent(masterPhysicalInterface));
        });
    // delete unassigned interfaces
    _masterLogicalSystem.getInterfaces().keySet().retainAll(ls.getInterfaces().keySet());
    // TODO: review SRX logical-systems zone semantics
    _masterLogicalSystem.getInterfaceZones().clear();
    _masterLogicalSystem.getInterfaceZones().putAll(ls.getInterfaceZones());
    _masterLogicalSystem.getIpsecPolicies().clear();
    _masterLogicalSystem.getIpsecPolicies().putAll(ls.getIpsecPolicies());
    _masterLogicalSystem.getIpsecProposals().clear();
    _masterLogicalSystem.getIpsecProposals().putAll(ls.getIpsecProposals());
    _masterLogicalSystem.getNatProxyArp().clear();
    _masterLogicalSystem.getNatProxyArp().putAll(ls.getNatProxyArp());
    _masterLogicalSystem.setNatDestination(ls.getNatDestination());
    _masterLogicalSystem.setNatSource(ls.getNatSource());
    _masterLogicalSystem.setNatStatic(ls.getNatStatic());
    _masterLogicalSystem.getNtpServers().clear();
    _masterLogicalSystem.getNtpServers().putAll(ls.getNtpServers());
    _masterLogicalSystem.getNtpAuthenticationKeys().clear();
    _masterLogicalSystem.getNtpAuthenticationKeys().addAll(ls.getNtpAuthenticationKeys());
    _masterLogicalSystem.getNtpTrustedKeys().clear();
    _masterLogicalSystem.getNtpTrustedKeys().addAll(ls.getNtpTrustedKeys());
    _masterLogicalSystem.getPolicyStatements().putAll(ls.getPolicyStatements());
    _masterLogicalSystem.getConditions().putAll(ls.getConditions());
    _masterLogicalSystem.getPrefixLists().putAll(ls.getPrefixLists());
    _masterLogicalSystem.getRouteFilters().putAll(ls.getRouteFilters());
    _masterLogicalSystem.getRoutingInstances().clear();
    _masterLogicalSystem.getRoutingInstances().putAll(ls.getRoutingInstances());
    // TODO: something with syslog hosts?
    _masterLogicalSystem.getTacplusServers().putAll(ls.getTacplusServers());
    _masterLogicalSystem.getNamedVlans().clear();
    _masterLogicalSystem.getNamedVlans().putAll(ls.getNamedVlans());
    if (ls.getEvpn() != null) {
      _masterLogicalSystem.setEvpn(ls.getEvpn());
    }
    _masterLogicalSystem.getZones().clear();
    _masterLogicalSystem.getZones().putAll(ls.getZones());

    // Ensure unique hostname in case one has not been configured
    if (getHostname() == null) {
      setHostname(
          computeLogicalSystemDefaultHostname(
              masterConfiguration.getHostname(), logicalSystemName));
    }
  }

  public static String computeLogicalSystemDefaultHostname(
      String masterHostname, String logicalSystemName) {
    return String.format("%s~logical_system~%s", masterHostname, logicalSystemName).toLowerCase();
  }

  private @Nonnull JuniperConfiguration cloneConfiguration() {
    JuniperConfiguration clonedConfiguration = SerializationUtils.clone(this);
    clonedConfiguration.setUnrecognized(getUnrecognized());
    clonedConfiguration.setWarnings(_w);
    return clonedConfiguration;
  }

  private Configuration toVendorIndependentConfiguration() throws VendorConversionException {
    String hostname = getHostname();
    _c = new Configuration(hostname, _vendor);
    _c.setAuthenticationKeyChains(
        convertAuthenticationKeyChains(_masterLogicalSystem.getAuthenticationKeyChains()));
    _c.setDnsServers(_masterLogicalSystem.getDnsServers());
    _c.setDomainName(_masterLogicalSystem.getDefaultRoutingInstance().getDomainName());
    _c.setLoggingServers(ImmutableSortedSet.copyOf(_masterLogicalSystem.getSyslogHosts().keySet()));
    _c.setNtpServers(ImmutableSortedSet.copyOf(_masterLogicalSystem.getNtpServers().keySet()));
    ImmutableSortedSet.Builder<String> tacacsServers =
        ImmutableSortedSet.<String>naturalOrder()
            .addAll(_masterLogicalSystem.getTacplusServers().keySet());
    Accounting accounting = _masterLogicalSystem.getAccounting();
    if (accounting != null) {
      // Servers configured under `accounting destination tacplus` are also TACACS+ servers this
      // device communicates with, so include them in the flat set of TACACS+ server addresses.
      tacacsServers.addAll(accounting.getTacplusServers().keySet());
    }
    _c.setTacacsServers(tacacsServers.build());
    _c.getVendorFamily().setJuniper(_masterLogicalSystem.getJf());
    _c.setDeviceModel(DeviceModel.JUNIPER_UNSPECIFIED);

    // Process interface ranges before system-level interface assignments.
    _masterLogicalSystem.expandInterfaceRanges();
    applyChassisPortSpeeds();
    applyTunnelServicesBandwidths();
    applyManagementInstance();

    for (String riName : _masterLogicalSystem.getRoutingInstances().keySet()) {
      _c.getVrfs().put(riName, new Vrf(riName));
    }

    // convert prefix lists to route filter lists
    for (Entry<String, PrefixList> e : _masterLogicalSystem.getPrefixLists().entrySet()) {
      _c.getRouteFilterLists().put(e.getKey(), toRouteFilterList(e.getValue(), _filename));
    }

    // Convert AddressBooks to IpSpaces
    _masterLogicalSystem
        .getAddressBooks()
        .forEach((name, addressBook) -> {
          Map<String, IpSpace> ipspaces = toIpSpaces(name, addressBook);
          _c.getIpSpaces().putAll(ipspaces);
          ipspaces
              .keySet()
              .forEach(ipSpaceName ->
                  _c.getIpSpaceMetadata()
                      .put(
                          ipSpaceName,
                          new IpSpaceMetadata(ipSpaceName, ADDRESS_BOOK.getDescription(), null)));
        });

    // Preprocess filters to do things like handle IPv6, combine filter input-/output-lists
    preprocessFilters();
    convertFirewallFiltersToIpAccessLists();

    // Convert security policies.
    convertSecurityPoliciesToIpAccessLists();

    // convert firewall filters implementing packet policy to PacketPolicy objects
    for (Entry<String, FirewallFilter> e : _masterLogicalSystem.getFirewallFilters().entrySet()) {
      String name = e.getKey();
      FirewallFilter filter = e.getValue();
      if (filter.isUsedForFBF()) {
        // TODO: support other filter families
        if (filter.getFamily() != Family.INET) {
          continue;
        }
        _c.getPacketPolicies().put(name, toPacketPolicy(filter));
      }
    }

    // convert route filters to route filter lists
    for (Entry<String, RouteFilter> e : _masterLogicalSystem.getRouteFilters().entrySet()) {
      String name = e.getKey();
      RouteFilter rf = e.getValue();
      if (rf.getIpv4()) {
        RouteFilterList rfl = new RouteFilterList(name, rf.toRouteFilterLines());
        _c.getRouteFilterLists().put(name, rfl);
      }
    }

    convertNamedCommunities();

    // convert interfaces. Before policies because some policies depend on interfaces
    convertInterfaces();

    // validate xSTP interface references have family ethernet-switching
    validateXstpInterfaces();

    // convert conditions to TrackMethod objects
    _masterLogicalSystem
        .getConditions()
        .forEach((conditionName, condition) ->
            _c.getTrackingGroups()
                .put(computeConditionTrackName(conditionName), toTrackMethod(condition)));

    // convert policy-statements to RoutingPolicy objects
    for (Entry<String, PolicyStatement> e : _masterLogicalSystem.getPolicyStatements().entrySet()) {
      String name = e.getKey();
      PolicyStatement ps = e.getValue();
      RoutingPolicy routingPolicy = toRoutingPolicy(ps);
      _c.getRoutingPolicies().put(name, routingPolicy);
    }

    // set router-id
    if (_masterLogicalSystem.getDefaultRoutingInstance().getRouterId() == null) {
      Interface loopback0 =
          _masterLogicalSystem
              .getDefaultRoutingInstance()
              .getInterfaces()
              .get(FIRST_LOOPBACK_INTERFACE_NAME);
      if (loopback0 != null) {
        Interface loopback0unit0 = loopback0.getUnits().get(FIRST_LOOPBACK_INTERFACE_NAME + ".0");
        if (loopback0unit0 != null) {
          ConcreteInterfaceAddress address = loopback0unit0.getPrimaryAddress();
          if (address != null) {
            // now we should set router-id
            Ip routerId = address.getIp();
            _masterLogicalSystem.getDefaultRoutingInstance().setRouterId(routerId);
          }
        }
      }
    }

    _masterLogicalSystem
        .getIkeProposals()
        .values()
        .forEach(ikeProposal ->
            _c.getIkePhase1Proposals()
                .put(ikeProposal.getName(), toIkePhase1Proposal(ikeProposal)));

    ImmutableSortedMap.Builder<String, IkePhase1Key> ikePhase1KeysBuilder =
        ImmutableSortedMap.naturalOrder();

    // convert ike policies
    for (Entry<String, IkePolicy> e : _masterLogicalSystem.getIkePolicies().entrySet()) {
      String name = e.getKey();
      IkePolicy oldIkePolicy = e.getValue();
      // storing IKE phase 1 policy
      _c.getIkePhase1Policies().put(name, toIkePhase1Policy(oldIkePolicy, ikePhase1KeysBuilder));
    }

    _c.setIkePhase1Keys(ikePhase1KeysBuilder.build());

    // convert ipsec proposals
    ImmutableSortedMap.Builder<String, IpsecPhase2Proposal> ipsecPhase2ProposalsBuilder =
        ImmutableSortedMap.naturalOrder();
    _masterLogicalSystem
        .getIpsecProposals()
        .forEach((ipsecProposalName, ipsecProposal) -> {
          ipsecPhase2ProposalsBuilder.put(ipsecProposalName, toIpsecPhase2Proposal(ipsecProposal));
        });
    _c.setIpsecPhase2Proposals(ipsecPhase2ProposalsBuilder.build());

    // convert ipsec policies
    ImmutableSortedMap.Builder<String, IpsecPhase2Policy> ipsecPhase2PoliciesBuilder =
        ImmutableSortedMap.naturalOrder();
    for (Entry<String, IpsecPolicy> e : _masterLogicalSystem.getIpsecPolicies().entrySet()) {
      ipsecPhase2PoliciesBuilder.put(e.getKey(), toIpsecPhase2Policy(e.getValue()));
    }
    _c.setIpsecPhase2Policies(ipsecPhase2PoliciesBuilder.build());

    // convert Tunnels
    ImmutableSortedMap.Builder<String, IpsecPeerConfig> ipsecPeerConfigBuilder =
        ImmutableSortedMap.naturalOrder();
    for (Entry<String, IpsecVpn> e : _masterLogicalSystem.getIpsecVpns().entrySet()) {
      IpsecPeerConfig ipsecPeerConfig = toIpsecPeerConfig(e.getValue());
      if (ipsecPeerConfig != null) {
        ipsecPeerConfigBuilder.put(e.getKey(), ipsecPeerConfig);
      }
    }
    _c.setIpsecPeerConfigs(ipsecPeerConfigBuilder.build());

    // zones
    for (Zone zone : _masterLogicalSystem.getZones().values()) {
      org.batfish.datamodel.Zone newZone = toZone(zone);
      _c.getZones().put(zone.getName(), newZone);
      if (zone.getAddressBookType() == AddressBookType.INLINED) {
        Map<String, IpSpace> ipSpaces = toIpSpaces(zone.getName(), zone.getAddressBook());
        _c.getIpSpaces().putAll(ipSpaces);
        ipSpaces
            .keySet()
            .forEach(ipSpaceName ->
                _c.getIpSpaceMetadata()
                    .put(
                        ipSpaceName,
                        new IpSpaceMetadata(ipSpaceName, ADDRESS_BOOK.getDescription(), null)));
      }
    }

    // default zone behavior
    _c.setDefaultCrossZoneAction(_masterLogicalSystem.getDefaultCrossZoneAction());
    _c.setDefaultInboundAction(_masterLogicalSystem.getDefaultInboundAction());

    // Before BGP processes, whose EVPN address families list the VXLAN VNIs.
    convertVxlan();

    for (Entry<String, RoutingInstance> e : _masterLogicalSystem.getRoutingInstances().entrySet()) {
      String riName = e.getKey();
      RoutingInstance ri = e.getValue();
      Vrf vrf = _c.getVrfs().get(riName);
      vrf.setRouteDistinguisher(ri.getRouteDistinguisher());

      // dhcp relay
      for (Entry<String, DhcpRelayGroup> e2 : ri.getDhcpRelayGroups().entrySet()) {
        DhcpRelayGroup rg = e2.getValue();
        List<org.batfish.datamodel.Interface> interfaces = new ArrayList<>();
        if (rg.getAllInterfaces()) {
          interfaces.addAll(_c.getAllInterfaces().values());
        } else {
          rg.getInterfaces().stream()
              .map(_c.getAllInterfaces()::get)
              .filter(Objects::nonNull)
              .forEach(interfaces::add);
        }
        String asgName = rg.getActiveServerGroup();
        if (asgName != null) {
          DhcpRelayServerGroup asg = ri.getDhcpRelayServerGroups().get(asgName);
          if (asg != null) {
            for (org.batfish.datamodel.Interface iface : interfaces) {
              iface.setDhcpRelayAddresses(
                  ImmutableList.<Ip>builder()
                      .addAll(iface.getDhcpRelayAddresses())
                      .addAll(asg.getServers())
                      .build());
            }
          }
        }
      }

      // snmp
      SnmpServer snmpServer = ri.getSnmpServer();
      if (snmpServer != null) {
        snmpServer.getCommunities().values().forEach(this::populateCommunityClientIps);
        vrf.setSnmpServer(snmpServer);
        _c.getSnmpTrapServers().addAll(snmpServer.getHosts().keySet());
      }

      // static routes. Each route's getters resolve "static defaults" inheritance on read, so no
      // explicit inheritance step is needed here.
      for (StaticRouteV4 route : ri.getRibs().get(RIB_IPV4_UNICAST).getStaticRoutes().values()) {
        vrf.getStaticRoutes().addAll(toStaticRoutes(route));
      }

      // aggregate routes
      for (AggregateRoute route :
          ri.getRibs().get(RIB_IPV4_UNICAST).getAggregateRoutes().values()) {
        route.inheritUnsetFields(ri.getAggregateRouteDefaults());
        org.batfish.datamodel.GeneratedRoute newAggregateRoute = toAggregateRoute(route);
        vrf.getGeneratedRoutes().add(newAggregateRoute);
      }

      // generated routes
      for (GeneratedRoute route :
          ri.getRibs().get(RIB_IPV4_UNICAST).getGeneratedRoutes().values()) {
        route.inheritUnsetFields(ri.getGeneratedRouteDefaults());
        org.batfish.datamodel.GeneratedRoute newGeneratedRoute = toGeneratedRoute(route);
        vrf.getGeneratedRoutes().add(newGeneratedRoute);
      }

      // Set up import policy for cross-VRF route leaking using instance-import
      // At this point configured policy-statements have already been added to _c as RoutingPolicies
      if (!ri.getInstanceImports().isEmpty()) {
        // Only routes from these VRFs will be considered for import
        List<String> referencedVrfs = getVrfsReferencedByPolicies(ri.getInstanceImports());
        initDefaultRejectPolicy();
        RoutingPolicy instanceImportPolicy = buildInstanceImportRoutingPolicy(ri, _c, riName);
        for (String referencedVrf : referencedVrfs) {
          getOrInitVrfLeakConfig(vrf)
              .addMainRibVrfLeakConfig(
                  MainRibVrfLeakConfig.builder()
                      .setImportFromVrf(referencedVrf)
                      .setImportPolicy(instanceImportPolicy.getName())
                      .build());
        }
        _c.getRoutingPolicies().put(instanceImportPolicy.getName(), instanceImportPolicy);
      }

      /*
       * RIB groups applied to each protocol.
       *
       * 1. ensure default import policies exist
       * 2. convert VS rib groups to VI rib groups on a per-protocol basis
       */
      if (!ri.getAppliedRibGroups().isEmpty()) {
        initDefaultImportPolicies();
      }
      vrf.setAppliedRibGroups(
          ri.getAppliedRibGroups().entrySet().stream()
              .filter(
                  rgEntry -> _masterLogicalSystem.getRibGroups().containsKey(rgEntry.getValue()))
              .collect(
                  ImmutableMap.toImmutableMap(
                      Entry::getKey, // protocol
                      rgEntry ->
                          toRibGroup(
                              _masterLogicalSystem.getRibGroups().get(rgEntry.getValue()),
                              rgEntry.getKey(),
                              _c,
                              riName,
                              _w))));

      // Create OSPF process (oproc will be null iff disable is configured at process level)
      if (!ri.getOspfAreas().isEmpty()) {
        OspfProcess oproc = createOspfProcess(ri);
        if (oproc != null) {
          vrf.setOspfProcesses(ImmutableSortedMap.of(oproc.getProcessId(), oproc));
        }
      }

      // create is-is process
      // is-is runs only if at least one interface has an ISO address, check loopback first
      Optional<IsoAddress> isoAddress =
          _masterLogicalSystem.getDefaultRoutingInstance().getInterfaces().values().stream()
              .filter(i -> i.getName().startsWith(FIRST_LOOPBACK_INTERFACE_NAME))
              .map(Interface::getIsoAddress)
              .filter(Objects::nonNull)
              .min(Comparator.comparing(IsoAddress::toString));
      // Try all the other interfaces if no ISO address on Loopback
      if (!isoAddress.isPresent()) {
        isoAddress =
            _masterLogicalSystem.getDefaultRoutingInstance().getInterfaces().values().stream()
                .map(Interface::getIsoAddress)
                .filter(Objects::nonNull)
                .min(Comparator.comparing(IsoAddress::toString));
      }
      if (isoAddress.isPresent()) {
        // now we should create is-is process
        IsisProcess proc = createIsisProcess(ri, isoAddress.get());
        vrf.setIsisProcess(proc);
      }

      // create bgp process
      if (!ri.getNamedBgpGroups().isEmpty() || !ri.getIpBgpGroups().isEmpty()) {
        BgpProcess proc = createBgpProcess(ri);
        vrf.setBgpProcess(proc);
      }
      if (_masterLogicalSystem.getDefaultAddressSelection()) {
        // When local IP is not explicitly set, the source address is dynamically picked based on
        // the outgoing interface (done in VI land, so we don't need to do anything more here).
        // The exception to this behavior occurs for iBGP and eBGP-multihop sessions when
        // default-address-selection is set.
        getDefaultSourceAddress(ri, _c)
            .ifPresent(ip -> vrf.setSourceIpInference(UseConstantIp.create(ip)));
      }
      convertResolution(ri);
      convertForwardingTableExport(ri);
    }

    // static nats
    if (_masterLogicalSystem.getNatStatic() != null) {
      _w.unimplemented("Static NAT is not currently implemented");
    }

    referencePortVlanNames();

    // Count and mark structure usages and identify undefined references
    JuniperStructureType.CONCRETE_STRUCTURES.forEach(this::markConcreteStructure);
    JuniperStructureType.ABSTRACT_STRUCTURES.asMap().forEach(this::markAbstractStructureAllUsages);

    warnEmptyPrefixLists();

    _c.computeRoutingPolicySources(_w);

    // convert EVPN Type-5 VRF leaking (after VRFs and policies exist)
    convertEvpnVrfLeaking();

    return _c;
  }

  private @Nonnull TrackMethod toTrackMethod(Condition condition) {
    IfRouteExists ifr = condition.getIfRouteExists();
    if (ifr == null) {
      // TODO: verify empty condition means true
      return TrackMethods.alwaysTrue();
    }
    Prefix prefix = ifr.getPrefix();
    if (prefix == null) {
      if (ifr.getPrefix6() != null) {
        return TrackMethods.alwaysFalse();
      }
      _w.fatalRedFlag(
          "Missing route address for if-route-exists condition %s. Config will not pass commit"
              + " checks.",
          condition.getName());
      // TODO: verify missing prefix means true
      return TrackMethods.alwaysTrue();
    }
    String table = ifr.getTable();
    String vrf;
    if (table == null) {
      vrf = Configuration.DEFAULT_VRF_NAME;
    } else {
      RibId ribId = toRibId(getHostname(), table, _w);
      if (ribId == null) {
        // unsupported RIB type, already warned in toRibId
        return TrackMethods.alwaysTrue();
      }
      vrf = ribId.getVrfName();
    }
    return TrackMethods.route(prefix, ImmutableSet.of(), vrf);
  }

  private void applyBridgeDomainVlanIds(Map<String, Integer> irbVlanIds) {
    Stream.concat(
            Stream.of(_masterLogicalSystem.getDefaultRoutingInstance()),
            _masterLogicalSystem.getRoutingInstances().values().stream())
        .forEach(ri ->
            ri.getBridgeDomains().forEach((bdName, bd) -> applyBridgeDomainVlanId(bd, irbVlanIds)));
  }

  private void applyBridgeDomainVlanId(BridgeDomain bd, Map<String, Integer> irbVlanIds) {
    BridgeDomainVlanId vlanId = bd.getVlanId();
    if (vlanId == null) {
      return;
    }
    String routingInterfaceName = bd.getRoutingInterface();
    if (routingInterfaceName == null) {
      return;
    }
    // TODO: optimize
    new BridgeDomainVlanIdVoidVisitor() {
      @Override
      public void visitBridgeDomainVlanIdAll() {
        // nothing to do for now
      }

      @Override
      public void visitBridgeDomainVlanIdNone() {
        // nothing to do for now
      }

      @Override
      public void visitBridgeDomainVlanIdNumber(BridgeDomainVlanIdNumber bridgeDomainVlanIdNumber) {
        int vlan = bridgeDomainVlanIdNumber.getVlan();
        irbVlanIds.put(routingInterfaceName, vlan);
        // The irb is down if the bridge domain has no port. Autostate only counts family bridge
        // ports.
        // TODO: Count the other members a bridge domain may have:
        //       - interfaces <name> unit <num> encapsulation vlan-bridge (or interfaces <name>
        //         encapsulation extended-vlan-bridge) with unit <num> vlan-id <vlan-num>
        //       - bridge-domains <name> interface <name>
        //       - bridge-domains <name> vxlan (remote members)
        //       Until then, we disable autostate for such bridge domains by modifying normal vlan
        //       range.
        if (bd.getHasInterface() || bd.getHasVxlan() || hasNonL3UnitWithVlanId(vlan)) {
          _c.setNormalVlanRange(_c.getNormalVlanRange().difference(IntegerSpace.of(vlan)));
        }
      }
    }.visit(vlanId);
  }

  /**
   * Whether some unit has {@code vlan-id} {@code vlan} and no IP address, as a {@code vlan-bridge}
   * unit of a bridge domain does.
   */
  private boolean hasNonL3UnitWithVlanId(int vlan) {
    return _masterLogicalSystem.getInterfaces().values().stream()
        .flatMap(iface -> iface.getUnits().values().stream())
        .anyMatch(unit ->
            Integer.valueOf(vlan).equals(unit.getVlanId())
                && unit.getAllAddresses().isEmpty()
                && unit.getAllAddresses6().isEmpty());
  }

  /**
   * Converts EVPN ip-prefix-routes configuration into EVPN VRF leaking on the VI model. For each RI
   * with ip-prefix-routes and a VNI, creates: (1) Bgpv4ToEvpnVrfLeakConfig on the default VRF
   * (exports from tenant VRF's BGP into EVPN), (2) EvpnToBgpv4VrfLeakConfig on each importing
   * tenant VRF, (3) Layer3Vni on the tenant VRF, and (4) a BGP process with redistribution policy
   * on tenant VRFs that lack one.
   */
  @VisibleForTesting
  void convertEvpnVrfLeaking() {
    Vrf defaultVrf = _c.getVrfs().get(Configuration.DEFAULT_VRF_NAME);
    if (defaultVrf == null) {
      // Can this be an assert? Is defaultVrf always created in the Junos config builder?
      return;
    }
    RoutingInstance defaultRi = _masterLogicalSystem.getDefaultRoutingInstance();
    Ip vtepSourceIp = null;
    SwitchOptions so = _masterLogicalSystem.getSwitchOptions();
    if (so != null && so.getVtepSourceInterface() != null) {
      org.batfish.datamodel.Interface viIface =
          _c.getAllInterfaces().get(so.getVtepSourceInterface());
      if (viIface != null && viIface.getConcreteAddress() != null) {
        vtepSourceIp = viIface.getConcreteAddress().getIp();
      }
    }

    for (Entry<String, RoutingInstance> e : _masterLogicalSystem.getRoutingInstances().entrySet()) {
      String riName = e.getKey();
      RoutingInstance ri = e.getValue();
      if (riName.equals(Configuration.DEFAULT_VRF_NAME)) {
        continue;
      }
      EvpnIpPrefixRoutes ipr = ri.getEvpnIpPrefixRoutes();
      if (ipr == null) {
        if (!ri.getVrfExportPolicies().isEmpty()) {
          _w.unimplementedf(
              "routing-instance %s: \"vrf-export\" is only applied to EVPN type 5 routes", riName);
        }
        continue;
      }

      boolean iprMalformed = false;
      if (ipr.getVni() == null) {
        _w.redFlagf(
            "IP-VRF not created for routing-instance %s: missing \"ip-prefix-routes vni\"", riName);
        iprMalformed = true;
      }
      if (ipr.getAdvertise() == null) {
        _w.redFlagf(
            "IP-VRF not created for routing-instance %s: missing \"ip-prefix-routes advertise\"",
            riName);
        iprMalformed = true;
      }
      if (ipr.getEncapsulation() == null) {
        _w.redFlagf(
            "IP-VRF not created for routing-instance %s: missing \"ip-prefix-routes"
                + " encapsulation\"",
            riName);
        iprMalformed = true;
      }
      // Resolve route-distinguisher
      RouteDistinguisher rd = ri.getRouteDistinguisher();
      if (rd == null) {
        _w.redFlagf(
            "IP-VRF not created for routing-instance %s: missing \"route-distinguisher\"", riName);
        iprMalformed = true;
      }
      if (iprMalformed) {
        continue;
      }

      Vrf tenantVrf = _c.getVrfs().get(riName);

      if (tenantVrf == null) {
        // Can this be an assert as well? Currently, toVendorIndependentConfiguration creates 1:1
        // VRF:RI
        continue;
      }

      // Phase 1: For each RI with ip-prefix-routes and VNI, create export config and Layer3Vni
      // Create Layer3Vni on tenant VRF
      Layer3Vni l3vni =
          Layer3Vni.builder()
              .setVni(ipr.getVni())
              .setSourceAddress(vtepSourceIp)
              .setUdpPort(Vni.DEFAULT_UDP_PORT)
              .setSrcVrf(Configuration.DEFAULT_VRF_NAME)
              .build();
      tenantVrf.addLayer3Vni(l3vni);

      boolean import_or_export_resolved = false;

      // Create BGP process on tenant VRF if needed (for redistribution)
      if (tenantVrf.getBgpProcess() == null) {
        Ip routerId = Optional.ofNullable(ri.getRouterId()).orElse(defaultRi.getRouterId());
        Long localAs = Optional.ofNullable(ri.getAs()).orElse(defaultRi.getAs());
        if (routerId == null) {
          _w.redFlagf("IP-VRF not created for routing-instance %s: missing \"router-id\"", riName);
          continue;
        }
        if (localAs == null) {
          _w.redFlagf(
              "IP-VRF not created for routing-instance %s: missing \"autonomous-system\"", riName);
          continue;
        }
        BgpProcess bgpProc = bgpProcessBuilder().setRouterId(routerId).build();
        tenantVrf.setBgpProcess(bgpProc);
      }

      // Export policy setup
      // vrf-export, when set, decides which routes are exported and which route targets they carry,
      // in place of the export target from vrf-target.
      String vrfExportPolicyName = buildEvpnIprVrfExportPolicy(riName, ri);
      ExtendedCommunity exportRt =
          Optional.ofNullable(ri.getVrfTargetExport()).orElse(ri.getVrfTargetCommunity());
      if (vrfExportPolicyName == null && exportRt == null) {
        // Unusual configuration
        _w.pedantic("IP-VRF missing vrf-target or vrf-target export in routing-instance " + riName);
      } else {
        String bgpExportPolicyName = null;
        if (vrfExportPolicyName != null) {
          bgpExportPolicyName = generatedEvpnIprBgpExportPolicyName(riName);
          buildEvpnIprBgpExportPolicy(bgpExportPolicyName, vrfExportPolicyName);
        }
        // Create Bgpv4ToEvpnVrfLeakConfig on default VRF
        getOrInitVrfLeakConfig(defaultVrf)
            .addBgpv4ToEvpnVrfLeakConfig(
                Bgpv4ToEvpnVrfLeakConfig.builder()
                    .setImportFromVrf(riName)
                    .setSrcVrfRouteDistinguisher(rd)
                    .setAttachRouteTargets(
                        vrfExportPolicyName != null ? ImmutableSet.of() : ImmutableSet.of(exportRt))
                    .setExportPolicy(bgpExportPolicyName)
                    .build());

        // Create redistribution policy on tenant VRF
        String redistPolicyName = generatedEvpnIprRedistPolicyName(riName);
        // Use the configured export policy, or else redistribute connected and static
        BooleanExpr selected =
            ipr.getExportPolicy() != null
                    && _c.getRoutingPolicies().containsKey(ipr.getExportPolicy())
                ? toPolicyCall(ipr.getExportPolicy())
                : new MatchProtocol(RoutingProtocol.CONNECTED, RoutingProtocol.STATIC);
        // vrf-export is applied here to the routes redistributed into BGP, so that its "from
        // protocol" conditions see the protocol of the main RIB route.
        Statement accept =
            vrfExportPolicyName == null
                ? Statements.ReturnTrue.toStaticStatement()
                : new If(
                    new CallExpr(vrfExportPolicyName),
                    ImmutableList.of(Statements.ReturnTrue.toStaticStatement()));
        RoutingPolicy redistPolicy =
            RoutingPolicy.builder()
                .setOwner(_c)
                .setName(redistPolicyName)
                .addStatement(evpnIprSetOriginIgp())
                .addStatement(new If(selected, ImmutableList.of(accept)))
                .addStatement(Statements.ReturnFalse.toStaticStatement())
                .build();
        _c.getRoutingPolicies().put(redistPolicyName, redistPolicy);
        tenantVrf.getBgpProcess().setRedistributionPolicy(redistPolicyName);
        import_or_export_resolved = true;
      }

      // Phase 2: For each RI with an import RT matching an exported RT, create import config
      String importPolicyName = null;
      // Resolve export, import policies or communities

      String vrfImport = buildEvpnIprVrfImportPolicy(riName, ri);
      String iprImport = ipr.getImportPolicy();
      ExtendedCommunity importRt =
          Optional.ofNullable(ri.getVrfTargetImport()).orElse(ri.getVrfTargetCommunity());
      if (vrfImport != null) {
        if (iprImport != null) {
          importPolicyName = generatedEvpnToBgpv4VrfLeakPolicyName(riName);
          RoutingPolicy importPolicy =
              RoutingPolicy.builder()
                  .setOwner(_c)
                  .setName(importPolicyName)
                  .addStatement(
                      new If(
                          new CallExpr(vrfImport),
                          ImmutableList.of(),
                          ImmutableList.of(Statements.ReturnFalse.toStaticStatement())))
                  .addStatement(
                      new If(
                          toPolicyCall(iprImport),
                          ImmutableList.of(Statements.ReturnTrue.toStaticStatement()),
                          ImmutableList.of(Statements.ReturnFalse.toStaticStatement())))
                  .build();
          _c.getRoutingPolicies().put(importPolicyName, importPolicy);
        } else {
          importPolicyName = vrfImport;
        }
      } else if (iprImport != null) {
        importPolicyName = iprImport;
      } else if (importRt != null) {
        // Create import policy matching the RT community
        importPolicyName = generatedEvpnToBgpv4VrfLeakPolicyName(riName);
        RoutingPolicy importPolicy =
            RoutingPolicy.builder()
                .setOwner(_c)
                .setName(importPolicyName)
                .addStatement(
                    new If(
                        new MatchCommunities(
                            InputCommunities.instance(),
                            new HasCommunity(new CommunityIs(importRt))),
                        ImmutableList.of(Statements.ReturnTrue.toStaticStatement())))
                .addStatement(Statements.ReturnFalse.toStaticStatement())
                .build();
        _c.getRoutingPolicies().put(importPolicyName, importPolicy);
      }

      if (importPolicyName != null) {
        getOrInitVrfLeakConfig(tenantVrf)
            .addEvpnToBgpv4VrfLeakConfig(
                EvpnToBgpv4VrfLeakConfig.builder()
                    .setImportFromVrf(Configuration.DEFAULT_VRF_NAME)
                    .setImportPolicy(importPolicyName)
                    .build());
        import_or_export_resolved = true;
      } else {
        _w.pedantic("IP-VRF missing import policy or vrf-target in routing-instance " + riName);
      }

      if (!import_or_export_resolved) {
        _w.redFlagf("IP-VRF missing import or export policy in routing-instance %s", riName);
      }
    }
  }

  /** Routes redistributed into EVPN type 5 from non-BGP sources have origin IGP, not incomplete. */
  private static Statement evpnIprSetOriginIgp() {
    return new If(
        new MatchProtocol(RoutingProtocol.BGP, RoutingProtocol.IBGP),
        ImmutableList.of(),
        ImmutableList.of(new SetOrigin(new LiteralOrigin(OriginType.IGP, null))));
  }

  /**
   * Builds the policy that applies the routing instance's {@code vrf-export} chain, which rejects a
   * route that no policy accepts. Returns its name, or {@code null} if no policy in the chain is
   * defined.
   */
  private @Nullable String buildEvpnIprVrfExportPolicy(String riName, RoutingInstance ri) {
    return buildEvpnIprVrfPolicy(
        generatedEvpnIprVrfExportPolicyName(riName), ri.getVrfExportPolicies());
  }

  /** Like {@link #buildEvpnIprVrfExportPolicy}, for the {@code vrf-import} chain. */
  private @Nullable String buildEvpnIprVrfImportPolicy(String riName, RoutingInstance ri) {
    return buildEvpnIprVrfPolicy(
        generatedEvpnIprVrfImportPolicyName(riName), ri.getVrfImportPolicies());
  }

  private @Nullable String buildEvpnIprVrfPolicy(String name, List<String> policies) {
    List<BooleanExpr> policyCalls =
        policies.stream()
            .filter(_masterLogicalSystem.getPolicyStatements()::containsKey)
            .map(this::toPolicyCall)
            .collect(ImmutableList.toImmutableList());
    if (policyCalls.isEmpty()) {
      return null;
    }
    initDefaultRejectPolicy();
    RoutingPolicy.builder()
        .setOwner(_c)
        .setName(name)
        .addStatement(new SetDefaultPolicy(DEFAULT_REJECT_POLICY_NAME))
        .addStatement(
            new If(
                new FirstMatchChain(policyCalls),
                ImmutableList.of(Statements.ReturnTrue.toStaticStatement()),
                ImmutableList.of(Statements.ReturnFalse.toStaticStatement())))
        .build();
    return name;
  }

  /** Builds the policy applied to routes leaked from a tenant VRF's BGP RIB into EVPN type 5. */
  private void buildEvpnIprBgpExportPolicy(String name, String vrfExportPolicyName) {
    RoutingPolicy.builder()
        .setOwner(_c)
        .setName(name)
        // Redistributed routes have already passed vrf-export; see the redistribution policy.
        .addStatement(
            new If(
                new MatchSourceProtocol(RoutingProtocol.BGP, RoutingProtocol.IBGP),
                ImmutableList.of(
                    new If(
                        new CallExpr(vrfExportPolicyName),
                        ImmutableList.of(),
                        ImmutableList.of(Statements.ReturnFalse.toStaticStatement())))))
        .addStatement(Statements.ReturnTrue.toStaticStatement())
        .build();
  }

  private static String generatedEvpnIprVrfExportPolicyName(String vrfName) {
    return "~EVPN_IPR_VRF_EXPORT_POLICY:" + vrfName + "~";
  }

  private static String generatedEvpnIprVrfImportPolicyName(String vrfName) {
    return "~EVPN_IPR_VRF_IMPORT_POLICY:" + vrfName + "~";
  }

  private static String generatedEvpnIprBgpExportPolicyName(String vrfName) {
    return "~EVPN_IPR_BGP_EXPORT_POLICY:" + vrfName + "~";
  }

  private static String generatedEvpnIprRedistPolicyName(String vrfName) {
    return "~EVPN_IPR_REDIST_POLICY:" + vrfName + "~";
  }

  private static String generatedEvpnToBgpv4VrfLeakPolicyName(String vrfName) {
    return "~EVPN_TO_BGPV4_VRF_LEAK_POLICY:" + vrfName + "~";
  }

  /**
   * Returns the name of the export policy of a peer's EVPN address family, given the policy that
   * the peer otherwise exports with.
   *
   * <p>Junos prepends the router's AS when it advertises a route learned from a VRF's eBGP neighbor
   * as an EVPN type 5 route on an iBGP session with a different {@code local-as}. Its own EVPN RIB
   * holds the route without that AS.
   */
  private String evpnPeerExportPolicy(
      RoutingInstance routingInstance, IpBgpGroup ig, boolean ibgp, String peerExportPolicyName) {
    Long routerAs = _masterLogicalSystem.getDefaultRoutingInstance().getAs();
    if (!routingInstance.getName().equals(Configuration.DEFAULT_VRF_NAME)
        || !ibgp
        || routerAs == null
        || routerAs.equals(ig.getLocalAs())
        || _masterLogicalSystem.getRoutingInstances().values().stream()
            .allMatch(ri -> ri.getEvpnIpPrefixRoutes() == null)) {
      return peerExportPolicyName;
    }
    String name =
        generatedBgpPeerEvpnExportPolicyName(
            routingInstance.getName(), ig.getRemoteAddress().toString());
    // Routes the router learned over eBGP, whether in a VRF or from an EVPN neighbor.
    ImmutableList.Builder<BooleanExpr> learnedOverEbgp = ImmutableList.builder();
    learnedOverEbgp.add(
        new MatchProtocol(RoutingProtocol.BGP), new MatchSourceProtocol(RoutingProtocol.BGP));
    // Exclude those from eBGP EVPN neighbors, recognized by the first AS of the path.
    String evpnEbgpAses =
        routingInstance.getIpBgpGroups().values().stream()
            .filter(g -> Boolean.TRUE.equals(g.getEvpnAf()) && g.getPeerAs() != null)
            .filter(g -> !g.getPeerAs().equals(g.getLocalAs()))
            .map(g -> g.getPeerAs().toString())
            .distinct()
            .sorted()
            .collect(Collectors.joining("|"));
    if (!evpnEbgpAses.isEmpty()) {
      learnedOverEbgp.add(
          new Not(
              MatchAsPath.of(
                  InputAsPath.instance(), AsPathMatchRegex.of("^(" + evpnEbgpAses + ")($| )"))));
    }
    RoutingPolicy.builder()
        .setOwner(_c)
        .setName(name)
        .addStatement(
            new If(
                new Conjunction(learnedOverEbgp.build()),
                ImmutableList.of(
                    new PrependAsPath(
                        new LiteralAsList(ImmutableList.of(new ExplicitAs(routerAs)))))))
        .addStatement(
            new If(
                new CallExpr(peerExportPolicyName),
                ImmutableList.of(Statements.ReturnTrue.toStaticStatement()),
                ImmutableList.of(Statements.ReturnFalse.toStaticStatement())))
        .build();
    return name;
  }

  /**
   * Builds the policy that discards received EVPN routes carrying no route target that this device
   * imports, and returns its name. Junos does this unless {@code keep all} is configured, which is
   * the default on a route reflector and on an AS boundary router.
   *
   * <p>Returns {@code null}, to keep every route, if {@code routingInstance} has a route reflector
   * client or an external EVPN neighbor, or if some import route target cannot be determined.
   */
  private @Nullable String buildEvpnRouteTargetImportPolicy(RoutingInstance routingInstance) {
    Collection<IpBgpGroup> neighbors = routingInstance.getIpBgpGroups().values();
    if (neighbors.stream().noneMatch(ig -> Boolean.TRUE.equals(ig.getEvpnAf()))
        || neighbors.stream().anyMatch(ig -> ig.getClusterId() != null)
        || neighbors.stream()
            .anyMatch(ig -> Boolean.TRUE.equals(ig.getEvpnAf()) && !isInternalBgpPeer(ig))) {
      return null;
    }
    Optional<List<BooleanExpr>> imports = toEvpnImportRouteTargetMatches();
    if (!imports.isPresent()) {
      return null;
    }
    String name = "~EVPN_ROUTE_TARGET_IMPORT_POLICY:" + routingInstance.getName() + "~";
    RoutingPolicy.builder()
        .setOwner(_c)
        .setName(name)
        .addStatement(
            new If(
                new Disjunction(imports.get()),
                ImmutableList.of(Statements.ReturnTrue.toStaticStatement())))
        .addStatement(Statements.ReturnFalse.toStaticStatement())
        .build();
    return name;
  }

  private static boolean isInternalBgpPeer(IpBgpGroup ig) {
    if (ig.getType() != null) {
      return ig.getType() == BgpGroupType.INTERNAL;
    }
    return ig.getPeerAs() != null && ig.getPeerAs().equals(ig.getLocalAs());
  }

  /**
   * Returns the conditions under which some instance imports a route, by {@code vrf-target} or
   * {@code vrf-import}, or {@link Optional#empty()} if they cannot all be determined.
   */
  private Optional<List<BooleanExpr>> toEvpnImportRouteTargetMatches() {
    Set<ExtendedCommunity> targets = new LinkedHashSet<>();
    Set<String> policies = new LinkedHashSet<>();
    for (RoutingInstance ri : _masterLogicalSystem.getRoutingInstances().values()) {
      RoutingInstanceType type = ri.getInstanceType();
      // "vrf-target auto" is not extracted from these instance types.
      if (type == RoutingInstanceType.EVPN
          || type == RoutingInstanceType.MAC_VRF
          || type == RoutingInstanceType.VIRTUAL_SWITCH) {
        return Optional.empty();
      }
      ExtendedCommunity target =
          Optional.ofNullable(ri.getVrfTargetImport()).orElse(ri.getVrfTargetCommunity());
      if (type == RoutingInstanceType.VRF
          && target == null
          && ri.getVrfImportPolicies().isEmpty()) {
        return Optional.empty();
      }
      Optional.ofNullable(target).ifPresent(targets::add);
      policies.addAll(ri.getVrfImportPolicies());
    }

    SwitchOptions so = _masterLogicalSystem.getSwitchOptions();
    if (so != null) {
      if (so.hasVrfTargetAuto()) {
        return Optional.empty();
      }
      Optional.ofNullable(so.getVrfTargetImport()).ifPresent(targets::add);
      Optional.ofNullable(toRouteTarget(null, so.getVrfTargetCommunityOrAuto()))
          .ifPresent(targets::add);
      policies.addAll(so.getVrfImportPolicies());
    }

    for (VniOptions vni : _masterLogicalSystem.getVniOptions().values()) {
      ExtendedCommunityOrAuto both = vni.getVrfTargetCommunityOrAuto();
      if (both != null && both.isAuto()) {
        return Optional.empty();
      }
      Optional.ofNullable(vni.getVrfTargetImport()).ifPresent(targets::add);
      Optional.ofNullable(toRouteTarget(null, both)).ifPresent(targets::add);
    }

    ImmutableList.Builder<BooleanExpr> matches = ImmutableList.builder();
    for (ExtendedCommunity target : targets) {
      matches.add(
          new MatchCommunities(
              InputCommunities.instance(), new HasCommunity(new CommunityIs(target))));
    }
    for (String policyName : policies) {
      PolicyStatement policy = _masterLogicalSystem.getPolicyStatements().get(policyName);
      if (policy == null) {
        return Optional.empty();
      }
      for (PsTerm term :
          Iterables.concat(policy.getTerms().values(), ImmutableList.of(policy.getDefaultTerm()))) {
        List<PsThen> thens = term.getThens().getAllThens();
        if (thens.stream().noneMatch(PsThenAccept.class::isInstance)
            && thens.stream().noneMatch(PsThenDefaultActionAccept.class::isInstance)) {
          continue;
        }
        // Only the communities are matched, without the actions of the policy: a term that accepts
        // without naming one may import a route with any route target.
        Set<PsFromCommunity> communities = term.getFroms().getFromCommunities();
        if (communities.isEmpty()) {
          return Optional.empty();
        }
        matches.add(PsFromCommunity.groupToMatchCommunities(_c, communities));
      }
    }
    return Optional.of(matches.build());
  }

  /** Build L3 VNI configs for the EVPN address family on BGP peers. */
  private ImmutableSortedSet<Layer3VniConfig> convertL3VniConfigs() {
    ImmutableSortedSet.Builder<Layer3VniConfig> l3vnis = ImmutableSortedSet.naturalOrder();
    for (Entry<String, RoutingInstance> e : _masterLogicalSystem.getRoutingInstances().entrySet()) {
      String riName = e.getKey();
      RoutingInstance ri = e.getValue();
      if (riName.equals(Configuration.DEFAULT_VRF_NAME)) {
        continue;
      }
      EvpnIpPrefixRoutes ipr = ri.getEvpnIpPrefixRoutes();
      if (ipr == null || ipr.getVni() == null) {
        continue;
      }
      RouteDistinguisher rd = ri.getRouteDistinguisher();
      if (rd == null) {
        continue;
      }
      ExtendedCommunity exportRt = ri.getVrfTargetExport();
      if (exportRt == null) {
        exportRt = ri.getVrfTargetCommunity();
      }
      if (exportRt == null) {
        continue;
      }
      ExtendedCommunity importRt = ri.getVrfTargetImport();
      if (importRt == null) {
        importRt = ri.getVrfTargetCommunity();
      }
      // importRouteTarget is a regex pattern matching route targets
      String importRtPattern = importRt != null ? "^" + importRt.matchString() + "$" : ".*";
      l3vnis.add(
          Layer3VniConfig.builder()
              .setVni(ipr.getVni())
              .setVrf(riName)
              .setRouteDistinguisher(rd)
              .setRouteTarget(exportRt)
              .setImportRouteTarget(importRtPattern)
              .setAdvertiseV4Unicast(true)
              .build());
    }
    return l3vnis.build();
  }

  /** Build L2 VNI configs for the EVPN address family on BGP peers of {@code routingInstance}. */
  private ImmutableSortedSet<org.batfish.datamodel.bgp.Layer2VniConfig> convertL2VniConfigs(
      RoutingInstance routingInstance) {
    SwitchOptions so = _masterLogicalSystem.getSwitchOptions();
    Evpn evpn = _masterLogicalSystem.getEvpn();
    // The VXLAN VNIs of the top-level vlans belong to the default instance.
    if (routingInstance != _masterLogicalSystem.getDefaultRoutingInstance()
        || so == null
        || so.getRouteDistinguisher() == null
        || evpn == null) {
      return ImmutableSortedSet.of();
    }
    ImmutableSortedSet.Builder<org.batfish.datamodel.bgp.Layer2VniConfig> l2vnis =
        ImmutableSortedSet.naturalOrder();
    for (int vni : _c.getDefaultVrf().getLayer2Vnis().keySet()) {
      boolean extended =
          Boolean.TRUE.equals(evpn.getExtendedVniAll())
              || (evpn.getExtendedVniList() != null && evpn.getExtendedVniList().contains(vni));
      if (!extended) {
        continue;
      }
      // vni-options overrides the switch-options vrf-target.
      // TODO: derive the route targets of "vrf-target auto".
      VniOptions vniOptions = _masterLogicalSystem.getVniOptions().get(vni);
      ExtendedCommunity exportRt = null;
      ExtendedCommunity importRt = null;
      if (vniOptions != null) {
        exportRt =
            toRouteTarget(
                vniOptions.getVrfTargetExport(), vniOptions.getVrfTargetCommunityOrAuto());
        importRt =
            toRouteTarget(
                vniOptions.getVrfTargetImport(), vniOptions.getVrfTargetCommunityOrAuto());
      }
      if (exportRt == null) {
        exportRt = toRouteTarget(so.getVrfTargetExport(), so.getVrfTargetCommunityOrAuto());
      }
      if (importRt == null) {
        importRt = toRouteTarget(so.getVrfTargetImport(), so.getVrfTargetCommunityOrAuto());
      }
      if (exportRt == null) {
        continue;
      }
      org.batfish.datamodel.bgp.Layer2VniConfig.Builder l2vni =
          org.batfish.datamodel.bgp.Layer2VniConfig.builder()
              .setVni(vni)
              .setVrf(Configuration.DEFAULT_VRF_NAME)
              .setRouteDistinguisher(so.getRouteDistinguisher())
              .setRouteTarget(exportRt);
      if (importRt != null) {
        l2vni.setImportRouteTarget("^" + importRt.matchString() + "$");
      }
      l2vnis.add(l2vni.build());
    }
    return l2vnis.build();
  }

  /**
   * Returns the route target of one direction: the {@code export} or {@code import} one if
   * configured, else the one for both directions. Returns {@code null} if neither is an explicit
   * community.
   */
  private static @Nullable ExtendedCommunity toRouteTarget(
      @Nullable ExtendedCommunity directed, @Nullable ExtendedCommunityOrAuto both) {
    if (directed != null) {
      return directed;
    }
    return both == null ? null : both.getExtendedCommunity();
  }

  private static @Nonnull VrfLeakConfig getOrInitVrfLeakConfig(Vrf vrf) {
    if (vrf.getVrfLeakConfig() == null) {
      vrf.setVrfLeakConfig(new VrfLeakConfig(false));
    }
    return vrf.getVrfLeakConfig();
  }

  private void convertResolution(RoutingInstance ri) {
    Resolution resolution = ri.getResolution();
    if (resolution == null) {
      return;
    }
    String mainRibName =
        ri.getName().equals(DEFAULT_VRF_NAME)
            ? RIB_IPV4_UNICAST
            : String.format("%s.%s", ri.getName(), RIB_IPV4_UNICAST);
    ResolutionRib rib = resolution.getRibs().get(mainRibName);
    if (rib == null) {
      return;
    }
    List<String> importPolicies =
        ImmutableList.<String>builder()
            .addAll(rib.getImportPolicies())
            .addAll(rib.getInetImportPolicies())
            .build();
    if (importPolicies.isEmpty()) {
      return;
    }
    // Already warned on undefined reference, ignore
    ImmutableList.Builder<BooleanExpr> policyCalls = ImmutableList.builder();
    for (String importPolicy : importPolicies) {
      if (_c.getRoutingPolicies().containsKey(importPolicy)) {
        policyCalls.add(toPolicyCall(importPolicy));
      }
    }

    String policyName = generateResolutionRibImportPolicyName(ri.getName());
    initDefaultAcceptPolicy();
    RoutingPolicy.builder()
        .setOwner(_c)
        .setName(policyName)
        .setStatements(
            ImmutableList.of(
                // A route that no import policy accepts or rejects is accepted
                new SetDefaultPolicy(DEFAULT_ACCEPT_POLICY_NAME),
                // Construct a policy chain based on defined import policies
                new If(
                    new FirstMatchChain(policyCalls.build()),
                    ImmutableList.of(Statements.ReturnTrue.toStaticStatement()),
                    ImmutableList.of(ReturnFalse.toStaticStatement()))))
        .build();
    Vrf vrf = _c.getVrfs().get(ri.getName());
    vrf.setResolutionPolicy(policyName);
    if (vrf.getBgpProcess() != null) {
      // BGP next hops are checked separately from the VRF's resolution policy.
      // TODO: this checks only the longest-prefix match. Junos falls back to a shorter prefix that
      // the policy accepts: https://github.com/batfish/lab-validation/issues/353
      vrf.getBgpProcess().setNextHopIpResolverRestrictionPolicy(policyName);
    }
  }

  private void convertForwardingTableExport(RoutingInstance ri) {
    String policyName = ri.getForwardingTableExportPolicy();
    if (policyName == null) {
      return;
    }
    if (!_c.getRoutingPolicies().containsKey(policyName)) {
      return;
    }
    // Wrap the user's policy in a generated policy that sets the default action to accept. On
    // Junos, routes not explicitly rejected by the forwarding-table export policy are installed in
    // the FIB (the default forwarding-table behavior is accept-all).
    String generatedName = generatedFibExportPolicyName(ri.getName());
    RoutingPolicy.builder()
        .setOwner(_c)
        .setName(generatedName)
        .addStatement(Statements.SetDefaultActionAccept.toStaticStatement())
        .addStatement(
            new If(
                toPolicyCall(policyName),
                ImmutableList.of(Statements.ExitAccept.toStaticStatement()),
                ImmutableList.of(Statements.ExitReject.toStaticStatement())))
        .build();
    _c.getVrfs().get(ri.getName()).setFibExportPolicy(generatedName);
    warnForwardingTableExportActions(policyName);
  }

  /**
   * Emit warnings for policy actions that have no effect in the forwarding-table export context. On
   * Junos, only accept/reject, load-balance, and source-class/destination-class are meaningful; all
   * other attribute mutations (metric, next-hop, community, etc.) are no-ops.
   */
  private void warnForwardingTableExportActions(String policyName) {
    PolicyStatement ps = _masterLogicalSystem.getPolicyStatements().get(policyName);
    if (ps == null) {
      return;
    }
    for (PsTerm term : ps.getTerms().values()) {
      warnForwardingTableExportTermActions(policyName, term);
    }
    warnForwardingTableExportTermActions(policyName, ps.getDefaultTerm());
  }

  private void warnForwardingTableExportTermActions(String policyName, PsTerm term) {
    for (PsThen then : term.getThens().getAllThens()) {
      if (then instanceof PsThenAccept
          || then instanceof PsThenReject
          || then instanceof PsThenDefaultActionAccept
          || then instanceof PsThenDefaultActionReject
          || then instanceof PsThenNextPolicy
          || then instanceof PsThenNextTerm
          || then instanceof PsThenLoadBalance
          || then instanceof PsThenSourceClass
          || then instanceof PsThenDestinationClass) {
        // Control flow or forwarding-table-specific actions — no warning. Source-class and
        // destination-class (SCU/DCU) are only settable from a forwarding-table export policy.
        continue;
      }
      _w.riskyRedFlag(
          "forwarding-table export %s term %s: %s has no effect (only accept/reject, load-balance,"
              + " and source-class/destination-class affect forwarding-table export)",
          policyName, term.getName(), then.getClass().getSimpleName());
    }
  }

  private void convertFirewallFiltersToIpAccessLists() {
    for (Entry<String, FirewallFilter> e : _masterLogicalSystem.getFirewallFilters().entrySet()) {
      String name = e.getKey();
      FirewallFilter filter = e.getValue();
      // TODO: support other filter families
      if (filter.getFamily() != Family.INET) {
        continue;
      }
      IpAccessList list = filterToIpAccessList(filter);
      _c.getIpAccessLists().put(name, list);
    }
  }

  private void convertSecurityPoliciesToIpAccessLists() {
    for (ConcreteFirewallFilter filter : _masterLogicalSystem.getSecurityPolicies().values()) {
      // TODO: support other filter families
      if (filter.getFamily() != Family.INET) {
        continue;
      }
      if (filter.getName().equals(ACL_NAME_GLOBAL_POLICY)) {
        warnUndefinedGlobalPolicyZones(filter);
        if (hasToZoneConstraints(filter)) {
          // A single ACL cannot express to-zone matching, so only per-to-zone ACLs are created.
          continue;
        }
      }
      IpAccessList acl = securityPolicyToIpAccessList(filter);
      _c.getIpAccessLists().put(acl.getName(), acl);
    }
  }

  private void populateCommunityClientIps(SnmpCommunity community) {
    String clientListName = community.getAccessList();
    if (clientListName == null) {
      return;
    }
    // Could be declared in VS as a prefix-list or an SNMP client-list. Prefer the latter.
    PrefixList pl = _masterLogicalSystem.getSnmpClientLists().get(clientListName);
    if (pl == null) {
      pl = _masterLogicalSystem.getPrefixLists().get(clientListName);
    }
    if (pl == null) {
      // Unreferenced error elsewhere.
      return;
    }
    community.setClientIps(
        AclIpSpace.union(
            pl.getPrefixes().stream().map(Prefix::toIpSpace).collect(Collectors.toList())));
  }

  private void preprocessFilters() {
    _masterLogicalSystem.getInterfaces().values().stream()
        .flatMap(i -> Stream.concat(Stream.of(i), i.getUnits().values().stream()))
        .forEach(this::handleFilterLists);

    // Remove ipv6 lines from firewall filters
    //    TODO: instead make both IpAccessList and Ip6AccessList instances
    for (FirewallFilter aFilter : _masterLogicalSystem.getFirewallFilters().values()) {
      if (aFilter instanceof CompositeFirewallFilter) {
        // Terms will be handled transitively.
        continue;
      }
      assert aFilter instanceof ConcreteFirewallFilter;
      ConcreteFirewallFilter filter = (ConcreteFirewallFilter) aFilter;

      Set<String> toRemove =
          filter.getTerms().entrySet().stream()
              .filter(entry -> entry.getValue().getIpv6())
              .map(Entry::getKey)
              .collect(ImmutableSet.toImmutableSet());

      for (String termName : toRemove) {
        filter.getTerms().remove(termName);
      }
    }

    // remove empty firewall filters (ipv6-only filters)
    Map<String, FirewallFilter> allFilters =
        new LinkedHashMap<>(_masterLogicalSystem.getFirewallFilters());
    for (Entry<String, FirewallFilter> e : allFilters.entrySet()) {
      String name = e.getKey();
      FirewallFilter aFilter = e.getValue();
      if (aFilter instanceof CompositeFirewallFilter) {
        continue;
      }
      assert aFilter instanceof ConcreteFirewallFilter;
      ConcreteFirewallFilter filter = (ConcreteFirewallFilter) aFilter;
      if (filter.getTerms().isEmpty()) {
        _masterLogicalSystem.getFirewallFilters().remove(name);
      }
    }
  }

  private void applyChassisPortSpeeds() {
    for (Entry<String, Double> portSpeed : _masterLogicalSystem.getChassisPortSpeeds().entrySet()) {
      String portId = portSpeed.getKey();
      applyChassisPortSpeed("-" + portId, portSpeed.getValue());
      Integer subPortCount = _masterLogicalSystem.getChassisPortSubPortCounts().get(portId);
      if (subPortCount == null) {
        continue;
      }
      for (int subPort = 0; subPort < subPortCount; subPort++) {
        applyChassisPortSpeed("-" + portId + ":" + subPort, portSpeed.getValue());
      }
    }
  }

  private void applyChassisPortSpeed(String interfaceSuffix, double bandwidth) {
    for (Interface iface : _masterLogicalSystem.getInterfaces().values()) {
      if (!iface.getName().endsWith(interfaceSuffix)) {
        continue;
      }
      iface.setBandwidth(bandwidth);
      for (Interface unit : iface.getUnits().values()) {
        unit.setBandwidth(bandwidth);
      }
    }
  }

  /**
   * Applies the {@code tunnel-services bandwidth} of a PIC to its logical tunnel ({@code lt-}) and
   * GRE ({@code gr-}) interfaces and units. A {@code bandwidth} configured on an interface or unit
   * is kept.
   */
  private void applyTunnelServicesBandwidths() {
    _masterLogicalSystem
        .getChassisPicTunnelServiceBandwidths()
        .forEach((picId, bandwidth) -> {
          String ltPrefix = "lt-" + picId + "/";
          String grPrefix = "gr-" + picId + "/";
          _masterLogicalSystem.getInterfaces().values().stream()
              .filter(iface ->
                  iface.getName().startsWith(ltPrefix) || iface.getName().startsWith(grPrefix))
              .flatMap(iface -> Stream.concat(Stream.of(iface), iface.getUnits().values().stream()))
              .filter(i -> i.getBandwidth() == Interface.getDefaultBandwidthByName(i.getName()))
              .forEach(i -> i.setBandwidth(bandwidth));
        });
  }

  /** Converts a filter input-list or output-list into a {@link FirewallFilter}. */
  private void handleFilterLists(Interface i) {
    if (i.getIncomingFilterList() != null) {
      i.setIncomingFilter(
          generateCompositeInterfaceFilter(i.getIncomingFilterList(), i.getName() + "-i"));
    }
    if (i.getOutgoingFilterList() != null) {
      i.setOutgoingFilter(
          generateCompositeInterfaceFilter(i.getOutgoingFilterList(), i.getName() + "-o"));
    }
  }

  /**
   * Generates a {@link FirewallFilter} and stores it in the {@link #_masterLogicalSystem}. Returns
   * the name of the generated filter.
   */
  private @Nonnull String generateCompositeInterfaceFilter(
      @Nonnull List<String> outgoingFilterList, @Nonnull String name) {
    List<FirewallFilter> filtered =
        outgoingFilterList.stream()
            .map(fname -> _masterLogicalSystem.getFirewallFilters().get(fname))
            .filter(Objects::nonNull) // undefined ref
            .collect(ImmutableList.toImmutableList());
    FirewallFilter filter;
    if (!filtered.isEmpty()) {
      filter = new CompositeFirewallFilter(name, filtered);
    } else {
      // No defined terms, instead generate an empty filter which will default-deny.
      filter = new ConcreteFirewallFilter(name, Family.INET);
    }
    _masterLogicalSystem.getFirewallFilters().put(filter.getName(), filter);
    return filter.getName();
  }

  /** Initialize default protocol-specific import policies */
  private void initDefaultImportPolicies() {
    initDefaultBgpImportPolicy();
    initDefaultPseudoProtocolImportPolicy();
  }

  private @Nonnull Optional<Interface> getInterfaceOrUnitByName(@Nonnull String name) {
    for (Interface i : _masterLogicalSystem.getInterfaces().values()) {
      if (name.equals(i.getName())) {
        return Optional.of(i);
      }
      for (Interface u : i.getUnits().values()) {
        if (name.equals(u.getName())) {
          return Optional.of(u);
        }
      }
    }
    return Optional.empty();
  }

  private void validateXstpInterfaces() {
    for (String ifaceName : _masterLogicalSystem.getXstpInterfaceNames()) {
      Optional<Interface> optIface = getInterfaceOrUnitByName(ifaceName);
      if (optIface.isEmpty()) {
        continue;
      }
      Interface iface = optIface.get();
      if (iface.getEthernetSwitching() != null) {
        continue;
      }
      // An xSTP statement names a physical interface, which is resolved to unit 0 above. A tagged
      // interface carries its logical interfaces on the tagged units and need not have a unit 0 at
      // all, so do not report one that the configuration does not contain.
      Interface parent = iface.getParent();
      if (parent != null && parent.getVlanTagging() != VlanTaggingMode.NONE) {
        continue;
      }
      _w.fatalRedFlag("XSTP : Interface %s is not enabled for Ethernet Switching", ifaceName);
    }
  }

  private void convertInterfaces() {
    Map<String, Integer> irbVlanIds = computeIrbVlanIds();

    // Get a stream of all interfaces (including Node interfaces)
    Stream.concat(
            _masterLogicalSystem.getInterfaces().values().stream(),
            _nodeDevices.values().stream()
                .flatMap(nodeDevice -> nodeDevice.getInterfaces().values().stream()))
        .forEach(
            /*
             * For each interface, add it to the VI model. Since Juniper splits attributes
             * between physical and logical (unit) interfaces, do the conversion in two steps.
             * - Physical interface first, with physical attributes: speed, aggregation tracking, etc.
             * - Then all units of the interface. Units have the attributes batfish
             *   cares most about: IPs, MTUs, ACLs, etc.)
             */
            iface -> {
              // Process parent interface
              iface.inheritUnsetFields();
              org.batfish.datamodel.Interface newParentIface = toInterfaceNonUnit(iface);
              if (newParentIface == null) {
                return;
              }
              resolveInterfacePointers(iface.getName(), iface, newParentIface);

              // Process the units, which hold the bulk of the configuration
              iface
                  .getUnits()
                  .values()
                  .forEach(unit -> {
                    unit.inheritUnsetFields();
                    org.batfish.datamodel.Interface newUnitInterface = toInterface(unit);
                    if (newUnitInterface == null) {
                      return;
                    }
                    newUnitInterface.setSpanningTreePortfast(iface.getSpanningTreeEdge());
                    String name = newUnitInterface.getName();
                    // set IRB VLAN ID if assigned
                    newUnitInterface.setVlan(irbVlanIds.get(name));
                    if (unit.getType() == InterfaceType.IRB_UNIT
                        && newUnitInterface.getVlan() == null) {
                      // TODO: May still be active if part of a bridge, though maybe it still
                      //       needs a vlan.
                      _w.redFlagf("Deactivating %s because it has no assigned vlan", name);
                      newUnitInterface.deactivate(InactiveReason.INCOMPLETE);
                    }

                    // Don't create bind dependency for 'irb.XXX' interfcaes, since there isn't
                    // really an 'irb' interface
                    if (!name.startsWith("irb")) {
                      String bindInterface =
                          firstNonNull(
                              unit.getDemuxUnderlyingInterface(), newParentIface.getName());
                      newUnitInterface.addDependency(
                          new Dependency(bindInterface, DependencyType.BIND));
                    }
                    resolveInterfacePointers(unit.getName(), unit, newUnitInterface);
                  });
            });

    deriveIrbMtus();

    /*
     * Do a second pass where we look over all interfaces
     * and set dependency pointers for aggregated interfaces in the VI configuration
     */
    Stream.concat(
            _masterLogicalSystem.getInterfaces().values().stream(),
            _nodeDevices.values().stream()
                .flatMap(nodeDevice -> nodeDevice.getInterfaces().values().stream()))
        .forEach(iface -> {
          if (iface.get8023adInterface() != null) {
            org.batfish.datamodel.Interface viIface =
                _c.getAllInterfaces().get(iface.get8023adInterface());
            if (viIface == null) {
              return;
            }
            viIface.addDependency(new Dependency(iface.getName(), DependencyType.AGGREGATE));
          }
          /*
           * TODO: reth interfaces are NOT aggregates in pure form, but for now approximate them
           * as such. Full support requires chassis clusters and redundancy group support.
           * https://www.juniper.net/documentation/en_US/junos/topics/topic-map/security-chassis-cluster-redundant-ethernet-interfaces.html
           */
          if (iface.getRedundantParentInterface() != null) {
            org.batfish.datamodel.Interface viIface =
                _c.getAllInterfaces().get(iface.getRedundantParentInterface());
            if (viIface == null) {
              return;
            }
            viIface.addDependency(new Dependency(iface.getName(), DependencyType.AGGREGATE));
          }
        });

    Nat snat = _masterLogicalSystem.getNatSource();
    Nat staticNat = _masterLogicalSystem.getNatStatic();

    if (snat == null && staticNat == null) {
      return;
    }

    List<NatRuleSet> sourceNatRuleSetList =
        snat == null
            ? null
            : snat.getRuleSets().values().stream()
                .sorted()
                .collect(ImmutableList.toImmutableList());

    Nat reversedStaticNat = staticNat == null ? null : ReverseStaticNat.reverseNat(staticNat);
    List<NatRuleSet> reversedStaticNatRuleSetList =
        reversedStaticNat == null
            ? null
            : reversedStaticNat.getRuleSets().values().stream()
                .sorted()
                .collect(ImmutableList.toImmutableList());

    Map<NatPacketLocation, AclLineMatchExpr> matchFromLocationExprs =
        fromNatPacketLocationMatchExprs();

    Stream.concat(
            _masterLogicalSystem.getInterfaces().values().stream(),
            _nodeDevices.values().stream()
                .flatMap(nodeDevice -> nodeDevice.getInterfaces().values().stream()))
        .flatMap(i -> i.getUnits().values().stream())
        .forEach(unit -> {
          org.batfish.datamodel.Interface newUnitInterface =
              _c.getAllInterfaces().get(unit.getName());
          if (newUnitInterface == null) {
            // This can happen if the interface is used but not defined
            return;
          }
          Transformation srcTransformation =
              buildOutgoingTransformation(
                  unit, snat, sourceNatRuleSetList, matchFromLocationExprs, null);
          Transformation staticTransformation =
              buildOutgoingTransformation(
                  unit,
                  reversedStaticNat,
                  reversedStaticNatRuleSetList,
                  matchFromLocationExprs,
                  srcTransformation);
          newUnitInterface.setOutgoingTransformation(staticTransformation);
        });
  }

  /**
   * Sets the MTU of each irb unit that has none configured: the smallest protocol MTU of the ports
   * in its VLAN, or the irb's media MTU if the VLAN has no port.
   */
  private void deriveIrbMtus() {
    Interface irb = _masterLogicalSystem.getInterfaces().get("irb");
    if (irb == null) {
      return;
    }
    List<Interface> ports =
        Stream.concat(
                _masterLogicalSystem.getInterfaces().values().stream(),
                _nodeDevices.values().stream()
                    .flatMap(nodeDevice -> nodeDevice.getInterfaces().values().stream()))
            .flatMap(i -> i.getUnits().values().stream())
            .collect(ImmutableList.toImmutableList());
    List<BridgeDomain> bridgeDomains =
        Stream.concat(
                Stream.of(_masterLogicalSystem.getDefaultRoutingInstance()),
                _masterLogicalSystem.getRoutingInstances().values().stream())
            .flatMap(ri -> ri.getBridgeDomains().values().stream())
            .collect(ImmutableList.toImmutableList());
    for (Interface unit : irb.getUnits().values()) {
      String name = unit.getName();
      org.batfish.datamodel.Interface viIrb = _c.getAllInterfaces().get(name);
      if (viIrb == null || unit.getProtocolMtu() != null) {
        continue;
      }
      Integer vlan = viIrb.getVlan();
      // Keep the default if the bridge domain may have ports that are not modeled: a listed
      // interface, or a unit with its vlan-id and no IP address.
      if (bridgeDomains.stream()
          .anyMatch(bd ->
              name.equals(bd.getRoutingInterface())
                  && (bd.getHasInterface() || (vlan != null && hasNonL3UnitWithVlanId(vlan))))) {
        continue;
      }
      OptionalInt smallestPortMtu =
          ports.stream()
              .filter(port -> isPortInVlan(port, vlan))
              .mapToInt(JuniperConfiguration::getLayer2PortProtocolMtu)
              .min();
      viIrb.setMtu(smallestPortMtu.orElse(DEFAULT_IRB_MTU));
    }
  }

  private boolean isPortInVlan(Interface port, @Nullable Integer vlan) {
    org.batfish.datamodel.Interface viPort = _c.getAllInterfaces().get(port.getName());
    if (viPort == null || vlan == null) {
      return false;
    }
    if (viPort.getSwitchportMode() == SwitchportMode.ACCESS) {
      return vlan.equals(viPort.getAccessVlan());
    }
    if (viPort.getSwitchportMode() == SwitchportMode.TRUNK) {
      // native-vlan-id is usually configured on the physical interface.
      return viPort.getAllowedVlans().contains(vlan)
          || vlan.equals(viPort.getNativeVlan())
          || vlan.equals(port.getParent().getNativeVlan());
    }
    return false;
  }

  /** The port's media MTU less the Ethernet header, whether or not the port is tagged. */
  private static int getLayer2PortProtocolMtu(Interface unit) {
    Integer mediaMtu = unit.getParent().getMtu();
    return mediaMtu == null
        ? org.batfish.datamodel.Interface.DEFAULT_MTU
        : mediaMtu - ETHERNET_HEADER_BYTES;
  }

  /** Assigns management interfaces to the dedicated management routing instance. */
  private void applyManagementInstance() {
    if (!_masterLogicalSystem.getManagementInstance()) {
      return;
    }
    RoutingInstance managementRoutingInstance =
        _masterLogicalSystem
            .getRoutingInstances()
            .computeIfAbsent(MANAGEMENT_ROUTING_INSTANCE_NAME, RoutingInstance::new);
    applyManagementInstance(
        _masterLogicalSystem.getInterfaces().values(), managementRoutingInstance);
    for (NodeDevice nodeDevice : _nodeDevices.values()) {
      applyManagementInstance(nodeDevice.getInterfaces().values(), managementRoutingInstance);
    }
  }

  private static void applyManagementInstance(
      Iterable<Interface> interfaces, RoutingInstance managementRoutingInstance) {
    for (Interface iface : interfaces) {
      if (iface.getType() != Interface.InterfaceType.MANAGEMENT) {
        continue;
      }
      iface.setRoutingInstance(managementRoutingInstance);
      for (Interface unit : iface.getUnits().values()) {
        unit.setRoutingInstance(managementRoutingInstance);
      }
    }
  }

  private @Nonnull Map<String, Integer> computeIrbVlanIds() {
    // Set IRB vlan IDs by resolving l3-interface from named VLANs.
    // If more than one named vlan refers to a given l3-interface, we just keep the first assignment
    // and warn.
    Map<String, Integer> irbVlanIds = new HashMap<>();
    for (Vlan vlan : _masterLogicalSystem.getNamedVlans().values()) {
      // note: vlan-id-list is not valid on vlans with an L3 interface configured
      Integer vlanId = vlan.getVlanId();
      String l3Interface = vlan.getL3Interface();
      if (l3Interface == null || vlanId == null) {
        continue;
      }
      if (irbVlanIds.containsKey(l3Interface)) {
        _w.redFlagf(
            "Cannot assign '%s' as the l3-interface of vlan '%s' since it is already assigned"
                + " to vlan '%s'",
            l3Interface, vlanId, irbVlanIds.get(l3Interface));
        continue;
      }
      irbVlanIds.put(l3Interface, vlanId);
      for (String memberIfName : vlan.getInterfaces()) {
        Optional<Interface> optionalInterface = getInterfaceOrUnitByName(memberIfName);
        if (!optionalInterface.isPresent()) {
          continue;
        }
        Interface i = optionalInterface.get();
        EthernetSwitching es = i.getEthernetSwitching();
        if (es != null && (es.getSwitchportMode() != null || !es.getVlanMembers().isEmpty())) {
          _w.redFlagf(
              "Cannot assign '%s' as interface of vlan '%s' since it is already has vlan"
                  + " configuration under family ethernet-switching",
              memberIfName, vlanId);
          continue;
        }
        if (_indirectAccessPorts.containsKey(memberIfName)) {
          _w.redFlagf(
              "Cannot assign '%s' as interface of vlan '%s' since it is already interface of"
                  + " vlan '%s'",
              memberIfName, vlanId, _indirectAccessPorts.get(memberIfName).getName());
          continue;
        }
        _indirectAccessPorts.put(memberIfName, new VlanReference(vlan.getName()));
      }
    }
    for (RoutingInstance routingInstance : _masterLogicalSystem.getRoutingInstances().values()) {
      for (MacVrfVlan vlan : routingInstance.getMacVrfVlans().values()) {
        Integer vlanId = vlan.getVlanId();
        String l3Interface = vlan.getL3Interface();
        if (l3Interface == null || vlanId == null) {
          continue;
        }
        Integer existingVlanId = irbVlanIds.putIfAbsent(l3Interface, vlanId);
        if (existingVlanId != null && !existingVlanId.equals(vlanId)) {
          _w.redFlagf(
              "Cannot assign vlan '%s' to MAC-VRF l3-interface '%s' because it is already assigned"
                  + " to vlan '%s'",
              vlanId, l3Interface, existingVlanId);
        }
      }
    }
    applyBridgeDomainVlanIds(irbVlanIds);
    return irbVlanIds;
  }

  /** Ensure that the interface is placed in VI {@link Configuration} and {@link Vrf} */
  private void resolveInterfacePointers(
      String ifaceName, Interface iface, org.batfish.datamodel.Interface viIface) {
    Vrf vrf = viIface.getVrf();
    String vrfName = vrf.getName();
    _masterLogicalSystem.getRoutingInstances().get(vrfName).getInterfaces().put(ifaceName, iface);
    if (ifaceName.equals("irb")) {
      // there is no 'irb' interface; it is just a namespace with no inheritable parameters
      return;
    }
    _c.getAllInterfaces().put(ifaceName, viIface);
    if (viIface.getOwner() == null) {
      viIface.setOwner(_c);
    }
  }

  private org.batfish.datamodel.Zone toZone(Zone zone) {
    String zoneName = zone.getName();

    FirewallFilter inboundFilter = zone.getInboundFilter();
    IpAccessList inboundFilterList = null;
    if (inboundFilter != null) {
      inboundFilterList = _c.getIpAccessLists().get(inboundFilter.getName());
    }

    FirewallFilter fromHostFilter = zone.getFromHostFilter();
    IpAccessList fromHostFilterList = null;
    if (fromHostFilter != null) {
      fromHostFilterList = _c.getIpAccessLists().get(fromHostFilter.getName());
    }

    FirewallFilter toHostFilter = zone.getToHostFilter();
    IpAccessList toHostFilterList = null;
    if (toHostFilter != null) {
      toHostFilterList = _c.getIpAccessLists().get(toHostFilter.getName());
    }

    org.batfish.datamodel.Zone newZone = new org.batfish.datamodel.Zone(zoneName);
    if (fromHostFilterList != null) {
      newZone.setFromHostFilterName(fromHostFilterList.getName());
    }
    if (inboundFilterList != null) {
      newZone.setInboundFilterName(inboundFilterList.getName());
    }
    if (toHostFilterList != null) {
      newZone.setToHostFilterName(toHostFilterList.getName());
    }

    newZone.setInboundInterfaceFiltersNames(new TreeMap<>());
    for (Entry<String, ConcreteFirewallFilter> e : zone.getInboundInterfaceFilters().entrySet()) {
      String inboundInterfaceName = e.getKey();
      FirewallFilter inboundInterfaceFilter = e.getValue();
      String inboundInterfaceFilterName = inboundInterfaceFilter.getName();
      org.batfish.datamodel.Interface newIface = _c.getAllInterfaces().get(inboundInterfaceName);
      if (newIface == null) {
        // undefined reference to inboundInterfaceName
        continue;
      }
      newZone.getInboundInterfaceFiltersNames().put(newIface.getName(), inboundInterfaceFilterName);
    }

    newZone.setToZonePoliciesNames(new TreeMap<>());
    for (Entry<String, ConcreteFirewallFilter> e : zone.getToZonePolicies().entrySet()) {
      String toZoneName = e.getKey();
      FirewallFilter toZoneFilter = e.getValue();
      String toZoneFilterName = toZoneFilter.getName();
      newZone.getToZonePoliciesNames().put(toZoneName, toZoneFilterName);
    }

    newZone.setInboundInterfaceFiltersNames(new TreeMap<>());
    for (String ifaceName : zone.getInterfaces()) {
      org.batfish.datamodel.Interface newIface = _c.getAllInterfaces().get(ifaceName);
      if (newIface == null) {
        // undefined reference to ifaceName
        continue;
      }
      newIface.setZoneName(zoneName);
      FirewallFilter inboundInterfaceFilter = zone.getInboundInterfaceFilters().get(ifaceName);
      if (inboundInterfaceFilter != null) {
        newZone
            .getInboundInterfaceFiltersNames()
            .put(newIface.getName(), inboundInterfaceFilter.getName());
      } else if (inboundFilterList != null) {
        newZone
            .getInboundInterfaceFiltersNames()
            .put(newIface.getName(), inboundFilterList.getName());
      }
    }

    return newZone;
  }

  private void warnEmptyPrefixLists() {
    for (Entry<String, PrefixList> e : _masterLogicalSystem.getPrefixLists().entrySet()) {
      String name = e.getKey();
      PrefixList prefixList = e.getValue();
      if (!prefixList.getHasIpv6() && prefixList.getPrefixes().isEmpty()) {
        _w.redFlag("Empty prefix-list: '" + name + "'");
      }
    }
  }

  /**
   * Warns if any policy reachable from the given export policies uses {@code then add-path
   * send-count} while add-path send is not enabled at the BGP group/neighbor level. Junos silently
   * ignores the policy-level directive in that case, so the action is dead config.
   *
   * <p>Reachability follows {@code from policy} subroutine calls (including conjunction form)
   * transitively, since a subroutine's {@code then} actions execute as part of evaluating the
   * calling policy.
   *
   * @param exportPolicies names of policies exported toward the neighbor
   * @param neighbor the neighbor prefix, for the warning message
   */
  private void warnUnreachableAddPathSendCount(List<String> exportPolicies, Prefix neighbor) {
    Set<String> visited = new HashSet<>();
    Queue<String> queue = new ArrayDeque<>(exportPolicies);
    while (!queue.isEmpty()) {
      String policyName = queue.remove();
      if (!visited.add(policyName)) {
        continue;
      }
      PolicyStatement policy = _masterLogicalSystem.getPolicyStatements().get(policyName);
      if (policy == null) {
        continue;
      }
      for (PsTerm term :
          Iterables.concat(ImmutableList.of(policy.getDefaultTerm()), policy.getTerms().values())) {
        for (PsThen then : term.getThens().getAllThens()) {
          if (then instanceof PsThenAddPathSendCount psThenAddPathSendCount) {
            _w.riskyRedFlag(
                "policy-statement %s term %s: 'then add-path send-count %d' has no effect because"
                    + " add-path send is not enabled at the BGP group level for neighbor %s",
                policyName, term.getName(), psThenAddPathSendCount.getSendCount(), neighbor);
          }
        }
        // Follow `from policy` subroutine calls transitively.
        PsFroms froms = term.getFroms();
        for (PsFromPolicyStatement from : froms.getFromPolicyStatements()) {
          queue.add(from.getPolicyStatement());
        }
        for (PsFromPolicyExpression from : froms.getFromPolicyExpressions()) {
          queue.addAll(from.getOperands());
        }
      }
    }
  }

  /**
   * Detects potentially risky terminal actions in policy statements.
   *
   * <p>An unconditional terminal action (accept/reject/next-policy with no match conditions)
   * normally makes all subsequent terms unreachable, which is a common source of routing errors.
   *
   * <p>There is one acceptable exception: It's OK to have EXACTLY ONE unconditional terminal term
   * after an unconditional terminal term. For example: - ACCEPT with no match conditions, followed
   * by a REJECT with no match conditions - REJECT with no match conditions, followed by a NEXT
   * POLICY with no match conditions
   *
   * <p>All other cases are flagged as risky: - Unconditional terminal term followed by a
   * conditional term - Unconditional terminal term followed by a non-terminal term - Unconditional
   * terminal term followed by more than one term
   *
   * @param policy The policy statement to analyze
   */
  private void detectMisplacedTerminalActions(PolicyStatement policy) {
    List<PsTerm> terms = ImmutableList.copyOf(policy.getTerms().values());

    for (int i = 0; i < terms.size() - 1; i++) { // Skip last term
      PsTerm currentTerm = terms.get(i);

      // Check if term has no match conditions (matches everything)
      // A term with no match conditions and a terminal action can make subsequent terms unreachable
      if (!currentTerm.hasAtLeastOneFrom() && !currentTerm.hasAtLeastOneTo()) {

        Optional<PsThen> terminalAction = getTerminalAction(currentTerm);
        if (terminalAction.isPresent()) {

          // Special case: It's acceptable to have EXACTLY ONE unconditional terminal term
          // after an unconditional terminal term, with a single terminal "then", as default
          // terminal terms are common.
          if (i == terms.size() - 2) {
            PsTerm nextTerm = terms.get(i + 1);

            // Check if the next term is also unconditional
            if (!nextTerm.hasAtLeastOneFrom() && !nextTerm.hasAtLeastOneTo()) {

              // Check if the next term also has a terminal action
              Optional<PsThen> nextTerminalAction = getTerminalAction(nextTerm);
              if (nextTerminalAction.isPresent()) {
                // Check that the terminal action is the ONLY action.
                // If there are multiple thens, some are likely mutating actions that are skipped
                List<PsThen> allThens = nextTerm.getThens().getAllThens();
                if (allThens.size() == 1) {
                  return;
                }
              }
            }
          }

          // If we reach here, it's not the acceptable case, so flag it as risky
          // Get the terminal action name for the warning
          String actionName = getTerminalActionName(terminalAction.get());

          // Calculate how many subsequent terms will be ignored
          int subsequentTermsCount = terms.size() - 1 - i;

          _w.riskyRedFlag(
              "'policy-statement %s term %s then %s' always ends processing, but there %s %d"
                  + " subsequent %s that will not be evaluated",
              policy.getName(),
              currentTerm.getName(),
              actionName,
              subsequentTermsCount == 1 ? "is" : "are",
              subsequentTermsCount,
              subsequentTermsCount == 1 ? "term" : "terms");
          // Just warn once per policy statement
          return;
        }
      }
    }
  }

  /** Get the terminal action from a term, if any */
  private Optional<PsThen> getTerminalAction(PsTerm term) {
    if (term.getThens() == null) {
      return Optional.empty();
    }

    List<PsThen> allThens = term.getThens().getAllThens();
    // `next term` overrides any accept/reject in the same term: at runtime the route falls
    // through to the next term, so this term is not terminal. (`next term` and `next policy`
    // share a last-wins slot in PsThens, so at most one is present here.)
    if (allThens.stream().anyMatch(t -> t instanceof PsThenNextTerm)) {
      return Optional.empty();
    }
    // `next policy` similarly suppresses accept/reject at runtime, but it does terminate
    // policy evaluation (returning the route to BGP processing), so it is the terminal action.
    return allThens.stream()
        .filter(then ->
            then instanceof PsThenAccept
                || then instanceof PsThenReject
                || then instanceof PsThenNextPolicy)
        .findFirst();
  }

  /** Get the Junos syntax name for a terminal action */
  private String getTerminalActionName(PsThen terminalAction) {
    if (terminalAction instanceof PsThenAccept) {
      return "accept";
    } else if (terminalAction instanceof PsThenReject) {
      return "reject";
    } else if (terminalAction instanceof PsThenNextPolicy) {
      return "next policy";
    } else {
      throw new IllegalArgumentException(
          "Unknown terminal action type: " + terminalAction.getClass().getSimpleName());
    }
  }

  /**
   * Detects {@code then community add/set X; then community delete Y} same-term sequences where
   * {@code X} and {@code Y} can match overlapping communities, so the just-added community is
   * silently removed by the later delete.
   */
  private void detectCommunityActionOverlaps(PolicyStatement policy) {
    Map<String, NamedCommunity> namedCommunities = _masterLogicalSystem.getNamedCommunities();
    for (PsTerm term : policy.getTerms().values()) {
      if (term.getThens() == null) {
        continue;
      }
      List<PsThen> thens = term.getThens().getAllThens();
      for (int i = 0; i < thens.size(); i++) {
        PsThen earlier = thens.get(i);
        if (!(earlier instanceof PsThenCommunityAdd || earlier instanceof PsThenCommunitySet)) {
          continue;
        }
        String addName =
            earlier instanceof PsThenCommunityAdd psThenCommunityAdd
                ? psThenCommunityAdd.getName()
                : ((PsThenCommunitySet) earlier).getName();
        NamedCommunity addCommunity = namedCommunities.get(addName);
        if (addCommunity == null) {
          continue;
        }
        String addVerb = earlier instanceof PsThenCommunityAdd ? "add" : "set";
        for (int j = i + 1; j < thens.size(); j++) {
          PsThen later = thens.get(j);
          if (!(later instanceof PsThenCommunityDelete psThenCommunityDelete)) {
            continue;
          }
          String delName = psThenCommunityDelete.getName();
          NamedCommunity delCommunity = namedCommunities.get(delName);
          if (delCommunity == null) {
            continue;
          }
          List<String> overlap =
              CommunityActionOverlap.overlappingCommunities(addCommunity, delCommunity);
          if (overlap.isEmpty()) {
            continue;
          }
          _w.riskyRedFlag(
              "'policy-statement %s term %s': then community %s %s adds %s, which is also matched"
                  + " by then community delete %s in the same term, so it is removed",
              policy.getName(),
              term.getName(),
              addVerb,
              addName,
              String.join(", ", overlap),
              delName);
        }
      }
    }
  }

  /**
   * Figure out the router ID for a given {@link RoutingInstance}.
   *
   * <p>Returns either the explicitly set router id, an inferred one, or a {@link Ip#ZERO}
   *
   * <p>For logic, see <a
   * href="https://www.juniper.net/documentation/en_US/junos/topics/reference/configuration-statement/router-id-edit-routing-options.html">Juniper
   * router id page</a>
   */
  @VisibleForTesting
  static @Nonnull Ip getRouterId(RoutingInstance routingInstance) {
    Ip routerId = routingInstance.getRouterId();
    if (routerId != null) {
      return routerId;
    }

    Map<String, Interface> allInterfaces = routingInstance.getInterfaces();
    Map<String, Interface> loopbackInterfaces =
        allInterfaces.entrySet().stream()
            .filter(e -> e.getKey().toLowerCase().startsWith("lo"))
            .collect(Collectors.toMap(Entry::getKey, Entry::getValue));
    Map<String, Interface> routerIdCandidates =
        loopbackInterfaces.isEmpty() ? allInterfaces : loopbackInterfaces;

    return routerIdCandidates.values().stream()
        .filter(Interface::getActive)
        .map(Interface::getPrimaryAddress)
        .filter(Objects::nonNull)
        .map(ConcreteInterfaceAddress::getIp)
        .min(Comparator.naturalOrder())
        .orElse(Ip.ZERO);
  }

  public @Nonnull Map<String, LogicalSystem> getLogicalSystems() {
    return _logicalSystems;
  }

  public LogicalSystem getMasterLogicalSystem() {
    return _masterLogicalSystem;
  }

  @Override
  public String getHostname() {
    return _masterLogicalSystem.getHostname();
  }

  @Override
  public void setHostname(String hostname) {
    _masterLogicalSystem.setHostname(hostname);
  }

  private static @Nullable String interfaceUnitMasterName(String unitName) {
    int pos = unitName.indexOf('.');
    if (pos <= 0) {
      return null;
    }
    String master = unitName.substring(0, pos);
    return master;
  }
}
