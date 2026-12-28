package org.batfish.datamodel.routing_policy.expr;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;

import com.google.common.testing.EqualsTester;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.util.BatfishObjectMapper;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.AsSet;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.routing_policy.Environment;
import org.junit.jupiter.api.Test;

/** Test of {@link LiteralAsPath}. */
final class LiteralAsPathTest {

  private static final AsPath PATH = AsPath.ofAsSets(AsSet.of(1L), AsSet.of(2L, 3L));

  @Test
  void testSerialization() {
    AsPathListExpr expr = new LiteralAsPath(PATH);
    assertThat(SerializationUtils.clone(expr), equalTo(expr));
    assertThat(BatfishObjectMapper.clone(expr, AsPathListExpr.class), equalTo(expr));
  }

  @Test
  void testEquals() {
    new EqualsTester()
        .addEqualityGroup(new LiteralAsPath(PATH), new LiteralAsPath(PATH))
        .addEqualityGroup(new LiteralAsPath(AsPath.ofSingletonAsSets(1L)))
        .testEquals();
  }

  @Test
  void testEvaluate() {
    Environment env =
        Environment.builder(new Configuration("host", ConfigurationFormat.CISCO_IOS)).build();
    AsPathListExpr expr = new LiteralAsPath(PATH);
    assertThat(expr.evaluateAsSets(env), equalTo(PATH.getAsSets()));
    assertThat(expr.evaluate(env), contains(1L, 2L, 3L));
  }
}
