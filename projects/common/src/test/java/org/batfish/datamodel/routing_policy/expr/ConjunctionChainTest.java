package org.batfish.datamodel.routing_policy.expr;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSortedMap;
import com.google.common.testing.EqualsTester;
import java.util.NavigableMap;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.util.BatfishObjectMapper;
import org.batfish.datamodel.AbstractRoute;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.Configuration.Builder;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.NetworkFactory;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.PrefixRange;
import org.batfish.datamodel.PrefixSpace;
import org.batfish.datamodel.StaticRoute;
import org.batfish.datamodel.Vrf;
import org.batfish.datamodel.routing_policy.Environment;
import org.batfish.datamodel.routing_policy.Result;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.datamodel.routing_policy.statement.If;
import org.batfish.datamodel.routing_policy.statement.SetMetric;
import org.batfish.datamodel.routing_policy.statement.Statements;
import org.junit.jupiter.api.Test;

/** Tests of {@link ConjunctionChain} */
class ConjunctionChainTest {

  static final Prefix NETWORK_1 = Prefix.parse("1.1.1.0/24");
  static final Prefix NETWORK_2 = Prefix.parse("2.2.2.0/24");
  static final Prefix NETWORK_3 = Prefix.parse("3.3.3.0/24");

  static final RoutingPolicy P1 =
      RoutingPolicy.builder()
          .setName("p1")
          .setStatements(
              ImmutableList.of(
                  new If(
                      new MatchTag(IntComparator.EQ, new LiteralLong(1)),
                      ImmutableList.of(Statements.ReturnTrue.toStaticStatement())),
                  new If(
                      new MatchTag(IntComparator.EQ, new LiteralLong(2)),
                      ImmutableList.of(Statements.ReturnFalse.toStaticStatement()))))
          .build();
  static final RoutingPolicy P2 =
      RoutingPolicy.builder()
          .setName("p2")
          .setStatements(
              ImmutableList.of(
                  new If(
                      new MatchPrefixSet(
                          DestinationNetwork.instance(),
                          new ExplicitPrefixSet(
                              new PrefixSpace(PrefixRange.fromPrefix(NETWORK_1)))),
                      ImmutableList.of(Statements.ReturnTrue.toStaticStatement())),
                  new If(
                      new MatchPrefixSet(
                          DestinationNetwork.instance(),
                          new ExplicitPrefixSet(
                              new PrefixSpace(PrefixRange.fromPrefix(NETWORK_2)))),
                      ImmutableList.of(Statements.ReturnFalse.toStaticStatement()))))
          .build();
  static final RoutingPolicy DEFAULT_POLICY =
      RoutingPolicy.builder()
          .setName("default-policy")
          .setStatements(
              ImmutableList.of(
                  new If(
                      BooleanExprs.TRUE, ImmutableList.of(new SetMetric(new LiteralLong(500L))))))
          .build();

  private static Environment buildEnvironment(
      NavigableMap<String, RoutingPolicy> policies, String defaultPolicy, AbstractRoute route) {
    NetworkFactory nf = new NetworkFactory();
    Builder cb = nf.configurationBuilder().setConfigurationFormat(ConfigurationFormat.JUNIPER);
    Configuration c = cb.build();
    c.setVrfs(
        ImmutableMap.of(Configuration.DEFAULT_VRF_NAME, new Vrf(Configuration.DEFAULT_VRF_NAME)));
    c.setRoutingPolicies(policies);
    return Environment.builder(c)
        .setDefaultPolicy(defaultPolicy)
        .setOriginalRoute(route)
        .setOutputRoute(route.toBuilder())
        .build();
  }

  @Test
  void testEquals() {
    new EqualsTester()
        .addEqualityGroup(new Object())
        .addEqualityGroup(
            new ConjunctionChain(ImmutableList.of(BooleanExprs.TRUE)),
            new ConjunctionChain(ImmutableList.of(BooleanExprs.TRUE)))
        .addEqualityGroup(ImmutableList.of())
        .addEqualityGroup(ImmutableList.of(BooleanExprs.FALSE))
        .testEquals();
  }

  @Test
  void testJavaSerialization() {
    ConjunctionChain cc = new ConjunctionChain(ImmutableList.of(BooleanExprs.TRUE));
    assertThat(SerializationUtils.clone(cc), equalTo(cc));
  }

  @Test
  void testJsonSerialization() {
    ConjunctionChain cc = new ConjunctionChain(ImmutableList.of(BooleanExprs.TRUE));
    assertThat(BatfishObjectMapper.clone(cc, ConjunctionChain.class), equalTo(cc));
  }

  @Test
  void testEvaluate() {
    // Test that AND is evaluated correctly
    ConjunctionChain cc =
        new ConjunctionChain(ImmutableList.of(BooleanExprs.TRUE, BooleanExprs.FALSE));
    Result result =
        cc.evaluate(
            Environment.builder(new Configuration("host", ConfigurationFormat.JUNIPER)).build());
    assertThat(result, equalTo(new Result(false, false, false, false)));

    // result._return should not be true here because if there were more policies in the chain, it
    // should evaluate them too.
    cc = new ConjunctionChain(ImmutableList.of(BooleanExprs.TRUE, BooleanExprs.TRUE));
    result =
        cc.evaluate(
            Environment.builder(new Configuration("host", ConfigurationFormat.JUNIPER)).build());
    assertThat(result, equalTo(new Result(true, false, false, false)));
  }

  @Test
  void testWithCallExprs() {
    /*
    Two policies in chain, plus a default policy:
    - P1 accepts routes with tag 1 and rejects routes with tag 2
    - P2 accepts routes with network NETWORK_1 and rejects routes with network NETWORK_2
    - Default policy sets route's metric to 500, so we can tell that the chain never calls it
     */
    ConjunctionChain conjunctionChain =
        new ConjunctionChain(
            ImmutableList.of(new CallExpr(P1.getName()), new CallExpr(P2.getName())));
    assertThat(evaluate(conjunctionChain, 1L, NETWORK_1), equalTo(new Result(true)));
    // P1 rejects: P2 is not evaluated
    assertThat(evaluate(conjunctionChain, 2L, NETWORK_1), equalTo(new Result(false)));
    // P2 rejects
    assertThat(evaluate(conjunctionChain, 1L, NETWORK_2), equalTo(new Result(false)));
    // P1 falls through, which does not stop the chain: P2 accepts
    assertThat(evaluate(conjunctionChain, 3L, NETWORK_1), equalTo(new Result(true)));
    // P2 falls through: the chain returns P2's result
    assertThat(
        evaluate(conjunctionChain, 1L, NETWORK_3), equalTo(new Result(false, false, true, false)));
    assertThat(
        evaluate(conjunctionChain, 3L, NETWORK_3), equalTo(new Result(false, false, true, false)));
  }

  /** Evaluates {@code expr} on a static route and checks that the default policy is not called. */
  static Result evaluate(BooleanExpr expr, long tag, Prefix network) {
    NavigableMap<String, RoutingPolicy> policiesMap =
        ImmutableSortedMap.of(
            P1.getName(), P1, P2.getName(), P2, DEFAULT_POLICY.getName(), DEFAULT_POLICY);
    StaticRoute route =
        StaticRoute.testBuilder()
            .setAdmin(5)
            .setMetric(10L)
            .setTag(tag)
            .setNetwork(network)
            .build();
    Environment environment = buildEnvironment(policiesMap, DEFAULT_POLICY.getName(), route);
    Result result = expr.evaluate(environment);
    assertThat(environment.getOutputRoute().getMetric(), equalTo(10L));
    return result;
  }

  @Test
  void testToString() {
    ConjunctionChain cc = new ConjunctionChain(ImmutableList.of(BooleanExprs.TRUE));
    assertThat(cc.toString(), equalTo("ConjunctionChain{subroutines=[True]}"));
  }
}
