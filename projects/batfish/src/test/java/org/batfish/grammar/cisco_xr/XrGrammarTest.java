package org.batfish.grammar.cisco_xr;

import static com.google.common.collect.Iterables.getOnlyElement;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.batfish.common.bdd.BDDMatchers.isZero;
import static org.batfish.common.matchers.ParseWarningMatchers.hasComment;
import static org.batfish.common.matchers.ParseWarningMatchers.hasText;
import static org.batfish.common.matchers.ParseWarningMatchers.isTodo;
import static org.batfish.common.matchers.WarningsMatchers.hasParseWarnings;
import static org.batfish.common.util.Resources.readResource;
import static org.batfish.datamodel.AsPath.ofSingletonAsSets;
import static org.batfish.datamodel.Configuration.DEFAULT_VRF_NAME;
import static org.batfish.datamodel.Names.bgpNeighborStructureName;
import static org.batfish.datamodel.Names.generatedOspfDefaultRouteGenerationPolicyName;
import static org.batfish.datamodel.Names.generatedOspfExportPolicyName;
import static org.batfish.datamodel.Names.generatedOspfInboundDistributeListName;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasNextHopIp;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasPrefix;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasConfigurationFormat;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasInterface;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasRouteFilterList;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasTrackingGroups;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasDefinedStructure;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasDefinedStructureWithDefinitionLines;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasNumReferrers;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasRedFlagWarning;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasReferencedStructure;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasUndefinedReference;
import static org.batfish.datamodel.matchers.HsrpGroupMatchers.hasIps;
import static org.batfish.datamodel.matchers.HsrpGroupMatchers.hasPreempt;
import static org.batfish.datamodel.matchers.HsrpGroupMatchers.hasPriority;
import static org.batfish.datamodel.matchers.HsrpGroupMatchers.hasSourceAddress;
import static org.batfish.datamodel.matchers.HsrpGroupMatchers.hasTrackActions;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasBandwidth;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasEncapsulationVlan;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasHsrpGroup;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasIncomingFilter;
import static org.batfish.datamodel.matchers.InterfaceMatchers.isActive;
import static org.batfish.datamodel.matchers.IpAccessListMatchers.accepts;
import static org.batfish.datamodel.matchers.IpAccessListMatchers.hasName;
import static org.batfish.datamodel.matchers.IpAccessListMatchers.rejects;
import static org.batfish.datamodel.matchers.MapMatchers.hasKeys;
import static org.batfish.datamodel.matchers.ParseVendorConfigurationAnswerElementMatchers.hasParseWarning;
import static org.batfish.datamodel.matchers.RouteFilterListMatchers.permits;
import static org.batfish.datamodel.ospf.OspfNetworkType.BROADCAST;
import static org.batfish.datamodel.ospf.OspfNetworkType.POINT_TO_POINT;
import static org.batfish.datamodel.routing_policy.Common.SUMMARY_ONLY_SUPPRESSION_POLICY_NAME;
import static org.batfish.datamodel.routing_policy.RoutingPolicy.isGenerated;
import static org.batfish.datamodel.routing_policy.expr.IntComparator.EQ;
import static org.batfish.datamodel.routing_policy.expr.IntComparator.GE;
import static org.batfish.datamodel.routing_policy.expr.IntComparator.LE;
import static org.batfish.datamodel.tracking.TrackMethods.interfaceInactive;
import static org.batfish.grammar.cisco_xr.CiscoXrControlPlaneExtractor.DEFAULT_STATIC_ROUTE_DISTANCE;
import static org.batfish.main.BatfishTestUtils.DUMMY_SNAPSHOT_1;
import static org.batfish.main.BatfishTestUtils.configureBatfishTestSettings;
import static org.batfish.representation.cisco_xr.CiscoXrConfiguration.DEFAULT_LOCAL_BGP_WEIGHT;
import static org.batfish.representation.cisco_xr.CiscoXrConfiguration.MAX_ADMINISTRATIVE_COST;
import static org.batfish.representation.cisco_xr.CiscoXrConfiguration.RESOLUTION_POLICY_NAME;
import static org.batfish.representation.cisco_xr.CiscoXrConfiguration.computeAbfIpv4PolicyName;
import static org.batfish.representation.cisco_xr.CiscoXrConfiguration.computeCommunitySetMatchAnyName;
import static org.batfish.representation.cisco_xr.CiscoXrConfiguration.computeCommunitySetMatchEveryName;
import static org.batfish.representation.cisco_xr.CiscoXrConfiguration.computeExtcommunitySetRtName;
import static org.batfish.representation.cisco_xr.CiscoXrConversions.aclLineName;
import static org.batfish.representation.cisco_xr.CiscoXrConversions.generatedVrrpOrHsrpTrackInterfaceDownName;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.AS_PATH_SET;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.BGP_NEIGHBOR;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.BGP_NEIGHBOR_GROUP;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.BGP_SESSION_GROUP;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.CLASS_MAP;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.COMMUNITY_SET;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.DYNAMIC_TEMPLATE;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.ETHERNET_SERVICES_ACCESS_LIST;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.FLOW_EXPORTER_MAP;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.FLOW_MONITOR_MAP;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.INTERFACE;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.IPV4_ACCESS_LIST;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.IPV6_ACCESS_LIST;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.POLICY_MAP;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.PREFIX_SET;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.RD_SET;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.ROUTE_POLICY;
import static org.batfish.representation.cisco_xr.CiscoXrStructureType.SAMPLER_MAP;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.BRIDGE_DOMAIN_INTERFACE;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.BRIDGE_DOMAIN_ROUTED_INTERFACE;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.FLOW_MONITOR_MAP_EXPORTER;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.HSRP_INTERFACE;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.INTERFACE_FLOW_IPV4_MONITOR_EGRESS;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.INTERFACE_FLOW_IPV4_MONITOR_INGRESS;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.INTERFACE_FLOW_IPV4_SAMPLER_EGRESS;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.INTERFACE_FLOW_IPV4_SAMPLER_INGRESS;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.INTERFACE_FLOW_IPV6_MONITOR_EGRESS;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.INTERFACE_FLOW_IPV6_MONITOR_INGRESS;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.INTERFACE_FLOW_IPV6_SAMPLER_EGRESS;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.INTERFACE_FLOW_IPV6_SAMPLER_INGRESS;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.INTERFACE_IPV4_ACCESS_GROUP_COMMON;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.INTERFACE_IPV4_ACCESS_GROUP_EGRESS;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.INTERFACE_IPV4_ACCESS_GROUP_INGRESS;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.INTERFACE_IPV6_ACCESS_GROUP_COMMON;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.INTERFACE_IPV6_ACCESS_GROUP_EGRESS;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.INTERFACE_IPV6_ACCESS_GROUP_INGRESS;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.MPLS_LDP_AF_IPV4_DISCOVERY_TARGETED_HELLO_ACCEPT_FROM;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.MPLS_LDP_AF_IPV4_REDISTRIBUTE_BGP_ADVERTISE_TO;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.MPLS_LDP_AF_IPV6_DISCOVERY_TARGETED_HELLO_ACCEPT_FROM;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.MPLS_LDP_AF_IPV6_REDISTRIBUTE_BGP_ADVERTISE_TO;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.MULTICAST_ROUTING_CORE_TREE_PROTOCOL_RSVP_TE_GROUP_LIST;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.NTP_ACCESS_GROUP_PEER;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.NTP_ACCESS_GROUP_QUERY_ONLY;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.NTP_ACCESS_GROUP_SERVE;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.NTP_ACCESS_GROUP_SERVE_ONLY;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.OSPF_AREA_INTERFACE;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_IGMP_ACCESS_GROUP;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_IGMP_EXPLICIT_TRACKING;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_IGMP_MAXIMUM_GROUPS_PER_INTERFACE;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_IGMP_SSM_MAP_STATIC;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_MLD_ACCESS_GROUP;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_MLD_EXPLICIT_TRACKING;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_MLD_MAXIMUM_GROUPS_PER_INTERFACE;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_MLD_SSM_MAP_STATIC;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_MSDP_CACHE_SA_STATE_LIST;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_MSDP_CACHE_SA_STATE_RP_LIST;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_MSDP_SA_FILTER_IN_LIST;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_MSDP_SA_FILTER_IN_RP_LIST;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_MSDP_SA_FILTER_OUT_LIST;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_MSDP_SA_FILTER_OUT_RP_LIST;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_PIM_ACCEPT_REGISTER;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_PIM_ALLOW_RP_GROUP_LIST;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_PIM_ALLOW_RP_RP_LIST;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_PIM_AUTO_RP_CANDIDATE_RP_GROUP_LIST;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_PIM_BSR_CANDIDATE_RP;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_PIM_MDT_NEIGHBOR_FILTER;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_PIM_MOFRR_FLOW;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_PIM_MOFRR_RIB;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_PIM_NEIGHBOR_FILTER;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_PIM_RPF_TOPOLOGY;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_PIM_RP_ADDRESS;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_PIM_RP_STATIC_DENY;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_PIM_SG_EXPIRY_TIMER;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_PIM_SPT_THRESHOLD;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_PIM_SSM_THRESHOLD_RANGE;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTER_STATIC_ROUTE;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.ROUTE_POLICY_RD_IN;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.SNMP_SERVER_COMMUNITY_ACL4;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.SNMP_SERVER_COMMUNITY_ACL6;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.VRF_EXPORT_ROUTE_POLICY;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.VRF_EXPORT_TO_DEFAULT_VRF_ROUTE_POLICY;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.VRF_IMPORT_FROM_DEFAULT_VRF_ROUTE_POLICY;
import static org.batfish.representation.cisco_xr.CiscoXrStructureUsage.VRF_IMPORT_ROUTE_POLICY;
import static org.batfish.representation.cisco_xr.OspfDefaultInformationOriginate.DEFAULT_METRIC;
import static org.batfish.representation.cisco_xr.OspfDefaultInformationOriginate.DEFAULT_METRIC_TYPE;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.anEmptyMap;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasEntry;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.iterableWithSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Iterables;
import com.google.common.collect.Range;
import com.google.common.collect.Sets;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.antlr.v4.runtime.ParserRuleContext;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.BatfishLogger;
import org.batfish.common.Warning;
import org.batfish.common.Warnings;
import org.batfish.common.WellKnownCommunity;
import org.batfish.common.bdd.IpAccessListToBdd;
import org.batfish.common.bdd.PermitAndDenyBdds;
import org.batfish.config.Settings;
import org.batfish.datamodel.AbstractRoute;
import org.batfish.datamodel.AbstractRouteBuilder;
import org.batfish.datamodel.AclLine;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.BddTestbed;
import org.batfish.datamodel.BgpActivePeerConfig;
import org.batfish.datamodel.BgpRoute;
import org.batfish.datamodel.Bgpv4Route;
import org.batfish.datamodel.Bgpv4Route.Builder;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.ConcreteInterfaceAddress6;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.ConnectedRoute;
import org.batfish.datamodel.DataPlane;
import org.batfish.datamodel.DscpType;
import org.batfish.datamodel.Flow;
import org.batfish.datamodel.GeneratedRoute;
import org.batfish.datamodel.HeaderSpace;
import org.batfish.datamodel.Interface;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.Ip6Wildcard;
import org.batfish.datamodel.IpAccessList;
import org.batfish.datamodel.IpProtocol;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.OriginMechanism;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.OspfExternalRoute;
import org.batfish.datamodel.OspfExternalType1Route;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.Prefix6;
import org.batfish.datamodel.ReceivedFromSelf;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.StaticRoute;
import org.batfish.datamodel.SubRange;
import org.batfish.datamodel.answers.ConvertConfigurationAnswerElement;
import org.batfish.datamodel.answers.ParseVendorConfigurationAnswerElement;
import org.batfish.datamodel.bgp.BgpAggregate;
import org.batfish.datamodel.bgp.Ipv4UnicastAddressFamily;
import org.batfish.datamodel.bgp.MedComparisonScope;
import org.batfish.datamodel.bgp.community.Community;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.bgp.community.StandardCommunity;
import org.batfish.datamodel.ospf.OspfMetricType;
import org.batfish.datamodel.packet_policy.Action;
import org.batfish.datamodel.packet_policy.Drop;
import org.batfish.datamodel.packet_policy.FibLookup;
import org.batfish.datamodel.packet_policy.FibLookupOverrideLookupIp;
import org.batfish.datamodel.packet_policy.IngressInterfaceVrf;
import org.batfish.datamodel.packet_policy.LiteralVrfName;
import org.batfish.datamodel.packet_policy.PacketPolicy;
import org.batfish.datamodel.packet_policy.PacketPolicyEvaluator;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.route.nh.NextHopInterface;
import org.batfish.datamodel.routing_policy.Environment.Direction;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.datamodel.routing_policy.communities.CommunityContext;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchExpr;
import org.batfish.datamodel.routing_policy.communities.CommunitySet;
import org.batfish.datamodel.routing_policy.communities.CommunitySetExpr;
import org.batfish.datamodel.routing_policy.communities.CommunitySetExprEvaluator;
import org.batfish.datamodel.routing_policy.communities.CommunitySetMatchExpr;
import org.batfish.datamodel.tracking.DecrementPriority;
import org.batfish.grammar.silent_syntax.SilentSyntaxCollection;
import org.batfish.main.Batfish;
import org.batfish.main.BatfishTestUtils;
import org.batfish.main.ParserBatfishException;
import org.batfish.main.TestrigText;
import org.batfish.representation.cisco_xr.AddressFamilyType;
import org.batfish.representation.cisco_xr.AsPathSetElem;
import org.batfish.representation.cisco_xr.AsPathSetExpr;
import org.batfish.representation.cisco_xr.AsPathSetReference;
import org.batfish.representation.cisco_xr.AsPathSetVariable;
import org.batfish.representation.cisco_xr.BgpAggregateIpv4Network;
import org.batfish.representation.cisco_xr.BgpIpv6UnicastAddressFamily;
import org.batfish.representation.cisco_xr.BgpProcess;
import org.batfish.representation.cisco_xr.BridgeDomain;
import org.batfish.representation.cisco_xr.CiscoXrConfiguration;
import org.batfish.representation.cisco_xr.CiscoXrStructureType;
import org.batfish.representation.cisco_xr.DfaRegexAsPathSetElem;
import org.batfish.representation.cisco_xr.DistributeList;
import org.batfish.representation.cisco_xr.DistributeList.DistributeListFilterType;
import org.batfish.representation.cisco_xr.DynamicIpv6BgpPeerGroup;
import org.batfish.representation.cisco_xr.ExtcommunitySetRt;
import org.batfish.representation.cisco_xr.ExtcommunitySetRtElemAsColon;
import org.batfish.representation.cisco_xr.ExtcommunitySetRtElemAsDotColon;
import org.batfish.representation.cisco_xr.Hsrp;
import org.batfish.representation.cisco_xr.HsrpAddressFamily;
import org.batfish.representation.cisco_xr.HsrpAddressFamily.Type;
import org.batfish.representation.cisco_xr.HsrpGroup;
import org.batfish.representation.cisco_xr.HsrpInterface;
import org.batfish.representation.cisco_xr.InlineAsPathSet;
import org.batfish.representation.cisco_xr.IosRegexAsPathSetElem;
import org.batfish.representation.cisco_xr.IpBgpPeerGroup;
import org.batfish.representation.cisco_xr.Ipv4AccessList;
import org.batfish.representation.cisco_xr.Ipv4AccessListLine;
import org.batfish.representation.cisco_xr.Ipv6AccessList;
import org.batfish.representation.cisco_xr.Ipv6AccessListLine;
import org.batfish.representation.cisco_xr.Ipv6BgpPeerGroup;
import org.batfish.representation.cisco_xr.LengthAsPathSetElem;
import org.batfish.representation.cisco_xr.LiteralUint16;
import org.batfish.representation.cisco_xr.LiteralUint16Range;
import org.batfish.representation.cisco_xr.LiteralUint32;
import org.batfish.representation.cisco_xr.NamedBgpPeerGroup;
import org.batfish.representation.cisco_xr.NeighborIsAsPathSetElem;
import org.batfish.representation.cisco_xr.OriginatesFromAsPathSetElem;
import org.batfish.representation.cisco_xr.OspfArea;
import org.batfish.representation.cisco_xr.OspfInterfaceSettings;
import org.batfish.representation.cisco_xr.OspfNetworkType;
import org.batfish.representation.cisco_xr.OspfProcess;
import org.batfish.representation.cisco_xr.OspfSettings;
import org.batfish.representation.cisco_xr.PassesThroughAsPathSetElem;
import org.batfish.representation.cisco_xr.PeerAs;
import org.batfish.representation.cisco_xr.PrivateAs;
import org.batfish.representation.cisco_xr.RdSet;
import org.batfish.representation.cisco_xr.RdSetAsDot;
import org.batfish.representation.cisco_xr.RdSetAsPlain16;
import org.batfish.representation.cisco_xr.RdSetAsPlain32;
import org.batfish.representation.cisco_xr.RdSetDfaRegex;
import org.batfish.representation.cisco_xr.RdSetIosRegex;
import org.batfish.representation.cisco_xr.RdSetIpAddress;
import org.batfish.representation.cisco_xr.RdSetIpPrefix;
import org.batfish.representation.cisco_xr.RoutePolicy;
import org.batfish.representation.cisco_xr.RoutePolicyBoolean;
import org.batfish.representation.cisco_xr.RoutePolicyBooleanAsPathIn;
import org.batfish.representation.cisco_xr.RoutePolicyBooleanAsPathIsLocal;
import org.batfish.representation.cisco_xr.RoutePolicyBooleanAsPathLength;
import org.batfish.representation.cisco_xr.RoutePolicyBooleanAsPathNeighborIs;
import org.batfish.representation.cisco_xr.RoutePolicyBooleanAsPathOriginatesFrom;
import org.batfish.representation.cisco_xr.RoutePolicyBooleanAsPathPassesThrough;
import org.batfish.representation.cisco_xr.RoutePolicyBooleanAsPathUniqueLength;
import org.batfish.representation.cisco_xr.RoutePolicyBooleanValidationStateIs;
import org.batfish.representation.cisco_xr.RoutePolicyDispositionStatement;
import org.batfish.representation.cisco_xr.RoutePolicyDispositionType;
import org.batfish.representation.cisco_xr.RoutePolicyElseIfBlock;
import org.batfish.representation.cisco_xr.RoutePolicyIfStatement;
import org.batfish.representation.cisco_xr.RoutePolicyStatement;
import org.batfish.representation.cisco_xr.SimpleExtendedAccessListServiceSpecifier;
import org.batfish.representation.cisco_xr.TagRewritePolicy;
import org.batfish.representation.cisco_xr.TagRewritePop;
import org.batfish.representation.cisco_xr.UnimplementedBoolean;
import org.batfish.representation.cisco_xr.UniqueLengthAsPathSetElem;
import org.batfish.representation.cisco_xr.Vrf;
import org.batfish.representation.cisco_xr.WildcardUint16RangeExpr;
import org.batfish.representation.cisco_xr.WildcardUint32RangeExpr;
import org.batfish.representation.cisco_xr.XrCommunitySet;
import org.batfish.representation.cisco_xr.XrCommunitySetDfaRegex;
import org.batfish.representation.cisco_xr.XrCommunitySetHighLowRangeExprs;
import org.batfish.representation.cisco_xr.XrCommunitySetIosRegex;
import org.batfish.representation.cisco_xr.XrInlineCommunitySet;
import org.batfish.representation.cisco_xr.XrRoutePolicyBooleanCommunityMatchesAny;
import org.batfish.representation.cisco_xr.XrRoutePolicyBooleanCommunityMatchesEvery;
import org.batfish.representation.cisco_xr.XrRoutePolicyDeleteCommunityStatement;
import org.batfish.representation.cisco_xr.XrRoutePolicySetCommunity;
import org.batfish.representation.cisco_xr.XrWildcardCommunitySetElem;
import org.batfish.vendor.VendorStructureId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

/** Tests for {@link CiscoXrParser} and {@link CiscoXrControlPlaneExtractor}. */
@Execution(ExecutionMode.CONCURRENT)
final class XrGrammarTest {
  private final BddTestbed _bddTestbed = new BddTestbed(ImmutableMap.of(), ImmutableMap.of());
  private final IpAccessListToBdd _aclToBdd = _bddTestbed.getAclToBdd();

  static final String TESTCONFIGS_PREFIX = "org/batfish/grammar/cisco_xr/testconfigs/";
  static final String SNAPSHOTS_PREFIX = "org/batfish/grammar/cisco_xr/snapshots/";

  @TempDir public File _folder;

  private Batfish getBatfishForConfigurationNames(String... configurationNames) {
    String[] names =
        Arrays.stream(configurationNames).map(s -> TESTCONFIGS_PREFIX + s).toArray(String[]::new);
    try {
      return BatfishTestUtils.getBatfishForTextConfigs(_folder, names);
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  private Map<String, Configuration> parseTextConfigs(String... configurationNames)
      throws IOException {
    String[] names =
        Arrays.stream(configurationNames).map(s -> TESTCONFIGS_PREFIX + s).toArray(String[]::new);
    return BatfishTestUtils.parseTextConfigs(_folder, names);
  }

  @Test
  void testBgpBestpathMedConfed() throws IOException {
    // Not modeled: IOS-XR confederations are not extracted.
    String hostname = "xr-bgp-med-confed";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    assertThat(
        batfish
            .loadConfigurations(batfish.getSnapshot())
            .get(hostname)
            .getDefaultVrf()
            .getBgpProcess()
            .getMedComparisonScope(),
        equalTo(MedComparisonScope.NEIGHBOR_AS));
    assertThat(
        batfish
            .loadParseVendorConfigurationAnswerElement(batfish.getSnapshot())
            .getWarnings()
            .get("configs/" + hostname)
            .getParseWarnings(),
        contains(allOf(isTodo(), hasText(containsString("confed")))));
  }

  @Test
  void testBgpMedComparisonScopeAlwaysCompareMed() throws IOException {
    String hostname = "xr-bgp-med-scope";
    org.batfish.representation.cisco_xr.BgpProcess proc =
        parseVendorConfig(hostname).getDefaultVrf().getBgpProcess();
    assertThat(proc.getAlwaysCompareMed(), equalTo(true));
    assertThat(proc.getBestpathMedConfed(), equalTo(true));
    assertThat(proc.getBestpathMedMissingAsWorst(), equalTo(true));
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    assertThat(
        batfish
            .loadConfigurations(batfish.getSnapshot())
            .get(hostname)
            .getDefaultVrf()
            .getBgpProcess()
            .getMedComparisonScope(),
        equalTo(MedComparisonScope.ALWAYS));
    assertThat(
        batfish
            .loadParseVendorConfigurationAnswerElement(batfish.getSnapshot())
            .getWarnings()
            .get("configs/" + hostname)
            .getParseWarnings(),
        containsInAnyOrder(
            allOf(isTodo(), hasText(containsString("confed"))),
            allOf(isTodo(), hasText(containsString("missing-as-worst")))));
  }

  @Test
  void testNoBgpBestpathMedConfed() {
    org.batfish.representation.cisco_xr.BgpProcess proc =
        parseVendorConfig("xr-bgp-med-no").getDefaultVrf().getBgpProcess();
    assertThat(proc.getBestpathMedConfed(), equalTo(false));
    assertThat(proc.getBestpathMedMissingAsWorst(), equalTo(true));
    assertThat(
        parseConfig("xr-bgp-med-no").getDefaultVrf().getBgpProcess().getMedComparisonScope(),
        equalTo(MedComparisonScope.NEIGHBOR_AS));
  }

  @Test
  void testNoBgpBestpathMedInVrf() {
    org.batfish.representation.cisco_xr.BgpProcess proc =
        parseVendorConfig("xr-bgp-med-no").getVrfs().get("v1").getBgpProcess();
    assertThat(proc.getAlwaysCompareMed(), equalTo(false));
    assertThat(
        parseConfig("xr-bgp-med-no").getVrfs().get("v1").getBgpProcess().getMedComparisonScope(),
        equalTo(MedComparisonScope.NEIGHBOR_AS));
  }

  @Test
  void testNoBgpBestpathMedAlwaysAndMissingAsWorst() {
    // `no bgp bestpath med always` and `no bgp bestpath med missing-as-worst`.
    org.batfish.representation.cisco_xr.BgpProcess proc =
        parseVendorConfig("xr-bgp-med-no-bestpath").getDefaultVrf().getBgpProcess();
    assertThat(proc.getAlwaysCompareMed(), equalTo(false));
    assertThat(proc.getBestpathMedConfed(), nullValue());
    assertThat(proc.getBestpathMedMissingAsWorst(), equalTo(false));
  }

  @Test
  void testBgpBestpathMedUnset() {
    org.batfish.representation.cisco_xr.BgpProcess unset =
        parseVendorConfig("xr-bgp-med-confed").getDefaultVrf().getBgpProcess();
    assertThat(unset.getAlwaysCompareMed(), nullValue());
    assertThat(unset.getBestpathMedMissingAsWorst(), nullValue());
  }

  @Test
  void testBgpAlwaysCompareMed() {
    CiscoXrConfiguration vc = parseVendorConfig("xr-bgp-always-compare-med");
    assertThat(vc.getDefaultVrf().getBgpProcess().getAlwaysCompareMed(), equalTo(true));
    assertThat(
        parseConfig("xr-bgp-always-compare-med")
            .getDefaultVrf()
            .getBgpProcess()
            .getMedComparisonScope(),
        equalTo(MedComparisonScope.ALWAYS));
  }

  @Test
  void testBgpSendCommunityDefault() {
    Configuration c = parseConfig("bgp-send-community-default");
    Map<Ip, BgpActivePeerConfig> peers = c.getDefaultVrf().getBgpProcess().getActiveNeighbors();
    BiFunction<Map<Ip, BgpActivePeerConfig>, String, Boolean> sendCommunity =
        (neighbors, ip) ->
            neighbors
                .get(Ip.parse(ip))
                .getIpv4UnicastAddressFamily()
                .getAddressFamilyCapabilities()
                .getSendCommunity();

    // iBGP neighbors are sent communities without configuration.
    assertTrue(sendCommunity.apply(peers, "10.0.0.2"));
    assertTrue(sendCommunity.apply(peers, "10.0.0.3"));
    assertTrue(
        sendCommunity.apply(c.getVrfs().get("V").getBgpProcess().getActiveNeighbors(), "10.0.1.2"));
    // eBGP neighbors are sent them only with send-community-ebgp.
    assertFalse(sendCommunity.apply(peers, "10.0.0.4"));
    assertTrue(sendCommunity.apply(peers, "10.0.0.5"));
  }

  @Test
  void testBgpSendExtendedCommunityInheritance() {
    Configuration c = parseConfig("bgp-send-extended-community-inheritance");
    Map<Ip, BgpActivePeerConfig> peers = c.getDefaultVrf().getBgpProcess().getActiveNeighbors();
    Function<String, Boolean> sendExtendedCommunity =
        ip ->
            peers
                .get(Ip.parse(ip))
                .getIpv4UnicastAddressFamily()
                .getAddressFamilyCapabilities()
                .getSendExtendedCommunity();

    // Inherited from the neighbor-group.
    assertTrue(sendExtendedCommunity.apply("10.0.0.2"));
    // The neighbor disables inheritance.
    assertFalse(sendExtendedCommunity.apply("10.0.0.3"));
    // Not configured.
    assertFalse(sendExtendedCommunity.apply("10.0.0.4"));
  }

  private @Nonnull Configuration parseConfig(String hostname) {
    try {
      Map<String, Configuration> configs = parseTextConfigs(hostname);
      assertThat(configs, hasKey(hostname.toLowerCase()));
      Configuration c = configs.get(hostname.toLowerCase());
      assertThat(c, hasConfigurationFormat(ConfigurationFormat.CISCO_IOS_XR));
      // Ensure that we used the CiscoXr parser.
      assertThat(c.getVendorFamily().getCiscoXr(), notNullValue());
      return c;
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  private @Nonnull CiscoXrConfiguration parseVendorConfig(String hostname) {
    String src = readResource(TESTCONFIGS_PREFIX + hostname, UTF_8);
    Settings settings = new Settings();
    configureBatfishTestSettings(settings);
    CiscoXrCombinedParser ciscoXrParser = new CiscoXrCombinedParser(src, settings);
    CiscoXrControlPlaneExtractor extractor =
        new CiscoXrControlPlaneExtractor(
            src,
            ciscoXrParser,
            ConfigurationFormat.CISCO_IOS_XR,
            new Warnings(),
            new SilentSyntaxCollection());
    ParserRuleContext tree =
        Batfish.parse(
            ciscoXrParser, new BatfishLogger(BatfishLogger.LEVELSTR_FATAL, false), settings);
    extractor.processParseTree(DUMMY_SNAPSHOT_1, tree);
    CiscoXrConfiguration vendorConfiguration =
        (CiscoXrConfiguration) extractor.getVendorConfiguration();
    vendorConfiguration.setFilename(TESTCONFIGS_PREFIX + hostname);
    // crash if not serializable
    return SerializationUtils.clone(vendorConfiguration);
  }

  private static void assertRoutingPolicyDeniesRoute(
      RoutingPolicy routingPolicy, AbstractRoute route) {
    assertFalse(
        routingPolicy.process(
            route, Bgpv4Route.testBuilder().setNetwork(route.getNetwork()), Direction.OUT));
  }

  private static void assertRoutingPolicyPermitsRoute(
      RoutingPolicy routingPolicy, AbstractRoute route) {
    assertRoutingPolicyPermitsRoute(
        routingPolicy, route, Bgpv4Route.testBuilder().setNetwork(route.getNetwork()));
  }

  private static void assertRoutingPolicyPermitsRoute(
      RoutingPolicy routingPolicy, AbstractRoute route, AbstractRouteBuilder<?, ?> builder) {
    assertTrue(routingPolicy.process(route, builder, Direction.OUT));
  }

  private static @Nonnull Bgpv4Route processRouteIn(RoutingPolicy routingPolicy, Bgpv4Route route) {
    Builder builder = route.toBuilder();
    assertTrue(routingPolicy.process(route, builder, Direction.IN));
    return builder.build();
  }

  /** Check reference tracking for interfaces */
  @Test
  void testInterface() {
    String hostname = "interface";
    String filename = String.format("configs/%s", hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(ccae, hasDefinedStructure(filename, INTERFACE, "Bundle-Ether1"));
    assertThat(ccae, hasNumReferrers(filename, INTERFACE, "Bundle-Ether1", 2));
    assertThat(ccae, hasReferencedStructure(filename, INTERFACE, "Bundle-Ether1", HSRP_INTERFACE));
    assertThat(
        ccae, hasUndefinedReference(filename, INTERFACE, "Bundle-Ether2", ROUTER_STATIC_ROUTE));
  }

  @Test
  void testInterfaceAclExtraction() {
    CiscoXrConfiguration c = parseVendorConfig("interface-acl");

    assertThat(c.getInterfaces(), hasKey("Bundle-Ether1"));
    org.batfish.representation.cisco_xr.Interface be1 = c.getInterfaces().get("Bundle-Ether1");
    assertThat(be1.getIncomingFilter(), equalTo("acl-in"));
    assertThat(be1.getOutgoingFilter(), equalTo("acl-out"));
  }

  @Test
  void testInterfaceAclCommonExtraction() {
    CiscoXrConfiguration c = parseVendorConfig("interface-acl-common");

    // Interface with both common and interface-specific ACL
    assertThat(c.getInterfaces(), hasKey("GigabitEthernet0/0/0/0"));
    org.batfish.representation.cisco_xr.Interface ge0 =
        c.getInterfaces().get("GigabitEthernet0/0/0/0");
    assertThat(ge0.getIncomingFilterCommon(), equalTo("common-acl"));
    assertThat(ge0.getIncomingFilter(), equalTo("interface-acl"));

    // Interface with only common ACL
    assertThat(c.getInterfaces(), hasKey("GigabitEthernet0/0/0/1"));
    org.batfish.representation.cisco_xr.Interface ge1 =
        c.getInterfaces().get("GigabitEthernet0/0/0/1");
    assertThat(ge1.getIncomingFilterCommon(), equalTo("common-acl"));
    assertThat(ge1.getIncomingFilter(), nullValue());

    // Interface with only interface-specific ACL
    assertThat(c.getInterfaces(), hasKey("GigabitEthernet0/0/0/2"));
    org.batfish.representation.cisco_xr.Interface ge2 =
        c.getInterfaces().get("GigabitEthernet0/0/0/2");
    assertThat(ge2.getIncomingFilterCommon(), nullValue());
    assertThat(ge2.getIncomingFilter(), equalTo("interface-acl"));
  }

  @Test
  void testInterfaceIpv6AclExtraction() {
    CiscoXrConfiguration c = parseVendorConfig("interface-ipv6-acl");

    org.batfish.representation.cisco_xr.Interface ge0 =
        c.getInterfaces().get("GigabitEthernet0/0/0/0");
    assertThat(ge0.getIpv6IncomingFilterCommon(), equalTo("common-acl"));
    assertThat(ge0.getIpv6IncomingFilter(), equalTo("acl-in"));
    assertThat(ge0.getIpv6OutgoingFilter(), equalTo("acl-out"));
    assertThat(ge0.getIncomingFilterCommon(), nullValue());
    assertThat(ge0.getIncomingFilter(), nullValue());
    assertThat(ge0.getOutgoingFilter(), nullValue());

    org.batfish.representation.cisco_xr.Interface ge1 =
        c.getInterfaces().get("GigabitEthernet0/0/0/1");
    assertThat(ge1.getIpv6IncomingFilterCommon(), equalTo("common-acl"));
    assertThat(ge1.getIpv6IncomingFilter(), nullValue());
    assertThat(ge1.getIpv6OutgoingFilter(), nullValue());

    org.batfish.representation.cisco_xr.Interface ge2 =
        c.getInterfaces().get("GigabitEthernet0/0/0/2");
    assertThat(ge2.getIpv6IncomingFilterCommon(), nullValue());
    assertThat(ge2.getIpv6IncomingFilter(), equalTo("acl-in"));
    assertThat(ge2.getIpv6OutgoingFilter(), equalTo("acl-out"));

    org.batfish.representation.cisco_xr.Interface ge3 =
        c.getInterfaces().get("GigabitEthernet0/0/0/3");
    assertThat(ge3.getIpv6IncomingFilterCommon(), equalTo("common-acl"));
    assertThat(ge3.getIpv6IncomingFilter(), equalTo("acl-in"));
    assertThat(ge3.getIpv6OutgoingFilter(), nullValue());

    // IPv4 access groups are stored apart
    org.batfish.representation.cisco_xr.Interface ge4 =
        c.getInterfaces().get("GigabitEthernet0/0/0/4");
    assertThat(ge4.getIpv6IncomingFilterCommon(), nullValue());
    assertThat(ge4.getIpv6IncomingFilter(), nullValue());
    assertThat(ge4.getIpv6OutgoingFilter(), nullValue());
  }

  @Test
  void testAclExtraction() {
    CiscoXrConfiguration c = parseVendorConfig("acl");
    assertThat(c.getIpv4Acls(), hasKeys("acl"));
    Ipv4AccessList acl = c.getIpv4Acls().get("acl");
    // TODO: get the remark line in there too.
    assertThat(acl.getLines(), aMapWithSize(11));
    // TODO: add support for assigning next sequence number to remarks
    assertThat(acl.getLines().get(100L).getName(), equalTo("permit tcp host 1.1.1.1 any eq 22"));

    assertThat(c.getIpv6Acls(), hasKeys("aclv6"));
    Ipv6AccessList aclv6 = c.getIpv6Acls().get("aclv6");
    // TODO: get the remark line in there too.
    assertThat(aclv6.getLines(), aMapWithSize(5));
    assertThat(
        aclv6.getLines().get(60L).getName(),
        equalTo("permit tcp any 1111:1111:1111:1111::/64 eq 8080"));
  }

  @Test
  void testAclConversion() {
    Configuration c = parseConfig("acl");
    assertThat(c.getIpAccessLists(), hasKeys("acl"));
    IpAccessList acl = c.getIpAccessLists().get("acl");
    // TODO: get the remark line in there too.
    assertThat(acl.getLines(), hasSize(11));
    {
      // Test reordering - (20, 30, 31, rather than 31 last)
      assertThat(acl.getLines().get(2).getName(), equalTo("31 permit ipv4 31.31.31.31/32 any"));
      assertThat(acl.getLines().get(4).getName(), equalTo("41 permit tcp host 2.2.2.2 any eq 22"));
    }
    {
      // Test fragments.
      AclLine fragmentLine = acl.getLines().get(9);
      PermitAndDenyBdds bdds = _aclToBdd.toPermitAndDenyBdds(fragmentLine);
      HeaderSpace expected =
          HeaderSpace.builder()
              .setNotFragmentOffsets(ImmutableList.of(SubRange.singleton(0)))
              .build();
      assertThat(bdds.getPermitBdd(), equalTo(_aclToBdd.getHeaderSpaceToBDD().toBDD(expected)));
      assertThat(bdds.getDenyBdd(), isZero());
    }

    // test line VendorStructureIds
    {
      AclLine line = acl.getLines().get(0);
      assertEquals(
          Optional.of(
              new VendorStructureId(
                  "configs/acl",
                  CiscoXrStructureType.IPV4_ACCESS_LIST_LINE.getDescription(),
                  aclLineName(acl.getName(), line.getName()))),
          line.getVendorStructureId());
    }
  }

  @Test
  void testInterfaceAclCommonConversion() {
    Configuration c = parseConfig("interface-acl-common");
    String hostname = c.getHostname();
    String ifaceName = "GigabitEthernet0/0/0/0";

    // Flow matching common-acl permit (port 22) - permitted by common ACL
    Flow commonPermit =
        Flow.builder()
            .setIngressNode(hostname)
            .setIpProtocol(IpProtocol.TCP)
            .setSrcIp(Ip.parse("1.1.1.1"))
            .setSrcPort(50000)
            .setDstIp(Ip.parse("2.2.2.2"))
            .setDstPort(22)
            .build();
    assertThat(c, hasInterface(ifaceName, hasIncomingFilter(accepts(commonPermit, ifaceName, c))));

    // ORDERING TEST: Flow from 10.1.1.1 to port 80
    // - common-acl line 20 denies 10.1.1.1 port 80 (evaluated first)
    // - interface-acl line 10 permits any to port 80 (never reached)
    // If ordering is wrong, this would be permitted. Correct behavior is denied.
    Flow orderingTest =
        commonPermit.toBuilder().setSrcIp(Ip.parse("10.1.1.1")).setDstPort(80).build();
    assertThat(c, hasInterface(ifaceName, hasIncomingFilter(rejects(orderingTest, ifaceName, c))));

    // Flow from non-10.1.1.1 to port 80 - falls through common, permitted by interface-acl
    Flow interfacePermit = commonPermit.toBuilder().setDstPort(80).build();
    assertThat(
        c, hasInterface(ifaceName, hasIncomingFilter(accepts(interfacePermit, ifaceName, c))));

    // Flow to port 443 - denied by interface-acl
    Flow interfaceDeny = commonPermit.toBuilder().setDstPort(443).build();
    assertThat(c, hasInterface(ifaceName, hasIncomingFilter(rejects(interfaceDeny, ifaceName, c))));

    // Interface with only common ACL
    assertThat(c, hasInterface("GigabitEthernet0/0/0/1", hasIncomingFilter(hasName("common-acl"))));

    // Interface with only interface-specific ACL
    assertThat(
        c, hasInterface("GigabitEthernet0/0/0/2", hasIncomingFilter(hasName("interface-acl"))));
  }

  @Test
  void testInterfaceAclCommonAbfConversion() {
    Configuration c = parseConfig("interface-acl-common-abf");

    // Chained with ABF in common ACL - should use chained packet policy
    org.batfish.datamodel.Interface ge0 = c.getAllInterfaces().get("GigabitEthernet0/0/0/0");
    assertThat(ge0.getPacketPolicyName(), notNullValue());
    assertThat(ge0.getPacketPolicyName(), startsWith("~CHAINED_ABF~"));
    assertThat(ge0.getIncomingFilter(), nullValue());

    // Chained with ABF in interface ACL - should use chained packet policy
    org.batfish.datamodel.Interface ge1 = c.getAllInterfaces().get("GigabitEthernet0/0/0/1");
    assertThat(ge1.getPacketPolicyName(), notNullValue());
    assertThat(ge1.getPacketPolicyName(), startsWith("~CHAINED_ABF~"));
    assertThat(ge1.getIncomingFilter(), nullValue());

    // Chained with ABF in both ACLs - should use chained packet policy
    org.batfish.datamodel.Interface ge2 = c.getAllInterfaces().get("GigabitEthernet0/0/0/2");
    assertThat(ge2.getPacketPolicyName(), notNullValue());
    assertThat(ge2.getPacketPolicyName(), startsWith("~CHAINED_ABF~"));
    assertThat(ge2.getIncomingFilter(), nullValue());

    // Single ACL with ABF - should use single packet policy
    org.batfish.datamodel.Interface ge3 = c.getAllInterfaces().get("GigabitEthernet0/0/0/3");
    assertThat(ge3.getPacketPolicyName(), notNullValue());
    assertThat(ge3.getPacketPolicyName(), equalTo("~ABF_POLICY_IPV4~interface-abf~"));
    assertThat(ge3.getIncomingFilter(), nullValue());
  }

  @Test
  void testBanner() {
    Configuration c = parseConfig("banner");
    assertThat(
        c.getVendorFamily().getCiscoXr().getBanners(),
        equalTo(
            ImmutableMap.of(
                "exec",
                "First line.\nSecond line, with no ignored text.",
                "login",
                "First line.\nSecond line.")));
  }

  @Test
  void testBundleEtherSubInterfaces() {
    Configuration c = parseConfig("bundle-ether-subif");
    assertThat(
        c.getAllInterfaces(),
        hasKeys(
            "Bundle-Ether500",
            "Bundle-Ether500.2",
            "TenGigE0/1",
            "Bundle-Ether600",
            "Bundle-Ether600.3",
            "TenGigE0/2"));
    assertThat(c.getAllInterfaces().get("Bundle-Ether500"), allOf(isActive(), hasBandwidth(10e9)));
    assertThat(
        c.getAllInterfaces().get("Bundle-Ether500.2"),
        allOf(isActive(), hasBandwidth(10e9), hasEncapsulationVlan(2)));
    assertThat(
        c.getAllInterfaces().get("Bundle-Ether600"), allOf(isActive(false), hasBandwidth(10e9)));
    assertThat(
        c.getAllInterfaces().get("Bundle-Ether600.3"),
        allOf(isActive(false), hasBandwidth(10e9), hasEncapsulationVlan(3)));
  }

  /**
   * Regression test for a parser crash related to peer stack indexing issues.
   *
   * <p>The test config is a minimized version of user configuration submitted through Batfish
   * diagnostics.
   */
  @Test
  void testBgpNeighborCrash() {
    // Don't crash.
    parseConfig("bgp-neighbor-crash");
  }

  @Test
  void testBgpIpv6NeighborExtraction() {
    CiscoXrConfiguration vc = parseVendorConfig("bgp-ipv6-neighbors");
    BgpProcess proc = vc.getDefaultVrf().getBgpProcess();

    // both families in one neighbor-group are stored apart
    NamedBgpPeerGroup dual = proc.getNamedPeerGroups().get("DUAL");
    assertThat(dual.getInboundRouteMap(), equalTo("V4_IN"));
    assertThat(dual.getOutboundRouteMap(), equalTo("V4_OUT"));
    assertThat(dual.getIpv6UnicastAddressFamily().getInboundRouteMap(), equalTo("V6_IN"));
    assertThat(dual.getIpv6UnicastAddressFamily().getOutboundRouteMap(), equalTo("V6_OUT"));

    NamedBgpPeerGroup group = proc.getNamedPeerGroups().get("V6");
    assertThat(group.getInboundRouteMap(), nullValue());
    assertThat(group.getOutboundRouteMap(), nullValue());
    assertThat(group.getNextHopSelf(), nullValue());
    assertThat(group.getRouteReflectorClient(), nullValue());
    assertThat(group.getSendCommunity(), nullValue());
    assertThat(group.getSendExtendedCommunity(), nullValue());
    assertThat(group.getRemovePrivateAs(), nullValue());
    assertThat(group.getAllowAsIn(), nullValue());
    assertThat(group.getDefaultOriginate(), nullValue());
    BgpIpv6UnicastAddressFamily groupAf = group.getIpv6UnicastAddressFamily();
    assertThat(groupAf.getInboundRouteMap(), equalTo("V6_IN"));
    assertThat(groupAf.getOutboundRouteMap(), equalTo("V6_OUT"));
    assertTrue(groupAf.getNextHopSelf());
    assertTrue(groupAf.getDefaultOriginate());
    assertThat(groupAf.getDefaultOriginateMap(), equalTo("V6_DEFAULT"));
    assertTrue(groupAf.getRouteReflectorClient());
    assertTrue(groupAf.getSendCommunity());
    assertTrue(groupAf.getSendExtendedCommunity());
    assertTrue(groupAf.getRemovePrivateAs());
    assertTrue(groupAf.getAllowAsIn());

    Ipv6BgpPeerGroup neighbor = proc.getIpv6PeerGroups().get(Ip6.parse("2001:db8::1"));
    assertThat(neighbor.getPeerSession(), equalTo("SESSION"));
    assertThat(neighbor.getDescription(), equalTo("after address-family"));
    assertThat(neighbor.getInboundRouteMap(), nullValue());
    assertThat(neighbor.getOutboundRouteMap(), nullValue());
    BgpIpv6UnicastAddressFamily neighborAf = neighbor.getIpv6UnicastAddressFamily();
    assertThat(neighborAf.getInboundRouteMap(), equalTo("V6_IN"));
    assertThat(neighborAf.getOutboundRouteMap(), equalTo("UNDEFINED"));
    assertTrue(neighborAf.getDefaultOriginate());
    assertThat(neighborAf.getDefaultOriginateMap(), nullValue());
    assertFalse(neighborAf.getSendExtendedCommunity());
    neighbor.inheritUnsetFields(proc, vc);
    assertThat(neighbor.getRemoteAs(), equalTo(2L));

    // prefix neighbor inherits the IPv6 address family of its neighbor-group
    DynamicIpv6BgpPeerGroup dynamic =
        proc.getDynamicIpv6PeerGroups().get(Prefix6.parse("2001:db8:1::/64"));
    assertThat(dynamic.getGroupName(), equalTo("V6"));
    assertThat(dynamic.getIpv6UnicastAddressFamily(), nullValue());
    dynamic.inheritUnsetFields(proc, vc);
    assertThat(dynamic.getIpv6UnicastAddressFamily().getInboundRouteMap(), equalTo("V6_IN"));

    // settings of the neighbor override those of the neighbor-group, which is not modified
    Ipv6BgpPeerGroup override = proc.getIpv6PeerGroups().get(Ip6.parse("2001:db8::2"));
    override.inheritUnsetFields(proc, vc);
    assertFalse(override.getIpv6UnicastAddressFamily().getNextHopSelf());
    assertThat(override.getIpv6UnicastAddressFamily().getOutboundRouteMap(), equalTo("V6_OUT"));
    assertTrue(groupAf.getNextHopSelf());

    IpBgpPeerGroup ipv4Neighbor = proc.getIpPeerGroups().get(Ip.parse("10.0.0.1"));
    assertThat(ipv4Neighbor.getInboundRouteMap(), equalTo("V4_IN"));
    assertThat(ipv4Neighbor.getNextHopSelf(), nullValue());
    assertThat(ipv4Neighbor.getIpv6UnicastAddressFamily().getInboundRouteMap(), equalTo("V6_IN"));
    assertTrue(ipv4Neighbor.getIpv6UnicastAddressFamily().getNextHopSelf());
    IpBgpPeerGroup ipv4Only = proc.getIpPeerGroups().get(Ip.parse("10.0.0.2"));
    assertThat(ipv4Only.getInboundRouteMap(), equalTo("V4_IN"));
    assertThat(ipv4Only.getIpv6UnicastAddressFamily(), nullValue());

    Ipv6BgpPeerGroup vrfNeighbor =
        vc.getVrfs()
            .get("VRF1")
            .getBgpProcess()
            .getIpv6PeerGroups()
            .get(Ip6.parse("2001:db8:2::1"));
    assertThat(vrfNeighbor.getOutboundRouteMap(), nullValue());
    assertThat(vrfNeighbor.getIpv6UnicastAddressFamily().getOutboundRouteMap(), equalTo("V6_OUT"));
  }

  @Test
  void testBgpIpv6NeighborReferencesAndWarnings() throws IOException {
    String hostname = "bgp-ipv6-neighbors";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ParseVendorConfigurationAnswerElement pvcae =
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot());
    // default-originate route-policy, and session-group in an IPv6 neighbor
    assertThat(
        pvcae.getWarnings().get(filename).getParseWarnings(),
        contains(
            hasText("default-originate route-policy V6_DEFAULT"),
            hasText("use session-group SESSION")));

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(ccae, hasNumReferrers(filename, ROUTE_POLICY, "V6_IN", 4));
    assertThat(ccae, hasNumReferrers(filename, ROUTE_POLICY, "V6_OUT", 3));
    assertThat(ccae, hasNumReferrers(filename, ROUTE_POLICY, "V6_DEFAULT", 1));
    assertThat(ccae, hasUndefinedReference(filename, ROUTE_POLICY, "UNDEFINED"));
    assertThat(ccae, hasNumReferrers(filename, BGP_SESSION_GROUP, "SESSION", 1));
    assertThat(ccae, hasNumReferrers(filename, BGP_NEIGHBOR_GROUP, "V6", 2));
  }

  @Test
  void testBgpNeighborRefs() throws IOException {
    String hostname = "bgp-neighbor-refs";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    String neighborIp = bgpNeighborStructureName("1.2.3.4", "default");
    String neighborIp6 = bgpNeighborStructureName("2001:db8:85a3::8a2e:370:7334", "default");
    String neighborPrefix = bgpNeighborStructureName("1.2.3.0/24", "default");
    String neighborPrefix6 = bgpNeighborStructureName("2001:db8::/32", "default");

    assertThat(
        ccae,
        hasDefinedStructureWithDefinitionLines(filename, BGP_NEIGHBOR, neighborIp, contains(5)));
    assertThat(
        ccae,
        hasDefinedStructureWithDefinitionLines(filename, BGP_NEIGHBOR, neighborIp6, contains(6)));
    assertThat(
        ccae,
        hasDefinedStructureWithDefinitionLines(
            filename, BGP_NEIGHBOR, neighborPrefix, contains(8)));
    assertThat(
        ccae,
        hasDefinedStructureWithDefinitionLines(
            filename, BGP_NEIGHBOR, neighborPrefix6, contains(9)));

    assertThat(ccae, hasNumReferrers(filename, BGP_NEIGHBOR, neighborIp, 1));
    assertThat(ccae, hasNumReferrers(filename, BGP_NEIGHBOR, neighborIp6, 1));
    assertThat(ccae, hasNumReferrers(filename, BGP_NEIGHBOR, neighborPrefix, 1));
    assertThat(ccae, hasNumReferrers(filename, BGP_NEIGHBOR, neighborPrefix6, 1));
  }

  /** Parses a config that has an unrecognized line, which the other tests reject. */
  private @Nonnull Configuration parseConfigWithUnrecognizedLines(String hostname)
      throws IOException {
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    batfish.getSettings().setDisableUnrecognized(false);
    batfish.getSettings().setThrowOnLexerError(false);
    batfish.getSettings().setThrowOnParserError(false);
    return batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
  }

  private static void assertHasIpv4Neighbor(Configuration c, String vrf, String neighbor) {
    BgpActivePeerConfig peer =
        c.getVrfs().get(vrf).getBgpProcess().getActiveNeighbors().get(Ip.parse(neighbor));
    assertThat(peer.getIpv4UnicastAddressFamily(), notNullValue());
    assertThat(peer.getIpv4UnicastAddressFamily().getExportPolicy(), notNullValue());
  }

  /** https://github.com/batfish/batfish/issues/8644 */
  @Test
  void testBgpUnrecognizedLineAfterNeighbor() throws IOException {
    Configuration c = parseConfigWithUnrecognizedLines("bgp-unrecognized-after-neighbor");
    assertHasIpv4Neighbor(c, DEFAULT_VRF_NAME, "10.1.1.1");
    assertHasIpv4Neighbor(c, DEFAULT_VRF_NAME, "10.1.1.3");
  }

  /** https://github.com/batfish/batfish/issues/8644 */
  @Test
  void testBgpUnrecognizedLineAfterVrfNeighbor() throws IOException {
    Configuration c = parseConfigWithUnrecognizedLines("bgp-unrecognized-after-vrf-neighbor");
    assertHasIpv4Neighbor(c, "V1", "10.1.1.1");
    assertHasIpv4Neighbor(c, "V2", "10.1.2.1");
  }

  /**
   * Regression test for a parser crash related to multiple routers with different ASNs
   * (fat-fingered).
   */
  @Test
  void testMultipleRouterCrash() {
    // Don't crash.
    parseConfig("bgp-multiple-routers");
  }

  @Test
  void testRoutePolicyCommunityInlineExtraction() {
    String hostname = "rp-community-inline";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);
    assertThat(
        vc.getRoutePolicies(),
        hasKeys(
            "set-well-known",
            "set-literal",
            "set-peeras",
            "matches-any",
            "matches-every",
            "delete-well-known",
            "delete-literal",
            "delete-halves",
            "delete-all",
            "delete-regex"));
    {
      RoutePolicy rp = vc.getRoutePolicies().get("set-well-known");
      assertThat(
          rp.getStatements(),
          contains(
              new XrRoutePolicySetCommunity(
                  new XrInlineCommunitySet(
                      new XrCommunitySet(
                          ImmutableList.of(
                              XrCommunitySetHighLowRangeExprs.of(WellKnownCommunity.ACCEPT_OWN)))),
                  false),
              new RoutePolicyDispositionStatement(RoutePolicyDispositionType.PASS)));
    }
    {
      RoutePolicy rp = vc.getRoutePolicies().get("set-literal");
      assertThat(
          rp.getStatements(),
          contains(
              new XrRoutePolicySetCommunity(
                  new XrInlineCommunitySet(
                      new XrCommunitySet(
                          ImmutableList.of(
                              new XrCommunitySetHighLowRangeExprs(
                                  new LiteralUint16(1), new LiteralUint16(1))))),
                  false),
              new RoutePolicyDispositionStatement(RoutePolicyDispositionType.PASS)));
    }
    {
      RoutePolicy rp = vc.getRoutePolicies().get("set-peeras");
      assertThat(
          rp.getStatements(),
          contains(
              new XrRoutePolicySetCommunity(
                  new XrInlineCommunitySet(
                      new XrCommunitySet(
                          ImmutableList.of(
                              new XrCommunitySetHighLowRangeExprs(
                                  PeerAs.instance(), new LiteralUint16(1))))),
                  false),
              new RoutePolicyDispositionStatement(RoutePolicyDispositionType.PASS)));
    }
    {
      RoutePolicy rp = vc.getRoutePolicies().get("matches-any");
      assertThat(
          rp.getStatements(),
          contains(
              new RoutePolicyIfStatement(
                  new XrRoutePolicyBooleanCommunityMatchesAny(
                      new XrInlineCommunitySet(
                          new XrCommunitySet(
                              ImmutableList.of(
                                  new XrCommunitySetHighLowRangeExprs(
                                      new LiteralUint16(1), new LiteralUint16(1)),
                                  new XrCommunitySetHighLowRangeExprs(
                                      new LiteralUint16(2), new LiteralUint16(2)))))),
                  ImmutableList.of(
                      new RoutePolicyDispositionStatement(RoutePolicyDispositionType.PASS)),
                  ImmutableList.of(),
                  null)));
    }
    {
      RoutePolicy rp = vc.getRoutePolicies().get("matches-every");
      assertThat(
          rp.getStatements(),
          contains(
              new RoutePolicyIfStatement(
                  new XrRoutePolicyBooleanCommunityMatchesEvery(
                      new XrInlineCommunitySet(
                          new XrCommunitySet(
                              ImmutableList.of(
                                  new XrCommunitySetHighLowRangeExprs(
                                      new LiteralUint16(1), new LiteralUint16(1)),
                                  new XrCommunitySetHighLowRangeExprs(
                                      new LiteralUint16(2), new LiteralUint16(2)))))),
                  ImmutableList.of(
                      new RoutePolicyDispositionStatement(RoutePolicyDispositionType.PASS)),
                  ImmutableList.of(),
                  null)));
    }
    {
      RoutePolicy rp = vc.getRoutePolicies().get("delete-well-known");
      assertThat(
          rp.getStatements(),
          contains(
              new XrRoutePolicyDeleteCommunityStatement(
                  false,
                  new XrInlineCommunitySet(
                      new XrCommunitySet(
                          ImmutableList.of(
                              XrCommunitySetHighLowRangeExprs.of(WellKnownCommunity.ACCEPT_OWN))))),
              new RoutePolicyDispositionStatement(RoutePolicyDispositionType.PASS)));
    }
    {
      RoutePolicy rp = vc.getRoutePolicies().get("delete-literal");
      assertThat(
          rp.getStatements(),
          contains(
              new XrRoutePolicyDeleteCommunityStatement(
                  false,
                  new XrInlineCommunitySet(
                      new XrCommunitySet(
                          ImmutableList.of(
                              new XrCommunitySetHighLowRangeExprs(
                                  new LiteralUint16(1), new LiteralUint16(1)))))),
              new RoutePolicyDispositionStatement(RoutePolicyDispositionType.PASS)));
    }
    {
      RoutePolicy rp = vc.getRoutePolicies().get("delete-halves");
      assertThat(
          rp.getStatements(),
          contains(
              new XrRoutePolicyDeleteCommunityStatement(
                  false,
                  new XrInlineCommunitySet(
                      new XrCommunitySet(
                          ImmutableList.of(
                              new XrCommunitySetHighLowRangeExprs(
                                  new LiteralUint16(1), new LiteralUint16Range(new SubRange(2, 3))),
                              new XrCommunitySetHighLowRangeExprs(
                                  new LiteralUint16Range(new SubRange(4, 5)), new LiteralUint16(6)),
                              new XrCommunitySetHighLowRangeExprs(
                                  WildcardUint16RangeExpr.instance(), new LiteralUint16(7)),
                              new XrCommunitySetHighLowRangeExprs(
                                  new LiteralUint16(8), WildcardUint16RangeExpr.instance()),
                              new XrCommunitySetHighLowRangeExprs(
                                  PeerAs.instance(), new LiteralUint16(9)),
                              new XrCommunitySetHighLowRangeExprs(
                                  PrivateAs.instance(), new LiteralUint16(10)))))),
              new RoutePolicyDispositionStatement(RoutePolicyDispositionType.PASS)));
    }
    {
      RoutePolicy rp = vc.getRoutePolicies().get("delete-all");
      assertThat(
          rp.getStatements(),
          contains(
              new XrRoutePolicyDeleteCommunityStatement(
                  false,
                  new XrInlineCommunitySet(
                      new XrCommunitySet(ImmutableList.of(XrWildcardCommunitySetElem.instance())))),
              new RoutePolicyDispositionStatement(RoutePolicyDispositionType.PASS)));
    }
    {
      RoutePolicy rp = vc.getRoutePolicies().get("delete-regex");
      assertThat(
          rp.getStatements(),
          contains(
              new XrRoutePolicyDeleteCommunityStatement(
                  false,
                  new XrInlineCommunitySet(
                      new XrCommunitySet(
                          ImmutableList.of(
                              new XrCommunitySetIosRegex("_1234:.*"),
                              new XrCommunitySetDfaRegex("_5678:.*"))))),
              new RoutePolicyDispositionStatement(RoutePolicyDispositionType.PASS)));
    }
  }

  @Test
  void testCommunitySetExtraction() {
    String hostname = "community-set";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);

    assertThat(vc.getCommunitySets(), hasKeys("mixed", "universe", "universe2", "wellknown"));
    {
      XrCommunitySet set = vc.getCommunitySets().get("mixed");
      assertThat(
          set.getElements(),
          contains(
              new XrCommunitySetDfaRegex("_5678:.*"),
              new XrCommunitySetIosRegex("_1234:.*"),
              new XrCommunitySetHighLowRangeExprs(new LiteralUint16(1), new LiteralUint16(2)),
              new XrCommunitySetHighLowRangeExprs(
                  WildcardUint16RangeExpr.instance(), new LiteralUint16(3)),
              new XrCommunitySetHighLowRangeExprs(
                  new LiteralUint16(4), WildcardUint16RangeExpr.instance()),
              new XrCommunitySetHighLowRangeExprs(
                  new LiteralUint16(6), new LiteralUint16Range(new SubRange(100, 103)))));
    }
    {
      XrCommunitySet set = vc.getCommunitySets().get("universe");
      assertThat(
          set.getElements(),
          contains(
              new XrCommunitySetHighLowRangeExprs(
                  WildcardUint16RangeExpr.instance(), WildcardUint16RangeExpr.instance())));
    }
    {
      XrCommunitySet set = vc.getCommunitySets().get("universe2");
      assertThat(set.getElements(), contains(XrWildcardCommunitySetElem.instance()));
    }
    {
      XrCommunitySet set = vc.getCommunitySets().get("wellknown");
      assertThat(
          set.getElements(),
          contains(
              XrCommunitySetHighLowRangeExprs.of(WellKnownCommunity.ACCEPT_OWN),
              XrCommunitySetHighLowRangeExprs.of(WellKnownCommunity.GRACEFUL_SHUTDOWN),
              XrCommunitySetHighLowRangeExprs.of(WellKnownCommunity.INTERNET),
              XrCommunitySetHighLowRangeExprs.of(WellKnownCommunity.NO_EXPORT_SUBCONFED),
              XrCommunitySetHighLowRangeExprs.of(WellKnownCommunity.NO_ADVERTISE),
              XrCommunitySetHighLowRangeExprs.of(WellKnownCommunity.NO_EXPORT)));
    }
  }

  @Test
  void testRoutePolicyImplicitActionsConversion() {
    Configuration c = parseConfig("route-policy-implicit-actions");

    Prefix prefixNoMatch = Prefix.parse("10.11.0.0/16");
    Prefix prefixLocalPref = Prefix.parse("10.10.0.0/16");
    Prefix prefixLocalPrefThenDrop = Prefix.parse("10.10.10.0/24");
    Prefix prefixAsPath = Prefix.parse("192.168.2.0/24");
    Prefix prefixOspfMetricType = Prefix.parse("192.168.1.0/24");
    Builder bgpLocalPref = Bgpv4Route.testBuilder().setNetwork(prefixLocalPref);
    Builder bgpLocalPrefThenDrop = Bgpv4Route.testBuilder().setNetwork(prefixLocalPrefThenDrop);
    Builder bgpNoMatch = Bgpv4Route.testBuilder().setNetwork(prefixNoMatch);
    Builder bgpAsPath = Bgpv4Route.testBuilder().setNetwork(prefixAsPath);
    OspfExternalRoute.Builder ospfMetricType =
        OspfExternalType1Route.testBuilder().setNetwork(prefixOspfMetricType);

    assertThat(c.getRoutingPolicies(), hasKeys("implicit-actions", RESOLUTION_POLICY_NAME));
    RoutingPolicy rp = c.getRoutingPolicies().get("implicit-actions");

    // If routes are updated, default-deny doesn't apply
    // Confirm default is accept when local-pref is updated
    assertRoutingPolicyPermitsRoute(rp, bgpLocalPref.build(), bgpLocalPref);
    assertThat(bgpLocalPref.build().getLocalPreference(), equalTo(100L));
    // Confirm default is pass when as-path is updated
    assertRoutingPolicyPermitsRoute(rp, bgpAsPath.build(), bgpAsPath);
    assertThat(bgpAsPath.build().getAsPath(), equalTo(ofSingletonAsSets(65432L)));
    // Confirm default is pass when OSPF metric type is updated
    assertRoutingPolicyPermitsRoute(rp, ospfMetricType.build(), ospfMetricType);
    assertThat(ospfMetricType.build().getOspfMetricType(), equalTo(OspfMetricType.E2));

    // Even if default is pass, explicit drop should still take effect
    assertRoutingPolicyDeniesRoute(rp, bgpLocalPrefThenDrop.build());

    // No match / no route update should use default-deny
    assertRoutingPolicyDeniesRoute(rp, bgpNoMatch.build());
  }

  @Test
  void testCommunitySetConversion() {
    Configuration c = parseConfig("community-set");
    CommunityContext ctx = CommunityContext.builder().build();

    // TODO: test wellknown

    // Test CommunityMatchExprs
    assertThat(c.getCommunityMatchExprs(), hasKeys("universe", "universe2", "mixed", "wellknown"));
    {
      CommunityMatchExpr expr = c.getCommunityMatchExprs().get("universe");
      assertTrue(expr.accept(ctx.getCommunityMatchExprEvaluator(), StandardCommunity.of(1L)));
    }
    {
      CommunityMatchExpr expr = c.getCommunityMatchExprs().get("universe2");
      assertTrue(expr.accept(ctx.getCommunityMatchExprEvaluator(), StandardCommunity.of(1L)));
    }
    {
      CommunityMatchExpr expr = c.getCommunityMatchExprs().get("mixed");
      assertTrue(expr.accept(ctx.getCommunityMatchExprEvaluator(), StandardCommunity.of(1234, 1)));
      assertTrue(expr.accept(ctx.getCommunityMatchExprEvaluator(), StandardCommunity.of(1, 2)));
      assertTrue(expr.accept(ctx.getCommunityMatchExprEvaluator(), StandardCommunity.of(2, 3)));
      assertTrue(expr.accept(ctx.getCommunityMatchExprEvaluator(), StandardCommunity.of(4, 5)));
      assertFalse(expr.accept(ctx.getCommunityMatchExprEvaluator(), StandardCommunity.of(6, 99)));
      assertTrue(expr.accept(ctx.getCommunityMatchExprEvaluator(), StandardCommunity.of(6, 100)));
      assertTrue(expr.accept(ctx.getCommunityMatchExprEvaluator(), StandardCommunity.of(6, 101)));
      assertTrue(expr.accept(ctx.getCommunityMatchExprEvaluator(), StandardCommunity.of(6, 102)));
      assertTrue(expr.accept(ctx.getCommunityMatchExprEvaluator(), StandardCommunity.of(6, 103)));
      assertFalse(expr.accept(ctx.getCommunityMatchExprEvaluator(), StandardCommunity.of(6, 104)));
    }

    // Test CommunitySetExprs
    assertThat(c.getCommunitySetExprs(), hasKeys("universe", "universe2", "mixed", "wellknown"));
    {
      CommunitySetExpr expr = c.getCommunitySetExprs().get("universe");
      assertThat(
          expr.accept(CommunitySetExprEvaluator.instance(), ctx), equalTo(CommunitySet.empty()));
    }
    {
      CommunitySetExpr expr = c.getCommunitySetExprs().get("universe2");
      assertThat(
          expr.accept(CommunitySetExprEvaluator.instance(), ctx), equalTo(CommunitySet.empty()));
    }
    {
      CommunitySetExpr expr = c.getCommunitySetExprs().get("mixed");
      assertThat(
          expr.accept(CommunitySetExprEvaluator.instance(), ctx),
          equalTo(CommunitySet.of(StandardCommunity.of(1, 2))));
    }

    // Test CommunitySetMatchExprs
    assertThat(
        c.getCommunitySetMatchExprs(),
        hasKeys(
            computeCommunitySetMatchAnyName("universe"),
            computeCommunitySetMatchEveryName("universe"),
            computeCommunitySetMatchAnyName("universe2"),
            computeCommunitySetMatchEveryName("universe2"),
            computeCommunitySetMatchAnyName("mixed"),
            computeCommunitySetMatchEveryName("mixed"),
            computeCommunitySetMatchAnyName("wellknown"),
            computeCommunitySetMatchEveryName("wellknown")));
    {
      CommunitySetMatchExpr expr =
          c.getCommunitySetMatchExprs().get(computeCommunitySetMatchAnyName("universe"));
      assertTrue(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(StandardCommunity.of(5, 5), StandardCommunity.of(7, 7))));
    }
    {
      CommunitySetMatchExpr expr =
          c.getCommunitySetMatchExprs().get(computeCommunitySetMatchEveryName("universe"));
      assertTrue(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(StandardCommunity.of(5, 5), StandardCommunity.of(7, 7))));
    }
    {
      CommunitySetMatchExpr expr =
          c.getCommunitySetMatchExprs().get(computeCommunitySetMatchAnyName("universe2"));
      assertTrue(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(StandardCommunity.of(5, 5), StandardCommunity.of(7, 7))));
    }
    {
      CommunitySetMatchExpr expr =
          c.getCommunitySetMatchExprs().get(computeCommunitySetMatchEveryName("universe2"));
      assertTrue(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(StandardCommunity.of(5, 5), StandardCommunity.of(7, 7))));
    }
    {
      CommunitySetMatchExpr expr =
          c.getCommunitySetMatchExprs().get(computeCommunitySetMatchAnyName("mixed"));
      assertTrue(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(StandardCommunity.of(1234, 1))));
      assertTrue(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(StandardCommunity.of(1, 2))));
      assertTrue(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(StandardCommunity.of(2, 3))));
      assertTrue(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(StandardCommunity.of(4, 5))));
      assertTrue(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(StandardCommunity.of(6, 100))));
    }
    {
      CommunitySetMatchExpr expr =
          c.getCommunitySetMatchExprs().get(computeCommunitySetMatchEveryName("mixed"));
      assertFalse(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(StandardCommunity.of(1234, 1))));
      assertFalse(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(StandardCommunity.of(1, 2))));
      assertFalse(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(StandardCommunity.of(2, 3))));
      assertFalse(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(StandardCommunity.of(4, 5))));
      assertFalse(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(StandardCommunity.of(6, 100))));
      assertTrue(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(
                  StandardCommunity.of(5678, 1),
                  StandardCommunity.of(1234, 1),
                  StandardCommunity.of(1, 2),
                  StandardCommunity.of(2, 3),
                  StandardCommunity.of(4, 5),
                  StandardCommunity.of(6, 100))));
    }

    // Test route-policy match and set
    assertThat(
        c.getRoutingPolicies(),
        hasKeys(
            "any",
            "every",
            "setmixed",
            "setmixedadditive",
            "deleteall",
            "deletein",
            "deleteininline",
            "deletenotin",
            RESOLUTION_POLICY_NAME));
    Ip origNextHopIp = Ip.parse("192.0.2.254");
    Bgpv4Route base =
        Bgpv4Route.testBuilder()
            .setAsPath(ofSingletonAsSets(2L))
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHopIp(origNextHopIp)
            .setNetwork(Prefix.ZERO)
            .setTag(0L)
            .build();
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("any");
      assertRoutingPolicyDeniesRoute(rp, base);
      Bgpv4Route routeOneMatchingCommunity =
          base.toBuilder().setCommunities(ImmutableSet.of(StandardCommunity.of(3, 3))).build();
      assertRoutingPolicyPermitsRoute(rp, routeOneMatchingCommunity);
      Bgpv4Route routeNoMatchingCommunity =
          base.toBuilder().setCommunities(ImmutableSet.of(StandardCommunity.of(9, 9))).build();
      assertRoutingPolicyDeniesRoute(rp, routeNoMatchingCommunity);
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("every");
      assertRoutingPolicyDeniesRoute(rp, base);
      Bgpv4Route routeOneMatchingCommunity =
          base.toBuilder().setCommunities(ImmutableSet.of(StandardCommunity.of(3, 3))).build();
      assertRoutingPolicyDeniesRoute(rp, routeOneMatchingCommunity);
      Bgpv4Route routeAllMatchingCommunities =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(
                      StandardCommunity.of(5678, 1),
                      StandardCommunity.of(1234, 1),
                      StandardCommunity.of(1, 2),
                      StandardCommunity.of(2, 3),
                      StandardCommunity.of(4, 5),
                      StandardCommunity.of(6, 100)))
              .build();
      assertRoutingPolicyPermitsRoute(rp, routeAllMatchingCommunities);
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("setmixed");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(StandardCommunity.of(9, 9), ExtendedCommunity.target(1L, 1L)))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(StandardCommunity.of(1, 2), ExtendedCommunity.target(1L, 1L)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("setmixedadditive");
      Bgpv4Route inRoute =
          base.toBuilder().setCommunities(ImmutableSet.of(StandardCommunity.of(9, 9))).build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(StandardCommunity.of(1, 2), StandardCommunity.of(9, 9)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("deleteall");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(StandardCommunity.of(1, 1), StandardCommunity.INTERNET))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      assertThat(
          route.getCommunities().getCommunities(), containsInAnyOrder(StandardCommunity.INTERNET));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("deletein");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(StandardCommunity.of(1, 1), StandardCommunity.INTERNET))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      assertThat(route.getCommunities().getCommunities(), empty());
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("deleteininline");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(StandardCommunity.of(1, 1), StandardCommunity.INTERNET))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      assertThat(route.getCommunities().getCommunities(), empty());
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("deletenotin");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(StandardCommunity.of(1, 1), StandardCommunity.INTERNET))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(StandardCommunity.of(1, 1), StandardCommunity.INTERNET));
    }
  }

  @Test
  void testExtcommunitySetRtConversion() {
    Configuration c = parseConfig("ios-xr-extcommunity-set-rt");
    CommunityContext ctx = CommunityContext.builder().build();

    // Test CommunityMatchExprs
    assertThat(c.getCommunityMatchExprs(), hasKeys(computeExtcommunitySetRtName("rt1")));
    {
      CommunityMatchExpr expr = c.getCommunityMatchExprs().get(computeExtcommunitySetRtName("rt1"));
      assertTrue(
          expr.accept(ctx.getCommunityMatchExprEvaluator(), ExtendedCommunity.target(1234L, 56L)));
      assertTrue(
          expr.accept(ctx.getCommunityMatchExprEvaluator(), ExtendedCommunity.target(1234L, 57L)));
      assertFalse(
          expr.accept(ctx.getCommunityMatchExprEvaluator(), ExtendedCommunity.target(1234L, 0L)));
      assertFalse(
          expr.accept(ctx.getCommunityMatchExprEvaluator(), StandardCommunity.of(1234, 56)));
    }

    // Test CommunitySetExprs
    assertThat(c.getCommunitySetExprs(), hasKeys(computeExtcommunitySetRtName("rt1")));
    {
      CommunitySetExpr expr = c.getCommunitySetExprs().get(computeExtcommunitySetRtName("rt1"));
      assertThat(
          expr.accept(CommunitySetExprEvaluator.instance(), ctx),
          equalTo(
              CommunitySet.of(
                  ExtendedCommunity.target(1234L, 56L),
                  ExtendedCommunity.target(1234L, 57L),
                  ExtendedCommunity.target((12L << 16) | 34L, 56L))));
    }

    // Test CommunitySetMatchExprs
    assertThat(
        c.getCommunitySetMatchExprs(),
        hasKeys(
            computeCommunitySetMatchAnyName(computeExtcommunitySetRtName("rt1")),
            computeCommunitySetMatchEveryName(computeExtcommunitySetRtName("rt1"))));
    {
      CommunitySetMatchExpr expr =
          c.getCommunitySetMatchExprs()
              .get(computeCommunitySetMatchAnyName(computeExtcommunitySetRtName("rt1")));
      assertTrue(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(ExtendedCommunity.target(1234L, 56L))));
      assertTrue(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(ExtendedCommunity.target(1234L, 57L))));
      assertTrue(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(
                  ExtendedCommunity.target(1234L, 56L), ExtendedCommunity.target(1234L, 57L))));
      assertTrue(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(
                  ExtendedCommunity.target(1234L, 56L),
                  ExtendedCommunity.target(1234L, 57L),
                  ExtendedCommunity.target(1234L, 58L))));
      assertFalse(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(ExtendedCommunity.target(1L, 1L))));
      assertFalse(expr.accept(ctx.getCommunitySetMatchExprEvaluator(), CommunitySet.of()));
    }
    {
      CommunitySetMatchExpr expr =
          c.getCommunitySetMatchExprs()
              .get(computeCommunitySetMatchEveryName(computeExtcommunitySetRtName("rt1")));
      assertFalse(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(ExtendedCommunity.target(1234L, 56L))));
      assertFalse(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(ExtendedCommunity.target(1234L, 57L))));
      assertTrue(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(
                  ExtendedCommunity.target(1234L, 56L),
                  ExtendedCommunity.target(1234L, 57L),
                  ExtendedCommunity.target((12L << 16) | 34L, 56L))));
      assertTrue(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(
                  ExtendedCommunity.target(1234L, 56L),
                  ExtendedCommunity.target(1234L, 57L),
                  ExtendedCommunity.target((12L << 16) | 34L, 56L),
                  ExtendedCommunity.target(1234L, 58L))));
      assertFalse(
          expr.accept(
              ctx.getCommunitySetMatchExprEvaluator(),
              CommunitySet.of(ExtendedCommunity.target(1L, 1L))));
      assertFalse(expr.accept(ctx.getCommunitySetMatchExprEvaluator(), CommunitySet.of()));
    }

    // Test route-policy match and set
    assertThat(
        c.getRoutingPolicies(),
        hasKeys("set-rt1", "set-inline", "set-inline-additive", RESOLUTION_POLICY_NAME));
    Ip origNextHopIp = Ip.parse("192.0.2.254");
    Bgpv4Route base =
        Bgpv4Route.testBuilder()
            .setAsPath(ofSingletonAsSets(2L))
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHopIp(origNextHopIp)
            .setNetwork(Prefix.ZERO)
            .setTag(0L)
            .build();
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("set-rt1");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(StandardCommunity.of(9, 9), ExtendedCommunity.target(1L, 2L)))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(
              StandardCommunity.of(9, 9),
              ExtendedCommunity.target(1234L, 56L),
              ExtendedCommunity.target(1234L, 57L),
              ExtendedCommunity.target((12L << 16) | 34L, 56L)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("set-inline");
      Bgpv4Route inRoute = base.toBuilder().build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(
              ExtendedCommunity.target(1L, 1L), ExtendedCommunity.target((1L << 16) | 2, 3L)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("set-inline-additive");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(ImmutableSet.of(ExtendedCommunity.target(2L, 2L)))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(ExtendedCommunity.target(1L, 1L), ExtendedCommunity.target(2L, 2L)));
    }
  }

  @Test
  void testExtcommunitySetRtExtraction() {
    CiscoXrConfiguration c = parseVendorConfig("ios-xr-extcommunity-set-rt");

    assertThat(c.getExtcommunitySetRts(), hasKeys("rt1"));
    {
      ExtcommunitySetRt set = c.getExtcommunitySetRts().get("rt1");
      assertThat(
          set.getElements(),
          contains(
              new ExtcommunitySetRtElemAsColon(new LiteralUint32(1234L), new LiteralUint32(56L)),
              new ExtcommunitySetRtElemAsColon(new LiteralUint32(1234L), new LiteralUint32(57L)),
              new ExtcommunitySetRtElemAsDotColon(
                  new LiteralUint16(12), new LiteralUint16(34), new LiteralUint16(56))));
    }
  }

  @Test
  void testOspfInterfaceCost() {
    Configuration c = parseConfig("ospf-interface-cost");
    String ifaceEth1Name = "GigabitEthernet0/0/0/1";
    String ifaceEth2Name = "GigabitEthernet0/0/0/2";
    String ifaceLoop1Name = "Loopback1";
    String ifaceLoop2Name = "Loopback2";
    String ifaceLoop3Name = "Loopback3";
    Map<String, Interface> ifaces = c.getAllInterfaces();
    assertThat(
        ifaces.keySet(),
        contains(ifaceEth1Name, ifaceEth2Name, ifaceLoop1Name, ifaceLoop2Name, ifaceLoop3Name));
    Interface ifaceEth1 = ifaces.get(ifaceEth1Name);
    Interface ifaceEth2 = ifaces.get(ifaceEth2Name);
    Interface ifaceLoop1 = ifaces.get(ifaceLoop1Name);
    Interface ifaceLoop2 = ifaces.get(ifaceLoop2Name);
    Interface ifaceLoop3 = ifaces.get(ifaceLoop3Name);

    // Confirm explicitly configured costs are applied
    assertThat(ifaceEth1.getOspfCost(), equalTo(1));
    assertThat(ifaceLoop3.getOspfCost(), equalTo(12));

    // Confirm other costs are calculated correctly
    assertThat(ifaceEth2.getOspfCost(), equalTo(400));
    assertThat(ifaceLoop1.getOspfCost(), equalTo(1));
    assertThat(ifaceLoop2.getOspfCost(), equalTo(1));
  }

  @Test
  void testOspfInterface() {
    Configuration c = parseConfig("ospf-interface");
    String ifaceName = "Bundle-Ether201";
    Map<String, Interface> ifaces = c.getAllInterfaces();
    assertThat(ifaces.keySet(), contains(ifaceName));

    // Confirm the interface has the correct OSPF process and area
    assertThat(ifaces.get(ifaceName).getOspfProcess(), equalTo("2"));
    assertThat(ifaces.get(ifaceName).getOspfAreaName(), equalTo(0L));
  }

  @Test
  void testOspfInterfaceUndefined() {
    // OSPF settings mention an undefined interface Bundle-Ether201
    String hostname = "ospf-interface-undefined";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);

    // The interface is not converted
    assertThat(c.getAllInterfaces(), anEmptyMap());

    // The interface reference is considered undefined
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    String filename = "configs/" + hostname;
    assertThat(
        ccae, hasUndefinedReference(filename, INTERFACE, "Bundle-Ether201", OSPF_AREA_INTERFACE));
  }

  @Test
  void testOspfCost() {
    Configuration manual = parseConfig("ospf-cost");
    assertThat(
        manual.getDefaultVrf().getOspfProcesses().get("1").getReferenceBandwidth(), equalTo(10e6d));

    Configuration defaults = parseConfig("ospf-cost-defaults");
    assertThat(
        defaults.getDefaultVrf().getOspfProcesses().get("1").getReferenceBandwidth(),
        equalTo(OspfProcess.DEFAULT_OSPF_REFERENCE_BANDWIDTH));
  }

  @Test
  void testOspfDefaultInformationOriginateExtraction() {
    CiscoXrConfiguration c = parseVendorConfig("ospf-default-information");
    assertThat(c.getDefaultVrf().getOspfProcesses(), hasKeys("1", "2", "3", "4"));
    {
      // default-information originate
      OspfProcess proc = c.getDefaultVrf().getOspfProcesses().get("1");
      assertThat(proc.getDefaultInformationOriginate().getAlways(), equalTo(false));
      assertThat(proc.getDefaultInformationOriginate().getMetric(), equalTo(DEFAULT_METRIC));
      assertThat(
          proc.getDefaultInformationOriginate().getMetricType(), equalTo(DEFAULT_METRIC_TYPE));
    }
    {
      // Second line completely overrides first line.
      // default-information originate always metric 10 metric-type 2 route-policy RP
      // default-information originate metric 12 metric-type 1
      OspfProcess proc = c.getDefaultVrf().getOspfProcesses().get("2");
      assertThat(proc.getDefaultInformationOriginate().getAlways(), equalTo(false));
      assertThat(proc.getDefaultInformationOriginate().getMetric(), equalTo(12L));
      assertThat(proc.getDefaultInformationOriginate().getMetricType(), equalTo(OspfMetricType.E1));
    }
    {
      // default-information originate always metric 10 metric-type 2
      // no default-information originate
      OspfProcess proc = c.getDefaultVrf().getOspfProcesses().get("3");
      assertNull(proc.getDefaultInformationOriginate());
    }
    {
      // default-information originate metric 12 metric-type 1
      // no default-information originate
      // default-information originate always metric 10 route-policy RP
      OspfProcess proc = c.getDefaultVrf().getOspfProcesses().get("4");
      assertThat(proc.getDefaultInformationOriginate().getAlways(), equalTo(true));
      assertThat(proc.getDefaultInformationOriginate().getMetric(), equalTo(10L));
      assertThat(
          proc.getDefaultInformationOriginate().getMetricType(), equalTo(DEFAULT_METRIC_TYPE));
    }
  }

  @Test
  void testOspfDefaultInformationOriginateConversion() {
    Configuration c = parseConfig("ospf-default-information");
    assertThat(c.getDefaultVrf().getOspfProcesses(), hasKeys("1", "2", "3", "4"));
    GeneratedRoute.Builder defaultRouteBuilder =
        GeneratedRoute.builder()
            .setNetwork(Prefix.ZERO)
            .setNonRouting(true)
            .setAdmin(MAX_ADMINISTRATIVE_COST);
    OspfExternalRoute.Builder exportedRouteBuilder =
        OspfExternalRoute.builder()
            // arbitrary values; route is used to check values set on export
            .setNetwork(Prefix.ZERO)
            .setNextHop(NextHopDiscard.instance())
            .setAdvertiser("")
            .setArea(1)
            .setCostToAdvertiser(1)
            .setLsaMetric(1);
    {
      // default-information originate
      org.batfish.datamodel.ospf.OspfProcess proc = c.getDefaultVrf().getOspfProcesses().get("1");
      String defaultRouteGenerationPolicyName =
          generatedOspfDefaultRouteGenerationPolicyName(DEFAULT_VRF_NAME, proc.getProcessId());
      GeneratedRoute route =
          defaultRouteBuilder.setGenerationPolicy(defaultRouteGenerationPolicyName).build();
      assertThat(proc.getGeneratedRoutes(), contains(route));
      // Export policy should permit the generated route and set its metric and metric type
      RoutingPolicy exportPolicy =
          c.getRoutingPolicies()
              .get(generatedOspfExportPolicyName(DEFAULT_VRF_NAME, proc.getProcessId()));
      assertThat(exportPolicy, notNullValue());
      // set export route's values to non-defaults to confirm they really get set by the policy
      exportedRouteBuilder.setMetric(2L).setOspfMetricType(OspfMetricType.E1);
      assertRoutingPolicyPermitsRoute(exportPolicy, route, exportedRouteBuilder);
      OspfExternalRoute exportedRoute = exportedRouteBuilder.build();
      assertThat(exportedRoute.getMetric(), equalTo(DEFAULT_METRIC));
      assertThat(exportedRoute.getOspfMetricType(), equalTo(DEFAULT_METRIC_TYPE));
    }
    {
      // Second line completely overrides first line.
      // default-information originate always metric 10 metric-type 2 route-policy RP
      // default-information originate metric 12 metric-type 1
      org.batfish.datamodel.ospf.OspfProcess proc = c.getDefaultVrf().getOspfProcesses().get("2");
      String defaultRouteGenerationPolicyName =
          generatedOspfDefaultRouteGenerationPolicyName(DEFAULT_VRF_NAME, proc.getProcessId());
      GeneratedRoute route =
          defaultRouteBuilder.setGenerationPolicy(defaultRouteGenerationPolicyName).build();
      assertThat(proc.getGeneratedRoutes(), contains(route));
      // Export policy should permit the generated route and set its metric and metric type
      RoutingPolicy exportPolicy =
          c.getRoutingPolicies()
              .get(generatedOspfExportPolicyName(DEFAULT_VRF_NAME, proc.getProcessId()));
      assertThat(exportPolicy, notNullValue());
      // set export route's values to confirm they really get rewritten by the policy
      exportedRouteBuilder.setMetric(2L).setOspfMetricType(OspfMetricType.E2);
      assertRoutingPolicyPermitsRoute(exportPolicy, route, exportedRouteBuilder);
      OspfExternalRoute exportedRoute = exportedRouteBuilder.build();
      assertThat(exportedRoute.getMetric(), equalTo(12L));
      assertThat(exportedRoute.getOspfMetricType(), equalTo(OspfMetricType.E1));
    }
    {
      // default-information originate always metric 10 metric-type 2
      // no default-information originate
      org.batfish.datamodel.ospf.OspfProcess proc = c.getDefaultVrf().getOspfProcesses().get("3");
      assertThat(proc.getGeneratedRoutes(), empty());
      RoutingPolicy exportPolicy =
          c.getRoutingPolicies()
              .get(generatedOspfExportPolicyName(DEFAULT_VRF_NAME, proc.getProcessId()));
      assertRoutingPolicyDeniesRoute(exportPolicy, defaultRouteBuilder.build());
    }
    {
      // default-information originate metric 12 metric-type 1
      // no default-information originate
      // default-information originate always metric 10 route-policy RP
      org.batfish.datamodel.ospf.OspfProcess proc = c.getDefaultVrf().getOspfProcesses().get("4");
      GeneratedRoute route = defaultRouteBuilder.setGenerationPolicy(null).build();
      assertThat(proc.getGeneratedRoutes(), contains(route));
      // Export policy should permit the generated route and set its metric and metric type
      // TODO: Account for route-policy
      RoutingPolicy exportPolicy =
          c.getRoutingPolicies()
              .get(generatedOspfExportPolicyName(DEFAULT_VRF_NAME, proc.getProcessId()));
      assertThat(exportPolicy, notNullValue());
      // set export route's values to confirm they really get rewritten by the policy
      exportedRouteBuilder.setMetric(2L).setOspfMetricType(OspfMetricType.E1);
      assertRoutingPolicyPermitsRoute(exportPolicy, route, exportedRouteBuilder);
      OspfExternalRoute exportedRoute = exportedRouteBuilder.build();
      assertThat(exportedRoute.getMetric(), equalTo(10L));
      assertThat(exportedRoute.getOspfMetricType(), equalTo(DEFAULT_METRIC_TYPE));
    }
  }

  @Test
  void testOspfDistributeListExtraction() {
    CiscoXrConfiguration c = parseVendorConfig("ospf-distribute-list");
    assertThat(c.getDefaultVrf().getOspfProcesses(), hasKeys("1", "2", "3"));
    OspfProcess proc1 = c.getDefaultVrf().getOspfProcesses().get("1");
    OspfSettings settings1 = proc1.getOspfSettings();
    assertThat(
        settings1.getDistributeListIn(),
        equalTo(new DistributeList("RP", DistributeListFilterType.ROUTE_POLICY)));
    assertThat(
        proc1.getDistributeListOut(),
        equalTo(new DistributeList("ACL2", DistributeListFilterType.ACCESS_LIST)));
    OspfProcess proc2 = c.getDefaultVrf().getOspfProcesses().get("2");
    OspfSettings settings2 = proc2.getOspfSettings();
    assertThat(
        settings2.getDistributeListIn(),
        equalTo(new DistributeList("ACL3", DistributeListFilterType.ACCESS_LIST)));
    assertThat(proc2.getDistributeListOut(), nullValue());

    // Process 3 has inbound distribute lists set at process, area, and interface levels.
    // (Outbound distribute lists can only be configured at process level.)
    OspfProcess proc3 = c.getDefaultVrf().getOspfProcesses().get("3");
    OspfSettings proc3Settings = proc3.getOspfSettings();
    assertThat(
        proc3Settings.getDistributeListIn(),
        equalTo(new DistributeList("ACL1", DistributeListFilterType.ACCESS_LIST)));
    {
      // Area 3 does not have distribute lists at area or interface levels
      OspfArea area = proc3.getAreas().get(3L);
      OspfSettings areaSettings = area.getOspfSettings();
      assertNull(areaSettings.getDistributeListIn());
      OspfSettings ifaceSettings =
          area.getInterfaceSettings().get("GigabitEthernet0/0/0/3").getOspfSettings();
      assertNull(ifaceSettings.getDistributeListIn());
    }
    {
      // Area 4 has distribute lists at area level but not interface level
      OspfArea area = proc3.getAreas().get(4L);
      OspfSettings areaSettings = area.getOspfSettings();
      assertThat(
          areaSettings.getDistributeListIn(),
          equalTo(new DistributeList("ACL2", DistributeListFilterType.ACCESS_LIST)));
      OspfSettings ifaceSettings =
          area.getInterfaceSettings().get("GigabitEthernet0/0/0/4").getOspfSettings();
      assertNull(ifaceSettings.getDistributeListIn());
    }
    {
      // Area 5 has distribute lists at interface level but not area level
      OspfArea area = proc3.getAreas().get(5L);
      OspfSettings areaSettings = area.getOspfSettings();
      assertNull(areaSettings.getDistributeListIn());
      OspfSettings ifaceSettings =
          area.getInterfaceSettings().get("GigabitEthernet0/0/0/5").getOspfSettings();
      assertThat(
          ifaceSettings.getDistributeListIn(),
          equalTo(new DistributeList("ACL3", DistributeListFilterType.ACCESS_LIST)));
    }
    {
      // Area 6 has distribute lists at both area and interface levels
      OspfArea area = proc3.getAreas().get(6L);
      OspfSettings areaSettings = area.getOspfSettings();
      assertThat(
          areaSettings.getDistributeListIn(),
          equalTo(new DistributeList("ACL2", DistributeListFilterType.ACCESS_LIST)));
      OspfSettings ifaceSettings =
          area.getInterfaceSettings().get("GigabitEthernet0/0/0/6").getOspfSettings();
      assertThat(
          ifaceSettings.getDistributeListIn(),
          equalTo(new DistributeList("ACL3", DistributeListFilterType.ACCESS_LIST)));
    }
  }

  @Test
  void testOspfDistributeListConversion() {
    Configuration c = parseConfig("ospf-distribute-list");
    assertThat(c.getDefaultVrf().getOspfProcesses(), hasKeys("1", "2", "3"));
    {
      // First OSPF process uses a routing policy called RP for inbound distribute-list
      Interface iface = c.getActiveInterfaces().get("GigabitEthernet0/0/0/1");
      assertThat(iface.getOspfSettings().getInboundDistributeListPolicy(), equalTo("RP"));
      assertThat(c.getRoutingPolicies(), hasKey("RP"));
    }
    {
      // Second OSPF process uses an ACL for inbound distribute-list.
      // Semantics of the generated routing policy are tested elsewhere.
      String ifaceName = "GigabitEthernet0/0/0/2";
      String rpName = generatedOspfInboundDistributeListName(DEFAULT_VRF_NAME, "2", 2, ifaceName);
      Interface iface = c.getActiveInterfaces().get(ifaceName);
      assertThat(iface.getOspfSettings().getInboundDistributeListPolicy(), equalTo(rpName));
      assertThat(c.getRoutingPolicies(), hasKey(rpName));
    }
    /*
    Third OSPF process is for testing inheritance. When configured:
    - Process-level distribute list permits 1.1.1.0/24
    - Area-level distribute list permits 2.2.2.0/24
    - Interface-level distribute list permits 3.3.3.0/24
    */
    StaticRoute.Builder srb = StaticRoute.testBuilder();
    StaticRoute permittedByProcList = srb.setNetwork(Prefix.parse("1.1.1.0/24")).build();
    StaticRoute permittedByAreaList = srb.setNetwork(Prefix.parse("2.2.2.0/24")).build();
    StaticRoute permittedByIfaceList = srb.setNetwork(Prefix.parse("3.3.3.0/24")).build();
    {
      // Area 3: Interface inherits process-level distribute list
      String ifaceName = "GigabitEthernet0/0/0/3";
      String rpName = generatedOspfInboundDistributeListName(DEFAULT_VRF_NAME, "3", 3, ifaceName);
      Interface iface = c.getActiveInterfaces().get(ifaceName);
      assertThat(iface.getOspfSettings().getInboundDistributeListPolicy(), equalTo(rpName));
      RoutingPolicy rp = c.getRoutingPolicies().get(rpName);
      assertRoutingPolicyPermitsRoute(rp, permittedByProcList);
      assertRoutingPolicyDeniesRoute(rp, permittedByAreaList);
      assertRoutingPolicyDeniesRoute(rp, permittedByIfaceList);
    }
    {
      // Area 4: Interface inherits area-level distribute list
      String ifaceName = "GigabitEthernet0/0/0/4";
      String rpName = generatedOspfInboundDistributeListName(DEFAULT_VRF_NAME, "3", 4, ifaceName);
      Interface iface = c.getActiveInterfaces().get(ifaceName);
      assertThat(iface.getOspfSettings().getInboundDistributeListPolicy(), equalTo(rpName));
      RoutingPolicy rp = c.getRoutingPolicies().get(rpName);
      assertRoutingPolicyDeniesRoute(rp, permittedByProcList);
      assertRoutingPolicyPermitsRoute(rp, permittedByAreaList);
      assertRoutingPolicyDeniesRoute(rp, permittedByIfaceList);
    }
    {
      // Area 5: Interface has its own distribute lists, overriding process-level lists
      String ifaceName = "GigabitEthernet0/0/0/5";
      String rpName = generatedOspfInboundDistributeListName(DEFAULT_VRF_NAME, "3", 5, ifaceName);
      Interface iface = c.getActiveInterfaces().get(ifaceName);
      assertThat(iface.getOspfSettings().getInboundDistributeListPolicy(), equalTo(rpName));
      RoutingPolicy rp = c.getRoutingPolicies().get(rpName);
      assertRoutingPolicyDeniesRoute(rp, permittedByProcList);
      assertRoutingPolicyDeniesRoute(rp, permittedByAreaList);
      assertRoutingPolicyPermitsRoute(rp, permittedByIfaceList);
    }
    {
      // Area 6: Interface has its own distribute lists, overriding both process and area lists
      String ifaceName = "GigabitEthernet0/0/0/6";
      String rpName = generatedOspfInboundDistributeListName(DEFAULT_VRF_NAME, "3", 6, ifaceName);
      Interface iface = c.getActiveInterfaces().get(ifaceName);
      assertThat(iface.getOspfSettings().getInboundDistributeListPolicy(), equalTo(rpName));
      RoutingPolicy rp = c.getRoutingPolicies().get(rpName);
      assertRoutingPolicyDeniesRoute(rp, permittedByProcList);
      assertRoutingPolicyDeniesRoute(rp, permittedByAreaList);
      assertRoutingPolicyPermitsRoute(rp, permittedByIfaceList);
    }
  }

  @Test
  void testOspfRedistributionRoutePolicy() {
    String hostname = "ospf-redist-policy";
    Configuration c = parseConfig(hostname);

    Prefix permittedPrefix = Prefix.parse("1.2.3.4/32");
    Prefix permittedPrefix2 = Prefix.parse("1.2.3.5/32");
    Prefix rejectedPrefix = Prefix.parse("2.0.0.0/8");
    Prefix unmatchedPrefix = Prefix.parse("3.0.0.0/8");

    StaticRoute permittedRoute = StaticRoute.testBuilder().setNetwork(permittedPrefix).build();
    StaticRoute permittedRoute2 = StaticRoute.testBuilder().setNetwork(permittedPrefix2).build();
    StaticRoute rejectedRoute = StaticRoute.testBuilder().setNetwork(rejectedPrefix).build();
    StaticRoute unmatchedRoute = StaticRoute.testBuilder().setNetwork(unmatchedPrefix).build();

    org.batfish.datamodel.ospf.OspfProcess ospfProc = c.getDefaultVrf().getOspfProcesses().get("1");
    RoutingPolicy ospfExportPolicy = c.getRoutingPolicies().get(ospfProc.getExportPolicy());

    // Export policy should permit static routes according to the specified redistribution policy
    assertTrue(
        ospfExportPolicy.process(
            permittedRoute,
            OspfExternalRoute.builder().setNextHop(NextHopDiscard.instance()),
            Direction.OUT));
    assertTrue(
        ospfExportPolicy.process(
            permittedRoute2,
            OspfExternalRoute.builder().setNextHop(NextHopDiscard.instance()),
            Direction.OUT));
    assertFalse(
        ospfExportPolicy.process(
            rejectedRoute,
            OspfExternalRoute.builder().setNextHop(NextHopDiscard.instance()),
            Direction.OUT));
    assertFalse(
        ospfExportPolicy.process(
            unmatchedRoute,
            OspfExternalRoute.builder().setNextHop(NextHopDiscard.instance()),
            Direction.OUT));

    // Export policy does not permit routes of OSPF or other protocols, even if the static
    // redistribution policy would permit them
    assertFalse(
        ospfExportPolicy.process(
            ConnectedRoute.builder()
                .setNetwork(permittedPrefix)
                .setNextHop(NextHopInterface.of("iface"))
                .build(),
            OspfExternalRoute.builder().setNextHop(NextHopDiscard.instance()),
            Direction.OUT));
    assertFalse(
        ospfExportPolicy.process(
            OspfExternalType1Route.testBuilder().setNetwork(permittedPrefix).build(),
            OspfExternalRoute.builder().setNextHop(NextHopDiscard.instance()),
            Direction.OUT));
  }

  @Test
  void testPrefixSet() {
    String hostname = "prefix-set";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);

    Prefix permittedPrefix = Prefix.parse("1.2.3.4/30");
    Prefix rejectedPrefix = Prefix.parse("1.2.4.4/30");

    /*
     * Confirm the generated route filter lists permit correct prefixes and do not permit others
     */
    assertThat(c, hasRouteFilterList("pre_ipv4", permits(permittedPrefix)));
    assertThat(c, hasRouteFilterList("pre_ipv4", not(permits(rejectedPrefix))));
    assertThat(c, hasRouteFilterList("pre_combo", permits(permittedPrefix)));
    assertThat(c, hasRouteFilterList("pre_combo", not(permits(rejectedPrefix))));

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    String filename = "configs/" + hostname;
    /*
     * pre_combo should be the only prefix set without a referrer
     */
    assertThat(ccae, hasNumReferrers(filename, PREFIX_SET, "pre_ipv4", 1));
    assertThat(ccae, hasNumReferrers(filename, PREFIX_SET, "pre_ipv6", 1));
    assertThat(ccae, hasNumReferrers(filename, PREFIX_SET, "pre_combo", 0));

    /*
     * pre_undef should be the only undefined reference
     */
    assertThat(ccae, not(hasUndefinedReference(filename, PREFIX_SET, "pre_ipv4")));
    assertThat(ccae, not(hasUndefinedReference(filename, PREFIX_SET, "pre_ipv6")));
    assertThat(ccae, hasUndefinedReference(filename, PREFIX_SET, "pre_undef"));
  }

  @Test
  void testRoutePolicyParameters() throws IOException {
    String hostname = "route-policy-parameters";
    Configuration c = parseConfig(hostname);
    Map<Ip, BgpActivePeerConfig> peers = c.getDefaultVrf().getBgpProcess().getActiveNeighbors();
    Prefix a = Prefix.parse("10.0.0.0/8");
    Prefix b = Prefix.parse("198.51.100.0/24");
    Prefix other = Prefix.parse("203.0.113.0/24");

    // Each call of a parameterized policy binds its own arguments.
    Ip peer1 = Ip.parse("172.16.1.1");
    assertPeerPolicy(c, peers.get(peer1), true, ImmutableSet.of(a, b), ImmutableSet.of(other));
    assertPeerPolicy(c, peers.get(peer1), false, ImmutableSet.of(a), ImmutableSet.of(b, other));

    // Parameters are passed on through apply, as a statement and as a condition.
    Ip peer2 = Ip.parse("172.16.2.1");
    assertPeerPolicy(c, peers.get(peer2), true, ImmutableSet.of(a), ImmutableSet.of(b, other));
    assertPeerPolicy(c, peers.get(peer2), false, ImmutableSet.of(a, b), ImmutableSet.of(other));

    // Literal argument to apply, and an argument naming an undefined prefix-set.
    Ip peer3 = Ip.parse("172.16.3.1");
    assertPeerPolicy(c, peers.get(peer3), true, ImmutableSet.of(b), ImmutableSet.of(a, other));
    assertPeerPolicy(c, peers.get(peer3), false, ImmutableSet.of(), ImmutableSet.of(a, b, other));

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    String filename = "configs/" + hostname;
    assertThat(ccae, hasNumReferrers(filename, PREFIX_SET, "PS_A", 1));
    assertThat(ccae, hasNumReferrers(filename, PREFIX_SET, "PS_B", 3));
    assertThat(ccae, hasNumReferrers(filename, PREFIX_SET, "PS_C", 2));
    assertThat(ccae, hasUndefinedReference(filename, PREFIX_SET, "PS_UNDEFINED"));
    assertThat(ccae, not(hasUndefinedReference(filename, PREFIX_SET, "$PFX")));
    assertThat(ccae, hasUndefinedReference(filename, ROUTE_POLICY, "UNDEFINED_POLICY"));
  }

  @Test
  void testRoutePolicyNumericParameters() throws IOException {
    String hostname = "route-policy-numeric-parameters";
    Configuration c = parseConfig(hostname);

    Bgpv4Route route = processNumeric(c, "SET(50,60)", 100, 0, 0);
    assertThat(route.getLocalPreference(), equalTo(50L));
    assertThat(route.getMetric(), equalTo(60L));
    assertThat(route.getTag(), equalTo(60L));
    assertThat(route.getWeight(), equalTo(60));

    // Each call binds its own arguments.
    route = processNumeric(c, "SET(200,70)", 100, 0, 0);
    assertThat(route.getLocalPreference(), equalTo(200L));
    assertThat(route.getMetric(), equalTo(70L));

    // A number is passed on through apply.
    route = processNumeric(c, "APPLY_SET(300)", 100, 0, 0);
    assertThat(route.getLocalPreference(), equalTo(300L));
    assertThat(route.getMetric(), equalTo(7L));

    assertThat(processNumeric(c, "SET_ISIS(40)", 100, 0, 0).getMetric(), equalTo(40L));
    assertThat(
        processNumeric(c, "PREPEND(65100,2)", 100, 0, 0).getAsPath(),
        equalTo(AsPath.ofSingletonAsSets(65100L, 65100L)));

    assertThat(processNumeric(c, "MATCH_LP(150)", 150, 0, 0), notNullValue());
    assertThat(processNumeric(c, "MATCH_LP(150)", 149, 0, 0), nullValue());
    assertThat(processNumeric(c, "MATCH_MED(5)", 100, 5, 0), notNullValue());
    assertThat(processNumeric(c, "MATCH_MED(5)", 100, 6, 0), nullValue());
    assertThat(processNumeric(c, "MATCH_TAG(9)", 100, 0, 9), notNullValue());
    assertThat(processNumeric(c, "MATCH_TAG(9)", 100, 0, 8), nullValue());

    // Without a number to bind, a set does nothing and a comparison does not match.
    assertThat(
        processNumeric(c, "SET(NOT_A_NUMBER,8)", 100, 0, 0).getLocalPreference(), equalTo(100L));
    assertThat(processNumeric(c, "SET", 100, 0, 0).getLocalPreference(), equalTo(100L));
    assertThat(processNumeric(c, "PREPEND", 100, 0, 0).getAsPath(), equalTo(AsPath.empty()));
    assertThat(processNumeric(c, "MATCH_LP", 100, 0, 0), nullValue());

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(
        ccae,
        hasRedFlagWarning(
            hostname,
            containsString(
                "route-policy SET(NOT_A_NUMBER,8) uses parameters other than as prefix-sets,"
                    + " community-sets, as-path-sets, or numbers")));
    assertThat(
        ccae.getWarnings().get(hostname).getRedFlagWarnings().stream()
            .filter(w -> w.getText().contains("uses parameters"))
            .count(),
        equalTo(1L));
  }

  @Test
  void testRoutePolicyCommunityAndAsPathParameters() throws IOException {
    String hostname = "route-policy-community-as-path-parameters";
    Configuration c = parseConfig(hostname);
    StandardCommunity c1 = StandardCommunity.of(65000, 1);
    StandardCommunity c2 = StandardCommunity.of(65000, 2);
    StandardCommunity other = StandardCommunity.of(65001, 1);

    assertThat(
        processCommunities(c, "SET_NUMBERS(65000,7)", other).getCommunities().getCommunities(),
        contains(StandardCommunity.of(65000, 7)));
    assertThat(
        processCommunities(c, "SET_NAME(CS)", other).getCommunities().getCommunities(),
        contains(c1));
    // A community-set name is passed on through apply.
    assertThat(
        processCommunities(c, "APPLY_SET_NAME(CS_PASSED)", other).getCommunities().getCommunities(),
        contains(StandardCommunity.of(65000, 3)));

    assertThat(processCommunities(c, "MATCH_ANY(CS)", c1), notNullValue());
    assertThat(processCommunities(c, "MATCH_ANY(CS)", c2), nullValue());
    assertThat(processCommunities(c, "MATCH_EVERY(CS2)", c2), notNullValue());
    assertThat(processCommunities(c, "MATCH_EVERY(CS2)", c1), nullValue());
    assertThat(processCommunities(c, "MATCH_INLINE(65000)", c2), notNullValue());
    assertThat(processCommunities(c, "MATCH_INLINE(65000)", other), nullValue());

    assertThat(
        processCommunities(c, "DELETE_NAME(CS)", c1, c2).getCommunities().getCommunities(),
        contains(c2));
    assertThat(
        processCommunities(c, "DELETE_INLINE(65000)", c1, other).getCommunities().getCommunities(),
        contains(other));

    assertThat(processAsPath(c, "MATCH_AP(AP)", 65001L), notNullValue());
    assertThat(processAsPath(c, "MATCH_AP(AP)", 65002L), nullValue());
    assertThat(processAsPath(c, "MATCH_AP(AP_UNDEFINED)", 65001L), nullValue());

    // Without a value to bind, a set or delete does nothing and a comparison does not match.
    for (String policy :
        ImmutableList.of(
            "SET_NUMBERS(70000,7)", "SET_NUMBERS", "SET_NAME", "DELETE_NAME", "DELETE_INLINE")) {
      assertThat(
          policy,
          processCommunities(c, policy, c1).getCommunities().getCommunities(),
          contains(c1));
    }
    // Only the element with nothing to bind is dropped, except from matches-every.
    assertThat(
        processCommunities(c, "SET_MIXED", other).getCommunities().getCommunities(), contains(c2));
    assertThat(processCommunities(c, "MATCH_EVERY_MIXED", c2), nullValue());

    assertThat(processCommunities(c, "MATCH_ANY", c1), nullValue());
    assertThat(processCommunities(c, "MATCH_INLINE", c1), nullValue());
    assertThat(processAsPath(c, "MATCH_AP", 65001L), nullValue());

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    String filename = "configs/" + hostname;
    assertThat(ccae, hasNumReferrers(filename, COMMUNITY_SET, "CS", 3));
    assertThat(ccae, hasNumReferrers(filename, COMMUNITY_SET, "CS2", 1));
    assertThat(ccae, hasNumReferrers(filename, COMMUNITY_SET, "CS_PASSED", 1));
    assertThat(ccae, hasNumReferrers(filename, AS_PATH_SET, "AP", 1));
    assertThat(ccae, hasUndefinedReference(filename, COMMUNITY_SET, "CS_UNDEFINED"));
    assertThat(ccae, hasUndefinedReference(filename, AS_PATH_SET, "AP_UNDEFINED"));
    assertThat(
        ccae.getWarnings().get(hostname).getRedFlagWarnings().stream()
            .map(Warning::getText)
            .filter(w -> w.contains("uses parameters"))
            .collect(ImmutableList.toImmutableList()),
        contains(containsString("route-policy SET_NUMBERS(70000,7) uses parameters")));
  }

  private static @Nullable Bgpv4Route processCommunities(
      Configuration c, String policyName, Community... communities) {
    return processRoute(c, policyName, AsPath.empty(), ImmutableSet.copyOf(communities));
  }

  private static @Nullable Bgpv4Route processAsPath(Configuration c, String policyName, long as) {
    return processRoute(c, policyName, AsPath.ofSingletonAsSets(as), ImmutableSet.of());
  }

  /** Returns the output of the named policy on a route, or {@code null} if it is denied. */
  private static @Nullable Bgpv4Route processRoute(
      Configuration c, String policyName, AsPath asPath, Set<Community> communities) {
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("10.0.0.0/8"))
            .setProtocol(RoutingProtocol.BGP)
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.IGP)
            .setAsPath(asPath)
            .setCommunities(communities)
            .build();
    Bgpv4Route.Builder builder = route.toBuilder();
    boolean permitted =
        c.getRoutingPolicies().get(policyName).process(route, builder, Direction.IN);
    return permitted ? builder.build() : null;
  }

  /** Returns the output of the named policy on a route, or {@code null} if it is denied. */
  private static @Nullable Bgpv4Route processNumeric(
      Configuration c, String policyName, long localPreference, long metric, long tag) {
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("10.0.0.0/8"))
            .setProtocol(RoutingProtocol.BGP)
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.IGP)
            .setLocalPreference(localPreference)
            .setMetric(metric)
            .setTag(tag)
            .build();
    Bgpv4Route.Builder output = route.toBuilder();
    return c.getRoutingPolicies().get(policyName).process(route, output, Direction.IN)
        ? output.build()
        : null;
  }

  @Test
  void testRoutePolicyApplyOrder() {
    Configuration c = parseConfig("route-policy-apply-order");
    BgpActivePeerConfig peer =
        c.getDefaultVrf().getBgpProcess().getActiveNeighbors().get(Ip.parse("172.16.1.1"));
    Set<Prefix> permitted = ImmutableSet.of(Prefix.parse("10.0.0.0/8"));

    // apply of a route-policy whose name sorts after the caller's
    assertPeerPolicy(c, peer, true, permitted, ImmutableSet.of());
    assertPeerPolicy(c, peer, false, permitted, ImmutableSet.of());
  }

  private static void assertPeerPolicy(
      Configuration c,
      BgpActivePeerConfig peer,
      boolean in,
      Set<Prefix> permitted,
      Set<Prefix> denied) {
    Ipv4UnicastAddressFamily af = peer.getIpv4UnicastAddressFamily();
    RoutingPolicy policy =
        c.getRoutingPolicies().get(in ? af.getImportPolicy() : af.getExportPolicy());
    Direction direction = in ? Direction.IN : Direction.OUT;
    for (Prefix prefix : Sets.union(permitted, denied)) {
      Bgpv4Route route =
          Bgpv4Route.testBuilder()
              .setNetwork(prefix)
              .setProtocol(RoutingProtocol.BGP)
              .setOriginatorIp(Ip.ZERO)
              .setOriginType(OriginType.IGP)
              .build();
      assertThat(
          prefix.toString(),
          policy.process(route, route.toBuilder(), direction),
          equalTo(permitted.contains(prefix)));
    }
  }

  @Test
  void testRoutePolicyDone() {
    String hostname = "route-policy-done";
    Configuration c = parseConfig(hostname);

    Prefix permittedPrefix = Prefix.parse("1.2.3.4/32");
    Prefix permittedPrefix2 = Prefix.parse("1.2.3.5/32");
    Prefix rejectedPrefix = Prefix.parse("2.0.0.0/8");

    StaticRoute permittedRoute =
        StaticRoute.testBuilder().setAdministrativeCost(1).setNetwork(permittedPrefix).build();
    StaticRoute permittedRoute2 =
        StaticRoute.testBuilder().setAdministrativeCost(1).setNetwork(permittedPrefix2).build();
    StaticRoute rejectedRoute =
        StaticRoute.testBuilder().setAdministrativeCost(1).setNetwork(rejectedPrefix).build();

    // The route-policy accepts and rejects the same prefixes.
    RoutingPolicy rp = c.getRoutingPolicies().get("rp_ip");
    assertThat(rp, notNullValue());
    assertTrue(rp.process(permittedRoute, Bgpv4Route.testBuilder(), Direction.OUT));
    assertTrue(rp.process(permittedRoute2, Bgpv4Route.testBuilder(), Direction.OUT));
    assertFalse(rp.process(rejectedRoute, Bgpv4Route.testBuilder(), Direction.OUT));

    // The BGP peer export policy also accepts and rejects the same prefixes.
    BgpActivePeerConfig bgpCfg =
        c.getDefaultVrf().getBgpProcess().getActiveNeighbors().get(Ip.parse("10.1.1.1"));
    assertThat(bgpCfg, notNullValue());
    RoutingPolicy bgpRpOut =
        c.getRoutingPolicies().get(bgpCfg.getIpv4UnicastAddressFamily().getExportPolicy());
    assertThat(bgpRpOut, notNullValue());

    assertTrue(bgpRpOut.process(permittedRoute, Bgpv4Route.testBuilder(), Direction.OUT));
    assertTrue(bgpRpOut.process(permittedRoute2, Bgpv4Route.testBuilder(), Direction.OUT));
    assertFalse(bgpRpOut.process(rejectedRoute, Bgpv4Route.testBuilder(), Direction.OUT));
  }

  @Test
  void testRoutePolicyValidationStateExtraction() {
    CiscoXrConfiguration c = parseVendorConfig("rp-validation-state");
    assertThat(c.getRoutePolicies(), hasKeys("validation-state-testing"));
    RoutePolicy p = c.getRoutePolicies().get("validation-state-testing");
    assertThat(p.getStatements(), contains(instanceOf(RoutePolicyIfStatement.class)));
    RoutePolicyIfStatement ifs = (RoutePolicyIfStatement) p.getStatements().get(0);
    assertThat(ifs.getGuard(), equalTo(new RoutePolicyBooleanValidationStateIs(false)));
    assertThat(ifs.getElseBlock(), nullValue());
    assertThat(ifs.getStatements(), hasSize(1));
    assertThat(
        ifs.getStatements(),
        contains(new RoutePolicyDispositionStatement(RoutePolicyDispositionType.DROP)));
    assertThat(ifs.getElseIfBlocks(), hasSize(1));
    RoutePolicyElseIfBlock elses = Iterables.getOnlyElement(ifs.getElseIfBlocks());
    assertThat(elses.getGuard(), equalTo(new RoutePolicyBooleanValidationStateIs(true)));
    assertThat(
        elses.getStatements(),
        contains(new RoutePolicyDispositionStatement(RoutePolicyDispositionType.PASS)));
  }

  @Test
  void testPolicyMap() {
    String hostname = "policy-map";
    Batfish batfish = getBatfishForConfigurationNames(hostname);

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    String filename = "configs/" + hostname;

    assertThat(ccae, hasNumReferrers(filename, POLICY_MAP, "POLICY-MAP", 1));
    assertThat(ccae, hasNumReferrers(filename, CLASS_MAP, "PPP", 3));

    assertThat(ccae, hasNumReferrers(filename, POLICY_MAP, "PM", 0));
    assertThat(ccae, hasUndefinedReference(filename, DYNAMIC_TEMPLATE, "TEMPLATE1"));

    ParseVendorConfigurationAnswerElement pvcae =
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot());

    assertThat(pvcae, hasParseWarning(filename, containsString("Policy map of type accounting")));
    assertThat(pvcae, hasParseWarning(filename, containsString("Policy map of type pbr")));
    assertThat(pvcae, hasParseWarning(filename, containsString("Policy map of type redirect")));
    assertThat(pvcae, hasParseWarning(filename, containsString("Policy map of type traffic")));
    assertThat(
        pvcae, hasParseWarning(filename, containsString("Policy map of type performance-traffic")));
  }

  /** https://github.com/batfish/batfish/issues/10711 */
  @Test
  void testQosInputPolice() {
    Configuration c = parseConfig("qos-input-police");
    Function<Integer, Flow> flow =
        dscp ->
            Flow.builder()
                .setIngressNode(c.getHostname())
                .setSrcIp(Ip.parse("10.1.1.1"))
                .setDstIp(Ip.parse("10.2.2.2"))
                .setIpProtocol(IpProtocol.TCP)
                .setSrcPort(49152)
                .setDstPort(179)
                .setDscp(dscp)
                .build();
    BiFunction<String, Flow, Boolean> permits =
        (iface, f) -> {
          IpAccessList filter = c.getAllInterfaces().get(iface).getIncomingFilter();
          return filter.filter(f, iface, c.getIpAccessLists(), c.getIpSpaces()).getAction()
              == LineAction.PERMIT;
        };
    int cs1 = 8;
    int cs2 = 16;
    int cs3 = 24;
    int cs6 = 48;

    assertFalse(permits.apply("GigabitEthernet0/0/0/0", flow.apply(cs6)));
    assertTrue(permits.apply("GigabitEthernet0/0/0/0", flow.apply(cs2)));

    assertFalse(permits.apply("GigabitEthernet0/0/0/1", flow.apply(cs1)));
    assertFalse(permits.apply("GigabitEthernet0/0/0/1", flow.apply(cs2)));
    assertTrue(permits.apply("GigabitEthernet0/0/0/1", flow.apply(cs3)));

    // match-all intersects the match lines
    assertFalse(permits.apply("GigabitEthernet0/0/0/2", flow.apply(cs2)));
    assertTrue(permits.apply("GigabitEthernet0/0/0/2", flow.apply(cs1)));
    assertTrue(permits.apply("GigabitEthernet0/0/0/2", flow.apply(cs3)));

    // the first matching class decides; class-default takes the rest
    assertTrue(permits.apply("GigabitEthernet0/0/0/3", flow.apply(cs6)));
    assertFalse(permits.apply("GigabitEthernet0/0/0/3", flow.apply(cs2)));

    // match not is not modeled, so neither it nor any later class drops traffic
    assertThat(c.getAllInterfaces().get("GigabitEthernet0/0/0/4").getIncomingFilter(), nullValue());

    // both the access-group and the policy apply
    assertFalse(permits.apply("GigabitEthernet0/0/0/5", flow.apply(cs6)));
    assertTrue(permits.apply("GigabitEthernet0/0/0/5", flow.apply(cs2)));
    assertFalse(
        permits.apply(
            "GigabitEthernet0/0/0/5",
            flow.apply(cs2).toBuilder().setDstIp(Ip.parse("10.9.9.9")).build()));

    // output policies are not applied on input
    assertThat(c.getAllInterfaces().get("GigabitEthernet0/0/0/6").getIncomingFilter(), nullValue());

    // with ACL-based forwarding, the drop is part of the packet policy
    org.batfish.datamodel.Interface abf = c.getAllInterfaces().get("GigabitEthernet0/0/0/7");
    PacketPolicy policy = c.getPacketPolicies().get(abf.getPacketPolicyName());
    Function<Flow, Action> evaluate =
        f ->
            PacketPolicyEvaluator.evaluate(
                    f,
                    abf.getName(),
                    abf.getVrfName(),
                    policy,
                    c.getIpAccessLists(),
                    c.getIpSpaces(),
                    ImmutableMap.of())
                .getAction();
    assertThat(evaluate.apply(flow.apply(cs6)), equalTo(Drop.instance()));
    assertThat(evaluate.apply(flow.apply(cs2)), not(equalTo(Drop.instance())));
    // an interface without the policy keeps the ACL's own packet policy
    assertThat(c.getPacketPolicies(), hasKey(computeAbfIpv4PolicyName("ABF")));
  }

  /** An unrecognized match line leaves the class, and the classes after it, without drops. */
  @Test
  void testQosInputPoliceUnrecognizedMatch() throws IOException {
    Configuration c = parseConfigWithUnrecognizedLines("qos-input-police-unrecognized");
    assertThat(c.getAllInterfaces().get("GigabitEthernet0/0/0/0").getIncomingFilter(), nullValue());
    // classes before an unrecognized line in a policy-map keep their drops
    assertThat(
        c.getAllInterfaces().get("GigabitEthernet0/0/0/1").getIncomingFilter(), notNullValue());
  }

  @Test
  void testVrfRouteTargetExtraction() {
    String hostname = "xr-vrf-route-target";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);
    assertThat(
        vc.getVrfs(),
        hasKeys(
            DEFAULT_VRF_NAME, "none", "single-oneline", "single-block", "multiple", "multiple-af"));
    {
      Vrf v = vc.getVrfs().get("none");
      assertThat(v.getIpv4UnicastAddressFamily().getRouteTargetExport(), empty());
      assertThat(v.getIpv4UnicastAddressFamily().getRouteTargetImport(), empty());
    }
    {
      Vrf v = vc.getVrfs().get("single-oneline");
      assertThat(
          v.getIpv4UnicastAddressFamily().getRouteTargetExport(),
          contains(ExtendedCommunity.target(1L, 1L)));
      assertThat(
          v.getIpv4UnicastAddressFamily().getRouteTargetImport(),
          contains(ExtendedCommunity.target(2L, 2L)));
    }
    {
      Vrf v = vc.getVrfs().get("single-block");
      assertThat(
          v.getIpv4UnicastAddressFamily().getRouteTargetExport(),
          contains(ExtendedCommunity.target(3L, 3L)));
      assertThat(
          v.getIpv4UnicastAddressFamily().getRouteTargetImport(),
          contains(ExtendedCommunity.target(4L, 4L)));
    }
    {
      Vrf v = vc.getVrfs().get("multiple");
      assertThat(
          v.getIpv4UnicastAddressFamily().getRouteTargetExport(),
          contains(ExtendedCommunity.target(5L, 5L), ExtendedCommunity.target(6L, 6L)));
      assertThat(
          v.getIpv4UnicastAddressFamily().getRouteTargetImport(),
          contains(
              ExtendedCommunity.target(7L, 7L),
              ExtendedCommunity.target(8L, 9L),
              ExtendedCommunity.target(((10L << 16) + 11L), 12L)));
    }
    {
      Vrf v = vc.getVrfs().get("multiple-af");
      assertThat(
          v.getAddressFamilies().get(AddressFamilyType.IPV4_UNICAST).getRouteTargetExport(),
          contains(ExtendedCommunity.target(1L, 13L)));
      assertThat(
          v.getAddressFamilies().get(AddressFamilyType.IPV4_MULTICAST).getRouteTargetExport(),
          contains(ExtendedCommunity.target(1L, 14L)));
      assertThat(
          v.getAddressFamilies().get(AddressFamilyType.IPV4_FLOWSPEC).getRouteTargetExport(),
          contains(ExtendedCommunity.target(1L, 15L)));
      assertThat(
          v.getAddressFamilies().get(AddressFamilyType.IPV6_UNICAST).getRouteTargetExport(),
          contains(ExtendedCommunity.target(1L, 16L)));
      assertThat(
          v.getAddressFamilies().get(AddressFamilyType.IPV6_MULTICAST).getRouteTargetExport(),
          contains(ExtendedCommunity.target(1L, 17L)));
      assertThat(
          v.getAddressFamilies().get(AddressFamilyType.IPV6_FLOWSPEC).getRouteTargetExport(),
          contains(ExtendedCommunity.target(1L, 18L)));
    }
  }

  @Test
  void testVrfRoutePolicyExtraction() {
    String hostname = "xr-vrf-route-policy";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);
    assertThat(vc.getVrfs(), hasKeys(DEFAULT_VRF_NAME, "v0", "v1", "v2"));
    {
      Vrf v = vc.getVrfs().get("v0");
      assertThat(v.getIpv4UnicastAddressFamily().getExportPolicy(), nullValue());
      assertThat(v.getIpv4UnicastAddressFamily().getExportToDefaultVrfPolicy(), nullValue());
      assertThat(v.getIpv4UnicastAddressFamily().getImportPolicy(), nullValue());
      assertThat(v.getIpv4UnicastAddressFamily().getImportFromDefaultVrfPolicy(), nullValue());
    }
    {
      Vrf v = vc.getVrfs().get("v1");
      assertThat(v.getIpv4UnicastAddressFamily().getExportPolicy(), equalTo("p1"));
      assertThat(v.getIpv4UnicastAddressFamily().getExportToDefaultVrfPolicy(), equalTo("p2"));
      assertThat(v.getIpv4UnicastAddressFamily().getImportPolicy(), equalTo("p3"));
      assertThat(v.getIpv4UnicastAddressFamily().getImportFromDefaultVrfPolicy(), equalTo("p4"));
    }
    {
      Vrf v = vc.getVrfs().get("v2");
      assertThat(v.getIpv4UnicastAddressFamily(), nullValue());
    }
  }

  @Test
  void testVrfRoutePolicyReferences() {
    String hostname = "xr-vrf-route-policy";
    String filename = String.format("configs/%s", hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(ccae, hasReferencedStructure(filename, ROUTE_POLICY, "p1", VRF_EXPORT_ROUTE_POLICY));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, ROUTE_POLICY, "p2", VRF_EXPORT_TO_DEFAULT_VRF_ROUTE_POLICY));
    assertThat(ccae, hasReferencedStructure(filename, ROUTE_POLICY, "p3", VRF_IMPORT_ROUTE_POLICY));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, ROUTE_POLICY, "p4", VRF_IMPORT_FROM_DEFAULT_VRF_ROUTE_POLICY));
  }

  @Test
  void testAccessListReferences() {
    String hostname = "xr-access-list-refs";
    String filename = String.format("configs/%s", hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // ipv4
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl1", INTERFACE_IPV4_ACCESS_GROUP_COMMON));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl2", INTERFACE_IPV4_ACCESS_GROUP_INGRESS));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl3", INTERFACE_IPV4_ACCESS_GROUP_EGRESS));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV4_ACCESS_LIST, "ipv4acl4", NTP_ACCESS_GROUP_PEER));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl5", NTP_ACCESS_GROUP_QUERY_ONLY));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV4_ACCESS_LIST, "ipv4acl6", NTP_ACCESS_GROUP_SERVE));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl7", NTP_ACCESS_GROUP_SERVE_ONLY));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename,
            IPV4_ACCESS_LIST,
            "ipv4acl8",
            MPLS_LDP_AF_IPV4_DISCOVERY_TARGETED_HELLO_ACCEPT_FROM));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename,
            IPV4_ACCESS_LIST,
            "ipv4acl9",
            MPLS_LDP_AF_IPV4_REDISTRIBUTE_BGP_ADVERTISE_TO));

    // ipv6
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV6_ACCESS_LIST, "ipv6acl1", INTERFACE_IPV6_ACCESS_GROUP_COMMON));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV6_ACCESS_LIST, "ipv6acl2", INTERFACE_IPV6_ACCESS_GROUP_INGRESS));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV6_ACCESS_LIST, "ipv6acl3", INTERFACE_IPV6_ACCESS_GROUP_EGRESS));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV6_ACCESS_LIST, "ipv6acl4", NTP_ACCESS_GROUP_PEER));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV6_ACCESS_LIST, "ipv6acl5", NTP_ACCESS_GROUP_QUERY_ONLY));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV6_ACCESS_LIST, "ipv6acl6", NTP_ACCESS_GROUP_SERVE));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV6_ACCESS_LIST, "ipv6acl7", NTP_ACCESS_GROUP_SERVE_ONLY));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename,
            IPV6_ACCESS_LIST,
            "ipv6acl8",
            MPLS_LDP_AF_IPV6_DISCOVERY_TARGETED_HELLO_ACCEPT_FROM));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename,
            IPV6_ACCESS_LIST,
            "ipv6acl9",
            MPLS_LDP_AF_IPV6_REDISTRIBUTE_BGP_ADVERTISE_TO));
  }

  @Test
  void testBfdParsing() {
    String hostname = "xr-bfd";
    // Do not crash
    assertNotNull(parseVendorConfig(hostname));
  }

  @Test
  void testIpv6AccessListParsing() {
    String hostname = "xr-ipv6-access-list";
    // Do not crash
    assertNotNull(parseVendorConfig(hostname));
  }

  @Test
  void testIpv6AccessListHostExtraction() {
    CiscoXrConfiguration vc = parseVendorConfig("xr-ipv6-access-list-lines");
    SortedMap<Long, Ipv6AccessListLine> lines = vc.getIpv6Acls().get("host").getLines();

    assertThat(
        lines.get(10L).getSourceIpWildcard(),
        equalTo(new Ip6Wildcard(Ip6.parse("2001:db8::1"), Ip6.ZERO)));
    assertThat(
        lines.get(10L).getDestinationIpWildcard(),
        equalTo(new Ip6Wildcard(Ip6.parse("2001:db8::2"), Ip6.ZERO)));
    assertThat(
        lines.get(20L).getSourceIpWildcard(),
        equalTo(new Ip6Wildcard(Ip6.parse("2001:db8::3"), Ip6.ZERO)));
  }

  @Test
  void testIpv6AccessListSequenceNumberExtraction() {
    CiscoXrConfiguration vc = parseVendorConfig("xr-ipv6-access-list-lines");
    SortedMap<Long, Ipv6AccessListLine> lines = vc.getIpv6Acls().get("sequence").getLines();

    assertThat(lines.keySet(), contains(10L, 20L, 30L, 40L));
    // A line without a sequence number follows the last one by 10
    assertThat(lines.get(40L).getName(), equalTo("permit ipv6 any host 2001:db8::40"));
    // A line with the sequence number of an earlier line replaces it
    assertThat(lines.get(20L).getName(), equalTo("20 deny ipv6 any host 2001:db8::21"));
    // A sequence number out of range is ignored
    assertThat(vc.getIpv6Acls().get("bad-sequence").getLines().keySet(), contains(10L, 20L));
  }

  @Test
  void testIpv6AccessListFragmentsExtraction() {
    CiscoXrConfiguration vc = parseVendorConfig("xr-ipv6-access-list-lines");
    SortedMap<Long, Ipv6AccessListLine> lines = vc.getIpv6Acls().get("fragments").getLines();

    assertTrue(lines.get(10L).getFragments());
    assertFalse(lines.get(20L).getFragments());
  }

  @Test
  void testIpv6AccessListIcmpExtraction() {
    CiscoXrConfiguration vc = parseVendorConfig("xr-ipv6-access-list-lines");
    Map<Long, String> names = new TreeMap<>();
    vc.getIpv6Acls()
        .get("icmp-names")
        .getLines()
        .forEach((seq, l) -> names.put(seq, l.getIcmpType() + "/" + l.getIcmpCode()));

    assertThat(
        names.values(),
        contains(
            "1/null",
            "1/null",
            "1/1",
            "1/2",
            "1/3",
            "1/4",
            "2/null",
            "3/null",
            "3/0",
            "3/1",
            "4/null",
            "128/null",
            "129/null",
            "133/null",
            "134/null",
            "135/null",
            "136/null",
            "137/null"));

    SortedMap<Long, Ipv6AccessListLine> numbers = vc.getIpv6Acls().get("icmp-numbers").getLines();
    assertThat(numbers.get(10L).getIcmpType(), equalTo(128));
    assertThat(numbers.get(10L).getIcmpCode(), nullValue());
    assertThat(numbers.get(20L).getIcmpType(), equalTo(1));
    assertThat(numbers.get(20L).getIcmpCode(), equalTo(4));
    assertThat(numbers.get(30L).getIcmpType(), equalTo(255));
    assertThat(numbers.get(30L).getIcmpCode(), equalTo(255));
  }

  @Test
  void testIpv6AccessListUnimplementedExtraction() {
    String hostname = "xr-ipv6-access-list-lines";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);
    SortedMap<Long, Ipv6AccessListLine> lines = vc.getIpv6Acls().get("unimplemented").getLines();

    assertTrue(lines.get(10L).getUnimplemented());
    assertTrue(lines.get(20L).getUnimplemented());
    assertThat(lines.get(20L).getIcmpType(), nullValue());
    assertFalse(lines.get(30L).getUnimplemented());
    assertTrue(lines.get(40L).getUnimplemented());
  }

  @Test
  void testIpv6AccessListWarnings() {
    Batfish batfish = getBatfishForConfigurationNames("xr-ipv6-access-list-lines");

    Warnings warnings =
        getOnlyElement(
            batfish
                .loadParseVendorConfigurationAnswerElement(batfish.getSnapshot())
                .getWarnings()
                .values());
    assertThat(
        warnings,
        hasParseWarnings(
            containsInAnyOrder(
                hasComment("Expected sequence number in range 1-2147483646, but got '2147483647'"),
                hasComment("Batfish does not model packet TTLs"),
                hasComment("Unsupported clause in IPv6 extended access list: source-quench"),
                hasComment("Unsupported clause in IPv6 extended access list: udf foo 0x1 0x1"))));
  }

  @Test
  void testInterfaceAddressExtraction() {
    String hostname = "xr-interface-address";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);

    String i1Name = "GigabitEthernet0/0/0/0";

    String i2Name = "GigabitEthernet0/0/0/1";
    String i3Name = "GigabitEthernet0/0/0/2";
    String i4Name = "GigabitEthernet0/0/0/3";

    assertThat(vc.getInterfaces(), hasKeys(i1Name, i2Name, i3Name, i4Name));

    {
      org.batfish.representation.cisco_xr.Interface iface = vc.getInterfaces().get(i1Name);
      ConcreteInterfaceAddress primary = ConcreteInterfaceAddress.parse("10.0.0.1/31");
      ConcreteInterfaceAddress secondary1 = ConcreteInterfaceAddress.parse("10.0.0.3/31");
      ConcreteInterfaceAddress secondary2 = ConcreteInterfaceAddress.parse("10.0.0.5/31");

      assertThat(iface.getAllAddresses(), containsInAnyOrder(primary, secondary1, secondary2));
      assertThat(iface.getAddress(), equalTo(primary));
      assertThat(iface.getSecondaryAddresses(), containsInAnyOrder(secondary1, secondary2));

      assertThat(
          iface.getIpv6Addresses(),
          contains(
              ConcreteInterfaceAddress6.parse("dead:beef::1/126"),
              ConcreteInterfaceAddress6.parse("deee:beef::1/127"),
              ConcreteInterfaceAddress6.parse("beee:beef::1/64")));
      assertThat(iface.getIpv6Eui64Prefixes(), empty());
      assertThat(iface.getIpv6LinkLocalAddress(), equalTo(Ip6.parse("2::3")));
      assertFalse(iface.getIpv6Enabled());
    }
    {
      org.batfish.representation.cisco_xr.Interface iface = vc.getInterfaces().get(i2Name);
      assertThat(iface.getIpv6Addresses(), empty());
      assertThat(
          iface.getIpv6Eui64Prefixes(),
          contains(Prefix6.parse("2001:db8:0:1::/64"), Prefix6.parse("2001:db8:0:2::/64")));
      assertThat(iface.getIpv6LinkLocalAddress(), equalTo(Ip6.parse("fe80::1")));
      assertFalse(iface.getIpv6Enabled());
    }
    {
      org.batfish.representation.cisco_xr.Interface iface = vc.getInterfaces().get(i3Name);
      assertTrue(iface.getIpv6Enabled());
      assertThat(iface.getIpv6Addresses(), empty());
      assertThat(iface.getIpv6LinkLocalAddress(), nullValue());
    }
    // Invalid prefix lengths are not stored
    assertThat(vc.getInterfaces().get(i4Name).getIpv6Addresses(), empty());
  }

  @Test
  void testInterfaceAddressWarnings() {
    String hostname = "xr-interface-address";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ParseVendorConfigurationAnswerElement pvcae =
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot());

    assertThat(
        pvcae.getWarnings().get("configs/" + hostname).getParseWarnings().stream()
            .map(w -> w.getText() + ": " + w.getComment())
            .collect(ImmutableList.toImmutableList()),
        contains(
            // The IPv4 route-tag. The IPv6 route-tags are ignored silently.
            "address 10.0.0.5 255.255.255.254 secondary route-tag 5: Unsupported: tag declared in"
                + " interface ipv4 address",
            "address 2001:db8::1/0: Invalid interface ipv6 address",
            "address 2001:db8::1 200: Invalid interface ipv6 address"));
  }

  @Test
  void testRdSetExtraction() {
    String hostname = "rd-set";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);

    assertThat(vc.getRdSets(), hasKeys("mixed", "universe"));
    {
      RdSet set = vc.getRdSets().get("mixed");
      assertThat(
          set.getElements(),
          contains(
              new RdSetDfaRegex("_5678:.*"),
              new RdSetIosRegex("_1234:.*"),
              new RdSetAsDot(new LiteralUint16(1), new LiteralUint16(2), new LiteralUint16(3)),
              new RdSetAsPlain16(new LiteralUint16(4), new LiteralUint32(5)),
              new RdSetAsPlain32(new LiteralUint32(600000L), new LiteralUint16(6)),
              new RdSetAsPlain32(WildcardUint32RangeExpr.instance(), new LiteralUint16(7)),
              new RdSetAsPlain32(new LiteralUint32(800000L), WildcardUint16RangeExpr.instance()),
              new RdSetAsDot(
                  new LiteralUint16(9), WildcardUint16RangeExpr.instance(), new LiteralUint16(10)),
              /* TODO: should this be something like WildcardPint16RangeExpr, since you cannot enter 0
              as first component when using asdot? */
              new RdSetAsDot(
                  WildcardUint16RangeExpr.instance(), new LiteralUint16(0), new LiteralUint16(11)),
              new RdSetIpPrefix(Prefix.strict("1.1.1.0/24"), new LiteralUint16(3)),
              new RdSetIpAddress(Ip.parse("4.4.4.4"), new LiteralUint16(5))));
    }
    {
      RdSet set = vc.getRdSets().get("universe");
      assertThat(
          set.getElements(),
          contains(
              new RdSetAsPlain32(
                  WildcardUint32RangeExpr.instance(), WildcardUint16RangeExpr.instance())));
    }
  }

  @Test
  void testBgpParsing() {
    String hostname = "xr-bgp";
    // Do not crash
    assertNotNull(parseVendorConfig(hostname));
  }

  @Test
  void testRdSetReferences() {
    String hostname = "xr-rd-set-refs";
    String filename = String.format("configs/%s", hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // ipv4
    assertThat(ccae, hasReferencedStructure(filename, RD_SET, "rdset1", ROUTE_POLICY_RD_IN));
  }

  @Test
  void testMiscIgnoredParsing() {
    String hostname = "xr-misc-ignored";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);

    // Do not crash
    assertNotNull(vc);

    // Also make sure context isn't lost when hitting ignored lines, specifically:
    // Interface is still associated with bridge-domain, not interpreted as top-level
    assertThat(
        vc.getBridgeGroups().get("BG1").getBridgeDomains().get("BD1").getInterfaces(),
        contains("GigabitEthernet0/0/0/1.123"));
  }

  @Test
  void testHostNameDomain() {
    Configuration c = parseConfig("xr-hostname.domain");
    assertThat(c.getHumanName(), equalTo("xr-hostname.domain"));
  }

  @Test
  void testHsrpExtraction() {
    CiscoXrConfiguration config = parseVendorConfig("hsrp");
    assertThat(config.getHsrp(), notNullValue());
    Hsrp hsrp = config.getHsrp();
    assertThat(hsrp.getInterfaces(), hasKeys("Bundle-Ether30.37"));

    HsrpInterface iface = hsrp.getInterface("Bundle-Ether30.37");
    assertThat(iface, notNullValue());
    assertThat(iface.getAddressFamilies(), hasKeys(Type.IPV4));
    HsrpAddressFamily af = iface.getAddressFamily(Type.IPV4);
    assertThat(af, notNullValue());
    assertThat(af.getGroups(), hasKeys(37, 38));
    {
      HsrpGroup group = af.getGroup(37);
      assertThat(group, notNullValue());
      assertThat(group.getAddress(), equalTo(Ip.parse("10.0.30.37")));
      assertThat(group.getPreempt(), equalTo(true));
      assertThat(group.getPriority(), equalTo(137));
      assertThat(
          group.getInterfaceTracks(),
          hasKeys("Bundle-Ether10", "Bundle-Ether11", "Bundle-Ether12"));
      assertThat(
          group.getInterfaceTracks().get("Bundle-Ether10").getDecrementPriority(), nullValue());
      assertThat(
          group.getInterfaceTracks().get("Bundle-Ether11").getDecrementPriority(), equalTo(37));
      assertThat(
          group.getInterfaceTracks().get("Bundle-Ether12").getDecrementPriority(), nullValue());
    }
    {
      HsrpGroup group = af.getGroup(38);
      assertThat(group, notNullValue());
      assertThat(group.getAddress(), nullValue());
      assertThat(group.getPreempt(), nullValue());
      assertThat(group.getPriority(), nullValue());
      assertThat(group.getInterfaceTracks(), anEmptyMap());
    }
  }

  @Test
  void testHsrpConversion() {
    Configuration c = parseConfig("hsrp");
    assertThat(
        c,
        hasTrackingGroups(
            equalTo(
                ImmutableMap.of(
                    generatedVrrpOrHsrpTrackInterfaceDownName("Bundle-Ether10"),
                    interfaceInactive("Bundle-Ether10"),
                    generatedVrrpOrHsrpTrackInterfaceDownName("Bundle-Ether11"),
                    interfaceInactive("Bundle-Ether11")))));

    assertThat(
        c,
        hasInterface(
            "Bundle-Ether30.37",
            allOf(
                hasHsrpGroup(
                    37,
                    allOf(
                        hasIps(contains(Ip.parse("10.0.30.37"))),
                        hasPreempt(),
                        hasPriority(137),
                        hasSourceAddress(ConcreteInterfaceAddress.parse("10.0.30.1/24")),
                        hasTrackActions(
                            equalTo(
                                ImmutableMap.of(
                                    generatedVrrpOrHsrpTrackInterfaceDownName("Bundle-Ether10"),
                                    new DecrementPriority(
                                        CiscoXrConfiguration.DEFAULT_HSRP_PRIORITY_DECREMENT),
                                    generatedVrrpOrHsrpTrackInterfaceDownName("Bundle-Ether11"),
                                    new DecrementPriority(37)))))),
                hasHsrpGroup(
                    38,
                    allOf(
                        hasIps(empty()),
                        hasPreempt(false),
                        hasPriority(100),
                        hasSourceAddress(ConcreteInterfaceAddress.parse("10.0.30.1/24")))))));
  }

  @Test
  void testHumanName() {
    Configuration c = parseConfig("xr-humanname");
    assertThat(c.getHumanName(), equalTo("XR-humanname"));
  }

  @Test
  void testIgmpReferences() {
    String hostname = "xr-igmp-references";
    String filename = String.format("configs/%s", hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV4_ACCESS_LIST, "ipv4acl1", ROUTER_IGMP_ACCESS_GROUP));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl2", ROUTER_IGMP_EXPLICIT_TRACKING));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl3", ROUTER_IGMP_MAXIMUM_GROUPS_PER_INTERFACE));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV4_ACCESS_LIST, "ipv4acl4", ROUTER_IGMP_SSM_MAP_STATIC));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV4_ACCESS_LIST, "ipv4acl5", ROUTER_IGMP_ACCESS_GROUP));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl6", ROUTER_IGMP_EXPLICIT_TRACKING));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl7", ROUTER_IGMP_MAXIMUM_GROUPS_PER_INTERFACE));
  }

  @Test
  void testMldReferences() {
    String hostname = "xr-mld-references";
    String filename = String.format("configs/%s", hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV6_ACCESS_LIST, "ipv6acl1", ROUTER_MLD_ACCESS_GROUP));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV6_ACCESS_LIST, "ipv6acl2", ROUTER_MLD_EXPLICIT_TRACKING));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV6_ACCESS_LIST, "ipv6acl3", ROUTER_MLD_MAXIMUM_GROUPS_PER_INTERFACE));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV6_ACCESS_LIST, "ipv6acl4", ROUTER_MLD_SSM_MAP_STATIC));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV6_ACCESS_LIST, "ipv6acl5", ROUTER_MLD_ACCESS_GROUP));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV6_ACCESS_LIST, "ipv6acl6", ROUTER_MLD_EXPLICIT_TRACKING));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV6_ACCESS_LIST, "ipv6acl7", ROUTER_MLD_MAXIMUM_GROUPS_PER_INTERFACE));
  }

  @Test
  void testPimReferences() {
    String hostname = "xr-pim-references";
    String filename = String.format("configs/%s", hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // route-policy
    assertThat(
        ccae, hasReferencedStructure(filename, ROUTE_POLICY, "rp1", ROUTER_PIM_RPF_TOPOLOGY));

    // ipv4 acls
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV4_ACCESS_LIST, "ipv4acl1", ROUTER_PIM_ACCEPT_REGISTER));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl2", ROUTER_PIM_ALLOW_RP_GROUP_LIST));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl3", ROUTER_PIM_ALLOW_RP_RP_LIST));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl4", ROUTER_PIM_BSR_CANDIDATE_RP));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl5", ROUTER_PIM_MDT_NEIGHBOR_FILTER));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV4_ACCESS_LIST, "ipv4acl6", ROUTER_PIM_MOFRR_FLOW));
    assertThat(
        ccae, hasReferencedStructure(filename, IPV4_ACCESS_LIST, "ipv4acl7", ROUTER_PIM_MOFRR_RIB));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV4_ACCESS_LIST, "ipv4acl8", ROUTER_PIM_NEIGHBOR_FILTER));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV4_ACCESS_LIST, "ipv4acl9", ROUTER_PIM_RP_ADDRESS));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV4_ACCESS_LIST, "ipv4acl10", ROUTER_PIM_RP_STATIC_DENY));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl11", ROUTER_PIM_SG_EXPIRY_TIMER));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV4_ACCESS_LIST, "ipv4acl12", ROUTER_PIM_SPT_THRESHOLD));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl13", ROUTER_PIM_SSM_THRESHOLD_RANGE));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl14", ROUTER_PIM_AUTO_RP_CANDIDATE_RP_GROUP_LIST));

    // ipv6 acls
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV6_ACCESS_LIST, "ipv6acl1", ROUTER_PIM_ACCEPT_REGISTER));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV6_ACCESS_LIST, "ipv6acl2", ROUTER_PIM_ALLOW_RP_GROUP_LIST));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV6_ACCESS_LIST, "ipv6acl3", ROUTER_PIM_ALLOW_RP_RP_LIST));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV6_ACCESS_LIST, "ipv6acl4", ROUTER_PIM_BSR_CANDIDATE_RP));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV6_ACCESS_LIST, "ipv6acl5", ROUTER_PIM_MDT_NEIGHBOR_FILTER));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV6_ACCESS_LIST, "ipv6acl6", ROUTER_PIM_MOFRR_FLOW));
    assertThat(
        ccae, hasReferencedStructure(filename, IPV6_ACCESS_LIST, "ipv6acl7", ROUTER_PIM_MOFRR_RIB));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV6_ACCESS_LIST, "ipv6acl8", ROUTER_PIM_NEIGHBOR_FILTER));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV6_ACCESS_LIST, "ipv6acl9", ROUTER_PIM_RP_ADDRESS));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV6_ACCESS_LIST, "ipv6acl10", ROUTER_PIM_RP_STATIC_DENY));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV6_ACCESS_LIST, "ipv6acl11", ROUTER_PIM_SG_EXPIRY_TIMER));
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV6_ACCESS_LIST, "ipv6acl12", ROUTER_PIM_SPT_THRESHOLD));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV6_ACCESS_LIST, "ipv6acl13", ROUTER_PIM_SSM_THRESHOLD_RANGE));
  }

  @Test
  void testMsdpReferences() {
    String hostname = "xr-msdp-references";
    String filename = String.format("configs/%s", hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl1", ROUTER_MSDP_CACHE_SA_STATE_LIST));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl2", ROUTER_MSDP_CACHE_SA_STATE_RP_LIST));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl3", ROUTER_MSDP_SA_FILTER_IN_LIST));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl4", ROUTER_MSDP_SA_FILTER_IN_RP_LIST));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl5", ROUTER_MSDP_SA_FILTER_OUT_LIST));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl6", ROUTER_MSDP_SA_FILTER_OUT_RP_LIST));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl7", ROUTER_MSDP_SA_FILTER_IN_LIST));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl8", ROUTER_MSDP_SA_FILTER_IN_RP_LIST));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl9", ROUTER_MSDP_SA_FILTER_OUT_LIST));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, IPV4_ACCESS_LIST, "ipv4acl10", ROUTER_MSDP_SA_FILTER_OUT_RP_LIST));
  }

  @Test
  void testMulticastRoutingReferences() {
    String hostname = "xr-multicast-routing-references";
    String filename = String.format("configs/%s", hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // ipv4
    assertThat(
        ccae,
        hasReferencedStructure(
            filename,
            IPV4_ACCESS_LIST,
            "ipv4acl1",
            MULTICAST_ROUTING_CORE_TREE_PROTOCOL_RSVP_TE_GROUP_LIST));

    // ipv6
    assertThat(
        ccae,
        hasReferencedStructure(
            filename,
            IPV6_ACCESS_LIST,
            "ipv6acl1",
            MULTICAST_ROUTING_CORE_TREE_PROTOCOL_RSVP_TE_GROUP_LIST));
  }

  @Test
  void testFlowReferences() {
    String hostname = "xr-flow";
    String filename = String.format("configs/%s", hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(
        ccae,
        hasReferencedStructure(filename, FLOW_EXPORTER_MAP, "fem1", FLOW_MONITOR_MAP_EXPORTER));
    assertThat(
        ccae,
        hasReferencedStructure(filename, FLOW_EXPORTER_MAP, "fem2", FLOW_MONITOR_MAP_EXPORTER));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, FLOW_MONITOR_MAP, "fmm1", INTERFACE_FLOW_IPV4_MONITOR_EGRESS));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, FLOW_MONITOR_MAP, "fmm2", INTERFACE_FLOW_IPV4_MONITOR_INGRESS));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, FLOW_MONITOR_MAP, "fmm3", INTERFACE_FLOW_IPV6_MONITOR_EGRESS));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, FLOW_MONITOR_MAP, "fmm4", INTERFACE_FLOW_IPV6_MONITOR_INGRESS));
    assertThat(
        ccae,
        hasReferencedStructure(filename, SAMPLER_MAP, "sm1", INTERFACE_FLOW_IPV4_SAMPLER_EGRESS));
    assertThat(
        ccae,
        hasReferencedStructure(filename, SAMPLER_MAP, "sm2", INTERFACE_FLOW_IPV4_SAMPLER_INGRESS));
    assertThat(
        ccae,
        hasReferencedStructure(filename, SAMPLER_MAP, "sm3", INTERFACE_FLOW_IPV6_SAMPLER_EGRESS));
    assertThat(
        ccae,
        hasReferencedStructure(filename, SAMPLER_MAP, "sm4", INTERFACE_FLOW_IPV6_SAMPLER_INGRESS));
  }

  @Test
  void testMplsParsing() {
    String hostname = "xr-mpls";
    // Do not crash
    assertNotNull(parseVendorConfig(hostname));
  }

  @Test
  void testSnmpServerParsing() {
    String hostname = "xr-snmp-server";
    String filename = String.format("configs/%s", hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // ipv4
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV4_ACCESS_LIST, "ipv4acl1", SNMP_SERVER_COMMUNITY_ACL4));

    // ipv6
    assertThat(
        ccae,
        hasReferencedStructure(filename, IPV6_ACCESS_LIST, "ipv6acl1", SNMP_SERVER_COMMUNITY_ACL6));
  }

  @Test
  void testOspfParsing() {
    String hostname = "xr-ospf";
    // Do not crash
    assertNotNull(parseVendorConfig(hostname));
  }

  /** Test that the parser stays within a vrf context the entire time. */
  @Test
  void testOspfVrfGrammar() {
    String hostname = "xr-ospf-vrf-grammar";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);
    assertThat(
        vc.getVrfs().get("FOO").getOspfProcesses().get("1").getRouterId(),
        equalTo(Ip.parse("2.2.2.2")));
    assertThat(
        vc.getVrfs().get(DEFAULT_VRF_NAME).getOspfProcesses().get("1").getRouterId(),
        equalTo(Ip.parse("1.1.1.1")));
  }

  @Test
  void testTftpParsing() {
    String hostname = "xr-tftp";
    // Do not crash
    assertNotNull(parseVendorConfig(hostname));
  }

  @Test
  void testEthernetServicesDefinitions() {
    String hostname = "xr-ethernet-services";
    String filename = String.format("configs/%s", hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(ccae, hasDefinedStructure(filename, ETHERNET_SERVICES_ACCESS_LIST, "esacl1"));
  }

  @Test
  void testLogging() {
    String hostname = "xr-logging";
    // Do not crash
    assertNotNull(parseVendorConfig(hostname));
  }

  @Test
  void testDscpExtraction() {
    String hostname = "xr-dscp";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);
    String aclName = "ipv4dscpacl";

    assertThat(vc.getIpv4Acls(), hasKeys(aclName));

    Ipv4AccessList acl = vc.getIpv4Acls().get(aclName);
    Iterator<Ipv4AccessListLine> i = acl.getLines().values().iterator();
    acl.getLines()
        .forEach((seq, line) ->
            assertThat(
                line.getServiceSpecifier(),
                instanceOf(SimpleExtendedAccessListServiceSpecifier.class)));
    Ipv4AccessListLine line;
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.AF11.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.AF12.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.AF13.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.AF21.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.AF22.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.AF23.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.AF31.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.AF32.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.AF33.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.AF41.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.AF42.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.AF43.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.CS1.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.CS2.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.CS3.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.CS4.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.CS5.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.CS6.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.CS7.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.DEFAULT.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(DscpType.EF.number()));
    }
    {
      line = i.next();
      assertThat(
          ((SimpleExtendedAccessListServiceSpecifier) line.getServiceSpecifier()).getDscps(),
          contains(1));
    }
    assertFalse(i.hasNext());
  }

  @Test
  void testBgpRedistributionRoutePolicy() {
    /*
     * Config has static routes 1.2.3.4/32, 1.2.3.5/32, and 2.0.0.0/8. Static routes are
     * redistributed into BGP with a route-map that permits the first two (using keywords "done" and
     * "pass", respectively) and denies everything else.
     *
     * Should see BGP copies of the first two static routes in the BGP RIB as local routes.
     */
    String hostname = "bgp-redist-policy";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    batfish.computeDataPlane(batfish.getSnapshot());
    DataPlane dp = batfish.loadDataPlane(batfish.getSnapshot());
    Set<Bgpv4Route> bgpRibRoutes = dp.getBgpRoutes().get(hostname, Configuration.DEFAULT_VRF_NAME);
    Ip routerId = Ip.parse("1.1.1.1");
    Prefix permittedPrefix1 = Prefix.parse("1.2.3.4/32");
    Prefix permittedPrefix2 = Prefix.parse("1.2.3.5/32");
    Bgpv4Route expectedRoute1 =
        Bgpv4Route.builder()
            .setNetwork(permittedPrefix1)
            .setNonRouting(true)
            .setAdmin(20)
            .setLocalPreference(100)
            .setNextHop(NextHopDiscard.instance())
            .setOriginatorIp(routerId)
            .setOriginMechanism(OriginMechanism.REDISTRIBUTE)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setReceivedFrom(ReceivedFromSelf.instance()) // indicates local origination
            .setSrcProtocol(RoutingProtocol.STATIC)
            .setWeight(DEFAULT_LOCAL_BGP_WEIGHT)
            .build();
    Bgpv4Route expectedRoute2 = expectedRoute1.toBuilder().setNetwork(permittedPrefix2).build();
    assertThat(bgpRibRoutes, containsInAnyOrder(expectedRoute1, expectedRoute2));

    // Sanity check: Make sure main RIB has all 3 static routes and no BGP routes
    Set<AbstractRoute> mainRibRoutes =
        dp.getRibs().get(hostname, Configuration.DEFAULT_VRF_NAME).getRoutes();
    assertThat(mainRibRoutes, hasSize(3));
    assertThat(mainRibRoutes, everyItem(instanceOf(StaticRoute.class)));
  }

  @Test
  void testAggregateAddressExtraction() {
    String hostname = "xr-aggregate-address";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);
    Map<Prefix, BgpAggregateIpv4Network> aggs =
        vc.getDefaultVrf().getBgpProcess().getAggregateNetworks();
    assertThat(aggs, aMapWithSize(7));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("1.1.0.0/16")),
            equalTo(new BgpAggregateIpv4Network(false, Prefix.parse("1.1.0.0/16"), null, false))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("1.2.0.0/16")),
            equalTo(
                new BgpAggregateIpv4Network(false, Prefix.parse("1.2.0.0/16"), "gen1", false))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("2.1.0.0/16")),
            equalTo(new BgpAggregateIpv4Network(false, Prefix.parse("2.1.0.0/16"), null, true))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("2.2.0.0/16")),
            equalTo(new BgpAggregateIpv4Network(false, Prefix.parse("2.2.0.0/16"), "gen2", true))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("3.1.0.0/16")),
            equalTo(new BgpAggregateIpv4Network(true, Prefix.parse("3.1.0.0/16"), null, false))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("3.2.0.0/16")),
            equalTo(new BgpAggregateIpv4Network(true, Prefix.parse("3.2.0.0/16"), "gen3", false))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("4.0.0.0/16")),
            equalTo(
                new BgpAggregateIpv4Network(
                    false, Prefix.parse("4.0.0.0/16"), "undefined", false))));
  }

  @Test
  void testNoAggregateAddressExtraction() {
    String hostname = "xr-no-aggregate-address";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);
    Map<Prefix, BgpAggregateIpv4Network> aggs =
        vc.getDefaultVrf().getBgpProcess().getAggregateNetworks();
    assertThat(aggs, aMapWithSize(1));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("10.5.0.0/16")),
            equalTo(new BgpAggregateIpv4Network(false, Prefix.parse("10.5.0.0/16"), null, false))));
  }

  @Test
  void testNoAggregateAddressExtractionWarning() {
    String hostname = "xr-no-aggregate-address";
    Batfish batfish = getBatfishForConfigurationNames(hostname);

    Warnings warnings =
        getOnlyElement(
            batfish
                .loadParseVendorConfigurationAnswerElement(batfish.getSnapshot())
                .getWarnings()
                .values());
    assertThat(
        warnings,
        hasParseWarnings(
            contains(
                allOf(
                    hasComment("Ignoring reference to non-existent aggregate-address."),
                    hasText("no aggregate-address 10.123.0.0/16")))));
  }

  @Test
  void testAggregateAddressConversion() {
    String hostname = "xr-aggregate-address";
    Configuration c = parseConfig(hostname);

    Map<Prefix, BgpAggregate> aggs = c.getDefaultVrf().getBgpProcess().getAggregates();
    assertThat(aggs, aMapWithSize(7));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("1.1.0.0/16")),
            equalTo(BgpAggregate.of(Prefix.parse("1.1.0.0/16"), null, null, null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("1.2.0.0/16")),
            equalTo(BgpAggregate.of(Prefix.parse("1.2.0.0/16"), null, "gen1", null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("2.1.0.0/16")),
            equalTo(
                BgpAggregate.of(
                    Prefix.parse("2.1.0.0/16"),
                    SUMMARY_ONLY_SUPPRESSION_POLICY_NAME,
                    null,
                    null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("2.2.0.0/16")),
            equalTo(
                BgpAggregate.of(
                    Prefix.parse("2.2.0.0/16"),
                    SUMMARY_ONLY_SUPPRESSION_POLICY_NAME,
                    "gen2",
                    null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("3.1.0.0/16")),
            equalTo(
                BgpAggregate.of(
                    Prefix.parse("3.1.0.0/16"),
                    null,
                    // TODO: should be generated policy when inheritance is implemented
                    null,
                    null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("3.2.0.0/16")),
            equalTo(
                BgpAggregate.of(
                    Prefix.parse("3.2.0.0/16"),
                    null,
                    // TODO: should be generated policy when inheritance is implemented
                    "gen3",
                    null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("4.0.0.0/16")),
            equalTo(
                BgpAggregate.of(
                    Prefix.parse("4.0.0.0/16"),
                    null,
                    // undefined -> null for best effort on invalid config
                    null,
                    null))));
  }

  @Test
  void testBgpAggregateWithLocalSuppressedRoutes() {
    /*
     * Config has static routes:
     * - 1.1.1.0/24
     * - 2.2.2.0/24
     * - 3.0.0.0/8
     * - 4.4.4.0/24
     * - 5.5.0.0/16
     *
     * BGP is configured to unconditionally redistribute static routes,
     * and has aggregates:
     * 1.1.0.0/16 (not summary-only)
     * 2.2.0.0/16 (summary-only)
     * 3.0.0.0/16 (summary-only)
     * 4.4.0.0/16 (summary-only)
     * 4.4.4.0/31 (summary-only)
     * 5.5.0.0/16 (summary-only)
     *
     * In the BGP RIB, we should see:
     * - all local routes
     * - the 3 aggregate routes with more specific local routes:
     *   - 1.1.0/0/16
     *   - 2.2.0.0/16
     *   - 4.4.0.0/16
     *
     * In the main RIB, we should see the static routes and the 3 aggregates activated in the BGP RIB.
     */
    String hostname = "bgp-aggregate";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    batfish.computeDataPlane(batfish.getSnapshot());
    DataPlane dp = batfish.loadDataPlane(batfish.getSnapshot());
    // TODO: change to local bgp cost once supported
    int aggAdmin =
        batfish
            .loadConfigurations(batfish.getSnapshot())
            .get(hostname)
            .getDefaultVrf()
            .getBgpProcess()
            .getAdminCost(RoutingProtocol.IBGP);
    Set<Bgpv4Route> bgpRibRoutes = dp.getBgpRoutes().get(hostname, Configuration.DEFAULT_VRF_NAME);
    Ip routerId = Ip.parse("1.1.1.1");
    Prefix staticPrefix1 = Prefix.parse("1.1.1.0/24");
    Prefix staticPrefix2 = Prefix.parse("2.2.2.0/24");
    Prefix staticPrefix3 = Prefix.parse("3.0.0.0/8");
    Prefix staticPrefix4 = Prefix.parse("4.4.4.0/24");
    Prefix staticPrefix5 = Prefix.parse("5.5.0.0/16");
    Prefix aggPrefix1 = Prefix.parse("1.1.0.0/16");
    Prefix aggPrefix2 = Prefix.parse("2.2.0.0/16");
    Prefix aggPrefix4General = Prefix.parse("4.4.0.0/16");
    Bgpv4Route localRoute1 =
        Bgpv4Route.builder()
            .setNetwork(staticPrefix1)
            .setNonRouting(true)
            .setAdmin(20)
            .setLocalPreference(100)
            .setNextHop(NextHopDiscard.instance())
            .setOriginatorIp(routerId)
            .setOriginMechanism(OriginMechanism.REDISTRIBUTE)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setReceivedFrom(ReceivedFromSelf.instance()) // indicates local origination
            .setSrcProtocol(RoutingProtocol.STATIC)
            .setWeight(DEFAULT_LOCAL_BGP_WEIGHT)
            .build();
    Bgpv4Route localRoute2 = localRoute1.toBuilder().setNetwork(staticPrefix2).build();
    Bgpv4Route localRoute3 = localRoute1.toBuilder().setNetwork(staticPrefix3).build();
    Bgpv4Route localRoute4 = localRoute1.toBuilder().setNetwork(staticPrefix4).build();
    Bgpv4Route localRoute5 = localRoute1.toBuilder().setNetwork(staticPrefix5).build();
    Bgpv4Route aggRoute1 =
        Bgpv4Route.builder()
            .setNetwork(aggPrefix1)
            .setAdmin(aggAdmin)
            .setLocalPreference(100)
            .setNextHop(NextHopDiscard.instance())
            .setOriginatorIp(routerId)
            .setOriginMechanism(OriginMechanism.GENERATED)
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.AGGREGATE)
            .setReceivedFrom(ReceivedFromSelf.instance()) // indicates local origination
            .setSrcProtocol(RoutingProtocol.AGGREGATE)
            .setWeight(BgpRoute.DEFAULT_LOCAL_WEIGHT)
            .build();
    Bgpv4Route aggRoute2 = aggRoute1.toBuilder().setNetwork(aggPrefix2).build();
    Bgpv4Route aggRoute4General = aggRoute1.toBuilder().setNetwork(aggPrefix4General).build();
    assertThat(
        bgpRibRoutes,
        containsInAnyOrder(
            localRoute1,
            localRoute2,
            localRoute3,
            localRoute4,
            localRoute5,
            aggRoute1,
            aggRoute2,
            aggRoute4General));

    Set<AbstractRoute> mainRibRoutes =
        dp.getRibs().get(hostname, Configuration.DEFAULT_VRF_NAME).getRoutes();
    assertThat(mainRibRoutes, hasItem(hasPrefix(aggPrefix1)));
    assertThat(mainRibRoutes, hasItem(hasPrefix(aggPrefix2)));
    assertThat(mainRibRoutes, hasItem(hasPrefix(aggPrefix4General)));
  }

  @Test
  void testBgpAggregateWithLearnedSuppressedRoutes() throws IOException {
    /*
     * Snapshot contains c1, c2, and c3. c1 redistributes static routes 1.1.1.0/16 and 2.2.2.0/16
     * into BGP and advertises them to c2. c2 has aggregates 1.1.0.0/16 (not summary-only) and
     * 2.2.0.0/16 (summary-only). c2 advertises both aggregates and 1.1.1.0/16 to c3 (not
     * 2.2.2.0/16, which is suppressed by the summary-only aggregate).
     *
     * c1 should also receive c2's aggregate routes. Worth checking in addition to c3's routes
     * because the c1-c2 peering is IBGP, whereas the c2-c3 peering is EBGP.
     */
    String snapshotName = "bgp-agg-learned-contributors";
    String c1 = "c1";
    String c2 = "c2";
    String c3 = "c3";
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(
                    SNAPSHOTS_PREFIX + snapshotName, ImmutableList.of(c1, c2, c3))
                .build(),
            _folder);
    batfish.computeDataPlane(batfish.getSnapshot());
    DataPlane dp = batfish.loadDataPlane(batfish.getSnapshot());
    // TODO: change to local bgp cost once supported
    int aggAdmin =
        batfish
            .loadConfigurations(batfish.getSnapshot())
            .get(c1)
            .getDefaultVrf()
            .getBgpProcess()
            .getAdminCost(RoutingProtocol.IBGP);

    Prefix learnedPrefix1 = Prefix.parse("1.1.1.0/24");
    Prefix learnedPrefix2 = Prefix.parse("2.2.2.0/24");
    Prefix aggPrefix1 = Prefix.parse("1.1.0.0/16");
    Prefix aggPrefix2 = Prefix.parse("2.2.0.0/16");
    {
      // Check c2 routes.
      Set<Bgpv4Route> bgpRibRoutes = dp.getBgpRoutes().get(c2, Configuration.DEFAULT_VRF_NAME);
      Bgpv4Route aggRoute1 =
          Bgpv4Route.builder()
              .setNetwork(aggPrefix1)
              .setAdmin(aggAdmin)
              .setLocalPreference(100)
              .setNextHop(NextHopDiscard.instance())
              .setOriginatorIp(Ip.parse("2.2.2.2"))
              .setOriginMechanism(OriginMechanism.GENERATED)
              .setOriginType(OriginType.IGP)
              .setProtocol(RoutingProtocol.AGGREGATE)
              .setReceivedFrom(ReceivedFromSelf.instance()) // indicates local origination
              .setSrcProtocol(RoutingProtocol.AGGREGATE)
              .setWeight(BgpRoute.DEFAULT_LOCAL_WEIGHT)
              .build();
      Bgpv4Route aggRoute2 = aggRoute1.toBuilder().setNetwork(aggPrefix2).build();
      assertThat(
          bgpRibRoutes,
          containsInAnyOrder(
              hasPrefix(learnedPrefix1),
              // TODO Once we mark routes as suppressed, assert this one is suppressed
              hasPrefix(learnedPrefix2),
              equalTo(aggRoute1),
              equalTo(aggRoute2)));
      Set<AbstractRoute> mainRibRoutes =
          dp.getRibs().get(c2, Configuration.DEFAULT_VRF_NAME).getRoutes();
      assertThat(mainRibRoutes, hasItem(hasPrefix(learnedPrefix1)));
      // Suppressed routes still go in the main RIB and are used for forwarding
      assertThat(mainRibRoutes, hasItem(hasPrefix(learnedPrefix2)));
      assertThat(mainRibRoutes, hasItem(hasPrefix(aggPrefix1)));
      assertThat(mainRibRoutes, hasItem(hasPrefix(aggPrefix2)));
    }
    {
      // Check c1 routes. (Has both learned routes because it originates them itself.)
      Set<Bgpv4Route> bgpRibRoutes = dp.getBgpRoutes().get(c1, Configuration.DEFAULT_VRF_NAME);
      assertThat(
          bgpRibRoutes,
          containsInAnyOrder(
              hasPrefix(learnedPrefix1),
              hasPrefix(learnedPrefix2),
              hasPrefix(aggPrefix1),
              hasPrefix(aggPrefix2)));
    }
    {
      // Check c3 routes.
      Set<Bgpv4Route> bgpRibRoutes = dp.getBgpRoutes().get(c3, Configuration.DEFAULT_VRF_NAME);
      assertThat(
          bgpRibRoutes,
          containsInAnyOrder(
              hasPrefix(learnedPrefix1), hasPrefix(aggPrefix1), hasPrefix(aggPrefix2)));
    }
  }

  @Test
  void testBgpDefaultImportExport() {
    // BGP peers with no import/export filters defined deny all routes in XR
    String hostname = "bgp-default-import-export";
    Configuration c = parseConfig(hostname);
    Map<Ip, BgpActivePeerConfig> peers = c.getDefaultVrf().getBgpProcess().getActiveNeighbors();
    Bgpv4Route route = Bgpv4Route.testBuilder().setNetwork(Prefix.parse("1.1.1.0/24")).build();

    // EBGP peers with unconfigured or undefined import/export policies should deny all routes
    for (Ip ebgpPeerIp : ImmutableList.of(Ip.parse("10.1.0.2"), Ip.parse("10.1.0.3"))) {
      BgpActivePeerConfig ebgpPeer = peers.get(ebgpPeerIp);
      RoutingPolicy importPolicy =
          c.getRoutingPolicies().get(ebgpPeer.getIpv4UnicastAddressFamily().getImportPolicy());
      RoutingPolicy exportPolicy =
          c.getRoutingPolicies().get(ebgpPeer.getIpv4UnicastAddressFamily().getExportPolicy());
      assertFalse(importPolicy.process(route, Bgpv4Route.testBuilder(), Direction.IN));
      assertFalse(exportPolicy.process(route, Bgpv4Route.testBuilder(), Direction.OUT));
    }

    // IBGP peers with unconfigured or undefined import/export policies should permit all BGP routes
    for (Ip ibgpPeerIp : ImmutableList.of(Ip.parse("10.1.0.4"), Ip.parse("10.1.0.5"))) {
      BgpActivePeerConfig ibgpPeer = peers.get(ibgpPeerIp);
      RoutingPolicy exportPolicy =
          c.getRoutingPolicies().get(ibgpPeer.getIpv4UnicastAddressFamily().getExportPolicy());
      // Currently, there is no import policy in this case because import is completely unrestricted
      assertNull(ibgpPeer.getIpv4UnicastAddressFamily().getImportPolicy());
      assertTrue(exportPolicy.process(route, Bgpv4Route.testBuilder(), Direction.OUT));
    }
  }

  @Test
  void testConflictPolicyHighestIpParsing() {
    String hostname = "xr-conflict-policy-highest-ip";
    // Do not crash
    assertNotNull(parseVendorConfig(hostname));
  }

  @Test
  void testConflictPolicyLongestPrefixParsing() {
    String hostname = "xr-conflict-policy-longest-prefix";
    // Do not crash
    assertNotNull(parseVendorConfig(hostname));
  }

  @Test
  void testConflictPolicyStaticParsing() {
    String hostname = "xr-conflict-policy-static";
    // Do not crash
    assertNotNull(parseVendorConfig(hostname));
  }

  @Test
  void testAsPathSetExtraction() {
    String hostname = "xr-as-path-set";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);

    assertThat(vc.getAsPathSets(), hasKeys("mixed"));
    assertThat(
        vc.getAsPathSets().get("mixed").getElements(),
        equalTo(
            ImmutableList.of(
                new DfaRegexAsPathSetElem("^1_"),
                new IosRegexAsPathSetElem("^2_"),
                new LengthAsPathSetElem(EQ, 1, false),
                new LengthAsPathSetElem(EQ, 2, true),
                new LengthAsPathSetElem(GE, 3, false),
                new LengthAsPathSetElem(GE, 4, true),
                new LengthAsPathSetElem(EQ, 5, false),
                new LengthAsPathSetElem(EQ, 6, true),
                new LengthAsPathSetElem(LE, 7, false),
                new LengthAsPathSetElem(LE, 8, true),
                new NeighborIsAsPathSetElem(false, Range.singleton(65537L), Range.closed(2L, 3L)),
                new NeighborIsAsPathSetElem(true, Range.singleton(4L), Range.closed(5L, 6L)),
                new OriginatesFromAsPathSetElem(false, Range.singleton(1L), Range.closed(2L, 3L)),
                new OriginatesFromAsPathSetElem(true, Range.singleton(4L), Range.closed(5L, 6L)),
                new PassesThroughAsPathSetElem(false, Range.singleton(1L), Range.closed(2L, 3L)),
                new PassesThroughAsPathSetElem(true, Range.singleton(4L), Range.closed(5L, 6L)),
                new UniqueLengthAsPathSetElem(EQ, 1, false),
                new UniqueLengthAsPathSetElem(EQ, 2, true),
                new UniqueLengthAsPathSetElem(GE, 3, false),
                new UniqueLengthAsPathSetElem(GE, 4, true),
                new UniqueLengthAsPathSetElem(EQ, 5, false),
                new UniqueLengthAsPathSetElem(EQ, 6, true),
                new UniqueLengthAsPathSetElem(LE, 7, false),
                new UniqueLengthAsPathSetElem(LE, 8, true))));
  }

  @Test
  void testAsPathSetConversion() {
    String hostname = "xr-as-path-set";
    // Do not crash
    assertNotNull(parseConfig(hostname));
  }

  @Test
  void testAsPathBooleanExtraction() {
    String hostname = "xr-as-path-boolean";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);

    assertThat(
        vc.getRoutePolicies(),
        hasKeys(
            "rp1",
            "rp-neighbor-is",
            "rp-originates-from",
            "rp-passes-through",
            "rp-length",
            "rp-unique-length",
            "rp-is-local"));

    RoutePolicy rp = vc.getRoutePolicies().get("rp1");
    Iterator<RoutePolicyStatement> i = rp.getStatements().iterator();
    {
      RoutePolicyBoolean guard = asPathBooleanExtractionTestHelper(i.next());
      assertThat(guard, instanceOf(RoutePolicyBooleanAsPathIn.class));
      AsPathSetExpr expr = ((RoutePolicyBooleanAsPathIn) guard).getAsPathSetExpr();
      assertThat(expr, instanceOf(InlineAsPathSet.class));
      assertThat(
          ((InlineAsPathSet) expr).getAsPathSet().getElements(),
          equalTo(
              ImmutableList.of(
                  new DfaRegexAsPathSetElem("^1_"),
                  new IosRegexAsPathSetElem("^2_"),
                  new LengthAsPathSetElem(EQ, 1, false),
                  new LengthAsPathSetElem(GE, 2, true),
                  new NeighborIsAsPathSetElem(true, Range.singleton(65537L), Range.closed(2L, 3L)),
                  new OriginatesFromAsPathSetElem(false, Range.singleton(4L), Range.closed(5L, 6L)),
                  new PassesThroughAsPathSetElem(false, Range.singleton(7L), Range.closed(8L, 9L)),
                  new UniqueLengthAsPathSetElem(EQ, 1, false),
                  new UniqueLengthAsPathSetElem(EQ, 2, true))));
    }
    {
      RoutePolicyBoolean guard = asPathBooleanExtractionTestHelper(i.next());
      assertThat(guard, instanceOf(RoutePolicyBooleanAsPathIn.class));
      AsPathSetExpr expr = ((RoutePolicyBooleanAsPathIn) guard).getAsPathSetExpr();
      assertThat(expr, instanceOf(InlineAsPathSet.class));
      Iterator<AsPathSetElem> ei = ((InlineAsPathSet) expr).getAsPathSet().getElements().iterator();
      // TODO: record expressions using parameters
      assertFalse(ei.hasNext());
    }
    {
      RoutePolicyBoolean guard = asPathBooleanExtractionTestHelper(i.next());
      assertThat(guard, instanceOf(RoutePolicyBooleanAsPathIn.class));
      AsPathSetExpr expr = ((RoutePolicyBooleanAsPathIn) guard).getAsPathSetExpr();
      assertThat(expr, equalTo(new AsPathSetReference("set1")));
    }
    {
      RoutePolicyBoolean guard = asPathBooleanExtractionTestHelper(i.next());
      assertThat(guard, instanceOf(RoutePolicyBooleanAsPathIn.class));
      AsPathSetExpr expr = ((RoutePolicyBooleanAsPathIn) guard).getAsPathSetExpr();
      assertThat(expr, equalTo(new AsPathSetVariable("$setname")));
    }
    {
      RoutePolicyBoolean guard = asPathBooleanExtractionTestHelper(i.next());
      assertThat(guard, equalTo(RoutePolicyBooleanAsPathIsLocal.instance()));
    }
    {
      RoutePolicyBoolean guard = asPathBooleanExtractionTestHelper(i.next());
      assertThat(guard, equalTo(new RoutePolicyBooleanAsPathLength(EQ, 1, false)));
    }
    {
      RoutePolicyBoolean guard = asPathBooleanExtractionTestHelper(i.next());
      // TODO: record length with var
      assertThat(guard, equalTo(UnimplementedBoolean.instance()));
    }
    {
      RoutePolicyBoolean guard = asPathBooleanExtractionTestHelper(i.next());
      assertThat(
          guard,
          equalTo(
              new RoutePolicyBooleanAsPathNeighborIs(
                  false, Range.singleton(1L), Range.closed(2L, 3L))));
    }
    {
      RoutePolicyBoolean guard = asPathBooleanExtractionTestHelper(i.next());
      // TODO: record boolean neighbor-is with var
      assertThat(guard, equalTo(UnimplementedBoolean.instance()));
    }
    {
      RoutePolicyBoolean guard = asPathBooleanExtractionTestHelper(i.next());
      assertThat(
          guard,
          equalTo(
              new RoutePolicyBooleanAsPathOriginatesFrom(
                  true, Range.singleton(1L), Range.closed(2L, 3L))));
    }
    {
      RoutePolicyBoolean guard = asPathBooleanExtractionTestHelper(i.next());
      // TODO: record boolean originates-from with var
      assertThat(guard, equalTo(UnimplementedBoolean.instance()));
    }
    {
      RoutePolicyBoolean guard = asPathBooleanExtractionTestHelper(i.next());
      assertThat(
          guard,
          equalTo(
              new RoutePolicyBooleanAsPathPassesThrough(
                  true, Range.singleton(1L), Range.closed(2L, 3L))));
    }
    {
      RoutePolicyBoolean guard = asPathBooleanExtractionTestHelper(i.next());
      // TODO: record boolean passes-through with var
      assertThat(guard, equalTo(UnimplementedBoolean.instance()));
    }
    {
      RoutePolicyBoolean guard = asPathBooleanExtractionTestHelper(i.next());
      assertThat(guard, equalTo(new RoutePolicyBooleanAsPathUniqueLength(EQ, 1, true)));
    }
    {
      RoutePolicyBoolean guard = asPathBooleanExtractionTestHelper(i.next());
      // TODO: record unique-length with var
      assertThat(guard, equalTo(UnimplementedBoolean.instance()));
    }
    assertFalse(i.hasNext());
  }

  private static RoutePolicyBoolean asPathBooleanExtractionTestHelper(
      RoutePolicyStatement statement) {
    assertThat(statement, instanceOf(RoutePolicyIfStatement.class));
    RoutePolicyIfStatement ifStatement = (RoutePolicyIfStatement) statement;
    RoutePolicyBoolean guard = ifStatement.getGuard();
    assertNotNull(guard);
    return guard;
  }

  @Test
  void testAsPathBooleanConversion() {
    String hostname = "xr-as-path-boolean";
    Configuration c = parseConfig(hostname);

    Builder rb = Bgpv4Route.testBuilder().setNetwork(Prefix.ZERO);
    assertThat(
        c.getRoutingPolicies().keySet().stream()
            .filter(rpName -> !isGenerated(rpName))
            .collect(ImmutableList.toImmutableList()),
        containsInAnyOrder(
            "rp1",
            "rp-neighbor-is",
            "rp-originates-from",
            "rp-passes-through",
            "rp-length",
            "rp-unique-length",
            "rp-is-local"));
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("rp-neighbor-is");
      // as-path neighbor-is
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 4L)).build());
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 3L, 3L, 4L)).build());
      assertRoutingPolicyDeniesRoute(rp, rb.setAsPath(ofSingletonAsSets(5L, 1L, 2L, 4L)).build());
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 4L, 5L)).build());
      // as-path neighbor-is exact
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(6L, 7L, 8L)).build());
      assertRoutingPolicyDeniesRoute(rp, rb.setAsPath(ofSingletonAsSets(6L, 7L, 7L, 8L)).build());
      assertRoutingPolicyDeniesRoute(rp, rb.setAsPath(ofSingletonAsSets(5L, 6L, 7L, 8L)).build());
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(6L, 7L, 8L, 5L)).build());
      // as-path in (neighbor-is)
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(11L, 22L, 44L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(11L, 33L, 33L, 44L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(5L, 11L, 22L, 44L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(11L, 22L, 44L, 5L)).build());
      // as-path in (neighbor-is exact)
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(66L, 77L, 88L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(66L, 77L, 77L, 88L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(5L, 66L, 77L, 88L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(66L, 77L, 88L, 5L)).build());
      // as-path in <as-path-set-name>
      //   neighbor-is
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(111L, 222L, 444L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(111L, 333L, 333L, 444L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(5L, 111L, 222L, 444L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(111L, 222L, 444L, 5L)).build());
      //   neighbor-is exact
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(666L, 777L, 888L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(666L, 777L, 777L, 888L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(5L, 666L, 777L, 888L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(666L, 777L, 888L, 5L)).build());
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("rp-originates-from");
      // as-path originates-from
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 4L)).build());
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 3L, 3L, 4L)).build());
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(5L, 1L, 2L, 4L)).build());
      assertRoutingPolicyDeniesRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 4L, 5L)).build());
      // as-path originates-from exact
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(6L, 7L, 8L)).build());
      assertRoutingPolicyDeniesRoute(rp, rb.setAsPath(ofSingletonAsSets(6L, 7L, 7L, 8L)).build());
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(5L, 6L, 7L, 8L)).build());
      assertRoutingPolicyDeniesRoute(rp, rb.setAsPath(ofSingletonAsSets(6L, 7L, 8L, 5L)).build());
      // as-path in (originates-from)
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(11L, 22L, 44L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(11L, 33L, 33L, 44L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(5L, 11L, 22L, 44L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(11L, 22L, 44L, 5L)).build());
      // as-path in (originates-from exact)
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(66L, 77L, 88L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(66L, 77L, 77L, 88L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(5L, 66L, 77L, 88L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(66L, 77L, 88L, 5L)).build());
      // as-path in <as-path-set-name>
      //   originates-from
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(111L, 222L, 444L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(111L, 333L, 333L, 444L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(5L, 111L, 222L, 444L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(111L, 222L, 444L, 5L)).build());
      //   originates-from exact
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(666L, 777L, 888L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(666L, 777L, 777L, 888L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(5L, 666L, 777L, 888L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(666L, 777L, 888L, 5L)).build());
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("rp-passes-through");
      // as-path passes-through
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 4L)).build());
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 3L, 3L, 4L)).build());
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(5L, 1L, 2L, 4L)).build());
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 4L, 5L)).build());
      assertRoutingPolicyDeniesRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 5L, 4L)).build());
      // as-path passes-through exact
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(6L, 7L, 8L)).build());
      assertRoutingPolicyDeniesRoute(rp, rb.setAsPath(ofSingletonAsSets(6L, 7L, 7L, 8L)).build());
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(5L, 6L, 7L, 8L)).build());
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(6L, 7L, 8L, 5L)).build());
      // as-path in (passes-through)
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(11L, 22L, 44L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(11L, 33L, 33L, 44L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(5L, 11L, 22L, 44L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(11L, 22L, 44L, 5L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(11L, 22L, 5L, 44L)).build());
      // as-path in (passes-through exact)
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(66L, 77L, 88L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(66L, 77L, 77L, 88L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(5L, 66L, 77L, 88L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(66L, 77L, 88L, 5L)).build());
      // as-path in <as-path-set-name>
      //   passes-through
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(111L, 222L, 444L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(111L, 333L, 333L, 444L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(5L, 111L, 222L, 444L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(111L, 222L, 444L, 5L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(111L, 222L, 5L, 444L)).build());
      //   passes-through exact
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(666L, 777L, 888L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(666L, 777L, 777L, 888L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(5L, 666L, 777L, 888L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(666L, 777L, 888L, 5L)).build());
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("rp-length");
      // length 2
      assertRoutingPolicyDeniesRoute(rp, rb.setAsPath(ofSingletonAsSets(1L)).build());
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 1L)).build());
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 2L)).build());
      assertRoutingPolicyDeniesRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 2L)).build());
      assertRoutingPolicyDeniesRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L)).build());
      // in (length 5)
      assertRoutingPolicyDeniesRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 4L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 5L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 5L, 5L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 5L, 6L)).build());
      // as-path in <as-path-set-name): length 8
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 5L, 6L, 7L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 5L, 6L, 7L, 7L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 8L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L)).build());
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("rp-unique-length");
      // unique-length 2
      assertRoutingPolicyDeniesRoute(rp, rb.setAsPath(ofSingletonAsSets(1L)).build());
      assertRoutingPolicyDeniesRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 1L)).build());
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 2L)).build());
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 2L)).build());
      assertRoutingPolicyDeniesRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L)).build());
      // in (unique-length 5)
      assertRoutingPolicyDeniesRoute(rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 4L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 5L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 5L, 5L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 5L, 6L)).build());
      // as-path in <as-path-set-name): unique-length 8
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 5L, 6L, 7L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 5L, 6L, 7L, 7L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L)).build());
      assertRoutingPolicyPermitsRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 8L)).build());
      assertRoutingPolicyDeniesRoute(
          rp, rb.setAsPath(ofSingletonAsSets(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L)).build());
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("rp-is-local");
      assertRoutingPolicyPermitsRoute(rp, rb.setAsPath(AsPath.empty()).build());
      assertRoutingPolicyDeniesRoute(rp, rb.setAsPath(ofSingletonAsSets(1L)).build());
    }
  }

  @Test
  void testResolutionPolicyFiltering() throws IOException {
    String hostname = "resolution_policy";
    Configuration c = parseConfig(hostname);
    assertThat(c.getRoutingPolicies(), hasKey(RESOLUTION_POLICY_NAME));
    assertThat(c.getDefaultVrf().getResolutionPolicy(), equalTo(RESOLUTION_POLICY_NAME));
    RoutingPolicy r = c.getRoutingPolicies().get(RESOLUTION_POLICY_NAME);

    // Policy should accept non-default routes
    assertTrue(
        r.processReadOnly(
            StaticRoute.testBuilder()
                .setNetwork(Prefix.create(Ip.parse("10.10.10.10"), 24))
                .build()));

    // Policy should not accept default routes
    assertFalse(r.processReadOnly(StaticRoute.testBuilder().setNetwork(Prefix.ZERO).build()));
  }

  @Test
  void testResolutionPolicyRibRoutes() throws IOException {
    String hostname = "resolution_policy";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    batfish.loadConfigurations(batfish.getSnapshot());
    batfish.computeDataPlane(batfish.getSnapshot());
    DataPlane dp = batfish.loadDataPlane(batfish.getSnapshot());
    Set<AbstractRoute> routes = dp.getRibs().get(hostname, "default").getRoutes();

    // Rib should have the static route whose NHI is determined from a non-default route
    assertThat(
        routes,
        hasItem(
            allOf(hasPrefix(Prefix.parse("10.101.1.1/32")), hasNextHopIp(Ip.parse("10.0.1.100")))));

    // Rib should NOT have the static route whose NHI is determined from the default route
    // and the default route should exist
    assertThat(routes, hasItem(hasPrefix(Prefix.ZERO)));
    assertThat(routes, not(hasItem(hasPrefix(Prefix.parse("10.103.3.1/32")))));
  }

  @Test
  void testOspfNetworkType() {
    String hostname = "ospf-network-type";
    CiscoXrConfiguration c = parseVendorConfig(hostname);
    OspfProcess ospfProcess = c.getDefaultVrf().getOspfProcesses().get("65100");
    Map<Long, OspfArea> areas = ospfProcess.getAreas();
    assertThat(areas, hasKeys(0L));
    Map<String, OspfInterfaceSettings> area0Settings = areas.get(0L).getInterfaceSettings();

    assertThat(
        area0Settings.keySet(),
        containsInAnyOrder(
            "GigabitEthernet0/0/0/1",
            "GigabitEthernet0/0/0/2",
            "GigabitEthernet0/0/0/3",
            "GigabitEthernet0/0/0/4",
            "GigabitEthernet0/0/0/5"));

    // Configured in OSPF router
    assertThat(
        area0Settings.get("GigabitEthernet0/0/0/1").getOspfSettings().getNetworkType(),
        equalTo(org.batfish.representation.cisco_xr.OspfNetworkType.POINT_TO_POINT));
    assertThat(
        area0Settings.get("GigabitEthernet0/0/0/2").getOspfSettings().getNetworkType(),
        equalTo(org.batfish.representation.cisco_xr.OspfNetworkType.BROADCAST));
    assertThat(
        area0Settings.get("GigabitEthernet0/0/0/3").getOspfSettings().getNetworkType(),
        equalTo(org.batfish.representation.cisco_xr.OspfNetworkType.NON_BROADCAST));
    assertThat(
        area0Settings.get("GigabitEthernet0/0/0/4").getOspfSettings().getNetworkType(),
        equalTo(org.batfish.representation.cisco_xr.OspfNetworkType.POINT_TO_MULTIPOINT));
    assertThat(
        area0Settings.get("GigabitEthernet0/0/0/5").getOspfSettings().getNetworkType(),
        equalTo(OspfNetworkType.POINT_TO_MULTIPOINT_NON_BROADCAST));
  }

  @Test
  void testOspfNetworkTypeOverrideExtraction() {
    String hostname = "ospf-network-type-override";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);
    OspfProcess ospfProcess = vc.getDefaultVrf().getOspfProcesses().get("65100");

    Map<String, OspfInterfaceSettings> area0Settings =
        ospfProcess.getAreas().get(0L).getInterfaceSettings();
    assertThat(
        area0Settings.keySet(),
        containsInAnyOrder("GigabitEthernet0/0/0/1", "GigabitEthernet0/0/0/2"));

    // Network types configured at OSPF interface level
    assertThat(
        area0Settings.get("GigabitEthernet0/0/0/1").getOspfSettings().getNetworkType(),
        equalTo(org.batfish.representation.cisco_xr.OspfNetworkType.BROADCAST));
    assertNull(area0Settings.get("GigabitEthernet0/0/0/2").getOspfSettings().getNetworkType());

    // Network type configured at OSPF router level
    assertThat(
        ospfProcess.getOspfSettings().getNetworkType(), equalTo(OspfNetworkType.POINT_TO_POINT));
  }

  @Test
  void testOspfNetworkTypeOverrideConversion() {
    String hostname = "ospf-network-type-override";
    Configuration c = parseConfig(hostname);

    assertThat(
        c.getAllInterfaces().keySet(),
        containsInAnyOrder("GigabitEthernet0/0/0/1", "GigabitEthernet0/0/0/2"));

    // Network type configured at OSPF interface level overrides OSPF router level type
    assertThat(
        c.getAllInterfaces().get("GigabitEthernet0/0/0/1").getOspfNetworkType(),
        equalTo(BROADCAST));

    // Network type inherited from OSPF router level
    assertThat(
        c.getAllInterfaces().get("GigabitEthernet0/0/0/2").getOspfNetworkType(),
        equalTo(POINT_TO_POINT));
  }

  /** Test extraction of ACL based forwarding constructs in IP access-lists */
  @Test
  void testAbfExtraction() {
    String hostname = "abf_extraction";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);

    assertThat(vc.getIpv4Acls().keySet(), contains("aclv4"));
    assertThat(vc.getIpv6Acls().keySet(), contains("aclv6"));

    // Ipv4
    {
      Ipv4AccessList acl = vc.getIpv4Acls().get("aclv4");
      assertThat(acl.getLines(), aMapWithSize(2));
      Ipv4AccessListLine nhIpLine = acl.getLines().get(30L);
      Ipv4AccessListLine nhVrfLine = acl.getLines().get(40L);

      assertThat(nhIpLine.getNexthop1().getIp(), equalTo(Ip.parse("10.0.13.1")));
      assertNull(nhIpLine.getNexthop1().getVrf());
      assertThat(nhIpLine.getNexthop2().getIp(), equalTo(Ip.parse("10.0.13.2")));
      assertThat(nhIpLine.getNexthop2().getVrf(), equalTo("vrf2"));
      assertThat(nhIpLine.getNexthop3().getIp(), equalTo(Ip.parse("10.0.13.3")));
      assertNull(nhIpLine.getNexthop3().getVrf());

      assertThat(nhVrfLine.getNexthop1().getIp(), equalTo(Ip.parse("10.0.14.1")));
      assertThat(nhVrfLine.getNexthop1().getVrf(), equalTo("vrf1"));
      assertNull(nhVrfLine.getNexthop2());
      assertNull(nhVrfLine.getNexthop3());
    }

    // Ipv6
    {
      Ipv6AccessList acl = vc.getIpv6Acls().get("aclv6");
      assertThat(acl.getLines(), aMapWithSize(2));
      Ipv6AccessListLine nhIpLine = acl.getLines().get(30L);
      Ipv6AccessListLine nhVrfLine = acl.getLines().get(40L);

      assertThat(nhIpLine.getNexthop1().getIp(), equalTo(Ip6.parse("3001::")));
      assertNull(nhIpLine.getNexthop1().getVrf());
      assertThat(nhIpLine.getNexthop2().getIp(), equalTo(Ip6.parse("3002::")));
      assertThat(nhIpLine.getNexthop2().getVrf(), equalTo("vrf2"));
      assertThat(nhIpLine.getNexthop3().getIp(), equalTo(Ip6.parse("3003::")));
      assertNull(nhIpLine.getNexthop3().getVrf());

      assertThat(nhVrfLine.getNexthop1().getIp(), equalTo(Ip6.parse("4001::")));
      assertThat(nhVrfLine.getNexthop1().getVrf(), equalTo("vrf1"));
      assertNull(nhVrfLine.getNexthop2());
      assertNull(nhVrfLine.getNexthop3());
    }
  }

  @Test
  void testAbfExtractionWarning() {
    String hostname = "abf_extraction";
    Batfish batfish = getBatfishForConfigurationNames(hostname);

    Warnings warnings =
        getOnlyElement(
            batfish
                .loadParseVendorConfigurationAnswerElement(batfish.getSnapshot())
                .getWarnings()
                .values());
    assertThat(
        warnings,
        hasParseWarnings(
            containsInAnyOrder(
                allOf(
                    hasComment(
                        "ACL based forwarding can only be configured on an ACL line with a permit"
                            + " action"),
                    hasText("100 deny tcp any host 10.0.10.1 nexthop1 ipv4 10.10.10.10")),
                allOf(
                    hasComment(
                        "ACL based forwarding can only be configured on an ACL line with a permit"
                            + " action"),
                    hasText("100 deny tcp any host 1111:: nexthop1 ipv6 1112::")))));
  }

  /** Test conversion of ACL based forwarding constructs in IP access-lists */
  @Test
  void testAbfConversion() {
    String hostname = "abf_conversion";
    Configuration c = parseConfig(hostname);
    String abfPolicyName = computeAbfIpv4PolicyName("aclv4");
    String gigE0 = "GigabitEthernet0/0/0/0";
    FibLookup regularFibLookup = new FibLookup(IngressInterfaceVrf.instance());

    assertThat(c.getPacketPolicies().keySet(), contains(abfPolicyName));

    PacketPolicy policy = c.getPacketPolicies().get(abfPolicyName);
    Flow permittedNoAbf =
        Flow.builder()
            .setIpProtocol(IpProtocol.TCP)
            .setIngressNode(hostname)
            .setIngressInterface(gigE0)
            // Arbitrary source
            .setSrcIp(Ip.parse("8.8.8.8"))
            .setSrcPort(22222)
            .setDstIp(Ip.parse("10.0.5.1"))
            .setDstPort(22)
            .build();
    Flow permittedAbfNoVrf = permittedNoAbf.toBuilder().setDstIp(Ip.parse("10.0.3.1")).build();
    Flow permittedAbfWithVrf = permittedNoAbf.toBuilder().setDstIp(Ip.parse("10.0.4.1")).build();
    Flow denied = permittedNoAbf.toBuilder().setSrcIp(Ip.parse("10.0.0.1")).build();

    // Permitted by non-ABF line
    assertThat(
        PacketPolicyEvaluator.evaluate(
                permittedNoAbf,
                gigE0,
                DEFAULT_VRF_NAME,
                policy,
                c.getIpAccessLists(),
                ImmutableMap.of(),
                ImmutableMap.of())
            .getAction(),
        equalTo(regularFibLookup));

    // Permitted by ABF line (nexthop specified but not vrf)
    assertThat(
        PacketPolicyEvaluator.evaluate(
                permittedAbfNoVrf,
                gigE0,
                DEFAULT_VRF_NAME,
                policy,
                c.getIpAccessLists(),
                ImmutableMap.of(),
                ImmutableMap.of())
            .getAction(),
        equalTo(
            FibLookupOverrideLookupIp.builder()
                .setIps(
                    ImmutableList.of(
                        Ip.parse("10.0.13.1"), Ip.parse("10.0.13.2"), Ip.parse("10.0.13.3")))
                .setVrfExpr(IngressInterfaceVrf.instance())
                .setDefaultAction(regularFibLookup)
                .setRequireConnected(false)
                .build()));

    // Permitted by ABF line (nexthop AND vrf specified)
    assertThat(
        PacketPolicyEvaluator.evaluate(
                permittedAbfWithVrf,
                gigE0,
                DEFAULT_VRF_NAME,
                policy,
                c.getIpAccessLists(),
                ImmutableMap.of(),
                ImmutableMap.of())
            .getAction(),
        equalTo(
            FibLookupOverrideLookupIp.builder()
                .setIps(ImmutableList.of(Ip.parse("10.0.14.1")))
                .setVrfExpr(new LiteralVrfName("vrf1"))
                .setDefaultAction(regularFibLookup)
                .setRequireConnected(false)
                .build()));

    // Denied by explicit deny line
    assertThat(
        PacketPolicyEvaluator.evaluate(
                denied,
                gigE0,
                DEFAULT_VRF_NAME,
                policy,
                c.getIpAccessLists(),
                ImmutableMap.of(),
                ImmutableMap.of())
            .getAction(),
        equalTo(Drop.instance()));
    // Similar to denied flow, but not matching source IP or dest port
    assertThat(
        PacketPolicyEvaluator.evaluate(
                denied.toBuilder().setSrcIp(Ip.parse("10.0.0.2")).build(),
                gigE0,
                DEFAULT_VRF_NAME,
                policy,
                c.getIpAccessLists(),
                ImmutableMap.of(),
                ImmutableMap.of())
            .getAction(),
        equalTo(regularFibLookup));
    assertThat(
        PacketPolicyEvaluator.evaluate(
                denied.toBuilder().setDstPort(23).build(),
                gigE0,
                DEFAULT_VRF_NAME,
                policy,
                c.getIpAccessLists(),
                ImmutableMap.of(),
                ImmutableMap.of())
            .getAction(),
        equalTo(regularFibLookup));

    assertThat(c.getAllInterfaces().get(gigE0).getPacketPolicyName(), equalTo(abfPolicyName));
  }

  @Test
  void testAbfConversionWarning() {
    String hostname = "abf_conversion_warning";
    Batfish batfish = getBatfishForConfigurationNames(hostname);

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(
        ccae,
        hasRedFlagWarning(
            hostname,
            containsString(
                "Access-list lines with different nexthop VRFs are not yet supported. Line '60"
                    + " permit tcp any host 10.0.1.1 nexthop1 vrf vrf1 ipv4 10.0.11.1 nexthop2 vrf"
                    + " vrfOther ipv4 10.0.11.2' in ACL aclv4 will be ignored.")));
    assertThat(
        ccae,
        hasRedFlagWarning(
            hostname,
            containsString(
                "Access-list lines with different nexthop VRFs are not yet supported. Line '70"
                    + " permit tcp any host 10.0.1.1 nexthop1 vrf vrf1 ipv4 10.0.11.1 nexthop2 vrf"
                    + " vrf1 ipv4 10.0.11.2 nexthop3 vrf vrfOther ipv4 10.0.11.3' in ACL aclv4 will"
                    + " be ignored.")));
    assertThat(
        ccae,
        hasRedFlagWarning(
            hostname,
            containsString(
                "Access-list lines with different nexthop VRFs are not yet supported. Line '80"
                    + " permit tcp any host 10.0.1.1 nexthop1 vrf vrf1 ipv4 10.0.11.1 nexthop2 ipv4"
                    + " 10.0.11.2' in ACL aclv4 will be ignored.")));
    assertThat(
        ccae,
        hasRedFlagWarning(
            hostname,
            containsString(
                "Access-list lines with different nexthop VRFs are not yet supported. Line '90"
                    + " permit tcp any host 10.0.1.1 nexthop1 ipv4 10.0.11.1 nexthop2 vrf vrfOther"
                    + " ipv4 10.0.11.2' in ACL aclv4 will be ignored.")));
    assertThat(
        ccae,
        hasRedFlagWarning(
            hostname,
            containsString(
                "ACL based forwarding rule aclv4 cannot be applied to an egress interface.")));

    // No other warnings, i.e. other lines are converted successfully
    assertThat(ccae.getWarnings().get(hostname).getRedFlagWarnings(), iterableWithSize(5));
  }

  @Test
  void testNoRoute() {
    String hostname = "xr-no-route";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);

    Set<org.batfish.representation.cisco_xr.StaticRoute> staticRoutes =
        vc.getDefaultVrf().getStaticRoutes();
    // Only the route not removed with a `no` command should make it to the VS model
    assertThat(
        staticRoutes,
        contains(
            new org.batfish.representation.cisco_xr.StaticRoute(
                Prefix.parse("10.0.0.0/24"),
                Ip.parse("10.0.0.1"),
                null,
                DEFAULT_STATIC_ROUTE_DISTANCE,
                null,
                null,
                false)));
  }

  @Test
  void testNoRouteWarning() {
    String hostname = "xr-no-route";
    Batfish batfish = getBatfishForConfigurationNames(hostname);

    Warnings warnings =
        getOnlyElement(
            batfish
                .loadParseVendorConfigurationAnswerElement(batfish.getSnapshot())
                .getWarnings()
                .values());
    assertThat(
        warnings,
        hasParseWarnings(
            containsInAnyOrder(
                allOf(
                    hasText(containsString("no 192.168.0.0/24")),
                    hasComment("No static routes matched this line, so none will be removed")),
                allOf(
                    hasText(containsString("no 10.0.2.0/24 GigabitEthernet0/0/0/1 10.0.2.131")),
                    hasComment("No static routes matched this line, so none will be removed")))));
  }

  @Test
  void testStaticRouteIpv6Extraction() {
    CiscoXrConfiguration vc = parseVendorConfig("xr-static-route-ipv6");
    Ip6 nhip = Ip6.parse("2001:db8:1::2");
    Ip6 linkLocal = Ip6.parse("fe80::2");
    String iface = "GigabitEthernet0/0/0/0";

    Map<Prefix6, org.batfish.representation.cisco_xr.StaticRouteV6> routes =
        vc.getDefaultVrf().getStaticRoutesV6().stream()
            .collect(
                ImmutableMap.toImmutableMap(
                    org.batfish.representation.cisco_xr.StaticRouteV6::getPrefix,
                    Function.identity()));
    assertThat(
        routes.keySet(),
        containsInAnyOrder(
            Prefix6.parse("::/0"),
            Prefix6.parse("2001:db8:100::/48"),
            Prefix6.parse("2001:db8:200::/48"),
            Prefix6.parse("2001:db8:300::/64"),
            Prefix6.parse("2001:db8:400::/48"),
            Prefix6.parse("2001:db8:500::/48"),
            Prefix6.parse("2001:db8:700::/48"),
            Prefix6.parse("2001:db8:800::/48")));

    org.batfish.representation.cisco_xr.StaticRouteV6 defaultRoute =
        routes.get(Prefix6.parse("::/0"));
    assertThat(defaultRoute.getNextHopIp(), equalTo(nhip));
    assertNull(defaultRoute.getNextHopInterface());
    assertThat(defaultRoute.getDistance(), equalTo(DEFAULT_STATIC_ROUTE_DISTANCE));
    assertNull(defaultRoute.getTag());
    assertFalse(defaultRoute.getPermanent());

    org.batfish.representation.cisco_xr.StaticRouteV6 viaInterface =
        routes.get(Prefix6.parse("2001:db8:100::/48"));
    assertNull(viaInterface.getNextHopIp());
    assertThat(viaInterface.getNextHopInterface(), equalTo(iface));

    org.batfish.representation.cisco_xr.StaticRouteV6 viaBoth =
        routes.get(Prefix6.parse("2001:db8:200::/48"));
    assertThat(viaBoth.getNextHopIp(), equalTo(linkLocal));
    assertThat(viaBoth.getNextHopInterface(), equalTo(iface));

    org.batfish.representation.cisco_xr.StaticRouteV6 withProperties =
        routes.get(Prefix6.parse("2001:db8:300::/64"));
    assertThat(withProperties.getDistance(), equalTo(200));
    assertThat(withProperties.getTag(), equalTo(100L));
    assertTrue(withProperties.getPermanent());

    assertThat(routes.get(Prefix6.parse("2001:db8:400::/48")).getDistance(), equalTo(5));
    // The later line replaces the earlier one
    assertThat(routes.get(Prefix6.parse("2001:db8:500::/48")).getDistance(), equalTo(20));
    // `no` with a next hop removes only the route with that next hop
    assertThat(routes.get(Prefix6.parse("2001:db8:700::/48")).getNextHopIp(), equalTo(nhip));
    assertThat(routes.get(Prefix6.parse("2001:db8:800::/48")).getNextHopIp(), equalTo(linkLocal));

    org.batfish.representation.cisco_xr.StaticRouteV6 inVrf =
        getOnlyElement(vc.getVrfs().get("RED").getStaticRoutesV6());
    assertThat(inVrf.getPrefix(), equalTo(Prefix6.parse("2001:db8:b00::/48")));
    assertThat(inVrf.getNextHopIp(), equalTo(Ip6.parse("2001:db8:2::2")));
    assertThat(inVrf.getNextHopInterface(), equalTo("GigabitEthernet0/0/0/1"));
    assertThat(inVrf.getTag(), equalTo(7L));

    // IPv6 routes are not stored as IPv4 routes
    assertThat(vc.getDefaultVrf().getStaticRoutes(), empty());
  }

  @Test
  void testStaticRouteIpv6WarningsAndReferences() {
    String hostname = "xr-static-route-ipv6";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);

    assertThat(
        batfish
            .loadParseVendorConfigurationAnswerElement(batfish.getSnapshot())
            .getWarnings()
            .values()
            .stream()
            .flatMap(w -> w.getParseWarnings().stream())
            .collect(Collectors.toList()),
        empty());

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(
        ccae, hasNumReferrers(filename, INTERFACE, "GigabitEthernet0/0/0/0", /* self */ 1 + 5));
    assertThat(
        ccae,
        hasUndefinedReference(filename, INTERFACE, "GigabitEthernet0/0/0/1", ROUTER_STATIC_ROUTE));
  }

  @Test
  void testL2vpnExtraction() {
    String hostname = "l2vpn";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);

    assertThat(vc.getInterfaces(), hasKeys("BVI1", "GigabitEthernet0/0/0/1.1"));

    assertThat(vc.getBridgeGroups(), hasKeys("BG1"));
    Map<String, BridgeDomain> bridgeDomains = vc.getBridgeGroups().get("BG1").getBridgeDomains();
    assertThat(bridgeDomains, hasKeys("BD1", "BD2", "BD3"));

    BridgeDomain bd1 = bridgeDomains.get("BD1");
    assertThat(bd1.getName(), equalTo("BD1"));
    assertThat(
        bd1.getInterfaces(),
        containsInAnyOrder("GigabitEthernet0/0/0/1.1", "GigabitEthernet0/0/0/2.1"));
    assertThat(bd1.getRoutedInterface(), equalTo("BVI1"));

    BridgeDomain bd2 = bridgeDomains.get("BD2");
    assertThat(bd2.getName(), equalTo("BD2"));
    assertThat(bd2.getInterfaces(), empty());
    assertThat(bd2.getRoutedInterface(), equalTo("BVI2"));

    BridgeDomain bd3 = bridgeDomains.get("BD3");
    assertThat(bd3.getName(), equalTo("BD3"));
    assertThat(bd3.getInterfaces(), empty());
    assertNull(bd3.getRoutedInterface());
  }

  @Test
  void testL2vpnReferences() {
    String hostname = "l2vpn";
    String filename = String.format("configs/%s", hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(
        ccae,
        hasReferencedStructure(
            filename, INTERFACE, "GigabitEthernet0/0/0/1.1", BRIDGE_DOMAIN_INTERFACE));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, INTERFACE, "GigabitEthernet0/0/0/2.1", BRIDGE_DOMAIN_INTERFACE));
    assertThat(
        ccae, hasReferencedStructure(filename, INTERFACE, "BVI1", BRIDGE_DOMAIN_ROUTED_INTERFACE));
    assertThat(
        ccae, hasReferencedStructure(filename, INTERFACE, "BVI2", BRIDGE_DOMAIN_ROUTED_INTERFACE));

    assertThat(
        ccae,
        hasUndefinedReference(
            filename, INTERFACE, "GigabitEthernet0/0/0/2.1", BRIDGE_DOMAIN_INTERFACE));
    assertThat(
        ccae, hasUndefinedReference(filename, INTERFACE, "BVI2", BRIDGE_DOMAIN_ROUTED_INTERFACE));
  }

  @Test
  void testInterfaceL2transportExtraction() {
    String hostname = "interface_l2transport";
    CiscoXrConfiguration vc = parseVendorConfig(hostname);

    assertNotNull(vc);

    assertThat(
        vc.getInterfaces(),
        hasKeys("GigabitEthernet0/0/0/1", "GigabitEthernet0/0/0/1.1", "GigabitEthernet0/0/0/1.2"));

    org.batfish.representation.cisco_xr.Interface ge1 =
        vc.getInterfaces().get("GigabitEthernet0/0/0/1");
    org.batfish.representation.cisco_xr.Interface ge11 =
        vc.getInterfaces().get("GigabitEthernet0/0/0/1.1");
    TagRewritePolicy ge11Policy = ge11.getRewriteIngressTag();
    org.batfish.representation.cisco_xr.Interface ge12 =
        vc.getInterfaces().get("GigabitEthernet0/0/0/1.2");
    TagRewritePolicy ge12Policy = ge12.getRewriteIngressTag();

    assertFalse(ge1.getL2transport());
    assertThat(ge1.getEncapsulationVlan(), nullValue());

    assertTrue(ge11.getL2transport());
    assertThat(ge11Policy, instanceOf(TagRewritePop.class));
    assertThat(((TagRewritePop) ge11Policy).getPopCount(), equalTo(1));
    assertFalse(((TagRewritePop) ge11Policy).getSymmetric());
    assertThat(ge11.getEncapsulationVlan(), equalTo(1));

    assertTrue(ge12.getL2transport());
    assertThat(ge12Policy, instanceOf(TagRewritePop.class));
    assertThat(((TagRewritePop) ge12Policy).getPopCount(), equalTo(2));
    assertTrue(((TagRewritePop) ge12Policy).getSymmetric());
    assertThat(ge12.getEncapsulationVlan(), equalTo(2));
  }

  @Test
  void testInterfaceL2transportWarning() {
    String hostname = "interface_l2transport_warning";
    Batfish batfish = getBatfishForConfigurationNames(hostname);

    Warnings warnings =
        getOnlyElement(
            batfish
                .loadParseVendorConfigurationAnswerElement(batfish.getSnapshot())
                .getWarnings()
                .values());
    assertThat(
        warnings,
        hasParseWarnings(
            containsInAnyOrder(
                hasComment("Expected rewrite ingress tag pop range in range 1-2, but got '0'"),
                hasComment("Expected rewrite ingress tag pop range in range 1-2, but got '3'"),
                allOf(
                    hasComment(
                        "Rewrite policy can only be configured on l2transport interfaces. Ignoring"
                            + " this line."),
                    hasText("rewrite ingress tag pop 1 symmetric")))));
  }

  @Test
  void testOspfRouterId_firstLoopbackPreferred() {
    String hostname = "first-loopback-preferred";
    Batfish batfish = getBatfishForConfigurationNames("ospf-router-id/" + hostname);

    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    assertEquals(
        Ip.parse("10.10.10.10"), c.getDefaultVrf().getOspfProcesses().get("100").getRouterId());
    // We don't create a VI OSPF process if router ID is zero (indicates no active interfaces)
    assertNull(c.getDefaultVrf().getOspfProcesses().get("101"));
    assertEquals(
        Ip.parse("10.10.10.10"),
        c.getVrfs().get("other").getOspfProcesses().get("101").getRouterId());
  }

  @Test
  void testOspfRouterId_shutVrfLoopbackIgnored() {
    String hostname = "shut-vrf-loopback-ignored";
    Batfish batfish = getBatfishForConfigurationNames("ospf-router-id/" + hostname);

    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    assertEquals(
        Ip.parse("3.1.1.1"), c.getDefaultVrf().getOspfProcesses().get("100").getRouterId());
    assertEquals(
        Ip.parse("3.1.1.1"), c.getVrfs().get("vrf101").getOspfProcesses().get("101").getRouterId());
    assertEquals(
        Ip.parse("3.1.1.1"), c.getVrfs().get("vrf102").getOspfProcesses().get("102").getRouterId());
  }

  @Test
  void testOspfRouterId_vrfLoopbackAccepted() {
    String hostname = "vrf-loopback-accepted";
    Batfish batfish = getBatfishForConfigurationNames("ospf-router-id/" + hostname);

    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    assertEquals(
        Ip.parse("2.2.2.1"), c.getDefaultVrf().getOspfProcesses().get("100").getRouterId());
    assertEquals(
        Ip.parse("10.10.10.10"),
        c.getVrfs().get("vrf101").getOspfProcesses().get("101").getRouterId());
  }

  @Test
  void testOspfRouterId_firstInprocessInterfacePreferred() {
    String hostname = "first-inprocess-interface-preferred";
    Batfish batfish = getBatfishForConfigurationNames("ospf-router-id/" + hostname);

    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    assertEquals(
        Ip.parse("2.2.2.1"), c.getDefaultVrf().getOspfProcesses().get("100").getRouterId());
    // We don't create a VI OSPF process if there are no active interfaces in proc
    assertNull(c.getDefaultVrf().getOspfProcesses().get("101"));
    assertEquals(
        Ip.parse("210.210.210.1"),
        c.getVrfs().get("other").getOspfProcesses().get("101").getRouterId());
  }

  @Test
  void testOspfRouterId_firstInterfaceAcrossAreas() {
    String hostname = "first-interface-across-areas";
    Batfish batfish = getBatfishForConfigurationNames("ospf-router-id/" + hostname);

    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    // GigabitEthernet0/0/0/0 is first by name, although its area is not the lowest
    assertEquals(Ip.parse("10.0.0.2"), c.getDefaultVrf().getOspfProcesses().get("1").getRouterId());
  }

  @Test
  void testOspfRouterId_shutOutprocessInterfaceIgnored() {
    String hostname = "shut-outprocess-interface-ignored";
    Batfish batfish = getBatfishForConfigurationNames("ospf-router-id/" + hostname);

    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    assertEquals(
        Ip.parse("10.10.10.1"), c.getDefaultVrf().getOspfProcesses().get("100").getRouterId());
  }

  @Test
  void testOspfRouterId_noActiveInterface() {
    String hostname = "no-active-interface";
    Batfish batfish = getBatfishForConfigurationNames("ospf-router-id/" + hostname);

    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    // We don't create a VI OSPF process if there are no active interfaces in proc
    assertNull(c.getDefaultVrf().getOspfProcesses().get("100"));
  }

  @Test
  void testOspfRouterId_routeridConflict() {
    String hostname = "routerid-conflict";
    Batfish batfish = getBatfishForConfigurationNames("ospf-router-id/" + hostname);

    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    // Only one process can take Loopback0; the other uses its own interface
    assertEquals(
        Ip.parse("1.1.1.1"), c.getDefaultVrf().getOspfProcesses().get("100").getRouterId());
    assertEquals(
        Ip.parse("200.100.100.1"), c.getDefaultVrf().getOspfProcesses().get("101").getRouterId());
  }

  @Test
  void testInterfaceNve() {
    assertThrows(
        ParserBatfishException.class,
        () -> {
          String hostname = "xr-nve";
          // don't crash
          parseVendorConfig(hostname);
        });
  }
}
