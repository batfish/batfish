package org.batfish.minesweeper.bdd;

import static org.batfish.minesweeper.ConfigAtomicPredicatesTestUtils.forDevice;
import static org.batfish.minesweeper.bdd.AsPathMatchExprToRegexes.ASSUMED_MAX_AS_PATH_LENGTH;
import static org.batfish.minesweeper.bdd.TransferBDD.isRelevantForDestination;
import static org.batfish.minesweeper.question.searchroutepolicies.SearchRoutePoliciesAnswerer.toSymbolicBgpOutputRoute;
import static org.batfish.question.testroutepolicies.TestRoutePoliciesAnswerer.simulatePolicy;
import static org.batfish.question.testroutepolicies.TestRoutePoliciesAnswerer.toQuestionBgpRoute;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedMap;
import com.google.common.collect.Range;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.stream.Collectors;
import net.sf.javabdd.BDD;
import net.sf.javabdd.BDDFactory;
import net.sf.javabdd.JFactory;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.BatfishException;
import org.batfish.common.NetworkSnapshot;
import org.batfish.common.bdd.IpSpaceToBDD;
import org.batfish.common.bdd.MutableBDDInteger;
import org.batfish.common.plugin.IBatfish;
import org.batfish.common.plugin.IBatfishTestAdapter;
import org.batfish.common.topology.TopologyProvider;
import org.batfish.datamodel.AbstractRoute;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.AsPathAccessList;
import org.batfish.datamodel.AsPathAccessListLine;
import org.batfish.datamodel.AsSet;
import org.batfish.datamodel.Bgpv4Route;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.NetworkFactory;
import org.batfish.datamodel.OriginType;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.PrefixRange;
import org.batfish.datamodel.PrefixSpace;
import org.batfish.datamodel.RouteFilterLine;
import org.batfish.datamodel.RouteFilterList;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.SubRange;
import org.batfish.datamodel.Topology;
import org.batfish.datamodel.TraceElement;
import org.batfish.datamodel.bgp.TunnelEncapsulationAttribute;
import org.batfish.datamodel.bgp.community.Community;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.bgp.community.LargeCommunity;
import org.batfish.datamodel.bgp.community.StandardCommunity;
import org.batfish.datamodel.ospf.OspfMetricType;
import org.batfish.datamodel.questions.BgpRoute;
import org.batfish.datamodel.routing_policy.Environment;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.datamodel.routing_policy.as_path.AsPathMatchAny;
import org.batfish.datamodel.routing_policy.as_path.AsPathMatchRegex;
import org.batfish.datamodel.routing_policy.as_path.AsSetsMatchingRanges;
import org.batfish.datamodel.routing_policy.as_path.HasAsPathLength;
import org.batfish.datamodel.routing_policy.as_path.InputAsPath;
import org.batfish.datamodel.routing_policy.as_path.MatchAsPath;
import org.batfish.datamodel.routing_policy.communities.AllStandardCommunities;
import org.batfish.datamodel.routing_policy.communities.CommunityExprsSet;
import org.batfish.datamodel.routing_policy.communities.CommunityIs;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchAll;
import org.batfish.datamodel.routing_policy.communities.CommunitySet;
import org.batfish.datamodel.routing_policy.communities.CommunitySetDifference;
import org.batfish.datamodel.routing_policy.communities.CommunitySetUnion;
import org.batfish.datamodel.routing_policy.communities.HasCommunity;
import org.batfish.datamodel.routing_policy.communities.InputCommunities;
import org.batfish.datamodel.routing_policy.communities.LiteralCommunitySet;
import org.batfish.datamodel.routing_policy.communities.MatchCommunities;
import org.batfish.datamodel.routing_policy.communities.SetCommunities;
import org.batfish.datamodel.routing_policy.communities.StandardCommunityHighLowExprs;
import org.batfish.datamodel.routing_policy.communities.StandardCommunityHighMatch;
import org.batfish.datamodel.routing_policy.communities.StandardCommunityLowMatch;
import org.batfish.datamodel.routing_policy.expr.BgpPeerAddressNextHop;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.BooleanExprs;
import org.batfish.datamodel.routing_policy.expr.CallExpr;
import org.batfish.datamodel.routing_policy.expr.Conjunction;
import org.batfish.datamodel.routing_policy.expr.ConjunctionChain;
import org.batfish.datamodel.routing_policy.expr.DecrementAdministrativeCost;
import org.batfish.datamodel.routing_policy.expr.DecrementLocalPreference;
import org.batfish.datamodel.routing_policy.expr.DecrementMetric;
import org.batfish.datamodel.routing_policy.expr.DestinationNetwork;
import org.batfish.datamodel.routing_policy.expr.DiscardNextHop;
import org.batfish.datamodel.routing_policy.expr.Disjunction;
import org.batfish.datamodel.routing_policy.expr.DisjunctionChain;
import org.batfish.datamodel.routing_policy.expr.ExplicitAs;
import org.batfish.datamodel.routing_policy.expr.ExplicitPrefixSet;
import org.batfish.datamodel.routing_policy.expr.FirstMatchChain;
import org.batfish.datamodel.routing_policy.expr.IncrementAdministrativeCost;
import org.batfish.datamodel.routing_policy.expr.IncrementLocalPreference;
import org.batfish.datamodel.routing_policy.expr.IncrementMetric;
import org.batfish.datamodel.routing_policy.expr.IntComparator;
import org.batfish.datamodel.routing_policy.expr.IntComparison;
import org.batfish.datamodel.routing_policy.expr.IpNextHop;
import org.batfish.datamodel.routing_policy.expr.IpPrefix;
import org.batfish.datamodel.routing_policy.expr.LegacyMatchAsPath;
import org.batfish.datamodel.routing_policy.expr.LiteralAdministrativeCost;
import org.batfish.datamodel.routing_policy.expr.LiteralAsList;
import org.batfish.datamodel.routing_policy.expr.LiteralAsPath;
import org.batfish.datamodel.routing_policy.expr.LiteralInt;
import org.batfish.datamodel.routing_policy.expr.LiteralLong;
import org.batfish.datamodel.routing_policy.expr.LiteralOrigin;
import org.batfish.datamodel.routing_policy.expr.LiteralTunnelEncapsulationAttribute;
import org.batfish.datamodel.routing_policy.expr.MatchClusterListLength;
import org.batfish.datamodel.routing_policy.expr.MatchColor;
import org.batfish.datamodel.routing_policy.expr.MatchColor2;
import org.batfish.datamodel.routing_policy.expr.MatchInterface;
import org.batfish.datamodel.routing_policy.expr.MatchIpv4;
import org.batfish.datamodel.routing_policy.expr.MatchLocalPreference;
import org.batfish.datamodel.routing_policy.expr.MatchMetric;
import org.batfish.datamodel.routing_policy.expr.MatchPeerAddress;
import org.batfish.datamodel.routing_policy.expr.MatchPrefixSet;
import org.batfish.datamodel.routing_policy.expr.MatchProtocol;
import org.batfish.datamodel.routing_policy.expr.MatchSourceVrf;
import org.batfish.datamodel.routing_policy.expr.MatchTag;
import org.batfish.datamodel.routing_policy.expr.MatchTag2;
import org.batfish.datamodel.routing_policy.expr.NamedAsPathSet;
import org.batfish.datamodel.routing_policy.expr.NamedPrefixSet;
import org.batfish.datamodel.routing_policy.expr.NextHopIp;
import org.batfish.datamodel.routing_policy.expr.Not;
import org.batfish.datamodel.routing_policy.expr.SelfNextHop;
import org.batfish.datamodel.routing_policy.expr.TrackSucceeded;
import org.batfish.datamodel.routing_policy.expr.UnchangedNextHop;
import org.batfish.datamodel.routing_policy.expr.VarInt;
import org.batfish.datamodel.routing_policy.expr.VarLong;
import org.batfish.datamodel.routing_policy.expr.VarOrigin;
import org.batfish.datamodel.routing_policy.statement.CallStatement;
import org.batfish.datamodel.routing_policy.statement.ExcludeAsPath;
import org.batfish.datamodel.routing_policy.statement.If;
import org.batfish.datamodel.routing_policy.statement.PrependAsPath;
import org.batfish.datamodel.routing_policy.statement.RemoveTunnelEncapsulationAttribute;
import org.batfish.datamodel.routing_policy.statement.SetAdministrativeCost;
import org.batfish.datamodel.routing_policy.statement.SetColor;
import org.batfish.datamodel.routing_policy.statement.SetColor2;
import org.batfish.datamodel.routing_policy.statement.SetDefaultPolicy;
import org.batfish.datamodel.routing_policy.statement.SetDefaultTag;
import org.batfish.datamodel.routing_policy.statement.SetLocalPreference;
import org.batfish.datamodel.routing_policy.statement.SetMetric;
import org.batfish.datamodel.routing_policy.statement.SetNextHop;
import org.batfish.datamodel.routing_policy.statement.SetOrigin;
import org.batfish.datamodel.routing_policy.statement.SetOspfMetricType;
import org.batfish.datamodel.routing_policy.statement.SetTag;
import org.batfish.datamodel.routing_policy.statement.SetTag2;
import org.batfish.datamodel.routing_policy.statement.SetTunnelEncapsulationAttribute;
import org.batfish.datamodel.routing_policy.statement.SetWeight;
import org.batfish.datamodel.routing_policy.statement.Statement;
import org.batfish.datamodel.routing_policy.statement.Statements;
import org.batfish.datamodel.routing_policy.statement.Statements.StaticStatement;
import org.batfish.datamodel.routing_policy.statement.TraceableStatement;
import org.batfish.minesweeper.AsPathRegexAtomicPredicates;
import org.batfish.minesweeper.CommunityVar;
import org.batfish.minesweeper.ConfigAtomicPredicates;
import org.batfish.minesweeper.OspfType;
import org.batfish.minesweeper.SymbolicAsPathRegex;
import org.batfish.minesweeper.bdd.BDDTunnelEncapsulationAttribute.Value;
import org.batfish.minesweeper.bdd.TransferBDD.Context;
import org.batfish.minesweeper.utils.RouteMapEnvironment;
import org.batfish.question.testroutepolicies.Result;
import org.batfish.specifier.Location;
import org.batfish.specifier.LocationInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Tests for {@link TransferBDD}. */
class TransferBDDTest {

  private static final String HOSTNAME = "hostname";
  private static final String POLICY_NAME = "policy";
  private NetworkFactory _nf;
  private RoutingPolicy.Builder _policyBuilder;
  private IBatfish _batfish;
  private Configuration _baseConfig;
  private ConfigAtomicPredicates _configAPs;

  private static final String AS_PATH_NAME = "asPathName";

  static final class MockBatfish extends IBatfishTestAdapter {
    private final SortedMap<String, Configuration> _baseConfigs;

    MockBatfish(SortedMap<String, Configuration> baseConfigs) {
      _baseConfigs = ImmutableSortedMap.copyOf(baseConfigs);
    }

    @Override
    public SortedMap<String, Configuration> loadConfigurations(NetworkSnapshot snapshot) {
      if (getSnapshot().equals(snapshot)) {
        return _baseConfigs;
      }
      throw new IllegalArgumentException("Unknown snapshot: " + snapshot);
    }

    @Override
    public TopologyProvider getTopologyProvider() {
      return new TopologyProviderTestAdapter(this) {
        @Override
        public Topology getInitialLayer3Topology(NetworkSnapshot networkSnapshot) {
          return Topology.EMPTY;
        }
      };
    }

    @Override
    public Map<Location, LocationInfo> getLocationInfo(NetworkSnapshot networkSnapshot) {
      return ImmutableMap.of();
    }
  }

  @BeforeEach
  void setup() {
    setup(ConfigurationFormat.CISCO_IOS);
  }

  public void setup(ConfigurationFormat format) {
    _nf = new NetworkFactory();
    Configuration.Builder cb =
        _nf.configurationBuilder().setHostname(HOSTNAME).setConfigurationFormat(format);
    _baseConfig = cb.build();
    _nf.vrfBuilder().setOwner(_baseConfig).setName(Configuration.DEFAULT_VRF_NAME).build();
    _policyBuilder = _nf.routingPolicyBuilder().setOwner(_baseConfig).setName(POLICY_NAME);

    _batfish = new MockBatfish(ImmutableSortedMap.of(HOSTNAME, _baseConfig));
  }

  private BDDRoute anyRoute(BDDFactory factory) {
    return new BDDRoute(factory, 1, 1, 0, 0, 0, 0, ImmutableList.of());
  }

  private MatchPrefixSet matchPrefixSet(List<PrefixRange> prList) {
    return new MatchPrefixSet(
        DestinationNetwork.instance(), new ExplicitPrefixSet(new PrefixSpace(prList)));
  }

  /**
   * Compare the results of the symbolic route analysis with Batfish's concrete route simulation.
   * For each path returned by the symbolic analysis, we solve for an input route that goes down
   * that path, simulate it through the route map, and compare the result to what the symbolic
   * analysis expects.
   *
   * @param policy the route policy being checked
   * @param paths the results of the symbolic analysis -- a set of paths through the policy
   * @param factory the BDD factory
   * @return a boolean indicating whether the check succeeded
   */
  private boolean validatePaths(
      RoutingPolicy policy, List<TransferReturn> paths, BDDFactory factory) {
    for (TransferReturn path : paths) {
      // solve for an input route and environment that causes execution to go down this path
      BDD fullConstraints =
          path.getInputConstraints()
              .and(new BDDRoute(factory, _configAPs).wellFormednessConstraints(false));
      BDD fullModel = ModelGeneration.constraintsToModel(fullConstraints, _configAPs);
      AbstractRoute inRoute = ModelGeneration.satAssignmentToInputRoute(fullModel, _configAPs);
      RouteMapEnvironment env = ModelGeneration.satAssignmentToEnvironment(fullModel, _configAPs);

      // simulate the input route in that environment;
      // for good measure we simulate twice, with the policy respectively considered an import and
      // export policy
      Result<? extends AbstractRoute, Bgpv4Route> inResult =
          simulatePolicy(
              policy,
              inRoute,
              env.getSessionProperties(),
              Environment.Direction.IN,
              env.getSuccessfulTracks(),
              env.getSourceVrf());

      Result<? extends AbstractRoute, Bgpv4Route> outResult =
          simulatePolicy(
              policy,
              inRoute,
              env.getSessionProperties(),
              Environment.Direction.OUT,
              env.getSuccessfulTracks(),
              env.getSourceVrf());

      // convert the output route of each result to a form that can be compared against the results
      // of symbolic analysis
      Result<?, BgpRoute> inSymbolicResult =
          inResult.setOutputRoute(
              toSymbolicBgpOutputRoute(
                  toQuestionBgpRoute(inResult.getOutputRoute()), path.getOutputRoute()));
      Result<?, BgpRoute> outSymbolicResult =
          outResult.setOutputRoute(
              toSymbolicBgpOutputRoute(
                  toQuestionBgpRoute(outResult.getOutputRoute()), path.getOutputRoute()));

      // update the atomic predicates to include any prepended ASes on this path
      ConfigAtomicPredicates configAPsCopy = new ConfigAtomicPredicates(_configAPs);
      AsPathRegexAtomicPredicates aps = configAPsCopy.getAsPathRegexAtomicPredicates();
      aps.prependAPs(path.getOutputRoute().getPrependedASes());

      // compare the simulated results to that produced by the symbolic analysis
      LineAction action = path.getAccepted() ? LineAction.PERMIT : LineAction.DENY;
      boolean inValidate =
          ModelGeneration.validateModel(
              fullModel,
              path.getOutputRoute(),
              configAPsCopy,
              action,
              Environment.Direction.IN,
              inSymbolicResult);
      boolean outValidate =
          ModelGeneration.validateModel(
              fullModel,
              path.getOutputRoute(),
              configAPsCopy,
              action,
              Environment.Direction.OUT,
              outSymbolicResult);
      if (!inValidate || !outValidate) {
        return false;
      }
    }
    return true;
  }

  @Test
  void testExitAccept() {
    RoutingPolicy policy =
        _policyBuilder.addStatement(new StaticStatement(Statements.ExitAccept)).build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    List<TransferReturn> expectedPaths =
        ImmutableList.of(
            new TransferReturn(anyRoute(tbdd.getFactory()), tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testExitReject() {
    RoutingPolicy policy =
        _policyBuilder.addStatement(new StaticStatement(Statements.ExitReject)).build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    List<TransferReturn> expectedPaths =
        ImmutableList.of(
            new TransferReturn(anyRoute(tbdd.getFactory()), tbdd.getFactory().one(), false));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  /**
   * When constructed with an {@code originalRoute} whose variables are not at the default
   * positions, {@code computePaths} must express its output routes over THAT route's variables, not
   * a fresh default-layout {@link BDDRoute}'s. Here the route is allocated past a block of reserved
   * shared bits (via {@link BDDRouteFactory}), so a default-layout output route would sit on
   * entirely different variables and the accept path's output would not equal the supplied route.
   */
  @Test
  void testComputePathsHonorsOriginalRouteVariables() {
    RoutingPolicy policy =
        _policyBuilder.addStatement(new StaticStatement(Statements.ExitAccept)).build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    // originalRoute allocated after 10 reserved shared bits => non-default variable positions.
    BDDRouteFactory routeFactory =
        new BDDRouteFactory(_configAPs, /* numRoutes= */ 1, /* numSharedBits= */ 10);
    BDDRoute originalRoute = routeFactory.identityRoute(0);
    TransferBDD tbdd = new TransferBDD(routeFactory.getFactory(), originalRoute, _configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    assertThat(paths, hasSize(1));
    // The accepted path is the identity: its output route must be the supplied originalRoute (same
    // variables), not a fresh default-layout route.
    assertEquals(originalRoute, paths.get(0).getOutputRoute());
  }

  @Test
  void testEmptyPolicy() {

    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);
    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(_policyBuilder.build(), true);
    List<TransferReturn> expectedPaths =
        ImmutableList.of(
            new TransferReturn(anyRoute(tbdd.getFactory()), tbdd.getFactory().one(), false));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(_policyBuilder.build(), paths, tbdd.getFactory()));
  }

  @Test
  void testMatchPrefixRange() {
    _policyBuilder.addStatement(
        new If(
            matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.0.0.0/8:16-24"))),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute anyRoute = anyRoute(tbdd.getFactory());
    BDD expectedBDD = isRelevantForDestination(anyRoute, PrefixRange.fromString("1.0.0.0/8:16-24"));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(anyRoute(tbdd.getFactory()), expectedBDD, true),
            new TransferReturn(anyRoute(tbdd.getFactory()), expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testAcceptBeforeIf() {
    _policyBuilder.addStatement(Statements.ExitAccept.toStaticStatement());

    _policyBuilder.addStatement(
        new If(
            matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.0.0.0/32:32-32"))),
            ImmutableList.of(
                new SetLocalPreference(new LiteralLong(4)),
                Statements.ExitAccept.toStaticStatement())));

    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    List<TransferReturn> expectedPaths =
        ImmutableList.of(
            new TransferReturn(anyRoute(tbdd.getFactory()), tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testRejectBeforeIf() {
    _policyBuilder.addStatement(Statements.ExitReject.toStaticStatement());

    _policyBuilder.addStatement(
        new If(
            matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.0.0.0/32:32-32"))),
            ImmutableList.of(
                new SetLocalPreference(new LiteralLong(4)),
                Statements.ExitAccept.toStaticStatement())));

    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    List<TransferReturn> expectedPaths =
        ImmutableList.of(
            new TransferReturn(anyRoute(tbdd.getFactory()), tbdd.getFactory().one(), false));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testEarlyReturn() {
    _policyBuilder.addStatement(Statements.ReturnFalse.toStaticStatement());
    _policyBuilder.addStatement(Statements.ExitAccept.toStaticStatement());

    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    List<TransferReturn> expectedPaths =
        ImmutableList.of(
            new TransferReturn(anyRoute(tbdd.getFactory()), tbdd.getFactory().one(), false));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSuppress() {
    _policyBuilder.addStatement(
        new If(
            matchPrefixSet(ImmutableList.of(PrefixRange.fromString("0.0.0.0/0:32-32"))),
            ImmutableList.of(Statements.Suppress.toStaticStatement())));
    _policyBuilder.addStatement(Statements.ExitAccept.toStaticStatement());

    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute anyRoute = anyRoute(tbdd.getFactory());
    BDD expectedBDD = isRelevantForDestination(anyRoute, PrefixRange.fromString("0.0.0.0/0:32-32"));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(anyRoute(tbdd.getFactory()), expectedBDD, false),
            new TransferReturn(anyRoute(tbdd.getFactory()), expectedBDD.not(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testUnsuppress() {
    _policyBuilder.addStatement(
        new If(
            matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.0.0.0/8:31-32"))),
            ImmutableList.of(Statements.Suppress.toStaticStatement())));
    _policyBuilder.addStatement(
        new If(
            matchPrefixSet(ImmutableList.of(PrefixRange.fromString("0.0.0.0/0:32-32"))),
            ImmutableList.of(Statements.Unsuppress.toStaticStatement())));

    _policyBuilder.addStatement(Statements.ExitAccept.toStaticStatement());

    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute anyRoute = anyRoute(tbdd.getFactory());
    BDD suppressed = isRelevantForDestination(anyRoute, PrefixRange.fromString("1.0.0.0/8:31-32"));
    BDD unsuppressed =
        isRelevantForDestination(anyRoute, PrefixRange.fromString("0.0.0.0/0:32-32"));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(anyRoute, suppressed.and(unsuppressed), true),
            new TransferReturn(anyRoute, suppressed.and(unsuppressed.not()), false),
            new TransferReturn(anyRoute, suppressed.not().and(unsuppressed), true),
            new TransferReturn(anyRoute, suppressed.not().and(unsuppressed.not()), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetDefault() {
    _policyBuilder
        .addStatement(Statements.SetDefaultActionAccept.toStaticStatement())
        .addStatement(Statements.DefaultAction.toStaticStatement());

    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    List<TransferReturn> expectedPaths =
        ImmutableList.of(
            new TransferReturn(anyRoute(tbdd.getFactory()), tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetLocalDefault() {
    _policyBuilder
        .addStatement(Statements.SetLocalDefaultActionAccept.toStaticStatement())
        .addStatement(Statements.ReturnLocalDefaultAction.toStaticStatement());

    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    List<TransferReturn> expectedPaths =
        ImmutableList.of(
            new TransferReturn(anyRoute(tbdd.getFactory()), tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testPartialAccept() {
    _policyBuilder.addStatement(
        new If(
            matchPrefixSet(ImmutableList.of(PrefixRange.fromString("0.0.0.0/0:32-32"))),
            ImmutableList.of(Statements.ExitAccept.toStaticStatement())));

    _policyBuilder.addStatement(
        new If(
            matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.0.0.0/8:31-32"))),
            ImmutableList.of(
                new SetLocalPreference(new LiteralLong(3)),
                Statements.ExitAccept.toStaticStatement())));

    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDD if1 =
        isRelevantForDestination(
            anyRoute(tbdd.getFactory()), PrefixRange.fromString("0.0.0.0/0:32-32"));
    BDD if2 =
        isRelevantForDestination(
            anyRoute(tbdd.getFactory()), PrefixRange.fromString("1.0.0.0/8:31-32"));

    BDDRoute localPref3 = anyRoute(tbdd.getFactory());
    localPref3.setLocalPref(MutableBDDInteger.makeFromValue(tbdd.getFactory(), 32, 3));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(anyRoute(tbdd.getFactory()), if1, true),
            new TransferReturn(localPref3, if1.not().and(if2), true),
            new TransferReturn(anyRoute(tbdd.getFactory()), if1.not().and(if2.not()), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testPartialReturn() {
    _policyBuilder.addStatement(
        new If(
            matchPrefixSet(ImmutableList.of(PrefixRange.fromString("0.0.0.0/0:32-32"))),
            ImmutableList.of(Statements.ExitAccept.toStaticStatement())));

    _policyBuilder.addStatement(
        new If(
            matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.0.0.0/8:31-32"))),
            ImmutableList.of(
                new SetLocalPreference(new LiteralLong(3)),
                Statements.ReturnFalse.toStaticStatement())));

    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDD if1 =
        isRelevantForDestination(
            anyRoute(tbdd.getFactory()), PrefixRange.fromString("0.0.0.0/0:32-32"));
    BDD if2 =
        isRelevantForDestination(
            anyRoute(tbdd.getFactory()), PrefixRange.fromString("1.0.0.0/8:31-32"));

    BDDRoute localPref3 = anyRoute(tbdd.getFactory());
    localPref3.setLocalPref(MutableBDDInteger.makeFromValue(tbdd.getFactory(), 32, 3));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(anyRoute(tbdd.getFactory()), if1, true),
            new TransferReturn(localPref3, if1.not().and(if2), false),
            new TransferReturn(anyRoute(tbdd.getFactory()), if1.not().and(if2.not()), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testPartialReturnStatements() {
    _policyBuilder.addStatement(
        new If(
            matchPrefixSet(ImmutableList.of(PrefixRange.fromString("0.0.0.0/0:32-32"))),
            ImmutableList.of(
                new SetLocalPreference(new LiteralLong(2)),
                Statements.ExitAccept.toStaticStatement())));
    _policyBuilder.addStatement(
        new If(
            matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.0.0.0/8:31-32"))),
            ImmutableList.of(
                new SetLocalPreference(new LiteralLong(3)),
                Statements.ReturnFalse.toStaticStatement())));

    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDD if1 =
        isRelevantForDestination(
            anyRoute(tbdd.getFactory()), PrefixRange.fromString("0.0.0.0/0:32-32"));
    BDD if2 =
        isRelevantForDestination(
            anyRoute(tbdd.getFactory()), PrefixRange.fromString("1.0.0.0/8:31-32"));

    BDDRoute localPref2 = anyRoute(tbdd.getFactory());
    localPref2.setLocalPref(MutableBDDInteger.makeFromValue(tbdd.getFactory(), 32, 2));

    BDDRoute localPref3 = anyRoute(tbdd.getFactory());
    localPref3.setLocalPref(MutableBDDInteger.makeFromValue(tbdd.getFactory(), 32, 3));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(localPref2, if1, true),
            new TransferReturn(localPref3, if1.not().and(if2), false),
            new TransferReturn(anyRoute(tbdd.getFactory()), if1.not().and(if2.not()), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testNestedIf() {
    _policyBuilder.addStatement(
        new If(
            matchPrefixSet(ImmutableList.of(PrefixRange.fromString("0.0.0.0/0:32-32"))),
            ImmutableList.of(
                new If(
                    matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.0.0.0/8:31-32"))),
                    ImmutableList.of(Statements.ExitAccept.toStaticStatement())))));

    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    BDD if1 = isRelevantForDestination(any, PrefixRange.fromString("0.0.0.0/0:32-32"));
    BDD if2 = isRelevantForDestination(any, PrefixRange.fromString("1.0.0.0/8:31-32"));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, if1.and(if2), true),
            new TransferReturn(any, if1.and(if2.not()), false),
            new TransferReturn(any, if1.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testIfFalse() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    BooleanExprs.FALSE,
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    List<TransferReturn> expectedPaths =
        ImmutableList.of(
            new TransferReturn(anyRoute(tbdd.getFactory()), tbdd.getFactory().one(), false));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchIpv4() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    MatchIpv4.instance(),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    // currently we assume announcements are IPv4
    List<TransferReturn> expectedPaths =
        ImmutableList.of(
            new TransferReturn(anyRoute(tbdd.getFactory()), tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testNot() {
    _policyBuilder.addStatement(
        new If(
            new Not(matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.0.0.0/8:16-24")))),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    BDD if1 = isRelevantForDestination(any, PrefixRange.fromString("1.0.0.0/8:16-24")).not();

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, if1.not(), false), new TransferReturn(any, if1, true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testTwoPrefixes() {
    _policyBuilder.addStatement(
        new If(
            matchPrefixSet(
                ImmutableList.of(
                    PrefixRange.fromString("1.0.0.0/8:16-24"),
                    PrefixRange.fromString("1.2.0.0/16:20-32"))),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    BDD expectedBDD1 = isRelevantForDestination(any, PrefixRange.fromString("1.0.0.0/8:16-24"));
    BDD expectedBDD2 = isRelevantForDestination(any, PrefixRange.fromString("1.2.0.0/16:25-32"));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, expectedBDD1.or(expectedBDD2), true),
            new TransferReturn(any, expectedBDD1.or(expectedBDD2).not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testPrefixIntersection() {
    _policyBuilder.addStatement(
        new If(
            new Conjunction(
                ImmutableList.of(
                    matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.0.0.0/8:16-24"))),
                    matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.2.0.0/16:20-32"))))),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    BDD expectedBDD1 = isRelevantForDestination(any, PrefixRange.fromString("1.0.0.0/8:16-24"));
    BDD expectedBDD2 = isRelevantForDestination(any, PrefixRange.fromString("1.2.0.0/16:20-32"));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, expectedBDD1.not(), false),
            new TransferReturn(any, expectedBDD1.and(expectedBDD2.not()), false),
            new TransferReturn(any, expectedBDD1.and(expectedBDD2), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchEmptyPrefixSet() {
    _policyBuilder.addStatement(
        new If(
            matchPrefixSet(ImmutableList.of()),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    List<TransferReturn> expectedPaths =
        ImmutableList.of(
            new TransferReturn(anyRoute(tbdd.getFactory()), tbdd.getFactory().one(), false));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchNamedPrefixSet() {
    String name = "name";
    _baseConfig.setRouteFilterLists(
        ImmutableMap.of(
            name,
            new RouteFilterList(
                name,
                ImmutableList.of(
                    new RouteFilterLine(LineAction.DENY, Prefix.ZERO, new SubRange(32, 32)),
                    new RouteFilterLine(
                        LineAction.PERMIT, Prefix.parse("1.0.0.0/8"), new SubRange(31, 32))))));
    _policyBuilder.addStatement(
        new If(
            new MatchPrefixSet(DestinationNetwork.instance(), new NamedPrefixSet(name)),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    BDD expectedBDD = isRelevantForDestination(any, PrefixRange.fromString("1.0.0.0/8:31-31"));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, expectedBDD, true),
            new TransferReturn(any, expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetLocalPrefLiteral() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new SetLocalPreference(new LiteralLong(42)))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    MutableBDDInteger localPref = expected.getLocalPref();
    expected.setLocalPref(MutableBDDInteger.makeFromValue(localPref.getFactory(), 32, 42));

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetLocalPrefAndReject() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new SetLocalPreference(new LiteralLong(42)))
            .addStatement(new StaticStatement(Statements.ExitReject))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    // the local preference is now 42
    BDDRoute expected = anyRoute(tbdd.getFactory());
    MutableBDDInteger localPref = expected.getLocalPref();
    expected.setLocalPref(MutableBDDInteger.makeFromValue(localPref.getFactory(), 32, 42));

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), false));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetOrigin() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new SetOrigin(new LiteralOrigin(OriginType.INCOMPLETE, null)))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expectedRoute = anyRoute(tbdd.getFactory());
    expectedRoute.getOriginType().setValue(OriginType.INCOMPLETE);

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expectedRoute, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testUnsupportedSetOrigin() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new SetOrigin(new VarOrigin("var")))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expectedRoute = anyRoute(tbdd.getFactory());
    expectedRoute.setUnsupported(true);

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expectedRoute, tbdd.getFactory().one(), true)));
  }

  @Test
  void testSetOpsfMetricType_1() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new SetOspfMetricType(OspfMetricType.E1))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expectedRoute = anyRoute(tbdd.getFactory());
    expectedRoute.getOspfMetric().setValue(OspfType.E1);

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expectedRoute, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetOpsfMetricType_2() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new SetOspfMetricType(OspfMetricType.E2))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expectedRoute = anyRoute(tbdd.getFactory());
    expectedRoute.getOspfMetric().setValue(OspfType.E2);

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expectedRoute, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetMetric() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new SetMetric(new LiteralLong(50)))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    MutableBDDInteger med = expected.getMed();
    expected.setMed(MutableBDDInteger.makeFromValue(med.getFactory(), 32, 50));

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testTwoIncrements() {
    List<Statement> stmts =
        ImmutableList.of(
            new SetLocalPreference(new IncrementLocalPreference(5)),
            new SetLocalPreference(new IncrementLocalPreference(5)),
            new StaticStatement(Statements.ExitAccept));
    RoutingPolicy policy = _policyBuilder.setStatements(stmts).build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    MutableBDDInteger localPref = expected.getLocalPref();
    // since the increments read from the original route, the first increment is lost
    expected.setLocalPref(
        expected
            .getLocalPref()
            .addClipping(MutableBDDInteger.makeFromValue(localPref.getFactory(), 32, 5)));

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));

    // now do the analysis again, but with reading and writing intermediate attributes
    setup(ConfigurationFormat.CISCO_IOS);
    policy =
        _policyBuilder
            .setStatements(
                ImmutableList.<Statement>builder()
                    .add(new StaticStatement(Statements.SetWriteIntermediateBgpAttributes))
                    .add(new StaticStatement(Statements.SetReadIntermediateBgpAttributes))
                    .addAll(stmts)
                    .build())
            .build();
    paths = tbdd.computePaths(policy, true);

    expected = anyRoute(tbdd.getFactory());
    localPref = expected.getLocalPref();
    // now both increments take effect
    expected.setLocalPref(
        expected
            .getLocalPref()
            .addClipping(MutableBDDInteger.makeFromValue(localPref.getFactory(), 32, 10)));

    expectedPaths = ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    // TODO: validation currently fails due to a bug in concrete route simulation
    // assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetTag() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new SetTag(new LiteralLong(42)))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    MutableBDDInteger tag = expected.getTag();
    expected.setTag(MutableBDDInteger.makeFromValue(tag.getFactory(), 32, 42));

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetTunnelEncapsulationAttribute() {
    TunnelEncapsulationAttribute attr =
        new TunnelEncapsulationAttribute(Ip.FIRST_CLASS_A_PRIVATE_IP);
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new SetTunnelEncapsulationAttribute(new LiteralTunnelEncapsulationAttribute(attr)))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);
    expected.getTunnelEncapsulationAttribute().setValue(Value.literal(attr));
    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));

    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testRemoveTunnelEncapsulationAttribute() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(RemoveTunnelEncapsulationAttribute.instance())
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);
    expected.getTunnelEncapsulationAttribute().setValue(Value.absent());
    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));

    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetWeight() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new SetWeight(new LiteralInt(42)))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    MutableBDDInteger weight = expected.getWeight();
    expected.setWeight(MutableBDDInteger.makeFromValue(weight.getFactory(), 16, 42));

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  /** A policy that executes the given statements and then accepts. */
  private RoutingPolicy acceptAfter(Statement... statements) {
    for (Statement statement : statements) {
      _policyBuilder.addStatement(statement);
    }
    return _policyBuilder.addStatement(new StaticStatement(Statements.ExitAccept)).build();
  }

  /** A policy that accepts the routes matching {@code expr} and rejects all others. */
  private RoutingPolicy acceptIf(BooleanExpr expr) {
    return _policyBuilder
        .addStatement(new If(expr, ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
        .build();
  }

  /** Builds the analysis for the policies of the base configuration as they are now. */
  private TransferBDD analysisOfBaseConfig() {
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);
    return new TransferBDD(_configAPs);
  }

  /** Asserts that {@code policy} has a single path, which accepts every route as {@code output}. */
  private void assertAcceptsAllAs(RoutingPolicy policy, TransferBDD tbdd, BDDRoute output) {
    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    assertEquals(
        ImmutableList.of(new TransferReturn(output, tbdd.getFactory().one(), true)), paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  /**
   * Asserts that {@code policy} accepts exactly the routes satisfying {@code matched}, without
   * changing them.
   */
  private void assertAcceptsExactly(RoutingPolicy policy, TransferBDD tbdd, BDD matched) {
    BDDRoute any = new BDDRoute(tbdd.getFactory(), _configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    assertEquals(
        ImmutableList.of(
            new TransferReturn(any, matched, true), new TransferReturn(any, matched.not(), false)),
        paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetTag2() {
    RoutingPolicy policy = acceptAfter(new SetTag2(new LiteralLong(42)));
    TransferBDD tbdd = analysisOfBaseConfig();

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);
    expected.getTag2().setValue(42);
    assertAcceptsAllAs(policy, tbdd, expected);
  }

  @Test
  void testSetColor() {
    RoutingPolicy policy = acceptAfter(new SetColor(new LiteralLong(42)));
    TransferBDD tbdd = analysisOfBaseConfig();

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);
    expected.getColor().setValue(42);
    assertAcceptsAllAs(policy, tbdd, expected);
  }

  @Test
  void testSetColor2() {
    RoutingPolicy policy = acceptAfter(new SetColor2(new LiteralLong(42)));
    TransferBDD tbdd = analysisOfBaseConfig();

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);
    expected.getColor2().setValue(42);
    assertAcceptsAllAs(policy, tbdd, expected);
  }

  @Test
  void testSetTag2ToZero() {
    RoutingPolicy policy = acceptAfter(new SetTag2(new LiteralLong(0)));
    TransferBDD tbdd = analysisOfBaseConfig();

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);
    expected.getTag2().setValue(0);
    assertAcceptsAllAs(policy, tbdd, expected);
  }

  @Test
  void testSetTag2Unsupported() {
    RoutingPolicy policy = acceptAfter(new SetTag2(new VarLong("var")));
    TransferBDD tbdd = analysisOfBaseConfig();
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);
    expected.setUnsupported(true);
    assertEquals(
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)), paths);
  }

  @Test
  void testSetColorUnsupported() {
    RoutingPolicy policy = acceptAfter(new SetColor(new VarLong("var")));
    TransferBDD tbdd = analysisOfBaseConfig();
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);
    expected.setUnsupported(true);
    assertEquals(
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)), paths);
  }

  @Test
  void testMatchTag2() {
    RoutingPolicy policy = acceptIf(new MatchTag2(IntComparator.EQ, new LiteralLong(42)));
    TransferBDD tbdd = analysisOfBaseConfig();

    BDD hasTag2 = new BDDRoute(tbdd.getFactory(), _configAPs).getTag2().value(42);
    assertAcceptsExactly(policy, tbdd, hasTag2);
  }

  @Test
  void testMatchTag2Zero() {
    RoutingPolicy policy = acceptIf(new MatchTag2(IntComparator.EQ, new LiteralLong(0)));
    TransferBDD tbdd = analysisOfBaseConfig();

    BDD noTag2 = new BDDRoute(tbdd.getFactory(), _configAPs).getTag2().value(0);
    assertAcceptsExactly(policy, tbdd, noTag2);
  }

  @Test
  void testMatchColor() {
    RoutingPolicy policy = acceptIf(new MatchColor(42));
    TransferBDD tbdd = analysisOfBaseConfig();

    BDD hasColor = new BDDRoute(tbdd.getFactory(), _configAPs).getColor().value(42);
    assertAcceptsExactly(policy, tbdd, hasColor);
  }

  @Test
  void testMatchColor2() {
    RoutingPolicy policy = acceptIf(new MatchColor2(42));
    TransferBDD tbdd = analysisOfBaseConfig();

    BDD hasColor2 = new BDDRoute(tbdd.getFactory(), _configAPs).getColor2().value(42);
    assertAcceptsExactly(policy, tbdd, hasColor2);
  }

  @Test
  void testMatchTag2NonEqualityUnsupported() {
    RoutingPolicy policy = acceptIf(new MatchTag2(IntComparator.GE, new LiteralLong(42)));
    TransferBDD tbdd = analysisOfBaseConfig();
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = new BDDRoute(tbdd.getFactory(), _configAPs);
    any.setUnsupported(true);
    assertEquals(ImmutableList.of(new TransferReturn(any, tbdd.getFactory().one(), false)), paths);
  }

  @Test
  void testMatchTag2VariableUnsupported() {
    RoutingPolicy policy = acceptIf(new MatchTag2(IntComparator.EQ, new VarLong("var")));
    TransferBDD tbdd = analysisOfBaseConfig();
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = new BDDRoute(tbdd.getFactory(), _configAPs);
    any.setUnsupported(true);
    assertEquals(ImmutableList.of(new TransferReturn(any, tbdd.getFactory().one(), false)), paths);
  }

  @Test
  void testSetThenMatchTag2() {
    // Junos matches on the output attributes, so the match sees the value just set
    setup(ConfigurationFormat.JUNIPER);
    _policyBuilder.addStatement(new SetTag2(new LiteralLong(42)));
    RoutingPolicy policy = acceptIf(new MatchTag2(IntComparator.EQ, new LiteralLong(42)));
    TransferBDD tbdd = analysisOfBaseConfig();

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);
    expected.getTag2().setValue(42);
    assertAcceptsAllAs(policy, tbdd, expected);
  }

  @Test
  void testSetThenMatchOtherColor() {
    // Junos matches on the output attributes, so the match sees the value just set
    setup(ConfigurationFormat.JUNIPER);
    _policyBuilder.addStatement(new SetColor(new LiteralLong(42)));
    RoutingPolicy policy = acceptIf(new MatchColor(7));
    TransferBDD tbdd = analysisOfBaseConfig();
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);
    expected.getColor().setValue(42);
    assertEquals(
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), false)), paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetWeightUnsupported() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new SetWeight(new VarInt("var")))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    expected.setUnsupported(true);

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
  }

  @Test
  void testSetAdminDistance() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new SetAdministrativeCost(new LiteralAdministrativeCost(255)))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    MutableBDDInteger ad = expected.getAdminDist();
    expected.setAdminDist(MutableBDDInteger.makeFromValue(ad.getFactory(), 32, 255));

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testIncrementAdminDistance() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new SetAdministrativeCost(
                    new IncrementAdministrativeCost(50, AbstractRoute.MAX_ADMIN_DISTANCE)))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    MutableBDDInteger ad = expected.getAdminDist();
    // Admin dist incremented by 50 with clipping
    expected.setAdminDist(ad.addClipping(MutableBDDInteger.makeFromValue(ad.getFactory(), 32, 50)));

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testDecrementAdminDistance() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new SetAdministrativeCost(new DecrementAdministrativeCost(30, 0)))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    MutableBDDInteger ad = expected.getAdminDist();
    // Admin dist decremented by 30 with clipping
    expected.setAdminDist(ad.subClipping(MutableBDDInteger.makeFromValue(ad.getFactory(), 32, 30)));

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchTag() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new MatchTag(IntComparator.EQ, new LiteralLong(42)),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, any.getTag().value(42), true),
            new TransferReturn(any, any.getTag().value(42).not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetThenMatchTag() {

    Statement setTag = new SetTag(new LiteralLong(42));
    Statement cond =
        new If(
            new MatchTag(IntComparator.EQ, new LiteralLong(42)),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept)));
    RoutingPolicy policy = _policyBuilder.addStatement(setTag).addStatement(cond).build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    // the analysis will use the original route for matching
    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    BDDRoute expected = new BDDRoute(any);
    MutableBDDInteger tag = expected.getTag();
    expected.setTag(MutableBDDInteger.makeFromValue(tag.getFactory(), 32, 42));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(expected, any.getTag().value(42), true),
            new TransferReturn(expected, any.getTag().value(42).not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));

    // now do the analysis again but use the output attributes for matching
    setup(ConfigurationFormat.JUNIPER);
    policy = _policyBuilder.addStatement(setTag).addStatement(cond).build();
    paths = tbdd.computePaths(policy, true);

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));

    // do the analysis again, but reading and writing to intermediate attributes
    setup(ConfigurationFormat.CISCO_IOS);
    policy =
        _policyBuilder
            .setStatements(
                ImmutableList.<Statement>builder()
                    .add(new StaticStatement(Statements.SetWriteIntermediateBgpAttributes))
                    .add(new StaticStatement(Statements.SetReadIntermediateBgpAttributes))
                    .add(setTag)
                    .add(cond)
                    .build())
            .build();
    paths = tbdd.computePaths(policy, true);

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));

    // do the analysis again, but where the tag update happens before we start writing to
    // intermediate attributes
    setup(ConfigurationFormat.CISCO_IOS);
    policy =
        _policyBuilder
            .setStatements(
                ImmutableList.<Statement>builder()
                    .add(setTag)
                    .add(new StaticStatement(Statements.SetWriteIntermediateBgpAttributes))
                    .add(new StaticStatement(Statements.SetReadIntermediateBgpAttributes))
                    .add(cond)
                    .build())
            .build();
    paths = tbdd.computePaths(policy, true);

    // the tag update is not read
    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(expected, any.getTag().value(42), true),
            new TransferReturn(expected, any.getTag().value(42).not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));

    // do the analysis once more, but testing the behavior of unsetting writes to BGP attributes
    setup(ConfigurationFormat.CISCO_IOS);
    policy =
        _policyBuilder
            .setStatements(
                ImmutableList.<Statement>builder()
                    .add(new StaticStatement(Statements.SetWriteIntermediateBgpAttributes))
                    .add(new StaticStatement(Statements.SetReadIntermediateBgpAttributes))
                    .add(setTag)
                    .add(new StaticStatement(Statements.UnsetWriteIntermediateBgpAttributes))
                    .add(new SetTag(new LiteralLong(0)))
                    .add(cond)
                    .build())
            .build();
    paths = tbdd.computePaths(policy, true);

    expected.setTag(MutableBDDInteger.makeFromValue(tag.getFactory(), 32, 0));

    // the second tag update is not read since it was not written to intermediate attributes
    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchTagLT() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new MatchTag(IntComparator.LT, new LiteralLong(2)),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    BDD tag01 = any.getTag().value(0).or(any.getTag().value(1));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, tag01, true), new TransferReturn(any, tag01.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchMetric() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new MatchMetric(IntComparator.EQ, new LiteralLong(42)),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, any.getMed().value(42), true),
            new TransferReturn(any, any.getMed().value(42).not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchMetricGE() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new MatchMetric(IntComparator.GE, new LiteralLong(2)),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    BDD metricGETwo = any.getMed().value(0).or(any.getMed().value(1)).not();

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, metricGETwo, true),
            new TransferReturn(any, metricGETwo.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetThenMatchMetric() {
    List<Statement> stmts =
        ImmutableList.of(
            new SetMetric(new LiteralLong(42)),
            new If(
                new MatchMetric(IntComparator.EQ, new LiteralLong(42)),
                ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.setStatements(stmts).build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    // the analysis will use the original route for matching
    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    BDDRoute expected = new BDDRoute(any);
    MutableBDDInteger metric = expected.getMed();
    expected.setMed(MutableBDDInteger.makeFromValue(metric.getFactory(), 32, 42));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(expected, any.getMed().value(42), true),
            new TransferReturn(expected, any.getMed().value(42).not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));

    // now do the analysis again but use the output attributes for matching
    setup(ConfigurationFormat.JUNIPER);
    policy = _policyBuilder.setStatements(stmts).build();
    paths = tbdd.computePaths(policy, true);

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchMetricUnsupported() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new MatchMetric(IntComparator.EQ, new VarLong("var")),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    any.setUnsupported(true);

    assertEquals(paths, ImmutableList.of(new TransferReturn(any, tbdd.getFactory().one(), false)));
  }

  @Test
  void testMatchLocalPreference() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new MatchLocalPreference(IntComparator.EQ, new LiteralLong(42)),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, any.getLocalPref().value(42), true),
            new TransferReturn(any, any.getLocalPref().value(42).not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchLocalPreferenceGE() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new MatchLocalPreference(IntComparator.GE, new LiteralLong(2)),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    BDD lpGETwo = any.getLocalPref().value(0).or(any.getLocalPref().value(1)).not();

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, lpGETwo, true), new TransferReturn(any, lpGETwo.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetThenMatchLocalPreference() {
    List<Statement> stmts =
        ImmutableList.of(
            new SetLocalPreference(new LiteralLong(42)),
            new If(
                new MatchLocalPreference(IntComparator.EQ, new LiteralLong(42)),
                ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.setStatements(stmts).build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    // the analysis will use the original route for matching
    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    BDDRoute expected = new BDDRoute(any);
    MutableBDDInteger lp = expected.getLocalPref();
    expected.setLocalPref(MutableBDDInteger.makeFromValue(lp.getFactory(), 32, 42));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(expected, any.getLocalPref().value(42), true),
            new TransferReturn(expected, any.getLocalPref().value(42).not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));

    // now do the analysis again but use the output attributes for matching
    setup(ConfigurationFormat.JUNIPER);
    policy = _policyBuilder.setStatements(stmts).build();
    paths = tbdd.computePaths(policy, true);

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchLocalPreferenceUnsupported() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new MatchLocalPreference(IntComparator.EQ, new VarLong("var")),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    any.setUnsupported(true);

    assertEquals(paths, ImmutableList.of(new TransferReturn(any, tbdd.getFactory().one(), false)));
  }

  @Test
  void testMatchClusterListLength() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    MatchClusterListLength.of(IntComparator.EQ, new LiteralInt(42)),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, any.getClusterListLength().value(42), true),
            new TransferReturn(any, any.getClusterListLength().value(42).not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchClusterListLengthLE() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    MatchClusterListLength.of(IntComparator.LE, new LiteralInt(2)),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    BDD clusterListLengthLETwo =
        any.getClusterListLength()
            .value(0)
            .or(any.getClusterListLength().value(1))
            .or(any.getClusterListLength().value(2));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, clusterListLengthLETwo, true),
            new TransferReturn(any, clusterListLengthLETwo.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchClusterListLengthUnsupported() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    MatchClusterListLength.of(IntComparator.EQ, new VarInt("var")),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    any.setUnsupported(true);

    assertEquals(paths, ImmutableList.of(new TransferReturn(any, tbdd.getFactory().one(), false)));
  }

  @Test
  void testTrackSucceeded() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new TrackSucceeded("mytrack"),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = new BDDRoute(tbdd.getFactory(), _configAPs);
    BDD trackPred = any.getTracks()[0];

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, trackPred, true),
            new TransferReturn(any, trackPred.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchSourceVrf() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new MatchSourceVrf("mysource"),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = new BDDRoute(tbdd.getFactory(), _configAPs);
    BDD sourcePred = any.getSourceVrfs().value(0);

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, sourcePred, true),
            new TransferReturn(any, sourcePred.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchInterface() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new MatchInterface(ImmutableSet.of("int1", "int2")),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = new BDDRoute(tbdd.getFactory(), _configAPs);
    BDD intPred = any.getNextHopInterfaces().value(0).or(any.getNextHopInterfaces().value(1));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, intPred, true), new TransferReturn(any, intPred.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchPeerAddress() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new MatchPeerAddress(ImmutableSet.of(Ip.parse("1.1.1.1"), Ip.parse("2.2.2.2"))),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept)),
                    ImmutableList.of(
                        new If(
                            new MatchPeerAddress(ImmutableSet.of(Ip.parse("3.3.3.3"))),
                            ImmutableList.of(new StaticStatement(Statements.ExitReject))))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = new BDDRoute(tbdd.getFactory(), _configAPs);
    BDD peerPred1 = any.getPeerAddress().value(0).or(any.getPeerAddress().value(1));
    BDD peerPred2 = any.getPeerAddress().value(2);

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, peerPred1, true),
            new TransferReturn(any, peerPred2, false),
            new TransferReturn(any, peerPred1.not().and(peerPred2.not()), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchNextHop() {
    _policyBuilder.addStatement(
        new If(
            new MatchPrefixSet(
                new IpPrefix(NextHopIp.instance(), new LiteralInt(Prefix.MAX_PREFIX_LENGTH)),
                new ExplicitPrefixSet(
                    new PrefixSpace(
                        ImmutableList.of(PrefixRange.fromPrefix(Prefix.parse("1.0.0.0/32")))))),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    BDD expectedBDD = any.getNextHop().toBDD(Prefix.parse("1.0.0.0/32"));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, expectedBDD, true),
            new TransferReturn(any, expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testNoMatchNextHop() {
    _policyBuilder.addStatement(
        new If(
            new MatchPrefixSet(
                new IpPrefix(NextHopIp.instance(), new LiteralInt(Prefix.MAX_PREFIX_LENGTH)),
                new ExplicitPrefixSet(
                    new PrefixSpace(
                        ImmutableList.of(PrefixRange.fromPrefix(Prefix.parse("1.0.0.0/8")))))),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    assertEquals(paths, ImmutableList.of(new TransferReturn(any, tbdd.getFactory().one(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testUnsupportedMatchNextHop() {
    _policyBuilder
        .addStatement(
            new If(
                new MatchPrefixSet(
                    new IpPrefix(NextHopIp.instance(), new LiteralInt(8)),
                    new ExplicitPrefixSet(
                        new PrefixSpace(
                            ImmutableList.of(PrefixRange.fromPrefix(Prefix.parse("1.0.0.0/8")))))),
                ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
        .addStatement(new StaticStatement(Statements.ExitAccept));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);
    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    expected.setUnsupported(true);

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
  }

  @Test
  void testDiscardNextHop() {
    _policyBuilder
        .addStatement(new SetNextHop(DiscardNextHop.INSTANCE))
        .addStatement(new StaticStatement(Statements.ExitAccept));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    expected.setNextHopType(BDDRoute.NextHopType.DISCARDED);
    expected.setNextHopSet(true);

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSelfNextHop() {
    _policyBuilder
        .addStatement(new SetNextHop(SelfNextHop.getInstance()))
        .addStatement(new StaticStatement(Statements.ExitAccept));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    expected.setNextHopType(BDDRoute.NextHopType.SELF);
    expected.setNextHopSet(true);

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testPeerAddressNextHop() {
    _policyBuilder
        .addStatement(new SetNextHop(BgpPeerAddressNextHop.getInstance()))
        .addStatement(new StaticStatement(Statements.ExitAccept));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    expected.setNextHopType(BDDRoute.NextHopType.BGP_PEER_ADDRESS);
    expected.setNextHopSet(true);

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetNextHop() {
    _policyBuilder
        .addStatement(new SetNextHop(new IpNextHop(ImmutableList.of(Ip.parse("1.1.1.1")))))
        .addStatement(new StaticStatement(Statements.ExitAccept));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    expected.setNextHopSet(true);
    expected.setNextHop(
        MutableBDDInteger.makeFromValue(expected.getFactory(), 32, Ip.parse("1.1.1.1").asLong()));

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testDiscardThenSetNextHop() {
    _policyBuilder
        .addStatement(new SetNextHop(DiscardNextHop.INSTANCE))
        .addStatement(new SetNextHop(new IpNextHop(ImmutableList.of(Ip.parse("1.1.1.1")))))
        .addStatement(new StaticStatement(Statements.ExitAccept));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    expected.setNextHopSet(true);
    expected.setNextHop(
        MutableBDDInteger.makeFromValue(expected.getFactory(), 32, Ip.parse("1.1.1.1").asLong()));

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testUnsupportedSetNextHop() {
    _policyBuilder.addStatement(new SetNextHop(UnchangedNextHop.getInstance()));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);
    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    expected.setNextHopSet(true);
    expected.setUnsupported(true);

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), false));
    assertEquals(expectedPaths, paths);
  }

  @Test
  void testMatchProtocol() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new MatchProtocol(RoutingProtocol.BGP, RoutingProtocol.OSPF),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    BDDDomain<RoutingProtocol> protocol = any.getProtocolHistory();

    BDD expectedBDD = protocol.value(RoutingProtocol.BGP).or(protocol.value(RoutingProtocol.OSPF));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, expectedBDD, true),
            new TransferReturn(any, expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testConditionalDefaultAction() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    BooleanExprs.CALL_EXPR_CONTEXT,
                    ImmutableList.of(),
                    ImmutableList.of(new StaticStatement(Statements.SetDefaultActionAccept))))
            .addStatement(new StaticStatement(Statements.DefaultAction))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    assertEquals(paths, ImmutableList.of(new TransferReturn(any, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testConditionalDefaultAction2() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.0.0.0/8:16-24"))),
                    ImmutableList.of(new StaticStatement(Statements.SetDefaultActionAccept))))
            .addStatement(new StaticStatement(Statements.DefaultAction))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    BDD expectedBDD = isRelevantForDestination(any, PrefixRange.fromString("1.0.0.0/8:16-24"));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, expectedBDD, true),
            new TransferReturn(any, expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testUnreachableSetDefaultAction() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.0.0.0/8:16-24"))),
                    ImmutableList.of(
                        new StaticStatement(Statements.SetDefaultActionAccept),
                        new StaticStatement(Statements.ExitReject))))
            .addStatement(new StaticStatement(Statements.DefaultAction))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    BDD expectedBDD = isRelevantForDestination(any, PrefixRange.fromString("1.0.0.0/8:16-24"));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, expectedBDD, false),
            new TransferReturn(any, expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testUnreachableUnhandled() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    BooleanExprs.CALL_EXPR_CONTEXT,
                    // currently we don't handle SetDefaultTag, but this branch is unreachable
                    ImmutableList.of(new SetDefaultTag(new LiteralLong(0L))),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    assertEquals(paths, ImmutableList.of(new TransferReturn(any, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testLegacyMatchAsPath() {
    _baseConfig.setAsPathAccessLists(
        ImmutableMap.of(
            AS_PATH_NAME,
            // AsPathAccessList only properly initializes its state upon deserialization
            SerializationUtils.clone(
                new AsPathAccessList(
                    AS_PATH_NAME,
                    ImmutableList.of(
                        new AsPathAccessListLine(LineAction.PERMIT, " 40$"),
                        new AsPathAccessListLine(LineAction.DENY, "^$"))))));
    _policyBuilder.addStatement(
        new If(
            new LegacyMatchAsPath(new NamedAsPathSet(AS_PATH_NAME)),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute anyRouteWithAPs = new BDDRoute(tbdd.getFactory(), _configAPs);
    BDDDomain<Integer> aps = anyRouteWithAPs.getAsPathRegexAtomicPredicates();

    // get the unique atomic predicate that corresponds to " 40$"
    Integer ap =
        _configAPs
            .getAsPathRegexAtomicPredicates()
            .getRegexAtomicPredicates()
            .get(new SymbolicAsPathRegex(" 40$"))
            .iterator()
            .next();

    BDD expectedBDD = aps.value(ap);

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(anyRouteWithAPs, expectedBDD, true),
            new TransferReturn(anyRouteWithAPs, expectedBDD.not(), false)));

    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchAsPath() {
    _policyBuilder.addStatement(
        new If(
            MatchAsPath.of(
                InputAsPath.instance(),
                AsPathMatchAny.of(
                    ImmutableList.of(AsPathMatchRegex.of(" 40$"), AsPathMatchRegex.of("^$")))),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute anyRouteWithAPs = new BDDRoute(tbdd.getFactory(), _configAPs);
    BDDDomain<Integer> aps = anyRouteWithAPs.getAsPathRegexAtomicPredicates();

    assertEquals(3, _configAPs.getAsPathRegexAtomicPredicates().getNumAtomicPredicates());

    Map<SymbolicAsPathRegex, Set<Integer>> regexMap =
        _configAPs.getAsPathRegexAtomicPredicates().getRegexAtomicPredicates();
    // get the unique atomic predicates that correspond to " 40$" and "^$"
    Integer ap1 = regexMap.get(new SymbolicAsPathRegex(" 40$")).iterator().next();
    Integer ap2 = regexMap.get(new SymbolicAsPathRegex("^$")).iterator().next();

    BDD expectedBDD = aps.value(ap1).or(aps.value(ap2));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(anyRouteWithAPs, expectedBDD, true),
            new TransferReturn(anyRouteWithAPs, expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));

    // now do the analysis again for a platform that matches on the output route;
    // the behavior should be the same since the as-path has not been updated
    setup(ConfigurationFormat.JUNIPER);
    paths = tbdd.computePaths(policy, true);

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(anyRouteWithAPs, expectedBDD, true),
            new TransferReturn(anyRouteWithAPs, expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchAsPathLengthAny() {
    _policyBuilder.addStatement(
        new If(
            MatchAsPath.of(
                InputAsPath.instance(),
                HasAsPathLength.of(
                    new IntComparison(
                        IntComparator.LE, new LiteralInt(ASSUMED_MAX_AS_PATH_LENGTH)))),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);
    assertEquals(1, _configAPs.getAsPathRegexAtomicPredicates().getNumAtomicPredicates());

    TransferBDD tbdd = new TransferBDD(_configAPs);
    BDDFactory factory = tbdd.getFactory();
    BDDRoute anyRouteWithAPs = new BDDRoute(tbdd.getFactory(), _configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    assertEquals(paths, ImmutableList.of(new TransferReturn(anyRouteWithAPs, factory.one(), true)));
    assertTrue(validatePaths(policy, paths, factory));
  }

  @Test
  void testMatchAsPathLengthNone() {
    _policyBuilder.addStatement(
        new If(
            MatchAsPath.of(
                InputAsPath.instance(),
                HasAsPathLength.of(new IntComparison(IntComparator.GT, new LiteralInt(3)))),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);
    assertEquals(1, _configAPs.getAsPathRegexAtomicPredicates().getNumAtomicPredicates());

    TransferBDD tbdd = new TransferBDD(_configAPs);
    BDDFactory factory = tbdd.getFactory();
    BDDRoute anyRouteWithAPs = new BDDRoute(tbdd.getFactory(), _configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    assertEquals(
        paths, ImmutableList.of(new TransferReturn(anyRouteWithAPs, factory.one(), false)));
    assertTrue(validatePaths(policy, paths, factory));
  }

  @Test
  void testConjunction() {
    _policyBuilder.addStatement(
        new If(
            new Conjunction(
                ImmutableList.of(
                    matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.0.0.0/8:16-24"))),
                    matchPrefixSet(ImmutableList.of(PrefixRange.fromString("0.0.0.0/0:24-32"))))),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    BDD conj1 = isRelevantForDestination(any, PrefixRange.fromString("1.0.0.0/8:16-24"));
    BDD conj2 = isRelevantForDestination(any, PrefixRange.fromString("0.0.0.0/0:24-32"));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, conj1.not(), false),
            new TransferReturn(any, conj1.and(conj2.not()), false),
            new TransferReturn(any, conj1.and(conj2), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testUnsupportedConjunction() {
    _policyBuilder.addStatement(
        new If(
            new Conjunction(
                ImmutableList.of(
                    matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.0.0.0/8:16-24"))),
                    // matching the metric against a variable is unsupported, so it should be
                    // ignored
                    new MatchMetric(IntComparator.EQ, new VarLong("var")),
                    matchPrefixSet(ImmutableList.of(PrefixRange.fromString("0.0.0.0/0:24-32"))))),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    BDDRoute unsupported = new BDDRoute(any);
    unsupported.setUnsupported(true);

    BDD conj1 = isRelevantForDestination(any, PrefixRange.fromString("1.0.0.0/8:16-24"));
    BDD conj2 = isRelevantForDestination(any, PrefixRange.fromString("0.0.0.0/0:24-32"));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, conj1.not(), false),
            new TransferReturn(unsupported, conj1.and(conj2.not()), false),
            new TransferReturn(unsupported, conj1.and(conj2), true)));
  }

  @Test
  void testStatefulConjunction() {
    String calledPolicyName = "calledPolicy";

    RoutingPolicy calledPolicy =
        _nf.routingPolicyBuilder()
            .setName(calledPolicyName)
            .setOwner(_baseConfig)
            .addStatement(
                new If(
                    BooleanExprs.TRUE,
                    ImmutableList.of(new SetLocalPreference(new LiteralLong(300L)))))
            .addStatement(new StaticStatement(Statements.ReturnTrue))
            .build();

    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new Conjunction(
                        ImmutableList.of(new CallExpr(calledPolicyName), BooleanExprs.TRUE)),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();

    _baseConfig.setRoutingPolicies(
        ImmutableMap.of(calledPolicyName, calledPolicy, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expectedOut = anyRoute(tbdd.getFactory());
    expectedOut.setLocalPref(MutableBDDInteger.makeFromValue(expectedOut.getFactory(), 32, 300));

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expectedOut, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testUnreachableStatefulConjunction() {
    String calledPolicyName = "calledPolicy";

    RoutingPolicy calledPolicy =
        _nf.routingPolicyBuilder()
            .setName(calledPolicyName)
            .setOwner(_baseConfig)
            .addStatement(
                new If(
                    BooleanExprs.TRUE,
                    ImmutableList.of(new SetLocalPreference(new LiteralLong(300L)))))
            .addStatement(new StaticStatement(Statements.ReturnTrue))
            .build();

    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new StaticStatement(Statements.ExitReject))
            .addStatement(
                new If(
                    new Conjunction(
                        ImmutableList.of(new CallExpr(calledPolicyName), BooleanExprs.TRUE)),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();

    _baseConfig.setRoutingPolicies(
        ImmutableMap.of(calledPolicyName, calledPolicy, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    assertEquals(paths, ImmutableList.of(new TransferReturn(any, tbdd.getFactory().one(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testConjunctionShortCircuit() {
    String calledPolicyName = "calledPolicy";

    RoutingPolicy calledPolicy =
        _nf.routingPolicyBuilder()
            .setName(calledPolicyName)
            .setOwner(_baseConfig)
            .addStatement(new SetLocalPreference(new LiteralLong(300L)))
            .addStatement(new StaticStatement(Statements.ReturnTrue))
            .build();

    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new Conjunction(
                        ImmutableList.of(
                            matchPrefixSet(
                                ImmutableList.of(
                                    new PrefixRange(
                                        Prefix.parse("1.0.0.0/8"), new SubRange(16, 24)))),
                            new CallExpr(calledPolicyName))),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept)),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();

    _baseConfig.setRoutingPolicies(
        ImmutableMap.of(calledPolicyName, calledPolicy, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    BDD conj1 = isRelevantForDestination(any, PrefixRange.fromString("1.0.0.0/8:16-24"));

    BDDRoute localPref300 = new BDDRoute(any);
    MutableBDDInteger localPref = localPref300.getLocalPref();
    localPref300.setLocalPref(MutableBDDInteger.makeFromValue(localPref.getFactory(), 32, 300));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, conj1.not(), true),
            new TransferReturn(localPref300, conj1, true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testApplyLongExprModification() {
    TransferBDD tbdd = new TransferBDD(forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME));
    TransferParam p = new TransferParam(false);
    BDDRoute orig = tbdd.getOriginalRoute();
    TransferBDDState state = new TransferBDDState(p, new TransferResult(orig.deepCopy()));
    Context context = Context.forPolicy(_policyBuilder.build());

    MutableBDDInteger value5 = MutableBDDInteger.makeFromValue(tbdd.getFactory(), 32, 5);
    value5.setValue(5);

    assertThat(
        tbdd.applyLongExprModification(state, context, BDDRoute::getMed, new IncrementMetric(5)),
        equalTo(orig.getMed().addClipping(value5)));
    assertThat(
        tbdd.applyLongExprModification(state, context, BDDRoute::getMed, new DecrementMetric(5)),
        equalTo(orig.getMed().subClipping(value5)));
    assertThat(
        tbdd.applyLongExprModification(
            state, context, BDDRoute::getLocalPref, new IncrementLocalPreference(5)),
        equalTo(orig.getLocalPref().addClipping(value5)));
    assertThat(
        tbdd.applyLongExprModification(
            state, context, BDDRoute::getLocalPref, new DecrementLocalPreference(5)),
        equalTo(orig.getLocalPref().subClipping(value5)));
  }

  @Test
  void testEmptyConjunction() {
    _policyBuilder.addStatement(
        new If(
            new Conjunction(ImmutableList.of()),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    assertEquals(paths, ImmutableList.of(new TransferReturn(any, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testDisjunction() {
    _policyBuilder.addStatement(
        new If(
            new Disjunction(
                ImmutableList.of(
                    matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.0.0.0/8:16-24"))),
                    matchPrefixSet(ImmutableList.of(PrefixRange.fromString("0.0.0.0/0:24-32"))))),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    BDD disj1 = isRelevantForDestination(any, PrefixRange.fromString("1.0.0.0/8:16-24"));
    BDD disj2 = isRelevantForDestination(any, PrefixRange.fromString("0.0.0.0/0:24-32"));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, disj1, true),
            new TransferReturn(any, disj1.not().and(disj2), true),
            new TransferReturn(any, disj1.not().and(disj2.not()), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testUnsupportedDisjunction() {
    _policyBuilder.addStatement(
        new If(
            new Disjunction(
                ImmutableList.of(
                    matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.0.0.0/8:16-24"))),
                    // matching the metric against a variable is unsupported, so it should be
                    // ignored
                    new MatchMetric(IntComparator.EQ, new VarLong("var")),
                    matchPrefixSet(ImmutableList.of(PrefixRange.fromString("0.0.0.0/0:24-32"))))),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    BDDRoute unsupported = new BDDRoute(any);
    unsupported.setUnsupported(true);

    BDD disj1 = isRelevantForDestination(any, PrefixRange.fromString("1.0.0.0/8:16-24"));
    BDD disj2 = isRelevantForDestination(any, PrefixRange.fromString("0.0.0.0/0:24-32"));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, disj1, true),
            new TransferReturn(unsupported, disj1.not().and(disj2), true),
            new TransferReturn(unsupported, disj1.not().and(disj2.not()), false)));
  }

  @Test
  void testDisjunctionShortCircuit() {
    String calledPolicyName = "calledPolicy";

    RoutingPolicy calledPolicy =
        _nf.routingPolicyBuilder()
            .setName(calledPolicyName)
            .setOwner(_baseConfig)
            .addStatement(new SetLocalPreference(new LiteralLong(300L)))
            .addStatement(new StaticStatement(Statements.ReturnTrue))
            .build();

    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new Disjunction(
                        ImmutableList.of(
                            matchPrefixSet(
                                ImmutableList.of(
                                    new PrefixRange(
                                        Prefix.parse("1.0.0.0/8"), new SubRange(16, 24)))),
                            new CallExpr(calledPolicyName))),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept)),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();

    _baseConfig.setRoutingPolicies(
        ImmutableMap.of(calledPolicyName, calledPolicy, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    BDD firstDisjunctBDD = isRelevantForDestination(any, PrefixRange.fromString("1.0.0.0/8:16-24"));
    BDDRoute localPref32 = new BDDRoute(any);
    localPref32.setLocalPref(MutableBDDInteger.makeFromValue(tbdd.getFactory(), 32, 300));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, firstDisjunctBDD, true),
            new TransferReturn(localPref32, firstDisjunctBDD.not(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testEmptyDisjunction() {
    _policyBuilder.addStatement(
        new If(
            new Disjunction(ImmutableList.of()),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    assertEquals(paths, ImmutableList.of(new TransferReturn(any, tbdd.getFactory().one(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testDisjunctionForAsPathGroup() {
    _policyBuilder.addStatement(
        new If(
            new Disjunction(
                MatchAsPath.of(InputAsPath.instance(), AsPathMatchRegex.of(" 40$")),
                MatchAsPath.of(InputAsPath.instance(), AsPathMatchRegex.of("^$"))),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute anyRouteWithAPs = new BDDRoute(tbdd.getFactory(), _configAPs);
    BDDDomain<Integer> aps = anyRouteWithAPs.getAsPathRegexAtomicPredicates();

    assertEquals(2, _configAPs.getAsPathRegexAtomicPredicates().getNumAtomicPredicates());

    Map<SymbolicAsPathRegex, Set<Integer>> regexMap =
        _configAPs.getAsPathRegexAtomicPredicates().getRegexAtomicPredicates();
    // get the unique atomic predicate that corresponds to the union of " 40$" and "^$"
    Integer ap =
        regexMap
            .get(
                SymbolicAsPathRegex.union(
                    ImmutableList.of(
                        new SymbolicAsPathRegex(" 40$"), new SymbolicAsPathRegex("^$"))))
            .iterator()
            .next();

    BDD expectedBDD = aps.value(ap);

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(anyRouteWithAPs, expectedBDD, true),
            new TransferReturn(anyRouteWithAPs, expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testAsSetsMatchingRanges() {
    AsSetsMatchingRanges asExpr =
        AsSetsMatchingRanges.of(true, true, ImmutableList.of(Range.closed(10L, 15L)));
    _policyBuilder.addStatement(
        new If(
            MatchAsPath.of(InputAsPath.instance(), asExpr),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute anyRouteWithAPs = new BDDRoute(tbdd.getFactory(), _configAPs);
    BDDDomain<Integer> aps = anyRouteWithAPs.getAsPathRegexAtomicPredicates();

    assertEquals(2, _configAPs.getAsPathRegexAtomicPredicates().getNumAtomicPredicates());

    Map<SymbolicAsPathRegex, Set<Integer>> regexMap =
        _configAPs.getAsPathRegexAtomicPredicates().getRegexAtomicPredicates();
    // get the unique atomic predicate that corresponds to the AsSetsMatchingRanges constraint
    Integer ap = regexMap.get(new SymbolicAsPathRegex(asExpr)).iterator().next();

    BDD expectedBDD = aps.value(ap);

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(anyRouteWithAPs, expectedBDD, true),
            new TransferReturn(anyRouteWithAPs, expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testDeleteCommunity() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new SetCommunities(
                    new CommunitySetDifference(
                        InputCommunities.instance(),
                        new CommunityIs(StandardCommunity.parse("4:44")))))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();

    _configAPs =
        forDevice(
            _batfish,
            _batfish.getSnapshot(),
            HOSTNAME,
            // add another community to be tracked by the analysis
            ImmutableSet.of(CommunityVar.from(StandardCommunity.parse("3:33"))),
            null);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);

    // each atomic predicate for community 4:44 has the 0 BDD
    for (int ap :
        tbdd.getCommunityAtomicPredicates()
            .get(CommunityVar.from(StandardCommunity.parse("4:44")))) {
      expected.getCommunityAtomicPredicates()[ap] = tbdd.getFactory().zero();
    }

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testAddCommunity() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new SetCommunities(
                    CommunitySetUnion.of(
                        InputCommunities.instance(),
                        new LiteralCommunitySet(CommunitySet.of(StandardCommunity.parse("4:44"))))))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs =
        forDevice(
            _batfish,
            _batfish.getSnapshot(),
            HOSTNAME,
            // add another community to be tracked by the analysis
            ImmutableSet.of(CommunityVar.from(StandardCommunity.parse("3:33"))),
            null);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);

    // each atomic predicate for community 4:44 has the 1 BDD
    for (int ap :
        tbdd.getCommunityAtomicPredicates()
            .get(CommunityVar.from(StandardCommunity.parse("4:44")))) {
      expected.getCommunityAtomicPredicates()[ap] = tbdd.getFactory().one();
    }

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testAddDeleteCommunity() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new SetCommunities(
                    CommunitySetUnion.of(
                        InputCommunities.instance(),
                        new LiteralCommunitySet(CommunitySet.of(StandardCommunity.parse("5:55"))))))
            .addStatement(
                new SetCommunities(
                    new CommunitySetDifference(
                        InputCommunities.instance(),
                        new CommunityIs(StandardCommunity.parse("4:44")))))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();

    _configAPs =
        forDevice(
            _batfish,
            _batfish.getSnapshot(),
            HOSTNAME,
            // add another community to be tracked by the analysis
            ImmutableSet.of(CommunityVar.from(StandardCommunity.parse("3:33"))),
            null);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);

    // each atomic predicate for community 4:44 has the 0 BDD
    for (int ap :
        tbdd.getCommunityAtomicPredicates()
            .get(CommunityVar.from(StandardCommunity.parse("4:44")))) {
      expected.getCommunityAtomicPredicates()[ap] = tbdd.getFactory().zero();
    }

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testAddCommunitiesTwice() {
    List<Statement> stmts =
        ImmutableList.of(
            new SetCommunities(
                CommunitySetUnion.of(
                    InputCommunities.instance(),
                    new LiteralCommunitySet(CommunitySet.of(StandardCommunity.parse("4:44"))))),
            new SetCommunities(
                CommunitySetUnion.of(
                    InputCommunities.instance(),
                    new LiteralCommunitySet(CommunitySet.of(StandardCommunity.parse("5:55"))))),
            new StaticStatement(Statements.ExitAccept));
    RoutingPolicy policy = _policyBuilder.setStatements(stmts).build();
    _configAPs =
        forDevice(
            _batfish,
            _batfish.getSnapshot(),
            HOSTNAME,
            // add another community to be tracked by the analysis
            ImmutableSet.of(CommunityVar.from(StandardCommunity.parse("3:33"))),
            null);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);

    // each atomic predicate for community 5:55 has the 1 BDD
    for (int ap :
        tbdd.getCommunityAtomicPredicates()
            .get(CommunityVar.from(StandardCommunity.parse("5:55")))) {
      expected.getCommunityAtomicPredicates()[ap] = tbdd.getFactory().one();
    }

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));

    // do the analysis once more, but after a directive to read from intermediate attributes
    setup(ConfigurationFormat.CISCO_IOS);
    policy =
        _policyBuilder
            .setStatements(
                ImmutableList.<Statement>builder()
                    .add(new StaticStatement(Statements.SetWriteIntermediateBgpAttributes))
                    .add(new StaticStatement(Statements.SetReadIntermediateBgpAttributes))
                    .addAll(stmts)
                    .build())
            .build();
    paths = tbdd.computePaths(policy, true);

    // now additionally each atomic predicate for community 4:44 has the 1 BDD
    for (int ap :
        tbdd.getCommunityAtomicPredicates()
            .get(CommunityVar.from(StandardCommunity.parse("4:44")))) {
      expected.getCommunityAtomicPredicates()[ap] = tbdd.getFactory().one();
    }
    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetExtendedCommunity() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new SetCommunities(
                    new LiteralCommunitySet(CommunitySet.of(ExtendedCommunity.parse("0:4:44")))))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs =
        forDevice(
            _batfish,
            _batfish.getSnapshot(),
            HOSTNAME,
            // make sure that the standard community 4:44 is not confused with the extended
            // community 0:4:44
            ImmutableSet.of(CommunityVar.from(StandardCommunity.parse("4:44"))),
            null);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);

    BDD[] expectedCommAPs = expected.getCommunityAtomicPredicates();
    Set<Integer> setAPs =
        tbdd.getCommunityAtomicPredicates()
            .get(CommunityVar.from(ExtendedCommunity.parse("0:4:44")));
    // each atomic predicate for community 0:4:44 has the 1 BDD; all others have the 0 BDD
    for (int i = 0; i < expectedCommAPs.length; i++) {
      if (setAPs.contains(i)) {
        expectedCommAPs[i] = tbdd.getFactory().one();
      } else {
        expectedCommAPs[i] = tbdd.getFactory().zero();
      }
    }

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetExtendedCommunityAdditive() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new SetCommunities(
                    new LiteralCommunitySet(CommunitySet.of(StandardCommunity.parse("5:55")))))
            .addStatement(
                new SetCommunities(
                    CommunitySetUnion.of(
                        InputCommunities.instance(),
                        new LiteralCommunitySet(
                            CommunitySet.of(ExtendedCommunity.parse("0:4:44"))))))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);

    BDD[] expectedCommAPs = expected.getCommunityAtomicPredicates();
    Set<Integer> setAPs =
        tbdd.getCommunityAtomicPredicates()
            .get(CommunityVar.from(ExtendedCommunity.parse("0:4:44")));
    // each atomic predicate for community 0:4:44 has the 1 BDD
    for (int i = 0; i < expectedCommAPs.length; i++) {
      if (setAPs.contains(i)) {
        expectedCommAPs[i] = tbdd.getFactory().one();
      }
    }

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetExtendedCommunityNotAdditive() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new SetCommunities(
                    new LiteralCommunitySet(CommunitySet.of(StandardCommunity.parse("5:55")))))
            .addStatement(
                new SetCommunities(
                    new LiteralCommunitySet(CommunitySet.of(ExtendedCommunity.parse("0:4:44")))))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);

    BDD[] expectedCommAPs = expected.getCommunityAtomicPredicates();
    Set<Integer> setAPs =
        tbdd.getCommunityAtomicPredicates()
            .get(CommunityVar.from(ExtendedCommunity.parse("0:4:44")));
    // each atomic predicate for community 0:4:44 has the 1 BDD; all others have the 0 BDD
    for (int i = 0; i < expectedCommAPs.length; i++) {
      if (setAPs.contains(i)) {
        expectedCommAPs[i] = tbdd.getFactory().one();
      } else {
        expectedCommAPs[i] = tbdd.getFactory().zero();
      }
    }

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetLargeCommunity() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new SetCommunities(
                    new LiteralCommunitySet(CommunitySet.of(LargeCommunity.of(10, 20, 30)))))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);

    BDD[] expectedCommAPs = expected.getCommunityAtomicPredicates();
    Set<Integer> setAPs =
        tbdd.getCommunityAtomicPredicates().get(CommunityVar.from(LargeCommunity.of(10, 20, 30)));
    // each atomic predicate for the large community that is set has the 1 BDD; all others have the
    // 0 BDD
    for (int i = 0; i < expectedCommAPs.length; i++) {
      if (setAPs.contains(i)) {
        expectedCommAPs[i] = tbdd.getFactory().one();
      } else {
        expectedCommAPs[i] = tbdd.getFactory().zero();
      }
    }

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetCommunities() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new SetCommunities(
                    new CommunityExprsSet(
                        ImmutableSet.of(
                            new StandardCommunityHighLowExprs(
                                new LiteralInt(30), new LiteralInt(40)),
                            new StandardCommunityHighLowExprs(
                                new LiteralInt(40), new LiteralInt(40))))))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);

    BDD[] expectedCommAPs = expected.getCommunityAtomicPredicates();
    Set<Integer> setAPs =
        tbdd.getCommunityAtomicPredicates()
            .get(CommunityVar.from(StandardCommunity.parse("30:40")));
    setAPs.addAll(
        tbdd.getCommunityAtomicPredicates()
            .get(CommunityVar.from(StandardCommunity.parse("40:40"))));
    // each atomic predicate for 30:40 and 40:40 has the 1 BDD; all others have the 0 BDD
    for (int i = 0; i < expectedCommAPs.length; i++) {
      if (setAPs.contains(i)) {
        expectedCommAPs[i] = tbdd.getFactory().one();
      } else {
        expectedCommAPs[i] = tbdd.getFactory().zero();
      }
    }

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchCommunities() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new MatchCommunities(
                        InputCommunities.instance(),
                        new HasCommunity(
                            new StandardCommunityHighMatch(
                                new IntComparison(IntComparator.EQ, new LiteralInt(30))))),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute anyRoute = new BDDRoute(tbdd.getFactory(), _configAPs);
    BDD[] aps = anyRoute.getCommunityAtomicPredicates();
    // get the atomic predicates that correspond to ^30:
    Set<Integer> ap30 =
        _configAPs
            .getStandardCommunityAtomicPredicates()
            .getRegexAtomicPredicates()
            .get(CommunityVar.from("^30:"));

    BDD expectedBDD =
        tbdd.getFactory().orAll(ap30.stream().map(i -> aps[i]).collect(Collectors.toList()));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(anyRoute, expectedBDD, true),
            new TransferReturn(anyRoute, expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testMatchCommunityInHalves() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new MatchCommunities(
                        InputCommunities.instance(),
                        new HasCommunity(
                            new CommunityMatchAll(
                                ImmutableList.of(
                                    new StandardCommunityHighMatch(
                                        new IntComparison(IntComparator.EQ, new LiteralInt(30))),
                                    new StandardCommunityLowMatch(
                                        new IntComparison(
                                            IntComparator.EQ, new LiteralInt(20))))))),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute anyRoute = new BDDRoute(tbdd.getFactory(), _configAPs);
    BDD[] aps = anyRoute.getCommunityAtomicPredicates();

    // only the APs that belong to both ^30: and :20$ should be allowed
    Set<Integer> ap30 =
        _configAPs
            .getStandardCommunityAtomicPredicates()
            .getRegexAtomicPredicates()
            .get(CommunityVar.from("^30:"));
    Set<Integer> ap20 =
        _configAPs
            .getStandardCommunityAtomicPredicates()
            .getRegexAtomicPredicates()
            .get(CommunityVar.from(":20$"));

    Set<Integer> intersection = new HashSet<>(ap30);
    intersection.retainAll(ap20);

    BDD expectedBDD =
        tbdd.getFactory()
            .orAll(intersection.stream().map(i -> aps[i]).collect(Collectors.toList()));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(anyRoute, expectedBDD, true),
            new TransferReturn(anyRoute, expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetThenMatchCommunities() {
    Community comm = StandardCommunity.parse("30:40");
    List<Statement> stmts =
        ImmutableList.of(
            new SetCommunities(
                CommunitySetUnion.of(
                    InputCommunities.instance(), new LiteralCommunitySet(CommunitySet.of(comm)))),
            new If(
                new MatchCommunities(
                    InputCommunities.instance(), new HasCommunity(new CommunityIs(comm))),
                ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.setStatements(stmts).build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    // the analysis will use the original route for matching
    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);
    BDD[] aps = expected.getCommunityAtomicPredicates();
    // get the atomic predicates that correspond to 30:40
    Set<Integer> ap3040 =
        _configAPs
            .getStandardCommunityAtomicPredicates()
            .getRegexAtomicPredicates()
            .get(CommunityVar.from(comm));

    // the original route must have the community 30:40
    BDD expectedBDD =
        tbdd.getFactory().orAll(ap3040.stream().map(i -> aps[i]).collect(Collectors.toList()));

    // each atomic predicate for 30:40 has the 1 BDD
    for (int i : ap3040) {
      aps[i] = tbdd.getFactory().one();
    }

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(expected, expectedBDD, true),
            new TransferReturn(expected, expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));

    // now do the analysis again but use the output attributes for matching
    setup(ConfigurationFormat.JUNIPER);
    policy = _policyBuilder.setStatements(stmts).build();
    paths = tbdd.computePaths(policy, true);

    // all input routes satisfy the if statement now, so there is only one path
    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetThenMatchOtherCommunity() {
    Community comm1 = StandardCommunity.parse("30:40");
    Community comm2 = StandardCommunity.parse("10:20");
    List<Statement> stmts =
        ImmutableList.of(
            new SetCommunities(
                CommunitySetUnion.of(
                    InputCommunities.instance(), new LiteralCommunitySet(CommunitySet.of(comm1)))),
            new If(
                new MatchCommunities(
                    InputCommunities.instance(), new HasCommunity(new CommunityIs(comm2))),
                ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.setStatements(stmts).build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    // the analysis will use the original route for matching
    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);
    BDD[] aps = expected.getCommunityAtomicPredicates();
    Set<Integer> ap1020 =
        _configAPs
            .getStandardCommunityAtomicPredicates()
            .getRegexAtomicPredicates()
            .get(CommunityVar.from(comm2));
    Set<Integer> ap3040 =
        _configAPs
            .getStandardCommunityAtomicPredicates()
            .getRegexAtomicPredicates()
            .get(CommunityVar.from(comm1));

    // the original route must have the community 10:20
    BDD expectedBDD =
        tbdd.getFactory().orAll(ap1020.stream().map(i -> aps[i]).collect(Collectors.toList()));

    // each atomic predicate for 30:40 has the 1 BDD
    for (int i : ap3040) {
      aps[i] = tbdd.getFactory().one();
    }

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(expected, expectedBDD, true),
            new TransferReturn(expected, expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));

    // now do the analysis again but use the output attributes for matching
    setup(ConfigurationFormat.JUNIPER);
    policy = _policyBuilder.setStatements(stmts).build();
    paths = tbdd.computePaths(policy, true);

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(expected, expectedBDD, true),
            new TransferReturn(expected, expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testDeleteThenMatchCommunity() {
    Community comm = StandardCommunity.parse("30:40");
    List<Statement> stmts =
        ImmutableList.of(
            new SetCommunities(
                new CommunitySetDifference(InputCommunities.instance(), new CommunityIs(comm))),
            new If(
                new MatchCommunities(
                    InputCommunities.instance(), new HasCommunity(new CommunityIs(comm))),
                ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.setStatements(stmts).build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    // the analysis will use the original route for matching
    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = new BDDRoute(tbdd.getFactory(), _configAPs);
    BDD[] aps = expected.getCommunityAtomicPredicates();
    Set<Integer> ap3040 =
        _configAPs
            .getStandardCommunityAtomicPredicates()
            .getRegexAtomicPredicates()
            .get(CommunityVar.from(comm));

    // the original route must have community 30:40
    BDD expectedBDD =
        tbdd.getFactory().orAll(ap3040.stream().map(i -> aps[i]).collect(Collectors.toList()));

    // each atomic predicate for 30:40 has the 0 BDD
    for (int i : ap3040) {
      aps[i] = tbdd.getFactory().zero();
    }

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(expected, expectedBDD, true),
            new TransferReturn(expected, expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));

    // now do the analysis again but use the output attributes for matching
    setup(ConfigurationFormat.JUNIPER);
    policy = _policyBuilder.setStatements(stmts).build();
    paths = tbdd.computePaths(policy, true);

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testCallStatement() {
    String calledPolicyName = "calledPolicy";

    RoutingPolicy calledPolicy =
        _nf.routingPolicyBuilder()
            .setName(calledPolicyName)
            .setOwner(_baseConfig)
            .addStatement(
                new If(
                    BooleanExprs.CALL_STATEMENT_CONTEXT,
                    ImmutableList.of(new SetLocalPreference(new LiteralLong(300L)))))
            .build();

    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new CallStatement(calledPolicyName))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();

    _baseConfig.setRoutingPolicies(
        ImmutableMap.of(calledPolicyName, calledPolicy, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute localPref300 = anyRoute(tbdd.getFactory());
    localPref300.setLocalPref(MutableBDDInteger.makeFromValue(tbdd.getFactory(), 32, 300));

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(localPref300, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testCallExpr() {
    String calledPolicyName = "calledPolicy";

    RoutingPolicy calledPolicy =
        _nf.routingPolicyBuilder()
            .setName(calledPolicyName)
            .setOwner(_baseConfig)
            .addStatement(
                new If(
                    BooleanExprs.CALL_EXPR_CONTEXT,
                    ImmutableList.of(
                        new SetLocalPreference(new LiteralLong(300L)),
                        new StaticStatement(Statements.ReturnTrue))))
            .build();

    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new CallExpr(calledPolicyName),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();

    _baseConfig.setRoutingPolicies(
        ImmutableMap.of(calledPolicyName, calledPolicy, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);

    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute localPref300 = anyRoute(tbdd.getFactory());
    localPref300.setLocalPref(MutableBDDInteger.makeFromValue(tbdd.getFactory(), 32, 300));

    List<TransferReturn> expectedPaths =
        ImmutableList.of(new TransferReturn(localPref300, tbdd.getFactory().one(), true));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testNestedCalls() {
    String calledPolicyName = "calledPolicy";

    RoutingPolicy calledPolicy =
        _nf.routingPolicyBuilder()
            .setName(calledPolicyName)
            .setOwner(_baseConfig)
            .addStatement(new SetLocalPreference(new LiteralLong(300L)))
            .build();

    String calledPolicyName2 = "calledPolicy2";

    RoutingPolicy calledPolicy2 =
        _nf.routingPolicyBuilder()
            .setName(calledPolicyName2)
            .setOwner(_baseConfig)
            .addStatement(
                new If(
                    matchPrefixSet(ImmutableList.of(PrefixRange.fromString("0.0.0.0/0:32-32"))),
                    ImmutableList.of(
                        new CallStatement(calledPolicyName),
                        new StaticStatement(Statements.ExitAccept))))
            .build();

    RoutingPolicy policy =
        _policyBuilder.addStatement(new CallStatement(calledPolicyName2)).build();

    _baseConfig.setRoutingPolicies(
        ImmutableMap.of(
            calledPolicyName2, calledPolicy2, calledPolicyName, calledPolicy, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute anyRoute = anyRoute(tbdd.getFactory());

    BDD expectedBDD = isRelevantForDestination(anyRoute, PrefixRange.fromString("0.0.0.0/0:32-32"));
    BDDRoute expectedOut = new BDDRoute(anyRoute);
    expectedOut.setLocalPref(MutableBDDInteger.makeFromValue(expectedOut.getFactory(), 32, 300));

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(expectedOut, expectedBDD, true),
            new TransferReturn(anyRoute, expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testCallStatementEarlyExit() {
    String calledPolicyName = "calledPolicy";

    RoutingPolicy calledPolicy =
        _nf.routingPolicyBuilder()
            .setName(calledPolicyName)
            .setOwner(_baseConfig)
            .addStatement(new StaticStatement(Statements.ExitReject))
            .build();

    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new CallStatement(calledPolicyName))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();

    _baseConfig.setRoutingPolicies(
        ImmutableMap.of(calledPolicyName, calledPolicy, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    List<TransferReturn> expectedPaths =
        ImmutableList.of(
            new TransferReturn(anyRoute(tbdd.getFactory()), tbdd.getFactory().one(), false));
    assertEquals(expectedPaths, paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testTraceableStatement() {
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new TraceableStatement(
                    TraceElement.of("text"),
                    ImmutableList.of(
                        new SetTag(new LiteralLong(42)),
                        new SetLocalPreference(new LiteralLong(44)),
                        new StaticStatement(Statements.ExitAccept))))
            .build();

    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    // the tag is now 42 and local pref is 44
    BDDRoute expected = anyRoute(tbdd.getFactory());
    MutableBDDInteger tag = expected.getTag();
    expected.setTag(MutableBDDInteger.makeFromValue(tag.getFactory(), 32, 42));
    MutableBDDInteger localPref = expected.getLocalPref();
    expected.setLocalPref(MutableBDDInteger.makeFromValue(localPref.getFactory(), 32, 44));

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testUnsupportedExpression() {
    _policyBuilder.addStatement(
        new If(
            new MatchMetric(IntComparator.EQ, new VarLong("var")),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    expected.setUnsupported(true);

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), false)));
  }

  @Test
  void testUnsupportedMatchCommunities() {
    _policyBuilder.addStatement(
        new If(
            new MatchCommunities(
                // currently we only support matching on InputCommunities
                new LiteralCommunitySet(CommunitySet.empty()),
                new HasCommunity(AllStandardCommunities.instance())),
            ImmutableList.of(new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    expected.setUnsupported(true);

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), false)));
  }

  @Test
  void testUnsupportedStatement() {
    _policyBuilder
        .addStatement(new ExcludeAsPath(new LiteralAsList(ImmutableList.of())))
        .addStatement(new StaticStatement(Statements.ExitAccept));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    expected.setUnsupported(true);

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
  }

  @Test
  void testPrependLiteralAsPath() {
    _policyBuilder
        .addStatement(new PrependAsPath(new LiteralAsPath(AsPath.ofSingletonAsSets(42L, 43L))))
        .addStatement(new StaticStatement(Statements.ExitAccept));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    expected.setPrependedASes(ImmutableList.of(42L, 43L));

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testPrependLiteralAsPathWithAsSet() {
    _policyBuilder
        .addStatement(new PrependAsPath(new LiteralAsPath(AsPath.of(AsSet.of(42L, 43L)))))
        .addStatement(new StaticStatement(Statements.ExitAccept));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    expected.setUnsupported(true);

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
  }

  @Test
  void testPrependAsPath() {
    _policyBuilder
        .addStatement(new PrependAsPath(new LiteralAsList(ImmutableList.of(new ExplicitAs(42L)))))
        .addStatement(new StaticStatement(Statements.ExitAccept));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    expected.setPrependedASes(ImmutableList.of(42L));

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));

    // now do the analysis again for a platform that reads from output attributes;
    // it should still work since we aren't later matching on the updated as-path
    setup(ConfigurationFormat.JUNIPER);
    paths = tbdd.computePaths(policy, true);

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testPrependAsPaths() {
    _policyBuilder
        .addStatement(new PrependAsPath(new LiteralAsList(ImmutableList.of(new ExplicitAs(42L)))))
        .addStatement(
            new PrependAsPath(
                new LiteralAsList(ImmutableList.of(new ExplicitAs(44L), new ExplicitAs(4L)))))
        .addStatement(new StaticStatement(Statements.ExitAccept));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    // the first
    expected.setPrependedASes(ImmutableList.of(44L, 4L, 42L));

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testFirstMatchChain() {
    String policy1Name = "policy1";
    RoutingPolicy policy1 =
        _nf.routingPolicyBuilder()
            .setName(policy1Name)
            .setOwner(_baseConfig)
            .addStatement(
                new If(
                    new MatchMetric(IntComparator.EQ, new LiteralLong(42)),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .addStatement(new StaticStatement(Statements.FallThrough))
            .build();

    String policy2Name = "policy2";
    RoutingPolicy policy2 =
        _nf.routingPolicyBuilder()
            .setName(policy2Name)
            .setOwner(_baseConfig)
            .addStatement(
                new If(
                    new MatchProtocol(RoutingProtocol.BGP),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .addStatement(new StaticStatement(Statements.ExitReject))
            .build();

    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new FirstMatchChain(
                        ImmutableList.of(new CallExpr(policy1Name), new CallExpr(policy2Name))),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();

    _baseConfig.setRoutingPolicies(
        ImmutableMap.of(policy1Name, policy1, policy2Name, policy2, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    BDD if1 = any.getMed().value(42);

    BDD if2 = any.getProtocolHistory().value(RoutingProtocol.BGP);

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, if1, true),
            new TransferReturn(any, if1.not().and(if2), true),
            new TransferReturn(any, if1.not().and(if2.not()), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testFirstMatchChainReturnFalse() {
    String policy1Name = "policy1";
    RoutingPolicy policy1 =
        _nf.routingPolicyBuilder()
            .setName(policy1Name)
            .setOwner(_baseConfig)
            .addStatement(
                new If(
                    new MatchMetric(IntComparator.EQ, new LiteralLong(42)),
                    ImmutableList.of(new StaticStatement(Statements.ReturnFalse))))
            .addStatement(new StaticStatement(Statements.FallThrough))
            .build();

    String policy2Name = "policy2";
    RoutingPolicy policy2 =
        _nf.routingPolicyBuilder()
            .setName(policy2Name)
            .setOwner(_baseConfig)
            .addStatement(
                new If(
                    new MatchProtocol(RoutingProtocol.BGP),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .addStatement(new StaticStatement(Statements.ExitReject))
            .build();

    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new FirstMatchChain(
                        ImmutableList.of(new CallExpr(policy1Name), new CallExpr(policy2Name))),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();

    _baseConfig.setRoutingPolicies(
        ImmutableMap.of(policy1Name, policy1, policy2Name, policy2, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    BDD if1 = any.getMed().value(42);

    BDD if2 = any.getProtocolHistory().value(RoutingProtocol.BGP);

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(any, if1, false),
            new TransferReturn(any, if1.not().and(if2), true),
            new TransferReturn(any, if1.not().and(if2.not()), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testSetDefaultPolicy() {
    String policy1Name = "policy1";
    RoutingPolicy policy1 =
        _nf.routingPolicyBuilder()
            .setName(policy1Name)
            .setOwner(_baseConfig)
            .addStatement(new StaticStatement(Statements.FallThrough))
            .build();

    String defaultName = "default";
    RoutingPolicy defaultPolicy =
        _nf.routingPolicyBuilder()
            .setName(defaultName)
            .setOwner(_baseConfig)
            .addStatement(new StaticStatement(Statements.ExitReject))
            .build();

    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new SetDefaultPolicy(defaultName))
            .addStatement(
                new If(
                    new FirstMatchChain(ImmutableList.of(new CallExpr(policy1Name))),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();

    _baseConfig.setRoutingPolicies(
        ImmutableMap.of(policy1Name, policy1, defaultName, defaultPolicy, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    assertEquals(paths, ImmutableList.of(new TransferReturn(any, any.getFactory().one(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testNoDefaultPolicy() {
    String policy1Name = "policy1";
    RoutingPolicy policy1 =
        _nf.routingPolicyBuilder()
            .setName(policy1Name)
            .setOwner(_baseConfig)
            .addStatement(new StaticStatement(Statements.FallThrough))
            .build();

    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new FirstMatchChain(ImmutableList.of(new CallExpr(policy1Name))),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();

    _baseConfig.setRoutingPolicies(ImmutableMap.of(policy1Name, policy1, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    // like concrete evaluation, symbolic analysis throws
    TransferBDD tbdd = new TransferBDD(_configAPs);
    BatfishException e =
        assertThrows(BatfishException.class, () -> tbdd.computePaths(policy, true));
    assertThat(e.getMessage(), containsString("no default policy is set"));
    assertThat(e.getMessage(), containsString(POLICY_NAME));
  }

  /** A Junos-style policy body end: fall through in a call-expression context, else return. */
  private static Statement junosEndOfPolicy() {
    return new If(
        BooleanExprs.CALL_EXPR_CONTEXT,
        ImmutableList.of(),
        ImmutableList.of(new StaticStatement(Statements.Return)));
  }

  /** A Junos-style terminal action: return in a call-expression context, else exit. */
  private static Statement junosTerminal(boolean accept) {
    return new If(
        BooleanExprs.CALL_EXPR_CONTEXT,
        ImmutableList.of(
            new StaticStatement(accept ? Statements.ReturnTrue : Statements.ReturnFalse)),
        ImmutableList.of(
            new StaticStatement(accept ? Statements.ExitAccept : Statements.ExitReject)));
  }

  /** The end of an IOS-XR policy body, as in {@code CiscoXrConfiguration#toRoutingPolicy}. */
  private static Statement xrEndOfPolicy() {
    return new If(
        BooleanExprs.CALL_EXPR_CONTEXT,
        ImmutableList.of(new StaticStatement(Statements.ReturnLocalDefaultAction)),
        ImmutableList.of(
            new If(
                BooleanExprs.CALL_STATEMENT_CONTEXT,
                ImmutableList.of(new StaticStatement(Statements.Return)),
                ImmutableList.of(new StaticStatement(Statements.DefaultAction)))));
  }

  /**
   * An IOS-XR `set` statement, as in {@code RoutePolicySetStatement#applyTo}: the attribute change,
   * then a check of how the policy was called. When the policy is called as a condition (`if apply
   * P`), `set` makes the local default action accept; otherwise, including under `apply P`, it
   * makes the default action accept.
   */
  private static List<Statement> xrSet(Statement setStatement) {
    return ImmutableList.of(
        setStatement,
        new If(
            BooleanExprs.CALL_EXPR_CONTEXT,
            ImmutableList.of(new StaticStatement(Statements.SetLocalDefaultActionAccept)),
            ImmutableList.of(new StaticStatement(Statements.SetDefaultActionAccept))));
  }

  private static final String ACCEPT_ALL = "acceptAll";
  private static final String REJECT_ALL = "rejectAll";

  /**
   * Defines Junos-style policies {@link #ACCEPT_ALL} and {@link #REJECT_ALL}, a policy {@code
   * subName} with the given statements followed by a Junos end of policy, and {@code policy}.
   */
  private void defineDefaultActionPolicies(
      String subName, List<Statement> subStatements, RoutingPolicy policy) {
    _baseConfig.setRoutingPolicies(
        ImmutableMap.of(
            ACCEPT_ALL,
            junosPolicy(ACCEPT_ALL, junosTerminal(true)),
            REJECT_ALL,
            junosPolicy(REJECT_ALL, junosTerminal(false)),
            subName,
            _nf.routingPolicyBuilder()
                .setName(subName)
                .setOwner(_baseConfig)
                .setStatements(
                    ImmutableList.<Statement>builder()
                        .addAll(subStatements)
                        .add(junosEndOfPolicy())
                        .build())
                .build(),
            POLICY_NAME,
            policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);
  }

  @Test
  void testFromPolicyUsesDefaultPolicySetBySubroutine() {
    // Junos `from policy SUB` where SUB's only action is `default-action reject`: SUB falls
    // through, and the default policy it set decides its value.
    setup(ConfigurationFormat.JUNIPER);
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new SetDefaultPolicy(ACCEPT_ALL))
            .addStatement(
                new If(
                    new FirstMatchChain(ImmutableList.of(new CallExpr("sub"))),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept)),
                    ImmutableList.of(new StaticStatement(Statements.ExitReject))))
            .build();
    defineDefaultActionPolicies("sub", ImmutableList.of(new SetDefaultPolicy(REJECT_ALL)), policy);
    assertSingleResult(policy, false);
  }

  @Test
  void testDefaultPolicySetInGuardPersists() {
    // A default policy set by a policy called in an If guard persists after the If.
    setup(ConfigurationFormat.JUNIPER);
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new SetDefaultPolicy(ACCEPT_ALL))
            .addStatement(new If(new CallExpr("sub"), ImmutableList.of()))
            .addStatement(
                new If(
                    new FirstMatchChain(ImmutableList.of()),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept)),
                    ImmutableList.of(new StaticStatement(Statements.ExitReject))))
            .build();
    defineDefaultActionPolicies("sub", ImmutableList.of(new SetDefaultPolicy(REJECT_ALL)), policy);
    assertSingleResult(policy, false);
  }

  @Test
  void testDefaultActionSetInGuardPersists() {
    // A default action set by a policy called in an If guard persists after the If.
    setup(ConfigurationFormat.JUNIPER);
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new If(new CallExpr("sub"), ImmutableList.of()))
            .addStatement(new StaticStatement(Statements.DefaultAction))
            .build();
    defineDefaultActionPolicies(
        "sub", ImmutableList.of(new StaticStatement(Statements.SetDefaultActionAccept)), policy);
    assertSingleResult(policy, true);
  }

  @Test
  void testCallStatementKeepsCalleeDefaultAction() {
    // IOS-XR: the parent's only statement is `apply CHILD`, and CHILD only does `set med 5`.
    // `apply` is a CallStatement, so CHILD's `set` makes the default action accept, and the
    // parent's end of policy then accepts the route.
    setup(ConfigurationFormat.CISCO_IOS_XR);
    String childName = "child";
    RoutingPolicy child =
        _nf.routingPolicyBuilder()
            .setName(childName)
            .setOwner(_baseConfig)
            .setStatements(
                ImmutableList.<Statement>builder()
                    .addAll(xrSet(new SetMetric(new LiteralLong(5))))
                    .add(xrEndOfPolicy())
                    .build())
            .build();
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new CallStatement(childName))
            .addStatement(xrEndOfPolicy())
            .build();
    _baseConfig.setRoutingPolicies(ImmutableMap.of(childName, child, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = new BDDRoute(anyRoute(tbdd.getFactory()));
    expected.setMed(MutableBDDInteger.makeFromValue(tbdd.getFactory(), 32, 5));
    assertEquals(
        ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)), paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testCallExprFallThroughTakesDefaultAction() {
    // The policy Junos generates for a forwarding-table export policy: the export policy is
    // called with the default action set to accept, so a route that no term decides is accepted.
    setup(ConfigurationFormat.JUNIPER);
    String exportName = "export";
    RoutingPolicy export =
        _nf.routingPolicyBuilder()
            .setName(exportName)
            .setOwner(_baseConfig)
            .addStatement(junosEndOfPolicy())
            .build();
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new StaticStatement(Statements.SetDefaultActionAccept))
            .addStatement(
                new If(
                    new CallExpr(exportName),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept)),
                    ImmutableList.of(new StaticStatement(Statements.ExitReject))))
            .build();
    _baseConfig.setRoutingPolicies(ImmutableMap.of(exportName, export, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    assertEquals(ImmutableList.of(new TransferReturn(any, tbdd.getFactory().one(), true)), paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testPolicyFallThroughTakesDefaultAction() {
    // A policy that reaches its end without exiting or returning takes the default action.
    RoutingPolicy policy =
        _policyBuilder.addStatement(new StaticStatement(Statements.SetDefaultActionAccept)).build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    assertEquals(ImmutableList.of(new TransferReturn(any, tbdd.getFactory().one(), true)), paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testFromPolicyFallThroughUsesDefaultPolicy() {
    // Junos `from policy SUB` where SUB has no terminal action, under the BGP export default
    // policy: SUB is true for BGP routes and false otherwise.
    setup(ConfigurationFormat.JUNIPER);

    String subName = "sub";
    RoutingPolicy sub =
        _nf.routingPolicyBuilder()
            .setName(subName)
            .setOwner(_baseConfig)
            .addStatement(junosEndOfPolicy())
            .build();

    String defaultName = "default";
    RoutingPolicy defaultPolicy =
        _nf.routingPolicyBuilder()
            .setName(defaultName)
            .setOwner(_baseConfig)
            .addStatement(
                new If(
                    new MatchProtocol(RoutingProtocol.BGP, RoutingProtocol.IBGP),
                    ImmutableList.of(junosTerminal(true)),
                    ImmutableList.of(junosTerminal(false))))
            .build();

    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new SetDefaultPolicy(defaultName))
            .addStatement(
                new If(
                    new FirstMatchChain(ImmutableList.of(new CallExpr(subName))),
                    ImmutableList.of(
                        new SetTag(new LiteralLong(1)), new StaticStatement(Statements.ExitAccept)),
                    ImmutableList.of(
                        new SetTag(new LiteralLong(2)),
                        new StaticStatement(Statements.ExitAccept))))
            .build();

    _baseConfig.setRoutingPolicies(
        ImmutableMap.of(subName, sub, defaultName, defaultPolicy, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    BDDDomain<RoutingProtocol> protocol = any.getProtocolHistory();
    BDD isBgp = protocol.value(RoutingProtocol.BGP).or(protocol.value(RoutingProtocol.IBGP));
    BDDRoute tag1 = new BDDRoute(any);
    tag1.setTag(MutableBDDInteger.makeFromValue(tbdd.getFactory(), 32, 1));
    BDDRoute tag2 = new BDDRoute(any);
    tag2.setTag(MutableBDDInteger.makeFromValue(tbdd.getFactory(), 32, 2));

    assertEquals(
        ImmutableList.of(
            new TransferReturn(tag1, isBgp, true), new TransferReturn(tag2, isBgp.not(), true)),
        paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testConjunctionChainContinuesAfterTrue() {
    // A subroutine that returns true does not end the chain; the next subroutine is evaluated.
    setup(ConfigurationFormat.JUNIPER);

    String sub1Name = "sub1";
    RoutingPolicy sub1 =
        _nf.routingPolicyBuilder()
            .setName(sub1Name)
            .setOwner(_baseConfig)
            .addStatement(junosTerminal(true))
            .build();

    String sub2Name = "sub2";
    RoutingPolicy sub2 =
        _nf.routingPolicyBuilder()
            .setName(sub2Name)
            .setOwner(_baseConfig)
            .addStatement(junosTerminal(false))
            .build();

    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new ConjunctionChain(
                        ImmutableList.of(new CallExpr(sub1Name), new CallExpr(sub2Name))),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept)),
                    ImmutableList.of(new StaticStatement(Statements.ExitReject))))
            .build();

    _baseConfig.setRoutingPolicies(
        ImmutableMap.of(sub1Name, sub1, sub2Name, sub2, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    assertEquals(ImmutableList.of(new TransferReturn(any, tbdd.getFactory().one(), false)), paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testConjunctionChainContinuesAfterFallThrough() {
    // A subroutine that falls through does not end the chain; the next subroutine is evaluated.
    setup(ConfigurationFormat.JUNIPER);
    RoutingPolicy policy =
        chainPolicy(new ConjunctionChain(ImmutableList.of(call(SUB_NONE), call(SUB_TRUE))));
    assertSingleResult(policy, true);
  }

  @Test
  void testConjunctionChainReturnsLastFallThrough() {
    // When the last subroutine falls through, so does the chain, and the default policy decides.
    setup(ConfigurationFormat.JUNIPER);
    RoutingPolicy policy =
        chainPolicy(
            new FirstMatchChain(
                ImmutableList.of(
                    new ConjunctionChain(ImmutableList.of(call(SUB_TRUE), call(SUB_NONE))))));
    assertSingleResult(policy, false);
  }

  @Test
  void testDisjunctionChainStopsAtFallThrough() {
    // A subroutine that falls through ends the chain, and the default policy decides.
    setup(ConfigurationFormat.JUNIPER);
    RoutingPolicy policy =
        chainPolicy(
            new FirstMatchChain(
                ImmutableList.of(
                    new DisjunctionChain(ImmutableList.of(call(SUB_NONE), call(SUB_TRUE))))));
    assertSingleResult(policy, false);
  }

  @Test
  void testDisjunctionChainContinuesAfterFalse() {
    setup(ConfigurationFormat.JUNIPER);
    RoutingPolicy policy =
        chainPolicy(new DisjunctionChain(ImmutableList.of(call(SUB_FALSE), call(SUB_TRUE))));
    assertSingleResult(policy, true);
  }

  @Test
  void testDisjunctionChainStopsAtTrue() {
    setup(ConfigurationFormat.JUNIPER);
    RoutingPolicy policy =
        chainPolicy(new DisjunctionChain(ImmutableList.of(call(SUB_TRUE), call(SUB_FALSE))));
    assertSingleResult(policy, true);
  }

  private static final String SUB_TRUE = "subTrue";
  private static final String SUB_FALSE = "subFalse";
  private static final String SUB_NONE = "subNone";
  private static final String DEFAULT_REJECT = "defaultReject";

  private static CallExpr call(String name) {
    return new CallExpr(name);
  }

  /**
   * Returns a policy that sets a default policy that rejects, then accepts if {@code guard} is true
   * and rejects otherwise. Defines Junos-style subroutines that accept, reject, and fall through.
   */
  private RoutingPolicy chainPolicy(BooleanExpr guard) {
    ImmutableMap.Builder<String, RoutingPolicy> policies = ImmutableMap.builder();
    policies.put(SUB_TRUE, junosPolicy(SUB_TRUE, junosTerminal(true)));
    policies.put(SUB_FALSE, junosPolicy(SUB_FALSE, junosTerminal(false)));
    policies.put(SUB_NONE, junosPolicy(SUB_NONE, junosEndOfPolicy()));
    policies.put(DEFAULT_REJECT, junosPolicy(DEFAULT_REJECT, junosTerminal(false)));
    RoutingPolicy policy =
        _policyBuilder
            .addStatement(new SetDefaultPolicy(DEFAULT_REJECT))
            .addStatement(
                new If(
                    guard,
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept)),
                    ImmutableList.of(new StaticStatement(Statements.ExitReject))))
            .build();
    policies.put(POLICY_NAME, policy);
    _baseConfig.setRoutingPolicies(policies.build());
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);
    return policy;
  }

  private RoutingPolicy junosPolicy(String name, Statement statement) {
    return _nf.routingPolicyBuilder()
        .setName(name)
        .setOwner(_baseConfig)
        .addStatement(statement)
        .build();
  }

  /**
   * Asserts that symbolic analysis finds one path, with the given action, that matches concrete.
   */
  private void assertSingleResult(RoutingPolicy policy, boolean accepted) {
    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);
    BDDRoute any = anyRoute(tbdd.getFactory());
    assertEquals(
        ImmutableList.of(new TransferReturn(any, tbdd.getFactory().one(), accepted)), paths);
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testFirstMatchChainStateful() {

    // test proper stateful behavior for Juniper chains
    setup(ConfigurationFormat.JUNIPER);

    String policy1Name = "policy1";
    RoutingPolicy policy1 =
        _nf.routingPolicyBuilder()
            .setName(policy1Name)
            .setOwner(_baseConfig)
            .addStatement(new SetTag(new LiteralLong(42)))
            .addStatement(new StaticStatement(Statements.FallThrough))
            .build();

    String policy2Name = "policy2";
    RoutingPolicy policy2 =
        _nf.routingPolicyBuilder()
            .setName(policy2Name)
            .setOwner(_baseConfig)
            .addStatement(
                new If(
                    new MatchTag(IntComparator.EQ, new LiteralLong(42)),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .addStatement(new StaticStatement(Statements.ExitReject))
            .build();

    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new FirstMatchChain(
                        ImmutableList.of(new CallExpr(policy1Name), new CallExpr(policy2Name))),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();

    _baseConfig.setRoutingPolicies(
        ImmutableMap.of(policy1Name, policy1, policy2Name, policy2, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    BDDRoute expected = new BDDRoute(any);
    MutableBDDInteger tag = expected.getTag();
    expected.setTag(MutableBDDInteger.makeFromValue(tag.getFactory(), 32, 42));

    // the tag set in policy1 is matched upon in policy2
    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testFirstMatchChainOverwrite() {

    // test proper stateful behavior for Juniper chains
    setup(ConfigurationFormat.JUNIPER);

    String policy1Name = "policy1";
    RoutingPolicy policy1 =
        _nf.routingPolicyBuilder()
            .setName(policy1Name)
            .setOwner(_baseConfig)
            .addStatement(new SetTag(new LiteralLong(42)))
            .addStatement(new StaticStatement(Statements.FallThrough))
            .build();

    String policy2Name = "policy2";
    RoutingPolicy policy2 =
        _nf.routingPolicyBuilder()
            .setName(policy2Name)
            .setOwner(_baseConfig)
            .addStatement(new SetTag(new LiteralLong(10)))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();

    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new FirstMatchChain(
                        ImmutableList.of(new CallExpr(policy1Name), new CallExpr(policy2Name))),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();

    _baseConfig.setRoutingPolicies(
        ImmutableMap.of(policy1Name, policy1, policy2Name, policy2, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    BDDRoute expected = new BDDRoute(any);
    MutableBDDInteger tag = expected.getTag();
    expected.setTag(MutableBDDInteger.makeFromValue(tag.getFactory(), 32, 10));

    // the tag set in policy1 is overwritten in policy2
    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testFirstMatchChainImplicitFallThrough() {

    // test proper stateful behavior for Juniper chains
    setup(ConfigurationFormat.JUNIPER);

    String policy1Name = "policy1";
    RoutingPolicy policy1 =
        _nf.routingPolicyBuilder()
            .setName(policy1Name)
            .setOwner(_baseConfig)
            .addStatement(new SetTag(new LiteralLong(42)))
            .build();

    String policy2Name = "policy2";
    RoutingPolicy policy2 =
        _nf.routingPolicyBuilder()
            .setName(policy2Name)
            .setOwner(_baseConfig)
            .addStatement(new SetMetric(new LiteralLong(42)))
            .addStatement(new StaticStatement(Statements.ExitAccept))
            .build();

    RoutingPolicy policy =
        _policyBuilder
            .addStatement(
                new If(
                    new FirstMatchChain(
                        ImmutableList.of(new CallExpr(policy1Name), new CallExpr(policy2Name))),
                    ImmutableList.of(new StaticStatement(Statements.ExitAccept))))
            .build();

    _baseConfig.setRoutingPolicies(
        ImmutableMap.of(policy1Name, policy1, policy2Name, policy2, POLICY_NAME, policy));
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    BDDRoute expected = new BDDRoute(any);
    MutableBDDInteger tag = expected.getTag();
    expected.setTag(MutableBDDInteger.makeFromValue(tag.getFactory(), 32, 42));
    MutableBDDInteger med = expected.getMed();
    expected.setMed(MutableBDDInteger.makeFromValue(med.getFactory(), 32, 42));

    // the updates from both policies take effect
    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testPartialUnsupportedStatement() {
    _policyBuilder
        .addStatement(
            new If(
                matchPrefixSet(ImmutableList.of(PrefixRange.fromString("1.0.0.0/8:16-24"))),
                // the SelfNextHop construct is not supported
                ImmutableList.of(
                    new SetNextHop(UnchangedNextHop.getInstance()),
                    new StaticStatement(Statements.ExitAccept))))
        .addStatement(new StaticStatement(Statements.ExitAccept));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());

    BDD expectedBDD = isRelevantForDestination(any, PrefixRange.fromString("1.0.0.0/8:16-24"));

    BDDRoute expectedOut = new BDDRoute(any);
    expectedOut.setNextHopSet(true);
    expectedOut.setUnsupported(true);

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(expectedOut, expectedBDD, true),
            new TransferReturn(any, expectedBDD.not(), true)));
  }

  @Test
  void testUnsupportedStaticStatement() {
    _policyBuilder
        .addStatement(Statements.RemovePrivateAs.toStaticStatement())
        .addStatement(new StaticStatement(Statements.ExitAccept));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    expected.setUnsupported(true);

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), true)));
  }

  @Test
  void testMatchStaticRoute() {
    List<Statement> stmts =
        ImmutableList.of(
            new If(
                new MatchProtocol(RoutingProtocol.STATIC),
                ImmutableList.of(
                    new SetLocalPreference(new LiteralLong(300)),
                    new StaticStatement(Statements.ExitAccept))));
    RoutingPolicy policy = _policyBuilder.setStatements(stmts).build();

    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute any = anyRoute(tbdd.getFactory());
    BDDRoute expected = new BDDRoute(any);

    MutableBDDInteger lp = expected.getLocalPref();
    expected.setLocalPref(MutableBDDInteger.makeFromValue(lp.getFactory(), 32, 300));

    BDDDomain<RoutingProtocol> protocol = any.getProtocolHistory();
    BDD expectedBDD = protocol.value(RoutingProtocol.STATIC);

    assertEquals(
        paths,
        ImmutableList.of(
            new TransferReturn(expected, expectedBDD, true),
            new TransferReturn(any, expectedBDD.not(), false)));
    assertTrue(validatePaths(policy, paths, tbdd.getFactory()));
  }

  @Test
  void testUnsupportedStatementDeny() {
    _policyBuilder
        .addStatement(new SetTag(new VarLong("var")))
        .addStatement(new StaticStatement(Statements.ExitReject));
    RoutingPolicy policy = _policyBuilder.build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);

    TransferBDD tbdd = new TransferBDD(_configAPs);
    List<TransferReturn> paths = tbdd.computePaths(policy, true);

    BDDRoute expected = anyRoute(tbdd.getFactory());
    expected.setUnsupported(true);

    assertEquals(
        paths, ImmutableList.of(new TransferReturn(expected, tbdd.getFactory().one(), false)));
  }

  @Test
  void testIsRelevantFor() {
    BDDRoute bddRoute = anyRoute(JFactory.init(100, 100));
    IpSpaceToBDD ipSpaceToBDD = new IpSpaceToBDD(bddRoute.getPrefix());

    PrefixRange range = PrefixRange.fromString("1.0.0.0/8:16-24");
    BDD rangeBdd = isRelevantForDestination(bddRoute, range);
    BDD notRangeBdd = rangeBdd.not();

    BDD matchingPrefix = ipSpaceToBDD.toBDD(Ip.parse("1.1.1.1"));
    BDD nonMatchingPrefix = ipSpaceToBDD.toBDD(Ip.parse("2.2.2.2"));
    BDD len24 = bddRoute.getPrefixLength().value(24);
    BDD len8 = bddRoute.getPrefixLength().value(8);
    BDD len32 = bddRoute.getPrefixLength().value(32);

    assertTrue(matchingPrefix.and(len24).imp(rangeBdd).isOne());
    assertTrue(matchingPrefix.and(len32).imp(notRangeBdd).isOne()); // prefix too long
    assertTrue(matchingPrefix.and(len8).imp(notRangeBdd).isOne()); // prefix too short
    assertTrue(nonMatchingPrefix.and(len24).imp(notRangeBdd).isOne()); // prefix doesn't match
  }

  @Test
  void testIsRelevantFor_range32() {
    BDDRoute bddRoute = anyRoute(JFactory.init(100, 100));

    PrefixRange range = new PrefixRange(Prefix.parse("0.0.0.0/0"), SubRange.singleton(32));
    BDD rangeBdd = isRelevantForDestination(bddRoute, range);
    BDD len0 = bddRoute.getPrefixLength().value(0);
    BDD len32 = bddRoute.getPrefixLength().value(32);

    assertTrue(len0.imp(rangeBdd.not()).isOne());
    assertTrue(len32.imp(rangeBdd).isOne());
  }

  @Test
  void testUseOutputAttributes() {
    // useOutputAttributes is false for CISCO_IOS
    setup(ConfigurationFormat.CISCO_IOS);
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);
    assertFalse(Context.forPolicy(_policyBuilder.build()).useOutputAttributes());

    // useOutputAttributes is true for JUNIPER
    setup(ConfigurationFormat.JUNIPER);
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);
    assertTrue(Context.forPolicy(_policyBuilder.build()).useOutputAttributes());
  }

  @Test
  void testDistinctBDDFactories() {
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);
    TransferBDD tbdd1 = new TransferBDD(_configAPs);
    TransferBDD tbdd2 = new TransferBDD(_configAPs);
    assertNotSame(tbdd1.getFactory(), tbdd2.getFactory());
  }

  /**
   * Tests that a simple exponential paths with identical output is correctly collapsed or not when
   * retainAllPaths is false or true.
   */
  @Test
  void testDontRetainAllPaths() {
    int numIfs = 10;
    // Make a list of N different If statements, each of which has a different guard but the
    // same Set.
    List<Statement> manyMatchesSameResult = new ArrayList<>();
    for (int i = 0; i < numIfs; ++i) {
      manyMatchesSameResult.add(
          new If(
              new MatchCommunities(
                  new InputCommunities(),
                  new HasCommunity(new CommunityIs(StandardCommunity.of(i)))),
              ImmutableList.of(new SetMetric(new LiteralLong(5)))));
    }
    _policyBuilder.setStatements(manyMatchesSameResult).build();
    _configAPs = forDevice(_batfish, _batfish.getSnapshot(), HOSTNAME);
    assertThat(
        _configAPs.getStandardCommunityAtomicPredicates().getNumAtomicPredicates(),
        equalTo(numIfs + 1));

    TransferBDD tbdd = new TransferBDD(_configAPs);
    Context context = Context.create("policy", "config", false, _baseConfig);

    BDDRoute routeParam = new BDDRoute(tbdd.getOriginalRoute());
    TransferBDDState initial =
        new TransferBDDState(new TransferParam(false), new TransferResult(routeParam));
    assertThat(
        tbdd.computePaths(initial, manyMatchesSameResult, context, true), hasSize(1 << numIfs));

    routeParam = new BDDRoute(tbdd.getOriginalRoute());
    initial = new TransferBDDState(new TransferParam(false), new TransferResult(routeParam));
    assertThat(tbdd.computePaths(initial, manyMatchesSameResult, context, false), hasSize(2));
  }
}
