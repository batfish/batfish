package org.batfish.representation.palo_alto;

import static org.batfish.common.matchers.WarningMatchers.hasText;
import static org.batfish.common.matchers.WarningsMatchers.hasRedFlag;
import static org.batfish.datamodel.ExprAclLine.accepting;
import static org.batfish.datamodel.Names.zoneToZoneFilter;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchDst;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchSrc;
import static org.batfish.datamodel.matchers.AclLineMatchers.hasTraceElement;
import static org.batfish.datamodel.matchers.IpAccessListMatchers.accepts;
import static org.batfish.datamodel.matchers.IpAccessListMatchers.rejects;
import static org.batfish.datamodel.matchers.IpAccessListMatchers.rejectsByDefault;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.DEFAULT_VSYS_NAME;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.REFERENCE_IN_VSYS;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.applyVsysObjects;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.checkIntrazoneValidityAndWarn;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.computeObjectName;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.deviceBindingAndIdCompatible;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.generateCrossZoneCalls;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.generateCrossZoneCallsFromExternal;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.generateCrossZoneCallsFromLayer3;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.generateDoubleCrossZoneCalls;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.generateInterVsysCrossZoneCalls;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.generateOutgoingFilter;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.generateSgSgLines;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.generateSharedGatewayOutgoingFilter;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.generateVsysSharedGatewayCalls;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.getTraceElementForAppReference;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.securityRuleApplies;
import static org.batfish.representation.palo_alto.PaloAltoConfiguration.unexpectedUnboundedCustomUrlWildcard;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.matchApplicationGroupTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.matchApplicationObjectTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.matchBuiltInApplicationTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.zoneToZoneMatchTraceElement;
import static org.batfish.representation.palo_alto.PaloAltoTraceElementCreators.zoneToZoneRejectTraceElement;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.common.Warning;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.Flow;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.IpAccessList;
import org.batfish.datamodel.IpProtocol;
import org.batfish.datamodel.NamedPort;
import org.batfish.datamodel.NetworkFactory;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.route.nh.NextHopIp;
import org.batfish.representation.palo_alto.SecurityRule.RuleType;
import org.batfish.representation.palo_alto.Zone.Type;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Test of {@link PaloAltoConfiguration}. */
@ParametersAreNonnullByDefault
final class PaloAltoConfigurationTest {

  private static final Ip DST_IP = Ip.parse("10.0.2.2");
  private static final String EXTERNAL_FROM_ZONE_NAME = "externalFromZone";
  private static final String EXTERNAL_TO_ZONE_NAME = "externalToZone";
  private static final String EXTERNAL_VSYS_NAME = "externalVsys";
  private static final String FROM_ZONE_NAME = "fromZone";
  private static final String SRC_INTERFACE_NAME = "srcInterface";
  private static final Ip SRC_IP = Ip.parse("10.0.1.2");
  private static final String TO_ZONE_NAME = "toZone";
  private static final String VSYS_NAME = "vsys";
  private NetworkFactory _nf;

  private @Nonnull Flow createFlow(Ip srcIp, Ip dstIp, String ingressInterface) {
    return Flow.builder()
        .setSrcIp(srcIp)
        .setDstIp(dstIp)
        .setIngressInterface(ingressInterface)
        .setIngressNode("dummy")
        .setIpProtocol(IpProtocol.TCP) // arbitrary
        .setSrcPort(NamedPort.EPHEMERAL_LOWEST.number())
        .setDstPort(NamedPort.SSH.number()) // arbitrary
        .build();
  }

  private @Nonnull Map<String, IpAccessList> createInterVsysCrossZoneFilters() {
    String externalVsysCrossZoneFilterName =
        zoneToZoneFilter(
            computeObjectName(EXTERNAL_VSYS_NAME, EXTERNAL_FROM_ZONE_NAME),
            computeObjectName(EXTERNAL_VSYS_NAME, EXTERNAL_TO_ZONE_NAME));
    String crossZoneFilterName =
        zoneToZoneFilter(
            computeObjectName(VSYS_NAME, FROM_ZONE_NAME),
            computeObjectName(VSYS_NAME, TO_ZONE_NAME));

    IpAccessList externalVsysCrossZoneFilter =
        IpAccessList.builder()
            .setLines(ImmutableList.of(accepting(matchSrc(SRC_IP))))
            .setName(externalVsysCrossZoneFilterName)
            .build();
    IpAccessList crossZoneFilter =
        IpAccessList.builder()
            .setLines(ImmutableList.of(accepting(matchDst(DST_IP))))
            .setName(externalVsysCrossZoneFilterName)
            .build();
    return ImmutableMap.of(
        externalVsysCrossZoneFilterName,
        externalVsysCrossZoneFilter,
        crossZoneFilterName,
        crossZoneFilter);
  }

  private @Nonnull Map<String, IpAccessList> createIntraVsysCrossZoneFilters() {
    String crossZoneFilterName =
        zoneToZoneFilter(
            computeObjectName(VSYS_NAME, FROM_ZONE_NAME),
            computeObjectName(VSYS_NAME, TO_ZONE_NAME));

    IpAccessList crossZoneFilter =
        IpAccessList.builder()
            .setLines(ImmutableList.of(accepting(matchDst(DST_IP))))
            .setName(crossZoneFilterName)
            .build();
    return ImmutableMap.of(crossZoneFilterName, crossZoneFilter);
  }

  @BeforeEach
  void setup() {
    _nf = new NetworkFactory();
  }

  @Test
  void testGenerateCrossZoneCallsExternal() {
    Vsys vsys = new Vsys(VSYS_NAME);
    Zone fromZone = new Zone(FROM_ZONE_NAME, vsys);
    fromZone.setType(Type.EXTERNAL);
    fromZone.getExternalNames().add(EXTERNAL_VSYS_NAME);
    vsys.getZones().put(FROM_ZONE_NAME, fromZone);

    Vsys externalVsys = new Vsys(EXTERNAL_VSYS_NAME);
    Zone externalFromZone = new Zone(EXTERNAL_FROM_ZONE_NAME, externalVsys);
    externalFromZone.setType(Type.LAYER3);
    externalFromZone.getInterfaceNames().add(SRC_INTERFACE_NAME);
    externalVsys.getZones().put(EXTERNAL_FROM_ZONE_NAME, externalFromZone);
    Zone externalToZone = new Zone(EXTERNAL_TO_ZONE_NAME, externalVsys);
    externalToZone.setType(Type.EXTERNAL);
    externalToZone.getExternalNames().add(VSYS_NAME);
    externalVsys.getZones().put(EXTERNAL_TO_ZONE_NAME, externalToZone);

    IpAccessList generatedFilter =
        _nf.aclBuilder()
            .setLines(
                generateCrossZoneCalls(
                        fromZone,
                        new Zone(TO_ZONE_NAME, vsys),
                        ImmutableList.of(),
                        ImmutableList.of(externalVsys, vsys))
                    .collect(ImmutableList.toImmutableList()))
            .build();

    // Valid, so should accept inter-vsys flow
    assertThat(
        generatedFilter,
        accepts(
            createFlow(SRC_IP, DST_IP, SRC_INTERFACE_NAME),
            SRC_INTERFACE_NAME,
            createInterVsysCrossZoneFilters(),
            ImmutableMap.of()));
  }

  @Test
  void testGenerateCrossZoneCallsFromExternal() {
    Vsys vsys = new Vsys(VSYS_NAME);
    Zone fromZone = new Zone(FROM_ZONE_NAME, vsys);
    fromZone.setType(Type.EXTERNAL);
    fromZone.getExternalNames().add(EXTERNAL_VSYS_NAME);
    vsys.getZones().put(FROM_ZONE_NAME, fromZone);

    Vsys externalVsys = new Vsys(EXTERNAL_VSYS_NAME);
    Zone externalFromZone = new Zone(EXTERNAL_FROM_ZONE_NAME, externalVsys);
    externalFromZone.setType(Type.LAYER3);
    externalFromZone.getInterfaceNames().add(SRC_INTERFACE_NAME);
    externalVsys.getZones().put(EXTERNAL_FROM_ZONE_NAME, externalFromZone);
    Zone externalToZone = new Zone(EXTERNAL_TO_ZONE_NAME, externalVsys);
    externalToZone.setType(Type.EXTERNAL);
    externalToZone.getExternalNames().add(VSYS_NAME);
    externalVsys.getZones().put(EXTERNAL_TO_ZONE_NAME, externalToZone);

    IpAccessList generatedFilter =
        _nf.aclBuilder()
            .setLines(
                generateCrossZoneCallsFromExternal(
                        fromZone,
                        new Zone(TO_ZONE_NAME, vsys),
                        ImmutableList.of(),
                        ImmutableList.of(externalVsys, vsys))
                    .collect(ImmutableList.toImmutableList()))
            .build();

    // Valid, so should accept inter-vsys flow
    assertThat(
        generatedFilter,
        accepts(
            createFlow(SRC_IP, DST_IP, SRC_INTERFACE_NAME),
            SRC_INTERFACE_NAME,
            createInterVsysCrossZoneFilters(),
            ImmutableMap.of()));
  }

  @Test
  void testGenerateCrossZoneCallsFromExternalMisconfiguredExternal() {
    Vsys vsys = new Vsys(VSYS_NAME);
    Zone fromZone = new Zone(FROM_ZONE_NAME, vsys);
    fromZone.setType(Type.EXTERNAL);
    // missing external reference to externalVsys
    vsys.getZones().put(FROM_ZONE_NAME, fromZone);

    Vsys externalVsys = new Vsys(EXTERNAL_VSYS_NAME);
    Zone externalFromZone = new Zone(EXTERNAL_FROM_ZONE_NAME, externalVsys);
    externalFromZone.setType(Type.LAYER3);
    externalFromZone.getInterfaceNames().add(SRC_INTERFACE_NAME);
    externalVsys.getZones().put(EXTERNAL_FROM_ZONE_NAME, externalFromZone);
    Zone externalToZone = new Zone(EXTERNAL_TO_ZONE_NAME, externalVsys);
    externalToZone.setType(Type.EXTERNAL);
    externalToZone.getExternalNames().add(VSYS_NAME);
    externalVsys.getZones().put(EXTERNAL_TO_ZONE_NAME, externalToZone);

    // no lines should be returned since fromZone does not point to externalVsys
    assertEquals(
        0L,
        generateCrossZoneCallsFromExternal(
                fromZone,
                new Zone(TO_ZONE_NAME, vsys),
                ImmutableList.of(),
                ImmutableList.of(externalVsys, vsys))
            .count());
  }

  @Test
  void testGenerateCrossZoneCallsFromLayer3() {
    Vsys vsys = new Vsys(VSYS_NAME);
    Zone fromZone = new Zone(FROM_ZONE_NAME, vsys);
    fromZone.setType(Type.LAYER3);
    fromZone.getInterfaceNames().add(SRC_INTERFACE_NAME);
    vsys.getZones().put(FROM_ZONE_NAME, fromZone);

    IpAccessList generatedFilter =
        _nf.aclBuilder()
            .setLines(
                generateCrossZoneCallsFromLayer3(fromZone, new Zone(TO_ZONE_NAME, vsys))
                    .collect(ImmutableList.toImmutableList()))
            .build();

    Map<String, IpAccessList> crossZoneFilters = createIntraVsysCrossZoneFilters();

    // Reject because dstIp does not match
    assertThat(
        generatedFilter,
        rejects(
            createFlow(SRC_IP, Ip.ZERO, SRC_INTERFACE_NAME),
            SRC_INTERFACE_NAME,
            crossZoneFilters,
            ImmutableMap.of()));
    // Accept because everything matches
    assertThat(
        generatedFilter,
        accepts(
            createFlow(SRC_IP, DST_IP, SRC_INTERFACE_NAME),
            SRC_INTERFACE_NAME,
            crossZoneFilters,
            ImmutableMap.of()));
    // Default reject because src interface is not matched
    assertThat(
        generatedFilter,
        rejectsByDefault(
            createFlow(SRC_IP, DST_IP, "other"), "other", crossZoneFilters, ImmutableMap.of()));
  }

  @Test
  void testGenerateCrossZoneCallsLayer2() {
    Vsys vsys = new Vsys(VSYS_NAME);
    Zone fromZone = new Zone(FROM_ZONE_NAME, vsys);
    fromZone.setType(Type.LAYER2);
    fromZone.getInterfaceNames().add(SRC_INTERFACE_NAME);
    vsys.getZones().put(FROM_ZONE_NAME, fromZone);

    // no lines should be returned since fromZone is a layer-2 zone
    assertEquals(
        0L,
        generateCrossZoneCalls(
                fromZone, new Zone(TO_ZONE_NAME, vsys), ImmutableList.of(), ImmutableList.of(vsys))
            .count());
  }

  @Test
  void testGenerateCrossZoneCallsLayer3() {
    Vsys vsys = new Vsys(VSYS_NAME);
    Zone fromZone = new Zone(FROM_ZONE_NAME, vsys);
    fromZone.setType(Type.LAYER3);
    fromZone.getInterfaceNames().add(SRC_INTERFACE_NAME);
    vsys.getZones().put(FROM_ZONE_NAME, fromZone);

    IpAccessList generatedFilter =
        _nf.aclBuilder()
            .setLines(
                generateCrossZoneCalls(
                        fromZone,
                        new Zone(TO_ZONE_NAME, vsys),
                        ImmutableList.of(),
                        ImmutableList.of(vsys))
                    .collect(ImmutableList.toImmutableList()))
            .build();

    // Valid, so should accept intra-vsys flow
    assertThat(
        generatedFilter,
        accepts(
            createFlow(SRC_IP, DST_IP, SRC_INTERFACE_NAME),
            SRC_INTERFACE_NAME,
            createIntraVsysCrossZoneFilters(),
            ImmutableMap.of()));
  }

  @Test
  void testGenerateDoubleCrossZoneCalls() {
    Map<String, IpAccessList> crossZoneFilters = createInterVsysCrossZoneFilters();
    Vsys vsys = new Vsys(VSYS_NAME);

    Vsys externalVsys = new Vsys(EXTERNAL_VSYS_NAME);
    Zone externalFromZone = new Zone(EXTERNAL_FROM_ZONE_NAME, externalVsys);
    externalFromZone.setType(Type.LAYER3);
    externalFromZone.getInterfaceNames().add(SRC_INTERFACE_NAME);

    IpAccessList generatedFilter =
        _nf.aclBuilder()
            .setLines(
                generateDoubleCrossZoneCalls(
                        new Zone(FROM_ZONE_NAME, vsys),
                        new Zone(TO_ZONE_NAME, vsys),
                        externalFromZone,
                        new Zone(EXTERNAL_TO_ZONE_NAME, externalVsys))
                    .collect(ImmutableList.toImmutableList()))
            .build();

    Flow matchesExternalVsysCrossZoneFilter = createFlow(SRC_IP, Ip.ZERO, SRC_INTERFACE_NAME);
    Flow matchesCrossZoneFilter = createFlow(Ip.ZERO, DST_IP, SRC_INTERFACE_NAME);
    Flow matchesBothFilters = createFlow(SRC_IP, DST_IP, SRC_INTERFACE_NAME);
    Flow matchesBothFiltersButNotInterface = createFlow(SRC_IP, DST_IP, "other");

    // Reject because dstIp does not match
    assertThat(
        generatedFilter,
        rejects(
            matchesExternalVsysCrossZoneFilter,
            SRC_INTERFACE_NAME,
            crossZoneFilters,
            ImmutableMap.of()));
    // Reject because srcIp does not match
    assertThat(
        generatedFilter,
        rejects(matchesCrossZoneFilter, SRC_INTERFACE_NAME, crossZoneFilters, ImmutableMap.of()));
    // Accept because everything matches
    assertThat(
        generatedFilter,
        accepts(matchesBothFilters, SRC_INTERFACE_NAME, crossZoneFilters, ImmutableMap.of()));
    // Default reject because src interface is not matched
    assertThat(
        generatedFilter,
        rejectsByDefault(
            matchesBothFiltersButNotInterface, "other", crossZoneFilters, ImmutableMap.of()));
  }

  @Test
  void testGenerateInterVsysCrossZoneCalls() {
    Vsys vsys = new Vsys(VSYS_NAME);

    Vsys externalVsys = new Vsys(EXTERNAL_VSYS_NAME);
    Zone externalFromZone = new Zone(EXTERNAL_FROM_ZONE_NAME, externalVsys);
    externalFromZone.setType(Type.LAYER3);
    externalFromZone.getInterfaceNames().add(SRC_INTERFACE_NAME);
    externalVsys.getZones().put(EXTERNAL_FROM_ZONE_NAME, externalFromZone);
    Zone externalToZone = new Zone(EXTERNAL_TO_ZONE_NAME, externalVsys);
    externalToZone.setType(Type.EXTERNAL);
    externalToZone.getExternalNames().add(VSYS_NAME);
    externalVsys.getZones().put(EXTERNAL_TO_ZONE_NAME, externalToZone);

    IpAccessList generatedFilter =
        _nf.aclBuilder()
            .setLines(
                generateInterVsysCrossZoneCalls(
                        new Zone(FROM_ZONE_NAME, vsys), new Zone(TO_ZONE_NAME, vsys), externalVsys)
                    .collect(ImmutableList.toImmutableList()))
            .build();

    // Valid, so should accept inter-vsys flow
    assertThat(
        generatedFilter,
        accepts(
            createFlow(SRC_IP, DST_IP, SRC_INTERFACE_NAME),
            SRC_INTERFACE_NAME,
            createInterVsysCrossZoneFilters(),
            ImmutableMap.of()));
  }

  @Test
  void testGenerateInterVsysCrossZoneCallsNoExternal() {
    Vsys vsys = new Vsys(VSYS_NAME);

    Vsys externalVsys = new Vsys(EXTERNAL_VSYS_NAME);
    Zone externalFromZone = new Zone(EXTERNAL_FROM_ZONE_NAME, externalVsys);
    externalFromZone.setType(Type.LAYER3);
    externalFromZone.getInterfaceNames().add(SRC_INTERFACE_NAME);
    externalVsys.getZones().put(EXTERNAL_FROM_ZONE_NAME, externalFromZone);
    // no lines should be returned since externalVsys has no external zones
    assertEquals(
        0L,
        generateInterVsysCrossZoneCalls(
                new Zone(FROM_ZONE_NAME, vsys), new Zone(TO_ZONE_NAME, vsys), externalVsys)
            .count());
  }

  @Test
  void testGenerateInterVsysCrossZoneCallsNoMatchingExternal() {
    Vsys vsys = new Vsys(VSYS_NAME);

    Vsys externalVsys = new Vsys(EXTERNAL_VSYS_NAME);
    Zone externalFromZone = new Zone(EXTERNAL_FROM_ZONE_NAME, externalVsys);
    externalFromZone.setType(Type.LAYER3);
    externalFromZone.getInterfaceNames().add(SRC_INTERFACE_NAME);
    externalVsys.getZones().put(EXTERNAL_FROM_ZONE_NAME, externalFromZone);
    Zone externalToZone = new Zone(EXTERNAL_TO_ZONE_NAME, externalVsys);
    externalToZone.setType(Type.EXTERNAL);
    externalVsys.getZones().put(EXTERNAL_TO_ZONE_NAME, externalToZone);

    // no lines should be returned since externalVsys has no external zone pointing to vsys
    assertEquals(
        0L,
        generateInterVsysCrossZoneCalls(
                new Zone(FROM_ZONE_NAME, vsys), new Zone(TO_ZONE_NAME, vsys), externalVsys)
            .count());
  }

  @Test
  void testGenerateOutgoingFilter() {
    Vsys vsys = new Vsys(VSYS_NAME);
    Zone fromZone = new Zone(FROM_ZONE_NAME, vsys);
    fromZone.setType(Type.LAYER3);
    fromZone.getInterfaceNames().add(SRC_INTERFACE_NAME);
    vsys.getZones().put(FROM_ZONE_NAME, fromZone);

    IpAccessList generatedFilter =
        generateOutgoingFilter(
            new Zone(TO_ZONE_NAME, vsys), ImmutableList.of(), ImmutableList.of(vsys));

    // Valid, so should accept intra-vsys flow
    assertThat(
        generatedFilter,
        accepts(
            createFlow(SRC_IP, DST_IP, SRC_INTERFACE_NAME),
            SRC_INTERFACE_NAME,
            createIntraVsysCrossZoneFilters(),
            ImmutableMap.of()));

    // Should have trace elements about zone traversal
    assertThat(
        generatedFilter.getLines(),
        contains(
            hasTraceElement(
                zoneToZoneMatchTraceElement(FROM_ZONE_NAME, TO_ZONE_NAME, vsys.getName())),
            hasTraceElement(
                zoneToZoneRejectTraceElement(FROM_ZONE_NAME, TO_ZONE_NAME, vsys.getName()))));
  }

  @Test
  void testGenerateSgSglines() {
    Vsys sharedGateway = new Vsys(VSYS_NAME);
    Vsys ingressSharedGateway = new Vsys(EXTERNAL_VSYS_NAME);
    ingressSharedGateway.getImportedInterfaces().add(SRC_INTERFACE_NAME);

    IpAccessList generatedFilter =
        _nf.aclBuilder()
            .setLines(
                generateSgSgLines(sharedGateway, ingressSharedGateway)
                    .collect(ImmutableList.toImmutableList()))
            .build();

    // Valid, so should accept inter-sg flow
    assertThat(
        generatedFilter,
        accepts(
            createFlow(SRC_IP, DST_IP, SRC_INTERFACE_NAME),
            SRC_INTERFACE_NAME,
            ImmutableMap.of(),
            ImmutableMap.of()));
  }

  @Test
  void testGenerateSgSglinesEmptyIngress() {
    Vsys sharedGateway = new Vsys(VSYS_NAME);
    Vsys ingressSharedGateway = new Vsys(EXTERNAL_VSYS_NAME);

    // no lines should be returned since there are no interfaces in ingressSharedGateway
    assertEquals(0L, generateSgSgLines(sharedGateway, ingressSharedGateway).count());
  }

  @Test
  void testGenerateSharedGatewayOutgoingFilterInterSg() {
    Vsys sharedGateway = new Vsys(VSYS_NAME);
    Vsys ingressSharedGateway = new Vsys(EXTERNAL_VSYS_NAME);
    ingressSharedGateway.getImportedInterfaces().add(SRC_INTERFACE_NAME);

    // Valid, so should accept inter-sg flow
    assertThat(
        generateSharedGatewayOutgoingFilter(
            sharedGateway,
            ImmutableList.of(sharedGateway, ingressSharedGateway),
            ImmutableList.of()),
        accepts(
            createFlow(SRC_IP, DST_IP, SRC_INTERFACE_NAME),
            SRC_INTERFACE_NAME,
            createInterVsysCrossZoneFilters(),
            ImmutableMap.of()));
  }

  @Test
  void testGenerateSharedGatewayOutgoingFilterIntraSg() {
    Vsys sharedGateway = new Vsys(VSYS_NAME);
    sharedGateway.getImportedInterfaces().add(SRC_INTERFACE_NAME);

    // Valid, so should accept intra-sg flow
    assertThat(
        generateSharedGatewayOutgoingFilter(
            sharedGateway, ImmutableList.of(sharedGateway), ImmutableList.of()),
        accepts(
            createFlow(SRC_IP, DST_IP, SRC_INTERFACE_NAME),
            SRC_INTERFACE_NAME,
            createInterVsysCrossZoneFilters(),
            ImmutableMap.of()));
  }

  @Test
  void testGenerateSharedGatewayOutgoingFilterVsys() {
    Vsys sharedGateway = new Vsys(VSYS_NAME);

    Vsys vsys = new Vsys(EXTERNAL_VSYS_NAME);
    Zone externalFromZone = new Zone(EXTERNAL_FROM_ZONE_NAME, vsys);
    externalFromZone.setType(Type.LAYER3);
    externalFromZone.getInterfaceNames().add(SRC_INTERFACE_NAME);
    vsys.getZones().put(EXTERNAL_FROM_ZONE_NAME, externalFromZone);
    Zone externalToZone = new Zone(EXTERNAL_TO_ZONE_NAME, vsys);
    externalToZone.setType(Type.EXTERNAL);
    externalToZone.getExternalNames().add(VSYS_NAME);
    vsys.getZones().put(EXTERNAL_TO_ZONE_NAME, externalToZone);

    // Valid, so should accept vsys->shared gateway flow
    assertThat(
        generateSharedGatewayOutgoingFilter(
            sharedGateway, ImmutableList.of(sharedGateway), ImmutableList.of(vsys)),
        accepts(
            createFlow(SRC_IP, DST_IP, SRC_INTERFACE_NAME),
            SRC_INTERFACE_NAME,
            createInterVsysCrossZoneFilters(),
            ImmutableMap.of()));
  }

  @Test
  void testGenerateVsysSharedGatewayCalls() {
    Vsys sharedGateway = new Vsys(VSYS_NAME);

    Vsys vsys = new Vsys(EXTERNAL_VSYS_NAME);
    Zone externalFromZone = new Zone(EXTERNAL_FROM_ZONE_NAME, vsys);
    externalFromZone.setType(Type.LAYER3);
    externalFromZone.getInterfaceNames().add(SRC_INTERFACE_NAME);
    vsys.getZones().put(EXTERNAL_FROM_ZONE_NAME, externalFromZone);
    Zone externalToZone = new Zone(EXTERNAL_TO_ZONE_NAME, vsys);
    externalToZone.setType(Type.EXTERNAL);
    externalToZone.getExternalNames().add(VSYS_NAME);
    vsys.getZones().put(EXTERNAL_TO_ZONE_NAME, externalToZone);

    IpAccessList generatedFilter =
        _nf.aclBuilder()
            .setLines(
                generateVsysSharedGatewayCalls(sharedGateway, vsys)
                    .collect(ImmutableList.toImmutableList()))
            .build();

    // Valid, so should accept vsys->shared gateway flow
    assertThat(
        generatedFilter,
        accepts(
            createFlow(SRC_IP, DST_IP, SRC_INTERFACE_NAME),
            SRC_INTERFACE_NAME,
            createInterVsysCrossZoneFilters(),
            ImmutableMap.of()));
  }

  @Test
  void testGenerateVsysSharedGatewayCallsMisconfiguredExternal() {
    Vsys sharedGateway = new Vsys(VSYS_NAME);

    Vsys vsys = new Vsys(EXTERNAL_VSYS_NAME);
    Zone externalFromZone = new Zone(EXTERNAL_FROM_ZONE_NAME, vsys);
    externalFromZone.setType(Type.LAYER3);
    externalFromZone.getInterfaceNames().add(SRC_INTERFACE_NAME);
    vsys.getZones().put(EXTERNAL_FROM_ZONE_NAME, externalFromZone);
    Zone externalToZone = new Zone(EXTERNAL_TO_ZONE_NAME, vsys);
    externalToZone.setType(Type.EXTERNAL);
    // missing external pointer to sharedGateway
    vsys.getZones().put(EXTERNAL_TO_ZONE_NAME, externalToZone);

    // no lines should be returned since externalToZone does not point to sharedGateway
    assertEquals(0L, generateVsysSharedGatewayCalls(sharedGateway, vsys).count());
  }

  @Test
  void testGenerateVsysSharedGatewayCallsMissingExternal() {
    Vsys sharedGateway = new Vsys(VSYS_NAME);

    Vsys vsys = new Vsys(EXTERNAL_VSYS_NAME);
    Zone externalFromZone = new Zone(EXTERNAL_FROM_ZONE_NAME, vsys);
    externalFromZone.setType(Type.LAYER3);
    externalFromZone.getInterfaceNames().add(SRC_INTERFACE_NAME);
    vsys.getZones().put(EXTERNAL_FROM_ZONE_NAME, externalFromZone);
    // missing external zone on vsys

    // no lines should be returned since vsys has no external zone
    assertEquals(0L, generateVsysSharedGatewayCalls(sharedGateway, vsys).count());
  }

  @Test
  void testGenerateVsysSharedGatewayCallsMissingLayer3() {
    Vsys sharedGateway = new Vsys(VSYS_NAME);

    Vsys vsys = new Vsys(EXTERNAL_VSYS_NAME);
    Zone externalToZone = new Zone(EXTERNAL_TO_ZONE_NAME, vsys);
    externalToZone.setType(Type.EXTERNAL);
    externalToZone.getExternalNames().add(VSYS_NAME);
    vsys.getZones().put(EXTERNAL_TO_ZONE_NAME, externalToZone);

    // no lines should be returned since externalToZone has no layer-3 zone
    assertEquals(0L, generateVsysSharedGatewayCalls(sharedGateway, vsys).count());
  }

  /** Covers universal and default case of no rule-type */
  @Test
  void testSecurityRuleAppliesRuleTypeUniversal() {
    SecurityRule rule = new SecurityRule("rule", new Vsys(VSYS_NAME));
    rule.getFrom().addAll(ImmutableList.of("A", "B"));
    rule.getTo().addAll(ImmutableList.of("C", "B"));

    Warnings w = new Warnings();

    assertTrue(securityRuleApplies("A", "B", rule, w));
    assertTrue(securityRuleApplies("A", "C", rule, w));
    assertTrue(securityRuleApplies("B", "B", rule, w));

    assertFalse(securityRuleApplies("A", "A", rule, w));
    assertFalse(securityRuleApplies("C", "A", rule, w));
    assertFalse(securityRuleApplies("A", "D", rule, w));
  }

  @Test
  void testSecurityRuleAppliesRuleTypeInterzone() {
    SecurityRule rule = new SecurityRule("rule", new Vsys(VSYS_NAME));
    rule.getFrom().addAll(ImmutableList.of("A", "B"));
    rule.getTo().addAll(ImmutableList.of("C", "B"));
    rule.setRuleType(RuleType.INTERZONE);

    Warnings w = new Warnings();

    assertTrue(securityRuleApplies("A", "C", rule, w));
    assertTrue(securityRuleApplies("A", "B", rule, w));

    assertFalse(securityRuleApplies("A", "A", rule, w));
    assertFalse(securityRuleApplies("B", "B", rule, w));
    assertFalse(securityRuleApplies("A", "D", rule, w));
  }

  @Test
  void testSecurityRuleAppliesRuleTypeIntrazone() {
    SecurityRule rule = new SecurityRule("rule", new Vsys(VSYS_NAME));
    rule.getFrom().addAll(ImmutableList.of("A", "B"));
    rule.getTo().addAll(ImmutableList.of("A", "B"));
    rule.setRuleType(RuleType.INTRAZONE);

    Warnings w = new Warnings();

    assertTrue(securityRuleApplies("A", "A", rule, w));
    assertFalse(securityRuleApplies("A", "B", rule, w));
    assertFalse(securityRuleApplies("D", "D", rule, w));
  }

  @Test
  void testCheckIntrazoneValidityAndWarn() {
    SecurityRule rule = new SecurityRule("rule", new Vsys(VSYS_NAME));
    rule.getFrom().addAll(ImmutableList.of("A", "B"));
    rule.getTo().addAll(ImmutableList.of("A", "B"));
    Warnings w = new Warnings(true, true, true);

    // non-intrazone
    assertTrue(checkIntrazoneValidityAndWarn(rule, w));
    assertThat(w.getRedFlagWarnings(), empty());

    // valid intrazone
    rule.setRuleType(RuleType.INTRAZONE);
    assertTrue(checkIntrazoneValidityAndWarn(rule, w));
    assertThat(w.getRedFlagWarnings(), empty());

    // invalid intrazone
    rule.getTo().add("C");
    assertFalse(checkIntrazoneValidityAndWarn(rule, w));
    assertThat(w, hasRedFlag(hasText(containsString("Skipping invalid intrazone security rule"))));
  }

  @Test
  void testDeviceBindingAndIdCompatible() {
    // Both applies to any device id
    assertTrue(deviceBindingAndIdCompatible(NatRule.ActiveActiveDeviceBinding.BOTH, 0));
    assertTrue(deviceBindingAndIdCompatible(NatRule.ActiveActiveDeviceBinding.BOTH, 1));

    // Zero only applies to 0
    assertTrue(deviceBindingAndIdCompatible(NatRule.ActiveActiveDeviceBinding.ZERO, 0));
    assertFalse(deviceBindingAndIdCompatible(NatRule.ActiveActiveDeviceBinding.ZERO, 1));

    // One only applies to 1
    assertFalse(deviceBindingAndIdCompatible(NatRule.ActiveActiveDeviceBinding.ONE, 0));
    assertTrue(deviceBindingAndIdCompatible(NatRule.ActiveActiveDeviceBinding.ONE, 1));

    // TODO test PRIMARY once that is better supported
  }

  @Test
  void testReferenceInVsys() {
    String objName = "objName";
    // Service or service-group
    {
      ServiceOrServiceGroupReference ref = new ServiceOrServiceGroupReference(objName);
      Vsys vsys = new Vsys(DEFAULT_VSYS_NAME);
      assertFalse(REFERENCE_IN_VSYS.visit(ref, vsys));

      vsys = new Vsys(DEFAULT_VSYS_NAME);
      vsys.getServices().put(objName, new Service("service"));
      assertTrue(REFERENCE_IN_VSYS.visit(ref, vsys));

      vsys = new Vsys(DEFAULT_VSYS_NAME);
      vsys.getServiceGroups().put(objName, new ServiceGroup("serviceGroup"));
      assertTrue(REFERENCE_IN_VSYS.visit(ref, vsys));
    }

    // Application or application-group
    {
      ApplicationOrApplicationGroupReference ref =
          new ApplicationOrApplicationGroupReference(objName);
      Vsys vsys = new Vsys(DEFAULT_VSYS_NAME);
      assertFalse(REFERENCE_IN_VSYS.visit(ref, vsys));

      vsys = new Vsys(DEFAULT_VSYS_NAME);
      vsys.getApplications().put(objName, Application.builder("app").build());
      assertTrue(REFERENCE_IN_VSYS.visit(ref, vsys));

      vsys = new Vsys(DEFAULT_VSYS_NAME);
      vsys.getApplicationGroups().put(objName, new ApplicationGroup("appGroup"));
      assertTrue(REFERENCE_IN_VSYS.visit(ref, vsys));
    }

    // Custom-url-category
    {
      CustomUrlCategoryReference ref = new CustomUrlCategoryReference(objName);
      Vsys vsys = new Vsys(DEFAULT_VSYS_NAME);
      assertFalse(REFERENCE_IN_VSYS.visit(ref, vsys));

      vsys = new Vsys(DEFAULT_VSYS_NAME);
      vsys.getCustomUrlCategories().put(objName, new CustomUrlCategory("category"));
      assertTrue(REFERENCE_IN_VSYS.visit(ref, vsys));
    }
  }

  @Test
  void testUnexpectedUnboundedCustomUrlWildcard() {
    // Unexpected and unbounded
    assertTrue(unexpectedUnboundedCustomUrlWildcard("*.github.com"));
    assertTrue(unexpectedUnboundedCustomUrlWildcard("www.*.github.com"));

    // Not unexpected
    assertFalse(unexpectedUnboundedCustomUrlWildcard("*.github.*"));

    // Not unbounded
    assertFalse(unexpectedUnboundedCustomUrlWildcard("*.github.com/"));
    assertFalse(unexpectedUnboundedCustomUrlWildcard("*.github.com?"));
    assertFalse(unexpectedUnboundedCustomUrlWildcard("www.*.github.com/"));
    assertFalse(unexpectedUnboundedCustomUrlWildcard("*.github.com/foobar.something"));
  }

  @Test
  void testApplyVsysObjects() {
    Vsys source = new Vsys("source");
    source.getApplications().put("app", Application.builder("app").build());
    source.getApplicationGroups().put("appGroup", new ApplicationGroup("appGroup"));
    source.getAddressObjects().put("addr", new AddressObject("addr"));
    source.getAddressGroups().put("addrGroup", new AddressGroup("addrGroup"));
    source.getCustomUrlCategories().put("category", new CustomUrlCategory("category"));
    source.getServices().put("service", new Service("service"));
    source.getServiceGroups().put("serviceGroup", new ServiceGroup("serviceGroup"));
    source.getTags().put("tag", new Tag("tag"));

    Vsys dest = new Vsys("dest");
    applyVsysObjects(source, dest);

    assertTrue(dest.getApplications().containsKey("app"));
    assertTrue(dest.getApplicationGroups().containsKey("appGroup"));
    assertTrue(dest.getAddressObjects().containsKey("addr"));
    assertTrue(dest.getAddressGroups().containsKey("addrGroup"));
    assertTrue(dest.getCustomUrlCategories().containsKey("category"));
    assertTrue(dest.getServices().containsKey("service"));
    assertTrue(dest.getServiceGroups().containsKey("serviceGroup"));
    assertTrue(dest.getTags().containsKey("tag"));
  }

  @Test
  void testGetTraceElementForAppReferenceValidApp() {
    Vsys vsys = new Vsys(DEFAULT_VSYS_NAME);
    String filename = "config";
    String appName = "appName";
    vsys.getApplications().put(appName, Application.builder(appName).build());
    assertThat(
        getTraceElementForAppReference(
                new ApplicationOrApplicationGroupReference(appName), Optional.of(vsys), filename)
            .get(),
        equalTo(matchApplicationObjectTraceElement(appName, vsys.getName(), filename)));
  }

  @Test
  void testGetTraceElementForAppReferenceValidAppGroup() {
    Vsys vsys = new Vsys(DEFAULT_VSYS_NAME);
    String filename = "config";
    String appGroupName = "appGroupName";
    vsys.getApplicationGroups().put(appGroupName, new ApplicationGroup(appGroupName));
    assertThat(
        getTraceElementForAppReference(
                new ApplicationOrApplicationGroupReference(appGroupName),
                Optional.of(vsys),
                filename)
            .get(),
        equalTo(matchApplicationGroupTraceElement(appGroupName, vsys.getName(), filename)));
  }

  @Test
  void testGetTraceElementForAppReferenceValidBuiltIn() {
    String filename = "config";
    assertThat(
        getTraceElementForAppReference(
                new ApplicationOrApplicationGroupReference("ssh"), Optional.empty(), filename)
            .get(),
        equalTo(matchBuiltInApplicationTraceElement("ssh")));
  }

  @Test
  void testGetTraceElementForAppReferenceInvalid() {
    String filename = "config";
    assertThat(
        getTraceElementForAppReference(
            new ApplicationOrApplicationGroupReference("undefined"), Optional.empty(), filename),
        equalTo(Optional.empty()));
  }

  @Test
  void testToVendorIndependentConfigurations_InterfaceAddressResolvesFromOwningVsys()
      throws Exception {
    PaloAltoConfiguration c = makeBaseMultiVsysConfig();
    c.getVirtualSystems()
        .get(DEFAULT_VSYS_NAME)
        .getAddressObjects()
        .put("ifaceObj", ipObj("1.1.1.1"));
    c.getVirtualSystems().get("vsys2").getAddressObjects().put("ifaceObj", ipObj("2.2.2.2"));

    Interface iface = new Interface("ethernet1/1", Interface.Type.LAYER3);
    iface.addAddress(new InterfaceAddress(InterfaceAddress.Type.REFERENCE, "ifaceObj"));
    c.getInterfaces().put(iface.getName(), iface);

    Zone zone = new Zone("z2", c.getVirtualSystems().get("vsys2"));
    zone.getInterfaceNames().add(iface.getName());
    c.getVirtualSystems().get("vsys2").getZones().put(zone.getName(), zone);

    VirtualRouter vr = c.getVirtualRouters().computeIfAbsent("vr2", VirtualRouter::new);
    vr.getInterfaceNames().add(iface.getName());

    Configuration vi = c.toVendorIndependentConfigurations().get(0);
    assertEquals(
        vi.getAllInterfaces().get(iface.getName()).getAddress(),
        org.batfish.datamodel.ConcreteInterfaceAddress.parse("2.2.2.2/32"));
  }

  @Test
  void testToVendorIndependentConfigurations_BgpPeerAddressResolvesFromOwningVsys()
      throws Exception {
    PaloAltoConfiguration c = makeBaseMultiVsysConfig();
    c.getVirtualSystems()
        .get(DEFAULT_VSYS_NAME)
        .getAddressObjects()
        .put("peerObj", ipObj("1.1.1.1"));
    c.getVirtualSystems().get("vsys2").getAddressObjects().put("peerObj", ipObj("2.2.2.2"));

    Interface iface = new Interface("ethernet1/1", Interface.Type.LAYER3);
    c.getInterfaces().put(iface.getName(), iface);
    Zone zone = new Zone("z2", c.getVirtualSystems().get("vsys2"));
    zone.getInterfaceNames().add(iface.getName());
    c.getVirtualSystems().get("vsys2").getZones().put(zone.getName(), zone);

    VirtualRouter vr = c.getVirtualRouters().computeIfAbsent("vr2", VirtualRouter::new);
    vr.getInterfaceNames().add(iface.getName());
    BgpVr bgp = vr.getOrCreateBgp();
    bgp.setEnable(true);
    bgp.setRouterId(Ip.parse("10.0.0.1"));
    bgp.setLocalAs(65000L);
    BgpPeerGroup pg = bgp.getOrCreatePeerGroup("pg");
    pg.setEnable(true);
    pg.updateAndGetIbgpType();
    BgpPeer peer = pg.getOrCreatePeerGroup("peer1");
    peer.setEnable(true);
    peer.setPeerAddress(new InterfaceAddress(InterfaceAddress.Type.REFERENCE, "peerObj"));

    Configuration vi = c.toVendorIndependentConfigurations().get(0);
    org.batfish.datamodel.BgpProcess proc = vi.getVrfs().get(vr.getName()).getBgpProcess();
    assertThat(proc.getActiveNeighbors().values(), hasSize(1));
    assertEquals(
        proc.getActiveNeighbors().values().iterator().next().getPeerAddress(), Ip.parse("2.2.2.2"));
  }

  @Test
  void testToVendorIndependentConfigurations_StaticRouteNextHopResolvesFromOwningVsys()
      throws Exception {
    PaloAltoConfiguration c = makeBaseMultiVsysConfig();
    c.getVirtualSystems().get(DEFAULT_VSYS_NAME).getAddressObjects().put("nhObj", ipObj("1.1.1.1"));
    c.getVirtualSystems().get("vsys2").getAddressObjects().put("nhObj", ipObj("2.2.2.2"));

    Interface iface = new Interface("ethernet1/1", Interface.Type.LAYER3);
    c.getInterfaces().put(iface.getName(), iface);
    Zone zone = new Zone("z2", c.getVirtualSystems().get("vsys2"));
    zone.getInterfaceNames().add(iface.getName());
    c.getVirtualSystems().get("vsys2").getZones().put(zone.getName(), zone);

    VirtualRouter vr = c.getVirtualRouters().computeIfAbsent("vr2", VirtualRouter::new);
    vr.getInterfaceNames().add(iface.getName());
    StaticRoute sr = new StaticRoute("sr1");
    sr.setDestination(Prefix.parse("10.10.10.0/24"));
    sr.setNextHopIp(new InterfaceAddress(InterfaceAddress.Type.REFERENCE, "nhObj"));
    vr.getStaticRoutes().put(sr.getName(), sr);

    Configuration vi = c.toVendorIndependentConfigurations().get(0);
    org.batfish.datamodel.StaticRoute viSr =
        vi.getVrfs().get(vr.getName()).getStaticRoutes().iterator().next();
    assertEquals(((NextHopIp) viSr.getNextHop()).getIp(), Ip.parse("2.2.2.2"));
  }

  @Test
  void testLogicalRouterBgpProfileConversionWarnings() {
    PaloAltoConfiguration c = makeBaseMultiVsysConfig();
    VirtualRouter lr = VirtualRouter.logicalRouter("LR1:tenantA", "LR1", "tenantA");
    c.getLogicalRouters().put(lr.getName(), lr);
    BgpVr bgp = lr.getOrCreateBgp();
    bgp.setEnable(true);
    bgp.setRouterId(Ip.parse("10.0.0.1"));
    bgp.setLocalAs(65001L);
    bgp.setIpv4RedistributionProfile("RP-1");

    BgpPeerGroup pg = bgp.getOrCreatePeerGroup("PG1", true);
    pg.updateAndGetEbgpType();
    pg.setIpv4FilteringProfile("FP-PG");
    pg.setIpv4AddressFamilyProfile("AF-PG");

    // Inherits both profiles from PG1
    BgpPeer peer1 = pg.getOrCreatePeerGroup("PEER1", true);
    peer1.setPeerAs(65002L);
    peer1.setPeerAddress(new InterfaceAddress(InterfaceAddress.Type.IP_ADDRESS, "10.0.0.2"));

    // Overrides filtering profile on the peer, inherits address-family profile from PG1
    BgpPeer peer2 = pg.getOrCreatePeerGroup("PEER2", true);
    peer2.setPeerAs(65003L);
    peer2.setPeerAddress(new InterfaceAddress(InterfaceAddress.Type.IP_ADDRESS, "10.0.0.3"));
    peer2.setIpv4FilteringProfile("FP-PEER2");

    // Disabled peer should not emit warnings
    BgpPeer peer3 = pg.getOrCreatePeerGroup("PEER3", false);
    peer3.setPeerAs(65004L);
    peer3.setPeerAddress(new InterfaceAddress(InterfaceAddress.Type.IP_ADDRESS, "10.0.0.4"));

    c.toVendorIndependentConfigurations();
    assertThat(
        c.getWarnings().getRedFlagWarnings().stream()
            .map(Warning::getText)
            .collect(ImmutableList.toImmutableList()),
        containsInAnyOrder(
            "Logical-router 'LR1' vrf 'tenantA' BGP: redistribution-profile 'RP-1' is not applied",
            "Logical-router 'LR1' vrf 'tenantA' BGP peer 'PEER1': filtering-profile 'FP-PG' is not"
                + " applied",
            "Logical-router 'LR1' vrf 'tenantA' BGP peer 'PEER1': address-family profile 'AF-PG'"
                + " is not applied",
            "Logical-router 'LR1' vrf 'tenantA' BGP peer 'PEER2': filtering-profile 'FP-PEER2' is"
                + " not applied",
            "Logical-router 'LR1' vrf 'tenantA' BGP peer 'PEER2': address-family profile 'AF-PG'"
                + " is not applied"));
  }

  private static PaloAltoConfiguration makeBaseMultiVsysConfig() {
    PaloAltoConfiguration c = new PaloAltoConfiguration();
    c.setHostname("host");
    c.setVendor(ConfigurationFormat.PALO_ALTO);
    c.setWarnings(new Warnings(true, true, true));
    c.getVirtualSystems().put(DEFAULT_VSYS_NAME, new Vsys(DEFAULT_VSYS_NAME));
    c.getVirtualSystems().put("vsys2", new Vsys("vsys2"));
    return c;
  }

  private static AddressObject ipObj(String ip) {
    AddressObject obj = new AddressObject("obj");
    obj.setIp(Ip.parse(ip));
    return obj;
  }
}
