package org.batfish.bddreachability;

import static org.batfish.datamodel.ExprAclLine.acceptingHeaderSpace;
import static org.batfish.datamodel.ExprAclLine.rejectingHeaderSpace;
import static org.batfish.datamodel.FlowDisposition.ACCEPTED;
import static org.batfish.datamodel.FlowDisposition.DENIED_IN;
import static org.batfish.datamodel.acl.AclLineMatchExprs.matchDst;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedMap;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.sf.javabdd.BDD;
import org.batfish.common.bdd.BDDPacket;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.DataPlane;
import org.batfish.datamodel.Flow;
import org.batfish.datamodel.FlowDisposition;
import org.batfish.datamodel.HeaderSpace;
import org.batfish.datamodel.Interface;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.IpAccessList;
import org.batfish.datamodel.IpProtocol;
import org.batfish.datamodel.NetworkFactory;
import org.batfish.datamodel.UniverseIpSpace;
import org.batfish.datamodel.Vrf;
import org.batfish.datamodel.flow.Trace;
import org.batfish.datamodel.packet_policy.FibLookup;
import org.batfish.datamodel.packet_policy.LiteralVrfName;
import org.batfish.datamodel.packet_policy.PacketPolicy;
import org.batfish.datamodel.packet_policy.Return;
import org.batfish.main.Batfish;
import org.batfish.main.BatfishTestUtils;
import org.batfish.specifier.InterfaceLinkLocation;
import org.batfish.specifier.InterfaceLocation;
import org.batfish.specifier.IpSpaceAssignment;
import org.batfish.specifier.Location;
import org.batfish.symbolic.IngressLocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests of {@link Vrf#getControlPlaneFilter()} in traceroute and BDD reachability. */
final class ControlPlaneFilterTest {

  private static final String NODE = "node";
  private static final String VRF = "vrf";
  private static final String INGRESS = "ingress";
  private static final String PBR_INGRESS = "pbrIngress";
  private static final Ip DEVICE_IP = Ip.parse("10.0.1.1");
  private static final Ip BLOCKED_SRC = Ip.parse("2.2.2.2");

  @TempDir public File _folder;

  private final BDDPacket _pkt = new BDDPacket();
  private Batfish _batfish;
  private BDDReachabilityAnalysisFactory _factory;

  @BeforeEach
  void setUp() throws IOException {
    NetworkFactory nf = new NetworkFactory();
    Configuration c =
        nf.configurationBuilder()
            .setHostname(NODE)
            .setConfigurationFormat(ConfigurationFormat.CISCO_IOS)
            .build();
    IpAccessList filter =
        nf.aclBuilder()
            .setOwner(c)
            .setName("filter")
            .setLines(
                rejectingHeaderSpace(
                    HeaderSpace.builder().setSrcIps(BLOCKED_SRC.toIpSpace()).build()),
                acceptingHeaderSpace(
                    HeaderSpace.builder().setSrcIps(UniverseIpSpace.INSTANCE).build()))
            .build();
    Vrf vrf =
        nf.vrfBuilder().setOwner(c).setName(VRF).setControlPlaneFilter(filter.getName()).build();
    Interface.Builder ib = nf.interfaceBuilder().setOwner(c).setVrf(vrf);
    ib.setName(INGRESS).setAddress(ConcreteInterfaceAddress.parse("10.0.0.1/24")).build();
    ib.setName("other").setAddress(ConcreteInterfaceAddress.create(DEVICE_IP, 24)).build();
    Interface pbr =
        ib.setName(PBR_INGRESS).setAddress(ConcreteInterfaceAddress.parse("10.0.2.1/24")).build();
    pbr.setPacketPolicy("policy");
    c.setPacketPolicies(
        ImmutableSortedMap.of(
            "policy",
            new PacketPolicy(
                "policy", ImmutableList.of(), new Return(new FibLookup(new LiteralVrfName(VRF))))));

    ImmutableSortedMap<String, Configuration> configs = ImmutableSortedMap.of(NODE, c);
    _batfish = BatfishTestUtils.getBatfish(configs, _folder);
    _batfish.computeDataPlane(_batfish.getSnapshot());
    DataPlane dp = _batfish.loadDataPlane(_batfish.getSnapshot());
    _factory =
        new BDDReachabilityAnalysisFactory(
            _pkt,
            configs,
            dp.getForwardingAnalysis(),
            new IpsRoutedOutInterfacesFactory(dp.getFibs()),
            false,
            false);
  }

  private Map<IngressLocation, BDD> reachable(Location location, FlowDisposition disposition) {
    return _factory
        .bddReachabilityAnalysis(
            IpSpaceAssignment.builder().assign(location, UniverseIpSpace.INSTANCE).build(),
            matchDst(DEVICE_IP),
            ImmutableSet.of(),
            ImmutableSet.of(),
            ImmutableSet.of(NODE),
            ImmutableSet.of(disposition))
        .getIngressLocationReachableBDDs();
  }

  @Test
  void testBddReachability() {
    BDD dst = _pkt.getDstIp().value(DEVICE_IP.asLong());
    BDD blocked = _pkt.getSrcIp().value(BLOCKED_SRC.asLong());
    for (String iface : new String[] {INGRESS, PBR_INGRESS}) {
      Location location = new InterfaceLinkLocation(NODE, iface);
      IngressLocation ingress = IngressLocation.interfaceLink(NODE, iface);
      assertThat(
          reachable(location, ACCEPTED), equalTo(ImmutableMap.of(ingress, dst.diff(blocked))));
      assertThat(
          reachable(location, DENIED_IN), equalTo(ImmutableMap.of(ingress, dst.and(blocked))));
    }
  }

  @Test
  void testBddReachabilityOriginated() {
    Location location = new InterfaceLocation(NODE, INGRESS);
    assertThat(
        reachable(location, ACCEPTED),
        equalTo(
            ImmutableMap.of(
                IngressLocation.vrf(NODE, VRF), _pkt.getDstIp().value(DEVICE_IP.asLong()))));
    assertTrue(reachable(location, DENIED_IN).values().stream().allMatch(BDD::isZero));
  }

  private List<FlowDisposition> traceroute(Flow.Builder flow) {
    Flow f =
        flow.setIngressNode(NODE)
            .setSrcIp(BLOCKED_SRC)
            .setDstIp(DEVICE_IP)
            .setIpProtocol(IpProtocol.TCP)
            .setSrcPort(50000)
            .setDstPort(179)
            .build();
    return _batfish
        .getTracerouteEngine(_batfish.getSnapshot())
        .computeTraces(ImmutableSet.of(f), false)
        .get(f)
        .stream()
        .map(Trace::getDisposition)
        .collect(Collectors.toList());
  }

  @Test
  void testTraceroute() {
    assertThat(traceroute(Flow.builder().setIngressInterface(INGRESS)), contains(DENIED_IN));
    assertThat(traceroute(Flow.builder().setIngressInterface(PBR_INGRESS)), contains(DENIED_IN));
    assertThat(traceroute(Flow.builder().setIngressVrf(VRF)), contains(ACCEPTED));
  }
}
