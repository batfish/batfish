package org.batfish.datamodel;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.lessThan;
import static org.hamcrest.Matchers.sameInstance;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.Range;
import com.google.common.testing.EqualsTester;
import java.util.BitSet;
import java.util.List;
import java.util.Random;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.util.BatfishObjectMapper;
import org.junit.jupiter.api.Test;

/** Tests of {@link IpRangeSet}. */
final class IpRangeSetTest {
  private static IpRangeSet range(String low, String high) {
    return IpRangeSet.range(Ip.parse(low), Ip.parse(high));
  }

  private static Range<Ip> closed(String low, String high) {
    return Range.closed(Ip.parse(low), Ip.parse(high));
  }

  @Test
  void testOf() {
    assertThat(
        IpRangeSet.of(Ip.parse("1.2.3.4")).getRanges(), contains(closed("1.2.3.4", "1.2.3.4")));
    assertThat(
        IpRangeSet.of(Prefix.parse("1.2.3.0/24")).getRanges(),
        contains(closed("1.2.3.0", "1.2.3.255")));
    assertThat(range("1.2.3.4", "1.2.4.5").getRanges(), contains(closed("1.2.3.4", "1.2.4.5")));
    assertThrows(IllegalArgumentException.class, () -> range("1.2.3.4", "1.2.3.3"));
    assertThat(IpRangeSet.EMPTY.getRanges(), empty());
    assertThat(IpRangeSet.UNIVERSE.getRanges(), contains(Range.closed(Ip.ZERO, Ip.MAX)));
    assertThat(IpRangeSet.of(Prefix.ZERO), equalTo(IpRangeSet.UNIVERSE));
  }

  @Test
  void testBuilderMerges() {
    assertThat(IpRangeSet.builder().build(), sameInstance(IpRangeSet.EMPTY));
    IpRangeSet ranges =
        IpRangeSet.builder()
            // added out of order, and across the sign bit of an int
            .add(Prefix.parse("200.0.0.0/8"))
            .add(Ip.parse("1.1.1.6"))
            .addRange(Ip.parse("1.1.1.1"), Ip.parse("1.1.1.3"))
            // overlaps the previous
            .addRange(Ip.parse("1.1.1.2"), Ip.parse("1.1.1.4"))
            // touches both of its neighbors
            .add(Ip.parse("1.1.1.5"))
            // inside one already added
            .add(Prefix.parse("200.1.0.0/16"))
            .addAll(range("127.255.255.255", "128.0.0.0"))
            .build();
    assertThat(
        ranges.getRanges(),
        contains(
            closed("1.1.1.1", "1.1.1.6"),
            closed("127.255.255.255", "128.0.0.0"),
            closed("200.0.0.0", "200.255.255.255")));
  }

  @Test
  void testContainsIp() {
    IpRangeSet ranges =
        IpRangeSet.builder()
            .add(Ip.ZERO)
            .addRange(Ip.parse("10.0.0.5"), Ip.parse("10.0.0.9"))
            .add(Ip.MAX)
            .build();
    assertTrue(ranges.containsIp(Ip.ZERO));
    assertFalse(ranges.containsIp(Ip.parse("0.0.0.1")));
    assertFalse(ranges.containsIp(Ip.parse("10.0.0.4")));
    assertTrue(ranges.containsIp(Ip.parse("10.0.0.5")));
    assertTrue(ranges.containsIp(Ip.parse("10.0.0.7")));
    assertTrue(ranges.containsIp(Ip.parse("10.0.0.9")));
    assertFalse(ranges.containsIp(Ip.parse("10.0.0.10")));
    assertFalse(ranges.containsIp(Ip.parse("255.255.255.254")));
    assertTrue(ranges.containsIp(Ip.MAX));
    assertFalse(IpRangeSet.EMPTY.containsIp(Ip.ZERO));
    assertTrue(IpRangeSet.UNIVERSE.containsIp(Ip.MAX));
  }

  @Test
  void testUnion() {
    IpRangeSet a = range("1.1.1.1", "1.1.1.3");
    assertThat(a.union(IpRangeSet.EMPTY), sameInstance(a));
    assertThat(IpRangeSet.EMPTY.union(a), sameInstance(a));
    // touching ranges merge
    assertThat(
        a.union(range("1.1.1.4", "1.1.1.5")).getRanges(), contains(closed("1.1.1.1", "1.1.1.5")));
    assertThat(
        a.union(range("1.1.1.5", "1.1.1.6")).getRanges(),
        contains(closed("1.1.1.1", "1.1.1.3"), closed("1.1.1.5", "1.1.1.6")));
    assertThat(a.union(IpRangeSet.UNIVERSE), equalTo(IpRangeSet.UNIVERSE));
  }

  @Test
  void testIntersection() {
    IpRangeSet a = range("1.1.1.1", "1.1.1.9");
    assertThat(a.intersection(IpRangeSet.EMPTY), equalTo(IpRangeSet.EMPTY));
    assertThat(a.intersection(IpRangeSet.UNIVERSE), equalTo(a));
    assertThat(IpRangeSet.UNIVERSE.intersection(a), equalTo(a));
    IpRangeSet b = range("1.1.1.0", "1.1.1.2").union(range("1.1.1.5", "1.1.1.6"));
    assertThat(
        a.intersection(b).getRanges(),
        contains(closed("1.1.1.1", "1.1.1.2"), closed("1.1.1.5", "1.1.1.6")));
    assertThat(range("1.1.1.10", "1.1.1.12").intersection(a), equalTo(IpRangeSet.EMPTY));
  }

  @Test
  void testDifference() {
    IpRangeSet a = range("1.1.1.1", "1.1.1.9");
    assertThat(a.difference(IpRangeSet.EMPTY), sameInstance(a));
    assertThat(a.difference(IpRangeSet.UNIVERSE), equalTo(IpRangeSet.EMPTY));
    assertThat(a.difference(a), equalTo(IpRangeSet.EMPTY));
    assertThat(
        a.difference(IpRangeSet.of(Ip.parse("1.1.1.4"))).getRanges(),
        contains(closed("1.1.1.1", "1.1.1.3"), closed("1.1.1.5", "1.1.1.9")));
    assertThat(
        a.difference(range("1.1.1.0", "1.1.1.1").union(range("1.1.1.9", "1.1.1.20"))).getRanges(),
        contains(closed("1.1.1.2", "1.1.1.8")));
    // removing through the last address does not wrap around
    assertThat(
        IpRangeSet.UNIVERSE.difference(range("0.0.0.1", "255.255.255.255")).getRanges(),
        contains(Range.closed(Ip.ZERO, Ip.ZERO)));
  }

  @Test
  void testComplement() {
    assertThat(IpRangeSet.EMPTY.complement(), equalTo(IpRangeSet.UNIVERSE));
    assertThat(IpRangeSet.UNIVERSE.complement(), equalTo(IpRangeSet.EMPTY));
    assertThat(
        range("1.1.1.1", "1.1.1.9").complement().getRanges(),
        contains(closed("0.0.0.0", "1.1.1.0"), closed("1.1.1.10", "255.255.255.255")));
    assertThat(
        IpRangeSet.of(Ip.ZERO).union(IpRangeSet.of(Ip.MAX)).complement().getRanges(),
        contains(closed("0.0.0.1", "255.255.255.254")));
  }

  /**
   * Checks each operation against sets of bits, over a window of addresses that crosses the sign
   * bit of an int.
   */
  @Test
  void testOperationsAgainstBitSets() {
    int window = 64;
    long base = 0x80000000L - window / 2;
    Random random = new Random(49);
    for (int trial = 0; trial < 2000; trial++) {
      BitSet aBits = randomBits(random, window);
      BitSet bBits = randomBits(random, window);
      IpRangeSet a = fromBits(aBits, base, window);
      IpRangeSet b = fromBits(bBits, base, window);
      IpRangeSet all = IpRangeSet.range(Ip.create(base), Ip.create(base + window - 1));

      BitSet union = (BitSet) aBits.clone();
      union.or(bBits);
      assertThat(a.union(b), equalTo(fromBits(union, base, window)));

      BitSet intersection = (BitSet) aBits.clone();
      intersection.and(bBits);
      assertThat(a.intersection(b), equalTo(fromBits(intersection, base, window)));
      assertThat(b.intersection(a), equalTo(fromBits(intersection, base, window)));

      BitSet difference = (BitSet) aBits.clone();
      difference.andNot(bBits);
      assertThat(a.difference(b), equalTo(fromBits(difference, base, window)));

      BitSet complement = (BitSet) aBits.clone();
      complement.flip(0, window);
      assertThat(a.complement().intersection(all), equalTo(fromBits(complement, base, window)));
      assertThat(a.complement().complement(), equalTo(a));

      for (int i = 0; i < window; i++) {
        assertThat(a.containsIp(Ip.create(base + i)), equalTo(aBits.get(i)));
      }
    }
  }

  private static BitSet randomBits(Random random, int window) {
    BitSet bits = new BitSet(window);
    // runs of random length, so that ranges vary from one address to most of the window
    int i = 0;
    boolean set = random.nextBoolean();
    while (i < window) {
      int length = 1 + random.nextInt(random.nextBoolean() ? 3 : 20);
      if (set) {
        bits.set(i, Math.min(window, i + length));
      }
      i += length;
      set = !set;
    }
    return bits;
  }

  private static IpRangeSet fromBits(BitSet bits, long base, int window) {
    IpRangeSet.Builder builder = IpRangeSet.builder();
    for (int i = bits.nextSetBit(0); i >= 0 && i < window; i = bits.nextSetBit(i + 1)) {
      builder.add(Ip.create(base + i));
    }
    return builder.build();
  }

  /** A set with few ranges against one with many, where the operations seek rather than scan. */
  @Test
  void testSmallAgainstLarge() {
    IpRangeSet.Builder builder = IpRangeSet.builder();
    for (int i = 0; i < 10000; i++) {
      // 10.x.y.1 through 10.x.y.254
      long subnet = Ip.parse("10.0.0.0").asLong() + 256L * i;
      builder.addRange(Ip.create(subnet + 1), Ip.create(subnet + 254));
    }
    IpRangeSet large = builder.build();
    assertThat(large.getRanges().size(), equalTo(10000));

    IpRangeSet small =
        IpRangeSet.of(Prefix.parse("10.0.7.0/24"))
            .union(IpRangeSet.of(Prefix.parse("10.39.15.0/24")));
    assertThat(
        small.intersection(large).getRanges(),
        contains(closed("10.0.7.1", "10.0.7.254"), closed("10.39.15.1", "10.39.15.254")));
    assertThat(large.intersection(small), equalTo(small.intersection(large)));
    assertThat(
        small.difference(large).getRanges(),
        contains(
            closed("10.0.7.0", "10.0.7.0"),
            closed("10.0.7.255", "10.0.7.255"),
            closed("10.39.15.0", "10.39.15.0"),
            closed("10.39.15.255", "10.39.15.255")));
    assertThat(large.difference(small).getRanges().size(), equalTo(9998));
    assertThat(large.union(small).getRanges().size(), equalTo(10000));
  }

  @Test
  void testToIpSpace() {
    assertThat(IpRangeSet.EMPTY.toIpSpace(), sameInstance(EmptyIpSpace.INSTANCE));
    assertThat(IpRangeSet.UNIVERSE.toIpSpace(), sameInstance(UniverseIpSpace.INSTANCE));
    // one address
    assertThat(
        IpRangeSet.of(Ip.parse("1.1.1.1")).toIpSpace(),
        sameInstance(Ip.parse("1.1.1.1").toIpSpace()));
    assertThat(IpRangeSet.of(Ip.MAX).toIpSpace(), sameInstance(Ip.MAX.toIpSpace()));
    // one prefix, however the set was built
    assertThat(
        range("1.1.1.0", "1.1.1.127").union(range("1.1.1.128", "1.1.1.255")).toIpSpace(),
        sameInstance(Prefix.parse("1.1.1.0/24").toIpSpace()));
    assertThat(
        range("128.0.0.0", "255.255.255.255").toIpSpace(),
        sameInstance(Prefix.parse("128.0.0.0/1").toIpSpace()));
    assertThat(
        range("1.1.1.2", "1.1.1.3").toIpSpace(),
        sameInstance(Prefix.parse("1.1.1.2/31").toIpSpace()));
    // as many addresses as a prefix, but not starting where one starts
    assertThat(range("1.1.1.1", "1.1.1.2").toIpSpace(), instanceOf(IpRangeSetIpSpace.class));
    // starts where a prefix starts, but is not as many addresses as one
    assertThat(range("1.1.1.0", "1.1.1.2").toIpSpace(), instanceOf(IpRangeSetIpSpace.class));
    // two prefixes
    assertThat(
        range("1.1.1.0", "1.1.1.1").union(range("1.1.1.4", "1.1.1.5")).toIpSpace(),
        instanceOf(IpRangeSetIpSpace.class));
    IpRangeSet ranges = range("1.1.1.1", "1.1.1.9");
    IpSpace space = ranges.toIpSpace();
    assertThat(space, instanceOf(IpRangeSetIpSpace.class));
    assertThat(((IpRangeSetIpSpace) space).getIpRangeSet(), equalTo(ranges));
  }

  @Test
  void testEquals() {
    new EqualsTester()
        .addEqualityGroup(IpRangeSet.EMPTY, IpRangeSet.builder().build())
        .addEqualityGroup(IpRangeSet.UNIVERSE, IpRangeSet.EMPTY.complement())
        .addEqualityGroup(
            range("1.1.1.1", "1.1.1.9"),
            range("1.1.1.1", "1.1.1.4").union(range("1.1.1.5", "1.1.1.9")))
        .addEqualityGroup(range("1.1.1.1", "1.1.1.8"))
        .addEqualityGroup(range("1.1.1.1", "1.1.1.8").union(range("1.1.1.10", "1.1.1.10")))
        .testEquals();
  }

  @Test
  void testCompareTo() {
    IpRangeSet a = range("1.1.1.1", "1.1.1.9");
    assertThat(a.compareTo(range("1.1.1.1", "1.1.1.9")), equalTo(0));
    assertThat(IpRangeSet.EMPTY.compareTo(a), lessThan(0));
    assertThat(a.compareTo(range("1.1.1.1", "1.1.1.10")), lessThan(0));
    assertThat(a.union(range("2.2.2.2", "2.2.2.2")).compareTo(a), greaterThan(0));
    // addresses compare as unsigned
    assertThat(range("200.0.0.0", "200.0.0.1").compareTo(a), greaterThan(0));
  }

  @Test
  void testJsonSerialization() {
    IpRangeSet ranges =
        IpRangeSet.builder()
            .add(Ip.parse("1.1.1.1"))
            .addRange(Ip.parse("200.0.0.0"), Ip.parse("200.0.1.7"))
            .build();
    assertThat(
        BatfishObjectMapper.mapper().valueToTree(ranges),
        equalTo(
            BatfishObjectMapper.mapper().valueToTree(List.of("1.1.1.1", "200.0.0.0-200.0.1.7"))));
    assertThat(BatfishObjectMapper.clone(ranges, IpRangeSet.class), equalTo(ranges));
    assertThat(
        BatfishObjectMapper.clone(IpRangeSet.EMPTY, IpRangeSet.class), equalTo(IpRangeSet.EMPTY));
    assertThat(ranges.toString(), equalTo("[1.1.1.1, 200.0.0.0-200.0.1.7]"));
  }

  @Test
  void testJavaSerialization() {
    IpRangeSet ranges = range("1.1.1.1", "1.1.1.9").union(range("200.0.0.0", "255.255.255.255"));
    assertThat(SerializationUtils.clone(ranges), equalTo(ranges));
    assertThat(SerializationUtils.clone(IpRangeSet.EMPTY), equalTo(IpRangeSet.EMPTY));
  }
}
