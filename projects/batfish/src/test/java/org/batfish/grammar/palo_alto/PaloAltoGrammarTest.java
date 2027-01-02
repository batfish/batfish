package org.batfish.grammar.palo_alto;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.batfish.common.matchers.ParseWarningMatchers.hasComment;
import static org.batfish.common.matchers.WarningMatchers.hasText;
import static org.batfish.common.matchers.WarningsMatchers.hasRedFlag;
import static org.batfish.common.util.Resources.readResource;
import static org.batfish.datamodel.ConfigurationFormat.PALO_ALTO_NESTED;
import static org.batfish.datamodel.Interface.DependencyType.BIND;
import static org.batfish.datamodel.Names.zoneToZoneFilter;
import static org.batfish.datamodel.OriginType.EGP;
import static org.batfish.datamodel.OriginType.IGP;
import static org.batfish.datamodel.OriginType.INCOMPLETE;
import static org.batfish.datamodel.bgp.AllowRemoteAsOutMode.ALWAYS;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasAdministrativeCost;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasMetric;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasNextHop;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasNextHopInterface;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasNextHopIp;
import static org.batfish.datamodel.matchers.AbstractRouteDecoratorMatchers.hasPrefix;
import static org.batfish.datamodel.matchers.AclLineMatchers.hasTraceElement;
import static org.batfish.datamodel.matchers.BgpProcessMatchers.hasRouterId;
import static org.batfish.datamodel.matchers.BgpRouteMatchers.hasOriginType;
import static org.batfish.datamodel.matchers.BgpRouteMatchers.isBgpv4RouteThat;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasHostname;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasInterface;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasIpAccessList;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasIpSpace;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasVrf;
import static org.batfish.datamodel.matchers.ConfigurationMatchers.hasZone;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasDefinedStructure;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasDefinedStructureWithDefinitionLines;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasNumReferrers;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasReferencedStructure;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasUndefinedReference;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasAddress;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasAddressMetadata;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasAllAddresses;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasAllowedVlans;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasBandwidth;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasDependencies;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasDescription;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasEncapsulationVlan;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasInterfaceType;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasMtu;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasOutgoingOriginalFlowFilter;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasSpeed;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasSwitchPortMode;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasVlan;
import static org.batfish.datamodel.matchers.InterfaceMatchers.hasZoneName;
import static org.batfish.datamodel.matchers.InterfaceMatchers.isActive;
import static org.batfish.datamodel.matchers.InterfaceMatchers.isLineUp;
import static org.batfish.datamodel.matchers.InterfaceMatchers.isSwitchport;
import static org.batfish.datamodel.matchers.IpAccessListMatchers.accepts;
import static org.batfish.datamodel.matchers.IpAccessListMatchers.rejects;
import static org.batfish.datamodel.matchers.MapMatchers.hasKeys;
import static org.batfish.datamodel.matchers.NssaSettingsMatchers.hasDefaultOriginateType;
import static org.batfish.datamodel.matchers.OspfAreaMatchers.hasNssa;
import static org.batfish.datamodel.matchers.OspfAreaMatchers.hasStub;
import static org.batfish.datamodel.matchers.OspfAreaMatchers.hasStubType;
import static org.batfish.datamodel.matchers.OspfProcessMatchers.hasArea;
import static org.batfish.datamodel.matchers.StubSettingsMatchers.hasSuppressType3;
import static org.batfish.datamodel.matchers.TraceTreeMatchers.isChainOfSingleChildren;
import static org.batfish.datamodel.matchers.TraceTreeMatchers.isTraceTree;
import static org.batfish.datamodel.matchers.VrfMatchers.hasBgpProcess;
import static org.batfish.datamodel.matchers.VrfMatchers.hasName;
import static org.batfish.datamodel.matchers.VrfMatchers.hasStaticRoutes;
import static org.batfish.datamodel.matchers.ZoneMatchers.hasMemberInterfaces;
import static org.batfish.grammar.VendorConfigurationFormatDetector.BATFISH_FLATTENED_PALO_ALTO_HEADER;
import static org.batfish.main.BatfishTestUtils.DUMMY_SNAPSHOT_1;
import static org.batfish.main.BatfishTestUtils.configureBatfishTestSettings;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.DEFAULT_VSYS_NAME;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.NULL_VRF_NAME;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.PANORAMA_VSYS_NAME;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.SHARED_VSYS_NAME;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.computeObjectName;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.computeOutgoingFilterName;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.computeServiceGroupMemberAclName;
import static org.batfish.representation.palo_alto.PaloAltoStructureType.ADDRESS_OBJECT;
import static org.batfish.representation.palo_alto.PaloAltoStructureType.APPLICATION_GROUP;
import static org.batfish.representation.palo_alto.PaloAltoStructureType.APPLICATION_GROUP_OR_APPLICATION;
import static org.batfish.representation.palo_alto.PaloAltoStructureType.CUSTOM_URL_CATEGORY;
import static org.batfish.representation.palo_alto.PaloAltoStructureType.EXTERNAL_LIST;
import static org.batfish.representation.palo_alto.PaloAltoStructureType.IKE_CRYPTO_PROFILE;
import static org.batfish.representation.palo_alto.PaloAltoStructureType.IKE_GATEWAY;
import static org.batfish.representation.palo_alto.PaloAltoStructureType.INTERFACE;
import static org.batfish.representation.palo_alto.PaloAltoStructureType.IPSEC_CRYPTO_PROFILE;
import static org.batfish.representation.palo_alto.PaloAltoStructureType.IPSEC_TUNNEL;
import static org.batfish.representation.palo_alto.PaloAltoStructureType.SERVICE;
import static org.batfish.representation.palo_alto.PaloAltoStructureType.SERVICE_GROUP;
import static org.batfish.representation.palo_alto.PaloAltoStructureType.SERVICE_OR_SERVICE_GROUP;
import static org.batfish.representation.palo_alto.PaloAltoStructureType.SHARED_GATEWAY;
import static org.batfish.representation.palo_alto.PaloAltoStructureType.TEMPLATE;
import static org.batfish.representation.palo_alto.PaloAltoStructureType.ZONE;
import static org.batfish.representation.palo_alto.PaloAltoStructureUsage.BGP_PEER_ADDRESS;
import static org.batfish.representation.palo_alto.PaloAltoStructureUsage.BGP_PEER_LOCAL_ADDRESS_IP;
import static org.batfish.representation.palo_alto.PaloAltoStructureUsage.IMPORT_INTERFACE;
import static org.batfish.representation.palo_alto.PaloAltoStructureUsage.IPSEC_TUNNEL_IKE_GATEWAY;
import static org.batfish.representation.palo_alto.PaloAltoStructureUsage.LAYER3_INTERFACE_ADDRESS;
import static org.batfish.representation.palo_alto.PaloAltoStructureUsage.SECURITY_RULE_APPLICATION;
import static org.batfish.representation.palo_alto.PaloAltoStructureUsage.SECURITY_RULE_CATEGORY;
import static org.batfish.representation.palo_alto.PaloAltoStructureUsage.STATIC_ROUTE_INTERFACE;
import static org.batfish.representation.palo_alto.PaloAltoStructureUsage.STATIC_ROUTE_NEXTHOP_IP;
import static org.batfish.representation.palo_alto.PaloAltoStructureUsage.TEMPLATE_STACK_TEMPLATES;
import static org.batfish.representation.palo_alto.PaloAltoStructureUsage.VIRTUAL_ROUTER_INTERFACE;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.emptyZoneRejectTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.ifaceOutgoingTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.intrazoneDefaultAcceptTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.matchAddressAnyTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.matchAddressObjectTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.matchAddressValueTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.matchApplicationAnyTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.matchApplicationObjectTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.matchApplicationOverrideRuleTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.matchBuiltInApplicationTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.matchDestinationAddressTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.matchSecurityRuleTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.matchServiceAnyTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.matchServiceApplicationDefaultTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.matchSourceAddressTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.originatedFromDeviceTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.securityRuleVendorStructureId;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.unzonedIfaceRejectTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.zoneToZoneMatchTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.zoneToZoneRejectTraceElement;
import static org.batfish.representation.palo_alto.RuleEndpoint.Type.Any;
import static org.batfish.representation.palo_alto.RuleEndpoint.Type.IP_ADDRESS;
import static org.batfish.representation.palo_alto.RuleEndpoint.Type.IP_PREFIX;
import static org.batfish.representation.palo_alto.RuleEndpoint.Type.IP_RANGE;
import static org.batfish.representation.palo_alto.RuleEndpoint.Type.REFERENCE;
import static org.batfish.representation.palo_alto.Zone.Type.EXTERNAL;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.anEmptyMap;
import static org.hamcrest.Matchers.any;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.emptyIterable;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasEntry;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.iterableWithSize;
import static org.hamcrest.Matchers.lessThan;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedMap;
import com.google.common.collect.ImmutableSortedSet;
import com.google.common.collect.Iterables;
import com.google.common.collect.Range;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.stream.Collectors;
import javax.annotation.Nonnull;
import org.antlr.v4.runtime.ParserRuleContext;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.BatfishException;
import org.batfish.common.BatfishLogger;
import org.batfish.common.NetworkSnapshot;
import org.batfish.common.Warning;
import org.batfish.common.Warnings;
import org.batfish.common.Warnings.ParseWarning;
import org.batfish.common.bdd.BDDPacket;
import org.batfish.common.bdd.IpSpaceToBDD;
import org.batfish.common.matchers.ParseWarningMatchers;
import org.batfish.common.plugin.IBatfish;
import org.batfish.common.runtime.SnapshotRuntimeData;
import org.batfish.common.topology.L3Adjacencies;
import org.batfish.common.util.IpsecUtil;
import org.batfish.config.Settings;
import org.batfish.datamodel.AclIpSpace;
import org.batfish.datamodel.AclLine;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.BgpActivePeerConfig;
import org.batfish.datamodel.BgpProcess;
import org.batfish.datamodel.Bgpv4Route;
import org.batfish.datamodel.Bgpv4Route.Builder;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.ConnectedRoute;
import org.batfish.datamodel.ConnectedRouteMetadata;
import org.batfish.datamodel.DataPlane;
import org.batfish.datamodel.DeviceModel;
import org.batfish.datamodel.DiffieHellmanGroup;
import org.batfish.datamodel.Edge;
import org.batfish.datamodel.EmptyIpSpace;
import org.batfish.datamodel.EncryptionAlgorithm;
import org.batfish.datamodel.ExprAclLine;
import org.batfish.datamodel.FilterResult;
import org.batfish.datamodel.Flow;
import org.batfish.datamodel.IcmpType;
import org.batfish.datamodel.IkeAuthenticationMethod;
import org.batfish.datamodel.IkeHashingAlgorithm;
import org.batfish.datamodel.IkeKeyType;
import org.batfish.datamodel.IkePhase1Key;
import org.batfish.datamodel.IkePhase1Policy;
import org.batfish.datamodel.IkePhase1Proposal;
import org.batfish.datamodel.IntegerSpace;
import org.batfish.datamodel.Interface.Dependency;
import org.batfish.datamodel.Interface.DependencyType;
import org.batfish.datamodel.InterfaceType;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.IpAccessList;
import org.batfish.datamodel.IpProtocol;
import org.batfish.datamodel.IpRange;
import org.batfish.datamodel.IpSpace;
import org.batfish.datamodel.IpsecAuthenticationAlgorithm;
import org.batfish.datamodel.IpsecEncapsulationMode;
import org.batfish.datamodel.IpsecPhase2Policy;
import org.batfish.datamodel.IpsecPhase2Proposal;
import org.batfish.datamodel.IpsecProtocol;
import org.batfish.datamodel.IpsecStaticPeerConfig;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.LongSpace;
import org.batfish.datamodel.OriginMechanism;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.SwitchportMode;
import org.batfish.datamodel.Topology;
import org.batfish.datamodel.TraceElement;
import org.batfish.datamodel.Vrf;
import org.batfish.datamodel.acl.AclTracer;
import org.batfish.datamodel.answers.ConvertConfigurationAnswerElement;
import org.batfish.datamodel.bgp.MedComparisonScope;
import org.batfish.datamodel.collections.InsertOrderedMap;
import org.batfish.datamodel.collections.NodeInterfacePair;
import org.batfish.datamodel.ipsec.IpsecTopology;
import org.batfish.datamodel.matchers.InterfaceMatchers;
import org.batfish.datamodel.matchers.NssaSettingsMatchers;
import org.batfish.datamodel.matchers.OspfAreaMatchers;
import org.batfish.datamodel.matchers.OspfProcessMatchers;
import org.batfish.datamodel.matchers.TraceTreeMatchers;
import org.batfish.datamodel.ospf.OspfDefaultOriginateType;
import org.batfish.datamodel.ospf.OspfInterfaceSettings;
import org.batfish.datamodel.ospf.OspfNetworkType;
import org.batfish.datamodel.ospf.OspfProcess;
import org.batfish.datamodel.ospf.StubType;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.route.nh.NextHopVrf;
import org.batfish.datamodel.routing_policy.Environment.Direction;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.datamodel.trace.TraceTree;
import org.batfish.grammar.flattener.Flattener;
import org.batfish.grammar.flattener.FlattenerLineMap;
import org.batfish.grammar.silent_syntax.SilentSyntaxCollection;
import org.batfish.main.Batfish;
import org.batfish.main.BatfishTestUtils;
import org.batfish.main.TestrigText;
import org.batfish.representation.palo_alto.AddressGroup;
import org.batfish.representation.palo_alto.AddressObject;
import org.batfish.representation.palo_alto.AddressPrefix;
import org.batfish.representation.palo_alto.AdminDistances;
import org.batfish.representation.palo_alto.Application;
import org.batfish.representation.palo_alto.ApplicationOrApplicationGroupReference;
import org.batfish.representation.palo_alto.ApplicationOverrideRule;
import org.batfish.representation.palo_alto.BgpConnectionOptions;
import org.batfish.representation.palo_alto.BgpPeer;
import org.batfish.representation.palo_alto.BgpPeer.ReflectorClient;
import org.batfish.representation.palo_alto.BgpPeerGroup;
import org.batfish.representation.palo_alto.BgpVr;
import org.batfish.representation.palo_alto.BgpVrRoutingOptions.AsFormat;
import org.batfish.representation.palo_alto.CryptoProfile;
import org.batfish.representation.palo_alto.CryptoProfile.Type;
import org.batfish.representation.palo_alto.CustomUrlCategory;
import org.batfish.representation.palo_alto.CustomUrlCategoryReference;
import org.batfish.representation.palo_alto.DeviceGroup;
import org.batfish.representation.palo_alto.EbgpPeerGroupType;
import org.batfish.representation.palo_alto.EbgpPeerGroupType.ExportNexthopMode;
import org.batfish.representation.palo_alto.EbgpPeerGroupType.ImportNexthopMode;
import org.batfish.representation.palo_alto.IbgpPeerGroupType;
import org.batfish.representation.palo_alto.IkeGateway;
import org.batfish.representation.palo_alto.Interface;
import org.batfish.representation.palo_alto.InterfaceAddress;
import org.batfish.representation.palo_alto.IpsecTunnel;
import org.batfish.representation.palo_alto.NatRule;
import org.batfish.representation.palo_alto.OspfArea;
import org.batfish.representation.palo_alto.OspfAreaNormal;
import org.batfish.representation.palo_alto.OspfAreaNssa;
import org.batfish.representation.palo_alto.OspfAreaNssa.DefaultRouteType;
import org.batfish.representation.palo_alto.OspfAreaStub;
import org.batfish.representation.palo_alto.OspfInterface;
import org.batfish.representation.palo_alto.OspfInterface.LinkType;
import org.batfish.representation.palo_alto.OspfVr;
import org.batfish.representation.palo_alto.PaloAltoConfiguration;
import org.batfish.representation.palo_alto.PaloAltoStructureType;
import org.batfish.representation.palo_alto.PaloAltoStructureUsage;
import org.batfish.representation.palo_alto.PolicyRule;
import org.batfish.representation.palo_alto.PolicyRule.Action;
import org.batfish.representation.palo_alto.PolicyRuleMatchAsPathRegex;
import org.batfish.representation.palo_alto.PolicyRuleUpdateAsPathRemove;
import org.batfish.representation.palo_alto.PolicyRuleUpdateOrigin;
import org.batfish.representation.palo_alto.PolicyRuleUpdateWeight;
import org.batfish.representation.palo_alto.RedistProfile;
import org.batfish.representation.palo_alto.RedistProfileFilter;
import org.batfish.representation.palo_alto.RedistRule;
import org.batfish.representation.palo_alto.RedistRule.AddressFamilyIdentifier;
import org.batfish.representation.palo_alto.RedistRule.RouteTableType;
import org.batfish.representation.palo_alto.RedistRuleRefNameOrPrefix;
import org.batfish.representation.palo_alto.RuleEndpoint;
import org.batfish.representation.palo_alto.Rulebase;
import org.batfish.representation.palo_alto.SecurityRule;
import org.batfish.representation.palo_alto.SecurityRule.RuleType;
import org.batfish.representation.palo_alto.ServiceBuiltIn;
import org.batfish.representation.palo_alto.StaticRoute;
import org.batfish.representation.palo_alto.Tag;
import org.batfish.representation.palo_alto.Template;
import org.batfish.representation.palo_alto.TemplateStack;
import org.batfish.representation.palo_alto.VirtualRouter;
import org.batfish.representation.palo_alto.Vsys;
import org.batfish.representation.palo_alto.Zone;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

@Execution(ExecutionMode.CONCURRENT)
final class PaloAltoGrammarTest {
  private static final String TESTCONFIGS_PREFIX = "org/batfish/grammar/palo_alto/testconfigs/";
  private static final String SNAPSHOTS_PREFIX = "org/batfish/grammar/palo_alto/snapshots/";
  private final BDDPacket _pkt = new BDDPacket();
  private final IpSpaceToBDD _dst = _pkt.getDstIpSpaceToBDD();

  @TempDir public File _folder;

  private Batfish getBatfishForConfigurationNames(String... configurationNames) throws IOException {
    String[] names =
        Arrays.stream(configurationNames).map(s -> TESTCONFIGS_PREFIX + s).toArray(String[]::new);
    return BatfishTestUtils.getBatfishForTextConfigs(_folder, names);
  }

  private @Nonnull Configuration parseConfig(String hostname) {
    try {
      Map<String, Configuration> configs = parseTextConfigs(hostname);
      assertThat(configs, hasKey(hostname));
      return configs.get(hostname);
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  private PaloAltoConfiguration parsePaloAltoConfigText(String src, String filename) {
    Settings settings = new Settings();
    configureBatfishTestSettings(settings);
    PaloAltoCombinedParser parser = new PaloAltoCombinedParser(src, settings, null);
    ParserRuleContext tree =
        Batfish.parse(parser, new BatfishLogger(BatfishLogger.LEVELSTR_FATAL, false), settings);
    Warnings parseWarnings = new Warnings();
    PaloAltoControlPlaneExtractor extractor =
        new PaloAltoControlPlaneExtractor(src, parser, parseWarnings, new SilentSyntaxCollection());
    extractor.processParseTree(DUMMY_SNAPSHOT_1, tree);
    PaloAltoConfiguration pac = (PaloAltoConfiguration) extractor.getVendorConfiguration();
    pac.setVendor(ConfigurationFormat.PALO_ALTO);
    pac.setFilename(filename);
    pac = SerializationUtils.clone(pac);
    pac.setRuntimeData(SnapshotRuntimeData.EMPTY_SNAPSHOT_RUNTIME_DATA);
    pac.setWarnings(parseWarnings);
    return pac;
  }

  private PaloAltoConfiguration parsePaloAltoConfig(String hostname) {
    String src = readResource(TESTCONFIGS_PREFIX + hostname, UTF_8);
    return parsePaloAltoConfigText(src, TESTCONFIGS_PREFIX + hostname);
  }

  private @Nonnull PaloAltoConfiguration parseNestedConfig(String hostname) {
    String src = readResource(TESTCONFIGS_PREFIX + hostname, UTF_8);
    Settings settings = new Settings();
    configureBatfishTestSettings(settings);
    Warnings w = new Warnings();
    BatfishLogger logger = new BatfishLogger(BatfishLogger.LEVELSTR_FATAL, false);
    Flattener flattener =
        Batfish.flatten(
            src, logger, settings, w, PALO_ALTO_NESTED, BATFISH_FLATTENED_PALO_ALTO_HEADER);
    String fileText = flattener.getFlattenedConfigurationText();
    FlattenerLineMap lineMap = flattener.getOriginalLineMap();
    PaloAltoCombinedParser paParser = new PaloAltoCombinedParser(fileText, settings, lineMap);
    PaloAltoControlPlaneExtractor extractor =
        new PaloAltoControlPlaneExtractor(fileText, paParser, w, new SilentSyntaxCollection());
    ParserRuleContext tree = Batfish.parse(paParser, logger, settings);
    extractor.processParseTree(DUMMY_SNAPSHOT_1, tree);
    PaloAltoConfiguration pac = (PaloAltoConfiguration) extractor.getVendorConfiguration();
    pac.setVendor(ConfigurationFormat.PALO_ALTO);
    pac.setFilename(TESTCONFIGS_PREFIX + hostname);
    pac.setWarnings(w);
    return pac;
  }

  private Map<String, Configuration> parseTextConfigs(String... configurationNames)
      throws IOException {
    IBatfish iBatfish = getBatfishForConfigurationNames(configurationNames);
    return iBatfish.loadConfigurations(iBatfish.getSnapshot());
  }

  private static Flow createFlow(IpProtocol protocol, int sourcePort, int destinationPort) {
    Flow.Builder fb = Flow.builder();
    fb.setIngressNode("node");
    fb.setIpProtocol(protocol);
    fb.setDstPort(destinationPort);
    fb.setSrcPort(sourcePort);
    return fb.build();
  }

  private static Flow createFlow(String sourceAddress, String destinationAddress) {
    return createFlow(sourceAddress, destinationAddress, IpProtocol.TCP, 1, 1);
  }

  private static Flow createFlow(
      String sourceAddress,
      String destinationAddress,
      IpProtocol protocol,
      int sourcePort,
      int destinationPort) {
    Flow.Builder fb = Flow.builder();
    fb.setIngressNode("node");
    fb.setSrcIp(Ip.parse(sourceAddress));
    fb.setDstIp(Ip.parse(destinationAddress));
    fb.setIpProtocol(protocol);
    fb.setDstPort(destinationPort);
    fb.setSrcPort(sourcePort);
    return fb.build();
  }

  private void assertIpSpacesEqual(IpSpace left, IpSpace right) {
    assertThat(_dst.visit(left), equalTo(_dst.visit(right)));
  }

  @Test
  void testLogProfilePayloadDoesNotBreakNesting() {
    // PAN-OS emits an HTTP log-forwarding payload as a quoted string whose inner double
    // quotes are unescaped. If the lexer stops at the first of those, the body's braces
    // become structural and every later statement is mis-nested. The payload sits before
    // the interface in this config, so the address proves nesting survived it.
    Configuration c = parseConfig("log-profile-payload");

    assertThat(c.getAllInterfaces(), hasKey("ethernet1/1"));
    assertThat(
        c.getAllInterfaces().get("ethernet1/1").getConcreteAddress(),
        equalTo(ConcreteInterfaceAddress.parse("10.0.1.1/24")));
  }

  @Test
  void testInterfaceSdwanAddress() {
    // On an SD-WAN interface the gateway is nested under the address, so flattening emits
    // one line carrying both and the address never appears on its own. ethernet1/1 is the
    // ordinary form; ethernet1/2 must resolve to the same kind of address despite the
    // trailing sdwan-gateway.
    Configuration c = parseConfig("interface-sdwan-address");

    assertThat(
        c.getAllInterfaces().get("ethernet1/1").getConcreteAddress(),
        equalTo(ConcreteInterfaceAddress.parse("10.0.1.1/24")));
    assertThat(
        c.getAllInterfaces().get("ethernet1/2").getConcreteAddress(),
        equalTo(ConcreteInterfaceAddress.parse("198.51.100.6/29")));
  }

  @Test
  void testIpsecTunnelExtraction() {
    PaloAltoConfiguration c = parsePaloAltoConfig("ipsec-tunnel");

    IkeGateway basic = c.getIkeGateways().get("GW-BASIC");
    assertThat(basic.getIkeV2CryptoProfile(), equalTo("IKE-PROF"));
    assertThat(basic.getLocalInterface(), equalTo("ethernet1/1"));
    assertThat(basic.getPeerAddress().getValue(), equalTo("192.0.2.1"));
    assertThat(basic.getPeerAddressType(), equalTo(IkeGateway.PeerAddressType.IP));
    // PAN-OS exports the key encrypted; the ciphertext is kept as the hash
    assertThat(basic.getKeyHash(), equalTo("-AQ==encrypted/blob+1="));

    assertThat(basic.getVersion(), equalTo(IkeGateway.Version.IKEV2));

    // a gateway may configure a different crypto profile per IKE version; `version` selects one
    IkeGateway v1 = c.getIkeGateways().get("GW-V1");
    assertThat(v1.getIkeV1CryptoProfile(), equalTo("IKE-PROF-V1"));
    assertThat(v1.getIkeV2CryptoProfile(), equalTo("IKE-PROF"));
    assertThat(v1.getVersion(), equalTo(IkeGateway.Version.IKEV1));
    assertThat(v1.getEffectiveIkeCryptoProfiles(), contains("IKE-PROF-V1"));
    assertThat(basic.getEffectiveIkeCryptoProfiles(), contains("IKE-PROF"));
    assertFalse(v1.hasAmbiguousIkeVersion());

    // with no `protocol version` and both profiles configured, the choice is an assumption
    IkeGateway ambiguous = c.getIkeGateways().get("GW-AMBIGUOUS");
    assertThat(ambiguous.getVersion(), nullValue());
    assertTrue(ambiguous.hasAmbiguousIkeVersion());
    assertThat(ambiguous.getEffectiveIkeCryptoProfiles(), contains("IKE-PROF", "IKE-PROF-V1"));

    assertThat(c.getIkeGateways().get("GW-FLOATING").getLocalFloatingIp(), notNullValue());
    assertThat(
        c.getIpsecTunnels().get("TUN-MULTI").getIpsecMode(),
        equalTo(IpsecEncapsulationMode.TRANSPORT));
    assertThat(
        c.getIpsecTunnels().get("TUN-BASIC").getIpsecMode(),
        equalTo(IpsecEncapsulationMode.TUNNEL));

    assertThat(
        c.getIkeGateways().get("GW-DYNAMIC").getPeerAddressType(),
        equalTo(IkeGateway.PeerAddressType.DYNAMIC));
    assertThat(
        c.getIkeGateways().get("GW-FQDN").getPeerAddressType(),
        equalTo(IkeGateway.PeerAddressType.FQDN));

    IpsecTunnel tunnel = c.getIpsecTunnels().get("TUN-BASIC");
    assertThat(tunnel.getIkeGateway(), equalTo("GW-BASIC"));
    assertThat(tunnel.getIpsecCryptoProfile(), equalTo("IPSEC-PROF"));
    assertThat(tunnel.getTunnelInterface(), equalTo("tunnel.1"));
    assertFalse(tunnel.getDisabled());
    assertTrue(c.getIpsecTunnels().get("TUN-DISABLED").getDisabled());
  }

  @Test
  void testIpsecTunnelConversion() {
    Configuration c = parseConfig("ipsec-tunnel");

    // one phase 1 proposal per gateway/profile/encryption algorithm
    IkePhase1Proposal p1 =
        c.getIkePhase1Proposals()
            .get("~IKE_PHASE1_PROPOSAL_GW-BASIC_IKE-PROF_AES_256_CBC_GROUP14~");
    assertThat(p1.getDiffieHellmanGroup(), equalTo(DiffieHellmanGroup.GROUP14));
    assertThat(p1.getEncryptionAlgorithm(), equalTo(EncryptionAlgorithm.AES_256_CBC));
    assertThat(p1.getHashingAlgorithm(), equalTo(IkeHashingAlgorithm.SHA_256));

    // a profile listing several algorithms yields one proposal each, all offered by the policy
    assertThat(
        c.getIkePhase1Policies().get("GW-MULTI").getIkePhase1Proposals(),
        containsInAnyOrder(
            "~IKE_PHASE1_PROPOSAL_GW-MULTI_IKE-MULTI_AES_256_GCM_GROUP14~",
            "~IKE_PHASE1_PROPOSAL_GW-MULTI_IKE-MULTI_AES_128_CBC_GROUP14~"));

    // `protocol version ikev1` selects the ikev1 profile, not the ikev2 one
    assertThat(
        c.getIkePhase1Policies().get("GW-V1").getIkePhase1Proposals(),
        contains("~IKE_PHASE1_PROPOSAL_GW-V1_IKE-PROF-V1_THREEDES_CBC_GROUP2~"));

    // with no version and both profiles set, IKEv2 is offered first and IKEv1 kept as fallback
    assertThat(
        c.getIkePhase1Policies().get("GW-AMBIGUOUS").getIkePhase1Proposals(),
        contains(
            "~IKE_PHASE1_PROPOSAL_GW-AMBIGUOUS_IKE-PROF_AES_256_CBC_GROUP14~",
            "~IKE_PHASE1_PROPOSAL_GW-AMBIGUOUS_IKE-PROF-V1_THREEDES_CBC_GROUP2~"));

    // phase 2 is per tunnel, because ipsec-mode is a tunnel property
    IpsecPhase2Proposal tunnelMode =
        c.getIpsecPhase2Proposals().get("~IPSEC_PHASE2_PROPOSAL_TUN-BASIC_AES_256_CBC~");
    assertThat(tunnelMode.getIpsecEncapsulationMode(), equalTo(IpsecEncapsulationMode.TUNNEL));
    assertThat(tunnelMode.getProtocols(), contains(IpsecProtocol.ESP));

    IpsecPhase2Proposal transportMode =
        c.getIpsecPhase2Proposals().get("~IPSEC_PHASE2_PROPOSAL_TUN-MULTI_AES_256_CBC~");
    assertThat(
        transportMode.getIpsecEncapsulationMode(), equalTo(IpsecEncapsulationMode.TRANSPORT));

    // an ah profile is modeled as AH, not ESP
    IpsecPhase2Proposal ah = c.getIpsecPhase2Proposals().get("~IPSEC_PHASE2_PROPOSAL_TUN-AH~");
    assertThat(ah.getProtocols(), contains(IpsecProtocol.AH));

    // Not converted: disabled tunnels, tunnels whose gateway is missing or dangling, and
    // gateways with no usable peer address. A tunnel with no ipsec-crypto-profile IS converted,
    // with a null ipsec policy, and warns.
    assertThat(
        c.getIpsecPeerConfigs().keySet(),
        containsInAnyOrder(
            "TUN-BASIC",
            "TUN-SUBIF",
            "TUN-CERT",
            "TUN-V1",
            "TUN-AMBIGUOUS",
            "TUN-MULTI",
            "TUN-AH",
            "TUN-SAMEPROF",
            "TUN-HA",
            "TUN-NOPROF",
            "TUN-OBJDEF",
            "TUN-NOPFS",
            "TUN-DHLIST",
            "TUN-NULLS",
            "TUN-BUILTIN"));

    // an ike-crypto-profile takes a list of dh groups, and IkePhase1Proposal holds one, so the
    // proposals are the cross product of encryption algorithm and dh group
    assertThat(
        c.getIkePhase1Policies().get("GW-DHLIST").getIkePhase1Proposals(),
        containsInAnyOrder(
            "~IKE_PHASE1_PROPOSAL_GW-DHLIST_IKE-DHLIST_AES_256_CBC_GROUP14~",
            "~IKE_PHASE1_PROPOSAL_GW-DHLIST_IKE-DHLIST_AES_256_CBC_GROUP20~"));
    assertThat(
        c.getIkePhase1Proposals()
            .get("~IKE_PHASE1_PROPOSAL_GW-DHLIST_IKE-DHLIST_AES_256_CBC_GROUP20~")
            .getDiffieHellmanGroup(),
        equalTo(DiffieHellmanGroup.GROUP20));

    // phase 2 pfsKeyGroups is a set, so all configured groups apply to one policy
    assertThat(
        c.getIpsecPhase2Policies().get("~IPSEC_PHASE2_POLICY_TUN-DHLIST~").getPfsKeyGroups(),
        contains(DiffieHellmanGroup.GROUP14));

    // `dh-group no-pfs` is a documented value; it yields no PFS groups, which Batfish's phase 2
    // negotiation cannot satisfy, so the tunnel converts but is reported as unable to negotiate
    assertThat(
        c.getIpsecPhase2Policies().get("~IPSEC_PHASE2_POLICY_TUN-NOPFS~").getPfsKeyGroups(),
        empty());

    // a repeated encryption algorithm in one profile yields a single proposal
    assertThat(
        c.getIkePhase1Policies().get("GW-OBJ").getIkePhase1Proposals(),
        contains("~IKE_PHASE1_PROPOSAL_GW-OBJ_IKE-DUP_AES_256_CBC_GROUP14~"));

    // peer-address may name an address object, which resolves to that object's host address
    IpsecStaticPeerConfig objDef =
        (IpsecStaticPeerConfig) c.getIpsecPeerConfigs().get("TUN-OBJDEF");
    assertThat(objDef.getDestinationAddress(), equalTo(Ip.parse("192.0.2.20")));

    // the same profile configured on both IKE versions must yield exactly one proposal
    assertThat(
        c.getIkePhase1Policies().get("GW-SAMEPROF").getIkePhase1Proposals(),
        contains("~IKE_PHASE1_PROPOSAL_GW-SAMEPROF_IKE-PROF_AES_256_CBC_GROUP14~"));

    IpsecStaticPeerConfig basic = (IpsecStaticPeerConfig) c.getIpsecPeerConfigs().get("TUN-BASIC");
    assertThat(basic.getTunnelInterface(), equalTo("tunnel.1"));
    assertThat(basic.getLocalAddress(), equalTo(Ip.parse("10.0.0.1")));
    assertThat(basic.getDestinationAddress(), equalTo(Ip.parse("192.0.2.1")));
    assertThat(basic.getSourceInterface(), equalTo("ethernet1/1"));
    assertThat(basic.getIkePhase1Policy(), equalTo("GW-BASIC"));
    assertThat(basic.getIpsecPolicy(), equalTo("~IPSEC_PHASE2_POLICY_TUN-BASIC~"));

    // a floating-ip gateway still uses its interface address as the modeled source
    IpsecStaticPeerConfig ha = (IpsecStaticPeerConfig) c.getIpsecPeerConfigs().get("TUN-HA");
    assertThat(ha.getLocalAddress(), equalTo(Ip.parse("10.0.0.1")));

    // a tunnel with no ipsec-crypto-profile converts but can never negotiate
    IpsecStaticPeerConfig noProf =
        (IpsecStaticPeerConfig) c.getIpsecPeerConfigs().get("TUN-NOPROF");
    assertThat(noProf.getIpsecPolicy(), nullValue());

    // local-address may name a subinterface
    IpsecStaticPeerConfig subif = (IpsecStaticPeerConfig) c.getIpsecPeerConfigs().get("TUN-SUBIF");
    assertThat(subif.getLocalAddress(), equalTo(Ip.parse("10.0.100.1")));
    assertThat(subif.getSourceInterface(), equalTo("ethernet1/2.100"));
  }

  @Test
  void testIpsecTunnelAuthenticationType() {
    Configuration c = parseConfig("ipsec-tunnel");

    // PAN-OS never exports a plaintext key, so the ciphertext is carried as the hash;
    // negotiateIkePhase1Key treats a key with no value as nothing configured at all
    IkePhase1Key psk = c.getIkePhase1Policies().get("GW-BASIC").getIkePhase1Key();
    assertThat(psk.getKeyType(), equalTo(IkeKeyType.PRE_SHARED_KEY_ENCRYPTED));
    assertThat(psk.getKeyHash(), equalTo("-AQ==encrypted/blob+1="));
    assertThat(
        c.getIkePhase1Proposals()
            .get("~IKE_PHASE1_PROPOSAL_GW-BASIC_IKE-PROF_AES_256_CBC_GROUP14~")
            .getAuthenticationMethod(),
        equalTo(IkeAuthenticationMethod.PRE_SHARED_KEYS));

    IkePhase1Key cert = c.getIkePhase1Policies().get("GW-CERT").getIkePhase1Key();
    assertThat(cert.getKeyType(), equalTo(IkeKeyType.RSA_PUB_KEY));
    assertThat(cert.getKeyHash(), notNullValue());
    assertThat(
        c.getIkePhase1Proposals()
            .get("~IKE_PHASE1_PROPOSAL_GW-CERT_IKE-PROF_AES_256_CBC_GROUP14~")
            .getAuthenticationMethod(),
        equalTo(IkeAuthenticationMethod.RSA_SIGNATURES));
  }

  @Test
  void testIpsecTunnelTopology() {
    // The point of the feature: a peer opposite a PAN-OS device must actually form a tunnel edge.
    // This is what would have caught a phase 1 key with no value.
    Configuration pa = parseConfig("ipsec-tunnel");

    IkePhase1Key peerKey = new IkePhase1Key();
    peerKey.setKeyType(IkeKeyType.PRE_SHARED_KEY_UNENCRYPTED);
    peerKey.setKeyHash("plaintext");
    IkePhase1Policy peerIkePolicy = new IkePhase1Policy("peer-ike-policy");
    peerIkePolicy.setIkePhase1Key(peerKey);
    peerIkePolicy.setIkePhase1Proposals(ImmutableList.of("peer-ike-proposal"));

    Configuration peer =
        Configuration.builder()
            .setHostname("peer")
            .setConfigurationFormat(ConfigurationFormat.CISCO_IOS)
            .build();
    peer.setIkePhase1Proposals(
        ImmutableSortedMap.of(
            "peer-ike-proposal",
            pa.getIkePhase1Proposals()
                .get("~IKE_PHASE1_PROPOSAL_GW-BASIC_IKE-PROF_AES_256_CBC_GROUP14~")));
    peer.setIkePhase1Policies(ImmutableSortedMap.of("peer-ike-policy", peerIkePolicy));
    peer.setIpsecPhase2Proposals(
        ImmutableSortedMap.of(
            "peer-ipsec-proposal",
            pa.getIpsecPhase2Proposals().get("~IPSEC_PHASE2_PROPOSAL_TUN-BASIC_AES_256_CBC~")));
    // the peer's policy must reference the peer's own proposal name, not the PA's
    IpsecPhase2Policy peerIpsecPolicy = new IpsecPhase2Policy();
    peerIpsecPolicy.setProposals(ImmutableList.of("peer-ipsec-proposal"));
    peerIpsecPolicy.setPfsKeyGroups(
        pa.getIpsecPhase2Policies().get("~IPSEC_PHASE2_POLICY_TUN-BASIC~").getPfsKeyGroups());
    peer.setIpsecPhase2Policies(ImmutableSortedMap.of("peer-ipsec-policy", peerIpsecPolicy));
    peer.setIpsecPeerConfigs(
        ImmutableSortedMap.of(
            "peer-tunnel",
            IpsecStaticPeerConfig.builder()
                .setSourceInterface("peer-iface")
                .setTunnelInterface("peer-tunnel")
                .setLocalAddress(Ip.parse("192.0.2.1"))
                .setDestinationAddress(Ip.parse("10.0.0.1"))
                .setIkePhase1Policy("peer-ike-policy")
                .setIpsecPolicy("peer-ipsec-policy")
                .build()));

    Map<String, Configuration> configurations =
        ImmutableMap.of(pa.getHostname(), pa, peer.getHostname(), peer);
    IpsecTopology topology =
        IpsecUtil.retainCompatibleTunnelEdges(
            IpsecUtil.initIpsecTopology(configurations), configurations);

    assertThat(topology.getGraph().edges(), not(empty()));
  }

  @Test
  void testIpsecTunnelReferences() throws IOException {
    String hostname = "ipsec-tunnel";
    String filename = "configs/" + hostname;

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(ccae, hasDefinedStructure(filename, IKE_GATEWAY, "GW-BASIC"));
    assertThat(ccae, hasDefinedStructure(filename, IPSEC_TUNNEL, "TUN-BASIC"));
    assertThat(ccae, hasNumReferrers(filename, IKE_GATEWAY, "GW-SUBIF", 1));

    // crypto profiles must be defined, not just referenced, or every config reports them undefined
    assertThat(ccae, hasDefinedStructure(filename, IKE_CRYPTO_PROFILE, "IKE-PROF"));
    assertThat(ccae, hasDefinedStructure(filename, IPSEC_CRYPTO_PROFILE, "IPSEC-PROF"));

    assertThat(
        ccae, hasUndefinedReference(filename, IKE_GATEWAY, "GW-MISSING", IPSEC_TUNNEL_IKE_GATEWAY));

    // an address object named on peer-address must be reported when it does not exist
    assertThat(
        ccae,
        hasUndefinedReference(
            filename,
            PaloAltoStructureType.ADDRESS_OBJECT,
            "PEER-OBJ-UNDEFINED",
            PaloAltoStructureUsage.IKE_GATEWAY_PEER_ADDRESS));

    // an address object on local-address ip must be reported too
    assertThat(
        ccae,
        hasUndefinedReference(
            filename,
            PaloAltoStructureType.ADDRESS_OBJECT,
            "LOCAL-OBJ-UNDEFINED",
            PaloAltoStructureUsage.IKE_GATEWAY_LOCAL_ADDRESS_IP));

    // an address object used ONLY by an ike gateway must count as used, not orphaned
    assertThat(
        ccae,
        hasNumReferrers(
            filename,
            PaloAltoStructureType.ADDRESS_OBJECT,
            computeObjectName(DEFAULT_VSYS_NAME, "PEER-OBJ"),
            1));

    // PAN-OS ships these profiles predefined, so a config may reference one without defining it;
    // that must not be reported as undefined
    assertThat(
        ccae,
        not(
            hasUndefinedReference(
                filename,
                IKE_CRYPTO_PROFILE,
                "Suite-B-GCM-128",
                PaloAltoStructureUsage.IKE_GATEWAY_IKE_CRYPTO_PROFILE)));
    assertThat(
        ccae,
        not(
            hasUndefinedReference(
                filename,
                IPSEC_CRYPTO_PROFILE,
                "default",
                PaloAltoStructureUsage.IPSEC_TUNNEL_IPSEC_CRYPTO_PROFILE)));
  }

  @Test
  void testIpsecTunnelWarnings() throws IOException {
    String hostname = "ipsec-tunnel";

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    // conversion warnings are keyed by hostname, not by filename
    List<String> warnings =
        ccae.getWarnings().get(hostname).getRedFlagWarnings().stream()
            .map(Warning::getText)
            .collect(ImmutableList.toImmutableList());

    assertThat(warnings, hasItem(containsString("No ike-gateway configured for ipsec tunnel")));
    assertThat(warnings, hasItem(containsString("Cannot find ike-gateway GW-MISSING")));
    // valid config that Batfish cannot model must say so accurately
    assertThat(
        warnings, hasItem(containsString("ike-gateway GW-DYNAMIC uses a dynamic peer address")));
    assertThat(warnings, hasItem(containsString("ike-gateway GW-FQDN uses a FQDN peer address")));
    assertThat(
        warnings,
        hasItem(containsString("No ike-crypto-profile configured for ike-gateway GW-NOPROF")));
    // a profile exists, just not for the selected version
    assertThat(
        warnings,
        hasItem(
            containsString(
                "No ike-crypto-profile configured for ike-gateway GW-WRONGVER at protocol version"
                    + " ikev1")));
    assertThat(
        warnings,
        hasItem(containsString("ike-gateway GW-AMBIGUOUS configures both IKEv1 and IKEv2")));
    assertThat(
        warnings,
        hasItem(containsString("ike-gateway GW-FLOATING uses a floating-ip local address")));
    // floating-ip alongside an interface still means the modeled source address is wrong
    assertThat(
        warnings, hasItem(containsString("ike-gateway GW-HA uses a floating-ip local address")));
    assertThat(
        warnings,
        hasItem(containsString("No ipsec-crypto-profile configured for ipsec tunnel TUN-NOPROF")));
    // two distinct proposals can generate the same name; the last wins, but it must not be silent
    assertThat(
        warnings,
        hasItem(
            containsString(
                "Generated ike proposal name ~IKE_PHASE1_PROPOSAL_GW-COL_COL_AES_256_CBC_GROUP14~"
                    + " collides")));
    assertThat(
        warnings,
        hasItem(
            containsString(
                "ipsec-crypto-profile IPSEC-NOPFS for ipsec tunnel TUN-NOPFS disables perfect"
                    + " forward secrecy")));
    // an absent dh-group leaves nothing to negotiate, exactly as no-pfs does, so it must warn too
    assertThat(
        warnings,
        hasItem(
            containsString(
                "ipsec-crypto-profile IPSEC-AH for ipsec tunnel TUN-AH configures no dh-group")));
    // naming the same profile on both IKE versions leaves nothing to assume, so it must not warn
    assertThat(warnings, not(hasItem(containsString("ike-gateway GW-SAMEPROF"))));
  }

  @Test
  void testTags() {
    PaloAltoConfiguration c = parsePaloAltoConfig("tags");

    String tag1 = "vsys_tag";
    String tag2 = "vsys_tag with spaces";
    String sharedTag = "shared_tag";

    Vsys vsys = c.getVirtualSystems().get(DEFAULT_VSYS_NAME);
    Map<String, Tag> tags = vsys.getTags();

    Vsys sharedVsys = c.getShared();
    Map<String, Tag> sharedTags = sharedVsys.getTags();

    // Confirm vsys-specific tags are extracted correctly
    assertThat(tags.keySet(), contains(tag1, tag2));
    assertThat(tags.get(tag1).getComments(), equalTo("something"));
    assertThat(tags.get(tag2).getComments(), equalTo("comments with spaces"));

    // Confirm shared tags are extracted correctly
    assertThat(sharedTags.keySet(), contains(sharedTag));
    assertThat(sharedTags.get(sharedTag).getComments(), nullValue());
  }

  @Test
  void testAddressGroups() {
    PaloAltoConfiguration c = parsePaloAltoConfig("address-groups");

    Vsys vsys = c.getVirtualSystems().get(DEFAULT_VSYS_NAME);
    Map<String, AddressGroup> addressGroups = vsys.getAddressGroups();
    Map<String, AddressObject> addressObjects = vsys.getAddressObjects();

    // there are four address groups defined in the file, including empty ones
    assertThat(
        addressGroups.keySet(),
        equalTo(ImmutableSet.of("group0", "group1", "group2", "group w spaces")));

    assertThat(
        addressGroups.get("group w spaces").getMembers(),
        equalTo(ImmutableSet.of("addr w spaces")));

    // the ip space of the empty group is empty
    assertThat(addressGroups.get("group0").getMembers(), equalTo(ImmutableSet.of()));
    assertThat(
        addressGroups.get("group0").getIpSpace(addressObjects, addressGroups),
        equalTo(EmptyIpSpace.INSTANCE));

    // we parsed the description and tag, addr3 is undefined but should not have been discarded
    assertThat(addressGroups.get("group1").getDescription(), equalTo("group1-desc"));
    assertThat(addressGroups.get("group1").getTags(), contains("tag1"));
    assertThat(
        addressGroups.get("group1").getMembers(),
        equalTo(ImmutableSet.of("addr1", "addr2", "addr3")));
    assertThat(
        addressGroups.get("group1").getIpSpace(addressObjects, addressGroups),
        equalTo(
            AclIpSpace.union(
                addressObjects.get("addr2").getIpSpace(),
                addressObjects.get("addr1").getIpSpace())));

    // check that we parse multiple address objects and tags on the same line correctly
    assertThat(
        addressGroups.get("group2").getMembers(), equalTo(ImmutableSet.of("addr1", "addr2")));
    assertThat(
        addressGroups.get("group2").getTags(), containsInAnyOrder("tag2", "tag with spaces"));

    // check that ip spaces were inserted properly
    Configuration viConfig = c.toVendorIndependentConfigurations().get(0);
    assertThat(
        viConfig,
        hasIpSpace(
            "group0",
            equalTo(addressGroups.get("group0").getIpSpace(addressObjects, addressGroups))));
    assertThat(
        viConfig,
        hasIpSpace(
            "group1",
            equalTo(addressGroups.get("group1").getIpSpace(addressObjects, addressGroups))));
  }

  // TODO: https://github.com/batfish/batfish/issues/4921
  @Disabled
  @Test
  void testAddressGroupHybrid() {
    PaloAltoConfiguration c = parsePaloAltoConfig("address-group-hybrid");

    Vsys vsys = c.getVirtualSystems().get(DEFAULT_VSYS_NAME);
    Map<String, AddressGroup> addressGroups = vsys.getAddressGroups();
    Map<String, AddressObject> addressObjects = vsys.getAddressObjects();

    Vsys sharedVsys = c.getShared();
    Map<String, AddressObject> sharedAddressObjects = sharedVsys.getAddressObjects();

    assertThat(addressGroups.keySet(), equalTo(ImmutableSet.of("group")));

    // Confirm hybrid address-group contains both shared and vsys-specific addresses
    assertThat(
        addressGroups.get("group").getIpSpace(addressObjects, addressGroups),
        equalTo(
            AclIpSpace.union(
                addressObjects.get("addr").getIpSpace(),
                sharedAddressObjects.get("shared_addr").getIpSpace())));
  }

  @Test
  void testAddressGroupDynamic() {
    PaloAltoConfiguration c = parsePaloAltoConfig("address-group-dynamic");

    Vsys vsys = c.getVirtualSystems().get(DEFAULT_VSYS_NAME);
    Map<String, AddressObject> addressObjects = vsys.getAddressObjects();
    Map<String, AddressGroup> addressGroups = vsys.getAddressGroups();

    // Confirm filter was attached to the dynamic address-group
    assertThat(addressGroups.keySet(), contains("group"));
    AddressGroup ag = addressGroups.get("group");
    assertThat(ag.getType(), equalTo(AddressGroup.Type.DYNAMIC));
    assertThat(ag.getFilter(), equalTo("'tagA' and tag1"));

    // Confirm the filter resolves to the correct IpSpace, containing only the one matching address
    assertThat(
        ag.getIpSpace(addressObjects, addressGroups),
        equalTo(addressObjects.get("addr1").getIpSpace()));
  }

  @Test
  void testAddressGroupsNested() {
    PaloAltoConfiguration c = parsePaloAltoConfig("address-groups-nested");

    Vsys vsys = c.getVirtualSystems().get(DEFAULT_VSYS_NAME);
    Map<String, AddressGroup> addressGroups = vsys.getAddressGroups();

    assertThat(addressGroups.get("group1").getMembers(), equalTo(ImmutableSet.of("group0")));
    assertThat(addressGroups.get("group0").getMembers(), equalTo(ImmutableSet.of("group2")));
    assertThat(addressGroups.get("group2").getMembers(), equalTo(ImmutableSet.of("group0")));
  }

  @Test
  void testAddressGroupsReference() throws IOException {
    String hostname = "address-groups-nested";
    String filename = "configs/" + hostname;

    String group0 = computeObjectName(DEFAULT_VSYS_NAME, "group0");
    String group1 = computeObjectName(DEFAULT_VSYS_NAME, "group1");

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(ccae, hasNumReferrers(filename, PaloAltoStructureType.ADDRESS_GROUP, group0, 2));
    assertThat(ccae, hasNumReferrers(filename, PaloAltoStructureType.ADDRESS_GROUP, group1, 0));
  }

  @Test
  void testAddressObjectGroupInheritance() {
    String hostname = "address-object-group-inheritance";
    Configuration c = parseConfig(hostname);

    String if1name = "ethernet1/1";
    String if2name = "ethernet1/2";

    // rule1: literal 11.11.11.11 should not be allowed but 10.10.10.10 should be
    Flow rule1Permitted = createFlow("10.10.10.10", "33.33.33.33");
    Flow rule1Denied = createFlow("11.11.11.11", "33.33.33.33");

    assertThat(
        c,
        hasInterface(if1name, hasOutgoingOriginalFlowFilter(accepts(rule1Permitted, if2name, c))));
    assertThat(
        c, hasInterface(if1name, hasOutgoingOriginalFlowFilter(rejects(rule1Denied, if2name, c))));

    // rule2: literal 22.22.22.22 should not be allowed but 10.10.10.10 should be
    Flow rule2Permitted = createFlow("44.44.44.44", "10.10.10.10");
    Flow rule2Denied = createFlow("44.44.44.44", "22.22.22.22");

    assertThat(
        c,
        hasInterface(if1name, hasOutgoingOriginalFlowFilter(accepts(rule2Permitted, if2name, c))));
    assertThat(
        c, hasInterface(if1name, hasOutgoingOriginalFlowFilter(rejects(rule2Denied, if2name, c))));
  }

  @Test
  void testAddressObjectGroupNameConflict() {
    PaloAltoConfiguration c = parsePaloAltoConfig("address-object-group-name-conflict");

    Vsys vsys = c.getVirtualSystems().get(DEFAULT_VSYS_NAME);

    // the address object definition should win for addr1
    assertThat(vsys.getAddressObjects().keySet(), equalTo(ImmutableSet.of("addr1")));

    // the address group definition should win for group1
    assertThat(vsys.getAddressGroups().keySet(), equalTo(ImmutableSet.of("group1")));
  }

  @Test
  void testAddressObjectGroupReferenceInRule() throws IOException {
    String hostname = "address-object-group-inheritance";
    String filename = "configs/" + hostname;

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    String objectName = computeObjectName(DEFAULT_VSYS_NAME, "11.11.11.11");
    String groupName = computeObjectName(DEFAULT_VSYS_NAME, "22.22.22.22");

    assertThat(
        ccae, hasNumReferrers(filename, PaloAltoStructureType.ADDRESS_OBJECT, objectName, 2));
    assertThat(ccae, hasNumReferrers(filename, PaloAltoStructureType.ADDRESS_GROUP, groupName, 1));
  }

  @Test
  void testAddressObjects() {
    PaloAltoConfiguration c = parsePaloAltoConfig("address-objects");

    Vsys vsys = c.getVirtualSystems().get(DEFAULT_VSYS_NAME);
    Map<String, AddressObject> addressObjects = vsys.getAddressObjects();

    // check that we parse normal object names, names with spaces, and that look like IP addresses
    assertThat(
        vsys.getAddressObjects().keySet(),
        equalTo(
            ImmutableSet.of(
                "4.3.2.1",
                "addr0",
                "addr1",
                "addr2",
                "addr3",
                "addr4",
                "addr w spaces",
                "addrBadRange1",
                "addrBadRange2")));

    // check that we parse the name-only object right
    assertThat(addressObjects.get("addr0").getIpSpace(), equalTo(EmptyIpSpace.INSTANCE));

    // check that we parsed description, tag, and prefix right
    // note that PA allows non-canonical prefixes
    assertThat(
        addressObjects.get("addr1").getIpSpace(),
        equalTo(Prefix.strict("10.1.1.0/24").toIpSpace()));
    assertThat(addressObjects.get("addr1").getDescription(), equalTo("addr1-desc"));
    assertThat(addressObjects.get("addr1").getTags(), contains("tag1"));

    // check that we parse the IP address and tags right
    assertThat(addressObjects.get("addr2").getIpSpace(), equalTo(Ip.parse("10.1.1.2").toIpSpace()));
    assertThat(
        addressObjects.get("addr2").getTags(), containsInAnyOrder("tag2", "tag with spaces"));

    // check that we parse the IP range right
    assertThat(
        addressObjects.get("addr3").getIpSpace(),
        equalTo(IpRange.range(Ip.parse("1.1.1.1"), Ip.parse("1.1.1.2"))));

    // check that we create an empty range for bad ranges and warn the user
    assertThat(addressObjects.get("addrBadRange1").getIpSpace(), equalTo(EmptyIpSpace.INSTANCE));
    assertThat(addressObjects.get("addrBadRange2").getIpSpace(), equalTo(EmptyIpSpace.INSTANCE));
    assertThat(c.getWarnings().getParseWarnings(), hasItem(hasComment("Invalid IP address range")));

    // check that ip spaces were inserted properly
    Configuration viConfig = c.toVendorIndependentConfigurations().get(0);
    assertThat(viConfig, hasIpSpace("addr0", equalTo(addressObjects.get("addr0").getIpSpace())));
    assertThat(viConfig, hasIpSpace("addr1", equalTo(addressObjects.get("addr1").getIpSpace())));
    assertThat(viConfig, hasIpSpace("addr2", equalTo(addressObjects.get("addr2").getIpSpace())));
    assertThat(viConfig, hasIpSpace("addr3", equalTo(addressObjects.get("addr3").getIpSpace())));
  }

  @Test
  void testAddressObjectReference() throws IOException {
    String hostname1 = "address-objects";
    String filename1 = "configs/" + hostname1;
    String hostname2 = "address-groups";
    String filename2 = "configs/" + hostname2;
    String hostname3 = "interface";
    String filename3 = "configs/" + hostname3;

    String name_1 = computeObjectName(DEFAULT_VSYS_NAME, "addr1");
    String name_3 = computeObjectName(DEFAULT_VSYS_NAME, "addr3");
    String name_4 = computeObjectName(DEFAULT_VSYS_NAME, "addr4");
    String name_5 = computeObjectName(DEFAULT_VSYS_NAME, "addr w spaces");
    String name_ambiguous = computeObjectName(DEFAULT_VSYS_NAME, "4.3.2.1");

    // Confirm reference count is correct for used structures
    Batfish batfish1 = getBatfishForConfigurationNames(hostname1);
    ConvertConfigurationAnswerElement ccae1 =
        batfish1.loadConvertConfigurationAnswerElementOrReparse(batfish1.getSnapshot());
    // No reference to unused structure
    assertThat(ccae1, hasNumReferrers(filename1, PaloAltoStructureType.ADDRESS_OBJECT, name_1, 0));
    // Should identify what looks like a valid object reference
    // Even though it cannot be converted as an interface address, it's a range
    assertThat(ccae1, hasNumReferrers(filename1, PaloAltoStructureType.ADDRESS_OBJECT, name_3, 1));
    // One reference from l3 interface, one from loopback
    assertThat(ccae1, hasNumReferrers(filename1, PaloAltoStructureType.ADDRESS_OBJECT, name_4, 2));
    // Should record reference for address object name that looks like a concrete IP address
    assertThat(
        ccae1, hasNumReferrers(filename1, PaloAltoStructureType.ADDRESS_OBJECT, name_ambiguous, 1));
    // Confirm undefined reference is detected
    assertThat(
        ccae1,
        hasUndefinedReference(filename1, PaloAltoStructureType.ADDRESS_OBJECT, "addr_undef"));

    Batfish batfish2 = getBatfishForConfigurationNames(hostname2);
    ConvertConfigurationAnswerElement ccae2 =
        batfish2.loadConvertConfigurationAnswerElementOrReparse(batfish2.getSnapshot());
    // Confirm reference count is correct for used structure
    assertThat(ccae2, hasNumReferrers(filename2, PaloAltoStructureType.ADDRESS_OBJECT, name_1, 2));
    assertThat(ccae2, hasNumReferrers(filename2, PaloAltoStructureType.ADDRESS_OBJECT, name_5, 1));
    // Confirm undefined reference is detected
    assertThat(
        ccae2, hasUndefinedReference(filename2, PaloAltoStructureType.ADDRESS_LIKE, "addr3"));

    Batfish batfish3 = getBatfishForConfigurationNames(hostname3);
    ConvertConfigurationAnswerElement ccae3 =
        batfish3.loadConvertConfigurationAnswerElementOrReparse(batfish3.getSnapshot());
    // Referring to the wrong type of object should result in an undefined reference
    assertThat(
        ccae3, hasUndefinedReference(filename3, PaloAltoStructureType.ADDRESS_OBJECT, "GRP1"));
  }

  @Test
  void testApplications() {
    PaloAltoConfiguration c = parsePaloAltoConfig("applications");

    Vsys vsys = c.getVirtualSystems().get(DEFAULT_VSYS_NAME);
    Map<String, Application> applications = vsys.getApplications();

    // Should have three applications, including an empty one
    assertThat(applications.keySet(), equalTo(ImmutableSet.of("app1", "app2", "app w spaces")));

    // Check that descriptions are extracted
    assertThat(applications.get("app1").getDescription(), nullValue());
    assertThat(applications.get("app2").getDescription(), equalTo("this is a description"));
    assertThat(
        applications.get("app w spaces").getDescription(), equalTo("this is another description"));
  }

  @Test
  void testApplicationsIgnoredStatements() {
    PaloAltoConfiguration c = parsePaloAltoConfig("application-ignored");

    // Make sure the configured applications were discovered
    assertThat(
        c.getVirtualSystems().get(DEFAULT_VSYS_NAME).getApplications().keySet(), contains("APP1"));
    assertThat(c.getVirtualSystems().get("vsys2").getApplications().keySet(), contains("APP2"));

    // Should result in only one warning
    ParseWarning warning = Iterables.getOnlyElement(c.getWarnings().getParseWarnings());
    assertThat(warning.getComment(), containsStringIgnoringCase("application"));
  }

  @Test
  void testApplicationsReference() throws IOException {
    String hostname = "applications";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    String app1Name = computeObjectName(DEFAULT_VSYS_NAME, "app1");
    String app2Name = computeObjectName(DEFAULT_VSYS_NAME, "app2");

    // Confirm reference count is correct for defined structures
    assertThat(ccae, hasNumReferrers(filename, PaloAltoStructureType.APPLICATION, app1Name, 0));
    assertThat(ccae, hasNumReferrers(filename, PaloAltoStructureType.APPLICATION, app2Name, 1));

    // Confirm undefined application is detected
    assertThat(
        ccae,
        hasUndefinedReference(
            filename, APPLICATION_GROUP_OR_APPLICATION, "undefined", SECURITY_RULE_APPLICATION));
  }

  @Test
  void testBgpPolicesExtraction() {
    PaloAltoConfiguration c = parsePaloAltoConfig("bgp-policies");
    VirtualRouter vr = c.getVirtualRouters().get("vr1");
    assertThat(vr, notNullValue());
    BgpVr bgp = vr.getBgp();
    assertThat(bgp, notNullValue());

    assertThat(bgp.getExportPolicyRules(), hasKey("export1"));
    PolicyRule export1 = bgp.getExportPolicyRules().get("export1");
    assertThat(export1.getAction(), equalTo(Action.ALLOW));
    assertThat(export1.getUsedBy(), contains("pg1"));
    assertThat(export1.getUpdateOrigin(), equalTo(new PolicyRuleUpdateOrigin(IGP)));
    assertThat(export1.getMatchAddressPrefixSet(), not(nullValue()));
    assertThat(
        export1.getMatchAddressPrefixSet().getAddressPrefixes(),
        equalTo(ImmutableSet.of(new AddressPrefix(Prefix.ZERO, true))));
    assertThat(export1.getMatchFromPeerSet(), nullValue());

    assertThat(bgp.getImportPolicyRules(), hasKey("import1"));
    PolicyRule import1 = bgp.getImportPolicyRules().get("import1");
    assertThat(import1.getAction(), equalTo(Action.ALLOW));
    assertThat(import1.getUsedBy(), containsInAnyOrder("pg2", "pg4"));
    assertThat(import1.getUpdateOrigin(), equalTo(new PolicyRuleUpdateOrigin(OriginType.EGP)));
    assertThat(import1.getUpdateWeight(), equalTo(new PolicyRuleUpdateWeight(42)));
    assertThat(import1.getMatchAddressPrefixSet(), not(nullValue()));
    assertThat(
        import1.getMatchAddressPrefixSet().getAddressPrefixes(),
        equalTo(
            ImmutableSet.of(
                new AddressPrefix(Prefix.parse("12.12.1.1/32"), true),
                new AddressPrefix(Prefix.parse("1.21.3.0/24"), false),
                new AddressPrefix(Prefix.parse("1.1.1.1/32"), true))));
    assertThat(import1.getMatchFromPeerSet(), not(nullValue()));
    assertThat(
        import1.getMatchFromPeerSet().getFromPeers(),
        equalTo(ImmutableSet.of("evil_peer", "good_peer")));

    assertThat(bgp.getImportPolicyRules(), hasKey("import2"));
    PolicyRule import2 = bgp.getImportPolicyRules().get("import2");
    assertThat(import2.getAction(), equalTo(Action.DENY));
    assertThat(import2.getUsedBy(), contains("pg3"));
    assertThat(import2.getEnable(), equalTo(true));
    assertThat(import2.getMatchAddressPrefixSet(), not(nullValue()));
    assertThat(
        import2.getMatchAddressPrefixSet().getAddressPrefixes(),
        equalTo(ImmutableSet.of(new AddressPrefix(Prefix.parse("1.2.3.0/24"), false))));
  }

  @Test
  void testBgpPolicyRuleOrderExtraction() {
    PaloAltoConfiguration c = parsePaloAltoConfig("bgp-policy-rule-order");
    assertThat(c.getHostname(), equalTo("bgp-policy-rule-order"));
    VirtualRouter vr = c.getVirtualRouters().get("vr1");
    assertThat(vr, notNullValue());
    assertThat(vr.getInterfaceNames(), contains("ethernet1/3.5"));
    BgpVr bgp = vr.getBgp();
    assertThat(bgp, notNullValue());
    assertThat(bgp.getEnable(), equalTo(true));
    assertThat(bgp.getRouterId(), equalTo(Ip.parse("192.0.2.1")));
    assertThat(bgp.getLocalAs(), equalTo(65001L));

    // Rules are kept in configuration order, which differs from hash order for these names.
    assertThat(bgp.getExportPolicyRules().keySet(), contains("permit_rfc1918", "deny"));
    assertThat(bgp.getImportPolicyRules().keySet(), contains("permit_rfc1918", "deny"));
    for (Map<String, PolicyRule> rules :
        ImmutableList.of(bgp.getExportPolicyRules(), bgp.getImportPolicyRules())) {
      PolicyRule permit = rules.get("permit_rfc1918");
      assertThat(permit.getAction(), equalTo(Action.ALLOW));
      assertThat(permit.getEnable(), equalTo(true));
      assertThat(permit.getUsedBy(), contains("pg1"));
      assertThat(permit.getMatchAddressPrefixSet(), notNullValue());
      assertThat(
          permit.getMatchAddressPrefixSet().getAddressPrefixes(),
          contains(new AddressPrefix(Prefix.parse("10.0.0.0/8"), false)));

      PolicyRule deny = rules.get("deny");
      assertThat(deny.getAction(), equalTo(Action.DENY));
      assertThat(deny.getEnable(), equalTo(true));
      assertThat(deny.getUsedBy(), contains("pg1"));
      assertThat(deny.getMatchAddressPrefixSet(), nullValue());
    }

    assertThat(bgp.getPeerGroups().keySet(), contains("pg1"));
    BgpPeerGroup pg = bgp.getPeerGroups().get("pg1");
    assertThat(pg.getEnable(), equalTo(true));
    assertThat(pg.getPeers().keySet(), contains("peer1"));
    BgpPeer peer = pg.getPeers().get("peer1");
    assertThat(peer.getEnable(), equalTo(true));
    assertThat(peer.getLocalInterface(), equalTo("ethernet1/3.5"));
    assertThat(
        peer.getPeerAddress(),
        equalTo(new InterfaceAddress(InterfaceAddress.Type.IP_ADDRESS, "192.0.2.2")));
    assertThat(peer.getPeerAs(), equalTo(65002L));
  }

  @Test
  void testBgpPolicyRuleOrderConversion() {
    Configuration c = parseConfig("bgp-policy-rule-order");
    org.batfish.datamodel.Interface iface = c.getAllInterfaces().get("ethernet1/3.5");
    assertThat(iface.getVrfName(), equalTo("vr1"));
    assertThat(iface.getConcreteAddress(), equalTo(ConcreteInterfaceAddress.parse("192.0.2.1/24")));
    BgpActivePeerConfig peer =
        c.getVrfs().get("vr1").getBgpProcess().getActiveNeighbors().get(Ip.parse("192.0.2.2"));
    assertThat(peer, notNullValue());
    assertThat(peer.getGroup(), equalTo("pg1"));
    assertThat(peer.getLocalAs(), equalTo(65001L));
    assertThat(peer.getRemoteAsns(), equalTo(LongSpace.of(65002)));

    RoutingPolicy importPolicy = c.getRoutingPolicies().get("~BGP_PEER_IMPORT_POLICY:vr1:peer1~");
    RoutingPolicy exportPolicy = c.getRoutingPolicies().get("~BGP_PEER_EXPORT_POLICY:vr1:peer1~");
    assertThat(importPolicy, notNullValue());
    assertThat(exportPolicy, notNullValue());

    Bgpv4Route.Builder rb =
        Bgpv4Route.testBuilder()
            .setAsPath(AsPath.ofSingletonAsSets(65002L))
            .setOriginatorIp(Ip.parse("192.0.2.2"))
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHopIp(Ip.parse("192.0.2.2"));

    // permit_rfc1918 is evaluated before deny, so a route it matches is permitted.
    Bgpv4Route permitted = rb.setNetwork(Prefix.parse("10.1.0.0/16")).build();
    assertTrue(importPolicy.process(permitted, Bgpv4Route.testBuilder(), Direction.IN));
    assertTrue(exportPolicy.process(permitted, Bgpv4Route.testBuilder(), Direction.OUT));

    // Any other route falls through to deny.
    Bgpv4Route denied = rb.setNetwork(Prefix.parse("198.51.100.0/24")).build();
    assertFalse(importPolicy.process(denied, Bgpv4Route.testBuilder(), Direction.IN));
    assertFalse(exportPolicy.process(denied, Bgpv4Route.testBuilder(), Direction.OUT));
  }

  @Test
  void testBgpAsPathRemoveExtraction() {
    PaloAltoConfiguration c = parsePaloAltoConfig("bgp-as-path-remove");
    Map<String, PolicyRule> rules =
        c.getVirtualRouters().get("vr1").getBgp().getExportPolicyRules();

    PolicyRule remove = rules.get("remove_65001");
    assertThat(remove.getMatchAsPathRegex(), equalTo(new PolicyRuleMatchAsPathRegex("_65001_")));
    assertThat(remove.getUpdateAsPath(), equalTo(PolicyRuleUpdateAsPathRemove.instance()));

    PolicyRule others = rules.get("others");
    assertThat(others.getMatchAsPathRegex(), nullValue());
    assertThat(others.getUpdateAsPath(), nullValue());
  }

  @Test
  void testBgpAsPathRemoveConversion() throws IOException {
    IBatfish batfish = getBatfishForConfigurationNames("bgp-as-path-remove");
    NetworkSnapshot snapshot = batfish.getSnapshot();
    Configuration c = batfish.loadConfigurations(snapshot).get("bgp-as-path-remove");

    // pg1 has no enable line; pg3 is disabled
    assertThat(
        c.getVrfs().get("vr1").getBgpProcess().getActiveNeighbors().keySet(),
        containsInAnyOrder(Ip.parse("192.0.2.2"), Ip.parse("192.0.2.3")));

    Bgpv4Route.Builder rb =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("10.0.0.0/24"))
            .setOriginatorIp(Ip.parse("192.0.2.9"))
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHopIp(Ip.parse("192.0.2.9"));
    RoutingPolicy peer1 = c.getRoutingPolicies().get("~BGP_PEER_EXPORT_POLICY:vr1:peer1~");

    // only the AS named by the regex is removed
    Bgpv4Route route = rb.setAsPath(AsPath.ofSingletonAsSets(65222L, 65001L)).build();
    Bgpv4Route.Builder out =
        Bgpv4Route.testBuilder().setNetwork(route.getNetwork()).setAsPath(route.getAsPath());
    assertTrue(peer1.process(route, out, Direction.OUT));
    assertThat(out.build().getAsPath(), equalTo(AsPath.ofSingletonAsSets(65222L)));

    // "_" does not match inside a longer AS number
    route = rb.setAsPath(AsPath.ofSingletonAsSets(165001L)).build();
    out = Bgpv4Route.testBuilder().setNetwork(route.getNetwork()).setAsPath(route.getAsPath());
    assertTrue(peer1.process(route, out, Direction.OUT));
    assertThat(out.build().getAsPath(), equalTo(AsPath.ofSingletonAsSets(165001L)));

    // unsupported removal leaves the AS path alone
    RoutingPolicy peer2 = c.getRoutingPolicies().get("~BGP_PEER_EXPORT_POLICY:vr1:peer2~");
    route = rb.setAsPath(AsPath.ofSingletonAsSets(65001L)).build();
    out = Bgpv4Route.testBuilder().setNetwork(route.getNetwork()).setAsPath(route.getAsPath());
    assertTrue(peer2.process(route, out, Direction.OUT));
    assertThat(out.build().getAsPath(), equalTo(AsPath.ofSingletonAsSets(65001L)));

    assertThat(
        batfish
            .loadConvertConfigurationAnswerElementOrReparse(snapshot)
            .getWarnings()
            .get("bgp-as-path-remove")
            .getRedFlagWarnings(),
        allOf(
            hasItem(hasText(containsString("remove_any"))),
            hasItem(hasText(containsString("no_regex"))),
            hasItem(hasText(containsString("Unsupported as-path regex *65001")))));
  }

  @Test
  void testBgpRedistProfilesAndRulesExtraction() {
    PaloAltoConfiguration c = parsePaloAltoConfig("bgp-redist-profile");

    VirtualRouter vr = c.getVirtualRouters().get("vr1");
    assertThat(vr, notNullValue());

    RedistProfile redistProfile = vr.getRedistProfiles().get("rdp1");
    assertThat(redistProfile, not(nullValue()));
    assertThat(redistProfile.getAction(), equalTo(RedistProfile.Action.NO_REDIST));
    assertThat(redistProfile.getPriority(), equalTo(2));
    RedistProfileFilter redistProfileFilter = redistProfile.getFilter();
    assertThat(redistProfileFilter, not(nullValue()));
    assertThat(
        redistProfileFilter.getDestinationPrefixes(),
        equalTo(ImmutableSet.of(Prefix.parse("1.1.1.0/24"), Prefix.parse("2.2.2.0/24"))));
    assertThat(
        redistProfileFilter.getRoutingProtocols(),
        equalTo(
            ImmutableSet.of(
                RoutingProtocol.STATIC,
                RoutingProtocol.CONNECTED,
                RoutingProtocol.BGP,
                RoutingProtocol.OSPF,
                RoutingProtocol.RIP)));

    BgpVr bgp = vr.getBgp();
    assertThat(bgp, not(nullValue()));

    RedistRule namedRedistRule = bgp.getRedistRules().get(new RedistRuleRefNameOrPrefix("rdp1"));
    assertThat(namedRedistRule, not(nullValue()));
    assertThat(namedRedistRule.getEnable(), equalTo(Boolean.TRUE));
    assertThat(namedRedistRule.getOrigin(), equalTo(OriginType.INCOMPLETE));

    RedistRule prefixRedistRule =
        bgp.getRedistRules().get(new RedistRuleRefNameOrPrefix(Prefix.parse("1.1.1.0/24")));
    assertThat(prefixRedistRule, not(nullValue()));
    assertThat(prefixRedistRule.getEnable(), equalTo(Boolean.TRUE));
    assertThat(prefixRedistRule.getOrigin(), equalTo(OriginType.EGP));
    assertThat(
        prefixRedistRule.getAddressFamilyIdentifier(), equalTo(AddressFamilyIdentifier.IPV4));
    assertThat(prefixRedistRule.getRouteTableType(), equalTo(RouteTableType.UNICAST));

    RedistRule ipAddressRedistRule =
        bgp.getRedistRules().get(new RedistRuleRefNameOrPrefix(Prefix.parse("2.2.2.2/32")));
    assertThat(ipAddressRedistRule, not(nullValue()));
    assertThat(ipAddressRedistRule.getEnable(), equalTo(Boolean.FALSE));
    assertThat(ipAddressRedistRule.getOrigin(), equalTo(IGP));
    assertThat(
        ipAddressRedistRule.getAddressFamilyIdentifier(), equalTo(AddressFamilyIdentifier.IPV6));
    assertThat(ipAddressRedistRule.getRouteTableType(), equalTo(RouteTableType.MULTICAST));
  }

  @Test
  void testBgpExtraction() {
    PaloAltoConfiguration c = parseNestedConfig("bgp");
    VirtualRouter vr = c.getVirtualRouters().get("BGP");
    assertThat(vr, notNullValue());
    BgpVr bgp = vr.getBgp();
    assertThat(bgp, notNullValue());
    assertThat(bgp.getEnable(), equalTo(Boolean.TRUE));
    assertThat(bgp.getInstallRoute(), equalTo(Boolean.TRUE));
    assertThat(bgp.getLocalAs(), equalTo(65001L));
    assertThat(bgp.getRejectDefaultRoute(), equalTo(Boolean.FALSE));
    assertThat(bgp.getRouterId(), equalTo(Ip.parse("1.2.3.4")));
    assertThat(bgp.getRoutingOptions().getAggregateMed(), equalTo(Boolean.FALSE));
    assertThat(bgp.getRoutingOptions().getAlwaysCompareMed(), equalTo(Boolean.TRUE));
    assertThat(bgp.getRoutingOptions().getAsFormat(), equalTo(AsFormat.FOUR_BYTE_AS));
    assertThat(bgp.getRoutingOptions().getDefaultLocalPreference(), equalTo(103L));
    assertThat(bgp.getRoutingOptions().getDeterministicMedComparison(), equalTo(Boolean.FALSE));
    assertThat(bgp.getRoutingOptions().getGracefulRestartEnable(), equalTo(Boolean.FALSE));
    assertThat(bgp.getRoutingOptions().getReflectorClusterId(), equalTo(Ip.parse("1.2.3.5")));

    assertThat(bgp.getPeerGroups().keySet(), containsInAnyOrder("PG", "EBGP"));
    BgpPeerGroup pg = bgp.getPeerGroups().get("PG");
    assertThat(pg.getEnable(), equalTo(true));
    assertThat(pg.getTypeAndOptions(), instanceOf(IbgpPeerGroupType.class));

    BgpPeerGroup ebgp = bgp.getPeerGroups().get("EBGP");
    assertThat(ebgp.getEnable(), equalTo(true));
    assertThat(ebgp.getTypeAndOptions(), instanceOf(EbgpPeerGroupType.class));
    EbgpPeerGroupType ebgpOptions = (EbgpPeerGroupType) ebgp.getTypeAndOptions();
    assertThat(ebgpOptions.getExportNexthop(), equalTo(ExportNexthopMode.USE_SELF));
    assertThat(ebgpOptions.getImportNexthop(), equalTo(ImportNexthopMode.USE_PEER));
    assertThat(ebgpOptions.getRemovePrivateAs(), equalTo(false));

    assertThat(pg.getPeers().keySet(), contains("PEER"));
    BgpPeer peer = pg.getOrCreatePeerGroup("PEER");
    assertThat(peer.getEnable(), equalTo(true));
    assertThat(peer.getEnableSenderSideLoopDetection(), equalTo(false));
    assertThat(peer.getLocalInterface(), equalTo("ethernet1/1"));
    assertThat(
        peer.getLocalAddress(),
        equalTo(new InterfaceAddress(InterfaceAddress.Type.IP_PREFIX, "1.2.3.6/24")));
    assertThat(
        peer.getPeerAddress(),
        equalTo(new InterfaceAddress(InterfaceAddress.Type.IP_ADDRESS, "5.4.3.2")));
    assertThat(peer.getPeerAs(), equalTo(54321L));
    assertThat(peer.getReflectorClient(), equalTo(ReflectorClient.NON_CLIENT));

    BgpConnectionOptions co = peer.getConnectionOptions();
    assertTrue(co.getIncomingAllow());
    assertThat(co.getRemotePort(), equalTo(0));
    assertFalse(co.getOutgoingAllow());
    assertThat(co.getLocalPort(), equalTo(4321));
  }

  @Test
  void testBgpConversion() {
    Configuration c = parseConfig("bgp");
    assertThat(c, hasVrf("BGP", hasBgpProcess(any(BgpProcess.class))));
    BgpProcess proc = c.getVrfs().get("BGP").getBgpProcess();
    assertThat(proc, hasRouterId(Ip.parse("1.2.3.4")));
    assertThat(proc.getMedComparisonScope(), equalTo(MedComparisonScope.ALWAYS));
    assertThat(proc.getActiveNeighbors().keySet(), contains(Ip.parse("5.4.3.2")));
    BgpActivePeerConfig peer = proc.getActiveNeighbors().get(Ip.parse("5.4.3.2"));
    assertThat(peer.getDescription(), equalTo("PEER"));
    assertThat(peer.getGroup(), equalTo("PG"));
    assertThat(peer.getLocalIp(), equalTo(Ip.parse("1.2.3.6")));
    assertThat(peer.getLocalAs(), equalTo(65001L));
    assertThat(peer.getRemoteAsns(), equalTo(LongSpace.of(65001)));
    assertThat(
        peer.getIpv4UnicastAddressFamily().getAddressFamilyCapabilities().getAllowRemoteAsOut(),
        equalTo(ALWAYS));
    assertTrue(
        peer.getIpv4UnicastAddressFamily().getAddressFamilyCapabilities().getSendCommunity());
    assertTrue(
        peer.getIpv4UnicastAddressFamily()
            .getAddressFamilyCapabilities()
            .getSendExtendedCommunity());
    // BgpRoutingProcess requires an export policy be present
    String exportPolicyName = peer.getIpv4UnicastAddressFamily().getExportPolicy();
    assertThat(exportPolicyName, not(nullValue()));
    assertThat(c.getRoutingPolicies().get(exportPolicyName), not(nullValue()));
    // No multihop configured: peer should be single-hop
    assertFalse(peer.getEbgpMultihop());
  }

  @Test
  void testBgpConversionMedComparisonScopeDefault() {
    // Without routing-options med always-compare-med.
    Configuration c = parseConfig("bgp-export-import-policies");
    assertThat(
        c.getVrfs().get("vr1").getBgpProcess().getMedComparisonScope(),
        equalTo(MedComparisonScope.NEIGHBOR_AS));
  }

  @Test
  void testBgpExportImportPolicyConversion() {
    Configuration c = parseConfig("bgp-export-import-policies");

    // test process level common export policy
    String bgpCommonExportPolicyName = "~BGP_COMMON_EXPORT_POLICY:vr1~";
    RoutingPolicy bgpCommonExportPolicy = c.getRoutingPolicies().get(bgpCommonExportPolicyName);

    org.batfish.datamodel.StaticRoute.Builder srb =
        org.batfish.datamodel.StaticRoute.testBuilder()
            .setNetwork(Prefix.parse("1.1.1.0/24"))
            .setAdmin(5)
            .setMetric(10L);

    Bgpv4Route.Builder bgpBuilder = Bgpv4Route.testBuilder();
    boolean accepted = bgpCommonExportPolicy.process(srb.build(), bgpBuilder, Direction.OUT);
    assertTrue(accepted);
    assertThat(bgpBuilder.getOriginType(), equalTo(IGP));

    // rejected because of mismatching prefix
    assertFalse(
        bgpCommonExportPolicy.process(
            srb.setNetwork(Prefix.parse("4.4.4.0/24")).build(),
            Bgpv4Route.testBuilder(),
            Direction.OUT));

    // rejected because of mismatching protocol
    assertFalse(
        bgpCommonExportPolicy.process(
            ConnectedRoute.builder()
                .setNetwork(Prefix.parse("1.1.1.0/24"))
                .setNextHopInterface("iface1")
                .build(),
            Bgpv4Route.testBuilder(),
            Direction.OUT));

    // the common BGP export policy should export any BGP route
    assertTrue(
        bgpCommonExportPolicy.process(
            Bgpv4Route.testBuilder()
                .setAsPath(AsPath.ofSingletonAsSets(2L))
                .setOriginatorIp(Ip.ZERO)
                .setOriginType(OriginType.INCOMPLETE)
                .setProtocol(RoutingProtocol.BGP)
                .setNextHopIp(Ip.parse("23.23.23.32"))
                .setNetwork(Prefix.ZERO)
                .setTag(0L)
                .build(),
            Bgpv4Route.testBuilder(),
            Direction.OUT));

    // test the routing policy generated by for all export policy rules used by this peer
    String bgpExportPolicyRuleRoutingPolicyName = "~BGP_POLICY_RULE_EXPORT_POLICY:vr1:peer1~";
    RoutingPolicy routingPolicyForExportPolicy =
        c.getRoutingPolicies().get(bgpExportPolicyRuleRoutingPolicyName);

    srb =
        org.batfish.datamodel.StaticRoute.testBuilder()
            .setNetwork(Prefix.parse("1.1.1.0/24"))
            .setAdmin(5)
            .setMetric(10L);
    bgpBuilder = Bgpv4Route.testBuilder();
    accepted = routingPolicyForExportPolicy.process(srb.build(), bgpBuilder, Direction.OUT);
    assertTrue(accepted);
    assertThat(bgpBuilder.getMetric(), equalTo(2323L));
    assertThat(bgpBuilder.getOriginType(), equalTo(EGP));

    // only 1.1.1.0/24 allowed by the export policy rule
    assertFalse(
        routingPolicyForExportPolicy.process(
            srb.setNetwork(Prefix.parse("2.2.2.0/24")).build(),
            Bgpv4Route.testBuilder(),
            Direction.OUT));

    // testing the combined routing policy generated for the peer (conjunction of above two
    // policies)
    String bgpExportPoliciesPeer1 = "~BGP_PEER_EXPORT_POLICY:vr1:peer1~";
    RoutingPolicy routingPolicyForPeer1 = c.getRoutingPolicies().get(bgpExportPoliciesPeer1);

    srb =
        org.batfish.datamodel.StaticRoute.testBuilder()
            .setNetwork(Prefix.parse("1.1.1.0/24"))
            .setAdmin(5)
            .setMetric(10L);
    bgpBuilder = Bgpv4Route.testBuilder();
    accepted = routingPolicyForPeer1.process(srb.build(), bgpBuilder, Direction.OUT);
    assertTrue(accepted);
    assertThat(bgpBuilder.getMetric(), equalTo(2323L));
    // Peer export policy rule overrides the BGP common export policy rule
    assertThat(bgpBuilder.getOriginType(), equalTo(EGP));

    // only 1.1.1.0/24 allowed by the export policy rule
    assertFalse(
        routingPolicyForPeer1.process(
            srb.setNetwork(Prefix.parse("2.2.2.0/24")).build(),
            Bgpv4Route.testBuilder(),
            Direction.OUT));
    {
      // testing import policy generated for peer 1
      String importPolicyPeer1Name = "~BGP_PEER_IMPORT_POLICY:vr1:peer1~";
      RoutingPolicy importRoutingPolicyPeer1 = c.getRoutingPolicies().get(importPolicyPeer1Name);

      Builder bgpIncomingBuilder =
          Bgpv4Route.testBuilder().setNetwork(Prefix.parse("3.2.1.0/24")).setMetric(10L);

      bgpBuilder = Bgpv4Route.testBuilder();
      accepted =
          importRoutingPolicyPeer1.process(bgpIncomingBuilder.build(), bgpBuilder, Direction.IN);
      assertTrue(accepted);
      assertThat(bgpBuilder.getOriginType(), equalTo(INCOMPLETE));
      assertThat(bgpBuilder.getWeight(), equalTo(42));

      // rejected because of mismatching prefix
      assertFalse(
          importRoutingPolicyPeer1.process(
              bgpIncomingBuilder.setNetwork(Prefix.parse("1.1.1.0/24")).build(),
              Bgpv4Route.testBuilder(),
              Direction.IN));
    }
    {
      // testing export policy generated for peer 2, any BGP route is allowed
      String exportPolicyName = "~BGP_PEER_EXPORT_POLICY:vr1:peer2~";
      RoutingPolicy exportRoutingPolicy = c.getRoutingPolicies().get(exportPolicyName);

      assertTrue(
          exportRoutingPolicy.process(
              srb.setNetwork(Prefix.parse("1.1.1.0/24")).build(),
              Bgpv4Route.testBuilder(),
              Direction.OUT));
    }
  }

  @Test
  void testBgpPolicyRuleEnableExtraction() {
    PaloAltoConfiguration c = parsePaloAltoConfig("bgp-policy-rule-enable");

    BgpVr disabled = c.getVirtualRouters().get("vr_disabled").getBgp();
    assertThat(disabled.getExportPolicyRules().get("block_rfc1918").getEnable(), equalTo(false));
    assertThat(disabled.getImportPolicyRules().get("block_rfc1918").getEnable(), equalTo(false));

    BgpVr enabled = c.getVirtualRouters().get("vr_enabled").getBgp();
    assertThat(enabled.getExportPolicyRules().get("block_rfc1918").getEnable(), equalTo(true));
    assertThat(enabled.getImportPolicyRules().get("block_rfc1918").getEnable(), equalTo(true));

    BgpVr unset = c.getVirtualRouters().get("vr_default").getBgp();
    assertThat(unset.getExportPolicyRules().get("block_rfc1918").getEnable(), nullValue());
    assertThat(unset.getImportPolicyRules().get("block_rfc1918").getEnable(), nullValue());
  }

  @Test
  void testBgpRemovePrivateAsConversion() {
    Configuration c = parseConfig("bgp-remove-private-as");
    AsPath allPrivate = AsPath.ofSingletonAsSets(65201L, 4200000000L);
    AsPath mixed = AsPath.ofSingletonAsSets(65401L, 577L, 65537L);

    assertThat(exportedAsPath(c, "peer1", allPrivate), equalTo(AsPath.empty()));
    // A path with any public AS is left intact
    assertThat(exportedAsPath(c, "peer1", mixed), equalTo(mixed));
    // remove-private-as no
    assertThat(exportedAsPath(c, "peer2", allPrivate), equalTo(allPrivate));
    // iBGP
    assertThat(exportedAsPath(c, "peer3", allPrivate), equalTo(allPrivate));
  }

  /** Returns the AS path of a BGP route with {@code asPath} after {@code peer}'s export policy. */
  private static AsPath exportedAsPath(Configuration c, String peer, AsPath asPath) {
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setNetwork(Prefix.parse("10.0.0.0/24"))
            .setAsPath(asPath)
            .setOriginatorIp(Ip.parse("192.0.2.9"))
            .setOriginType(OriginType.IGP)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHopIp(Ip.parse("192.0.2.9"))
            .build();
    Bgpv4Route.Builder out =
        Bgpv4Route.testBuilder().setNetwork(route.getNetwork()).setAsPath(asPath);
    RoutingPolicy policy = c.getRoutingPolicies().get("~BGP_PEER_EXPORT_POLICY:vr1:" + peer + "~");
    assertTrue(policy.process(route, out, Direction.OUT));
    return out.build().getAsPath();
  }

  @Test
  void testBgpPolicyRuleEnableConversion() {
    Configuration c = parseConfig("bgp-policy-rule-enable");
    Bgpv4Route route =
        Bgpv4Route.testBuilder()
            .setAsPath(AsPath.ofSingletonAsSets(2345L))
            .setOriginatorIp(Ip.ZERO)
            .setOriginType(OriginType.INCOMPLETE)
            .setProtocol(RoutingProtocol.BGP)
            .setNextHopIp(Ip.parse("192.0.2.4"))
            .setNetwork(Prefix.parse("10.1.0.0/16"))
            .setTag(0L)
            .build();

    {
      // Disabled rules are skipped: peer1 behaves as if pg1 used no rules
      BgpActivePeerConfig peer =
          c.getVrfs()
              .get("vr_disabled")
              .getBgpProcess()
              .getActiveNeighbors()
              .get(Ip.parse("192.0.2.4"));
      assertThat(peer.getIpv4UnicastAddressFamily().getImportPolicy(), nullValue());
      assertThat(c.getRoutingPolicies(), not(hasKey("~BGP_PEER_IMPORT_POLICY:vr_disabled:peer1~")));
      RoutingPolicy export =
          c.getRoutingPolicies().get(peer.getIpv4UnicastAddressFamily().getExportPolicy());
      assertTrue(export.process(route, Bgpv4Route.testBuilder(), Direction.OUT));
    }
    {
      // Enabled rules deny 10.0.0.0/8 and longer in both directions
      BgpActivePeerConfig peer =
          c.getVrfs()
              .get("vr_enabled")
              .getBgpProcess()
              .getActiveNeighbors()
              .get(Ip.parse("198.51.100.4"));
      RoutingPolicy importPolicy =
          c.getRoutingPolicies().get(peer.getIpv4UnicastAddressFamily().getImportPolicy());
      assertFalse(importPolicy.process(route, Bgpv4Route.testBuilder(), Direction.IN));
      RoutingPolicy export =
          c.getRoutingPolicies().get(peer.getIpv4UnicastAddressFamily().getExportPolicy());
      assertFalse(export.process(route, Bgpv4Route.testBuilder(), Direction.OUT));
    }
    {
      // Rules with no enable line are applied
      BgpActivePeerConfig peer =
          c.getVrfs()
              .get("vr_default")
              .getBgpProcess()
              .getActiveNeighbors()
              .get(Ip.parse("203.0.113.4"));
      RoutingPolicy importPolicy =
          c.getRoutingPolicies().get(peer.getIpv4UnicastAddressFamily().getImportPolicy());
      assertFalse(importPolicy.process(route, Bgpv4Route.testBuilder(), Direction.IN));
      RoutingPolicy export =
          c.getRoutingPolicies().get(peer.getIpv4UnicastAddressFamily().getExportPolicy());
      assertFalse(export.process(route, Bgpv4Route.testBuilder(), Direction.OUT));
    }
  }

  @Test
  void testBgpRedistributeConversion() {
    Configuration c = parseConfig("bgp-redistribute");

    // test process level common export policy
    String bgpCommonExportPolicyName = "~BGP_COMMON_EXPORT_POLICY:vr1~";
    RoutingPolicy bgpCommonExportPolicy = c.getRoutingPolicies().get(bgpCommonExportPolicyName);

    {
      org.batfish.datamodel.StaticRoute.Builder srb =
          org.batfish.datamodel.StaticRoute.testBuilder()
              .setNetwork(Prefix.parse("1.1.1.0/24"))
              .setAdmin(5)
              .setMetric(10L);

      Bgpv4Route.Builder bgpBuilder = Bgpv4Route.testBuilder();
      boolean accepted = bgpCommonExportPolicy.process(srb.build(), bgpBuilder, Direction.OUT);
      assertTrue(accepted);
    }

    {
      ConnectedRoute connectedRoute =
          ConnectedRoute.builder()
              .setNetwork(Prefix.parse("1.1.1.0/24"))
              .setNextHopInterface("iface")
              .build();
      Bgpv4Route.Builder bgpBuilder = Bgpv4Route.testBuilder();
      boolean accepted = bgpCommonExportPolicy.process(connectedRoute, bgpBuilder, Direction.OUT);
      assertTrue(accepted);
    }
  }

  @Test
  void testBgpRedistributePrefixConversion() {
    Configuration c = parseConfig("bgp-redistribute-prefix");
    RoutingPolicy policy = c.getRoutingPolicies().get("~BGP_COMMON_EXPORT_POLICY:vr1~");

    // Exact prefix match on a non-BGP route, with the configured origin
    {
      Bgpv4Route.Builder bgpBuilder =
          Bgpv4Route.testBuilder().setNetwork(Prefix.parse("1.1.1.0/24"));
      org.batfish.datamodel.StaticRoute route =
          org.batfish.datamodel.StaticRoute.testBuilder()
              .setNetwork(Prefix.parse("1.1.1.0/24"))
              .setAdmin(5)
              .build();
      assertTrue(policy.process(route, bgpBuilder, Direction.OUT));
      assertThat(bgpBuilder.build().getOriginType(), equalTo(OriginType.INCOMPLETE));
    }
    {
      ConnectedRoute route =
          ConnectedRoute.builder()
              .setNetwork(Prefix.parse("1.1.1.0/24"))
              .setNextHopInterface("iface")
              .build();
      assertTrue(policy.process(route, Bgpv4Route.testBuilder(), Direction.OUT));
    }
    // More and less specific routes do not match
    for (String prefix : ImmutableList.of("1.1.1.0/25", "1.1.0.0/16", "5.5.5.0/24")) {
      org.batfish.datamodel.StaticRoute route =
          org.batfish.datamodel.StaticRoute.testBuilder()
              .setNetwork(Prefix.parse(prefix))
              .setAdmin(5)
              .build();
      assertFalse(policy.process(route, Bgpv4Route.testBuilder(), Direction.OUT));
    }
    // An IP address is a /32
    {
      org.batfish.datamodel.StaticRoute route =
          org.batfish.datamodel.StaticRoute.testBuilder()
              .setNetwork(Prefix.parse("2.2.2.2/32"))
              .setAdmin(5)
              .build();
      assertTrue(policy.process(route, Bgpv4Route.testBuilder(), Direction.OUT));
    }
    // Disabled and IPv6 rules do not redistribute
    for (String prefix : ImmutableList.of("3.3.3.0/24", "4.4.4.0/24")) {
      org.batfish.datamodel.StaticRoute route =
          org.batfish.datamodel.StaticRoute.testBuilder()
              .setNetwork(Prefix.parse(prefix))
              .setAdmin(5)
              .build();
      assertFalse(policy.process(route, Bgpv4Route.testBuilder(), Direction.OUT));
    }
  }

  @Test
  void testOspfExtraction() {
    PaloAltoConfiguration c = parsePaloAltoConfig("ospf");
    VirtualRouter vr = c.getVirtualRouters().get("vr1");
    assertThat(vr, notNullValue());
    OspfVr ospf = vr.getOspf();

    assertThat(ospf, notNullValue());
    assertThat(ospf.getRouterId(), equalTo(Ip.parse("0.0.0.0")));
    assertTrue(ospf.isEnable());
    assertFalse(ospf.isRejectDefaultRoute());

    Ip areaId = Ip.parse("0.0.0.1");
    assertThat(ospf.getAreas(), hasKey(areaId));
    OspfArea ospfArea = ospf.getAreas().get(areaId);
    assertThat(ospfArea.getAreaId(), equalTo(areaId));
    assertThat(ospfArea.getTypeSettings(), not(nullValue()));
    assertThat(ospfArea.getTypeSettings(), instanceOf(OspfAreaStub.class));
    OspfAreaStub stubArea = (OspfAreaStub) ospfArea.getTypeSettings();
    assertThat(stubArea.getDefaultRouteMetric(), equalTo(12));
    assertThat(stubArea.getAcceptSummary(), equalTo(Boolean.TRUE));
    assertTrue(stubArea.isDefaultRouteDisable());

    areaId = Ip.parse("0.0.0.2");
    assertThat(ospf.getAreas(), hasKey(areaId));
    ospfArea = ospf.getAreas().get(areaId);
    assertThat(ospfArea.getAreaId(), equalTo(areaId));
    assertThat(ospfArea.getTypeSettings(), not(nullValue()));
    assertThat(ospfArea.getTypeSettings(), instanceOf(OspfAreaNormal.class));

    areaId = Ip.parse("0.0.0.3");
    assertThat(ospf.getAreas(), hasKey(areaId));
    ospfArea = ospf.getAreas().get(areaId);
    assertThat(ospfArea.getAreaId(), equalTo(areaId));
    assertThat(ospfArea.getTypeSettings(), not(nullValue()));
    assertThat(ospfArea.getTypeSettings(), instanceOf(OspfAreaNssa.class));
    OspfAreaNssa nssaArea = (OspfAreaNssa) ospfArea.getTypeSettings();
    assertThat(nssaArea.getDefaultRouteMetric(), equalTo(13));
    assertThat(nssaArea.getAcceptSummary(), equalTo(Boolean.FALSE));
    assertThat(nssaArea.getDefaultRouteType(), equalTo(DefaultRouteType.EXT_2));
    assertFalse(nssaArea.isDefaultRouteDisable());

    String ifaceName = "ethernet1/3.5";
    assertThat(ospfArea.getInterfaces(), hasKey(ifaceName));
    OspfInterface ospfIface = ospfArea.getInterfaces().get(ifaceName);
    assertThat(ospfIface.getEnable(), equalTo(Boolean.FALSE));
    assertThat(ospfIface.getPassive(), equalTo(Boolean.FALSE));
    assertThat(ospfIface.getMetric(), nullValue());
    assertThat(ospfIface.getPriority(), equalTo(1));
    assertThat(ospfIface.getHelloInterval(), equalTo(10));
    assertThat(ospfIface.getDeadCounts(), equalTo(4));
    assertThat(ospfIface.getRetransmitInterval(), equalTo(5));
    assertThat(ospfIface.getTransitDelay(), equalTo(1));
    assertThat(ospfIface.getLinkType(), equalTo(LinkType.BROADCAST));
  }

  @Test
  void testOspfConversion() {
    String processId = "~OSPF_PROCESS_0.0.0.0";
    String ifaceName34 = "ethernet1/3.4";
    String ifaceName35 = "ethernet1/3.5";

    Configuration c = parseConfig("ospf");

    // process
    assertThat(c.getVrfs(), hasKey("vr1"));
    assertThat(c.getVrfs().get("vr1").getOspfProcesses(), hasKey(processId));

    OspfProcess ospfProcess = c.getVrfs().get("vr1").getOspfProcesses().get(processId);

    assertThat(ospfProcess, OspfProcessMatchers.hasRouterId(equalTo(Ip.parse("0.0.0.0."))));

    // areas
    assertThat(
        ospfProcess,
        hasArea(
            1L,
            allOf(
                hasStub(hasSuppressType3(false)),
                OspfAreaMatchers.hasInterfaces(equalTo(ImmutableSortedSet.of(ifaceName34))))));
    assertThat(ospfProcess, hasArea(2L, allOf(hasStubType(equalTo(StubType.NONE)))));
    assertThat(
        ospfProcess,
        hasArea(
            3L,
            allOf(
                hasNssa(
                    allOf(
                        hasDefaultOriginateType(OspfDefaultOriginateType.EXTERNAL_TYPE2),
                        NssaSettingsMatchers.hasSuppressType3(true))),
                OspfAreaMatchers.hasInterfaces(equalTo(ImmutableSortedSet.of(ifaceName35))))));

    // interface
    assertThat(
        c.getAllInterfaces().get(ifaceName34).getOspfSettings(),
        equalTo(
            OspfInterfaceSettings.builder()
                .setAreaName(1L)
                .setCost(5001)
                .setDeadInterval(8 * 15)
                .setEnabled(true)
                .setHelloInterval(15)
                .setNetworkType(OspfNetworkType.POINT_TO_POINT)
                .setPassive(true)
                .setProcess(processId)
                .build()));
    assertThat(
        c.getAllInterfaces().get(ifaceName35).getOspfSettings(),
        equalTo(
            OspfInterfaceSettings.builder()
                .setAreaName(3L)
                .setCost(10)
                .setDeadInterval(4 * 10)
                .setEnabled(false)
                .setHelloInterval(10)
                .setNetworkType(OspfNetworkType.BROADCAST)
                .setPassive(false)
                .setProcess(processId)
                .build()));
  }

  @Test
  void testApplicationsBuiltinReference() throws IOException {
    String hostname = "applications-builtin";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    String app1Name = computeObjectName(DEFAULT_VSYS_NAME, "ssh");

    // Confirm reference count is correct for defined structure that overwrites builtin
    assertThat(ccae, hasNumReferrers(filename, PaloAltoStructureType.APPLICATION, app1Name, 1));

    // Confirm using builtin does not produce undefined reference
    assertThat(
        ccae,
        not(
            hasUndefinedReference(
                filename, APPLICATION_GROUP_OR_APPLICATION, "ssl", SECURITY_RULE_APPLICATION)));
  }

  @Test
  void testDnsServerInvalid() {
    assertThrows(
        BatfishException.class,
        () ->
            // This should throw a BatfishException due to a malformed IP address
            parseConfig("dns-server-invalid"));
  }

  @Test
  void testDnsServers() {
    Configuration c = parseConfig("dns-server");

    // Confirm both dns servers show up
    assertThat(c.getDnsServers(), containsInAnyOrder("1.9.10.99", "100.199.200.255"));
  }

  @Test
  void testDomainConversion() {
    Configuration c = parseConfig("domain");
    assertThat(c.getDomainName(), equalTo("domainname.com.au"));
  }

  @Test
  void testDomainExtraction() {
    PaloAltoConfiguration c = parsePaloAltoConfig("domain");
    assertThat(c.getDomain(), equalTo("domainname.com.au"));
  }

  @Test
  void testExternalList() throws IOException {
    String hostname = "external-list";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(
        ccae,
        hasNumReferrers(
            filename, EXTERNAL_LIST, computeObjectName(PANORAMA_VSYS_NAME, "MY_LIST"), 1));
  }

  @Test
  void testFilesystemConfigFormat() {
    String hostname = "config-filesystem-format";
    Configuration c = parseConfig(hostname);

    // Confirm alternate config format is parsed and extracted properly
    // Confirm config devices set-line extraction works
    assertThat(c, hasHostname(equalTo(hostname)));
    // Confirm general config set-line extraction works
    assertThat(c.getLoggingServers(), contains("2.2.2.2"));
  }

  /** See: https://github.com/batfish/batfish/issues/8876 */
  @Test
  void testGh8876() throws IOException {
    parseConfig("gh-8876");
    // Don't crash
  }

  @Test
  void testGlobalProtectAppCryptoProfiles() {
    PaloAltoConfiguration c = parsePaloAltoConfig("global-protect-app-crypto-profiles");

    assertThat(
        c.getCryptoProfiles(),
        containsInAnyOrder(
            new CryptoProfile(
                "default",
                Type.GLOBAL_PROTECT_APP,
                IpsecAuthenticationAlgorithm.HMAC_SHA1_96,
                null,
                ImmutableList.of(EncryptionAlgorithm.AES_128_CBC),
                null,
                null)));
  }

  @Test
  void testHostname() throws IOException {
    String filename = "basic-parsing";
    String hostname = "my-hostname";

    // Confirm hostname extraction works
    assertThat(parseTextConfigs(filename).keySet(), contains(hostname));
  }

  @Test
  void testIgnoredLines() {
    // will fail if some lines don't parse
    parseConfig("ignored-lines");
  }

  @Test
  void testIkeCryptoProfiles() {
    PaloAltoConfiguration c = parsePaloAltoConfig("ike-crypto-profiles");

    assertThat(
        c.getCryptoProfiles(),
        containsInAnyOrder(
            new CryptoProfile(
                "default",
                Type.IKE,
                null,
                DiffieHellmanGroup.GROUP2,
                ImmutableList.of(EncryptionAlgorithm.AES_128_CBC, EncryptionAlgorithm.THREEDES_CBC),
                IkeHashingAlgorithm.SHA1,
                123 * 3600),
            new CryptoProfile(
                "profile1",
                Type.IKE,
                null,
                DiffieHellmanGroup.GROUP19,
                ImmutableList.of(EncryptionAlgorithm.AES_256_CBC),
                IkeHashingAlgorithm.SHA_384,
                8)));
  }

  @Test
  void testIpsecCryptoProfiles() {
    PaloAltoConfiguration c = parsePaloAltoConfig("ipsec-crypto-profiles");

    // both profiles configure `esp`, so both record the protocol explicitly
    CryptoProfile defaultProfile =
        new CryptoProfile(
            "default",
            Type.IPSEC,
            IpsecAuthenticationAlgorithm.HMAC_SHA1_96,
            DiffieHellmanGroup.GROUP2,
            ImmutableList.of(EncryptionAlgorithm.AES_128_CBC, EncryptionAlgorithm.DES_CBC),
            null,
            60);
    defaultProfile.setProtocol(IpsecProtocol.ESP);
    CryptoProfile profile1 =
        new CryptoProfile(
            "profile1",
            Type.IPSEC,
            null,
            DiffieHellmanGroup.GROUP14,
            ImmutableList.of(EncryptionAlgorithm.AES_128_GCM),
            null,
            24 * 3600);
    profile1.setProtocol(IpsecProtocol.ESP);

    assertThat(c.getCryptoProfiles(), containsInAnyOrder(defaultProfile, profile1));
  }

  @Test
  void testInterfaceExtractionWarning() throws IOException {
    String hostname = "interface";
    String hostnameBadLoopback = "interface-bad-loopback-addr";

    Batfish batfish = getBatfishForConfigurationNames(hostname, hostnameBadLoopback);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(ccae.getWarnings().keySet(), hasItem(equalTo(hostname)));
    assertThat(ccae.getWarnings().keySet(), hasItem(equalTo(hostnameBadLoopback)));
    Warnings warn = ccae.getWarnings().get(hostname);
    Warnings warnBadLoopback = ccae.getWarnings().get(hostnameBadLoopback);

    // Should see two warnings:
    // 1. About extant object, but address range can't be used for interface address
    // 2. Interface not being associated w/ virtual-router, therefore being shutdown
    assertThat(
        warn.getRedFlagWarnings().stream().map(Warning::getText).collect(Collectors.toSet()),
        containsInAnyOrder(
            String.format(
                "Interface %s is not in a virtual-router, placing in %s and shutting it down.",
                "ethernet1/3.11", NULL_VRF_NAME),
            String.format(
                "Could not convert %s AddressObject '%s' to ConcreteInterfaceAddress.",
                AddressObject.Type.IP_RANGE, "ADDR3")));

    // Should see a warning about the loopback having a non /32 address
    assertThat(
        warnBadLoopback.getRedFlagWarnings().stream()
            .map(Warning::getText)
            .collect(Collectors.toSet()),
        contains("Loopback ip address must be /32 or without mask, not 10.10.10.10/24"));
  }

  @Test
  void testInterfaceExtraction() {
    PaloAltoConfiguration c = parsePaloAltoConfig("interface");
    Interface e1_1 = c.getInterfaces().get("ethernet1/1");
    Interface e1_4 = c.getInterfaces().get("ethernet1/4");
    Interface e1_5 = c.getInterfaces().get("ethernet1/5");
    Interface e1_7 = c.getInterfaces().get("ethernet1/7");

    assertThat(e1_1, notNullValue());
    InterfaceAddress e1_1_addr = e1_1.getAddress();
    assertThat(e1_1_addr, notNullValue());
    assertThat(e1_1_addr.getType(), equalTo(InterfaceAddress.Type.IP_PREFIX));
    assertThat(e1_1_addr.getValue(), equalTo("1.1.1.1/24"));

    assertThat(e1_4, notNullValue());
    assertThat(e1_4.getHa(), equalTo(true));

    assertThat(e1_5, notNullValue());
    InterfaceAddress e1_5_addr = e1_5.getAddress();
    assertThat(e1_5_addr, notNullValue());
    assertThat(e1_5_addr.getType(), equalTo(InterfaceAddress.Type.REFERENCE));
    assertThat(e1_5_addr.getValue(), equalTo("ADDR2"));

    assertThat(e1_7, notNullValue());
    InterfaceAddress e1_7_addr = e1_7.getAddress();
    assertThat(e1_7_addr, notNullValue());
    // Object reference that looks like an IP address
    assertThat(e1_7_addr.getType(), equalTo(InterfaceAddress.Type.IP_ADDRESS));
    assertThat(e1_7_addr.getValue(), equalTo("10.100.100.100"));
  }

  @Test
  void testInterfaceConversion() {
    String hostname = "interface";
    String hostnameLoopbackRef = "interface-loopback-ref";
    String hostnameLoopbackRefInvalid = "interface-loopback-ref-invalid";
    String hostnameLoopbackRefInvalidRange = "interface-loopback-ref-invalid-range";
    String eth1_1 = "ethernet1/1";
    String eth1_2 = "ethernet1/2";
    String eth1_3 = "ethernet1/3";
    String eth1_3_11 = "ethernet1/3.11";
    String eth1_4 = "ethernet1/4";
    String eth1_5 = "ethernet1/5";
    String eth1_6 = "ethernet1/6";
    String eth1_7 = "ethernet1/7";
    String eth1_8 = "ethernet1/8";
    String eth1_21 = "ethernet1/21";
    String loopback = "loopback";
    String loopback_123 = "loopback.123";
    Configuration c = parseConfig(hostname);
    Configuration cLoopbackRef = parseConfig(hostnameLoopbackRef);
    Configuration cLoopbackRefInvalid = parseConfig(hostnameLoopbackRefInvalid);
    Configuration cLoopbackRefInvalidRange = parseConfig(hostnameLoopbackRefInvalidRange);

    assertThat(
        c.getAllInterfaces().keySet(),
        containsInAnyOrder(
            eth1_1,
            eth1_2,
            eth1_3,
            eth1_3_11,
            eth1_4,
            eth1_5,
            eth1_6,
            eth1_7,
            eth1_8,
            eth1_21,
            loopback,
            loopback_123));
    assertThat(cLoopbackRef.getAllInterfaces().keySet(), contains(loopback));
    assertThat(cLoopbackRefInvalid.getAllInterfaces().keySet(), contains(loopback));
    assertThat(cLoopbackRefInvalidRange.getAllInterfaces().keySet(), contains(loopback));

    // Confirm interface MTU is extracted
    assertThat(c, hasInterface(eth1_1, hasMtu(9001)));

    // Confirm addresses are extracted, even when specified as address-object reference
    assertThat(
        c,
        hasInterface(
            eth1_1, hasAllAddresses(contains(ConcreteInterfaceAddress.parse("1.1.1.1/24")))));
    // From address object reference
    assertThat(
        c,
        hasInterface(
            eth1_5, hasAllAddresses(contains(ConcreteInterfaceAddress.parse("10.10.12.10/24")))));
    // Bad address object reference
    assertThat(c, hasInterface(eth1_6, hasAllAddresses(emptyIterable())));
    // From ambiguous address object reference (object name looks like an IP address)
    assertThat(
        c,
        hasInterface(
            eth1_7,
            allOf(
                hasAddressMetadata(anEmptyMap()),
                hasAllAddresses(contains(ConcreteInterfaceAddress.parse("10.10.11.10/32"))))));
    // Address-group object reference is not allowed
    assertThat(c, hasInterface(eth1_8, hasAllAddresses(emptyIterable())));
    assertThat(
        c,
        hasInterface(
            loopback,
            allOf(
                hasAddress("7.7.7.7/32"),
                hasAddressMetadata(
                    hasEntry(
                        ConcreteInterfaceAddress.parse("7.7.7.7/32"),
                        ConnectedRouteMetadata.builder()
                            .setGenerateConnectedRoute(false)
                            .setGenerateLocalRoute(true)
                            .build())),
                hasAllAddresses(
                    contains(
                        ConcreteInterfaceAddress.parse("7.7.7.7/32"),
                        ConcreteInterfaceAddress.parse("7.7.7.8/32"))),
                hasBandwidth(nullValue()),
                hasSpeed(nullValue()))));

    // Confirm loopback addresses are extracted, even when specified as address-object reference
    assertThat(
        cLoopbackRef,
        hasInterface(
            loopback,
            allOf(
                hasAllAddresses(contains(ConcreteInterfaceAddress.parse("10.10.10.10/32"))),
                hasAddressMetadata(
                    hasEntry(
                        ConcreteInterfaceAddress.parse("10.10.10.10/32"),
                        ConnectedRouteMetadata.builder()
                            .setGenerateConnectedRoute(false)
                            .setGenerateLocalRoute(true)
                            .build())))));
    assertThat(
        c,
        hasInterface(
            loopback_123,
            allOf(
                hasAllAddresses(contains(ConcreteInterfaceAddress.parse("1.2.3.4/32"))),
                hasAddressMetadata(
                    hasEntry(
                        ConcreteInterfaceAddress.parse("1.2.3.4/32"),
                        ConnectedRouteMetadata.builder()
                            .setGenerateConnectedRoute(false)
                            .setGenerateLocalRoute(true)
                            .build())))));
    // Bad address object references
    assertThat(cLoopbackRefInvalid, hasInterface(loopback, hasAllAddresses(emptyIterable())));
    assertThat(cLoopbackRefInvalidRange, hasInterface(loopback, hasAllAddresses(emptyIterable())));

    // Confirm comments are extracted
    assertThat(c, hasInterface(eth1_1, hasDescription("description")));
    assertThat(c, hasInterface(eth1_2, hasDescription("interface's long description")));
    assertThat(c, hasInterface(eth1_3, hasDescription("single quoted description")));
    assertThat(c, hasInterface(eth1_3_11, hasDescription("unit description")));
    assertThat(c, hasInterface(eth1_4, hasDescription(nullValue())));

    // Confirm link speed
    assertThat(c.getAllInterfaces().get(eth1_1), allOf(hasBandwidth(1e9), hasSpeed(1e9)));
    assertThat(c.getAllInterfaces().get(eth1_2), allOf(hasBandwidth(1e9), hasSpeed(1e9)));
    assertThat(c.getAllInterfaces().get(eth1_3), allOf(hasBandwidth(1e9), hasSpeed(1e9)));
    assertThat(
        c.getAllInterfaces().get(eth1_3_11), allOf(hasBandwidth(1e9), hasSpeed(nullValue())));
    assertThat(c.getAllInterfaces().get(eth1_21), allOf(hasBandwidth(1e10), hasSpeed(1e10)));

    // Confirm link status is extracted
    assertThat(c, hasInterface(eth1_1, isActive()));
    // palo alto does not turn off admin down interfaces
    assertThat(c, hasInterface(eth1_2, allOf(not(isActive()), isLineUp(true))));
    assertThat(c, hasInterface(eth1_3, isActive()));
    // non-physical interface has no line up static
    assertThat(c, hasInterface(eth1_3_11, allOf(not(isActive()), isLineUp(nullValue()))));

    // Confirm tag extraction for units
    assertThat(c, hasInterface(eth1_3_11, hasEncapsulationVlan(11)));

    // Confirm types
    assertThat(c, hasInterface(eth1_1, hasInterfaceType(InterfaceType.PHYSICAL)));
    assertThat(c, hasInterface(eth1_2, hasInterfaceType(InterfaceType.PHYSICAL)));
    assertThat(c, hasInterface(eth1_3, hasInterfaceType(InterfaceType.PHYSICAL)));
    assertThat(c, hasInterface(eth1_3_11, hasInterfaceType(InterfaceType.LOGICAL)));
    assertThat(c, hasInterface(eth1_21, hasInterfaceType(InterfaceType.PHYSICAL)));
  }

  @Test
  void testInterfaceUnits() {
    String hostname = "interface-units";
    String interfaceNameUnit1 = "ethernet1/1.1";
    String interfaceNameUnit2 = "ethernet1/1.2";
    Configuration c = parseConfig(hostname);

    // Confirm interface MTU is extracted
    assertThat(c, hasInterface(interfaceNameUnit1, hasMtu(Interface.DEFAULT_INTERFACE_MTU)));
    assertThat(c, hasInterface(interfaceNameUnit2, hasMtu(1234)));

    // Confirm address is extracted
    assertThat(
        c,
        hasInterface(
            interfaceNameUnit1,
            allOf(
                hasAllAddresses(contains(ConcreteInterfaceAddress.parse("1.1.1.1/24"))),
                hasDependencies(contains(new Dependency("ethernet1/1", BIND))))));
    assertThat(
        c,
        hasInterface(
            interfaceNameUnit2,
            allOf(
                hasAllAddresses(contains(ConcreteInterfaceAddress.parse("1.1.2.1/24"))),
                hasDependencies(contains(new Dependency("ethernet1/1", BIND))))));

    // Confirm comment is extracted
    assertThat(c, hasInterface(interfaceNameUnit1, hasDescription("unit 1")));
  }

  // Test for https://github.com/batfish/batfish/issues/5598.
  @Test
  void testInterfaceAggregateExtraction() {
    String hostname = "interface-agg";
    PaloAltoConfiguration c = parseNestedConfig(hostname);
    Map<String, Interface> interfaces = c.getInterfaces();
    assertThat(
        interfaces.keySet(),
        containsInAnyOrder("ethernet1/3", "ethernet1/21", "ethernet1/22", "ae1"));
    {
      Interface iface = interfaces.get("ethernet1/3");
      assertThat(iface.getAddress().getValue(), equalTo("10.0.0.1/29"));
    }
    {
      Interface iface = interfaces.get("ethernet1/21");
      assertThat(iface.getAddress(), nullValue());
      assertThat(iface.getAggregateGroup(), equalTo("ae1"));
    }
    {
      Interface iface = interfaces.get("ethernet1/22");
      assertThat(iface.getAddress(), nullValue());
      assertThat(iface.getAggregateGroup(), equalTo("ae1"));
    }
    {
      Interface iface = interfaces.get("ae1");
      assertThat(iface.getUnits().keySet(), containsInAnyOrder("ae1.290", "ae1.200", "ae1.201"));
      assertThat(iface.getAddress(), nullValue());
      assertThat(iface.getAggregateGroup(), nullValue());
      Interface ae1_290 = iface.getUnits().get("ae1.290");
      assertThat(ae1_290.getTag(), equalTo(290));
      assertThat(ae1_290.getAddress().getValue(), equalTo("10.0.1.1/29"));
      Interface ae1_200 = iface.getUnits().get("ae1.200");
      assertThat(ae1_200.getTag(), equalTo(200));
      assertThat(ae1_200.getAddress().getValue(), equalTo("10.0.2.1/29"));
      Interface ae1_201 = iface.getUnits().get("ae1.201");
      assertThat(ae1_201.getTag(), equalTo(201));
      assertThat(ae1_201.getAddress().getValue(), equalTo("10.0.3.1/29"));
    }
  }

  // Test for https://github.com/batfish/batfish/issues/5598.
  @Test
  void testInterfaceAggregateConversion() {
    String hostname = "interface-agg";
    Configuration c = parseConfig(hostname);
    Map<String, org.batfish.datamodel.Interface> interfaces = c.getAllInterfaces();
    assertThat(
        interfaces.keySet(),
        containsInAnyOrder(
            "ethernet1/3", "ethernet1/21", "ethernet1/22", "ae1", "ae1.290", "ae1.200", "ae1.201"));
    {
      org.batfish.datamodel.Interface e3 = interfaces.get("ethernet1/3");
      assertThat(e3.getInterfaceType(), equalTo(InterfaceType.PHYSICAL));
      assertThat(e3.getAddress(), equalTo(ConcreteInterfaceAddress.parse("10.0.0.1/29")));
      assertThat(e3.getChannelGroup(), nullValue());
      assertThat(e3.getChannelGroupMembers(), empty());
    }
    {
      org.batfish.datamodel.Interface e21 = interfaces.get("ethernet1/21");
      assertThat(e21.getInterfaceType(), equalTo(InterfaceType.PHYSICAL));
      assertThat(e21.getAddress(), nullValue());
      assertThat(e21.getChannelGroup(), equalTo("ae1"));
      assertThat(e21.getChannelGroupMembers(), empty());
    }
    {
      org.batfish.datamodel.Interface e22 = interfaces.get("ethernet1/22");
      assertThat(e22.getInterfaceType(), equalTo(InterfaceType.PHYSICAL));
      assertThat(e22.getAddress(), nullValue());
      assertThat(e22.getChannelGroup(), equalTo("ae1"));
      assertThat(e22.getChannelGroupMembers(), empty());
    }
    {
      org.batfish.datamodel.Interface ae1 = interfaces.get("ae1");
      assertThat(ae1, hasBandwidth(20e9));
      assertThat(ae1.getInterfaceType(), equalTo(InterfaceType.AGGREGATED));
      assertThat(ae1.getAddress(), nullValue());
      assertThat(ae1.getChannelGroup(), nullValue());
      assertThat(ae1.getChannelGroupMembers(), containsInAnyOrder("ethernet1/21", "ethernet1/22"));
      assertThat(
          ae1.getDependencies(),
          containsInAnyOrder(
              new Dependency("ethernet1/21", DependencyType.AGGREGATE),
              new Dependency("ethernet1/22", DependencyType.AGGREGATE)));
    }
    {
      org.batfish.datamodel.Interface iface = interfaces.get("ae1.290");
      assertThat(iface.getInterfaceType(), equalTo(InterfaceType.AGGREGATE_CHILD));
      assertThat(iface.getAddress(), equalTo(ConcreteInterfaceAddress.parse("10.0.1.1/29")));
      assertThat(iface, hasBandwidth(20e9));
      assertThat(iface.getChannelGroup(), nullValue());
      assertThat(iface.getChannelGroupMembers(), empty());
      assertThat(iface.getEncapsulationVlan(), equalTo(290));
    }
    {
      org.batfish.datamodel.Interface iface = interfaces.get("ae1.200");
      assertThat(iface.getInterfaceType(), equalTo(InterfaceType.AGGREGATE_CHILD));
      assertThat(iface.getAddress(), equalTo(ConcreteInterfaceAddress.parse("10.0.2.1/29")));
      assertThat(iface, hasBandwidth(20e9));
      assertThat(iface.getChannelGroup(), nullValue());
      assertThat(iface.getChannelGroupMembers(), empty());
      assertThat(iface.getEncapsulationVlan(), equalTo(200));
    }
    {
      org.batfish.datamodel.Interface iface = interfaces.get("ae1.201");
      assertThat(iface.getInterfaceType(), equalTo(InterfaceType.AGGREGATE_CHILD));
      assertThat(iface.getAddress(), equalTo(ConcreteInterfaceAddress.parse("10.0.3.1/29")));
      assertThat(iface, hasBandwidth(20e9));
      assertThat(iface.getChannelGroup(), nullValue());
      assertThat(iface.getChannelGroupMembers(), empty());
      assertThat(iface.getEncapsulationVlan(), equalTo(201));
    }
  }

  @Test
  void testInterfaceReference() throws IOException {
    String hostname = "interface-reference";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // Confirm reference counts are correct for both used and unused structures
    assertThat(ccae, hasNumReferrers(filename, INTERFACE, "ethernet1/1", 1));
    assertThat(ccae, hasNumReferrers(filename, INTERFACE, "ethernet1/unused", 0));

    // Confirm undefined reference is detected
    assertThat(
        ccae,
        hasUndefinedReference(
            filename, INTERFACE, "ethernet1/undefined", VIRTUAL_ROUTER_INTERFACE));
  }

  @Test
  void testInterfaceVirtualRouterAssignment() {
    String hostname = "interface-virtual-router";
    Configuration c = parseConfig(hostname);

    // Make sure each interface is associated with the correct vrf
    assertThat(
        c, hasInterface("ethernet1/1", InterfaceMatchers.hasVrf(hasName(equalTo("default")))));
    assertThat(
        c, hasInterface("ethernet1/2", InterfaceMatchers.hasVrf(hasName(equalTo("somename")))));
    assertThat(
        c, hasInterface("ethernet1/3", InterfaceMatchers.hasVrf(hasName(equalTo("somename")))));

    // Make sure the orphaned vrf is associated with the "null", constructed vrf
    assertThat(
        c, hasInterface("ethernet1/4", InterfaceMatchers.hasVrf(hasName(equalTo(NULL_VRF_NAME)))));
  }

  @Test
  void testLogSettingsSyslog() {
    Configuration c = parseConfig("log-settings-syslog");

    // Confirm all the defined syslog servers show up in VI model
    assertThat(
        c.getLoggingServers(), containsInAnyOrder("1.1.1.1", "2.2.2.2", "3.3.3.3", "4.4.4.4"));
  }

  @Test
  void testMgmtIface() {
    PaloAltoConfiguration c = parsePaloAltoConfig("mgmt-iface");

    assertThat(c.getMgmtIfaceAddress(), equalTo(Ip.parse("12.25.51.103")));
    assertThat(c.getMgmtIfaceGateway(), equalTo(Ip.parse("12.25.51.1")));
    assertThat(c.getMgmtIfaceNetmask(), equalTo(Ip.parse("255.255.255.128")));
  }

  @Test
  void testNestedConfig() throws IOException {
    String hostname = "nested-config";

    // Confirm a simple extraction (hostname) works for nested config format
    assertThat(parseTextConfigs(hostname).keySet(), contains(hostname));
  }

  @Test
  void testNestedConfigLineComments() throws IOException {
    String hostname = "nested-config-line-comments";

    // Confirm extraction works for nested configs even in the presence of line comments
    assertThat(parseTextConfigs(hostname).keySet(), contains(hostname));
  }

  @Test
  void testLineMapMultilineToken() {
    String hostname = "multiline-token";
    Flattener flattener =
        Batfish.flatten(
            readResource(TESTCONFIGS_PREFIX + hostname, UTF_8),
            new BatfishLogger(BatfishLogger.LEVELSTR_OUTPUT, false),
            new Settings(),
            new Warnings(),
            PALO_ALTO_NESTED,
            BATFISH_FLATTENED_PALO_ALTO_HEADER);
    FlattenerLineMap map = flattener.getOriginalLineMap();

    String[] lines = flattener.getFlattenedConfigurationText().split("\n", -1);

    /* Line numbers for a multiline token in output text */
    int startTokenLine = 2;
    int midTokenLine = 5;
    int endTokenLine = 9;
    /* Line number for a particular set line */
    int setLine = 10;

    /* lines array is 0 indexed, line numbers are 1 indexed */
    String setLineText = lines[setLine - 1];
    String startTokenText = lines[startTokenLine - 1];
    String midTokenText = lines[midTokenLine - 1];
    String endTokenText = lines[endTokenLine - 1];
    /* Sanity check; make sure flattening produces the line we expect, where we expect them */
    assertThat(setLineText, equalTo("set config shared certificate cert-name algorithm RSA"));
    assertThat(startTokenText, containsString("BEGIN CERT"));
    assertThat(midTokenText, containsString("AAaaaaa"));
    assertThat(endTokenText, containsString("\""));

    /* Confirm original line numbers are preserved thru map, note line number here starts from 1 */
    assertThat(map.getOriginalLine(setLine, setLineText.indexOf("certificate")), equalTo(3));
    assertThat(map.getOriginalLine(setLine, setLineText.indexOf("algorithm")), equalTo(13));
    /* Start, middle, and end lines in a multiline token should be mapped to public key line */
    assertThat(
        map.getOriginalLine(startTokenLine, startTokenText.indexOf("BEGIN CERT")), equalTo(5));
    assertThat(map.getOriginalLine(midTokenLine, midTokenText.indexOf("AAaaaaa")), equalTo(5));
    assertThat(map.getOriginalLine(endTokenLine, endTokenText.indexOf("\"")), equalTo(5));

    /* Line beyond end of config should not be mapped */
    assertThat(
        map.getOriginalLine(lines.length, 0), equalTo(FlattenerLineMap.UNMAPPED_LINE_NUMBER));
  }

  @Test
  void testNestedConfigLineMap() {
    String hostname = "nested-config";
    Flattener flattener =
        Batfish.flatten(
            readResource(TESTCONFIGS_PREFIX + hostname, UTF_8),
            new BatfishLogger(BatfishLogger.LEVELSTR_OUTPUT, false),
            new Settings(),
            new Warnings(),
            PALO_ALTO_NESTED,
            BATFISH_FLATTENED_PALO_ALTO_HEADER);
    FlattenerLineMap lineMap = flattener.getOriginalLineMap();
    /*
     * Flattened config should be two lines: header line and set-hostname line
     * This test is only checking content of the set-hostname line
     */
    String setLineText = flattener.getFlattenedConfigurationText().split("\n", -1)[1];

    /* Confirm original line numbers are preserved */
    assertThat(lineMap.getOriginalLine(2, setLineText.indexOf("deviceconfig")), equalTo(1));
    assertThat(lineMap.getOriginalLine(2, setLineText.indexOf("system")), equalTo(2));
    assertThat(lineMap.getOriginalLine(2, setLineText.indexOf("hostname")), equalTo(3));
    assertThat(lineMap.getOriginalLine(2, setLineText.indexOf("nested-config")), equalTo(3));
  }

  @Test
  void testNestedConfigStructureDef() throws IOException {
    String hostname = "nested-config-structure-def";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // Confirm defined structures in nested config show up with original definition line numbers
    assertThat(
        ccae,
        hasDefinedStructureWithDefinitionLines(
            filename, INTERFACE, "ethernet1/1", contains(9, 10, 11, 12)));
    assertThat(
        ccae,
        hasDefinedStructureWithDefinitionLines(
            filename, INTERFACE, "ethernet1/2", contains(16, 17, 18, 19)));
  }

  @Test
  void testNtpServers() {
    Configuration c = parseConfig("ntp-server");

    // Confirm both ntp servers show up
    assertThat(c.getNtpServers(), containsInAnyOrder("1.1.1.1", "ntpservername"));
  }

  @Test
  void testRulebaseWithPanorama() {
    String hostname = "panorama-rulebase";
    Configuration c = parseConfig(hostname);

    String if1name = "ethernet1/1";
    String if2name = "ethernet1/2";
    Flow.Builder baseBuilder =
        Flow.builder()
            .setIngressNode(c.getHostname())
            .setSrcIp(Ip.ZERO)
            .setDstIp(Ip.ZERO)
            .setIpProtocol(IpProtocol.TCP)
            .setSrcPort(1);
    // See comments in the config for how this test works.
    Flow service1 = baseBuilder.setDstPort(1001).build();
    Flow service2 = baseBuilder.setDstPort(1002).build();
    Flow service3 = baseBuilder.setDstPort(1003).build();
    Flow service4 = baseBuilder.setDstPort(1004).build();

    // Cross-zone flows (starting e2)
    assertThat(
        c,
        hasInterface(
            if1name,
            hasOutgoingOriginalFlowFilter(
                allOf(
                    accepts(service1, if2name, c),
                    rejects(service2, if2name, c),
                    accepts(service3, if2name, c),
                    rejects(service4, if2name, c)))));

    // Intra-zone flows (starting e1)
    assertThat(
        c,
        hasInterface(
            if1name,
            hasOutgoingOriginalFlowFilter(
                allOf(
                    accepts(service1, if1name, c),
                    rejects(service2, if1name, c),
                    accepts(service3, if1name, c),
                    accepts(service4, if1name, c)))));
  }

  @Test
  void testRulebaseInApplicationWithPanorama() {
    String hostname = "panorama-rulebase-applications";
    Configuration c = parseConfig(hostname);

    String if1name = "ethernet1/1";
    String if2name = "ethernet1/2";
    Flow.Builder tcpBaseBuilder =
        Flow.builder()
            .setIngressNode(c.getHostname())
            .setSrcIp(Ip.ZERO)
            .setDstIp(Ip.ZERO)
            .setIpProtocol(IpProtocol.TCP)
            .setSrcPort(1);
    Flow.Builder udpBaseBuilder =
        Flow.builder()
            .setIngressNode(c.getHostname())
            .setSrcIp(Ip.ZERO)
            .setDstIp(Ip.ZERO)
            .setIpProtocol(IpProtocol.UDP)
            .setSrcPort(1);
    // See comments in the config for how this test works.
    Flow webapplication = tcpBaseBuilder.setDstPort(80).build();
    Flow sslapplication = tcpBaseBuilder.setDstPort(443).build();
    Flow snmpapplication = udpBaseBuilder.setDstPort(161).build();
    Flow pingapplication =
        Flow.builder()
            .setIngressNode(c.getHostname())
            .setSrcIp(Ip.ZERO)
            .setDstIp(Ip.ZERO)
            .setIpProtocol(IpProtocol.ICMP)
            .setIcmpType(IcmpType.ECHO_REQUEST)
            .setIcmpCode(0)
            .build();
    assertThat(
        c,
        hasInterface(
            if1name,
            hasOutgoingOriginalFlowFilter(
                allOf(
                    rejects(webapplication, if2name, c),
                    accepts(sslapplication, if2name, c),
                    accepts(snmpapplication, if2name, c),
                    accepts(pingapplication, if2name, c)))));
  }

  @Test
  void testRulebase() {
    String hostname = "rulebase";
    Configuration c = parseConfig(hostname);

    String if1name = "ethernet1/1";
    String if2name = "ethernet1/2";
    String if3name = "ethernet1/3";
    String if4name = "ethernet1/4";
    Flow z1ToZ1permitted = createFlow("1.1.2.255", "1.1.1.2");
    Flow z1ToZ1rejectedSource = createFlow("2.2.2.2", "1.1.1.2");
    Flow z1ToZ1rejectedDestination = createFlow("1.1.2.2", "1.1.1.3");
    Flow z1ToZ1rejectedService = createFlow("1.1.2.2", "1.1.1.2", IpProtocol.TCP, 1, 999);
    Flow z2ToZ1permitted = createFlow("1.1.4.255", "1.1.1.2");
    Flow noZoneToZ1rejected = createFlow("1.1.3.2", "1.1.1.2");
    Flow fromDevicePermitted = createFlow("1.1.1.1", "1.1.1.2");

    // Confirm flow matching deny rule is rejected
    assertThat(
        c,
        hasInterface(
            if1name, hasOutgoingOriginalFlowFilter(rejects(z1ToZ1rejectedService, if2name, c))));

    // Confirm intrazone flow matching allow rule is accepted
    assertThat(
        c,
        hasInterface(if1name, hasOutgoingOriginalFlowFilter(accepts(z1ToZ1permitted, if2name, c))));
    // Confirm intrazone flow not matching allow rule (bad destination address) is rejected
    assertThat(
        c,
        hasInterface(
            if1name,
            hasOutgoingOriginalFlowFilter(rejects(z1ToZ1rejectedDestination, if2name, c))));
    // Confirm intrazone flow not matching allow rule (source address negated) is rejected
    assertThat(
        c,
        hasInterface(
            if1name, hasOutgoingOriginalFlowFilter(rejects(z1ToZ1rejectedSource, if2name, c))));

    // Confirm interzone flow matching allow rule is accepted
    assertThat(
        c,
        hasInterface(if1name, hasOutgoingOriginalFlowFilter(accepts(z2ToZ1permitted, if4name, c))));

    // Confirm flow from an unzoned interface is rejected
    assertThat(
        c,
        hasInterface(
            if1name, hasOutgoingOriginalFlowFilter(rejects(noZoneToZ1rejected, if3name, c))));

    // Confirm flow from the device itself is permitted
    assertThat(
        c,
        hasInterface(
            if1name, hasOutgoingOriginalFlowFilter(accepts(fromDevicePermitted, null, c))));
  }

  @Test
  void testAppId() {
    String hostname = "app-id";
    Configuration c = parseConfig(hostname);

    String if1name = "ethernet1/1";

    // tcp or udp will match application bittorrent
    Flow bitTorrentMatch = createFlow("1.1.2.2", "1.1.1.2", IpProtocol.TCP, 1, 999);

    // Confirm flow matching bittorrent with Palo Alto's "App-ID" is not denied despite the deny
    // rule in the config.
    // it instead matches the implicit rule permitting intra-zone traffic
    assertThat(
        c,
        hasInterface(if1name, hasOutgoingOriginalFlowFilter(accepts(bitTorrentMatch, if1name, c))));
  }

  @Test
  void testSecurityRulesNotExplicitlyMatched() {
    /*
    Setup: Device has an interface in a zone with intrazone security rules. If flows leaving the
    interface match an intrazone rule, its action should be taken (whether permit or deny). Other
    flows should fall through to the rest of the interface outgoing filter.
     */
    String hostname = "security-no-explicit-match";
    Configuration c = parseConfig(hostname);
    String ifaceName = "ethernet1/1.1";
    IpAccessList ifaceOutgoingFilter =
        c.getIpAccessLists().get(computeOutgoingFilterName(ifaceName));

    Flow notMatchingZoneSecurity =
        Flow.builder()
            .setIngressNode(c.getHostname())
            .setDstIp(Ip.parse("10.10.10.10"))
            .setSrcIp(Ip.parse("10.10.10.20"))
            .setSrcPort(111)
            .setDstPort(222)
            .setIpProtocol(IpProtocol.TCP)
            .build();
    Flow rejectedByZoneSecurity =
        notMatchingZoneSecurity.toBuilder().setSrcIp(Ip.parse("2.2.2.2")).build();
    Flow acceptedByZoneSecurity =
        notMatchingZoneSecurity.toBuilder().setSrcIp(Ip.parse("3.3.3.3")).build();

    // Interface outgoing filter ends with an OriginatingFromDevice match.
    // If flow doesn't match zone rules, it should fall through to that.
    int lastLineIndex = ifaceOutgoingFilter.getLines().size() - 1;
    FilterResult originatingFromDeviceResult =
        ifaceOutgoingFilter.filter(
            notMatchingZoneSecurity, null, c.getIpAccessLists(), ImmutableMap.of());
    assertThat(originatingFromDeviceResult.getAction(), equalTo(LineAction.PERMIT));
    assertThat(originatingFromDeviceResult.getMatchLine(), equalTo(lastLineIndex));

    // Flow is from interface inside the zone and is rejected by zone security rules
    FilterResult rejectedByZoneSecurityResult =
        ifaceOutgoingFilter.filter(
            rejectedByZoneSecurity, ifaceName, c.getIpAccessLists(), ImmutableMap.of());
    assertThat(rejectedByZoneSecurityResult.getAction(), equalTo(LineAction.DENY));
    assertThat(rejectedByZoneSecurityResult.getMatchLine(), lessThan(lastLineIndex));

    // Flow is from interface inside the zone and is permitted by zone security rules
    FilterResult acceptedByZoneSecurityResult =
        ifaceOutgoingFilter.filter(
            acceptedByZoneSecurity, ifaceName, c.getIpAccessLists(), ImmutableMap.of());
    assertThat(acceptedByZoneSecurityResult.getAction(), equalTo(LineAction.PERMIT));
    assertThat(acceptedByZoneSecurityResult.getMatchLine(), lessThan(lastLineIndex));
  }

  @Test
  void testShowConfig() {
    PaloAltoConfiguration vc = parseNestedConfig("show-config");
    assertThat(vc.getHostname(), equalTo("show-config-custom-hostname"));
  }

  @Test
  void testIntrazoneFilterTraceElements() {
    String hostname = "security-no-explicit-match";
    String filename = "configs/" + hostname;
    Configuration c = parseConfig(hostname);
    String vsysName = "vsys1";
    String zoneName = "ZONE";

    // Device has a zone with intrazone security rules DENY and PERMIT
    String zoneObjName = computeObjectName(vsysName, zoneName);
    String intrazoneFilterName = zoneToZoneFilter(zoneObjName, zoneObjName);
    String zoneOutgoingFilterName = computeOutgoingFilterName(zoneObjName);
    IpAccessList intrazoneFilter = c.getIpAccessLists().get(intrazoneFilterName);
    IpAccessList zoneOutgoingFilter = c.getIpAccessLists().get(zoneOutgoingFilterName);

    // Expected trace elements in intrazone filter
    TraceElement ruleDenyTe = matchSecurityRuleTraceElement("DENY", vsysName, filename);
    TraceElement rulePermitTe = matchSecurityRuleTraceElement("PERMIT", vsysName, filename);
    TraceElement intrazoneDefaultTe = intrazoneDefaultAcceptTraceElement(vsysName, zoneName);

    // Expected trace elements in zone outgoing filter
    TraceElement intrazoneRulesTe = zoneToZoneMatchTraceElement(zoneName, zoneName, vsysName);
    TraceElement mismatchIntrazoneRulesTe =
        zoneToZoneRejectTraceElement(zoneName, zoneName, vsysName);

    assertThat(
        intrazoneFilter.getLines(),
        contains(
            hasTraceElement(ruleDenyTe),
            hasTraceElement(rulePermitTe),
            hasTraceElement(intrazoneDefaultTe)));
    assertThat(
        zoneOutgoingFilter.getLines(),
        contains(hasTraceElement(intrazoneRulesTe), hasTraceElement(mismatchIntrazoneRulesTe)));
  }

  @Test
  void testIfaceOutgoingFilterTraceElements() {
    // Device has an interface in the zone. Ensure that outgoing filter lines have expected trace
    // elements and flows leaving the interface generate the expected ACL traces.
    String hostname = "security-no-explicit-match";
    String filename = "configs/" + hostname;
    Configuration c = parseConfig(hostname);
    String vsysName = "vsys1";
    String zoneName = "ZONE";

    // Expected trace elements in zone outgoing filter
    TraceElement intrazoneRulesTe = zoneToZoneMatchTraceElement(zoneName, zoneName, vsysName);
    TraceElement intrazoneRejectRulesTe =
        zoneToZoneRejectTraceElement(zoneName, zoneName, vsysName);

    String ifaceName = "ethernet1/1.1";
    String ifaceOutgoingFilterName = computeOutgoingFilterName(ifaceName);
    IpAccessList ifaceOutgoingFilter = c.getIpAccessLists().get(ifaceOutgoingFilterName);

    // Expected trace elements in interface outgoing filter
    TraceElement exitIfaceTe = ifaceOutgoingTraceElement(ifaceName, zoneName, vsysName);
    TraceElement originatedTe = originatedFromDeviceTraceElement();
    assertThat(
        ifaceOutgoingFilter.getLines(),
        contains(hasTraceElement(exitIfaceTe), hasTraceElement(originatedTe)));

    // Flow that does not match either security rule should fall through to intrazone default
    Flow.Builder fb = Flow.builder().setDstIp(Ip.ZERO).setIngressNode("n");
    List<TraceTree> flowTrace =
        AclTracer.trace(
            ifaceOutgoingFilter,
            fb.setSrcIp(Ip.parse("1.1.1.1")).build(),
            ifaceName,
            c.getIpAccessLists(),
            ImmutableMap.of(),
            ImmutableMap.of());
    assertThat(
        flowTrace,
        contains(
            isChainOfSingleChildren(
                exitIfaceTe,
                intrazoneRulesTe,
                intrazoneDefaultAcceptTraceElement(vsysName, zoneName))));

    // Flow matching DENY security rule should generate a trace pointing to that rule.
    flowTrace =
        AclTracer.trace(
            ifaceOutgoingFilter,
            fb.setSrcIp(Ip.parse("2.2.2.2")).build(), // should match DENY rule
            ifaceName,
            c.getIpAccessLists(),
            ImmutableMap.of(),
            ImmutableMap.of());

    assertThat(
        flowTrace,
        contains(
            isTraceTree(
                exitIfaceTe,
                isTraceTree(
                    intrazoneRejectRulesTe,
                    isTraceTree(
                        matchSecurityRuleTraceElement("DENY", vsysName, filename),
                        isTraceTree(
                            matchSourceAddressTraceElement(),
                            isTraceTree(matchAddressValueTraceElement("2.2.2.2/32"))),
                        isTraceTree(
                            matchDestinationAddressTraceElement(),
                            isTraceTree(matchAddressAnyTraceElement())),
                        isTraceTree(matchApplicationAnyTraceElement()),
                        isTraceTree(matchServiceAnyTraceElement()))))));

    // Flow matching PERMIT security rule should generate a trace pointing to that rule.
    flowTrace =
        AclTracer.trace(
            ifaceOutgoingFilter,
            fb.setSrcIp(Ip.parse("3.3.3.3")).build(), // should match PERMIT rule
            ifaceName,
            c.getIpAccessLists(),
            ImmutableMap.of(),
            ImmutableMap.of());

    assertThat(
        flowTrace,
        contains(
            isTraceTree(
                exitIfaceTe,
                isTraceTree(
                    intrazoneRulesTe,
                    isTraceTree(
                        matchSecurityRuleTraceElement("PERMIT", vsysName, filename),
                        isTraceTree(
                            matchSourceAddressTraceElement(),
                            isTraceTree(matchAddressValueTraceElement("3.3.3.3/32"))),
                        isTraceTree(
                            matchDestinationAddressTraceElement(),
                            isTraceTree(matchAddressAnyTraceElement())),
                        isTraceTree(matchApplicationAnyTraceElement()),
                        isTraceTree(matchServiceAnyTraceElement()))))));
  }

  @Test
  void testUnzonedIfaceOutgoingFilterTraceElements() {
    // Device has an interface without a zone; its outgoing filter should reflect that
    String hostname = "security-no-explicit-match";
    Configuration c = parseConfig(hostname);
    String ifaceName = "ethernet1/1";

    // This ACL has an unnecessary (unreachable) second line; no need to assert on that line
    IpAccessList ifaceOutgoingFilter =
        c.getIpAccessLists().get(computeOutgoingFilterName(ifaceName));
    assertThat(
        ifaceOutgoingFilter.getLines().get(0),
        equalTo(
            ExprAclLine.REJECT_ALL.toBuilder()
                .setName("Not in a zone")
                .setTraceElement(unzonedIfaceRejectTraceElement(ifaceName))
                .build()));
  }

  @Test
  void testEmptyZoneOutgoingFilterTraceElements() {
    // Device has a zone without any interfaces; intra- and cross-zone filters should reflect that
    String hostname = "security-no-explicit-match";
    Configuration c = parseConfig(hostname);
    String vsysName = "vsys1";
    String zoneName = "ZONE";
    String emptyZoneName = "EMPTY_ZONE";
    String zoneObjName = computeObjectName(vsysName, zoneName);
    String emptyZoneObjName = computeObjectName(vsysName, emptyZoneName);

    String emptyIntrazoneFilterName = zoneToZoneFilter(emptyZoneObjName, emptyZoneObjName);
    String emptyToNonEmptyFilterName = zoneToZoneFilter(emptyZoneObjName, zoneObjName);
    String nonEmptyToEmptyFilterName = zoneToZoneFilter(zoneObjName, emptyZoneObjName);
    ImmutableList.of(emptyIntrazoneFilterName, emptyToNonEmptyFilterName, nonEmptyToEmptyFilterName)
        .forEach(filterName -> {
          IpAccessList filter = c.getIpAccessLists().get(filterName);
          assertThat(
              filter.getLines(),
              contains(hasTraceElement(emptyZoneRejectTraceElement(vsysName, emptyZoneName))));
        });
  }

  @Test
  void testRulebaseRuleType() {
    String hostname = "rulebase-rule-type";
    PaloAltoConfiguration vendorConfig = parsePaloAltoConfig(hostname);

    Map<String, SecurityRule> rules =
        vendorConfig.getVirtualSystems().get(DEFAULT_VSYS_NAME).getRulebase().getSecurityRules();

    assertThat(rules.get("INTER").getRuleType(), equalTo(RuleType.INTERZONE));
    assertThat(rules.get("INTRA").getRuleType(), equalTo(RuleType.INTRAZONE));
    assertThat(rules.get("UNIVERSAL").getRuleType(), equalTo(RuleType.UNIVERSAL));
    assertThat(rules.get("DEFAULT").getRuleType(), nullValue());

    // the intrazone line should have been rejected -- which leaves this rule as default
    assertThat(rules.get("BADINTRA").getRuleType(), nullValue());
    assertThat(
        vendorConfig.getWarnings().getParseWarnings(),
        hasItem(
            hasComment(
                "Error: Cannot set 'rule-type intrazone' for security rule with different source"
                    + " and destination zones.")));
  }

  @Test
  void testRulebaseService() {
    String hostname = "rulebase-service";
    Configuration c = parseConfig(hostname);

    String if1name = "ethernet1/1";
    String if4name = "ethernet1/4";
    Flow z1ToZ2OverridePermitted = createFlow("1.1.1.1", "1.1.1.2", IpProtocol.TCP, 999, 1);
    Flow z1ToZ2HttpRejected = createFlow("1.1.1.1", "1.1.1.2", IpProtocol.TCP, 999, 80);
    Flow z1ToZ2HttpsPermitted = createFlow("1.1.1.1", "1.1.1.2", IpProtocol.TCP, 999, 443);

    // Confirm flow matching overridden service is permitted
    assertThat(
        c,
        hasInterface(
            if1name, hasOutgoingOriginalFlowFilter(accepts(z1ToZ2OverridePermitted, if4name, c))));
    // Confirm flow matching built-in service that was overridden is rejected
    assertThat(
        c,
        hasInterface(
            if1name, hasOutgoingOriginalFlowFilter(rejects(z1ToZ2HttpRejected, if4name, c))));
    // Confirm flow matching built-in service, indirectly referenced is permitted
    assertThat(
        c,
        hasInterface(
            if1name, hasOutgoingOriginalFlowFilter(accepts(z1ToZ2HttpsPermitted, if4name, c))));
  }

  @Test
  void testRulebaseDefault() {
    String hostname = "rulebase-default";
    Configuration c = parseConfig(hostname);

    String if1name = "ethernet1/1";
    String if2name = "ethernet1/2";
    String if3name = "ethernet1/3";
    String if4name = "ethernet1/4";
    Flow z1ToZ1 = createFlow("1.1.1.2", "1.1.2.2");
    Flow z1ToZ2 = createFlow("1.1.1.2", "1.1.4.2");
    Flow z2ToZ1 = createFlow("1.1.4.2", "1.1.1.2");
    Flow noZoneToZ1 = createFlow("1.1.3.2", "1.1.1.2");
    Flow z1ToNoZone = createFlow("1.1.1.2", "1.1.3.2");

    // Confirm intrazone flow is accepted by default
    assertThat(
        c, hasInterface(if2name, hasOutgoingOriginalFlowFilter(accepts(z1ToZ1, if1name, c))));

    // Confirm interzone flows are rejected by default
    assertThat(
        c, hasInterface(if4name, hasOutgoingOriginalFlowFilter(rejects(z1ToZ2, if1name, c))));
    assertThat(
        c, hasInterface(if1name, hasOutgoingOriginalFlowFilter(rejects(z2ToZ1, if4name, c))));

    // Confirm unzoned flows are rejected by default
    assertThat(
        c, hasInterface(if1name, hasOutgoingOriginalFlowFilter(rejects(noZoneToZ1, if3name, c))));
    assertThat(
        c, hasInterface(if3name, hasOutgoingOriginalFlowFilter(rejects(z1ToNoZone, if1name, c))));
  }

  @Test
  void testRulebaseIprange() throws IOException {
    String hostname = "rulebase-iprange";
    Configuration c = parseConfig(hostname);

    String if1name = "ethernet1/1";
    String if2name = "ethernet1/2";

    // rule1: 11.11.11.11 should be allowed but 11.11.11.13 shouldn't be
    Flow rule1Permitted = createFlow("11.11.11.11", "33.33.33.33");
    Flow rule1Denied = createFlow("11.11.11.13", "33.33.33.33");
    assertThat(
        c,
        hasInterface(if1name, hasOutgoingOriginalFlowFilter(accepts(rule1Permitted, if2name, c))));
    assertThat(
        c, hasInterface(if1name, hasOutgoingOriginalFlowFilter(rejects(rule1Denied, if2name, c))));

    // Should have a warning about invalid ip range
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(ccae.getWarnings().keySet(), hasItem(equalTo(hostname)));
    Warnings warn = ccae.getWarnings().get(hostname);
    assertThat(
        warn.getRedFlagWarnings().stream().map(Warning::getText).collect(Collectors.toSet()),
        contains(
            String.format(
                "Could not convert RuleEndpoint range to IpSpace: %s",
                new RuleEndpoint(IP_RANGE, "11.11.11.13-11.11.11.12"))));
  }

  @Test
  void testRulebaseParseWarning() {
    PaloAltoConfiguration c = parsePaloAltoConfig("rulebase-warning");
    List<ParseWarning> parseWarnings = c.getWarnings().getParseWarnings();
    assertThat(
        parseWarnings,
        containsInAnyOrder(
            allOf(
                ParseWarningMatchers.hasText("active-active-device-binding primary"),
                hasComment("Batfish currently models this as active-active-device-binding both")),
            hasComment("Expected active-active-device-binding in range 0-1, but got '2'")));

    // Make sure the active-active-device-binding isn't set to an invalid number
    Map<String, NatRule> natRules =
        c.getVirtualSystems().get(DEFAULT_VSYS_NAME).getRulebase().getNatRules();
    assertThat(natRules, hasKey("NATRULE2"));
    assertNull(natRules.get("NATRULE2").getActiveActiveDeviceBinding());
  }

  @Test
  void testRulebaseWarning() throws IOException {
    String hostname = "rulebase-warning";

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(ccae.getWarnings().keySet(), hasItem(equalTo(hostname)));
    Warnings warn = ccae.getWarnings().get(hostname);

    // Should have a warning about invalid ip ranges and empty translation pool
    // Confirm we have only one warning for each, *no duplicates*
    assertThat(
        warn.getRedFlagWarnings().stream().map(Warning::getText).collect(Collectors.toList()),
        containsInAnyOrder(
            // Security rule warning
            String.format(
                "Could not convert RuleEndpoint range to IpSpace: %s",
                new RuleEndpoint(IP_RANGE, "11.11.11.13-11.11.11.12")),
            // NAT rule warnings
            String.format(
                "Could not convert RuleEndpoint range to IpSpace: %s",
                new RuleEndpoint(IP_RANGE, "10.0.2.11-10.0.2.1")),
            String.format(
                "Could not convert RuleEndpoint range to RangeSet: %s",
                new RuleEndpoint(IP_RANGE, "192.168.1.101-192.168.1.1")),
            "NAT rule NATRULE1 of VSYS vsys1 will not apply source translation because its source"
                + " translation pool is empty"));
  }

  @Test
  void testNatIprange() throws IOException {
    String hostname = "nat-iprange";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(ccae.getWarnings().keySet(), hasItem(equalTo(hostname)));
    Warnings warn = ccae.getWarnings().get(hostname);

    // Should have warnings about invalid ip range and empty pool
    assertThat(
        warn.getRedFlagWarnings().stream().map(Warning::getText).collect(Collectors.toSet()),
        containsInAnyOrder(
            "NAT rule RULE1 of VSYS vsys1 will not apply source translation because its source"
                + " translation pool is empty",
            String.format(
                "Could not convert RuleEndpoint range to RangeSet: %s",
                new RuleEndpoint(IP_RANGE, "192.168.1.101-192.168.1.1"))));
  }

  @Test
  void testNatServiceReference() throws IOException {
    String hostname = "nat-service";
    String filename = "configs/" + hostname;

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    String serviceGroupName = computeObjectName(DEFAULT_VSYS_NAME, "SERVICE_GROUP1");

    // Confirm reference count is correct for the used service group
    assertThat(
        ccae, hasNumReferrers(filename, PaloAltoStructureType.SERVICE_GROUP, serviceGroupName, 1));

    // Confirm we get an undefined reference for the undefined service/group
    assertThat(ccae, hasUndefinedReference(filename, SERVICE_OR_SERVICE_GROUP, "SERVICE_UNDEF"));
  }

  @Test
  void testRulebaseReference() throws IOException {
    String hostname = "rulebase";
    String filename = "configs/" + hostname;

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    String serviceName = computeObjectName(DEFAULT_VSYS_NAME, "SERVICE1");
    String z1Name = computeObjectName(DEFAULT_VSYS_NAME, "z1");
    String z2Name = computeObjectName(DEFAULT_VSYS_NAME, "z2");
    String zoneUndefName = computeObjectName(DEFAULT_VSYS_NAME, "ZONE_UNDEF");

    // Confirm reference count is correct for used structure
    assertThat(ccae, hasNumReferrers(filename, PaloAltoStructureType.SERVICE, serviceName, 1));
    // 2 references in rules, 2 references from associated interfaces
    assertThat(ccae, hasNumReferrers(filename, PaloAltoStructureType.ZONE, z1Name, 4));
    // 2 references in rules, 1 reference from associated interface
    assertThat(ccae, hasNumReferrers(filename, PaloAltoStructureType.ZONE, z2Name, 3));

    // Confirm undefined references are detected
    assertThat(
        ccae,
        hasUndefinedReference(
            filename,
            PaloAltoStructureType.SERVICE_OR_SERVICE_GROUP,
            "SERVICE_UNDEF",
            PaloAltoStructureUsage.SECURITY_RULE_SERVICE));
    assertThat(
        ccae,
        hasUndefinedReference(
            filename,
            PaloAltoStructureType.ZONE,
            zoneUndefName,
            PaloAltoStructureUsage.SECURITY_RULE_FROM_ZONE));

    // Confirm builtins do not show up as undefined references
    assertThat(
        ccae,
        not(
            hasUndefinedReference(
                filename, SERVICE_OR_SERVICE_GROUP, ServiceBuiltIn.ANY.getName())));
    assertThat(
        ccae,
        not(
            hasUndefinedReference(
                filename, SERVICE_OR_SERVICE_GROUP, ServiceBuiltIn.APPLICATION_DEFAULT.getName())));
  }

  @Test
  void testNatRulesAndReferences() {
    String hostname = "rulebase-nat";

    // Check VS model
    PaloAltoConfiguration vendorConfig = parsePaloAltoConfig(hostname);
    Map<String, NatRule> natRules =
        vendorConfig.getVirtualSystems().get(DEFAULT_VSYS_NAME).getRulebase().getNatRules();

    // In order of appearance
    String rule1Name = "RULE1";
    String rule2Name = "2nd_RULE";
    RuleEndpoint anyRuleEndpoint = new RuleEndpoint(Any, "any");
    assertThat(natRules.keySet(), contains(rule1Name, rule2Name));

    NatRule rule1 = natRules.get(rule1Name);
    assertThat(rule1.getTo(), equalTo("TO_ZONE"));
    assertThat(rule1.getFrom(), contains("any"));
    assertThat(rule1.getSource(), contains(anyRuleEndpoint));
    assertThat(rule1.getDestination(), contains(anyRuleEndpoint));
    assertThat(
        rule1.getSourceTranslation().getDynamicIpAndPort().getTranslatedAddresses(),
        contains(
            new RuleEndpoint(IP_ADDRESS, "1.1.1.1"),
            new RuleEndpoint(IP_PREFIX, "2.2.2.0/24"),
            new RuleEndpoint(IP_RANGE, "3.3.3.3-4.4.4.4")));
    assertTrue(rule1.getDisabled());

    NatRule rule2 = natRules.get(rule2Name);
    assertThat(rule2.getTo(), equalTo("TO_2"));
    assertThat(rule2.getFrom(), contains("FROM_1", "FROM_2", "FROM_3"));
    assertThat(
        rule2.getSource(),
        contains(
            new RuleEndpoint(REFERENCE, "SRC_1"),
            new RuleEndpoint(REFERENCE, "SRC_2"),
            new RuleEndpoint(REFERENCE, "SRC_3")));
    assertThat(
        rule2.getDestination(),
        contains(
            new RuleEndpoint(REFERENCE, "DST_1"),
            new RuleEndpoint(REFERENCE, "DST_2"),
            new RuleEndpoint(REFERENCE, "DST_3")));
    assertThat(
        rule2.getSourceTranslation().getDynamicIpAndPort().getTranslatedAddresses(),
        contains(
            new RuleEndpoint(REFERENCE, "SRC_1"),
            new RuleEndpoint(REFERENCE, "SRC_2"),
            new RuleEndpoint(REFERENCE, "SRC_3")));
    assertThat(
        rule2.getDestinationTranslation().getTranslatedAddress(),
        equalTo(new RuleEndpoint(REFERENCE, "DST_2")));
    assertThat(rule2.getDestinationTranslation().getTranslatedPort(), equalTo(1234));
    assertFalse(rule2.getDisabled());
  }

  @Test
  void testSharedRulebase() {
    String hostname = "shared-rulebase";
    PaloAltoConfiguration vendorConfig = parsePaloAltoConfig(hostname);

    Map<String, NatRule> natPreRules = vendorConfig.getShared().getPreRulebase().getNatRules();
    Map<String, SecurityRule> securityPreRules =
        vendorConfig.getShared().getPreRulebase().getSecurityRules();
    Map<String, NatRule> natPostRules = vendorConfig.getShared().getPostRulebase().getNatRules();
    Map<String, SecurityRule> securityPostRules =
        vendorConfig.getShared().getPostRulebase().getSecurityRules();

    // Make sure shared pre- and post- rules are associated with the shared vsys
    assertThat(natPreRules.keySet(), contains("PRE_NAT"));
    assertThat(natPreRules.get("PRE_NAT").getTo(), equalTo("Z1"));

    assertThat(natPostRules.keySet(), contains("POST_NAT"));
    assertThat(natPostRules.get("POST_NAT").getTo(), equalTo("Z2"));

    assertThat(securityPreRules.keySet(), contains("PRE_SECURITY"));
    assertThat(securityPreRules.get("PRE_SECURITY").getTo(), contains("Z1"));

    assertThat(securityPostRules.keySet(), contains("POST_SECURITY"));
    assertThat(securityPostRules.get("POST_SECURITY").getTo(), contains("Z2"));
  }

  @Test
  void testVsysRulebase() {
    String hostname = "vsys-rulebase";
    Configuration c = parseConfig(hostname);

    String if1name = "ethernet1/1";
    String if2name = "ethernet1/2";
    String if3name = "ethernet1/3";
    String if4name = "ethernet1/4";
    Flow flow = createFlow("1.1.1.1", "2.2.2.2");

    // Confirm flow is rejected in vsys1
    assertThat(c, hasInterface(if1name, hasOutgoingOriginalFlowFilter(rejects(flow, if2name, c))));

    // Confirm intravsys flow is accepted in vsys2
    assertThat(c, hasInterface(if3name, hasOutgoingOriginalFlowFilter(accepts(flow, if4name, c))));
    // Confirm intervsys flow (even from same zone name) is rejected in vsys2
    assertThat(c, hasInterface(if3name, hasOutgoingOriginalFlowFilter(rejects(flow, if2name, c))));
  }

  @Test
  void testStaticRoute() throws IOException {
    String vrName = "somename";
    String vr2Name = "vr2";
    String hostname = "static-route";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);

    // Confirm static route shows up with correct extractions
    assertThat(c, hasVrf(vrName, hasStaticRoutes(hasItem(hasAdministrativeCost(equalTo(123L))))));
    assertThat(c, hasVrf(vrName, hasStaticRoutes(hasItem(hasMetric(equalTo(12L))))));
    assertThat(
        c, hasVrf(vrName, hasStaticRoutes(hasItem(hasNextHopIp(equalTo(Ip.parse("1.1.1.1")))))));
    assertThat(
        c, hasVrf(vrName, hasStaticRoutes(hasItem(hasNextHopInterface(equalTo("ethernet1/1"))))));
    assertThat(c, hasVrf(vrName, hasStaticRoutes(hasItem(hasPrefix(Prefix.ZERO)))));
    assertThat(
        c,
        hasVrf(
            vr2Name,
            hasStaticRoutes(
                hasItem(
                    allOf(
                        hasPrefix(Prefix.strict("10.0.0.0/8")),
                        hasNextHop(NextHopVrf.of(vrName)))))));
    assertThat(
        c,
        hasVrf(
            vr2Name,
            hasStaticRoutes(
                hasItem(
                    allOf(
                        hasPrefix(Prefix.strict("6.0.0.0/8")),
                        hasNextHop(NextHopDiscard.instance()))))));
    // static-route with undefined next-vr should not be converted
    assertThat(c, hasVrf(vr2Name, hasStaticRoutes(not(hasItem(hasPrefix(Prefix.ZERO))))));
    // static-route with next-vr same as its own virtual-router should not be converted
    assertThat(
        c, hasVrf(vr2Name, hasStaticRoutes(not(hasItem(hasPrefix(Prefix.strict("1.0.0.0/8")))))));

    // static route with next hop specified as prefix
    assertThat(
        c,
        hasVrf(
            vr2Name,
            hasStaticRoutes(
                hasItem(
                    allOf(
                        hasPrefix(Prefix.strict("2.0.0.0/8")),
                        hasNextHopIp(Ip.parse("2.2.2.2")))))));

    // assert static interface route reference
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    String filename = "configs/" + hostname;
    assertThat(
        ccae, hasReferencedStructure(filename, INTERFACE, "ethernet1/1", STATIC_ROUTE_INTERFACE));
    assertThat(
        ccae, hasUndefinedReference(filename, PaloAltoStructureType.VIRTUAL_ROUTER, "fakevr"));
  }

  @Test
  void testStaticRouteConvertWarnings() throws IOException {
    String hostname = "static-route-convert-warnings";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    Warnings warn = ccae.getWarnings().get(hostname);

    assertThat(
        warn,
        hasRedFlag(
            hasText(containsString("Cannot convert static route NO_NH, as it has no nexthop."))));
    assertThat(
        warn,
        hasRedFlag(
            hasText(
                containsString(
                    "Cannot convert static route NO_DEST, as it does not have a destination."))));
    assertThat(
        warn,
        hasRedFlag(
            hasText(
                containsString(
                    "Cannot convert static route NEXT_VR_SELF, as its next-vr 'somename' is its own"
                        + " virtual-router."))));
    assertThat(
        warn,
        hasRedFlag(
            hasText(
                containsString(
                    "Cannot convert static route NEXT_VR_UNDEF, as its next-vr 'UNDEFINED' is not a"
                        + " virtual-router."))));
  }

  @Test
  void testStaticRouteExtraction() {
    String hostname = "static-route";
    PaloAltoConfiguration vc = parsePaloAltoConfig(hostname);
    String vrName = "vr2";

    assertThat(vc.getVirtualRouters(), hasKey(vrName));

    assertThat(vc.getVirtualRouters().get(vrName).getStaticRoutes(), hasKey("ROUTE2"));

    StaticRoute sr = vc.getVirtualRouters().get(vrName).getStaticRoutes().get("ROUTE2");

    assertEquals(sr.getDestination(), Prefix.ZERO);
    assertEquals("fakevr", sr.getNextVr());
  }

  @Test
  void testStaticRouteDefaults() {
    String hostname = "static-route-defaults";
    String vrName = "default";
    Configuration c = parseConfig(hostname);

    // Confirm static route shows up with correct defaults
    assertThat(c, hasVrf(vrName, hasStaticRoutes(hasItem(hasAdministrativeCost(equalTo(10L))))));
    assertThat(c, hasVrf(vrName, hasStaticRoutes(hasItem(hasMetric(equalTo(10L))))));
    assertThat(c, hasVrf(vrName, hasStaticRoutes(hasItem(hasPrefix(Prefix.strict("0.0.0.0/0"))))));
  }

  @Test
  void testStaticRouteMiscParsing() {
    Configuration c = parseConfig("static-route-misc");
    // don't warn, and do install the route
    assertThat(c.getVrfs().get("somename"), hasStaticRoutes(contains(hasPrefix(Prefix.ZERO))));
  }

  @Test
  void testProfilesExtraction() {
    PaloAltoConfiguration vc = parsePaloAltoConfig("profiles");
    Vsys vsys = vc.getVirtualSystems().get(DEFAULT_VSYS_NAME);

    Map<String, CustomUrlCategory> customUrlCategoryMap = vsys.getCustomUrlCategories();
    assertThat(customUrlCategoryMap.keySet(), containsInAnyOrder("CAT1", "CAT2"));

    CustomUrlCategory cat1 = customUrlCategoryMap.get("CAT1");
    CustomUrlCategory cat2 = customUrlCategoryMap.get("CAT2");

    assertThat(cat1.getDescription(), equalTo("category description"));
    assertThat(cat1.getList(), contains("*.batfish.org/", "example.com", "github.com"));
    assertNull(cat2.getDescription());
    assertThat(cat2.getList(), contains("github.com"));
  }

  @Test
  void testPanoramaProfilesExtraction() {
    PaloAltoConfiguration vc = parsePaloAltoConfig("panorama-profiles");

    DeviceGroup dg = vc.getDeviceGroup("DG1");
    assertNotNull(dg);
    Vsys panorama = dg.getPanorama();
    assertNotNull(panorama);
    assertThat(panorama.getCustomUrlCategories(), hasKey("DG1_CAT1"));
    CustomUrlCategory cat1 = panorama.getCustomUrlCategories().get("DG1_CAT1");
    assertNull(cat1.getDescription());
    assertThat(cat1.getList(), contains("github.com"));

    Vsys shared = vc.getShared();
    assertNotNull(shared);
    assertThat(shared.getCustomUrlCategories(), hasKey("SHARED_CAT1"));
    CustomUrlCategory sharedCat1 = shared.getCustomUrlCategories().get("SHARED_CAT1");
    assertThat(sharedCat1.getDescription(), equalTo("descr"));
    assertThat(sharedCat1.getList(), contains("example.com"));
  }

  @Test
  void testProfilesWarning() {
    PaloAltoConfiguration c = parsePaloAltoConfig("profiles-warning");
    List<ParseWarning> parseWarnings = c.getWarnings().getParseWarnings();
    assertThat(
        parseWarnings,
        containsInAnyOrder(
            hasComment(
                "Currently only 'URL List' custom-url-category type is supported by Batfish."),
            hasComment(
                "Expected custom-url-category with length in range 1-31, but got"
                    + " 'THIS_NAME_IS_TOO_LONG_FOR_CATEGOR'"),
            hasComment(
                "Did you mean '*.paloaltonetworks.com/'? Without the trailing slash, the url will"
                    + " match additional trailing domains, such as"
                    + " '*.paloaltonetworks.com.evil'.")));
  }

  @Test
  void testProfilesReference() throws IOException {
    String hostname = "profiles-reference";
    String filename = "configs/" + hostname;

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    String category1Name = computeObjectName(DEFAULT_VSYS_NAME, "CAT1");
    String category2Name = computeObjectName(DEFAULT_VSYS_NAME, "CAT2");

    // Confirm structure definitions are tracked
    assertThat(ccae, hasDefinedStructure(filename, CUSTOM_URL_CATEGORY, category1Name));
    assertThat(ccae, hasDefinedStructure(filename, CUSTOM_URL_CATEGORY, category2Name));

    // Structure references are tracked
    assertThat(ccae, hasNumReferrers(filename, CUSTOM_URL_CATEGORY, category1Name, 1));
    assertThat(ccae, hasNumReferrers(filename, CUSTOM_URL_CATEGORY, category2Name, 0));
    assertThat(
        ccae,
        hasUndefinedReference(
            filename, CUSTOM_URL_CATEGORY, "CAT_UNDEFINED", SECURITY_RULE_CATEGORY));
    // No (undefined) reference for the keyword `any` category
    assertThat(
        ccae,
        not(hasUndefinedReference(filename, CUSTOM_URL_CATEGORY, "any", SECURITY_RULE_CATEGORY)));
  }

  @Test
  void testService() {
    String hostname = "service";
    Configuration c = parseConfig(hostname);

    String service1AclName = computeServiceGroupMemberAclName(DEFAULT_VSYS_NAME, "SERVICE1");
    String service2AclName = computeServiceGroupMemberAclName(DEFAULT_VSYS_NAME, "SERVICE2");
    String service3AclName = computeServiceGroupMemberAclName(DEFAULT_VSYS_NAME, "SERVICE3");
    String service4AclName = computeServiceGroupMemberAclName(DEFAULT_VSYS_NAME, "SERVICE 4");
    String serviceGroup1AclName = computeServiceGroupMemberAclName(DEFAULT_VSYS_NAME, "SG1");
    String serviceGroup2AclName = computeServiceGroupMemberAclName(DEFAULT_VSYS_NAME, "SG 2");

    Flow service1Flow = createFlow(IpProtocol.TCP, 999, 1);
    Flow service2Flow = createFlow(IpProtocol.UDP, 4, 999);
    Flow service3Flow1 = createFlow(IpProtocol.UDP, 10, 5);
    Flow service3Flow2 = createFlow(IpProtocol.UDP, 9, 6);
    Flow service4Flow = createFlow(IpProtocol.SCTP, 1, 1);

    // Confirm services accept flows matching their definitions and reject others
    assertThat(c, hasIpAccessList(service1AclName, accepts(service1Flow, null, c)));
    assertThat(c, hasIpAccessList(service1AclName, rejects(service2Flow, null, c)));

    assertThat(c, hasIpAccessList(service2AclName, accepts(service2Flow, null, c)));
    assertThat(c, hasIpAccessList(service2AclName, accepts(service3Flow2, null, c)));
    assertThat(c, hasIpAccessList(service2AclName, rejects(service3Flow1, null, c)));

    assertThat(c, hasIpAccessList(service3AclName, accepts(service3Flow1, null, c)));
    assertThat(c, hasIpAccessList(service3AclName, accepts(service3Flow2, null, c)));
    assertThat(c, hasIpAccessList(service3AclName, rejects(service2Flow, null, c)));

    assertThat(c, hasIpAccessList(service4AclName, accepts(service4Flow, null, c)));
    assertThat(c, hasIpAccessList(service4AclName, rejects(service1Flow, null, c)));

    // Confirm service-group SG1 accepts flows matching its member definitions and rejects others
    assertThat(c, hasIpAccessList(serviceGroup1AclName, accepts(service1Flow, null, c)));
    assertThat(c, hasIpAccessList(serviceGroup1AclName, accepts(service2Flow, null, c)));
    assertThat(c, hasIpAccessList(serviceGroup1AclName, rejects(service3Flow1, null, c)));

    // Confirm SG2 accepts flows matching its member's member definitions and rejects others
    assertThat(c, hasIpAccessList(serviceGroup2AclName, accepts(service1Flow, null, c)));
    assertThat(c, hasIpAccessList(serviceGroup2AclName, accepts(service2Flow, null, c)));
    assertThat(c, hasIpAccessList(serviceGroup2AclName, rejects(service3Flow1, null, c)));

    // Verify transitive name.
    IpAccessList service1 = c.getIpAccessLists().get(service1AclName);
    IpAccessList sg1 = c.getIpAccessLists().get(serviceGroup1AclName);
    AclLine line1 = sg1.getLines().get(0);
    assertThat(line1.getName(), equalTo(service1.getSourceName()));

    // Verify VS tags
    PaloAltoConfiguration vsConfig = parsePaloAltoConfig(hostname);
    assertThat(
        vsConfig
            .getVirtualSystems()
            .get(DEFAULT_VSYS_NAME)
            .getServices()
            .get("SERVICE 4")
            .getTags(),
        contains("TAG"));
  }

  @Test
  void testServiceReference() throws IOException {
    String hostname = "service";
    String filename = "configs/" + hostname;

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    String service1Name = computeObjectName(DEFAULT_VSYS_NAME, "SERVICE1");
    String service2Name = computeObjectName(DEFAULT_VSYS_NAME, "SERVICE2");
    String service3Name = computeObjectName(DEFAULT_VSYS_NAME, "SERVICE3");
    String service4Name = computeObjectName(DEFAULT_VSYS_NAME, "SERVICE 4");
    String serviceGroup1Name = computeObjectName(DEFAULT_VSYS_NAME, "SG1");
    String serviceGroup2Name = computeObjectName(DEFAULT_VSYS_NAME, "SG 2");

    // Confirm structure definitions are tracked
    assertThat(ccae, hasDefinedStructure(filename, SERVICE, service1Name));
    assertThat(ccae, hasDefinedStructure(filename, SERVICE, service2Name));
    assertThat(ccae, hasDefinedStructure(filename, SERVICE, service3Name));
    assertThat(ccae, hasDefinedStructure(filename, SERVICE, service4Name));
    assertThat(ccae, hasDefinedStructure(filename, SERVICE_GROUP, serviceGroup1Name));
    assertThat(ccae, hasDefinedStructure(filename, SERVICE_GROUP, serviceGroup2Name));

    // Confirm structure references are tracked
    assertThat(ccae, hasNumReferrers(filename, SERVICE, service1Name, 1));
    assertThat(ccae, hasNumReferrers(filename, SERVICE, service2Name, 1));
    assertThat(ccae, hasNumReferrers(filename, SERVICE, service3Name, 0));
    assertThat(ccae, hasNumReferrers(filename, SERVICE, service4Name, 0));
    assertThat(ccae, hasNumReferrers(filename, SERVICE_GROUP, serviceGroup1Name, 1));
    assertThat(ccae, hasNumReferrers(filename, SERVICE_GROUP, serviceGroup2Name, 0));

    // Confirm undefined reference shows up as such
    assertThat(
        ccae, hasUndefinedReference(filename, SERVICE_OR_SERVICE_GROUP, "SERVICE_UNDEFINED"));
  }

  @Test
  void testServiceBuiltin() {
    String hostname = "service-built-in";
    Configuration c = parseConfig(hostname);

    String serviceGroupHttpsAclName =
        computeServiceGroupMemberAclName(DEFAULT_VSYS_NAME, "SG-HTTPS");
    String serviceGroupHttpAclName = computeServiceGroupMemberAclName(DEFAULT_VSYS_NAME, "SG-HTTP");
    String serviceGroupAnyAclName = computeServiceGroupMemberAclName(DEFAULT_VSYS_NAME, "SG-ANY");

    Flow flowHttps = createFlow(IpProtocol.TCP, 999, 443);
    Flow flowHttp = createFlow(IpProtocol.TCP, 999, 80);
    Flow flowHttpAlt = createFlow(IpProtocol.TCP, 999, 8080);
    Flow flowOther = createFlow(IpProtocol.TCP, 999, 1);

    // Confirm HTTPS built-in accepts flows matching built-in HTTPS definition only
    assertThat(c, hasIpAccessList(serviceGroupHttpsAclName, accepts(flowHttps, null, c)));
    assertThat(c, hasIpAccessList(serviceGroupHttpsAclName, rejects(flowHttp, null, c)));
    assertThat(c, hasIpAccessList(serviceGroupHttpsAclName, rejects(flowHttpAlt, null, c)));
    assertThat(c, hasIpAccessList(serviceGroupHttpsAclName, rejects(flowOther, null, c)));

    // Confirm HTTP built-in accepts flows matching built-in HTTP definitions only
    assertThat(c, hasIpAccessList(serviceGroupHttpAclName, rejects(flowHttps, null, c)));
    assertThat(c, hasIpAccessList(serviceGroupHttpAclName, accepts(flowHttp, null, c)));
    assertThat(c, hasIpAccessList(serviceGroupHttpAclName, accepts(flowHttpAlt, null, c)));
    assertThat(c, hasIpAccessList(serviceGroupHttpAclName, rejects(flowOther, null, c)));

    // Confirm any built-in accepts all flows
    assertThat(c, hasIpAccessList(serviceGroupAnyAclName, accepts(flowHttps, null, c)));
    assertThat(c, hasIpAccessList(serviceGroupAnyAclName, accepts(flowHttp, null, c)));
    assertThat(c, hasIpAccessList(serviceGroupAnyAclName, accepts(flowHttpAlt, null, c)));
    assertThat(c, hasIpAccessList(serviceGroupAnyAclName, accepts(flowOther, null, c)));
  }

  @Test
  void testServiceBuiltinReference() throws IOException {
    String hostname = "service-built-in";
    String filename = "configs/" + hostname;

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    String serviceHttp =
        computeObjectName(DEFAULT_VSYS_NAME, ServiceBuiltIn.SERVICE_HTTP.getName());
    String serviceHttps =
        computeObjectName(DEFAULT_VSYS_NAME, ServiceBuiltIn.SERVICE_HTTPS.getName());
    String serviceAny = computeObjectName(DEFAULT_VSYS_NAME, ServiceBuiltIn.ANY.getName());

    String serviceGroupHttpName = computeObjectName(DEFAULT_VSYS_NAME, "SG-HTTP");
    String serviceGroupHttpsName = computeObjectName(DEFAULT_VSYS_NAME, "SG-HTTPS");
    String serviceGroupAnyName = computeObjectName(DEFAULT_VSYS_NAME, "SG-ANY");

    // Confirm structure definitions are tracked
    assertThat(ccae, hasDefinedStructure(filename, SERVICE_GROUP, serviceGroupHttpName));
    assertThat(ccae, hasDefinedStructure(filename, SERVICE_GROUP, serviceGroupHttpsName));
    assertThat(ccae, hasDefinedStructure(filename, SERVICE_GROUP, serviceGroupAnyName));

    // Confirm built-ins that are not overridden are not considered defined structures
    assertThat(ccae, not(hasDefinedStructure(filename, SERVICE, serviceHttp)));
    assertThat(ccae, not(hasDefinedStructure(filename, SERVICE, serviceHttps)));
    assertThat(ccae, not(hasDefinedStructure(filename, SERVICE, serviceAny)));

    // Confirm there are no undefined references for the built-ins
    assertThat(
        ccae,
        not(
            hasUndefinedReference(
                filename, SERVICE_OR_SERVICE_GROUP, ServiceBuiltIn.ANY.getName())));
    assertThat(
        ccae,
        not(
            hasUndefinedReference(
                filename, SERVICE_OR_SERVICE_GROUP, ServiceBuiltIn.SERVICE_HTTP.getName())));
    assertThat(
        ccae,
        not(
            hasUndefinedReference(
                filename, SERVICE_OR_SERVICE_GROUP, ServiceBuiltIn.SERVICE_HTTPS.getName())));
  }

  @Test
  void testServiceBuiltinOverride() {
    String hostname = "service-built-in-override";
    Configuration c = parseConfig(hostname);

    String serviceGroupOverrideHttpsAclName =
        computeServiceGroupMemberAclName(DEFAULT_VSYS_NAME, "SG-OVERRIDE-HTTPS");
    String serviceGroupOverrideHttpAclName =
        computeServiceGroupMemberAclName(DEFAULT_VSYS_NAME, "SG-OVERRIDE-HTTP");
    String serviceGroupComboAclName =
        computeServiceGroupMemberAclName(DEFAULT_VSYS_NAME, "SG-COMBO");

    Flow flowHttp = createFlow(IpProtocol.TCP, 999, 80);
    Flow flowHttpOverride = createFlow(IpProtocol.TCP, 999, 1);
    Flow flowHttps = createFlow(IpProtocol.TCP, 999, 443);
    Flow flowHttpsOverride = createFlow(IpProtocol.TCP, 999, 2);
    Flow flowAny = createFlow(IpProtocol.UDP, 999, 999);
    Flow flowAnyOverride = createFlow(IpProtocol.TCP, 999, 3);

    // Confirm HTTPS service group accepts flows matching overridden HTTPS definition only
    assertThat(
        c, hasIpAccessList(serviceGroupOverrideHttpsAclName, accepts(flowHttpsOverride, null, c)));
    assertThat(c, hasIpAccessList(serviceGroupOverrideHttpsAclName, rejects(flowHttps, null, c)));
    assertThat(c, hasIpAccessList(serviceGroupOverrideHttpsAclName, rejects(flowHttp, null, c)));

    // Confirm HTTP service group accepts flows matching overridden HTTP definition only
    assertThat(
        c, hasIpAccessList(serviceGroupOverrideHttpAclName, accepts(flowHttpOverride, null, c)));
    assertThat(c, hasIpAccessList(serviceGroupOverrideHttpAclName, rejects(flowHttp, null, c)));
    assertThat(c, hasIpAccessList(serviceGroupOverrideHttpAclName, rejects(flowHttps, null, c)));

    // Confirm service group accepts flows matching overridden any definition only
    assertThat(c, hasIpAccessList(serviceGroupComboAclName, accepts(flowAnyOverride, null, c)));
    assertThat(c, hasIpAccessList(serviceGroupComboAclName, rejects(flowAny, null, c)));
    assertThat(c, hasIpAccessList(serviceGroupComboAclName, rejects(flowHttp, null, c)));
    assertThat(c, hasIpAccessList(serviceGroupComboAclName, rejects(flowHttps, null, c)));
  }

  @Test
  void testServiceBuiltinOverrideReference() throws IOException {
    String hostname = "service-built-in-override";
    String filename = "configs/" + hostname;

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    String serviceAnyName = computeObjectName(DEFAULT_VSYS_NAME, ServiceBuiltIn.ANY.getName());
    String serviceHttpName =
        computeObjectName(DEFAULT_VSYS_NAME, ServiceBuiltIn.SERVICE_HTTP.getName());
    String serviceHttpsName =
        computeObjectName(DEFAULT_VSYS_NAME, ServiceBuiltIn.SERVICE_HTTPS.getName());
    String serviceGroupOverrideHttpName = computeObjectName(DEFAULT_VSYS_NAME, "SG-OVERRIDE-HTTP");
    String serviceGroupOverrideHttpsName =
        computeObjectName(DEFAULT_VSYS_NAME, "SG-OVERRIDE-HTTPS");
    String serviceGroupComboName = computeObjectName(DEFAULT_VSYS_NAME, "SG-COMBO");

    // Confirm structure definitions are tracked
    assertThat(ccae, hasDefinedStructure(filename, SERVICE, serviceHttpName));
    assertThat(ccae, hasDefinedStructure(filename, SERVICE, serviceHttpsName));
    assertThat(ccae, hasDefinedStructure(filename, SERVICE, serviceAnyName));
    assertThat(ccae, hasDefinedStructure(filename, SERVICE_GROUP, serviceGroupOverrideHttpName));
    assertThat(ccae, hasDefinedStructure(filename, SERVICE_GROUP, serviceGroupOverrideHttpsName));
    assertThat(ccae, hasDefinedStructure(filename, SERVICE_GROUP, serviceGroupComboName));

    // Confirm structure references are tracked
    assertThat(ccae, hasNumReferrers(filename, SERVICE, serviceHttpName, 2));
    assertThat(ccae, hasNumReferrers(filename, SERVICE, serviceHttpsName, 2));
    assertThat(ccae, hasNumReferrers(filename, SERVICE, serviceAnyName, 1));
  }

  @Test
  void testSharedGateway() {
    PaloAltoConfiguration c = parsePaloAltoConfig("shared-gateway");

    // Confirm shared-gateways show up in the vendor model
    Map<String, Vsys> sharedGateways = c.getSharedGateways();
    assertThat(sharedGateways, hasKey("sg1"));
    assertThat(sharedGateways, hasKey("sg2"));
    assertThat(sharedGateways, hasKey("sg3"));

    // Confirm display names show up as well
    assertThat(sharedGateways.get("sg1").getDisplayName(), equalTo("shared-gateway1"));
    assertThat(sharedGateways.get("sg2").getDisplayName(), equalTo("shared gateway2"));
    assertThat(sharedGateways.get("sg3").getDisplayName(), equalTo("invalid shared gateway"));
  }

  @Test
  void testSharedGatewayReference() throws IOException {
    String hostname = "shared-gateway";
    String filename = "configs/" + hostname;

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // Confirm structure definitions are recorded correctly, even for badly named shared-gateway
    assertThat(ccae, hasDefinedStructure(filename, SHARED_GATEWAY, "sg1"));
    assertThat(ccae, hasDefinedStructure(filename, SHARED_GATEWAY, "sg2"));
    assertThat(ccae, hasDefinedStructure(filename, SHARED_GATEWAY, "sg3"));

    // Confirm structure references are counted correctly
    assertThat(ccae, hasNumReferrers(filename, INTERFACE, "ethernet1/1", 2));
    assertThat(ccae, hasNumReferrers(filename, INTERFACE, "ethernet1/2", 1));

    // Confirm the undefined interface is properly detected as an undefined reference
    assertThat(ccae, hasUndefinedReference(filename, INTERFACE, "ethernet1/3", IMPORT_INTERFACE));
  }

  @Test
  void testVirtualRouterExtraction() {
    PaloAltoConfiguration c = parseNestedConfig("virtual-router");
    VirtualRouter vr = c.getVirtualRouters().get("VR");
    assertThat(vr, notNullValue());
    AdminDistances ads = vr.getAdminDists();
    assertThat(ads.getEbgp(), equalTo(21));
    assertThat(ads.getIbgp(), equalTo(201));
    assertThat(ads.getOspfExt(), equalTo(111));
    assertThat(ads.getOspfInt(), equalTo(31));
    assertThat(ads.getOspfV3Ext(), equalTo(112));
    assertThat(ads.getOspfV3Int(), equalTo(32));
    assertThat(ads.getRip(), equalTo(121));
    assertThat(ads.getStatic(), equalTo(11));
    assertThat(ads.getStaticv6(), equalTo(12));
  }

  @Test
  void testVirtualRouterConversion() {
    Configuration c = parseConfig("virtual-router");
    assertThat(c, hasVrf("VR", any(Vrf.class)));
    // TODO: proper conversion test.
  }

  @Test
  void testVirtualRouterInterfaces() {
    String hostname = "virtual-router-interfaces";
    Configuration c = parseConfig(hostname);

    assertThat(c.getAllInterfaces("default").keySet(), hasItem("ethernet1/1"));
    assertThat(c.getAllInterfaces("somename").keySet(), hasItems("ethernet1/2", "ethernet1/3"));
    assertThat(c.getAllInterfaces("some other name").keySet(), empty());
  }

  @Test
  void testVsysImport() {
    PaloAltoConfiguration c = parsePaloAltoConfig("vsys-import");

    // Confirm vsys imports are extracted correctly
    assertThat(c.getVirtualSystems().get("vsys1").getImportedVsyses(), emptyIterable());
    assertThat(c.getVirtualSystems().get("vsys2").getImportedVsyses(), contains("vsys1"));
  }

  @Test
  void testVsysService() {
    String hostname = "vsys-service";
    Configuration c = parseConfig(hostname);

    String vsys1ServiceName = computeServiceGroupMemberAclName("vsys1", "SERVICE1");
    String vsys2ServiceName = computeServiceGroupMemberAclName("vsys2", "SERVICE1");
    String sharedServiceName = computeServiceGroupMemberAclName(SHARED_VSYS_NAME, "SERVICE1");
    String sharedOnlyServiceName = computeServiceGroupMemberAclName(SHARED_VSYS_NAME, "SERVICE2");

    String vsys1ServiceGroupName = computeServiceGroupMemberAclName("vsys1", "SG1");
    String vsys2ServiceGroupName = computeServiceGroupMemberAclName("vsys2", "SG1");
    String sharedServiceGroupName = computeServiceGroupMemberAclName(SHARED_VSYS_NAME, "SG1");

    Flow vsys1Flow = createFlow(IpProtocol.UDP, 999, 1);
    Flow vsys2Flow = createFlow(IpProtocol.UDP, 999, 2);
    Flow sharedFlow = createFlow(IpProtocol.UDP, 999, 3);
    Flow sharedOnlyFlow = createFlow(IpProtocol.UDP, 999, 4);

    // Confirm services accept flows matching their definitions and reject others
    assertThat(c, hasIpAccessList(vsys1ServiceName, accepts(vsys1Flow, null, c)));
    assertThat(c, hasIpAccessList(vsys1ServiceName, rejects(vsys2Flow, null, c)));
    assertThat(c, hasIpAccessList(vsys2ServiceName, accepts(vsys2Flow, null, c)));
    assertThat(c, hasIpAccessList(vsys2ServiceName, rejects(vsys1Flow, null, c)));
    assertThat(c, hasIpAccessList(sharedServiceName, accepts(sharedFlow, null, c)));
    assertThat(c, hasIpAccessList(sharedServiceName, rejects(vsys1Flow, null, c)));
    assertThat(c, hasIpAccessList(sharedOnlyServiceName, accepts(sharedOnlyFlow, null, c)));
    assertThat(c, hasIpAccessList(sharedOnlyServiceName, rejects(vsys1Flow, null, c)));

    // Confirm group in vsys1 namespace references its own service, not shared or neighbor services
    assertThat(c, hasIpAccessList(vsys1ServiceGroupName, accepts(vsys1Flow, null, c)));
    assertThat(c, hasIpAccessList(vsys1ServiceGroupName, rejects(vsys2Flow, null, c)));
    assertThat(c, hasIpAccessList(vsys1ServiceGroupName, rejects(sharedFlow, null, c)));
    // Confirm group in the vsys1 namespace correctly references the shared service
    assertThat(c, hasIpAccessList(vsys1ServiceGroupName, accepts(sharedOnlyFlow, null, c)));

    // Confirm group in vsys2 namespace references its own service, not shared or neighbor services
    assertThat(c, hasIpAccessList(vsys2ServiceGroupName, accepts(vsys2Flow, null, c)));
    assertThat(c, hasIpAccessList(vsys2ServiceGroupName, rejects(vsys1Flow, null, c)));
    assertThat(c, hasIpAccessList(vsys2ServiceGroupName, rejects(sharedFlow, null, c)));
    // Confirm group in the vsys2 namespace correctly references the shared service
    assertThat(c, hasIpAccessList(vsys2ServiceGroupName, accepts(sharedOnlyFlow, null, c)));

    // Confirm group in shared namespace references its own service, not vsys specific services
    assertThat(c, hasIpAccessList(sharedServiceGroupName, accepts(sharedFlow, null, c)));
    assertThat(c, hasIpAccessList(sharedServiceGroupName, rejects(vsys1Flow, null, c)));
    assertThat(c, hasIpAccessList(sharedServiceGroupName, rejects(vsys2Flow, null, c)));
    // Confirm group in the shared namespace correctly references the shared service
    assertThat(c, hasIpAccessList(sharedServiceGroupName, accepts(sharedOnlyFlow, null, c)));
  }

  @Test
  void testVsysServiceReference() throws IOException {
    String hostname = "vsys-service";
    String filename = "configs/" + hostname;
    String vsys1ServiceName = computeObjectName("vsys1", "SERVICE1");
    String vsys2ServiceName = computeObjectName("vsys2", "SERVICE1");
    String sharedServiceName = computeObjectName(SHARED_VSYS_NAME, "SERVICE1");
    String sharedOnlyServiceName = computeObjectName(SHARED_VSYS_NAME, "SERVICE2");

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // Confirm structure definitions are tracked separately for each vsys
    assertThat(ccae, hasDefinedStructure(filename, SERVICE, vsys1ServiceName));
    assertThat(ccae, hasDefinedStructure(filename, SERVICE, vsys2ServiceName));
    assertThat(ccae, hasDefinedStructure(filename, SERVICE, sharedServiceName));
    assertThat(ccae, hasDefinedStructure(filename, SERVICE, sharedOnlyServiceName));

    // Confirm structure references are tracked separately for each vsys
    assertThat(ccae, hasNumReferrers(filename, SERVICE, vsys1ServiceName, 1));
    assertThat(ccae, hasNumReferrers(filename, SERVICE, vsys2ServiceName, 1));
    assertThat(ccae, hasNumReferrers(filename, SERVICE, sharedServiceName, 1));
    assertThat(ccae, hasNumReferrers(filename, SERVICE, sharedOnlyServiceName, 3));
  }

  @Test
  void testVsysZones() throws IOException {
    String hostname = "vsys-zones";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    String zoneName = computeObjectName("vsys1", "z1");
    String zoneEmptyName = computeObjectName("vsys11", "z1");

    // Confirm zone definitions are recorded properly
    assertThat(ccae, hasDefinedStructure(filename, ZONE, zoneName));
    assertThat(ccae, hasDefinedStructure(filename, ZONE, zoneEmptyName));

    // Confirm interface references in zones are recorded properly
    assertThat(ccae, hasNumReferrers(filename, INTERFACE, "ethernet1/1", 1));
    assertThat(ccae, hasNumReferrers(filename, INTERFACE, "ethernet1/2", 1));

    // Confirm zones contain the correct interfaces
    assertThat(
        c,
        hasZone(
            zoneName,
            hasMemberInterfaces(
                containsInAnyOrder("ethernet1/1", "ethernet1/2", "ethernet1/3.1"))));
    assertThat(c, hasZone(zoneEmptyName, hasMemberInterfaces(empty())));

    // Confirm interfaces have the correct zones
    assertThat(
        c,
        allOf(
            hasInterface("ethernet1/1", hasZoneName("z1")),
            hasInterface("ethernet1/2", hasZoneName("z1")),
            hasInterface("ethernet1/3.1", hasZoneName("z1")),
            hasInterface("ethernet1/3", hasZoneName(nullValue()))));
  }

  @Test
  void testZoneExternal() {
    PaloAltoConfiguration c = parsePaloAltoConfig("zone-external");

    // Make sure the vsys and zones we're going to check exist
    assertThat(c.getVirtualSystems(), hasKey("vsys3"));
    SortedMap<String, Zone> zones = c.getVirtualSystems().get("vsys3").getZones();
    assertThat(zones.keySet(), containsInAnyOrder("ZONE1", "ZONE2"));

    // Make sure the external zones are correctly populated with the specified external names
    Zone z1 = zones.get("ZONE1");
    assertThat(z1.getType(), equalTo(EXTERNAL));
    assertThat(z1.getExternalNames(), containsInAnyOrder("vsys1", "sg1"));

    Zone z2 = zones.get("ZONE2");
    assertThat(z2.getType(), equalTo(EXTERNAL));
    assertThat(z2.getExternalNames(), contains("vsys2"));
  }

  @Test
  void testZones() throws IOException {
    String hostname = "zones";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    String z1Name = computeObjectName(DEFAULT_VSYS_NAME, "zone 1");
    String zEmptyName = computeObjectName(DEFAULT_VSYS_NAME, "zempty");

    // Confirm zone definitions are recorded properly
    assertThat(ccae, hasDefinedStructure(filename, ZONE, z1Name));
    assertThat(ccae, hasDefinedStructure(filename, ZONE, zEmptyName));

    // Confirm interface references in zones are recorded properly
    assertThat(ccae, hasNumReferrers(filename, INTERFACE, "ethernet1/1", 1));
    assertThat(ccae, hasNumReferrers(filename, INTERFACE, "ethernet1/2", 1));

    // Confirm zone containing interfaces is referenced
    assertThat(ccae, hasNumReferrers(filename, ZONE, z1Name, 2));

    // Confirm zone not containing interfaces is not referenced
    assertThat(ccae, hasNumReferrers(filename, ZONE, zEmptyName, 0));

    // Confirm zones contain the correct interfaces
    assertThat(
        c, hasZone(z1Name, hasMemberInterfaces(containsInAnyOrder("ethernet1/1", "ethernet1/2"))));
    assertThat(c, hasZone(zEmptyName, hasMemberInterfaces(empty())));

    // Confirm interfaces are associated with the correct zones
    assertThat(c, hasInterface("ethernet1/1", hasZoneName(equalTo("zone 1"))));
    assertThat(c, hasInterface("ethernet1/2", hasZoneName(equalTo("zone 1"))));
    assertThat(c, hasInterface("ethernet1/3", hasZoneName(is(nullValue()))));
  }

  @Test
  void testQuotedValues() {
    String hostname = "quoted-values";

    PaloAltoConfiguration c = parsePaloAltoConfig(hostname);
    SortedMap<String, AddressObject> addrs = c.getVirtualSystems().get("vsys1").getAddressObjects();
    assertThat(
        addrs,
        allOf(
            hasKey("addr0"),
            hasKey("addr1"),
            hasKey("addr2"),
            hasKey("addr3"),
            hasKey("addr4"),
            hasKey("addr5"),
            hasKey("addr6"),
            hasKey("addr7")));

    String descr0 = addrs.get("addr0").getDescription();
    String descr1 = addrs.get("addr1").getDescription();
    String descr2 = addrs.get("addr2").getDescription();
    String descr3 = addrs.get("addr3").getDescription();
    String descr4 = addrs.get("addr4").getDescription();
    String descr5 = addrs.get("addr5").getDescription();
    String descr6 = addrs.get("addr6").getDescription();
    String descr7 = addrs.get("addr7").getDescription();

    // Quoted values containing quotes should be extracted
    assertThat(descr0, equalTo("quoted description with a '"));
    assertThat(descr1, equalTo("quoted description with a \""));
    assertThat(descr2, equalTo("quoted description with a \" and '"));
    assertThat(descr3, equalTo("multiline description with \" inside'\nand other stuff"));

    // Quoted and non-quoted values should be extracted correctly
    assertThat(descr4, equalTo("shortdescription"));
    assertThat(descr5, equalTo("quoted description"));
    // Missing value and empty quotes should be interpreted as empty string
    assertThat(descr6, equalTo(""));
    assertThat(descr7, equalTo(""));
  }

  @Test
  void testApplicationGroup() {
    String hostname = "application-group";
    PaloAltoConfiguration c = parsePaloAltoConfig(hostname);
    assertThat(
        c.getVirtualSystems().get(DEFAULT_VSYS_NAME).getApplicationGroups().get("foo").getMembers(),
        containsInAnyOrder("dns", "app1"));

    assertThat(
        c.getVirtualSystems()
            .get(DEFAULT_VSYS_NAME)
            .getApplicationGroups()
            .get("foo w spaces")
            .getMembers(),
        containsInAnyOrder("dns", "app w spaces"));
  }

  @Test
  void testApplicationGroupReference() throws IOException {
    String hostname = "application-group";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // Confirm reference count is correct for applications
    assertThat(
        ccae,
        hasNumReferrers(
            filename,
            PaloAltoStructureType.APPLICATION,
            computeObjectName(DEFAULT_VSYS_NAME, "app1"),
            1));
  }

  @Test
  void testDeviceGroup() {
    String hostname = "device-group";
    String firewallId1 = "00000001";
    String firewallId2 = "00000002";
    String firewallId3 = "00000003";
    PaloAltoConfiguration c = parsePaloAltoConfig(hostname);

    DeviceGroup deviceGroup1 = c.getDeviceGroup("DG1");
    assertThat(deviceGroup1, notNullValue());
    Vsys panoramaDg1 = deviceGroup1.getPanorama();
    DeviceGroup deviceGroup2 = c.getDeviceGroup("DG2");
    assertThat(deviceGroup2, notNullValue());
    Vsys panoramaDg2 = deviceGroup2.getPanorama();

    // Check first device-group
    assertThat(deviceGroup1.getDevices(), containsInAnyOrder(firewallId1, firewallId2));
    assertThat(deviceGroup1.getDescription(), equalTo("long description"));
    assertThat(deviceGroup1.getParentDg(), nullValue());
    assertThat(panoramaDg1, notNullValue());
    assertThat(panoramaDg1.getPostRulebase().getSecurityRules().keySet(), contains("RULE1"));
    assertThat(panoramaDg1.getAddressObjects().keySet(), contains("ADDR1"));

    // Check second device-group
    assertThat(deviceGroup2.getDevices(), contains(firewallId3));
    assertThat(deviceGroup2.getParentDg(), equalTo("DG1"));
    assertThat(panoramaDg2, notNullValue());
    assertThat(panoramaDg2.getAddressObjects().keySet(), contains("ADDR2"));

    // Make sure post-device-group config is attached to the main config as expected
    assertThat(c.getHostname(), equalTo("device-group"));
  }

  @Test
  void testFirewallDeviceModel() {
    String hostname = "basic-parsing";
    PaloAltoConfiguration c = parsePaloAltoConfig(hostname);
    List<Configuration> viConfigs = c.toVendorIndependentConfigurations();

    // Single firewall should be recognized as such, not Panorama management device
    assertThat(viConfigs, iterableWithSize(1));
    assertThat(viConfigs.get(0).getDeviceModel(), equalTo(DeviceModel.PALO_ALTO_FIREWALL));
  }

  @Test
  void testPanoramaDeviceModel() {
    String panoramaHostname = "device-group";
    String firewallId1 = "00000001";
    String firewallId2 = "00000002";
    String firewallId3 = "00000003";
    PaloAltoConfiguration c = parsePaloAltoConfig(panoramaHostname);
    List<Configuration> viConfigs = c.toVendorIndependentConfigurations();

    // Should get four nodes from the one Panorama config
    assertThat(
        viConfigs.stream().map(Configuration::getHostname).collect(Collectors.toList()),
        containsInAnyOrder(panoramaHostname, firewallId1, firewallId2, firewallId3));
    Configuration panorama =
        viConfigs.stream()
            .filter(vi -> vi.getHostname().equals(panoramaHostname))
            .findFirst()
            .get();
    Configuration firewall1 =
        viConfigs.stream().filter(vi -> vi.getHostname().equals(firewallId1)).findFirst().get();
    Configuration firewall2 =
        viConfigs.stream().filter(vi -> vi.getHostname().equals(firewallId2)).findFirst().get();
    Configuration firewall3 =
        viConfigs.stream().filter(vi -> vi.getHostname().equals(firewallId3)).findFirst().get();

    // Management device should be detected as Panorama
    assertThat(panorama.getDeviceModel(), equalTo(DeviceModel.PALO_ALTO_PANORAMA));
    // Other devices should be detected as firewalls
    assertThat(firewall1.getDeviceModel(), equalTo(DeviceModel.PALO_ALTO_FIREWALL));
    assertThat(firewall2.getDeviceModel(), equalTo(DeviceModel.PALO_ALTO_FIREWALL));
    assertThat(firewall3.getDeviceModel(), equalTo(DeviceModel.PALO_ALTO_FIREWALL));
  }

  @Test
  void testDeviceGroupConversion() {
    String panoramaHostname = "device-group";
    String firewallId1 = "00000001";
    String firewallId2 = "00000002";
    String firewallId3 = "00000003";
    String addressObject1Name = "ADDR1";
    String addressObject2Name = "ADDR2";
    PaloAltoConfiguration c = parsePaloAltoConfig(panoramaHostname);
    List<Configuration> viConfigs = c.toVendorIndependentConfigurations();

    // Should get four nodes from the one Panorama config
    assertThat(
        viConfigs.stream().map(Configuration::getHostname).collect(Collectors.toList()),
        containsInAnyOrder(panoramaHostname, firewallId1, firewallId2, firewallId3));
    Configuration firewall1 =
        viConfigs.stream().filter(vi -> vi.getHostname().equals(firewallId1)).findFirst().get();
    Configuration firewall2 =
        viConfigs.stream().filter(vi -> vi.getHostname().equals(firewallId2)).findFirst().get();
    Configuration firewall3 =
        viConfigs.stream().filter(vi -> vi.getHostname().equals(firewallId3)).findFirst().get();

    // First two firewalls should inherit definitions from first Panorama device-group
    assertIpSpacesEqual(
        firewall1.getIpSpaces().get(addressObject1Name), Ip.parse("1.2.3.4").toIpSpace());
    assertIpSpacesEqual(
        firewall2.getIpSpaces().get(addressObject1Name), Ip.parse("1.2.3.4").toIpSpace());
    // Third firewall should inherit definitions from second Panorama device-group
    assertIpSpacesEqual(
        firewall3.getIpSpaces().get(addressObject2Name), Ip.parse("2.3.4.5").toIpSpace());
  }

  @Test
  void testPanoramaManagedDeviceFilename() {
    String panoramaHostname = "panorama-managed-device-hostname";
    PaloAltoConfiguration c = parsePaloAltoConfig(panoramaHostname);
    List<PaloAltoConfiguration> managedDevices = c.getManagedConfigurations();

    assertThat(c.getFilename(), notNullValue());
    assertThat(managedDevices, not(empty()));
    for (PaloAltoConfiguration device : managedDevices) {
      assertThat(device.getFilename(), equalTo(c.getFilename()));
    }
  }

  @Test
  void testPanoramaManagedDeviceHostname() {
    String panoramaHostname = "panorama-managed-device-hostname";
    String firewallId1 = "firewall-1";
    String firewallId2 = "firewall-2";
    String firewallId3 = "00000003";
    PaloAltoConfiguration c = parsePaloAltoConfig(panoramaHostname);
    Map<String, Configuration> viConfigs =
        c.toVendorIndependentConfigurations().stream()
            .collect(ImmutableMap.toImmutableMap(Configuration::getHostname, d -> d));

    // Should get four nodes from the one Panorama config with the correct hostnames
    assertThat(
        viConfigs.keySet(),
        containsInAnyOrder(panoramaHostname, firewallId1, firewallId2, firewallId3));
    assertThat(viConfigs.get(firewallId1).getHumanName(), equalTo("Firewall-1"));
  }

  @Test
  void testPanoramaManagedDeviceHostnameWarning() throws IOException {
    String hostname = "panorama-managed-device-hostname";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // Should have a warning about trying to set hostname for an unknown device id
    assertThat(ccae.getWarnings().keySet(), hasItem(equalTo(hostname)));
    Warnings warn = ccae.getWarnings().get(hostname);
    assertThat(
        warn.getRedFlagWarnings().stream().map(Warning::getText).collect(Collectors.toSet()),
        contains("Cannot set hostname for unknown device id 00000004."));
  }

  @Test
  void testTemplate() {
    String hostname = "template";
    PaloAltoConfiguration c = parsePaloAltoConfig(hostname);

    Template t1 = c.getOrCreateTemplate("T1");
    Template t2 = c.getOrCreateTemplate("T2");
    assertThat(t1.getDescription(), equalTo("template description"));
    assertThat(t2.getDescription(), equalTo("template 2 description"));
    assertThat(t1.getHostname(), equalTo("pan-template"));

    // Check network configuration is applied to the template as expected
    assertThat(t1.getInterfaces().keySet(), containsInAnyOrder("ethernet1/1", "ethernet1/2"));
    assertThat(t1.getVirtualRouters().keySet(), contains("default"));
    assertThat(
        t1.getVirtualRouters().get("default").getInterfaceNames(),
        containsInAnyOrder("ethernet1/1", "ethernet1/2"));

    // Check vsys configuration is applied to the template as expected
    assertThat(t1.getVirtualSystems().keySet(), contains("vsys1"));
    Vsys vsys1 = t1.getVirtualSystems().get("vsys1");
    Vsys shared = t1.getShared();
    assertThat(vsys1.getImportedInterfaces(), containsInAnyOrder("ethernet1/1", "ethernet1/2"));
    SortedMap<String, Zone> zones = vsys1.getZones();
    assertThat(zones.keySet(), containsInAnyOrder("ZONE1", "ZONE2"));
    assertThat(zones.get("ZONE1").getInterfaceNames(), contains("ethernet1/1"));
    assertThat(zones.get("ZONE2").getInterfaceNames(), contains("ethernet1/2"));
    assertThat(shared, notNullValue());
    assertThat(shared.getSyslogServer("G1", "S1").getAddress(), equalTo("10.0.0.123"));
  }

  @Test
  void testTemplateVariableReferences() throws IOException {
    String hostname = "template-variable-reference";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(
        ccae,
        hasUndefinedReference(filename, ADDRESS_OBJECT, "$UNDEFINED", LAYER3_INTERFACE_ADDRESS));
    assertThat(ccae, hasNumReferrers(filename, ADDRESS_OBJECT, "$prefix", 1));
    assertThat(ccae, hasNumReferrers(filename, ADDRESS_OBJECT, "$UNUSED", 0));
  }

  @Test
  void testTemplateVariableWarnings() {
    PaloAltoConfiguration c = parsePaloAltoConfig("template-variable-warn");

    List<ParseWarning> parseWarnings = c.getWarnings().getParseWarnings();
    assertThat(
        parseWarnings,
        containsInAnyOrder(
            allOf(
                ParseWarningMatchers.hasText(containsString("thisNameIsTooLong")),
                hasComment("Illegal value for template variable name")),
            hasComment("Invalid IP address range")));
  }

  @Test
  void testTemplateVariable() {
    String hostname = "template-variable";
    PaloAltoConfiguration c = parsePaloAltoConfig(hostname);

    Template t1 = c.getTemplate("T1");
    Vsys vsys = t1.getVirtualSystems().get(DEFAULT_VSYS_NAME);
    assertThat(
        vsys.getAddressObjects().keySet(),
        containsInAnyOrder("$range", "$prefix", "$ip", "$overwrite"));
    AddressObject range = vsys.getAddressObjects().get("$range");
    AddressObject prefix = vsys.getAddressObjects().get("$prefix");
    AddressObject ip = vsys.getAddressObjects().get("$ip");
    AddressObject overwrite = vsys.getAddressObjects().get("$overwrite");

    assertThat(
        range.getIpSpace(), equalTo(IpRange.range(Ip.parse("10.0.0.100"), Ip.parse("10.1.1.1"))));
    assertThat(prefix.getIpPrefix().getIp(), equalTo(Ip.parse("10.10.10.1")));
    assertThat(prefix.getIpPrefix().getPrefix(), equalTo(Prefix.parse("10.10.10.1/24")));
    assertThat(ip.getIp(), equalTo(Ip.parse("10.10.10.10")));
    assertThat(overwrite.getIp(), equalTo(Ip.parse("10.100.100.100")));
  }

  @Test
  void testTemplateVariableConversion() {
    String panoramaHostname = "template-variable";
    String firewallId = "00000001";
    PaloAltoConfiguration c = parsePaloAltoConfig(panoramaHostname);
    List<Configuration> viConfigs = c.toVendorIndependentConfigurations();

    assertThat(
        viConfigs.stream().map(Configuration::getHostname).collect(Collectors.toList()),
        containsInAnyOrder(panoramaHostname, firewallId));
    Configuration fw =
        viConfigs.stream().filter(vi -> vi.getHostname().equals(firewallId)).findFirst().get();

    // Variable reference is resolved
    assertThat(fw.getActiveInterfaces().keySet(), contains("ethernet1/1"));
    assertThat(
        fw.getActiveInterfaces().get("ethernet1/1").getAddress(),
        equalTo(ConcreteInterfaceAddress.create(Ip.parse("10.10.10.1"), 24)));
  }

  @Test
  void testTemplateStack() {
    String hostname = "template-stack";
    PaloAltoConfiguration c = parsePaloAltoConfig(hostname);

    TemplateStack ts1 = c.getOrCreateTemplateStack("TS1");
    TemplateStack ts2 = c.getOrCreateTemplateStack("TS2");
    TemplateStack ts3 = c.getOrCreateTemplateStack("TS3");

    assertThat(ts1.getDescription(), equalTo("ts 1 description"));
    assertThat(ts2.getDescription(), equalTo("ts 2 description"));
    assertThat(ts3.getDescription(), equalTo("ts 3 description"));

    // Check devices associated w/ each stack
    assertThat(ts1.getDevices(), containsInAnyOrder("00000001", "00000002"));
    assertThat(ts2.getDevices(), emptyIterable());
    assertThat(ts3.getDevices(), contains("00000003"));

    // Finally, check templates associated w/ each stack; order is important
    assertThat(ts1.getTemplates(), contains("T1", "T2", "T_UNDEF"));
    assertThat(ts2.getTemplates(), contains("T3"));
    assertThat(ts3.getTemplates(), emptyIterable());
  }

  /**
   * Test that inheriting from multiple templates merges and overwrites configuration as expected.
   */
  @Test
  void testTemplateStackOverwriteConversion() {
    String panoramaHostname = "template-stack-overwrite";
    String firewallHostname = "hostname_one";
    String zone1Name = computeObjectName("vsys1", "Z1");
    String zone2Name = computeObjectName("vsys1", "Z2");
    String zone3Name = computeObjectName("vsys1", "Z3");
    PaloAltoConfiguration c = parsePaloAltoConfig(panoramaHostname);
    List<Configuration> viConfigs = c.toVendorIndependentConfigurations();

    // Should get two nodes from the one Panorama config
    assertThat(
        viConfigs.stream().map(Configuration::getHostname).collect(Collectors.toList()),
        containsInAnyOrder(panoramaHostname, firewallHostname));
    Configuration firewall1 =
        viConfigs.stream()
            .filter(vi -> vi.getHostname().equals(firewallHostname))
            .findFirst()
            .get();

    // Only SG1 servers and shared servers from template 1 should make it into VI model
    assertThat(
        firewall1.getLoggingServers(),
        contains("10.1.21.1", "10.1.23.1", "10.1.31.1", "10.1.33.1"));
    // Primary dns / ntp servers should be overwritten by T1, but secondary should come from T2
    assertThat(firewall1.getDnsServers(), contains("10.1.51.1", "10.2.52.1"));
    assertThat(firewall1.getNtpServers(), contains("10.1.61.1", "10.2.62.1"));
    // eth1/2 address should be from template 2, others should be from template 1
    assertThat(firewall1, hasInterface("ethernet1/1", hasAddress("10.1.41.1/30")));
    assertThat(firewall1, hasInterface("ethernet1/2", hasAddress("10.2.42.1/30")));
    assertThat(firewall1, hasInterface("ethernet1/3", hasAddress("10.1.43.1/30")));
    // Both virtual-routers should make it into VI model
    assertThat(firewall1.getVrfs().keySet(), containsInAnyOrder("default", "default2"));
    // All zones should make it into VI model
    assertThat(firewall1, hasZone(zone1Name, hasMemberInterfaces(contains("ethernet1/1"))));
    assertThat(firewall1, hasZone(zone2Name, hasMemberInterfaces(contains("ethernet1/2"))));
    assertThat(firewall1, hasZone(zone3Name, hasMemberInterfaces(contains("ethernet1/3"))));
  }

  @Test
  void testTemplateReferences() throws IOException {
    String hostname = "template-stack";
    String filename = "configs/" + hostname;
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    assertThat(ccae, hasDefinedStructureWithDefinitionLines(filename, TEMPLATE, "T1", contains(1)));
    assertThat(ccae, hasDefinedStructureWithDefinitionLines(filename, TEMPLATE, "T2", contains(2)));
    assertThat(ccae, hasDefinedStructureWithDefinitionLines(filename, TEMPLATE, "T3", contains(3)));

    assertThat(
        ccae, hasUndefinedReference(filename, TEMPLATE, "T_UNDEF", TEMPLATE_STACK_TEMPLATES));
    assertThat(ccae, hasNumReferrers(filename, TEMPLATE, "T1", 1));
    assertThat(ccae, hasNumReferrers(filename, TEMPLATE, "T2", 1));
    assertThat(ccae, hasNumReferrers(filename, TEMPLATE, "T3", 1));
  }

  @Test
  void testDeviceGroupSharedInheritanceVSIDs() {
    String panoramaHostname = "device-group-shared-inheritance";
    String filename = TESTCONFIGS_PREFIX + panoramaHostname;
    String firewallId1 = "00000001";
    PaloAltoConfiguration panConfig = parsePaloAltoConfig(panoramaHostname);
    List<Configuration> viConfigs = panConfig.toVendorIndependentConfigurations();
    // Should get two nodes from the one Panorama config
    assertThat(
        viConfigs.stream().map(Configuration::getHostname).collect(Collectors.toList()),
        containsInAnyOrder(panoramaHostname, firewallId1));
    Configuration c =
        viConfigs.stream().filter(vi -> vi.getHostname().equals(firewallId1)).findFirst().get();

    String sharedRuleName = "PRE_RULE_SHARED";
    String panoramaRuleName = "PRE_RULE_DG";
    String vsysName = "vsys1";
    String zone1Name = "Z1";
    String zone2Name = "Z2";
    IpAccessList z1ToZ2Filter =
        c.getIpAccessLists()
            .get(
                zoneToZoneFilter(
                    computeObjectName(vsysName, zone1Name),
                    computeObjectName(vsysName, zone2Name)));

    // Security rule from Shared vsys has the correct VSID (pointing to Shared vsys)
    AclLine sharedLine = z1ToZ2Filter.getLines().get(0);
    assertThat(sharedLine.getName(), equalTo(sharedRuleName));
    assertThat(
        sharedLine.getVendorStructureId().get(),
        equalTo(securityRuleVendorStructureId(sharedRuleName, SHARED_VSYS_NAME, filename)));
    assertThat(
        sharedLine.getTraceElement(),
        equalTo(matchSecurityRuleTraceElement(sharedRuleName, SHARED_VSYS_NAME, filename)));

    // Security rule from Panorama vsys has the correct VSID (pointing to Panorama vsys)
    AclLine panoramaLine = z1ToZ2Filter.getLines().get(1);
    assertThat(panoramaLine.getName(), equalTo(panoramaRuleName));
    assertThat(
        panoramaLine.getVendorStructureId().get(),
        equalTo(securityRuleVendorStructureId(panoramaRuleName, PANORAMA_VSYS_NAME, filename)));
    assertThat(
        panoramaLine.getTraceElement(),
        equalTo(matchSecurityRuleTraceElement(panoramaRuleName, PANORAMA_VSYS_NAME, filename)));
  }

  @Test
  void testDeviceGroupSharedInerhitance() {
    String panoramaHostname = "device-group-shared-inheritance";
    String firewallId1 = "00000001";
    String addressObject1Name = "ADDR1";
    String addressObject2Name = "ADDR2-override";
    String addressObject3Name = "ADDR3-shared";

    PaloAltoConfiguration c = parsePaloAltoConfig(panoramaHostname);
    List<Configuration> viConfigs = c.toVendorIndependentConfigurations();

    // Should get two nodes from the one Panorama config
    assertThat(
        viConfigs.stream().map(Configuration::getHostname).collect(Collectors.toList()),
        containsInAnyOrder(panoramaHostname, firewallId1));
    Configuration firewall1 =
        viConfigs.stream().filter(vi -> vi.getHostname().equals(firewallId1)).findFirst().get();

    // Address only defined in device-group or shared namespace should directly end up in VI config
    assertIpSpacesEqual(
        firewall1.getIpSpaces().get(addressObject1Name), Ip.parse("192.168.1.1").toIpSpace());
    assertIpSpacesEqual(
        firewall1.getIpSpaces().get(addressObject3Name), Ip.parse("192.168.2.3").toIpSpace());
    // Address defined in both device-group and shared namespace should have definition from
    // device-group overwrite shared object definition
    assertIpSpacesEqual(
        firewall1.getIpSpaces().get(addressObject2Name), Ip.parse("192.168.1.2").toIpSpace());
  }

  @Test
  void testDeviceGroupInerhitance() {
    String panoramaHostname = "device-group-inheritance";
    String firewallId1 = "00000001";
    String firewallId2 = "00000002";
    String commonAddrObjName = "COMMON_ADDR";
    String parentAddrObjName = "PARENT_ADDR_1";
    String childAddrObjName = "CHILD_ADDR_1";

    PaloAltoConfiguration c = parsePaloAltoConfig(panoramaHostname);
    List<Configuration> viConfigs = c.toVendorIndependentConfigurations();

    // Should get three nodes from the one Panorama config
    assertThat(
        viConfigs.stream().map(Configuration::getHostname).collect(Collectors.toList()),
        containsInAnyOrder(panoramaHostname, firewallId1, firewallId2));
    Configuration firewall1 =
        viConfigs.stream().filter(vi -> vi.getHostname().equals(firewallId1)).findFirst().get();
    Configuration firewall2 =
        viConfigs.stream().filter(vi -> vi.getHostname().equals(firewallId2)).findFirst().get();

    // firewall1 based on parent DG should have the non-overridden common addr value
    assertIpSpacesEqual(
        firewall1.getIpSpaces().get(commonAddrObjName), Ip.parse("10.10.2.20").toIpSpace());
    // firewall2 based on child DG should have the overridden common addr value
    assertIpSpacesEqual(
        firewall2.getIpSpaces().get(commonAddrObjName), Ip.parse("10.10.3.30").toIpSpace());

    // both firewalls should have the parent address object
    assertIpSpacesEqual(
        firewall1.getIpSpaces().get(parentAddrObjName), Ip.parse("10.10.2.21").toIpSpace());
    assertIpSpacesEqual(
        firewall2.getIpSpaces().get(parentAddrObjName), Ip.parse("10.10.2.21").toIpSpace());

    // only firewall2 should have the child address object
    assertThat(firewall1.getIpSpaces().keySet(), not(contains(childAddrObjName)));
    assertIpSpacesEqual(
        firewall2.getIpSpaces().get(childAddrObjName), Ip.parse("10.10.3.31").toIpSpace());
  }

  @Test
  void testPanoramaWarning() throws IOException {
    String panoramaHostname = "panorama-warning";
    String firewallId = "00000001";

    Batfish batfish = getBatfishForConfigurationNames(panoramaHostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // Should have a warning about an unknown application associated with the firewall
    assertThat(ccae.getWarnings().keySet(), hasItem(equalTo(firewallId)));
    Warnings warn = ccae.getWarnings().get(firewallId);
    assertThat(
        warn.getRedFlagWarnings().stream().map(Warning::getText).collect(Collectors.toSet()),
        contains("Unable to identify application undefined_app in vsys panorama rule RULE1"));
  }

  @Test
  void testDeviceGroupParentWarning() throws IOException {
    String panoramaHostname = "device-group-invalid";
    String firewallId1 = "00000001";

    Batfish batfish = getBatfishForConfigurationNames(panoramaHostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // Detect cyclical device-group inheritance and unknown device-group inheritance
    assertThat(ccae.getWarnings().keySet(), hasItem(equalTo(firewallId1)));
    Warnings warn1 = ccae.getWarnings().get(firewallId1);
    assertThat(
        warn1.getRedFlagWarnings().stream().map(Warning::getText).collect(Collectors.toSet()),
        containsInAnyOrder(
            "Device-group DG1 cannot be inherited more than once.",
            "Device-group DG2 cannot inherit from unknown device-group DG_INVALID."));
  }

  @Test
  void testPanoramaConfigurationFormat() {
    String panoramaHostname = "device-group";
    String firewallId1 = "00000001";
    String firewallId2 = "00000002";
    String firewallId3 = "00000003";
    PaloAltoConfiguration c = parsePaloAltoConfig(panoramaHostname);
    List<Configuration> viConfigs = c.toVendorIndependentConfigurations();

    // Should get four nodes from the one Panorama config
    assertThat(
        viConfigs.stream().map(Configuration::getHostname).collect(Collectors.toList()),
        containsInAnyOrder(panoramaHostname, firewallId1, firewallId2, firewallId3));
    Configuration panorama =
        viConfigs.stream()
            .filter(vi -> vi.getHostname().equals(panoramaHostname))
            .findFirst()
            .get();
    Configuration firewall1 =
        viConfigs.stream().filter(vi -> vi.getHostname().equals(firewallId1)).findFirst().get();
    Configuration firewall2 =
        viConfigs.stream().filter(vi -> vi.getHostname().equals(firewallId2)).findFirst().get();
    Configuration firewall3 =
        viConfigs.stream().filter(vi -> vi.getHostname().equals(firewallId3)).findFirst().get();

    // All should be the same configuration format
    assertThat(panorama.getConfigurationFormat(), equalTo(ConfigurationFormat.PALO_ALTO));
    assertThat(firewall1.getConfigurationFormat(), equalTo(ConfigurationFormat.PALO_ALTO));
    assertThat(firewall2.getConfigurationFormat(), equalTo(ConfigurationFormat.PALO_ALTO));
    assertThat(firewall3.getConfigurationFormat(), equalTo(ConfigurationFormat.PALO_ALTO));
  }

  @Test
  void testDeviceGroupAttachVsys() {
    String panoramaHostname = "device-group-attach-vsys";
    String firewallId1 = "00000001";
    PaloAltoConfiguration c = parsePaloAltoConfig(panoramaHostname);

    DeviceGroup deviceGroup1 = c.getOrCreateDeviceGroup("DG1");

    // Device-group should be associated with specific firewall vsys
    assertThat(deviceGroup1.getVsys().keySet(), contains(firewallId1));
    assertThat(deviceGroup1.getVsys().get(firewallId1), contains("vsys1"));
  }

  @Test
  void testDeviceGroupAttachVsysConversion() {
    String panoramaHostname = "device-group-attach-vsys";
    String firewallId1 = "00000001";
    PaloAltoConfiguration c = parsePaloAltoConfig(panoramaHostname);
    List<Configuration> viConfigs = c.toVendorIndependentConfigurations();

    // Should get the panorama and firewall VI configs from the single panorama VS config
    assertThat(
        viConfigs.stream().map(Configuration::getHostname).collect(Collectors.toList()),
        containsInAnyOrder(panoramaHostname, firewallId1));
    Configuration firewall1 =
        viConfigs.stream().filter(vi -> vi.getHostname().equals(firewallId1)).findFirst().get();
    assertThat(firewall1.getIpSpaces().keySet(), containsInAnyOrder("ADDR1"));
  }

  @Test
  void testDeviceGroupAttachMultiVsys() {
    String panoramaHostname = "device-group-attach-multi-vsys";
    String firewallId1 = "00000001";
    PaloAltoConfiguration c = parsePaloAltoConfig(panoramaHostname);

    DeviceGroup deviceGroup1 = c.getOrCreateDeviceGroup("DG1");
    DeviceGroup deviceGroup2 = c.getOrCreateDeviceGroup("DG2");

    // Device-group should be associated with only first firewall vsys
    assertThat(deviceGroup1.getVsys().keySet(), contains(firewallId1));
    assertThat(deviceGroup1.getVsys().get(firewallId1), contains("vsys1"));
    // Device-group should be associated with only second firewall vsys
    assertThat(deviceGroup2.getVsys().keySet(), contains(firewallId1));
    assertThat(deviceGroup2.getVsys().get(firewallId1), contains("vsys2"));
  }

  @Disabled("https://github.com/batfish/batfish/issues/5910")
  @Test
  void testDeviceGroupAttachMultiVsysConversion() {
    String panoramaHostname = "device-group-attach-multi-vsys";
    String firewallId1 = "00000001";
    String addrVsys1 = computeObjectName("vsys1", "ADDR1");
    String addrVsys2 = computeObjectName("vsys2", "ADDR1");
    PaloAltoConfiguration c = parsePaloAltoConfig(panoramaHostname);
    List<Configuration> viConfigs = c.toVendorIndependentConfigurations();

    // Should get the panorama and firewall VI configs from the single panorama VS config
    assertThat(
        viConfigs.stream().map(Configuration::getHostname).collect(Collectors.toList()),
        containsInAnyOrder(panoramaHostname, firewallId1));
    Configuration firewall1 =
        viConfigs.stream().filter(vi -> vi.getHostname().equals(firewallId1)).findFirst().get();

    Map<String, IpSpace> ipSpaces = firewall1.getIpSpaces();
    assertThat(ipSpaces.keySet(), containsInAnyOrder(addrVsys1, addrVsys2));
    // Each vsys should inherit a different definition for the same address object
    assertIpSpacesEqual(ipSpaces.get(addrVsys1), Ip.parse("1.1.1.1").toIpSpace());
    assertIpSpacesEqual(ipSpaces.get(addrVsys2), Ip.parse("2.2.2.2").toIpSpace());
  }

  @Test
  void testInterfaceRuntimeAddressConversion() throws IOException {
    String snapshotName = "runtime_data";
    String hostname = "panorama";
    String firewall1 = "firewall1";
    String firewall2 = "firewall2";
    String eth1_1 = "ethernet1/1";
    String eth1_2 = "ethernet1/2";
    String eth1_3 = "ethernet1/3";
    String eth_lo = "loopback";
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(SNAPSHOTS_PREFIX + snapshotName, ImmutableSet.of(hostname))
                .setRuntimeDataPrefix(SNAPSHOTS_PREFIX + snapshotName)
                .build(),
            _folder);

    Configuration c1 = batfish.loadConfigurations(batfish.getSnapshot()).get(firewall1);
    Configuration c2 = batfish.loadConfigurations(batfish.getSnapshot()).get(firewall2);
    Map<String, org.batfish.datamodel.Interface> interfaces1 = c1.getAllInterfaces();
    Map<String, org.batfish.datamodel.Interface> interfaces2 = c2.getAllInterfaces();

    assertThat(interfaces1.keySet(), containsInAnyOrder(eth1_1, eth1_2, eth1_3));
    assertThat(interfaces2.keySet(), containsInAnyOrder(eth1_1, eth1_2, eth1_3, eth_lo));

    // Should use configured interface address from config where applicable
    assertThat(
        interfaces1.get(eth1_1).getConcreteAddress(),
        equalTo(ConcreteInterfaceAddress.parse("10.1.1.1/30")));
    assertThat(
        interfaces1.get(eth1_2).getConcreteAddress(),
        equalTo(ConcreteInterfaceAddress.parse("10.1.2.1/30")));
    // No address specified for this interface on firewall1
    assertThat(interfaces1.get(eth1_3).getConcreteAddress(), nullValue());

    // Use configured interface address from config where applicable
    assertThat(
        interfaces2.get(eth1_1).getConcreteAddress(),
        equalTo(ConcreteInterfaceAddress.parse("10.2.1.1/30")));
    // For interfaces without configured address, address should be pulled from runtime data
    assertThat(
        interfaces2.get(eth1_2).getConcreteAddress(),
        equalTo(ConcreteInterfaceAddress.parse("192.168.2.1/24")));
    assertThat(
        interfaces2.get(eth1_3).getConcreteAddress(),
        equalTo(ConcreteInterfaceAddress.parse("192.168.3.1/24")));
    // Non /32 address should not be associated with loopback
    assertThat(interfaces2.get(eth_lo).getConcreteAddress(), nullValue());
  }

  @Test
  void testVirtualRouterEcmp() {
    String hostname = "virtual-router-ecmp";
    // Do not crash (i.e., no warnings generated)
    parsePaloAltoConfig(hostname);
  }

  @Test
  void testRulebaseExtraction() {
    String hostname = "rulebase-extraction";
    PaloAltoConfiguration c = parsePaloAltoConfig(hostname);
    Map<String, SecurityRule> rules =
        c.getVirtualSystems().get(DEFAULT_VSYS_NAME).getRulebase().getSecurityRules();
    RuleEndpoint addr1 = new RuleEndpoint(REFERENCE, "ADDR1");
    RuleEndpoint addr2 = new RuleEndpoint(REFERENCE, "ADDR2");
    RuleEndpoint addr3 = new RuleEndpoint(REFERENCE, "ADDR3");
    CustomUrlCategoryReference cat1 = new CustomUrlCategoryReference("CAT1");
    CustomUrlCategoryReference cat2 = new CustomUrlCategoryReference("CAT2");
    ApplicationOrApplicationGroupReference ssh = new ApplicationOrApplicationGroupReference("ssh");
    ApplicationOrApplicationGroupReference ssl = new ApplicationOrApplicationGroupReference("ssl");

    assertThat(rules.keySet(), contains("RULE1", "RULE2"));
    SecurityRule rule1 = rules.get("RULE1");
    SecurityRule rule2 = rules.get("RULE2");

    assertNotNull(rule1);
    assertThat(rule1.getAction(), equalTo(LineAction.DENY));
    assertThat(rule1.getDescription(), equalTo("descr"));
    assertThat(rule1.getFrom(), containsInAnyOrder("z1", "z2"));
    assertThat(rule1.getTo(), containsInAnyOrder("z1", "z3"));
    assertThat(rule1.getSource(), containsInAnyOrder(addr1, addr2));
    assertThat(rule1.getDestination(), containsInAnyOrder(addr1, addr3));
    assertTrue(rule1.getNegateDestination());
    assertTrue(rule1.getNegateSource());
    assertThat(rule1.getCategory(), containsInAnyOrder(cat1, cat2));
    assertThat(rule1.getApplications(), containsInAnyOrder(ssh, ssl));

    // Check default values
    assertNotNull(rule2);
    assertThat(rule2.getAction(), equalTo(LineAction.PERMIT));
    assertFalse(rule2.getNegateSource());
    assertFalse(rule2.getNegateDestination());
    assertThat(rule2.getCategory(), emptyIterable());
  }

  @Test
  void testSecurityRuleMove() {
    String hostname = "move-rulebase-security";
    PaloAltoConfiguration c = parsePaloAltoConfig(hostname);
    assertThat(
        c.getVirtualSystems().get(DEFAULT_VSYS_NAME).getRulebase().getSecurityRules().keySet(),
        contains("RULE3", "RULE4", "RULE1", "RULE5", "RULE2"));
    assertThat(
        c.getVirtualSystems().get("MY_VSYS").getRulebase().getSecurityRules().keySet(),
        contains("RULE7", "RULE6"));
  }

  @Test
  void testSecurityRuleTag() {
    String hostname = "security-rule-tag";
    PaloAltoConfiguration c = parsePaloAltoConfig(hostname);
    assertThat(
        c.getVirtualSystems()
            .get(DEFAULT_VSYS_NAME)
            .getRulebase()
            .getSecurityRules()
            .get("RULE1")
            .getTags(),
        contains("TAG"));
  }

  @Test
  void testHighAvailability() {
    String hostname = "high-availability";
    PaloAltoConfiguration c = parsePaloAltoConfig(hostname);
    assertNotNull(c.getHighAvailability());
    assertThat(c.getHighAvailability().getDeviceId(), equalTo(1));
  }

  @Test
  void testNatHighAvailability() {
    String hostname = "nat-high-availability";
    PaloAltoConfiguration c = parsePaloAltoConfig(hostname);
    assertNotNull(c.getHighAvailability());
    assertThat(c.getHighAvailability().getDeviceId(), equalTo(1));

    Vsys vsys = c.getVirtualSystems().get(DEFAULT_VSYS_NAME);
    Map<String, NatRule> rules = vsys.getRulebase().getNatRules();
    assertThat(
        rules.keySet(), contains("RULE_0", "RULE_1", "RULE_BOTH", "RULE_PRIMARY", "RULE_NONE"));
    assertThat(
        rules.get("RULE_0").getActiveActiveDeviceBinding(),
        equalTo(NatRule.ActiveActiveDeviceBinding.ZERO));
    assertThat(
        rules.get("RULE_1").getActiveActiveDeviceBinding(),
        equalTo(NatRule.ActiveActiveDeviceBinding.ONE));
    assertThat(
        rules.get("RULE_BOTH").getActiveActiveDeviceBinding(),
        equalTo(NatRule.ActiveActiveDeviceBinding.BOTH));
    assertThat(
        rules.get("RULE_PRIMARY").getActiveActiveDeviceBinding(),
        equalTo(NatRule.ActiveActiveDeviceBinding.PRIMARY));
    assertNull(rules.get("RULE_NONE").getActiveActiveDeviceBinding());
  }

  @Test
  void testBgpMultihopExtraction() {
    String hostname = "bgp-multihop";
    PaloAltoConfiguration vs = parsePaloAltoConfig(hostname);
    assertThat(
        vs.getVirtualRouters()
            .get("vr1")
            .getBgp()
            .getPeerGroups()
            .get("pg1")
            .getPeers()
            .get("peer-disabled")
            .getMultihop(),
        equalTo(0));
  }

  @Test
  void testBgpMultihopConversion() {
    String hostname = "bgp-multihop";
    Configuration c = parseConfig(hostname);
    Map<Ip, BgpActivePeerConfig> neighbors =
        c.getVrfs().get("vr1").getBgpProcess().getActiveNeighbors();
    // multihop 0 (disabled) -> single-hop
    assertFalse(neighbors.get(Ip.parse("10.0.0.1")).getEbgpMultihop());
    // multihop 1 (TTL 1) -> also single-hop; multihop requires TTL >= 2
    assertFalse(neighbors.get(Ip.parse("10.0.0.2")).getEbgpMultihop());
    // multihop 5 -> true multi-hop
    assertTrue(neighbors.get(Ip.parse("10.0.0.3")).getEbgpMultihop());
  }

  @Test
  void testDelete() throws IOException {
    String hostname = "delete-line";
    PaloAltoConfiguration vsConfig = parsePaloAltoConfig(hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    InsertOrderedMap<String, SecurityRule> securityRules =
        vsConfig.getVirtualSystems().get(DEFAULT_VSYS_NAME).getRulebase().getSecurityRules();
    // The deleted rule should not show up
    assertThat(securityRules.keySet(), contains("RULE1"));
    assertThat(
        securityRules.get("RULE1").getSource(), contains(new RuleEndpoint(REFERENCE, "addr2")));
    String filename = "configs/" + hostname;
    assertThat(
        ccae,
        hasNumReferrers(
            filename, ADDRESS_OBJECT, computeObjectName(DEFAULT_VSYS_NAME, "addr1"), 0));
    assertThat(
        ccae,
        hasNumReferrers(
            filename, ADDRESS_OBJECT, computeObjectName(DEFAULT_VSYS_NAME, "addr2"), 1));
  }

  @Test
  void testDeleteAndMoveLines() throws IOException {
    String hostname = "delete-and-move-lines";
    PaloAltoConfiguration vsConfig = parsePaloAltoConfig(hostname);
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // Check that rules were correctly re-arranged
    assertThat(
        vsConfig
            .getVirtualSystems()
            .get(DEFAULT_VSYS_NAME)
            .getRulebase()
            .getSecurityRules()
            .keySet(),
        contains("RULE2", "RULE1"));

    // References are still as expected
    String filename = "configs/" + hostname;
    assertThat(
        ccae,
        hasNumReferrers(
            filename, ADDRESS_OBJECT, computeObjectName(DEFAULT_VSYS_NAME, "addr1"), 0));
    assertThat(
        ccae,
        hasNumReferrers(
            filename, ADDRESS_OBJECT, computeObjectName(DEFAULT_VSYS_NAME, "addr2"), 1));
  }

  @Test
  void testCommentLinesAndGarbage() throws IOException {
    String hostname = "comment-lines-and-garbage";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    batfish.getSettings().setDisableUnrecognized(false);
    PaloAltoConfiguration vsConfig =
        (PaloAltoConfiguration)
            batfish.loadVendorConfigurations(batfish.getSnapshot()).get(hostname);
    assertThat(
        vsConfig.getVirtualSystems().get(DEFAULT_VSYS_NAME).getAddressObjects(),
        hasKey("bippety.boppety_1.2.3.4"));
  }

  @Test
  void testSecurityRules() {
    String hostname = "security-rules";
    Configuration c = parseConfig(hostname);

    String if1name = "ethernet1/1";
    String if2name = "ethernet1/2";
    String if3name = "ethernet1/3";
    String if4name = "ethernet1/4";
    // Arbitrary source ports
    // Specific dest port (matching security rule allowing custom service traffic)
    Flow z1ToZ2permitted = createFlow("10.0.1.2", "10.0.2.2", IpProtocol.TCP, 10000, 1234);
    Flow z1ToZ4permitted = createFlow("10.0.1.2", "10.0.4.2", IpProtocol.TCP, 10000, 1234);
    Flow z1ToZ3rejected = createFlow("10.0.1.2", "10.0.3.2", IpProtocol.TCP, 10000, 1234);

    // Confirm ifaces in multiple zones have rules accepting flow
    // (doesn't match initial deny, matches permit)
    assertThat(
        c,
        hasInterface(if2name, hasOutgoingOriginalFlowFilter(accepts(z1ToZ2permitted, if1name, c))));
    assertThat(
        c,
        hasInterface(if4name, hasOutgoingOriginalFlowFilter(accepts(z1ToZ4permitted, if1name, c))));

    // Confirm iface in z3 has rules rejecting the flow (matches initial deny)
    assertThat(
        c,
        hasInterface(if3name, hasOutgoingOriginalFlowFilter(rejects(z1ToZ3rejected, if1name, c))));
  }

  @Test
  void testApplicationOverrideRuleReferences() throws IOException {
    String hostname = "application-override-rule";
    String filename = "configs/" + hostname;

    String ruleName1 = computeObjectName(DEFAULT_VSYS_NAME, "OVERRIDE_APP_RULE1");
    String addrName1 = computeObjectName(DEFAULT_VSYS_NAME, "ADDR1");
    String addrName2 = computeObjectName(DEFAULT_VSYS_NAME, "ADDR2");
    String appName = computeObjectName(DEFAULT_VSYS_NAME, "OVERRIDE_APP");

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    // Confirm self-reference is recorded
    assertThat(
        ccae,
        hasReferencedStructure(
            filename,
            PaloAltoStructureType.APPLICATION_OVERRIDE_RULE,
            ruleName1,
            PaloAltoStructureUsage.APPLICATION_OVERRIDE_RULE_SELF_REF));

    // Address objects referenced in rule
    assertThat(ccae, hasNumReferrers(filename, PaloAltoStructureType.ADDRESS_OBJECT, addrName1, 1));
    assertThat(ccae, hasNumReferrers(filename, PaloAltoStructureType.ADDRESS_OBJECT, addrName2, 1));
    // Application used in application-override rule
    assertThat(ccae, hasNumReferrers(filename, PaloAltoStructureType.APPLICATION, appName, 1));
    // Undefined application used in rule
    assertThat(
        ccae, hasUndefinedReference(filename, PaloAltoStructureType.APPLICATION, "APP_UNDEF"));
    // There shouldn't be an undef ref for a built-in app
    assertThat(
        ccae,
        not(
            hasUndefinedReference(
                filename, PaloAltoStructureType.APPLICATION, "amazon-cloud-drive-base")));
  }

  @Test
  void testApplicationOverrideRuleDiffVsysVSIDs() {
    String panoramaHostname = "application-override-diff-vsys-vsids";
    String filename = TESTCONFIGS_PREFIX + panoramaHostname;
    PaloAltoConfiguration panConfig = parsePaloAltoConfig(panoramaHostname);
    List<Configuration> viConfigs = panConfig.toVendorIndependentConfigurations();

    String firewallId1 = "00000001";
    String vsysName = "vsys1";
    String zone1Name = "z1";
    String zone2Name = "z2";
    String if1name = "ethernet1/1";

    // Should get two nodes from the one Panorama config
    assertThat(
        viConfigs.stream().map(Configuration::getHostname).collect(Collectors.toList()),
        containsInAnyOrder(panoramaHostname, firewallId1));
    Configuration firewall1 =
        viConfigs.stream().filter(vi -> vi.getHostname().equals(firewallId1)).findFirst().get();

    // Arbitrarily choose one zone pair to test (rule should be applied to all zone pairs)
    IpAccessList z1ToZ2Filter =
        firewall1
            .getIpAccessLists()
            .get(
                zoneToZoneFilter(
                    computeObjectName(vsysName, zone1Name),
                    computeObjectName(vsysName, zone2Name)));

    // Matches RULE1
    Flow flowRULE1 =
        Flow.builder()
            .setIngressNode(firewall1.getHostname())
            // Arbitrary source port
            .setSrcPort(12345)
            .setDstPort(22)
            .setIpProtocol(IpProtocol.TCP)
            .setIngressInterface(if1name)
            .setSrcIp(Ip.parse("10.0.1.2"))
            .setDstIp(Ip.parse("10.0.2.2"))
            .build();
    List<TraceTree> flowTraceRULE1 =
        AclTracer.trace(
            z1ToZ2Filter,
            flowRULE1,
            if1name,
            firewall1.getIpAccessLists(),
            ImmutableMap.of(),
            ImmutableMap.of());

    // App-override VSID should point to the correct vsys
    // Even though it is in a different vsys (Panorama) than the interfaces/zones (vsys1)
    assertThat(
        flowTraceRULE1,
        contains(
            isTraceTree(
                matchSecurityRuleTraceElement("RULE1", PANORAMA_VSYS_NAME, filename),
                isTraceTree(
                    matchSourceAddressTraceElement(), isTraceTree(matchAddressAnyTraceElement())),
                isTraceTree(
                    matchDestinationAddressTraceElement(),
                    isTraceTree(matchAddressAnyTraceElement())),
                isTraceTree(
                    matchServiceApplicationDefaultTraceElement(),
                    isTraceTree(
                        matchApplicationObjectTraceElement(
                            "OVERRIDE_SSH", SHARED_VSYS_NAME, filename),
                        isTraceTree(
                            matchApplicationOverrideRuleTraceElement(
                                "OVERRIDE_APP_RULE1", PANORAMA_VSYS_NAME, filename),
                            isTraceTree(
                                matchSourceAddressTraceElement(),
                                isTraceTree(matchAddressAnyTraceElement())),
                            isTraceTree(
                                matchDestinationAddressTraceElement(),
                                isTraceTree(matchAddressAnyTraceElement())),
                            TraceTreeMatchers.hasTraceElement("Matched protocol TCP"),
                            TraceTreeMatchers.hasTraceElement("Matched port")))))));
  }

  @Test
  void testApplicationOverrideRuleTraceElements() {
    String hostname = "application-override-tracing";
    String filename = "configs/" + hostname;
    Configuration c = parseConfig(hostname);
    String vsysName = "vsys1";
    String zone1Name = "z1";
    String zone2Name = "z2";
    String zone3Name = "z3";

    TraceElement intrazoneMatchRulesZ2Te =
        zoneToZoneMatchTraceElement(zone1Name, zone2Name, vsysName);
    TraceElement intrazoneMatchRulesZ3Te =
        zoneToZoneMatchTraceElement(zone1Name, zone3Name, vsysName);

    String if1name = "ethernet1/1";
    String if2name = "ethernet1/2";
    String if3name = "ethernet1/3";
    IpAccessList if2OutgoingFilter = c.getIpAccessLists().get(computeOutgoingFilterName(if2name));
    IpAccessList if3OutgoingFilter = c.getIpAccessLists().get(computeOutgoingFilterName(if3name));

    TraceElement if2OutgoingTe = ifaceOutgoingTraceElement(if2name, zone2Name, vsysName);
    TraceElement if3OutgoingTe = ifaceOutgoingTraceElement(if3name, zone3Name, vsysName);

    // Matches security rule SR1
    Flow flowSR1 =
        Flow.builder()
            .setIngressNode(c.getHostname())
            // Arbitrary source port
            .setSrcPort(12345)
            .setDstPort(8642)
            .setIpProtocol(IpProtocol.TCP)
            .setIngressInterface(if1name)
            .setSrcIp(Ip.parse("10.0.1.2"))
            .setDstIp(Ip.parse("10.0.2.2"))
            .build();
    List<TraceTree> flowTraceSR1 =
        AclTracer.trace(
            if2OutgoingFilter,
            flowSR1,
            if1name,
            c.getIpAccessLists(),
            ImmutableMap.of(),
            ImmutableMap.of());

    // Matches security rule SR2
    Flow flowSR2 =
        flowSR1.toBuilder()
            .setDstPort(1)
            .setIpProtocol(IpProtocol.UDP)
            .setDstIp(Ip.parse("10.0.3.2"))
            .build();
    List<TraceTree> flowTraceSR2 =
        AclTracer.trace(
            if3OutgoingFilter,
            flowSR2,
            if1name,
            c.getIpAccessLists(),
            ImmutableMap.of(),
            ImmutableMap.of());

    // Flow matching SR1 security rule should generate a trace pointing to that rule
    assertThat(
        flowTraceSR1,
        contains(
            isTraceTree(
                if2OutgoingTe,
                isTraceTree(
                    intrazoneMatchRulesZ2Te,
                    isTraceTree(
                        matchSecurityRuleTraceElement("SR1", vsysName, filename),
                        isTraceTree(
                            matchSourceAddressTraceElement(),
                            isTraceTree(matchAddressAnyTraceElement())),
                        isTraceTree(
                            matchDestinationAddressTraceElement(),
                            isTraceTree(matchAddressAnyTraceElement())),
                        isTraceTree(
                            matchServiceApplicationDefaultTraceElement(),
                            isTraceTree(
                                matchApplicationObjectTraceElement(
                                    "OVERRIDE_APP", vsysName, filename),
                                isTraceTree(
                                    matchApplicationOverrideRuleTraceElement(
                                        "OVERRIDE_APP_RULE1", vsysName, filename),
                                    isTraceTree(
                                        matchSourceAddressTraceElement(),
                                        isTraceTree(matchAddressValueTraceElement("10.0.1.1/24"))),
                                    isTraceTree(
                                        matchDestinationAddressTraceElement(),
                                        isTraceTree(
                                            matchAddressObjectTraceElement(
                                                "ADDR2", vsysName, filename))),
                                    TraceTreeMatchers.hasTraceElement("Matched protocol TCP"),
                                    TraceTreeMatchers.hasTraceElement("Matched port")))))))));

    // Flow matching SR2 security rule should generate a trace pointing to that rule
    assertThat(
        flowTraceSR2,
        contains(
            isTraceTree(
                if3OutgoingTe,
                isTraceTree(
                    intrazoneMatchRulesZ3Te,
                    isTraceTree(
                        matchSecurityRuleTraceElement("SR2", vsysName, filename),
                        isTraceTree(
                            matchSourceAddressTraceElement(),
                            isTraceTree(matchAddressAnyTraceElement())),
                        isTraceTree(
                            matchDestinationAddressTraceElement(),
                            isTraceTree(matchAddressAnyTraceElement())),
                        isTraceTree(
                            matchBuiltInApplicationTraceElement("ssh"),
                            isTraceTree(
                                matchApplicationOverrideRuleTraceElement(
                                    "OVERRIDE_APP_RULE2", vsysName, filename),
                                isTraceTree(
                                    matchSourceAddressTraceElement(),
                                    isTraceTree(matchAddressAnyTraceElement())),
                                isTraceTree(
                                    matchDestinationAddressTraceElement(),
                                    isTraceTree(matchAddressAnyTraceElement())),
                                TraceTreeMatchers.hasTraceElement("Matched protocol UDP"),
                                TraceTreeMatchers.hasTraceElement("Matched port"))),
                        isTraceTree(matchServiceAnyTraceElement()))))));
  }

  @Test
  void testApplicationOverrideRuleInvalidWarnings() throws IOException {
    String hostname = "application-override-invalid";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    Warnings warn = ccae.getWarnings().get(hostname);

    assertThat(warn, hasRedFlag(hasText(containsString("No application set"))));
    assertThat(warn, hasRedFlag(hasText(containsString("No destination set"))));
    assertThat(warn, hasRedFlag(hasText(containsString("No source set"))));
    assertThat(warn, hasRedFlag(hasText(containsString("No from-zone set"))));
    assertThat(warn, hasRedFlag(hasText(containsString("No to-zone set"))));
    assertThat(warn, hasRedFlag(hasText(containsString("No port set"))));
    assertThat(warn, hasRedFlag(hasText(containsString("No protocol set"))));
  }

  @Test
  void testApplicationOverrideRuleExtraction() throws IOException {
    String hostname = "application-override-rule";
    PaloAltoConfiguration c = parsePaloAltoConfig(hostname);
    Vsys vsys = c.getVirtualSystems().get(DEFAULT_VSYS_NAME);
    Map<String, ApplicationOverrideRule> rules = vsys.getRulebase().getApplicationOverrideRules();
    String ruleName = "OVERRIDE_APP_RULE2";

    assertThat(rules.keySet(), hasItem(ruleName));
    ApplicationOverrideRule rule = rules.get(ruleName);

    assertThat(rule.getFrom(), contains("z1", "zone_undef"));
    assertThat(rule.getTo(), contains("z2", "z3"));
    assertThat(
        rule.getSource(),
        contains(
            new RuleEndpoint(IP_ADDRESS, "10.10.10.10"), new RuleEndpoint(REFERENCE, "ADDR1")));
    assertTrue(rule.getNegateSource());
    assertThat(
        rule.getDestination(),
        contains(
            new RuleEndpoint(IP_ADDRESS, "10.10.10.10"), new RuleEndpoint(REFERENCE, "ADDR2")));
    assertTrue(rule.getNegateDestination());
    assertThat(
        rule.getPort(),
        equalTo(IntegerSpace.unionOf(Range.closed(8642, 8643), Range.closed(8765, 8888))));
    assertThat(rule.getProtocol(), equalTo(ApplicationOverrideRule.Protocol.UDP));
    assertThat(
        rule.getApplication(), equalTo(new ApplicationOrApplicationGroupReference("APP_UNDEF")));
    assertThat(rule.getDescription(), equalTo("longish description"));
    assertThat(rule.getTags(), contains("TAG1", "TAG2"));
    assertTrue(rule.getDisabled());
  }

  /**
   * Test that structures in different Panorama namespaces are attached in the correct places for
   * managed devices.
   */
  @Test
  void testPanoramaNamespace() {
    String hostname = "panorama-namespace";
    String firewallId = "00000001";
    PaloAltoConfiguration c = parsePaloAltoConfig(hostname);
    List<PaloAltoConfiguration> managedDevices = c.getManagedConfigurations();
    // Should have a single managed device, firewall 1
    assertThat(managedDevices, iterableWithSize(1));
    PaloAltoConfiguration managedDevice = managedDevices.get(0);
    assertThat(managedDevice.getHostname(), equalTo(firewallId));

    Vsys panorama = managedDevice.getPanorama();
    Vsys shared = managedDevice.getShared();
    assertNotNull(panorama);
    assertNotNull(shared);

    // Shared Panorama objects should make it into the managed device's shared Vsys
    assertThat(shared.getAddressObjects(), hasKey("ADDRESS1"));
    assertThat(shared.getServices(), hasKey("SERVICE1"));
    assertThat(shared.getApplicationGroups(), hasKey("APPGROUP1"));

    // Device-group objects should make it into the managed device's Panorama Vsys
    // Note: this may change in the future
    assertThat(panorama.getAddressObjects(), hasKey("ADDRESS2"));
    assertThat(panorama.getServices(), hasKey("SERVICE2"));
    assertThat(panorama.getApplicationGroups(), hasKey("APPGROUP2"));
  }

  /**
   * Test that definitions and references are tracked for objects in different Panorama namespaces.
   */
  @Test
  void testPanoramaNamespaceReferences() throws IOException {
    String hostname = "panorama-namespace";
    String filename = "configs/" + hostname;

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    String addr1Name = computeObjectName(SHARED_VSYS_NAME, "ADDRESS1");
    String addr2Name = computeObjectName(PANORAMA_VSYS_NAME, "ADDRESS2");
    String service1Name = computeObjectName(SHARED_VSYS_NAME, "SERVICE1");
    String service2Name = computeObjectName(PANORAMA_VSYS_NAME, "SERVICE2");
    String appGroup1Name = computeObjectName(SHARED_VSYS_NAME, "APPGROUP1");
    String appGroup2Name = computeObjectName(PANORAMA_VSYS_NAME, "APPGROUP2");

    // Confirm structure definitions are tracked
    assertThat(ccae, hasDefinedStructure(filename, ADDRESS_OBJECT, addr1Name));
    assertThat(ccae, hasDefinedStructure(filename, ADDRESS_OBJECT, addr2Name));
    assertThat(ccae, hasDefinedStructure(filename, SERVICE, service1Name));
    assertThat(ccae, hasDefinedStructure(filename, SERVICE, service2Name));
    assertThat(ccae, hasDefinedStructure(filename, APPLICATION_GROUP, appGroup1Name));
    assertThat(ccae, hasDefinedStructure(filename, APPLICATION_GROUP, appGroup2Name));

    // Confirm structure references are tracked
    assertThat(ccae, hasNumReferrers(filename, ADDRESS_OBJECT, addr1Name, 1));
    assertThat(ccae, hasNumReferrers(filename, ADDRESS_OBJECT, addr2Name, 1));
    assertThat(ccae, hasNumReferrers(filename, SERVICE, service1Name, 1));
    assertThat(ccae, hasNumReferrers(filename, SERVICE, service2Name, 1));
    assertThat(ccae, hasNumReferrers(filename, APPLICATION_GROUP, appGroup1Name, 1));
    assertThat(ccae, hasNumReferrers(filename, APPLICATION_GROUP, appGroup2Name, 1));
  }

  // TODO: remove fake interfaces "vlan" and "tunnel" and associated bind dependencies
  @Test
  void testVlanTunnelUnits() {
    assertThrows(
        AssertionError.class,
        () -> {
          String hostname = "paloalto_vlan_tunnel_units";
          Configuration c = parseConfig(hostname);
          // Do not convert parents "tunnel" and "vlan", which are not real interfaces.
          assertThat(c.getAllInterfaces(), hasKeys("vlan.1", "tunnel.3"));
        });
  }

  @Test
  void testTunnelUnitIp() {
    String hostname = "paloalto_vlan_tunnel_units";
    Configuration c = parseConfig(hostname);
    // tunnel.3 has ip 169.254.0.1/30 and mtu 1427 configured; confirm both appear in the VI model.
    assertThat(
        c,
        hasInterface(
            "tunnel.3",
            hasAllAddresses(contains(ConcreteInterfaceAddress.parse("169.254.0.1/30")))));
    assertThat(c, hasInterface("tunnel.3", hasMtu(1427)));
  }

  @Test
  void testVlanUnitIp() {
    String hostname = "paloalto_vlan_tunnel_units";
    Configuration c = parseConfig(hostname);
    // vlan.1 has ip 10.0.0.1/24 and mtu 1500 configured; confirm both appear in the VI model.
    // The numeric suffix in vlan.1 should also surface as the SVI VLAN ID.
    assertThat(
        c,
        hasInterface(
            "vlan.1", hasAllAddresses(contains(ConcreteInterfaceAddress.parse("10.0.0.1/24")))));
    assertThat(c, hasInterface("vlan.1", hasMtu(1500)));
    assertThat(c, hasInterface("vlan.1", hasVlan(1)));
  }

  @Test
  void testLayer2AeBridgesToVlanUnit() {
    // ae1 is a layer2 trunk carrying VLAN 10 and 20 via tagged sub-interfaces
    // ae1.10 and ae1.20. vlan.10 and vlan.20 are SVIs for the matching VLANs.
    // The parent ae must be modeled as a TRUNK with allowedVlans = {10, 20} so
    // Batfish's L2 topology can bridge a tagged frame on ae1 to its SVI for L3
    // processing.
    String hostname = "paloalto_layer2_ae_svi";
    Configuration c = parseConfig(hostname);
    assertThat(c, hasInterface("ae1", isSwitchport()));
    assertThat(c, hasInterface("ae1", hasSwitchPortMode(SwitchportMode.TRUNK)));
    assertThat(
        c,
        hasInterface(
            "ae1",
            hasAllowedVlans(IntegerSpace.unionOf(IntegerSpace.of(10), IntegerSpace.of(20)))));
    assertThat(c, hasInterface("vlan.10", hasVlan(10)));
    assertThat(c, hasInterface("vlan.20", hasVlan(20)));
  }

  /**
   * End-to-end check that a packet on a PAN-OS layer2 ae trunk bridges to its matching {@code
   * vlan.X} SVI for L3 processing. Two PA devices: {@code pa_fw} has a layer2 ae1 carrying VLAN 10
   * (sub-interface ae1.10 tag 10) plus an SVI vlan.10 (10.0.10.1/24); {@code r1} has an aggregate
   * ae1 with a layer3 sub-interface ae1.10 tag 10 (10.0.10.2/24). The L1 link is ethernet1/1 ↔
   * ethernet1/1. We expect pa_fw.vlan.10 and r1.ae1.10 to land in the same broadcast domain and to
   * form a layer-3 edge.
   */
  @Test
  void testLayer2AeBridgesToVlanUnitL3() throws IOException {
    String snapshotName = "layer2_ae_trunk";
    String pa = "pa_fw";
    String r1 = "r1";
    String resourcePrefix = SNAPSHOTS_PREFIX + snapshotName;
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setLayer1TopologyPrefix(resourcePrefix)
                .setConfigurationFiles(resourcePrefix, ImmutableSet.of(pa, r1))
                .build(),
            _folder);
    batfish.loadConfigurations(batfish.getSnapshot());

    L3Adjacencies adjacencies =
        batfish.getTopologyProvider().getInitialL3Adjacencies(batfish.getSnapshot());
    NodeInterfacePair svi = NodeInterfacePair.of(pa, "vlan.10");
    NodeInterfacePair peer = NodeInterfacePair.of(r1, "ae1.10");
    assertTrue(adjacencies.inSameBroadcastDomain(svi, peer));

    Topology layer3Topology =
        batfish.getTopologyProvider().getInitialLayer3Topology(batfish.getSnapshot());
    Edge edge = Edge.of(pa, "vlan.10", r1, "ae1.10");
    assertThat(layer3Topology.getEdges(), containsInAnyOrder(edge, edge.reverse()));
  }

  @Test
  void testPanoramaRulebaseCopy() {
    String panoramaHostname = "panorama-rulebase-copy";
    PaloAltoConfiguration c = parsePaloAltoConfig(panoramaHostname);
    List<PaloAltoConfiguration> managedDevices = c.getManagedConfigurations();

    PaloAltoConfiguration fw = Iterables.getOnlyElement(managedDevices);
    Rulebase pre = fw.getPanorama().getPreRulebase();
    Rulebase post = fw.getPanorama().getPostRulebase();

    // Panorama rules are copied to the managed device
    assertThat(pre.getApplicationOverrideRules().keySet(), contains("PRE_APP"));
    assertThat(pre.getNatRules().keySet(), contains("PRE_NAT"));
    assertThat(pre.getSecurityRules().keySet(), contains("PRE_SEC"));
    assertThat(post.getApplicationOverrideRules().keySet(), contains("POST_APP"));
    assertThat(post.getNatRules().keySet(), contains("POST_NAT"));
    assertThat(post.getSecurityRules().keySet(), contains("POST_SEC"));
  }

  @Test
  void testPanoramaRulebaseReferences() throws IOException {
    String hostname = "panorama-rulebase-references";
    String filename = "configs/" + hostname;

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());

    String addrSrcName = computeObjectName(SHARED_VSYS_NAME, "SHARED_SRC");
    String addrDstName = computeObjectName(SHARED_VSYS_NAME, "SHARED_DST");
    String addrIpSrcName = computeObjectName(SHARED_VSYS_NAME, "11.11.11.11");
    String addrIpDstName = computeObjectName(SHARED_VSYS_NAME, "12.12.12.12");
    String serviceName = computeObjectName(SHARED_VSYS_NAME, "SHARED_SERVICE");
    String appGroupName = computeObjectName(SHARED_VSYS_NAME, "SHARED_APP_GRP");

    // Confirm structure references are tracked
    assertThat(ccae, hasNumReferrers(filename, ADDRESS_OBJECT, addrSrcName, 3));
    assertThat(ccae, hasNumReferrers(filename, ADDRESS_OBJECT, addrDstName, 3));
    assertThat(ccae, hasNumReferrers(filename, ADDRESS_OBJECT, addrIpSrcName, 3));
    assertThat(ccae, hasNumReferrers(filename, ADDRESS_OBJECT, addrIpDstName, 3));
    assertThat(ccae, hasNumReferrers(filename, ADDRESS_OBJECT, addrDstName, 3));
    assertThat(ccae, hasNumReferrers(filename, SERVICE, serviceName, 1));
    assertThat(ccae, hasNumReferrers(filename, APPLICATION_GROUP, appGroupName, 1));
  }

  @Test
  void testAddressObjectNexthop() throws IOException {
    String hostname = "address-object-nexthop";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);

    // Static route with address object as nexthop should resolve to the IP in the object
    assertThat(
        c,
        hasVrf(
            "BGP",
            hasStaticRoutes(
                hasItem(allOf(hasPrefix(Prefix.ZERO), hasNextHopIp(Ip.parse("10.10.10.1")))))));

    // Static route with literal IP should still work
    assertThat(
        c,
        hasVrf(
            "BGP",
            hasStaticRoutes(
                hasItem(
                    allOf(
                        hasPrefix(Prefix.strict("192.168.1.0/24")),
                        hasNextHopIp(Ip.parse("192.168.2.1")))))));

    // Static route with address object defined AFTER the route - order shouldn't matter
    assertThat(
        c,
        hasVrf(
            "BGP",
            hasStaticRoutes(
                hasItem(
                    allOf(
                        hasPrefix(Prefix.strict("172.16.0.0/16")),
                        hasNextHopIp(Ip.parse("10.20.20.1")))))));

    // BGP peer with address object as peer-address should resolve to the IP in the object
    assertThat(c, hasVrf("BGP", hasBgpProcess(any(BgpProcess.class))));
    BgpProcess proc = c.getVrfs().get("BGP").getBgpProcess();
    assertThat(
        proc.getActiveNeighbors().keySet(),
        containsInAnyOrder(Ip.parse("5.4.3.2"), Ip.parse("6.5.4.3")));
    BgpActivePeerConfig bgpPeer = proc.getActiveNeighbors().get(Ip.parse("5.4.3.2"));
    assertThat(bgpPeer.getDescription(), equalTo("PEER"));

    // BGP peer with an interface-subnet-masked (/29) address object as local-address ip should
    // resolve to the object's host IP (10.0.0.1), ignoring the mask.
    BgpActivePeerConfig bgpPeer2 = proc.getActiveNeighbors().get(Ip.parse("6.5.4.3"));
    assertThat(bgpPeer2.getDescription(), equalTo("PEER2"));
    assertThat(bgpPeer2.getLocalIp(), equalTo(Ip.parse("10.0.0.1")));

    // Verify structure references
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    String filename = "configs/" + hostname;

    // NEXTHOP-OBJ should be referenced by static route
    assertThat(
        ccae,
        hasReferencedStructure(
            filename,
            PaloAltoStructureType.ADDRESS_OBJECT,
            computeObjectName(DEFAULT_VSYS_NAME, "NEXTHOP-OBJ"),
            STATIC_ROUTE_NEXTHOP_IP));

    // PEER-OBJ should be referenced by BGP peer
    assertThat(
        ccae,
        hasReferencedStructure(
            filename,
            PaloAltoStructureType.ADDRESS_OBJECT,
            computeObjectName(DEFAULT_VSYS_NAME, "PEER-OBJ"),
            BGP_PEER_ADDRESS));

    // LOCAL-MASKED should be referenced by BGP peer local-address ip
    assertThat(
        ccae,
        hasReferencedStructure(
            filename,
            PaloAltoStructureType.ADDRESS_OBJECT,
            computeObjectName(DEFAULT_VSYS_NAME, "LOCAL-MASKED"),
            BGP_PEER_LOCAL_ADDRESS_IP));
  }

  @Test
  void testAddressObjectNexthopWarnings() throws IOException {
    String hostname = "address-object-nexthop-warnings";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);

    // Routes with invalid nexthops should not be converted
    assertThat(c, hasVrf("VR", hasStaticRoutes(empty())));

    // Verify warnings are generated for unresolved references
    Warnings warnings =
        batfish
            .loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot())
            .getWarnings()
            .get(hostname);
    assertThat(
        warnings,
        hasRedFlag(hasText(containsString("Could not resolve address reference: UNDEFINED-OBJ"))));
    assertThat(
        warnings,
        hasRedFlag(hasText(containsString("NEXTHOP-NETMASK' is not a valid host address"))));
  }

  @Test
  void testLogicalRouterBgp() throws IOException {
    String hostname = "logical-router-bgp";
    PaloAltoConfiguration vc = parseNestedConfig(hostname);
    assertThat(vc.getWarnings().getParseWarnings(), empty());

    VirtualRouter lr = vc.getLogicalRouters().get("LR1");
    assertThat(lr, notNullValue());
    assertThat(lr.getBgp(), notNullValue());
    assertThat(lr.getBgp().getRoutingOptions().getAsFormat(), equalTo(AsFormat.FOUR_BYTE_AS));

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    assertThat(c.getVrfs(), not(hasKey(NULL_VRF_NAME)));
    assertThat(c.getAllInterfaces().get("ethernet1/1").getVrfName(), equalTo("LR1"));

    BgpProcess proc = c.getVrfs().get("LR1").getBgpProcess();
    assertThat(proc, notNullValue());
    assertThat(proc, hasRouterId(Ip.parse("10.0.1.1")));
    assertThat(proc.getEbgpAdminCost(), equalTo(20));
    assertThat(proc.getIbgpAdminCost(), equalTo(200));
    assertThat(proc.getLocalAdminCost(), equalTo(20));
    assertThat(proc.getActiveNeighbors().keySet(), contains(Ip.parse("10.0.1.2")));
    BgpActivePeerConfig peer = proc.getActiveNeighbors().get(Ip.parse("10.0.1.2"));
    assertThat(peer.getDescription(), equalTo("PEER1"));
    assertThat(peer.getGroup(), equalTo("PG1"));
    assertThat(peer.getLocalAs(), equalTo(65001L));
    assertThat(peer.getRemoteAsns(), equalTo(LongSpace.of(65002L)));
    assertThat(peer.getLocalIp(), equalTo(Ip.parse("10.0.1.1")));
    assertTrue(peer.getEbgpMultihop());

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    String filename = "configs/" + hostname;
    assertThat(ccae, hasDefinedStructure(filename, PaloAltoStructureType.LOGICAL_ROUTER, "LR1"));
    assertThat(
        ccae,
        hasReferencedStructure(
            filename,
            PaloAltoStructureType.LOGICAL_ROUTER,
            "LR1",
            PaloAltoStructureUsage.VSYS_IMPORT_LOGICAL_ROUTER));
  }

  @Test
  void testLogicalRouterAdvertiseNetwork() throws IOException {
    String hostname = "logical-router-advertise-network";
    PaloAltoConfiguration vc = parseNestedConfig(hostname);
    assertThat(
        vc.getWarnings().getParseWarnings(), contains(hasComment(containsString("ospf-inter"))));

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    assertTrue(c.getExportBgpFromBgpRib());
    BgpProcess proc = c.getVrfs().get("LR1").getBgpProcess();
    assertThat(proc, notNullValue());
    assertThat(proc.getEbgpAdminCost(), equalTo(20));
    assertThat(proc.getIbgpAdminCost(), equalTo(200));
    assertThat(proc.getLocalAdminCost(), equalTo(150));

    // always-advertise-network-route defaults to yes: 10.10.10.0/24 is originated unconditionally
    // even though it is not in the main RIB; 10.10.20.0/24 has unicast no and is not originated.
    assertThat(proc.getUnconditionalNetworkStatements(), contains(Prefix.parse("10.10.10.0/24")));
    assertThat(proc.getMainRibIndependentNetworkPolicy(), notNullValue());
    assertThat(proc.getRedistributionPolicy(), nullValue());

    batfish.computeDataPlane(batfish.getSnapshot());
    DataPlane dp = batfish.loadDataPlane(batfish.getSnapshot());
    Bgpv4Route originated = Iterables.getOnlyElement(dp.getBgpRoutes().get(hostname, "LR1"));
    assertThat(
        originated,
        isBgpv4RouteThat(allOf(hasPrefix(Prefix.parse("10.10.10.0/24")), hasOriginType(IGP))));
    assertThat(originated.getOriginMechanism(), equalTo(OriginMechanism.NETWORK));
  }

  @Test
  void testLogicalRouterAdvertiseNetworkNo() throws IOException {
    String hostname = "logical-router-advertise-network-no";
    PaloAltoConfiguration vc = parseNestedConfig(hostname);
    assertThat(vc.getWarnings().getParseWarnings(), empty());
    assertThat(
        vc.getLogicalRouters().get("LR1").getBgp().getAlwaysAdvertiseNetworkRoute(),
        equalTo(false));

    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    BgpProcess proc = c.getVrfs().get("LR1").getBgpProcess();
    assertThat(proc, notNullValue());
    assertThat(proc.getUnconditionalNetworkStatements(), empty());
    assertThat(proc.getMainRibIndependentNetworkPolicy(), nullValue());
    assertThat(proc.getRedistributionPolicy(), equalTo("~BGP_COMMON_EXPORT_POLICY:LR1~"));

    // 10.10.10.0/24 is not in the main RIB, so with always-advertise-network-route no it is not
    // originated.
    batfish.computeDataPlane(batfish.getSnapshot());
    DataPlane dp = batfish.loadDataPlane(batfish.getSnapshot());
    assertThat(dp.getBgpRoutes().get(hostname, "LR1"), empty());

    // Exact-match behavior is preserved when a matching route is present in the main RIB.
    RoutingPolicy commonExportPolicy = c.getRoutingPolicies().get("~BGP_COMMON_EXPORT_POLICY:LR1~");
    assertThat(commonExportPolicy, notNullValue());

    org.batfish.datamodel.StaticRoute.Builder srb =
        org.batfish.datamodel.StaticRoute.testBuilder()
            .setNetwork(Prefix.parse("10.10.10.0/24"))
            .setAdmin(10)
            .setMetric(0L);
    Bgpv4Route.Builder bgpBuilder = Bgpv4Route.testBuilder();
    assertTrue(commonExportPolicy.process(srb.build(), bgpBuilder, Direction.OUT));
    assertThat(bgpBuilder.getOriginType(), equalTo(IGP));

    ConnectedRoute connected =
        ConnectedRoute.builder()
            .setNetwork(Prefix.parse("10.10.10.0/24"))
            .setNextHopInterface("ethernet1/1")
            .build();
    assertTrue(commonExportPolicy.process(connected, Bgpv4Route.testBuilder(), Direction.OUT));

    // More-specific and unrelated prefixes are rejected.
    assertFalse(
        commonExportPolicy.process(
            srb.setNetwork(Prefix.parse("10.10.10.0/25")).build(),
            Bgpv4Route.testBuilder(),
            Direction.OUT));
    assertFalse(
        commonExportPolicy.process(
            srb.setNetwork(Prefix.parse("10.10.99.0/24")).build(),
            Bgpv4Route.testBuilder(),
            Direction.OUT));
  }

  @Test
  void testLogicalRouterNextLr() throws IOException {
    String hostname = "logical-router-next-lr";
    Batfish batfish = getBatfishForConfigurationNames(hostname);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    assertThat(
        c,
        hasVrf(
            "LR1",
            hasStaticRoutes(
                contains(
                    allOf(
                        hasPrefix(Prefix.parse("10.2.0.0/24")),
                        hasNextHop(NextHopVrf.of("LR2")),
                        hasAdministrativeCost(15),
                        hasMetric(10L))))));

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    assertThat(
        ccae,
        hasReferencedStructure(
            "configs/" + hostname,
            PaloAltoStructureType.LOGICAL_ROUTER,
            "LR2",
            PaloAltoStructureUsage.STATIC_ROUTE_NEXT_LR));
    assertThat(
        ccae,
        hasUndefinedReference(
            "configs/" + hostname, PaloAltoStructureType.LOGICAL_ROUTER, "NO_SUCH_LR"));
    Warnings warnings = ccae.getWarnings().get(hostname);
    assertThat(
        warnings.getRedFlagWarnings().stream()
            .map(Warning::getText)
            .collect(ImmutableList.toImmutableList()),
        containsInAnyOrder(
            "Cannot convert static route to-missing, as its next-lr 'NO_SUCH_LR' is not a"
                + " logical-router.",
            "Cannot convert static route to-self, as its next-lr 'LR1' is its own"
                + " logical-router."));
  }

  @Test
  void testLogicalRouterLongNames() {
    String hostname = "logical-router-long-names";
    String pg63 = "pg-" + "a".repeat(60);
    String peer63 = "pr-" + "b".repeat(60);
    String pg64 = "pg-" + "c".repeat(61);
    String peer64 = "pr-" + "d".repeat(61);

    PaloAltoConfiguration vc = parseNestedConfig(hostname);
    BgpVr bgp = vc.getLogicalRouters().get("LR1").getBgp();
    assertThat(bgp.getPeerGroups().keySet(), contains(pg63));
    assertThat(bgp.getPeerGroups().get(pg63).getPeers().keySet(), contains(peer63));
    assertThat(
        vc.getWarnings().getParseWarnings(),
        hasItem(
            hasComment(
                containsString(
                    "Expected bgp peer-group with length in range 1-63, but got '" + pg64 + "'"))));
    assertThat(
        vc.getWarnings().getParseWarnings(),
        hasItem(
            hasComment(
                containsString(
                    "Expected bgp peer with length in range 1-63, but got '" + peer64 + "'"))));

    Configuration c = parseConfig(hostname);
    BgpProcess proc = c.getVrfs().get("LR1").getBgpProcess();
    assertThat(proc.getActiveNeighbors().keySet(), contains(Ip.parse("10.0.1.2")));
  }

  @Test
  void testVirtualRouterBgpLimits() {
    String hostname = "virtual-router-bgp-limits";
    String peer32 = "peer-" + "x".repeat(27);

    PaloAltoConfiguration vc = parseNestedConfig(hostname);
    BgpVr bgp = vc.getVirtualRouters().get("VR1").getBgp();
    assertThat(bgp.getRoutingOptions().getAsFormat(), equalTo(AsFormat.TWO_BYTE_AS));
    assertThat(bgp.getLocalAs(), nullValue());
    assertThat(bgp.getPeerGroups().get("PG1").getPeers(), anEmptyMap());
    assertThat(
        vc.getWarnings().getParseWarnings(),
        hasItem(
            hasComment(
                containsString(
                    "Expected 2-byte BGP AS number in range 1-65535, but got '4200000001'"))));
    assertThat(
        vc.getWarnings().getParseWarnings(),
        hasItem(
            hasComment(
                containsString(
                    "Expected bgp peer with length in range 1-31, but got '" + peer32 + "'"))));
  }

  @Test
  void testLogicalRouter4ByteAsn() {
    Configuration c = parseConfig("logical-router-4byte-asn");
    BgpProcess proc = c.getVrfs().get("LR1").getBgpProcess();
    assertThat(proc, notNullValue());
    BgpActivePeerConfig peer = proc.getActiveNeighbors().get(Ip.parse("10.0.1.2"));
    assertThat(peer, notNullValue());
    assertThat(peer.getLocalAs(), equalTo(4200000001L));
    assertThat(peer.getRemoteAsns(), equalTo(LongSpace.of(4200000002L)));
  }

  @Test
  void testLogicalRouterNondefaultVrf() {
    String hostname = "logical-router-nondefault-vrf";
    PaloAltoConfiguration vc = parseNestedConfig(hostname);
    assertThat(vc.getLogicalRouters().keySet(), contains("LR1:tenantA"));
    assertThat(
        vc.getWarnings().getParseWarnings(), contains(hasComment(containsString("LR1:tenantA"))));

    Configuration c = parseConfig(hostname);
    assertThat(c.getVrfs().keySet(), contains("LR1:tenantA"));
    assertThat(c.getAllInterfaces().get("ethernet1/1").getVrfName(), equalTo("LR1:tenantA"));
  }

  @Test
  void testLogicalRouterEngineSelection() throws IOException {
    {
      String hostname = "logical-router-engine-on";
      Batfish batfish = getBatfishForConfigurationNames(hostname);
      Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
      assertThat(c.getVrfs().keySet(), contains("LR1"));
      assertThat(c.getAllInterfaces().get("ethernet1/1").getVrfName(), equalTo("LR1"));
      Warnings warnings =
          batfish
              .loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot())
              .getWarnings()
              .get(hostname);
      assertThat(warnings, hasRedFlag(hasText(containsString("Ignoring virtual-router stanzas"))));
    }
    {
      String hostname = "logical-router-engine-off";
      Batfish batfish = getBatfishForConfigurationNames(hostname);
      Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
      assertThat(c.getVrfs().keySet(), contains("VR1"));
      assertThat(c.getAllInterfaces().get("ethernet1/1").getVrfName(), equalTo("VR1"));
      Warnings warnings =
          batfish
              .loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot())
              .getWarnings()
              .get(hostname);
      assertThat(warnings, hasRedFlag(hasText(containsString("Ignoring logical-router stanzas"))));
    }
  }

  @Test
  void testLogicalRouterRoutingProfile() {
    String hostname = "logical-router-routing-profile";
    PaloAltoConfiguration vc = parseNestedConfig(hostname);
    List<ParseWarning> parseWarnings = vc.getWarnings().getParseWarnings();
    assertThat(parseWarnings, not(hasItem(hasComment("This syntax is unrecognized"))));
    assertThat(
        parseWarnings,
        hasItem(hasComment(containsString("address-family profile 'AF-PROF' is not applied"))));
    assertThat(
        parseWarnings,
        hasItem(hasComment(containsString("filtering-profile 'FP-PROF' is not applied"))));
    assertThat(
        parseWarnings,
        hasItem(hasComment(containsString("timer-profile 'TIMER-PROF' is not applied"))));
    assertThat(
        parseWarnings,
        hasItem(hasComment(containsString("redistribution-profile 'REDIST-PROF' is not applied"))));
    assertThat(
        parseWarnings,
        hasItem(hasComment(containsString("OSPF under logical-router is currently ignored"))));
    assertThat(vc.getLogicalRouters().get("LR1").getOspf(), nullValue());

    Configuration c = parseConfig(hostname);
    Vrf vrf = c.getVrfs().get("LR1");
    assertThat(vrf, notNullValue());
    assertThat(vrf.getOspfProcesses(), anEmptyMap());
    assertThat(vrf.getBgpProcess(), notNullValue());
    assertThat(vrf.getBgpProcess().getActiveNeighbors().keySet(), contains(Ip.parse("10.0.1.2")));
    assertThat(c.getRoutingPolicies(), not(hasKey("RM-IN")));
    assertThat(c.getRoutingPolicies(), not(hasKey("RM-OUT")));
    assertNull(
        vrf.getBgpProcess()
            .getActiveNeighbors()
            .get(Ip.parse("10.0.1.2"))
            .getIpv4UnicastAddressFamily()
            .getImportPolicy());
  }

  @Test
  void testLogicalRouterRouteMaps122() throws IOException {
    String configName = "logical-router-route-maps-12-2";
    String hostname = "lr-route-maps";
    PaloAltoConfiguration vc = parsePaloAltoConfig(configName);
    List<ParseWarning> parseWarnings = vc.getWarnings().getParseWarnings();
    assertThat(parseWarnings, not(hasItem(hasComment("This syntax is unrecognized"))));

    BgpVr bgp = vc.getLogicalRouters().get("LR1").getBgp();
    assertThat(bgp, notNullValue());
    assertThat(bgp.getIpv4RedistributionProfile(), equalTo("RP-CONNECTED"));
    assertThat(bgp.getPeerGroups().get("PG1").getIpv4FilteringProfile(), equalTo("FP-PEER"));

    Batfish batfish = getBatfishForConfigurationNames(configName);
    Configuration c = batfish.loadConfigurations(batfish.getSnapshot()).get(hostname);
    Vrf vrf = c.getVrfs().get("LR1");
    assertThat(vrf, notNullValue());
    BgpProcess proc = vrf.getBgpProcess();
    assertThat(proc, notNullValue());
    assertThat(proc.getActiveNeighbors().keySet(), contains(Ip.parse("192.0.2.2")));
    assertThat(c.getRoutingPolicies(), not(hasKey("RM-IN")));
    assertThat(c.getRoutingPolicies(), not(hasKey("RM-OUT")));
    assertThat(c.getRoutingPolicies(), not(hasKey("RM-REDIST")));
    assertNull(
        proc.getActiveNeighbors()
            .get(Ip.parse("192.0.2.2"))
            .getIpv4UnicastAddressFamily()
            .getImportPolicy());

    Warnings warnings =
        batfish
            .loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot())
            .getWarnings()
            .get(hostname);
    assertThat(
        warnings.getRedFlagWarnings().stream()
            .map(Warning::getText)
            .collect(ImmutableList.toImmutableList()),
        containsInAnyOrder(
            "Logical-router 'LR1' vrf 'default' BGP: redistribution-profile 'RP-CONNECTED' is not"
                + " applied",
            "Logical-router 'LR1' vrf 'default' BGP peer 'PEER1': filtering-profile 'FP-PEER' is"
                + " not applied"));
  }

  @Test
  void testLogicalRouterAdminDistanceDefaultsAndRange() {
    String lrText =
        String.join(
                "\n",
                "set deviceconfig system hostname lr-ad",
                "set deviceconfig setting advance-routing yes",
                "set network logical-router LR1 vrf default bgp enable yes",
                "set network logical-router LR1 vrf default bgp router-id 10.0.0.1",
                "set network logical-router LR1 vrf default bgp local-as 65001",
                "set network logical-router LR2 vrf default admin-dists bgp-external 1",
                "set network logical-router LR2 vrf default admin-dists bgp-local 255",
                "set network logical-router LR2 vrf default admin-dists static 0",
                "set network logical-router LR2 vrf default bgp enable yes",
                "set network logical-router LR2 vrf default bgp router-id 10.0.0.2",
                "set network logical-router LR2 vrf default bgp local-as 65002")
            + "\n";
    PaloAltoConfiguration lrVc = parsePaloAltoConfigText(lrText, "lr-ad");
    assertThat(
        lrVc.getWarnings().getParseWarnings(),
        contains(hasComment("Expected admin-dist in range 1-255, but got '0'")));
    Configuration lrConfig = lrVc.toVendorIndependentConfigurations().get(0);
    BgpProcess lr1Bgp = lrConfig.getVrfs().get("LR1").getBgpProcess();
    assertThat(lr1Bgp.getEbgpAdminCost(), equalTo(20));
    assertThat(lr1Bgp.getIbgpAdminCost(), equalTo(200));
    assertThat(lr1Bgp.getLocalAdminCost(), equalTo(20));
    BgpProcess lr2Bgp = lrConfig.getVrfs().get("LR2").getBgpProcess();
    assertThat(lr2Bgp.getEbgpAdminCost(), equalTo(1));
    assertThat(lr2Bgp.getLocalAdminCost(), equalTo(255));

    String vrText =
        String.join(
                "\n",
                "set deviceconfig system hostname vr-ad",
                "set network virtual-router VR1 protocol bgp enable yes",
                "set network virtual-router VR1 protocol bgp router-id 10.0.0.1",
                "set network virtual-router VR1 protocol bgp local-as 65001",
                "set network virtual-router VR2 admin-dists ebgp 1",
                "set network virtual-router VR2 admin-dists ibgp 255")
            + "\n";
    PaloAltoConfiguration vrVc = parsePaloAltoConfigText(vrText, "vr-ad");
    assertThat(
        vrVc.getWarnings().getParseWarnings(),
        contains(
            hasComment("Expected admin-dist in range 10-240, but got '1'"),
            hasComment("Expected admin-dist in range 10-240, but got '255'")));
    Configuration vrConfig = vrVc.toVendorIndependentConfigurations().get(0);
    BgpProcess vr1Bgp = vrConfig.getVrfs().get("VR1").getBgpProcess();
    assertThat(vr1Bgp.getEbgpAdminCost(), equalTo(21));
    assertThat(vr1Bgp.getIbgpAdminCost(), equalTo(200));
    assertThat(vr1Bgp.getLocalAdminCost(), equalTo(200));
  }

  @Test
  void testLogicalRouterBgpDefaultEnable() {
    String hostname = "logical-router-bgp-default-enable";
    PaloAltoConfiguration vc = parseNestedConfig(hostname);
    assertThat(
        vc.getWarnings().getParseWarnings(),
        not(hasItem(hasComment("This syntax is unrecognized"))));

    VirtualRouter lr = vc.getLogicalRouters().get("default");
    assertThat(lr, notNullValue());
    BgpVr bgp = lr.getBgp();
    assertThat(bgp, notNullValue());

    BgpPeerGroup pgDefault = bgp.getPeerGroups().get("PG_DEFAULT");
    assertThat(pgDefault, notNullValue());
    assertTrue(pgDefault.getEnable());
    BgpPeer peerDefault = pgDefault.getPeers().get("PEER_DEFAULT");
    assertThat(peerDefault, notNullValue());
    assertTrue(peerDefault.getEnable());
    BgpPeer peerDisabled = pgDefault.getPeers().get("PEER_DISABLED");
    assertThat(peerDisabled, notNullValue());
    assertFalse(peerDisabled.getEnable());

    BgpPeerGroup pgDisabled = bgp.getPeerGroups().get("PG_DISABLED");
    assertThat(pgDisabled, notNullValue());
    assertFalse(pgDisabled.getEnable());
    BgpPeer peerInDisabledPg = pgDisabled.getPeers().get("PEER_IN_DISABLED_PG");
    assertThat(peerInDisabledPg, notNullValue());
    assertFalse(peerInDisabledPg.getEnable());
    BgpPeer defaultPeerInDisabledPg = pgDisabled.getPeers().get("PEER_DEFAULT_IN_DISABLED_PG");
    assertThat(defaultPeerInDisabledPg, notNullValue());
    assertTrue(defaultPeerInDisabledPg.getEnable());

    Configuration c = parseConfig(hostname);
    Vrf vrf = c.getVrfs().get("default");
    assertThat(vrf, notNullValue());
    BgpProcess proc = vrf.getBgpProcess();
    assertThat(proc, notNullValue());
    assertThat(proc.getActiveNeighbors().keySet(), contains(Ip.parse("10.0.1.2")));
    BgpActivePeerConfig peer = proc.getActiveNeighbors().get(Ip.parse("10.0.1.2"));
    assertThat(peer.getDescription(), equalTo("PEER_DEFAULT"));
    assertThat(peer.getGroup(), equalTo("PG_DEFAULT"));
    assertThat(peer.getLocalAs(), equalTo(65001L));
    assertThat(peer.getRemoteAsns(), equalTo(LongSpace.of(65002L)));
    assertThat(peer.getLocalIp(), equalTo(Ip.parse("10.0.1.1")));
  }
}
