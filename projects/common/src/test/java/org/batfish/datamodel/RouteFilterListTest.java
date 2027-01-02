package org.batfish.datamodel;

import static org.batfish.datamodel.matchers.RouteFilterListMatchers.permits;
import static org.batfish.datamodel.matchers.RouteFilterListMatchers.rejects;
import static org.hamcrest.MatcherAssert.assertThat;

import com.google.common.collect.ImmutableList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Test for {@link RouteFilterList} */
class RouteFilterListTest {

  private RouteFilterList _rfAddressMask;
  private RouteFilterList _rfPrefixMoreSpecific;
  private RouteFilterList _rfPrefixExact;

  @BeforeEach
  void setup() {
    _rfAddressMask =
        new RouteFilterList(
            "test-route-filter-mask",
            ImmutableList.of(
                new RouteFilterLine(
                    LineAction.PERMIT,
                    IpWildcard.parse("1.2.3.4:0.255.0.255"),
                    SubRange.singleton(24))));
    _rfPrefixMoreSpecific =
        new RouteFilterList(
            "test-route-filter-prefix",
            ImmutableList.of(
                new RouteFilterLine(
                    LineAction.PERMIT,
                    IpWildcard.parse("1.2.3.4:0.0.255.255"),
                    new SubRange(26, 32))));
    _rfPrefixExact =
        new RouteFilterList(
            "test-route-filter-prefix",
            ImmutableList.of(
                new RouteFilterLine(
                    LineAction.PERMIT,
                    IpWildcard.parse("1.2.3.4:0.0.255.255"),
                    SubRange.singleton(26))));
  }

  @Test
  void testRfAddressMask() {
    Prefix acceptedPrefix1 = Prefix.parse("1.5.3.127/24");
    Prefix deniedPrefix1 = Prefix.parse("2.5.6.127/24");
    Prefix deniedPrefix2 = Prefix.parse("1.5.3.127/26");

    assertThat(_rfAddressMask, permits(acceptedPrefix1));
    assertThat(_rfAddressMask, rejects(deniedPrefix1));
    assertThat(_rfAddressMask, rejects(deniedPrefix2));
  }

  @Test
  void testRfPrefixMoreSpecific() {
    Prefix acceptedPrefix1 = Prefix.parse("1.2.16.0/27");
    Prefix deniedPrefix1 = Prefix.parse("1.3.5.6/27");
    // matching prefix but is less specific
    Prefix deniedPrefix2 = Prefix.parse("1.2.16.0/25");

    assertThat(_rfPrefixMoreSpecific, permits(acceptedPrefix1));
    assertThat(_rfPrefixMoreSpecific, rejects(deniedPrefix1));
    assertThat(_rfPrefixMoreSpecific, rejects(deniedPrefix2));
  }

  @Test
  void testRfPrefixExact() {
    Prefix acceptedPrefix1 = Prefix.parse("1.2.16.0/26");
    // matching prefix with non-equal prefix length
    Prefix deniedPrefix1 = Prefix.parse("1.2.16.0/27");

    assertThat(_rfPrefixExact, permits(acceptedPrefix1));
    assertThat(_rfPrefixExact, rejects(deniedPrefix1));
  }

  /**
   * A list that denies 10.1.0.0/16 and longer, then permits the rest of 10.0.0.0/8, after {@code
   * padding} lines that match neither.
   */
  private static RouteFilterList paddedList(int padding) {
    ImmutableList.Builder<RouteFilterLine> lines = ImmutableList.builder();
    for (int i = 0; i < padding; i++) {
      lines.add(
          new RouteFilterLine(
              LineAction.PERMIT,
              IpWildcard.create(Prefix.create(Ip.create(0xC0A80000L + (i << 8)), 24)),
              SubRange.singleton(24)));
    }
    lines.add(
        new RouteFilterLine(
            LineAction.DENY, IpWildcard.create(Prefix.parse("10.1.0.0/16")), new SubRange(16, 32)));
    lines.add(
        new RouteFilterLine(
            LineAction.PERMIT, IpWildcard.create(Prefix.parse("10.0.0.0/8")), new SubRange(8, 32)));
    return new RouteFilterList("padded", lines.build());
  }

  /** A short list is scanned on every call and a long one remembers its answers. */
  @Test
  void testPermitsShortAndLongLists() {
    for (int padding : new int[] {0, 20}) {
      RouteFilterList list = paddedList(padding);
      for (int i = 0; i < 2; i++) {
        assertThat(list, permits(Prefix.parse("10.2.0.0/16")));
        // The first matching line denies
        assertThat(list, rejects(Prefix.parse("10.1.2.0/24")));
        // No line matches
        assertThat(list, rejects(Prefix.parse("11.0.0.0/8")));
      }
    }
  }
}
