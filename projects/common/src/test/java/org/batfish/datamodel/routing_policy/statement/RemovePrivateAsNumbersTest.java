package org.batfish.datamodel.routing_policy.statement;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;

import com.google.common.collect.ImmutableList;
import com.google.common.testing.EqualsTester;
import java.util.Optional;
import javax.annotation.ParametersAreNonnullByDefault;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.util.BatfishObjectMapper;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.AsSet;
import org.junit.jupiter.api.Test;

/** Test of {@link RemovePrivateAsNumbers}. */
@ParametersAreNonnullByDefault
class RemovePrivateAsNumbersTest {

  private static final Optional<Long> LOCAL_AS = Optional.of(100L);
  private static final Optional<Long> REMOTE_AS = Optional.of(65004L);

  private static final RemovePrivateAsNumbers BASIC = new RemovePrivateAsNumbers(true, false, true);
  private static final RemovePrivateAsNumbers ALL = new RemovePrivateAsNumbers(false, false, true);
  private static final RemovePrivateAsNumbers REPLACE =
      new RemovePrivateAsNumbers(true, true, true);
  private static final RemovePrivateAsNumbers ALL_REPLACE =
      new RemovePrivateAsNumbers(false, true, true);

  private static AsPath path(Long... asns) {
    return AsPath.ofSingletonAsSets(asns);
  }

  private static AsPath apply(RemovePrivateAsNumbers statement, AsPath asPath) {
    return statement.apply(asPath, LOCAL_AS, REMOTE_AS);
  }

  /**
   * Expected paths come from FRR 10.7.1: r3 (AS 100) received each path from AS 65001 and sent it
   * to eBGP peer r4 (AS 65004) with each remove-private-AS mode. The tables leave out the AS 100
   * that r3 prepends after this transformation.
   */
  @Test
  void testApply_allPrivate() {
    AsPath p = path(65001L);
    assertThat(apply(BASIC, p), equalTo(AsPath.empty()));
    assertThat(apply(ALL, p), equalTo(AsPath.empty()));
    assertThat(apply(REPLACE, p), equalTo(path(100L)));
    assertThat(apply(ALL_REPLACE, p), equalTo(path(100L)));
  }

  @Test
  void testApply_mixed() {
    // Without 'all', a path with any public ASN is left alone.
    AsPath p = path(65001L, 300L);
    assertThat(apply(BASIC, p), equalTo(p));
    assertThat(apply(ALL, p), equalTo(path(300L)));
    assertThat(apply(REPLACE, p), equalTo(p));
    assertThat(apply(ALL_REPLACE, p), equalTo(path(100L, 300L)));

    AsPath p2 = path(65001L, 65010L, 300L);
    assertThat(apply(BASIC, p2), equalTo(p2));
    assertThat(apply(ALL, p2), equalTo(path(300L)));
    assertThat(apply(REPLACE, p2), equalTo(p2));
    assertThat(apply(ALL_REPLACE, p2), equalTo(path(100L, 100L, 300L)));
  }

  @Test
  void testApply_keepsRemoteAs() {
    AsPath p = path(65001L, 65004L);
    assertThat(apply(BASIC, p), equalTo(path(65004L)));
    assertThat(apply(ALL, p), equalTo(path(65004L)));
    assertThat(apply(REPLACE, p), equalTo(path(100L, 65004L)));
    assertThat(apply(ALL_REPLACE, p), equalTo(path(100L, 65004L)));

    AsPath p2 = path(65001L, 300L, 65004L);
    assertThat(apply(BASIC, p2), equalTo(p2));
    assertThat(apply(ALL, p2), equalTo(path(300L, 65004L)));
    assertThat(apply(REPLACE, p2), equalTo(p2));
    assertThat(apply(ALL_REPLACE, p2), equalTo(path(100L, 300L, 65004L)));

    AsPath p3 = path(65001L, 65010L, 65004L, 65020L);
    assertThat(apply(BASIC, p3), equalTo(path(65004L)));
    assertThat(apply(ALL, p3), equalTo(path(65004L)));
    assertThat(apply(REPLACE, p3), equalTo(path(100L, 100L, 65004L, 100L)));
    assertThat(apply(ALL_REPLACE, p3), equalTo(path(100L, 100L, 65004L, 100L)));
  }

  @Test
  void testApply_noRemoteAs() {
    // Without a session the remote AS is unknown, so every private ASN is affected.
    AsPath p = path(65001L, 65004L);
    assertThat(ALL.apply(p, LOCAL_AS, Optional.empty()), equalTo(AsPath.empty()));
    assertThat(
        new RemovePrivateAsNumbers(false, false, false).apply(p, LOCAL_AS, REMOTE_AS),
        equalTo(AsPath.empty()));
  }

  @Test
  void testApply_emptyPath() {
    assertThat(apply(BASIC, AsPath.empty()), equalTo(AsPath.empty()));
    assertThat(apply(REPLACE, AsPath.empty()), equalTo(AsPath.empty()));
  }

  @Test
  void testApply_asSets() {
    AsPath p = AsPath.of(ImmutableList.of(AsSet.of(65001L, 300L), AsSet.confed(65002L)));
    assertThat(apply(ALL, p), equalTo(AsPath.of(ImmutableList.of(AsSet.of(300L)))));
    assertThat(
        apply(ALL_REPLACE, p),
        equalTo(AsPath.of(ImmutableList.of(AsSet.of(100L, 300L), AsSet.confed(100L)))));
  }

  @Test
  void testJavaSerialization() {
    assertThat(SerializationUtils.clone(REPLACE), equalTo(REPLACE));
  }

  @Test
  void testJacksonSerialization() {
    assertThat(BatfishObjectMapper.clone(REPLACE, Statement.class), equalTo(REPLACE));
    assertThat(BatfishObjectMapper.clone(ALL, Statement.class), equalTo(ALL));
  }

  @Test
  void testEquals() {
    new EqualsTester()
        .addEqualityGroup(BASIC, new RemovePrivateAsNumbers(true, false, true))
        .addEqualityGroup(ALL)
        .addEqualityGroup(REPLACE)
        .addEqualityGroup(ALL_REPLACE)
        .addEqualityGroup(new RemovePrivateAsNumbers(true, false, false))
        .testEquals();
  }
}
