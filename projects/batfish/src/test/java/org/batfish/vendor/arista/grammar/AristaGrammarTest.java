package org.batfish.vendor.arista.grammar;

import static com.google.common.collect.Iterables.getOnlyElement;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.batfish.common.matchers.ParseWarningMatchers.hasComment;
import static org.batfish.common.matchers.ParseWarningMatchers.hasText;
import static org.batfish.common.matchers.ParseWarningMatchers.isTodo;
import static org.batfish.common.util.Resources.readResource;
import static org.batfish.datamodel.BgpRoute.DEFAULT_LOCAL_PREFERENCE;
import static org.batfish.datamodel.ConfigurationFormat.ARISTA;
import static org.batfish.datamodel.Names.bgpNeighborStructureName;
import static org.batfish.datamodel.Names.generatedBgpPeerEvpnExportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpPeerExportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpRedistributionPolicyName;
import static org.batfish.datamodel.Names.generatedEvpnToBgpv4VrfLeakPolicyName;
import static org.batfish.datamodel.Names.generatedOspfExportPolicyName;
import static org.batfish.datamodel.acl.AclLineMatchExprs.and;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchDst;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchSrc;
import static org.batfish.datamodel.acl.AclLineMatchExprs.permittedByAcl;
import static org.batfish.datamodel.bgp.AllowRemoteAsOutMode.ALWAYS;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasNextHopIp;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasPrefix;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasProtocol;
import static org.batfish.datamodel.matchers.AddressFamilyCapabilitiesMatchers.hasAllowRemoteAsOut;
import static org.batfish.datamodel.matchers.AddressFamilyCapabilitiesMatchers.hasSendCommunity;
import static org.batfish.datamodel.matchers.AddressFamilyCapabilitiesMatchers.hasSendExtendedCommunity;
import static org.batfish.datamodel.matchers.AddressFamilyMatchers.hasAddressFamilyCapabilites;
import static org.batfish.datamodel.matchers.BgpNeighborMatchers.hasIpv4UnicastAddressFamily;
import static org.batfish.datamodel.matchers.BgpNeighborMatchers.hasRemoteAs;
import static org.batfish.datamodel.matchers.BgpProcessMatchers.hasActiveNeighbor;
import static org.batfish.datamodel.matchers.BgpProcessMatchers.hasMultipathEbgp;
import static org.batfish.datamodel.matchers.BgpProcessMatchers.hasMultipathEquivalentAsPathMatchMode;
import static org.batfish.datamodel.matchers.BgpProcessMatchers.hasPassiveNeighbor;
import static org.batfish.datamodel.matchers.BgpRouteMatchers.hasCommunities;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasConfigurationFormat;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasDefaultVrf;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasInterface;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasIpAccessList;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasMlagConfig;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasDefinedStructureWithDefinitionLines;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasNoUndefinedReferences;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasNumReferrers;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasRedFlagWarning;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasUndefinedReference;
import static org.batfish.datamodel.matchers.FlowMatchers.hasDstIp;
import static org.batfish.datamodel.matchers.FlowMatchers.hasSrcIp;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasAccessVlan;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasAddressMetadata;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasAllAddresses;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasAllowedVlans;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasBandwidth;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasDescription;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasEncapsulationVlan;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasInterfaceType;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasIsis;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasMlagId;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasMtu;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasSpeed;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasSwitchPortEncapsulation;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasSwitchPortMode;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasVrf;
import static org.batfish.datamodel.matchers.InterfaceMatchers.isActive;
import static org.batfish.datamodel.matchers.InterfaceMatchers.isSwitchport;
import static org.batfish.datamodel.matchers.IpAccessListMatchers.hasLines;
import static org.batfish.datamodel.matchers.IsisInterfaceSettingsMatchers.hasLevel2;
import static org.batfish.datamodel.matchers.MapMatchers.hasKeys;
import static org.batfish.datamodel.matchers.MlagMatchers.hasId;
import static org.batfish.datamodel.matchers.MlagMatchers.hasPeerAddress;
import static org.batfish.datamodel.matchers.MlagMatchers.hasPeerInterface;
import static org.batfish.datamodel.matchers.VniMatchers.hasBumTransportIps;
import static org.batfish.datamodel.matchers.VniMatchers.hasBumTransportMethod;
import static org.batfish.datamodel.matchers.VniMatchers.hasSourceAddress;
import static org.batfish.datamodel.matchers.VniMatchers.hasUdpPort;
import static org.batfish.datamodel.matchers.VniMatchers.hasVlan;
import static org.batfish.datamodel.matchers.VrfMatchers.hasBgpProcess;
import static org.batfish.datamodel.matchers.VrfMatchers.hasLayer2Vnis;
import static org.batfish.datamodel.matchers.VrfMatchers.hasName;
import static org.batfish.datamodel.routing_policy.Common.SUMMARY_ONLY_SUPPRESSION_POLICY_NAME;
import static org.batfish.datamodel.transformation.Transformation.when;
import static org.batfish.datamodel.transformation.TransformationStep.assignDestinationIp;
import static org.batfish.datamodel.transformation.TransformationStep.assignSourceIp;
import static org.batfish.main.BatfishTestUtils.DUMMY_SNAPSHOT_1;
import static org.batfish.main.BatfishTestUtils.configureBatfishTestSettings;
import static org.batfish.vendor.arista.representation.AristaConfiguration.DEFAULT_EBGP_ADMIN;
import static org.batfish.vendor.arista.representation.AristaConfiguration.DEFAULT_IBGP_ADMIN;
import static org.batfish.vendor.arista.representation.AristaConfiguration.DEFAULT_LOCAL_BGP_ADMIN;
import static org.batfish.vendor.arista.representation.AristaConfiguration.aclLineStructureName;
import static org.batfish.vendor.arista.representation.AristaStructureType.BGP_LISTEN_RANGE;
import static org.batfish.vendor.arista.representation.AristaStructureType.BGP_NEIGHBOR;
import static org.batfish.vendor.arista.representation.AristaStructureType.BGP_PEER_GROUP;
import static org.batfish.vendor.arista.representation.AristaStructureType.INTERFACE;
import static org.batfish.vendor.arista.representation.AristaStructureType.IPV6_ACCESS_LIST;
import static org.batfish.vendor.arista.representation.AristaStructureType.IPV6_ACCESS_LIST_EXTENDED;
import static org.batfish.vendor.arista.representation.AristaStructureType.MAC_ACCESS_LIST;
import static org.batfish.vendor.arista.representation.AristaStructureType.POLICY_MAP;
import static org.batfish.vendor.arista.representation.AristaStructureType.ROUTE_MAP;
import static org.batfish.vendor.arista.representation.AristaStructureType.VXLAN;
import static org.batfish.vendor.arista.representation.Conversions.nameOfSourceNatIpSpaceFromAcl;
import static org.batfish.vendor.arista.representation.Interface.ALL_VLANS;
import static org.batfish.vendor.arista.representation.OspfProcess.getReferenceOspfBandwidth;
import static org.batfish.vendor.arista.representation.eos.AristaBgpProcess.DEFAULT_VRF;
import static org.batfish.vendor.arista.representation.eos.AristaRedistributeType.OSPF;
import static org.batfish.vendor.arista.representation.eos.AristaRedistributeType.OSPF_EXTERNAL;
import static org.batfish.vendor.arista.representation.eos.AristaRedistributeType.OSPF_INTERNAL;
import static org.batfish.vendor.arista.representation.eos.AristaRedistributeType.OSPF_NSSA_EXTERNAL;
import static org.batfish.vendor.arista.representation.eos.AristaRedistributeType.OSPF_NSSA_EXTERNAL_TYPE_1;
import static org.batfish.vendor.arista.representation.eos.AristaRedistributeType.OSPF_NSSA_EXTERNAL_TYPE_2;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.anEmptyMap;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.emptyIterable;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasEntry;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.isA;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedMap;
import com.google.common.collect.Iterables;
import com.google.common.collect.Range;
import com.google.common.collect.Table;
import com.google.common.graph.ValueGraph;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.antlr.v4.runtime.ParserRuleContext;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.BatfishLogger;
import org.batfish.common.NetworkSnapshot;
import org.batfish.common.Warnings;
import org.batfish.common.matchers.WarningMatchers;
import org.batfish.config.Settings;
import org.batfish.datamodel.AbstractRoute;
import org.batfish.datamodel.AclIpSpace;
import org.batfish.datamodel.AclLine;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.BgpActivePeerConfig;
import org.batfish.datamodel.BgpPassivePeerConfig;
import org.batfish.datamodel.BgpPeerConfig;
import org.batfish.datamodel.BgpPeerConfigId;
import org.batfish.datamodel.BgpProcess;
import org.batfish.datamodel.BgpSessionProperties;
import org.batfish.datamodel.BgpSessionProperties.SessionType;
import org.batfish.datamodel.BgpTieBreaker;
import org.batfish.datamodel.BgpUnnumberedPeerConfig;
import org.batfish.datamodel.Bgpv4Route;
import org.batfish.datamodel.Bgpv4Route.Builder;
import org.batfish.datamodel.Bgpv4ToEvpnVrfLeakConfig;
import org.batfish.datamodel.BumTransportMethod;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.ConcreteInterfaceAddress6;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConnectedRoute;
import org.batfish.datamodel.ConnectedRouteMetadata;
import org.batfish.datamodel.DataPlane;
import org.batfish.datamodel.FinalMainRib;
import org.batfish.datamodel.Flow;
import org.batfish.datamodel.FlowDisposition;
import org.batfish.datamodel.GeneratedRoute;
import org.batfish.datamodel.IntegerSpace;
import org.batfish.datamodel.Interface;
import org.batfish.datamodel.Interface.Dependency;
import org.batfish.datamodel.Interface.DependencyType;
import org.batfish.datamodel.InterfaceType;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.IpProtocol;
import org.batfish.datamodel.IpSpaceReference;
import org.batfish.datamodel.IpWildcard;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.LongSpace;
import org.batfish.datamodel.MultipathEquivalentAsPathMatchMode;
import org.batfish.datamodel.OriginMechanism;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.OspfExternalRoute;
import org.batfish.datamodel.OspfExternalType1Route;
import org.batfish.datamodel.OspfExternalType2Route;
import org.batfish.datamodel.OspfInterAreaRoute;
import org.batfish.datamodel.OspfIntraAreaRoute;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.Prefix6;
import org.batfish.datamodel.ReceivedFromIp;
import org.batfish.datamodel.ReceivedFromSelf;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.SnmpCommunity;
import org.batfish.datamodel.SnmpServer;
import org.batfish.datamodel.SubRange;
import org.batfish.datamodel.SwitchportEncapsulationType;
import org.batfish.datamodel.SwitchportMode;
import org.batfish.datamodel.UnnumberedAddress;
import org.batfish.datamodel.Vrf;
import org.batfish.datamodel.VrrpGroup;
import org.batfish.datamodel.acl.AclLineMatchExprs;
import org.batfish.datamodel.answers.ConvertConfigurationAnswerElement;
import org.batfish.datamodel.answers.ParseVendorConfigurationAnswerElement;
import org.batfish.datamodel.bgp.AddressFamilyCapabilities;
import org.batfish.datamodel.bgp.BgpAggregate;
import org.batfish.datamodel.bgp.BgpConfederation;
import org.batfish.datamodel.bgp.BgpTopologyUtils;
import org.batfish.datamodel.bgp.EvpnAddressFamily;
import org.batfish.datamodel.bgp.Ipv4UnicastAddressFamily;
import org.batfish.datamodel.bgp.Layer2VniConfig;
import org.batfish.datamodel.bgp.Layer3VniConfig;
import org.batfish.datamodel.bgp.MedComparisonScope;
import org.batfish.datamodel.bgp.RouteDistinguisher;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.bgp.community.StandardCommunity;
import org.batfish.datamodel.flow.TraceAndReverseFlow;
import org.batfish.datamodel.matchers.ConfigurationMatchers;
import org.batfish.datamodel.matchers.MlagMatchers;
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
import org.batfish.datamodel.transformation.Transformation;
import org.batfish.datamodel.vxlan.Layer2Vni;
import org.batfish.datamodel.vxlan.Layer3Vni;
import org.batfish.grammar.silent_syntax.SilentSyntaxCollection;
import org.batfish.main.Batfish;
import org.batfish.main.BatfishTestUtils;
import org.batfish.main.TestrigText;
import org.batfish.vendor.VendorStructureId;
import org.batfish.vendor.arista.representation.AristaConfiguration;
import org.batfish.vendor.arista.representation.AristaDestinationStaticNat;
import org.batfish.vendor.arista.representation.AristaStaticSourceNat;
import org.batfish.vendor.arista.representation.AristaStructureType;
import org.batfish.vendor.arista.representation.AristaStructureUsage;
import org.batfish.vendor.arista.representation.ExpandedCommunityList;
import org.batfish.vendor.arista.representation.ExpandedCommunityListLine;
import org.batfish.vendor.arista.representation.ExtendedIpv6AccessListLine;
import org.batfish.vendor.arista.representation.IpAsPathAccessList;
import org.batfish.vendor.arista.representation.IpAsPathAccessListLine;
import org.batfish.vendor.arista.representation.MlagConfiguration;
import org.batfish.vendor.arista.representation.NatProtocol;
import org.batfish.vendor.arista.representation.OspfNetwork;
import org.batfish.vendor.arista.representation.OspfProcess;
import org.batfish.vendor.arista.representation.Prefix6ListLine;
import org.batfish.vendor.arista.representation.PrefixList;
import org.batfish.vendor.arista.representation.PrefixListLine;
import org.batfish.vendor.arista.representation.RouteMap;
import org.batfish.vendor.arista.representation.RouteMapClause;
import org.batfish.vendor.arista.representation.RouteMapMatchAsLine;
import org.batfish.vendor.arista.representation.RouteMapMatchCommunity;
import org.batfish.vendor.arista.representation.RouteMapSetCommunity;
import org.batfish.vendor.arista.representation.RouteMapSetCommunityDelete;
import org.batfish.vendor.arista.representation.RouteMapSetCommunityList;
import org.batfish.vendor.arista.representation.RouteMapSetCommunityListDelete;
import org.batfish.vendor.arista.representation.RouteMapSetCommunityNone;
import org.batfish.vendor.arista.representation.RouteMapSetIpv6NextHopLine;
import org.batfish.vendor.arista.representation.RouteMapSetIpv6NextHopPeerAddress;
import org.batfish.vendor.arista.representation.RouteMapSetLine;
import org.batfish.vendor.arista.representation.RouteMapSetNextHopLine;
import org.batfish.vendor.arista.representation.StandardAccessList;
import org.batfish.vendor.arista.representation.StandardAccessListActionLine;
import org.batfish.vendor.arista.representation.StandardAccessListRemarkLine;
import org.batfish.vendor.arista.representation.StandardCommunityList;
import org.batfish.vendor.arista.representation.StandardCommunityListLine;
import org.batfish.vendor.arista.representation.StaticRoute;
import org.batfish.vendor.arista.representation.StaticRoute.NextHop;
import org.batfish.vendor.arista.representation.StaticRouteManager;
import org.batfish.vendor.arista.representation.Vlan;
import org.batfish.vendor.arista.representation.Vlan.State;
import org.batfish.vendor.arista.representation.VrrpInterface;
import org.batfish.vendor.arista.representation.eos.AristaBgpAggregateNetwork;
import org.batfish.vendor.arista.representation.eos.AristaBgpBestpathTieBreaker;
import org.batfish.vendor.arista.representation.eos.AristaBgpDefaultOriginate;
import org.batfish.vendor.arista.representation.eos.AristaBgpNeighbor;
import org.batfish.vendor.arista.representation.eos.AristaBgpNeighbor.RemovePrivateAsMode;
import org.batfish.vendor.arista.representation.eos.AristaBgpNeighborAddressFamily;
import org.batfish.vendor.arista.representation.eos.AristaBgpNetworkConfiguration;
import org.batfish.vendor.arista.representation.eos.AristaBgpPeerGroupNeighbor;
import org.batfish.vendor.arista.representation.eos.AristaBgpRedistributionPolicy;
import org.batfish.vendor.arista.representation.eos.AristaBgpV4DynamicNeighbor;
import org.batfish.vendor.arista.representation.eos.AristaBgpV4Neighbor;
import org.batfish.vendor.arista.representation.eos.AristaBgpVlan;
import org.batfish.vendor.arista.representation.eos.AristaBgpVlanAwareBundle;
import org.batfish.vendor.arista.representation.eos.AristaBgpVrf;
import org.batfish.vendor.arista.representation.eos.AristaBgpVrfEvpnAddressFamily;
import org.batfish.vendor.arista.representation.eos.AristaBgpVrfIpv4UnicastAddressFamily;
import org.batfish.vendor.arista.representation.eos.AristaBgpVrfIpv6UnicastAddressFamily;
import org.batfish.vendor.arista.representation.eos.AristaEosVxlan;
import org.batfish.vendor.arista.representation.eos.AristaRedistributeType;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

@ParametersAreNonnullByDefault
@Execution(ExecutionMode.CONCURRENT)
class AristaGrammarTest {
  private static final String DEFAULT_VRF_NAME = "default";
  private static final String TESTCONFIGS_PREFIX = "org/batfish/vendor/arista/grammar/testconfigs/";
  private static final String SNAPSHOTS_PREFIX = "org/batfish/vendor/arista/grammar/snapshots/";

  @TempDir public File _folder;

  private static @Nonnull AristaConfiguration parseVendorConfig(String hostname) {
    String src = readResource(TESTCONFIGS_PREFIX + hostname, UTF_8);
    Settings settings = new Settings();
    configureBatfishTestSettings(settings);
    AristaCombinedParser parser = new AristaCombinedParser(src, settings);
    Warnings w = new Warnings();
    AristaControlPlaneExtractor extractor =
        new AristaControlPlaneExtractor(src, parser, ARISTA, w, new SilentSyntaxCollection());
    ParserRuleContext tree =
        Batfish.parse(parser, new BatfishLogger(BatfishLogger.LEVELSTR_FATAL, false), settings);
    extractor.processParseTree(DUMMY_SNAPSHOT_1, tree);
    AristaConfiguration vendorConfiguration =
        (AristaConfiguration) extractor.getVendorConfiguration();
    vendorConfiguration.setFilename(TESTCONFIGS_PREFIX + hostname);
    // crash if not serializable
    AristaConfiguration cloned = SerializationUtils.clone(vendorConfiguration);
    cloned.setWarnings(w);
    return cloned;
  }

  private @Nonnull Batfish getBatfishForConfigurationNames(String... configurationNames)
      throws IOException {
    String[] names =
        Arrays.stream(configurationNames).map(s -> TESTCONFIGS_PREFIX + s).toArray(String[]::new);
    return BatfishTestUtils.getBatfishForTextConfigs(_folder, names);
  }

  private @Nonnull Configuration parseConfig(String hostname) {
    return parseConfig(hostname, false);
  }

  private @Nonnull Configuration parseConfig(String hostname, boolean allowUnrecognized) {
    try {
      Map<String, Configuration> configs = parseTextConfigs(allowUnrecognized, hostname);
      String canonicalHostname = hostname.toLowerCase();
      assertThat(configs, hasKey(canonicalHostname));
      Configuration c = configs.get(canonicalHostname);
      assertThat(c, hasConfigurationFormat(ARISTA));
      return c;
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  private @Nonnull Map<String, Configuration> parseTextConfigs(String... configurationNames)
      throws IOException {
    return parseTextConfigs(false, configurationNames);
  }

  private @Nonnull Map<String, Configuration> parseTextConfigs(
      boolean allowUnrecognized, String... configurationNames) throws IOException {
    Batfish batfish = getBatfishForConfigurationNames(configurationNames);
    batfish.getSettings().setDisableUnrecognized(!allowUnrecognized);
    return batfish.loadConfigurations(batfish.getSnapshot());
  }

  @Test
  void testRfc5549Parsing() {
    AristaConfiguration config = parseVendorConfig("arista_rfc5549");
    assertThat(
        config.getWarnings().getParseWarnings(),
        contains(
            allOf(
                hasComment("This feature is not currently supported"),
                hasText("next-hop address-family ipv6 originate")),
            allOf(
                hasComment("This feature is not currently supported"),
                hasText("next-hop address-family ipv6"))));
  }

  /** Tests out-of-order lines, remarks, auto-numbering first and later lines. */
  @Test
  void testBgpImportLocalPrefExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_import_localpref");
    AristaBgpVrf vrf = config.getAristaBgp().getDefaultVrf();
    assertThat(config.getAristaBgp().getPeerGroup("PG").getImportLocalPref(), equalTo(150L));
    assertThat(vrf.getV4neighbors().get(Ip.parse("10.0.0.2")).getImportLocalPref(), equalTo(200L));
    assertThat(
        vrf.getV4neighbors().get(Ip.parse("10.0.0.3")).getImportLocalPref(),
        equalTo(AristaBgpNeighbor.NO_IMPORT_LOCALPREF));
    assertThat(vrf.getV4neighbors().get(Ip.parse("10.0.0.4")).getImportLocalPref(), nullValue());
  }

  @Test
  void testBgpVrfDistanceConversion() {
    Configuration c = parseConfig("arista_bgp_vrf_distance");
    BiConsumer<String, List<Integer>> assertAdminCosts =
        (vrf, costs) -> assertThat(vrf, bgpAdminCosts(c, vrf), equalTo(costs));

    assertAdminCosts.accept(Configuration.DEFAULT_VRF_NAME, ImmutableList.of(20, 210, 220));
    assertAdminCosts.accept("NO_STANZA", ImmutableList.of(20, 210, 220));
    assertAdminCosts.accept("VNI_ONLY", ImmutableList.of(20, 210, 220));
    assertAdminCosts.accept("OWN", ImmutableList.of(21, 211, 221));
    // A VRF's `distance bgp` replaces the whole inherited line.
    assertAdminCosts.accept(
        "OWN_EBGP", ImmutableList.of(22, DEFAULT_IBGP_ADMIN, DEFAULT_LOCAL_BGP_ADMIN));
  }

  @Test
  void testBgpVrfDistanceConversionEos423() {
    Configuration c = parseConfig("arista_bgp_vrf_distance_eos423");
    List<Integer> defaults =
        ImmutableList.of(DEFAULT_EBGP_ADMIN, DEFAULT_IBGP_ADMIN, DEFAULT_LOCAL_BGP_ADMIN);
    Map<String, List<Integer>> expected =
        ImmutableMap.of(
            Configuration.DEFAULT_VRF_NAME,
            ImmutableList.of(20, 210, 220),
            // EOS 4.23 does not apply the `router bgp` distances to other VRFs.
            "NO_STANZA",
            defaults,
            "VNI_ONLY",
            defaults,
            "OWN",
            ImmutableList.of(21, 211, 221),
            "OWN_EBGP",
            ImmutableList.of(22, DEFAULT_IBGP_ADMIN, DEFAULT_LOCAL_BGP_ADMIN));
    expected.forEach((vrf, costs) -> assertThat(vrf, bgpAdminCosts(c, vrf), equalTo(costs)));
  }

  @Test
  void testBgpVrfDistanceConversionEos424() {
    Configuration c = parseConfig("arista_bgp_vrf_distance_eos424");
    assertThat(bgpAdminCosts(c, "NO_STANZA"), equalTo(ImmutableList.of(20, 210, 220)));
    assertThat(bgpAdminCosts(c, "VNI_ONLY"), equalTo(ImmutableList.of(20, 210, 220)));
  }

  @Test
  void testBgpVrfDistanceEvpnImportConversion() {
    Configuration c = parseConfig("arista_bgp_vrf_distance_evpn");
    List<Long> routerBgp = ImmutableList.of(20L, 210L, 220L);
    // The process distances apply to these routes without the policy setting one.
    assertThat(evpnImportedAdmins(c, "INHERIT"), contains(nullValue(), nullValue(), nullValue()));
    assertThat(evpnImportedAdmins(c, "OWN"), equalTo(routerBgp));
    // The import route-map's `set distance` wins.
    assertThat(evpnImportedAdmins(c, "OWN_SET"), contains(30L, 30L, 30L));
  }

  @Test
  void testBgpVrfDistanceEvpnImportConversionWithoutRouterBgpDistance() {
    Configuration c = parseConfig("arista_bgp_vrf_distance_evpn_unset");
    assertThat(
        evpnImportedAdmins(c, "OWN"),
        contains(
            (long) DEFAULT_EBGP_ADMIN, (long) DEFAULT_IBGP_ADMIN, (long) DEFAULT_LOCAL_BGP_ADMIN));
  }

  @Test
  void testBgpVrfDistanceEvpnImportConversionEos423() {
    Configuration c = parseConfig("arista_bgp_vrf_distance_evpn_eos423");
    assertThat(
        evpnImportedAdmins(c, "OWN"),
        contains(
            (long) DEFAULT_EBGP_ADMIN, (long) DEFAULT_IBGP_ADMIN, (long) DEFAULT_LOCAL_BGP_ADMIN));
  }

  /**
   * The distances that the VRF's EVPN import policy sets on eBGP, iBGP, and aggregate routes, or
   * {@code null} where it leaves the distance alone.
   */
  private static List<Long> evpnImportedAdmins(Configuration c, String vrf) {
    RoutingPolicy policy = c.getRoutingPolicies().get(generatedEvpnToBgpv4VrfLeakPolicyName(vrf));
    return Stream.of(RoutingProtocol.BGP, RoutingProtocol.IBGP, RoutingProtocol.AGGREGATE)
        .map(protocol -> {
          Bgpv4Route route =
              Bgpv4Route.testBuilder()
                  .setNetwork(Prefix.parse("10.0.0.0/32"))
                  .setProtocol(protocol)
                  .setCommunities(CommunitySet.of(ExtendedCommunity.target(1L, 1L)))
                  .build();
          Bgpv4Route.Builder output = route.toBuilder().setAdmin(0L);
          assertTrue(policy.process(route, output, Direction.IN));
          long admin = output.getAdmin();
          return admin == 0L ? null : admin;
        })
        .collect(Collectors.toList());
  }

  private static List<Integer> bgpAdminCosts(Configuration c, String vrf) {
    BgpProcess proc = c.getVrfs().get(vrf).getBgpProcess();
    return ImmutableList.of(
        proc.getAdminCost(RoutingProtocol.BGP),
        proc.getAdminCost(RoutingProtocol.IBGP),
        proc.getLocalAdminCost());
  }

  @Test
  void testBgpImportLocalPrefConversion() throws IOException {
    String hostname = "arista_bgp_import_localpref";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    Map<Ip, BgpActivePeerConfig> peers = c.getDefaultVrf().getBgpProcess().getActiveNeighbors();
    Function<String, RoutingPolicy> ipv4Import =
        ip ->
            c.getRoutingPolicies()
                .get(peers.get(Ip.parse(ip)).getIpv4UnicastAddressFamily().getImportPolicy());
    Function<String, RoutingPolicy> evpnImport =
        ip ->
            c.getRoutingPolicies()
                .get(peers.get(Ip.parse(ip)).getEvpnAddressFamily().getImportPolicy());
    Prefix inPrefixList = Prefix.parse("192.0.2.0/24");
    Prefix other = Prefix.parse("198.51.100.0/24");
    Prefix inSecondClause = Prefix.parse("203.0.113.0/24");

    // Inherited from the peer group
    assertThat(importedLocalPref(ipv4Import.apply("10.0.0.1"), other), equalTo(150L));
    assertThat(importedLocalPref(evpnImport.apply("10.0.0.1"), other), equalTo(150L));
    // The route-map's set wins, and the route-map still filters
    for (Function<String, RoutingPolicy> policy : ImmutableList.of(ipv4Import, evpnImport)) {
      assertThat(importedLocalPref(policy.apply("10.0.0.2"), inPrefixList), equalTo(300L));
      assertThat(importedLocalPref(policy.apply("10.0.0.2"), inSecondClause), equalTo(200L));
      assertThat(importedLocalPref(policy.apply("10.0.0.2"), other), nullValue());
    }
    // Negated: the peer group's value does not apply
    assertThat(
        peers.get(Ip.parse("10.0.0.3")).getIpv4UnicastAddressFamily().getImportPolicy(),
        nullValue());
    // Defaulted: back to the peer group's value
    assertThat(importedLocalPref(ipv4Import.apply("10.0.0.4"), other), equalTo(150L));
    // With an inbound prefix list
    assertThat(importedLocalPref(ipv4Import.apply("10.0.0.5"), inPrefixList), equalTo(4294967295L));
    assertThat(importedLocalPref(ipv4Import.apply("10.0.0.5"), other), nullValue());
  }

  /** Returns the local preference of an imported route, or null if the policy rejects it. */
  private static @Nullable Long importedLocalPref(RoutingPolicy policy, Prefix prefix) {
    Bgpv4Route route = Bgpv4Route.testBuilder().setNetwork(prefix).setLocalPreference(100).build();
    Bgpv4Route.Builder output = route.toBuilder();
    return policy.process(route, output, Direction.IN) ? output.getLocalPreference() : null;
  }

  @Test
  void testStandardAccessList() {
    AristaConfiguration c = parseVendorConfig("standard-access-list");
    assertThat(c.getStandardAcls(), hasKeys("LIST1"));
    StandardAccessList list = c.getStandardAcls().get("LIST1");
    assertThat(
        list.getLines().values(),
        contains(
            new StandardAccessListActionLine(
                5, LineAction.PERMIT, "5 permit host 1.2.3.4", IpWildcard.parse("1.2.3.4")),
            new StandardAccessListRemarkLine(10, "hey there"),
            new StandardAccessListActionLine(
                15,
                LineAction.PERMIT,
                "15 permit 1.2.3.4 255.255.0.255",
                IpWildcard.parse("1.2.0.4:0.0.255.0")),
            new StandardAccessListActionLine(30, LineAction.DENY, "30 deny any", IpWildcard.ANY),
            new StandardAccessListRemarkLine(40, "last line")));
  }

  @Test
  void testOspfNetworkExtraction() {
    String hostname = "arista_ospf_network";
    AristaConfiguration vc = parseVendorConfig(hostname);
    assertThat(
        vc.getVrfs().get(DEFAULT_VRF_NAME).getOspfProcesses().get("1").getNetworks(),
        containsInAnyOrder(
            new OspfNetwork(Prefix.strict("10.0.0.0/8"), 0L),
            new OspfNetwork(Prefix.strict("10.0.1.1/32"), 90L)));
  }

  @Test
  void testVxlanVniNewSyntax() {
    {
      AristaConfiguration config = parseVendorConfig("arista_vxlan_new_syntax_1_to_1");
      assertThat(
          config.getEosVxlan().getVlanVnis(),
          equalTo(
              ImmutableMap.of(
                  1, 1,
                  2, 2)));
    }
    {
      AristaConfiguration config = parseVendorConfig("arista_vxlan_new_syntax_matching_ranges");
      assertThat(
          config.getEosVxlan().getVlanVnis(),
          equalTo(
              ImmutableMap.of(
                  3, 3,
                  4, 4,
                  5, 5)));
    }
    {
      AristaConfiguration config = parseVendorConfig("arista_vxlan_new_syntax_range_on_left");
      assertThat(
          config.getEosVxlan().getVlanVnis(),
          equalTo(
              ImmutableMap.of(
                  9, 11,
                  10, 10,
                  11, 9)));
    }
    {
      AristaConfiguration config = parseVendorConfig("arista_vxlan_new_syntax_range_on_right");
      assertThat(
          config.getEosVxlan().getVlanVnis(),
          equalTo(
              ImmutableMap.of(
                  8, 6,
                  7, 7,
                  6, 8)));
    }
    {
      AristaConfiguration config = parseVendorConfig("arista_vxlan_new_syntax_invalid");
      assertThat(
          config.getWarnings().getParseWarnings(),
          containsInAnyOrder(
              hasComment("Need to have 1:1 mapping of vlan to vni"),
              hasComment("Expected VLAN number in range 1-4094, but got '0'"),
              hasComment("Expected VLAN number in range 1-4094, but got '0'"),
              hasComment("Expected VLAN number in range 1-4094, but got '4095'"),
              hasComment("Invalid VLAN range with high VLAN < low VLAN: 2-1"),
              hasComment("Expected VNI number in range 1-16777215, but got '0'"),
              hasComment("Expected VNI number in range 1-16777215, but got '0'"),
              hasComment("Expected VNI number in range 1-16777215, but got '16777216'"),
              hasComment("Invalid VNI range with high VNI < low VNI: 2-1")));
      assertThat(config.getEosVxlan().getVlanVnis(), anEmptyMap());
    }
  }

  @Test
  void testOspfNetworkConversion() {
    String hostname = "arista_ospf_network";
    Configuration c = parseConfig(hostname);
    // https://github.com/batfish/batfish/issues/1644
    assertThat(c.getAllInterfaces().get("Ethernet1").getOspfAreaName(), equalTo(90L));
  }

  @Test
  void testOspfNetworkWarning() throws IOException {
    String hostname = "arista_ospf_network";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ParseVendorConfigurationAnswerElement pvcae =
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot());
    assertThat(
        pvcae.getWarnings().get(String.format("configs/%s", hostname)).getParseWarnings(),
        contains(
            allOf(
                hasComment(
                    "Invalid wildcard mask (expecting the inverse of a subnet mask): 0.0.1.0"),
                hasText("network 10.0.0.0 0.0.1.0 area 0.0.0.123"))));
  }

  @Test
  void testInterfaceIpv6AddressExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_interface_ipv6_address");
    assertThat(
        config.getWarnings().getParseWarnings(),
        contains(
            allOf(
                hasComment("Invalid IPv6 interface address: 2001:db8:3::1/0"),
                hasText("2001:db8:3::1/0"))));
    assertThat(config.getInterfaces().get("Ethernet3").getIpv6Addresses(), empty());

    org.batfish.vendor.arista.representation.Interface ethernet1 =
        config.getInterfaces().get("Ethernet1");
    assertTrue(ethernet1.getIpv6Enable());
    assertThat(
        ethernet1.getIpv6Addresses(),
        contains(
            ConcreteInterfaceAddress6.parse("2001:db8:1::1/64"),
            ConcreteInterfaceAddress6.parse("2001:db8:2::1/127")));
    assertThat(
        ethernet1.getIpv6LinkLocalAddress(),
        equalTo(ConcreteInterfaceAddress6.parse("fe80::1/64")));
    assertThat(ethernet1.getIpv6VirtualAddresses(), empty());
    assertNull(ethernet1.getAddress());

    org.batfish.vendor.arista.representation.Interface ethernet2 =
        config.getInterfaces().get("Ethernet2");
    assertFalse(ethernet2.getIpv6Enable());
    assertThat(ethernet2.getIpv6Addresses(), empty());
    assertNull(ethernet2.getIpv6LinkLocalAddress());

    org.batfish.vendor.arista.representation.Interface vlan10 =
        config.getInterfaces().get("Vlan10");
    assertThat(
        vlan10.getIpv6VirtualAddresses(),
        contains(
            ConcreteInterfaceAddress6.parse("2001:db8:10::1/64"),
            ConcreteInterfaceAddress6.parse("2001:db8:11::1/64")));
    assertThat(vlan10.getIpv6Addresses(), empty());
    assertNull(vlan10.getIpv6LinkLocalAddress());
  }

  @Test
  void testInterfaceIpv6AccessGroupExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_interface_ipv6_access_group");
    assertThat(config.getWarnings().getParseWarnings(), empty());

    org.batfish.vendor.arista.representation.Interface ethernet1 =
        config.getInterfaces().get("Ethernet1");
    assertThat(ethernet1.getIpv6IncomingFilter(), equalTo("acl_in"));
    assertThat(ethernet1.getIpv6OutgoingFilter(), equalTo("acl_out"));
    assertThat(ethernet1.getIncomingFilter(), equalTo("v4acl"));
    assertNull(ethernet1.getOutgoingFilter());

    org.batfish.vendor.arista.representation.Interface portChannel1 =
        config.getInterfaces().get("Port-Channel1");
    assertThat(portChannel1.getIpv6IncomingFilter(), equalTo("acl_in"));
    assertNull(portChannel1.getIpv6OutgoingFilter());

    org.batfish.vendor.arista.representation.Interface vlan10 =
        config.getInterfaces().get("Vlan10");
    assertNull(vlan10.getIpv6IncomingFilter());
    assertThat(vlan10.getIpv6OutgoingFilter(), equalTo("acl_undefined"));

    assertThat(config.getInterfaces().get("Tunnel1").getIpv6OutgoingFilter(), equalTo("acl_out"));
  }

  @Test
  void testInterfaceIpv6AccessGroupReferences() throws IOException {
    String hostname = "arista_interface_ipv6_access_group";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(ccae, hasNumReferrers(filename, IPV6_ACCESS_LIST_EXTENDED, "acl_in", 2));
    assertThat(ccae, hasNumReferrers(filename, IPV6_ACCESS_LIST_EXTENDED, "acl_out", 2));
    assertThat(ccae, hasNumReferrers(filename, IPV6_ACCESS_LIST_EXTENDED, "acl_unused", 0));
    assertThat(
        ccae,
        hasUndefinedReference(
            filename,
            IPV6_ACCESS_LIST,
            "acl_undefined",
            AristaStructureUsage.INTERFACE_IPV6_ACCESS_GROUP_OUT));
  }

  @Test
  void testIpv6PrefixListSequenceNumberExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_ipv6_prefix_list_seq");
    assertThat(config.getWarnings().getParseWarnings(), empty());

    Map<Long, Prefix6ListLine> lines = config.getPrefix6Lists().get("PL").getLines();
    // The unnumbered line follows the highest number so far, and the second 20 replaces the first.
    assertThat(lines.keySet(), contains(10L, 20L, 30L, 40L));
    assertThat(lines.get(10L).getSeq(), equalTo(10L));
    assertThat(lines.get(10L).getAction(), equalTo(LineAction.DENY));
    assertThat(lines.get(10L).getPrefix(), equalTo(Prefix6.parse("2001:db8:1::/64")));
    assertThat(lines.get(10L).getLengthRange(), equalTo(new SubRange(64, 64)));
    assertThat(lines.get(20L).getAction(), equalTo(LineAction.DENY));
    assertThat(lines.get(20L).getPrefix(), equalTo(Prefix6.parse("2001:db8:5::/48")));
    assertThat(lines.get(20L).getLengthRange(), equalTo(new SubRange(48, 64)));
    assertThat(lines.get(30L).getPrefix(), equalTo(Prefix6.parse("2001:db8:3::/48")));
    assertThat(lines.get(40L).getPrefix(), equalTo(Prefix6.parse("2001:db8:4::/64")));

    assertThat(config.getPrefix6Lists().get("UNNUMBERED").getLines().keySet(), contains(10L, 20L));

    Map<Long, Prefix6ListLine> oneLine = config.getPrefix6Lists().get("ONELINE").getLines();
    assertThat(oneLine.keySet(), contains(10L, 20L));
    assertThat(oneLine.get(10L).getPrefix(), equalTo(Prefix6.parse("2001:db8:1::/64")));
  }

  @Test
  void testRouteMapSetIpv6NextHopExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_route_map_set_ipv6_next_hop");
    assertThat(config.getWarnings().getParseWarnings(), empty());

    List<RouteMapSetLine> address =
        config.getRouteMaps().get("ADDRESS").getClauses().get(10).getSetList();
    assertThat(address, contains(isA(RouteMapSetIpv6NextHopLine.class)));
    assertThat(
        ((RouteMapSetIpv6NextHopLine) address.get(0)).getNextHop(),
        equalTo(Ip6.parse("2001:db8::1")));

    assertThat(
        config.getRouteMaps().get("PEER").getClauses().get(10).getSetList(),
        contains(isA(RouteMapSetIpv6NextHopPeerAddress.class)));

    List<RouteMapSetLine> both =
        config.getRouteMaps().get("BOTH").getClauses().get(10).getSetList();
    assertThat(
        both, contains(isA(RouteMapSetNextHopLine.class), isA(RouteMapSetIpv6NextHopLine.class)));
    assertThat(
        ((RouteMapSetNextHopLine) both.get(0)).getNextHops(), contains(Ip.parse("192.0.2.1")));
    assertThat(
        ((RouteMapSetIpv6NextHopLine) both.get(1)).getNextHop(), equalTo(Ip6.parse("2001:db8::2")));
  }

  @Test
  void testRouteMapSetIpv6UnrecognizedWarning() throws IOException {
    String hostname = "arista_route_map_set_ipv6_unrecognized";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    batfish.getSettings().setDisableUnrecognized(false);
    batfish.getSettings().setThrowOnLexerError(false);
    batfish.getSettings().setThrowOnParserError(false);
    batfish.getSettings().setHaltOnParseError(false);

    assertThat(
        batfish
            .loadParseVendorConfigurationAnswerElement(batfish.getSnapshot())
            .getWarnings()
            .get("configs/" + hostname)
            .getParseWarnings(),
        contains(hasText("set ipv6 next-hop unchanged")));
    AristaConfiguration config =
        (AristaConfiguration) batfish.loadVendorConfigurations(batfish.getSnapshot()).get(hostname);
    assertThat(
        config.getRouteMaps().get("RM").getClauses().get(10).getSetList(),
        contains(isA(RouteMapSetIpv6NextHopPeerAddress.class)));
  }

  @Test
  void testVarpExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_varp");
    assertTrue(config.getVirtualRouterMacAddressConfigured());
    assertThat(
        config.getInterfaces().get("Vlan20").getVirtualRouterAddresses(),
        contains(
            ConcreteInterfaceAddress.parse("10.0.21.1/32"),
            ConcreteInterfaceAddress.parse("10.0.20.2/32")));
    assertThat(
        config.getInterfaces().get("Vlan30").getVirtualRouterAddresses(),
        contains(ConcreteInterfaceAddress.parse("10.0.30.1/24")));
  }

  @Test
  void testVarpConversion() {
    Configuration c = parseConfig("arista_varp");
    ConnectedRouteMetadata real =
        ConnectedRouteMetadata.builder().setGenerateLocalRoute(false).build();
    ConnectedRouteMetadata virtual =
        ConnectedRouteMetadata.builder()
            .setGenerateConnectedRoute(false)
            .setGenerateLocalRoute(false)
            .build();

    Interface vlan10 = c.getAllInterfaces().get("Vlan10");
    assertThat(vlan10.getAddress(), equalTo(ConcreteInterfaceAddress.parse("10.0.0.2/24")));
    assertThat(
        vlan10.getAddressMetadata(),
        equalTo(
            ImmutableSortedMap.of(
                ConcreteInterfaceAddress.parse("10.0.0.1/24"), virtual,
                ConcreteInterfaceAddress.parse("10.0.0.2/24"), real)));

    // The virtual address takes the length of the subnet containing it. One equal to an address of
    // the interface adds nothing.
    assertThat(
        c.getAllInterfaces().get("Vlan20").getAllAddresses(),
        containsInAnyOrder(
            ConcreteInterfaceAddress.parse("10.0.20.2/24"),
            ConcreteInterfaceAddress.parse("10.0.21.1/24"),
            ConcreteInterfaceAddress.parse("10.0.21.2/24")));

    // Without an address of its own, the interface has only the virtual one.
    Interface vlan30 = c.getAllInterfaces().get("Vlan30");
    assertThat(vlan30.getAddress(), nullValue());
    assertThat(vlan30, hasAllAddresses(contains(ConcreteInterfaceAddress.parse("10.0.30.1/24"))));

    // Neither BGP nor OSPF uses the virtual address as the router's own.
    assertThat(
        c.getDefaultVrf()
            .getBgpProcess()
            .getActiveNeighbors()
            .get(Ip.parse("10.0.0.10"))
            .getLocalIp(),
        equalTo(Ip.parse("10.0.0.2")));
    assertThat(
        vlan10.getOspfSettings().getOspfAddresses().getAddresses(),
        contains(ConcreteInterfaceAddress.parse("10.0.0.2/24")));
  }

  @Test
  void testVarpWithoutVirtualMac() throws IOException {
    String hostname = "arista_ip_virtual_router_no_mac";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    assertThat(
        c.getAllInterfaces().get("Ethernet1"),
        hasAllAddresses(contains(ConcreteInterfaceAddress.parse("10.0.0.1/24"))));
    assertThat(
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot()),
        hasRedFlagWarning(
            hostname,
            equalTo(
                "Ignoring 'ip virtual-router address' because no 'ip virtual-router mac-address'"
                    + " is configured")));
  }

  @Test
  void testIpAddressVirtualSourceNatParsing() {
    AristaConfiguration config = parseVendorConfig("arista_ip_address_virtual_source_nat");
    // Only the IPv6 form is unsupported.
    assertThat(
        config.getWarnings().getParseWarnings(),
        contains(
            allOf(
                isTodo(), hasText("address virtual source-nat vrf BLUE address 2001:db8:ff:1::1")),
            allOf(isTodo(), hasText("address virtual source-nat address 2001:db8:ff::1"))));
    assertThat(
        config.getVirtualSourceNatAddresses(),
        equalTo(
            ImmutableMap.of(
                "BLUE",
                Ip.parse("10.255.1.1"),
                "RED",
                Ip.parse("10.255.2.1"),
                DEFAULT_VRF_NAME,
                Ip.parse("10.255.0.1"))));
  }

  @Test
  void testIpAddressVirtualSourceNatConversion() {
    Configuration c = parseConfig("arista_source_nat_bgp_r1");
    org.batfish.datamodel.Interface vlan10 = c.getAllInterfaces().get("Vlan10");
    ConcreteInterfaceAddress sourceNat = ConcreteInterfaceAddress.parse("10.255.1.1/32");
    // The SVI with only a virtual address also owns the VRF's source-nat address, with no routes.
    assertThat(vlan10.getConcreteAddress(), equalTo(ConcreteInterfaceAddress.parse("10.0.0.1/24")));
    assertThat(
        vlan10.getAllConcreteAddresses(),
        containsInAnyOrder(ConcreteInterfaceAddress.parse("10.0.0.1/24"), sourceNat));
    assertThat(
        vlan10.getAddressMetadata().get(sourceNat),
        equalTo(
            ConnectedRouteMetadata.builder()
                .setGenerateConnectedRoute(false)
                .setGenerateLocalRoute(false)
                .build()));
    // OSPF does not advertise it.
    assertThat(
        vlan10.getOspfSettings().getOspfAddresses().getAddresses(),
        contains(ConcreteInterfaceAddress.parse("10.0.0.1/24")));
    // Not for an SVI with its own address, or in a VRF without a source-nat address.
    assertThat(c.getAllInterfaces().get("Vlan20").getAllConcreteAddresses(), hasSize(1));
    assertThat(c.getAllInterfaces().get("Vlan30").getAllConcreteAddresses(), hasSize(1));

    Map<Ip, BgpActivePeerConfig> neighbors =
        c.getVrfs().get("BLUE").getBgpProcess().getActiveNeighbors();
    assertThat(neighbors.get(Ip.parse("10.0.0.10")).getLocalIp(), equalTo(sourceNat.getIp()));
    assertThat(neighbors.get(Ip.parse("10.0.0.11")).getLocalIp(), equalTo(sourceNat.getIp()));
    assertThat(neighbors.get(Ip.parse("10.0.20.10")).getLocalIp(), equalTo(Ip.parse("10.0.20.1")));
  }

  @Test
  void testIpAddressVirtualSourceNatBgp() throws IOException {
    String r1 = "arista_source_nat_bgp_r1";
    String r2 = "arista_source_nat_bgp_r2";
    String r3 = "arista_source_nat_bgp_r3";
    Batfish batfish = getBatfishForConfigurationNames(r1, r2, r3);
    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    Table<String, String, FinalMainRib> ribs = batfish.loadDataPlane(snapshot).getRibs();

    // The eBGP peer and the iBGP next-hop-self peer learn the route, with the SVI's address as
    // next hop.
    Prefix loopback = Prefix.parse("192.0.2.1/32");
    for (String peer : ImmutableList.of(r2, r3)) {
      assertThat(
          peer,
          ribs.get(peer, DEFAULT_VRF_NAME).getRoutes(loopback),
          contains(hasNextHopIp(equalTo(Ip.parse("10.0.0.1")))));
    }
  }

  @Test
  void testBgpAlwaysCompareMedConversion() {
    Configuration c = parseConfig("arista_bgp_always_compare_med");
    assertThat(
        c.getDefaultVrf().getBgpProcess().getMedComparisonScope(),
        equalTo(MedComparisonScope.ALWAYS));
    assertThat(
        c.getVrfs().get("VRF2").getBgpProcess().getMedComparisonScope(),
        equalTo(MedComparisonScope.NEIGHBOR_AS_OR_CONFEDERATION));
    assertThat(
        c.getVrfs().get("VRF3").getBgpProcess().getMedComparisonScope(),
        equalTo(MedComparisonScope.NEIGHBOR_AS));
    // always-compare-med wins over bestpath med confed.
    assertThat(
        c.getVrfs().get("VRF4").getBgpProcess().getMedComparisonScope(),
        equalTo(MedComparisonScope.ALWAYS));
    // always-compare-med is modeled; bestpath med missing-as-worst is not.
    assertThat(
        parseVendorConfig("arista_bgp_always_compare_med").getWarnings().getParseWarnings(),
        contains(allOf(isTodo(), hasText(containsString("missing-as-worst")))));
  }

  @Test
  void testTopLevelBgpExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp");
    // Basic VRF config
    {
      AristaBgpVrf defaultVrf = config.getAristaBgp().getDefaultVrf();
      assertThat(defaultVrf.getAdvertiseInactive(), equalTo(Boolean.TRUE));
      assertThat(defaultVrf.getAlwaysCompareMed(), equalTo(Boolean.TRUE));
      assertTrue(defaultVrf.getShutdown());
      assertThat(defaultVrf.getRouterId(), equalTo(Ip.parse("1.2.3.4")));
      assertThat(defaultVrf.getKeepAliveTimer(), equalTo(3));
      assertThat(defaultVrf.getHoldTimer(), equalTo(9));
      assertThat(defaultVrf.getEbgpAdminDistance(), equalTo(300));
      assertThat(defaultVrf.getIbgpAdminDistance(), nullValue());
      assertThat(defaultVrf.getLocalAdminDistance(), nullValue());
      assertThat(defaultVrf.getDefaultMetric(), equalTo(100L));
      assertFalse(defaultVrf.getDefaultIpv4Unicast());
      assertThat(defaultVrf.getMaxPaths(), equalTo(2));
      assertThat(defaultVrf.getMaxPathsEcmp(), nullValue());
    }
    {
      String vrfName = "tenant_vrf";
      AristaBgpVrf vrf = config.getAristaBgp().getVrfs().get(vrfName);
      assertThat(vrf.getAdvertiseInactive(), nullValue());
      assertThat(vrf.getShutdown(), nullValue());
      assertThat(vrf.getRouterId(), equalTo(Ip.parse("5.6.7.8")));
      assertThat(vrf.getKeepAliveTimer(), equalTo(6));
      assertThat(vrf.getHoldTimer(), equalTo(18));
      assertThat(vrf.getEbgpAdminDistance(), equalTo(333));
      assertThat(vrf.getIbgpAdminDistance(), equalTo(400));
      assertThat(vrf.getLocalAdminDistance(), equalTo(500));
      assertTrue(vrf.getDefaultIpv4Unicast());
      assertThat(vrf.getMaxPaths(), equalTo(3));
      assertThat(vrf.getMaxPathsEcmp(), equalTo(2));
    }
    {
      String vrfName = "tenant2_vrf";
      AristaBgpVrf vrf = config.getAristaBgp().getVrfs().get(vrfName);
      assertThat(vrf.getAdvertiseInactive(), nullValue());
      assertTrue(vrf.getShutdown());
      assertThat(vrf.getRouterId(), nullValue());
    }
  }

  @Test
  void testBgpNeighborInterfaceExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_neighbor_interface");
    AristaBgpVrf vrf = config.getAristaBgp().getDefaultVrf();
    // Et99 was removed by `no neighbor interface`; Et50-51 added then removed by range;
    // Et2-3,Et5 expands the comma-separated range.
    assertThat(
        vrf.getInterfaceNeighbors().keySet(),
        containsInAnyOrder(
            "Ethernet1",
            "Ethernet2",
            "Ethernet3",
            "Ethernet5",
            "Ethernet6",
            "Ethernet8",
            "Ethernet9",
            "Ethernet3/1/1",
            "Ethernet4/1/1",
            "Ethernet5/1/1",
            "Ethernet100"));
    assertThat(vrf.getInterfaceNeighbors().get("Ethernet1").getPeerGroup(), equalTo("LEAVES"));
    assertThat(vrf.getInterfaceNeighbors().get("Ethernet1").getPeerFilter(), equalTo("PF_LEAVES"));
    assertThat(vrf.getInterfaceNeighbors().get("Ethernet1").getRemoteAs(), nullValue());
    assertThat(vrf.getInterfaceNeighbors().get("Ethernet2").getPeerGroup(), equalTo("LEAVES"));
    assertThat(vrf.getInterfaceNeighbors().get("Ethernet2").getPeerFilter(), nullValue());
    assertThat(vrf.getInterfaceNeighbors().get("Ethernet2").getRemoteAs(), equalTo(65999L));
    assertThat(vrf.getInterfaceNeighbors().get("Ethernet3").getRemoteAs(), equalTo(65999L));
    assertThat(vrf.getInterfaceNeighbors().get("Ethernet5").getRemoteAs(), equalTo(65999L));
    // elided-prefix comma list: prefix carries forward
    assertThat(vrf.getInterfaceNeighbors().get("Ethernet4/1/1").getRemoteAs(), equalTo(65999L));
    assertThat(vrf.getInterfaceNeighbors().get("Ethernet5/1/1").getPeerGroup(), equalTo("LEAVES"));
    assertThat(vrf.getInterfaceNeighbors().get("Ethernet6").getPeerGroup(), equalTo("SHUT"));

    AristaBgpVrf tenant = config.getAristaBgp().getVrfs().get("TENANT");
    assertThat(tenant.getInterfaceNeighbors().keySet(), containsInAnyOrder("Ethernet10"));

    // Parse-time warnings for bad prefix (`Xy1`) and too-large range (`Et200-2000`).
    assertThat(
        config.getWarnings().getParseWarnings(),
        hasItems(
            hasComment("Unrecognized interface name: Invalid interface name prefix: 'Xy'"),
            hasComment(
                "Interface range Ethernet[200,2000] exceeds 1000 entries; skipping this"
                    + " range.")));
  }

  @Test
  void testBgpNeighborInterfaceConversion() throws IOException {
    String hostname = "arista_bgp_neighbor_interface";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    Configuration c = parseConfig(hostname);
    Map<String, BgpUnnumberedPeerConfig> neighbors =
        c.getDefaultVrf().getBgpProcess().getInterfaceNeighbors();
    // Dropped: Et6 (inherits shutdown from SHUT), Et99 (removed by `no`),
    // Et100 (non-existent interface), Et9 (peer-group ISOLATED has no active AF
    // under `no bgp default ipv4-unicast`).
    assertThat(
        neighbors.keySet(),
        containsInAnyOrder(
            "Ethernet1",
            "Ethernet2",
            "Ethernet3",
            "Ethernet5",
            "Ethernet8",
            "Ethernet3/1/1",
            "Ethernet4/1/1",
            "Ethernet5/1/1"));
    BgpUnnumberedPeerConfig et1 = neighbors.get("Ethernet1");
    assertThat(et1.getPeerInterface(), equalTo("Ethernet1"));
    assertThat(et1.getLocalAs(), equalTo(65001L));
    assertThat(et1.getRemoteAsns(), equalTo(LongSpace.of(Range.closed(65100L, 65199L))));
    assertThat(et1.getGroup(), equalTo("LEAVES"));
    // `no bgp default ipv4-unicast` means v4 AF is null
    assertThat(et1.getIpv4UnicastAddressFamily(), nullValue());
    // EVPN inherited from peer-group LEAVES activate, send-community inherited too
    assertThat(et1.getEvpnAddressFamily(), notNullValue());
    assertThat(
        et1.getEvpnAddressFamily().getAddressFamilyCapabilities().getSendCommunity(),
        equalTo(true));
    BgpUnnumberedPeerConfig et2 = neighbors.get("Ethernet2");
    assertThat(et2.getRemoteAsns(), equalTo(LongSpace.of(65999L)));
    // Et8 has no remote-as and no peer-filter
    assertThat(neighbors.get("Ethernet8").getRemoteAsns(), equalTo(LongSpace.EMPTY));

    Map<String, BgpUnnumberedPeerConfig> tenantNeighbors =
        c.getVrfs().get("TENANT").getBgpProcess().getInterfaceNeighbors();
    assertThat(tenantNeighbors.keySet(), containsInAnyOrder("Ethernet10"));

    // Conversion-time warnings: non-existent interface (Et100) and no acceptable remote-as (Et8).
    assertThat(
        ccae,
        hasRedFlagWarning(
            hostname,
            containsString(
                "BGP interface neighbor Ethernet100 refers to a non-existent interface")));
    assertThat(
        ccae,
        hasRedFlagWarning(
            hostname,
            containsString(
                "No acceptable remote-as for BGP neighbor interface Ethernet8 in vrf default")));
  }

  @Test
  void testBgpNeighborInterfaceReferences() throws IOException {
    String hostname = "arista_bgp_neighbor_interface";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(ccae, hasNumReferrers(filename, BGP_PEER_GROUP, "LEAVES", 11));
    assertThat(ccae, hasNumReferrers(filename, BGP_PEER_GROUP, "SHUT", 1));
  }

  @Test
  void testAaaGroupServerParsing() {
    // Don't crash, and recognize every server line.
    parseConfig("arista_aaa_group_server");
  }

  @Test
  void testBgpNeighborPrefixListIpv6AddressFamily() throws IOException {
    String hostname = "arista_bgp_neighbor_prefix_list_ipv6_af";
    AristaConfiguration vc = parseVendorConfig(hostname);
    assertThat(vc.getWarnings().getParseWarnings(), empty());

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(ccae, hasNoUndefinedReferences());
  }

  @Test
  void testAristaOspfReferenceBandwidth() throws IOException {
    Configuration manual = parseConfig("aristaOspfCost");
    assertThat(
        manual.getDefaultVrf().getOspfProcesses().get("1").getReferenceBandwidth(), equalTo(3e6d));

    Configuration defaults = parseConfig("aristaOspfCostDefaults");
    assertThat(
        defaults.getDefaultVrf().getOspfProcesses().get("1").getReferenceBandwidth(),
        equalTo(getReferenceOspfBandwidth()));
  }

  @Test
  void testAristaOspfDefaultInterfaceCost() throws IOException {
    // When auto-cost reference-bandwidth is not configured, EOS uses a flat default cost of 10
    // for all interfaces, including loopbacks.
    Configuration c = parseConfig("arista_ospf_default_cost");
    assertThat(
        c.getAllInterfaces().get("Loopback0").getOspfSettings().getCost(),
        equalTo(OspfProcess.DEFAULT_INTERFACE_OSPF_COST));
    assertThat(
        c.getAllInterfaces().get("Ethernet1").getOspfSettings().getCost(),
        equalTo(OspfProcess.DEFAULT_INTERFACE_OSPF_COST));
    assertThat(c.getAllInterfaces().get("Ethernet2").getOspfSettings().getCost(), equalTo(42));
  }

  @Test
  void testIsisInterfaceEnable() throws IOException {
    // Interface-level "isis enable" makes the interface an active IS-IS interface, and
    // "isis passive" models it as passive. Both were previously dropped by the extractor.
    Configuration c = parseConfig("arista-isis");
    assertThat(c, hasInterface("Loopback0", hasIsis(hasLevel2(notNullValue()))));
    assertThat(c, hasInterface("Loopback1", hasIsis(hasLevel2(notNullValue()))));
    // Loopback2 has no interface-level IS-IS config, so it gets no IS-IS settings.
    assertThat(c, hasInterface("Loopback2", hasIsis(nullValue())));
  }

  @Test
  void testAristaOspfAutoCostInterfaceCost() throws IOException {
    // When auto-cost reference-bandwidth is configured, cost is computed from reference bandwidth.
    Configuration c = parseConfig("arista_ospf_auto_cost");
    assertThat(
        c.getDefaultVrf().getOspfProcesses().get("1").getReferenceBandwidth(), equalTo(100e6d));
    assertThat(
        c.getAllInterfaces().get("Loopback0").getOspfSettings().getCost(),
        equalTo(OspfProcess.DEFAULT_LOOPBACK_OSPF_COST));
    // auto-cost 100 (100 Mbps) / 1 Gbps Ethernet = cost 1 (computed by initInterfaceCosts)
    assertThat(c.getAllInterfaces().get("Ethernet1").getOspfSettings().getCost(), equalTo(1));
  }

  @Test
  void testAristaVsIosOspfRedistributeBgpSyntax() throws IOException {
    // Both an Arista and an IOS config contain these "redistribute bgp" lines in their OSPF setups:
    String l1 = "redistribute bgp";
    String l2 = "redistribute bgp route-map MAP";
    String l3 = "redistribute bgp 65100";
    String l4 = "redistribute bgp 65100 route-map MAP";
    String l5 = "redistribute bgp 65100 metric 10";
    /*
    Arista does not allow specification of an AS, while IOS requires it, and IOS allows setting
    metric and a few other settings where Arista does not (both allow route-maps). So:
    - First two lines should generate warnings on IOS but not Arista
    - Remaining lines should generate warnings on Arista but not IOS
    */
    String testrigName = "arista-vs-ios-warnings";
    String iosName = "ios-ospf-redistribute-bgp";
    String aristaName = "arista-ospf-redistribute-bgp";
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(
                    SNAPSHOTS_PREFIX + testrigName, ImmutableList.of(aristaName, iosName))
                .build(),
            _folder);
    batfish.getSettings().setDisableUnrecognized(false);
    ParseVendorConfigurationAnswerElement pvcae =
        batfish.loadParseVendorConfigurationAnswerElement(batfish.getSnapshot());
    assertThat(
        pvcae.getWarnings().get("configs/" + iosName).getParseWarnings(),
        contains(
            allOf(hasComment("This syntax is unrecognized"), hasText(containsString(l1))),
            allOf(hasComment("This syntax is unrecognized"), hasText(containsString(l2)))));
    assertThat(
        pvcae.getWarnings().get("configs/" + aristaName).getParseWarnings(),
        contains(
            allOf(hasComment("This syntax is unrecognized"), hasText(containsString(l3))),
            allOf(hasComment("This syntax is unrecognized"), hasText(containsString(l4))),
            allOf(hasComment("This syntax is unrecognized"), hasText(containsString(l5)))));
  }

  @Test
  void testAristaBgpDefaultOriginatePolicy() throws IOException {
    /*
      Snapshot contains two devices, arista-originator and ios-listener, configured with
      multiple BGP peerings between them. The peers in ios-listener are all in separate VRFs
      so that it is clear which peer each BGP route came from.

      All peers on the originator use an export route-map that denies everything, to prove
      that the default-originate route is not affected by the export route-map.

      There is another route-map on the originator, SET_RM, that prepends AS 1234 and adds
      communities 111:222 and 333:444.

      Peer 1 should export a default route with SET_RM's AS and communities:
        neighbor 10.1.1.2 default-originate route-map SET_RM
        neighbor 10.1.1.2 send-community

      Peer 2 should export a default route with SET_RM's AS, but not its communities:
        neighbor 10.2.2.2 default-originate route-map SET_RM

      Peer 3 should export a regular default route:
        neighbor 10.3.3.2 default-originate route-map UNDEFINED

      Peer 4 should also export a regular default route:
        neighbor 10.4.4.2 default-originate
    */
    String testrigName = "arista-bgp-default-originate";
    List<String> configurationNames = ImmutableList.of("arista-originator", "ios-listener");
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(SNAPSHOTS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);

    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    DataPlane dp = batfish.loadDataPlane(snapshot);

    // The route that each listener peer will receive if no attributes are modified
    // (except missing peer-specific nextHopIp and receivedFromIp)
    Bgpv4Route defaultOriginateRoute =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.ZERO)
            .setOriginatorIp(Ip.parse("1.1.1.1"))
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setSrcProtocol(RoutingProtocol.BGP)
            .setAsPath(AsPath.ofSingletonAsSets(1L))
            .setAdmin(20)
            .setLocalPreference(100)
            .build();
    {
      // Peer 1 (sets default-originate route-map SET_RM and configures send-community)
      Set<AbstractRoute> listenerRoutes = dp.getRibs().get("ios-listener", "VRF1").getRoutes();
      Ip peerIp = Ip.parse("10.1.1.1"); // local IP of originating peer
      Bgpv4Route expectedRoute =
          defaultOriginateRoute.toBuilder()
              .setAsPath(AsPath.ofSingletonAsSets(1L, 1234L))
              .setCommunities(
                  ImmutableSet.of(StandardCommunity.of(111, 222), StandardCommunity.of(333, 444)))
              .setNextHopIp(peerIp)
              .setReceivedFrom(ReceivedFromIp.of(peerIp))
              .build();
      assertThat(listenerRoutes, hasItem(equalTo(expectedRoute)));
    }
    {
      // Peer 2 (sets default-originate route-map SET_RM, does not configure send-community)
      Set<AbstractRoute> listenerRoutes = dp.getRibs().get("ios-listener", "VRF2").getRoutes();
      Ip peerIp = Ip.parse("10.2.2.1"); // local IP of originating peer
      Bgpv4Route expectedRoute =
          defaultOriginateRoute.toBuilder()
              .setAsPath(AsPath.ofSingletonAsSets(1L, 1234L))
              .setNextHopIp(peerIp)
              .setReceivedFrom(ReceivedFromIp.of(peerIp))
              .build();
      assertThat(listenerRoutes, hasItem(equalTo(expectedRoute)));
    }
    {
      // Peer 3 (sets default-originate route-map UNDEFINED)
      Set<AbstractRoute> listenerRoutes = dp.getRibs().get("ios-listener", "VRF3").getRoutes();
      Ip peerIp = Ip.parse("10.3.3.1"); // local IP of originating peer
      Bgpv4Route expectedRoute =
          defaultOriginateRoute.toBuilder()
              .setNextHopIp(peerIp)
              .setReceivedFrom(ReceivedFromIp.of(peerIp))
              .build();
      assertThat(listenerRoutes, hasItem(equalTo(expectedRoute)));
    }
    {
      // Peer 4 (sets default-originate without a route-map)
      Set<AbstractRoute> listenerRoutes = dp.getRibs().get("ios-listener", "VRF4").getRoutes();
      Ip peerIp = Ip.parse("10.4.4.1"); // local IP of originating peer
      Bgpv4Route expectedRoute =
          defaultOriginateRoute.toBuilder()
              .setNextHopIp(peerIp)
              .setReceivedFrom(ReceivedFromIp.of(peerIp))
              .build();
      assertThat(listenerRoutes, hasItem(equalTo(expectedRoute)));
    }
  }

  @Test
  void testBgpLocalAs() throws IOException {
    String testrigName = "arista-bgp-local-as";
    List<String> configurationNames = ImmutableList.of("r1", "r2");

    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(SNAPSHOTS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);
    Map<String, Configuration> configurations = batfish.loadConfigurations(batfish.getSnapshot());
    assertTrue(
        configurations.values().stream().allMatch(c -> c.getConfigurationFormat() == ARISTA));
    Map<Ip, Map<String, Set<String>>> ipOwners =
        batfish.getTopologyProvider().getInitialIpOwners(batfish.getSnapshot()).getIpVrfOwners();
    ValueGraph<BgpPeerConfigId, BgpSessionProperties> bgpTopology =
        BgpTopologyUtils.initBgpTopology(configurations, ipOwners, false, null).getGraph();

    // Edge one direction
    assertThat(
        bgpTopology
            .adjacentNodes(
                new BgpPeerConfigId("r1", DEFAULT_VRF_NAME, Prefix.parse("1.2.0.2/32"), false))
            .iterator()
            .next(),
        equalTo(new BgpPeerConfigId("r2", DEFAULT_VRF_NAME, Prefix.parse("1.2.0.1/32"), false)));

    // Edge the other direction
    assertThat(
        bgpTopology
            .adjacentNodes(
                new BgpPeerConfigId("r2", DEFAULT_VRF_NAME, Prefix.parse("1.2.0.1/32"), false))
            .iterator()
            .next(),
        equalTo(new BgpPeerConfigId("r1", DEFAULT_VRF_NAME, Prefix.parse("1.2.0.2/32"), false)));
  }

  @Test
  void testBgpMultipathRelax() throws IOException {
    String testrigName = "arista-bgp-multipath-relax";
    List<String> configurationNames = ImmutableList.of("arista_disabled", "arista_enabled");

    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(SNAPSHOTS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);
    Map<String, Configuration> configurations = batfish.loadConfigurations(batfish.getSnapshot());
    org.batfish.datamodel.BgpProcess aristaDisabled =
        configurations.get("arista_disabled").getDefaultVrf().getBgpProcess();
    org.batfish.datamodel.BgpProcess aristaEnabled =
        configurations.get("arista_enabled").getDefaultVrf().getBgpProcess();

    assertThat(
        aristaDisabled,
        hasMultipathEquivalentAsPathMatchMode(MultipathEquivalentAsPathMatchMode.EXACT_PATH));
    assertThat(
        aristaEnabled,
        hasMultipathEquivalentAsPathMatchMode(MultipathEquivalentAsPathMatchMode.PATH_LENGTH));

    assertThat(aristaDisabled, hasMultipathEbgp(false));
    assertThat(aristaEnabled, hasMultipathEbgp(false));
  }

  @Test
  void testBgpRedistribution() throws IOException {
    /*
     * Config contains three VRFs:
     * - Default VRF has connected route 5.5.5.0/24 and redistributes connected into BGP unconditionally
     * - VRF1 has static route 1.1.1.1/32 and redistributes static into BGP unconditionally
     * - VRF2 has static routes 1.1.1.1/32 and 2.2.2.2/32, and redistributes static into BGP with a
     *   route-map that only permits 1.1.1.1/32
     * - Both non-default VRFs' BGP RIBs should contain 1.1.1.1/32 as a local route.
     */
    String hostname = "bgp_redistribution";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    batfish.computeDataPlane(batfish.getSnapshot());
    DataPlane dp = batfish.loadDataPlane(batfish.getSnapshot());
    Prefix connectedPrefix = Prefix.parse("5.5.5.0/24");
    Prefix staticPrefix1 = Prefix.parse("1.1.1.1/32");
    Prefix staticPrefix2 = Prefix.parse("2.2.2.2/32");

    // Sanity check:
    // - Default VRF main RIB only has a connected route
    // - Both non-default VRFs' main RIBs should contain the static route to 1.1.1.1/32, and VRF2
    //   should also have 2.2.2.2/32
    Set<AbstractRoute> defaultVrfRoutes = dp.getRibs().get(hostname, DEFAULT_VRF_NAME).getRoutes();
    Set<AbstractRoute> vrf1Routes = dp.getRibs().get(hostname, "VRF1").getRoutes();
    Set<AbstractRoute> vrf2Routes = dp.getRibs().get(hostname, "VRF2").getRoutes();
    assertThat(
        defaultVrfRoutes,
        contains(allOf(hasPrefix(connectedPrefix), hasProtocol(RoutingProtocol.CONNECTED))));
    assertThat(
        vrf1Routes, contains(allOf(hasPrefix(staticPrefix1), hasProtocol(RoutingProtocol.STATIC))));
    assertThat(
        vrf2Routes,
        contains(
            allOf(hasPrefix(staticPrefix1), hasProtocol(RoutingProtocol.STATIC)),
            allOf(hasPrefix(staticPrefix2), hasProtocol(RoutingProtocol.STATIC))));

    // Both VRFs should have 1.1.1.1/32 in BGP (and not 2.2.2.2/32)
    int bgpAdmin =
        batfish
            .loadConfigurations(batfish.getSnapshot())
            .get(hostname)
            .getVrfs()
            .get("VRF1")
            .getBgpProcess()
            .getAdminCost(RoutingProtocol.BGP);
    Bgpv4Route bgpRouteDefaultVrf =
        Bgpv4Route.builder()
            .setNetwork(connectedPrefix)
            .setNonRouting(true)
            .setAdmin(bgpAdmin)
            .setLocalPreference(DEFAULT_LOCAL_PREFERENCE)
            .setNextHop(NextHopDiscard.instance())
            .setOriginType(OriginType.IGP)
            .setOriginMechanism(OriginMechanism.REDISTRIBUTE)
            .setOriginatorIp(Ip.parse("10.10.10.3"))
            .setProtocol(RoutingProtocol.BGP)
            .setReceivedFrom(ReceivedFromSelf.instance()) // indicates local origination
            .setSrcProtocol(RoutingProtocol.CONNECTED)
            .build();
    Bgpv4Route bgpRouteVrf1 =
        bgpRouteDefaultVrf.toBuilder()
            .setNetwork(staticPrefix1)
            .setOriginType(OriginType.INCOMPLETE)
            .setOriginatorIp(Ip.parse("10.10.10.1"))
            .setSrcProtocol(RoutingProtocol.STATIC)
            .setTag(0) // TODO: should redistribute static preserve tag?
            .build();
    Bgpv4Route bgpRouteVrf2 =
        bgpRouteVrf1.toBuilder().setOriginatorIp(Ip.parse("10.10.10.2")).build();
    Set<Bgpv4Route> vrf1BgpRoutes = dp.getBgpRoutes().get(hostname, "VRF1");
    Set<Bgpv4Route> vrf2BgpRoutes = dp.getBgpRoutes().get(hostname, "VRF2");
    Set<Bgpv4Route> defaultVrfBgpRoutes = dp.getBgpRoutes().get(hostname, DEFAULT_VRF_NAME);
    assertThat(vrf1BgpRoutes, contains(bgpRouteVrf1));
    assertThat(vrf2BgpRoutes, contains(bgpRouteVrf2));
    assertThat(defaultVrfBgpRoutes, contains(bgpRouteDefaultVrf));
  }

  @Test
  void testBgpRemovePrivateAs() throws IOException {
    String testrigName = "arista-bgp-remove-private-as";
    List<String> configurationNames = ImmutableList.of("r1", "r2", "r3");

    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(SNAPSHOTS_PREFIX + testrigName, configurationNames)
                .build(),
            _folder);

    // Check that 1.1.1.1/32 appears on r3
    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    assertTrue(
        batfish.loadConfigurations(snapshot).values().stream()
            .allMatch(c -> c.getConfigurationFormat() == ARISTA));
    Table<String, String, FinalMainRib> ribs = batfish.loadDataPlane(snapshot).getRibs();
    Set<AbstractRoute> r3Routes = ribs.get("r3", DEFAULT_VRF_NAME).getRoutes();
    Set<Prefix> r3Prefixes =
        r3Routes.stream().map(AbstractRoute::getNetwork).collect(Collectors.toSet());
    Prefix r1Loopback = Prefix.parse("1.1.1.1/32");
    assertTrue(r3Prefixes.contains(r1Loopback));

    // check that private AS is present in path in received 1.1.1.1/32 advert on r2
    Set<AbstractRoute> r2Routes = ribs.get("r2", DEFAULT_VRF_NAME).getRoutes();
    boolean r2HasPrivate =
        r2Routes.stream()
            .filter(r -> r.getNetwork().equals(r1Loopback))
            .flatMap(r -> ((Bgpv4Route) r).getAsPath().getAsSets().stream())
            .flatMap(asSet -> asSet.getAsns().stream())
            .anyMatch(AsPath::isPrivateAs);
    assertTrue(r2HasPrivate);

    // check that private AS is absent from path in received 1.1.1.1/32 advert on r3
    boolean r3HasPrivate =
        r3Routes.stream()
            .filter(a -> a.getNetwork().equals(r1Loopback))
            .flatMap(r -> ((Bgpv4Route) r).getAsPath().getAsSets().stream())
            .flatMap(asSet -> asSet.getAsns().stream())
            .anyMatch(AsPath::isPrivateAs);
    assertFalse(r3HasPrivate);
  }

  @Test
  void testAristaAdvertiseInactive() throws IOException {
    Configuration config = parseConfig("arista-advertise-inactive");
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
  void testAristaNoAdvertiseInactive() throws IOException {
    Configuration config = parseConfig("arista-no-advertise-inactive");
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

  /**
   * Ensure that Arista redistributes a static default route even though default-originate is not
   * explicitly specified in the config
   */
  @Test
  void testAristaDefaultRouteRedistribution() throws IOException {
    final String receiver = "ios_receiver";
    final String advertiser = "arista_advertiser";
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(
                    SNAPSHOTS_PREFIX + "arista-redistribute-default-route",
                    ImmutableList.of(advertiser, receiver))
                .build(),
            _folder);

    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.computeDataPlane(snapshot);
    Set<AbstractRoute> routes =
        batfish.loadDataPlane(snapshot).getRibs().get(receiver, DEFAULT_VRF_NAME).getRoutes();

    assertThat(
        routes,
        hasItem(
            OspfExternalType2Route.builder()
                .setNetwork(Prefix.ZERO)
                .setNextHop(NextHopInterface.of("GigabitEthernet1/0", Ip.parse("1.2.3.5")))
                .setArea(1)
                .setCostToAdvertiser(1)
                .setAdvertiser(advertiser)
                .setAdmin(110)
                .setMetric(1)
                .setLsaMetric(1)
                .build()));
  }

  @Test
  void testAristaDefaultSwitchPort() throws IOException {
    Configuration cUndeclared = parseConfig("eos_switchport_default_mode_undeclared");
    Configuration cDefaultAccess = parseConfig("eos_switchport_default_mode_access");
    Configuration cDefaultRouted = parseConfig("eos_switchport_default_mode_routed");

    String l0Name = "Loopback0";
    String e0Name = "Ethernet0/0";
    String e1Name = "Ethernet0/1";
    String e2Name = "Ethernet0/2";
    String e3Name = "Ethernet0/3";
    String e4Name = "Ethernet0/4";
    String p0Name = "Port-Channel0";

    Interface l0Undeclared = cUndeclared.getAllInterfaces().get(l0Name);
    Interface e0Undeclared = cUndeclared.getAllInterfaces().get(e0Name);
    Interface e1Undeclared = cUndeclared.getAllInterfaces().get(e1Name);
    Interface e2Undeclared = cUndeclared.getAllInterfaces().get(e2Name);
    Interface e3Undeclared = cUndeclared.getAllInterfaces().get(e3Name);
    Interface e4Undeclared = cUndeclared.getAllInterfaces().get(e4Name);
    Interface p0Undeclared = cUndeclared.getAllInterfaces().get(p0Name);

    Interface l0DefaultAccess = cDefaultAccess.getAllInterfaces().get(l0Name);
    Interface e0DefaultAccess = cDefaultAccess.getAllInterfaces().get(e0Name);
    Interface e1DefaultAccess = cDefaultAccess.getAllInterfaces().get(e1Name);
    Interface e2DefaultAccess = cDefaultAccess.getAllInterfaces().get(e2Name);
    Interface e3DefaultAccess = cDefaultAccess.getAllInterfaces().get(e3Name);
    Interface e4DefaultAccess = cDefaultAccess.getAllInterfaces().get(e4Name);
    Interface p0DefaultAccess = cDefaultAccess.getAllInterfaces().get(p0Name);

    Interface l0DefaultRouted = cDefaultRouted.getAllInterfaces().get(l0Name);
    Interface e0DefaultRouted = cDefaultRouted.getAllInterfaces().get(e0Name);
    Interface e1DefaultRouted = cDefaultRouted.getAllInterfaces().get(e1Name);
    Interface e2DefaultRouted = cDefaultRouted.getAllInterfaces().get(e2Name);
    Interface e3DefaultRouted = cDefaultRouted.getAllInterfaces().get(e3Name);
    Interface e4DefaultRouted = cDefaultRouted.getAllInterfaces().get(e4Name);
    Interface p0DefaultRouted = cDefaultRouted.getAllInterfaces().get(p0Name);

    assertThat(l0Undeclared, isSwitchport(false));
    assertThat(l0Undeclared, hasSwitchPortMode(SwitchportMode.NONE));
    assertThat(e0Undeclared, isSwitchport(true));
    assertThat(e0Undeclared, hasSwitchPortMode(SwitchportMode.ACCESS));
    assertThat(e1Undeclared, isSwitchport(true));
    assertThat(e1Undeclared, hasSwitchPortMode(SwitchportMode.ACCESS));
    assertThat(e2Undeclared, isSwitchport(true));
    assertThat(e2Undeclared, hasSwitchPortMode(SwitchportMode.ACCESS));
    assertThat(e3Undeclared, isSwitchport(false));
    assertThat(e3Undeclared, hasSwitchPortMode(SwitchportMode.NONE));
    assertThat(e4Undeclared, isSwitchport(true));
    assertThat(e4Undeclared, hasSwitchPortMode(SwitchportMode.TRUNK));
    assertThat(p0Undeclared, isSwitchport(true));
    assertThat(p0Undeclared, hasSwitchPortMode(SwitchportMode.ACCESS));

    assertThat(l0DefaultAccess, isSwitchport(false));
    assertThat(l0DefaultAccess, hasSwitchPortMode(SwitchportMode.NONE));
    assertThat(e0DefaultAccess, isSwitchport(true));
    assertThat(e0DefaultAccess, hasSwitchPortMode(SwitchportMode.ACCESS));
    assertThat(e1DefaultAccess, isSwitchport(true));
    assertThat(e1DefaultAccess, hasSwitchPortMode(SwitchportMode.ACCESS));
    assertThat(e2DefaultAccess, isSwitchport(true));
    assertThat(e2DefaultAccess, hasSwitchPortMode(SwitchportMode.ACCESS));
    assertThat(e3DefaultAccess, isSwitchport(false));
    assertThat(e3DefaultAccess, hasSwitchPortMode(SwitchportMode.NONE));
    assertThat(e4DefaultAccess, isSwitchport(true));
    assertThat(e4DefaultAccess, hasSwitchPortMode(SwitchportMode.TRUNK));
    assertThat(p0DefaultAccess, isSwitchport(true));
    assertThat(p0DefaultAccess, hasSwitchPortMode(SwitchportMode.ACCESS));

    assertThat(l0DefaultRouted, isSwitchport(false));
    assertThat(l0DefaultRouted, hasSwitchPortMode(SwitchportMode.NONE));
    assertThat(e0DefaultRouted, isSwitchport(false));
    assertThat(e0DefaultRouted, hasSwitchPortMode(SwitchportMode.NONE));
    assertThat(e1DefaultRouted, isSwitchport(true));
    assertThat(e1DefaultRouted, hasSwitchPortMode(SwitchportMode.ACCESS));
    assertThat(e2DefaultRouted, isSwitchport(true));
    assertThat(e2DefaultRouted, hasSwitchPortMode(SwitchportMode.ACCESS));
    assertThat(e3DefaultRouted, isSwitchport(false));
    assertThat(e3DefaultRouted, hasSwitchPortMode(SwitchportMode.NONE));
    assertThat(e4DefaultRouted, isSwitchport(true));
    assertThat(e4DefaultRouted, hasSwitchPortMode(SwitchportMode.TRUNK));
    assertThat(p0DefaultRouted, isSwitchport(false));
    assertThat(p0DefaultRouted, hasSwitchPortMode(SwitchportMode.NONE));
  }

  @Test
  void testIpAddressBeforeNoSwitchport() throws IOException {
    // IP address should be accepted on interfaces that ultimately have `no switchport`,
    // regardless of whether ip address appears before or after `no switchport` in the config.
    String hostname = "eos_ip_before_no_switchport";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    Configuration c = parseConfig(hostname);

    // Ethernet0/0: ip address BEFORE no switchport — should still get the address
    assertThat(c, hasInterface("Ethernet0/0", isSwitchport(false)));
    assertThat(c, hasInterface("Ethernet0/0", hasSwitchPortMode(SwitchportMode.NONE)));
    assertThat(
        c,
        hasInterface(
            "Ethernet0/0",
            hasAllAddresses(containsInAnyOrder(ConcreteInterfaceAddress.parse("10.0.0.0/31")))));

    // Ethernet0/1: no switchport BEFORE ip address — the normal order, should work
    assertThat(c, hasInterface("Ethernet0/1", isSwitchport(false)));
    assertThat(c, hasInterface("Ethernet0/1", hasSwitchPortMode(SwitchportMode.NONE)));
    assertThat(
        c,
        hasInterface(
            "Ethernet0/1",
            hasAllAddresses(containsInAnyOrder(ConcreteInterfaceAddress.parse("10.0.1.0/31")))));

    // Ethernet0/2: ip address + secondary BEFORE no switchport — both should be assigned
    assertThat(c, hasInterface("Ethernet0/2", isSwitchport(false)));
    assertThat(c, hasInterface("Ethernet0/2", hasSwitchPortMode(SwitchportMode.NONE)));
    assertThat(
        c,
        hasInterface(
            "Ethernet0/2",
            hasAllAddresses(
                containsInAnyOrder(
                    ConcreteInterfaceAddress.parse("10.0.2.0/31"),
                    ConcreteInterfaceAddress.parse("10.0.2.2/31")))));

    // Ethernet0/3: switchport stays (no `no switchport`) — ip address should NOT be assigned
    assertThat(c, hasInterface("Ethernet0/3", isSwitchport(true)));
    assertThat(c, hasInterface("Ethernet0/3", hasSwitchPortMode(SwitchportMode.ACCESS)));
    assertThat(c, hasInterface("Ethernet0/3", hasAllAddresses(empty())));
    assertThat(
        ccae,
        hasRedFlagWarning(
            hostname, containsString("Ignoring IP address for switchport interface Ethernet0/3")));
  }

  @Test
  void testAristaDynamicSourceNat() throws IOException {
    Configuration c = parseConfig("arista-dynamic-source-nat");
    Interface iface = c.getAllInterfaces().get("Ethernet1");
    assertThat(iface.getIncomingTransformation(), nullValue());
    assertThat(
        iface.getOutgoingTransformation(),
        equalTo(
            when(permittedByAcl("acl1"))
                .apply(assignSourceIp(Ip.parse("1.1.1.1"), Ip.parse("1.1.1.2")))
                .build()));

    iface = c.getAllInterfaces().get("Ethernet2");
    assertThat(iface.getIncomingTransformation(), nullValue());
    assertThat(
        iface.getOutgoingTransformation(),
        equalTo(
            when(permittedByAcl("acl1"))
                .apply(assignSourceIp(Ip.parse("1.1.1.1"), Ip.parse("1.1.1.2")))
                .setOrElse(
                    when(permittedByAcl("acl2"))
                        .apply(assignSourceIp(Ip.parse("2.2.2.2"), Ip.parse("2.2.2.3")))
                        .build())
                .build()));

    iface = c.getAllInterfaces().get("Ethernet3");
    assertThat(iface.getIncomingTransformation(), nullValue());
    assertThat(
        iface.getOutgoingTransformation(),
        equalTo(
            when(permittedByAcl("acl1"))
                // due to the subnet mask, shift the pool IPs to avoid network/bcast IPs.
                .apply(assignSourceIp(Ip.parse("2.0.0.1"), Ip.parse("2.0.0.6")))
                .build()));

    iface = c.getAllInterfaces().get("Ethernet4");
    assertThat(iface.getIncomingTransformation(), nullValue());
    assertThat(
        iface.getOutgoingTransformation(),
        equalTo(
            when(permittedByAcl("acl1"))
                // overload rule, so use the interface IP
                .apply(assignSourceIp(Ip.parse("8.8.8.8"), Ip.parse("8.8.8.8")))
                .build()));

    iface = c.getAllInterfaces().get("Ethernet5");
    assertThat(iface.getIncomingTransformation(), nullValue());
    assertThat(iface.getOutgoingTransformation(), nullValue());
  }

  /**
   * Test that static source NAT works as expected. A flow originates from r1[loopback0] with srcIp
   * 8.8.8.8, gets routed towards r2[Ethernet1] via connected route, is src-natted to 9.9.9.9 on the
   * way out. It should be accepted at r2[Ethernet1].
   *
   * <p>The reverse flow should start out from 1.0.0.1 -> 9.9.9.9, be dest-natted on the way back
   * in, rewritten to 8.8.8.8 at r1[Ethernet1], and then accepted.
   */
  @Test
  void testStaticSourceNatE2e() throws IOException {
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(
                    SNAPSHOTS_PREFIX + "nat-source-static", ImmutableList.of("r1", "r2"))
                .build(),
            _folder);
    NetworkSnapshot snapshot = batfish.getSnapshot();
    assertThat(batfish.loadConfigurations(snapshot), hasKeys("r1", "r2"));

    batfish.computeDataPlane(snapshot);

    Flow testFlow =
        Flow.builder()
            .setIngressNode("r1")
            .setIngressVrf("default")
            .setSrcIp(Ip.parse("8.8.8.8"))
            .setDstIp(Ip.parse("1.0.0.1"))
            .build();
    TraceAndReverseFlow tarf =
        getOnlyElement(
            batfish
                .getTracerouteEngine(snapshot)
                .computeTracesAndReverseFlows(ImmutableSet.of(testFlow), false)
                .get(testFlow));
    assertThat(tarf.getTrace().getDisposition(), equalTo(FlowDisposition.ACCEPTED));
    assertThat(tarf.getReverseFlow(), hasDstIp(Ip.parse("9.9.9.9")));

    TraceAndReverseFlow reverseTarf =
        getOnlyElement(
            batfish
                .getTracerouteEngine(snapshot)
                .computeTracesAndReverseFlows(ImmutableSet.of(tarf.getReverseFlow()), false)
                .get(tarf.getReverseFlow()));
    assertThat(reverseTarf.getTrace().getDisposition(), equalTo(FlowDisposition.ACCEPTED));
    assertThat(reverseTarf.getReverseFlow(), hasSrcIp(Ip.parse("8.8.8.8")));
  }

  @Test
  void testStaticRouteExtraction() throws IOException {
    AristaConfiguration c = parseVendorConfig("static_route");
    assertThat(c.getVrfs(), hasKeys(DEFAULT_VRF_NAME, "VRF"));
    Map<Prefix, StaticRouteManager> statics = c.getVrfs().get(DEFAULT_VRF_NAME).getStaticRoutes();
    assertThat(
        statics,
        hasKeys(
            Prefix.parse("1.1.1.1/32"),
            Prefix.parse("2.2.2.2/32"),
            Prefix.parse("3.3.3.3/32"),
            Prefix.parse("4.4.4.4/32"),
            Prefix.parse("6.6.6.6/32"),
            Prefix.parse("7.7.7.7/32"),
            Prefix.parse("8.8.8.8/32"),
            Prefix.parse("9.9.9.9/32"),
            Prefix.parse("11.11.11.11/32"),
            Prefix.parse("13.13.13.13/32")));
    {
      StaticRouteManager srm = statics.get(Prefix.parse("1.1.1.1/32"));
      assertThat(
          srm.getVariants(), contains(new StaticRoute(new NextHop(null, null, true), null, false)));
    }
    {
      StaticRouteManager srm = statics.get(Prefix.parse("2.2.2.2/32"));
      assertThat(
          srm.getVariants(),
          contains(new StaticRoute(new NextHop("Ethernet1", null, false), null, false)));
    }
    {
      StaticRouteManager srm = statics.get(Prefix.parse("3.3.3.3/32"));
      assertThat(
          srm.getVariants(),
          containsInAnyOrder(
              new StaticRoute(new NextHop("Ethernet1", null, false), null, false),
              new StaticRoute(new NextHop("Ethernet2", null, false), null, false)));
    }
    {
      StaticRouteManager srm = statics.get(Prefix.parse("4.4.4.4/32"));
      assertThat(
          srm.getVariants(),
          containsInAnyOrder(
              new StaticRoute(new NextHop("Ethernet1", null, false), null, false),
              new StaticRoute(new NextHop("Ethernet1", null, false), 7, false)));
    }
    {
      StaticRouteManager srm = statics.get(Prefix.parse("6.6.6.6/32"));
      assertThat(
          srm.getVariants(),
          containsInAnyOrder(
              new StaticRoute(
                  new NextHop("Ethernet1", Ip.parse("99.99.99.99"), false), null, false)));
    }
    {
      StaticRouteManager srm = statics.get(Prefix.parse("7.7.7.7/32"));
      assertThat(
          srm.getVariants(),
          contains(
              new StaticRoute(
                  new NextHop("Ethernet1", Ip.parse("99.99.99.99"), false), null, false)));
    }
    {
      StaticRouteManager srm = statics.get(Prefix.parse("8.8.8.8/32"));
      assertThat(
          srm.getVariants(),
          containsInAnyOrder(
              new StaticRoute(new NextHop("Ethernet1", null, false), null, false),
              new StaticRoute(new NextHop("Ethernet2", null, false), null, false)));
    }
    {
      StaticRouteManager srm = statics.get(Prefix.parse("9.9.9.9/32"));
      assertThat(
          srm.getVariants(), contains(new StaticRoute(new NextHop(null, null, true), null, false)));
    }
    {
      StaticRouteManager srm = statics.get(Prefix.parse("11.11.11.11/32"));
      assertThat(
          srm.getVariants(),
          contains(new StaticRoute(new NextHop("Ethernet1", null, false), null, false)));
    }
    {
      StaticRouteManager srm = statics.get(Prefix.parse("13.13.13.13/32"));
      assertThat(
          srm.getVariants(),
          contains(new StaticRoute(new NextHop(null, Ip.parse("1.1.1.1"), false), null, true)));
    }

    Map<Prefix, StaticRouteManager> vrfStatics = c.getVrfs().get("VRF").getStaticRoutes();
    assertThat(vrfStatics, aMapWithSize(2));
    {
      StaticRouteManager srm = vrfStatics.get(Prefix.parse("1.1.1.1/32"));
      assertThat(
          srm.getVariants(),
          contains(new StaticRoute(new NextHop("Ethernet1", null, false), null, false)));
    }
    {
      StaticRouteManager srm = vrfStatics.get(Prefix.parse("5.5.5.5/32"));
      assertThat(
          srm.getVariants(),
          contains(new StaticRoute(new NextHop(null, Ip.parse("1.2.3.4"), false), null, false)));
    }
  }

  @Test
  void testStaticRouteEgressVrfExtraction() {
    AristaConfiguration c = parseVendorConfig("static_route_egress_vrf");
    Map<Prefix, StaticRouteManager> statics = c.getVrfs().get("A").getStaticRoutes();
    assertThat(
        statics,
        hasKeys(
            Prefix.parse("10.9.0.0/24"),
            Prefix.parse("10.9.1.0/24"),
            Prefix.parse("10.9.3.0/24"),
            Prefix.parse("10.9.4.0/24")));
    assertThat(
        statics.get(Prefix.parse("10.9.0.0/24")).getVariants(),
        contains(
            new StaticRoute(new NextHop(null, Ip.parse("10.0.2.2"), false, "B"), null, false)));
    assertThat(
        statics.get(Prefix.parse("10.9.3.0/24")).getVariants(),
        contains(new StaticRoute(new NextHop(null, Ip.parse("10.0.1.2"), false), null, false)));
  }

  @Test
  void testStaticRouteEgressVrfConversion() {
    Configuration c = parseConfig("static_route_egress_vrf");
    org.batfish.datamodel.StaticRoute.Builder route =
        org.batfish.datamodel.StaticRoute.builder().setAdmin(1).setTag(0);
    assertThat(
        c.getVrfs().get("A").getStaticRoutes(),
        containsInAnyOrder(
            route.setNetwork(Prefix.parse("10.9.0.0/24")).setNextHop(NextHopVrf.of("B")).build(),
            route.setNetwork(Prefix.parse("10.9.1.0/24")).setNextHop(NextHopVrf.of("B")).build(),
            route
                .setNetwork(Prefix.parse("10.9.3.0/24"))
                .setNextHop(NextHopIp.of(Ip.parse("10.0.1.2")))
                .build(),
            route
                .setNetwork(Prefix.parse("10.9.4.0/24"))
                .setNextHop(NextHopInterface.of("Ethernet2", Ip.parse("10.0.2.2")))
                .build()));
    assertThat(
        c.getDefaultVrf().getStaticRoutes(),
        contains(
            route.setNetwork(Prefix.parse("10.9.5.0/24")).setNextHop(NextHopVrf.of("B")).build()));
    assertThat(
        c.getVrfs().get("B").getStaticRoutes(),
        contains(
            route
                .setNetwork(Prefix.parse("10.9.6.0/24"))
                .setNextHop(NextHopVrf.of(DEFAULT_VRF_NAME))
                .build()));
  }

  @Test
  void testStaticRouteConversion() throws IOException {
    Configuration c = parseConfig("static_route");
    assertThat(c.getVrfs(), hasKeys(DEFAULT_VRF_NAME, "VRF"));
    Set<org.batfish.datamodel.StaticRoute> statics =
        c.getVrfs().get(DEFAULT_VRF_NAME).getStaticRoutes();
    org.batfish.datamodel.StaticRoute baseRoute =
        org.batfish.datamodel.StaticRoute.builder()
            .setAdmin(1)
            .setNetwork(Prefix.parse("1.1.1.1/32"))
            .setNextHop(NextHopDiscard.instance())
            .setTag(0)
            .build();
    assertThat(
        statics,
        contains(
            baseRoute,
            baseRoute.toBuilder()
                .setNetwork(Prefix.parse("2.2.2.2/32"))
                .setNextHop(NextHopInterface.of("Ethernet1"))
                .build(),
            baseRoute.toBuilder()
                .setNetwork(Prefix.parse("3.3.3.3/32"))
                .setNextHop(NextHopInterface.of("Ethernet1"))
                .setTag(5)
                .build(),
            baseRoute.toBuilder()
                .setNetwork(Prefix.parse("3.3.3.3/32"))
                .setNextHop(NextHopInterface.of("Ethernet2"))
                .setTag(5)
                .build(),
            baseRoute.toBuilder()
                .setNetwork(Prefix.parse("4.4.4.4/32"))
                .setNextHop(NextHopInterface.of("Ethernet1"))
                .build(),
            baseRoute.toBuilder()
                .setNetwork(Prefix.parse("4.4.4.4/32"))
                .setNextHop(NextHopInterface.of("Ethernet1"))
                .setAdmin(7)
                .build(),
            baseRoute.toBuilder()
                .setNetwork(Prefix.parse("6.6.6.6/32"))
                .setNextHop(NextHopInterface.of("Ethernet1", Ip.parse("99.99.99.99")))
                .build(),
            baseRoute.toBuilder()
                .setNetwork(Prefix.parse("7.7.7.7/32"))
                .setNextHop(NextHopInterface.of("Ethernet1", Ip.parse("99.99.99.99")))
                .build(),
            baseRoute.toBuilder()
                .setNetwork(Prefix.parse("8.8.8.8/32"))
                .setNextHop(NextHopInterface.of("Ethernet1"))
                .build(),
            baseRoute.toBuilder()
                .setNetwork(Prefix.parse("8.8.8.8/32"))
                .setNextHop(NextHopInterface.of("Ethernet2"))
                .build(),
            baseRoute.toBuilder()
                .setNetwork(Prefix.parse("9.9.9.9/32"))
                .setNextHop(NextHopDiscard.instance())
                .build(),
            baseRoute.toBuilder()
                .setNetwork(Prefix.parse("11.11.11.11/32"))
                .setNextHop(NextHopInterface.of("Ethernet1"))
                .build(),
            baseRoute.toBuilder()
                .setNetwork(Prefix.parse("13.13.13.13/32"))
                .setNextHop(NextHopIp.of(Ip.parse("1.1.1.1")))
                .build()));

    Set<org.batfish.datamodel.StaticRoute> vrfStatics = c.getVrfs().get("VRF").getStaticRoutes();
    assertThat(
        vrfStatics,
        contains(
            baseRoute.toBuilder().setNextHop(NextHopInterface.of("Ethernet1")).build(),
            baseRoute.toBuilder()
                .setNetwork(Prefix.parse("5.5.5.5/32"))
                .setNextHop(NextHopIp.of(Ip.parse("1.2.3.4")))
                .build()));
  }

  @Test
  void testAristaBanner() throws IOException {
    Configuration c = parseConfig("eos_banner");
    Map<String, String> banners = c.getVendorFamily().getCisco().getBanners();
    assertThat(banners.get("login"), equalTo("Some text\nEOF not alone\n"));
    assertThat(banners.get("exec"), equalTo("here is an exec banner\n"));
    assertThat(banners.get("motd"), equalTo("A pithy quote.\n"));
  }

  @Test
  void testArista100gfullInterface() throws IOException {
    Configuration c = parseConfig("arista100gfull");
    assertThat(
        c,
        hasInterface(
            "Ethernet1/1",
            hasAllAddresses(containsInAnyOrder(ConcreteInterfaceAddress.parse("10.20.0.3/31")))));
  }

  @Test
  void testAristaSubinterfaceMtu() throws IOException {
    Configuration c = parseConfig("aristaInterface");

    assertThat(c, hasInterface("Ethernet3/2/1.4", hasMtu(9000)));
  }

  @Test
  void testAggregateAddressExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_aggregate_address");
    {
      AristaBgpAggregateNetwork agg =
          config.getAristaBgp().getDefaultVrf().getV4aggregates().get(Prefix.parse("1.2.33.0/24"));
      assertTrue(agg.getAdvertiseOnly());
      assertTrue(agg.getAsSet());
      assertTrue(agg.getSummaryOnly());
      assertThat(agg.getAttributeMap(), equalTo("ATTR_MAP"));
      assertThat(agg.getMatchMap(), equalTo("MATCH_MAP"));
    }
    {
      AristaBgpAggregateNetwork agg =
          config.getAristaBgp().getDefaultVrf().getV4aggregates().get(Prefix.parse("1.2.44.0/24"));
      assertThat(agg.getAdvertiseOnly(), nullValue());
      assertThat(agg.getAsSet(), nullValue());
      assertTrue(agg.getSummaryOnly());
      assertThat(agg.getAttributeMap(), nullValue());
      assertThat(agg.getMatchMap(), nullValue());
    }
    {
      AristaBgpAggregateNetwork agg =
          config.getAristaBgp().getDefaultVrf().getV4aggregates().get(Prefix.parse("1.2.55.0/24"));
      assertThat(agg, notNullValue());
    }
    {
      AristaBgpAggregateNetwork agg =
          config
              .getAristaBgp()
              .getDefaultVrf()
              .getV6aggregates()
              .get(Prefix6.parse("2001:0db8:85a3:0000:0000:8a2e:0370::/112"));
      assertThat(agg.getAdvertiseOnly(), nullValue());
      assertThat(agg.getAsSet(), nullValue());
      assertThat(agg.getSummaryOnly(), equalTo(true));
      assertThat(agg.getAttributeMap(), nullValue());
      assertThat(agg.getMatchMap(), nullValue());
    }
    {
      AristaBgpAggregateNetwork agg =
          config
              .getAristaBgp()
              .getVrfs()
              .get("FOO")
              .getV4aggregates()
              .get(Prefix.parse("5.6.7.0/24"));
      assertTrue(agg.getAsSet());
    }
    {
      AristaBgpAggregateNetwork agg =
          config
              .getAristaBgp()
              .getVrfs()
              .get("FOO")
              .getV6aggregates()
              .get(Prefix6.parse("2001:0db8:85a3:0000:0000:8a2e:0370::/112"));
      assertThat(agg.getAdvertiseOnly(), nullValue());
      assertThat(agg.getAsSet(), nullValue());
      assertThat(agg.getSummaryOnly(), nullValue());
      assertThat(agg.getAttributeMap(), equalTo("ATTR_MAP6"));
      assertThat(agg.getMatchMap(), nullValue());
    }
  }

  @Test
  void testAggregateAddressConversion() {
    Configuration c = parseConfig("arista_bgp_aggregate_address");

    // default vrf
    Map<Prefix, BgpAggregate> defaultVrfAggs = c.getDefaultVrf().getBgpProcess().getAggregates();
    assertThat(defaultVrfAggs, aMapWithSize(3)); // ipv6 aggregate is not converted
    assertThat(
        defaultVrfAggs,
        hasEntry(
            Prefix.parse("1.2.33.0/24"),
            // advertise-only => installInMainRib=false
            // TODO: Support as-set and match-map
            BgpAggregate.of(
                Prefix.parse("1.2.33.0/24"),
                SUMMARY_ONLY_SUPPRESSION_POLICY_NAME,
                null,
                "~BGP_AGGREGATE_ATTRIBUTE_MAP:ATTR_MAP~",
                false,
                BgpAggregate.AsPathMode.COMMON_SEQUENCE)));
    assertThat(
        defaultVrfAggs,
        hasEntry(
            Prefix.parse("1.2.44.0/24"),
            BgpAggregate.of(
                Prefix.parse("1.2.44.0/24"),
                SUMMARY_ONLY_SUPPRESSION_POLICY_NAME,
                null,
                "~BGP_AGGREGATE_ATTRIBUTE_MAP:null~",
                true,
                BgpAggregate.AsPathMode.COMMON_SEQUENCE)));
    assertThat(
        defaultVrfAggs,
        hasEntry(
            Prefix.parse("1.2.55.0/24"),
            BgpAggregate.of(
                Prefix.parse("1.2.55.0/24"),
                null,
                null,
                "~BGP_AGGREGATE_ATTRIBUTE_MAP:null~",
                true,
                BgpAggregate.AsPathMode.COMMON_SEQUENCE)));

    // vrf FOO
    Map<Prefix, BgpAggregate> vrfFooAggs = c.getVrfs().get("FOO").getBgpProcess().getAggregates();
    assertThat(vrfFooAggs, aMapWithSize(1)); // ipv6 aggregate is not converted
    assertThat(
        vrfFooAggs,
        hasEntry(
            Prefix.parse("5.6.7.0/24"),
            // TODO Support as-set
            BgpAggregate.of(
                Prefix.parse("5.6.7.0/24"),
                null,
                null,
                "~BGP_AGGREGATE_ATTRIBUTE_MAP:null~",
                true,
                BgpAggregate.AsPathMode.COMMON_SEQUENCE)));
  }

  @Test
  void testBgpAggregateGeneration() throws IOException {
    /*
     * Config has static routes:
     * - 10.10.1.0/24
     * - 10.11.0.0/16
     * - 10.11.1.0/24
     * - 10.12.0.0/16 with admin distance 254
     * - 10.12.1.0/24
     * - 10.13.0.0/16 with admin distance 199
     * - 10.13.1.0/24
     *
     * And BGP aggregates:
     * - 10.10.0.0/16: Generated since there is a more specific static route
     * - 10.11.0.0/16: Not generated because there is a better static route for same prefix
     * - 10.12.0.0/16: Generated; the static route with same prefix has worse admin distance
     * - 10.13.0.0/16: Not generated because there is a better static route (local admin = 200)
     *
     * BGP does NOT redistribute static routes; Arista generates aggregates from main RIB.
     */
    String hostname = "bgp_aggregate_generation";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    batfish.computeDataPlane(batfish.getSnapshot());
    DataPlane dp = batfish.loadDataPlane(batfish.getSnapshot());

    // Sanity check: static routes were created
    Set<AbstractRoute> mainRibRoutes = dp.getRibs().get(hostname, DEFAULT_VRF_NAME).getRoutes();
    assertThat(
        mainRibRoutes.stream().filter(r -> r instanceof org.batfish.datamodel.StaticRoute).count(),
        equalTo(6L));

    Set<Bgpv4Route> bgpRibRoutes = dp.getBgpRoutes().get(hostname, DEFAULT_VRF_NAME);
    assertThat(
        bgpRibRoutes,
        containsInAnyOrder(
            hasPrefix(Prefix.parse("10.10.0.0/16")), hasPrefix(Prefix.parse("10.12.0.0/16"))));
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
    String hostname = "bgp_aggregate";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    batfish.computeDataPlane(batfish.getSnapshot());
    DataPlane dp = batfish.loadDataPlane(batfish.getSnapshot());
    int localAdmin =
        batfish
            .loadConfigurations(batfish.getSnapshot())
            .get(hostname)
            .getDefaultVrf()
            .getBgpProcess()
            .getLocalAdminCost();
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
            .setAdmin(localAdmin)
            .setLocalPreference(DEFAULT_LOCAL_PREFERENCE)
            .setNextHop(NextHopDiscard.instance())
            .setOriginatorIp(routerId)
            .setOriginMechanism(OriginMechanism.REDISTRIBUTE)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setReceivedFrom(ReceivedFromSelf.instance()) // indicates local origination
            .setSrcProtocol(RoutingProtocol.STATIC)
            .setTag(0) // TODO: should redistribute static preserve tag?
            .build();
    Bgpv4Route localRoute2 = localRoute1.toBuilder().setNetwork(staticPrefix2).build();
    Bgpv4Route localRoute3 = localRoute1.toBuilder().setNetwork(staticPrefix3).build();
    Bgpv4Route localRoute4 = localRoute1.toBuilder().setNetwork(staticPrefix4).build();
    Bgpv4Route localRoute5 = localRoute1.toBuilder().setNetwork(staticPrefix5).build();
    Bgpv4Route aggRoute1 =
        Bgpv4Route.builder()
            .setNetwork(aggPrefix1)
            .setAdmin(localAdmin)
            .setLocalPreference(100)
            .setNextHop(NextHopDiscard.instance())
            .setOriginatorIp(routerId)
            .setOriginMechanism(OriginMechanism.GENERATED)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.AGGREGATE)
            .setReceivedFrom(ReceivedFromSelf.instance()) // indicates local origination
            .setSrcProtocol(RoutingProtocol.AGGREGATE)
            .setWeight(0)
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
  void testBgpAggregateAdvertiseOnly() throws IOException {
    /*
     * Config has static routes 1.1.1.0/24 and 2.2.2.0/24 redistributed into BGP, and aggregates:
     * - 1.1.0.0/16 advertise-only
     * - 2.2.0.0/16 summary-only advertise-only
     *
     * advertise-only means each aggregate is generated in the BGP RIB (for advertisement to peers)
     * but is NOT installed in the main RIB.
     */
    String hostname = "bgp_aggregate_advertise_only";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    batfish.computeDataPlane(batfish.getSnapshot());
    DataPlane dp = batfish.loadDataPlane(batfish.getSnapshot());

    Prefix aggPrefix1 = Prefix.parse("1.1.0.0/16");
    Prefix aggPrefix2 = Prefix.parse("2.2.0.0/16");

    // Both aggregates are generated in the BGP RIB.
    Set<Bgpv4Route> bgpRibRoutes = dp.getBgpRoutes().get(hostname, Configuration.DEFAULT_VRF_NAME);
    assertThat(bgpRibRoutes, hasItem(hasPrefix(aggPrefix1)));
    assertThat(bgpRibRoutes, hasItem(hasPrefix(aggPrefix2)));

    // Neither aggregate is installed in the main RIB (advertise-only).
    Set<AbstractRoute> mainRibRoutes =
        dp.getRibs().get(hostname, Configuration.DEFAULT_VRF_NAME).getRoutes();
    assertThat(mainRibRoutes, not(hasItem(hasPrefix(aggPrefix1))));
    assertThat(mainRibRoutes, not(hasItem(hasPrefix(aggPrefix2))));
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
              .setOriginType(OriginType.INCOMPLETE)
              .setProtocol(RoutingProtocol.AGGREGATE)
              .setReceivedFrom(ReceivedFromSelf.instance()) // indicates local origination
              .setSrcProtocol(RoutingProtocol.AGGREGATE)
              .setWeight(0)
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
  void testBgpAggregateVrfSummaryOnly() throws IOException {
    /*
     * Snapshot contains c1, c2, and c3. All BGP sessions on c2 live in vrf vxlan_public under
     * router bgp with an asdot AS (65166.10010 = 4270728986; c1 peers with it in asdot notation,
     * c3 in asplain). c1 redistributes static routes 10.1.1.96/27 and 10.1.1.98/32 into BGP and
     * advertises them to c2. c2 has `aggregate-address 0.0.0.0/0 summary-only advertise-only` in
     * the vrf, so every learned route is a suppressed contributor of the default-route aggregate.
     * c3 must receive ONLY the aggregate.
     */
    String snapshotName = "bgp-agg-vrf-summary-only";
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

    Prefix learnedPrefix1 = Prefix.parse("10.1.1.96/27");
    Prefix learnedPrefix2 = Prefix.parse("10.1.1.98/32");
    {
      // c2's vrf BGP RIB has the learned contributors and the activated aggregate.
      Set<Bgpv4Route> bgpRibRoutes = dp.getBgpRoutes().get(c2, "vxlan_public");
      assertThat(
          bgpRibRoutes,
          containsInAnyOrder(
              hasPrefix(learnedPrefix1), hasPrefix(learnedPrefix2), hasPrefix(Prefix.ZERO)));
    }
    {
      // c3 receives only the aggregate; both contributors are suppressed VRF-wide.
      Set<Bgpv4Route> bgpRibRoutes = dp.getBgpRoutes().get(c3, Configuration.DEFAULT_VRF_NAME);
      assertThat(bgpRibRoutes, containsInAnyOrder(hasPrefix(Prefix.ZERO)));
    }
  }

  @Test
  void testAllowedVlans() throws IOException {
    Configuration c = parseConfig("eos-allowed-vlans");

    assertThat(
        c.getAllInterfaces().get("Port-Channel1").getAllowedVlans(),
        equalTo(IntegerSpace.of(Range.closed(1, 2))));
    assertThat(
        c.getAllInterfaces().get("Port-Channel2").getAllowedVlans(),
        equalTo(IntegerSpace.of(Range.closed(2, 3))));
    assertThat(
        c.getAllInterfaces().get("Port-Channel3").getAllowedVlans(), equalTo(IntegerSpace.EMPTY));
    assertThat(
        c.getAllInterfaces().get("Port-Channel4").getAllowedVlans(), equalTo(IntegerSpace.EMPTY));
    assertThat(
        c.getAllInterfaces().get("Port-Channel5").getAllowedVlans(),
        equalTo(IntegerSpace.of(Range.closed(1, 4094))));
    assertThat(
        c.getAllInterfaces().get("Port-Channel6").getAllowedVlans(),
        equalTo(IntegerSpace.builder().including(1, 3, 4).build()));
    assertThat(c.getAllInterfaces().get("Port-Channel7").getAllowedVlans(), equalTo(ALL_VLANS));
    assertThat(
        c.getAllInterfaces().get("Port-Channel8").getAllowedVlans(),
        equalTo(IntegerSpace.builder().including(ALL_VLANS).excluding(7).build()));
    assertThat(c.getAllInterfaces().get("Port-Channel9").getAllowedVlans(), equalTo(ALL_VLANS));
    assertThat(c.getAllInterfaces().get("Port-Channel10").getAllowedVlans(), equalTo(ALL_VLANS));
  }

  @Test
  void testAsPathAccessListExtraction() {
    AristaConfiguration c = parseVendorConfig("as-path-access-list");
    assertThat(c.getAsPathAccessLists(), hasKeys("list1"));

    IpAsPathAccessList list1 = c.getAsPathAccessLists().get("list1");
    assertThat(list1.getLines(), hasSize(5));
    {
      IpAsPathAccessListLine line = list1.getLines().get(0);
      assertThat(line.getAction(), equalTo(LineAction.DENY));
      assertThat(line.getOriginType(), equalTo(IpAsPathAccessListLine.OriginType.ANY));
      assertThat(line.getRegex(), equalTo("_3$"));
    }
    {
      IpAsPathAccessListLine line = list1.getLines().get(1);
      assertThat(line.getAction(), equalTo(LineAction.PERMIT));
      assertThat(line.getOriginType(), equalTo(IpAsPathAccessListLine.OriginType.ANY));
      assertThat(line.getRegex(), equalTo(".*"));
    }
    {
      IpAsPathAccessListLine line = list1.getLines().get(2);
      assertThat(line.getAction(), equalTo(LineAction.DENY));
      assertThat(line.getOriginType(), equalTo(IpAsPathAccessListLine.OriginType.EGP));
      assertThat(line.getRegex(), equalTo(".*"));
    }
    {
      IpAsPathAccessListLine line = list1.getLines().get(3);
      assertThat(line.getAction(), equalTo(LineAction.PERMIT));
      assertThat(line.getOriginType(), equalTo(IpAsPathAccessListLine.OriginType.IGP));
      assertThat(line.getRegex(), equalTo(".*"));
    }
    {
      IpAsPathAccessListLine line = list1.getLines().get(4);
      assertThat(line.getAction(), equalTo(LineAction.DENY));
      assertThat(line.getOriginType(), equalTo(IpAsPathAccessListLine.OriginType.INCOMPLETE));
      assertThat(line.getRegex(), equalTo(".*"));
    }
  }

  @Test
  void testEosMlagExtraction() {
    AristaConfiguration c = parseVendorConfig("eos-mlag");
    MlagConfiguration mlag = c.getEosMlagConfiguration();
    assertThat(mlag, notNullValue());
    assertThat(mlag.getDomainId(), equalTo("MLAG_DOMAIN_ID"));
    assertThat(mlag.getLocalInterface(), equalTo("Vlan4094"));
    assertThat(mlag.getPeerAddress(), equalTo(Ip.parse("1.1.1.3")));
    assertThat(mlag.getPeerAddressHeartbeat(), equalTo(Ip.parse("1.1.1.4")));
    assertThat(mlag.getPeerLink(), equalTo("Port-Channel1"));
    assertTrue(mlag.isReloadDelayStandbyMode());
    assertThat(mlag.getReloadDelayMlag(), equalTo(300));
  }

  @Test
  void testEosMlagExtraction_heartbeatVrf() {
    AristaConfiguration c = parseVendorConfig("eos-mlag-peer-address-heartbeat-vrf");
    MlagConfiguration mlag = c.getEosMlagConfiguration();
    assertThat(mlag, notNullValue());
    assertThat(mlag.getDomainId(), equalTo("MLAG_DOMAIN_ID"));
    assertThat(mlag.getPeerAddressHeartbeat(), equalTo(Ip.parse("1.1.1.4")));
    assertThat(mlag.getPeerAddressHeartbeatVrfName(), equalTo("management"));
  }

  @Test
  void testEosMlagExtraction_newInterfaceNames() {
    AristaConfiguration c = parseVendorConfig("eos-mlag-new-interface-names");
    MlagConfiguration mlag = c.getEosMlagConfiguration();
    assertThat(mlag, notNullValue());
    assertThat(mlag.getLocalInterface(), equalTo("Vlan4094"));
    assertThat(mlag.getPeerLink(), equalTo("Port-Channel1"));
  }

  @Test
  void testEosMlagConversion() throws IOException {
    Configuration c = parseConfig("eos-mlag");

    final String mlagName = "MLAG_DOMAIN_ID";
    assertThat(c, hasMlagConfig(mlagName, hasId(mlagName)));
    assertThat(c, hasMlagConfig(mlagName, hasPeerAddress(Ip.parse("1.1.1.3"))));
    assertThat(c, hasMlagConfig(mlagName, hasPeerInterface("Port-Channel1")));
    assertThat(c, hasMlagConfig(mlagName, MlagMatchers.hasLocalInterface("Vlan4094")));

    // Test interface config
    assertThat(c, hasInterface("Port-Channel1", hasMlagId(5)));
  }

  @Test
  void testEosBgpPeers() throws IOException {
    String hostname = "eos-bgp-peers";
    Ip neighborWithRemoteAs = Ip.parse("1.1.1.1");
    Ip neighborWithoutRemoteAs = Ip.parse("2.2.2.2");
    Prefix dynamicNeighborWithoutRemoteAs = Prefix.parse("3.3.3.0/24");

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    /*
     * All peers with and without remote-as should appear in the datamodel.
     */
    assertThat(
        c, hasDefaultVrf(hasBgpProcess(hasActiveNeighbor(neighborWithRemoteAs, hasRemoteAs(1L)))));
    assertThat(
        c,
        hasDefaultVrf(
            hasBgpProcess(
                hasActiveNeighbor(neighborWithoutRemoteAs, hasRemoteAs(LongSpace.EMPTY)))));
    assertThat(
        ccae,
        hasRedFlagWarning(
            hostname,
            containsString(
                String.format(
                    "No remote-as configured for BGP neighbor %s in vrf default",
                    neighborWithoutRemoteAs))));
    assertThat(
        c,
        hasDefaultVrf(
            hasBgpProcess(
                hasPassiveNeighbor(dynamicNeighborWithoutRemoteAs, hasRemoteAs(LongSpace.EMPTY)))));
    assertThat(
        ccae,
        hasRedFlagWarning(
            hostname,
            containsString(
                String.format(
                    "No acceptable remote-as for BGP neighbor %s in vrf default",
                    dynamicNeighborWithoutRemoteAs))));

    /*
     * Also ensure that default value of allowRemoteAsOut is true.
     */
    assertThat(
        c,
        hasDefaultVrf(
            hasBgpProcess(
                hasActiveNeighbor(
                    neighborWithRemoteAs,
                    hasIpv4UnicastAddressFamily(
                        hasAddressFamilyCapabilites(hasAllowRemoteAsOut(ALWAYS)))))));
  }

  @Test
  void testEosInterfaceSpeedBreakout() throws IOException {
    Configuration c = parseConfig("arista_interface_speed_breakout");
    assertThat(c, hasInterface("Ethernet1/1", hasSpeed(400E9D)));
    assertThat(c, hasInterface("Ethernet1/1", hasBandwidth(400E9D)));
    assertThat(c, hasInterface("Ethernet2/1", hasSpeed(100E9D)));
    assertThat(c, hasInterface("Ethernet2/1", hasBandwidth(100E9D)));
    assertThat(c, hasInterface("Ethernet3/1", hasSpeed(10E9D)));
    assertThat(c, hasInterface("Ethernet3/1", hasBandwidth(10E9D)));
    assertThat(c, hasInterface("Ethernet4/1", hasSpeed(50E9D)));
    assertThat(c, hasInterface("Ethernet4/1", hasBandwidth(50E9D)));
    assertThat(c, hasInterface("Ethernet5/1", hasSpeed(400E9D)));
    assertThat(c, hasInterface("Ethernet5/1", hasBandwidth(400E9D)));
    assertThat(c, hasInterface("Ethernet6/1", hasSpeed(200E9D)));
    assertThat(c, hasInterface("Ethernet6/1", hasBandwidth(200E9D)));
    assertThat(c, hasInterface("Ethernet7/1", hasSpeed(400E9D)));
    assertThat(c, hasInterface("Ethernet7/1", hasBandwidth(400E9D)));
    assertThat(c, hasInterface("Ethernet8/1", hasSpeed(40E9D)));
    assertThat(c, hasInterface("Ethernet8/1", hasBandwidth(40E9D)));
  }

  @Test
  void testEosPortChannel() throws IOException {
    String hostname = "eos-port-channel";

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);

    assertThat(c, hasInterface("Ethernet0", hasBandwidth(40E9D)));
    assertThat(c, hasInterface("Ethernet0", hasSpeed(40E9D)));
    assertThat(c, hasInterface("Ethernet1", hasBandwidth(40E9D)));
    assertThat(c, hasInterface("Ethernet1", hasSpeed(40E9D)));
    assertThat(c, hasInterface("Ethernet2", hasBandwidth(40E9D)));
    assertThat(c, hasInterface("Ethernet2", hasSpeed(40E9D)));
    assertThat(c, hasInterface("Port-Channel1", hasBandwidth(80E9D)));
    assertThat(c, hasInterface("Port-Channel1", hasSpeed(nullValue())));
    assertThat(c, hasInterface("Port-Channel2", isActive(false)));
    // 0 since no members
    assertThat(c, hasInterface("Port-Channel2", hasBandwidth(0D)));
    assertThat(c, hasInterface("Port-Channel2", hasSpeed(nullValue())));
    assertThat(
        c.getAllInterfaces().get("Port-Channel1").getDependencies(),
        equalTo(
            ImmutableSet.of(
                new Dependency("Ethernet0", DependencyType.AGGREGATE),
                new Dependency("Ethernet1", DependencyType.AGGREGATE))));
  }

  @Test
  void testEosPortChannelMemberVlan() throws IOException {
    String hostname = "eos_portchannel_member_vlan";

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);

    assertThat(
        c,
        hasInterface(
            "Ethernet1",
            allOf(hasSwitchPortMode(SwitchportMode.ACCESS), hasAccessVlan(nullValue()))));
    assertThat(c, hasInterface("Vlan1", isActive(false)));
    assertThat(c, hasInterface("Vlan10", isActive(true)));
  }

  @Test
  void testEosVlan1Autostate() throws IOException {
    String hostname = "eos_vlan1_autostate";

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);

    // Ethernet1 is in VLAN 1 by default.
    assertThat(c, hasInterface("Vlan1", isActive(true)));
  }

  @Test
  void testEosVxlan() throws IOException {
    String hostnameBase = "eos-vxlan";
    String hostnameNoLoopbackAddr = "eos-vxlan-no-loopback-address";
    String hostnameNoSourceIface = "eos-vxlan-no-source-interface";

    Batfish batfish =
        getBatfishForConfigurationNames(
            hostnameBase, hostnameNoSourceIface, hostnameNoLoopbackAddr);
    // Config with proper loopback iface, VLAN-specific unicast, explicit UDP port
    Configuration configBase = batfish.loadConfigurations(batfish.getSnapshot()).get(hostnameBase);
    assertThat(configBase, hasDefaultVrf(hasLayer2Vnis(hasKey(10002))));
    Layer2Vni vnisBase = configBase.getDefaultVrf().getLayer2Vnis().get(10002);

    // Config with no loopback address, using multicast, and default UDP port
    Configuration configNoLoopbackAddr =
        batfish.loadConfigurations(batfish.getSnapshot()).get(hostnameNoLoopbackAddr);
    assertThat(configNoLoopbackAddr, hasDefaultVrf(hasLayer2Vnis(hasKey(10002))));
    Layer2Vni vnisNoAddr = configNoLoopbackAddr.getDefaultVrf().getLayer2Vnis().get(10002);

    // Config with no source interface and general VXLAN unicast address
    Configuration configNoSourceIface =
        batfish.loadConfigurations(batfish.getSnapshot()).get(hostnameNoSourceIface);
    assertThat(configNoSourceIface, hasDefaultVrf(hasLayer2Vnis(hasKey(10002))));
    Layer2Vni vnisNoIface = configNoSourceIface.getDefaultVrf().getLayer2Vnis().get(10002);

    // Confirm VLAN-specific unicast address takes priority over the other addresses
    assertThat(vnisBase, hasBumTransportMethod(equalTo(BumTransportMethod.UNICAST_FLOOD_GROUP)));
    assertThat(vnisBase, hasBumTransportIps(contains(Ip.parse("1.1.1.10"))));
    // Confirm source address is inherited from source interface
    assertThat(vnisBase, hasSourceAddress(equalTo(Ip.parse("1.1.1.4"))));
    // Confirm explicit UDP port is used
    assertThat(vnisBase, hasUdpPort(equalTo(5555)));
    // Confirm VLAN<->VNI mapping is applied
    assertThat(vnisBase, hasVlan(equalTo(2)));

    // https://github.com/batfish/batfish/issues/8061
    // Confirm multicast address does not change BumTransport method nor VTEPs
    assertThat(vnisNoAddr, hasBumTransportMethod(equalTo(BumTransportMethod.UNICAST_FLOOD_GROUP)));
    assertThat(vnisNoAddr, hasBumTransportIps(Matchers.empty()));
    // Confirm no source address is present (no address specified for loopback interface)
    assertThat(vnisNoAddr, hasSourceAddress(nullValue()));
    // Confirm default UDP port is used even though none is supplied
    assertThat(vnisNoAddr, hasUdpPort(equalTo(4789)));

    // Confirm general VXLAN flood addresses are used
    assertThat(vnisNoIface, hasBumTransportMethod(equalTo(BumTransportMethod.UNICAST_FLOOD_GROUP)));
    assertThat(
        vnisNoIface,
        hasBumTransportIps(containsInAnyOrder(Ip.parse("1.1.1.5"), Ip.parse("1.1.1.6"))));
    // Confirm no source address is present (no interface is linked to the VXLAN)
    assertThat(vnisNoIface, hasSourceAddress(nullValue()));
  }

  @Test
  void testEosVxlanMisconfig() throws IOException {
    String hostname = "eos-vxlan-misconfig";

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration config = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);

    // Make sure that misconfigured VXLAN is still converted into VI model properly
    assertThat(config, hasDefaultVrf(hasLayer2Vnis(hasKey(10002))));
    Layer2Vni vnisMisconfig = config.getDefaultVrf().getLayer2Vnis().get(10002);

    // No BUM IPs specified
    assertThat(vnisMisconfig, hasBumTransportIps(emptyIterable()));
    // No source interface so no source address
    assertThat(vnisMisconfig, hasSourceAddress(nullValue()));
    // Confirm default UDP port is used
    assertThat(vnisMisconfig, hasUdpPort(equalTo(4789)));
    // Confirm VLAN<->VNI mapping is applied
    assertThat(vnisMisconfig, hasVlan(equalTo(2)));
  }

  @Test
  void testEosTrunkGroup() throws IOException {
    String hostname = "eos_trunk_group";

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);

    assertThat(
        c, hasInterface("Port-Channel1", hasAllowedVlans(IntegerSpace.of(Range.closed(1, 4094)))));
    assertThat(c, hasInterface("Port-Channel2", hasAllowedVlans(IntegerSpace.of(99))));
    assertThat(
        c, hasInterface("Port-Channel3", hasAllowedVlans(IntegerSpace.of(Range.closed(6, 4094)))));
    assertThat(
        c, hasInterface("Port-Channel4", hasAllowedVlans(IntegerSpace.of(Range.closed(2, 4094)))));
    assertThat(
        c, hasInterface("Port-Channel5", hasAllowedVlans(IntegerSpace.of(Range.closed(6, 4094)))));
  }

  @Test
  void testEosVxlanCiscoConfig() {
    String hostname = "eos-vxlan";

    AristaConfiguration config = parseVendorConfig(hostname);

    assertThat(config, notNullValue());
    AristaEosVxlan eosVxlan = config.getEosVxlan();
    assertThat(eosVxlan, notNullValue());

    assertThat(eosVxlan.getDescription(), equalTo("vxlan vti"));
    // Confirm flood address set doesn't contain the removed address
    assertThat(
        eosVxlan.getFloodAddresses(), containsInAnyOrder(Ip.parse("1.1.1.5"), Ip.parse("1.1.1.7")));
    assertThat(eosVxlan.getMulticastGroup(), equalTo(Ip.parse("227.10.1.1")));
    assertThat(eosVxlan.getSourceInterface(), equalTo("Loopback1"));
    assertThat(eosVxlan.getUdpPort(), equalTo(5555));

    assertThat(eosVxlan.getVlanVnis(), hasEntry(equalTo(2), equalTo(10002)));

    // Confirm flood address set was overwritten as expected
    assertThat(
        eosVxlan.getVlanFloodAddresses(), hasEntry(equalTo(2), contains(Ip.parse("1.1.1.10"))));
  }

  @Test
  void testEosVxlanReference() throws IOException {
    String hostname = "eos-vxlan";
    String filename = "configs/" + hostname;

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(ccae, hasNumReferrers(filename, VXLAN, "Vxlan1", 1));
    assertThat(ccae, hasNumReferrers(filename, INTERFACE, "Loopback1", 2));
  }

  @Test
  void testBgpVlansExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_vlans");
    {
      AristaBgpVlanAwareBundle bundle = config.getAristaBgp().getVlanAwareBundles().get("Tenant_A");
      assertThat(bundle, notNullValue());
      assertThat(bundle.getRd(), equalTo(RouteDistinguisher.parse("192.168.255.8:10101")));
      assertThat(bundle.getRtImports(), contains(ExtendedCommunity.target(10101, 10101)));
      assertThat(bundle.getRtExports(), contains(ExtendedCommunity.target(10101, 10101)));
      assertThat(bundle.getVlans(), equalTo(IntegerSpace.builder().including(1, 110, 111).build()));
    }

    {
      AristaBgpVlan vlan = config.getAristaBgp().getVlans().get(300);
      assertThat(vlan, notNullValue());
      assertThat(vlan.getRd(), equalTo(RouteDistinguisher.parse("192.168.255.100:10103")));
      assertThat(vlan.getRtImports(), contains(ExtendedCommunity.target(10101, 10103)));
      assertThat(vlan.getRtExports(), contains(ExtendedCommunity.target(10101, 10103)));
    }
    {
      // A VLAN may declare multiple import and export route targets; all are retained.
      AristaBgpVlan vlan = config.getAristaBgp().getVlans().get(301);
      assertThat(vlan, notNullValue());
      assertThat(vlan.getRd(), equalTo(RouteDistinguisher.parse("192.168.255.100:10104")));
      assertThat(
          vlan.getRtImports(),
          containsInAnyOrder(
              ExtendedCommunity.target(65000, 100), ExtendedCommunity.target(65000, 200)));
      assertThat(
          vlan.getRtExports(),
          containsInAnyOrder(
              ExtendedCommunity.target(65000, 300), ExtendedCommunity.target(65000, 400)));
    }
  }

  /** A version-independent test for <4.23 and 4.23+ syntax. */
  private static void testCommunityListExtraction(String hostname) {
    AristaConfiguration config = parseVendorConfig(hostname);
    assertThat(config.getStandardCommunityLists(), hasKeys("STANDARD_CL"));
    {
      StandardCommunityList list = config.getStandardCommunityLists().get("STANDARD_CL");
      assertThat(list.getLines(), hasSize(2));
      StandardCommunityListLine line0 = list.getLines().get(0);
      StandardCommunityListLine line1 = list.getLines().get(1);
      assertThat(line0.getAction(), equalTo(LineAction.PERMIT));
      assertThat(
          line0.getCommunities(),
          containsInAnyOrder(StandardCommunity.of(1, 1), StandardCommunity.GRACEFUL_SHUTDOWN));
      assertThat(line1.getAction(), equalTo(LineAction.DENY));
      assertThat(
          line1.getCommunities(),
          containsInAnyOrder(
              StandardCommunity.of(459123L),
              StandardCommunity.INTERNET,
              StandardCommunity.NO_EXPORT_SUBCONFED,
              StandardCommunity.NO_ADVERTISE,
              StandardCommunity.NO_EXPORT));
    }
    // note: this also tests that INVALID_EXPANDED_CL is not included.
    assertThat(config.getExpandedCommunityLists(), hasKeys("EXPANDED_CL"));
    {
      ExpandedCommunityList list = config.getExpandedCommunityLists().get("EXPANDED_CL");
      assertThat(list.getLines(), hasSize(2));
      ExpandedCommunityListLine line0 = list.getLines().get(0);
      ExpandedCommunityListLine line1 = list.getLines().get(1);
      assertThat(line0.getAction(), equalTo(LineAction.DENY));
      assertThat(line0.getRegex(), equalTo("_3$"));
      assertThat(line1.getAction(), equalTo(LineAction.PERMIT));
      assertThat(line1.getRegex(), equalTo(".*"));
    }
  }

  @Test
  void testCommunityListExtraction() {
    testCommunityListExtraction("arista_community_list_421");
    testCommunityListExtraction("arista_community_list_423");
  }

  @Test
  void testBgpNeighborRefs() throws IOException {
    String hostname = "arista_bgp_neighbor_refs";
    String filename = "configs/" + hostname;

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    String neighborNameIp = bgpNeighborStructureName("1.1.1.1", "default");
    String neighborNamePrefix = bgpNeighborStructureName("4.4.4.0/24", "default");

    assertThat(
        ccae,
        hasDefinedStructureWithDefinitionLines(
            filename, BGP_NEIGHBOR, neighborNameIp, contains(6)));
    assertThat(
        ccae,
        hasDefinedStructureWithDefinitionLines(
            filename, BGP_LISTEN_RANGE, neighborNamePrefix, contains(7)));

    assertThat(ccae, hasNumReferrers(filename, BGP_NEIGHBOR, neighborNameIp, 1));
    assertThat(ccae, hasNumReferrers(filename, BGP_LISTEN_RANGE, neighborNamePrefix, 1));
  }

  @Test
  void testNeighborExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_neighbors");
    // Can test BGP inheritance by grabbing peers from postConversionWork.
    AristaConfiguration postConversionWork = SerializationUtils.clone(config);
    postConversionWork.setWarnings(config.getWarnings());
    postConversionWork.toVendorIndependentConfigurations();
    {
      String peergName = "PEER_G";
      assertThat(config.getAristaBgp().getPeerGroups(), hasKey(peergName));
      AristaBgpPeerGroupNeighbor neighbor = config.getAristaBgp().getPeerGroups().get(peergName);
      assertThat(config.getAristaBgp().getPeerGroups().get(peergName).getAllowAsIn(), equalTo(3));
      assertThat(neighbor.getExportLocalPref(), equalTo(40L));
      assertThat(neighbor.getRemovePrivateAsMode(), nullValue());
      assertThat(neighbor.getRouteReflectorClient(), nullValue());

      AristaBgpPeerGroupNeighbor postNeighbor =
          postConversionWork.getAristaBgp().getPeerGroups().get(peergName);
      assertThat(postNeighbor.getExportLocalPref(), equalTo(40L));
    }
    {
      AristaBgpPeerGroupNeighbor pg = config.getAristaBgp().getPeerGroups().get("PEER_G2");
      assertThat(pg, notNullValue());
      assertThat(pg.getExportLocalPref(), nullValue());
      assertThat(pg.getRouteReflectorClient(), equalTo(Boolean.TRUE));
    }
    {
      assertThat(config.getAristaBgp().getPeerGroups(), not(hasKey("DELETED_PG")));
      assertThat(config.getAristaBgp().getPeerGroups(), not(hasKey("DELETED_MISSING_PG")));
      assertThat(
          config.getWarnings().getParseWarnings(),
          hasItems(hasComment("No BGP peer-group DELETED_MISSING_PG to delete")));
    }
    {
      Ip neighborAddr = Ip.parse("1.1.1.1");
      AristaBgpV4Neighbor neighbor =
          config.getAristaBgp().getDefaultVrf().getV4neighbors().get(neighborAddr);
      assertThat(neighbor.getAllowAsIn(), nullValue());
      AristaBgpDefaultOriginate defaultOriginate = neighbor.getDefaultOriginate();
      assertThat(defaultOriginate, notNullValue());
      assertThat(defaultOriginate.getAlways(), equalTo(true));
      assertThat(defaultOriginate.getRouteMap(), nullValue());
      assertThat(neighbor.getDescription(), equalTo("SOME NEIGHBOR"));
      assertTrue(neighbor.getDontCapabilityNegotiate());
      assertThat(neighbor.getEbgpMultihop(), equalTo(Integer.MAX_VALUE));
      assertThat(neighbor.getExportLocalPref(), nullValue());
      assertThat(neighbor.getLocalAs(), equalTo(65111L));
      assertTrue(neighbor.getNextHopSelf());
      assertTrue(neighbor.getNextHopUnchanged());
      assertThat(neighbor.getPeerGroup(), equalTo("PEER_G"));
      assertThat(neighbor.getRemoteAs(), equalTo(35L));
      assertThat(neighbor.getGenericAddressFamily().getRouteMapIn(), equalTo("RM_IN"));
      assertThat(neighbor.getGenericAddressFamily().getRouteMapOut(), equalTo("RM_OUT"));
      assertThat(neighbor.getRemovePrivateAsMode(), is(RemovePrivateAsMode.BASIC));
      assertThat(neighbor.getRouteReflectorClient(), nullValue());
      assertTrue(neighbor.getSendCommunity());
      assertThat(neighbor.getShutdown(), nullValue());
      assertThat(neighbor.getUpdateSource(), equalTo("Loopback0"));

      AristaBgpV4Neighbor postNeighbor =
          postConversionWork.getAristaBgp().getDefaultVrf().getV4neighbors().get(neighborAddr);
      assertThat(postNeighbor.getExportLocalPref(), equalTo(40L));
    }
    {
      Ip neighborAddr = Ip.parse("2.2.2.2");
      AristaBgpV4Neighbor neighbor =
          config.getAristaBgp().getDefaultVrf().getV4neighbors().get(neighborAddr);
      AristaBgpDefaultOriginate defaultOriginate = neighbor.getDefaultOriginate();
      assertThat(defaultOriginate, notNullValue());
      assertThat(defaultOriginate.getAlways(), equalTo(true));
      assertThat(defaultOriginate.getRouteMap(), equalTo("DEF_ORIG_MAP"));
      assertThat(neighbor.getEbgpMultihop(), equalTo(10));
      assertThat(
          neighbor.getExportLocalPref(), equalTo(AristaBgpNeighbor.SYSTEM_DEFAULT_LOCALPREF));
      assertThat(neighbor.getRemoteAs(), equalTo(36L));
      assertThat(neighbor.getRemovePrivateAsMode(), is(RemovePrivateAsMode.ALL));
      assertThat(neighbor.getRouteReflectorClient(), nullValue());
      assertThat(neighbor.getShutdown(), equalTo(Boolean.TRUE));
      // TODO: default-originate

      AristaBgpV4Neighbor postNeighbor =
          postConversionWork.getAristaBgp().getDefaultVrf().getV4neighbors().get(neighborAddr);
      assertThat(
          postNeighbor.getExportLocalPref(), equalTo(AristaBgpNeighbor.SYSTEM_DEFAULT_LOCALPREF));
    }
    {
      Ip neighborAddr = Ip.parse("3.3.3.3");
      AristaBgpV4Neighbor neighbor =
          config.getAristaBgp().getDefaultVrf().getV4neighbors().get(neighborAddr);
      assertThat(neighbor.getEnforceFirstAs(), equalTo(Boolean.FALSE));
      assertThat(neighbor.getPeerGroup(), equalTo("PEER_G2"));
      assertThat(neighbor.getRemovePrivateAsMode(), is(RemovePrivateAsMode.REPLACE_AS));
      assertThat(neighbor.getRouteReflectorClient(), nullValue());
      assertThat(neighbor.getShutdown(), equalTo(Boolean.FALSE));
    }
    {
      Ip neighborAddr = Ip.parse("2.2.2.2");
      AristaBgpV4Neighbor neighbor =
          config.getAristaBgp().getVrfs().get("tenant").getV4neighbors().get(neighborAddr);
      assertThat(neighbor.getRemoteAs(), equalTo(88L));
      assertThat(neighbor.getRouteReflectorClient(), nullValue());
    }
    {
      assertThat(config.getAristaBgp().getDefaultVrf().getListenLimit(), equalTo(10));
      Prefix neighborAddr = Prefix.parse("4.4.4.0/24");
      AristaBgpV4DynamicNeighbor neighbor =
          config.getAristaBgp().getDefaultVrf().getV4DynamicNeighbors().get(neighborAddr);
      assertThat(config.getAristaBgp().getPeerGroups(), hasKey("DYNAMIC"));
      assertThat(neighbor.getPeerGroup(), equalTo("DYNAMIC"));
      assertThat(neighbor.getRange(), equalTo(neighborAddr));
      assertThat(neighbor.getRouteReflectorClient(), nullValue());
    }
    {
      Ip neighborAddr = Ip.parse("5.5.5.5");
      AristaBgpV4Neighbor neighbor =
          config.getAristaBgp().getDefaultVrf().getV4neighbors().get(neighborAddr);
      assertThat(neighbor.getEnforceFirstAs(), equalTo(true));
      assertThat(neighbor.getRemoteAs(), nullValue());
    }
    // deletions
    {
      Ip neighborIp = Ip.parse("4.4.4.4");
      assertThat(config.getAristaBgp().getDefaultVrf().getV4neighbors(), not(hasKey(neighborIp)));
    }
    // improper deletions + warnings
    {
      Ip neighborIp = Ip.parse("3.3.3.3");
      assertThat(
          config.getAristaBgp().getVrfs().get("tenant").getV4neighbors(), not(hasKey(neighborIp)));
      assertThat(
          config.getWarnings().getParseWarnings(),
          hasItems(hasComment("No BGP neighbor 3.3.3.3 to delete in vrf tenant")));
    }
    {
      assertThat(
          config.getWarnings().getParseWarnings(),
          hasItems(
              hasComment("Incomplete: need peer group suffix to delete BGP peer group DYNAMIC")));
    }
  }

  @Test
  void testNeighborConversion() {
    Configuration c = parseConfig("arista_bgp_neighbors");
    assertThat(c.getDefaultVrf(), notNullValue());
    BgpProcess proc = c.getDefaultVrf().getBgpProcess();
    assertThat(proc, notNullValue());
    {
      Ip neighborIp = Ip.parse("1.1.1.1");
      assertThat(proc.getActiveNeighbors(), hasKey(neighborIp));
      BgpActivePeerConfig neighbor = proc.getActiveNeighbors().get(neighborIp);
      assertThat(neighbor.getClusterId(), equalTo(Ip.parse("99.99.99.99").asLong()));
      assertThat(neighbor.getEnforceFirstAs(), equalTo(true));
      assertThat(neighbor.getIpv4UnicastAddressFamily(), notNullValue());
      assertThat(neighbor.getGeneratedRoutes(), hasSize(1));
      GeneratedRoute defaultOriginate = getOnlyElement(neighbor.getGeneratedRoutes());
      assertThat(defaultOriginate.getGenerationPolicy(), nullValue());
      assertThat(defaultOriginate.getAttributePolicy(), nullValue());
      Ipv4UnicastAddressFamily af = neighbor.getIpv4UnicastAddressFamily();
      assertThat(af.getAddressFamilyCapabilities().getAllowLocalAsIn(), equalTo(true));
      assertThat(af.getAddressFamilyCapabilities().getAllowRemoteAsOut(), equalTo(ALWAYS));
      assertThat(af.getRouteReflectorClient(), equalTo(false));
    }
    {
      Ip neighborIp = Ip.parse("2.2.2.2");
      // shutdown neighbor is not converted
      assertThat(proc.getActiveNeighbors(), not(hasKey(neighborIp)));
    }
    {
      Ip neighborIp = Ip.parse("3.3.3.3");
      assertThat(proc.getActiveNeighbors(), hasKey(neighborIp));
      BgpActivePeerConfig neighbor = proc.getActiveNeighbors().get(neighborIp);
      assertThat(neighbor.getEnforceFirstAs(), equalTo(false));
      assertThat(neighbor.getGeneratedRoutes(), empty());
      Ipv4UnicastAddressFamily af = neighbor.getIpv4UnicastAddressFamily();
      assertThat(af, notNullValue());
      assertThat(af.getRouteReflectorClient(), equalTo(true));
    }
    {
      Prefix neighborPrefix = Prefix.parse("4.4.4.0/24");
      assertThat(proc.getPassiveNeighbors(), hasKey(neighborPrefix));
      BgpPassivePeerConfig neighbor = proc.getPassiveNeighbors().get(neighborPrefix);
      assertThat(neighbor.getRemoteAsns(), equalTo(LongSpace.of(4000L)));
      Ipv4UnicastAddressFamily af = neighbor.getIpv4UnicastAddressFamily();
      assertThat(af, notNullValue());
      assertTrue(af.getAddressFamilyCapabilities().getSendCommunity());
      assertThat(af.getRouteReflectorClient(), equalTo(false));
    }
    {
      Ip neighborIp = Ip.parse("5.5.5.5");
      // neighbor with missing remote-as is converted to empty longspace
      assertThat(proc.getActiveNeighbors(), hasKey(neighborIp));
      BgpActivePeerConfig neighbor = proc.getActiveNeighbors().get(neighborIp);
      assertThat(neighbor.getRemoteAsns(), equalTo(LongSpace.EMPTY));
    }
  }

  /** Test that we convert properly when v4 family is completely absent */
  @Test
  void testNeighborConversion_no_v4() {
    Configuration c = parseConfig("arista_bgp_neighbors_no_v4");
    assertThat(c.getDefaultVrf(), notNullValue());
    BgpProcess proc = c.getDefaultVrf().getBgpProcess();
    assertThat(proc, notNullValue());
    Ip neighborIp = Ip.parse("10.0.0.11");
    assertThat(proc.getActiveNeighbors(), hasKey(neighborIp));
    BgpActivePeerConfig neighbor = proc.getActiveNeighbors().get(neighborIp);
    assertThat(neighbor.getEvpnAddressFamily(), notNullValue());
    assertThat(neighbor.getIpv4UnicastAddressFamily(), nullValue());
  }

  @Test
  void testVrfExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_vrf");
    assertThat(config.getAristaBgp(), notNullValue());
    assertThat(
        config.getAristaBgp().getVrfs().keySet(),
        containsInAnyOrder(DEFAULT_VRF, "FOO", "BAR", "MULTI"));
    {
      AristaBgpVrf vrf = config.getAristaBgp().getDefaultVrf();
      assertThat(vrf.getBestpathAsPathMultipathRelax(), nullValue());
      assertThat(vrf.getBestpathTieBreaker(), nullValue());
      assertThat(vrf.getClusterId(), equalTo(Ip.parse("1.2.3.4")));
    }
    {
      AristaBgpVrf vrf = config.getAristaBgp().getVrfs().get("FOO");
      assertThat(vrf.getBestpathAsPathMultipathRelax(), equalTo(Boolean.TRUE));
      assertThat(vrf.getRouteDistinguisher(), equalTo(RouteDistinguisher.parse("123:123")));
      assertThat(vrf.getExportRouteTargets(), contains(ExtendedCommunity.target(1L, 1L)));
      assertThat(vrf.getImportRouteTargets(), contains(ExtendedCommunity.target(2L, 2L)));
      assertThat(vrf.getLocalAs(), equalTo(65000L));
      assertThat(vrf.getBestpathTieBreaker(), equalTo(AristaBgpBestpathTieBreaker.ROUTER_ID));
      assertThat(vrf.getClusterId(), nullValue());
    }
    {
      AristaBgpVrf vrf = config.getAristaBgp().getVrfs().get("BAR");
      assertThat(vrf.getBestpathAsPathMultipathRelax(), equalTo(Boolean.FALSE));
      assertThat(
          vrf.getBestpathTieBreaker(), equalTo(AristaBgpBestpathTieBreaker.CLUSTER_LIST_LENGTH));
      assertThat(vrf.getClusterId(), nullValue());
    }
    {
      // A VRF may declare multiple import and export EVPN route targets; all are retained.
      AristaBgpVrf vrf = config.getAristaBgp().getVrfs().get("MULTI");
      assertThat(vrf.getRouteDistinguisher(), equalTo(RouteDistinguisher.parse("123:456")));
      assertThat(
          vrf.getImportRouteTargets(),
          containsInAnyOrder(
              ExtendedCommunity.target(65000L, 100L), ExtendedCommunity.target(65000L, 200L)));
      assertThat(
          vrf.getExportRouteTargets(),
          containsInAnyOrder(
              ExtendedCommunity.target(65000L, 300L), ExtendedCommunity.target(65000L, 400L)));
    }
  }

  @Test
  void testIpRouteTargetExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_route_target_ip");
    AristaBgpVrf vrf = config.getAristaBgp().getVrfs().get("V");
    assertThat(
        vrf.getImportRouteTargets(),
        contains(ExtendedCommunity.of(0x0102, Ip.parse("10.255.0.1"), 9L)));
    // The type is that of an IPv4 address even when the address's value fits in two bytes.
    assertThat(
        vrf.getExportRouteTargets(),
        contains(ExtendedCommunity.of(0x0102, Ip.parse("0.0.1.6"), 6L)));
    AristaBgpVlan vlan = config.getAristaBgp().getVlans().get(10);
    ExtendedCommunity vlanRt = ExtendedCommunity.of(0x0102, Ip.parse("10.255.0.1"), 10L);
    assertThat(vlan.getRtImports(), contains(vlanRt));
    assertThat(vlan.getRtExports(), contains(vlanRt));
  }

  @Test
  void testVrfConversion() {
    Configuration c = parseConfig("arista_bgp_vrf");
    assertThat(c.getVrfs().keySet(), containsInAnyOrder(DEFAULT_VRF, "FOO", "BAR", "MULTI"));
    {
      BgpProcess proc = c.getDefaultVrf().getBgpProcess();
      assertThat(proc, notNullValue());
      assertThat(
          proc.getMultipathEquivalentAsPathMatchMode(),
          equalTo(MultipathEquivalentAsPathMatchMode.PATH_LENGTH));
      assertThat(proc.getTieBreaker(), equalTo(BgpTieBreaker.ROUTER_ID));
    }
    {
      BgpProcess proc = c.getVrfs().get("FOO").getBgpProcess();
      assertThat(proc, notNullValue());
      assertThat(
          proc.getMultipathEquivalentAsPathMatchMode(),
          equalTo(MultipathEquivalentAsPathMatchMode.PATH_LENGTH));
      assertThat(proc.getTieBreaker(), equalTo(BgpTieBreaker.ROUTER_ID));
    }
    {
      BgpProcess proc = c.getVrfs().get("BAR").getBgpProcess();
      assertThat(proc, notNullValue());
      assertThat(
          proc.getMultipathEquivalentAsPathMatchMode(),
          equalTo(MultipathEquivalentAsPathMatchMode.EXACT_PATH));
      assertThat(proc.getTieBreaker(), equalTo(BgpTieBreaker.CLUSTER_LIST_LENGTH));
    }
    {
      // MULTI declares multiple import and export EVPN route targets. The export leak attaches
      // all export RTs, and the import leak policy accepts a route carrying any import RT.
      org.batfish.datamodel.Vrf multi = c.getVrfs().get("MULTI");
      assertThat(multi.getBgpProcess(), notNullValue());
      // Used to keep the VRF from re-importing the EVPN routes it exported.
      assertThat(multi.getRouteDistinguisher(), equalTo(RouteDistinguisher.parse("123:456")));
      assertThat(c.getVrfs().get("BAR").getRouteDistinguisher(), nullValue());
      List<Bgpv4ToEvpnVrfLeakConfig> multiExportLeaks =
          c.getDefaultVrf().getVrfLeakConfig().getBgpv4ToEvpnVrfLeakConfigs().stream()
              .filter(leak -> leak.getImportFromVrf().equals("MULTI"))
              .collect(ImmutableList.toImmutableList());
      assertThat(multiExportLeaks, hasSize(1));
      assertThat(
          multiExportLeaks.get(0).getAttachRouteTargets(),
          containsInAnyOrder(
              ExtendedCommunity.target(65000L, 300L), ExtendedCommunity.target(65000L, 400L)));
      assertThat(multi.getVrfLeakConfig().getEvpnToBgpv4VrfLeakConfigs(), hasSize(1));
      RoutingPolicy importPolicy =
          c.getRoutingPolicies().get(generatedEvpnToBgpv4VrfLeakPolicyName("MULTI"));
      assertThat(importPolicy, notNullValue());
      for (ExtendedCommunity rt :
          ImmutableList.of(
              ExtendedCommunity.target(65000L, 100L), ExtendedCommunity.target(65000L, 200L))) {
        Bgpv4Route route =
            Bgpv4Route.testBuilder()
                .setNetwork(Prefix.parse("10.0.0.0/32"))
                .setCommunities(CommunitySet.of(rt))
                .build();
        assertTrue(
            importPolicy.process(route, route.toBuilder(), Direction.IN),
            "import policy should accept a route carrying " + rt);
      }
      Bgpv4Route unmatched =
          Bgpv4Route.testBuilder()
              .setNetwork(Prefix.parse("10.0.0.0/32"))
              .setCommunities(CommunitySet.of(ExtendedCommunity.target(65000L, 999L)))
              .build();
      assertFalse(importPolicy.process(unmatched, unmatched.toBuilder(), Direction.IN));
    }
  }

  @Test
  void testVrfEvpnRouteMapExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_vrf_evpn_route_map");
    AristaBgpVrf blue = config.getAristaBgp().getVrfs().get("BLUE");
    assertThat(blue.getImportRouteTargets(), contains(ExtendedCommunity.target(10L, 10L)));
    assertThat(blue.getExportRouteTargets(), contains(ExtendedCommunity.target(10L, 10L)));
    assertThat(blue.getImportRouteMap(), equalTo("RM-IMPORT"));
    assertThat(blue.getExportRouteMap(), equalTo("RM-EXPORT"));
  }

  @Test
  void testVrfEvpnRouteMapConversion() {
    Configuration c = parseConfig("arista_bgp_vrf_evpn_route_map");
    RoutingPolicy blue = c.getRoutingPolicies().get(generatedEvpnToBgpv4VrfLeakPolicyName("BLUE"));
    Bgpv4Route.Builder builder =
        Bgpv4Route.testBuilder()
            .setCommunities(CommunitySet.of(ExtendedCommunity.target(10L, 10L)));

    Bgpv4Route denied = builder.setNetwork(Prefix.parse("10.0.1.0/24")).build();
    assertFalse(blue.process(denied, denied.toBuilder(), Direction.IN));

    Bgpv4Route set = builder.setNetwork(Prefix.parse("10.0.2.0/24")).build();
    Bgpv4Route.Builder setOutput = set.toBuilder();
    assertTrue(blue.process(set, setOutput, Direction.IN));
    assertThat(setOutput.build().getLocalPreference(), equalTo(200L));
    assertThat(setOutput.build().getMetric(), equalTo(215L));

    Bgpv4Route other = builder.setNetwork(Prefix.parse("10.0.3.0/24")).build();
    assertTrue(blue.process(other, other.toBuilder(), Direction.IN));

    // The route map only sees routes that carry an import route target.
    Bgpv4Route noRt =
        set.toBuilder().setCommunities(CommunitySet.of(ExtendedCommunity.target(99L, 99L))).build();
    assertFalse(blue.process(noRt, noRt.toBuilder(), Direction.IN));

    // An undefined route map permits everything that carries an import route target.
    RoutingPolicy green =
        c.getRoutingPolicies().get(generatedEvpnToBgpv4VrfLeakPolicyName("GREEN"));
    Bgpv4Route greenRoute =
        denied.toBuilder()
            .setCommunities(CommunitySet.of(ExtendedCommunity.target(30L, 30L)))
            .build();
    assertTrue(green.process(greenRoute, greenRoute.toBuilder(), Direction.IN));
  }

  @Test
  void testVrfEvpnExportRouteMapConversion() {
    Configuration c = parseConfig("arista_bgp_vrf_evpn_route_map");
    Map<String, Bgpv4ToEvpnVrfLeakConfig> leaks =
        c.getDefaultVrf().getVrfLeakConfig().getBgpv4ToEvpnVrfLeakConfigs().stream()
            .collect(
                ImmutableMap.toImmutableMap(
                    Bgpv4ToEvpnVrfLeakConfig::getImportFromVrf, leak -> leak));
    RoutingPolicy blue = c.getRoutingPolicies().get(leaks.get("BLUE").getExportPolicy());
    Bgpv4Route.Builder builder =
        Bgpv4Route.testBuilder().setMetric(7L).setAsPath(AsPath.ofSingletonAsSets(65102L));

    Bgpv4Route denied = builder.setNetwork(Prefix.parse("10.0.1.0/24")).build();
    assertFalse(blue.process(denied, denied.toBuilder(), Direction.OUT));

    // set metric and set as-path are ignored on export.
    Bgpv4Route set = builder.setNetwork(Prefix.parse("10.0.2.0/24")).build();
    Bgpv4Route.Builder setOutput = set.toBuilder();
    assertTrue(blue.process(set, setOutput, Direction.OUT));
    assertThat(
        setOutput.build(),
        equalTo(
            set.toBuilder().setLocalPreference(300L).setOriginType(OriginType.INCOMPLETE).build()));

    Bgpv4Route other = builder.setNetwork(Prefix.parse("10.0.3.0/24")).build();
    Bgpv4Route.Builder otherOutput = other.toBuilder();
    assertTrue(blue.process(other, otherOutput, Direction.OUT));
    assertThat(otherOutput.build(), equalTo(other));

    // set ip next-hop is ignored on export.
    Bgpv4Route nextHop = builder.setNetwork(Prefix.parse("10.0.4.0/24")).build();
    Bgpv4Route.Builder nextHopOutput = nextHop.toBuilder();
    assertTrue(blue.process(nextHop, nextHopOutput, Direction.OUT));
    assertThat(nextHopOutput.build(), equalTo(nextHop));

    // set extcommunity rt replaces the VRF's export route target.
    Bgpv4Route exportRt =
        builder
            .setNetwork(Prefix.parse("10.0.5.0/24"))
            .setCommunities(ImmutableSet.of(ExtendedCommunity.target(10L, 10L)))
            .build();
    Bgpv4Route.Builder exportRtOutput = exportRt.toBuilder();
    assertTrue(blue.process(exportRt, exportRtOutput, Direction.OUT));
    assertThat(
        exportRtOutput.build().getCommunities().getCommunities(),
        contains(ExtendedCommunity.target(20L, 20L)));

    // An undefined route map permits everything.
    assertThat(leaks.get("GREEN").getExportPolicy(), nullValue());
  }

  @Test
  void testVrfEvpnRouteMapReferences() throws IOException {
    String hostname = "arista_bgp_vrf_evpn_route_map";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(ccae, hasUndefinedReference(filename, ROUTE_MAP, "RM-UNDEFINED"));
    assertThat(ccae, hasNumReferrers(filename, ROUTE_MAP, "RM-IMPORT", 1));
    assertThat(ccae, hasNumReferrers(filename, ROUTE_MAP, "RM-EXPORT", 1));
  }

  @Test
  void testAddressFamilyExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_af");
    AristaBgpVrf vrf = config.getAristaBgp().getDefaultVrf();
    AristaBgpVrfIpv4UnicastAddressFamily ipv4af = vrf.getV4UnicastAf();
    AristaBgpVrfIpv6UnicastAddressFamily ipv6af = vrf.getV6UnicastAf();
    assertThat(ipv4af, notNullValue());
    AristaBgpVrfEvpnAddressFamily evpnaf = config.getAristaBgp().getDefaultVrf().getEvpnAf();
    assertThat(evpnaf, notNullValue());

    {
      assertThat(vrf.getV4neighbors(), hasKey(Ip.parse("1.1.1.1")));
      AristaBgpNeighborAddressFamily v4 = ipv4af.getNeighbor(Ip.parse("1.1.1.1"));
      assertThat(v4, notNullValue());
      assertThat(v4.getActivate(), equalTo(Boolean.TRUE));
      AristaBgpNeighborAddressFamily evpn = evpnaf.getNeighbor(Ip.parse("1.1.1.1"));
      assertThat(evpn, notNullValue());
      assertThat(evpn.getActivate(), equalTo(Boolean.TRUE));
    }
    {
      assertThat(vrf.getV4neighbors(), hasKey(Ip.parse("2.2.2.2")));
      AristaBgpNeighborAddressFamily v4 = ipv4af.getNeighbor(Ip.parse("2.2.2.2"));
      assertThat(v4, notNullValue());
      assertThat(v4.getActivate(), equalTo(Boolean.FALSE));
      AristaBgpNeighborAddressFamily evpn = evpnaf.getNeighbor(Ip.parse("2.2.2.2"));
      assertThat(evpn, nullValue());
    }
    {
      assertThat(config.getAristaBgp().getPeerGroups(), hasKey("PG"));
      AristaBgpNeighborAddressFamily v4 = ipv4af.getPeerGroup("PG");
      assertThat(v4, nullValue());
      AristaBgpNeighborAddressFamily evpn = evpnaf.getPeerGroup("PG");
      assertThat(evpn, notNullValue());
      assertThat(evpn.getActivate(), equalTo(Boolean.TRUE));
      AristaBgpNeighborAddressFamily v6 = ipv6af.getPeerGroup("PG");
      assertThat(v6, notNullValue());
      assertThat(v6.getActivate(), equalTo(Boolean.TRUE));
    }
    {
      Ip neighbor = Ip.parse("3.3.3.3");
      assertThat(vrf.getV4neighbors(), not(hasKey(neighbor)));
      AristaBgpVrf vrf1 = config.getAristaBgp().getVrfs().get("vrf1");
      assertThat(vrf1.getV4neighbors(), hasKey(neighbor));
      assertTrue(vrf1.getV4UnicastAf().getNeighbor(neighbor).getActivate());
      assertThat(vrf1.getV4UnicastAf().getNeighbor(neighbor).getRouteMapOut(), equalTo("RM1"));
    }
  }

  @Test
  void testNetworkExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_network");
    {
      Prefix prefix = Prefix.parse("1.1.1.0/24");
      AristaBgpNetworkConfiguration network =
          config.getAristaBgp().getDefaultVrf().getV4UnicastAf().getNetworks().get(prefix);
      assertThat(network, notNullValue());
      assertThat(network.getRouteMap(), nullValue());
    }
    {
      Prefix prefix = Prefix.parse("1.1.2.0/24");
      AristaBgpNetworkConfiguration network =
          config.getAristaBgp().getDefaultVrf().getV4UnicastAf().getNetworks().get(prefix);
      assertThat(network, notNullValue());
      assertThat(network.getRouteMap(), nullValue());
    }
    {
      Prefix prefix = Prefix.parse("1.1.3.0/24");
      AristaBgpVrf vrf = config.getAristaBgp().getDefaultVrf();
      AristaBgpVrfIpv4UnicastAddressFamily v4UnicastAf = vrf.getV4UnicastAf();
      AristaBgpNetworkConfiguration network = v4UnicastAf.getNetworks().get(prefix);
      assertThat(network, notNullValue());
      assertThat(network.getRouteMap(), equalTo("RM"));
      // Ensure parser didn't go into "router bgp" context and stayed in "address family ipv4"
      assertNull(vrf.getNextHopUnchanged());
      assertTrue(v4UnicastAf.getNextHopUnchanged());
    }
  }

  @Test
  void testVxlanExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_vxlan");
    assertThat(config.getEosVxlan().getArpReplyRelay(), equalTo(true));
    assertThat(config.getEosVxlan().getVrfToVni(), hasEntry("TENANT", 10000));
    assertThat(config.getEosVxlan().getVlanVnis(), hasEntry(1, 10001));
  }

  @Test
  void testVxlanConversion() {
    Configuration config = parseConfig("arista_vxlan");
    {
      Layer3Vni vniSettings = config.getVrfs().get("TENANT").getLayer3Vnis().get(10000);
      assertThat(vniSettings.getSrcVrf(), equalTo(DEFAULT_VRF_NAME));
      assertThat(vniSettings.getLearnedNexthopVtepIps(), empty());
    }
    {
      Layer2Vni vniSettings = config.getDefaultVrf().getLayer2Vnis().get(10001);
      assertThat(
          vniSettings.getBumTransportMethod(), equalTo(BumTransportMethod.UNICAST_FLOOD_GROUP));
      assertThat(vniSettings.getBumTransportIps(), empty());
    }
    {
      Layer2Vni vniSettings = config.getDefaultVrf().getLayer2Vnis().get(10002);
      assertThat(
          vniSettings.getBumTransportMethod(), equalTo(BumTransportMethod.UNICAST_FLOOD_GROUP));
      assertThat(vniSettings.getBumTransportIps(), empty());
    }
  }

  // xfail until we support activating Vlan interfaces via VXLAN
  @Test
  void testVxlanVlanActivationConversion() {
    assertThrows(
        AssertionError.class,
        () -> {
          Configuration config = parseConfig("arista_vxlan_vlan_activation");
          assertThat(config, hasInterface("Vlan6", isActive(false)));
          assertThat(config, hasInterface("Vlan5", isActive()));
        });
  }

  @Test
  void testRedistributeExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_redistribute");
    {
      Map<AristaRedistributeType, AristaBgpRedistributionPolicy> redistributionPolicies =
          config.getAristaBgp().getDefaultVrf().getRedistributionPolicies();
      assertThat(
          redistributionPolicies,
          hasEntry(
              AristaRedistributeType.CONNECTED,
              new AristaBgpRedistributionPolicy(AristaRedistributeType.CONNECTED, "RM")));
    }
    {
      Map<AristaRedistributeType, AristaBgpRedistributionPolicy> redistributionPolicies =
          config.getAristaBgp().getVrfs().get("tenant").getRedistributionPolicies();
      assertThat(
          redistributionPolicies,
          hasEntry(
              AristaRedistributeType.STATIC,
              new AristaBgpRedistributionPolicy(AristaRedistributeType.STATIC, "RM2")));
    }
  }

  @Test
  void testRedistributeOspfExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_redistribute_ospf");
    {
      AristaBgpVrf vrf = config.getAristaBgp().getVrfs().get("vrf1");
      assertThat(
          vrf.getRedistributionPolicies().get(OSPF),
          equalTo(new AristaBgpRedistributionPolicy(OSPF, "ALLOW_10")));
    }
    {
      AristaBgpVrf vrf = config.getAristaBgp().getVrfs().get("vrf2");
      assertThat(
          vrf.getRedistributionPolicies().get(OSPF_INTERNAL),
          equalTo(new AristaBgpRedistributionPolicy(OSPF_INTERNAL, "ALLOW_10")));
    }
    {
      AristaBgpVrf vrf = config.getAristaBgp().getVrfs().get("vrf3");
      assertThat(
          vrf.getRedistributionPolicies().get(OSPF_EXTERNAL),
          equalTo(new AristaBgpRedistributionPolicy(OSPF_EXTERNAL, "ALLOW_10")));
    }
    {
      AristaBgpVrf vrf = config.getAristaBgp().getVrfs().get("vrf4");
      assertThat(
          vrf.getRedistributionPolicies().get(OSPF_NSSA_EXTERNAL),
          equalTo(new AristaBgpRedistributionPolicy(OSPF_NSSA_EXTERNAL, "ALLOW_10")));
    }
    {
      AristaBgpVrf vrf = config.getAristaBgp().getVrfs().get("vrf5");
      assertThat(
          vrf.getRedistributionPolicies().get(OSPF_NSSA_EXTERNAL_TYPE_1),
          equalTo(new AristaBgpRedistributionPolicy(OSPF_NSSA_EXTERNAL_TYPE_1, "ALLOW_10")));
    }
    {
      AristaBgpVrf vrf = config.getAristaBgp().getVrfs().get("vrf6");
      assertThat(
          vrf.getRedistributionPolicies().get(OSPF_NSSA_EXTERNAL_TYPE_2),
          equalTo(new AristaBgpRedistributionPolicy(OSPF_NSSA_EXTERNAL_TYPE_2, "ALLOW_10")));
    }
  }

  @Test
  void testOspfRedistributeDefaultMetric() {
    Configuration c = parseConfig("arista_ospf_redistribute_metric");
    Prefix prefix = Prefix.parse("10.1.0.0/16");
    RoutingPolicy policy =
        c.getRoutingPolicies().get(generatedOspfExportPolicyName(DEFAULT_VRF_NAME, "1"));
    GeneratedRoute aggregate = GeneratedRoute.builder().setNetwork(prefix).build();
    Bgpv4Route bgp = Bgpv4Route.testBuilder().setNetwork(prefix).build();
    ConnectedRoute connected = new ConnectedRoute(prefix, "Loopback0");
    org.batfish.datamodel.StaticRoute staticRoute =
        org.batfish.datamodel.StaticRoute.testBuilder().setNetwork(prefix).build();

    // BGP routes, including aggregates, have metric 1. Other protocols have metric 10.
    assertThat(redistributedMetric(policy, aggregate), equalTo(1L));
    assertThat(redistributedMetric(policy, bgp), equalTo(1L));
    assertThat(redistributedMetric(policy, connected), equalTo(10L));
    assertThat(redistributedMetric(policy, staticRoute), equalTo(10L));

    // default-metric applies to BGP routes too.
    RoutingPolicy vrfPolicy =
        c.getRoutingPolicies().get(generatedOspfExportPolicyName("vrf1", "2"));
    assertThat(redistributedMetric(vrfPolicy, aggregate), equalTo(50L));
    assertThat(redistributedMetric(vrfPolicy, bgp), equalTo(50L));
  }

  private static long redistributedMetric(RoutingPolicy policy, AbstractRoute route) {
    OspfExternalRoute.Builder builder = OspfExternalRoute.builder();
    builder.setNetwork(route.getNetwork());
    assertTrue(policy.process(route, builder, Direction.OUT));
    return builder.getMetric();
  }

  @Test
  void testRedistributeOspfConversion() {
    Configuration config = parseConfig("arista_bgp_redistribute_ospf");
    Prefix prefix = Prefix.parse("10.1.1.0/24");
    OspfIntraAreaRoute intra =
        OspfIntraAreaRoute.builder()
            .setNetwork(prefix)
            .setNextHop(NextHopDiscard.instance())
            .build();
    OspfInterAreaRoute inter =
        OspfInterAreaRoute.builder()
            .setNetwork(prefix)
            .setNextHop(NextHopDiscard.instance())
            .setArea(0)
            .build();
    OspfExternalType1Route ext1 =
        (OspfExternalType1Route)
            OspfExternalType1Route.builder()
                .setNetwork(prefix)
                .setNextHop(NextHopDiscard.instance())
                .setLsaMetric(0)
                .setArea(0)
                .setCostToAdvertiser(1)
                .setAdvertiser("node")
                .build();
    OspfExternalType2Route ext2 =
        (OspfExternalType2Route)
            OspfExternalType2Route.builder()
                .setNetwork(prefix)
                .setNextHop(NextHopDiscard.instance())
                .setLsaMetric(0)
                .setArea(0)
                .setAdvertiser("node")
                .setCostToAdvertiser(1)
                .build();
    Builder builder = Bgpv4Route.testBuilder();
    {
      String policyName = generatedBgpRedistributionPolicyName("vrf1");
      RoutingPolicy policy = config.getRoutingPolicies().get(policyName);
      assertTrue(policy.process(intra, builder, Direction.OUT));
      assertTrue(policy.process(inter, builder, Direction.OUT));
      assertTrue(policy.process(ext1, builder, Direction.OUT));
      assertTrue(policy.process(ext2, builder, Direction.OUT));
    }
    {
      String policyName = generatedBgpRedistributionPolicyName("vrf2");
      RoutingPolicy policy = config.getRoutingPolicies().get(policyName);
      assertTrue(policy.process(intra, builder, Direction.OUT));
      assertTrue(policy.process(inter, builder, Direction.OUT));
      assertFalse(policy.process(ext1, builder, Direction.OUT));
      assertFalse(policy.process(ext2, builder, Direction.OUT));
    }
    {
      String policyName = generatedBgpRedistributionPolicyName("vrf3");
      RoutingPolicy policy = config.getRoutingPolicies().get(policyName);
      assertFalse(policy.process(intra, builder, Direction.OUT));
      assertFalse(policy.process(inter, builder, Direction.OUT));
      assertTrue(policy.process(ext1, builder, Direction.OUT));
      assertTrue(policy.process(ext2, builder, Direction.OUT));
    }
    // TODO: support for nssa-external variants
  }

  /**
   * A {@code redistribute static} route-map does not change a connected route exported by a {@code
   * network} statement.
   */
  @Test
  void testBgpRedistributeRouteMapOtherProtocol() {
    Configuration c = parseConfig("arista_bgp_redistribute_route_map_other_protocol");
    RoutingPolicy policy =
        c.getRoutingPolicies().get(generatedBgpRedistributionPolicyName(DEFAULT_VRF_NAME));
    ConnectedRoute connected = new ConnectedRoute(Prefix.parse("10.255.0.1/32"), "Loopback0");
    Bgpv4Route.Builder builder = Bgpv4Route.testBuilder().setNetwork(connected.getNetwork());
    assertTrue(policy.process(connected, builder, Direction.OUT));
    assertThat(builder.getMetric(), equalTo(0L));
  }

  @Test
  void testRouteMapMatchAsExtraction() {
    AristaConfiguration vc = parseVendorConfig("arista_route_map_match_as");
    RouteMapClause clause = vc.getRouteMaps().get("IN").getClauses().get(10);
    assertThat(clause.getMatchList(), contains(isA(RouteMapMatchAsLine.class)));
    assertThat(((RouteMapMatchAsLine) clause.getMatchList().get(0)).getAsn(), equalTo(65001L));
  }

  /** On import, {@code match as} matches the remote AS of the session. */
  @Test
  void testRouteMapMatchAsImport() {
    Configuration c = parseConfig("arista_route_map_match_as");
    // The path does not matter: here it starts with an AS other than the remote AS.
    Bgpv4Route route = matchAsRoute(RoutingProtocol.BGP, 65019L);
    assertThat(importLocalPreference(c, "10.0.1.1", 65000, 65001, route), equalTo(101L));
    assertThat(importLocalPreference(c, "10.0.2.1", 65100, 65002, route), equalTo(199L));
    assertThat(importLocalPreference(c, "10.0.3.1", 65000, 65000, route), equalTo(120L));
  }

  /** A dynamic neighbor accepts many remote ASes, so the AS path tells them apart. */
  @Test
  void testRouteMapMatchAsImportDynamicNeighbor() {
    Configuration c = parseConfig("arista_route_map_match_as");
    String policy =
        c.getDefaultVrf()
            .getBgpProcess()
            .getPassiveNeighbors()
            .get(Prefix.parse("10.0.4.0/24"))
            .getIpv4UnicastAddressFamily()
            .getImportPolicy();
    BgpSessionProperties session = matchAsSession("10.0.4.1", 65000, 65001);
    for (Map.Entry<Long, Long> asnToLocalPref :
        ImmutableMap.of(65001L, 101L, 65002L, 199L).entrySet()) {
      Bgpv4Route route = matchAsRoute(RoutingProtocol.BGP, asnToLocalPref.getKey());
      Bgpv4Route.Builder builder = route.toBuilder();
      assertTrue(
          c.getRoutingPolicies()
              .get(policy)
              .processBgpRoute(route, builder, session, Direction.IN, null));
      assertThat(builder.getLocalPreference(), equalTo(asnToLocalPref.getValue()));
    }
  }

  /**
   * On export, {@code match as} matches the AS of the neighbor an eBGP route was learned from, the
   * {@code router bgp} AS for an iBGP-learned route, and the session's local AS for a local route.
   */
  @Test
  void testRouteMapMatchAsExport() {
    Configuration c = parseConfig("arista_route_map_match_as");
    Bgpv4Route ebgp = matchAsRoute(RoutingProtocol.BGP, 65001L);
    Bgpv4Route ibgp = matchAsRoute(RoutingProtocol.IBGP);
    Bgpv4Route local = matchAsRoute(RoutingProtocol.CONNECTED);

    // 201 also shows that "continue" reaches the later clauses, which do not match.
    assertThat(exportMetric(c, "10.0.1.1", 65000, 65001, ebgp), equalTo(201L));
    assertThat(exportMetric(c, "10.0.2.1", 65100, 65002, ebgp), equalTo(201L));
    assertThat(exportMetric(c, "10.0.1.1", 65000, 65001, ibgp), equalTo(200L));
    assertThat(exportMetric(c, "10.0.2.1", 65100, 65002, ibgp), equalTo(200L));
    assertThat(exportMetric(c, "10.0.1.1", 65000, 65001, local), equalTo(200L));
    assertThat(exportMetric(c, "10.0.2.1", 65100, 65002, local), equalTo(210L));
  }

  /**
   * In a confederation, {@code match as} matches a local route against the confederation identifier
   * toward a neighbor outside the confederation, and the member AS toward one inside it.
   */
  @Test
  void testRouteMapMatchAsExportConfederation() {
    Configuration c = parseConfig("arista_route_map_match_as_confederation");
    Bgpv4Route local = matchAsRoute(RoutingProtocol.CONNECTED);

    assertThat(exportMetric(c, "10.0.1.1", 65021, 65022, local), equalTo(321L));
    assertThat(exportMetric(c, "10.0.2.1", 65020, 65023, local), equalTo(320L));
  }

  /** {@code match as} never matches in a {@code network} statement's route-map. */
  @Test
  void testRouteMapMatchAsNetwork() {
    Configuration c = parseConfig("arista_route_map_match_as");
    RoutingPolicy policy =
        c.getRoutingPolicies().get(generatedBgpRedistributionPolicyName(DEFAULT_VRF_NAME));
    ConnectedRoute connected = new ConnectedRoute(Prefix.parse("10.255.1.1/32"), "Loopback1");
    Bgpv4Route.Builder builder = Bgpv4Route.testBuilder().setNetwork(connected.getNetwork());
    assertTrue(policy.process(connected, builder, Direction.OUT));
    assertThat(builder.getMetric(), equalTo(20L));
  }

  private static @Nonnull Bgpv4Route matchAsRoute(RoutingProtocol srcProtocol, Long... asPath) {
    return Bgpv4Route.testBuilder()
        .setNetwork(Prefix.parse("10.1.0.0/24"))
        .setSrcProtocol(srcProtocol)
        .setAsPath(AsPath.ofSingletonAsSets(asPath))
        .build();
  }

  private static @Nonnull BgpSessionProperties matchAsSession(
      String peer, long localAs, long remoteAs) {
    return BgpSessionProperties.builder()
        .setLocalAs(localAs)
        .setRemoteAs(remoteAs)
        .setLocalIp(Ip.create(Ip.parse(peer).asLong() - 1))
        .setRemoteIp(Ip.parse(peer))
        .setSessionType(localAs == remoteAs ? SessionType.IBGP : SessionType.EBGP_SINGLEHOP)
        .build();
  }

  private static long importLocalPreference(
      Configuration c, String peer, long localAs, long remoteAs, Bgpv4Route route) {
    String policy =
        c.getDefaultVrf()
            .getBgpProcess()
            .getActiveNeighbors()
            .get(Ip.parse(peer))
            .getIpv4UnicastAddressFamily()
            .getImportPolicy();
    Bgpv4Route.Builder builder = route.toBuilder();
    assertTrue(
        c.getRoutingPolicies()
            .get(policy)
            .processBgpRoute(
                route, builder, matchAsSession(peer, localAs, remoteAs), Direction.IN, null));
    return builder.getLocalPreference();
  }

  private static long exportMetric(
      Configuration c, String peer, long localAs, long remoteAs, Bgpv4Route route) {
    String policy =
        c.getDefaultVrf()
            .getBgpProcess()
            .getActiveNeighbors()
            .get(Ip.parse(peer))
            .getIpv4UnicastAddressFamily()
            .getExportPolicy();
    Bgpv4Route.Builder builder = route.toBuilder();
    assertTrue(
        c.getRoutingPolicies()
            .get(policy)
            .processBgpRoute(
                route, builder, matchAsSession(peer, localAs, remoteAs), Direction.OUT, null));
    return builder.getMetric();
  }

  @Test
  void testHumanName() {
    Configuration c = parseConfig("arista-humanname");
    assertThat(c.getHumanName(), equalTo("ARISTA-HUMANNAME"));
  }

  @Test
  void testInterfaceConversion() {
    Configuration c = parseConfig("arista_interface", true);
    assertThat(
        c,
        hasInterface(
            "Ethernet1",
            allOf(
                hasInterfaceType(InterfaceType.PHYSICAL),
                hasVrf(hasName(equalTo("VRF_1"))),
                hasSwitchPortMode(SwitchportMode.NONE),
                hasSwitchPortEncapsulation(SwitchportEncapsulationType.DOT1Q),
                hasEncapsulationVlan(7))));
    assertThat(
        c,
        hasInterface(
            "Ethernet2",
            allOf(
                hasInterfaceType(InterfaceType.PHYSICAL),
                hasSwitchPortMode(SwitchportMode.NONE),
                hasVrf(hasName(equalTo("VRF_2"))))));
    assertThat(
        c,
        hasInterface(
            "Ethernet3",
            allOf(
                hasInterfaceType(InterfaceType.PHYSICAL),
                hasSwitchPortMode(SwitchportMode.ACCESS),
                hasAccessVlan(1),
                isActive())));
    assertThat(
        c,
        hasInterface(
            "Ethernet4",
            allOf(
                hasInterfaceType(InterfaceType.PHYSICAL),
                hasSwitchPortMode(SwitchportMode.NONE),
                isActive())));
    assertThat(
        c,
        hasInterface(
            "Ethernet4.400",
            allOf(
                hasInterfaceType(InterfaceType.LOGICAL),
                hasSwitchPortMode(SwitchportMode.NONE),
                hasEncapsulationVlan(400),
                hasAllAddresses(
                    contains(
                        ConcreteInterfaceAddress.parse("4.4.4.4/24"),
                        ConcreteInterfaceAddress.parse("5.5.5.5/32"))),
                hasAddressMetadata(
                    equalTo(
                        ImmutableSortedMap.of(
                            ConcreteInterfaceAddress.parse("4.4.4.4/24"),
                            ConnectedRouteMetadata.builder().setGenerateLocalRoute(false).build(),
                            ConcreteInterfaceAddress.parse("5.5.5.5/32"),
                            ConnectedRouteMetadata.builder()
                                .setGenerateLocalRoute(false)
                                .build()))),
                isActive())));
    assertThat(c, hasInterface("UnconnectedEthernet5", hasInterfaceType(InterfaceType.UNKNOWN)));
  }

  @Test
  void testInterfaceIpUnnumberedExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_interface_ip_unnumbered");
    org.batfish.vendor.arista.representation.Interface eth1 =
        config.getInterfaces().get("Ethernet1");
    assertThat(eth1.getUnnumberedSourceInterface(), equalTo("Loopback0"));
    assertThat(eth1.getAddress(), nullValue());
    org.batfish.vendor.arista.representation.Interface eth2 =
        config.getInterfaces().get("Ethernet2");
    assertThat(eth2.getUnnumberedSourceInterface(), equalTo("Loopback0"));
    org.batfish.vendor.arista.representation.Interface lo0 =
        config.getInterfaces().get("Loopback0");
    assertThat(lo0.getUnnumberedSourceInterface(), nullValue());
  }

  @Test
  void testInterfaceIpUnnumberedConversion() {
    Configuration c = parseConfig("arista_interface_ip_unnumbered", true);
    ConcreteInterfaceAddress loopbackAddr = ConcreteInterfaceAddress.parse("10.0.0.1/32");
    UnnumberedAddress unnumberedAddr = UnnumberedAddress.of("Loopback0", Ip.parse("10.0.0.1"));
    // Loopback0 has its own concrete address
    assertThat(c, hasInterface("Loopback0", hasAllAddresses(contains(loopbackAddr))));
    // Unnumbered interfaces get UnnumberedAddress, not ConcreteInterfaceAddress
    Interface eth1 = c.getAllInterfaces().get("Ethernet1");
    assertThat(eth1.getAddress(), equalTo(unnumberedAddr));
    assertThat(eth1.getAllAddresses(), contains(unnumberedAddr));
    assertThat(eth1.getAllConcreteAddresses(), empty());
    assertThat(eth1.getAddressMetadata(), anEmptyMap());
    // OSPF addresses set for neighbor formation
    assertThat(eth1.getOspfSettings(), notNullValue());
    assertThat(eth1.getOspfSettings().getOspfAddresses().getAddresses(), contains(loopbackAddr));
    // No address is borrowed from an interface that is shut down, has no address, or is undefined
    for (String name : ImmutableList.of("Ethernet3", "Ethernet4", "Ethernet5")) {
      Interface iface = c.getAllInterfaces().get(name);
      assertThat(name, iface.getAddress(), nullValue());
      assertThat(name, iface.getAllAddresses(), empty());
      assertThat(name, iface.getOspfSettings().getOspfAddresses(), nullValue());
    }
  }

  @Test
  void testInterfaceIpUnnumberedReferences() throws IOException {
    String hostname = "arista_interface_ip_unnumbered";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    // Loopback0 is referenced by two unnumbered interfaces + its own self-ref
    assertThat(ccae, hasNumReferrers(filename, INTERFACE, "Loopback0", 3));
  }

  @Test
  void testMacAccessList() throws IOException {
    String hostname = "arista_mac_access_list";
    String filename = "configs/" + hostname;

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(
        ccae,
        allOf(
            hasNumReferrers(filename, MAC_ACCESS_LIST, "referenced", 2),
            hasNumReferrers(filename, MAC_ACCESS_LIST, "unused", 0),
            hasUndefinedReference(filename, MAC_ACCESS_LIST, "undefinedIn"),
            hasUndefinedReference(filename, MAC_ACCESS_LIST, "undefinedOut")));
  }

  @Test
  void testMulticastParsing() {
    // doesn't crash.
    parseVendorConfig("arista_multicast");
  }

  @Test
  void testVrrpConversion() {
    Configuration c = parseConfig("arista_vrrp");
    assertThat(c.getAllInterfaces(), hasKey("Vlan20"));
    Interface i = c.getAllInterfaces().get("Vlan20");
    assertThat(i.getVrrpGroups(), hasKey(1));
    VrrpGroup group = i.getVrrpGroups().get(1);
    assertThat(group.getVirtualAddresses(), hasKeys(i.getName()));
    assertThat(group.getVirtualAddresses().get(i.getName()), contains(Ip.parse("1.2.3.4")));
    assertThat(group.getSourceAddress(), equalTo(ConcreteInterfaceAddress.parse("2.2.2.2/24")));
    assertThat(group.getPriority(), equalTo(200));
    assertFalse(group.getPreempt());
    assertTrue(i.getVrrpGroups().get(2).getPreempt());
    assertTrue(i.getVrrpGroups().get(3).getPreempt());
    assertTrue(i.getVrrpGroups().get(4).getPreempt());
  }

  @Test
  void testVrrpExtraction() {
    AristaConfiguration c = parseVendorConfig("arista_vrrp");
    assertThat(c.getInterfaces(), hasKey("Vlan20"));
    assertThat(c.getVrrpGroups(), hasKey("Vlan20"));
    VrrpInterface vrrpI = c.getVrrpGroups().get("Vlan20");
    assertThat(vrrpI.getVrrpGroups(), hasKeys(1, 2, 3, 4));
    org.batfish.vendor.arista.representation.VrrpGroup g = vrrpI.getVrrpGroups().get(1);
    assertThat(g.getVirtualAddress(), equalTo(Ip.parse("1.2.3.4")));
    assertThat(g.getPriority(), equalTo(200));
    // preempt defaults to on, so only the negation appears in a running config
    assertFalse(g.getPreempt());
    // affirmative form, with and without a delay
    assertTrue(vrrpI.getVrrpGroups().get(2).getPreempt());
    assertTrue(vrrpI.getVrrpGroups().get(3).getPreempt());
    // no preempt statement at all
    assertTrue(vrrpI.getVrrpGroups().get(4).getPreempt());
  }

  @Test
  void testEvpnConversion() {
    Configuration c = parseConfig("arista_evpn");
    Ip[] neighborIPs = {Ip.parse("192.168.255.1"), Ip.parse("192.168.255.2")};
    for (Ip ip : neighborIPs) {
      BgpActivePeerConfig neighbor = c.getDefaultVrf().getBgpProcess().getActiveNeighbors().get(ip);
      EvpnAddressFamily af = neighbor.getEvpnAddressFamily();
      assertThat(af, notNullValue());
      assertThat(af.getAddressFamilyCapabilities().getAllowRemoteAsOut(), equalTo(ALWAYS));
      assertThat(af.getNveIp(), equalTo(Ip.parse("192.168.254.3")));
      assertThat(
          af.getL2VNIs(),
          equalTo(
              ImmutableSet.of(
                  Layer2VniConfig.builder()
                      .setVrf("Tenant_A_OPZone")
                      .setVni(10110)
                      .setRouteDistinguisher(RouteDistinguisher.parse("192.168.255.3:10110"))
                      .setImportRouteTarget(ExtendedCommunity.target(10110, 10110).matchString())
                      .setRouteTarget(ExtendedCommunity.target(10110, 10110))
                      .build(),
                  Layer2VniConfig.builder()
                      .setVrf("Tenant_B_OPZone")
                      .setVni(10210)
                      .setRouteDistinguisher(RouteDistinguisher.parse("192.168.255.3:10210"))
                      .setImportRouteTarget(ExtendedCommunity.target(10210, 10210).matchString())
                      .setRouteTarget(ExtendedCommunity.target(10210, 10210))
                      .build())));

      assertThat(
          af.getL3VNIs(),
          equalTo(
              ImmutableSet.of(
                  Layer3VniConfig.builder()
                      .setVrf("Tenant_A_OPZone")
                      .setVni(50101)
                      .setRouteDistinguisher(RouteDistinguisher.parse("192.168.255.3:50101"))
                      .setImportRouteTarget(ExtendedCommunity.target(50101, 50101).matchString())
                      .setRouteTarget(ExtendedCommunity.target(50101, 50101))
                      .setAdvertiseV4Unicast(true)
                      .build(),
                  Layer3VniConfig.builder()
                      .setVrf("Tenant_B_OPZone")
                      .setVni(50201)
                      .setRouteDistinguisher(RouteDistinguisher.parse("192.168.255.3:50201"))
                      .setImportRouteTarget(ExtendedCommunity.target(50201, 50201).matchString())
                      .setRouteTarget(ExtendedCommunity.target(50201, 50201))
                      .setAdvertiseV4Unicast(true)
                      .build())));
    }
  }

  /**
   * Ensure that when L2 VNIs are present and no bgp VRFs are defined, we do not make a BGP process
   * for non-default VRF.
   */
  @Test
  void testEvpnConversionL2VnisOnly() {
    Configuration c = parseConfig("arista_evpn_l2_vni_only");
    assertThat(c, ConfigurationMatchers.hasVrf("vrf1", hasBgpProcess(nullValue())));
    assertThat(c.getDefaultVrf().getLayer2Vnis(), hasKey(10030));
  }

  @Test
  void testEvpnConversionVlanWithoutSvi() {
    Configuration c = parseConfig("arista_evpn_vlan_without_svi");
    BgpActivePeerConfig peer =
        c.getDefaultVrf().getBgpProcess().getActiveNeighbors().get(Ip.parse("10.0.0.1"));
    assertThat(
        peer.getEvpnAddressFamily().getL2VNIs(),
        contains(
            Layer2VniConfig.builder()
                .setVrf(DEFAULT_VRF_NAME)
                .setVni(10020)
                .setRouteDistinguisher(RouteDistinguisher.parse("10.255.0.1:10020"))
                .setImportRouteTarget(ExtendedCommunity.target(10020, 10020).matchString())
                .setRouteTarget(ExtendedCommunity.target(10020, 10020))
                .build()));
  }

  @Test
  void testBgpSendCommunityExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_send_community");
    AristaBgpVrf vrf = config.getAristaBgp().getDefaultVrf();
    {
      Ip ip = Ip.parse("1.1.1.1");
      assertThat(vrf.getV4neighbors(), hasKey(ip));
      assertTrue(vrf.getV4neighbors().get(ip).getSendCommunity());
      assertTrue(vrf.getV4neighbors().get(ip).getSendExtendedCommunity());
    }
    {
      Ip ip = Ip.parse("1.1.1.2");
      assertThat(vrf.getV4neighbors(), hasKey(ip));
      assertTrue(vrf.getV4neighbors().get(ip).getSendCommunity());
      assertNull(vrf.getV4neighbors().get(ip).getSendExtendedCommunity());
    }
    {
      Ip ip = Ip.parse("1.1.1.3");
      assertThat(vrf.getV4neighbors(), hasKey(ip));
      assertNull(vrf.getV4neighbors().get(ip).getSendCommunity());
      assertTrue(vrf.getV4neighbors().get(ip).getSendExtendedCommunity());
    }
    {
      Ip ip = Ip.parse("1.1.1.4");
      assertThat(vrf.getV4neighbors(), hasKey(ip));
      assertTrue(vrf.getV4neighbors().get(ip).getSendCommunity());
      assertTrue(vrf.getV4neighbors().get(ip).getSendExtendedCommunity());
    }
    {
      Ip ip = Ip.parse("1.1.1.5");
      assertThat(vrf.getV4neighbors(), hasKey(ip));
      assertTrue(vrf.getV4neighbors().get(ip).getSendCommunity());
      assertNull(vrf.getV4neighbors().get(ip).getSendExtendedCommunity());
    }
    {
      Ip ip = Ip.parse("1.1.1.6");
      assertThat(vrf.getV4neighbors(), hasKey(ip));
      assertNull(vrf.getV4neighbors().get(ip).getSendCommunity());
      assertTrue(vrf.getV4neighbors().get(ip).getSendExtendedCommunity());
    }
    {
      Ip ip = Ip.parse("1.1.1.7");
      assertThat(vrf.getV4neighbors(), hasKey(ip));
      assertTrue(vrf.getV4neighbors().get(ip).getSendCommunity());
      assertTrue(vrf.getV4neighbors().get(ip).getSendExtendedCommunity());
    }
    {
      String peerGroupName = "PG";
      AristaBgpPeerGroupNeighbor group = config.getAristaBgp().getPeerGroup(peerGroupName);
      assertThat(group, notNullValue());
      assertTrue(group.getSendCommunity());
      assertTrue(group.getSendExtendedCommunity());
    }
    {
      Ip ip = Ip.parse("1.1.1.8");
      assertThat(vrf.getV4neighbors(), hasKey(ip));
      assertNull(vrf.getV4neighbors().get(ip).getSendCommunity());
      assertNull(vrf.getV4neighbors().get(ip).getSendExtendedCommunity());
    }
  }

  @Test
  void testBgpSendCommunityLarge() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_send_community_large");
    AristaBgpVrf vrf = config.getAristaBgp().getDefaultVrf();
    {
      AristaBgpV4Neighbor neighbor = vrf.getV4neighbors().get(Ip.parse("1.1.1.1"));
      assertTrue(neighbor.getSendCommunity());
      assertTrue(neighbor.getSendExtendedCommunity());
    }
    {
      AristaBgpV4Neighbor neighbor = vrf.getV4neighbors().get(Ip.parse("1.1.1.2"));
      assertTrue(neighbor.getSendCommunity());
      assertNull(neighbor.getSendExtendedCommunity());
    }
    {
      AristaBgpV4Neighbor neighbor = vrf.getV4neighbors().get(Ip.parse("1.1.1.3"));
      assertNull(neighbor.getSendCommunity());
      assertTrue(neighbor.getSendExtendedCommunity());
    }
    {
      AristaBgpV4Neighbor neighbor = vrf.getV4neighbors().get(Ip.parse("1.1.1.4"));
      assertNull(neighbor.getSendCommunity());
      assertNull(neighbor.getSendExtendedCommunity());
    }
    // 1.1.1.1 and 1.1.1.5 send all three kinds, which Batfish models
    assertThat(
        config.getWarnings().getParseWarnings(),
        contains(
            allOf(
                hasText("send-community standard large"),
                hasComment(containsString("large communities"))),
            hasText("send-community extended large"),
            hasText("send-community large"),
            hasText("send-community add large"),
            hasText("send-community remove large")));
  }

  @Test
  void testBgpSendCommunityConversion() {
    Configuration config = parseConfig("arista_bgp_send_community");
    BgpProcess proc = config.getDefaultVrf().getBgpProcess();
    {
      Ip ip = Ip.parse("1.1.1.1");
      assertThat(
          proc,
          hasActiveNeighbor(
              ip,
              hasIpv4UnicastAddressFamily(hasAddressFamilyCapabilites(hasSendCommunity(true)))));
      assertThat(
          proc,
          hasActiveNeighbor(
              ip,
              hasIpv4UnicastAddressFamily(
                  hasAddressFamilyCapabilites(hasSendExtendedCommunity(true)))));
    }
    {
      Ip ip = Ip.parse("1.1.1.2");
      assertThat(
          proc,
          hasActiveNeighbor(
              ip,
              hasIpv4UnicastAddressFamily(hasAddressFamilyCapabilites(hasSendCommunity(true)))));
      assertThat(
          proc,
          hasActiveNeighbor(
              ip,
              hasIpv4UnicastAddressFamily(
                  hasAddressFamilyCapabilites(hasSendExtendedCommunity(false)))));
    }
    {
      Ip ip = Ip.parse("1.1.1.3");
      assertThat(
          proc,
          hasActiveNeighbor(
              ip,
              hasIpv4UnicastAddressFamily(hasAddressFamilyCapabilites(hasSendCommunity(false)))));
      assertThat(
          proc,
          hasActiveNeighbor(
              ip,
              hasIpv4UnicastAddressFamily(
                  hasAddressFamilyCapabilites(hasSendExtendedCommunity(true)))));
    }
    {
      Ip ip = Ip.parse("1.1.1.4");
      assertThat(
          proc,
          hasActiveNeighbor(
              ip,
              hasIpv4UnicastAddressFamily(hasAddressFamilyCapabilites(hasSendCommunity(true)))));
      assertThat(
          proc,
          hasActiveNeighbor(
              ip,
              hasIpv4UnicastAddressFamily(
                  hasAddressFamilyCapabilites(hasSendExtendedCommunity(true)))));
    }
    {
      Ip ip = Ip.parse("1.1.1.5");
      assertThat(
          proc,
          hasActiveNeighbor(
              ip,
              hasIpv4UnicastAddressFamily(hasAddressFamilyCapabilites(hasSendCommunity(true)))));
      assertThat(
          proc,
          hasActiveNeighbor(
              ip,
              hasIpv4UnicastAddressFamily(
                  hasAddressFamilyCapabilites(hasSendExtendedCommunity(false)))));
    }
    {
      Ip ip = Ip.parse("1.1.1.6");
      assertThat(
          proc,
          hasActiveNeighbor(
              ip,
              hasIpv4UnicastAddressFamily(hasAddressFamilyCapabilites(hasSendCommunity(false)))));
      assertThat(
          proc,
          hasActiveNeighbor(
              ip,
              hasIpv4UnicastAddressFamily(
                  hasAddressFamilyCapabilites(hasSendExtendedCommunity(true)))));
    }
    {
      Ip ip = Ip.parse("1.1.1.7");
      assertThat(
          proc,
          hasActiveNeighbor(
              ip,
              hasIpv4UnicastAddressFamily(hasAddressFamilyCapabilites(hasSendCommunity(true)))));
      assertThat(
          proc,
          hasActiveNeighbor(
              ip,
              hasIpv4UnicastAddressFamily(
                  hasAddressFamilyCapabilites(hasSendExtendedCommunity(true)))));
    }
    {
      // honor inheritance
      Ip ip = Ip.parse("1.1.1.8");
      assertThat(
          proc,
          hasActiveNeighbor(
              ip,
              hasIpv4UnicastAddressFamily(hasAddressFamilyCapabilites(hasSendCommunity(true)))));
      assertThat(
          proc,
          hasActiveNeighbor(
              ip,
              hasIpv4UnicastAddressFamily(
                  hasAddressFamilyCapabilites(hasSendExtendedCommunity(true)))));
    }
  }

  /**
   * `send-community extended` on an EVPN-activated neighbor must set send-extended-community (not
   * send-community) on the converted EVPN address family. Otherwise route-target extended
   * communities are stripped on EVPN export.
   */
  @Test
  void testEvpnSendExtendedCommunityConversion() {
    Configuration config = parseConfig("arista_evpn_send_extended_community");
    AddressFamilyCapabilities caps =
        config
            .getDefaultVrf()
            .getBgpProcess()
            .getActiveNeighbors()
            .get(Ip.parse("192.168.255.2"))
            .getEvpnAddressFamily()
            .getAddressFamilyCapabilities();
    assertFalse(caps.getSendCommunity());
    assertTrue(caps.getSendExtendedCommunity());
  }

  @Test
  void testAllowasInExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_allowas_in");
    assertThat(config.getAristaBgp().getDefaultVrf().getAllowAsIn(), equalTo(2));
  }

  @Test
  void testAllowasInConversion() {
    Configuration c = parseConfig("arista_bgp_allowas_in");
    {
      BgpActivePeerConfig peerConfig =
          c.getDefaultVrf().getBgpProcess().getActiveNeighbors().get(Ip.parse("1.1.1.1"));
      assertTrue(
          peerConfig
              .getIpv4UnicastAddressFamily()
              .getAddressFamilyCapabilities()
              .getAllowLocalAsIn());
    }
    {
      BgpActivePeerConfig peerConfig =
          c.getDefaultVrf().getBgpProcess().getActiveNeighbors().get(Ip.parse("2.2.2.2"));
      assertTrue(
          peerConfig
              .getIpv4UnicastAddressFamily()
              .getAddressFamilyCapabilities()
              .getAllowLocalAsIn());
      assertTrue(
          peerConfig.getEvpnAddressFamily().getAddressFamilyCapabilities().getAllowLocalAsIn());
    }
  }

  @Test
  void testParseCvx() {
    parseVendorConfig("arista_cvx");
    // don't crash.
  }

  @Test
  void testParseEmail() {
    parseVendorConfig("arista_email");
    // don't crash.
  }

  @Test
  void testParseErrdisable() {
    parseVendorConfig("arista_errdisable");
    // don't crash.
  }

  @Test
  void testParseHardware() {
    parseVendorConfig("arista_hardware");
    // don't crash.
  }

  @Test
  void testParseIgmp() {
    parseVendorConfig("arista_igmp");
    // don't crash.
  }

  @Test
  void testNatParse() {
    parseVendorConfig("arista_nat");
    // don't crash.
  }

  @Test
  void testNatConvert() {
    parseConfig("arista_nat");
    // don't crash.
  }

  @Test
  void testParseAclShowRunAll() {
    String hostname = "arista_acl_show_run_all";
    String filename = "configs/" + hostname;
    Configuration c = parseConfig(hostname);
    // Tests that the ACLs parse and their lines have correct VSIDs
    String standardAclName = "SOME_ACL";
    assertThat(c, hasIpAccessList(standardAclName, hasLines(hasSize(1))));
    AclLine standard = c.getIpAccessLists().get(standardAclName).getLines().get(0);
    assertThat(
        standard.getVendorStructureId(),
        equalTo(
            Optional.of(
                new VendorStructureId(
                    filename,
                    AristaStructureType.IP_ACCESS_LIST_STANDARD_LINE.getDescription(),
                    aclLineStructureName(standardAclName, standard.getName())))));

    String extendedAclName = "SOME_EXT_ACL";
    assertThat(c, hasIpAccessList(extendedAclName, hasLines(hasSize(1))));
    AclLine extended = c.getIpAccessLists().get(extendedAclName).getLines().get(0);
    assertThat(
        extended.getVendorStructureId(),
        equalTo(
            Optional.of(
                new VendorStructureId(
                    filename,
                    AristaStructureType.IPV4_ACCESS_LIST_EXTENDED_LINE.getDescription(),
                    aclLineStructureName(extendedAclName, extended.getName())))));
  }

  @Test
  void testParseBgpShowRunAll() {
    AristaConfiguration c = parseVendorConfig("arista_bgp_show_run_all");
    // Test relies on route-maps configured as the last line of specific address families.
    assertThat(c.getAristaBgp().getPeerGroups().keySet(), containsInAnyOrder("SOME_GROUP"));
    AristaBgpVrf defaultVrf = c.getAristaBgp().getDefaultVrf();
    assertThat(defaultVrf.getAlwaysCompareMed(), equalTo(false));
    assertThat(defaultVrf.getBestpathMedConfed(), equalTo(false));
    Ip neighborIp = Ip.parse("192.0.2.7");
    assertThat(defaultVrf.getV4neighbors().keySet(), contains(neighborIp));
    {
      AristaBgpNeighborAddressFamily evpn = defaultVrf.getEvpnAf().getNeighbor(neighborIp);
      assertThat(evpn, notNullValue());
      assertThat(evpn.getRouteMapIn(), equalTo("EVPN_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv4u = defaultVrf.getV4UnicastAf().getNeighbor(neighborIp);
      assertThat(ipv4u, notNullValue());
      assertThat(ipv4u.getRouteMapIn(), equalTo("IPV4_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv6u = defaultVrf.getV6UnicastAf().getNeighbor(neighborIp);
      assertThat(ipv6u, notNullValue());
      assertThat(ipv6u.getRouteMapIn(), equalTo("IPV6_IN"));
    }
  }

  @Test
  void testBgpAddressFamilyRtMembership() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_rt_membership");
    // The block does not activate the peer group in any modeled address family.
    AristaBgpVrf defaultVrf = config.getAristaBgp().getDefaultVrf();
    assertThat(defaultVrf.getEvpnAf(), nullValue());
    assertThat(defaultVrf.getV4UnicastAf(), nullValue());
    // Parsing continues after the block.
    assertThat(config.getAristaBgp().getAsn(), equalTo(65001L));
    assertThat(defaultVrf.getRouterId(), equalTo(Ip.parse("192.0.2.1")));
    assertThat(
        config.getWarnings().getParseWarnings(),
        contains(
            allOf(
                hasComment("This feature is not currently supported"),
                hasText("neighbor SOME_GROUP activate")),
            allOf(
                hasComment("This feature is not currently supported"),
                hasText("neighbor SOME_GROUP default-route-target only")),
            allOf(
                hasComment("This feature is not currently supported"),
                hasText("neighbor 192.0.2.2 default-route-target"))));
  }

  @Test
  void testParseBgpShowRunAll2() {
    AristaConfiguration c = parseVendorConfig("arista_bgp_show_run_all_2");
    // Test relies on route-maps configured as the last line of specific address families.
    assertThat(
        c.getAristaBgp().getPeerGroups().keySet(), containsInAnyOrder("SOME_GROUP", "OTHER_GROUP"));
    AristaBgpVrf defaultVrf = c.getAristaBgp().getDefaultVrf();
    Ip neighborIp = Ip.parse("192.0.2.7");
    assertThat(defaultVrf.getV4neighbors().keySet(), contains(neighborIp));
    {
      AristaBgpNeighborAddressFamily evpn = defaultVrf.getEvpnAf().getNeighbor(neighborIp);
      assertThat(evpn, notNullValue());
      assertThat(evpn.getRouteMapIn(), equalTo("EVPN_IN"));
    }
    {
      AristaBgpNeighborAddressFamily fs4 = defaultVrf.getFlowSpecV4Af().getNeighbor(neighborIp);
      assertThat(fs4, notNullValue());
      assertThat(fs4.getActivate(), equalTo(Boolean.TRUE));
    }
    {
      AristaBgpNeighborAddressFamily fs6 = defaultVrf.getFlowSpecV6Af().getNeighbor(neighborIp);
      assertThat(fs6, notNullValue());
      assertThat(fs6.getActivate(), equalTo(Boolean.TRUE));
    }
    {
      AristaBgpNeighborAddressFamily ipv4u = defaultVrf.getV4UnicastAf().getNeighbor(neighborIp);
      assertThat(ipv4u, notNullValue());
      assertThat(ipv4u.getRouteMapIn(), equalTo("IPV4_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv4m = defaultVrf.getV4MulticastAf().getNeighbor(neighborIp);
      assertThat(ipv4m, notNullValue());
      assertThat(ipv4m.getRouteMapIn(), equalTo("IPV4MC_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv4lu =
          defaultVrf.getV4LabeledUnicastAf().getNeighbor(neighborIp);
      assertThat(ipv4lu, notNullValue());
      assertThat(ipv4lu.getRouteMapIn(), equalTo("IPV4LU_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv6lu =
          defaultVrf.getV6LabeledUnicastAf().getNeighbor(neighborIp);
      assertThat(ipv6lu, notNullValue());
      assertThat(ipv6lu.getRouteMapIn(), equalTo("IPV6LU_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv6u = defaultVrf.getV6UnicastAf().getNeighbor(neighborIp);
      assertThat(ipv6u, notNullValue());
      assertThat(ipv6u.getRouteMapIn(), equalTo("IPV6_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv6m = defaultVrf.getV6MulticastAf().getNeighbor(neighborIp);
      assertThat(ipv6m, notNullValue());
      assertThat(ipv6m.getRouteMapIn(), equalTo("IPV6MC_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv4sr = defaultVrf.getV4SrTeAf().getNeighbor(neighborIp);
      assertThat(ipv4sr, notNullValue());
      assertThat(ipv4sr.getRouteMapIn(), equalTo("IPV4SRTE_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv6sr = defaultVrf.getV6SrTeAf().getNeighbor(neighborIp);
      assertThat(ipv6sr, notNullValue());
      assertThat(ipv6sr.getRouteMapIn(), equalTo("IPV6SRTE_IN"));
    }
    {
      AristaBgpNeighborAddressFamily vpn4 = defaultVrf.getVpnV4Af().getNeighbor(neighborIp);
      assertThat(vpn4, notNullValue());
      assertThat(vpn4.getRouteMapIn(), equalTo("VPN4_IN"));
    }
    {
      AristaBgpNeighborAddressFamily vpn6 = defaultVrf.getVpnV6Af().getNeighbor(neighborIp);
      assertThat(vpn6, notNullValue());
      assertThat(vpn6.getRouteMapIn(), equalTo("VPN6_IN"));
    }
  }

  @Test
  void testParseBgpShowRunAll3() {
    AristaConfiguration c = parseVendorConfig("arista_bgp_show_run_all_3");
    // Test relies on route-maps configured as the last line of specific address families.
    assertThat(c.getAristaBgp().getVrfs().keySet(), containsInAnyOrder("default", "a"));
    assertThat(c.getAristaBgp().getPeerGroups().keySet(), containsInAnyOrder("SOME_GROUP"));
    Ip neighborIp = Ip.parse("192.0.2.7");
    AristaBgpVrf defaultVrf = c.getAristaBgp().getDefaultVrf();
    assertThat(defaultVrf.getV4neighbors().keySet(), contains(neighborIp));
    {
      AristaBgpNeighborAddressFamily evpn = defaultVrf.getEvpnAf().getNeighbor(neighborIp);
      assertThat(evpn, notNullValue());
      assertThat(evpn.getRouteMapIn(), equalTo("EVPN_IN"));
    }
    {
      AristaBgpNeighborAddressFamily fs4 = defaultVrf.getFlowSpecV4Af().getNeighbor(neighborIp);
      assertThat(fs4, notNullValue());
      assertThat(fs4.getActivate(), equalTo(Boolean.TRUE));
    }
    {
      AristaBgpNeighborAddressFamily fs6 = defaultVrf.getFlowSpecV6Af().getNeighbor(neighborIp);
      assertThat(fs6, notNullValue());
      assertThat(fs6.getActivate(), equalTo(Boolean.TRUE));
    }
    {
      AristaBgpNeighborAddressFamily ipv4u = defaultVrf.getV4UnicastAf().getNeighbor(neighborIp);
      assertThat(ipv4u, notNullValue());
      assertThat(ipv4u.getRouteMapIn(), equalTo("IPV4_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv4m = defaultVrf.getV4MulticastAf().getNeighbor(neighborIp);
      assertThat(ipv4m, notNullValue());
      assertThat(ipv4m.getRouteMapIn(), equalTo("IPV4MC_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv4lu =
          defaultVrf.getV4LabeledUnicastAf().getNeighbor(neighborIp);
      assertThat(ipv4lu, notNullValue());
      assertThat(ipv4lu.getRouteMapIn(), equalTo("IPV4LU_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv6lu =
          defaultVrf.getV6LabeledUnicastAf().getNeighbor(neighborIp);
      assertThat(ipv6lu, notNullValue());
      assertThat(ipv6lu.getRouteMapIn(), equalTo("IPV6LU_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv6u = defaultVrf.getV6UnicastAf().getNeighbor(neighborIp);
      assertThat(ipv6u, notNullValue());
      assertThat(ipv6u.getRouteMapIn(), equalTo("IPV6_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv6m = defaultVrf.getV6MulticastAf().getNeighbor(neighborIp);
      assertThat(ipv6m, notNullValue());
      assertThat(ipv6m.getRouteMapIn(), equalTo("IPV6MC_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv4sr = defaultVrf.getV4SrTeAf().getNeighbor(neighborIp);
      assertThat(ipv4sr, notNullValue());
      assertThat(ipv4sr.getRouteMapIn(), equalTo("IPV4SRTE_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv6sr = defaultVrf.getV6SrTeAf().getNeighbor(neighborIp);
      assertThat(ipv6sr, notNullValue());
      assertThat(ipv6sr.getRouteMapIn(), equalTo("IPV6SRTE_IN"));
    }
    {
      AristaBgpNeighborAddressFamily vpn4 = defaultVrf.getVpnV4Af().getNeighbor(neighborIp);
      assertThat(vpn4, notNullValue());
      assertThat(vpn4.getRouteMapIn(), equalTo("VPN4_IN"));
    }
    {
      AristaBgpNeighborAddressFamily vpn6 = defaultVrf.getVpnV6Af().getNeighbor(neighborIp);
      assertThat(vpn6, notNullValue());
      assertThat(vpn6.getRouteMapIn(), equalTo("VPN6_IN"));
    }
    /// vrf
    AristaBgpVrf vrfA = c.getAristaBgp().getVrfs().get("a");
    Ip neighborIpA = Ip.parse("192.0.2.8");
    assertThat(vrfA.getV4neighbors().keySet(), contains(neighborIpA));
    {
      AristaBgpNeighborAddressFamily ipv4u = vrfA.getV4UnicastAf().getNeighbor(neighborIpA);
      assertThat(ipv4u, notNullValue());
      assertThat(ipv4u.getRouteMapIn(), equalTo("A-IPV4_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv4m = vrfA.getV4MulticastAf().getNeighbor(neighborIpA);
      assertThat(ipv4m, notNullValue());
      assertThat(ipv4m.getRouteMapIn(), equalTo("A-IPV4MC_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv6u = vrfA.getV6UnicastAf().getNeighbor(neighborIpA);
      assertThat(ipv6u, notNullValue());
      assertThat(ipv6u.getRouteMapIn(), equalTo("A-IPV6_IN"));
    }
    {
      AristaBgpNeighborAddressFamily ipv6m = vrfA.getV6MulticastAf().getNeighbor(neighborIpA);
      assertThat(ipv6m, notNullValue());
      assertThat(ipv6m.getRouteMapIn(), equalTo("A-IPV6MC_IN"));
    }
  }

  @Test
  void testParseBgpShowRunAll4() {
    AristaConfiguration c = parseVendorConfig("arista_bgp_show_run_all_4");
    assertThat(c.getAristaBgp().getVrfs().keySet(), containsInAnyOrder("default", "VRF10"));
    AristaBgpVrf defaultVrf = c.getAristaBgp().getDefaultVrf();
    assertThat(defaultVrf.getV4neighbors().keySet(), empty());
    /// vrf
    AristaBgpVrf vrf = c.getAristaBgp().getVrfs().get("VRF10");
    Ip neighborIp = Ip.parse("10.2.3.4");
    assertThat(vrf.getV4neighbors().keySet(), contains(neighborIp));
    /// pg
    AristaBgpPeerGroupNeighbor pg = c.getAristaBgp().getPeerGroup("SOME_GROUP");
    assertThat(pg, notNullValue());
    assertThat(pg.getGenericAddressFamily().getRouteMapIn(), equalTo("SOME_IMPORT"));
    assertThat(pg.getGenericAddressFamily().getRouteMapOut(), equalTo("SOME_EXPORT"));
    assertThat(defaultVrf.getV4UnicastAf().getPeerGroup("SOME_GROUP").getRouteMapIn(), nullValue());
    assertThat(
        defaultVrf.getV4UnicastAf().getPeerGroup("SOME_GROUP").getRouteMapOut(), nullValue());
  }

  @Test
  void testParseInterfaceShowRunAll() {
    Configuration c = parseConfig("arista_interface_show_run_all", true);
    // Test relies on the last line in each interface being this description.
    assertThat(c, hasInterface("Ethernet1/1", hasDescription("Made it to the end of Ethernet1/1")));
    assertThat(c, hasInterface("Ethernet1/2", hasDescription("Made it to the end of Ethernet1/2")));
    assertThat(c, hasInterface("Loopback0", hasDescription("Made it to the end of Loopback0")));
    assertThat(c, hasInterface("Management1", hasDescription("Made it to the end of Management1")));
  }

  @Test
  void testParseInterfaceShowRunAll2() {
    Configuration c = parseConfig("arista_interface_show_run_all_2", true);
    // Test relies on the last line in each interface being this description.
    assertThat(c, hasInterface("Ethernet1/1", hasDescription("Made it to the end of Ethernet1/1")));
    assertThat(c, hasInterface("Ethernet1/3", hasDescription("Made it to the end of Ethernet1/3")));
    assertThat(c, hasInterface("Loopback0", hasDescription("Made it to the end of Loopback0")));
    assertThat(c, hasInterface("Management1", hasDescription("Made it to the end of Management1")));
  }

  @Test
  void testParseInterfaceShowRunAll3() {
    Configuration c = parseConfig("arista_interface_show_run_all_3", true);
    // Test relies on the last line in each interface being this description.
    assertThat(c, hasInterface("Ethernet1/1", hasDescription("Made it to the end of Ethernet1/1")));
    assertThat(c, hasInterface("Ethernet1/3", hasDescription("Made it to the end of Ethernet1/3")));
    assertThat(c, hasInterface("Loopback0", hasDescription("Made it to the end of Loopback0")));
    assertThat(c, hasInterface("Management1", hasDescription("Made it to the end of Management1")));
  }

  @Test
  void testParseLoggingShowRunAll() {
    Configuration c = parseConfig("arista_logging_show_run_all");
    assertThat(
        c.getLoggingServers(),
        containsInAnyOrder("1.2.3.4", "1.2.3.5", "1.2.3.6", "some_host.company.com"));
    assertThat(c.getLoggingSourceInterface(), equalTo("Loopback0"));
  }

  @Test
  void testPimV20() {
    Configuration c = parseConfig("pim_v20");
    assertThat(c, hasInterface("Ethernet1", hasDescription("interface has pim")));
  }

  @Test
  void testPimV24() {
    Configuration c = parseConfig("pim_v24");
    assertThat(c, hasInterface("Ethernet1", hasDescription("interface has pim")));
  }

  @Test
  void testManagementV20() {
    parseConfig("management_v20");
  }

  @Test
  void testManagementV24() {
    parseConfig("management_v24");
  }

  @Test
  void testPtp() {
    Configuration c = parseConfig("ptp");
    assertThat(
        c, hasInterface("Port-Channel2", hasDescription("made it to the end of Port-Channel2")));
  }

  @Test
  void testVlanExtraction() {
    AristaConfiguration c = parseVendorConfig("vlan");
    {
      Vlan vlan1 = c.getVlan(1);
      assertThat(vlan1, not(nullValue()));
      assertThat(vlan1.getName(), equalTo("default"));
      assertThat(vlan1.getState(), equalTo(State.ACTIVE));
      assertThat(vlan1.getTrunkGroup(), nullValue());
    }
    {
      Vlan vlan = c.getVlan(2);
      assertThat(vlan, not(nullValue()));
      assertThat(vlan.getName(), equalTo("vlan2"));
      assertThat(vlan.getState(), equalTo(State.SUSPEND));
      assertThat(vlan.getTrunkGroup(), equalTo("G3"));
    }
    {
      Vlan vlan = c.getVlan(3);
      assertThat(vlan, not(nullValue()));
      assertThat(vlan.getName(), nullValue());
      assertThat(vlan.getState(), equalTo(State.ACTIVE));
      assertThat(vlan.getTrunkGroup(), nullValue());
    }
    {
      Vlan vlan = c.getVlan(4);
      assertThat(vlan, not(nullValue()));
      assertThat(vlan.getName(), nullValue());
      assertThat(vlan.getState(), equalTo(State.SUSPEND));
      assertThat(vlan.getTrunkGroup(), equalTo("G3"));
    }
    {
      Vlan vlan = c.getVlan(5);
      assertThat(vlan, not(nullValue()));
      assertThat(vlan.getName(), nullValue());
      assertThat(vlan.getState(), equalTo(State.ACTIVE));
      assertThat(vlan.getTrunkGroup(), nullValue());
    }
    {
      Vlan vlan = c.getVlan(6);
      assertThat(vlan, nullValue());
    }
    {
      Vlan vlan = c.getVlan(7);
      assertThat(vlan, not(nullValue()));
    }
  }

  @Test
  void testEnforceFirstAsExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_enforce_first_as");
    assertThat(config.getAristaBgp().getDefaultVrf().getEnforceFirstAs(), equalTo(Boolean.TRUE));
  }

  @Test
  void testEnforceFirstAsConversion() {
    Configuration c = parseConfig("arista_bgp_enforce_first_as");
    BgpActivePeerConfig peerConfig =
        c.getDefaultVrf().getBgpProcess().getActiveNeighbors().get(Ip.parse("1.1.1.1"));
    assertTrue(peerConfig.getEnforceFirstAs());
  }

  @Test
  void testNeighborPrefixListExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_neighbor_prefix_list");
    assertThat(
        config
            .getAristaBgp()
            .getDefaultVrf()
            .getV4neighbors()
            .get(Ip.parse("1.1.1.1"))
            .getGenericAddressFamily()
            .getPrefixListIn(),
        equalTo("PREFIX_LIST_IN"));
    assertThat(
        config
            .getAristaBgp()
            .getDefaultVrf()
            .getV4neighbors()
            .get(Ip.parse("1.1.1.1"))
            .getGenericAddressFamily()
            .getPrefixListOut(),
        equalTo("PREFIX_LIST_OUT"));
  }

  @Test
  void testNeighborPrefixListConversion() {
    Configuration c = parseConfig("arista_bgp_neighbor_prefix_list");

    RoutingPolicy exportPolicy =
        c.getRoutingPolicies()
            .get(
                c.getDefaultVrf()
                    .getBgpProcess()
                    .getActiveNeighbors()
                    .get(Ip.parse("1.1.1.1"))
                    .getIpv4UnicastAddressFamily()
                    .getExportPolicy());
    RoutingPolicy importPolicy =
        c.getRoutingPolicies()
            .get(
                c.getDefaultVrf()
                    .getBgpProcess()
                    .getActiveNeighbors()
                    .get(Ip.parse("1.1.1.1"))
                    .getIpv4UnicastAddressFamily()
                    .getImportPolicy());

    // assert on the behavior of routing policies
    Builder originalRoute =
        Bgpv4Route.testBuilder()
            .setNextHopIp(Ip.parse("6.7.8.9"))
            .setAdmin(1)
            .setOriginatorIp(Ip.parse("9.8.7.6"))
            .setOriginType(OriginType.EGP)
            .setProtocol(RoutingProtocol.BGP);
    Bgpv4Route.Builder outputRouteBuilder =
        Bgpv4Route.testBuilder().setNextHop(NextHopDiscard.instance());

    Ip sessionPropsHeadIp = Ip.parse("1.1.1.1");
    BgpSessionProperties.Builder sessionProps =
        BgpSessionProperties.builder()
            .setRemoteAs(1L)
            .setLocalAs(1L)
            .setRemoteIp(sessionPropsHeadIp)
            .setLocalIp(Ip.parse("2.2.2.2"));
    BgpSessionProperties session = sessionProps.setSessionType(SessionType.IBGP).build();

    Prefix allowedIn = Prefix.parse("10.1.2.0/24");
    Prefix allowedOut = Prefix.parse("10.7.8.0/24");
    Prefix deniedBoth = Prefix.parse("10.3.4.0/24");

    assertTrue(
        importPolicy.processBgpRoute(
            originalRoute.setNetwork(allowedIn).build(),
            outputRouteBuilder,
            session,
            Direction.IN,
            null));
    assertFalse(
        importPolicy.processBgpRoute(
            originalRoute.setNetwork(deniedBoth).build(),
            outputRouteBuilder,
            session,
            Direction.IN,
            null));
    assertTrue(
        exportPolicy.processBgpRoute(
            originalRoute.setNetwork(allowedOut).build(),
            outputRouteBuilder,
            session,
            Direction.OUT,
            null));
    assertFalse(
        exportPolicy.processBgpRoute(
            originalRoute.setNetwork(deniedBoth).build(),
            outputRouteBuilder,
            session,
            Direction.OUT,
            null));
  }

  @Test
  void testNextHopUnchangedExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_nexthop_unchanged");
    {
      AristaBgpVrf vrf = config.getAristaBgp().getDefaultVrf();
      assertTrue(vrf.getV4neighbors().get(Ip.parse("9.9.9.9")).getNextHopUnchanged());
      assertNull(vrf.getV4neighbors().get(Ip.parse("8.8.8.8")).getNextHopUnchanged());
      assertTrue(vrf.getEvpnAf().getNextHopUnchanged());
    }
    {
      AristaBgpVrf vrf = config.getAristaBgp().getVrfs().get("vrf2");
      assertTrue(vrf.getNextHopUnchanged());
      assertNull(vrf.getV4neighbors().get(Ip.parse("2.2.2.2")).getNextHopUnchanged());
      assertNull(vrf.getV4neighbors().get(Ip.parse("2.2.2.22")).getNextHopUnchanged());
    }
    {
      AristaBgpVrf vrf = config.getAristaBgp().getVrfs().get("vrf3");
      assertNull(vrf.getNextHopUnchanged());
      assertNull(vrf.getV4neighbors().get(Ip.parse("3.3.3.3")).getNextHopUnchanged());
      assertNull(vrf.getV4neighbors().get(Ip.parse("3.3.3.33")).getNextHopUnchanged());
      assertTrue(vrf.getV4UnicastAf().getNeighbor(Ip.parse("3.3.3.3")).getNextHopUnchanged());
      assertNull(vrf.getV4UnicastAf().getNeighbor(Ip.parse("3.3.3.33")).getNextHopUnchanged());
    }
    {
      AristaBgpVrf vrf = config.getAristaBgp().getVrfs().get("vrf4");
      assertTrue(vrf.getV4UnicastAf().getNextHopUnchanged());
    }
  }

  @Test
  void testNextHopUnchangedConversion() {
    Configuration c = parseConfig("arista_bgp_nexthop_unchanged");
    Ip nextHopIp = Ip.parse("42.42.42.42");
    Bgpv4Route originalRoute =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("1.2.3.0/24"))
            .setNextHopIp(nextHopIp)
            .setAdmin(1)
            .setOriginatorIp(nextHopIp)
            .setOriginType(OriginType.EGP)
            .setProtocol(RoutingProtocol.BGP)
            .build();
    Ip headIp = Ip.parse("1.1.1.1");
    Ip tailIp = Ip.parse("1.1.1.2");
    BgpSessionProperties session =
        BgpSessionProperties.builder()
            .setRemoteAs(1)
            .setLocalAs(2)
            .setRemoteIp(headIp)
            .setLocalIp(tailIp)
            .setSessionType(SessionType.EBGP_SINGLEHOP)
            .build();
    {
      // 9.9.9.9 for IPv4
      RoutingPolicy policy =
          c.getRoutingPolicies().get(generatedBgpPeerExportPolicyName(DEFAULT_VRF, "9.9.9.9"));
      Builder builder = Bgpv4Route.testBuilder();
      policy.processBgpRoute(originalRoute, builder, session, Direction.OUT, null);
      assertThat(builder.getNextHopIp(), equalTo(nextHopIp));
    }
    {
      // 8.8.8.8 for IPv4
      RoutingPolicy policy =
          c.getRoutingPolicies().get(generatedBgpPeerExportPolicyName(DEFAULT_VRF, "8.8.8.8"));
      Builder builder = Bgpv4Route.testBuilder();
      policy.processBgpRoute(originalRoute, builder, session, Direction.OUT, null);
      assertThat(builder.getNextHopIp(), nullValue());
    }
    {
      // 8.8.8.8 for EVPN
      RoutingPolicy policy =
          c.getRoutingPolicies().get(generatedBgpPeerEvpnExportPolicyName(DEFAULT_VRF, "8.8.8.8"));
      Builder builder = Bgpv4Route.testBuilder();
      policy.processBgpRoute(originalRoute, builder, session, Direction.OUT, null);
      assertThat(builder.getNextHopIp(), equalTo(nextHopIp));
    }
    {
      // 7.7.7.7 for IPv4
      RoutingPolicy policy =
          c.getRoutingPolicies().get(generatedBgpPeerExportPolicyName(DEFAULT_VRF, "7.7.7.7"));
      Builder builder = Bgpv4Route.testBuilder();
      policy.processBgpRoute(originalRoute, builder, session, Direction.OUT, null);
      assertThat(builder.getNextHopIp(), nullValue());
    }
    {
      // 2.2.2.2 for IPv4
      RoutingPolicy policy =
          c.getRoutingPolicies().get(generatedBgpPeerExportPolicyName("vrf2", "2.2.2.2"));
      Builder builder = Bgpv4Route.testBuilder();
      policy.processBgpRoute(originalRoute, builder, session, Direction.OUT, null);
      assertThat(builder.getNextHopIp(), equalTo(nextHopIp));
    }
    {
      // 2.2.2.22 for IPv4
      RoutingPolicy policy =
          c.getRoutingPolicies().get(generatedBgpPeerExportPolicyName("vrf2", "2.2.2.22"));
      Builder builder = Bgpv4Route.testBuilder();
      policy.processBgpRoute(originalRoute, builder, session, Direction.OUT, null);
      assertThat(builder.getNextHopIp(), equalTo(nextHopIp));
    }
    {
      // 3.3.3.3 for IPv4
      RoutingPolicy policy =
          c.getRoutingPolicies().get(generatedBgpPeerExportPolicyName("vrf3", "3.3.3.3"));
      Builder builder = Bgpv4Route.testBuilder();
      policy.processBgpRoute(originalRoute, builder, session, Direction.OUT, null);
      assertThat(builder.getNextHopIp(), equalTo(nextHopIp));
    }
    {
      // 3.3.3.33 for IPv4
      RoutingPolicy policy =
          c.getRoutingPolicies().get(generatedBgpPeerExportPolicyName("vrf3", "3.3.3.33"));
      Builder builder = Bgpv4Route.testBuilder();
      policy.processBgpRoute(originalRoute, builder, session, Direction.OUT, null);
      assertThat(builder.getNextHopIp(), nullValue());
    }
  }

  @Test
  void testBgpClientToClientReflectionExtraction() {
    AristaConfiguration c = parseVendorConfig("arista_bgp_reflection");
    Map<String, AristaBgpVrf> bgpVrfs = c.getAristaBgp().getVrfs();
    assertThat(bgpVrfs, hasKeys("default", "vrf2", "vrf3"));
    assertThat(bgpVrfs.get("default").getClientToClientReflection(), equalTo(false));
    assertThat(bgpVrfs.get("vrf2").getClientToClientReflection(), nullValue());
    assertThat(bgpVrfs.get("vrf3").getClientToClientReflection(), equalTo(true));
  }

  @Test
  void testBgpClientToClientReflectionConversion() {
    Configuration c = parseConfig("arista_bgp_reflection");
    Map<String, Vrf> vrfs = c.getVrfs();
    assertThat(vrfs, hasKeys("default", "vrf2", "vrf3"));
    assertThat(vrfs.get("default").getBgpProcess().getClientToClientReflection(), equalTo(false));
    assertThat(vrfs.get("vrf2").getBgpProcess().getClientToClientReflection(), equalTo(true));
    assertThat(vrfs.get("vrf3").getBgpProcess().getClientToClientReflection(), equalTo(true));
  }

  @Test
  void testConfederationExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_confederations");
    {
      AristaBgpVrf vrf = config.getAristaBgp().getDefaultVrf();
      assertThat(vrf.getConfederationIdentifier(), equalTo(1111L));
      assertThat(vrf.getConfederationPeers(), equalTo(LongSpace.of(Range.closed(3L, 6L))));
    }
    {
      AristaBgpVrf vrf = config.getAristaBgp().getVrfs().get("vrf2");
      assertThat(vrf.getConfederationIdentifier(), equalTo((22L << 16) + 22));
      assertThat(
          vrf.getConfederationPeers(),
          equalTo(
              LongSpace.unionOf(
                  Range.closed((1L << 16) + 1, (1L << 16) + 2),
                  Range.singleton((3L << 16) + 3),
                  Range.singleton(44L))));
    }
  }

  @Test
  void testConfederationConversion() {
    Configuration c = parseConfig("arista_bgp_confederations");
    {
      BgpConfederation confederation = c.getDefaultVrf().getBgpProcess().getConfederation();
      assertThat(confederation.getId(), equalTo(1111L));
      // The members include this router's own member AS.
      assertThat(
          confederation.getMembers().enumerate(), equalTo(ImmutableSet.of(1L, 3L, 4L, 5L, 6L)));
      assertThat(
          c.getDefaultVrf()
              .getBgpProcess()
              .getActiveNeighbors()
              .get(Ip.parse("10.0.0.2"))
              .getConfederationAsn(),
          equalTo(1111L));
    }
    {
      BgpConfederation confederation = c.getVrfs().get("vrf2").getBgpProcess().getConfederation();

      assertThat(confederation.getId(), equalTo((22L << 16) + 22));
      assertThat(
          confederation.getMembers().enumerate(),
          containsInAnyOrder(1L, (1L << 16) + 1, (1L << 16) + 2, (3L << 16) + 3, 44L));
      assertThat(
          c.getVrfs()
              .get("vrf2")
              .getBgpProcess()
              .getActiveNeighbors()
              .get(Ip.parse("10.0.0.6"))
              .getConfederationAsn(),
          equalTo((22L << 16) + 22));
    }
  }

  @Test
  void testEvpnImportPolicyExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_evpn_import_policy");
    AristaBgpNeighborAddressFamily neighbor =
        config.getAristaBgp().getDefaultVrf().getEvpnAf().getNeighbor(Ip.parse("2.2.2.2"));
    assertThat(neighbor.getRouteMapIn(), equalTo("ALLOW_10"));
  }

  @Test
  void testEvpnImportPolicyConversion() {
    Configuration config = parseConfig("arista_bgp_evpn_import_policy");
    String policyName =
        config
            .getDefaultVrf()
            .getBgpProcess()
            .getActiveNeighbors()
            .get(Ip.parse("2.2.2.2"))
            .getEvpnAddressFamily()
            .getImportPolicy();
    RoutingPolicy policy = config.getRoutingPolicies().get(policyName);

    Builder builder =
        Bgpv4Route.testBuilder()
            .setNextHopIp(Ip.parse("5.5.5.5"))
            .setAdmin(1)
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.EGP)
            .setProtocol(RoutingProtocol.BGP);

    Bgpv4Route acceptRoute = builder.setNetwork(Prefix.parse("10.1.1.0/24")).build();
    Bgpv4Route denyRoute = builder.setNetwork(Prefix.parse("240.1.1.0/24")).build();
    assertTrue(
        policy.processBgpRoute(acceptRoute, Bgpv4Route.testBuilder(), null, Direction.IN, null));
    assertFalse(
        policy.processBgpRoute(denyRoute, Bgpv4Route.testBuilder(), null, Direction.IN, null));
  }

  @Test
  void testIpNatDestinationStatic() {
    AristaConfiguration c = parseVendorConfig("ip-nat-destination");
    assertThat(c.getInterfaces(), hasKeys("Ethernet1"));
    List<AristaDestinationStaticNat> nats =
        c.getInterfaces().get("Ethernet1").getDestinationStaticNats();
    assertThat(nats, hasSize(5));
    // only test first (minimal constraints) and last (maximal constraints)
    {
      AristaDestinationStaticNat nat = nats.get(0);
      assertThat(nat.getAclName(), nullValue());
      assertThat(nat.getProtocol(), equalTo(NatProtocol.ANY));
      assertThat(nat.getOriginalIp(), equalTo(Ip.parse("1.1.1.1")));
      assertThat(nat.getTranslatedIp(), equalTo(Ip.parse("172.16.52.9")));
      assertThat(nat.getOriginalPort(), nullValue());
      assertThat(nat.getTranslatedPort(), nullValue());
    }
    {
      AristaDestinationStaticNat nat = nats.get(4);
      assertThat(nat.getAclName(), equalTo("ACL"));
      assertThat(nat.getProtocol(), equalTo(NatProtocol.TCP));
      assertThat(nat.getOriginalIp(), equalTo(Ip.parse("1.1.1.5")));
      assertThat(nat.getTranslatedIp(), equalTo(Ip.parse("172.16.52.9")));
      assertThat(nat.getOriginalPort(), equalTo(5001));
      assertThat(nat.getTranslatedPort(), equalTo(5002));
    }
  }

  @Test
  void testIpNatDestinationStaticConversion() {
    Configuration c = parseConfig("ip-nat-destination");
    assertThat(c, hasInterface("Ethernet1"));
    Interface e1 = c.getAllInterfaces().get("Ethernet1");
    // Incoming transformation for destination NAT should transform from original to translated.
    Transformation in = e1.getIncomingTransformation();
    assertThat(in.getGuard(), equalTo(matchDst(Ip.parse("1.1.1.1"))));
    assertThat(in.getTransformationSteps(), contains(assignDestinationIp(Ip.parse("172.16.52.9"))));
    assertThat(in.getAndThen(), nullValue());
    assertThat(in.getOrElse(), notNullValue());
    // Outgoing transformation for destination NAT should transform from translated to original.
    Transformation out = e1.getOutgoingTransformation();
    assertThat(out.getGuard(), equalTo(matchSrc(Ip.parse("172.16.52.9"))));
    assertThat(out.getTransformationSteps(), contains(assignSourceIp(Ip.parse("1.1.1.1"))));
    assertThat(out.getAndThen(), nullValue());
    assertThat(out.getOrElse(), notNullValue());
  }

  @Test
  void testIpNatSourceStaticExtraction() {
    AristaConfiguration c = parseVendorConfig("ip-nat-source-static");
    assertThat(c.getExtendedAcls(), hasKeys("ACL", "INVALID_ACL"));
    assertThat(c.getInterfaces(), hasKeys("Ethernet1", "Ethernet2"));
    {
      org.batfish.vendor.arista.representation.Interface ethernet1 =
          c.getInterfaces().get("Ethernet1");
      assertThat(ethernet1.getStaticSourceNats(), hasSize(4));
      Iterator<AristaStaticSourceNat> nats = ethernet1.getStaticSourceNats().iterator();
      {
        AristaStaticSourceNat nat = nats.next();
        assertThat(nat.getOriginalIp(), equalTo(Ip.parse("1.1.1.1")));
        assertThat(nat.getOriginalPort(), nullValue());
        assertThat(nat.getExtendedAclName(), nullValue());
        assertThat(nat.getTranslatedIp(), equalTo(Ip.parse("2.2.2.2")));
        assertThat(nat.getTranslatedPort(), nullValue());
        assertThat(nat.getProtocol(), equalTo(NatProtocol.ANY));
      }
      {
        AristaStaticSourceNat nat = nats.next();
        assertThat(nat.getOriginalIp(), equalTo(Ip.parse("3.3.3.3")));
        assertThat(nat.getOriginalPort(), equalTo(33));
        assertThat(nat.getExtendedAclName(), nullValue());
        assertThat(nat.getTranslatedIp(), equalTo(Ip.parse("4.4.4.4")));
        assertThat(nat.getTranslatedPort(), equalTo(44));
        assertThat(nat.getProtocol(), equalTo(NatProtocol.ANY));
      }
      {
        AristaStaticSourceNat nat = nats.next();
        assertThat(nat.getOriginalIp(), equalTo(Ip.parse("5.5.5.5")));
        assertThat(nat.getOriginalPort(), equalTo(55));
        assertThat(nat.getExtendedAclName(), equalTo("ACL"));
        assertThat(nat.getTranslatedIp(), equalTo(Ip.parse("6.6.6.6")));
        assertThat(nat.getTranslatedPort(), equalTo(66));
        assertThat(nat.getProtocol(), equalTo(NatProtocol.TCP));
      }
      {
        AristaStaticSourceNat nat = nats.next();
        assertThat(nat.getOriginalIp(), equalTo(Ip.parse("7.7.7.7")));
        assertThat(nat.getOriginalPort(), equalTo(77));
        assertThat(nat.getExtendedAclName(), equalTo("ACL"));
        assertThat(nat.getTranslatedIp(), equalTo(Ip.parse("8.8.8.8")));
        assertThat(nat.getTranslatedPort(), equalTo(88));
        assertThat(nat.getProtocol(), equalTo(NatProtocol.UDP));
      }
    }
    {
      // Shallow test of Ethernet2, since we did extraction tests above.
      org.batfish.vendor.arista.representation.Interface ethernet2 =
          c.getInterfaces().get("Ethernet2");
      assertThat(ethernet2.getStaticSourceNats(), hasSize(2));
    }
  }

  @Test
  void testIpNatSourceStaticConversion() {
    AristaConfiguration vendor = parseVendorConfig("ip-nat-source-static");
    Warnings w = new Warnings(true, true, true);
    vendor.setWarnings(w);
    Configuration c = Iterables.getOnlyElement(vendor.toVendorIndependentConfigurations());
    // Check that IP Spaces are extracted, and warnings are appropriate.
    assertThat(
        c.getIpSpaces(),
        hasKeys(
            nameOfSourceNatIpSpaceFromAcl("ACL"), nameOfSourceNatIpSpaceFromAcl("INVALID_ACL")));
    assertThat(
        c.getIpSpaces().get(nameOfSourceNatIpSpaceFromAcl("ACL")),
        equalTo(
            AclIpSpace.builder()
                .thenPermitting(IpWildcard.parse("9.9.9.9").toIpSpace())
                .thenRejecting(IpWildcard.parse("10.10.10.0/24").toIpSpace())
                .thenPermitting(IpWildcard.parse("11.11.11.11").toIpSpace())
                .build()));
    assertThat(
        c.getIpSpaces().get(nameOfSourceNatIpSpaceFromAcl("INVALID_ACL")),
        equalTo(AclIpSpace.builder().build()));
    assertThat(
        w.getRedFlagWarnings(),
        containsInAnyOrder(
            WarningMatchers.hasText(
                "INVALID_ACL line permit ip any any: destination address cannot be 'any'"),
            WarningMatchers.hasText(
                "INVALID_ACL line permit ip host 1.2.3.4 host 9.9.9.9: source address must be"
                    + " 'any'"),
            WarningMatchers.hasText(
                "INVALID_ACL line permit tcp any host 10.10.10.10: cannot filter on anything but"
                    + " destination address"),
            WarningMatchers.hasText(
                "INVALID_ACL line permit ip any host 11.11.11.11 fragments: cannot filter on"
                    + " anything but destination address"),
            WarningMatchers.hasText(
                "ip nat source commands referencing nonexistent ACL UNDEFINED_ACL are not installed"
                    + " until the ACL is created")));
    // Check that applied transformations are correct.
    {
      Transformation e1out = c.getAllInterfaces().get("Ethernet1").getOutgoingTransformation();
      assertThat(e1out.getGuard(), equalTo(AclLineMatchExprs.and(matchSrc(Ip.parse("1.1.1.1")))));
      assertThat(e1out.getTransformationSteps(), contains(assignSourceIp(Ip.parse("2.2.2.2"))));
      assertThat(e1out.getAndThen(), nullValue());
      assertThat(e1out.getOrElse(), notNullValue());
      // We do deep testing of the conversion to Transformation elsewhere.
    }
    {
      Transformation e1in = c.getAllInterfaces().get("Ethernet1").getIncomingTransformation();
      assertThat(e1in.getGuard(), equalTo(AclLineMatchExprs.and(matchDst(Ip.parse("2.2.2.2")))));
      assertThat(e1in.getTransformationSteps(), contains(assignDestinationIp(Ip.parse("1.1.1.1"))));
      assertThat(e1in.getAndThen(), nullValue());
      assertThat(e1in.getOrElse(), notNullValue());
      // We do deep testing of the conversion to Transformation elsewhere.
    }
    assertThat(
        c.getAllInterfaces().get("Ethernet2").getIncomingTransformation(),
        equalTo(
            when(and(
                    matchDst(Ip.parse("2.2.2.2")),
                    matchSrc(new IpSpaceReference(nameOfSourceNatIpSpaceFromAcl("INVALID_ACL")))))
                .apply(assignDestinationIp(Ip.parse("1.1.1.1")))
                .build()));
    assertThat(
        c.getAllInterfaces().get("Ethernet2").getOutgoingTransformation(),
        equalTo(
            when(and(
                    matchSrc(Ip.parse("1.1.1.1")),
                    matchDst(new IpSpaceReference(nameOfSourceNatIpSpaceFromAcl("INVALID_ACL")))))
                .apply(assignSourceIp(Ip.parse("2.2.2.2")))
                .build()));
  }

  @Test
  void testIpv6AccessListParsing() {
    // Don't crash or warn
    parseConfig("ipv6_acl");
  }

  @Test
  void testIpv6AccessListProtocolAndIcmpv6Extraction() {
    AristaConfiguration c = parseVendorConfig("ipv6_acl_icmpv6");

    List<ExtendedIpv6AccessListLine> protocol = c.getExtendedIpv6Acls().get("PROTOCOL").getLines();
    assertThat(
        protocol.stream().map(ExtendedIpv6AccessListLine::getProtocol).toList(),
        contains(Optional.empty(), Optional.of(IpProtocol.IPV6_ICMP)));

    assertThat(
        icmpTypesAndCodes(c, "NAMES"),
        contains(
            "128/0", "128/0", "129/0", "1/null", "1/null", "1/1", "1/2", "1/4", "2/0", "3/null",
            "3/0", "4/null", "133/0", "134/0", "135/0", "136/0", "137/0", "130/0"));
    assertThat(icmpTypesAndCodes(c, "NUMBERS"), contains("135/null", "1/4"));
    assertThat(
        icmpTypesAndCodes(c, "UNHANDLED"),
        contains("null/null", "null/null", "null/null", "null/null", "null/null"));
    assertThat(
        c.getWarnings().getParseWarnings(),
        contains(
            hasComment("Unsupported clause in IPv6 extended access list: source-quench"),
            hasComment("Unsupported clause in IPv6 extended access list: echo-request"),
            hasComment("Unsupported clause in IPv6 extended access list: fragments"),
            hasComment("Unsupported clause in IPv6 extended access list: nexthop")));
  }

  private static List<String> icmpTypesAndCodes(AristaConfiguration c, String acl) {
    return c.getExtendedIpv6Acls().get(acl).getLines().stream()
        .map(line -> line.getIcmpType() + "/" + line.getIcmpCode())
        .toList();
  }

  @Test
  void testIpv6RouteParsing() {
    // Don't crash
    parseConfig("ipv6_route");
  }

  @Test
  void testQos() throws IOException {
    String hostname = "qos";
    String filename = "configs/" + hostname;

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(
        ccae,
        allOf(
            hasNumReferrers(filename, POLICY_MAP, "my-pdp-policy", 1),
            hasNumReferrers(filename, POLICY_MAP, "my-shared-pdp-policy", 1),
            hasNumReferrers(filename, POLICY_MAP, "copp-system-policy", 0),
            hasNoUndefinedReferences()));
  }

  @Test
  void testRouteMapExtraction() {
    AristaConfiguration c = parseVendorConfig("route_map");
    assertThat(c.getRouteMaps(), hasKeys("map1", "DANAIL_PETROV_20201103", "ACTION_CHANGES"));
    {
      RouteMap rm = c.getRouteMaps().get("DANAIL_PETROV_20201103");
      assertThat(rm.getClauses(), hasKeys(10));
      RouteMapClause clause = rm.getClauses().get(10);
      assertThat(clause.getAction(), equalTo(LineAction.PERMIT));
      assertThat(clause.getMatchList(), hasSize(1));
      assertThat(clause.getSetList(), hasSize(1));
    }
    {
      RouteMap rm = c.getRouteMaps().get("ACTION_CHANGES");
      assertThat(rm.getClauses(), hasKeys(10));
      RouteMapClause clause = rm.getClauses().get(10);
      // Action changed from permit to deny
      assertThat(clause.getAction(), equalTo(LineAction.DENY));
      // Clauses were merged
      assertThat(clause.getMatchList(), hasSize(1));
      assertThat(clause.getSetList(), hasSize(1));
    }
  }

  @Test
  void testRouteMapParsing() {
    // Don't crash
    parseConfig("route_map");
  }

  private @Nonnull Bgpv4Route processRouteIn(RoutingPolicy routingPolicy, Bgpv4Route route) {
    Bgpv4Route.Builder builder = route.toBuilder();
    assertTrue(routingPolicy.process(route, builder, Direction.IN));
    return builder.build();
  }

  private void assertRoutingPolicyDeniesRoute(RoutingPolicy routingPolicy, AbstractRoute route) {
    assertFalse(
        routingPolicy.process(
            route, Bgpv4Route.testBuilder().setNetwork(route.getNetwork()), Direction.OUT));
  }

  @Test
  void testRouteMapExhaustive() {
    Configuration c = parseConfig("arista_route_map_exhaustive");
    assertThat(c.getRoutingPolicies(), hasKey("RM"));
    RoutingPolicy rm = c.getRoutingPolicies().get("RM");
    Bgpv4Route base =
        Bgpv4Route.testBuilder()
            .setTag(0L)
            .setSrcProtocol(RoutingProtocol.BGP)
            .setMetric(0L)
            .setAsPath(AsPath.ofSingletonAsSets(2L))
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHopIp(Ip.parse("192.0.2.254"))
            .setNetwork(Prefix.ZERO)
            .build();
    // There are 8 paths through the route-map, let's test them all.
    // 10 deny tag 1, continue                OR    fall-through
    // 20 permit community 0:2, continue      OR    fall-through
    // 30 deny 1.2.3.4/32, terminate          OR   40 terminate
    {
      // false false false -> 40 only
      Bgpv4Route after = processRouteIn(rm, base);
      assertThat(after.getTag(), not(equalTo(10L)));
      assertThat(after.getCommunities(), not(equalTo(CommunitySet.of(StandardCommunity.of(20)))));
      assertThat(after.getMetric(), not(equalTo(30L)));
      assertThat(after.getLocalPreference(), equalTo(40L));
    }
    {
      // false false true -> 30 only
      assertRoutingPolicyDeniesRoute(
          rm, base.toBuilder().setNetwork(Prefix.parse("1.2.3.4/32")).build());
    }
    {
      // false true false -> 20, 40
      Bgpv4Route after =
          processRouteIn(
              rm,
              base.toBuilder().setCommunities(CommunitySet.of(StandardCommunity.of(2))).build());
      assertThat(after.getTag(), not(equalTo(10L)));
      assertThat(after.getCommunities(), equalTo(CommunitySet.of(StandardCommunity.of(20))));
      assertThat(after.getMetric(), not(equalTo(30L)));
      assertThat(after.getLocalPreference(), equalTo(40L));
    }
    {
      // false true true -> 20, 30
      assertRoutingPolicyDeniesRoute(
          rm,
          base.toBuilder()
              .setCommunities(CommunitySet.of(StandardCommunity.of(2)))
              .setNetwork(Prefix.parse("1.2.3.4/32"))
              .build());
    }
    {
      // true false false -> 10, 40
      Bgpv4Route after = processRouteIn(rm, base.toBuilder().setTag(1L).build());
      assertThat(after.getTag(), equalTo(10L));
      assertThat(after.getCommunities(), not(equalTo(CommunitySet.of(StandardCommunity.of(20)))));
      assertThat(after.getMetric(), not(equalTo(30L)));
      assertThat(after.getLocalPreference(), equalTo(40L));
    }
    {
      // true false true -> 10, 30
      assertRoutingPolicyDeniesRoute(
          rm, base.toBuilder().setTag(1L).setNetwork(Prefix.parse("1.2.3.4/32")).build());
    }
    {
      // true true false -> 10, 20, 40
      Bgpv4Route after =
          processRouteIn(
              rm,
              base.toBuilder()
                  .setTag(1L)
                  .setCommunities(CommunitySet.of(StandardCommunity.of(2)))
                  .build());
      assertThat(after.getTag(), equalTo(10L));
      assertThat(after.getCommunities(), equalTo(CommunitySet.of(StandardCommunity.of(20))));
      assertThat(after.getMetric(), not(equalTo(30L)));
      assertThat(after.getLocalPreference(), equalTo(40L));
    }
    {
      // true true true -> 10, 20, 30
      assertRoutingPolicyDeniesRoute(
          rm,
          base.toBuilder()
              .setTag(1L)
              .setCommunities(CommunitySet.of(StandardCommunity.of(2)))
              .setNetwork(Prefix.parse("1.2.3.4/32"))
              .build());
    }
  }

  @Test
  void testRouteMapNakedContinue() {
    Configuration c = parseConfig("arista_route_map_naked_continue");
    assertThat(c.getRoutingPolicies(), hasKey("RM"));
    RoutingPolicy rm = c.getRoutingPolicies().get("RM");
    Bgpv4Route base =
        Bgpv4Route.testBuilder()
            .setTag(0L)
            .setSrcProtocol(RoutingProtocol.BGP)
            .setMetric(0L)
            .setAsPath(AsPath.ofSingletonAsSets(2L))
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHopIp(Ip.parse("192.0.2.254"))
            .setNetwork(Prefix.ZERO)
            .build();
    Bgpv4Route after = processRouteIn(rm, base);
    assertThat(after.getMetric(), equalTo(3L));
    assertThat(after.getCommunities(), equalTo(CommunitySet.of(StandardCommunity.of(1))));
  }

  @Test
  void testSnmpExtraction() {
    Configuration config = parseConfig("arista_snmp");
    assertThat(config.getSnmpTrapServers(), containsInAnyOrder("10.1.2.3"));
    SnmpServer server = config.getDefaultVrf().getSnmpServer();
    assertThat(server.getCommunities(), hasKeys("STD_COMMUNITY", "EXT_COMMUNITY"));
    SnmpCommunity std = server.getCommunities().get("STD_COMMUNITY");
    assertThat(
        std.getClientIps(),
        equalTo(
            AclIpSpace.rejecting(IpWildcard.parse("1.2.3.0/24").toIpSpace())
                .thenPermitting(IpWildcard.parse("1.0.0.0/8").toIpSpace())
                .build()));
    SnmpCommunity ext = server.getCommunities().get("EXT_COMMUNITY");
    assertThat(
        ext.getClientIps(),
        equalTo(
            AclIpSpace.rejecting(IpWildcard.parse("1.2.3.0/24").toIpSpace())
                .thenPermitting(IpWildcard.parse("1.0.0.0/8").toIpSpace())
                .build()));
  }

  @Test
  void testPeerFilterExtraction() {
    AristaConfiguration config = parseVendorConfig("arista_bgp_peer_filter");
    assertThat(config.getPeerFilters().keySet(), containsInAnyOrder("PF", "EMPTY"));
    assertThat(
        config
            .getAristaBgp()
            .getDefaultVrf()
            .getV4DynamicNeighbors()
            .get(Prefix.parse("1.1.1.0/24"))
            .getPeerFilter(),
        equalTo("PF"));
    assertThat(
        config
            .getAristaBgp()
            .getDefaultVrf()
            .getV4DynamicNeighbors()
            .get(Prefix.parse("2.2.2.0/24"))
            .getPeerFilter(),
        equalTo("EMPTY"));
    assertThat(
        config
            .getAristaBgp()
            .getDefaultVrf()
            .getV4DynamicNeighbors()
            .get(Prefix.parse("3.3.3.0/24"))
            .getPeerFilter(),
        equalTo("DOES_NOT_EXIST"));
  }

  @Test
  void testPeerFilterConversion() {
    Configuration config = parseConfig("arista_bgp_peer_filter");
    assertThat(
        config
            .getDefaultVrf()
            .getBgpProcess()
            .getPassiveNeighbors()
            .get(Prefix.parse("1.1.1.0/24"))
            .getRemoteAsns(),
        equalTo(
            LongSpace.builder()
                .including(Range.closed(1L, 10L))
                .excluding(Range.closed(3L, 4L))
                .build()));
    assertThat(
        config
            .getDefaultVrf()
            .getBgpProcess()
            .getPassiveNeighbors()
            .get(Prefix.parse("2.2.2.0/24"))
            .getRemoteAsns(),
        equalTo(BgpPeerConfig.ALL_AS_NUMBERS));
    assertThat(
        config
            .getDefaultVrf()
            .getBgpProcess()
            .getPassiveNeighbors()
            .get(Prefix.parse("3.3.3.0/24"))
            .getRemoteAsns(),
        equalTo(BgpPeerConfig.ALL_AS_NUMBERS));
  }

  @Test
  void testPrefixListSeq() {
    AristaConfiguration c = parseVendorConfig("prefix-list-seq");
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
  void testIpCommunityListExpandedConversion() throws IOException {
    String hostname = "arista_ip_community_list_expanded";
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
    {
      // Test CommunitySet conversion
      assertThat(c.getCommunitySets(), hasKeys("cl_test"));
      {
        CommunitySet set = c.getCommunitySets().get("cl_test");
        assertThat(set.getCommunities(), empty());
      }
    }
  }

  @Test
  void testIpCommunityListExpandedExtraction() {
    String hostname = "arista_ip_community_list_expanded";
    AristaConfiguration vc = parseVendorConfig(hostname);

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

  @Test
  void testIpCommunityListStandardConversion() throws IOException {
    String hostname = "arista_ip_community_list_standard";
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
    {
      // Test CommunitySet conversion
      assertThat(c.getCommunitySets(), hasKeys("cl_values", "cl_test"));
      {
        CommunitySet set = c.getCommunitySets().get("cl_values");
        assertThat(
            set.getCommunities(),
            containsInAnyOrder(
                StandardCommunity.of(1, 1),
                StandardCommunity.INTERNET,
                StandardCommunity.NO_EXPORT_SUBCONFED,
                StandardCommunity.NO_ADVERTISE,
                StandardCommunity.NO_EXPORT));
      }
      {
        CommunitySet set = c.getCommunitySets().get("cl_test");
        assertThat(
            set.getCommunities(),
            containsInAnyOrder(StandardCommunity.of(1, 1), StandardCommunity.of(2, 2)));
      }
    }
  }

  @Test
  void testIpCommunityListStandardExtraction() {
    String hostname = "arista_ip_community_list_standard";
    AristaConfiguration vc = parseVendorConfig(hostname);

    assertThat(vc.getStandardCommunityLists(), hasKeys("cl_values", "cl_test"));
    {
      StandardCommunityList cl = vc.getStandardCommunityLists().get("cl_values");
      assertThat(
          cl.getLines().stream()
              .map(StandardCommunityListLine::getCommunities)
              .map(Iterables::getOnlyElement)
              .collect(ImmutableList.toImmutableList()),
          contains(
              StandardCommunity.of(1, 1),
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
  void testRouteMapCommunityExtraction() {
    String hostname = "arista_route_map_community";
    AristaConfiguration vc = parseVendorConfig(hostname);
    assertThat(
        vc.getRouteMaps(),
        hasKeys(
            "match_community_standard",
            "match_community_expanded",
            "set_community",
            "set_community_additive",
            "set_community_delete",
            "set_community_none",
            "set_community_list_expanded",
            "set_community_list_standard",
            "set_community_list_standard_single",
            "set_community_list_additive_expanded",
            "set_community_list_additive_standard",
            "set_community_list_additive_standard_single",
            "set_community_list_delete_expanded",
            "set_community_list_delete_expanded_single",
            "set_community_list_delete_standard",
            "set_community_list_delete_standard_single"));
    {
      RouteMap rm = vc.getRouteMaps().get("match_community_standard");
      assertThat(rm.getClauses().keySet(), contains(10));
      RouteMapClause clause = getOnlyElement(rm.getClauses().values());
      assertThat(clause.getAction(), equalTo(LineAction.PERMIT));
      assertThat(clause.getSeqNum(), equalTo(10));
      RouteMapMatchCommunity match = clause.getMatchCommunity();
      assertThat(clause.getMatchList(), contains(match));
      assertThat(match.getListNames(), contains("community_list_standard"));
    }
    {
      RouteMap rm = vc.getRouteMaps().get("match_community_expanded");
      assertThat(rm.getClauses().keySet(), contains(10));
      RouteMapClause entry = getOnlyElement(rm.getClauses().values());
      assertThat(entry.getAction(), equalTo(LineAction.PERMIT));
      assertThat(entry.getSeqNum(), equalTo(10));
      RouteMapMatchCommunity match = entry.getMatchCommunity();
      assertThat(entry.getMatchList(), contains(match));
      assertThat(match.getListNames(), contains("community_list_expanded"));
    }
    {
      RouteMap rm = vc.getRouteMaps().get("set_community");
      assertThat(rm.getClauses().keySet(), contains(10));
      RouteMapClause entry = getOnlyElement(rm.getClauses().values());
      assertThat(entry.getAction(), equalTo(LineAction.PERMIT));
      assertThat(entry.getSeqNum(), equalTo(10));
      RouteMapSetCommunity set = entry.getSetCommunity();
      assertThat(entry.getSetList(), contains(set));
      assertThat(
          set.getCommunities(), contains(StandardCommunity.of(1, 1), StandardCommunity.of(1, 2)));
      assertFalse(set.getAdditive());
    }
    {
      RouteMap rm = vc.getRouteMaps().get("set_community_additive");
      assertThat(rm.getClauses().keySet(), contains(10));
      RouteMapClause entry = getOnlyElement(rm.getClauses().values());
      assertThat(entry.getAction(), equalTo(LineAction.PERMIT));
      assertThat(entry.getSeqNum(), equalTo(10));
      RouteMapSetCommunity set = entry.getSetCommunity();
      assertThat(entry.getSetList(), contains(set));
      assertThat(
          set.getCommunities(), contains(StandardCommunity.of(1, 1), StandardCommunity.of(1, 2)));
      assertTrue(set.getAdditive());
    }
    {
      RouteMap rm = vc.getRouteMaps().get("set_community_delete");
      assertThat(rm.getClauses().keySet(), contains(10));
      RouteMapClause entry = getOnlyElement(rm.getClauses().values());
      assertThat(entry.getAction(), equalTo(LineAction.PERMIT));
      assertThat(entry.getSeqNum(), equalTo(10));
      RouteMapSetCommunityDelete set = entry.getSetCommunityDelete();
      assertThat(entry.getSetList(), contains(set));
      assertThat(
          set.getCommunities(), contains(StandardCommunity.of(1, 1), StandardCommunity.of(1, 2)));
    }
    {
      RouteMap rm = vc.getRouteMaps().get("set_community_none");
      assertThat(rm.getClauses().keySet(), contains(10));
      RouteMapClause entry = getOnlyElement(rm.getClauses().values());
      assertThat(entry.getAction(), equalTo(LineAction.PERMIT));
      assertThat(entry.getSeqNum(), equalTo(10));
      RouteMapSetCommunityNone set = entry.getSetCommunityNone();
      assertThat(entry.getSetList(), contains(set));
    }
    {
      RouteMap rm = vc.getRouteMaps().get("set_community_list_expanded");
      assertThat(rm.getClauses().keySet(), contains(10));
      RouteMapClause entry = getOnlyElement(rm.getClauses().values());
      assertThat(entry.getAction(), equalTo(LineAction.PERMIT));
      assertThat(entry.getSeqNum(), equalTo(10));
      RouteMapSetCommunityList set = entry.getSetCommunityList();
      assertThat(entry.getSetList(), contains(set));
      assertThat(set.getCommunityLists(), contains("community_list_expanded"));
      assertFalse(set.getAdditive());
    }
    {
      RouteMap rm = vc.getRouteMaps().get("set_community_list_standard");
      assertThat(rm.getClauses().keySet(), contains(10));
      RouteMapClause entry = getOnlyElement(rm.getClauses().values());
      assertThat(entry.getAction(), equalTo(LineAction.PERMIT));
      assertThat(entry.getSeqNum(), equalTo(10));
      RouteMapSetCommunityList set = entry.getSetCommunityList();
      assertThat(entry.getSetList(), contains(set));
      assertThat(set.getCommunityLists(), contains("community_list_standard"));
      assertFalse(set.getAdditive());
    }
    {
      RouteMap rm = vc.getRouteMaps().get("set_community_list_standard_single");
      assertThat(rm.getClauses().keySet(), contains(10));
      RouteMapClause entry = getOnlyElement(rm.getClauses().values());
      assertThat(entry.getAction(), equalTo(LineAction.PERMIT));
      assertThat(entry.getSeqNum(), equalTo(10));
      RouteMapSetCommunityList set = entry.getSetCommunityList();
      assertThat(entry.getSetList(), contains(set));
      assertThat(set.getCommunityLists(), contains("community_list_standard_single"));
      assertFalse(set.getAdditive());
    }
    {
      RouteMap rm = vc.getRouteMaps().get("set_community_list_additive_expanded");
      assertThat(rm.getClauses().keySet(), contains(10));
      RouteMapClause entry = getOnlyElement(rm.getClauses().values());
      assertThat(entry.getAction(), equalTo(LineAction.PERMIT));
      assertThat(entry.getSeqNum(), equalTo(10));
      RouteMapSetCommunityList set = entry.getSetCommunityList();
      assertThat(entry.getSetList(), contains(set));
      assertThat(set.getCommunityLists(), contains("community_list_expanded"));
      assertTrue(set.getAdditive());
    }
    {
      RouteMap rm = vc.getRouteMaps().get("set_community_list_additive_standard");
      assertThat(rm.getClauses().keySet(), contains(10));
      RouteMapClause entry = getOnlyElement(rm.getClauses().values());
      assertThat(entry.getAction(), equalTo(LineAction.PERMIT));
      assertThat(entry.getSeqNum(), equalTo(10));
      RouteMapSetCommunityList set = entry.getSetCommunityList();
      assertThat(entry.getSetList(), contains(set));
      assertThat(set.getCommunityLists(), contains("community_list_standard"));
      assertTrue(set.getAdditive());
    }
    {
      RouteMap rm = vc.getRouteMaps().get("set_community_list_additive_standard_single");
      assertThat(rm.getClauses().keySet(), contains(10));
      RouteMapClause entry = getOnlyElement(rm.getClauses().values());
      assertThat(entry.getAction(), equalTo(LineAction.PERMIT));
      assertThat(entry.getSeqNum(), equalTo(10));
      RouteMapSetCommunityList set = entry.getSetCommunityList();
      assertThat(entry.getSetList(), contains(set));
      assertThat(set.getCommunityLists(), contains("community_list_standard_single"));
      assertTrue(set.getAdditive());
    }
    {
      RouteMap rm = vc.getRouteMaps().get("set_community_list_delete_expanded");
      assertThat(rm.getClauses().keySet(), contains(10));
      RouteMapClause entry = getOnlyElement(rm.getClauses().values());
      assertThat(entry.getAction(), equalTo(LineAction.PERMIT));
      assertThat(entry.getSeqNum(), equalTo(10));
      RouteMapSetCommunityListDelete set = entry.getSetCommunityListDelete();
      assertThat(entry.getSetList(), contains(set));
      assertThat(set.getCommunityLists(), contains("community_list_expanded"));
    }
    {
      RouteMap rm = vc.getRouteMaps().get("set_community_list_delete_expanded_single");
      assertThat(rm.getClauses().keySet(), contains(10));
      RouteMapClause entry = getOnlyElement(rm.getClauses().values());
      assertThat(entry.getAction(), equalTo(LineAction.PERMIT));
      assertThat(entry.getSeqNum(), equalTo(10));
      RouteMapSetCommunityListDelete set = entry.getSetCommunityListDelete();
      assertThat(entry.getSetList(), contains(set));
      assertThat(set.getCommunityLists(), contains("community_list_expanded_single"));
    }
    {
      RouteMap rm = vc.getRouteMaps().get("set_community_list_delete_standard");
      assertThat(rm.getClauses().keySet(), contains(10));
      RouteMapClause entry = getOnlyElement(rm.getClauses().values());
      assertThat(entry.getAction(), equalTo(LineAction.PERMIT));
      assertThat(entry.getSeqNum(), equalTo(10));
      RouteMapSetCommunityListDelete set = entry.getSetCommunityListDelete();
      assertThat(entry.getSetList(), contains(set));
      assertThat(set.getCommunityLists(), contains("community_list_standard"));
    }
    {
      RouteMap rm = vc.getRouteMaps().get("set_community_list_delete_standard_single");
      assertThat(rm.getClauses().keySet(), contains(10));
      RouteMapClause entry = getOnlyElement(rm.getClauses().values());
      assertThat(entry.getAction(), equalTo(LineAction.PERMIT));
      assertThat(entry.getSeqNum(), equalTo(10));
      RouteMapSetCommunityListDelete set = entry.getSetCommunityListDelete();
      assertThat(entry.getSetList(), contains(set));
      assertThat(set.getCommunityLists(), contains("community_list_standard_single"));
    }
  }

  @Test
  void testRouteMapCommunityConversion() {
    String hostname = "arista_route_map_community";
    Configuration c = parseConfig(hostname);
    Set<String> topLevelPolicies =
        c.getRoutingPolicies().keySet().stream()
            .filter(name -> !name.contains("~"))
            .collect(ImmutableSet.toImmutableSet());
    assertThat(
        topLevelPolicies,
        containsInAnyOrder(
            "match_community_standard",
            "match_community_expanded",
            "set_community",
            "set_community_additive",
            "set_community_delete",
            "set_community_none",
            "set_community_list_expanded",
            "set_community_list_standard",
            "set_community_list_standard_single",
            "set_community_list_additive_expanded",
            "set_community_list_additive_standard",
            "set_community_list_additive_standard_single",
            "set_community_list_delete_expanded",
            "set_community_list_delete_expanded_single",
            "set_community_list_delete_standard",
            "set_community_list_delete_standard_single"));
    Ip origNextHopIp = Ip.parse("192.0.2.254");
    Bgpv4Route base =
        Bgpv4Route.testBuilder()
            .setAsPath(AsPath.ofSingletonAsSets(2L))
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHopIp(origNextHopIp)
            .setNetwork(Prefix.ZERO)
            .setTag(0L)
            .build();
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("match_community_standard");
      assertRoutingPolicyDeniesRoute(rp, base);
      Bgpv4Route routeOnlyOneCommunity =
          base.toBuilder().setCommunities(ImmutableSet.of(StandardCommunity.of(1, 1))).build();
      assertRoutingPolicyDeniesRoute(rp, routeOnlyOneCommunity);
      Bgpv4Route routeBothCommunities =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(StandardCommunity.of(1, 1), StandardCommunity.of(2, 2)))
              .build();
      assertTrue(rp.processReadOnly(routeBothCommunities));
      Bgpv4Route routeBothCommunitiesAndMore =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(
                      StandardCommunity.of(1, 1),
                      StandardCommunity.of(2, 2),
                      StandardCommunity.of(3, 3)))
              .build();
      assertTrue(rp.processReadOnly(routeBothCommunitiesAndMore));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("match_community_expanded");
      assertRoutingPolicyDeniesRoute(rp, base);
      Bgpv4Route routeBothCommunities =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(StandardCommunity.of(1, 1), StandardCommunity.of(3, 4)))
              .build();
      assertTrue(rp.processReadOnly(routeBothCommunities));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("set_community");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(StandardCommunity.of(3, 3), ExtendedCommunity.target(1L, 1L)))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      // Standard communities should be replaced, while extended communities should be preserved.
      assertThat(
          route,
          hasCommunities(
              StandardCommunity.of(1, 1),
              StandardCommunity.of(1, 2),
              ExtendedCommunity.target(1L, 1L)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("set_community_additive");
      Bgpv4Route inRoute =
          base.toBuilder().setCommunities(ImmutableSet.of(StandardCommunity.of(3, 3))).build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(
              StandardCommunity.of(1, 1), StandardCommunity.of(1, 2), StandardCommunity.of(3, 3)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("set_community_delete");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(
                      ExtendedCommunity.target(1L, 1L),
                      StandardCommunity.of(1, 1),
                      StandardCommunity.of(1, 2),
                      StandardCommunity.of(3, 3)))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      // TODO: confirm vendor behavior
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(ExtendedCommunity.target(1L, 1L), StandardCommunity.of(3, 3)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("set_community_none");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(ExtendedCommunity.target(1L, 1L), StandardCommunity.of(1, 1)))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(ExtendedCommunity.target(1L, 1L)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("set_community_list_expanded");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(ExtendedCommunity.target(1L, 1L), StandardCommunity.of(3, 3)))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      // TODO: confirm vendor behavior
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(ExtendedCommunity.target(1L, 1L)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("set_community_list_standard");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(ExtendedCommunity.target(1L, 1L), StandardCommunity.of(3, 3)))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      // TODO: confirm vendor behavior
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(ExtendedCommunity.target(1L, 1L)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("set_community_list_standard_single");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(ExtendedCommunity.target(1L, 1L), StandardCommunity.of(3, 3)))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(ExtendedCommunity.target(1L, 1L), StandardCommunity.of(1, 1)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("set_community_list_additive_expanded");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(ExtendedCommunity.target(1L, 1L), StandardCommunity.of(3, 3)))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      // TODO: confirm vendor behavior
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(ExtendedCommunity.target(1L, 1L), StandardCommunity.of(3, 3)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("set_community_list_additive_standard");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(ExtendedCommunity.target(1L, 1L), StandardCommunity.of(3, 3)))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      // TODO: confirm vendor behavior
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(ExtendedCommunity.target(1L, 1L), StandardCommunity.of(3, 3)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("set_community_list_additive_standard_single");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(ExtendedCommunity.target(1L, 1L), StandardCommunity.of(3, 3)))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(
              ExtendedCommunity.target(1L, 1L),
              StandardCommunity.of(1, 1),
              StandardCommunity.of(3, 3)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("set_community_list_delete_expanded");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(
                      ExtendedCommunity.target(1L, 1L),
                      StandardCommunity.of(1, 1),
                      StandardCommunity.of(3, 3)))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      // TODO: confirm vendor behavior
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(
              ExtendedCommunity.target(1L, 1L),
              StandardCommunity.of(1, 1),
              StandardCommunity.of(3, 3)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("set_community_list_delete_expanded_single");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(
                      ExtendedCommunity.target(1L, 1L),
                      StandardCommunity.of(1, 1),
                      StandardCommunity.of(3, 3)))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      // TODO: confirm vendor behavior
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(ExtendedCommunity.target(1L, 1L), StandardCommunity.of(3, 3)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("set_community_list_delete_standard");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(ExtendedCommunity.target(1L, 1L), StandardCommunity.of(1, 1)))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      // TODO: confirm vendor behavior
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(ExtendedCommunity.target(1L, 1L), StandardCommunity.of(1, 1)));
    }
    {
      RoutingPolicy rp = c.getRoutingPolicies().get("set_community_list_delete_standard_single");
      Bgpv4Route inRoute =
          base.toBuilder()
              .setCommunities(
                  ImmutableSet.of(
                      ExtendedCommunity.target(1L, 1L),
                      StandardCommunity.of(1, 1),
                      StandardCommunity.of(3, 3)))
              .build();
      Bgpv4Route route = processRouteIn(rp, inRoute);
      assertThat(
          route.getCommunities().getCommunities(),
          containsInAnyOrder(ExtendedCommunity.target(1L, 1L), StandardCommunity.of(3, 3)));
    }
  }

  @Test
  void testNoRouterOspf() {
    String hostname = "arista_no_router_ospf";
    AristaConfiguration vendorConfiguration = parseVendorConfig(hostname);

    assertFalse(
        vendorConfiguration.getVrfs().get(DEFAULT_VRF_NAME).getOspfProcesses().containsKey("1"));
    assertFalse(vendorConfiguration.getVrfs().get("V1").getOspfProcesses().containsKey("1"));

    assertThat(
        vendorConfiguration.getWarnings().getParseWarnings(),
        contains(hasComment("Undefined VRF: OTHER"), hasComment("Undefined OSPF instance: 2")));
  }

  @Test
  void testNoRouteMap() {
    String hostname = "arista_no_route_map";
    AristaConfiguration vc = parseVendorConfig(hostname);

    assertFalse(vc.getRouteMaps().containsKey("SET_DISTANCE"));

    assertThat(
        vc.getWarnings().getParseWarnings(), contains(hasComment("Undefined route-map: OTHER")));
  }

  @Test
  void testNoIpPrefixList() {
    String hostname = "arista_no_ip_prefix_list";
    AristaConfiguration vc = parseVendorConfig(hostname);

    // Tests that TEST was deleted, OTHER was not created, and that TEST_SEQ exists
    assertThat(vc.getPrefixLists(), hasKeys("TEST_SEQ"));

    // Tests for TEST_SEQ
    assertThat(vc.getPrefixLists(), hasKeys("TEST_SEQ"));
    PrefixList pl = vc.getPrefixLists().get("TEST_SEQ");
    assertThat("20 was deleted", pl.getLines(), hasKeys(10L, 30L));

    assertThat(
        vc.getWarnings().getParseWarnings(),
        containsInAnyOrder(
            hasComment("No ip prefix-list named OTHER to delete"),
            hasComment("No ip prefix-list named OTHER to delete"),
            hasComment("ip prefix-list TEST_SEQ does not have sequence 20 to delete")));
  }

  /**
   * Checks that both "no redistribute" variants (with and without route-map) are parsed and
   * deletion actually happens
   */
  @Test
  void testBgpNoRedistribute() {
    String hostname = "arista_bgp_no_redistribute";
    AristaConfiguration vc = parseVendorConfig(hostname);

    assertTrue(vc.getAristaBgp().getDefaultVrf().getRedistributionPolicies().isEmpty());
  }

  @Test
  void testIpv6UnicastRoutingParsing() {
    // Ensure "ipv6 unicast-routing" (bare and vrf-qualified) parses without warnings.
    AristaConfiguration vc = parseVendorConfig("arista_ipv6_unicast_routing");
    assertThat(vc.getWarnings().getParseWarnings(), empty());
  }
}
