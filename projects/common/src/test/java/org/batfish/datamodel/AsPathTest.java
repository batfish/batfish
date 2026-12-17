package org.batfish.datamodel;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.sameInstance;

import com.google.common.collect.ImmutableList;
import org.apache.commons.lang3.SerializationUtils;
import org.junit.jupiter.api.Test;

/** Tests of {@link AsPath} */
class AsPathTest {
  @Test
  void testRemoveConfederations() {
    AsPath path = AsPath.of(AsSet.of(1L));
    AsPath updated = path.removeConfederations();
    assertThat(path, equalTo(updated));

    path = AsPath.of(AsSet.confed(1L));
    updated = path.removeConfederations();
    assertThat(updated, equalTo(AsPath.empty()));

    path = AsPath.of(ImmutableList.of(AsSet.confed(1L), AsSet.of(2L)));
    updated = path.removeConfederations();
    assertThat(updated, equalTo(AsPath.ofSingletonAsSets(2L)));

    path = AsPath.of(ImmutableList.of(AsSet.confed(1L), AsSet.of(2L), AsSet.confed(3L)));
    updated = path.removeConfederations();
    assertThat(updated, equalTo(AsPath.ofSingletonAsSets(2L)));
  }

  @Test
  void testRemoveLeadingPrivateAs() {
    assertThat(
        AsPath.ofSingletonAsSets(65001L, 65002L, 1L, 65003L).removeLeadingPrivateAs(null),
        equalTo(AsPath.ofSingletonAsSets(1L, 65003L)));
    assertThat(
        AsPath.ofSingletonAsSets(65001L, 65002L).removeLeadingPrivateAs(null),
        equalTo(AsPath.empty()));
    assertThat(
        AsPath.ofSingletonAsSets(1L, 65001L).removeLeadingPrivateAs(null),
        equalTo(AsPath.ofSingletonAsSets(1L, 65001L)));
  }

  @Test
  void testRemoveLeadingPrivateAsStopsAtMixedAsSet() {
    AsPath path = AsPath.of(ImmutableList.of(AsSet.of(65001L, 2L), AsSet.of(3L)));
    assertThat(path.removeLeadingPrivateAs(null), equalTo(path));
  }

  @Test
  void testRemoveLeadingPrivateAsStopsAtStopAs() {
    assertThat(
        AsPath.ofSingletonAsSets(65001L, 65002L, 65003L).removeLeadingPrivateAs(65002L),
        equalTo(AsPath.ofSingletonAsSets(65002L, 65003L)));
    assertThat(
        AsPath.of(ImmutableList.of(AsSet.of(65001L), AsSet.of(65002L, 65003L)))
            .removeLeadingPrivateAs(65003L),
        equalTo(AsPath.of(ImmutableList.of(AsSet.of(65002L, 65003L)))));
  }

  @Test
  void testAsPathLength() {
    AsPath path = AsPath.of(AsSet.confed(1L));
    assertThat(path.length(), equalTo(0));

    path = AsPath.of(ImmutableList.of(AsSet.confed(1L), AsSet.of(2L)));
    assertThat(path.length(), equalTo(1));
    assertThat(path.size(), equalTo(2));

    path = AsPath.of(ImmutableList.of(AsSet.confed(1L), AsSet.of(2L, 3L), AsSet.confed(3L)));
    assertThat(path.length(), equalTo(1));
    assertThat(path.size(), equalTo(3));
  }

  @Test
  void testHashCode() {
    ImmutableList<AsSet> asSets = ImmutableList.of(AsSet.confed(1L), AsSet.of(2L, 3L));
    AsPath path = AsPath.of(asSets);
    assertThat(path.hashCode(), equalTo(asSets.hashCode()));
    assertThat(path.hashCode(), equalTo(asSets.hashCode()));
  }

  @Test
  void testJavaSerialization() {
    AsPath path = AsPath.of(ImmutableList.of(AsSet.confed(1L), AsSet.of(2L), AsSet.of(3L)));
    AsPath clone = SerializationUtils.clone(path);
    assertThat(clone, sameInstance(path));
    assertThat(clone.length(), equalTo(2));
    assertThat(clone.hashCode(), equalTo(path.getAsSets().hashCode()));
  }

  @Test
  void testAggregateContributorsEmpty() {
    assertThat(AsPath.aggregateContributors(ImmutableList.of()), equalTo(AsPath.empty()));
  }

  @Test
  void testAggregateContributorsSingle() {
    // A single contributor yields its own leading AS_SEQUENCE.
    AsPath path = AsPath.ofSingletonAsSets(65000L, 65001L);
    assertThat(AsPath.aggregateContributors(ImmutableList.of(path)), equalTo(path));
  }

  @Test
  void testAggregateContributorsIdentical() {
    AsPath path = AsPath.ofSingletonAsSets(65000L, 65001L);
    assertThat(
        AsPath.aggregateContributors(ImmutableList.of(path, path)),
        equalTo(AsPath.ofSingletonAsSets(65000L, 65001L)));
  }

  @Test
  void testAggregateContributorsCommonPrefixThenDiverge() {
    // The lab case: "65000 65001" and "65000 65003" share the leading 65000, then diverge; the
    // divergent tail is dropped.
    AsPath a = AsPath.ofSingletonAsSets(65000L, 65001L);
    AsPath b = AsPath.ofSingletonAsSets(65000L, 65003L);
    assertThat(
        AsPath.aggregateContributors(ImmutableList.of(a, b)),
        equalTo(AsPath.ofSingletonAsSets(65000L)));
  }

  @Test
  void testAggregateContributorsNoCommonPrefix() {
    AsPath a = AsPath.ofSingletonAsSets(65001L);
    AsPath b = AsPath.ofSingletonAsSets(65002L);
    assertThat(AsPath.aggregateContributors(ImmutableList.of(a, b)), equalTo(AsPath.empty()));
  }

  @Test
  void testAggregateContributorsEmptyContributorPath() {
    // A contributor with an empty path (e.g. a locally redistributed route) shares no prefix.
    AsPath a = AsPath.ofSingletonAsSets(65000L);
    assertThat(
        AsPath.aggregateContributors(ImmutableList.of(a, AsPath.empty())), equalTo(AsPath.empty()));
  }

  @Test
  void testAggregateContributorsStopsAtAsSet() {
    // A non-singleton (AS_SET) segment cannot extend the common AS_SEQUENCE.
    AsPath a = AsPath.of(ImmutableList.of(AsSet.of(65000L), AsSet.of(65001L, 65002L)));
    AsPath b = AsPath.of(ImmutableList.of(AsSet.of(65000L), AsSet.of(65001L, 65002L)));
    assertThat(
        AsPath.aggregateContributors(ImmutableList.of(a, b)),
        equalTo(AsPath.ofSingletonAsSets(65000L)));
  }
}
