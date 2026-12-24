package org.batfish.bddreachability;

import static org.batfish.bddreachability.TestNetwork.LINK_1_NETWORK;
import static org.batfish.bddreachability.TestNetwork.LINK_2_NETWORK;
import static org.batfish.bddreachability.transition.Transitions.IDENTITY;
import static org.batfish.bddreachability.transition.Transitions.constraint;
import static org.batfish.symbolic.IngressLocation.interfaceLink;
import static org.batfish.symbolic.IngressLocation.vrf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedMap;
import com.google.common.collect.ImmutableSortedSet;
import com.google.common.collect.ImmutableTable;
import com.google.common.collect.Table;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.stream.Stream;
import net.sf.javabdd.BDD;
import net.sf.javabdd.BDDFactory;
import org.batfish.bddreachability.transition.Transition;
import org.batfish.common.NetworkSnapshot;
import org.batfish.common.bdd.BDDPacket;
import org.batfish.common.bdd.IpSpaceToBDD;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.Configuration.Builder;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.DataPlane;
import org.batfish.datamodel.Interface;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.NetworkFactory;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.StaticRoute;
import org.batfish.datamodel.UniverseIpSpace;
import org.batfish.datamodel.Vrf;
import org.batfish.main.Batfish;
import org.batfish.main.BatfishTestUtils;
import org.batfish.specifier.IpSpaceAssignment;
import org.batfish.specifier.Location;
import org.batfish.specifier.LocationSpecifier;
import org.batfish.symbolic.IngressLocation;
import org.batfish.symbolic.state.Accept;
import org.batfish.symbolic.state.NodeAccept;
import org.batfish.symbolic.state.OriginateVrf;
import org.batfish.symbolic.state.PostInVrf;
import org.batfish.symbolic.state.StateExpr;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Test for {@link BDDLoopDetectionAnalysis}. */
final class BDDLoopDetectionAnalysisTest {
  private static final String DST_NODE = "dest";
  private static final String SRC_NODE = "src";
  private static final Prefix DST_PREFIX_1 = Prefix.parse("1.1.0.0/32");
  private static final Prefix DST_PREFIX_2 = Prefix.parse("2.1.0.0/32");

  private final BDDPacket _pkt = new BDDPacket();
  private final IpSpaceToBDD _dst = _pkt.getDstIpSpaceToBDD();
  private final BDD _zero = _pkt.getFactory().zero();

  @TempDir public File _temporaryFolder;

  @Test
  void testDetectLoopsEndToEnd() throws IOException {
    NetworkFactory nf = new NetworkFactory();
    Builder cb = nf.configurationBuilder().setConfigurationFormat(ConfigurationFormat.CISCO_IOS);
    Interface.Builder ib = nf.interfaceBuilder().setBandwidth(1E9d);
    Vrf.Builder vb = nf.vrfBuilder().setName(Configuration.DEFAULT_VRF_NAME);

    Configuration dstNode = cb.setHostname(DST_NODE).build();
    Configuration srcNode = cb.setHostname(SRC_NODE).build();
    Vrf dstVrf = vb.setOwner(dstNode).build();
    Vrf srcVrf = vb.setOwner(srcNode).build();

    // first link
    Interface srcNodeIface1 =
        ib.setOwner(srcNode)
            .setVrf(srcVrf)
            .setAddress(
                ConcreteInterfaceAddress.create(
                    LINK_1_NETWORK.getStartIp(), LINK_1_NETWORK.getPrefixLength()))
            .build();
    Interface dstNodeIface1 =
        ib.setOwner(dstNode)
            .setVrf(dstVrf)
            .setAddress(
                ConcreteInterfaceAddress.create(
                    LINK_1_NETWORK.getEndIp(), LINK_1_NETWORK.getPrefixLength()))
            .build();

    // second link
    Interface srcNodeIface2 =
        ib.setOwner(srcNode)
            .setVrf(srcVrf)
            .setAddress(
                ConcreteInterfaceAddress.create(
                    LINK_2_NETWORK.getStartIp(), LINK_2_NETWORK.getPrefixLength()))
            .build();
    Interface dstNodeIface2 =
        ib.setOwner(dstNode)
            .setVrf(dstVrf)
            .setAddress(
                ConcreteInterfaceAddress.create(
                    LINK_2_NETWORK.getEndIp(), LINK_2_NETWORK.getPrefixLength()))
            .build();

    StaticRoute.Builder bld = StaticRoute.testBuilder().setAdministrativeCost(1);
    srcVrf.setStaticRoutes(
        ImmutableSortedSet.of(
            bld.setNetwork(DST_PREFIX_1).setNextHopIp(LINK_1_NETWORK.getEndIp()).build(),
            bld.setNetwork(DST_PREFIX_2).setNextHopIp(LINK_2_NETWORK.getEndIp()).build()));
    dstVrf.setStaticRoutes(
        ImmutableSortedSet.of(
            bld.setNetwork(DST_PREFIX_1).setNextHopIp(LINK_2_NETWORK.getStartIp()).build(),
            bld.setNetwork(DST_PREFIX_2).setNextHopIp(LINK_1_NETWORK.getStartIp()).build()));

    SortedMap<String, Configuration> configs =
        ImmutableSortedMap.of(srcNode.getHostname(), srcNode, dstNode.getHostname(), dstNode);
    Batfish batfish = BatfishTestUtils.getBatfish(configs, _temporaryFolder);
    NetworkSnapshot snapshot = batfish.getSnapshot();

    Set<Location> allLocations =
        LocationSpecifier.ALL_LOCATIONS.resolve(batfish.specifierContext(snapshot));
    IpSpaceAssignment srcIpSpaceAssignment =
        IpSpaceAssignment.builder().assign(allLocations, UniverseIpSpace.INSTANCE).build();
    batfish.computeDataPlane(snapshot);
    DataPlane dataPlane = batfish.loadDataPlane(snapshot);
    BDDLoopDetectionAnalysis analysis =
        new BDDReachabilityAnalysisFactory(
                _pkt,
                configs,
                dataPlane.getForwardingAnalysis(),
                new IpsRoutedOutInterfacesFactory(dataPlane.getFibs()),
                false,
                false)
            .bddLoopDetectionAnalysis(srcIpSpaceAssignment);

    Map<IngressLocation, BDD> actual = analysis.detectLoops();

    BDD loopBdd = _dst.toBDD(DST_PREFIX_1).or(_dst.toBDD(DST_PREFIX_2));
    Map<IngressLocation, BDD> expected =
        ImmutableMap.<IngressLocation, BDD>builder()
            // src node locations
            .put(interfaceLink(SRC_NODE, srcNodeIface1.getName()), loopBdd)
            .put(interfaceLink(SRC_NODE, srcNodeIface2.getName()), loopBdd)
            .put(vrf(SRC_NODE, srcVrf.getName()), loopBdd)

            // dst node locations
            .put(interfaceLink(DST_NODE, dstNodeIface1.getName()), loopBdd)
            .put(interfaceLink(DST_NODE, dstNodeIface2.getName()), loopBdd)
            .put(vrf(DST_NODE, dstVrf.getName()), loopBdd)
            .build();
    assertEquals(expected, actual);
  }

  @Test
  void testNoFalsePositives() {
    StateExpr state1 = new OriginateVrf("node1", "vrf1");
    StateExpr state2 = new OriginateVrf("node2", "vrf2");

    // there's a topological cycle, but the composed edge constraints don't permit anything
    Map<IngressLocation, BDD> actual =
        new BDDLoopDetectionAnalysis(
                _pkt,
                Stream.of(
                    new Edge(state1, state2, constraint(_dst.toBDD(DST_PREFIX_1))),
                    new Edge(state2, state1, constraint(_dst.toBDD(DST_PREFIX_2)))),
                ImmutableSet.of(state1, state2))
            .detectLoops();

    Map<IngressLocation, BDD> expected =
        ImmutableMap.of(vrf("node1", "vrf1"), _zero, vrf("node2", "vrf2"), _zero);

    assertEquals(expected, actual);
  }

  @Test
  void testSelfLoop() {
    StateExpr state1 = new OriginateVrf("node1", "vrf1");
    StateExpr state2 = new OriginateVrf("node2", "vrf2");

    BDDLoopDetectionAnalysis analysis =
        new BDDLoopDetectionAnalysis(
            _pkt,
            Stream.of(
                new Edge(state1, state1, IDENTITY), // self-loop
                new Edge(state1, state2, IDENTITY)),
            ImmutableSet.of(state1));
    assertTrue(analysis.detectLoops().get(IngressLocation.vrf("node1", "vrf1")).isOne());
  }

  @Test
  void testIngressLocationHeaderConstraint() {
    StateExpr state1 = new OriginateVrf("node1", "vrf1");
    StateExpr state2 = new OriginateVrf("node2", "vrf2");

    BDD ip1Bdd = _dst.toBDD(Ip.parse("1.1.1.1"));
    Table<StateExpr, StateExpr, Transition> edgeTable =
        ImmutableTable.<StateExpr, StateExpr, Transition>builder()
            .put(state1, state2, constraint(ip1Bdd))
            .put(state2, state1, IDENTITY)
            .build();

    // if we search for loops with dstIP within 1.0.0.0/8, we find 1.1.1.1
    {
      BDD pfxBdd = _dst.toBDD(Prefix.parse("1.0.0.0/8"));
      Map<StateExpr, BDD> loops =
          new BDDLoopDetectionAnalysis(_pkt, edgeTable, ImmutableMap.of(state1, pfxBdd))
              .detectLoopsStateExpr();
      assertEquals(ImmutableMap.of(state1, ip1Bdd), loops);
    }

    // if we search for loops with dstIP within 2.0.0.0/8, we find nothing
    {
      BDD pfxBdd = _dst.toBDD(Prefix.parse("2.0.0.0/8"));
      Map<StateExpr, BDD> loops =
          new BDDLoopDetectionAnalysis(_pkt, edgeTable, ImmutableMap.of(state1, pfxBdd))
              .detectLoopsStateExpr();
      assertEquals(ImmutableMap.of(state1, _pkt.getFactory().zero()), loops);
    }
  }

  /** Loop detection frees every BDD it creates except the ones it returns. */
  @Test
  void testNoLeaks() {
    StateExpr state1 = new OriginateVrf("node1", "vrf1");
    StateExpr state2 = new OriginateVrf("node2", "vrf2");
    StateExpr state3 = new OriginateVrf("node3", "vrf3");

    BDD ip1Bdd = _dst.toBDD(Ip.parse("1.1.1.1"));
    BDD ip2Bdd = _dst.toBDD(Ip.parse("1.1.1.2"));
    Table<StateExpr, StateExpr, Transition> edgeTable =
        ImmutableTable.<StateExpr, StateExpr, Transition>builder()
            .put(state1, state2, constraint(ip1Bdd.or(ip2Bdd)))
            .put(state2, state1, constraint(ip1Bdd))
            .put(state2, state2, IDENTITY)
            .put(state2, state3, IDENTITY)
            .build();
    BDD pfxBdd = _dst.toBDD(Prefix.parse("1.0.0.0/8"));
    BDDLoopDetectionAnalysis analysis =
        new BDDLoopDetectionAnalysis(_pkt, edgeTable, ImmutableMap.of(state1, pfxBdd));

    BDDFactory factory = _pkt.getFactory();
    long before = factory.numOutstandingBDDs();
    Map<StateExpr, BDD> loops = analysis.detectLoopsStateExpr();
    assertEquals(before + loops.size(), factory.numOutstandingBDDs());
    assertEquals(ImmutableMap.of(state1, ip1Bdd.or(ip2Bdd)), loops);
    // The inputs are still usable.
    assertEquals(pfxBdd, _dst.toBDD(Prefix.parse("1.0.0.0/8")));
  }

  /**
   * A start is reported only if its own flows reach a loop, not because they pass through a state
   * where other flows loop.
   *
   * <p>Network: {@code shared} sends {@code SELF_LOOP_SPACE} back to itself and accepts {@code
   * ACCEPTED_SPACE}. {@code looping} sends {@code SELF_LOOP_SPACE} to {@code shared}, and {@code
   * ACCEPTED_SPACE} to {@code upstream}, which sends it back to itself and on to {@code shared}: so
   * {@code shared} holds both spaces in every round. {@code accepted} sends {@code ACCEPTED_SPACE}
   * to {@code shared}.
   *
   * <p>Behavior: {@code looping} loops with both spaces; {@code accepted} with neither.
   */
  @Test
  void testStartWhoseFlowsAreAcceptedAtALoopingStateIsNotReported() {
    StateExpr looping = new OriginateVrf("looping", "default");
    StateExpr accepted = new OriginateVrf("accepted", "default");
    StateExpr upstream = new PostInVrf("upstream", "default");
    StateExpr shared = new PostInVrf("shared", "default");
    StateExpr sharedAccept = new NodeAccept("shared");
    Table<StateExpr, StateExpr, Transition> edges =
        ImmutableTable.<StateExpr, StateExpr, Transition>builder()
            .put(looping, shared, constraint(dst(SELF_LOOP_SPACE)))
            .put(looping, upstream, constraint(dst(ACCEPTED_SPACE)))
            .put(upstream, upstream, constraint(dst(ACCEPTED_SPACE)))
            .put(upstream, shared, constraint(dst(ACCEPTED_SPACE)))
            .put(accepted, shared, constraint(dst(ACCEPTED_SPACE)))
            .put(shared, shared, constraint(dst(SELF_LOOP_SPACE)))
            .put(shared, sharedAccept, constraint(dst(ACCEPTED_SPACE)))
            .put(sharedAccept, Accept.INSTANCE, constraint(dst(ACCEPTED_SPACE)))
            .build();

    Map<StateExpr, BDD> loops =
        new BDDLoopDetectionAnalysis(
                _pkt,
                edges,
                ImmutableMap.of(
                    looping,
                    dst(SELF_LOOP_SPACE).or(dst(ACCEPTED_SPACE)),
                    accepted,
                    dst(ACCEPTED_SPACE)))
            .detectLoopsStateExpr();

    assertEquals(
        ImmutableMap.of(
            looping,
            dst(SELF_LOOP_SPACE).or(dst(ACCEPTED_SPACE)),
            accepted,
            _pkt.getFactory().zero()),
        loops);
  }

  private static final String SELF_LOOP_SPACE = "10.0.0.0/24";
  private static final String ACCEPTED_SPACE = "10.0.1.0/24";

  // confirmLoops: which flows at each state go on forever

  /**
   * A loop with a tail keeps the loop and removes the tail: flows that leave the loop and stop do
   * not go on forever, even though they come from a loop.
   *
   * <p>Network: A -> B, B -> A, B -> C, each edge letting everything through. Every state has all
   * flows.
   *
   * <p>Behavior: A and B keep all flows; C, from which no path goes on forever, is removed.
   */
  @Test
  void testConfirmLoopsRemovesTheTailOfALoop() {
    Table<StateExpr, StateExpr, Transition> edges =
        ImmutableTable.<StateExpr, StateExpr, Transition>builder()
            .put(A, B, IDENTITY)
            .put(B, A, IDENTITY)
            .put(B, C, IDENTITY)
            .build();

    assertEquals(
        ImmutableMap.of(A, one(), B, one()),
        confirmLoops(edges, ImmutableMap.of(A, one(), B, one(), C, one())));
  }

  /**
   * A state keeps the flows that loop and loses the ones that only pass through it: the result is
   * per (state, flow), not per state.
   *
   * <p>Network: A sends SELF_LOOP_SPACE back to itself and ACCEPTED_SPACE on to B. A has both
   * spaces and B has ACCEPTED_SPACE.
   *
   * <p>Behavior: A keeps SELF_LOOP_SPACE only; B is removed.
   */
  @Test
  void testConfirmLoopsKeepsAtAStateOnlyTheFlowsThatLoop() {
    Table<StateExpr, StateExpr, Transition> edges =
        ImmutableTable.<StateExpr, StateExpr, Transition>builder()
            .put(A, A, constraint(dst(SELF_LOOP_SPACE)))
            .put(A, B, constraint(dst(ACCEPTED_SPACE)))
            .build();

    assertEquals(
        ImmutableMap.of(A, dst(SELF_LOOP_SPACE)),
        confirmLoops(
            edges,
            ImmutableMap.of(
                A, dst(SELF_LOOP_SPACE).or(dst(ACCEPTED_SPACE)), B, dst(ACCEPTED_SPACE))));
  }

  /**
   * Flows on a path into a loop are kept: they go on forever too, though not on a cycle themselves.
   *
   * <p>Network: A -> B, and B -> B, a self-loop; each edge lets everything through. Both states
   * have all flows.
   *
   * <p>Behavior: both keep all flows: B is on the cycle, and A leads into it.
   */
  @Test
  void testConfirmLoopsKeepsAPathIntoALoop() {
    Table<StateExpr, StateExpr, Transition> edges =
        ImmutableTable.<StateExpr, StateExpr, Transition>builder()
            .put(A, B, IDENTITY)
            .put(B, B, IDENTITY)
            .build();

    assertEquals(
        ImmutableMap.of(A, one(), B, one()),
        confirmLoops(edges, ImmutableMap.of(A, one(), B, one())));
  }

  /**
   * Without a cycle, nothing is kept.
   *
   * <p>Network: A -> B -> C, each edge letting everything through. Every state has all flows.
   *
   * <p>Behavior: every state is removed.
   */
  @Test
  void testConfirmLoopsWithoutACycleKeepsNothing() {
    Table<StateExpr, StateExpr, Transition> edges =
        ImmutableTable.<StateExpr, StateExpr, Transition>builder()
            .put(A, B, IDENTITY)
            .put(B, C, IDENTITY)
            .build();

    assertEquals(
        ImmutableMap.of(), confirmLoops(edges, ImmutableMap.of(A, one(), B, one(), C, one())));
  }

  private static final StateExpr A = new PostInVrf("a", "default");
  private static final StateExpr B = new PostInVrf("b", "default");
  private static final StateExpr C = new PostInVrf("c", "default");

  /**
   * {@link BDDLoopDetectionAnalysis#confirmLoops} of copies of {@code flows} over {@code edges}.
   * Also checks that it frees the BDDs it replaces or removes, and no others.
   */
  private Map<StateExpr, BDD> confirmLoops(
      Table<StateExpr, StateExpr, Transition> edges, Map<StateExpr, BDD> flows) {
    BDDLoopDetectionAnalysis analysis =
        new BDDLoopDetectionAnalysis(_pkt, edges, ImmutableMap.of());
    Map<StateExpr, BDD> result = new HashMap<>();
    flows.forEach((state, bdd) -> result.put(state, bdd.id()));
    BDDFactory factory = _pkt.getFactory();
    long before = factory.numOutstandingBDDs();
    analysis.confirmLoops(result);
    assertEquals(
        before - flows.size() + result.size(), factory.numOutstandingBDDs(), "leaked BDDs");
    return result;
  }

  private BDD one() {
    return _pkt.getFactory().one();
  }

  private BDD dst(String prefix) {
    return _dst.toBDD(Prefix.parse(prefix));
  }
}
