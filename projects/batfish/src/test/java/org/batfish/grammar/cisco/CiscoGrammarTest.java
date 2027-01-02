package org.batfish.grammar.cisco;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.batfish.common.matchers.ParseWarningMatchers.hasComment;
import static org.batfish.common.matchers.ParseWarningMatchers.hasText;
import static org.batfish.common.matchers.ParseWarningMatchers.isTodo;
import static org.batfish.common.util.BgpRouteUtil.convertNonBgpRouteToBgpRoute;
import static org.batfish.common.util.CommonUtil.sha256Digest;
import static org.batfish.common.util.Resources.readResource;
import static org.batfish.datamodel.AuthenticationMethod.ENABLE;
import static org.batfish.datamodel.AuthenticationMethod.GROUP_RADIUS;
import static org.batfish.datamodel.AuthenticationMethod.GROUP_TACACS;
import static org.batfish.datamodel.AuthenticationMethod.GROUP_USER_DEFINED;
import static org.batfish.datamodel.AuthenticationMethod.KRB5;
import static org.batfish.datamodel.AuthenticationMethod.KRB5_TELNET;
import static org.batfish.datamodel.AuthenticationMethod.LINE;
import static org.batfish.datamodel.AuthenticationMethod.LOCAL;
import static org.batfish.datamodel.AuthenticationMethod.LOCAL_CASE;
import static org.batfish.datamodel.AuthenticationMethod.NONE;
import static org.batfish.datamodel.BgpRoute.DEFAULT_LOCAL_PREFERENCE;
import static org.batfish.datamodel.Flow.builder;
import static org.batfish.datamodel.Interface.UNSET_LOCAL_INTERFACE;
import static org.batfish.datamodel.Names.bgpNeighborStructureName;
import static org.batfish.datamodel.Names.generatedBgpPeerExportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpRedistributionPolicyName;
import static org.batfish.datamodel.Names.generatedNegatedTrackMethodId;
import static org.batfish.datamodel.OriginMechanism.GENERATED;
import static org.batfish.datamodel.OriginMechanism.LEARNED;
import static org.batfish.datamodel.OriginMechanism.REDISTRIBUTE;
import static org.batfish.datamodel.acl.AclLineMatchExprs.and;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchDst;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchIpProtocol;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchSrc;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchSrcInterface;
import static org.batfish.datamodel.acl.AclLineMatchExprs.or;
import static org.batfish.datamodel.acl.AclLineMatchExprs.permittedByAcl;
import static org.batfish.datamodel.acl.SourcesReferencedByIpAccessLists.SOURCE_ORIGINATING_FROM_DEVICE;
import static org.batfish.datamodel.matchers.AaaAuthenticationLoginListMatchers.hasMethod;
import static org.batfish.datamodel.matchers.AaaAuthenticationLoginMatchers.hasListForKey;
import static org.batfish.datamodel.matchers.AaaAuthenticationMatchers.hasLogin;
import static org.batfish.datamodel.matchers.AaaMatchers.hasAuthentication;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasAdministrativeCost;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasNextHop;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasNextHopIp;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasPrefix;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasProtocol;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasTag;
import static org.batfish.datamodel.matchers.AclLineMatchers.isExprAclLineThat;
import static org.batfish.datamodel.matchers.AndMatchExprMatchers.hasConjuncts;
import static org.batfish.datamodel.matchers.AndMatchExprMatchers.isAndMatchExprThat;
import static org.batfish.datamodel.matchers.BgpNeighborMatchers.hasRemoteAs;
import static org.batfish.datamodel.matchers.BgpProcessMatchers.hasActiveNeighbor;
import static org.batfish.datamodel.matchers.BgpProcessMatchers.hasRouterId;
import static org.batfish.datamodel.matchers.BgpRouteMatchers.hasCommunities;
import static org.batfish.datamodel.matchers.BgpRouteMatchers.hasWeight;
import static org.batfish.datamodel.matchers.BgpRouteMatchers.isBgpv4RouteThat;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasDefaultVrf;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasIkePhase1Policy;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasIkePhase1Proposal;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasInterface;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasInterfaces;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasIpAccessList;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasIpAccessLists;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasIpSpace;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasIpsecPeerConfig;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasIpsecPhase2Policy;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasIpsecPhase2Proposal;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasRouteFilterList;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasVendorFamily;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasVrf;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasVrfs;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasZone;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasDefinedStructure;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasDefinedStructureWithDefinitionLines;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasNumReferrers;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasRedFlagWarning;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasReferencedStructure;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasUndefinedReference;
import static org.batfish.datamodel.matchers.EigrpMetricMatchers.hasDelay;
import static org.batfish.datamodel.matchers.EigrpRouteMatchers.hasEigrpMetric;
import static org.batfish.datamodel.matchers.ExprAclLineMatchers.hasMatchCondition;
import static org.batfish.datamodel.matchers.HeaderSpaceMatchers.hasDstPorts;
import static org.batfish.datamodel.matchers.HeaderSpaceMatchers.hasIpProtocols;
import static org.batfish.datamodel.matchers.HsrpGroupMatchers.hasTrackActions;
import static org.batfish.datamodel.matchers.IkePhase1KeyMatchers.hasKeyType;
import static org.batfish.datamodel.matchers.IkePhase1PolicyMatchers.hasIkePhase1Key;
import static org.batfish.datamodel.matchers.IkePhase1PolicyMatchers.hasIkePhase1Proposals;
import static org.batfish.datamodel.matchers.IkePhase1PolicyMatchers.hasLocalInterface;
import static org.batfish.datamodel.matchers.IkePhase1PolicyMatchers.hasRemoteIdentity;
import static org.batfish.datamodel.matchers.IkePhase1PolicyMatchers.hasSelfIdentity;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasAccessVlan;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasAddress;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasBandwidth;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasDeclaredNames;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasDescription;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasEigrp;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasEncapsulationVlan;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasHsrpGroup;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasHsrpVersion;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasInterfaceType;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasIsis;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasMtu;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasNativeVlan;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasOspfNetworkType;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasOutgoingFilter;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasOutgoingFilterName;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasSpeed;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasSwitchPortEncapsulation;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasSwitchPortMode;
import static org.batfish.datamodel.matchers.InterfaceMatchers.isActive;
import static org.batfish.datamodel.matchers.InterfaceMatchers.isOspfPassive;
import static org.batfish.datamodel.matchers.InterfaceMatchers.isOspfPointToPoint;
import static org.batfish.datamodel.matchers.InterfaceMatchers.isProxyArp;
import static org.batfish.datamodel.matchers.InterfaceMatchers.isSwitchport;
import static org.batfish.datamodel.matchers.IpAccessListMatchers.accepts;
import static org.batfish.datamodel.matchers.IpAccessListMatchers.hasLines;
import static org.batfish.datamodel.matchers.IpAccessListMatchers.rejects;
import static org.batfish.datamodel.matchers.IpSpaceMatchers.containsIp;
import static org.batfish.datamodel.matchers.IpsecPeerConfigMatchers.hasDestinationAddress;
import static org.batfish.datamodel.matchers.IpsecPeerConfigMatchers.hasLocalAddress;
import static org.batfish.datamodel.matchers.IpsecPeerConfigMatchers.hasPolicyAccessList;
import static org.batfish.datamodel.matchers.IpsecPeerConfigMatchers.hasSourceInterface;
import static org.batfish.datamodel.matchers.IpsecPeerConfigMatchers.hasTunnelInterface;
import static org.batfish.datamodel.matchers.IpsecPeerConfigMatchers.isIpsecDynamicPeerConfigThat;
import static org.batfish.datamodel.matchers.IpsecPeerConfigMatchers.isIpsecStaticPeerConfigThat;
import static org.batfish.datamodel.matchers.IpsecSessionMatchers.hasNegotiatedIkeP1Key;
import static org.batfish.datamodel.matchers.IpsecSessionMatchers.hasNegotiatedIkeP1Proposal;
import static org.batfish.datamodel.matchers.IpsecSessionMatchers.hasNegotiatedIpsecP2Proposal;
import static org.batfish.datamodel.matchers.IsisInterfaceSettingsMatchers.hasLevel2;
import static org.batfish.datamodel.matchers.LineMatchers.hasAuthenticationLoginList;
import static org.batfish.datamodel.matchers.LineMatchers.requiresAuthentication;
import static org.batfish.datamodel.matchers.MapMatchers.hasKeys;
import static org.batfish.datamodel.matchers.MatchHeaderSpaceMatchers.hasHeaderSpace;
import static org.batfish.datamodel.matchers.MatchHeaderSpaceMatchers.isMatchHeaderSpaceThat;
import static org.batfish.datamodel.matchers.NssaSettingsMatchers.hasDefaultOriginateType;
import static org.batfish.datamodel.matchers.NssaSettingsMatchers.hasSuppressType3;
import static org.batfish.datamodel.matchers.NssaSettingsMatchers.hasSuppressType7;
import static org.batfish.datamodel.matchers.OrMatchExprMatchers.hasDisjuncts;
import static org.batfish.datamodel.matchers.OrMatchExprMatchers.isOrMatchExprThat;
import static org.batfish.datamodel.matchers.OspfAreaMatchers.hasNssa;
import static org.batfish.datamodel.matchers.OspfAreaMatchers.hasStub;
import static org.batfish.datamodel.matchers.OspfAreaMatchers.hasStubType;
import static org.batfish.datamodel.matchers.OspfAreaMatchers.hasSummary;
import static org.batfish.datamodel.matchers.OspfAreaSummaryMatchers.hasMetric;
import static org.batfish.datamodel.matchers.OspfAreaSummaryMatchers.installsDiscard;
import static org.batfish.datamodel.matchers.OspfAreaSummaryMatchers.isAdvertised;
import static org.batfish.datamodel.matchers.OspfProcessMatchers.hasArea;
import static org.batfish.datamodel.matchers.ParseVendorConfigurationAnswerElementMatchers.hasParseWarning;
import static org.batfish.datamodel.matchers.PermittedByAclMatchers.hasAclName;
import static org.batfish.datamodel.matchers.PermittedByAclMatchers.isPermittedByAclThat;
import static org.batfish.datamodel.matchers.RouteFilterListMatchers.permits;
import static org.batfish.datamodel.matchers.VrfMatchers.hasBgpProcess;
import static org.batfish.datamodel.matchers.VrfMatchers.hasEigrpProcesses;
import static org.batfish.datamodel.matchers.VrfMatchers.hasOspfProcess;
import static org.batfish.datamodel.matchers.VrfMatchers.hasSnmpServer;
import static org.batfish.datamodel.matchers.VrfMatchers.hasStaticRoutes;
import static org.batfish.datamodel.matchers.ZoneMatchers.hasMemberInterfaces;
import static org.batfish.datamodel.routing_policy.Common.SUMMARY_ONLY_SUPPRESSION_POLICY_NAME;
import static org.batfish.datamodel.tracking.TrackMethods.alwaysFalse;
import static org.batfish.datamodel.tracking.TrackMethods.interfaceActive;
import static org.batfish.datamodel.tracking.TrackMethods.negatedReference;
import static org.batfish.datamodel.tracking.TrackMethods.reachability;
import static org.batfish.datamodel.tracking.TrackMethods.reference;
import static org.batfish.datamodel.transformation.Transformation.when;
import static org.batfish.datamodel.transformation.TransformationStep.assignDestinationIp;
import static org.batfish.datamodel.transformation.TransformationStep.assignSourceIp;
import static org.batfish.datamodel.transformation.TransformationStep.shiftDestinationIp;
import static org.batfish.datamodel.transformation.TransformationStep.shiftSourceIp;
import static org.batfish.datamodel.vendor_family.VendorFamilyMatchers.hasCisco;
import static org.batfish.datamodel.vendor_family.cisco.CiscoFamilyMatchers.hasAaa;
import static org.batfish.datamodel.vendor_family.cisco.CiscoFamilyMatchers.hasLogging;
import static org.batfish.datamodel.vendor_family.cisco.LoggingMatchers.isOn;
import static org.batfish.main.BatfishTestUtils.DUMMY_SNAPSHOT_1;
import static org.batfish.main.BatfishTestUtils.configureBatfishTestSettings;
import static org.batfish.representation.cisco.CiscoConfiguration.DEFAULT_LOCAL_BGP_WEIGHT;
import static org.batfish.representation.cisco.CiscoConfiguration.DEFAULT_STATIC_ROUTE_DISTANCE;
import static org.batfish.representation.cisco.CiscoConfiguration.RESOLUTION_POLICY_NAME;
import static org.batfish.representation.cisco.CiscoConfiguration.computeBgpPeerImportPolicyName;
import static org.batfish.representation.cisco.CiscoConfiguration.computeCombinedOutgoingAclName;
import static org.batfish.representation.cisco.CiscoConfiguration.computeInspectClassMapAclName;
import static org.batfish.representation.cisco.CiscoConfiguration.computeInspectPolicyMapAclName;
import static org.batfish.representation.cisco.CiscoConfiguration.computeProtocolObjectGroupAclName;
import static org.batfish.representation.cisco.CiscoConfiguration.computeRouteMapClauseName;
import static org.batfish.representation.cisco.CiscoConfiguration.computeServiceObjectGroupAclName;
import static org.batfish.representation.cisco.CiscoConfiguration.computeZonePairAclName;
import static org.batfish.representation.cisco.CiscoConfiguration.eigrpNeighborExportPolicyName;
import static org.batfish.representation.cisco.CiscoConfiguration.eigrpNeighborImportPolicyName;
import static org.batfish.representation.cisco.CiscoConversions.BGP_VRF_LEAK_IGP_WEIGHT;
import static org.batfish.representation.cisco.CiscoConversions.aclLineStructureName;
import static org.batfish.representation.cisco.CiscoConversions.computeVrfExportImportPolicyName;
import static org.batfish.representation.cisco.CiscoConversions.computeVrfImportPolicyName;
import static org.batfish.representation.cisco.CiscoIosDynamicNat.computeDynamicDestinationNatAclName;
import static org.batfish.representation.cisco.CiscoStructureType.AAA_SERVER_GROUP_LDAP;
import static org.batfish.representation.cisco.CiscoStructureType.AAA_SERVER_GROUP_RADIUS;
import static org.batfish.representation.cisco.CiscoStructureType.AAA_SERVER_GROUP_TACACS_PLUS;
import static org.batfish.representation.cisco.CiscoStructureType.ACCESS_LIST;
import static org.batfish.representation.cisco.CiscoStructureType.BFD_TEMPLATE;
import static org.batfish.representation.cisco.CiscoStructureType.BGP_LISTEN_RANGE;
import static org.batfish.representation.cisco.CiscoStructureType.BGP_NEIGHBOR;
import static org.batfish.representation.cisco.CiscoStructureType.BGP_TEMPLATE_PEER_SESSION;
import static org.batfish.representation.cisco.CiscoStructureType.DEVICE_TRACKING_POLICY;
import static org.batfish.representation.cisco.CiscoStructureType.EXTCOMMUNITY_LIST;
import static org.batfish.representation.cisco.CiscoStructureType.EXTCOMMUNITY_LIST_STANDARD;
import static org.batfish.representation.cisco.CiscoStructureType.INSPECT_CLASS_MAP;
import static org.batfish.representation.cisco.CiscoStructureType.INSPECT_POLICY_MAP;
import static org.batfish.representation.cisco.CiscoStructureType.INTERFACE;
import static org.batfish.representation.cisco.CiscoStructureType.INTERFACE_TEMPLATE;
import static org.batfish.representation.cisco.CiscoStructureType.IPV4_ACCESS_LIST;
import static org.batfish.representation.cisco.CiscoStructureType.IPV4_ACCESS_LIST_EXTENDED;
import static org.batfish.representation.cisco.CiscoStructureType.IPV4_ACCESS_LIST_EXTENDED_LINE;
import static org.batfish.representation.cisco.CiscoStructureType.IPV4_ACCESS_LIST_STANDARD;
import static org.batfish.representation.cisco.CiscoStructureType.IPV4_ACCESS_LIST_STANDARD_LINE;
import static org.batfish.representation.cisco.CiscoStructureType.IPV6_ACCESS_LIST;
import static org.batfish.representation.cisco.CiscoStructureType.IPV6_ACCESS_LIST_EXTENDED;
import static org.batfish.representation.cisco.CiscoStructureType.IPV6_ACCESS_LIST_STANDARD;
import static org.batfish.representation.cisco.CiscoStructureType.IP_ACCESS_LIST;
import static org.batfish.representation.cisco.CiscoStructureType.IP_POLICY_LIST;
import static org.batfish.representation.cisco.CiscoStructureType.IP_PORT_OBJECT_GROUP;
import static org.batfish.representation.cisco.CiscoStructureType.KEYRING;
import static org.batfish.representation.cisco.CiscoStructureType.MAC_ACCESS_LIST;
import static org.batfish.representation.cisco.CiscoStructureType.NAMED_RSA_PUB_KEY;
import static org.batfish.representation.cisco.CiscoStructureType.NAT_POOL;
import static org.batfish.representation.cisco.CiscoStructureType.NETWORK_OBJECT_GROUP;
import static org.batfish.representation.cisco.CiscoStructureType.POLICY_MAP;
import static org.batfish.representation.cisco.CiscoStructureType.PREFIX6_LIST;
import static org.batfish.representation.cisco.CiscoStructureType.PREFIX_LIST;
import static org.batfish.representation.cisco.CiscoStructureType.PROTOCOL_OBJECT_GROUP;
import static org.batfish.representation.cisco.CiscoStructureType.PROTOCOL_OR_SERVICE_OBJECT_GROUP;
import static org.batfish.representation.cisco.CiscoStructureType.ROUTE_MAP;
import static org.batfish.representation.cisco.CiscoStructureType.ROUTE_MAP_CLAUSE;
import static org.batfish.representation.cisco.CiscoStructureType.SECURITY_ZONE;
import static org.batfish.representation.cisco.CiscoStructureType.SERVICE_OBJECT_GROUP;
import static org.batfish.representation.cisco.CiscoStructureType.TACACS_SERVER;
import static org.batfish.representation.cisco.CiscoStructureType.TRACK;
import static org.batfish.representation.cisco.CiscoStructureUsage.BGP_AGGREGATE_ADVERTISE_MAP;
import static org.batfish.representation.cisco.CiscoStructureUsage.BGP_AGGREGATE_ATTRIBUTE_MAP;
import static org.batfish.representation.cisco.CiscoStructureUsage.BGP_AGGREGATE_SUPPRESS_MAP;
import static org.batfish.representation.cisco.CiscoStructureUsage.BGP_INHERITED_SESSION;
import static org.batfish.representation.cisco.CiscoStructureUsage.BGP_REDISTRIBUTE_EIGRP_MAP;
import static org.batfish.representation.cisco.CiscoStructureUsage.EXTENDED_ACCESS_LIST_NETWORK_OBJECT_GROUP;
import static org.batfish.representation.cisco.CiscoStructureUsage.EXTENDED_ACCESS_LIST_PROTOCOL_OR_SERVICE_OBJECT_GROUP;
import static org.batfish.representation.cisco.CiscoStructureUsage.INSPECT_POLICY_MAP_INSPECT_CLASS;
import static org.batfish.representation.cisco.CiscoStructureUsage.INTERFACE_BFD_TEMPLATE;
import static org.batfish.representation.cisco.CiscoStructureUsage.ISAKMP_PROFILE_KEYRING;
import static org.batfish.representation.cisco.CiscoStructureUsage.ROUTE_MAP_MATCH_EXTCOMMUNITY;
import static org.batfish.representation.cisco.CiscoStructureUsage.ROUTE_MAP_MATCH_IPV4_ACCESS_LIST;
import static org.batfish.representation.cisco.CiscoStructureUsage.ROUTE_MAP_MATCH_IPV6_ACCESS_LIST;
import static org.batfish.representation.cisco.OspfProcess.getReferenceOspfBandwidth;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.anEmptyMap;
import static org.hamcrest.Matchers.anything;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasEntry;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.in;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.isA;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedSet;
import com.google.common.collect.Iterables;
import com.google.common.collect.Range;
import com.google.common.collect.Table;
import com.google.common.graph.EndpointPair;
import com.google.common.graph.ValueGraph;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.antlr.v4.runtime.ParserRuleContext;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.BatfishLogger;
import org.batfish.common.NetworkSnapshot;
import org.batfish.common.Warnings;
import org.batfish.common.util.CommonUtil;
import org.batfish.common.util.IpsecUtil;
import org.batfish.config.Settings;
import org.batfish.datamodel.AbstractRoute;
import org.batfish.datamodel.AbstractRouteDecorator;
import org.batfish.datamodel.AclLine;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.AsPathAccessList;
import org.batfish.datamodel.AsSet;
import org.batfish.datamodel.BgpActivePeerConfig;
import org.batfish.datamodel.BgpProcess;
import org.batfish.datamodel.BgpRoute;
import org.batfish.datamodel.BgpSessionProperties;
import org.batfish.datamodel.BgpSessionProperties.SessionType;
import org.batfish.datamodel.BgpVrfLeakConfig;
import org.batfish.datamodel.Bgpv4Route;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.ConcreteInterfaceAddress6;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.ConnectedRoute;
import org.batfish.datamodel.DataPlane;
import org.batfish.datamodel.DiffieHellmanGroup;
import org.batfish.datamodel.Edge;
import org.batfish.datamodel.EigrpExternalRoute;
import org.batfish.datamodel.EigrpInternalRoute;
import org.batfish.datamodel.EigrpRoute;
import org.batfish.datamodel.EmptyIpSpace;
import org.batfish.datamodel.EncryptionAlgorithm;
import org.batfish.datamodel.FinalMainRib;
import org.batfish.datamodel.FirewallSessionInterfaceInfo;
import org.batfish.datamodel.FirewallSessionInterfaceInfo.Action;
import org.batfish.datamodel.Flow;
import org.batfish.datamodel.GeneratedRoute;
import org.batfish.datamodel.HeaderSpace;
import org.batfish.datamodel.IcmpType;
import org.batfish.datamodel.IkeAuthenticationMethod;
import org.batfish.datamodel.IkeHashingAlgorithm;
import org.batfish.datamodel.IkeKeyType;
import org.batfish.datamodel.IntegerSpace;
import org.batfish.datamodel.Interface;
import org.batfish.datamodel.InterfaceType;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.Ip6Wildcard;
import org.batfish.datamodel.IpAccessList;
import org.batfish.datamodel.IpProtocol;
import org.batfish.datamodel.IpSpace;
import org.batfish.datamodel.IpSpaceReference;
import org.batfish.datamodel.IpWildcard;
import org.batfish.datamodel.IpsecAuthenticationAlgorithm;
import org.batfish.datamodel.IpsecDynamicPeerConfig;
import org.batfish.datamodel.IpsecEncapsulationMode;
import org.batfish.datamodel.IpsecPeerConfigId;
import org.batfish.datamodel.IpsecProtocol;
import org.batfish.datamodel.IpsecSession;
import org.batfish.datamodel.IpsecStaticPeerConfig;
import org.batfish.datamodel.IsoAddress;
import org.batfish.datamodel.Line;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.LineType;
import org.batfish.datamodel.MultipathEquivalentAsPathMatchMode;
import org.batfish.datamodel.NamedPort;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.OspfExternalType2Route;
import org.batfish.datamodel.OspfIntraAreaRoute;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.Prefix6;
import org.batfish.datamodel.PrefixRange;
import org.batfish.datamodel.PrefixSpace;
import org.batfish.datamodel.ReceivedFromIp;
import org.batfish.datamodel.ReceivedFromSelf;
import org.batfish.datamodel.RipInternalRoute;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.StaticRoute;
import org.batfish.datamodel.SubRange;
import org.batfish.datamodel.SwitchportEncapsulationType;
import org.batfish.datamodel.SwitchportMode;
import org.batfish.datamodel.TraceElement;
import org.batfish.datamodel.TunnelConfiguration;
import org.batfish.datamodel.TunnelConfiguration.Builder;
import org.batfish.datamodel.Vrf;
import org.batfish.datamodel.acl.AclLineMatchExpr;
import org.batfish.datamodel.acl.MatchHeaderSpace;
import org.batfish.datamodel.acl.OriginatingFromDevice;
import org.batfish.datamodel.acl.TrueExpr;
import org.batfish.datamodel.answers.ConvertConfigurationAnswerElement;
import org.batfish.datamodel.answers.ParseVendorConfigurationAnswerElement;
import org.batfish.datamodel.bgp.AddressFamilyCapabilities;
import org.batfish.datamodel.bgp.BgpAggregate;
import org.batfish.datamodel.bgp.BgpConfederation;
import org.batfish.datamodel.bgp.MedComparisonScope;
import org.batfish.datamodel.bgp.RouteDistinguisher;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.bgp.community.StandardCommunity;
import org.batfish.datamodel.eigrp.ClassicMetric;
import org.batfish.datamodel.eigrp.EigrpInterfaceSettings;
import org.batfish.datamodel.eigrp.EigrpMetric;
import org.batfish.datamodel.eigrp.EigrpMetricValues;
import org.batfish.datamodel.eigrp.EigrpMetricVersion;
import org.batfish.datamodel.eigrp.EigrpNeighborConfig;
import org.batfish.datamodel.eigrp.EigrpProcessMode;
import org.batfish.datamodel.eigrp.WideMetric;
import org.batfish.datamodel.isis.IsisInterfaceMode;
import org.batfish.datamodel.matchers.ConfigurationMatchers;
import org.batfish.datamodel.matchers.EigrpInterfaceSettingsMatchers;
import org.batfish.datamodel.matchers.EigrpMetricMatchers;
import org.batfish.datamodel.matchers.ExprAclLineMatchers;
import org.batfish.datamodel.matchers.HsrpGroupMatchers;
import org.batfish.datamodel.matchers.IkePhase1KeyMatchers;
import org.batfish.datamodel.matchers.IkePhase1ProposalMatchers;
import org.batfish.datamodel.matchers.IpsecPeerConfigMatchers;
import org.batfish.datamodel.matchers.IpsecPhase2PolicyMatchers;
import org.batfish.datamodel.matchers.IpsecPhase2ProposalMatchers;
import org.batfish.datamodel.matchers.RouteFilterListMatchers;
import org.batfish.datamodel.matchers.SnmpServerMatchers;
import org.batfish.datamodel.matchers.StubSettingsMatchers;
import org.batfish.datamodel.ospf.OspfArea;
import org.batfish.datamodel.ospf.OspfDefaultOriginateType;
import org.batfish.datamodel.ospf.OspfProcess;
import org.batfish.datamodel.ospf.StubType;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.route.nh.NextHopInterface;
import org.batfish.datamodel.route.nh.NextHopIp;
import org.batfish.datamodel.route.nh.NextHopVrf;
import org.batfish.datamodel.routing_policy.Environment.Direction;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.datamodel.routing_policy.communities.CommunityContext;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchExpr;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchExprEvaluator;
import org.batfish.datamodel.routing_policy.communities.CommunitySet;
import org.batfish.datamodel.routing_policy.communities.CommunitySetMatchExpr;
import org.batfish.datamodel.routing_policy.communities.CommunitySetMatchExprEvaluator;
import org.batfish.datamodel.routing_policy.expr.Conjunction;
import org.batfish.datamodel.routing_policy.expr.DestinationNetwork;
import org.batfish.datamodel.routing_policy.expr.MatchPrefixSet;
import org.batfish.datamodel.routing_policy.expr.MatchProtocol;
import org.batfish.datamodel.routing_policy.expr.NamedPrefixSet;
import org.batfish.datamodel.routing_policy.statement.If;
import org.batfish.datamodel.routing_policy.statement.SetEigrpMetric;
import org.batfish.datamodel.routing_policy.statement.Statement;
import org.batfish.datamodel.routing_policy.statement.Statements;
import org.batfish.datamodel.routing_policy.statement.TraceableStatement;
import org.batfish.datamodel.tracking.DecrementPriority;
import org.batfish.datamodel.transformation.Transformation;
import org.batfish.dataplane.ibdp.IncrementalDataPlane;
import org.batfish.grammar.silent_syntax.SilentSyntaxCollection;
import org.batfish.main.Batfish;
import org.batfish.main.BatfishTestUtils;
import org.batfish.main.TestrigText;
import org.batfish.representation.cisco.BgpAggregateIpv4Network;
import org.batfish.representation.cisco.BgpBestpathPrefixValidate;
import org.batfish.representation.cisco.BgpRedistributionPolicy;
import org.batfish.representation.cisco.CiscoConfiguration;
import org.batfish.representation.cisco.CiscoIosDynamicNat;
import org.batfish.representation.cisco.CiscoIosNat;
import org.batfish.representation.cisco.CiscoIosNat.RuleAction;
import org.batfish.representation.cisco.DeviceTrackingPolicy;
import org.batfish.representation.cisco.DeviceTrackingSecurityLevel;
import org.batfish.representation.cisco.DistributeList;
import org.batfish.representation.cisco.DistributeList.DistributeListFilterType;
import org.batfish.representation.cisco.EigrpProcess;
import org.batfish.representation.cisco.EigrpRedistributionPolicy;
import org.batfish.representation.cisco.ExpandedCommunityList;
import org.batfish.representation.cisco.ExpandedCommunityListLine;
import org.batfish.representation.cisco.ExtendedIpv6AccessListLine;
import org.batfish.representation.cisco.HsrpDecrementPriority;
import org.batfish.representation.cisco.HsrpGroup;
import org.batfish.representation.cisco.HsrpShutdown;
import org.batfish.representation.cisco.HsrpTrackAction;
import org.batfish.representation.cisco.HsrpVersion;
import org.batfish.representation.cisco.IcmpEchoSla;
import org.batfish.representation.cisco.IpSla;
import org.batfish.representation.cisco.Ipv6StaticRoute;
import org.batfish.representation.cisco.LdapServerGroup;
import org.batfish.representation.cisco.Logging;
import org.batfish.representation.cisco.LoggingHost;
import org.batfish.representation.cisco.NtpAuthenticationKey;
import org.batfish.representation.cisco.NtpAuthenticationKey.HashAlgorithm;
import org.batfish.representation.cisco.OspfNetworkType;
import org.batfish.representation.cisco.PortObjectGroup;
import org.batfish.representation.cisco.PrefixList;
import org.batfish.representation.cisco.PrefixListLine;
import org.batfish.representation.cisco.RadiusServerGroup;
import org.batfish.representation.cisco.RouteMap;
import org.batfish.representation.cisco.RouteMapClause;
import org.batfish.representation.cisco.RouteMapSetExtcommunityRtAdditiveLine;
import org.batfish.representation.cisco.RouteMapSetExtcommunityRtLine;
import org.batfish.representation.cisco.RouteMapSetIpv6NextHopLine;
import org.batfish.representation.cisco.RouteMapSetIpv6NextHopPeerAddress;
import org.batfish.representation.cisco.RouteMapSetLine;
import org.batfish.representation.cisco.RouteMapSetNextHopLine;
import org.batfish.representation.cisco.RoutingProtocolInstance;
import org.batfish.representation.cisco.StandardCommunityList;
import org.batfish.representation.cisco.StandardCommunityListLine;
import org.batfish.representation.cisco.StandardExtcommunityListLine;
import org.batfish.representation.cisco.StandardIpv6AccessListLine;
import org.batfish.representation.cisco.SyslogTransportProtocol;
import org.batfish.representation.cisco.TacacsPlusServerGroup;
import org.batfish.representation.cisco.TrackIpSla;
import org.batfish.representation.cisco.Tunnel.TunnelMode;
import org.batfish.representation.cisco.VrfAddressFamily;
import org.batfish.vendor.VendorStructureId;
import org.hamcrest.Matcher;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

/** Tests for {@link CiscoParser} and {@link CiscoControlPlaneExtractor}. */
@Execution(ExecutionMode.CONCURRENT)
final class CiscoGrammarTest {

  // TODO: confirm, link
  private static final String DEFAULT_VRF_NAME = "default";

  private static final String TESTCONFIGS_PREFIX = "org/batfish/grammar/cisco/testconfigs/";
  private static final String TESTRIGS_PREFIX = "org/batfish/grammar/cisco/testrigs/";

  @TempDir public File _folder;

  private Batfish getBatfishForConfigurationNames(String... configurationNames) throws IOException {
    String[] names =
        Arrays.stream(configurationNames).map(s -> TESTCONFIGS_PREFIX + s).toArray(String[]::new);
    return BatfishTestUtils.getBatfishForTextConfigs(_folder, names);
  }

  private CiscoConfiguration parseCiscoConfig(String hostname, ConfigurationFormat format) {
    String src = readResource(TESTCONFIGS_PREFIX + hostname, UTF_8);
    Settings settings = new Settings();
    configureBatfishTestSettings(settings);
    CiscoCombinedParser ciscoParser = new CiscoCombinedParser(src, settings);
    CiscoControlPlaneExtractor extractor =
        new CiscoControlPlaneExtractor(
            src, ciscoParser, format, new Warnings(), new SilentSyntaxCollection());
    ParserRuleContext tree =
        Batfish.parse(
            ciscoParser, new BatfishLogger(BatfishLogger.LEVELSTR_FATAL, false), settings);
    extractor.processParseTree(DUMMY_SNAPSHOT_1, tree);
    CiscoConfiguration vendorConfiguration =
        (CiscoConfiguration) extractor.getVendorConfiguration();
    vendorConfiguration.setFilename(TESTCONFIGS_PREFIX + hostname);
    return SerializationUtils.clone(vendorConfiguration);
  }

  @Test
  void testIosIpv6AclHost() {
    CiscoConfiguration c =
        parseCiscoConfig("ios-ipv6-acl-host-icmp", ConfigurationFormat.CISCO_IOS);

    List<ExtendedIpv6AccessListLine> lines = c.getExtendedIpv6Acls().get("HOSTS").getLines();
    assertThat(
        lines.stream().map(ExtendedIpv6AccessListLine::getSourceIpWildcard).toList(),
        contains(new Ip6Wildcard(Ip6.parse("2001:db8::1")), Ip6Wildcard.ANY));
    assertThat(
        lines.stream().map(ExtendedIpv6AccessListLine::getDestinationIpWildcard).toList(),
        contains(
            new Ip6Wildcard(Ip6.parse("2001:db8::2")), new Ip6Wildcard(Ip6.parse("2001:db8::2"))));

    assertThat(
        c.getStandardIpv6Acls().get("HOSTS_STANDARD").getLines().stream()
            .map(StandardIpv6AccessListLine::getIpWildcard)
            .toList(),
        contains(new Ip6Wildcard(Ip6.parse("2001:db8::3"))));
  }

  @Test
  void testIosIpv6AclIcmp() {
    CiscoConfiguration c =
        parseCiscoConfig("ios-ipv6-acl-host-icmp", ConfigurationFormat.CISCO_IOS);

    List<ExtendedIpv6AccessListLine> names = c.getExtendedIpv6Acls().get("ICMP_NAMES").getLines();
    assertThat(
        names.stream().map(l -> l.getProtocol().get()).distinct().toList(),
        contains(IpProtocol.IPV6_ICMP));
    assertThat(
        names.stream().map(l -> Arrays.asList(l.getIcmpType(), l.getIcmpCode())).toList(),
        contains(
            Arrays.asList(1, 2), // beyond-scope
            Arrays.asList(1, 3), // destination-unreachable
            Arrays.asList(129, 0), // echo-reply
            Arrays.asList(128, 0), // echo-request
            Arrays.asList(3, 0), // hop-limit
            Arrays.asList(130, null), // mld-query
            Arrays.asList(132, null), // mld-reduction
            Arrays.asList(131, null), // mld-report
            Arrays.asList(136, null), // nd-na
            Arrays.asList(135, null), // nd-ns
            Arrays.asList(2, null), // packet-too-big
            Arrays.asList(4, null), // parameter-problem
            Arrays.asList(1, 4), // port-unreachable
            Arrays.asList(3, 1), // reassembly-timeout
            Arrays.asList(137, null), // redirect
            Arrays.asList(134, null), // router-advertisement
            Arrays.asList(133, null), // router-solicitation
            Arrays.asList(3, null), // time-exceeded
            Arrays.asList(1, null))); // unreachable

    List<ExtendedIpv6AccessListLine> numbers =
        c.getExtendedIpv6Acls().get("ICMP_NUMBERS").getLines();
    assertThat(
        numbers.stream().map(l -> l.getProtocol().get()).distinct().toList(),
        contains(IpProtocol.IPV6_ICMP));
    assertThat(
        numbers.stream().map(l -> Arrays.asList(l.getIcmpType(), l.getIcmpCode())).toList(),
        contains(
            Arrays.asList(null, null),
            Arrays.asList(135, null),
            Arrays.asList(1, 4),
            Arrays.asList(136, null)));
  }

  @Test
  void testAaaNewmodel() throws IOException {
    Configuration newModelConfiguration = parseConfig("aaaNewmodel");
    boolean aaaNewmodel = newModelConfiguration.getVendorFamily().getCisco().getAaa().getNewModel();
    assertTrue(aaaNewmodel);

    Configuration noNewModelConfiguration = parseConfig("aaaNoNewmodel");
    aaaNewmodel = noNewModelConfiguration.getVendorFamily().getCisco().getAaa().getNewModel();
    assertFalse(aaaNewmodel);
  }

  @Test
  void testAaaVendorSpecificModel() throws IOException {
    CiscoConfiguration vc = parseCiscoConfig("iosAaaVsModel", ConfigurationFormat.CISCO_IOS);

    assertThat(vc.getAaa(), notNullValue());
    assertTrue(vc.getAaa().getNewModel());

    assertThat(vc.getAaa().getAuthentication(), notNullValue());
    assertThat(vc.getAaa().getAuthentication().getLogin(), notNullValue());
    assertThat(
        vc.getAaa().getAuthentication().getLogin().getLists(),
        allOf(hasKey("default"), hasKey("MYLIST")));
    assertTrue(vc.getAaa().getAuthentication().getLogin().getPrivilegeMode());
    assertThat(
        vc.getAaa().getAuthentication().getLogin().getLists().get("default").getMethods(),
        contains(GROUP_USER_DEFINED, LOCAL));

    assertThat(vc.getAaa().getAccounting(), notNullValue());
    assertThat(vc.getAaa().getAccounting().getDefault(), notNullValue());
    assertThat(
        vc.getAaa().getAccounting().getDefault().getGroups(), contains("myGroup1", "myGroup2"));
    assertThat(vc.getAaa().getAccounting().getDefault().getLocal(), equalTo(true));
    assertThat(vc.getAaa().getAccounting().getCommands(), hasKey("15"));

    assertThat(vc.getEnableSecret(), notNullValue());

    assertThat(vc.getUsers(), allOf(hasKey("admin"), hasKey("operator")));
    assertThat(vc.getUsers().get("admin").getPassword(), notNullValue());
    assertThat(vc.getUsers().get("admin").getRole(), nullValue());
    assertThat(vc.getUsers().get("operator").getRole(), equalTo("network-operator"));

    // After conversion, the vendor_family model is reconstructed from the vendor-specific model.
    org.batfish.datamodel.vendor_family.cisco.CiscoFamily viCisco =
        parseConfig("iosAaaVsModel").getVendorFamily().getCisco();
    assertTrue(viCisco.getAaa().getNewModel());
    assertThat(viCisco.getAaa().getAuthentication(), notNullValue());
    assertThat(viCisco.getAaa().getAuthentication().getLogin(), notNullValue());
    assertThat(
        viCisco.getAaa().getAuthentication().getLogin().getLists(),
        allOf(hasKey("default"), hasKey("MYLIST")));
    assertTrue(viCisco.getAaa().getAuthentication().getLogin().getPrivilegeMode());
    assertThat(
        viCisco.getAaa().getAuthentication().getLogin().getLists().get("default").getMethods(),
        contains(GROUP_USER_DEFINED, LOCAL));
    assertThat(
        viCisco.getAaa().getAccounting().getDefault().getGroups(),
        contains("myGroup1", "myGroup2"));
    assertThat(viCisco.getAaa().getAccounting().getDefault().getLocal(), equalTo(true));
    assertThat(viCisco.getAaa().getAccounting().getCommands(), hasKey("15"));
    assertThat(viCisco.getUsers(), allOf(hasKey("admin"), hasKey("operator")));
    assertThat(viCisco.getUsers().get("operator").getRole(), equalTo("network-operator"));
    assertThat(viCisco.getEnableSecret(), notNullValue());
  }

  @Test
  void testEncoding() throws IOException {
    // Don't crash with lexer error
    parseConfig("encoding_test");
  }

  @Test
  void testCryptoParsing() throws IOException {
    // Don't crash
    parseConfig("ios-xe-crypto-parsing");
  }

  /**
   * Per-line AAA accounting must not swallow the sub-commands that follow it.
   *
   * <p>Real IOS renders {@code accounting commands <level> <method-list>} and {@code accounting
   * connection <method-list>}; neither was accepted, so the parser error-recovered by skipping to
   * the next top-level statement and silently dropped every later sub-command in the block. {@code
   * transport input} is usually last, so the lines came out with no transport at all -- reported as
   * though the device had never named one, rather than carrying the restriction it actually has.
   * Ordering is load-bearing in this fixture: a transport named BEFORE the accounting sub-command
   * survived even when the rule was broken.
   */
  @Test
  void testLineAccountingDoesNotDropLaterSubcommands() throws IOException {
    SortedMap<String, Line> lines =
        parseConfig("ios-line-accounting").getVendorFamily().getCisco().getLines();

    assertThat(lines.get("vty0").getTransportInput(), contains("ssh"));
    assertThat(lines.get("vty4").getTransportInput(), contains("ssh"));
    assertThat(lines.get("vty5").getTransportInput(), contains("ssh"));
    assertThat(lines.get("vty15").getTransportInput(), contains("ssh"));
    assertThat(lines.get("con0").getTransportInput(), contains("none"));
    assertThat(lines.get("aux0").getTransportInput(), contains("ssh"));
    // An async line, where dropping the transport loses a real telnet listener instead of
    // inventing one.
    assertThat(lines.get("<UNNAMED>0/0/0").getTransportInput(), contains("telnet"));
  }

  @Test
  void testLineAuthenticationMethods() throws IOException {
    // test IOS
    Configuration iosConfiguration = parseConfig("aaaAuthenticationIos");
    SortedMap<String, Line> iosLines = iosConfiguration.getVendorFamily().getCisco().getLines();

    assertThat(iosLines.get("con0"), hasAuthenticationLoginList(hasMethod(GROUP_TACACS)));
    assertThat(iosLines.get("con0"), hasAuthenticationLoginList(hasMethod(KRB5)));
    assertThat(iosLines.get("con0"), hasAuthenticationLoginList(hasMethod(LOCAL_CASE)));
    assertThat(iosLines.get("con0"), hasAuthenticationLoginList(hasMethod(LOCAL)));

    assertThat(iosLines.get("vty0"), hasAuthenticationLoginList(hasMethod(KRB5_TELNET)));
    assertThat(iosLines.get("vty0"), hasAuthenticationLoginList(hasMethod(GROUP_RADIUS)));
    assertThat(iosLines.get("vty0"), hasAuthenticationLoginList(hasMethod(ENABLE)));

    assertThat(iosLines.get("aux0"), hasAuthenticationLoginList(hasMethod(GROUP_USER_DEFINED)));
    assertThat(iosLines.get("aux0"), hasAuthenticationLoginList(hasMethod(LINE)));
    assertThat(iosLines.get("aux0"), hasAuthenticationLoginList(hasMethod(NONE)));
  }

  @Test
  void testMplsReferences() throws IOException {
    String hostname = "mpls_references";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    batfish.loadConfigurations(batfish.getSnapshot());
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(
        ccae, hasNumReferrers("configs/" + hostname, IPV4_ACCESS_LIST_STANDARD, "MPLS_ACL", 1));
  }

  @Test
  void testAaaAuthenticationLogin() throws IOException {
    // test IOS config
    Configuration aaaAuthIosConfiguration = parseConfig("aaaAuthenticationIos");
    SortedMap<String, Line> iosLines =
        aaaAuthIosConfiguration.getVendorFamily().getCisco().getLines();
    for (Line line : iosLines.values()) {
      if (line.getLineType() == LineType.AUX) {
        assertThat(line, not(requiresAuthentication()));
      } else {
        assertThat(line, requiresAuthentication());
      }
    }
    assertThat(
        aaaAuthIosConfiguration,
        hasVendorFamily(
            hasCisco(
                hasAaa(
                    hasAuthentication(
                        hasLogin(hasListForKey(hasMethod(GROUP_TACACS), "default")))))));
    assertThat(
        aaaAuthIosConfiguration,
        hasVendorFamily(
            hasCisco(
                hasAaa(hasAuthentication(hasLogin(hasListForKey(hasMethod(LOCAL), "default")))))));
    assertThat(
        aaaAuthIosConfiguration,
        hasVendorFamily(
            hasCisco(
                hasAaa(
                    hasAuthentication(
                        hasLogin(hasListForKey(not(hasMethod(GROUP_RADIUS)), "default")))))));
    assertThat(
        aaaAuthIosConfiguration,
        hasVendorFamily(
            hasCisco(
                hasAaa(
                    hasAuthentication(
                        hasLogin(not(hasListForKey(hasMethod(GROUP_TACACS), "ssh"))))))));
    // test IOS config with no default login list defined
    Configuration aaaAuthIosConfigNoDefault = parseConfig("aaaAuthenticationIosNoDefault");
    SortedMap<String, Line> iosNoDefaultLines =
        aaaAuthIosConfigNoDefault.getVendorFamily().getCisco().getLines();
    for (Line line : iosNoDefaultLines.values()) {
      if (line.getLineType() == LineType.AUX || line.getLineType() == LineType.CON) {
        assertThat(line, not(requiresAuthentication()));
      } else {
        assertThat(line, requiresAuthentication());
      }
    }
  }

  @Test
  void testAaaGroupServer() throws IOException {
    String hostname = "ios-aaa-group-server";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    CiscoConfiguration vc =
        (CiscoConfiguration) batfish.loadVendorConfigurations(batfish.getSnapshot()).get(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(vc.getAaaServerGroups().get("ldap_group"), instanceOf(LdapServerGroup.class));
    assertThat(vc.getAaaServerGroups().get("radius_group"), instanceOf(RadiusServerGroup.class));
    assertThat(
        vc.getAaaServerGroups().get("tacacs_group"), instanceOf(TacacsPlusServerGroup.class));

    assertEquals(
        ImmutableList.of("192.168.2.1", "192.168.2.2"),
        vc.getAaaServerGroups().get("ldap_group").getServers());
    assertEquals(
        ImmutableList.of("192.168.3.1"), vc.getAaaServerGroups().get("radius_group").getServers());
    assertEquals(
        ImmutableList.of("10.1.1.1", "192.168.1.1"),
        vc.getAaaServerGroups().get("tacacs_group").getServers());
    assertEquals(
        ImmutableList.of("10.2.2.2"),
        vc.getAaaServerGroups().get("tacacs_group").getPrivateServers());

    assertThat(ccae, hasDefinedStructure(filename, TACACS_SERVER, "192.168.1.1"));
    assertThat(ccae, hasDefinedStructure(filename, AAA_SERVER_GROUP_LDAP, "ldap_group"));
    assertThat(ccae, hasDefinedStructure(filename, AAA_SERVER_GROUP_RADIUS, "radius_group"));
    assertThat(ccae, hasDefinedStructure(filename, AAA_SERVER_GROUP_TACACS_PLUS, "tacacs_group"));
    assertThat(ccae, hasNumReferrers(filename, AAA_SERVER_GROUP_TACACS_PLUS, "tacacs_group", 9));

    assertThat(ccae, hasUndefinedReference(filename, TACACS_SERVER, "10.1.1.1"));
    assertThat(ccae, hasNumReferrers(filename, TACACS_SERVER, "192.168.1.1", 2));

    // global and group-level tacacs servers must be included; radius and ldap servers shouldn't be
    assertThat(
        c.getTacacsServers(), equalTo(ImmutableSet.of("192.168.1.1", "10.1.1.1", "10.2.2.2")));
  }

  @Test
  void testAGAclReferrers() throws IOException {
    String filename = "configs/iosAccessGroupAcl";
    String testrigName = "access-group-acl";
    List<String> configurationNames = ImmutableList.of("iosAccessGroupAcl");

    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // check expected references for {mac,ip}_acl{_unused,}
    assertThat(ccae, hasNumReferrers(filename, MAC_ACCESS_LIST, "mac_acl_unused", 0));
    assertThat(ccae, hasNumReferrers(filename, MAC_ACCESS_LIST, "mac_acl", 1));
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_EXTENDED, "ip_acl_unused", 0));
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_EXTENDED, "ip_acl", 1));
  }

  @Test
  void testAGAclUndefined() throws IOException {
    String filename = "configs/iosAccessGroupAcl";
    String testrigName = "access-group-acl";
    List<String> configurationNames = ImmutableList.of("iosAccessGroupAcl");

    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);

    SortedMap<String, SortedMap<String, SortedMap<String, SortedMap<String, SortedSet<Integer>>>>>
        undefinedReferences =
            batfish
                .loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot())
                .getUndefinedReferences();

    // only mac_acl_udef and ip_acl_udef should be undefined references
    assertThat(undefinedReferences, hasKey(filename));
    SortedMap<String, SortedMap<String, SortedMap<String, SortedSet<Integer>>>> byHost =
        undefinedReferences.get(filename);
    assertThat(byHost, hasKey(ACCESS_LIST.getDescription()));
    SortedMap<String, SortedMap<String, SortedSet<Integer>>> byType =
        byHost.get(ACCESS_LIST.getDescription());

    assertThat(byType.keySet(), hasSize(2));
    assertThat(byType, hasKey("ip_acl_udef"));
    assertThat(byType, hasKey("mac_acl_udef"));
  }

  @Test
  void testIosBgpExtcommunityParsing() throws IOException {
    CiscoConfiguration c = parseCiscoConfig("ios-bgp-extcommunity", ConfigurationFormat.CISCO_IOS);
    ConvertConfigurationAnswerElement ccae = new ConvertConfigurationAnswerElement();
    c.getStructureManager().saveInto(ccae, c.getFilename());
    c.setWarnings(new Warnings(true, true, true));
    assertThat(
        ccae, hasDefinedStructure(c.getFilename(), EXTCOMMUNITY_LIST_STANDARD, "COM_WITH_RT"));
    assertThat(
        ccae,
        hasReferencedStructure(
            c.getFilename(), EXTCOMMUNITY_LIST, "COM_WITH_RT", ROUTE_MAP_MATCH_EXTCOMMUNITY));
    // convert to mark structures.
    c.toVendorIndependentConfigurations();
    assertThat(
        ccae, hasNumReferrers(c.getFilename(), EXTCOMMUNITY_LIST_STANDARD, "COM_WITH_RT", 1));
  }

  @Test
  void testIosUnicodeConversion() throws IOException {
    Configuration c = parseConfig("ios-unicode");
    assertThat(c, hasInterface("GigabitEthernet0/0", hasAddress("10.0.0.1/24")));
  }

  @Test
  void testIosUnicodeBomConversion() throws IOException {
    Configuration c = parseConfig("ios-unicode-bom");
    assertThat(c, hasInterface("GigabitEthernet0/0", hasAddress("10.0.0.1/24")));
  }

  @Test
  void testIosLineParsing() {
    assertNotNull(parseCiscoConfig("ios-line", null));
  }

  @Test
  void testIosLoggingExtraction() {
    CiscoConfiguration vc = parseCiscoConfig("ios-logging", ConfigurationFormat.CISCO_IOS);
    Logging logging = vc.getIosLogging();

    assertThat(logging.getFacility(), equalTo("local7"));
    assertThat(logging.getTrapSeverity(), equalTo("notifications"));
    assertThat(logging.getTrapSeverityNum(), equalTo(5));

    assertThat(logging.getBufferedDiscriminator(), equalTo("MYDISC"));
    assertThat(logging.getBufferedSize(), equalTo(32768));
    assertThat(logging.getBufferedSeverity(), equalTo("warnings"));
    assertThat(logging.getBufferedSeverityNum(), equalTo(4));

    Map<String, LoggingHost> hosts = logging.getHosts();
    assertThat(
        hosts.keySet(),
        containsInAnyOrder(
            "10.1.1.100", "10.1.1.101", "10.1.1.102", "10.1.1.103", "10.1.1.104", "2001::1:1"));

    LoggingHost tcpHost = hosts.get("10.1.1.100");
    assertThat(tcpHost.getTransport(), equalTo(SyslogTransportProtocol.TCP));
    assertThat(tcpHost.getPort(), equalTo(6514));

    LoggingHost udpHost = hosts.get("10.1.1.101");
    assertThat(udpHost.getTransport(), equalTo(SyslogTransportProtocol.UDP));
    assertThat(udpHost.getPort(), equalTo(514)); // default UDP port

    LoggingHost bareHost = hosts.get("10.1.1.102");
    assertThat(bareHost.getTransport(), equalTo(SyslogTransportProtocol.UDP)); // default protocol
    assertThat(bareHost.getPort(), equalTo(514)); // default UDP port

    // vrf is parsed but not extracted; the host still appears with default transport/port.
    LoggingHost vrfHost = hosts.get("10.1.1.103");
    assertThat(vrfHost.getTransport(), equalTo(SyslogTransportProtocol.UDP)); // default protocol
    assertThat(vrfHost.getPort(), equalTo(514)); // default UDP port

    LoggingHost fullHost = hosts.get("10.1.1.104");
    assertThat(fullHost.getTransport(), equalTo(SyslogTransportProtocol.TCP));
    assertThat(fullHost.getPort(), equalTo(10));

    LoggingHost ipv6Host = hosts.get("2001::1:1");
    assertThat(ipv6Host.getTransport(), equalTo(SyslogTransportProtocol.TCP));
    assertThat(ipv6Host.getPort(), equalTo(601));
  }

  @Test
  void testIosNtpExtraction() {
    CiscoConfiguration vc = parseCiscoConfig("ios-ntp", ConfigurationFormat.CISCO_IOS);

    assertTrue(vc.getNtpAuthenticate());

    assertThat(vc.getNtpAuthenticationKeys(), hasKeys(1, 2, 3, 42));

    NtpAuthenticationKey key1 = vc.getNtpAuthenticationKeys().get(1);
    assertThat(key1.getHashAlgorithm(), equalTo(HashAlgorithm.MD5));
    assertThat(key1.getValue(), equalTo("aNiceKey"));

    NtpAuthenticationKey key2 = vc.getNtpAuthenticationKeys().get(2);
    assertThat(key2.getHashAlgorithm(), equalTo(HashAlgorithm.CMAC_AES_128));
    assertThat(key2.getValue(), equalTo("aCmacKey"));

    NtpAuthenticationKey key3 = vc.getNtpAuthenticationKeys().get(3);
    assertThat(key3.getHashAlgorithm(), equalTo(HashAlgorithm.HMAC_SHA1));
    assertThat(key3.getValue(), equalTo("aSha1Key"));

    NtpAuthenticationKey key42 = vc.getNtpAuthenticationKeys().get(42);
    assertThat(key42.getHashAlgorithm(), equalTo(HashAlgorithm.HMAC_SHA2_256));
    assertThat(key42.getValue(), equalTo("aSha2Key"));

    // `ntp trusted-key 0` parses as a uint16 but is out of the valid NTP key range (1-65535), so it
    // is dropped with a warning and never added to the trusted-key set.
    assertThat(
        vc.getNtpTrustedKeys(),
        equalTo(IntegerSpace.builder().including(1).including(Range.closed(10, 12)).build()));

    assertThat(vc.getNtpServers(), hasKeys("10.1.1.10", "10.1.1.11", "10.1.1.12"));

    assertThat(vc.getNtpServers().get("10.1.1.10").getKey(), equalTo(1));
    assertThat(vc.getNtpServers().get("10.1.1.11").getKey(), nullValue());
    assertThat(vc.getNtpServers().get("10.1.1.12").getKey(), equalTo(42));

    assertTrue(vc.isNtpServerAuthenticated("10.1.1.10"));
    assertFalse(vc.isNtpServerAuthenticated("10.1.1.11"));
    assertFalse(vc.isNtpServerAuthenticated("10.1.1.12"));
  }

  @Test
  void testIosNtpNoAuthenticateExtraction() {
    CiscoConfiguration vc =
        parseCiscoConfig("ios-ntp-no-authenticate", ConfigurationFormat.CISCO_IOS);

    assertFalse(vc.getNtpAuthenticate());

    // `ntp trusted-key 5 - 8` should expand to the inclusive range 5-8.
    IntegerSpace trustedKeys = vc.getNtpTrustedKeys();
    assertThat(trustedKeys, equalTo(IntegerSpace.of(Range.closed(5, 8))));
    assertThat(trustedKeys.contains(4), equalTo(false));
    assertThat(trustedKeys.contains(5), equalTo(true));
    assertThat(trustedKeys.contains(8), equalTo(true));
    assertThat(trustedKeys.contains(9), equalTo(false));

    assertThat(vc.getNtpServers(), hasKeys("10.1.1.20", "10.1.1.21"));
    assertThat(vc.getNtpServers().get("10.1.1.20").getKey(), equalTo(6));
    assertThat(vc.getNtpServers().get("10.1.1.21").getKey(), equalTo(9));

    // Key 6 is defined and falls within the trusted range 5-8, but `ntp authenticate` is off, so
    // the server is not authenticated.
    assertFalse(vc.isNtpServerAuthenticated("10.1.1.20"));
    // Key 9 is outside the trusted range and undefined.
    assertFalse(vc.isNtpServerAuthenticated("10.1.1.21"));
  }

  @Test
  void testIosEncapsulationVlanExtraction() {
    CiscoConfiguration vc =
        parseCiscoConfig("ios-encapsulation-vlan", ConfigurationFormat.CISCO_IOS);
    assertThat(
        vc.getInterfaces().get("GigabitEthernet0/1.203").getEncapsulationVlan(), equalTo(203));
  }

  @Test
  void testIosEncapsulationVlanConversion() throws IOException {
    Configuration c = parseConfig("ios-encapsulation-vlan");
    assertThat(c, hasInterface("GigabitEthernet0/1.203", hasEncapsulationVlan(203)));
  }

  @Test
  void testIosLoggingOnDefault() throws IOException {
    Configuration loggingOnOmitted = parseConfig("iosLoggingOnOmitted");
    assertThat(loggingOnOmitted, hasVendorFamily(hasCisco(hasLogging(isOn()))));
  }

  @Test
  void testIosAccessVlan() throws IOException {
    String hostname = "ios-access-vlan";
    Configuration c = parseConfig(hostname);

    assertThat(c, hasInterface("Ethernet1", hasAccessVlan(1)));
    assertThat(c, hasInterface("Ethernet2", hasAccessVlan(3)));
    assertThat(c, hasInterface("Ethernet3", hasAccessVlan(nullValue())));
    assertThat(c, hasInterface("Ethernet4", hasAccessVlan(nullValue())));
  }

  @Test
  void testIosAccessSessionPortControl() throws IOException {
    String hostname = "ios-access-session-port-control";
    Configuration c = parseConfig(hostname);

    assertThat(c, hasInterface("GigabitEthernet1/0/1", isActive()));
    assertThat(c, hasInterface("GigabitEthernet1/0/2", isActive()));
    assertThat(c, hasInterface("GigabitEthernet1/0/3", isActive()));
  }

  @Test
  void testIosAclInRouteMap() throws IOException {
    String hostname = "ios-acl-in-routemap";
    Configuration c = parseConfig(hostname);
    assertThat(c, hasRouteFilterList("10", permits(Prefix.parse("10.0.0.0/8"))));
    assertThat(c, hasRouteFilterList("10", permits(Prefix.parse("10.1.0.0/16"))));
    // NB this route-map permits /7 because matching standard ip access-list on a network
    // is just matching the network address against the src IP.
    assertThat(c, hasRouteFilterList("10", permits(Prefix.parse("10.0.0.0/7"))));
    assertThat(
        c, hasRouteFilterList("10", RouteFilterListMatchers.rejects(Prefix.parse("11.0.0.0/8"))));
    assertThat(
        c,
        hasIpAccessList(
            "10",
            accepts(
                Flow.builder()
                    .setSrcIp(Ip.parse("10.1.1.1"))
                    .setDstIp(Ip.parse("11.1.1.1"))
                    .setIngressNode(hostname)
                    .build(),
                "Ethernet1",
                c)));
    assertThat(
        c,
        hasIpAccessList(
            "10",
            rejects(
                Flow.builder()
                    .setSrcIp(Ip.parse("11.1.1.1"))
                    .setDstIp(Ip.parse("10.1.1.1"))
                    .setIngressNode(hostname)
                    .build(),
                "Ethernet1",
                c)));
  }

  @Test
  void testIosBanner() throws IOException {
    Configuration c = parseConfig("ios_banner");
    assertThat(
        c.getVendorFamily().getCisco().getBanners(),
        equalTo(
            ImmutableMap.of(
                "exec",
                "First line.\nSecond line, with no ignored text.",
                "login",
                "First line.\nSecond line.")));
  }

  @Test
  void testIosRipPassive() throws IOException {
    Configuration c = parseConfig("ios-rip-passive");

    String iface1 = "Ethernet0";
    String iface2 = "Ethernet1";
    Map<String, Interface> ifaces = c.getAllInterfaces();
    assertThat(ifaces, hasKeys(iface1, iface2));

    assertThat(ifaces.get(iface1).getRipPassive(), equalTo(true));
    assertThat(ifaces.get(iface2).getRipPassive(), equalTo(false));
  }

  @Test
  void testIosAclObjectGroup() throws IOException {
    String hostname = "ios-acl-object-group";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    /*
     * The produced ACL should permit if source matchers object-group ogn1, destination matches
     * ogn2, and service matches ogs1.
     */
    assertThat(
        c,
        hasIpAccessList(
            "acl1",
            hasLines(
                hasItem(
                    hasMatchCondition(
                        isAndMatchExprThat(
                            hasConjuncts(
                                containsInAnyOrder(
                                    equalTo(
                                        matchDst(
                                            new IpSpaceReference(
                                                "ogn2", "Match network object-group: 'ogn2'"))),
                                    equalTo(
                                        matchSrc(
                                            new IpSpaceReference(
                                                "ogn1", "Match network object-group: 'ogn1'"))),
                                    isPermittedByAclThat(
                                        hasAclName(
                                            computeServiceObjectGroupAclName("ogs1")))))))))));

    /*
     * We expect only object-groups ogsunused1, ognunused1 to have zero referrers
     */
    assertThat(ccae, hasNumReferrers(filename, SERVICE_OBJECT_GROUP, "ogs1", 1));
    assertThat(ccae, hasNumReferrers(filename, NETWORK_OBJECT_GROUP, "ogn1", 1));
    assertThat(ccae, hasNumReferrers(filename, NETWORK_OBJECT_GROUP, "ogn2", 1));
    assertThat(ccae, hasNumReferrers(filename, SERVICE_OBJECT_GROUP, "ogsunused1", 0));
    assertThat(ccae, hasNumReferrers(filename, NETWORK_OBJECT_GROUP, "ognunused1", 0));

    /*
     * We expect undefined references only to object-groups ogsfake, ognfake1, ognfake2
     */
    assertThat(ccae, not(hasUndefinedReference(filename, SERVICE_OBJECT_GROUP, "ogs1")));
    assertThat(ccae, not(hasUndefinedReference(filename, NETWORK_OBJECT_GROUP, "ogn1")));
    assertThat(ccae, not(hasUndefinedReference(filename, NETWORK_OBJECT_GROUP, "ogn2")));
    assertThat(
        ccae,
        hasUndefinedReference(
            filename,
            PROTOCOL_OR_SERVICE_OBJECT_GROUP,
            "ogsfake",
            EXTENDED_ACCESS_LIST_PROTOCOL_OR_SERVICE_OBJECT_GROUP));
    assertThat(
        ccae,
        hasUndefinedReference(
            filename, NETWORK_OBJECT_GROUP, "ognfake2", EXTENDED_ACCESS_LIST_NETWORK_OBJECT_GROUP));
    assertThat(
        ccae,
        hasUndefinedReference(
            filename, NETWORK_OBJECT_GROUP, "ognfake1", EXTENDED_ACCESS_LIST_NETWORK_OBJECT_GROUP));
  }

  @Test
  void testIosAclReferences() throws IOException {
    String hostname = "ios-acl";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // Confirm reference counts are correct for ACLs
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_EXTENDED, "AL", 2));
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_EXTENDED, "AL_IF", 2));
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_STANDARD, "10", 0));
    assertThat(ccae, hasNumReferrers(filename, IPV6_ACCESS_LIST_EXTENDED, "AL6", 1));
    assertThat(ccae, hasNumReferrers(filename, IPV6_ACCESS_LIST_STANDARD, "AL6_UNUSED", 0));

    // Confirm undefined references are detected
    assertThat(
        ccae,
        hasUndefinedReference(
            filename, IPV4_ACCESS_LIST, "AL_UNDEF", ROUTE_MAP_MATCH_IPV4_ACCESS_LIST));
    assertThat(
        ccae,
        hasUndefinedReference(
            filename, IPV6_ACCESS_LIST, "AL6_UNDEF", ROUTE_MAP_MATCH_IPV6_ACCESS_LIST));
  }

  @Test
  void testIosAclLineVsids() throws IOException {
    String hostname = "ios-acl";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);

    // standard
    {
      IpAccessList acl = c.getIpAccessLists().get("AL_standard");
      AclLine line = acl.getLines().get(0);
      assertEquals(
          Optional.of(
              new VendorStructureId(
                  filename,
                  IPV4_ACCESS_LIST_STANDARD_LINE.getDescription(),
                  aclLineStructureName(acl.getName(), line.getName()))),
          line.getVendorStructureId());
    }

    // extended
    {
      IpAccessList acl = c.getIpAccessLists().get("AL_extended");
      AclLine line = acl.getLines().get(0);
      assertEquals(
          Optional.of(
              new VendorStructureId(
                  filename,
                  IPV4_ACCESS_LIST_EXTENDED_LINE.getDescription(),
                  aclLineStructureName(acl.getName(), line.getName()))),
          line.getVendorStructureId());
    }
  }

  @Test
  void testIosBfdTemplate() throws IOException {
    String hostname = "ios-bfd-template";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(ccae, hasNumReferrers(filename, BFD_TEMPLATE, "bfd-template-unused", 0));
    assertThat(ccae, hasNumReferrers(filename, BFD_TEMPLATE, "bfd-template-used", 1));
    assertThat(
        ccae,
        hasUndefinedReference(
            filename, BFD_TEMPLATE, "bfd-template-undefined", INTERFACE_BFD_TEMPLATE));
  }

  @Test
  void testIosBgpConfedExtraction() {
    CiscoConfiguration c = parseCiscoConfig("ios-bgp-confed", ConfigurationFormat.CISCO_IOS);
    org.batfish.representation.cisco.BgpProcess p = c.getDefaultVrf().getBgpProcess();
    assertThat(p, notNullValue());
    assertThat(p.getConfederation(), equalTo(65100L));
    assertThat(p.getConfederationMembers(), contains(65134L));
  }

  @Test
  void testIosBgpConfedConversion() throws IOException {
    Configuration c = parseConfig("ios-bgp-confed");
    BgpProcess p = c.getDefaultVrf().getBgpProcess();
    assertThat(p, notNullValue());
    assertThat(p.getConfederation(), equalTo(new BgpConfederation(65100, ImmutableSet.of(65134L))));
    {
      assertThat(p.getActiveNeighbors(), hasKey(Ip.parse("192.168.123.2")));
      BgpActivePeerConfig neighbor = p.getActiveNeighbors().get(Ip.parse("192.168.123.2"));
      assertThat(neighbor.getConfederationAsn(), equalTo(65100L));
      assertThat(neighbor.getLocalAs(), equalTo(65112L));
      assertThat(neighbor.getRemoteAsns().enumerate(), contains(65112L));
    }
    {
      assertThat(p.getActiveNeighbors(), hasKey(Ip.parse("192.168.123.3")));
      BgpActivePeerConfig neighbor = p.getActiveNeighbors().get(Ip.parse("192.168.123.3"));
      assertThat(neighbor.getConfederationAsn(), equalTo(65100L));
      assertThat(neighbor.getLocalAs(), equalTo(65112L));
      assertThat(neighbor.getRemoteAsns().enumerate(), contains(65134L));
    }
  }

  @Test
  void testBgpDefaultInformationOriginate() throws IOException {
    /*
     * Default-information originate is required for default routes to be redistributed into BGP via
     * redistribute statements. It does not affect routes added to BGP via network statements.
     *
     * Config contains four VRFs, each of which contains a static default route.
     * - VRF1 redistributes static and has default-information originate configured.
     * - VRF2 redistributes static, but does not have default-information originate.
     * - VRF3 has default-information originate, but does not redistribute static.
     * - VRF4 has a network statement for 0.0.0.0/0 and does not have default-information originate.
     *
     * VRFs 1 and 4 should have a redistributed BGP default route.
     */
    String hostname = "bgp-default-information-originate";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    batfish.computeDataPlane(batfish.getSnapshot());
    DataPlane dp = batfish.loadDataPlane(batfish.getSnapshot());

    // Sanity check: All VRFs' main RIBs should contain static default routes
    Matcher<Iterable<? extends AbstractRouteDecorator>> containsStaticDefaultRoute =
        contains(allOf(hasPrefix(Prefix.ZERO), hasProtocol(RoutingProtocol.STATIC)));
    assertThat(dp.getRibs().get(hostname, "VRF1").getRoutes(), containsStaticDefaultRoute);
    assertThat(dp.getRibs().get(hostname, "VRF2").getRoutes(), containsStaticDefaultRoute);
    assertThat(dp.getRibs().get(hostname, "VRF3").getRoutes(), containsStaticDefaultRoute);
    assertThat(dp.getRibs().get(hostname, "VRF4").getRoutes(), containsStaticDefaultRoute);

    // Only VRF1 and VRF4 should have default route in BGP
    Set<Bgpv4Route> vrf1BgpRoutes = dp.getBgpRoutes().get(hostname, "VRF1");
    Set<Bgpv4Route> vrf2BgpRoutes = dp.getBgpRoutes().get(hostname, "VRF2");
    Set<Bgpv4Route> vrf3BgpRoutes = dp.getBgpRoutes().get(hostname, "VRF3");
    Set<Bgpv4Route> vrf4BgpRoutes = dp.getBgpRoutes().get(hostname, "VRF4");
    assertThat(vrf1BgpRoutes, hasItem(hasPrefix(Prefix.ZERO)));
    assertThat(vrf2BgpRoutes, empty());
    assertThat(vrf3BgpRoutes, empty());
    assertThat(vrf4BgpRoutes, hasItem(hasPrefix(Prefix.ZERO)));
  }

  @Test
  void testIosBgpEnforceAsExtraction() {
    {
      CiscoConfiguration c =
          parseCiscoConfig("ios-bgp-enforce-first-as-disabled", ConfigurationFormat.CISCO_IOS);
      org.batfish.representation.cisco.BgpProcess p = c.getDefaultVrf().getBgpProcess();
      assertThat(p, notNullValue());
      assertThat(p.getEnforceFirstAs(), equalTo(Boolean.FALSE));
    }
    {
      CiscoConfiguration c =
          parseCiscoConfig("ios-bgp-enforce-first-as-explicit", ConfigurationFormat.CISCO_IOS);
      org.batfish.representation.cisco.BgpProcess p = c.getDefaultVrf().getBgpProcess();
      assertThat(p, notNullValue());
      assertThat(p.getEnforceFirstAs(), equalTo(Boolean.TRUE));
    }
    {
      CiscoConfiguration c =
          parseCiscoConfig("ios-bgp-enforce-first-as-default", ConfigurationFormat.CISCO_IOS);
      org.batfish.representation.cisco.BgpProcess p = c.getDefaultVrf().getBgpProcess();
      assertThat(p, notNullValue());
      assertThat(p.getEnforceFirstAs(), nullValue());
    }
  }

  @Test
  void testIosBgpEnforceAsConversion() throws IOException {
    Ip ip = Ip.parse("1.2.3.4");
    {
      Configuration c = parseConfig("ios-bgp-enforce-first-as-disabled");
      BgpProcess p = c.getDefaultVrf().getBgpProcess();
      assertThat(p, notNullValue());
      assertThat(p.getActiveNeighbors(), hasKeys(ip));
      BgpActivePeerConfig n = p.getActiveNeighbors().get(ip);
      assertFalse(n.getEnforceFirstAs());
    }
    {
      Configuration c = parseConfig("ios-bgp-enforce-first-as-explicit");
      BgpProcess p = c.getDefaultVrf().getBgpProcess();
      assertThat(p, notNullValue());
      assertThat(p.getActiveNeighbors(), hasKeys(ip));
      BgpActivePeerConfig n = p.getActiveNeighbors().get(ip);
      assertTrue(n.getEnforceFirstAs());
    }
    {
      Configuration c = parseConfig("ios-bgp-enforce-first-as-default");
      BgpProcess p = c.getDefaultVrf().getBgpProcess();
      assertThat(p, notNullValue());
      assertThat(p.getActiveNeighbors(), hasKeys(ip));
      BgpActivePeerConfig n = p.getActiveNeighbors().get(ip);
      assertTrue(n.getEnforceFirstAs());
    }
  }

  @Test
  void testIosBgpPrefixListReferences() throws IOException {
    String hostname = "ios_bgp_prefix_list_references";
    String filename = String.format("configs/%s", hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(ccae, hasNumReferrers(filename, PREFIX_LIST, "pl4in", 1));
    assertThat(ccae, hasNumReferrers(filename, PREFIX_LIST, "pl4out", 1));
    assertThat(ccae, hasNumReferrers(filename, PREFIX6_LIST, "pl6in", 1));
    assertThat(ccae, hasNumReferrers(filename, PREFIX6_LIST, "pl6out", 1));
  }

  @Test
  void testBgpRedistributionWithRouteMap() throws IOException {
    /*
     Config contains two VRFs, each of which has a static route for 1.1.1.1/32. Both VRFs redistribute
     static routes into BGP with a route-map. The redistribution route-map in VRF1 permits 1.1.1.1/32,
     so we should see it as a local route in VRF1's BGP RIB. The redistribution route-map in VRF2 is
     undefined, so VRF2's BGP RIB should be empty.
    */
    String hostname = "bgp_redistribution_with_route_map";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    batfish.computeDataPlane(batfish.getSnapshot());
    DataPlane dp = batfish.loadDataPlane(batfish.getSnapshot());
    Prefix staticPrefix = Prefix.parse("1.1.1.1/32");

    // Sanity check: Both VRFs' main RIBs should contain the static route to 1.1.1.1/32
    Set<AbstractRoute> vrf1Routes = dp.getRibs().get(hostname, "VRF1").getRoutes();
    Set<AbstractRoute> vrf2Routes = dp.getRibs().get(hostname, "VRF2").getRoutes();
    assertThat(
        vrf1Routes, hasItem(allOf(hasPrefix(staticPrefix), hasProtocol(RoutingProtocol.STATIC))));
    assertThat(
        vrf2Routes, hasItem(allOf(hasPrefix(staticPrefix), hasProtocol(RoutingProtocol.STATIC))));

    // Only VRF1 should have 1.1.1.1/32 in BGP
    Set<Bgpv4Route> vrf1BgpRoutes = dp.getBgpRoutes().get(hostname, "VRF1");
    Set<Bgpv4Route> vrf2BgpRoutes = dp.getBgpRoutes().get(hostname, "VRF2");
    assertThat(vrf1BgpRoutes, hasItem(hasPrefix(staticPrefix)));
    assertThat(vrf2BgpRoutes, not(hasItem(hasPrefix(staticPrefix))));
  }

  @Test
  void testIosIbgpMissingUpdateSource() throws IOException {
    /*
    r1 is missing update-source, but session should still be established between r1 and r2. Both
    redistribute static routes, so should see BGP routes on both for the other's static route.
    */
    String testrigName = "ibgp-no-update-source";
    List<String> configurationNames = ImmutableList.of("r1", "r2");
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);

    // Confirm that BGP peer on r1 is missing its local IP, as expected
    Ip r1NeighborPeerAddress = Ip.parse("2.2.2.2");
    Configuration r1 = batfish.loadConfigurations(batfish.getSnapshot()).get("r1");
    Map<Ip, BgpActivePeerConfig> r1Peers =
        r1.getVrfs().get(DEFAULT_VRF_NAME).getBgpProcess().getActiveNeighbors();
    assertTrue(r1Peers.containsKey(r1NeighborPeerAddress));
    assertThat(r1Peers.get(r1NeighborPeerAddress).getLocalIp(), nullValue());

    /*
    r1 has a static route to 7.7.7.7/32; r2 has a static route to 8.8.8.8/32. Confirm that both
    received a BGP route to the other's static route.
    */
    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    DataPlane dp = batfish.loadDataPlane(snapshot);
    Set<AbstractRoute> r1Routes = dp.getRibs().get("r1", DEFAULT_VRF_NAME).getRoutes();
    Set<AbstractRoute> r2Routes = dp.getRibs().get("r2", DEFAULT_VRF_NAME).getRoutes();
    assertThat(r1Routes, hasItem(isBgpv4RouteThat(hasPrefix(Prefix.parse("8.8.8.8/32")))));
    assertThat(r2Routes, hasItem(isBgpv4RouteThat(hasPrefix(Prefix.parse("7.7.7.7/32")))));
  }

  /**
   * A neighbor without update-source on a subnet with an HSRP virtual IP accepts a session
   * addressed to the virtual IP.
   */
  @Test
  void testIosBgpPeeringWithHsrpVirtualIp() throws IOException {
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(
                    TESTRIGS_PREFIX + "bgp-to-hsrp-vip", ImmutableList.of("br1", "br2", "lan"))
                .build(),
            _folder);
    NetworkSnapshot snapshot = batfish.getSnapshot();

    Map<Ip, BgpActivePeerConfig> br1Peers =
        batfish
            .loadConfigurations(snapshot)
            .get("br1")
            .getDefaultVrf()
            .getBgpProcess()
            .getActiveNeighbors();
    assertThat(br1Peers.get(Ip.parse("10.0.1.1")).getLocalIp(), nullValue());
    // The HSRP group on the subnet of this neighbor has no virtual IP.
    assertThat(br1Peers.get(Ip.parse("10.0.2.1")).getLocalIp(), equalTo(Ip.parse("10.0.2.2")));

    batfish.computeDataPlane(snapshot);
    DataPlane dp = batfish.loadDataPlane(snapshot);
    assertThat(
        dp.getRibs().get("lan", DEFAULT_VRF_NAME).getRoutes(),
        hasItem(
            isBgpv4RouteThat(
                allOf(
                    hasPrefix(Prefix.parse("10.255.0.2/32")),
                    hasNextHopIp(equalTo(Ip.parse("10.0.1.254")))))));
    assertThat(
        dp.getRibs().get("lan", DEFAULT_VRF_NAME).getRoutes(),
        not(hasItem(hasPrefix(Prefix.parse("10.255.0.3/32")))));
    assertThat(
        dp.getRibs().get("br1", DEFAULT_VRF_NAME).getRoutes(),
        hasItem(isBgpv4RouteThat(hasPrefix(Prefix.parse("10.255.0.1/32")))));
    assertThat(
        dp.getRibs().get("br2", DEFAULT_VRF_NAME).getRoutes(),
        not(hasItem(hasPrefix(Prefix.parse("10.255.0.1/32")))));
  }

  /** The owner of an HSRP virtual IP still accepts a session addressed to its interface IP. */
  @Test
  void testIosBgpPeeringWithHsrpInterfaceIp() throws IOException {
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(
                    TESTRIGS_PREFIX + "bgp-to-hsrp-vip", ImmutableList.of("br1", "lan_to_br1"))
                .build(),
            _folder);
    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    DataPlane dp = batfish.loadDataPlane(snapshot);
    assertThat(
        dp.getRibs().get("lan", DEFAULT_VRF_NAME).getRoutes(),
        hasItem(
            isBgpv4RouteThat(
                allOf(
                    hasPrefix(Prefix.parse("10.255.0.2/32")),
                    hasNextHopIp(equalTo(Ip.parse("10.0.1.2")))))));
  }

  @Test
  void testIosEigrpFilterList() throws IOException {
    String testrigName = "eigrp-distribute-list-wildcard";
    List<String> configurationNames = ImmutableList.of("sender", "receiver");
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);

    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    DataPlane dp = batfish.loadDataPlane(snapshot);
    Set<Prefix> receivedEigrpRoutes =
        dp.getRibs().get("receiver", DEFAULT_VRF_NAME).getRoutes().stream()
            .filter(r -> r instanceof EigrpRoute)
            .map(AbstractRoute::getNetwork)
            .collect(ImmutableSet.toImmutableSet());
    assertThat(
        receivedEigrpRoutes,
        containsInAnyOrder(
            Prefix.parse("128.0.64.0/18"),
            Prefix.parse("128.0.64.0/19"),
            Prefix.parse("128.0.64.0/20"),
            Prefix.parse("128.0.64.0/21"),
            Prefix.parse("128.0.64.0/22"),
            Prefix.parse("128.0.64.0/23"),
            Prefix.parse("128.0.64.0/24"),
            Prefix.parse("128.0.64.1/32"),
            Prefix.parse("128.0.64.2/31"),
            Prefix.parse("128.0.64.4/30"),
            Prefix.parse("128.0.64.8/29"),
            Prefix.parse("128.0.64.16/28"),
            Prefix.parse("128.0.64.32/27"),
            Prefix.parse("128.0.64.64/26"),
            Prefix.parse("128.0.64.128/25"),
            Prefix.parse("128.1.64.0/32")));
  }

  /**
   * Test EIGRP address family configured within another process EIGRP configuration can declare a
   * process that is nested in the configuration of another process. The processes are not connected
   * in any way. The nesting is only one layer.
   */
  @Test
  void testIosEigrpAddressFamily() throws IOException {
    Configuration c = parseConfig("ios-eigrp-address-family");

    /* Confirm both processes are present */
    assertThat(c, hasDefaultVrf(hasEigrpProcesses(hasKey(1L))));
    assertThat(c, hasVrf("vrf-name", hasEigrpProcesses(hasKey(2L))));

    /* Confirm interfaces were matched */
    assertThat(c, hasInterface("Ethernet0", hasEigrp(EigrpInterfaceSettingsMatchers.hasAsn(1L))));
    assertThat(c, hasInterface("Ethernet1", hasEigrp(EigrpInterfaceSettingsMatchers.hasAsn(2L))));
  }

  /**
   * Test EIGRP autonomous-system stanza Cisco does not recommend configuring the autonomous system
   * number this way, but it is possible.
   */
  @Test
  void testIosEigrpAsn() throws IOException {
    Configuration c = parseConfig("ios-eigrp-asn");

    /* Confirm both processes are present */
    assertThat(c, hasDefaultVrf(hasEigrpProcesses(hasKey(1L))));
    assertThat(c, hasVrf("vrf-name", hasEigrpProcesses(hasKey(2L))));

    /* Confirm interfaces were matched */
    assertThat(c, hasInterface("Ethernet0", hasEigrp(EigrpInterfaceSettingsMatchers.hasAsn(1L))));
    assertThat(c, hasInterface("Ethernet1", hasEigrp(EigrpInterfaceSettingsMatchers.hasAsn(2L))));
  }

  /** Test classic EIGRP process with passive interfaces */
  @Test
  void testIosEigrpClassic() throws IOException {
    Configuration c = parseConfig("ios-eigrp-classic");

    /* Confirm process is present */
    assertThat(c, hasDefaultVrf(hasEigrpProcesses(hasKey(1L))));

    /* Confirm interfaces were matched */
    assertThat(c, hasInterface("Ethernet0", hasEigrp(EigrpInterfaceSettingsMatchers.hasAsn(1L))));
    assertThat(c, hasInterface("Ethernet1", hasEigrp(EigrpInterfaceSettingsMatchers.hasAsn(1L))));
    assertThat(c, hasInterface("Ethernet2", hasEigrp(EigrpInterfaceSettingsMatchers.hasAsn(1L))));

    /* Passive interfaces are configured correctly */
    assertThat(
        c, hasInterface("Ethernet0", hasEigrp(EigrpInterfaceSettingsMatchers.hasPassive(false))));
    assertThat(
        c, hasInterface("Ethernet1", hasEigrp(EigrpInterfaceSettingsMatchers.hasPassive(false))));
    assertThat(
        c, hasInterface("Ethernet2", hasEigrp(EigrpInterfaceSettingsMatchers.hasPassive(true))));
  }

  /** Test mixing named and classic EIGRP processes in separate VRFs */
  @Test
  void testIosEigrpMixed() throws IOException {
    Configuration c = parseConfig("ios-eigrp-mixed");

    /* Confirm classic mode networks are configured correctly */
    assertThat(c, hasDefaultVrf(hasEigrpProcesses(hasKey(1L))));
    assertThat(c, hasInterface("Ethernet0", hasEigrp(EigrpInterfaceSettingsMatchers.hasAsn(1L))));

    /* Confirm named mode networks are configured correctly */
    assertThat(c, hasVrf("vrf-name", hasEigrpProcesses(hasKey(2L))));
    assertThat(c, hasInterface("Ethernet1", hasEigrp(EigrpInterfaceSettingsMatchers.hasAsn(2L))));
  }

  /** Test multiple classic EIGRP processes in the same VRF */
  @Test
  void testIosEigrpMultiple() throws IOException {
    Configuration c = parseConfig("ios-eigrp-multiple");

    /* Confirm both processes are present */
    assertThat(c, hasDefaultVrf(hasEigrpProcesses(hasKey(1L))));
    assertThat(c, hasDefaultVrf(hasEigrpProcesses(hasKey(2L))));

    /* Confirm interfaces were matched */
    assertThat(c, hasInterface("Ethernet0", hasEigrp(EigrpInterfaceSettingsMatchers.hasAsn(1L))));
    assertThat(c, hasInterface("Ethernet1", hasEigrp(EigrpInterfaceSettingsMatchers.hasAsn(2L))));
  }

  /** Test named EIGRP process with passive interfaces */
  @Test
  void testIosEigrpNamed() throws IOException {
    Configuration c = parseConfig("ios-eigrp-named");

    /* Confirm process is present */
    assertThat(c, hasDefaultVrf(hasEigrpProcesses(hasKey(2L))));

    /* Passive interfaces are configured correctly */
    assertThat(
        c, hasInterface("Ethernet3", hasEigrp(EigrpInterfaceSettingsMatchers.hasPassive(false))));
    assertThat(
        c, hasInterface("Ethernet4", hasEigrp(EigrpInterfaceSettingsMatchers.hasPassive(false))));
    assertThat(
        c, hasInterface("Ethernet5", hasEigrp(EigrpInterfaceSettingsMatchers.hasPassive(true))));
  }

  /** Test named EIGRP process with passive interfaces */
  @Test
  void testIosPortChannelEigrpMetric() throws IOException {
    Configuration c = parseConfig("ios-portchannel-eigrp");

    /* Port-channel23 should have EIGRP bandwidth based on member interfaces' bandwidths */
    long expectedBw = (long) 2e9;
    Interface portChannel23 = c.getAllInterfaces().get("Port-channel23");
    assertThat(portChannel23, hasBandwidth(expectedBw));
    assertThat(
        portChannel23,
        hasEigrp(
            EigrpInterfaceSettingsMatchers.hasEigrpMetric(
                EigrpMetricMatchers.hasBandwidth(expectedBw / 1000)))); // scale to kbps
  }

  /** Redistribution from BGP into an IGP includes iBGP routes only with redistribute-internal. */
  @Test
  void testIosBgpRedistributeInternal() throws IOException {
    Configuration c = parseConfig("ios-bgp-redistribute-internal");
    Bgpv4Route.Builder bgpRoute =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("192.0.2.0/24"))
            .setProtocol(RoutingProtocol.BGP);
    Bgpv4Route ebgp = bgpRoute.build();
    Bgpv4Route ibgp = bgpRoute.setProtocol(RoutingProtocol.IBGP).build();

    org.batfish.datamodel.eigrp.EigrpProcess eigrp = c.getDefaultVrf().getEigrpProcesses().get(1L);
    RoutingPolicy eigrpPolicy = c.getRoutingPolicies().get(eigrp.getRedistributionPolicy());
    for (Bgpv4Route route : ImmutableList.of(ebgp, ibgp)) {
      assertTrue(
          eigrpPolicy.process(
              route,
              EigrpExternalRoute.testBuilder()
                  .setEigrpMetricVersion(EigrpMetricVersion.V1)
                  .setNetwork(route.getNetwork())
                  .setDestinationAsn(1L)
                  .setProcessAsn(1L),
              eigrp,
              Direction.OUT));
    }

    assertTrue(redistributes(c, ospfExportPolicy(c, DEFAULT_VRF_NAME, "1"), ebgp));
    assertTrue(redistributes(c, ospfExportPolicy(c, DEFAULT_VRF_NAME, "1"), ibgp));
    assertTrue(redistributes(c, ospfExportPolicy(c, "vrfa", "2"), ibgp));
    // The command in the default address family does not apply to a VRF.
    assertTrue(redistributes(c, ospfExportPolicy(c, "vrfb", "3"), ebgp));
    assertFalse(redistributes(c, ospfExportPolicy(c, "vrfb", "3"), ibgp));
    // The command in an IPv6 address family does not apply to IPv4.
    assertFalse(redistributes(c, ospfExportPolicy(c, "vrfc", "4"), ibgp));
  }

  @Test
  void testIosBgpDistanceConversion() throws IOException {
    String hostname = "ios-bgp-distance";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    assertThat(
        batfish
            .loadParseVendorConfigurationAnswerElement(batfish.getSnapshot())
            .getWarnings()
            .get("configs/" + hostname)
            .getParseWarnings(),
        contains(hasComment("Expected BGP external distance in range 1-255, but got '0'")));

    org.batfish.datamodel.BgpProcess proc = c.getDefaultVrf().getBgpProcess();
    assertThat(proc.getAdminCost(RoutingProtocol.BGP), equalTo(30));
    assertThat(proc.getAdminCost(RoutingProtocol.IBGP), equalTo(255));
    assertThat(proc.getLocalAdminCost(), equalTo(220));
    RoutingPolicy tableMap = c.getRoutingPolicies().get(proc.getTableMapPolicy());
    Bgpv4Route.Builder route = Bgpv4Route.testBuilder().setNetwork(Prefix.parse("192.0.2.0/24"));
    assertTrue(tableMap.processReadOnly(route.setProtocol(RoutingProtocol.BGP).build()));
    assertTrue(tableMap.processReadOnly(route.setProtocol(RoutingProtocol.AGGREGATE).build()));
    assertFalse(tableMap.processReadOnly(route.setProtocol(RoutingProtocol.IBGP).build()));

    org.batfish.datamodel.BgpProcess vrfa = c.getVrfs().get("vrfa").getBgpProcess();
    assertThat(vrfa.getAdminCost(RoutingProtocol.IBGP), equalTo(180));
    RoutingPolicy vrfaTableMap = c.getRoutingPolicies().get(vrfa.getTableMapPolicy());
    assertFalse(vrfaTableMap.processReadOnly(route.setProtocol(RoutingProtocol.BGP).build()));
    assertFalse(vrfaTableMap.processReadOnly(route.setProtocol(RoutingProtocol.AGGREGATE).build()));
    assertTrue(vrfaTableMap.processReadOnly(route.setProtocol(RoutingProtocol.IBGP).build()));

    // Neither the default address family's command nor an IPv6 one applies to another IPv4 VRF.
    for (String vrf : ImmutableList.of("vrfb", "vrfc")) {
      org.batfish.datamodel.BgpProcess other = c.getVrfs().get(vrf).getBgpProcess();
      assertThat(other.getAdminCost(RoutingProtocol.BGP), equalTo(20));
      assertThat(other.getAdminCost(RoutingProtocol.IBGP), equalTo(200));
      assertThat(other.getLocalAdminCost(), equalTo(200));
      assertThat(other.getTableMapPolicy(), nullValue());
    }
  }

  @Test
  void testIosBgpDistanceDataPlane() throws IOException {
    Batfish batfish =
        getBatfishForConfigurationNames(
            "ios-bgp-distance-r1", "ios-bgp-distance-r2", "ios-bgp-distance-r3");
    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    DataPlane dp = batfish.loadDataPlane(snapshot);
    Set<AbstractRoute> r1Routes =
        dp.getRibs().get("ios-bgp-distance-r1", DEFAULT_VRF_NAME).getRoutes();

    assertThat(
        r1Routes,
        hasItem(allOf(hasPrefix(Prefix.parse("192.0.2.0/24")), hasAdministrativeCost(30))));
    assertThat(
        r1Routes,
        hasItem(allOf(hasPrefix(Prefix.parse("10.1.0.0/16")), hasAdministrativeCost(220))));
    assertThat(
        r1Routes,
        hasItem(
            allOf(
                hasPrefix(Prefix.parse("198.51.100.0/24")), hasProtocol(RoutingProtocol.STATIC))));
    assertThat(r1Routes, not(hasItem(hasPrefix(Prefix.parse("203.0.113.0/24")))));
    // The iBGP route stays in the BGP RIB, and r1 still advertises it.
    assertThat(
        dp.getRibs().get("ios-bgp-distance-r2", DEFAULT_VRF_NAME).getRoutes(),
        hasItem(hasPrefix(Prefix.parse("203.0.113.0/24"))));
  }

  private static String ospfExportPolicy(Configuration c, String vrf, String process) {
    return c.getVrfs().get(vrf).getOspfProcesses().get(process).getExportPolicy();
  }

  private static boolean redistributes(Configuration c, String policy, Bgpv4Route route) {
    return c.getRoutingPolicies()
        .get(policy)
        .process(
            route, OspfExternalType2Route.builder().setNetwork(route.getNetwork()), Direction.OUT);
  }

  /**
   * Test EIGRP into EIGRP route redistribution. Checks if routing policy accepts EIGRP routes and
   * sets metric correctly.
   */
  @Test
  void testIosEigrpRedistributeEigrp() throws IOException {
    Configuration c = parseConfig("ios-eigrp-redistribute-eigrp");

    assertThat(c, hasDefaultVrf(hasEigrpProcesses(hasKey(1L))));
    assertThat(c, hasDefaultVrf(hasEigrpProcesses(hasKey(2L))));
    String exportPolicyName =
        c.getVrfs().get(DEFAULT_VRF_NAME).getEigrpProcesses().get(2L).getRedistributionPolicy();
    assertThat(exportPolicyName, notNullValue());
    RoutingPolicy routingPolicy = c.getRoutingPolicies().get(exportPolicyName);
    assertThat(routingPolicy, notNullValue());

    EigrpExternalRoute.Builder outputRouteBuilder =
        EigrpExternalRoute.testBuilder().setEigrpMetricVersion(EigrpMetricVersion.V1);
    outputRouteBuilder
        .setDestinationAsn(1L)
        .setNetwork(Prefix.parse("1.0.0.0/32"))
        .setProcessAsn(2L);

    EigrpMetric originalMetric =
        ClassicMetric.builder()
            .setValues(EigrpMetricValues.builder().setBandwidth(2e9).setDelay(4e5).build())
            .build();

    // VirtualEigrpProcess sets metric to route metric by default
    outputRouteBuilder.setEigrpMetric(originalMetric);

    EigrpInternalRoute originalRoute =
        EigrpInternalRoute.testBuilder()
            .setAdmin(90)
            .setEigrpMetric(originalMetric)
            .setEigrpMetricVersion(EigrpMetricVersion.V1)
            .setNetwork(outputRouteBuilder.getNetwork())
            .setProcessAsn(1L)
            .build();
    assertNotNull(originalRoute);

    // Check if routingPolicy accepts EIGRP route and sets correct metric from original route
    assertTrue(routingPolicy.process(originalRoute, outputRouteBuilder, Direction.OUT));
    assertThat(outputRouteBuilder.build(), hasEigrpMetric(originalRoute.getEigrpMetric()));
  }

  @Test
  void testIosPolicyList() throws IOException {
    String hostname = "ios-policy-list";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    String filename = "configs/" + hostname;

    assertThat(ccae, hasNumReferrers(filename, IP_POLICY_LIST, "ONE", 3));
    assertThat(ccae, hasNumReferrers(filename, IP_POLICY_LIST, "UNUSED", 0));
    assertThat(ccae, hasNumReferrers(filename, PREFIX_LIST, "TWO", 1));
    assertThat(ccae, hasUndefinedReference(filename, IP_POLICY_LIST, "NOPE"));

    Bgpv4Route one =
        Bgpv4Route.testBuilder().setNetwork(Prefix.parse("192.168.2.0/24")).setTag(0L).build();
    Bgpv4Route two = one.toBuilder().setNetwork(Prefix.parse("192.168.3.0/24")).build();
    Bgpv4Route twoTagged = two.toBuilder().setTag(5L).build();
    RoutingPolicy single = c.getRoutingPolicies().get("SINGLE");
    assertTrue(single.processReadOnly(one));
    assertFalse(single.processReadOnly(twoTagged));
    // Any of the listed policy lists may match; all match statements in a list must match
    RoutingPolicy any = c.getRoutingPolicies().get("ANY");
    assertTrue(any.processReadOnly(one));
    assertFalse(any.processReadOnly(two));
    assertTrue(any.processReadOnly(twoTagged));
    // A route that a deny policy list matches is rejected: no later clause sees it, whatever the
    // clause's other match lines and the other policy lists say
    RoutingPolicy denied = c.getRoutingPolicies().get("DENIED");
    assertFalse(denied.processReadOnly(one));
    assertTrue(denied.processReadOnly(two));
    RoutingPolicy deniedContinue = c.getRoutingPolicies().get("DENIED-CONTINUE");
    assertFalse(deniedContinue.processReadOnly(one));
    assertFalse(deniedContinue.processReadOnly(one.toBuilder().setTag(5L).build()));
    assertTrue(deniedContinue.processReadOnly(two));
    // Undefined policy lists match nothing
    assertFalse(c.getRoutingPolicies().get("UNDEFINED").processReadOnly(one));
  }

  /**
   * Redistributing one EIGRP process into another also redistributes connected routes of the
   * interfaces that the source process runs on, and no other connected routes.
   */
  @Test
  void testIosEigrpRedistributeEigrpConnected() throws IOException {
    Configuration c = parseConfig("ios-eigrp-redistribute-eigrp");
    org.batfish.datamodel.eigrp.EigrpProcess eigrpProcess =
        c.getVrfs().get(DEFAULT_VRF_NAME).getEigrpProcesses().get(2L);
    RoutingPolicy routingPolicy =
        c.getRoutingPolicies().get(eigrpProcess.getRedistributionPolicy());
    assertThat(routingPolicy, notNullValue());

    EigrpExternalRoute.Builder outputRouteBuilder =
        EigrpExternalRoute.testBuilder()
            .setEigrpMetricVersion(EigrpMetricVersion.V1)
            .setDestinationAsn(2L)
            .setNetwork(Prefix.parse("10.0.0.0/24"))
            .setProcessAsn(2L);

    // Connected route on an interface of the source process
    assertTrue(
        routingPolicy.process(
            new ConnectedRoute(Prefix.parse("10.0.0.0/24"), "Ethernet0"),
            outputRouteBuilder,
            eigrpProcess,
            Direction.OUT));
    // Connected route on an interface of the target process only
    assertFalse(
        routingPolicy.process(
            new ConnectedRoute(Prefix.parse("10.1.0.0/24"), "Ethernet1"),
            outputRouteBuilder,
            eigrpProcess,
            Direction.OUT));
  }

  /**
   * Without a configured metric, connected routes redistributed from another EIGRP process get the
   * metric of their interface. A metric set by the route-map takes precedence.
   */
  @Test
  void testIosEigrpRedistributeEigrpConnectedMetric() throws IOException {
    Configuration c = parseConfig("ios-eigrp-redistribute-eigrp-connected-metric");

    assertThat(
        redistributedConnectedMetric(c, 2L, "Ethernet0"),
        equalTo(EigrpMetricValues.builder().setBandwidth(2000).setDelay(300_000_000).build()));
    // Port-channel bandwidth is only known after post-processing
    assertThat(
        redistributedConnectedMetric(c, 2L, "Port-channel1"),
        equalTo(c.getAllInterfaces().get("Port-channel1").getEigrp().getMetric().getValues()));
    assertThat(redistributedConnectedMetric(c, 2L, "Port-channel1").getBandwidth(), notNullValue());
    assertThat(
        redistributedConnectedMetric(c, 3L, "Ethernet0"),
        equalTo(EigrpMetricValues.builder().setBandwidth(100).setDelay(2_000_000_000L).build()));
  }

  private static EigrpMetricValues redistributedConnectedMetric(
      Configuration c, long asn, String iface) {
    org.batfish.datamodel.eigrp.EigrpProcess process =
        c.getVrfs().get(DEFAULT_VRF_NAME).getEigrpProcesses().get(asn);
    Prefix prefix = c.getAllInterfaces().get(iface).getConcreteAddress().getPrefix();
    EigrpExternalRoute.Builder outputRoute =
        EigrpExternalRoute.testBuilder()
            .setEigrpMetricVersion(EigrpMetricVersion.V1)
            .setDestinationAsn(asn)
            .setNetwork(prefix)
            .setProcessAsn(asn);
    assertTrue(
        c.getRoutingPolicies()
            .get(process.getRedistributionPolicy())
            .process(new ConnectedRoute(prefix, iface), outputRoute, process, Direction.OUT));
    return outputRoute.build().getEigrpMetric().getValues();
  }

  /**
   * Without a configured metric, redistributed connected routes and static routes that name an
   * interface get the metric of that interface.
   */
  @Test
  void testIosEigrpRedistributeNoMetric() throws IOException {
    String hostname = "ios-eigrp-redistribute-no-metric";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    EigrpMetricValues loopback =
        EigrpMetricValues.builder().setBandwidth(8_000_000).setDelay(5_000_000_000L).build();
    EigrpMetricValues ethernet =
        EigrpMetricValues.builder().setBandwidth(2000).setDelay(300_000_000).build();

    assertThat(
        redistributedMetric(c, 1L, new ConnectedRoute(Prefix.parse("10.1.0.0/24"), "Loopback0")),
        equalTo(Optional.of(loopback)));
    assertThat(
        redistributedMetric(c, 1L, new ConnectedRoute(Prefix.parse("10.0.0.0/24"), "Ethernet0")),
        equalTo(Optional.of(ethernet)));
    // Port-channel bandwidth is only known after post-processing
    assertThat(
        redistributedMetric(
            c, 1L, new ConnectedRoute(Prefix.parse("10.2.0.0/24"), "Port-channel1")),
        equalTo(
            Optional.of(
                c.getAllInterfaces().get("Port-channel1").getEigrp().getMetric().getValues())));
    // The bandwidth of a port-channel without EIGRP is not known at conversion time
    assertThat(
        redistributedMetric(
            c, 1L, new ConnectedRoute(Prefix.parse("10.3.0.0/24"), "Port-channel2")),
        equalTo(Optional.empty()));

    Map<Prefix, StaticRoute> statics =
        c.getDefaultVrf().getStaticRoutes().stream()
            .collect(ImmutableMap.toImmutableMap(StaticRoute::getNetwork, Function.identity()));
    assertThat(
        redistributedMetric(c, 1L, statics.get(Prefix.parse("192.0.2.0/24"))),
        equalTo(
            Optional.of(EigrpMetricValues.builder().setBandwidth(10_000_000).setDelay(0).build())));
    assertThat(
        redistributedMetric(c, 1L, statics.get(Prefix.parse("198.51.100.0/24"))),
        equalTo(Optional.of(ethernet)));
    // The outgoing interface of this route is only known in the data plane
    assertThat(
        redistributedMetric(c, 1L, statics.get(Prefix.parse("203.0.113.0/24"))),
        equalTo(Optional.empty()));

    // A metric set by the route-map takes precedence
    assertThat(
        redistributedMetric(c, 2L, new ConnectedRoute(Prefix.parse("10.1.0.0/24"), "Loopback0")),
        equalTo(
            Optional.of(
                EigrpMetricValues.builder().setBandwidth(100).setDelay(2_000_000_000L).build())));

    assertThat(
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot()),
        hasRedFlagWarning(
            hostname,
            containsString(
                "Unable to redistribute STATIC routes with only a next-hop address into EIGRP proc"
                    + " 1 - no metric")));
  }

  /** Returns the EIGRP metric that the process redistributes {@code route} with, if it does. */
  private static Optional<EigrpMetricValues> redistributedMetric(
      Configuration c, long asn, AbstractRoute route) {
    org.batfish.datamodel.eigrp.EigrpProcess process =
        c.getDefaultVrf().getEigrpProcesses().get(asn);
    EigrpExternalRoute.Builder outputRoute =
        EigrpExternalRoute.testBuilder()
            .setEigrpMetricVersion(EigrpMetricVersion.V1)
            .setDestinationAsn(asn)
            .setNetwork(route.getNetwork())
            .setProcessAsn(asn);
    if (!c.getRoutingPolicies()
        .get(process.getRedistributionPolicy())
        .process(route, outputRoute, process, Direction.OUT)) {
      return Optional.empty();
    }
    return Optional.of(outputRoute.build().getEigrpMetric().getValues());
  }

  /**
   * Test EIGRP route redistribution. Redistributes a connected route and checks if routing policy
   * accepts OSPF routes given "redistribute ospf 1"
   */
  @Test
  void testIosEigrpRedistribution() throws IOException {
    Configuration c = parseConfig("ios-eigrp-redistribution");
    long asn = 1L;

    assertThat(c, hasDefaultVrf(hasEigrpProcesses(hasKey(asn))));
    org.batfish.datamodel.eigrp.EigrpProcess eigrpProcess =
        c.getVrfs().get(DEFAULT_VRF_NAME).getEigrpProcesses().get(asn);
    String exportPolicyName = eigrpProcess.getRedistributionPolicy();
    assertThat(exportPolicyName, notNullValue());
    RoutingPolicy routingPolicy = c.getRoutingPolicies().get(exportPolicyName);
    assertThat(routingPolicy, notNullValue());

    EigrpExternalRoute.Builder outputRouteBuilder =
        EigrpExternalRoute.testBuilder().setEigrpMetricVersion(EigrpMetricVersion.V1);
    outputRouteBuilder
        .setDestinationAsn(asn)
        .setNetwork(Prefix.parse("1.0.0.0/32"))
        .setProcessAsn(asn);
    ClassicMetric.Builder metricBuilder = ClassicMetric.builder();

    // Check if routingPolicy accepts connected route and sets correct metric
    assertTrue(
        routingPolicy.process(
            new ConnectedRoute(Prefix.parse("1.1.1.1/32"), "Loopback0"),
            outputRouteBuilder,
            eigrpProcess,
            Direction.OUT));
    assertThat(
        outputRouteBuilder.build(),
        hasEigrpMetric(
            metricBuilder
                .setValues(
                    EigrpMetricValues.builder().setBandwidth(100).setDelay(100_000_000).build())
                .build()));

    // Check if routingPolicy rejects RIP route
    assertFalse(
        routingPolicy.process(
            RipInternalRoute.builder()
                .setNetwork(Prefix.parse("2.2.2.2/32"))
                .setNextHop(NextHopIp.of(Ip.parse("3.3.3.3")))
                .setAdmin(1)
                .setMetric(1)
                .build(),
            outputRouteBuilder,
            eigrpProcess,
            Direction.OUT));

    // Check if routingPolicy accepts OSPF route and sets correct default metric
    assertTrue(
        routingPolicy.process(
            OspfIntraAreaRoute.builder()
                .setNextHop(NextHopInterface.of("dummyInterface", Ip.parse("5.5.5.5")))
                .setNetwork(Prefix.parse("4.4.4.4/32"))
                .setAdmin(1)
                .setMetric(1)
                .setArea(1L)
                .build(),
            outputRouteBuilder,
            eigrpProcess,
            Direction.OUT));
    assertThat(
        outputRouteBuilder.build(),
        hasEigrpMetric(
            metricBuilder
                .setValues(
                    EigrpMetricValues.builder().setBandwidth(200).setDelay(200_000_000L).build())
                .build()));
  }

  /**
   * Test EIGRP route redistribution. Confirmation test when multiple redelivery settings are made
   * in EIGRP.
   */
  @Test
  void testIosEigrpRedistributeMultiple() {
    String hostname = "ios-eigrp-redistribute-eigrp-multi";
    CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);
    Map<Long, EigrpProcess> eigrpProc = vc.getDefaultVrf().getEigrpProcesses();
    assertSame(eigrpProc.size(), 3);

    List<EigrpRedistributionPolicy> eigrpRedists =
        eigrpProc.get(10L).getRedistributionPolicies().entrySet().stream()
            .filter(entry -> entry.getKey().getProtocol() == RoutingProtocol.EIGRP)
            .map(Entry::getValue)
            .collect(Collectors.toList());
    assertSame(eigrpRedists.size(), 2);

    RoutingProtocolInstance instance1 = RoutingProtocolInstance.eigrp(10L);
    RoutingProtocolInstance instance2 = RoutingProtocolInstance.eigrp(20L);
    RoutingProtocolInstance instance3 = RoutingProtocolInstance.eigrp(30L);
    EigrpRedistributionPolicy eigrpRedist0 = eigrpRedists.get(0);
    EigrpRedistributionPolicy eigrpRedist1 = eigrpRedists.get(1);

    assertEquals("RM20", eigrpRedist0.getRouteMap());
    assertEquals("RM30", eigrpRedist1.getRouteMap());
    assertThat(eigrpRedist0.getInstance(), equalTo(instance2));
    assertThat(eigrpRedist1.getInstance(), equalTo(instance3));

    assertSame(eigrpProc.get(20L).getRedistributionPolicies().size(), 1);
    assertSame(eigrpProc.get(30L).getRedistributionPolicies().size(), 1);

    EigrpRedistributionPolicy eigrpRedist2 =
        eigrpProc.get(20L).getRedistributionPolicies().get(instance1);
    EigrpRedistributionPolicy eigrpRedist3 =
        eigrpProc.get(30L).getRedistributionPolicies().get(instance1);
    assertEquals("RM10", eigrpRedist2.getRouteMap());
    assertEquals("RM10", eigrpRedist3.getRouteMap());
    assertThat(eigrpRedist2.getInstance(), equalTo(instance1));
    assertThat(eigrpRedist3.getInstance(), equalTo(instance1));
  }

  @Test
  void testIosInspection() throws IOException {
    Configuration c = parseConfig("ios-inspection");

    String zone1Name = "z1";
    String zone2Name = "z2";
    String inspectAclName = "inspectacl";
    String inspectClassMapName = "ci";
    String inspectPolicyMapName = "pmi";
    String eth0Name = "Ethernet0";
    String eth1Name = "Ethernet1";
    String eth2Name = "Ethernet2";
    String eth3Name = "Ethernet3";
    String eth3OriginalAclName = "acl3out";
    String eth3CombinedAclName = computeCombinedOutgoingAclName(eth3Name);
    String zonePairAclName = computeZonePairAclName(zone1Name, zone2Name);
    String zone2OutgoingAclName = CiscoConfiguration.computeZoneOutgoingAclName(zone2Name);

    /* Check for expected generated ACLs */
    assertThat(c, hasIpAccessLists(hasKey(inspectAclName)));
    assertThat(c, hasIpAccessLists(hasKey(computeInspectClassMapAclName(inspectClassMapName))));
    assertThat(c, hasIpAccessLists(hasKey(computeInspectPolicyMapAclName(inspectPolicyMapName))));
    assertThat(c, hasIpAccessLists(hasKey(zonePairAclName)));
    assertThat(c, hasIpAccessLists(hasKey(eth3OriginalAclName)));
    assertThat(c, hasIpAccessLists(hasKey(eth3CombinedAclName)));
    assertThat(c, hasIpAccessLists(hasKey(zone2OutgoingAclName)));

    /* Check that interfaces have correct ACLs assigned */
    assertThat(c, hasInterface(eth2Name, hasOutgoingFilterName(zone2OutgoingAclName)));
    assertThat(c, hasInterface(eth3Name, hasOutgoingFilterName(eth3CombinedAclName)));

    IpAccessList eth2Acl = c.getAllInterfaces().get(eth2Name).getOutgoingFilter();
    IpAccessList eth3Acl = c.getAllInterfaces().get(eth3Name).getOutgoingFilter();

    /* Check that expected traffic is permitted/denied */
    Flow permittedByBoth =
        Flow.builder()
            .setSrcIp(Ip.parse("1.1.1.1"))
            .setDstIp(Ip.parse("2.2.2.2"))
            .setIpProtocol(IpProtocol.TCP)
            .setSrcPort(NamedPort.EPHEMERAL_LOWEST.number())
            .setDstPort(80)
            .setIngressNode("internet")
            .build();
    assertThat(eth2Acl, accepts(permittedByBoth, eth0Name, c.getIpAccessLists(), c.getIpSpaces()));
    assertThat(eth2Acl, accepts(permittedByBoth, eth1Name, c.getIpAccessLists(), c.getIpSpaces()));
    assertThat(eth3Acl, accepts(permittedByBoth, eth0Name, c.getIpAccessLists(), c.getIpSpaces()));
    assertThat(eth3Acl, accepts(permittedByBoth, eth1Name, c.getIpAccessLists(), c.getIpSpaces()));

    Flow permittedThroughEth2Only =
        Flow.builder()
            .setSrcIp(Ip.parse("1.1.1.2"))
            .setDstIp(Ip.parse("2.2.2.2"))
            .setIpProtocol(IpProtocol.TCP)
            .setSrcPort(NamedPort.EPHEMERAL_LOWEST.number())
            .setDstPort(80)
            .setIngressNode("internet")
            .build();
    assertThat(
        eth2Acl,
        accepts(permittedThroughEth2Only, eth0Name, c.getIpAccessLists(), c.getIpSpaces()));
    assertThat(
        eth2Acl,
        accepts(permittedThroughEth2Only, eth1Name, c.getIpAccessLists(), c.getIpSpaces()));
    assertThat(
        eth3Acl,
        rejects(permittedThroughEth2Only, eth0Name, c.getIpAccessLists(), c.getIpSpaces()));
    assertThat(
        eth3Acl,
        rejects(permittedThroughEth2Only, eth1Name, c.getIpAccessLists(), c.getIpSpaces()));

    Flow deniedByBoth =
        Flow.builder()
            .setSrcIp(Ip.parse("1.1.1.1"))
            .setDstIp(Ip.parse("2.2.2.2"))
            .setIpProtocol(IpProtocol.TCP)
            .setSrcPort(NamedPort.EPHEMERAL_LOWEST.number())
            .setDstPort(81)
            .setIngressNode("internet")
            .build();
    assertThat(eth2Acl, rejects(deniedByBoth, eth0Name, c.getIpAccessLists(), c.getIpSpaces()));
    assertThat(eth2Acl, rejects(deniedByBoth, eth1Name, c.getIpAccessLists(), c.getIpSpaces()));
    assertThat(eth3Acl, rejects(deniedByBoth, eth0Name, c.getIpAccessLists(), c.getIpSpaces()));
    assertThat(eth3Acl, rejects(deniedByBoth, eth1Name, c.getIpAccessLists(), c.getIpSpaces()));
  }

  @Test
  void testIosInterface() throws IOException {
    Configuration c = parseConfig("ios-interface");
    assertThat(c, hasInterface("FiftyGigE1/0/0", hasBandwidth(50e9)));
    assertThat(c, hasInterface("FiftyGigE2/0/0", hasBandwidth(50e9)));
    assertThat(c, hasInterface("FiftyGigE3/0/0", hasBandwidth(50e9)));
    //
    assertThat(c, hasInterface("FiveGigabitEthernet1/0/1", hasBandwidth(5e9)));
    //
    assertThat(c, hasInterface("FortyGigabitEthernet1/0/0", hasBandwidth(40e9)));
    assertThat(c, hasInterface("FortyGigabitEthernet2/0/0", hasBandwidth(40e9)));
    //
    assertThat(c, hasInterface("HundredGigabitEthernet1/0/0", hasBandwidth(100e9)));
    assertThat(c, hasInterface("HundredGigabitEthernet2/0/0", hasBandwidth(100e9)));
    // Bad interface names don't cause problems and get some default bandwidth.
    assertThat(c, hasInterface("TwoPiGigabitEthernet1/0/1", hasBandwidth(1e12)));
  }

  @Test
  void testIosInterfaceDelay() throws IOException {
    Configuration c = parseConfig("ios-interface-delay");

    // All delays in picoseconds. For table of values based on bandwidths see
    // https://tools.ietf.org/html/rfc7868#section-5.6.1.2
    assertThat(
        c,
        hasInterface(
            "GigabitEthernet0/0",
            hasEigrp(EigrpInterfaceSettingsMatchers.hasEigrpMetric(hasDelay(10_000_000L)))));
    assertThat(
        c,
        hasInterface(
            "GigabitEthernet0/1",
            hasEigrp(EigrpInterfaceSettingsMatchers.hasEigrpMetric(hasDelay(10_000_000_000L)))));
    assertThat(
        c,
        hasInterface(
            "FastEthernet0/1",
            hasEigrp(EigrpInterfaceSettingsMatchers.hasEigrpMetric(hasDelay(100_000_000L)))));
    assertThat(
        c,
        hasInterface(
            "Loopback0",
            hasEigrp(EigrpInterfaceSettingsMatchers.hasEigrpMetric(hasDelay(5_000_000_000L)))));
    assertThat(
        c,
        hasInterface(
            "Tunnel0",
            hasEigrp(EigrpInterfaceSettingsMatchers.hasEigrpMetric(hasDelay(50_000_000_000L)))));
    assertThat(
        c,
        hasInterface(
            "Port-channel1",
            hasEigrp(EigrpInterfaceSettingsMatchers.hasEigrpMetric(hasDelay(10_000_000L)))));
  }

  @Test
  void testIosInterfaceSpeed() throws IOException {
    Configuration c = parseConfig("ios-interface-speed");

    assertThat(
        c,
        hasInterfaces(
            hasKeys(
                "GigabitEthernet0/0",
                "GigabitEthernet0/1",
                "GigabitEthernet0/2",
                "Loopback0",
                "Tunnel0",
                "TwoGigabitEthernet1",
                "TwoGigabitEthernet2",
                "TwentyFiveGigE3",
                "TwentyFiveGigE4")));
    assertThat(c, hasInterface("GigabitEthernet0/0", hasBandwidth(1E9D)));
    assertThat(c, hasInterface("GigabitEthernet0/0", hasSpeed(1E9D)));
    assertThat(c, hasInterface("GigabitEthernet0/1", hasBandwidth(1E9D)));
    assertThat(c, hasInterface("GigabitEthernet0/1", hasSpeed(1E9D)));
    assertThat(c, hasInterface("GigabitEthernet0/2", hasBandwidth(100E6D)));
    assertThat(c, hasInterface("GigabitEthernet0/2", hasSpeed(100E6D)));
    assertThat(c, hasInterface("Loopback0", hasBandwidth(8E9D)));
    assertThat(c, hasInterface("Tunnel0", hasBandwidth(1E5D)));
    assertThat(c, hasInterface("TwoGigabitEthernet1", hasSpeed(2.5e9D)));
    assertThat(c, hasInterface("TwoGigabitEthernet2", hasSpeed(2.5e9D)));
    assertThat(c, hasInterface("TwentyFiveGigE3", hasSpeed(25e9D)));
    assertThat(c, hasInterface("TwentyFiveGigE4", hasSpeed(25e9D)));
  }

  @Test
  void testIosInterfaceStandbyExtraction() {
    CiscoConfiguration vc =
        parseCiscoConfig("ios-interface-standby", ConfigurationFormat.CISCO_IOS);
    assertThat(
        vc.getInterfaces(), hasKeys("Ethernet0", "Tunnel1", "Ethernet1", "Ethernet2", "Ethernet3"));
    {
      org.batfish.representation.cisco.Interface i = vc.getInterfaces().get("Ethernet0");
      assertThat(i.getHsrpVersion(), equalTo(HsrpVersion.VERSION_2));
      assertThat(i.getHsrpGroups(), hasKeys(4095));
      HsrpGroup h = i.getHsrpGroups().get(4095);
      assertThat(
          h.getAuthentication(),
          equalTo(CommonUtil.sha256Digest("012345678901234567890123456789012345678")));
      assertThat(h.getIp(), equalTo(Ip.parse("10.0.0.1")));
      assertTrue(h.getPreempt());
      assertThat(h.getPriority(), equalTo(105));
      // msec, copied directly
      assertThat(h.getHelloTime(), equalTo(500));
      // no msec, multiplied by 1000
      assertThat(h.getHoldTime(), equalTo(2000));
      assertThat(h.getTrackActions(), hasKeys(1, 2, 3, 4, 5));
      {
        HsrpTrackAction t = h.getTrackActions().get(1);
        assertThat(t, instanceOf(HsrpDecrementPriority.class));
        HsrpDecrementPriority d = (HsrpDecrementPriority) t;
        assertThat(d.getDecrement(), equalTo(20));
      }
      {
        HsrpTrackAction t = h.getTrackActions().get(2);
        assertThat(t, instanceOf(HsrpShutdown.class));
      }
      {
        HsrpTrackAction t = h.getTrackActions().get(3);
        assertThat(t, instanceOf(HsrpDecrementPriority.class));
        HsrpDecrementPriority d = (HsrpDecrementPriority) t;
        assertThat(d.getDecrement(), equalTo(20));
      }
      {
        HsrpTrackAction t = h.getTrackActions().get(4);
        assertThat(t, instanceOf(HsrpDecrementPriority.class));
        HsrpDecrementPriority d = (HsrpDecrementPriority) t;
        assertNull(d.getDecrement());
      }
      {
        HsrpTrackAction t = h.getTrackActions().get(5);
        assertThat(t, instanceOf(HsrpDecrementPriority.class));
        HsrpDecrementPriority d = (HsrpDecrementPriority) t;
        assertThat(d.getDecrement(), equalTo(20));
      }
    }
    {
      org.batfish.representation.cisco.Interface i = vc.getInterfaces().get("Ethernet1");
      assertThat(i.getHsrpVersion(), equalTo(HsrpVersion.VERSION_1));
      assertThat(i.getHsrpGroups(), hasKeys(255));
    }
    {
      org.batfish.representation.cisco.Interface i = vc.getInterfaces().get("Ethernet2");
      assertThat(i.getHsrpVersion(), equalTo(HsrpVersion.VERSION_1));
      assertThat(i.getHsrpGroups(), anEmptyMap());
    }
    {
      org.batfish.representation.cisco.Interface i = vc.getInterfaces().get("Ethernet3");
      assertThat(i.getHsrpVersion(), equalTo(HsrpVersion.VERSION_2));
      assertThat(i.getHsrpGroups(), anEmptyMap());
    }
  }

  @Test
  void testIosIpv6Route() {
    CiscoConfiguration c = parseCiscoConfig("ios-ipv6-route", ConfigurationFormat.CISCO_IOS);
    Ip6 nextHop = Ip6.parse("2001:db8::1");

    assertThat(
        c.getDefaultVrf().getIpv6StaticRoutes(),
        containsInAnyOrder(
            new Ipv6StaticRoute(Prefix6.parse("2001:db8:1::/64"), nextHop, null, 1, null, null),
            new Ipv6StaticRoute(
                Prefix6.parse("2001:db8:2::/64"), null, "GigabitEthernet0/0", 1, null, null),
            new Ipv6StaticRoute(
                Prefix6.parse("2001:db8:3::/64"),
                Ip6.parse("fe80::1"),
                "GigabitEthernet0/0",
                1,
                null,
                null),
            new Ipv6StaticRoute(Prefix6.parse("2001:db8:4::/64"), null, "Null0", 250, null, null),
            new Ipv6StaticRoute(Prefix6.parse("2001:db8:5::/64"), nextHop, null, 1, 100L, null),
            new Ipv6StaticRoute(
                Prefix6.parse("2001:db8:6::/64"), nextHop, null, 1, null, "TO-CORE"),
            new Ipv6StaticRoute(
                Prefix6.parse("2001:db8:7::/64"),
                Ip6.parse("fe80::2"),
                "Tunnel1",
                200,
                4294967295L,
                "ALL")));
    assertThat(
        c.getVrfs().get("V1").getIpv6StaticRoutes(),
        containsInAnyOrder(
            new Ipv6StaticRoute(
                Prefix6.parse("::/0"), Ip6.parse("2001:db8::2"), null, 1, null, null),
            new Ipv6StaticRoute(
                Prefix6.parse("2001:db8:8::/48"), null, "Loopback0", 5, null, null)));
    // IPv4 routes are stored apart.
    assertThat(c.getDefaultVrf().getStaticRoutes(), hasSize(1));
  }

  @Test
  void testIosIpv6RouteReferences() throws IOException {
    String hostname = "ios-ipv6-route";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ParseVendorConfigurationAnswerElement pvcae =
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot());
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(pvcae.getWarnings(), anEmptyMap());
    assertThat(ccae, hasNumReferrers(filename, INTERFACE, "GigabitEthernet0/0", 3));
    assertThat(ccae, hasUndefinedReference(filename, INTERFACE, "Tunnel1"));
  }

  @Test
  void testIosIpv6RouteWarnings() throws IOException {
    String hostname = "ios-ipv6-route-warnings";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ParseVendorConfigurationAnswerElement pvcae =
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot());

    assertThat(
        pvcae.getWarnings().get("configs/" + hostname).getParseWarnings(),
        contains(
            hasComment("unicast is not supported"),
            hasComment("A multicast administrative distance is not supported"),
            hasComment("A next-hop address after the administrative distance is not supported"),
            hasComment("multicast routes are not supported: the route is not stored"),
            hasComment("nexthop-vrf is not supported: the route is not stored"),
            hasComment("nexthop-vrf is not supported: the route is not stored")));

    CiscoConfiguration c = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);
    assertThat(
        c.getDefaultVrf().getIpv6StaticRoutes().stream()
            .map(Ipv6StaticRoute::getPrefix)
            .collect(ImmutableList.toImmutableList()),
        containsInAnyOrder(
            Prefix6.parse("2001:db8:1::/64"),
            Prefix6.parse("2001:db8:2::/64"),
            Prefix6.parse("2001:db8:3::/64")));
    assertThat(c.getVrfs(), not(hasKey("V1")));
  }

  @Test
  void testIosInterfaceIpv6TrafficFilter() {
    String hostname = "ios-interface-ipv6-traffic-filter";
    CiscoConfiguration c = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);
    Map<String, org.batfish.representation.cisco.Interface> ifaces = c.getInterfaces();

    org.batfish.representation.cisco.Interface i0 = ifaces.get("GigabitEthernet0/0");
    assertThat(i0.getIpv6IncomingFilter(), equalTo("V6_IN"));
    assertThat(i0.getIpv6OutgoingFilter(), equalTo("V6_OUT"));
    assertThat(i0.getIncomingFilter(), equalTo("V4_IN"));
    assertThat(i0.getOutgoingFilter(), nullValue());

    org.batfish.representation.cisco.Interface i1 = ifaces.get("GigabitEthernet0/1");
    assertThat(i1.getIpv6IncomingFilter(), equalTo("V6_UNDEFINED"));
    assertThat(i1.getIpv6OutgoingFilter(), nullValue());
    assertThat(i1.getIncomingFilter(), nullValue());

    org.batfish.representation.cisco.Interface i2 = ifaces.get("GigabitEthernet0/2");
    assertThat(i2.getIpv6IncomingFilter(), nullValue());
    assertThat(i2.getIpv6OutgoingFilter(), equalTo("V6_OUT"));
    assertThat(i2.getIpv6Addresses(), contains(ConcreteInterfaceAddress6.parse("2001:db8::1/64")));
  }

  @Test
  void testIosInterfaceIpv6TrafficFilterReferences() throws IOException {
    String hostname = "ios-interface-ipv6-traffic-filter";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ParseVendorConfigurationAnswerElement pvcae =
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot());
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(pvcae.getWarnings(), anEmptyMap());
    assertThat(ccae, hasNumReferrers(filename, IPV6_ACCESS_LIST_EXTENDED, "V6_IN", 1));
    assertThat(ccae, hasNumReferrers(filename, IPV6_ACCESS_LIST_EXTENDED, "V6_OUT", 2));
    assertThat(ccae, hasNumReferrers(filename, IPV6_ACCESS_LIST_EXTENDED, "V6_UNUSED", 0));
    assertThat(ccae, hasUndefinedReference(filename, IPV6_ACCESS_LIST, "V6_UNDEFINED"));
  }

  @Test
  void testIosRouteMapSetIpv6NextHop() throws IOException {
    String hostname = "ios-route-map-set-ipv6-next-hop";
    CiscoConfiguration c = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);

    assertThat(
        c.getRouteMaps().get("ONE").getClauses().get(10).getSetList(),
        contains(isA(RouteMapSetIpv6NextHopLine.class)));
    assertThat(
        ((RouteMapSetIpv6NextHopLine)
                c.getRouteMaps().get("ONE").getClauses().get(10).getSetList().get(0))
            .getNextHops(),
        contains(Ip6.parse("2001:db8::1")));
    assertThat(
        ((RouteMapSetIpv6NextHopLine)
                c.getRouteMaps().get("MANY").getClauses().get(10).getSetList().get(0))
            .getNextHops(),
        contains(Ip6.parse("2001:db8::1"), Ip6.parse("2001:db8::2"), Ip6.parse("fe80::3")));
    assertThat(
        c.getRouteMaps().get("PEER").getClauses().get(10).getSetList(),
        contains(isA(RouteMapSetIpv6NextHopPeerAddress.class)));

    List<RouteMapSetLine> both = c.getRouteMaps().get("BOTH").getClauses().get(10).getSetList();
    assertThat(
        both, contains(isA(RouteMapSetNextHopLine.class), isA(RouteMapSetIpv6NextHopLine.class)));
    assertThat(
        ((RouteMapSetNextHopLine) both.get(0)).getNextHops(), contains(Ip.parse("192.0.2.1")));

    assertThat(c.getRouteMaps().get("OTHER").getClauses().get(10).getSetList(), empty());

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    assertThat(
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot()).getWarnings(),
        anEmptyMap());
  }

  @Test
  void testIosInterfaceIpv6Address() {
    String hostname = "ios-interface-ipv6-address";
    CiscoConfiguration c = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);
    Map<String, org.batfish.representation.cisco.Interface> ifaces = c.getInterfaces();

    org.batfish.representation.cisco.Interface i0 = ifaces.get("GigabitEthernet0/0");
    assertThat(
        i0.getIpv6Addresses(),
        contains(
            ConcreteInterfaceAddress6.parse("2001:db8:1::1/64"),
            ConcreteInterfaceAddress6.parse("2001:db8:2::1/127"),
            ConcreteInterfaceAddress6.parse("2001:db8:3::/64")));
    assertThat(
        i0.getIpv6Eui64Addresses(), contains(ConcreteInterfaceAddress6.parse("2001:db8:3::/64")));
    assertThat(i0.getIpv6LinkLocalAddress(), equalTo(Ip6.parse("fe80::1")));
    assertTrue(i0.getIpv6Enable());
    assertFalse(i0.getIpv6AddressAutoconfig());

    org.batfish.representation.cisco.Interface i1 = ifaces.get("GigabitEthernet0/1");
    assertThat(i1.getIpv6LinkLocalAddress(), equalTo(Ip6.parse("fe80::2")));
    assertThat(i1.getIpv6Addresses(), empty());
    assertFalse(i1.getIpv6Enable());

    assertTrue(ifaces.get("GigabitEthernet0/2").getIpv6AddressAutoconfig());
    assertTrue(ifaces.get("GigabitEthernet0/3").getIpv6AddressAutoconfig());
    assertTrue(ifaces.get("GigabitEthernet0/4").getIpv6Enable());

    org.batfish.representation.cisco.Interface i5 = ifaces.get("GigabitEthernet0/5");
    assertThat(i5.getIpv6Addresses(), empty());
    assertThat(i5.getIpv6Eui64Addresses(), empty());
    assertThat(i5.getIpv6LinkLocalAddress(), nullValue());
    assertFalse(i5.getIpv6Enable());
    assertFalse(i5.getIpv6AddressAutoconfig());

    org.batfish.representation.cisco.Interface i6 = ifaces.get("GigabitEthernet0/6");
    assertThat(i6.getIpv6Addresses(), empty());
    assertThat(i6.getAddress(), equalTo(ConcreteInterfaceAddress.parse("192.0.2.1/24")));
  }

  @Test
  void testIosInterfaceIpv6AddressWarnings() throws IOException {
    String hostname = "ios-interface-ipv6-address";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ParseVendorConfigurationAnswerElement pvcae =
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot());

    assertThat(pvcae.getWarnings(), anEmptyMap());
  }

  @Test
  void testIosInterfaceStandbyWarnings() throws IOException {
    String hostname = "ios-interface-standby";
    Batfish batfish = getBatfishForConfigurationNames(hostname);

    String filename = "configs/" + hostname;

    ParseVendorConfigurationAnswerElement pvcae =
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot());
    assertThat(
        pvcae.getWarnings().get(filename).getParseWarnings(),
        containsInAnyOrder(
            hasComment("Expected HSRP version 1 group number in range 0-255, but got '500'"),
            hasComment("Expected HSRP version 2 group number in range 0-4095, but got '5000'")));
  }

  @Test
  void testIosInterfaceStandby() throws IOException {
    Configuration c = parseConfig("ios-interface-standby");
    Interface i = c.getAllInterfaces().get("Ethernet0");
    int group = 4095;

    assertThat(
        c,
        ConfigurationMatchers.hasTrackingGroups(
            equalTo(
                ImmutableMap.of(
                    "1",
                    interfaceActive("Tunnel1"),
                    generatedNegatedTrackMethodId("1"),
                    negatedReference("1"),
                    "2",
                    interfaceActive("Tunnel1"),
                    generatedNegatedTrackMethodId("2"),
                    negatedReference("2"),
                    "3",
                    // undefined interface
                    alwaysFalse(),
                    generatedNegatedTrackMethodId("3"),
                    negatedReference("3"),
                    "4",
                    interfaceActive("Tunnel1"),
                    generatedNegatedTrackMethodId("4"),
                    negatedReference("4")
                    // track 5 does not exist
                    ))));
    assertThat(
        i,
        hasHsrpGroup(
            group,
            HsrpGroupMatchers.hasAuthentication(
                sha256Digest("012345678901234567890123456789012345678"))));
    assertThat(i, hasHsrpGroup(group, HsrpGroupMatchers.hasHelloTime(500)));
    assertThat(i, hasHsrpGroup(group, HsrpGroupMatchers.hasHoldTime(2000)));
    assertThat(i, hasHsrpGroup(group, HsrpGroupMatchers.hasIps(contains(Ip.parse("10.0.0.1")))));
    assertThat(i, hasHsrpGroup(group, HsrpGroupMatchers.hasPriority(105)));
    assertThat(i, hasHsrpGroup(group, HsrpGroupMatchers.hasPreempt()));
    assertThat(
        i,
        hasHsrpGroup(
            group,
            hasTrackActions(
                equalTo(
                    ImmutableMap.of(
                        generatedNegatedTrackMethodId("1"), new DecrementPriority(20),
                        // TODO: support actual shutdown
                        generatedNegatedTrackMethodId("2"), new DecrementPriority(255),
                        generatedNegatedTrackMethodId("3"), new DecrementPriority(20),
                        generatedNegatedTrackMethodId("4"), new DecrementPriority(10))))));
    assertThat(i, hasHsrpVersion("2"));
  }

  @Test
  void testIosInterfaceVrrpExtraction() {
    CiscoConfiguration vc = parseCiscoConfig("ios-interface-vrrp", ConfigurationFormat.CISCO_IOS);
    assertThat(vc.getVrrpGroups(), hasKeys("Ethernet0"));
    Map<Integer, org.batfish.representation.cisco.VrrpGroup> groups =
        vc.getVrrpGroups().get("Ethernet0").getVrrpGroups();
    assertThat(groups, hasKeys(1, 2, 3, 4));
    {
      org.batfish.representation.cisco.VrrpGroup g = groups.get(1);
      assertThat(g.getVirtualAddress(), equalTo(Ip.parse("10.0.0.1")));
      assertThat(g.getPriority(), equalTo(90));
      // preempt defaults to on, so only the negation appears in a running config
      assertFalse(g.getPreempt());
    }
    // affirmative form, with and without a delay
    assertTrue(groups.get(2).getPreempt());
    assertTrue(groups.get(3).getPreempt());
    // no preempt statement at all
    assertTrue(groups.get(4).getPreempt());
  }

  @Test
  void testIosInterfaceVrrpConversion() throws IOException {
    Configuration c = parseConfig("ios-interface-vrrp");
    Interface i = c.getAllInterfaces().get("Ethernet0");
    assertThat(i.getVrrpGroups(), hasKeys(1, 2, 3, 4));
    org.batfish.datamodel.VrrpGroup g = i.getVrrpGroups().get(1);
    assertThat(g.getVirtualAddresses().get("Ethernet0"), contains(Ip.parse("10.0.0.1")));
    assertThat(g.getPriority(), equalTo(90));
    assertFalse(g.getPreempt());
    assertTrue(i.getVrrpGroups().get(2).getPreempt());
    assertTrue(i.getVrrpGroups().get(3).getPreempt());
    assertTrue(i.getVrrpGroups().get(4).getPreempt());
  }

  @Test
  void testIosHttpInspection() throws IOException {
    String hostname = "ios-http-inspection";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(ccae, hasNumReferrers(filename, INSPECT_CLASS_MAP, "ci", 1));
    assertThat(ccae, hasNumReferrers(filename, INSPECT_CLASS_MAP, "ciunused", 0));
    assertThat(
        ccae,
        hasUndefinedReference(
            filename, INSPECT_CLASS_MAP, "ciundefined", INSPECT_POLICY_MAP_INSPECT_CLASS));
  }

  @Test
  void testIosIpRouteVrf() throws IOException {
    String hostname = "ios-ip-route-vrf";
    String vrf = "management";
    Configuration c = parseConfig(hostname);

    assertThat(
        c,
        hasVrfs(
            hasEntry(
                equalTo(vrf),
                hasStaticRoutes(
                    equalTo(
                        ImmutableSet.of(
                            StaticRoute.testBuilder()
                                .setAdministrativeCost(1)
                                .setNetwork(Prefix.ZERO)
                                .setNextHopIp(Ip.parse("1.2.3.4"))
                                .build()))))));
  }

  /** Tests that Cisco parser doesn't crash in conversion for incomplete ipsec profile. */
  @Test
  void testIosIpsecIncomplete() throws IOException {
    // doesn't crash.
    parseConfig("ios-ipsec-gh-5849");
    parseConfig("ios-ipsec-ghe-5274");
  }

  @Test
  void testIosIsisConfigOnInterface() throws IOException {
    String hostname = "ios-isis";
    Configuration c = parseConfig(hostname);

    assertThat(c, hasInterface("Loopback0", hasIsis(hasLevel2(notNullValue()))));
    assertThat(c, hasInterface("Loopback100", hasIsis(nullValue())));
    // interface-level "isis enable" makes the interface an active IS-IS interface
    assertThat(c, hasInterface("Loopback101", hasIsis(hasLevel2(notNullValue()))));
    // interface-level "isis passive" still models IS-IS on the interface (passive)
    assertThat(c, hasInterface("Loopback102", hasIsis(hasLevel2(notNullValue()))));
  }

  @Test
  void testIosIsisVrf() throws IOException {
    Configuration c = parseConfig("ios-isis-vrf");

    org.batfish.datamodel.isis.IsisProcess core = c.getDefaultVrf().getIsisProcess();
    assertThat(core.getNetAddress(), equalTo(new IsoAddress("49.0001.0000.0000.0001.00")));
    assertThat(core.getLevel1(), nullValue());
    assertThat(core.getLevel2(), notNullValue());

    org.batfish.datamodel.isis.IsisProcess v1 = c.getVrfs().get("v1").getIsisProcess();
    assertThat(v1.getNetAddress(), equalTo(new IsoAddress("49.000b.0000.0001.0001.00")));
    assertThat(v1.getLevel1(), notNullValue());
    assertThat(v1.getLevel2(), nullValue());

    org.batfish.datamodel.isis.IsisProcess v2 = c.getVrfs().get("v2").getIsisProcess();
    assertThat(v2.getNetAddress(), equalTo(new IsoAddress("49.000c.0000.0001.0001.00")));

    // passive-interface default applies only to interfaces in the process's VRF
    assertThat(
        c.getAllInterfaces().get("GigabitEthernet1").getIsis().getLevel2().getMode(),
        equalTo(IsisInterfaceMode.ACTIVE));
    assertThat(
        c.getAllInterfaces().get("GigabitEthernet2").getIsis().getLevel1().getMode(),
        equalTo(IsisInterfaceMode.ACTIVE));
    assertThat(
        c.getAllInterfaces().get("GigabitEthernet3").getIsis().getLevel2().getMode(),
        equalTo(IsisInterfaceMode.PASSIVE));
  }

  @Test
  void testIosKeyring() throws IOException {
    String hostname = "ios-keyrings";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(ccae, hasNumReferrers(filename, KEYRING, "kused", 1));
    assertThat(ccae, hasNumReferrers(filename, KEYRING, "kunused", 0));
    assertThat(
        ccae, hasUndefinedReference(filename, KEYRING, "kundefined", ISAKMP_PROFILE_KEYRING));
  }

  @Test
  void testIosNativeVlan() throws IOException {
    String hostname = "ios-native-vlan";
    Configuration c = parseConfig(hostname);

    assertThat(c, hasInterface("Ethernet1", hasNativeVlan(nullValue())));
    assertThat(c, hasInterface("Ethernet2", hasNativeVlan(3)));
    assertThat(c, hasInterface("Ethernet3", hasNativeVlan(1)));
  }

  @Test
  void testIosNeighborDefaultOriginateRouteMapsAsGenerationPolicies() throws IOException {
    /*
                              Listener 2
                                  |
                               (Peer 2)
       Listener 1 -- (Peer 1) Originator (Peer 3) -- Listener 3

     All listeners have EBGP sessions established with the originator, and the originator has
     default-originate configured for all three peers. Some peers also have a route-map configured
     with default-originate, which will act as a generation policy for the default route.

      - Peer 1: default-originate has no route-map attached, but there is a route-map configured as
        an export policy that denies the default route. However, the default-originate route doesn't
        go through configured export policies, so should reach listener 1.

      - Peer 2: default-originate has a route-map attached that permits routes to 1.2.3.4; the
      originator has a static route to 1.2.3.4, so default route should still be generated.

      - Peer 3: default-originate has a route-map attached that permits routes to 5.6.7.8; the
      originator has no route to 5.6.7.8, so no default route should appear on listener 3.
    */
    String testrigName = "ios-default-originate";
    String originatorName = "originator";
    String l1Name = "listener1";
    String l2Name = "listener2";
    String l3Name = "listener3";
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(
                    TESTRIGS_PREFIX + testrigName,
                    ImmutableList.of(originatorName, l1Name, l2Name, l3Name))
                .build(),
            _folder);

    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    DataPlane dp = batfish.loadDataPlane(snapshot);
    Set<AbstractRoute> l1Routes = dp.getRibs().get(l1Name, DEFAULT_VRF_NAME).getRoutes();
    Set<AbstractRoute> l2Routes = dp.getRibs().get(l2Name, DEFAULT_VRF_NAME).getRoutes();
    Set<AbstractRoute> l3Routes = dp.getRibs().get(l3Name, DEFAULT_VRF_NAME).getRoutes();

    // Listener 1
    Ip originatorId = Ip.parse("1.1.1.1");
    Ip originatorIp = Ip.parse("10.1.1.1");
    long originatorAs = 1L;
    Bgpv4Route expected =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.ZERO)
            .setNextHopIp(originatorIp)
            .setAdmin(20)
            .setAsPath(AsPath.of(AsSet.of(originatorAs)))
            .setLocalPreference(100)
            .setOriginatorIp(originatorId)
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.BGP)
            .setSrcProtocol(RoutingProtocol.BGP)
            .setReceivedFrom(ReceivedFromIp.of(originatorIp))
            .build();
    assertThat(l1Routes, hasItem(expected));

    // Listener 2
    originatorIp = Ip.parse("10.2.2.1");
    expected =
        expected.toBuilder()
            .setNextHopIp(originatorIp)
            .setReceivedFrom(ReceivedFromIp.of(originatorIp))
            .build();
    assertThat(l2Routes, hasItem(expected));

    // Listener 3
    assertThat(l3Routes, not(hasItem(hasPrefix(Prefix.ZERO))));
  }

  @Test
  void testIosRedistributeStaticDefaultWithDefaultOriginatePolicy() throws IOException {
    /*
       Listener 1 -- (Peer 1) Originator (Peer 2) -- Listener 2

     Both listeners have EBGP sessions established with the originator. The originator has
     default-originate configured on both peers, but with a generation policy that only matches
     routes to 1.2.3.4, so default routes won't be generated. This way both peers' BGP export
     policies include the default route export policy, but we don't have to worry about the
     default-originate route overwriting other default routes in neighbors' RIBs.

     The originator has a static default route which is added to BGP via a network statement with
     a route-map that sets community 50, so we can be certain of the route's origin in neighbors.

     We should see the redistributed local route in the originator's BGP RIB.

     Peer 1 has no outbound route-map, so the static route should be redistributed to listener 1.

     Peer 2 has an outbound route-map that denies 0.0.0.0/0, so no default route on listener 2.
    */
    String testrigName = "ios-default-originate";
    String originatorName = "originator-static-route";
    String l1Name = "listener1";
    String l2Name = "listener2";
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(
                    TESTRIGS_PREFIX + testrigName, ImmutableList.of(originatorName, l1Name, l2Name))
                .build(),
            _folder);

    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    DataPlane dp = batfish.loadDataPlane(snapshot);
    Set<Bgpv4Route> originatorBgpRoutes = dp.getBgpRoutes().get(originatorName, DEFAULT_VRF_NAME);
    Set<AbstractRoute> l1Routes = dp.getRibs().get(l1Name, DEFAULT_VRF_NAME).getRoutes();
    Set<AbstractRoute> l2Routes = dp.getRibs().get(l2Name, DEFAULT_VRF_NAME).getRoutes();

    Ip originatorId = Ip.parse("1.1.1.1");
    Bgpv4Route redistributedStaticRoute =
        Bgpv4Route.builder()
            .setCommunities(ImmutableSet.of(StandardCommunity.of(50)))
            .setNetwork(Prefix.ZERO)
            .setNextHop(NextHopDiscard.instance())
            .setNonRouting(true)
            .setAdmin(20)
            .setAsPath(AsPath.empty())
            .setLocalPreference(100)
            .setOriginatorIp(originatorId)
            .setOriginMechanism(REDISTRIBUTE)
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.BGP)
            .setSrcProtocol(RoutingProtocol.STATIC)
            .setReceivedFrom(ReceivedFromSelf.instance()) // indicates local origination
            .setWeight(DEFAULT_LOCAL_BGP_WEIGHT)
            .build();

    // Redistributed route should be in originator's BGP RIB as a local route
    assertThat(originatorBgpRoutes, hasItem(redistributedStaticRoute));

    // Listener 1 should have received the static route
    Ip originatorIp = Ip.parse("10.1.1.1");
    long originatorAs = 1L;
    Bgpv4Route exportedRoute =
        redistributedStaticRoute.toBuilder()
            .setAsPath(AsPath.of(AsSet.of(originatorAs)))
            .setNextHop(NextHopIp.of(originatorIp))
            .setNonRouting(false)
            .setReceivedFrom(ReceivedFromIp.of(originatorIp))
            .setSrcProtocol(RoutingProtocol.BGP)
            .setWeight(0)
            .setOriginMechanism(LEARNED)
            .build();
    assertThat(l1Routes, hasItem(exportedRoute));

    // Listener 2 should not have received the static route since export policy prevents it
    assertThat(l2Routes, not(hasItem(hasPrefix(Prefix.ZERO))));
  }

  @Test
  void testIosObjectGroupNetwork() throws IOException {
    String hostname = "ios-object-group-network";
    String filename = "configs/" + hostname;
    Configuration c = parseConfig(hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    Ip ognWildcardIp = Ip.parse("1.128.0.0");
    Ip ognHostIp = Ip.parse("2.0.0.1");
    Ip ognUnmatchedIp = Ip.parse("2.0.0.0");

    String ognNameHost = "ogn_host";
    String ognNameIndirect = "ogn_indirect";
    String ognNameNetworkObject = "ogn_network_object";
    String ognNameNetworkObjectIndirect = "ogn_object_group_indirect";
    String ognNameUndef = "ogn_undef";
    String ognNameUnused = "ogn_unused";
    String ognNameWildcard = "ogn_wildcard";

    /* Each object group should permit an IP iff it is in its space. */
    assertThat(c, hasIpSpace(ognNameHost, containsIp(ognHostIp)));
    assertThat(c, hasIpSpace(ognNameHost, not(containsIp(ognUnmatchedIp))));
    assertThat(c, hasIpSpace(ognNameIndirect, containsIp(ognWildcardIp, c.getIpSpaces())));
    assertThat(c, hasIpSpace(ognNameIndirect, not(containsIp(ognUnmatchedIp, c.getIpSpaces()))));
    assertThat(c, hasIpSpace(ognNameNetworkObject, containsIp(ognHostIp)));
    assertThat(c, hasIpSpace(ognNameNetworkObject, containsIp(ognWildcardIp)));
    assertThat(c, hasIpSpace(ognNameNetworkObject, not(containsIp(ognUnmatchedIp))));
    assertThat(c, hasIpSpace(ognNameNetworkObjectIndirect, containsIp(ognHostIp, c.getIpSpaces())));
    assertThat(
        c, hasIpSpace(ognNameNetworkObjectIndirect, containsIp(ognWildcardIp, c.getIpSpaces())));
    assertThat(
        c,
        hasIpSpace(ognNameNetworkObjectIndirect, not(containsIp(ognUnmatchedIp, c.getIpSpaces()))));
    assertThat(c, hasIpSpace(ognNameUnused, not(containsIp(ognUnmatchedIp))));
    assertThat(c, hasIpSpace(ognNameWildcard, containsIp(ognWildcardIp)));
    assertThat(c, hasIpSpace(ognNameWildcard, not(containsIp(ognUnmatchedIp))));

    /* Confirm the used object groups have the correct number of referrers */
    assertThat(ccae, hasNumReferrers(filename, NETWORK_OBJECT_GROUP, ognNameWildcard, 2));
    assertThat(ccae, hasNumReferrers(filename, NETWORK_OBJECT_GROUP, ognNameHost, 1));
    assertThat(ccae, hasNumReferrers(filename, NETWORK_OBJECT_GROUP, ognNameIndirect, 1));
    /* Confirm the unused object group has no referrers */
    assertThat(ccae, hasNumReferrers(filename, NETWORK_OBJECT_GROUP, ognNameUnused, 0));
    /* Confirm the undefined reference shows up as such */
    assertThat(ccae, hasUndefinedReference(filename, NETWORK_OBJECT_GROUP, ognNameUndef));
  }

  @Test
  void testIosObjectGroupProtocol() throws IOException {
    String hostname = "ios-object-group-protocol";
    String filename = "configs/" + hostname;
    Configuration c = parseConfig(hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    String ogpIcmpName = "ogp1";
    String ogpTcpUdpName = "ogp2";
    String ogpEmptyName = "ogp3";
    String ogpDuplicateName = "ogp4";
    String ogpUnusedName = "ogp5";
    String ogpUndefName = "ogpundef";
    String aclIcmpName = "aclicmp";
    String aclTcpUdpName = "acltcpudp";
    String aclEmptyName = "aclempty";
    String aclDuplicateName = "aclduplicate";
    String aclUndefName = "aclundef";
    String ogpAclIcmpName = computeProtocolObjectGroupAclName(ogpIcmpName);
    String ogpAclTcpUdpName = computeProtocolObjectGroupAclName(ogpTcpUdpName);
    String ogpAclEmptyName = computeProtocolObjectGroupAclName(ogpEmptyName);
    String ogpAclDuplicateName = computeProtocolObjectGroupAclName(ogpDuplicateName);
    Flow icmpFlow =
        Flow.builder()
            .setIngressNode("")
            .setIpProtocol(IpProtocol.ICMP)
            .setIcmpCode(0)
            .setIcmpType(0)
            .build();
    Flow tcpFlow =
        Flow.builder()
            .setIngressNode("")
            .setIpProtocol(IpProtocol.TCP)
            .setSrcPort(0)
            .setDstPort(0)
            .build();

    /* Confirm the used object groups have referrers */
    assertThat(ccae, hasNumReferrers(filename, PROTOCOL_OBJECT_GROUP, ogpIcmpName, 1));
    assertThat(ccae, hasNumReferrers(filename, PROTOCOL_OBJECT_GROUP, ogpTcpUdpName, 1));
    assertThat(ccae, hasNumReferrers(filename, PROTOCOL_OBJECT_GROUP, ogpEmptyName, 1));
    /* Confirm the unused object group has no referrers */
    assertThat(ccae, hasNumReferrers(filename, PROTOCOL_OBJECT_GROUP, ogpUnusedName, 0));
    /* Confirm the undefined reference shows up as such */
    assertThat(
        ccae, hasUndefinedReference(filename, PROTOCOL_OR_SERVICE_OBJECT_GROUP, ogpUndefName));

    /*
     * Icmp protocol object group and the acl referencing it should only accept Icmp and reject Tcp
     */
    assertThat(c, hasIpAccessList(ogpAclIcmpName, accepts(icmpFlow, null, c)));
    assertThat(c, hasIpAccessList(ogpAclIcmpName, rejects(tcpFlow, null, c)));
    assertThat(c, hasIpAccessList(aclIcmpName, accepts(icmpFlow, null, c)));
    assertThat(c, hasIpAccessList(aclIcmpName, rejects(tcpFlow, null, c)));

    /*
     * TcpUdp protocol object group and the acl referencing it should reject Icmp and accept Tcp
     */
    assertThat(c, hasIpAccessList(ogpAclTcpUdpName, rejects(icmpFlow, null, c)));
    assertThat(c, hasIpAccessList(ogpAclTcpUdpName, accepts(tcpFlow, null, c)));
    assertThat(c, hasIpAccessList(aclTcpUdpName, rejects(icmpFlow, null, c)));
    assertThat(c, hasIpAccessList(aclTcpUdpName, accepts(tcpFlow, null, c)));

    /*
     * Empty protocol object group and the acl referencing it should reject everything
     */
    assertThat(c, hasIpAccessList(ogpAclEmptyName, rejects(icmpFlow, null, c)));
    assertThat(c, hasIpAccessList(ogpAclEmptyName, rejects(tcpFlow, null, c)));
    assertThat(c, hasIpAccessList(aclEmptyName, rejects(icmpFlow, null, c)));
    assertThat(c, hasIpAccessList(aclEmptyName, rejects(tcpFlow, null, c)));

    /*
     * Empty protocol object group that is erroneously redefined should still reject everything
     */
    assertThat(c, hasIpAccessList(ogpAclDuplicateName, rejects(icmpFlow, null, c)));
    assertThat(c, hasIpAccessList(ogpAclDuplicateName, rejects(tcpFlow, null, c)));
    assertThat(c, hasIpAccessList(aclDuplicateName, rejects(icmpFlow, null, c)));
    assertThat(c, hasIpAccessList(aclDuplicateName, rejects(tcpFlow, null, c)));

    /*
     * Undefined protocol object group should reject everything
     */
    assertThat(c, hasIpAccessList(aclUndefName, rejects(icmpFlow, null, c)));
    assertThat(c, hasIpAccessList(aclUndefName, rejects(tcpFlow, null, c)));
  }

  @Test
  void testIosAclPortGroup() throws IOException {
    String hostname = "ios-acl-portgroup";
    String filename = "configs/" + hostname;
    Configuration c = parseConfig(hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    /* Confirm the used object groups have referrers */
    assertThat(ccae, hasNumReferrers(filename, IP_PORT_OBJECT_GROUP, "ogipBase", 2));
    assertThat(ccae, hasNumReferrers(filename, IP_PORT_OBJECT_GROUP, "ogipEmpty", 1));
    /* Confirm the unused object group has no referrers */
    assertThat(ccae, hasNumReferrers(filename, IP_PORT_OBJECT_GROUP, "ogipUnused", 0));
    /* Confirm the undefined reference shows up as such */
    assertThat(ccae, hasUndefinedReference(filename, IP_PORT_OBJECT_GROUP, "ogipUndefined"));

    int inGroupPort = 111;
    int outGroupPort = 42;
    Flow.Builder fb = Flow.builder().setIngressNode("").setIpProtocol(IpProtocol.TCP);
    Flow inFlowSrc = fb.setSrcPort(inGroupPort).setDstPort(outGroupPort).build();
    Flow inFlowDst = fb.setSrcPort(outGroupPort).setDstPort(inGroupPort).build();
    Flow outFlow = fb.setSrcPort(outGroupPort).setDstPort(outGroupPort).build();

    /* The base acl permits inFlows and rejects outFlows */
    assertThat(c, hasIpAccessList("aclBase", accepts(inFlowSrc, null, c)));
    assertThat(c, hasIpAccessList("aclBase", accepts(inFlowDst, null, c)));
    assertThat(c, hasIpAccessList("aclBase", rejects(outFlow, null, c)));

    // TODO: The semantics of empty, duplicate, and undefined groups below have not been lab tested

    /* The empty acl reject inFlows */
    assertThat(c, hasIpAccessList("aclEmpty", rejects(inFlowSrc, null, c)));

    /* The duplicate acl rejects inFlows because the earlier (empty) definition wins */
    assertThat(c, hasIpAccessList("aclDuplicate", rejects(inFlowSrc, null, c)));

    /* The undefined acl rejects inFlows because the earlier (empty) definition wins */
    assertThat(c, hasIpAccessList("aclUndefined", rejects(inFlowSrc, null, c)));
  }

  @Test
  void testObjectGroupIpPortExtraction() {
    String hostname = "ios-object-group-ip-port";
    CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);

    assertTrue(vc.getObjectGroups().containsKey("ogip"));
    PortObjectGroup group = (PortObjectGroup) vc.getObjectGroups().get("ogip");
    assertThat(group.getLines().size(), equalTo(5));
  }

  @Test
  void testIosObjectGroupService() throws IOException {
    String hostname = "ios-object-group-service";
    String filename = "configs/" + hostname;
    Configuration c = parseConfig(hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    /* Confirm the used object groups have referrers */
    assertThat(ccae, hasNumReferrers(filename, SERVICE_OBJECT_GROUP, "og-icmp", 2));
    assertThat(ccae, hasNumReferrers(filename, SERVICE_OBJECT_GROUP, "og-tcp", 1));
    /* Confirm the unused object group has no referrers */
    assertThat(ccae, hasNumReferrers(filename, SERVICE_OBJECT_GROUP, "og-udp", 0));
    /* Confirm the undefined reference shows up as such */
    assertThat(ccae, hasUndefinedReference(filename, PROTOCOL_OR_SERVICE_OBJECT_GROUP, "og-undef"));

    /* og-icmp */
    assertThat(
        c,
        hasIpAccessList(
            computeServiceObjectGroupAclName("og-icmp"),
            hasLines(
                isExprAclLineThat(hasMatchCondition(equalTo(matchIpProtocol(IpProtocol.ICMP)))))));

    /* og-icmp-specific */
    Flow.Builder testFlow =
        Flow.builder()
            .setIngressNode(c.getHostname())
            .setSrcIp(Ip.ZERO)
            .setDstIp(Ip.ZERO)
            .setIpProtocol(IpProtocol.ICMP);
    assertThat(
        c,
        hasIpAccessList(
            computeServiceObjectGroupAclName("og-icmp-specific"),
            allOf(
                accepts(
                    testFlow.setIcmpType(IcmpType.ECHO_REQUEST).setIcmpCode(0).build(), null, c),
                // echo is both type/code
                rejects(
                    testFlow.setIcmpType(IcmpType.ECHO_REQUEST).setIcmpCode(1).build(), null, c),
                // echo-reply is both type/code
                accepts(testFlow.setIcmpType(IcmpType.ECHO_REPLY).setIcmpCode(0).build(), null, c),
                rejects(testFlow.setIcmpType(IcmpType.ECHO_REPLY).setIcmpCode(1).build(), null, c),
                // time-exceeded is just type
                accepts(
                    testFlow.setIcmpType(IcmpType.TIME_EXCEEDED).setIcmpCode(0).build(), null, c),
                accepts(
                    testFlow.setIcmpType(IcmpType.TIME_EXCEEDED).setIcmpCode(1).build(), null, c),
                // unreacbale is just type
                accepts(
                    testFlow.setIcmpType(IcmpType.DESTINATION_UNREACHABLE).setIcmpCode(0).build(),
                    null,
                    c),
                accepts(
                    testFlow.setIcmpType(IcmpType.DESTINATION_UNREACHABLE).setIcmpCode(1).build(),
                    null,
                    c))));

    /* og-tcp */
    assertThat(
        c,
        hasIpAccessList(
            computeServiceObjectGroupAclName("og-tcp"),
            hasLines(
                isExprAclLineThat(
                    hasMatchCondition(
                        isOrMatchExprThat(
                            hasDisjuncts(
                                containsInAnyOrder(
                                    ImmutableList.of(
                                        isMatchHeaderSpaceThat(
                                            hasHeaderSpace(
                                                allOf(
                                                    hasIpProtocols(contains(IpProtocol.TCP)),
                                                    hasDstPorts(hasItem(new SubRange(65500)))))),
                                        isMatchHeaderSpaceThat(
                                            hasHeaderSpace(
                                                allOf(
                                                    hasIpProtocols(contains(IpProtocol.TCP)),
                                                    hasDstPorts(
                                                        hasItem(
                                                            new SubRange(
                                                                NamedPort.DOMAIN.number())))))),
                                        isMatchHeaderSpaceThat(
                                            hasHeaderSpace(
                                                allOf(
                                                    hasIpProtocols(contains(IpProtocol.TCP)),
                                                    hasDstPorts(
                                                        hasItem(
                                                            new SubRange(
                                                                NamedPort.CMDtcp_OR_SYSLOGudp
                                                                    .number())))))),
                                        isMatchHeaderSpaceThat(
                                            hasHeaderSpace(
                                                allOf(
                                                    hasIpProtocols(contains(IpProtocol.TCP)),
                                                    hasDstPorts(
                                                        hasItem(
                                                            new SubRange(
                                                                NamedPort.HTTP
                                                                    .number())))))))))))))));
    /* og-udp */
    assertThat(
        c,
        hasIpAccessList(
            computeServiceObjectGroupAclName("og-udp"),
            hasLines(
                isExprAclLineThat(
                    hasMatchCondition(
                        isOrMatchExprThat(
                            hasDisjuncts(
                                containsInAnyOrder(
                                    ImmutableList.of(
                                        isMatchHeaderSpaceThat(
                                            hasHeaderSpace(
                                                allOf(
                                                    hasIpProtocols(contains(IpProtocol.UDP)),
                                                    hasDstPorts(hasItem(new SubRange(65501)))))),
                                        isMatchHeaderSpaceThat(
                                            hasHeaderSpace(
                                                allOf(
                                                    hasIpProtocols(contains(IpProtocol.UDP)),
                                                    hasDstPorts(
                                                        hasItem(
                                                            new SubRange(
                                                                NamedPort.NTP.number())))))),
                                        isMatchHeaderSpaceThat(
                                            hasHeaderSpace(
                                                allOf(
                                                    hasIpProtocols(contains(IpProtocol.UDP)),
                                                    hasDstPorts(
                                                        hasItem(
                                                            new SubRange(
                                                                NamedPort.SNMPTRAP.number())))))),
                                        isMatchHeaderSpaceThat(
                                            hasHeaderSpace(
                                                allOf(
                                                    hasIpProtocols(contains(IpProtocol.UDP)),
                                                    hasDstPorts(
                                                        hasItem(
                                                            new SubRange(
                                                                NamedPort.CMDtcp_OR_SYSLOGudp
                                                                    .number())))))),
                                        isMatchHeaderSpaceThat(
                                            hasHeaderSpace(
                                                allOf(
                                                    hasIpProtocols(contains(IpProtocol.UDP)),
                                                    hasDstPorts(
                                                        hasItem(
                                                            new SubRange(
                                                                NamedPort.TFTP
                                                                    .number())))))))))))))));
  }

  @Test
  void testIosOspfDefaultOriginateAlways() throws IOException {
    /*   ________      ________      ________
        |   R1   |    |        |    |   R2   |
        | Area 0 |----|  ABR   |----| Area 1 |
        |        |    |        |    |  NSSA  |
         --------      --------      --------
      ABR has `default-information originate always` configured at the process level, so R1 should
      install a default route to the ABR even though the ABR has no default route of its own. R2
      should not install a default route because it's in an NSSA.
    */

    String testrigName = "ospf-default-originate";
    String area0Name = "ios-area-0";
    String area1NssaName = "ios-area-1-nssa";
    String originatorName = "originator-always";
    List<String> configurationNames = ImmutableList.of(area0Name, area1NssaName, originatorName);
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);
    Map<String, Configuration> configurations = batfish.loadConfigurations(batfish.getSnapshot());
    Configuration abr = configurations.get(originatorName);

    // Sanity check: ensure the ABR has a generated default route in its OSPF process
    Set<GeneratedRoute> abrOspfGeneratedRoutes =
        abr.getVrfs().get(DEFAULT_VRF_NAME).getOspfProcesses().get("1").getGeneratedRoutes();
    assertThat(abrOspfGeneratedRoutes, contains(hasPrefix(Prefix.ZERO)));

    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    DataPlane dp = batfish.loadDataPlane(snapshot);
    Set<AbstractRoute> area0Routes = dp.getRibs().get(area0Name, DEFAULT_VRF_NAME).getRoutes();
    Set<AbstractRoute> area1NssaRoutes =
        dp.getRibs().get(area1NssaName, DEFAULT_VRF_NAME).getRoutes();
    Set<AbstractRoute> abrRoutes = dp.getRibs().get(originatorName, DEFAULT_VRF_NAME).getRoutes();

    // R1 should have default route, but the ABR and R2 should not
    assertThat(
        area0Routes, hasItem(allOf(hasPrefix(Prefix.ZERO), hasProtocol(RoutingProtocol.OSPF_E2))));
    assertThat(area1NssaRoutes, not(hasItem(hasPrefix(Prefix.ZERO))));
    assertThat(abrRoutes, not(hasItem(hasPrefix(Prefix.ZERO))));
  }

  @Test
  void testIosOspfDefaultOriginateNoRoute() throws IOException {
    /*   ________      ________      ________
        |   R1   |    |        |    |   R2   |
        | Area 0 |----|  ABR   |----| Area 1 |
        |        |    |        |    |  NSSA  |
         --------      --------      --------
      ABR has `default-information originate` configured at the process level, but no default route
      in its RIB, so it should not export a default route.
    */

    String testrigName = "ospf-default-originate";
    String area0Name = "ios-area-0";
    String area1NssaName = "ios-area-1-nssa";
    String originatorName = "originator-no-route";
    List<String> configurationNames = ImmutableList.of(area0Name, area1NssaName, originatorName);
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);
    Map<String, Configuration> configurations = batfish.loadConfigurations(batfish.getSnapshot());
    Configuration abr = configurations.get(originatorName);

    // Sanity check: ensure the ABR has a generated default route in its OSPF process
    Set<GeneratedRoute> abrOspfGeneratedRoutes =
        abr.getVrfs().get(DEFAULT_VRF_NAME).getOspfProcesses().get("1").getGeneratedRoutes();
    assertThat(abrOspfGeneratedRoutes, contains(hasPrefix(Prefix.ZERO)));

    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    DataPlane dp = batfish.loadDataPlane(snapshot);
    Set<AbstractRoute> area0Routes = dp.getRibs().get(area0Name, DEFAULT_VRF_NAME).getRoutes();
    Set<AbstractRoute> area1NssaRoutes =
        dp.getRibs().get(area1NssaName, DEFAULT_VRF_NAME).getRoutes();
    Set<AbstractRoute> abrRoutes = dp.getRibs().get(originatorName, DEFAULT_VRF_NAME).getRoutes();

    // None should have default route
    assertThat(area0Routes, not(hasItem(hasPrefix(Prefix.ZERO))));
    assertThat(area1NssaRoutes, not(hasItem(hasPrefix(Prefix.ZERO))));
    assertThat(abrRoutes, not(hasItem(hasPrefix(Prefix.ZERO))));
  }

  @Test
  void testIosOspfDefaultOriginateStaticRoute() throws IOException {
    /*   ________      ________      ________
        |   R1   |    |        |    |   R2   |
        | Area 0 |----|  ABR   |----| Area 1 |
        |        |    |        |    |  NSSA  |
         --------      --------      --------
      ABR has `default-information originate` configured at the process level and a statically
      configured default route, so it should advertise the default route to R1.
    */

    String testrigName = "ospf-default-originate";
    String area0Name = "ios-area-0";
    String area1NssaName = "ios-area-1-nssa";
    String originatorName = "originator-static-route";
    List<String> configurationNames = ImmutableList.of(area0Name, area1NssaName, originatorName);
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);
    Map<String, Configuration> configurations = batfish.loadConfigurations(batfish.getSnapshot());
    Configuration abr = configurations.get(originatorName);

    // Sanity check: ensure the ABR has a generated default route in its OSPF process
    Set<GeneratedRoute> abrOspfGeneratedRoutes =
        abr.getVrfs().get(DEFAULT_VRF_NAME).getOspfProcesses().get("1").getGeneratedRoutes();
    assertThat(abrOspfGeneratedRoutes, contains(hasPrefix(Prefix.ZERO)));

    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    DataPlane dp = batfish.loadDataPlane(snapshot);
    Set<AbstractRoute> area0Routes = dp.getRibs().get(area0Name, DEFAULT_VRF_NAME).getRoutes();
    Set<AbstractRoute> area1NssaRoutes =
        dp.getRibs().get(area1NssaName, DEFAULT_VRF_NAME).getRoutes();
    Set<AbstractRoute> abrRoutes = dp.getRibs().get(originatorName, DEFAULT_VRF_NAME).getRoutes();

    // R1 should have default route, but the ABR and R2 should not
    assertThat(
        area0Routes, hasItem(allOf(hasPrefix(Prefix.ZERO), hasProtocol(RoutingProtocol.OSPF_E2))));
    assertThat(area1NssaRoutes, not(hasItem(hasPrefix(Prefix.ZERO))));
    assertThat(
        abrRoutes, hasItem(allOf(hasPrefix(Prefix.ZERO), hasProtocol(RoutingProtocol.STATIC))));
  }

  @Test
  void testIosOspfDefaultOriginateCondition() throws IOException {
    Configuration c = parseConfig("ios-ospf-default-originate-condition");
    StaticRoute staticDefault =
        StaticRoute.testBuilder().setNetwork(Prefix.ZERO).setAdministrativeCost(1).build();
    OspfExternalType2Route ospfDefault =
        (OspfExternalType2Route)
            OspfExternalType2Route.builder()
                .setNetwork(Prefix.ZERO)
                .setNextHop(NextHopDiscard.instance())
                .setAdmin(110)
                .setMetric(1)
                .setLsaMetric(1)
                .setArea(0L)
                .setCostToAdvertiser(1L)
                .setAdvertiser("advertiser")
                .build();

    // The default that process 1 learned does not make process 1 originate one.
    RoutingPolicy oneProcess = ospfDefaultGenerationPolicy(c, DEFAULT_VRF_NAME, "1");
    assertTrue(oneProcess.processReadOnly(staticDefault));
    assertFalse(oneProcess.processReadOnly(ospfDefault));

    // With two processes, the OSPF default may be the other one's.
    RoutingPolicy twoProcesses = ospfDefaultGenerationPolicy(c, "two", "2");
    assertTrue(twoProcesses.processReadOnly(staticDefault));
    assertTrue(twoProcesses.processReadOnly(ospfDefault));
  }

  private static RoutingPolicy ospfDefaultGenerationPolicy(
      Configuration c, String vrf, String process) {
    GeneratedRoute route =
        Iterables.getOnlyElement(
            c.getVrfs().get(vrf).getOspfProcesses().get(process).getGeneratedRoutes());
    return c.getRoutingPolicies().get(route.getGenerationPolicy());
  }

  @Test
  void testIosOspfDefaultOriginateLoop() throws IOException {
    /*
    Setup: 2-node network in OSPF area 0.
      - R1 has `default-information originate always` configured at the process level
      - R2 has `default-information originate` configured at the process level
    R2 should have a default route to R1; R1 shouldn't have a default route in its main RIB.
    */

    String testrigName = "ospf-default-originate-loop";
    String r1Name = "ios-originator-1-always";
    String r2Name = "ios-originator-2";
    List<String> configurationNames = ImmutableList.of(r1Name, r2Name);
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);
    NetworkSnapshot snapshot = batfish.getSnapshot();

    // Sanity check: both devices have a generated default route in their OSPF processes
    Map<String, Configuration> configurations = batfish.loadConfigurations(snapshot);
    Configuration r1 = configurations.get(r1Name);
    Configuration r2 = configurations.get(r2Name);
    Set<GeneratedRoute> r1OspfGeneratedRoutes =
        r1.getVrfs().get(DEFAULT_VRF_NAME).getOspfProcesses().get("1").getGeneratedRoutes();
    Set<GeneratedRoute> r2OspfGeneratedRoutes =
        r2.getVrfs().get(DEFAULT_VRF_NAME).getOspfProcesses().get("1").getGeneratedRoutes();
    assertThat(r1OspfGeneratedRoutes, contains(hasPrefix(Prefix.ZERO)));
    assertThat(r2OspfGeneratedRoutes, contains(hasPrefix(Prefix.ZERO)));

    batfish.computeDataPlane(snapshot);
    DataPlane dp = batfish.loadDataPlane(snapshot);
    Set<AbstractRoute> r1Routes = dp.getRibs().get(r1Name, DEFAULT_VRF_NAME).getRoutes();
    Set<AbstractRoute> r2Routes = dp.getRibs().get(r2Name, DEFAULT_VRF_NAME).getRoutes();

    // R2 should have default route, R1 should not
    assertThat(
        r2Routes, hasItem(allOf(hasPrefix(Prefix.ZERO), hasProtocol(RoutingProtocol.OSPF_E2))));
    assertThat(r1Routes, not(hasItem(hasPrefix(Prefix.ZERO))));
  }

  @Test
  void testIosOspfDistributeListReference() throws IOException {
    String hostname = "ios-ospf-distribute-list";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_EXTENDED, "aclin", 1));
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_EXTENDED, "aclout", 1));
    assertThat(ccae, hasNumReferrers(filename, PREFIX_LIST, "plin", 1));
    assertThat(ccae, hasNumReferrers(filename, PREFIX_LIST, "plout", 1));
    assertThat(ccae, hasNumReferrers(filename, ROUTE_MAP, "rmin", 1));
    assertThat(ccae, hasNumReferrers(filename, ROUTE_MAP, "rmout", 1));
  }

  @Test
  void testIosEigrpDistributeList() {
    CiscoConfiguration c =
        parseCiscoConfig("ios-eigrp-distribute-list", ConfigurationFormat.CISCO_IOS);

    assertThat(
        c.getDefaultVrf().getEigrpProcesses().get(1L).getOutboundInterfaceDistributeLists(),
        equalTo(
            ImmutableMap.of(
                "GigabitEthernet0/0",
                new DistributeList("2", DistributeListFilterType.ACCESS_LIST))));
  }

  @Test
  void testIosEigrpDistributeListConversion() throws IOException {
    Configuration c = parseConfig("ios-eigrp-distribute-list");

    String distListPolicyName = "~EIGRP_EXPORT_POLICY_default_1_GigabitEthernet0/0~";

    org.batfish.datamodel.eigrp.EigrpProcess eigrpProcess1 =
        c.getDefaultVrf().getEigrpProcesses().get(1L);
    assertThat(
        eigrpProcess1.getNeighbors().get("GigabitEthernet0/0").getExportPolicy(),
        equalTo(distListPolicyName));

    EigrpMetric metric =
        WideMetric.builder()
            .setValues(EigrpMetricValues.builder().setBandwidth(1d).setDelay(1d).build())
            .build();

    // Test redistribution policy allows redistribution from router EIGRP 2
    RoutingPolicy redistrPolicy =
        c.getRoutingPolicies().get(eigrpProcess1.getRedistributionPolicy());
    assertTrue(
        redistrPolicy.process(
            EigrpExternalRoute.testBuilder()
                .setNetwork(Prefix.parse("172.21.30.0/24"))
                .setEigrpMetric(metric)
                .setEigrpMetricVersion(EigrpMetricVersion.V1)
                .setProcessAsn(2L)
                .setDestinationAsn(5L)
                .build(),
            EigrpExternalRoute.testBuilder(),
            eigrpProcess1,
            Direction.IN));

    RoutingPolicy routingPolicy = c.getRoutingPolicies().get(distListPolicyName);

    // a route (previously) redistributed from router EIGRP 2 and allowed by distribute list
    assertTrue(
        routingPolicy.process(
            EigrpExternalRoute.testBuilder()
                .setNetwork(Prefix.parse("172.21.30.0/24"))
                .setEigrpMetric(metric)
                .setEigrpMetricVersion(EigrpMetricVersion.V1)
                .setProcessAsn(1L)
                .setDestinationAsn(5L)
                .build(),
            EigrpExternalRoute.testBuilder(),
            Direction.OUT));
    // a route (previously) redistributed from router EIGRP 2 and denied by distribute list
    assertFalse(
        routingPolicy.process(
            EigrpExternalRoute.testBuilder()
                .setNetwork(Prefix.parse("172.21.31.0/24"))
                .setEigrpMetric(metric)
                .setEigrpMetricVersion(EigrpMetricVersion.V1)
                .setProcessAsn(1L)
                .setDestinationAsn(5L)
                .build(),
            EigrpExternalRoute.testBuilder(),
            Direction.OUT));
    // an internal route sent from router EIGRP 1 and allowed by distribute list
    assertTrue(
        routingPolicy.process(
            EigrpInternalRoute.testBuilder()
                .setNetwork(Prefix.parse("172.21.30.0/24"))
                .setEigrpMetric(metric)
                .setEigrpMetricVersion(EigrpMetricVersion.V1)
                .setProcessAsn(1L)
                .build(),
            EigrpExternalRoute.testBuilder(),
            Direction.OUT));
    // a route matching distribute list but does not have the correct ASN so falls through till the
    // end and gets rejected
    assertFalse(
        routingPolicy.process(
            EigrpExternalRoute.testBuilder()
                .setNetwork(Prefix.parse("172.21.30.0/24"))
                .setEigrpMetric(metric)
                .setEigrpMetricVersion(EigrpMetricVersion.V1)
                .setProcessAsn(3L)
                .setDestinationAsn(5L)
                .build(),
            EigrpExternalRoute.testBuilder(),
            Direction.OUT));
  }

  @Test
  void testIosEigrpMarkForRouting() throws IOException {
    Configuration c = parseConfig("ios-eigrp-distribute-list");

    assertThat(c.getRouteFilterLists(), hasKey("2"));
  }

  @Test
  void testIosEigrpDistributeListRefsAndWarnings() throws IOException {
    String hostname = "ios-eigrp-distribute-list-refs-and-warnings";
    Batfish batfish = getBatfishForConfigurationNames(hostname);

    String filename = "configs/" + hostname;

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_STANDARD, "1", 1));
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_STANDARD, "2", 1));
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_STANDARD, "3", 1));
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_STANDARD, "4", 1));
    assertThat(ccae, hasNumReferrers(filename, INTERFACE, "GigabitEthernet0/0", 9));

    assertThat(ccae, hasNumReferrers(filename, PREFIX_LIST, "PL_IN", 3));
    assertThat(ccae, hasNumReferrers(filename, PREFIX_LIST, "PL_OUT", 3));
    assertThat(ccae, hasNumReferrers(filename, PREFIX_LIST, "PL_GW_IN", 3));
    assertThat(ccae, hasNumReferrers(filename, PREFIX_LIST, "PL_GW_OUT", 3));

    assertThat(ccae, hasNumReferrers(filename, ROUTE_MAP, "RM_IN", 2));
    assertThat(ccae, hasNumReferrers(filename, ROUTE_MAP, "RM_OUT", 2));

    ParseVendorConfigurationAnswerElement pvcae =
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot());
    assertThat(
        pvcae,
        hasParseWarning(
            filename,
            containsString("Gateway prefix lists in distribute-list are not supported for EIGRP")));
    assertThat(
        pvcae,
        hasParseWarning(
            filename, containsString("Gateways in distribute-list are not supported for EIGRP")));

    // Also check that all ACLs used as distribute lists are converted
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    assertThat(c, notNullValue());
    assertThat(
        c.getRouteFilterLists(),
        hasKeys("1", "2", "3", "4", "PL_GW_IN", "PL_GW_OUT", "PL_IN", "PL_OUT"));
  }

  @Test
  void testIosEigrpDistributeListWithPrefixListExtraction() {
    String hostname = "ios-eigrp-distribute-list-prefix-list";
    CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);
    EigrpProcess proc = vc.getDefaultVrf().getEigrpProcesses().get(1L);
    assertThat(
        proc.getInboundGlobalDistributeList(),
        equalTo(new DistributeList("PL_IN", DistributeListFilterType.PREFIX_LIST)));
    assertThat(
        proc.getOutboundGlobalDistributeList(),
        equalTo(new DistributeList("PL_OUT", DistributeListFilterType.PREFIX_LIST)));
    String ifaceName = "GigabitEthernet0/0";
    assertThat(
        proc.getInboundInterfaceDistributeLists(),
        hasEntry(
            ifaceName, new DistributeList("PL_IN_IFACE", DistributeListFilterType.PREFIX_LIST)));
    assertThat(
        proc.getOutboundInterfaceDistributeLists(),
        hasEntry(
            ifaceName, new DistributeList("PL_OUT_IFACE", DistributeListFilterType.PREFIX_LIST)));
  }

  @Test
  void testIosEigrpDistributeListWithPrefixListConversion() throws IOException {
    String hostname = "ios-eigrp-distribute-list-prefix-list";
    Configuration c = parseConfig(hostname);
    Map<String, RoutingPolicy> policies = c.getRoutingPolicies();
    // helper builder
    EigrpInternalRoute.Builder builder =
        EigrpInternalRoute.testBuilder()
            .setAdmin(90)
            .setEigrpMetric(
                ClassicMetric.builder()
                    .setValues(EigrpMetricValues.builder().setBandwidth(2e9).setDelay(4e5).build())
                    .build())
            .setEigrpMetricVersion(EigrpMetricVersion.V1)
            .setProcessAsn(1L);
    {
      String ifaceName = "GigabitEthernet0/0";
      EigrpInterfaceSettings eigrpSettings = c.getAllInterfaces().get(ifaceName).getEigrp();
      String importPolicyName = eigrpNeighborImportPolicyName(ifaceName, DEFAULT_VRF_NAME, 1L);
      assertThat(eigrpSettings.getImportPolicy(), equalTo(importPolicyName));
      String exportPolicyName = eigrpNeighborExportPolicyName(ifaceName, DEFAULT_VRF_NAME, 1L);
      assertThat(eigrpSettings.getExportPolicy(), equalTo(exportPolicyName));

      RoutingPolicy importPolicy = policies.get(importPolicyName);
      // Allow routes permitted by both prefix lists
      assertTrue(
          importPolicy.process(
              builder.setNetwork(Prefix.parse("1.1.1.1/31")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.IN));
      // Block others
      assertFalse(
          importPolicy.process(
              builder.setNetwork(Prefix.parse("1.1.1.1/26")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.IN));
      assertFalse(
          importPolicy.process(
              builder.setNetwork(Prefix.parse("5.5.5.5/31")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.IN));

      RoutingPolicy exportPolicy = policies.get(exportPolicyName);
      // Allow routes permitted by both prefix lists
      assertTrue(
          exportPolicy.process(
              builder.setNetwork(Prefix.parse("2.2.2.2/30")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.OUT));
      // Block others
      assertFalse(
          exportPolicy.process(
              builder.setNetwork(Prefix.parse("2.2.2.2/26")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.OUT));
      assertFalse(
          exportPolicy.process(
              builder.setNetwork(Prefix.parse("5.5.5.5/30")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.OUT));
    }
    {
      // This interface has no iface-specific distribute lists.
      String ifaceName = "GigabitEthernet1/0";
      EigrpInterfaceSettings eigrpSettings = c.getAllInterfaces().get(ifaceName).getEigrp();
      String importPolicyName = eigrpNeighborImportPolicyName(ifaceName, DEFAULT_VRF_NAME, 1L);
      assertThat(eigrpSettings.getImportPolicy(), equalTo(importPolicyName));
      String exportPolicyName = eigrpNeighborExportPolicyName(ifaceName, DEFAULT_VRF_NAME, 1L);
      assertThat(eigrpSettings.getExportPolicy(), equalTo(exportPolicyName));

      RoutingPolicy importPolicy = policies.get(importPolicyName);
      // Allow routes permitted by global prefix list
      assertTrue(
          importPolicy.process(
              builder.setNetwork(Prefix.parse("1.1.1.1/26")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.IN));
      // Block others
      assertFalse(
          importPolicy.process(
              builder.setNetwork(Prefix.parse("5.5.5.5/31")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.IN));

      RoutingPolicy exportPolicy = policies.get(exportPolicyName);
      // Allow routes permitted by global list
      assertTrue(
          exportPolicy.process(
              builder.setNetwork(Prefix.parse("2.2.2.2/26")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.OUT));
      // Block others
      assertFalse(
          exportPolicy.process(
              builder.setNetwork(Prefix.parse("5.5.5.5/30")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.OUT));
    }
  }

  @Test
  void testIosEigrpDistributeListWithRouteMapExtraction() {
    String hostname = "ios-eigrp-distribute-list-routemap";
    CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);
    EigrpProcess proc = vc.getDefaultVrf().getEigrpProcesses().get(1L);
    assertThat(
        proc.getInboundGlobalDistributeList(),
        equalTo(new DistributeList("RM_IN", DistributeListFilterType.ROUTE_MAP)));
    assertThat(
        proc.getOutboundGlobalDistributeList(),
        equalTo(new DistributeList("RM_OUT", DistributeListFilterType.ROUTE_MAP)));
    String ifaceName = "GigabitEthernet0/0";
    assertThat(
        proc.getInboundInterfaceDistributeLists(),
        hasEntry(ifaceName, new DistributeList("RM_IN_IFACE", DistributeListFilterType.ROUTE_MAP)));
    assertThat(
        proc.getOutboundInterfaceDistributeLists(),
        hasEntry(
            ifaceName, new DistributeList("RM_OUT_IFACE", DistributeListFilterType.ROUTE_MAP)));
  }

  @Test
  void testIosEigrpDistributeListWithRouteMapConversion() throws IOException {
    String hostname = "ios-eigrp-distribute-list-routemap";
    Configuration c = parseConfig(hostname);
    Map<String, RoutingPolicy> policies = c.getRoutingPolicies();
    // helper builder
    EigrpInternalRoute.Builder builder =
        EigrpInternalRoute.testBuilder()
            .setAdmin(90)
            .setEigrpMetric(
                ClassicMetric.builder()
                    .setValues(EigrpMetricValues.builder().setBandwidth(2e9).setDelay(4e5).build())
                    .build())
            .setEigrpMetricVersion(EigrpMetricVersion.V1)
            .setProcessAsn(1L);
    {
      String ifaceName = "GigabitEthernet0/0";
      EigrpInterfaceSettings eigrpSettings = c.getAllInterfaces().get(ifaceName).getEigrp();
      String importPolicyName = eigrpNeighborImportPolicyName(ifaceName, DEFAULT_VRF_NAME, 1L);
      assertThat(eigrpSettings.getImportPolicy(), equalTo(importPolicyName));
      String exportPolicyName = eigrpNeighborExportPolicyName(ifaceName, DEFAULT_VRF_NAME, 1L);
      assertThat(eigrpSettings.getExportPolicy(), equalTo(exportPolicyName));

      RoutingPolicy importPolicy = policies.get(importPolicyName);
      // Allow routes permitted by both prefix lists
      assertTrue(
          importPolicy.process(
              builder.setNetwork(Prefix.parse("1.1.1.1/31")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.IN));
      // Block others
      assertFalse(
          importPolicy.process(
              builder.setNetwork(Prefix.parse("1.1.1.1/26")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.IN));
      assertFalse(
          importPolicy.process(
              builder.setNetwork(Prefix.parse("5.5.5.5/31")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.IN));

      RoutingPolicy exportPolicy = policies.get(exportPolicyName);
      // Allow routes permitted by both prefix lists
      assertTrue(
          exportPolicy.process(
              builder.setNetwork(Prefix.parse("2.2.2.2/30")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.OUT));
      // Block others
      assertFalse(
          exportPolicy.process(
              builder.setNetwork(Prefix.parse("2.2.2.2/26")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.OUT));
      assertFalse(
          exportPolicy.process(
              builder.setNetwork(Prefix.parse("5.5.5.5/30")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.OUT));
    }
    {
      // This interface has no iface-specific distribute lists.
      String ifaceName = "GigabitEthernet1/0";
      EigrpInterfaceSettings eigrpSettings = c.getAllInterfaces().get(ifaceName).getEigrp();
      String importPolicyName = eigrpNeighborImportPolicyName(ifaceName, DEFAULT_VRF_NAME, 1L);
      assertThat(eigrpSettings.getImportPolicy(), equalTo(importPolicyName));
      String exportPolicyName = eigrpNeighborExportPolicyName(ifaceName, DEFAULT_VRF_NAME, 1L);
      assertThat(eigrpSettings.getExportPolicy(), equalTo(exportPolicyName));

      RoutingPolicy importPolicy = policies.get(importPolicyName);
      // Allow routes permitted by global prefix list
      assertTrue(
          importPolicy.process(
              builder.setNetwork(Prefix.parse("1.1.1.1/26")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.IN));
      // Block others
      assertFalse(
          importPolicy.process(
              builder.setNetwork(Prefix.parse("5.5.5.5/31")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.IN));

      RoutingPolicy exportPolicy = policies.get(exportPolicyName);
      // Allow routes permitted by global list
      assertTrue(
          exportPolicy.process(
              builder.setNetwork(Prefix.parse("2.2.2.2/26")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.OUT));
      // Block others
      assertFalse(
          exportPolicy.process(
              builder.setNetwork(Prefix.parse("5.5.5.5/30")).build(),
              EigrpInternalRoute.testBuilder(),
              Direction.OUT));
    }
  }

  @Test
  void testIosEigrpNeighborConfigs() throws IOException {
    Configuration c = parseConfig("ios-eigrp-classic");

    assertThat(
        c.getDefaultVrf().getEigrpProcesses().get(1L).getNeighbors(),
        equalTo(
            ImmutableMap.of(
                "Ethernet0",
                    EigrpNeighborConfig.builder()
                        .setAsn(1L)
                        .setInterfaceName("Ethernet0")
                        .setExportPolicy("~EIGRP_EXPORT_POLICY_default_1_Ethernet0~")
                        .setPassive(false)
                        .setHostname("ios-eigrp-classic")
                        .setVrfName("default")
                        .setIp(Ip.parse("10.0.0.1"))
                        .build(),
                "Ethernet1",
                    EigrpNeighborConfig.builder()
                        .setAsn(1L)
                        .setInterfaceName("Ethernet1")
                        .setExportPolicy("~EIGRP_EXPORT_POLICY_default_1_Ethernet1~")
                        .setPassive(false)
                        .setHostname("ios-eigrp-classic")
                        .setVrfName("default")
                        .setIp(Ip.parse("10.0.1.1"))
                        .build(),
                "Ethernet2",
                    EigrpNeighborConfig.builder()
                        .setAsn(1L)
                        .setInterfaceName("Ethernet2")
                        .setExportPolicy("~EIGRP_EXPORT_POLICY_default_1_Ethernet2~")
                        .setPassive(true)
                        .setHostname("ios-eigrp-classic")
                        .setVrfName("default")
                        .setIp(Ip.parse("10.0.2.1"))
                        .build())));
  }

  @Test
  void testIosEigrpStub() throws IOException {
    String hostname = "ios-eigrp-stub";
    Batfish batfish = getBatfishForConfigurationNames(hostname);

    String filename = "configs/" + hostname;

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(ccae, hasNumReferrers(filename, ROUTE_MAP, "RT_MAP", 3));

    ParseVendorConfigurationAnswerElement pvcae =
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot());
    assertThat(
        pvcae, hasParseWarning(filename, containsString("EIGRP stub is not currently supported")));
  }

  @Test
  void testIosOspfDistributeList() {
    CiscoConfiguration c = parseCiscoConfig("iosOspfDistributeList", ConfigurationFormat.CISCO_IOS);
    DistributeList globalInPrefix =
        new DistributeList("block_5", DistributeListFilterType.PREFIX_LIST);
    DistributeList globalOutPrefix =
        new DistributeList("block_6", DistributeListFilterType.PREFIX_LIST);
    DistributeList dlGig0InPrefix =
        new DistributeList("block_1", DistributeListFilterType.PREFIX_LIST);
    DistributeList dlGig1InPrefix =
        new DistributeList("block_2", DistributeListFilterType.PREFIX_LIST);
    DistributeList dlGig0OutPrefix =
        new DistributeList("block_3", DistributeListFilterType.PREFIX_LIST);
    DistributeList dlGig1OutPrefix =
        new DistributeList("block_4", DistributeListFilterType.PREFIX_LIST);

    DistributeList globalInRm = new DistributeList("rm1", DistributeListFilterType.ROUTE_MAP);
    DistributeList globalOutRm = new DistributeList("rm2", DistributeListFilterType.ROUTE_MAP);

    DistributeList globalInAcl = new DistributeList("acl3", DistributeListFilterType.ACCESS_LIST);
    DistributeList globalOutAcl = new DistributeList("acl4", DistributeListFilterType.ACCESS_LIST);
    DistributeList dlGig0InAcl = new DistributeList("acl1", DistributeListFilterType.ACCESS_LIST);
    DistributeList dlGig1OutAcl = new DistributeList("acl2", DistributeListFilterType.ACCESS_LIST);

    org.batfish.representation.cisco.OspfProcess ospfProcessPrefix =
        c.getDefaultVrf().getOspfProcesses().get("1");

    assertThat(ospfProcessPrefix.getInboundGlobalDistributeList(), equalTo(globalInPrefix));
    assertThat(ospfProcessPrefix.getOutboundGlobalDistributeList(), equalTo(globalOutPrefix));
    assertThat(
        ospfProcessPrefix.getInboundInterfaceDistributeLists(),
        equalTo(
            ImmutableMap.of(
                "GigabitEthernet0/0", dlGig0InPrefix, "GigabitEthernet1/0", dlGig1InPrefix)));
    assertThat(
        ospfProcessPrefix.getOutboundInterfaceDistributeLists(),
        equalTo(
            ImmutableMap.of(
                "GigabitEthernet0/0", dlGig0OutPrefix, "GigabitEthernet1/0", dlGig1OutPrefix)));

    org.batfish.representation.cisco.OspfProcess ospfProcessRouteMap =
        c.getDefaultVrf().getOspfProcesses().get("2");

    assertThat(ospfProcessRouteMap.getInboundGlobalDistributeList(), equalTo(globalInRm));
    assertThat(ospfProcessRouteMap.getOutboundGlobalDistributeList(), equalTo(globalOutRm));

    org.batfish.representation.cisco.OspfProcess ospfProcessAcl =
        c.getDefaultVrf().getOspfProcesses().get("3");

    assertThat(ospfProcessAcl.getInboundGlobalDistributeList(), equalTo(globalInAcl));
    assertThat(ospfProcessAcl.getOutboundGlobalDistributeList(), equalTo(globalOutAcl));
    assertThat(
        ospfProcessAcl.getInboundInterfaceDistributeLists(),
        equalTo(ImmutableMap.of("GigabitEthernet0/0", dlGig0InAcl)));
    assertThat(
        ospfProcessAcl.getOutboundInterfaceDistributeLists(),
        equalTo(ImmutableMap.of("GigabitEthernet0/0", dlGig1OutAcl)));
  }

  @Test
  void testIosOspfDistributeListPrefixList() throws IOException {
    Configuration c = parseConfig("iosOspfDistributeListPrefixList");
    String distListPolicyName0 = "~OSPF_DIST_LIST_default_1_GigabitEthernet0/0~";
    String distListPolicyName1 = "~OSPF_DIST_LIST_default_1_GigabitEthernet1/0~";

    assertThat(c.getRoutingPolicies(), hasKey(distListPolicyName0));

    assertThat(
        c.getAllInterfaces().get("GigabitEthernet0/0").getOspfInboundDistributeListPolicy(),
        equalTo(distListPolicyName0));
    assertThat(
        c.getAllInterfaces().get("GigabitEthernet1/0").getOspfInboundDistributeListPolicy(),
        equalTo(distListPolicyName1));

    RoutingPolicy routingPolicy0 = c.getRoutingPolicies().get(distListPolicyName0);
    List<org.batfish.datamodel.routing_policy.statement.Statement> statements =
        routingPolicy0.getStatements();

    assertThat(
        statements,
        equalTo(
            ImmutableList.of(
                new If(
                    new Conjunction(
                        ImmutableList.of(
                            new MatchPrefixSet(
                                DestinationNetwork.instance(), new NamedPrefixSet("filter_2")),
                            new MatchPrefixSet(
                                DestinationNetwork.instance(), new NamedPrefixSet("filter_1")))),
                    ImmutableList.of(Statements.ExitAccept.toStaticStatement()),
                    ImmutableList.of(Statements.ExitReject.toStaticStatement())))));

    OspfIntraAreaRoute.Builder builder =
        OspfIntraAreaRoute.builder().setNextHop(NextHopDiscard.instance());
    assertFalse(
        routingPolicy0.process(
            builder.setNetwork(Prefix.parse("1.1.1.0/24")).setArea(1L).build(),
            OspfIntraAreaRoute.builder(),
            Direction.IN));
    assertFalse(
        routingPolicy0.process(
            builder.setNetwork(Prefix.parse("2.2.2.0/24")).setArea(1L).build(),
            OspfIntraAreaRoute.builder(),
            Direction.IN));
    assertTrue(
        routingPolicy0.process(
            builder.setNetwork(Prefix.parse("3.3.3.0/24")).setArea(1L).build(),
            OspfIntraAreaRoute.builder(),
            Direction.IN));

    assertThat(
        c.getRoutingPolicies().get(distListPolicyName1).getStatements(),
        equalTo(
            ImmutableList.of(
                new If(
                    new Conjunction(
                        ImmutableList.of(
                            new MatchPrefixSet(
                                DestinationNetwork.instance(), new NamedPrefixSet("filter_2")),
                            new MatchPrefixSet(
                                DestinationNetwork.instance(), new NamedPrefixSet("filter_1")))),
                    ImmutableList.of(Statements.ExitAccept.toStaticStatement()),
                    ImmutableList.of(Statements.ExitReject.toStaticStatement())))));
  }

  @Test
  void testIosOspfDistributeListPrefixListInterface() throws IOException {
    Configuration c = parseConfig("iosOspfDistributeListPrefixListInterface");
    String distListPolicyName = "~OSPF_DIST_LIST_default_1_GigabitEthernet0/0~";

    assertThat(c.getRoutingPolicies(), hasKey(distListPolicyName));

    assertThat(
        c.getAllInterfaces().get("GigabitEthernet0/0").getOspfInboundDistributeListPolicy(),
        equalTo(distListPolicyName));

    RoutingPolicy routingPolicy = c.getRoutingPolicies().get(distListPolicyName);
    List<org.batfish.datamodel.routing_policy.statement.Statement> statements =
        routingPolicy.getStatements();

    assertThat(
        statements,
        equalTo(
            ImmutableList.of(
                new If(
                    new MatchPrefixSet(
                        DestinationNetwork.instance(), new NamedPrefixSet("filter_1")),
                    ImmutableList.of(Statements.ExitAccept.toStaticStatement()),
                    ImmutableList.of(Statements.ExitReject.toStaticStatement())))));

    assertFalse(
        routingPolicy.process(
            OspfIntraAreaRoute.builder()
                .setNetwork(Prefix.parse("1.1.1.0/24"))
                .setNextHop(NextHopDiscard.instance())
                .setNextHop(NextHopDiscard.instance())
                .setArea(1L)
                .build(),
            OspfIntraAreaRoute.builder(),
            Direction.IN));
    assertTrue(
        routingPolicy.process(
            OspfIntraAreaRoute.builder()
                .setNetwork(Prefix.parse("2.2.2.0/24"))
                .setNextHop(NextHopDiscard.instance())
                .setArea(1L)
                .build(),
            OspfIntraAreaRoute.builder(),
            Direction.IN));
  }

  @Test
  void testIosOspfDistributeListPrefixListGlobal() throws IOException {
    Configuration c = parseConfig("iosOspfDistributeListPrefixListGlobal");
    String distListPoicyName = "~OSPF_DIST_LIST_default_1_GigabitEthernet0/0~";

    assertThat(c.getRoutingPolicies(), hasKey(distListPoicyName));

    assertThat(
        c.getAllInterfaces().get("GigabitEthernet0/0").getOspfInboundDistributeListPolicy(),
        equalTo(distListPoicyName));

    RoutingPolicy routingPolicy = c.getRoutingPolicies().get(distListPoicyName);
    List<org.batfish.datamodel.routing_policy.statement.Statement> statements =
        routingPolicy.getStatements();

    assertThat(
        statements,
        equalTo(
            ImmutableList.of(
                new If(
                    new MatchPrefixSet(
                        DestinationNetwork.instance(), new NamedPrefixSet("filter_2")),
                    ImmutableList.of(Statements.ExitAccept.toStaticStatement()),
                    ImmutableList.of(Statements.ExitReject.toStaticStatement())))));

    assertTrue(
        routingPolicy.process(
            OspfIntraAreaRoute.builder()
                .setNetwork(Prefix.parse("1.1.1.0/24"))
                .setNextHop(NextHopDiscard.instance())
                .setArea(1L)
                .build(),
            OspfIntraAreaRoute.builder(),
            Direction.IN));
    assertFalse(
        routingPolicy.process(
            OspfIntraAreaRoute.builder()
                .setNetwork(Prefix.parse("2.2.2.0/24"))
                .setNextHop(NextHopDiscard.instance())
                .setArea(1L)
                .build(),
            OspfIntraAreaRoute.builder(),
            Direction.IN));
  }

  @Test
  void testIosOspfNetwork() throws IOException {
    Configuration c = parseConfig("ios-interface-ospf-network");

    /*
     * Confirm interfaces with ospf network broadcast, non-broadcast, etc do not show up as
     * point-to-point
     */
    assertThat(c, hasInterface("Ethernet0/0", not(isOspfPointToPoint())));
    assertThat(c, hasInterface("Ethernet0/2", not(isOspfPointToPoint())));
    assertThat(c, hasInterface("Ethernet0/3", not(isOspfPointToPoint())));
    assertThat(c, hasInterface("Ethernet0/4", not(isOspfPointToPoint())));

    /* Confirm the point-to-point interface shows up as such */
    assertThat(c, hasInterface("Ethernet0/1", isOspfPointToPoint()));
  }

  @Test
  void testIosOrphanInterfaceOspfSettings() throws IOException {
    Configuration c = parseConfig("ios-orphan-interface-ospf-settings");

    // Confirm interface associated with an OSPF area has expected OSPF properties
    assertThat(
        c,
        hasInterface(
            "Ethernet0/0",
            hasOspfNetworkType(
                equalTo(org.batfish.datamodel.ospf.OspfNetworkType.POINT_TO_POINT))));

    // Confirm interface NOT associated with an OSPF area still has expected OSPF properties
    assertThat(
        c,
        hasInterface(
            "Ethernet0/1",
            hasOspfNetworkType(equalTo(org.batfish.datamodel.ospf.OspfNetworkType.BROADCAST))));
  }

  @Test
  void testIosOspfReferenceBandwidth() throws IOException {
    Configuration manual = parseConfig("iosOspfCost");
    assertThat(
        manual.getDefaultVrf().getOspfProcesses().get("1").getReferenceBandwidth(), equalTo(10e6d));

    Configuration defaults = parseConfig("iosOspfCostDefaults");
    assertThat(
        defaults.getDefaultVrf().getOspfProcesses().get("1").getReferenceBandwidth(),
        equalTo(getReferenceOspfBandwidth(ConfigurationFormat.CISCO_IOS)));
  }

  @Test
  void testIosOspfCostLoopback() throws IOException {
    Configuration c = parseConfig("ios-ospf-cost-loopback");

    assertThat(c.getAllInterfaces().get("Loopback61").getOspfSettings(), not(nullValue()));
    assertThat(c.getAllInterfaces().get("Loopback61").getOspfSettings().getCost(), equalTo(1));
  }

  @Test
  void testIosOspfDistance() throws IOException {
    Configuration c = parseConfig("ios-ospf-distance");
    Map<String, org.batfish.datamodel.ospf.OspfProcess> processes =
        c.getDefaultVrf().getOspfProcesses();

    assertThat(processes.get("1").getAdminCosts(), equalTo(ospfAdminCosts(108L, 108L, 108L)));
    assertThat(processes.get("2").getAdminCosts(), equalTo(ospfAdminCosts(111L, 112L, 113L)));
    assertThat(processes.get("3").getAdminCosts(), equalTo(ospfAdminCosts(121L, 122L, 123L)));
    // The per-type distance takes precedence over the distance for all routes
    assertThat(processes.get("4").getAdminCosts(), equalTo(ospfAdminCosts(130L, 130L, 133L)));
    assertThat(processes.get("5").getAdminCosts(), equalTo(ospfAdminCosts(110L, 110L, 110L)));
  }

  private static Map<RoutingProtocol, Long> ospfAdminCosts(
      long intraArea, long interArea, long external) {
    return ImmutableMap.of(
        RoutingProtocol.OSPF,
        intraArea,
        RoutingProtocol.OSPF_IA,
        interArea,
        RoutingProtocol.OSPF_E1,
        external,
        RoutingProtocol.OSPF_E2,
        external,
        // Internal summary discard routes are unaffected by the distance command
        RoutingProtocol.OSPF_IS,
        110L);
  }

  @Test
  void testIosOspfStubSettings() throws IOException {
    Configuration c = parseConfig("ios-ospf-stub-settings");

    // Check correct stub types are assigned
    assertThat(c, hasDefaultVrf(hasOspfProcess("1", hasArea(0L, hasStubType(StubType.NONE)))));
    assertThat(c, hasDefaultVrf(hasOspfProcess("1", hasArea(1L, hasStubType(StubType.NSSA)))));
    assertThat(c, hasDefaultVrf(hasOspfProcess("1", hasArea(2L, hasStubType(StubType.NSSA)))));
    assertThat(c, hasDefaultVrf(hasOspfProcess("1", hasArea(3L, hasStubType(StubType.STUB)))));
    assertThat(c, hasDefaultVrf(hasOspfProcess("1", hasArea(4L, hasStubType(StubType.STUB)))));
    assertThat(c, hasDefaultVrf(hasOspfProcess("1", hasArea(5L, hasStubType(StubType.NONE)))));

    // Check for stub subtype settings
    assertThat(
        c,
        hasDefaultVrf(
            hasOspfProcess(
                "1",
                hasArea(
                    1L, hasNssa(hasDefaultOriginateType(OspfDefaultOriginateType.INTER_AREA))))));
    assertThat(
        c, hasDefaultVrf(hasOspfProcess("1", hasArea(1L, hasNssa(hasSuppressType3(false))))));
    assertThat(
        c,
        hasDefaultVrf(
            hasOspfProcess(
                "1",
                hasArea(2L, hasNssa(hasDefaultOriginateType(OspfDefaultOriginateType.NONE))))));
    assertThat(c, hasDefaultVrf(hasOspfProcess("1", hasArea(2L, hasNssa(hasSuppressType3())))));
    assertThat(
        c,
        hasDefaultVrf(
            hasOspfProcess(
                "1", hasArea(3L, hasStub(StubSettingsMatchers.hasSuppressType3(false))))));
    assertThat(
        c,
        hasDefaultVrf(
            hasOspfProcess("1", hasArea(4L, hasStub(StubSettingsMatchers.hasSuppressType3())))));
  }

  @Test
  void testIosBgpDistributeList() throws IOException {
    /*
         r1 -- advertiser -- r2
    The advertiser redistributes static routes 1.2.3.4 and 5.6.7.8 into BGP, but has outbound
    distribute-lists configured for both r1 and r2:
    - Routes to r1 are filtered by standard access-list 1, which permits everything but 1.2.3.4
    - Routes to r2 are filtered by extended access-list 100, which denies everything but 5.6.7.8
    */
    String testrigName = "bgp-distribute-list";
    String advertiserName = "advertiser";
    String r1Name = "r1";
    String r2Name = "r2";
    List<String> configurationNames = ImmutableList.of(advertiserName, r1Name, r2Name);
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);

    /* Confirm access list uses are counted correctly */
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    String filename = "configs/" + advertiserName;
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_STANDARD, "1", 1));
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_EXTENDED, "100", 1));

    /* Ensure both neighbors have 5.6.7.8 but not 1.2.3.4 */
    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    DataPlane dp = batfish.loadDataPlane(snapshot);
    Set<AbstractRoute> r1Routes = dp.getRibs().get(r1Name, DEFAULT_VRF_NAME).getRoutes();
    Set<AbstractRoute> r2Routes = dp.getRibs().get(r2Name, DEFAULT_VRF_NAME).getRoutes();
    assertThat(r1Routes, not(hasItem(hasPrefix(Prefix.parse("1.2.3.4/32")))));
    assertThat(r2Routes, not(hasItem(hasPrefix(Prefix.parse("1.2.3.4/32")))));
    assertThat(r1Routes, hasItem(hasPrefix(Prefix.parse("5.6.7.8/32"))));
    assertThat(r2Routes, hasItem(hasPrefix(Prefix.parse("5.6.7.8/32"))));
  }

  @Test
  void testIosBgpPrefixList() throws IOException {
    String hostname = "ios-prefix-list";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    /* Confirm prefix list uses are counted correctly */
    assertThat(ccae, hasNumReferrers(filename, PREFIX_LIST, "pre_list", 3));
    assertThat(ccae, hasNumReferrers(filename, PREFIX_LIST, "pre_list_unused", 0));

    /* Confirm undefined prefix lists are detected in different contexts */
    /* Bgp neighbor context */
    assertThat(ccae, hasUndefinedReference(filename, PREFIX_LIST, "pre_list_undef1"));
    /* Route-map match context */
    assertThat(ccae, hasUndefinedReference(filename, PREFIX_LIST, "pre_list_undef2"));

    /*
     Neighbor 1.2.3.4 uses pre_list to filter both inbound and outbound routes. Test that both
     generated policies permit 10.1.1.0/24 and not other routes.
    */
    Ip peerAddress = Ip.parse("1.2.3.4");
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    String generatedImportPolicyName =
        computeBgpPeerImportPolicyName(DEFAULT_VRF_NAME, peerAddress.toString());
    String generatedExportPolicyName =
        generatedBgpPeerExportPolicyName(DEFAULT_VRF_NAME, peerAddress.toString());
    RoutingPolicy importPolicy = c.getRoutingPolicies().get(generatedImportPolicyName);
    RoutingPolicy exportPolicy = c.getRoutingPolicies().get(generatedExportPolicyName);
    assertThat(importPolicy, notNullValue());
    assertThat(exportPolicy, notNullValue());

    Prefix permittedPrefix = Prefix.parse("10.1.1.0/24");
    Bgpv4Route.Builder r =
        Bgpv4Route.testBuilder()
            .setOriginatorIp(peerAddress)
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.IBGP);
    Bgpv4Route permittedRoute = r.setNetwork(permittedPrefix).build();
    Bgpv4Route unmatchedRoute = r.setNetwork(Prefix.parse("10.1.0.0/16")).build();
    assertThat(
        importPolicy.process(permittedRoute, permittedRoute.toBuilder(), Direction.IN),
        equalTo(true));
    assertThat(
        exportPolicy.process(permittedRoute, permittedRoute.toBuilder(), Direction.OUT),
        equalTo(true));
    assertThat(
        importPolicy.process(unmatchedRoute, unmatchedRoute.toBuilder(), Direction.IN),
        equalTo(false));
    assertThat(
        exportPolicy.process(unmatchedRoute, unmatchedRoute.toBuilder(), Direction.OUT),
        equalTo(false));
  }

  private static AsPath exportedAsPath(Configuration c, String peerAddress, Long... asPath) {
    RoutingPolicy exportPolicy =
        c.getRoutingPolicies().get(generatedBgpPeerExportPolicyName(DEFAULT_VRF_NAME, peerAddress));
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("192.0.2.0/24"))
            .setOriginatorIp(Ip.parse("10.0.1.1"))
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.BGP)
            .setAsPath(AsPath.ofSingletonAsSets(asPath))
            .build();
    Bgpv4Route.Builder outputRoute = route.toBuilder();
    exportPolicy.process(route, outputRoute, Direction.OUT);
    return outputRoute.getAsPath();
  }

  @Test
  void testIosBgpRemovePrivateAs() throws IOException {
    Configuration c = parseConfig("ios-bgp-remove-private-as");

    // Without "all", only a path made up of private AS numbers is changed.
    assertThat(exportedAsPath(c, "10.0.0.2", 64512L, 4200000000L), equalTo(AsPath.empty()));
    assertThat(
        exportedAsPath(c, "10.0.0.2", 64512L, 200L, 64513L),
        equalTo(AsPath.ofSingletonAsSets(64512L, 200L, 64513L)));

    // With "all", configured directly or on the peer group.
    for (String peer : ImmutableList.of("10.0.0.3", "10.0.0.4")) {
      assertThat(
          exportedAsPath(c, peer, 64512L, 200L, 64513L), equalTo(AsPath.ofSingletonAsSets(200L)));
    }
  }

  @Test
  void testIosRouteMap() throws IOException {
    String hostname = "ios-route-map";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    /* Confirm route map uses are counted correctly */
    assertThat(ccae, hasNumReferrers(filename, ROUTE_MAP, "rm_if", 1));
    assertThat(ccae, hasNumReferrers(filename, ROUTE_MAP, "rm_ospf", 4));
    assertThat(ccae, hasNumReferrers(filename, ROUTE_MAP, "rm_bgp", 9));
    assertThat(ccae, hasNumReferrers(filename, ROUTE_MAP, "rm_unused", 0));

    /* Confirm that route maps clauses are defined and referred correctly */
    assertThat(
        ccae,
        hasNumReferrers(filename, ROUTE_MAP_CLAUSE, computeRouteMapClauseName("rm_if", 10), 1));
    assertThat(
        ccae,
        hasNumReferrers(filename, ROUTE_MAP_CLAUSE, computeRouteMapClauseName("rm_ospf", 10), 1));
    assertThat(
        ccae,
        hasNumReferrers(filename, ROUTE_MAP_CLAUSE, computeRouteMapClauseName("rm_bgp", 10), 1));
    assertThat(
        ccae,
        hasNumReferrers(filename, ROUTE_MAP_CLAUSE, computeRouteMapClauseName("rm_unused", 10), 1));

    /* Confirm undefined route-map is detected */
    assertThat(ccae, hasUndefinedReference(filename, ROUTE_MAP, "rm_undef"));
  }

  @Test
  void testIosRouteMapContinue() throws IOException {
    String hostname = "ios-route-map-continue";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(ccae, hasNumReferrers(filename, ROUTE_MAP, "rm", 0));

    /* Confirm that route maps clauses are referred correctly */
    assertThat(
        ccae, hasNumReferrers(filename, ROUTE_MAP_CLAUSE, computeRouteMapClauseName("rm", 10), 1));
    assertThat(
        ccae, hasNumReferrers(filename, ROUTE_MAP_CLAUSE, computeRouteMapClauseName("rm", 20), 2));
    assertThat(
        ccae, hasNumReferrers(filename, ROUTE_MAP_CLAUSE, computeRouteMapClauseName("rm", 40), 1));

    /* Undefined continue */
    assertThat(
        ccae,
        hasUndefinedReference(filename, ROUTE_MAP_CLAUSE, computeRouteMapClauseName("rm", 30)));
  }

  @Test
  void testIosRouteMapLocalPreference() throws IOException {
    String hostname = "ios-route-map-set-local-preference";
    Configuration c = parseConfig(hostname);
    RoutingPolicy setWeightPolicy = c.getRoutingPolicies().get("SET_LOCAL_PREFERENCE");
    Bgpv4Route r =
        Bgpv4Route.testBuilder()
            .setWeight(1)
            .setNetwork(Prefix.ZERO)
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.BGP)
            .build();
    Bgpv4Route.Builder transformedRoute = r.toBuilder();

    assertThat(setWeightPolicy.process(r, transformedRoute, Direction.IN), equalTo(true));
    assertThat(transformedRoute.build().getLocalPreference(), equalTo((1L << 32) - 1));
  }

  @Test
  void testIosRouteMapSetTag() throws IOException {
    String hostname = "ios-route-map-set-tag";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    RoutingPolicy setTagPolicy =
        batfish
            .loadConfigurations(batfish.getSnapshot())
            .get(hostname)
            .getRoutingPolicies()
            .get("SET_TAG");
    Bgpv4Route r =
        Bgpv4Route.testBuilder()
            .setWeight(1)
            .setNetwork(Prefix.ZERO)
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.BGP)
            .build();
    Bgpv4Route.Builder transformedRoute = r.toBuilder();

    assertThat(setTagPolicy.process(r, transformedRoute, Direction.IN), equalTo(true));
    assertThat(transformedRoute.build(), hasTag(20));
  }

  @Test
  void testIosRouteMapMatchMetric() throws IOException {
    String hostname = "ios-route-map-match-metric";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Map<String, RoutingPolicy> policies =
        batfish.loadConfigurations(batfish.getSnapshot()).get(hostname).getRoutingPolicies();

    assertFalse(permitsMetric(policies.get("EXACT"), 499));
    assertTrue(permitsMetric(policies.get("EXACT"), 500));
    assertFalse(permitsMetric(policies.get("EXACT"), 501));

    assertFalse(permitsMetric(policies.get("DEVIATION"), 255999));
    assertTrue(permitsMetric(policies.get("DEVIATION"), 256000));
    assertTrue(permitsMetric(policies.get("DEVIATION"), 260000));
    assertFalse(permitsMetric(policies.get("DEVIATION"), 260001));
  }

  private static boolean permitsMetric(RoutingPolicy policy, long metric) {
    StaticRoute route =
        StaticRoute.testBuilder()
            .setNetwork(Prefix.ZERO)
            .setAdministrativeCost(1)
            .setMetric(metric)
            .build();
    return policy.process(route, route.toBuilder(), Direction.OUT);
  }

  @Test
  void testIosRouteMapSetWeight() throws IOException {
    // Config contains a route-map SET_WEIGHT with one line, "set weight 20"
    String hostname = "ios-route-map-set-weight";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    RoutingPolicy setWeightPolicy =
        batfish
            .loadConfigurations(batfish.getSnapshot())
            .get(hostname)
            .getRoutingPolicies()
            .get("SET_WEIGHT");
    Bgpv4Route r =
        Bgpv4Route.testBuilder()
            .setWeight(1)
            .setNetwork(Prefix.ZERO)
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.BGP)
            .build();
    Bgpv4Route.Builder transformedRoute = r.toBuilder();

    assertThat(setWeightPolicy.process(r, transformedRoute, Direction.IN), equalTo(true));
    assertThat(transformedRoute.build(), hasWeight(20));
  }

  @Test
  void testIosSnmpCommunityString() throws IOException {
    String hostname = "ios-snmp-community-string";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);

    /* Confirm community strings are correctly parsed */
    assertThat(
        c, hasDefaultVrf(hasSnmpServer(SnmpServerMatchers.hasCommunities(hasKey("test$#!@")))));
    assertThat(
        c, hasDefaultVrf(hasSnmpServer(SnmpServerMatchers.hasCommunities(hasKey("quoted$#!@")))));

    /* Confirm ACL is referenced */
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_STANDARD, "80", 1));
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_STANDARD, "90", 1));
  }

  @Test
  void testIosClassMapInspect() throws IOException {
    String hostname = "ios-class-map-inspect";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    /*
     * We expected the only unused acl to be aclunused
     */
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_EXTENDED, "acldefined", 1));
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_EXTENDED, "aclunused", 0));

    /*
     * We expect an undefined reference only to aclundefined
     */
    assertThat(ccae, not(hasUndefinedReference(filename, IP_ACCESS_LIST, "acldefined")));
    assertThat(ccae, hasUndefinedReference(filename, IP_ACCESS_LIST, "aclundefined"));
  }

  @Test
  void testIosPolicyMapInspect() throws IOException {
    String hostname = "ios-policy-map-inspect";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    /*
     * We expected the only unused class-map to be cmunused
     */
    assertThat(ccae, hasNumReferrers(filename, INSPECT_CLASS_MAP, "cmdefined", 1));
    assertThat(ccae, hasNumReferrers(filename, INSPECT_CLASS_MAP, "cmunused", 0));

    /*
     * We expect the only unused policy-map to be pmiunused
     */
    assertThat(ccae, hasNumReferrers(filename, INSPECT_POLICY_MAP, "pmidefined", 1));
    assertThat(ccae, hasNumReferrers(filename, INSPECT_POLICY_MAP, "pmiunused", 0));

    /*
     * We expect undefined references only to cmundefined and pmmiundefined
     */
    assertThat(ccae, not(hasUndefinedReference(filename, INSPECT_CLASS_MAP, "cmdefined")));
    assertThat(ccae, hasUndefinedReference(filename, INSPECT_CLASS_MAP, "cmundefined"));
    assertThat(ccae, not(hasUndefinedReference(filename, INSPECT_POLICY_MAP, "pmidefined")));
    assertThat(ccae, hasUndefinedReference(filename, INSPECT_POLICY_MAP, "pmiundefined"));
  }

  @Test
  void testIosProxyArp() throws IOException {
    Configuration proxyArpOmitted = parseConfig("iosProxyArp");
    assertThat(proxyArpOmitted, hasInterfaces(hasEntry(equalTo("Ethernet0/0"), isProxyArp())));
    assertThat(proxyArpOmitted, hasInterfaces(hasEntry(equalTo("Ethernet0/1"), isProxyArp())));
    assertThat(
        proxyArpOmitted,
        hasInterfaces(hasEntry(equalTo("Ethernet0/2"), isProxyArp(equalTo(false)))));
  }

  @Test
  void testIosTrack() throws IOException {
    String hostname = "ios-track";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(ccae, hasNumReferrers(filename, TRACK, "1", 1));
    assertThat(ccae, hasNumReferrers(filename, TRACK, "2", 0));
    assertThat(ccae, hasUndefinedReference(filename, TRACK, "3"));

    assertThat(ccae, hasNumReferrers(filename, TRACK, "4", 1));
    assertThat(ccae, hasNumReferrers(filename, TRACK, "5", 0));
    assertThat(ccae, hasNumReferrers(filename, TRACK, "6", 0));
    assertThat(ccae, hasNumReferrers(filename, TRACK, "7", 0));
  }

  @Test
  void testIosTrackList() throws IOException {
    String hostname = "ios-track-list";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(ccae, hasNumReferrers(filename, TRACK, "1", 3));
    assertThat(ccae, hasNumReferrers(filename, TRACK, "2", 3));
  }

  @Test
  void testIosVrfdAddressFamilyExportMap() throws IOException {
    String hostname = "ios-vrfd-address-family-export-map";
    Batfish batfish = getBatfishForConfigurationNames(hostname);

    String filename = "configs/" + hostname;

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(ccae, hasNumReferrers(filename, ROUTE_MAP, "RT_MAP:generic:5:withcolons", 1));
    assertThat(ccae, hasNumReferrers(filename, ROUTE_MAP, "RT_MAP:v4u:5:withcolons", 1));

    ParseVendorConfigurationAnswerElement pvcae =
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot());
    assertThat(
        pvcae,
        hasParseWarning(
            filename,
            containsString(
                "Export into non-vpnv4/6-address-family RIBs is not currently supported")));
  }

  @Test
  void testIosVrfDefinition() {
    CiscoConfiguration vc = parseCiscoConfig("ios-vrf-definition", ConfigurationFormat.CISCO_IOS);
    {
      org.batfish.representation.cisco.Vrf vrf = vc.getVrfs().get("vrf1");
      assertThat(vrf.getRouteDistinguisher(), equalTo(RouteDistinguisher.from(1111, 11L)));
      assertThat(
          vrf.getGenericAddressFamilyConfig().getRouteTargetImport(),
          contains(ExtendedCommunity.target(2222, 22)));
      assertThat(
          vrf.getGenericAddressFamilyConfig().getRouteTargetExport(),
          contains(ExtendedCommunity.target(2222, 23)));
      VrfAddressFamily ipv4UnicastAddressFamily = vrf.getIpv4UnicastAddressFamily();
      assertThat(
          ipv4UnicastAddressFamily.getRouteTargetImport(),
          containsInAnyOrder(
              ExtendedCommunity.target(3333, 31), ExtendedCommunity.target(3333, 32)));
      assertThat(
          ipv4UnicastAddressFamily.getRouteTargetExport(),
          containsInAnyOrder(
              ExtendedCommunity.target(3333, 31), ExtendedCommunity.target(3333, 33)));
      assertThat(ipv4UnicastAddressFamily.getExportMap(), equalTo("RT_EXPORT_MAP"));
      assertThat(ipv4UnicastAddressFamily.getImportMap(), equalTo("RT_IMPORT_MAP"));
    }
    {
      org.batfish.representation.cisco.Vrf vrf = vc.getVrfs().get("vrf2");
      assertThat(vrf.getRouteDistinguisher(), equalTo(RouteDistinguisher.from(2222, 22L)));
      VrfAddressFamily genericAF = vrf.getGenericAddressFamilyConfig();
      ExtendedCommunity rt = ExtendedCommunity.target(2222, 77);
      assertThat(genericAF.getRouteTargetImport(), contains(rt));
      assertThat(genericAF.getRouteTargetExport(), contains(rt));
      VrfAddressFamily ipv4 = vrf.getIpv4UnicastAddressFamily();
      assertThat(ipv4.getRouteTargetImport(), empty());
      assertThat(ipv4.getRouteTargetExport(), empty());
      // Test inheritance
      ipv4.inherit(genericAF);
      assertThat(ipv4.getRouteTargetImport(), contains(rt));
      assertThat(ipv4.getRouteTargetExport(), contains(rt));
    }
  }

  @Test
  void testIosIpVrf() {
    CiscoConfiguration vc = parseCiscoConfig("ios-ip-vrf", ConfigurationFormat.CISCO_IOS);
    {
      org.batfish.representation.cisco.Vrf vrf = vc.getVrfs().get("SRC");
      assertThat(vrf.getDescription(), equalTo("source of routes"));
      assertThat(vrf.getRouteDistinguisher(), equalTo(RouteDistinguisher.from(65000, 1L)));
      VrfAddressFamily ipv4 = vrf.getIpv4UnicastAddressFamily();
      assertThat(ipv4.getRouteTargetExport(), contains(ExtendedCommunity.target(65000, 1)));
      assertThat(ipv4.getRouteTargetImport(), empty());
    }
    {
      org.batfish.representation.cisco.Vrf vrf = vc.getVrfs().get("DST");
      VrfAddressFamily ipv4 = vrf.getIpv4UnicastAddressFamily();
      assertThat(ipv4.getRouteTargetExport(), contains(ExtendedCommunity.target(65000, 2)));
      assertThat(
          ipv4.getRouteTargetImport(),
          containsInAnyOrder(
              ExtendedCommunity.target(65000, 1), ExtendedCommunity.target(65000, 2)));
      assertThat(ipv4.getImportMap(), equalTo("IMPORT_MAP"));
      assertThat(ipv4.getExportMap(), equalTo("EXPORT_MAP"));
    }
    assertThat(vc.getVrfs().get("AUTO_RD").getRouteDistinguisher(), nullValue());
  }

  @Test
  void testIosIpVrfLeaking() throws IOException {
    Configuration c = parseConfig("ios-ip-vrf");
    assertThat(
        c.getVrfs().get("DST").getVrfLeakConfig().getBgpVrfLeakConfigs(),
        contains(
            BgpVrfLeakConfig.builder()
                .setAdmin(
                    RoutingProtocol.BGP.getDefaultAdministrativeCost(ConfigurationFormat.CISCO_IOS))
                .setAttachRouteTargets(ExtendedCommunity.target(65000, 1))
                .setImportFromVrf("SRC")
                .setImportPolicy(computeVrfImportPolicyName("DST"))
                .setWeight(BGP_VRF_LEAK_IGP_WEIGHT)
                .build()));
  }

  @Test
  void testIosZoneInspectSession() throws IOException {
    Configuration c = parseConfig("ios-zone-inspect-session");
    Set<String> outside = ImmutableSet.of("GigabitEthernet2", "GigabitEthernet3");
    Set<String> inside = ImmutableSet.of("GigabitEthernet1");

    // Return traffic of sessions inspected on the way into OUTSIDE skips the zone policy, but not
    // the inbound ACL of the interface it arrives on.
    assertThat(
        c.getAllInterfaces().get("GigabitEthernet2").getFirewallSessionInterfaceInfo(),
        equalTo(
            new FirewallSessionInterfaceInfo(
                Action.POST_NAT_FIB_LOOKUP, outside, inside, "OUTSIDE-IN", null)));
    assertThat(
        c.getAllInterfaces().get("GigabitEthernet3").getFirewallSessionInterfaceInfo(),
        equalTo(
            new FirewallSessionInterfaceInfo(
                Action.POST_NAT_FIB_LOOKUP, outside, inside, null, null)));
    // No zone-pair with an inspect policy into these zones.
    assertThat(
        c.getAllInterfaces().get("GigabitEthernet1").getFirewallSessionInterfaceInfo(),
        nullValue());
    assertThat(
        c.getAllInterfaces().get("GigabitEthernet4").getFirewallSessionInterfaceInfo(),
        nullValue());
  }

  @Test
  void testIosZoneInspectSessionWithPass() throws IOException {
    Configuration c = parseConfig("ios-zone-inspect-session-pass");

    // Replies arriving on GigabitEthernet3 are accepted unless the flow they answer was passed.
    IpAccessList filter = sessionIncomingAcl(c, "GigabitEthernet3");
    // reply to passed BGP
    assertThat(filter, rejects(tcp("10.0.2.2", 179, "10.0.1.2", 40000), null, c));
    // reply to inspected TCP
    assertThat(filter, accepts(tcp("10.0.2.2", 80, "10.0.1.2", 40000), null, c));
    // reply to passed UDP
    assertThat(filter, rejects(udp("10.0.2.2", 123, "10.0.1.2", 40000), null, c));
    // reply to passed UDP that the reverse zone-pair permits
    assertThat(filter, accepts(udp("10.0.2.2", 53, "10.0.1.2", 40000), null, c));

    // The inbound ACL of the interface still applies.
    IpAccessList combined = sessionIncomingAcl(c, "GigabitEthernet2");
    assertThat(combined, rejects(tcp("10.0.2.2", 179, "10.0.1.2", 40000), null, c));
    assertThat(combined, accepts(tcp("10.0.2.2", 80, "10.0.1.2", 40000), null, c));
    assertThat(combined, rejects(tcp("10.0.2.2", 80, "10.0.1.2", 23), null, c));

    // A reply does not show which zone its flow came from, so it is accepted if any source zone
    // inspects such flows. Zone A passes UDP into C, and zone B inspects it.
    IpAccessList twoSources = sessionIncomingAcl(c, "GigabitEthernet8");
    assertThat(twoSources, accepts(udp("10.0.8.2", 123, "10.0.7.2", 40000), null, c));
    // OSPF is passed by A and inspected by neither.
    assertThat(twoSources, rejects(flow(IpProtocol.OSPF, "10.0.8.2", 0, "10.0.6.2", 0), null, c));

    // An ACL matching ICMP types cannot be reversed, so its replies are still accepted.
    assertThat(
        c.getAllInterfaces()
            .get("GigabitEthernet5")
            .getFirewallSessionInterfaceInfo()
            .getIncomingAclName(),
        nullValue());
  }

  private static IpAccessList sessionIncomingAcl(Configuration c, String iface) {
    return c.getIpAccessLists()
        .get(
            c.getAllInterfaces().get(iface).getFirewallSessionInterfaceInfo().getIncomingAclName());
  }

  private static Flow tcp(String srcIp, int srcPort, String dstIp, int dstPort) {
    return flow(IpProtocol.TCP, srcIp, srcPort, dstIp, dstPort);
  }

  private static Flow udp(String srcIp, int srcPort, String dstIp, int dstPort) {
    return flow(IpProtocol.UDP, srcIp, srcPort, dstIp, dstPort);
  }

  private static Flow flow(
      IpProtocol protocol, String srcIp, int srcPort, String dstIp, int dstPort) {
    return Flow.builder()
        .setIngressNode("node")
        .setIpProtocol(protocol)
        .setSrcIp(Ip.parse(srcIp))
        .setSrcPort(srcPort)
        .setDstIp(Ip.parse(dstIp))
        .setDstPort(dstPort)
        .build();
  }

  @Test
  void testIosZoneInspectSessionWithNat() throws IOException {
    Configuration c = parseConfig("ios-zone-inspect-session-nat");

    assertThat(
        c.getAllInterfaces().get("GigabitEthernet2").getFirewallSessionInterfaceInfo(),
        equalTo(
            new FirewallSessionInterfaceInfo(
                Action.POST_NAT_FIB_LOOKUP,
                ImmutableSet.of("GigabitEthernet2"),
                ImmutableSet.of(
                    "GigabitEthernet1", "GigabitEthernet3", SOURCE_ORIGINATING_FROM_DEVICE),
                null,
                null)));
  }

  @Test
  void testIosZoneSecurity() throws IOException {
    String hostname = "ios-zone-security";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    /*
     * We expected the only unused zone to be zunreferenced
     */
    assertThat(ccae, hasNumReferrers(filename, SECURITY_ZONE, "z1", 4));
    assertThat(ccae, hasNumReferrers(filename, SECURITY_ZONE, "z2", 2));
    assertThat(ccae, hasNumReferrers(filename, SECURITY_ZONE, "zempty", 1));
    assertThat(ccae, hasNumReferrers(filename, SECURITY_ZONE, "zunreferenced", 0));

    /*
     * We expect an undefined reference only to zundefined
     */
    assertThat(ccae, not(hasUndefinedReference(filename, SECURITY_ZONE, "z1")));
    assertThat(ccae, not(hasUndefinedReference(filename, SECURITY_ZONE, "z2")));
    assertThat(ccae, not(hasUndefinedReference(filename, SECURITY_ZONE, "zempty")));
    assertThat(ccae, hasUndefinedReference(filename, SECURITY_ZONE, "zundefined"));

    /*
     * We only expect zempty to be empty (have no interfaces)
     */
    assertThat(c, hasZone("z1", hasMemberInterfaces(not(empty()))));
    assertThat(c, hasZone("z2", hasMemberInterfaces(not(empty()))));
    assertThat(c, hasZone("zempty", hasMemberInterfaces(empty())));
  }

  @Test
  void testOspfSummaryRouteMetric() throws IOException {
    Configuration manual = parseConfig("iosOspfCost");

    assertThat(
        manual,
        hasDefaultVrf(
            hasOspfProcess(
                "1",
                hasArea(
                    1L,
                    hasSummary(
                        Prefix.parse("10.0.0.0/16"),
                        allOf(not(isAdvertised()), not(installsDiscard()), hasMetric(100L)))))));

    Configuration defaults = parseConfig("iosOspfCostDefaults");

    assertThat(
        defaults,
        hasDefaultVrf(
            hasOspfProcess(
                "1",
                hasArea(
                    1L,
                    hasSummary(
                        Prefix.parse("10.0.0.0/16"),
                        allOf(isAdvertised(), installsDiscard(), hasMetric(nullValue())))))));
  }

  @Test
  void testIosXePolicyMapClassDefault() throws IOException {
    Configuration c = parseConfig("ios-xe-policy-map-class-default");

    String dropPolicyMapAclName = computeInspectPolicyMapAclName("pdrop");
    String passPolicyMapAclName = computeInspectPolicyMapAclName("ppass");
    String unspecifiedPolicyMapAclName = computeInspectPolicyMapAclName("punspecified");

    Flow flow = builder().setIngressNode("").build();

    assertThat(c, hasIpAccessList(dropPolicyMapAclName, rejects(flow, null, c)));
    assertThat(c, hasIpAccessList(passPolicyMapAclName, accepts(flow, null, c)));
    assertThat(c, hasIpAccessList(unspecifiedPolicyMapAclName, rejects(flow, null, c)));
  }

  @Test
  void testIosPolicyMapInspectClassOrder() throws IOException {
    Configuration c = parseConfig("ios-zone-inspect-class-order");
    String policyMapAclName = computeInspectPolicyMapAclName("PM");
    Flow.Builder tcp =
        builder().setIngressNode(c.getHostname()).setIpProtocol(IpProtocol.TCP).setSrcPort(50000);

    // Telnet matches both classes: Z-TELNET is configured first.
    assertThat(c, hasIpAccessList(policyMapAclName, rejects(tcp.setDstPort(23).build(), null, c)));
    assertThat(c, hasIpAccessList(policyMapAclName, accepts(tcp.setDstPort(80).build(), null, c)));
  }

  @Test
  void testIosXePolicyMapInspectClassInspectActions() throws IOException {
    Configuration c = parseConfig("ios-xe-policy-map-inspect-class-inspect-actions");

    String policyMapName = "pm";
    String policyMapAclName = computeInspectPolicyMapAclName(policyMapName);

    String classMapPassName = "cpass";
    String classMapPassAclName = computeInspectClassMapAclName(classMapPassName);
    String classMapInspectName = "cinspect";
    String classMapInspectAclName = computeInspectClassMapAclName(classMapInspectName);
    String classMapDropName = "cdrop";
    String classMapDropAclName = computeInspectClassMapAclName(classMapDropName);

    Flow flowPass =
        builder()
            .setIngressNode(c.getHostname())
            .setIpProtocol(IpProtocol.TCP)
            .setSrcPort(0)
            .setDstPort(0)
            .build();
    Flow flowInspect =
        builder()
            .setIngressNode(c.getHostname())
            .setIpProtocol(IpProtocol.UDP)
            .setSrcPort(0)
            .setDstPort(0)
            .build();
    Flow flowDrop =
        builder()
            .setIngressNode(c.getHostname())
            .setIpProtocol(IpProtocol.ICMP)
            .setIcmpType(0)
            .setIcmpCode(0)
            .build();

    assertThat(c, hasIpAccessList(policyMapAclName, accepts(flowPass, null, c)));
    assertThat(c, hasIpAccessList(policyMapAclName, accepts(flowInspect, null, c)));
    assertThat(c, hasIpAccessList(policyMapAclName, rejects(flowDrop, null, c)));

    assertThat(c, hasIpAccessList(classMapPassAclName, accepts(flowPass, null, c)));
    assertThat(c, hasIpAccessList(classMapPassAclName, rejects(flowInspect, null, c)));
    assertThat(c, hasIpAccessList(classMapPassAclName, rejects(flowDrop, null, c)));

    assertThat(c, hasIpAccessList(classMapInspectAclName, rejects(flowPass, null, c)));
    assertThat(c, hasIpAccessList(classMapInspectAclName, accepts(flowInspect, null, c)));
    assertThat(c, hasIpAccessList(classMapInspectAclName, rejects(flowDrop, null, c)));

    assertThat(c, hasIpAccessList(classMapDropAclName, rejects(flowPass, null, c)));
    assertThat(c, hasIpAccessList(classMapDropAclName, rejects(flowInspect, null, c)));
    assertThat(c, hasIpAccessList(classMapDropAclName, accepts(flowDrop, null, c)));
  }

  @Test
  void testIosXeEigrpToBgpRedistExtraction() throws IOException {
    String hostname = "ios-xe-eigrp-to-bgp";
    String redistRmName = "redist_eigrp";
    CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);
    org.batfish.representation.cisco.BgpProcess bgpProc = vc.getDefaultVrf().getBgpProcess();
    assertThat(bgpProc, notNullValue());
    BgpRedistributionPolicy eigrpRedist =
        bgpProc.getRedistributionPolicies().get(RoutingProtocolInstance.eigrp(1L));
    assertThat(eigrpRedist, notNullValue());
    assertThat(eigrpRedist.getRouteMap(), equalTo(redistRmName));

    /* Confirm route-map was referenced from correct context */
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(
        ccae,
        hasReferencedStructure(filename, ROUTE_MAP, redistRmName, BGP_REDISTRIBUTE_EIGRP_MAP));
  }

  @Test
  void testEigrpToBgpRedistributesEigrpInterfaceConnectedRoutes() throws IOException {
    // BGP in VRF1 redistributes EIGRP 1. Connected routes for interfaces in EIGRP 1 (passive or
    // not) are redistributed too; other connected routes and those of EIGRP 2 are not.
    Configuration c = parseConfig("ios-eigrp-to-bgp-connected");
    RoutingPolicy bgpRedistPolicy =
        c.getRoutingPolicies().get(generatedBgpRedistributionPolicyName("VRF1"));
    Ip bgpRouterId = Ip.parse("1.1.1.1");
    Ip nextHopIp = Ip.parse("3.3.3.3");
    BgpSessionProperties ebgpSessionProps =
        BgpSessionProperties.builder()
            .setLocalAs(65001L)
            .setLocalIp(Ip.parse("2.2.2.2"))
            .setRemoteIp(nextHopIp)
            .setRemoteAs(2L)
            .setSessionType(SessionType.EBGP_SINGLEHOP)
            .build();
    int ebgpAdmin = RoutingProtocol.BGP.getDefaultAdministrativeCost(c.getConfigurationFormat());

    ConnectedRoute inEigrp1 = new ConnectedRoute(Prefix.parse("10.0.1.0/24"), "GigabitEthernet1");
    ConnectedRoute noEigrp = new ConnectedRoute(Prefix.parse("10.0.2.0/24"), "GigabitEthernet2");
    ConnectedRoute inEigrp2 = new ConnectedRoute(Prefix.parse("10.0.3.0/24"), "GigabitEthernet3");
    for (ConnectedRoute route : ImmutableList.of(inEigrp1, noEigrp, inEigrp2)) {
      Bgpv4Route.Builder rb =
          convertNonBgpRouteToBgpRoute(
              route, bgpRouterId, nextHopIp, ebgpAdmin, RoutingProtocol.BGP, REDISTRIBUTE);
      assertThat(
          route.getNetwork().toString(),
          bgpRedistPolicy.processBgpRoute(route, rb, ebgpSessionProps, Direction.OUT, null),
          equalTo(route == inEigrp1));
    }
  }

  @Test
  void testIosXeEigrpToBgpRedistConversion() throws IOException {
    // BGP redistributes EIGRP with route-map redist_eigrp, which permits 5.5.5.0/24
    Configuration c = parseConfig("ios-xe-eigrp-to-bgp");
    RoutingPolicy bgpRedistPolicy =
        c.getRoutingPolicies().get(generatedBgpRedistributionPolicyName(DEFAULT_VRF_NAME));
    int ebgpAdmin = RoutingProtocol.BGP.getDefaultAdministrativeCost(c.getConfigurationFormat());
    int ibgpAdmin = RoutingProtocol.IBGP.getDefaultAdministrativeCost(c.getConfigurationFormat());
    Prefix matchRm = Prefix.parse("5.5.5.0/24");
    Prefix noMatchRm = Prefix.parse("5.5.5.0/30");
    Ip bgpRouterId = Ip.parse("1.1.1.1");
    Ip bgpPeerId = Ip.parse("2.2.2.2");
    Ip nextHopIp = Ip.parse("3.3.3.3"); // not actually in config, just made up
    BgpSessionProperties.Builder spb =
        BgpSessionProperties.builder().setLocalAs(1L).setLocalIp(bgpPeerId).setRemoteIp(nextHopIp);
    BgpSessionProperties ibgpSessionProps =
        spb.setRemoteAs(1L).setSessionType(SessionType.IBGP).build();
    BgpSessionProperties ebgpSessionProps =
        spb.setRemoteAs(2L).setSessionType(SessionType.EBGP_SINGLEHOP).build();

    // Create eigrp routes to redistribute
    EigrpInternalRoute.Builder internalRb =
        EigrpInternalRoute.testBuilder()
            .setProcessAsn(1L)
            .setEigrpMetric(
                ClassicMetric.builder()
                    .setValues(EigrpMetricValues.builder().setDelay(1).setBandwidth(1).build())
                    .build())
            .setEigrpMetricVersion(EigrpMetricVersion.V1);
    EigrpRoute matchEigrp = internalRb.setNetwork(matchRm).build();
    EigrpRoute noMatchEigrp = internalRb.setNetwork(noMatchRm).build();

    {
      // Redistribute matching EIGRP route into EBGP
      Bgpv4Route.Builder rb =
          convertNonBgpRouteToBgpRoute(
              matchEigrp, bgpRouterId, nextHopIp, ebgpAdmin, RoutingProtocol.BGP, REDISTRIBUTE);
      assertTrue(
          bgpRedistPolicy.processBgpRoute(matchEigrp, rb, ebgpSessionProps, Direction.OUT, null));
      assertThat(
          rb.build(),
          equalTo(
              Bgpv4Route.testBuilder()
                  .setNetwork(matchRm)
                  .setProtocol(RoutingProtocol.BGP)
                  .setAdmin(ebgpAdmin)
                  .setLocalPreference(DEFAULT_LOCAL_PREFERENCE)
                  .setMetric(matchEigrp.getMetric())
                  .setNextHop(NextHopIp.of(nextHopIp))
                  .setReceivedFrom(ReceivedFromSelf.instance())
                  .setOriginatorIp(bgpRouterId)
                  .setOriginMechanism(REDISTRIBUTE)
                  .setOriginType(OriginType.INCOMPLETE)
                  .setSrcProtocol(RoutingProtocol.EIGRP)
                  .setWeight(DEFAULT_LOCAL_BGP_WEIGHT)
                  .build()));
    }
    {
      // Redistribute nonmatching EIGRP route to EBGP
      Bgpv4Route.Builder rb =
          convertNonBgpRouteToBgpRoute(
              noMatchEigrp, bgpRouterId, nextHopIp, ebgpAdmin, RoutingProtocol.BGP, REDISTRIBUTE);
      assertFalse(
          bgpRedistPolicy.processBgpRoute(noMatchEigrp, rb, ebgpSessionProps, Direction.OUT, null));
    }
    {
      // Redistribute matching EIGRP route to IBGP
      Bgpv4Route.Builder rb =
          convertNonBgpRouteToBgpRoute(
              matchEigrp, bgpRouterId, nextHopIp, ibgpAdmin, RoutingProtocol.IBGP, REDISTRIBUTE);
      assertTrue(
          bgpRedistPolicy.processBgpRoute(matchEigrp, rb, ibgpSessionProps, Direction.OUT, null));
      assertThat(
          rb.build(),
          equalTo(
              Bgpv4Route.testBuilder()
                  .setNetwork(matchRm)
                  .setProtocol(RoutingProtocol.IBGP)
                  .setAdmin(ibgpAdmin)
                  .setLocalPreference(DEFAULT_LOCAL_PREFERENCE)
                  .setMetric(matchEigrp.getMetric())
                  .setNextHop(NextHopIp.of(nextHopIp))
                  .setReceivedFrom(ReceivedFromSelf.instance())
                  .setOriginatorIp(bgpRouterId)
                  .setOriginMechanism(REDISTRIBUTE)
                  .setOriginType(OriginType.INCOMPLETE)
                  .setSrcProtocol(RoutingProtocol.EIGRP)
                  .setWeight(DEFAULT_LOCAL_BGP_WEIGHT)
                  .build()));
    }
    {
      // Redistribute nonmatching EIGRP route to IBGP
      Bgpv4Route.Builder rb =
          convertNonBgpRouteToBgpRoute(
              noMatchEigrp, bgpRouterId, nextHopIp, ibgpAdmin, RoutingProtocol.IBGP, REDISTRIBUTE);
      assertFalse(
          bgpRedistPolicy.processBgpRoute(noMatchEigrp, rb, ibgpSessionProps, Direction.OUT, null));
    }
    {
      // Ensure external EIGRP route can also match routing policy
      EigrpRoute matchEigrpEx =
          EigrpExternalRoute.testBuilder()
              .setProcessAsn(1L)
              .setDestinationAsn(2L)
              .setEigrpMetric(
                  ClassicMetric.builder()
                      .setValues(EigrpMetricValues.builder().setDelay(1).setBandwidth(1).build())
                      .build())
              .setEigrpMetricVersion(EigrpMetricVersion.V1)
              .setNetwork(matchRm)
              .build();
      Bgpv4Route.Builder rb =
          convertNonBgpRouteToBgpRoute(
              matchEigrpEx, bgpRouterId, nextHopIp, ebgpAdmin, RoutingProtocol.BGP, REDISTRIBUTE);
      assertTrue(
          bgpRedistPolicy.processBgpRoute(matchEigrpEx, rb, ebgpSessionProps, Direction.OUT, null));
      assertThat(
          rb.build(),
          equalTo(
              Bgpv4Route.testBuilder()
                  .setNetwork(matchRm)
                  .setProtocol(RoutingProtocol.BGP)
                  .setAdmin(ebgpAdmin)
                  .setLocalPreference(DEFAULT_LOCAL_PREFERENCE)
                  .setMetric(matchEigrpEx.getMetric())
                  .setNextHop(NextHopIp.of(nextHopIp))
                  .setReceivedFrom(ReceivedFromSelf.instance())
                  .setOriginatorIp(bgpRouterId)
                  .setOriginMechanism(REDISTRIBUTE)
                  .setOriginType(OriginType.INCOMPLETE)
                  .setSrcProtocol(RoutingProtocol.EIGRP_EX)
                  .setWeight(DEFAULT_LOCAL_BGP_WEIGHT)
                  .build()));
    }
  }

  @Test
  void testIosXeZoneDefaultBehavior() throws IOException {
    Configuration c = parseConfig("ios-xe-zone-default-behavior");

    /* Ethernet1 and Ethernet2 are in zone z12 */
    String e1Name = "Ethernet1";
    String e2Name = "Ethernet2";

    /* Ethernet3 is in zone z3 */
    String e3Name = "Ethernet3";

    Flow flow = builder().setIngressNode(c.getHostname()).build();

    /* Traffic originating from device should not be subject to zone filtering */
    assertThat(c, hasInterface(e1Name, hasOutgoingFilter(accepts(flow, null, c))));
    assertThat(c, hasInterface(e2Name, hasOutgoingFilter(accepts(flow, null, c))));
    assertThat(c, hasInterface(e3Name, hasOutgoingFilter(accepts(flow, null, c))));

    /* Traffic with src and dst interface in same zone should be permitted by default */
    assertThat(c, hasInterface(e1Name, hasOutgoingFilter(accepts(flow, e1Name, c))));
    assertThat(c, hasInterface(e1Name, hasOutgoingFilter(accepts(flow, e2Name, c))));
    assertThat(c, hasInterface(e2Name, hasOutgoingFilter(accepts(flow, e1Name, c))));
    assertThat(c, hasInterface(e2Name, hasOutgoingFilter(accepts(flow, e2Name, c))));
    assertThat(c, hasInterface(e3Name, hasOutgoingFilter(accepts(flow, e3Name, c))));

    /* Traffic crossing zones should be blocked by default */
    assertThat(c, hasInterface(e1Name, hasOutgoingFilter(rejects(flow, e3Name, c))));
    assertThat(c, hasInterface(e2Name, hasOutgoingFilter(rejects(flow, e3Name, c))));
    assertThat(c, hasInterface(e3Name, hasOutgoingFilter(rejects(flow, e1Name, c))));
    assertThat(c, hasInterface(e3Name, hasOutgoingFilter(rejects(flow, e2Name, c))));
  }

  @Test
  void testBgpProcnum() throws IOException {
    for (String hostname : ImmutableList.of("ios-bgp-procnum-dotted", "ios-bgp-procnum-long")) {
      Configuration c = parseConfig(hostname);
      assertThat(
          hostname,
          c.getVrfs()
              .get(DEFAULT_VRF_NAME)
              .getBgpProcess()
              .getActiveNeighbors()
              .get(Ip.parse("2.2.2.3"))
              .getLocalAs(),
          equalTo(4123456789L));
    }
  }

  @Test
  void testBgpMultipleRouters() throws IOException {
    parseConfig("ios-bgp-multiple-routers");
    // Don't crash.
  }

  /** Tests that we can append more BGP config at the bottom of a file. */
  @Test
  void testBgpReentrantVrf() {
    CiscoConfiguration c = parseCiscoConfig("ios-bgp-reentrant-vrf", ConfigurationFormat.CISCO_IOS);
    // Simple test that default VRF was parsed
    org.batfish.representation.cisco.BgpProcess defBgp = c.getDefaultVrf().getBgpProcess();
    assertThat(defBgp.getProcnum(), equalTo(1L));

    // VRF keeps local-as from first declaration and overriden router-id from second.
    assertThat(c.getVrfs(), hasKey("a"));
    org.batfish.representation.cisco.BgpProcess vrfBgp = c.getVrfs().get("a").getBgpProcess();
    assertThat(vrfBgp.getMasterBgpPeerGroup().getLocalAs(), equalTo(5L));
    assertThat(vrfBgp.getRouterId(), equalTo(Ip.parse("1.2.3.5")));
  }

  @Test
  void testBgpNeighborRefs() throws IOException {
    String hostname = "ios-bgp-neighbor";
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
            filename, BGP_LISTEN_RANGE, neighborPrefix, contains(8)));
    assertThat(
        ccae,
        hasDefinedStructureWithDefinitionLines(
            filename, BGP_LISTEN_RANGE, neighborPrefix6, contains(9)));

    assertThat(ccae, hasNumReferrers(filename, BGP_NEIGHBOR, neighborIp, 1));
    assertThat(ccae, hasNumReferrers(filename, BGP_NEIGHBOR, neighborIp6, 1));
    assertThat(ccae, hasNumReferrers(filename, BGP_LISTEN_RANGE, neighborPrefix, 1));
    assertThat(ccae, hasNumReferrers(filename, BGP_LISTEN_RANGE, neighborPrefix6, 1));
  }

  @Test
  void testBgpUndeclaredPeer() throws IOException {
    parseConfig("ios-bgp-undeclared-peer");
    // Don't crash.
  }

  @Test
  void testBgpOriginationSpace() throws IOException {
    Configuration c = parseConfig("ios-bgp-origination-space");

    assertThat(
        c.getVrfs().get(DEFAULT_VRF_NAME).getBgpProcess().getOriginationSpace(),
        equalTo(
            new PrefixSpace(
                PrefixRange.fromPrefix(Prefix.parse("1.1.1.1/32")),
                PrefixRange.fromPrefix(Prefix.parse("1.1.2.0/24")))));
  }

  @Test
  void testIpCommunityListExpandedConversion() throws IOException {
    String hostname = "ios-ip-community-list-expanded";
    Configuration c = parseConfig(hostname);
    CommunityContext ctx = CommunityContext.builder().build();

    // Each list should be converted to both a CommunityMatchExpr and a CommunitySetMatchExpr.
    {
      // Test CommunityMatchExpr conversion
      assertThat(c.getCommunityMatchExprs(), hasKeys("cl_test"));
      CommunityMatchExprEvaluator eval = ctx.getCommunityMatchExprEvaluator();
      {
        CommunityMatchExpr expr = c.getCommunityMatchExprs().get("cl_test");

        // no single community matched by regex _1:1.*2:2_, so deny line is NOP

        // permit regex _1:1_
        assertTrue(expr.accept(eval, StandardCommunity.of(1, 1)));
        assertFalse(expr.accept(eval, StandardCommunity.of(11, 11)));

        // permit regex _2:2_
        assertTrue(expr.accept(eval, StandardCommunity.of(2, 2)));
      }
    }
    {
      // Test CommunitySetMatchExpr conversion
      assertThat(c.getCommunitySetMatchExprs(), hasKeys("cl_test"));
      CommunitySetMatchExprEvaluator eval = ctx.getCommunitySetMatchExprEvaluator();
      {
        CommunitySetMatchExpr expr = c.getCommunitySetMatchExprs().get("cl_test");

        // deny regex _1:1.*2:2_
        assertFalse(
            expr.accept(
                eval, CommunitySet.of(StandardCommunity.of(1, 1), StandardCommunity.of(2, 2))));
        assertFalse(
            expr.accept(
                eval,
                CommunitySet.of(
                    StandardCommunity.of(1, 1),
                    StandardCommunity.of(2, 2),
                    StandardCommunity.of(3, 3))));

        // permit regex _1:1_
        assertTrue(expr.accept(eval, CommunitySet.of(StandardCommunity.of(1, 1))));
        assertTrue(
            expr.accept(
                eval, CommunitySet.of(StandardCommunity.of(1, 1), StandardCommunity.of(3, 3))));
        assertFalse(expr.accept(eval, CommunitySet.of(StandardCommunity.of(11, 11))));

        // permit regex _2:2_
        assertTrue(expr.accept(eval, CommunitySet.of(StandardCommunity.of(2, 2))));
      }
    }
  }

  @Test
  void testIpCommunityListExpandedExtraction() {
    String hostname = "ios-ip-community-list-expanded";
    CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);

    assertThat(vc.getExpandedCommunityLists(), hasKeys("cl_test"));
    {
      ExpandedCommunityList cl = vc.getExpandedCommunityLists().get("cl_test");
      Iterator<ExpandedCommunityListLine> lines = cl.getLines().iterator();
      ExpandedCommunityListLine line;

      line = lines.next();
      assertThat(line.getAction(), equalTo(LineAction.DENY));
      assertThat(line.getRegex(), equalTo("_1:1.*2:2_"));

      line = lines.next();
      assertThat(line.getAction(), equalTo(LineAction.PERMIT));
      assertThat(line.getRegex(), equalTo("_1:1_"));

      line = lines.next();
      assertThat(line.getAction(), equalTo(LineAction.PERMIT));
      assertThat(line.getRegex(), equalTo("_2:2_"));

      assertFalse(lines.hasNext());
    }
  }

  /** A line whose regex cannot be compiled is warned about and ignored. */
  @Test
  void testIpCommunityListExpandedInvalidRegex() throws IOException {
    String hostname = "ios-ip-community-list-expanded-invalid-regex";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    CommunityContext ctx = CommunityContext.builder().build();
    CommunityMatchExprEvaluator eval = ctx.getCommunityMatchExprEvaluator();

    CommunityMatchExpr onlyInvalid = c.getCommunityMatchExprs().get("ONLY_INVALID");
    assertFalse(onlyInvalid.accept(eval, StandardCommunity.of(65000, 1)));
    CommunityMatchExpr mixed = c.getCommunityMatchExprs().get("MIXED");
    assertFalse(mixed.accept(eval, StandardCommunity.of(65001, 1)));
    assertTrue(mixed.accept(eval, StandardCommunity.of(65002, 1)));

    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("192.0.2.0/24"))
            .setCommunities(ImmutableSet.of(StandardCommunity.of(65000, 1)))
            .build();
    Bgpv4Route.Builder out = route.toBuilder();
    assertTrue(c.getRoutingPolicies().get("RM").process(route, out, Direction.IN));
    assertThat(out.build().getLocalPreference(), equalTo(150L));

    ParseVendorConfigurationAnswerElement pvcae =
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot());
    assertThat(
        pvcae,
        hasParseWarning(
            "configs/" + hostname, containsString("Unsupported community-list regex: 65000:**")));
    assertThat(
        pvcae,
        hasParseWarning(
            "configs/" + hostname, containsString("Unsupported community-list regex: 65001:**")));
  }

  @Test
  void testIpCommunityListExpandedRegexWithSpace() throws IOException {
    String hostname = "ios-ip-community-list-expanded-space";
    CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);
    assertThat(
        vc.getExpandedCommunityLists().get("100").getLines().get(0).getRegex(),
        equalTo("^[0-1]:[1]+ [0-1]:[1-2]+$"));
    assertThat(
        vc.getExpandedCommunityLists().get("cl_quoted").getLines().get(0).getRegex(),
        equalTo("_1:1 2:2_"));
    assertThat(
        vc.getExpandedCommunityLists().get("cl_seq").getLines().get(0).getRegex(),
        equalTo("1:1 2:2"));
    assertThat(vc.getStandardCommunityLists(), hasKeys("1", "cl_implicit"));

    Configuration c = parseConfig(hostname);
    CommunitySetMatchExprEvaluator eval =
        CommunityContext.builder().build().getCommunitySetMatchExprEvaluator();
    CommunitySetMatchExpr expr = c.getCommunitySetMatchExprs().get("100");
    assertTrue(
        expr.accept(
            eval, CommunitySet.of(StandardCommunity.of(0, 1), StandardCommunity.of(0, 12))));
    assertFalse(expr.accept(eval, CommunitySet.of(StandardCommunity.of(0, 1))));
  }

  @Test
  void testIpCommunityListStandardConversion() throws IOException {
    String hostname = "ios-ip-community-list-standard";
    Configuration c = parseConfig(hostname);
    CommunityContext ctx = CommunityContext.builder().build();

    // Each list should be converted to both a CommunityMatchExpr and a CommunitySetMatchExpr.
    {
      // Test CommunityMatchExpr conversion
      assertThat(c.getCommunityMatchExprs(), hasKeys("cl_values", "cl_test"));
      CommunityMatchExprEvaluator eval = ctx.getCommunityMatchExprEvaluator();
      {
        CommunityMatchExpr expr = c.getCommunityMatchExprs().get("cl_values");

        // permit 1:1
        assertTrue(expr.accept(eval, StandardCommunity.of(1, 1)));
        // permit internet
        assertTrue(expr.accept(eval, StandardCommunity.INTERNET));
        // permit local-AS
        assertTrue(expr.accept(eval, StandardCommunity.NO_EXPORT_SUBCONFED));
        // permit no-advertise
        assertTrue(expr.accept(eval, StandardCommunity.NO_ADVERTISE));
        // permit no-export
        assertTrue(expr.accept(eval, StandardCommunity.NO_EXPORT));
      }
      {
        CommunityMatchExpr expr = c.getCommunityMatchExprs().get("cl_test");

        // no single community matched by 1:1 2:2, so deny line is NOP

        // permit 1:1
        assertTrue(expr.accept(eval, StandardCommunity.of(1, 1)));
        // permit 2:2
        assertTrue(expr.accept(eval, StandardCommunity.of(2, 2)));
      }
    }
    {
      // Test CommunitySetMatchExpr conversion
      assertThat(c.getCommunitySetMatchExprs(), hasKeys("cl_values", "cl_test"));
      CommunitySetMatchExprEvaluator eval = ctx.getCommunitySetMatchExprEvaluator();
      {
        CommunitySetMatchExpr expr = c.getCommunitySetMatchExprs().get("cl_values");

        // permit 1:1
        assertTrue(expr.accept(eval, CommunitySet.of(StandardCommunity.of(1, 1))));
        // permit internet
        assertTrue(expr.accept(eval, CommunitySet.of(StandardCommunity.INTERNET)));
        // permit local-AS
        assertTrue(expr.accept(eval, CommunitySet.of(StandardCommunity.NO_EXPORT_SUBCONFED)));
        // permit no-advertise
        assertTrue(expr.accept(eval, CommunitySet.of(StandardCommunity.NO_ADVERTISE)));
        // permit no-export
        assertTrue(expr.accept(eval, CommunitySet.of(StandardCommunity.NO_EXPORT)));
      }
      {
        CommunitySetMatchExpr expr = c.getCommunitySetMatchExprs().get("cl_test");

        // deny 1:1 2:2
        assertFalse(
            expr.accept(
                eval, CommunitySet.of(StandardCommunity.of(1, 1), StandardCommunity.of(2, 2))));
        assertFalse(
            expr.accept(
                eval,
                CommunitySet.of(
                    StandardCommunity.of(1, 1),
                    StandardCommunity.of(2, 2),
                    StandardCommunity.of(3, 3))));

        // permit 1:1
        assertTrue(expr.accept(eval, CommunitySet.of(StandardCommunity.of(1, 1))));
        assertTrue(
            expr.accept(
                eval, CommunitySet.of(StandardCommunity.of(1, 1), StandardCommunity.of(3, 3))));

        // permit 2:2
        assertTrue(expr.accept(eval, CommunitySet.of(StandardCommunity.of(2, 2))));
      }
    }
  }

  @Test
  void testIpCommunityListStandardExtraction() {
    String hostname = "ios-ip-community-list-standard";
    CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);

    assertThat(vc.getStandardCommunityLists(), hasKeys("cl_values", "cl_test"));
    {
      StandardCommunityList cl = vc.getStandardCommunityLists().get("cl_values");
      assertThat(
          cl.getLines().stream()
              .map(StandardCommunityListLine::getCommunities)
              .map(Iterables::getOnlyElement)
              .collect(ImmutableList.toImmutableList()),
          contains(
              StandardCommunity.of(4294967295L),
              StandardCommunity.of(1, 1),
              StandardCommunity.GRACEFUL_SHUTDOWN,
              StandardCommunity.INTERNET,
              StandardCommunity.NO_EXPORT_SUBCONFED,
              StandardCommunity.NO_ADVERTISE,
              StandardCommunity.NO_EXPORT));
    }
    {
      StandardCommunityList cl = vc.getStandardCommunityLists().get("cl_test");
      Iterator<StandardCommunityListLine> lines = cl.getLines().iterator();
      StandardCommunityListLine line;

      line = lines.next();
      assertThat(line.getAction(), equalTo(LineAction.DENY));
      assertThat(
          line.getCommunities(), contains(StandardCommunity.of(1, 1), StandardCommunity.of(2, 2)));

      line = lines.next();
      assertThat(line.getAction(), equalTo(LineAction.PERMIT));
      assertThat(line.getCommunities(), contains(StandardCommunity.of(1, 1)));

      line = lines.next();
      assertThat(line.getAction(), equalTo(LineAction.PERMIT));
      assertThat(line.getCommunities(), contains(StandardCommunity.of(2, 2)));

      assertFalse(lines.hasNext());
    }
  }

  @Test
  void testToIpsecPolicies() throws IOException {
    Configuration c = parseConfig("ios-crypto-map");
    // tests for IPSec phase 2 policies conversion
    assertThat(
        c,
        hasIpsecPhase2Policy(
            "IPSEC-PROFILE1",
            allOf(
                IpsecPhase2PolicyMatchers.hasIpsecProposals(
                    equalTo(ImmutableList.of("ts1", "ts2"))),
                IpsecPhase2PolicyMatchers.hasPfsKeyGroup(equalTo(DiffieHellmanGroup.GROUP14)))));

    assertThat(
        c,
        hasIpsecPhase2Policy(
            "~IPSEC_PHASE2_POLICY:mymap:10~",
            allOf(
                IpsecPhase2PolicyMatchers.hasIpsecProposals(equalTo(ImmutableList.of("ts1"))),
                IpsecPhase2PolicyMatchers.hasPfsKeyGroup(equalTo(DiffieHellmanGroup.GROUP14)))));

    assertThat(
        c,
        hasIpsecPhase2Policy(
            "~IPSEC_PHASE2_POLICY:mymap:30:15~",
            allOf(
                IpsecPhase2PolicyMatchers.hasIpsecProposals(equalTo(ImmutableList.of("ts2"))),
                IpsecPhase2PolicyMatchers.hasPfsKeyGroups(empty()))));

    assertThat(
        c,
        hasIpsecPhase2Policy(
            "~IPSEC_PHASE2_POLICY:mymap:30:5~",
            allOf(
                IpsecPhase2PolicyMatchers.hasIpsecProposals(equalTo(ImmutableList.of("ts1"))),
                IpsecPhase2PolicyMatchers.hasPfsKeyGroup(equalTo(DiffieHellmanGroup.GROUP2)))));
  }

  @Test
  void testCryptoMapPfsDhGroupParsing() {
    // don't crash
    parseCiscoConfig("ios-crypto-map-pfs-dh-group", ConfigurationFormat.CISCO_IOS);
  }

  @Test
  void testCryptoMapsAndTunnelsToIpsecPeerConfigs() throws IOException {
    Configuration c = parseConfig("ios-crypto-map");

    Matcher<IpAccessList> policyAclMatcher =
        hasLines(
            contains(
                isExprAclLineThat(
                    allOf(
                        ExprAclLineMatchers.hasName("permit ip 1.1.1.1 0.0.0.0 2.2.2.2 0.0.0.0"),
                        hasMatchCondition(
                            new MatchHeaderSpace(
                                HeaderSpace.builder()
                                    .setSrcIps(IpWildcard.parse("1.1.1.1").toIpSpace())
                                    .setDstIps(IpWildcard.parse("2.2.2.2").toIpSpace())
                                    .build())))),
                isExprAclLineThat(
                    hasMatchCondition(
                        new MatchHeaderSpace(
                            HeaderSpace.builder()
                                .setSrcIps(IpWildcard.parse("2.2.2.2").toIpSpace())
                                .setDstIps(IpWildcard.parse("1.1.1.1").toIpSpace())
                                .build())))));
    assertThat(
        c,
        hasIpsecPeerConfig(
            "~IPSEC_PEER_CONFIG:mymap:20_TenGigabitEthernet0/0~",
            isIpsecStaticPeerConfigThat(
                allOf(
                    hasDestinationAddress(Ip.parse("3.4.5.6")),
                    IpsecPeerConfigMatchers.hasIkePhase1Policy("ISAKMP-PROFILE-MATCHED"),
                    IpsecPeerConfigMatchers.hasIpsecPolicy("~IPSEC_PHASE2_POLICY:mymap:20~"),
                    hasSourceInterface("TenGigabitEthernet0/0"),
                    hasPolicyAccessList(policyAclMatcher),
                    hasLocalAddress(Ip.parse("2.3.4.6"))))));
    assertThat(
        c,
        hasIpsecPeerConfig(
            "~IPSEC_PEER_CONFIG:mymap:10_TenGigabitEthernet0/0~",
            isIpsecStaticPeerConfigThat(
                allOf(
                    hasDestinationAddress(Ip.parse("1.2.3.4")),
                    IpsecPeerConfigMatchers.hasIkePhase1Policy("ISAKMP-PROFILE"),
                    IpsecPeerConfigMatchers.hasIpsecPolicy("~IPSEC_PHASE2_POLICY:mymap:10~"),
                    hasSourceInterface("TenGigabitEthernet0/0"),
                    hasPolicyAccessList(policyAclMatcher),
                    hasLocalAddress(Ip.parse("2.3.4.6"))))));

    assertThat(
        c,
        hasIpsecPeerConfig(
            "~IPSEC_PEER_CONFIG:mymap:30:15_TenGigabitEthernet0/0~",
            isIpsecDynamicPeerConfigThat(
                allOf(
                    IpsecPeerConfigMatchers.hasIkePhase1Policies(
                        equalTo(ImmutableList.of("ISAKMP-PROFILE", "ISAKMP-PROFILE-MATCHED"))),
                    IpsecPeerConfigMatchers.hasIpsecPolicy("~IPSEC_PHASE2_POLICY:mymap:30:15~"),
                    hasSourceInterface("TenGigabitEthernet0/0"),
                    hasPolicyAccessList(policyAclMatcher),
                    hasLocalAddress(Ip.parse("2.3.4.6")),
                    hasTunnelInterface(nullValue())))));

    assertThat(
        c,
        hasIpsecPeerConfig(
            "~IPSEC_PEER_CONFIG:mymap:30:5_TenGigabitEthernet0/0~",
            isIpsecDynamicPeerConfigThat(
                allOf(
                    IpsecPeerConfigMatchers.hasIkePhase1Policies(
                        equalTo(ImmutableList.of("ISAKMP-PROFILE", "ISAKMP-PROFILE-MATCHED"))),
                    IpsecPeerConfigMatchers.hasIpsecPolicy("~IPSEC_PHASE2_POLICY:mymap:30:5~"),
                    hasSourceInterface("TenGigabitEthernet0/0"),
                    hasPolicyAccessList(policyAclMatcher),
                    hasLocalAddress(Ip.parse("2.3.4.6")),
                    hasTunnelInterface(nullValue())))));

    assertThat(
        c,
        hasIpsecPeerConfig(
            "Tunnel1",
            isIpsecStaticPeerConfigThat(
                allOf(
                    hasDestinationAddress(Ip.parse("1.2.3.4")),
                    IpsecPeerConfigMatchers.hasIkePhase1Policy("ISAKMP-PROFILE"),
                    IpsecPeerConfigMatchers.hasIpsecPolicy("IPSEC-PROFILE1"),
                    hasSourceInterface("TenGigabitEthernet0/0"),
                    hasLocalAddress(Ip.parse("2.3.4.6")),
                    hasTunnelInterface(equalTo("Tunnel1"))))));

    assertThat(
        c,
        hasIpsecPeerConfig(
            "Tunnel2",
            isIpsecStaticPeerConfigThat(
                allOf(
                    hasDestinationAddress(Ip.parse("1.2.3.4")),
                    IpsecPeerConfigMatchers.hasIkePhase1Policy("ISAKMP-PROFILE"),
                    IpsecPeerConfigMatchers.hasIpsecPolicy("IPSEC-PROFILE1"),
                    hasSourceInterface("TenGigabitEthernet0/0"),
                    hasLocalAddress(Ip.parse("2.3.4.6")),
                    hasTunnelInterface(equalTo("Tunnel2"))))));
  }

  @Test
  void testTunnelMode() {
    CiscoConfiguration c = parseCiscoConfig("ios-tunnel-mode", ConfigurationFormat.CISCO_IOS);

    assertThat(
        c.getInterfaces().get("Tunnel1").getTunnel().getMode(), equalTo(TunnelMode.GRE_MULTIPOINT));
    assertThat(
        c.getInterfaces().get("Tunnel2").getTunnel().getMode(), equalTo(TunnelMode.GRE_MULTIPOINT));
    assertThat(
        c.getInterfaces().get("Tunnel3").getTunnel().getMode(), equalTo(TunnelMode.IPSEC_IPV4));
  }

  @Test
  void testTunnelVrf() {
    CiscoConfiguration c = parseCiscoConfig("ios-tunnel-vrf", ConfigurationFormat.CISCO_IOS);

    assertThat(c.getInterfaces().get("Tunnel1").getTunnel().getVrf(), equalTo("Internet"));
    assertThat(
        c.getInterfaces().get("Tunnel1").getTunnel().getDestination(),
        equalTo(Ip.parse("192.0.2.1")));
    assertThat(c.getInterfaces().get("Tunnel2").getTunnel().getVrf(), nullValue());
  }

  @Test
  void testGreTunnelConversion() throws IOException {
    Configuration c = parseConfig("ios-tunnel-mode");

    Builder builder = TunnelConfiguration.builder().setSourceAddress(Ip.parse("2.3.4.6"));

    assertThat(
        c.getAllInterfaces().get("Tunnel1").getTunnelConfig(),
        equalTo(builder.setDestinationAddress(Ip.parse("1.2.3.4")).build()));
    assertThat(
        c.getAllInterfaces().get("Tunnel2").getTunnelConfig(),
        equalTo(builder.setDestinationAddress(Ip.parse("1.2.3.5")).build()));
  }

  @Test
  void testHumanName() throws IOException {
    Configuration c = parseConfig("ios-humanname");
    assertThat(c.getHumanName(), equalTo("IOS-HUMANNAME"));
  }

  @Test
  void testInvalidCryptoMapDef() throws IOException {
    String hostname = "ios-crypto-map";

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(
        ccae,
        hasRedFlagWarning(
            hostname,
            containsString(
                "Interface TenGigabitEthernet0/1 with declared crypto-map mymap has no"
                    + " ip-address")));
  }

  @Test
  void testIsakmpKeyIos() throws IOException {
    Configuration c = parseConfig("ios-crypto");

    assertThat(
        c,
        hasIkePhase1Policy(
            "~ISAKMP_KEY_IpWildcardIpSpace{ipWildcard=1.1.1.0/24}~",
            allOf(
                hasIkePhase1Key(
                    allOf(
                        IkePhase1KeyMatchers.hasKeyHash(
                            CommonUtil.sha256Digest("psk1" + CommonUtil.salt())),
                        IkePhase1KeyMatchers.hasRemoteIdentity(
                            IpWildcard.parse("1.1.1.0/24").toIpSpace()),
                        hasKeyType(IkeKeyType.PRE_SHARED_KEY_UNENCRYPTED))),
                hasRemoteIdentity(equalTo(IpWildcard.parse("1.1.1.0/24").toIpSpace())),
                hasIkePhase1Proposals(equalTo(ImmutableList.of("20"))))));

    assertThat(
        c,
        hasIkePhase1Policy(
            "~ISAKMP_KEY_IpWildcardIpSpace{ipWildcard=2.2.2.2}~",
            allOf(
                hasIkePhase1Key(
                    allOf(
                        IkePhase1KeyMatchers.hasKeyHash("FLgBaJHXdYY_AcHZZMgQ_RhTDJXHUBAAB"),
                        IkePhase1KeyMatchers.hasRemoteIdentity(
                            IpWildcard.parse("2.2.2.2").toIpSpace()),
                        hasKeyType(IkeKeyType.PRE_SHARED_KEY_ENCRYPTED))),
                hasRemoteIdentity(equalTo(IpWildcard.parse("2.2.2.2").toIpSpace())),
                hasIkePhase1Proposals(equalTo(ImmutableList.of("20"))))));
  }

  @Test
  void testIsakmpPolicyIos() throws IOException {
    Configuration c = parseConfig("ios-crypto");
    // test for IKE phase1 proposals
    assertThat(
        c,
        hasIkePhase1Proposal(
            "10",
            allOf(
                IkePhase1ProposalMatchers.hasEncryptionAlgorithm(EncryptionAlgorithm.AES_128_CBC),
                IkePhase1ProposalMatchers.hasAuthenticationMethod(
                    IkeAuthenticationMethod.RSA_SIGNATURES),
                IkePhase1ProposalMatchers.hasHashingAlgorithm(IkeHashingAlgorithm.MD5),
                IkePhase1ProposalMatchers.hasDiffieHellmanGroup(DiffieHellmanGroup.GROUP1),
                IkePhase1ProposalMatchers.hasLifeTimeSeconds(14400))));

    assertThat(
        c,
        hasIkePhase1Proposal(
            "20",
            allOf(
                IkePhase1ProposalMatchers.hasEncryptionAlgorithm(EncryptionAlgorithm.THREEDES_CBC),
                IkePhase1ProposalMatchers.hasAuthenticationMethod(
                    IkeAuthenticationMethod.PRE_SHARED_KEYS),
                IkePhase1ProposalMatchers.hasHashingAlgorithm(IkeHashingAlgorithm.SHA1),
                IkePhase1ProposalMatchers.hasDiffieHellmanGroup(DiffieHellmanGroup.GROUP2),
                IkePhase1ProposalMatchers.hasLifeTimeSeconds(86400))));
    assertThat(
        c,
        hasIkePhase1Proposal(
            "30",
            IkePhase1ProposalMatchers.hasAuthenticationMethod(
                IkeAuthenticationMethod.RSA_ENCRYPTED_NONCES)));
  }

  /** The IKE phase 1 key hash of the policy that {@code peerName} uses toward its peer. */
  private static String ikePhase1KeyHash(Configuration c, String peerName) {
    IpsecStaticPeerConfig peer = (IpsecStaticPeerConfig) c.getIpsecPeerConfigs().get(peerName);
    return c.getIkePhase1Policies().get(peer.getIkePhase1Policy()).getIkePhase1Key().getKeyHash();
  }

  @Test
  void testIsakmpMultiplePeers() throws IOException {
    Configuration c = parseConfig("ios-isakmp-multiple-peers");
    String keyA = CommonUtil.sha256Digest("key-a" + CommonUtil.salt());
    String keyB = CommonUtil.sha256Digest("key-b" + CommonUtil.salt());
    String keyC = CommonUtil.sha256Digest("key-c" + CommonUtil.salt());
    String keyDefault = CommonUtil.sha256Digest("key-default" + CommonUtil.salt());

    // each peer uses the key for its own address
    assertThat(ikePhase1KeyHash(c, "Tunnel1"), equalTo(keyA));
    assertThat(ikePhase1KeyHash(c, "Tunnel2"), equalTo(keyB));
    assertThat(
        ikePhase1KeyHash(c, "~IPSEC_PEER_CONFIG:static:10_GigabitEthernet2~"), equalTo(keyB));
    // the most specific key wins
    assertThat(ikePhase1KeyHash(c, "Tunnel3"), equalTo(keyC));
    assertThat(ikePhase1KeyHash(c, "Tunnel4"), equalTo(keyDefault));

    // a dynamic crypto map can respond to every peer of the profile
    IpsecDynamicPeerConfig dynamic =
        (IpsecDynamicPeerConfig)
            c.getIpsecPeerConfigs().get("~IPSEC_PEER_CONFIG:dynamic:10:10_GigabitEthernet3~");
    assertThat(
        dynamic.getIkePhase1Poliies().stream()
            .map(name -> c.getIkePhase1Policies().get(name).getIkePhase1Key().getKeyHash())
            .collect(ImmutableList.toImmutableList()),
        containsInAnyOrder(keyA, keyB));
  }

  @Test
  void testIsakmpProfile() throws IOException {
    Configuration c = parseConfig("ios-crypto");
    // test for IKE phase 1 policy
    assertThat(
        c,
        hasIkePhase1Policy(
            "ISAKMP-PROFILE-ADDRESS",
            allOf(
                hasIkePhase1Key(
                    IkePhase1KeyMatchers.hasKeyHash(
                        CommonUtil.sha256Digest("psk1" + CommonUtil.salt()))),
                hasRemoteIdentity(containsIp(Ip.parse("1.2.3.4"))),
                hasSelfIdentity(equalTo(Ip.parse("2.3.4.6"))),
                hasLocalInterface(equalTo("TenGigabitEthernet0/0")),
                // TODO: filter proposals during conversion so that they match IKE Phase 1 policy's
                // key type
                hasIkePhase1Proposals(equalTo(ImmutableList.of("10", "20", "30"))))));

    assertThat(
        c,
        hasIkePhase1Policy(
            "ISAKMP-PROFILE-INTERFACE",
            allOf(
                hasIkePhase1Key(
                    IkePhase1KeyMatchers.hasKeyHash(
                        CommonUtil.sha256Digest("psk1" + CommonUtil.salt()))),
                hasRemoteIdentity(containsIp(Ip.parse("1.2.3.4"))),
                hasSelfIdentity(equalTo(Ip.parse("2.3.4.6"))),
                hasLocalInterface(equalTo("TenGigabitEthernet0/0")),
                hasIkePhase1Proposals(equalTo(ImmutableList.of("10", "20", "30"))))));
  }

  @Test
  void testCiscoCryptoRsa() throws IOException {
    Configuration c = parseConfig("ios-crypto-rsa");

    assertThat(
        c,
        hasIkePhase1Policy(
            "~RSA_PUB_testrsa~",
            allOf(
                hasIkePhase1Key(
                    allOf(
                        hasKeyType(IkeKeyType.RSA_PUB_KEY),
                        IkePhase1KeyMatchers.hasRemoteIdentity(Ip.parse("1.2.3.4").toIpSpace()))),
                hasRemoteIdentity(containsIp(Ip.parse("1.2.3.4"))),
                hasLocalInterface(equalTo(UNSET_LOCAL_INTERFACE)),
                hasIkePhase1Proposals(equalTo(ImmutableList.of("10"))))));
  }

  @Test
  void testCiscoCryptoRsaReferrers() throws IOException {
    String hostname = "ios-crypto-rsa";
    Batfish batfish = getBatfishForConfigurationNames(hostname);

    /* Confirm RSA pubkey is referenced */
    assertThat(
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot()),
        hasNumReferrers("configs/" + hostname, NAMED_RSA_PUB_KEY, "testrsa", 1));
  }

  @Test
  void testInterfaceNames() throws IOException {
    String e00 = "Ethernet0/0";

    Configuration c = parseConfig("interface-names");
    assertThat(c.getAllInterfaces().keySet(), contains(e00, "Ethernet0/1"));
    // This also checks that it does NOT have nve1.

    Interface i1 = c.getAllInterfaces().get(e00);
    assertThat(i1, hasDeclaredNames("Ethernet0/0", "e0/0", "Eth0/0", "ether0/0-1"));
  }

  @Test
  void testInterfaceParsing() throws IOException {
    Configuration c = parseConfig("interface-parsing");
    assertThat(c, hasInterface("Vlan75", hasDescription("Made it to the end of Vlan75")));
  }

  @Test
  void testIosOspfPassive() throws IOException {
    String testrigName = "ios-ospf-passive";
    String host1name = "ios-ospf-passive1";
    String host2name = "ios-ospf-passive2";
    String iface1Name = "Ethernet1";
    String iface2Name = "Ethernet2";
    List<String> configurationNames = ImmutableList.of(host1name, host2name);

    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);
    Map<String, Configuration> configurations = batfish.loadConfigurations(batfish.getSnapshot());

    Configuration c1 = configurations.get(host1name);
    Configuration c2 = configurations.get(host2name);

    // in host1, default is active which is overridden for iface1
    assertThat(c1, hasInterface(iface1Name, isOspfPassive(equalTo(true))));
    assertThat(c1, hasInterface(iface2Name, isOspfPassive(equalTo(false))));

    // in host2, default is passive which is overridden for iface1
    assertThat(c2, hasInterface(iface1Name, isOspfPassive(equalTo(false))));
    assertThat(c2, hasInterface(iface2Name, isOspfPassive(equalTo(true))));
  }

  /** Check that OSPF is enabled even when interfaces are after the router OSPF stanza. */
  @Test
  void testOspfInterfaceAfterOspf() throws IOException {
    Configuration c = parseConfig("ios-ospf-interface-after-ospf");
    String iface1Name = "Ethernet1";
    Map<String, Interface> ifaces = c.getAllInterfaces();
    assertThat(ifaces.get(iface1Name).getOspfProcess(), equalTo("1"));
  }

  @Test
  void testOspfProcessInference() throws IOException {
    Configuration c = parseConfig("ios-ospf-process-inference");
    String iface1Name = "Ethernet1";
    String iface2Name = "Ethernet2";
    String iface3Name = "Ethernet3";
    String iface4Name = "Ethernet4";
    Map<String, Interface> ifaces = c.getAllInterfaces();
    assertThat(ifaces.keySet(), containsInAnyOrder(iface1Name, iface2Name, iface3Name, iface4Name));

    // Confirm the correct OSPF process was inferred for each interface
    assertThat(ifaces.get(iface1Name).getOspfProcess(), equalTo("1"));
    assertThat(ifaces.get(iface2Name).getOspfProcess(), equalTo("2"));
    assertThat(ifaces.get(iface3Name).getOspfProcess(), equalTo("2"));
    // Should not infer an OSPF process for the interface not overlapping with an OSPF network
    assertThat(ifaces.get(iface4Name).getOspfProcess(), nullValue());
  }

  @Test
  void testIosOspfPrefixPriority() throws IOException {
    String hostname = "ios-ospf-prefix-priority";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(ccae, hasNumReferrers("configs/" + hostname, ROUTE_MAP, "OSPF-MAP", 1));
  }

  @Test
  void testTransformsetToIpsecphase2Proposal() throws IOException {
    Configuration c = parseConfig("ios-crypto-transform-set");
    assertThat(
        c,
        hasIpsecPhase2Proposal(
            "ts1",
            allOf(
                IpsecPhase2ProposalMatchers.hasAuthenticationAlgorithm(
                    IpsecAuthenticationAlgorithm.HMAC_MD5_96),
                IpsecPhase2ProposalMatchers.hasEncryptionAlgorithm(EncryptionAlgorithm.AES_256_CBC),
                IpsecPhase2ProposalMatchers.hasProtocols(ImmutableSortedSet.of(IpsecProtocol.ESP)),
                IpsecPhase2ProposalMatchers.hasIpsecEncapsulationMode(
                    IpsecEncapsulationMode.TUNNEL))));
    assertThat(
        c,
        hasIpsecPhase2Proposal(
            "ts2",
            allOf(
                IpsecPhase2ProposalMatchers.hasAuthenticationAlgorithm(
                    IpsecAuthenticationAlgorithm.HMAC_SHA1_96),
                IpsecPhase2ProposalMatchers.hasEncryptionAlgorithm(
                    EncryptionAlgorithm.THREEDES_CBC),
                IpsecPhase2ProposalMatchers.hasProtocols(
                    ImmutableSortedSet.of(IpsecProtocol.ESP, IpsecProtocol.AH)),
                IpsecPhase2ProposalMatchers.hasIpsecEncapsulationMode(
                    IpsecEncapsulationMode.TUNNEL))));
    assertThat(
        c,
        hasIpsecPhase2Proposal(
            "ts3",
            allOf(
                IpsecPhase2ProposalMatchers.hasAuthenticationAlgorithm(
                    IpsecAuthenticationAlgorithm.HMAC_MD5_96),
                IpsecPhase2ProposalMatchers.hasEncryptionAlgorithm(EncryptionAlgorithm.AES_192_CBC),
                IpsecPhase2ProposalMatchers.hasProtocols(
                    ImmutableSortedSet.of(IpsecProtocol.ESP, IpsecProtocol.AH)),
                IpsecPhase2ProposalMatchers.hasIpsecEncapsulationMode(
                    IpsecEncapsulationMode.TUNNEL))));
    assertThat(
        c,
        hasIpsecPhase2Proposal(
            "ts4",
            allOf(
                IpsecPhase2ProposalMatchers.hasAuthenticationAlgorithm(
                    IpsecAuthenticationAlgorithm.HMAC_MD5_96),
                IpsecPhase2ProposalMatchers.hasEncryptionAlgorithm(EncryptionAlgorithm.AES_128_GCM),
                IpsecPhase2ProposalMatchers.hasProtocols(ImmutableSortedSet.of(IpsecProtocol.ESP)),
                IpsecPhase2ProposalMatchers.hasIpsecEncapsulationMode(
                    IpsecEncapsulationMode.TUNNEL))));

    assertThat(
        c,
        hasIpsecPhase2Proposal(
            "ts5",
            allOf(
                IpsecPhase2ProposalMatchers.hasAuthenticationAlgorithm(
                    IpsecAuthenticationAlgorithm.HMAC_MD5_96),
                IpsecPhase2ProposalMatchers.hasEncryptionAlgorithm(EncryptionAlgorithm.AES_256_GCM),
                IpsecPhase2ProposalMatchers.hasProtocols(ImmutableSortedSet.of(IpsecProtocol.ESP)),
                IpsecPhase2ProposalMatchers.hasIpsecEncapsulationMode(
                    IpsecEncapsulationMode.TUNNEL))));

    assertThat(
        c,
        hasIpsecPhase2Proposal(
            "ts6",
            allOf(
                IpsecPhase2ProposalMatchers.hasAuthenticationAlgorithm(
                    IpsecAuthenticationAlgorithm.HMAC_MD5_96),
                IpsecPhase2ProposalMatchers.hasEncryptionAlgorithm(
                    EncryptionAlgorithm.AES_128_GMAC),
                IpsecPhase2ProposalMatchers.hasProtocols(ImmutableSortedSet.of(IpsecProtocol.ESP)),
                IpsecPhase2ProposalMatchers.hasIpsecEncapsulationMode(
                    IpsecEncapsulationMode.TUNNEL))));
  }

  @Test
  void testIpsecTopology() throws IOException {
    String testrigName = "ios-crypto-ipsec";
    List<String> configurationNames = ImmutableList.of("r1", "r2", "r3");

    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);
    Map<String, Configuration> configurations = batfish.loadConfigurations(batfish.getSnapshot());
    ValueGraph<IpsecPeerConfigId, IpsecSession> graph =
        IpsecUtil.initIpsecTopology(configurations).getGraph();

    Set<EndpointPair<IpsecPeerConfigId>> edges = graph.edges();

    // there should be six edges in total, two for the static crypto map session between r1 and r2
    // two for the dynamic crypto map session from r1->r3 and r2->r3 (unidirectional)
    // two for the tunnel interface IPSec session between r2 and r3
    assertThat(edges, hasSize(6));

    // checking that the negotiated IKE and IPSec proposals are set in all the sessions
    for (EndpointPair<IpsecPeerConfigId> edge : edges) {
      IpsecSession ipsecSession = graph.edgeValueOrDefault(edge.nodeU(), edge.nodeV(), null);

      assertThat(ipsecSession, notNullValue());

      assertThat(ipsecSession, hasNegotiatedIkeP1Proposal(notNullValue()));
      assertThat(ipsecSession, hasNegotiatedIkeP1Key(notNullValue()));
      assertThat(ipsecSession, hasNegotiatedIpsecP2Proposal(notNullValue()));
    }
  }

  @Test
  void testOspfMaxMetric() throws IOException {
    String testrigName = "ospf-max-metric";
    String iosMaxMetricName = "ios-max-metric";
    String iosMaxMetricCustomName = "ios-max-metric-custom";
    String iosMaxMetricOnStartupName = "ios-max-metric-on-startup";
    List<String> configurationNames =
        ImmutableList.of(iosMaxMetricName, iosMaxMetricCustomName, iosMaxMetricOnStartupName);

    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);
    Map<String, Configuration> configurations = batfish.loadConfigurations(batfish.getSnapshot());

    Configuration iosMaxMetric = configurations.get(iosMaxMetricName);
    Configuration iosMaxMetricCustom = configurations.get(iosMaxMetricCustomName);
    Configuration iosMaxMetricOnStartup = configurations.get(iosMaxMetricOnStartupName);
    OspfProcess proc = iosMaxMetric.getDefaultVrf().getOspfProcesses().get("1");
    OspfProcess procCustom = iosMaxMetricCustom.getDefaultVrf().getOspfProcesses().get("1");
    OspfProcess procOnStartup = iosMaxMetricOnStartup.getDefaultVrf().getOspfProcesses().get("1");
    long expectedMaxMetricRouterLsa =
        org.batfish.representation.cisco.OspfProcess.MAX_METRIC_ROUTER_LSA;
    long expectedMaxMetricStub = org.batfish.representation.cisco.OspfProcess.MAX_METRIC_ROUTER_LSA;
    long expectedMaxMetricExternal =
        org.batfish.representation.cisco.OspfProcess.DEFAULT_MAX_METRIC_EXTERNAL_LSA;
    long expectedMaxMetricSummary =
        org.batfish.representation.cisco.OspfProcess.DEFAULT_MAX_METRIC_SUMMARY_LSA;
    long expectedCustomMaxMetricExternal = 12345L;
    long expectedCustomMaxMetricSummary = 23456L;

    assertThat(proc.getMaxMetricTransitLinks(), equalTo(expectedMaxMetricRouterLsa));
    assertThat(proc.getMaxMetricStubNetworks(), equalTo(expectedMaxMetricStub));
    assertThat(proc.getMaxMetricExternalNetworks(), equalTo(expectedMaxMetricExternal));
    assertThat(proc.getMaxMetricSummaryNetworks(), equalTo(expectedMaxMetricSummary));
    assertThat(procCustom.getMaxMetricTransitLinks(), equalTo(expectedMaxMetricRouterLsa));
    assertThat(procCustom.getMaxMetricStubNetworks(), equalTo(expectedMaxMetricStub));
    assertThat(procCustom.getMaxMetricExternalNetworks(), equalTo(expectedCustomMaxMetricExternal));
    assertThat(procCustom.getMaxMetricSummaryNetworks(), equalTo(expectedCustomMaxMetricSummary));
    assertThat(procOnStartup.getMaxMetricTransitLinks(), is(nullValue()));
    assertThat(procOnStartup.getMaxMetricStubNetworks(), is(nullValue()));
    assertThat(procOnStartup.getMaxMetricExternalNetworks(), is(nullValue()));
    assertThat(procOnStartup.getMaxMetricSummaryNetworks(), is(nullValue()));
  }

  @Test
  void testOspfNoRedistribution() throws IOException {
    /*   ________      ________      ________
        |   R1   |    |        |    |   R2   |
        | Area 0 |----|  ABR   |----| Area 1 |
        |        |    |        |    |  NSSA  |
         --------      --------      --------
      Will run this setup with two versions of the ABR, one where it has no-redistribution
      configured for area 1 and one where it doesn't. In both cases, the ABR is configured to
      redistribute connected subnets, so we should always see its loopback prefix on R1 and should
      also see it on R2 when no-redistribution is not configured.
    */

    // First snapshot: no-redistribution is not configured
    String testrigName = "ospf-no-redistribution";
    String area0Name = "ios-area-0";
    String area1NssaName = "ios-area-1-nssa";
    String abrName = "ios-abr";
    Prefix abrLoopbackPrefix = Prefix.parse("10.10.10.10/32");
    List<String> configurationNames = ImmutableList.of(area0Name, area1NssaName, abrName);
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);
    NetworkSnapshot snapshot = batfish.getSnapshot();
    Map<String, Configuration> configurations = batfish.loadConfigurations(snapshot);
    Configuration abr = configurations.get(abrName);

    // Sanity check: ensure the ABR does not have suppressType7 set for area 1
    Long areaNum = abr.getAllInterfaces().get("Ethernet1").getOspfAreaName();
    OspfArea abrToArea1 =
        abr.getVrfs().get(DEFAULT_VRF_NAME).getOspfProcesses().get("1").getAreas().get(areaNum);
    assertThat(abrToArea1.getNssa(), hasSuppressType7(false));

    batfish.computeDataPlane(snapshot);
    DataPlane dp = batfish.loadDataPlane(snapshot);
    Set<AbstractRoute> area0Routes = dp.getRibs().get(area0Name, DEFAULT_VRF_NAME).getRoutes();
    Set<AbstractRoute> area1NssaRoutes =
        dp.getRibs().get(area1NssaName, DEFAULT_VRF_NAME).getRoutes();
    Set<AbstractRoute> abrRoutes = dp.getRibs().get(abrName, DEFAULT_VRF_NAME).getRoutes();

    // All the devices should have a route to the ABR's loopback
    assertThat(
        area0Routes,
        hasItem(allOf(hasPrefix(abrLoopbackPrefix), hasProtocol(RoutingProtocol.OSPF_E2))));
    assertThat(
        area1NssaRoutes,
        hasItem(allOf(hasPrefix(abrLoopbackPrefix), hasProtocol(RoutingProtocol.OSPF_E2))));
    assertThat(abrRoutes, hasItem(hasPrefix(abrLoopbackPrefix)));

    // Second snapshot: run the same song and dance with no-redistribution configured on the ABR
    abrName = "ios-abr-no-redistribution";
    configurationNames = ImmutableList.of(area0Name, area1NssaName, abrName);
    batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);
    snapshot = batfish.getSnapshot();
    configurations = batfish.loadConfigurations(snapshot);
    abr = configurations.get(abrName);

    // This time the ABR should have suppressType7 set for area 1
    areaNum = abr.getAllInterfaces().get("Ethernet1").getOspfAreaName();
    abrToArea1 =
        abr.getVrfs().get(DEFAULT_VRF_NAME).getOspfProcesses().get("1").getAreas().get(areaNum);
    assertThat(abrToArea1.getNssa(), hasSuppressType7(true));

    batfish.computeDataPlane(snapshot);
    dp = (IncrementalDataPlane) batfish.loadDataPlane(snapshot);
    area0Routes = dp.getRibs().get(area0Name, DEFAULT_VRF_NAME).getRoutes();
    area1NssaRoutes = dp.getRibs().get(area1NssaName, DEFAULT_VRF_NAME).getRoutes();
    abrRoutes = dp.getRibs().get(abrName, DEFAULT_VRF_NAME).getRoutes();

    // Now the device in area 1 should not have a route to the ABR's loopback
    assertThat(
        area0Routes,
        hasItem(allOf(hasPrefix(abrLoopbackPrefix), hasProtocol(RoutingProtocol.OSPF_E2))));
    assertThat(area1NssaRoutes, not(hasItem(hasPrefix(abrLoopbackPrefix))));
    assertThat(abrRoutes, hasItem(hasPrefix(abrLoopbackPrefix)));
  }

  @Test
  void testOspfNetworkTypes() throws IOException {
    String testrigName = "ospf-network-types";
    String iosOspfPointToPoint = "ios-ospf-network-types";
    List<String> configurationNames = ImmutableList.of(iosOspfPointToPoint);

    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);
    Map<String, Configuration> configurations = batfish.loadConfigurations(batfish.getSnapshot());

    String eth0 = "Ethernet0/0";
    String eth1 = "Ethernet0/1";
    String eth2 = "Ethernet0/2";
    String eth3 = "Ethernet0/3";
    String eth4 = "Ethernet0/4";
    Configuration config = configurations.get(iosOspfPointToPoint);
    Map<String, Interface> ifaces = config.getAllInterfaces();
    assertThat(ifaces.keySet(), containsInAnyOrder(eth0, eth1, eth2, eth3, eth4));

    assertThat(ifaces.get(eth0).getOspfNetworkType(), nullValue());
    assertThat(
        ifaces.get(eth1).getOspfNetworkType(),
        equalTo(org.batfish.datamodel.ospf.OspfNetworkType.POINT_TO_POINT));
    assertThat(
        ifaces.get(eth2).getOspfNetworkType(),
        equalTo(org.batfish.datamodel.ospf.OspfNetworkType.BROADCAST));
    assertThat(
        ifaces.get(eth3).getOspfNetworkType(),
        equalTo(org.batfish.datamodel.ospf.OspfNetworkType.NON_BROADCAST_MULTI_ACCESS));
    assertThat(
        ifaces.get(eth4).getOspfNetworkType(),
        equalTo(org.batfish.datamodel.ospf.OspfNetworkType.POINT_TO_MULTIPOINT));
  }

  @Test
  void testCiscoOspfNetworkTypes() {
    CiscoConfiguration config =
        parseCiscoConfig("ospf-network-types", ConfigurationFormat.CISCO_IOS);

    String eth0 = "Ethernet0/0";
    String eth1 = "Ethernet0/1";
    String eth2 = "Ethernet0/2";
    String eth3 = "Ethernet0/3";
    String eth4 = "Ethernet0/4";
    String eth5 = "Ethernet0/5";

    Map<String, org.batfish.representation.cisco.Interface> ifaces = config.getInterfaces();
    assertThat(ifaces.keySet(), containsInAnyOrder(eth0, eth1, eth2, eth3, eth4, eth5));
    // No network set should result in a null network type
    assertThat(ifaces.get(eth0).getOspfNetworkType(), nullValue());
    // Confirm explicitly set network types show up as expected in the VS model
    assertThat(ifaces.get(eth1).getOspfNetworkType(), equalTo(OspfNetworkType.POINT_TO_POINT));
    assertThat(ifaces.get(eth2).getOspfNetworkType(), equalTo(OspfNetworkType.BROADCAST));
    assertThat(ifaces.get(eth3).getOspfNetworkType(), equalTo(OspfNetworkType.NON_BROADCAST));
    assertThat(ifaces.get(eth4).getOspfNetworkType(), equalTo(OspfNetworkType.POINT_TO_MULTIPOINT));
    assertThat(
        ifaces.get(eth5).getOspfNetworkType(),
        equalTo(OspfNetworkType.POINT_TO_MULTIPOINT_NON_BROADCAST));
  }

  @Test
  void testCiscoOspfIntervals() {
    CiscoConfiguration config = parseCiscoConfig("ospf-intervals", ConfigurationFormat.CISCO_IOS);

    String eth0 = "Ethernet0/0";
    String eth1 = "Ethernet0/1";
    String eth2 = "Ethernet0/2";
    String eth3 = "Ethernet0/3";

    Map<String, org.batfish.representation.cisco.Interface> ifaces = config.getInterfaces();
    assertThat(ifaces, hasKeys(eth0, eth1, eth2, eth3));

    // Confirm explicitly set hello and dead intervals show up in the VS model
    // Also confirm intervals that are not set show up as nulls in the VS model
    assertThat(ifaces.get(eth0).getOspfDeadInterval(), nullValue());
    assertThat(ifaces.get(eth0).getOspfHelloInterval(), nullValue());

    assertThat(ifaces.get(eth1).getOspfDeadInterval(), nullValue());
    assertThat(ifaces.get(eth1).getOspfHelloInterval(), equalTo(11));

    assertThat(ifaces.get(eth2).getOspfDeadInterval(), equalTo(36));
    assertThat(ifaces.get(eth2).getOspfHelloInterval(), equalTo(12));

    assertThat(ifaces.get(eth3).getOspfDeadInterval(), equalTo(42));
    assertThat(ifaces.get(eth3).getOspfHelloInterval(), nullValue());
  }

  @Test
  void testParsingRecovery() throws IOException {
    String testrigName = "parsing-recovery";
    String hostname = "ios-recovery";
    List<String> configurationNames = ImmutableList.of(hostname);

    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);
    batfish.getSettings().setDisableUnrecognized(false);
    Map<String, Configuration> configurations = batfish.loadConfigurations(batfish.getSnapshot());

    Configuration iosRecovery = configurations.get(hostname);
    Map<String, Interface> iosRecoveryInterfaces = iosRecovery.getAllInterfaces();
    Set<String> iosRecoveryInterfaceNames = iosRecoveryInterfaces.keySet();

    assertThat("Loopback0", in(iosRecoveryInterfaceNames));
    assertThat("Loopback1", in(iosRecoveryInterfaceNames));
    assertThat("Loopback2", not(in(iosRecoveryInterfaceNames)));
    assertThat("Loopback3", in(iosRecoveryInterfaceNames));

    Set<ConcreteInterfaceAddress> l3Prefixes =
        iosRecoveryInterfaces.get("Loopback3").getAllConcreteAddresses();
    Set<ConcreteInterfaceAddress> l4Prefixes =
        iosRecoveryInterfaces.get("Loopback4").getAllConcreteAddresses();

    assertThat(ConcreteInterfaceAddress.parse("10.0.0.1/32"), not(in(l3Prefixes)));
    assertThat(ConcreteInterfaceAddress.parse("10.0.0.2/32"), in(l3Prefixes));
    assertThat("Loopback4", in(iosRecoveryInterfaceNames));
    assertThat(ConcreteInterfaceAddress.parse("10.0.0.3/32"), not(in(l4Prefixes)));
    assertThat(ConcreteInterfaceAddress.parse("10.0.0.4/32"), in(l4Prefixes));
  }

  @Test
  void testParsingRecovery1141() throws IOException {
    // Test for https://github.com/batfish/batfish/issues/1141
    String testrigName = "parsing-recovery";
    String hostname = "ios-recovery-1141";
    List<String> configurationNames = ImmutableList.of(hostname);

    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);
    batfish.getSettings().setDisableUnrecognized(false);
    Map<String, Configuration> configurations = batfish.loadConfigurations(batfish.getSnapshot());

    Configuration iosRecovery = configurations.get(hostname);
    assertThat(iosRecovery, allOf(Matchers.notNullValue(), hasInterface("Loopback0", anything())));
  }

  @Test
  void testShutdownOspfInterface() throws IOException {
    Configuration c = parseConfig("ios-shutdown-ospf-interface");

    String eth0 = "Ethernet0/0";
    Map<String, Interface> ifaces = c.getAllInterfaces();
    assertThat(ifaces.keySet(), contains(eth0));
    Interface iface = ifaces.get(eth0);

    // Confirm OSPF settings are associated with interface even though it is shutdown
    assertThat(iface.getOspfEnabled(), equalTo(false));
    assertThat(iface.getOspfAreaName(), equalTo(0L));
    assertThat(iface.getOspfProcess(), equalTo("1"));
    assertThat(iface.getOspfPassive(), equalTo(true));
  }

  @Test
  void testParsingRecoveryNoInfiniteLoopDuringAdaptivePredictionAtEof() throws IOException {
    String testrigName = "parsing-recovery";
    String hostname = "ios-blankish-file";
    List<String> configurationNames = ImmutableList.of(hostname);

    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);
    batfish.getSettings().setDisableUnrecognized(false);
    Map<String, Configuration> configurations = batfish.loadConfigurations(batfish.getSnapshot());

    /* Hostname is unknown, but a file should be generated nonetheless */
    assertThat(configurations.entrySet(), hasSize(1));
  }

  @Test
  void testParsingUnrecognizedInterfaceName() throws IOException {
    String testrigName = "parsing-recovery";
    String hostname = "ios-bad-interface-name";
    List<String> configurationNames = ImmutableList.of(hostname);

    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIGS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);
    batfish.getSettings().setDisableUnrecognized(false);
    batfish.getSettings().setThrowOnParserError(false);
    Map<String, Configuration> configurations = batfish.loadConfigurations(batfish.getSnapshot());

    /* Parser should not crash, and configuration with hostname from file should be generated */
    assertThat(configurations, hasKey(hostname));
  }

  @Test
  void testBgpBestpathMedConfed() throws IOException {
    String hostname = "ios-bgp-med-confed";
    CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);
    assertThat(vc.getDefaultVrf().getBgpProcess().getBestpathMedConfed(), equalTo(true));
    assertThat(vc.getDefaultVrf().getBgpProcess().getBestpathMedMissingAsWorst(), equalTo(true));
    // Router-level bestpath settings apply to VRF address families too.
    assertThat(vc.getVrfs().get("VRF1").getBgpProcess().getBestpathMedConfed(), equalTo(true));

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    assertThat(
        c.getDefaultVrf().getBgpProcess().getMedComparisonScope(),
        equalTo(MedComparisonScope.NEIGHBOR_AS_OR_CONFEDERATION));
    assertThat(
        c.getVrfs().get("VRF1").getBgpProcess().getMedComparisonScope(),
        equalTo(MedComparisonScope.NEIGHBOR_AS_OR_CONFEDERATION));
    assertThat(
        batfish
            .loadParseVendorConfigurationAnswerElement(batfish.getSnapshot())
            .getWarnings()
            .get("configs/" + hostname)
            .getParseWarnings(),
        contains(allOf(isTodo(), hasText(containsString("missing-as-worst")))));
  }

  @Test
  void testBgpConfederationVrf() throws IOException {
    Configuration c = parseConfig("ios-bgp-confederation-vrf");
    org.batfish.datamodel.BgpProcess proc = c.getVrfs().get("VRF1").getBgpProcess();
    assertThat(
        proc.getConfederation(), equalTo(new BgpConfederation(9589, ImmutableSet.of(65445L))));
    // Outside the confederation: the VRF neighbor is presented the confederation ID.
    BgpActivePeerConfig external = proc.getActiveNeighbors().get(Ip.parse("10.0.0.1"));
    assertThat(external.getLocalAs(), equalTo(65444L));
    assertThat(external.getConfederationAsn(), equalTo(9589L));
    BgpActivePeerConfig member = proc.getActiveNeighbors().get(Ip.parse("10.0.0.2"));
    assertThat(member.getConfederationAsn(), equalTo(9589L));
  }

  @Test
  void testBgpBestpathMedAlways() throws IOException {
    CiscoConfiguration vc = parseCiscoConfig("ios-bgp-med-always", ConfigurationFormat.CISCO_IOS);
    assertThat(vc.getDefaultVrf().getBgpProcess().getAlwaysCompareMed(), equalTo(true));
    assertThat(
        parseConfig("ios-bgp-med-always").getDefaultVrf().getBgpProcess().getMedComparisonScope(),
        equalTo(MedComparisonScope.ALWAYS));
  }

  @Test
  void testNoBgpAlwaysCompareMedAndBestpathMedConfed() throws IOException {
    // `no bgp always-compare-med` and `no bgp bestpath med confed`.
    String hostname = "ios-bgp-med-no";
    CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);
    for (String vrf : ImmutableList.of(Configuration.DEFAULT_VRF_NAME, "VRF1")) {
      org.batfish.representation.cisco.BgpProcess proc = vc.getVrfs().get(vrf).getBgpProcess();
      assertThat(proc.getAlwaysCompareMed(), equalTo(false));
      assertThat(proc.getBestpathMedConfed(), equalTo(false));
      assertThat(proc.getBestpathMedMissingAsWorst(), equalTo(true));
    }
    Configuration c = parseConfig(hostname);
    assertThat(
        c.getDefaultVrf().getBgpProcess().getMedComparisonScope(),
        equalTo(MedComparisonScope.NEIGHBOR_AS));
    assertThat(
        c.getVrfs().get("VRF1").getBgpProcess().getMedComparisonScope(),
        equalTo(MedComparisonScope.NEIGHBOR_AS));
  }

  @Test
  void testNoBgpBestpathMedAlwaysAndMissingAsWorst() {
    // `no bgp bestpath med always` and `no bgp bestpath med missing-as-worst`.
    org.batfish.representation.cisco.BgpProcess proc =
        parseCiscoConfig("ios-bgp-med-no-bestpath", ConfigurationFormat.CISCO_IOS)
            .getDefaultVrf()
            .getBgpProcess();
    assertThat(proc.getAlwaysCompareMed(), equalTo(false));
    assertThat(proc.getBestpathMedConfed(), equalTo(true));
    assertThat(proc.getBestpathMedMissingAsWorst(), equalTo(false));
  }

  @Test
  void testNoBgpBestpathMedConfedMissingAsWorst() {
    org.batfish.representation.cisco.BgpProcess proc =
        parseCiscoConfig("ios-bgp-med-no-confed-missing-as-worst", ConfigurationFormat.CISCO_IOS)
            .getDefaultVrf()
            .getBgpProcess();
    assertThat(proc.getAlwaysCompareMed(), nullValue());
    assertThat(proc.getBestpathMedConfed(), equalTo(false));
    assertThat(proc.getBestpathMedMissingAsWorst(), equalTo(false));
  }

  @Test
  void testBgpBestpathOptions() throws IOException {
    String hostname = "ios-bgp-bestpath-options";
    org.batfish.representation.cisco.BgpProcess proc =
        parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS).getDefaultVrf().getBgpProcess();
    assertThat(proc.getBestpathAigpIgnore(), equalTo(true));
    assertThat(proc.getBestpathAsPathIgnore(), equalTo(true));
    assertThat(proc.getBestpathCostCommunityIgnore(), equalTo(true));
    // `prefix-validate disable` follows `prefix-validate allow-invalid` and replaces it.
    assertThat(proc.getBestpathPrefixValidate(), equalTo(BgpBestpathPrefixValidate.DISABLE));

    // None of these is modeled.
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    assertThat(
        batfish
            .loadParseVendorConfigurationAnswerElement(batfish.getSnapshot())
            .getWarnings()
            .get("configs/" + hostname)
            .getParseWarnings(),
        contains(
            allOf(isTodo(), hasText("aigp ignore")),
            allOf(isTodo(), hasText("as-path ignore")),
            allOf(isTodo(), hasText("cost-community ignore")),
            allOf(isTodo(), hasText("prefix-validate allow-invalid")),
            allOf(isTodo(), hasText("prefix-validate disable"))));
  }

  @Test
  void testNoBgpBestpathOptions() {
    org.batfish.representation.cisco.BgpProcess proc =
        parseCiscoConfig("ios-bgp-bestpath-options-no", ConfigurationFormat.CISCO_IOS)
            .getDefaultVrf()
            .getBgpProcess();
    assertThat(proc.getBestpathAigpIgnore(), equalTo(false));
    assertThat(proc.getBestpathAsPathIgnore(), equalTo(false));
    assertThat(proc.getBestpathCostCommunityIgnore(), equalTo(false));
    // `no bgp bestpath prefix-validate allow-invalid`.
    assertThat(proc.getBestpathPrefixValidate(), equalTo(BgpBestpathPrefixValidate.VALIDATE));
  }

  @Test
  void testBgpBestpathPrefixValidateAllowInvalid() {
    // `prefix-validate allow-invalid` follows `prefix-validate disable` and replaces it.
    org.batfish.representation.cisco.BgpProcess proc =
        parseCiscoConfig(
                "ios-bgp-bestpath-prefix-validate-allow-invalid", ConfigurationFormat.CISCO_IOS)
            .getDefaultVrf()
            .getBgpProcess();
    assertThat(proc.getBestpathPrefixValidate(), equalTo(BgpBestpathPrefixValidate.ALLOW_INVALID));
  }

  @Test
  void testNoBgpBestpathPrefixValidateDisable() {
    org.batfish.representation.cisco.BgpProcess proc =
        parseCiscoConfig(
                "ios-bgp-bestpath-prefix-validate-no-disable", ConfigurationFormat.CISCO_IOS)
            .getDefaultVrf()
            .getBgpProcess();
    assertThat(proc.getBestpathPrefixValidate(), equalTo(BgpBestpathPrefixValidate.VALIDATE));
  }

  @Test
  void testBgpBestpathOptionsUnset() {
    org.batfish.representation.cisco.BgpProcess proc =
        parseCiscoConfig("ios-bgp-enforce-first-as-default", ConfigurationFormat.CISCO_IOS)
            .getDefaultVrf()
            .getBgpProcess();
    assertThat(proc.getBestpathAigpIgnore(), nullValue());
    assertThat(proc.getBestpathAsPathIgnore(), nullValue());
    assertThat(proc.getBestpathCostCommunityIgnore(), nullValue());
    assertThat(proc.getBestpathPrefixValidate(), nullValue());
    assertThat(proc.getAsPathMultipathRelax(), nullValue());
  }

  @Test
  void testBgpBestpathAsPathMultipathRelax() throws IOException {
    String hostname = "ios-bgp-bestpath-multipath-relax";
    assertThat(
        parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS)
            .getDefaultVrf()
            .getBgpProcess()
            .getAsPathMultipathRelax(),
        equalTo(true));
    assertThat(
        parseConfig(hostname)
            .getDefaultVrf()
            .getBgpProcess()
            .getMultipathEquivalentAsPathMatchMode(),
        equalTo(MultipathEquivalentAsPathMatchMode.PATH_LENGTH));
  }

  @Test
  void testNoBgpBestpathAsPathMultipathRelax() throws IOException {
    String hostname = "ios-bgp-bestpath-multipath-relax-no";
    assertThat(
        parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS)
            .getDefaultVrf()
            .getBgpProcess()
            .getAsPathMultipathRelax(),
        equalTo(false));
    assertThat(
        parseConfig(hostname)
            .getDefaultVrf()
            .getBgpProcess()
            .getMultipathEquivalentAsPathMatchMode(),
        equalTo(MultipathEquivalentAsPathMatchMode.EXACT_PATH));
  }

  @Test
  void testBgpBestpathAsPathMultipathRelaxUnsetConversion() throws IOException {
    assertThat(
        parseConfig("ios-bgp-enforce-first-as-default")
            .getDefaultVrf()
            .getBgpProcess()
            .getMultipathEquivalentAsPathMatchMode(),
        equalTo(MultipathEquivalentAsPathMatchMode.EXACT_PATH));
  }

  @Test
  void testBgpBestpathMedUnset() {
    org.batfish.representation.cisco.BgpProcess unset =
        parseCiscoConfig("ios-bgp-enforce-first-as-default", ConfigurationFormat.CISCO_IOS)
            .getDefaultVrf()
            .getBgpProcess();
    assertThat(unset.getAlwaysCompareMed(), nullValue());
    assertThat(unset.getBestpathMedConfed(), nullValue());
    assertThat(unset.getBestpathMedMissingAsWorst(), nullValue());
  }

  @Test
  void testBgpMedComparisonScopePrecedence() throws IOException {
    String hostname = "ios-bgp-med-scope";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    // always-compare-med wins over bestpath med confed.
    assertThat(
        c.getDefaultVrf().getBgpProcess().getMedComparisonScope(),
        equalTo(MedComparisonScope.ALWAYS));
    assertThat(
        c.getVrfs().get("VRF1").getBgpProcess().getMedComparisonScope(),
        equalTo(MedComparisonScope.ALWAYS));
    assertThat(
        batfish
            .loadParseVendorConfigurationAnswerElement(batfish.getSnapshot())
            .getWarnings()
            .get("configs/" + hostname)
            .getParseWarnings(),
        contains(allOf(isTodo(), hasText(containsString("missing-as-worst")))));
  }

  @Test
  void testBgpAlwaysCompareMed() throws IOException {
    CiscoConfiguration vc =
        parseCiscoConfig("ios-bgp-always-compare-med", ConfigurationFormat.CISCO_IOS);
    assertTrue(vc.getDefaultVrf().getBgpProcess().getAlwaysCompareMed());
    assertThat(
        parseConfig("ios-bgp-always-compare-med")
            .getDefaultVrf()
            .getBgpProcess()
            .getMedComparisonScope(),
        equalTo(MedComparisonScope.ALWAYS));
    assertThat(
        parseConfig("ios-bgp-enforce-first-as-default")
            .getDefaultVrf()
            .getBgpProcess()
            .getMedComparisonScope(),
        equalTo(MedComparisonScope.NEIGHBOR_AS));
  }

  /** Whether {@code policyName} accepts a BGP route with the given prefix and AS path. */
  private static boolean acceptsBgpRoute(
      Configuration c, String policyName, String prefix, Direction direction, Long... asPath) {
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse(prefix))
            .setProtocol(RoutingProtocol.BGP)
            .setAsPath(AsPath.ofSingletonAsSets(asPath))
            .build();
    return c.getRoutingPolicies()
        .get(policyName)
        .process(route, Bgpv4Route.testBuilder().setNetwork(route.getNetwork()), direction);
  }

  /** Returns the local preference a route with 100 has after {@code policyName} accepts it. */
  private static long localPreferenceAfter(
      Configuration c, String policyName, String prefix, RoutingProtocol protocol) {
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse(prefix))
            .setProtocol(protocol)
            .setLocalPreference(100)
            .build();
    Bgpv4Route.Builder builder = route.toBuilder();
    assertTrue(c.getRoutingPolicies().get(policyName).process(route, builder, Direction.IN));
    return builder.build().getLocalPreference();
  }

  @Test
  void testIosBgpDefaultLocalPreference() throws IOException {
    CiscoConfiguration vc =
        parseCiscoConfig("ios-bgp-default-local-preference", ConfigurationFormat.CISCO_IOS);
    assertThat(vc.getDefaultVrf().getBgpProcess().getDefaultLocalPreference(), equalTo(200L));
    assertThat(vc.getVrfs().get("VRF1").getBgpProcess().getDefaultLocalPreference(), equalTo(200L));

    Configuration c = parseConfig("ios-bgp-default-local-preference");
    org.batfish.datamodel.BgpProcess proc = c.getDefaultVrf().getBgpProcess();
    Map<Ip, BgpActivePeerConfig> peers = proc.getActiveNeighbors();
    String p = "10.10.0.0/16";

    // Routes received from an eBGP peer get the default, unless the inbound route-map sets one.
    assertThat(
        localPreferenceAfter(c, importPolicy(peers, "10.0.0.2"), p, RoutingProtocol.BGP),
        equalTo(200L));
    assertThat(
        localPreferenceAfter(c, importPolicy(peers, "10.0.0.3"), p, RoutingProtocol.BGP),
        equalTo(300L));
    assertThat(
        localPreferenceAfter(
            c,
            importPolicy(c.getVrfs().get("VRF1").getBgpProcess().getActiveNeighbors(), "10.0.1.2"),
            p,
            RoutingProtocol.BGP),
        equalTo(200L));
    // Routes from iBGP and confederation peers keep the sender's local preference.
    assertThat(importPolicy(peers, "10.0.0.1"), nullValue());
    assertThat(importPolicy(peers, "10.0.0.9"), nullValue());

    // Locally originated routes get the default, unless a route-map sets one.
    String redist = proc.getRedistributionPolicy();
    assertThat(redistributedLocalPreference(c, redist, "192.168.1.0/24"), equalTo(200L));
    assertThat(redistributedLocalPreference(c, redist, "192.168.2.0/24"), equalTo(300L));
    Map<Prefix, BgpAggregate> aggregates = proc.getAggregates();
    assertThat(
        localPreferenceAfter(
            c,
            aggregates.get(Prefix.parse("172.16.0.0/16")).getAttributePolicy(),
            "172.16.0.0/16",
            RoutingProtocol.AGGREGATE),
        equalTo(200L));
    assertThat(
        localPreferenceAfter(
            c,
            aggregates.get(Prefix.parse("172.17.0.0/16")).getAttributePolicy(),
            "172.17.0.0/16",
            RoutingProtocol.AGGREGATE),
        equalTo(300L));
    assertThat(
        localPreferenceAfter(
            c,
            peers.get(Ip.parse("10.0.0.1")).getIpv4UnicastAddressFamily().getExportPolicy(),
            "0.0.0.0/0",
            RoutingProtocol.AGGREGATE),
        equalTo(200L));
  }

  /** Returns the local preference of a connected route redistributed by {@code policyName}. */
  private static long redistributedLocalPreference(
      Configuration c, String policyName, String prefix) {
    ConnectedRoute route = new ConnectedRoute(Prefix.parse(prefix), "Loopback1");
    Bgpv4Route.Builder builder =
        Bgpv4Route.testBuilder()
            .setNetwork(route.getNetwork())
            .setProtocol(RoutingProtocol.BGP)
            .setLocalPreference(100);
    assertTrue(c.getRoutingPolicies().get(policyName).process(route, builder, Direction.OUT));
    return builder.build().getLocalPreference();
  }

  private static String importPolicy(Map<Ip, BgpActivePeerConfig> peers, String peer) {
    return peers.get(Ip.parse(peer)).getIpv4UnicastAddressFamily().getImportPolicy();
  }

  @Test
  void testIosBgpMaxasLimit() throws IOException {
    CiscoConfiguration vc = parseCiscoConfig("ios-bgp-maxas-limit", ConfigurationFormat.CISCO_IOS);
    assertThat(vc.getDefaultVrf().getBgpProcess().getMaxasLimit(), equalTo(2));
    assertThat(vc.getVrfs().get("VRF1").getBgpProcess().getMaxasLimit(), equalTo(2));

    Configuration c = parseConfig("ios-bgp-maxas-limit");
    String p = "192.168.1.0/24";
    Map<Ip, BgpActivePeerConfig> peers = c.getDefaultVrf().getBgpProcess().getActiveNeighbors();
    Map<Ip, BgpActivePeerConfig> vrfPeers =
        c.getVrfs().get("VRF1").getBgpProcess().getActiveNeighbors();
    // The limit applies to the received path, before the inbound route-map prepends to it.
    for (BgpActivePeerConfig peer :
        ImmutableList.of(
            peers.get(Ip.parse("10.0.0.2")),
            peers.get(Ip.parse("10.0.0.3")),
            vrfPeers.get(Ip.parse("10.0.1.2")))) {
      String in = peer.getIpv4UnicastAddressFamily().getImportPolicy();
      assertTrue(acceptsBgpRoute(c, in, p, Direction.IN, 65002L));
      assertTrue(acceptsBgpRoute(c, in, p, Direction.IN, 65002L, 65002L));
      assertFalse(acceptsBgpRoute(c, in, p, Direction.IN, 65002L, 65002L, 65002L));
    }
  }

  @Test
  void testIosBgpFilterList() throws IOException {
    Configuration c = parseConfig("ios-bgp-filter-list");
    Map<Ip, BgpActivePeerConfig> peers = c.getDefaultVrf().getBgpProcess().getActiveNeighbors();
    String p1 = "192.168.1.0/24";
    String p2 = "192.168.2.0/24";

    // filter-list alone, set directly, on a peer-group, and in a peer-policy template
    for (String neighbor : new String[] {"10.0.0.2", "10.0.0.5", "10.0.0.6"}) {
      BgpActivePeerConfig peer = peers.get(Ip.parse(neighbor));
      String in = peer.getIpv4UnicastAddressFamily().getImportPolicy();
      String out = peer.getIpv4UnicastAddressFamily().getExportPolicy();
      assertTrue(acceptsBgpRoute(c, in, p1, Direction.IN, 65003L));
      assertFalse(acceptsBgpRoute(c, in, p1, Direction.IN, 65003L, 65003L));
      assertTrue(acceptsBgpRoute(c, out, p1, Direction.OUT));
      assertFalse(acceptsBgpRoute(c, out, p1, Direction.OUT, 65003L));
    }

    // With a route-map: both must permit, and the filter-list sees the path before the prepend.
    BgpActivePeerConfig withRouteMap = peers.get(Ip.parse("10.0.0.3"));
    String in = withRouteMap.getIpv4UnicastAddressFamily().getImportPolicy();
    String out = withRouteMap.getIpv4UnicastAddressFamily().getExportPolicy();
    assertTrue(acceptsBgpRoute(c, in, p1, Direction.IN, 65003L));
    assertFalse(acceptsBgpRoute(c, in, p2, Direction.IN, 65003L));
    assertFalse(acceptsBgpRoute(c, in, p1, Direction.IN, 65004L));
    assertTrue(acceptsBgpRoute(c, out, p1, Direction.OUT));
    assertFalse(acceptsBgpRoute(c, out, p2, Direction.OUT));
    assertFalse(acceptsBgpRoute(c, out, p1, Direction.OUT, 65003L));

    // With a prefix-list: both must permit.
    BgpActivePeerConfig withPrefixList = peers.get(Ip.parse("10.0.0.4"));
    in = withPrefixList.getIpv4UnicastAddressFamily().getImportPolicy();
    out = withPrefixList.getIpv4UnicastAddressFamily().getExportPolicy();
    assertTrue(acceptsBgpRoute(c, in, p1, Direction.IN, 65003L));
    assertFalse(acceptsBgpRoute(c, in, p2, Direction.IN, 65003L));
    assertFalse(acceptsBgpRoute(c, in, p1, Direction.IN, 65004L));
    assertTrue(acceptsBgpRoute(c, out, p1, Direction.OUT));
    assertFalse(acceptsBgpRoute(c, out, p2, Direction.OUT));
    assertFalse(acceptsBgpRoute(c, out, p1, Direction.OUT, 65003L));

    // An undefined as-path access-list does not filter.
    BgpActivePeerConfig undefined = peers.get(Ip.parse("10.0.0.7"));
    assertThat(undefined.getIpv4UnicastAddressFamily().getImportPolicy(), nullValue());
    assertTrue(
        acceptsBgpRoute(
            c,
            undefined.getIpv4UnicastAddressFamily().getExportPolicy(),
            p1,
            Direction.OUT,
            65003L));
  }

  /**
   * IOS reads {@code &#123;} in an AS-path regex as a literal. A line whose regex cannot be
   * compiled is warned about and ignored.
   */
  @Test
  void testAsPathAccessListRegex() throws IOException {
    String hostname = "ios-as-path-access-list-regex";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);

    AsPathAccessList brace = c.getAsPathAccessLists().get("BRACE");
    assertTrue(brace.permits(AsPath.ofSingletonAsSets(64512L)));
    assertFalse(
        brace.permits(AsPath.of(ImmutableList.of(AsSet.of(64512L), AsSet.of(65003L, 65004L)))));

    AsPathAccessList invalid = c.getAsPathAccessLists().get("INVALID");
    assertThat(invalid.getLines(), hasSize(1));
    assertTrue(invalid.permits(AsPath.ofSingletonAsSets(65001L)));

    assertThat(
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot()),
        hasParseWarning(
            "configs/" + hostname, containsString("Unsupported as-path regex: ^65001**$")));
  }

  /** In BGP redistribution, IOS ignores the sign of {@code set metric}. */
  @Test
  void testBgpRedistributionSetMetricSign() throws IOException {
    Configuration c = parseConfig("ios-bgp-redistribute-set-metric");
    RoutingPolicy redistribution =
        c.getRoutingPolicies().get(c.getDefaultVrf().getBgpProcess().getRedistributionPolicy());

    StaticRoute.Builder staticRoute =
        StaticRoute.testBuilder().setNetwork(Prefix.parse("192.0.2.0/24")).setMetric(51);
    for (long tag : new long[] {1, 2}) {
      // tag 1 matches "set metric -100", tag 2 matches "set metric +100"
      Bgpv4Route.Builder output = Bgpv4Route.testBuilder().setNetwork(Prefix.ZERO);
      assertTrue(redistribution.process(staticRoute.setTag(tag).build(), output, Direction.OUT));
      assertThat(output.getMetric(), equalTo(100L));
    }

    Bgpv4Route.Builder unsigned = Bgpv4Route.testBuilder().setNetwork(Prefix.ZERO);
    assertTrue(redistribution.process(staticRoute.setTag(3).build(), unsigned, Direction.OUT));
    assertThat(unsigned.getMetric(), equalTo(200L));

    // Route-map with "continue"
    Bgpv4Route.Builder output = Bgpv4Route.testBuilder().setNetwork(Prefix.ZERO);
    ConnectedRoute connected = new ConnectedRoute(Prefix.parse("10.0.0.0/24"), "GigabitEthernet1");
    assertTrue(redistribution.process(connected, output, Direction.OUT));
    assertThat(output.getMetric(), equalTo(5L));
    assertThat(output.getTag(), equalTo(7L));

    // Outside redistribution, the sign is relative to the route's metric.
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("192.0.2.0/24"))
            .setMetric(1000)
            .setTag(1L)
            .build();
    Bgpv4Route.Builder exported = route.toBuilder();
    assertTrue(c.getRoutingPolicies().get("SIGNED").process(route, exported, Direction.OUT));
    assertThat(exported.getMetric(), equalTo(900L));
  }

  /** In BGP redistribution, IOS does not apply {@code set as-path prepend}. */
  @Test
  void testBgpRedistributionSetAsPathPrepend() throws IOException {
    Configuration c = parseConfig("ios-bgp-redistribute-set-as-path-prepend");
    RoutingPolicy redistribution =
        c.getRoutingPolicies().get(c.getDefaultVrf().getBgpProcess().getRedistributionPolicy());

    StaticRoute staticRoute =
        StaticRoute.testBuilder().setNetwork(Prefix.parse("192.0.2.0/24")).build();
    Bgpv4Route.Builder fromStatic = Bgpv4Route.testBuilder().setNetwork(Prefix.ZERO);
    assertTrue(redistribution.process(staticRoute, fromStatic, Direction.OUT));
    assertThat(fromStatic.getAsPath(), equalTo(AsPath.empty()));
    assertThat(fromStatic.getMetric(), equalTo(200L));

    // Route-map with "continue"
    ConnectedRoute connected = new ConnectedRoute(Prefix.parse("10.0.0.0/24"), "GigabitEthernet1");
    Bgpv4Route.Builder fromConnected = Bgpv4Route.testBuilder().setNetwork(Prefix.ZERO);
    assertTrue(redistribution.process(connected, fromConnected, Direction.OUT));
    assertThat(fromConnected.getAsPath(), equalTo(AsPath.empty()));
    assertThat(fromConnected.getTag(), equalTo(7L));

    // Outside redistribution, the prepend applies.
    Bgpv4Route route = Bgpv4Route.testBuilder().setNetwork(Prefix.parse("192.0.2.0/24")).build();
    Bgpv4Route.Builder exported = route.toBuilder();
    assertTrue(c.getRoutingPolicies().get("PREPEND").process(route, exported, Direction.OUT));
    assertThat(exported.getAsPath(), equalTo(AsPath.ofSingletonAsSets(65009L)));
  }

  /** IOS ignores {@code match community} and {@code match as-path} in BGP redistribution. */
  @Test
  void testBgpRedistributionIgnoresBgpAttributeMatches() throws IOException {
    Configuration c = parseConfig("ios-bgp-redistribute-bgp-match");
    RoutingPolicy redistribution =
        c.getRoutingPolicies().get(c.getDefaultVrf().getBgpProcess().getRedistributionPolicy());

    StaticRoute staticRoute =
        StaticRoute.testBuilder().setNetwork(Prefix.parse("203.0.113.0/24")).build();
    assertTrue(redistribution.process(staticRoute, Bgpv4Route.testBuilder(), Direction.OUT));

    // The deny clause matches on its prefix-list alone.
    ConnectedRoute denied = new ConnectedRoute(Prefix.parse("192.0.2.0/24"), "Loopback1");
    assertFalse(redistribution.process(denied, Bgpv4Route.testBuilder(), Direction.OUT));
    ConnectedRoute permitted = new ConnectedRoute(Prefix.parse("198.51.100.0/24"), "Loopback2");
    assertTrue(redistribution.process(permitted, Bgpv4Route.testBuilder(), Direction.OUT));
    ConnectedRoute unmatched = new ConnectedRoute(Prefix.parse("203.0.113.0/24"), "Loopback3");
    assertFalse(redistribution.process(unmatched, Bgpv4Route.testBuilder(), Direction.OUT));

    // Route-map with "continue"
    RipInternalRoute rip =
        RipInternalRoute.builder()
            .setNetwork(Prefix.parse("203.0.113.0/24"))
            .setNextHop(NextHopIp.of(Ip.parse("10.0.0.1")))
            .setAdmin(120)
            .setMetric(1)
            .build();
    Bgpv4Route.Builder output = Bgpv4Route.testBuilder().setNetwork(Prefix.ZERO);
    assertTrue(redistribution.process(rip, output, Direction.OUT));
    assertThat(output.getTag(), equalTo(7L));
    assertThat(output.getMetric(), equalTo(5L));

    // Outside redistribution, the community-list is evaluated.
    Bgpv4Route bgpRoute =
        Bgpv4Route.testBuilder().setNetwork(Prefix.parse("203.0.113.0/24")).build();
    assertFalse(
        c.getRoutingPolicies()
            .get("RM_COMMUNITY")
            .process(bgpRoute, bgpRoute.toBuilder(), Direction.OUT));
  }

  private Configuration parseConfig(String hostname) throws IOException {
    Map<String, Configuration> configs = parseTextConfigs(hostname);
    assertThat(configs, hasKey(hostname.toLowerCase()));
    Configuration c = configs.get(hostname.toLowerCase());
    // Ensure that we used the Cisco parser.
    assertThat(c.getVendorFamily().getCisco(), notNullValue());
    return c;
  }

  private Map<String, Configuration> parseTextConfigs(String... configurationNames)
      throws IOException {
    String[] names =
        Arrays.stream(configurationNames).map(s -> TESTCONFIGS_PREFIX + s).toArray(String[]::new);
    return BatfishTestUtils.parseTextConfigs(_folder, names);
  }

  @Test
  void testPrefixListSeq() {
    CiscoConfiguration c = parseCiscoConfig("prefix-list-seq", ConfigurationFormat.CISCO_IOS);
    assertThat(
        c.getPrefixLists(), hasKeys("NOSEQ", "NOSEQ_THEN_SEQ", "SEQ_NO_SEQ", "OUT_OF_ORDER"));
    {
      PrefixList pl = c.getPrefixLists().get("NOSEQ");
      assertThat(pl.getLines(), hasKeys(10L));
      assertThat(
          pl.getLines().values().stream()
              .map(PrefixListLine::getPrefix)
              .collect(ImmutableList.toImmutableList()),
          contains(Prefix.parse("10.0.0.0/8")));
    }
    {
      PrefixList pl = c.getPrefixLists().get("NOSEQ_THEN_SEQ");
      assertThat(pl.getLines(), hasKeys(10L, 20L));
      assertThat(
          pl.getLines().values().stream()
              .map(PrefixListLine::getPrefix)
              .collect(ImmutableList.toImmutableList()),
          contains(Prefix.parse("10.0.0.0/8"), Prefix.parse("20.0.0.0/8")));
    }
    {
      PrefixList pl = c.getPrefixLists().get("SEQ_NO_SEQ");
      assertThat(pl.getLines(), hasKeys(15L, 25L, 30L));
      assertThat(
          pl.getLines().values().stream()
              .map(PrefixListLine::getPrefix)
              .collect(ImmutableList.toImmutableList()),
          contains(
              Prefix.parse("10.0.0.0/8"), Prefix.parse("20.0.0.0/8"), Prefix.parse("30.0.0.0/8")));
    }
    {
      PrefixList pl = c.getPrefixLists().get("OUT_OF_ORDER");
      assertThat(pl.getLines(), hasKeys(10L, 20L, 30L));
      assertThat(
          pl.getLines().values().stream()
              .map(PrefixListLine::getPrefix)
              .collect(ImmutableList.toImmutableList()),
          contains(
              Prefix.parse("10.0.0.0/8"), Prefix.parse("20.0.0.0/8"), Prefix.parse("30.0.0.0/8")));
    }
  }

  @Test
  void testPrefixListNameParsing() throws IOException {
    String hostname = "prefix-list-name-parsing";
    String filename = "configs/" + hostname;
    String prefixListName = "SET_COMMUNITY_65535:200";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    /* Confirm prefix-list with correct name was defined */
    assertThat(ccae, hasDefinedStructure(filename, PREFIX_LIST, prefixListName));

    /* Confirm prefix-list is referenced */
    assertThat(ccae, hasNumReferrers(filename, PREFIX_LIST, prefixListName, 1));
  }

  @Test
  void testRfc1583Compatible() throws IOException {
    String[] configurationNames =
        new String[] {"rfc1583Compatible", "rfc1583NoCompatible", "rfc1583Unconfigured"};
    Map<String, Configuration> configurations = parseTextConfigs(configurationNames);

    Boolean[] expectedResults = new Boolean[] {Boolean.TRUE, Boolean.FALSE, null};
    for (int i = 0; i < configurationNames.length; i++) {
      Configuration configuration = configurations.get(configurationNames[i].toLowerCase());
      assertThat(configuration.getVrfs().size(), equalTo(1));
      for (Vrf vrf : configuration.getVrfs().values()) {
        assertThat(vrf.getOspfProcesses().get("1").getRfc1583Compatible(), is(expectedResults[i]));
      }
    }
  }

  @Test
  void testIosDynamicNatExtraction() throws IOException {
    CiscoConfiguration c = parseCiscoConfig("ios-nat-dynamic", ConfigurationFormat.CISCO_IOS);
    assertThat(c.getCiscoIosNats(), hasSize(6));
    List<CiscoIosNat> nats = c.getCiscoIosNats();
    {
      assertThat(nats.get(0), instanceOf(CiscoIosDynamicNat.class));
      CiscoIosDynamicNat nat = (CiscoIosDynamicNat) nats.get(0);
      assertThat(nat.getAclName(), equalTo("10"));
      assertThat(nat.getAction(), equalTo(RuleAction.SOURCE_INSIDE));
      assertThat(nat.getInterface(), nullValue());
      assertThat(nat.getNatPool(), equalTo("in-src-nat-pool"));
      assertThat(nat.getOverload(), equalTo(true));
      assertThat(nat.getVrf(), nullValue());
    }
    {
      assertThat(nats.get(1), instanceOf(CiscoIosDynamicNat.class));
      CiscoIosDynamicNat nat = (CiscoIosDynamicNat) nats.get(1);
      assertThat(nat.getAclName(), equalTo("13"));
      assertThat(nat.getAction(), equalTo(RuleAction.SOURCE_INSIDE));
      assertThat(nat.getInterface(), equalTo("Ethernet10"));
      assertThat(nat.getNatPool(), nullValue());
      assertFalse(nat.getOverload());
      assertThat(nat.getVrf(), nullValue());
    }
    {
      assertThat(nats.get(2), instanceOf(CiscoIosDynamicNat.class));
      CiscoIosDynamicNat nat = (CiscoIosDynamicNat) nats.get(2);
      assertThat(nat.getAclName(), equalTo("11"));
      assertThat(nat.getAction(), equalTo(RuleAction.DESTINATION_INSIDE));
      assertThat(nat.getInterface(), nullValue());
      assertThat(nat.getNatPool(), equalTo("in-dst-nat-pool"));
      assertFalse(nat.getOverload());
      assertThat(nat.getVrf(), nullValue());
    }
    {
      assertThat(nats.get(3), instanceOf(CiscoIosDynamicNat.class));
      CiscoIosDynamicNat nat = (CiscoIosDynamicNat) nats.get(3);
      assertThat(nat.getAclName(), equalTo("22"));
      assertThat(nat.getAction(), equalTo(RuleAction.SOURCE_OUTSIDE));
      assertThat(nat.getInterface(), nullValue());
      assertThat(nat.getNatPool(), equalTo("out-src-nat-pool"));
      assertFalse(nat.getOverload());
      assertThat(nat.getVrf(), nullValue());
    }
    {
      assertThat(nats.get(4), instanceOf(CiscoIosDynamicNat.class));
      CiscoIosDynamicNat nat = (CiscoIosDynamicNat) nats.get(4);
      assertThat(nat.getAclName(), equalTo("12"));
      assertThat(nat.getAction(), equalTo(RuleAction.SOURCE_INSIDE));
      assertThat(nat.getInterface(), nullValue());
      assertThat(nat.getNatPool(), equalTo("vrf-in-src-nat-pool"));
      assertFalse(nat.getOverload());
      assertThat(nat.getVrf(), equalTo("vrf1"));
    }
    {
      assertThat(nats.get(5), instanceOf(CiscoIosDynamicNat.class));
      CiscoIosDynamicNat nat = (CiscoIosDynamicNat) nats.get(5);
      assertThat(nat.getAclName(), equalTo("23"));
      assertThat(nat.getAction(), equalTo(RuleAction.SOURCE_OUTSIDE));
      assertThat(nat.getInterface(), nullValue());
      assertThat(nat.getNatPool(), equalTo("vrf-out-src-nat-pool"));
      assertFalse(nat.getOverload());
      assertThat(nat.getVrf(), equalTo("vrf1"));
    }
  }

  @Test
  void testIosDynamicNatConversion() throws IOException {
    Configuration c = parseConfig("ios-nat-dynamic");
    String insideIntf = "Ethernet1";
    String outsideIntf = "Ethernet2";
    String vrfInsideIntf = "Ethernet3";
    String vrfOutsideIntf = "Ethernet4";
    assertThat(c, hasInterface(insideIntf, notNullValue()));
    assertThat(c, hasInterface(outsideIntf, notNullValue()));
    assertThat(c, hasInterface(vrfInsideIntf, notNullValue()));
    assertThat(c, hasInterface(vrfOutsideIntf, notNullValue()));
    AclLineMatchExpr matchInsideSources =
        or(matchSrcInterface(insideIntf, vrfInsideIntf), OriginatingFromDevice.INSTANCE);

    {
      // NAT in default VRF
      Ip insideSrcPoolFirst = Ip.parse("3.3.3.1");
      Ip insideSrcPoolLast = Ip.parse("3.3.3.254");
      Ip insideDstPoolFirst = Ip.parse("3.3.4.1");
      Ip insideDstPoolLast = Ip.parse("3.3.4.254");
      Ip outsideSrcPoolFirst = Ip.parse("4.4.4.1");
      Ip outsideSrcPoolLast = Ip.parse("4.4.4.254");
      Ip insideSrcIfaceAddr = Ip.parse("1.1.1.1");
      String insideSrcPoolAcl = "10";
      String insideSrcIfaceAcl = "13";
      String insideDstPoolAcl = computeDynamicDestinationNatAclName("11");
      String outsideSrcPoolAcl = "22";

      Interface inside = c.getAllInterfaces().get(insideIntf);
      assertThat(inside.getIncomingTransformation(), nullValue());
      assertThat(inside.getOutgoingTransformation(), nullValue());

      Interface outside = c.getAllInterfaces().get(outsideIntf);

      Transformation inTransformation =
          when(permittedByAcl(outsideSrcPoolAcl))
              .apply(assignSourceIp(outsideSrcPoolFirst, outsideSrcPoolLast))
              .build();

      assertThat(outside.getIncomingTransformation(), equalTo(inTransformation));

      Transformation destTransformation =
          when(and(permittedByAcl(insideDstPoolAcl), matchInsideSources))
              .apply(assignDestinationIp(insideDstPoolFirst, insideDstPoolLast))
              .build();

      Transformation outTransformation =
          when(and(permittedByAcl(insideSrcPoolAcl), matchInsideSources))
              .apply(assignSourceIp(insideSrcPoolFirst, insideSrcPoolLast))
              .setAndThen(destTransformation)
              .setOrElse(
                  when(and(permittedByAcl(insideSrcIfaceAcl), matchInsideSources))
                      .apply(assignSourceIp(insideSrcIfaceAddr, insideSrcIfaceAddr))
                      .setAndThen(destTransformation)
                      .setOrElse(destTransformation)
                      .build())
              .build();

      assertThat(outside.getOutgoingTransformation(), equalTo(outTransformation));
    }
    {
      // NAT in default VRF
      Ip insidePoolFirst = Ip.parse("5.5.5.1");
      Ip insidePoolLast = Ip.parse("5.5.5.254");
      Ip outsidePoolFirst = Ip.parse("6.6.6.1");
      Ip outsidePoolLast = Ip.parse("6.6.6.254");
      String insideAclName = "12";
      String outsideAclName = "23";

      Interface inside = c.getAllInterfaces().get(vrfInsideIntf);
      assertThat(inside.getIncomingTransformation(), nullValue());
      assertThat(inside.getOutgoingTransformation(), nullValue());

      Interface outside = c.getAllInterfaces().get(vrfOutsideIntf);

      Transformation inTransformation =
          when(permittedByAcl(outsideAclName))
              .apply(assignSourceIp(outsidePoolFirst, outsidePoolLast))
              .build();

      assertThat(outside.getIncomingTransformation(), equalTo(inTransformation));

      Transformation outTransformation =
          when(and(permittedByAcl(insideAclName), matchInsideSources))
              .apply(assignSourceIp(insidePoolFirst, insidePoolLast))
              .build();

      assertThat(outside.getOutgoingTransformation(), equalTo(outTransformation));
    }
  }

  @Test
  void testIosDynamicNatRouteMapsExtraction() throws IOException {
    CiscoConfiguration c =
        parseCiscoConfig("ios-nat-dynamic-route-maps", ConfigurationFormat.CISCO_IOS);
    assertThat(c.getCiscoIosNats(), hasSize(6));
    List<CiscoIosNat> nats = c.getCiscoIosNats();
    {
      assertThat(nats.get(0), instanceOf(CiscoIosDynamicNat.class));
      CiscoIosDynamicNat nat = (CiscoIosDynamicNat) nats.get(0);
      assertNull(nat.getAclName());
      assertThat(nat.getRouteMap(), equalTo("10"));
      assertThat(nat.getAction(), equalTo(RuleAction.SOURCE_INSIDE));
      assertThat(nat.getInterface(), nullValue());
      assertThat(nat.getNatPool(), equalTo("in-src-nat-pool"));
      assertThat(nat.getOverload(), equalTo(true));
      assertThat(nat.getVrf(), nullValue());
    }
    {
      assertThat(nats.get(1), instanceOf(CiscoIosDynamicNat.class));
      CiscoIosDynamicNat nat = (CiscoIosDynamicNat) nats.get(1);
      assertNull(nat.getAclName());
      assertThat(nat.getRouteMap(), equalTo("13"));
      assertThat(nat.getAction(), equalTo(RuleAction.SOURCE_INSIDE));
      assertThat(nat.getInterface(), equalTo("Ethernet10"));
      assertThat(nat.getNatPool(), nullValue());
      assertFalse(nat.getOverload());
      assertThat(nat.getVrf(), nullValue());
    }
    // note, the indices skip 2 because there's an inside dest rule that's only present to test how
    // it gets incorporated in the converted transformations
    {
      assertThat(nats.get(3), instanceOf(CiscoIosDynamicNat.class));
      CiscoIosDynamicNat nat = (CiscoIosDynamicNat) nats.get(3);
      assertNull(nat.getAclName());
      assertThat(nat.getRouteMap(), equalTo("22"));
      assertThat(nat.getAction(), equalTo(RuleAction.SOURCE_OUTSIDE));
      assertThat(nat.getInterface(), nullValue());
      assertThat(nat.getNatPool(), equalTo("out-src-nat-pool"));
      assertFalse(nat.getOverload());
      assertThat(nat.getVrf(), nullValue());
    }
    {
      assertThat(nats.get(4), instanceOf(CiscoIosDynamicNat.class));
      CiscoIosDynamicNat nat = (CiscoIosDynamicNat) nats.get(4);
      assertNull(nat.getAclName());
      assertThat(nat.getRouteMap(), equalTo("12"));
      assertThat(nat.getAction(), equalTo(RuleAction.SOURCE_INSIDE));
      assertThat(nat.getInterface(), nullValue());
      assertThat(nat.getNatPool(), equalTo("vrf-in-src-nat-pool"));
      assertFalse(nat.getOverload());
      assertThat(nat.getVrf(), equalTo("vrf1"));
    }
    {
      assertThat(nats.get(5), instanceOf(CiscoIosDynamicNat.class));
      CiscoIosDynamicNat nat = (CiscoIosDynamicNat) nats.get(5);
      assertNull(nat.getAclName());
      assertThat(nat.getRouteMap(), equalTo("23"));
      assertThat(nat.getAction(), equalTo(RuleAction.SOURCE_OUTSIDE));
      assertThat(nat.getInterface(), nullValue());
      assertThat(nat.getNatPool(), equalTo("vrf-out-src-nat-pool"));
      assertFalse(nat.getOverload());
      assertThat(nat.getVrf(), equalTo("vrf1"));
    }
  }

  @Test
  void testIosDynamicNatRouteMapsConversion() throws IOException {
    Configuration c = parseConfig("ios-nat-dynamic-route-maps");
    String insideIntf = "Ethernet1";
    String outsideIntf0 = "Ethernet2/0";
    String outsideIntf1 = "Ethernet2/1";
    String vrfInsideIntf = "Ethernet3";
    String vrfOutsideIntf = "Ethernet4";
    assertThat(c, hasInterface(insideIntf, notNullValue()));
    assertThat(c, hasInterface(outsideIntf0, notNullValue()));
    assertThat(c, hasInterface(outsideIntf1, notNullValue()));
    assertThat(c, hasInterface(vrfInsideIntf, notNullValue()));
    assertThat(c, hasInterface(vrfOutsideIntf, notNullValue()));
    AclLineMatchExpr matchInsideSources =
        or(matchSrcInterface(insideIntf, vrfInsideIntf), OriginatingFromDevice.INSTANCE);

    {
      // NAT in default VRF
      Ip insideSrcPoolFirst = Ip.parse("3.3.3.1");
      Ip insideSrcPoolLast = Ip.parse("3.3.3.254");
      Ip insideDstPoolFirst = Ip.parse("3.3.4.1");
      Ip insideDstPoolLast = Ip.parse("3.3.4.254");
      Ip outsideSrcPoolFirst = Ip.parse("4.4.4.1");
      Ip outsideSrcPoolLast = Ip.parse("4.4.4.254");
      Ip insideSrcIfaceAddr = Ip.parse("1.1.1.1");
      String insideSrcPoolAcl = "10";
      String insideSrcIfaceAcl = "13";
      String insideDstPoolAcl = computeDynamicDestinationNatAclName("11");
      String outsideSrcPoolAcl = "22";

      Interface inside = c.getAllInterfaces().get(insideIntf);
      assertThat(inside.getIncomingTransformation(), nullValue());
      assertThat(inside.getOutgoingTransformation(), nullValue());

      Interface outside0 = c.getAllInterfaces().get(outsideIntf0);
      Interface outside1 = c.getAllInterfaces().get(outsideIntf1);

      Transformation inTransformation =
          when(and(
                  permittedByAcl(outsideSrcPoolAcl),
                  // copied from CiscoIosNatUtil#toExpr, which is not visible from this package
                  new TrueExpr(
                      TraceElement.of(
                          String.format("Matched outside interface %s", outsideIntf0)))))
              .apply(assignSourceIp(outsideSrcPoolFirst, outsideSrcPoolLast))
              .build();

      assertThat(outside0.getIncomingTransformation(), equalTo(inTransformation));

      // The route-map used for the outside source rule specifies "match interface Ethernet2/0",
      // i.e. outside0. Since it will never match traffic forwarded out outside1, that interface
      // should have no incoming transformation.
      assertNull(outside1.getIncomingTransformation());

      Transformation destTransformation =
          when(and(permittedByAcl(insideDstPoolAcl), matchInsideSources))
              .apply(assignDestinationIp(insideDstPoolFirst, insideDstPoolLast))
              .build();

      Transformation outTransformation =
          when(and(permittedByAcl(insideSrcPoolAcl), matchInsideSources))
              .apply(assignSourceIp(insideSrcPoolFirst, insideSrcPoolLast))
              .setAndThen(destTransformation)
              .setOrElse(
                  when(and(permittedByAcl(insideSrcIfaceAcl), matchInsideSources))
                      .apply(assignSourceIp(insideSrcIfaceAddr, insideSrcIfaceAddr))
                      .setAndThen(destTransformation)
                      .setOrElse(destTransformation)
                      .build())
              .build();
      // both interfaces should have the same outgoing transformation since the route-maps used for
      // inside source rules don't specify match interfaces
      assertThat(outside0.getOutgoingTransformation(), equalTo(outTransformation));
      assertThat(outside1.getOutgoingTransformation(), equalTo(outTransformation));
    }
    {
      // NAT in vrf1
      Ip insidePoolFirst = Ip.parse("5.5.5.1");
      Ip insidePoolLast = Ip.parse("5.5.5.254");
      Ip outsidePoolFirst = Ip.parse("6.6.6.1");
      Ip outsidePoolLast = Ip.parse("6.6.6.254");
      String insideAclName = "12";
      String outsideAclName = "23";

      Interface inside = c.getAllInterfaces().get(vrfInsideIntf);
      assertThat(inside.getIncomingTransformation(), nullValue());
      assertThat(inside.getOutgoingTransformation(), nullValue());

      Interface outside = c.getAllInterfaces().get(vrfOutsideIntf);

      Transformation inTransformation =
          when(permittedByAcl(outsideAclName))
              .apply(assignSourceIp(outsidePoolFirst, outsidePoolLast))
              .build();

      assertThat(outside.getIncomingTransformation(), equalTo(inTransformation));

      Transformation outTransformation =
          when(and(permittedByAcl(insideAclName), matchInsideSources))
              .apply(assignSourceIp(insidePoolFirst, insidePoolLast))
              .build();

      assertThat(outside.getOutgoingTransformation(), equalTo(outTransformation));
    }
  }

  @Test
  void testIosStaticNat() throws IOException {
    Configuration c = parseConfig("ios-nat-static");
    String insideIntf = "Ethernet1";
    String outsideIntf = "Ethernet2";
    String vrfInsideIntf = "Ethernet3";
    String vrfOutsideIntf = "Ethernet4";
    assertThat(c, hasInterface(vrfInsideIntf, notNullValue()));
    assertThat(c, hasInterface(insideIntf, notNullValue()));
    assertThat(c, hasInterface(outsideIntf, notNullValue()));
    assertThat(c, hasInterface(vrfOutsideIntf, notNullValue()));
    AclLineMatchExpr matchInsideSources =
        or(matchSrcInterface(insideIntf, vrfInsideIntf), OriginatingFromDevice.INSTANCE);

    {
      // NAT in default VRF
      Prefix nat1Local = Prefix.parse("1.1.1.1/32");
      Prefix nat3Local = Prefix.parse("1.1.3.0/24");
      Prefix nat2Local = Prefix.parse("1.1.2.0/14");
      Prefix nat4Local = Prefix.parse("7.7.7.7/32");
      Prefix nat1Global = Prefix.parse("2.2.2.2/32");
      Prefix nat2Global = Prefix.parse("2.2.2.0/14");
      Prefix nat4Global = Prefix.parse("6.6.6.6/32");
      Prefix nat3Global = Prefix.parse("2.2.3.0/24");
      String nat1Acl = "10"; // ACL referenced by NAT 1's route-map

      Interface inside = c.getAllInterfaces().get(insideIntf);
      assertThat(inside.getIncomingTransformation(), nullValue());
      assertThat(inside.getOutgoingTransformation(), nullValue());

      Interface outside = c.getAllInterfaces().get(outsideIntf);

      Transformation inDestinationTransformation =
          when(and(matchDst(nat1Global), permittedByAcl(nat1Acl)))
              .apply(shiftDestinationIp(nat1Local))
              .setOrElse(
                  when(matchDst(nat3Global))
                      .apply(shiftDestinationIp(nat3Local))
                      .setOrElse(
                          when(matchDst(nat2Global)).apply(shiftDestinationIp(nat2Local)).build())
                      .build())
              .build();

      Transformation inTransformation =
          when(matchSrc(nat4Global))
              .apply(shiftSourceIp(nat4Local))
              .setAndThen(inDestinationTransformation)
              .setOrElse(inDestinationTransformation)
              .build();

      assertThat(outside.getIncomingTransformation(), equalTo(inTransformation));

      Transformation outDestinationTransformation =
          when(and(matchDst(nat4Local), matchInsideSources))
              .apply(shiftDestinationIp(nat4Global))
              .build();

      Transformation outTransformation =
          when(and(matchSrc(nat1Local), permittedByAcl(nat1Acl), matchInsideSources))
              .apply(shiftSourceIp(nat1Global))
              .setAndThen(outDestinationTransformation)
              .setOrElse(
                  when(and(matchSrc(nat3Local), matchInsideSources))
                      .apply(shiftSourceIp(nat3Global))
                      .setAndThen(outDestinationTransformation)
                      .setOrElse(
                          when(and(matchSrc(nat2Local), matchInsideSources))
                              .apply(shiftSourceIp(nat2Global))
                              .setAndThen(outDestinationTransformation)
                              .setOrElse(outDestinationTransformation)
                              .build())
                      .build())
              .build();

      assertThat(outside.getOutgoingTransformation(), equalTo(outTransformation));
    }
    {
      // NAT on vrf1 interfaces
      Prefix insideLocal = Prefix.parse("3.3.3.3/32");
      Prefix insideGlobal = Prefix.parse("4.4.4.4/32");
      Prefix outsideLocal = Prefix.parse("9.9.9.9/32");
      Prefix outsideGlobal = Prefix.parse("8.8.8.8/32");

      Interface inside = c.getAllInterfaces().get(vrfInsideIntf);
      assertThat(inside.getIncomingTransformation(), nullValue());
      assertThat(inside.getOutgoingTransformation(), nullValue());

      Interface outside = c.getAllInterfaces().get(vrfOutsideIntf);
      assertThat(outside.getIncomingTransformation(), notNullValue());
      assertThat(outside.getOutgoingTransformation(), notNullValue());

      Transformation inDestinationTransformation =
          when(matchDst(insideGlobal)).apply(shiftDestinationIp(insideLocal)).build();

      Transformation inTransformation =
          when(matchSrc(outsideGlobal))
              .apply(shiftSourceIp(outsideLocal))
              .setAndThen(inDestinationTransformation)
              .setOrElse(inDestinationTransformation)
              .build();

      assertThat(outside.getIncomingTransformation(), equalTo(inTransformation));

      Transformation outDestinationTransformation =
          when(and(matchDst(outsideLocal), matchInsideSources))
              .apply(shiftDestinationIp(outsideGlobal))
              .build();

      Transformation outTransformation =
          when(and(matchSrc(insideLocal), matchInsideSources))
              .apply(shiftSourceIp(insideGlobal))
              .setAndThen(outDestinationTransformation)
              .setOrElse(outDestinationTransformation)
              .build();

      assertThat(outside.getOutgoingTransformation(), equalTo(outTransformation));
    }
  }

  @Test
  void testIosMixedNat() throws IOException {
    Configuration c = parseConfig("ios-nat-mixed");
    String insideIntf = "Ethernet1";
    String outsideIntf = "Ethernet2";
    Prefix staticNatLocal = Prefix.parse("1.1.3.0/24");
    Prefix staticNatGlobal = Prefix.parse("2.2.3.0/24");
    String dynamicNatAcl = "10";
    Ip dynamicNatStart = Ip.parse("3.3.3.1");
    Ip dynamicNatEnd = Ip.parse("3.3.3.254");

    Interface outside = c.getAllInterfaces().get(outsideIntf);
    AclLineMatchExpr matchInsideSources =
        or(matchSrcInterface(insideIntf), OriginatingFromDevice.INSTANCE);

    // Check that the inside-to-outside transformation evaluates the static NAT first
    Transformation outTransformation =
        when(and(matchSrc(staticNatLocal), matchInsideSources))
            .apply(shiftSourceIp(staticNatGlobal))
            .setOrElse(
                when(and(permittedByAcl(dynamicNatAcl), matchInsideSources))
                    .apply(assignSourceIp(dynamicNatStart, dynamicNatEnd))
                    .build())
            .build();
    assertThat(outside.getOutgoingTransformation(), equalTo(outTransformation));
  }

  @Test
  void testIosNatAddRoute() throws IOException {
    String hostname = "ios-nat-add-route";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    batfish.computeDataPlane(batfish.getSnapshot());
    DataPlane dp = batfish.loadDataPlane(batfish.getSnapshot());

    // ip nat outside source static 10.10.10.10 1.1.1.1 add-route
    // ip nat outside source static 2.2.2.2 3.3.3.3 add-route
    Prefix global1 = Prefix.parse("10.10.10.10/32");
    Prefix local1 = Prefix.parse("1.1.1.1/32");
    Prefix global2 = Prefix.parse("2.2.2.2/32");
    Prefix local2 = Prefix.parse("3.3.3.3/32");
    StaticRoute.Builder rb =
        StaticRoute.builder().setAdmin(DEFAULT_STATIC_ROUTE_DISTANCE).setTag(-1L);
    StaticRoute rule1Route = rb.setNetwork(local1).setNextHopIp(global1.getStartIp()).build();
    StaticRoute rule2Route = rb.setNetwork(local2).setNextHopIp(global2.getStartIp()).build();
    Set<StaticRoute> defaultVrfStaticRoutes = c.getDefaultVrf().getStaticRoutes();
    assertThat(defaultVrfStaticRoutes, allOf(hasItem(rule1Route), hasItem(rule2Route)));

    // Rule 1's global IP is routable (via iface Ethernet2), but rule 2's global IP isn't.
    // The RIB should therefore have a route corresponding to rule 1, but none for rule 2.
    Set<AbstractRoute> routes =
        dp.getRibs().get(hostname, Configuration.DEFAULT_VRF_NAME).getRoutes();
    assertThat(routes, allOf(hasItem(rule1Route), not(hasItem(rule2Route))));

    // Should see that add-route has no effect outside the default VRF.
    // ip nat outside source static 11.11.11.11 4.4.4.4 vrf vrf1 add-route
    Set<StaticRoute> vrf1StaticRoutes = c.getVrfs().get("vrf1").getStaticRoutes();
    assertThat(vrf1StaticRoutes, not(hasItem(hasPrefix(Prefix.parse("4.4.4.4/32")))));
  }

  @Test
  void testIosNatStaticAliasArp() throws IOException {
    Configuration c = parseConfig("ios-nat-static-alias");
    IpSpace arpIps = c.getAllInterfaces().get("GigabitEthernet2").getAdditionalArpIps();
    Set<Ip> answered =
        Stream.of(
                "203.0.113.2",
                "198.51.100.3",
                "203.0.113.4",
                "203.0.113.5",
                "203.0.113.6",
                "100.64.0.7",
                "203.0.113.8",
                "203.0.113.16",
                "172.16.0.9",
                "203.0.113.9",
                "192.0.2.10")
            .map(Ip::parse)
            .filter(ip -> arpIps.containsIp(ip, ImmutableMap.of()))
            .collect(ImmutableSet.toImmutableSet());
    assertThat(
        answered,
        containsInAnyOrder(
            Ip.parse("203.0.113.2"), Ip.parse("198.51.100.3"), Ip.parse("203.0.113.4")));
    // Only the NAT outside interface answers.
    assertThat(
        c.getAllInterfaces().get("GigabitEthernet1").getAdditionalArpIps(),
        equalTo(EmptyIpSpace.INSTANCE));
    assertThat(
        c.getAllInterfaces().get("GigabitEthernet3").getAdditionalArpIps(),
        equalTo(EmptyIpSpace.INSTANCE));
  }

  /** Tests for the syntactic variants we parse and that we link references. */
  @Test
  void testIosNatInsideSourceRouteMapReversible() {
    CiscoConfiguration c =
        parseCiscoConfig("ios-nat-route-map-reversible", ConfigurationFormat.CISCO_IOS);
    CiscoIosDynamicNat expected = new CiscoIosDynamicNat();
    expected.setAction(RuleAction.SOURCE_INSIDE);
    expected.setRouteMap("NAT_RM");
    expected.setNatPool("NAT_POOL");
    assertThat(c.getCiscoIosNats(), contains(expected));
  }

  @Test
  void testIosNatParsedVariants() throws IOException {
    String hostname = "ios-nat-parsed-variants";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(ccae, hasNumReferrers(filename, ROUTE_MAP, "ipniss", 4));
    assertThat(ccae, hasNumReferrers(filename, ROUTE_MAP, "ipnisr", 10));
    assertThat(ccae, hasNumReferrers(filename, INTERFACE, "GigabitEthernet0/0", 7));
    assertThat(ccae, hasNumReferrers(filename, ROUTE_MAP, "ipnosr", 4));
    assertThat(ccae, hasNumReferrers(filename, NAT_POOL, "p1", 14));
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_STANDARD, "10", 6));
  }

  @Test
  void testIosBgpShowRunAll() throws IOException {
    Configuration c = parseConfig("ios_bgp_show_run_all");
    assertThat(c.getVrfs(), hasKeys("default", "VRF2", "VRF3", "VRF4"));
    assertThat(c.getDefaultVrf().getBgpProcess(), hasRouterId(Ip.parse("1.1.1.1")));
    assertThat(c.getVrfs().get("VRF2").getBgpProcess(), hasRouterId(Ip.parse("1.1.1.2")));
    assertThat(c.getVrfs().get("VRF3").getBgpProcess(), hasRouterId(Ip.parse("1.1.1.3")));
    assertThat(c.getVrfs().get("VRF4").getBgpProcess(), hasRouterId(Ip.parse("1.1.1.4")));
  }

  @Test
  void testIosInterfaceShowRunAll() throws IOException {
    Configuration c = parseConfig("ios_interface_show_run_all");
    assertThat(
        c.getAllInterfaces(),
        hasKeys(
            "GigabitEthernet0/0/0",
            "Loopback1",
            "Port-channel1",
            "Port-channel1.10",
            "vasileft1",
            "vasiright1"));
    assertThat(
        c, hasInterface("GigabitEthernet0/0/0", hasDescription("GigabitEthernet0/0/0 desc")));
    assertThat(c, hasInterface("Loopback1", hasDescription("Loopback1 desc")));
    assertThat(c, hasInterface("Port-channel1", hasDescription("Port-channel1 desc")));
    assertThat(c, hasInterface("Port-channel1.10", hasDescription("Port-channel1.10 desc")));
    assertThat(c, hasInterface("vasileft1", hasDescription("vasileft1 desc")));
    assertThat(c, hasInterface("vasiright1", hasDescription("vasiright1 desc")));
  }

  @Test
  void testIosVrfdShowRunAll() {
    CiscoConfiguration c = parseCiscoConfig("ios_vrfd_show_run_all", ConfigurationFormat.CISCO_IOS);
    assertThat(c.getVrfs(), hasKeys("default", "VRF2"));
    assertThat(
        c.getVrfs().get("VRF2").getRouteDistinguisher(),
        equalTo(RouteDistinguisher.parse("65000:1")));
  }

  @Test
  void testIosSwitchportMode() throws IOException {
    Configuration c = parseConfig("ios_switchport_mode");

    Interface e0 = c.getAllInterfaces().get("Ethernet0/0");
    Interface e1 = c.getAllInterfaces().get("Ethernet0/1");
    Interface e2 = c.getAllInterfaces().get("Ethernet0/2");
    Interface e3 = c.getAllInterfaces().get("Ethernet0/3");
    Interface e4 = c.getAllInterfaces().get("Ethernet0/4");
    Interface e5 = c.getAllInterfaces().get("Ethernet0/5");
    Interface e6 = c.getAllInterfaces().get("Ethernet0/6");

    assertThat(e0, isSwitchport(false));
    assertThat(e0, hasSwitchPortMode(SwitchportMode.NONE));

    assertThat(e1, isSwitchport(true));
    assertThat(e1, hasSwitchPortMode(SwitchportMode.DYNAMIC_AUTO));

    assertThat(e2, isSwitchport(true));
    assertThat(e2, hasSwitchPortMode(SwitchportMode.ACCESS));

    assertThat(e3, isSwitchport(true));
    assertThat(e3, hasSwitchPortMode(SwitchportMode.TRUNK));
    assertThat(e3, hasSwitchPortEncapsulation(SwitchportEncapsulationType.DOT1Q));

    assertThat(e4, isSwitchport(true));
    assertThat(e4, hasSwitchPortMode(SwitchportMode.TRUNK));
    assertThat(e4, hasSwitchPortEncapsulation(SwitchportEncapsulationType.DOT1Q));
    assertThat(e4.getAllowedVlans(), equalTo(IntegerSpace.of(Range.closed(1, 2))));

    assertThat(e5, isSwitchport(true));
    assertThat(e5, hasSwitchPortMode(SwitchportMode.TRUNK));
    assertThat(e5, hasSwitchPortEncapsulation(SwitchportEncapsulationType.ISL));
    assertThat(e5.getAllowedVlans(), equalTo(IntegerSpace.of(Range.closed(3, 4))));

    assertThat(e6, isSwitchport(true));
    assertThat(e6, hasSwitchPortMode(SwitchportMode.TRUNK));
    assertThat(e6, hasSwitchPortEncapsulation(SwitchportEncapsulationType.NEGOTIATE));
    assertThat(e6.getAllowedVlans(), equalTo(IntegerSpace.of(Range.closed(5, 6))));
  }

  @Test
  void testPortchannelSubinterfaceIsUp() throws IOException {
    Configuration config = parseConfig("ios-portchannel-subinterface");
    double eth1Bandwidth = 1E7;
    assertThat(config, hasInterface("Ethernet1", hasBandwidth(eth1Bandwidth)));
    assertThat(config, hasInterface("Port-channel1", hasBandwidth(eth1Bandwidth)));
    assertThat(
        config,
        hasInterface(
            "Port-channel1.1",
            allOf(
                hasInterfaceType(InterfaceType.AGGREGATE_CHILD),
                isActive(true),
                hasBandwidth(eth1Bandwidth))));
  }

  @Test
  void testIosAdvertiseInactive() throws IOException {
    Configuration config = parseConfig("ios-advertise-inactive");
    assertTrue(
        config
            .getDefaultVrf()
            .getBgpProcess()
            .getActiveNeighbors()
            .get(Ip.parse("1.1.1.1"))
            .getIpv4UnicastAddressFamily()
            .getAddressFamilyCapabilities()
            .getAdvertiseInactive());
  }

  @Test
  void testIosSuppressInactive() throws IOException {
    // "bgp suppress-inactive" disables the default advertise-inactive behavior.
    Configuration config = parseConfig("ios-suppress-inactive");
    assertFalse(
        config
            .getDefaultVrf()
            .getBgpProcess()
            .getActiveNeighbors()
            .get(Ip.parse("1.1.1.1"))
            .getIpv4UnicastAddressFamily()
            .getAddressFamilyCapabilities()
            .getAdvertiseInactive());
  }

  @Test
  void testTunnelTopologyNoReachability() throws IOException {
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(
                    TESTRIGS_PREFIX + "ios-tunnels",
                    ImmutableList.of("n1-no-static-route", "n2-no-static-route"))
                .build(),
            _folder);

    Edge overlayEdge = Edge.of("n1-no-static-route", "Tunnel1", "n2-no-static-route", "Tunnel1");

    // Overlay edge present in initial tunnel topology
    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.loadConfigurations(snapshot);
    assertThat(
        batfish.getTopologyProvider().getInitialTunnelTopology(snapshot).asEdgeSet(),
        containsInAnyOrder(overlayEdge, overlayEdge.reverse()));

    // NO overlay edge in final L3 topology
    batfish.computeDataPlane(snapshot);
    assertThat(batfish.getTopologyProvider().getLayer3Topology(snapshot).getEdges(), empty());
  }

  @Test
  void testTunnelTopologyWithReachability() throws IOException {
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(
                    TESTRIGS_PREFIX + "ios-tunnels",
                    ImmutableList.of("n1-static-route", "n2-static-route"))
                .build(),
            _folder);

    Edge underlayEdge =
        Edge.of(
            "n1-static-route", "TenGigabitEthernet0/1", "n2-static-route", "TenGigabitEthernet0/1");
    Edge overlayEdge = Edge.of("n1-static-route", "Tunnel1", "n2-static-route", "Tunnel1");

    // Overlay edge present in initial tunnel topology
    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    assertThat(
        batfish.getTopologyProvider().getInitialTunnelTopology(snapshot).asEdgeSet(),
        containsInAnyOrder(overlayEdge, overlayEdge.reverse()));

    // overlay edge in final L3 topology as well
    assertThat(
        batfish.getTopologyProvider().getLayer3Topology(snapshot).getEdges(),
        containsInAnyOrder(
            overlayEdge, overlayEdge.reverse(), underlayEdge, underlayEdge.reverse()));
  }

  @Test
  void testRenterBgpStanza() throws IOException {
    Configuration c = parseConfig("ios-bgp-reenter-process");
    assertThat(
        c, hasDefaultVrf(hasBgpProcess(hasActiveNeighbor(Ip.parse("2.2.2.3"), hasRemoteAs(3L)))));
    assertThat(
        c, hasDefaultVrf(hasBgpProcess(hasActiveNeighbor(Ip.parse("2.2.2.4"), hasRemoteAs(4L)))));
  }

  @Test
  void testRouteMapMatchAcl() throws IOException {
    Configuration c = parseConfig("ios-route-map-match-acl");
    Bgpv4Route.Builder builder =
        Bgpv4Route.testBuilder()
            .setOriginatorIp(Ip.parse("1.1.1.1"))
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP);

    Prefix prefix10 = Prefix.parse("10.0.0.0/8");
    Prefix prefix11 = Prefix.parse("11.0.0.0/8");
    Bgpv4Route route10 = builder.setNetwork(prefix10).build();
    Bgpv4Route route11 = builder.setNetwork(prefix11).build();

    assertThat(
        c,
        hasRouteFilterList(
            "ACL_PERMIT", allOf(permits(prefix10), RouteFilterListMatchers.rejects(prefix11))));
    assertThat(
        c,
        hasRouteFilterList(
            "ACL_DENY", allOf(permits(prefix11), RouteFilterListMatchers.rejects(prefix10))));

    assertTrue(
        c.getRoutingPolicies()
            .get("rm_standard_permit_permit")
            .process(route10, Bgpv4Route.testBuilder(), Direction.OUT),
        "Route 10/8 permitted");
    assertFalse(
        c.getRoutingPolicies()
            .get("rm_standard_permit_permit")
            .process(route11, Bgpv4Route.testBuilder(), Direction.OUT),
        "Route 11/8 denied");

    assertFalse(
        c.getRoutingPolicies()
            .get("rm_standard_deny_permit")
            .process(route10, Bgpv4Route.testBuilder(), Direction.OUT),
        "Route 10/8 denied");
    assertFalse(
        c.getRoutingPolicies()
            .get("rm_standard_permit_permit")
            .process(route11, Bgpv4Route.testBuilder(), Direction.OUT),
        "Route 11/8 denied");

    assertFalse(
        c.getRoutingPolicies()
            .get("rm_standard_permit_deny")
            .process(route10, Bgpv4Route.testBuilder(), Direction.OUT),
        "Route 10/8 denied");
    assertFalse(
        c.getRoutingPolicies()
            .get("rm_standard_permit_permit")
            .process(route11, Bgpv4Route.testBuilder(), Direction.OUT),
        "Route 11/8 denied");

    assertFalse(
        c.getRoutingPolicies()
            .get("rm_standard_deny_deny")
            .process(route10, Bgpv4Route.testBuilder(), Direction.OUT),
        "Route 10/8 denied");
    assertFalse(
        c.getRoutingPolicies()
            .get("rm_standard_permit_permit")
            .process(route11, Bgpv4Route.testBuilder(), Direction.OUT),
        "Route 11/8 denied");
  }

  @Test
  void testRouteMapMatchInterface() throws IOException {
    String hostname = "ios-route-map-match-interface";
    Batfish batfish = getBatfishForConfigurationNames(hostname);

    // Ensure warning was filed regarding lack of match interface support
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(
        ccae,
        hasRedFlagWarning(
            hostname,
            containsString(
                "Route-map match interface is not fully supported. Batfish will ignore clauses"
                    + " using match interface for route filtering.")));

    // Ensure the converted route-map ignores the match-interface clause
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    RoutingPolicy rm = c.getRoutingPolicies().get("rm");
    assertThat(
        rm.getStatements(), contains(Statements.ReturnLocalDefaultAction.toStaticStatement()));
  }

  @Test
  void testRouteMapUndefinedAcl() throws IOException {
    Configuration c = parseConfig("ios-route-map-undefined-acl");
    Bgpv4Route.Builder builder =
        Bgpv4Route.testBuilder()
            .setOriginatorIp(Ip.parse("1.1.1.1"))
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP);

    Prefix prefix10 = Prefix.parse("10.0.0.0/8");
    Prefix prefix11 = Prefix.parse("11.0.0.0/8");
    Bgpv4Route route10 = builder.setNetwork(prefix10).build();
    Bgpv4Route route11 = builder.setNetwork(prefix11).build();

    assertTrue(
        c.getRoutingPolicies()
            .get("rm_single_undefined")
            .process(route10, Bgpv4Route.testBuilder(), Direction.OUT),
        "All (single) ACLs are undefined -> the match is ignored");
    assertTrue(
        c.getRoutingPolicies()
            .get("rm_all_undefined")
            .process(route10, Bgpv4Route.testBuilder(), Direction.OUT),
        "All (single) ACLs are undefined -> the match is ignored");

    assertTrue(
        c.getRoutingPolicies()
            .get("rm_mixed_defined_undefined")
            .process(route10, Bgpv4Route.testBuilder(), Direction.OUT),
        "Some undefined, some defined -> only defined matter");

    assertTrue(
        c.getRoutingPolicies()
            .get("rm_multiple_defined")
            .process(route10, Bgpv4Route.testBuilder(), Direction.OUT),
        "Route 10/8 permitted by first defined ACL");
    assertTrue(
        c.getRoutingPolicies()
            .get("rm_multiple_defined")
            .process(route11, Bgpv4Route.testBuilder(), Direction.OUT),
        "Route 11/8 permitted by second defined ACL");
  }

  @Test
  void testSetMetricEigrp() throws IOException {
    Configuration c = parseConfig("ios-route-map-set-metric-eigrp");

    // get the real statements past the traceable wrapper
    List<Statement> statements =
        ((TraceableStatement)
                Iterables.getOnlyElement(
                    c.getRoutingPolicies().get("rm_set_metric").getStatements()))
            .getInnerStatements();
    assertThat(
        statements,
        // Being intentionally lax here because pretty sure conversion is busted.
        // TODO: update when convinced eigrp settings have correct values
        hasItem(instanceOf(SetEigrpMetric.class)));
  }

  @Test
  void testEigrpOverTunnels() throws IOException {
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(
                    TESTRIGS_PREFIX + "ios-tunnels-eigrp",
                    ImmutableList.of("advertiser", "receiver"))
                .build(),
            _folder);

    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    DataPlane dp = batfish.loadDataPlane(snapshot);
    Set<AbstractRoute> routes = dp.getRibs().get("receiver", DEFAULT_VRF_NAME).getRoutes();
    assertThat(routes, hasItem(hasPrefix(Prefix.parse("99.99.99.99/32"))));
  }

  @Test
  void testReenterInterfaceStanza() throws IOException {
    Configuration c = parseConfig("ios-interface-reenter");
    assertThat(c, hasInterface("FastEthernet0/0", hasMtu(2000)));
    assertThat(c, hasInterface("FastEthernet0/0", hasAddress("1.1.1.1/31")));
    assertThat(c, hasInterface("Ethernet0", hasMtu(3000)));
    assertThat(c, hasInterface("Ethernet0", hasAddress("1.1.1.2/31")));
  }

  @Test
  void testInterfaceUnshut() throws IOException {
    Configuration c = parseConfig("ios-interface-unshut");
    assertThat(c, hasInterface("Ethernet0", isActive(true)));
    assertThat(c, hasInterface("Ethernet1", isActive(false)));
  }

  @Test
  void testIosEigrpAclUsedForRouting() throws IOException {
    Configuration c = parseConfig("ios-eigrp-match-acl");
    assertThat(c, hasRouteFilterList("ACL", anything()));
    assertTrue(
        c.getRoutingPolicies()
            .get("REDISTRIBUTE_MAP")
            .process(
                new ConnectedRoute(Prefix.ZERO, "dummy", 0),
                EigrpExternalRoute.testBuilder(),
                org.batfish.datamodel.eigrp.EigrpProcess.builder()
                    .setAsNumber(1)
                    .setMode(EigrpProcessMode.CLASSIC)
                    .setMetricVersion(EigrpMetricVersion.V1)
                    .setRouterId(Ip.ZERO)
                    .build(),
                Direction.OUT));
  }

  @Test
  void testIosSession() throws IOException {
    Configuration c = parseConfig("ios-session");
    Interface inside1 = c.getAllInterfaces().get("Ethernet1/1");
    Interface inside2 = c.getAllInterfaces().get("Ethernet1/2");
    Interface outside1 = c.getAllInterfaces().get("Ethernet1/3");
    Interface outside2 = c.getAllInterfaces().get("Ethernet1/4");
    Interface neitherInsideNorOutside = c.getAllInterfaces().get("Ethernet1/5");
    FirewallSessionInterfaceInfo insideInfo =
        new FirewallSessionInterfaceInfo(
            Action.PRE_NAT_FIB_LOOKUP,
            ImmutableSet.of(inside1.getName(), inside2.getName()),
            ImmutableSet.of(outside1.getName(), outside2.getName()),
            null,
            null);
    FirewallSessionInterfaceInfo outsideInfo =
        new FirewallSessionInterfaceInfo(
            Action.POST_NAT_FIB_LOOKUP,
            ImmutableSet.of(outside1.getName(), outside2.getName()),
            ImmutableSet.of(inside1.getName(), inside2.getName(), SOURCE_ORIGINATING_FROM_DEVICE),
            null,
            null);
    assertThat(inside1.getFirewallSessionInterfaceInfo(), equalTo(insideInfo));
    assertThat(inside2.getFirewallSessionInterfaceInfo(), equalTo(insideInfo));
    assertThat(outside1.getFirewallSessionInterfaceInfo(), equalTo(outsideInfo));
    assertThat(outside2.getFirewallSessionInterfaceInfo(), equalTo(outsideInfo));
    assertNull(neitherInsideNorOutside.getFirewallSessionInterfaceInfo());
  }

  @Test
  void testVasiInterface() throws IOException {
    Configuration c = parseConfig("iosxe-vasi-interface");
    assertThat(c, hasInterface("vasileft1", hasAddress("1.1.1.2/31")));
    assertThat(c, hasInterface("vasiright1", hasAddress("1.1.1.3/31")));
  }

  @Test
  void testBgpRedistributeOspfExtraction() {
    {
      String hostname = "ios-bgp-redistribute-ospf";
      CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);
      BgpRedistributionPolicy redistributionPolicy =
          vc.getDefaultVrf()
              .getBgpProcess()
              .getRedistributionPolicies()
              .get(RoutingProtocolInstance.ospf());
      assertThat(redistributionPolicy.getRouteMap(), nullValue());
      assertThat(redistributionPolicy.getMetric(), nullValue());
      assertThat(
          redistributionPolicy.getSpecialAttributes().get(BgpRedistributionPolicy.OSPF_ROUTE_TYPES),
          nullValue());
    }
    {
      String hostname = "ios-bgp-redistribute-ospf-match-various";
      CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);
      BgpRedistributionPolicy redistributionPolicy =
          vc.getDefaultVrf()
              .getBgpProcess()
              .getRedistributionPolicies()
              .get(RoutingProtocolInstance.ospf());
      assertThat(redistributionPolicy.getRouteMap(), equalTo("ospf2bgp"));
      assertThat(redistributionPolicy.getMetric(), equalTo(10000L));
      assertThat(
          redistributionPolicy.getSpecialAttributes().get(BgpRedistributionPolicy.OSPF_ROUTE_TYPES),
          equalTo(
              new MatchProtocol(
                  RoutingProtocol.OSPF,
                  RoutingProtocol.OSPF_IA,
                  RoutingProtocol.OSPF_E1,
                  RoutingProtocol.OSPF_E2)));
    }
    {
      String hostname = "ios-bgp-redistribute-ospf-match-internal";
      CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);
      BgpRedistributionPolicy redistributionPolicy =
          vc.getDefaultVrf()
              .getBgpProcess()
              .getRedistributionPolicies()
              .get(RoutingProtocolInstance.ospf());
      assertThat(redistributionPolicy.getRouteMap(), nullValue());
      assertThat(redistributionPolicy.getMetric(), nullValue());
      assertThat(
          redistributionPolicy.getSpecialAttributes().get(BgpRedistributionPolicy.OSPF_ROUTE_TYPES),
          equalTo(new MatchProtocol(RoutingProtocol.OSPF, RoutingProtocol.OSPF_IA)));
    }
  }

  @Test
  void testEigrpShutdownExtraction() {
    CiscoConfiguration vc = parseCiscoConfig("ios-eigrp-shutdown", ConfigurationFormat.CISCO_IOS);
    Map<Long, EigrpProcess> procs = vc.getDefaultVrf().getEigrpProcesses();
    assertThat(procs.get(1L).getShutdown(), nullValue());
    assertFalse(procs.get(2L).getShutdown());
    assertTrue(procs.get(3L).getShutdown());
  }

  @Test
  void testEigrpShutdownConversion() throws IOException {
    Configuration c = parseConfig("ios-eigrp-shutdown");
    Map<Long, org.batfish.datamodel.eigrp.EigrpProcess> procs =
        c.getDefaultVrf().getEigrpProcesses();
    assertThat(procs, hasKeys(1L, 2L));
  }

  @Test
  void testEigrpRouterIdExtraction() {
    CiscoConfiguration vc =
        parseCiscoConfig("ios-eigrp-classic-routerid", ConfigurationFormat.CISCO_IOS);
    Map<Long, EigrpProcess> procs = vc.getDefaultVrf().getEigrpProcesses();
    assertThat(procs.get(1L).getRouterId(), equalTo(Ip.parse("1.1.1.1")));
    assertThat(procs.get(2L).getRouterId(), nullValue());
  }

  @Test
  void testIosServicePolicyInner() throws IOException {
    String hostname = "ios-service-policy-inner";
    Batfish batfish = getBatfishForConfigurationNames(hostname);

    String filename = "configs/" + hostname;

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(ccae, hasNumReferrers(filename, POLICY_MAP, "PM", 2));
  }

  @Test
  void testIosVrfLeakingConversion() throws IOException {
    String hostname = "ios-vrf-leaking";
    Configuration c = parseConfig(hostname);
    BgpVrfLeakConfig.Builder builder =
        BgpVrfLeakConfig.builder()
            .setAdmin(
                RoutingProtocol.BGP.getDefaultAdministrativeCost(ConfigurationFormat.CISCO_IOS))
            .setAttachRouteTargets(ExtendedCommunity.target(65003, 11))
            .setWeight(BGP_VRF_LEAK_IGP_WEIGHT);
    Vrf dstVrf = c.getVrfs().get("DST_VRF");
    assertNotNull(dstVrf.getVrfLeakConfig());
    assertThat(
        dstVrf.getVrfLeakConfig().getBgpVrfLeakConfigs(),
        containsInAnyOrder(
            builder
                .setImportFromVrf("SRC_VRF")
                .setImportPolicy(computeVrfImportPolicyName("DST_VRF"))
                .build(),
            builder
                .setImportFromVrf("SRC_VRF_WITH_EXPORT_MAP")
                .setImportPolicy(
                    computeVrfExportImportPolicyName("SRC_VRF_WITH_EXPORT_MAP", "DST_VRF"))
                .build()));
    Vrf notUnderRouterBgp = c.getVrfs().get("NOT_UNDER_ROUTER_BGP");
    assertNotNull(notUnderRouterBgp.getVrfLeakConfig());
    assertThat(
        notUnderRouterBgp.getVrfLeakConfig().getBgpVrfLeakConfigs(),
        containsInAnyOrder(
            builder
                .setImportFromVrf("SRC_VRF")
                .setImportPolicy(computeVrfImportPolicyName("NOT_UNDER_ROUTER_BGP"))
                .build(),
            builder
                .setImportFromVrf("SRC_VRF_WITH_EXPORT_MAP")
                .setImportPolicy(
                    computeVrfExportImportPolicyName(
                        "SRC_VRF_WITH_EXPORT_MAP", "NOT_UNDER_ROUTER_BGP"))
                .build()));
    Vrf dstImpossible = c.getVrfs().get("DST_IMPOSSIBLE");
    assertNotNull(dstImpossible.getVrfLeakConfig());
    assertThat(
        dstImpossible.getVrfLeakConfig().getBgpVrfLeakConfigs(),
        containsInAnyOrder(
            builder
                .setImportFromVrf("SRC_VRF")
                .setImportPolicy(computeVrfImportPolicyName("DST_IMPOSSIBLE"))
                .build(),
            builder
                .setImportFromVrf("SRC_VRF_WITH_EXPORT_MAP")
                .setImportPolicy(
                    computeVrfExportImportPolicyName("SRC_VRF_WITH_EXPORT_MAP", "DST_IMPOSSIBLE"))
                .build()));
  }

  @Test
  void testIosVrfLeakingRoutes() throws IOException {
    String hostname = "ios-vrf-leaking";

    Batfish batfish = getBatfishForConfigurationNames(hostname);

    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    DataPlane dp = batfish.loadDataPlane(snapshot);
    Table<String, String, FinalMainRib> ribs = dp.getRibs();
    Set<AbstractRoute> dstVrfRoutes = ribs.get(hostname, "DST_VRF").getRoutes();
    Set<AbstractRoute> dstVrfNoImportMapRoutes =
        ribs.get(hostname, "DST_VRF_NO_IMPORT_MAP").getRoutes();
    Matcher<AbstractRoute> leakedRouteMatcher1111 =
        isBgpv4RouteThat(
            allOf(
                hasPrefix(Prefix.parse("1.1.1.1/32")),
                hasProtocol(RoutingProtocol.BGP),
                hasNextHop(NextHopVrf.of("SRC_VRF")),
                hasCommunities(ExtendedCommunity.target(65003, 11))));
    Matcher<AbstractRoute> leakedRouteMatcher2220 =
        isBgpv4RouteThat(
            allOf(
                hasPrefix(Prefix.parse("2.2.2.0/24")),
                hasProtocol(RoutingProtocol.BGP),
                hasNextHop(NextHopVrf.of("SRC_VRF")),
                hasCommunities(ExtendedCommunity.target(65003, 11))));
    Matcher<AbstractRoute> leakedRouteMatcher3330 =
        isBgpv4RouteThat(
            allOf(
                hasPrefix(Prefix.parse("3.3.3.0/24")),
                hasProtocol(RoutingProtocol.BGP),
                hasNextHop(NextHopVrf.of("SRC_VRF_WITH_EXPORT_MAP")),
                hasCommunities(ExtendedCommunity.target(65003, 11))));
    assertThat(
        dstVrfRoutes,
        // 1.1.1.1/32 is denied by import map
        // 2.2.2.0/24 is expected to be leaked from SRC_VRF
        // 3.3.3.0/24 is expected to be leaked from SRC_VRF_WITH_EXPORT_MAP
        // 4.4.4.0/24 has its route-target changed by export-map causing it not to be imported
        containsInAnyOrder(leakedRouteMatcher2220, leakedRouteMatcher3330));
    assertThat(
        dstVrfNoImportMapRoutes,
        // 1.1.1.1/32 is expected to be leaked from SRC_VRF
        // 2.2.2.0/24 is expected to be leaked from SRC_VRF
        // 3.3.3.0/24 is expected to be leaked from SRC_VRF_WITH_EXPORT_MAP
        // 4.4.4.0/24 has its route-target changed by export-map causing it not to be imported
        containsInAnyOrder(leakedRouteMatcher1111, leakedRouteMatcher2220, leakedRouteMatcher3330));
    // VRF not defined under router bgp should still have a process, and get both routes
    // (because no import map is defined)
    assertThat(
        batfish
            .loadConfigurations(snapshot)
            .get(hostname)
            .getVrfs()
            .get("NOT_UNDER_ROUTER_BGP")
            .getBgpProcess(),
        notNullValue());
    assertThat(
        ribs.get(hostname, "NOT_UNDER_ROUTER_BGP").getRoutes(),
        containsInAnyOrder(leakedRouteMatcher1111, leakedRouteMatcher2220, leakedRouteMatcher3330));
    assertThat(ribs.get(hostname, "DST_IMPOSSIBLE").getRoutes(), empty());
  }

  @Test
  void testIosVrfLeakingConnectedRoutesAdmin() throws IOException {
    String hostname = "ios-vrf-leaking-connected";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    Table<String, String, FinalMainRib> ribs = batfish.loadDataPlane(snapshot).getRibs();

    // Leaked connected routes keep distance 0, whether or not an import or export map applies.
    Matcher<AbstractRoute> leaked1 =
        allOf(hasPrefix(Prefix.parse("1.1.1.1/32")), hasAdministrativeCost(equalTo(0L)));
    assertThat(
        ribs.get(hostname, "DST_VRF").getRoutes(),
        containsInAnyOrder(
            leaked1,
            allOf(hasPrefix(Prefix.parse("2.2.2.2/32")), hasAdministrativeCost(equalTo(0L))),
            allOf(hasPrefix(Prefix.parse("3.3.3.3/32")), hasAdministrativeCost(equalTo(0L))),
            // Other leaked routes get the eBGP distance.
            allOf(hasPrefix(Prefix.parse("4.4.4.0/24")), hasAdministrativeCost(equalTo(20L)))));
    assertThat(ribs.get(hostname, "DST_VRF_WITH_IMPORT_MAP").getRoutes(), contains(leaked1));
  }

  @Test
  void testNatMalformedNatPool() throws IOException {
    String hostname = "ios-nat-malformed-pool";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ParseVendorConfigurationAnswerElement pvcae =
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot());
    assertThat(
        pvcae, hasParseWarning(filename, containsString("Skipping malformed NAT pool SNOOKER.")));
    assertThat(
        pvcae, hasParseWarning(filename, containsString("Skipping empty NAT pool SNOOKER2.")));
  }

  @Test
  void testIosRouteMapSetExtcommunityRtExtraction() {
    String hostname = "ios-route-map-set-extcommunity-rt";
    CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);
    assertThat(vc.getRouteMaps(), hasKeys("rm1", "rm2"));
    {
      RouteMap rm = vc.getRouteMaps().get("rm1");
      assertThat(rm.getClauses(), aMapWithSize(1));
      RouteMapClause c = Iterables.getOnlyElement(rm.getClauses().values());
      assertThat(c.getSetList(), contains(instanceOf(RouteMapSetExtcommunityRtLine.class)));
      RouteMapSetExtcommunityRtLine line =
          (RouteMapSetExtcommunityRtLine) Iterables.getOnlyElement(c.getSetList());
      assertThat(
          line.getCommunities(),
          contains(
              ExtendedCommunity.target(65000, 1),
              ExtendedCommunity.target(65000, 1048576),
              ExtendedCommunity.target(1048576, 1),
              ExtendedCommunity.target(Ip.parse("10.0.0.1").asLong(), 2),
              ExtendedCommunity.target((12 << 16) | 34, 5)));
    }
    {
      RouteMap rm = vc.getRouteMaps().get("rm2");
      assertThat(rm.getClauses(), aMapWithSize(1));
      RouteMapClause c = Iterables.getOnlyElement(rm.getClauses().values());
      assertThat(c.getSetList(), contains(instanceOf(RouteMapSetExtcommunityRtAdditiveLine.class)));
      RouteMapSetExtcommunityRtAdditiveLine line =
          (RouteMapSetExtcommunityRtAdditiveLine) Iterables.getOnlyElement(c.getSetList());
      assertThat(
          line.getCommunities(),
          contains(
              ExtendedCommunity.target(65000, 1),
              ExtendedCommunity.target(65000, 1048576),
              ExtendedCommunity.target(1048576, 1),
              ExtendedCommunity.target(Ip.parse("10.0.0.1").asLong(), 2),
              ExtendedCommunity.target((12 << 16) | 34, 5)));
    }
  }

  @Test
  void testIosRouteMapSetExtcommunityRtConversion() throws IOException {
    String hostname = "ios-route-map-set-extcommunity-rt";
    Configuration c = parseConfig(hostname);
    Bgpv4Route input =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.ZERO)
            .setProtocol(RoutingProtocol.BGP)
            .setLocalPreference(DEFAULT_LOCAL_PREFERENCE)
            .setCommunities(
                CommunitySet.of(StandardCommunity.of(1L), ExtendedCommunity.target(99, 99)))
            .build();
    {
      String policyName = "rm1";
      assertThat(c.getRoutingPolicies(), hasKey(policyName));
      RoutingPolicy rp = c.getRoutingPolicies().get(policyName);
      Bgpv4Route.Builder output = input.toBuilder();
      boolean result = rp.processBgpRoute(input, output, null, Direction.IN, null);
      assertTrue(result);
      // old target community should be removed, standard community should be retained
      assertThat(
          output,
          hasCommunities(
              StandardCommunity.of(1L),
              ExtendedCommunity.target(65000, 1),
              ExtendedCommunity.target(65000, 1048576),
              ExtendedCommunity.target(1048576, 1),
              ExtendedCommunity.target(Ip.parse("10.0.0.1").asLong(), 2),
              ExtendedCommunity.target((12 << 16) | 34, 5)));
    }
    {
      String policyName = "rm2";
      assertThat(c.getRoutingPolicies(), hasKey(policyName));
      RoutingPolicy rp = c.getRoutingPolicies().get(policyName);
      Bgpv4Route.Builder output = input.toBuilder();
      boolean result = rp.processBgpRoute(input, output, null, Direction.IN, null);
      assertTrue(result);
      // all old communities should still be present
      assertThat(
          output,
          hasCommunities(
              StandardCommunity.of(1L),
              ExtendedCommunity.target(99, 99),
              ExtendedCommunity.target(65000, 1),
              ExtendedCommunity.target(65000, 1048576),
              ExtendedCommunity.target(1048576, 1),
              ExtendedCommunity.target(Ip.parse("10.0.0.1").asLong(), 2),
              ExtendedCommunity.target((12 << 16) | 34, 5)));
    }
  }

  @Test
  void testIosBgpPeerGroupSendCommunityInheritance() throws IOException {
    Configuration c = parseConfig("ios-bgp-peer-group-send-community");
    Map<Ip, BgpActivePeerConfig> peers = c.getDefaultVrf().getBgpProcess().getActiveNeighbors();
    // {standard, extended} per neighbor
    for (Map.Entry<String, boolean[]> e :
        ImmutableMap.of(
                "10.0.0.1", new boolean[] {true, true},
                "10.0.0.2", new boolean[] {false, true},
                "10.0.0.3", new boolean[] {true, false},
                "10.0.0.4", new boolean[] {false, false})
            .entrySet()) {
      AddressFamilyCapabilities caps =
          peers
              .get(Ip.parse(e.getKey()))
              .getIpv4UnicastAddressFamily()
              .getAddressFamilyCapabilities();
      assertThat(caps.getSendCommunity(), equalTo(e.getValue()[0]));
      assertThat(caps.getSendExtendedCommunity(), equalTo(e.getValue()[1]));
    }
  }

  @Test
  void testIosRouteMapMatchExtcommunityExtraction() {
    CiscoConfiguration vc =
        parseCiscoConfig("ios-route-map-match-extcommunity", ConfigurationFormat.CISCO_IOS);
    assertThat(
        vc.getStandardExtcommunityLists(),
        hasKeys("EC_ONE", "EC_BOTH", "EC_DENY", "EC_NAMED", "EC_SOO", "EC_MIXED"));
    StandardExtcommunityListLine one =
        Iterables.getOnlyElement(vc.getStandardExtcommunityLists().get("EC_ONE").getLines());
    assertThat(one.getAction(), equalTo(LineAction.PERMIT));
    assertThat(one.getCommunities(), contains(ExtendedCommunity.target(65001, 11)));
    assertThat(
        Iterables.getOnlyElement(vc.getStandardExtcommunityLists().get("EC_BOTH").getLines())
            .getCommunities(),
        contains(ExtendedCommunity.target(65001, 11), ExtendedCommunity.target(65001, 12)));
    assertThat(
        vc.getStandardExtcommunityLists().get("EC_DENY").getLines().stream()
            .map(StandardExtcommunityListLine::getAction)
            .collect(ImmutableList.toImmutableList()),
        contains(LineAction.DENY, LineAction.PERMIT));
  }

  @Test
  void testIosRouteMapMatchExtcommunityConversion() throws IOException {
    String hostname = "ios-route-map-match-extcommunity";
    Configuration c = parseConfig(hostname);
    Bgpv4Route.Builder base =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.ZERO)
            .setProtocol(RoutingProtocol.BGP)
            .setLocalPreference(DEFAULT_LOCAL_PREFERENCE);
    Bgpv4Route none = base.build();
    Bgpv4Route rt11 =
        base.setCommunities(CommunitySet.of(ExtendedCommunity.target(65001, 11))).build();
    Bgpv4Route rt11And12 =
        base.setCommunities(
                CommunitySet.of(
                    StandardCommunity.of(1L),
                    ExtendedCommunity.target(65001, 11),
                    ExtendedCommunity.target(65001, 12)))
            .build();
    Bgpv4Route rt12 =
        base.setCommunities(CommunitySet.of(ExtendedCommunity.target(65001, 12))).build();
    Bgpv4Route rt13 =
        base.setCommunities(CommunitySet.of(ExtendedCommunity.target(65001, 13))).build();
    Bgpv4Route standard11 =
        base.setCommunities(CommunitySet.of(StandardCommunity.of(65001, 11))).build();

    assertTrue(matches(c, "rm_one", rt11));
    assertTrue(matches(c, "rm_one", rt11And12));
    assertFalse(matches(c, "rm_one", none));
    assertFalse(matches(c, "rm_one", rt12));
    assertFalse(matches(c, "rm_one", standard11));

    assertTrue(matches(c, "rm_both", rt11And12));
    assertFalse(matches(c, "rm_both", rt11));

    assertFalse(matches(c, "rm_deny", rt11));
    assertFalse(matches(c, "rm_deny", rt11And12));
    assertTrue(matches(c, "rm_deny", rt12));

    assertTrue(matches(c, "rm_num", rt13));
    assertFalse(matches(c, "rm_num", rt11));

    assertTrue(matches(c, "rm_multi", rt11));
    assertTrue(matches(c, "rm_multi", rt13));
    assertFalse(matches(c, "rm_multi", rt12));

    assertFalse(matches(c, "rm_exp", rt11));
    assertFalse(matches(c, "rm_undefined", rt11));
  }

  private static boolean matches(Configuration c, String policyName, Bgpv4Route route) {
    return c.getRoutingPolicies()
        .get(policyName)
        .processBgpRoute(route, route.toBuilder(), null, Direction.IN, null);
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
            org.batfish.datamodel.StaticRoute.testBuilder()
                .setNetwork(Prefix.create(Ip.parse("10.10.10.10"), 24))
                .build()));

    // Policy should not accept default routes
    assertFalse(
        r.processReadOnly(
            org.batfish.datamodel.StaticRoute.testBuilder().setNetwork(Prefix.ZERO).build()));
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
    assertThat(routes, not(hasItem(hasPrefix(Prefix.parse("10.103.3.1/32")))));
  }

  @Test
  void testOspfDefaultInterfaceCost() throws IOException {
    Configuration c = parseConfig("ospf_default_interface_cost");
    String ifaceGigEName = "GigabitEthernet1";
    String ifaceVlan1Name = "Vlan1";
    Map<String, org.batfish.datamodel.Interface> ifaces = c.getAllInterfaces();
    assertThat(ifaces.keySet(), containsInAnyOrder(ifaceGigEName, ifaceVlan1Name));
    org.batfish.datamodel.Interface ifaceGigE = ifaces.get(ifaceGigEName);
    org.batfish.datamodel.Interface ifaceVlan1 = ifaces.get(ifaceVlan1Name);

    // Confirm default costs are calculated correctly
    assertThat(ifaceGigE.getOspfCost(), equalTo(1));
    assertThat(ifaceVlan1.getOspfCost(), equalTo(1));
  }

  @Test
  void testAggregateAddressExtraction() {
    String hostname = "ios-aggregate-address";
    CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);
    Map<Prefix, BgpAggregateIpv4Network> aggs =
        vc.getDefaultVrf().getBgpProcess().getAggregateNetworks();
    assertThat(aggs, aMapWithSize(9));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("1.1.0.0/16")),
            equalTo(
                new BgpAggregateIpv4Network(
                    Prefix.parse("1.1.0.0/16"), false, null, null, null, false))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("1.2.0.0/16")),
            equalTo(
                new BgpAggregateIpv4Network(
                    Prefix.parse("1.2.0.0/16"), false, null, null, "atm1", false))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("2.1.0.0/16")),
            equalTo(
                new BgpAggregateIpv4Network(
                    Prefix.parse("2.1.0.0/16"), true, null, null, null, false))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("2.2.0.0/16")),
            equalTo(
                new BgpAggregateIpv4Network(
                    Prefix.parse("2.2.0.0/16"), true, null, "adm", null, false))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("2.3.0.0/16")),
            equalTo(
                new BgpAggregateIpv4Network(
                    Prefix.parse("2.3.0.0/16"), true, null, null, "atm2", false))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("3.1.0.0/16")),
            equalTo(
                new BgpAggregateIpv4Network(
                    Prefix.parse("3.1.0.0/16"), false, null, null, null, true))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("3.2.0.0/16")),
            equalTo(
                new BgpAggregateIpv4Network(
                    Prefix.parse("3.2.0.0/16"), false, "sm1", null, null, false))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("3.3.0.0/16")),
            equalTo(
                new BgpAggregateIpv4Network(
                    Prefix.parse("3.3.0.0/16"), false, "sm2", null, null, true))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("4.0.0.0/16")),
            equalTo(
                new BgpAggregateIpv4Network(
                    Prefix.parse("4.0.0.0/16"),
                    false,
                    "undefined",
                    "undefined",
                    "undefined",
                    false))));
  }

  @Test
  void testAggregateAddressConversion() throws IOException {
    String hostname = "ios-aggregate-address";
    Configuration c = parseConfig(hostname);

    Map<Prefix, BgpAggregate> aggs = c.getDefaultVrf().getBgpProcess().getAggregates();
    assertThat(aggs, aMapWithSize(9));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("1.1.0.0/16")),
            equalTo(BgpAggregate.of(Prefix.parse("1.1.0.0/16"), null, null, null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("1.2.0.0/16")),
            equalTo(BgpAggregate.of(Prefix.parse("1.2.0.0/16"), null, null, "atm1"))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("2.1.0.0/16")),
            equalTo(
                BgpAggregate.of(
                    Prefix.parse("2.1.0.0/16"),
                    null,
                    // TODO: generation policy should incorporate as-set
                    null,
                    null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("2.2.0.0/16")),
            equalTo(
                BgpAggregate.of(
                    Prefix.parse("2.2.0.0/16"),
                    null,
                    // TODO: generation policy should incorporate as-set and advertise-map
                    null,
                    null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("2.3.0.0/16")),
            equalTo(
                BgpAggregate.of(
                    Prefix.parse("2.3.0.0/16"),
                    null,
                    // TODO: generation policy should incorporate as-set
                    null,
                    "atm2"))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("3.1.0.0/16")),
            equalTo(
                BgpAggregate.of(
                    Prefix.parse("3.1.0.0/16"),
                    SUMMARY_ONLY_SUPPRESSION_POLICY_NAME,
                    null,
                    null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("3.2.0.0/16")),
            equalTo(
                BgpAggregate.of(
                    Prefix.parse("3.2.0.0/16"),
                    // TODO: suppression policy should incorporate suppress-map
                    null,
                    null,
                    null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("3.3.0.0/16")),
            equalTo(
                BgpAggregate.of(
                    Prefix.parse("3.3.0.0/16"),
                    // TODO: suppression policy should incorporate suppress-map and ignore
                    //       summary-only.
                    SUMMARY_ONLY_SUPPRESSION_POLICY_NAME,
                    null,
                    null))));
    assertThat(
        aggs,
        hasEntry(
            equalTo(Prefix.parse("4.0.0.0/16")),
            // TODO: verify undefined route-map can be treated as omitted
            equalTo(BgpAggregate.of(Prefix.parse("4.0.0.0/16"), null, null, null))));
  }

  @Test
  void testAggregateAddressReferences() throws IOException {
    String hostname = "ios-aggregate-address";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(
        ccae, hasReferencedStructure(filename, ROUTE_MAP, "atm1", BGP_AGGREGATE_ATTRIBUTE_MAP));
    assertThat(
        ccae, hasReferencedStructure(filename, ROUTE_MAP, "adm", BGP_AGGREGATE_ADVERTISE_MAP));
    assertThat(
        ccae, hasReferencedStructure(filename, ROUTE_MAP, "atm2", BGP_AGGREGATE_ATTRIBUTE_MAP));
    assertThat(
        ccae, hasReferencedStructure(filename, ROUTE_MAP, "sm1", BGP_AGGREGATE_SUPPRESS_MAP));
    assertThat(
        ccae, hasReferencedStructure(filename, ROUTE_MAP, "sm2", BGP_AGGREGATE_SUPPRESS_MAP));
  }

  @Test
  void testBgpAggregateWithLocalSuppressedRoutes() throws IOException {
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
            .setOriginMechanism(REDISTRIBUTE)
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
            .setOriginMechanism(GENERATED)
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
                .setConfigurationFiles(TESTRIGS_PREFIX + snapshotName, ImmutableList.of(c1, c2, c3))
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
              .setOriginMechanism(GENERATED)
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
  void testTrackIpSlaExtraction() {
    String hostname = "ios-track-ip-sla";
    CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);

    // track ip sla
    assertThat(vc.getTracks(), hasKeys(1, 2, 3, 4));
    {
      TrackIpSla track = (TrackIpSla) vc.getTracks().get(1);
      assertTrue(track.getReachability());
    }
    {
      TrackIpSla track = (TrackIpSla) vc.getTracks().get(2);
      assertFalse(track.getReachability());
    }
    {
      TrackIpSla track = (TrackIpSla) vc.getTracks().get(3);
      assertFalse(track.getReachability());
    }
    {
      TrackIpSla track = (TrackIpSla) vc.getTracks().get(4);
      assertTrue(track.getReachability());
    }

    // ip sla <entry>
    assertThat(vc.getIpSlas(), hasKeys(1, 2, 3, 10, 11, 12, 13, 14, 15, 16));
    {
      IpSla sla = vc.getIpSlas().get(1);
      assertTrue(sla.getLivesForever());
      assertTrue(sla.getStartsEventually());
      assertThat(sla, instanceOf(IcmpEchoSla.class));
      IcmpEchoSla ieSla = (IcmpEchoSla) sla;
      assertThat(ieSla.getDestinationIp(), equalTo(Ip.parse("10.0.0.2")));
      assertThat(ieSla.getSourceInterface(), equalTo("Loopback0"));
      assertThat(ieSla.getSourceIp(), nullValue());
      assertThat(ieSla.getVrf(), equalTo("v1"));
    }
    {
      IpSla sla = vc.getIpSlas().get(2);
      assertTrue(sla.getLivesForever());
      assertTrue(sla.getStartsEventually());
      assertThat(sla, instanceOf(IcmpEchoSla.class));
      IcmpEchoSla ieSla = (IcmpEchoSla) sla;
      assertThat(ieSla.getDestinationIp(), equalTo(Ip.parse("10.0.0.2")));
      assertThat(ieSla.getSourceInterface(), nullValue());
      assertThat(ieSla.getSourceIp(), equalTo(Ip.parse("10.5.5.5")));
      assertThat(ieSla.getVrf(), nullValue());
    }
    {
      IpSla sla = vc.getIpSlas().get(3);
      assertTrue(sla.getLivesForever());
      assertTrue(sla.getStartsEventually());
      assertThat(sla, instanceOf(IcmpEchoSla.class));
      IcmpEchoSla ieSla = (IcmpEchoSla) sla;
      assertThat(ieSla.getDestinationIp(), equalTo(Ip.parse("10.0.0.2")));
      assertThat(ieSla.getSourceInterface(), equalTo("Loopback1"));
      assertThat(ieSla.getSourceIp(), nullValue());
      assertThat(ieSla.getVrf(), nullValue());
    }
    {
      IpSla sla = vc.getIpSlas().get(10);
      assertTrue(sla.getLivesForever());
      assertFalse(sla.getStartsEventually());
    }
    {
      IpSla sla = vc.getIpSlas().get(11);
      assertTrue(sla.getLivesForever());
      assertTrue(sla.getStartsEventually());
    }
    {
      IpSla sla = vc.getIpSlas().get(12);
      assertFalse(sla.getLivesForever());
      assertTrue(sla.getStartsEventually());
    }
    {
      IpSla sla = vc.getIpSlas().get(13);
      assertFalse(sla.getLivesForever());
      assertTrue(sla.getStartsEventually());
    }
    {
      IpSla sla = vc.getIpSlas().get(14);
      assertFalse(sla.getLivesForever());
      assertTrue(sla.getStartsEventually());
    }
    {
      IpSla sla = vc.getIpSlas().get(15);
      assertFalse(sla.getLivesForever());
      assertTrue(sla.getStartsEventually());
    }
    {
      IpSla sla = vc.getIpSlas().get(16);
      assertFalse(sla.getLivesForever());
      assertFalse(sla.getStartsEventually());
    }
  }

  @Test
  void testIpSlaConversion() throws IOException {
    String hostname = "ios-track-ip-sla";
    Configuration c = parseConfig(hostname);

    assertThat(
        c.getTrackingGroups(),
        hasKeys(
            "1",
            "2",
            "3",
            "4",
            "ip sla 1 reachability",
            "ip sla 1 state",
            "ip sla 1",
            "ip sla 2",
            "ip sla 3",
            "ip sla 10",
            "ip sla 11",
            "ip sla 12",
            "ip sla 13",
            "ip sla 14",
            "ip sla 15",
            "ip sla 16"));

    // tracking groups for track ip sla
    assertThat(c.getTrackingGroups().get("1"), equalTo(reference("ip sla 1 reachability")));
    assertThat(c.getTrackingGroups().get("2"), equalTo(reference("ip sla 1 state")));
    assertThat(c.getTrackingGroups().get("3"), equalTo(reference("ip sla 1 state")));
    assertThat(
        c.getTrackingGroups().get("4"), equalTo(alwaysFalse())); // because ip sla 999 is undefined

    // generated tracks for reachability/state
    // TODO: incorporate default-state
    assertThat(c.getTrackingGroups().get("ip sla 1 reachability"), equalTo(reference("ip sla 1")));
    // TODO: incorporate default-state, semantic difference from reachability
    assertThat(c.getTrackingGroups().get("ip sla 1 state"), equalTo(reference("ip sla 1")));

    // tracking groups for ip sla
    assertThat(
        c.getTrackingGroups().get("ip sla 1"),
        equalTo(reachability(Ip.parse("10.0.0.2"), "v1", Ip.parse("10.100.0.1"))));
    assertThat(
        c.getTrackingGroups().get("ip sla 2"),
        equalTo(reachability(Ip.parse("10.0.0.2"), DEFAULT_VRF_NAME, Ip.parse("10.5.5.5"))));
    assertThat(
        c.getTrackingGroups().get("ip sla 3"),
        equalTo(alwaysFalse())); // because source-interface does not exist
    assertThat(
        c.getTrackingGroups().get("ip sla 10"),
        equalTo(alwaysFalse())); // because start-time pending
    assertThat(
        c.getTrackingGroups().get("ip sla 11"),
        equalTo(reachability(Ip.parse("10.0.0.2"), DEFAULT_VRF_NAME)));
    assertThat(c.getTrackingGroups().get("ip sla 12"), equalTo(alwaysFalse())); // because no life
    assertThat(c.getTrackingGroups().get("ip sla 13"), equalTo(alwaysFalse())); // because no life
    assertThat(c.getTrackingGroups().get("ip sla 14"), equalTo(alwaysFalse())); // because no life
    assertThat(
        c.getTrackingGroups().get("ip sla 15"), equalTo(alwaysFalse())); // because limited life
    assertThat(
        c.getTrackingGroups().get("ip sla 16"), equalTo(alwaysFalse())); // because not scheduled

    // static routes with tracks
    assertThat(
        Iterables.getOnlyElement(c.getVrfs().get("v1").getStaticRoutes()).getTrack(), equalTo("1"));
    assertThat(
        // null because track does not exist
        Iterables.getOnlyElement(c.getDefaultVrf().getStaticRoutes()).getTrack(), nullValue());
  }

  @Test
  void testIosStaticRoutePermanent() {
    CiscoConfiguration vc =
        parseCiscoConfig("ios-static-route-permanent", ConfigurationFormat.CISCO_IOS);
    Map<Prefix, org.batfish.representation.cisco.StaticRoute> routes =
        vc.getDefaultVrf().getStaticRoutes().stream()
            .collect(
                ImmutableMap.toImmutableMap(
                    org.batfish.representation.cisco.StaticRoute::getPrefix, Function.identity()));
    Ip nextHop = Ip.parse("10.0.0.2");

    assertThat(
        routes.keySet(),
        containsInAnyOrder(
            Prefix.parse("10.0.1.0/24"),
            Prefix.parse("10.0.2.0/24"),
            Prefix.parse("10.0.3.0/24"),
            Prefix.parse("10.0.4.0/24")));
    assertTrue(
        routes.values().stream()
            .allMatch(org.batfish.representation.cisco.StaticRoute::getPermanent));

    org.batfish.representation.cisco.StaticRoute viaIp = routes.get(Prefix.parse("10.0.1.0/24"));
    assertThat(viaIp.getNextHopIp(), equalTo(nextHop));
    assertThat(viaIp.getNextHopInterface(), nullValue());

    org.batfish.representation.cisco.StaticRoute viaInterface =
        routes.get(Prefix.parse("10.0.2.0/24"));
    assertThat(viaInterface.getNextHopIp(), nullValue());
    assertThat(viaInterface.getNextHopInterface(), equalTo("GigabitEthernet1"));

    org.batfish.representation.cisco.StaticRoute viaBoth = routes.get(Prefix.parse("10.0.3.0/24"));
    assertThat(viaBoth.getNextHopIp(), equalTo(nextHop));
    assertThat(viaBoth.getNextHopInterface(), equalTo("GigabitEthernet1"));
    assertThat(viaBoth.getDistance(), equalTo(200));
    assertThat(viaBoth.getTag(), equalTo(5L));

    org.batfish.representation.cisco.StaticRoute named = routes.get(Prefix.parse("10.0.4.0/24"));
    assertThat(named.getNextHopIp(), equalTo(nextHop));
    assertThat(named.getNextHopInterface(), nullValue());
  }

  @Test
  void testIosStaticRoutePermanentWarning() throws IOException {
    String hostname = "ios-static-route-permanent";
    Batfish batfish = getBatfishForConfigurationNames(hostname);

    assertThat(
        batfish
            .loadParseVendorConfigurationAnswerElement(batfish.getSnapshot())
            .getWarnings()
            .get("configs/" + hostname)
            .getParseWarnings(),
        contains(Collections.nCopies(4, hasComment(containsString("permanent is not supported")))));
  }

  @Test
  void testRouteMapSetAsPathReplace() throws IOException {
    Configuration c = parseConfig("route-map-set-as-path-replace");
    long localAs = 100;
    BgpSessionProperties ebgpSession =
        BgpSessionProperties.builder()
            .setSessionType(SessionType.EBGP_SINGLEHOP)
            .setLocalAs(localAs)
            .setRemoteAs(12345L)
            .setLocalIp(Ip.ZERO)
            .setRemoteIp(Ip.ZERO)
            .build();
    Bgpv4Route inputRoute =
        Bgpv4Route.builder()
            .setAsPath(AsPath.ofSingletonAsSets(1L, 2L, 3L, 4L))
            .setOriginatorIp(Ip.ZERO)
            .setOriginMechanism(LEARNED)
            .setOriginType(OriginType.IGP)
            .setNetwork(Prefix.ZERO)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHop(NextHopDiscard.instance())
            .setReceivedFrom(ReceivedFromIp.of(Ip.parse("192.0.2.1")))
            .build();
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("replace-any");
      Bgpv4Route.Builder outputRoute = inputRoute.toBuilder();
      rp.processBgpRoute(inputRoute, outputRoute, ebgpSession, Direction.IN, null);
      assertThat(
          outputRoute.getAsPath(), equalTo(AsPath.ofSingletonAsSets(100L, 100L, 100L, 100L)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("replace-seq");
      Bgpv4Route.Builder outputRoute = inputRoute.toBuilder();
      rp.processBgpRoute(inputRoute, outputRoute, ebgpSession, Direction.IN, null);
      assertThat(outputRoute.getAsPath(), equalTo(AsPath.ofSingletonAsSets(1L, 100L, 100L, 4L)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("prepend-and-replace-seq");
      Bgpv4Route.Builder outputRoute =
          inputRoute.toBuilder().setAsPath(AsPath.ofSingletonAsSets(5L, 1L));
      rp.processBgpRoute(inputRoute, outputRoute, ebgpSession, Direction.IN, null);
      // the prepended as should not be replaced
      assertThat(outputRoute.getAsPath(), equalTo(AsPath.ofSingletonAsSets(1L, 5L, 100L)));
    }
    {
      BgpSessionProperties ibgpSession =
          BgpSessionProperties.builder()
              .setSessionType(SessionType.IBGP)
              .setLocalAs(localAs)
              .setRemoteAs(localAs)
              .setLocalIp(Ip.ZERO)
              .setRemoteIp(Ip.ZERO)
              .build();
      RoutingPolicy rp = c.getRoutingPolicies().get("replace-any");
      Bgpv4Route.Builder outputRoute = inputRoute.toBuilder();
      rp.processBgpRoute(inputRoute, outputRoute, ibgpSession, Direction.IN, null);
      // do nothing for iBGP sessions
      assertThat(outputRoute.getAsPath(), equalTo(inputRoute.getAsPath()));
    }
  }

  @Test
  void testCryptoVrfExtraction() {
    // GH 8104
    CiscoConfiguration vc = parseCiscoConfig("crypto-vrf", ConfigurationFormat.CISCO_IOS);

    // keyring
    assertThat(vc.getKeyrings(), hasKeys("Keyring-Sales"));
    assertThat(vc.getKeyrings().get("Keyring-Sales").getVrf(), equalTo("Internet"));

    // isakmp profile
    assertThat(vc.getIsakmpProfiles(), hasKeys("IKE-Sales"));
    assertThat(vc.getIsakmpProfiles().get("IKE-Sales").getVrf(), equalTo("Sales"));
  }

  @Test
  void testBgpPeerSessionInheritance() throws IOException {
    String hostname = "ios-bgp-peer-session-inheritance";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // check direct inheritance and indirect inheritance
    BgpActivePeerConfig neighbor =
        c.getDefaultVrf().getBgpProcess().getActiveNeighbors().get(Ip.parse("10.10.10.2"));
    assertThat(neighbor.getDescription(), equalTo("direct-parent"));
    assertThat(neighbor.getClusterId(), equalTo(23L));

    assertThat(
        ccae,
        hasReferencedStructure(
            filename, BGP_TEMPLATE_PEER_SESSION, "DIRECT-PARENT", BGP_INHERITED_SESSION));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename, BGP_TEMPLATE_PEER_SESSION, "INDIRECT-PARENT", BGP_INHERITED_SESSION));
  }

  @Test
  void testDownSwitchVirtualInterface() throws IOException {
    String hostname = "ios_svi";

    CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);
    vc.toVendorIndependentConfigurations();

    assertThat(vc.getInterfaces().get("GigabitEthernet0/0").getActive(), equalTo(false));
    assertThat(vc.getInterfaces().get("GigabitEthernet0/1").getActive(), equalTo(false));
    assertThat(vc.getInterfaces().get("Vlan100").getActive(), equalTo(true));
    assertThat(vc.getInterfaces().get("Vlan3000").getActive(), equalTo(true));

    // Task17 Test
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);

    assertThat(c.getAllInterfaces().get("GigabitEthernet0/0").getActive(), equalTo(false));
    assertThat(c.getAllInterfaces().get("GigabitEthernet0/1").getActive(), equalTo(false));
    assertThat(c.getAllInterfaces().get("Vlan100").getActive(), equalTo(false));
    assertThat(c.getAllInterfaces().get("Vlan3000").getActive(), equalTo(false));
  }

  @Test
  void testIosInterfaceCts() {
    parseCiscoConfig("ios-interface-cts", ConfigurationFormat.CISCO_IOS);
  }

  @Test
  void testIosDeviceTrackingExtraction() {
    String hostname = "ios-device-tracking";
    CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);

    // Verify policies are extracted
    assertThat(
        vc.getDeviceTrackingPolicies(),
        hasKeys("BASIC_POLICY", "SECURE_POLICY", "LIMIT_POLICY", "GLBP_POLICY"));

    // BASIC_POLICY: no protocol udp, tracking enable
    {
      DeviceTrackingPolicy policy = vc.getDeviceTrackingPolicies().get("BASIC_POLICY");
      assertThat(policy.getProtocolUdp(), equalTo(false));
      assertThat(policy.getTrackingEnabled(), equalTo(true));
      assertThat(policy.getSecurityLevel(), nullValue());
      assertThat(policy.getIpv6PerMacLimit(), nullValue());
    }

    // SECURE_POLICY: security-level inspect, no protocol udp, tracking enable
    {
      DeviceTrackingPolicy policy = vc.getDeviceTrackingPolicies().get("SECURE_POLICY");
      assertThat(policy.getSecurityLevel(), equalTo(DeviceTrackingSecurityLevel.INSPECT));
      assertThat(policy.getProtocolUdp(), equalTo(false));
      assertThat(policy.getTrackingEnabled(), equalTo(true));
      assertThat(policy.getIpv6PerMacLimit(), nullValue());
    }

    // LIMIT_POLICY: limit address-count ipv6-per-mac 10, no protocol udp
    {
      DeviceTrackingPolicy policy = vc.getDeviceTrackingPolicies().get("LIMIT_POLICY");
      assertThat(policy.getIpv6PerMacLimit(), equalTo(10));
      assertThat(policy.getProtocolUdp(), equalTo(false));
      assertThat(policy.getSecurityLevel(), nullValue());
      assertThat(policy.getTrackingEnabled(), nullValue());
    }

    // GLBP_POLICY: security-level glbp
    {
      DeviceTrackingPolicy policy = vc.getDeviceTrackingPolicies().get("GLBP_POLICY");
      assertThat(policy.getSecurityLevel(), equalTo(DeviceTrackingSecurityLevel.GLBP));
      assertThat(policy.getProtocolUdp(), nullValue());
      assertThat(policy.getTrackingEnabled(), nullValue());
      assertThat(policy.getIpv6PerMacLimit(), nullValue());
    }
  }

  @Test
  void testIosDeviceTracking() throws IOException {
    String hostname = "ios-device-tracking";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // Verify policy definitions are tracked
    assertThat(ccae, hasDefinedStructure(filename, DEVICE_TRACKING_POLICY, "BASIC_POLICY"));
    assertThat(ccae, hasDefinedStructure(filename, DEVICE_TRACKING_POLICY, "SECURE_POLICY"));
    assertThat(ccae, hasDefinedStructure(filename, DEVICE_TRACKING_POLICY, "LIMIT_POLICY"));
    assertThat(ccae, hasDefinedStructure(filename, DEVICE_TRACKING_POLICY, "GLBP_POLICY"));

    // Verify references are tracked
    assertThat(ccae, hasNumReferrers(filename, DEVICE_TRACKING_POLICY, "BASIC_POLICY", 1));
    assertThat(ccae, hasNumReferrers(filename, DEVICE_TRACKING_POLICY, "SECURE_POLICY", 1));
    assertThat(ccae, hasNumReferrers(filename, DEVICE_TRACKING_POLICY, "LIMIT_POLICY", 1));

    // Verify undefined references are detected
    assertThat(ccae, hasUndefinedReference(filename, DEVICE_TRACKING_POLICY, "UNDEFINED_POLICY"));
    assertThat(
        ccae, hasUndefinedReference(filename, DEVICE_TRACKING_POLICY, "UNDEFINED_VLAN_POLICY"));

    // Verify GLBP_POLICY is defined but not used
    assertThat(ccae, hasNumReferrers(filename, DEVICE_TRACKING_POLICY, "GLBP_POLICY", 0));
  }

  @Test
  void testIosPredefinedAcl() throws IOException {
    String hostname = "ios-predefined-acl";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    for (String name :
        ImmutableList.of(
            "CISCO-CWA-URL-REDIRECT-ACL",
            "IP-Adm-V4-Int-ACL-global",
            "implicit_deny",
            "implicit_permit",
            "meraki-fqdn-dns",
            "preauth_ipv4_acl",
            "preauth_v4",
            "sl_def_acl",
            "system-cpp-all-routers-on-subnet",
            "system-cpp-all-systems-on-subnet",
            "system-cpp-dhcp-cs",
            "system-cpp-dhcp-sc",
            "system-cpp-dhcp-ss",
            "system-cpp-igmp",
            "system-cpp-ip-mcast-linklocal",
            "system-cpp-ospf",
            "system-cpp-pim",
            "system-cpp-ripv2")) {
      assertThat(ccae, hasDefinedStructure(filename, IPV4_ACCESS_LIST_EXTENDED, name));
      assertThat(ccae, not(hasUndefinedReference(filename, ACCESS_LIST, name)));
    }
    for (String name :
        ImmutableList.of(
            "implicit_deny_v6", "implicit_permit_v6", "preauth_ipv6_acl", "preauth_v6")) {
      assertThat(ccae, hasDefinedStructure(filename, IPV6_ACCESS_LIST_EXTENDED, name));
      assertThat(ccae, not(hasUndefinedReference(filename, ACCESS_LIST, name)));
    }
    for (String name :
        ImmutableList.of(
            "system-cpp-bpdu-range",
            "system-cpp-cdp",
            "system-cpp-cgmp",
            "system-cpp-dot1x",
            "system-cpp-garp-range",
            "system-cpp-sstp")) {
      assertThat(ccae, hasDefinedStructure(filename, MAC_ACCESS_LIST, name));
      assertThat(ccae, not(hasUndefinedReference(filename, ACCESS_LIST, name)));
    }
    // Interface, route-map, and class-map references.
    assertThat(ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_EXTENDED, "meraki-fqdn-dns", 3));
    assertThat(ccae, not(hasUndefinedReference(filename, IPV4_ACCESS_LIST, "meraki-fqdn-dns")));
    assertThat(ccae, not(hasUndefinedReference(filename, IP_ACCESS_LIST, "meraki-fqdn-dns")));
    assertThat(ccae, hasUndefinedReference(filename, IPV4_ACCESS_LIST, "NO_SUCH_ACL"));
    // The list is empty on the device, so it must not become a filter that denies all traffic.
    assertThat(
        batfish.loadConfigurations(batfish.getSnapshot()).get(hostname).getIpAccessLists(),
        not(hasKey("meraki-fqdn-dns")));
  }

  @Test
  void testIosPredefinedAclConfigured() throws IOException {
    String hostname = "ios-predefined-acl-configured";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(
        ccae,
        hasDefinedStructureWithDefinitionLines(
            filename, IPV4_ACCESS_LIST_EXTENDED, "meraki-fqdn-dns", contains(4, 5)));
  }

  @Test
  void testIosInterfaceTemplate() throws IOException {
    String hostname = "ios-interface-template";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    org.batfish.datamodel.Interface inherits = c.getAllInterfaces().get("GigabitEthernet1");
    assertThat(inherits.getVrfName(), equalTo("BLUE"));
    assertThat(inherits.getDescription(), equalTo("from TPL-BLUE"));

    // The interface's own lines take precedence over the template's.
    org.batfish.datamodel.Interface overrides = c.getAllInterfaces().get("GigabitEthernet2");
    assertThat(overrides.getVrfName(), equalTo("RED"));
    assertThat(overrides.getDescription(), equalTo("own description"));

    assertThat(c.getAllInterfaces().get("GigabitEthernet3").getVrfName(), equalTo("LATER"));
    assertThat(c.getVrfs(), hasKey("LATER"));
    assertThat(
        c.getAllInterfaces().get("GigabitEthernet4").getVrfName(),
        equalTo(Configuration.DEFAULT_VRF_NAME));

    assertThat(ccae, hasNumReferrers(filename, INTERFACE_TEMPLATE, "TPL-BLUE", 2));
    assertThat(ccae, hasNumReferrers(filename, INTERFACE_TEMPLATE, "TPL-LATER", 1));
    assertThat(ccae, hasNumReferrers(filename, INTERFACE_TEMPLATE, "TPL-UNUSED", 0));
    assertThat(ccae, hasUndefinedReference(filename, INTERFACE_TEMPLATE, "TPL-MISSING"));

    org.batfish.datamodel.Interface access = c.getAllInterfaces().get("GigabitEthernet5");
    assertThat(access.getSwitchportMode(), equalTo(SwitchportMode.ACCESS));
    assertThat(access.getAccessVlan(), equalTo(10));
    assertTrue(access.getSpanningTreePortfast());
    assertThat(access.getIncomingFilter().getName(), equalTo("ACL-IN"));
    assertThat(c.getAllInterfaces().get("GigabitEthernet6").getAccessVlan(), equalTo(11));
    org.batfish.datamodel.Interface trunk = c.getAllInterfaces().get("GigabitEthernet7");
    assertThat(trunk.getSwitchportMode(), equalTo(SwitchportMode.TRUNK));
    assertThat(trunk.getAllowedVlans(), equalTo(IntegerSpace.builder().including(30, 40).build()));
    assertThat(trunk.getNativeVlan(), equalTo(30));
    // "spanning-tree portfast disable" overrides the global default.
    assertFalse(trunk.getSpanningTreePortfast());
    // The interface's "add" extends the template's list.
    assertThat(
        c.getAllInterfaces().get("GigabitEthernet8").getAllowedVlans(),
        equalTo(IntegerSpace.builder().including(30, 40, 50).build()));
    assertTrue(c.getAllInterfaces().get("GigabitEthernet9").getSwitchport());
    assertFalse(c.getAllInterfaces().get("GigabitEthernet10").getSwitchport());
    assertTrue(c.getAllInterfaces().get("GigabitEthernet11").getSwitchport());

    assertThat(ccae, not(hasUndefinedReference(filename, POLICY_MAP, "POLICY")));
    assertThat(ccae, hasUndefinedReference(filename, POLICY_MAP, "NO-SUCH-POLICY"));
    // A template's references count even if no interface sources it.
    assertThat(
        ccae, hasNumReferrers(filename, IPV4_ACCESS_LIST_EXTENDED, "ACL-UNUSED-TEMPLATE", 1));
    // Every line of every template is recognized.
    assertThat(
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot()).getWarnings(),
        not(hasKey(filename)));

    // The global commands that follow a template are still global.
    CiscoConfiguration vc = parseCiscoConfig(hostname, ConfigurationFormat.CISCO_IOS);
    assertTrue(vc.getSpanningTreePortfastDefault());
  }
}
