package org.batfish.datamodel.routing_policy.expr;

import static org.batfish.datamodel.routing_policy.expr.ConjunctionChainTest.NETWORK_1;
import static org.batfish.datamodel.routing_policy.expr.ConjunctionChainTest.NETWORK_2;
import static org.batfish.datamodel.routing_policy.expr.ConjunctionChainTest.NETWORK_3;
import static org.batfish.datamodel.routing_policy.expr.ConjunctionChainTest.P1;
import static org.batfish.datamodel.routing_policy.expr.ConjunctionChainTest.P2;
import static org.batfish.datamodel.routing_policy.expr.ConjunctionChainTest.evaluate;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;

import com.google.common.collect.ImmutableList;
import com.google.common.testing.EqualsTester;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.util.BatfishObjectMapper;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.routing_policy.Environment;
import org.batfish.datamodel.routing_policy.Result;
import org.junit.jupiter.api.Test;

/** Tests of {@link DisjunctionChain}. */
class DisjunctionChainTest {

  @Test
  void testEquals() {
    new EqualsTester()
        .addEqualityGroup(new Object())
        .addEqualityGroup(
            new DisjunctionChain(ImmutableList.of(BooleanExprs.TRUE)),
            new DisjunctionChain(ImmutableList.of(BooleanExprs.TRUE)))
        .addEqualityGroup(ImmutableList.of())
        .addEqualityGroup(ImmutableList.of(BooleanExprs.FALSE))
        .testEquals();
  }

  @Test
  void testJavaSerialization() {
    DisjunctionChain cc = new DisjunctionChain(ImmutableList.of(BooleanExprs.TRUE));
    assertThat(SerializationUtils.clone(cc), equalTo(cc));
  }

  @Test
  void testJsonSerialization() {
    DisjunctionChain cc = new DisjunctionChain(ImmutableList.of(BooleanExprs.TRUE));
    assertThat(BatfishObjectMapper.clone(cc, DisjunctionChain.class), equalTo(cc));
  }

  @Test
  void testEvaluate() {
    Environment env =
        Environment.builder(new Configuration("host", ConfigurationFormat.JUNIPER)).build();
    assertThat(
        new DisjunctionChain(ImmutableList.of(BooleanExprs.FALSE, BooleanExprs.TRUE)).evaluate(env),
        equalTo(new Result(true)));
    assertThat(
        new DisjunctionChain(ImmutableList.of(BooleanExprs.FALSE, BooleanExprs.FALSE))
            .evaluate(env),
        equalTo(new Result(false)));
  }

  @Test
  void testWithCallExprs() {
    // P1, P2, and the default policy are as in ConjunctionChainTest
    DisjunctionChain disjunctionChain =
        new DisjunctionChain(
            ImmutableList.of(new CallExpr(P1.getName()), new CallExpr(P2.getName())));
    // P1 accepts: P2, which would reject, is not evaluated
    assertThat(evaluate(disjunctionChain, 1L, NETWORK_2), equalTo(new Result(true)));
    // P1 rejects: P2 decides
    assertThat(evaluate(disjunctionChain, 2L, NETWORK_1), equalTo(new Result(true)));
    assertThat(evaluate(disjunctionChain, 2L, NETWORK_2), equalTo(new Result(false)));
    // P1 falls through, which stops the chain: P2, which would reject, is not evaluated
    assertThat(
        evaluate(disjunctionChain, 3L, NETWORK_2), equalTo(new Result(false, false, true, false)));
    // P2 falls through: the chain returns P2's result
    assertThat(
        evaluate(disjunctionChain, 2L, NETWORK_3), equalTo(new Result(false, false, true, false)));
  }

  @Test
  void testToString() {
    DisjunctionChain cc = new DisjunctionChain(ImmutableList.of(BooleanExprs.TRUE));
    assertThat(cc.toString(), equalTo("DisjunctionChain{subroutines=[True]}"));
  }
}
