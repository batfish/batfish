package org.batfish.datamodel;

import static org.batfish.datamodel.matchers.IpSpaceMatchers.containsIp;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.lessThan;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.sameInstance;

import com.google.common.testing.EqualsTester;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.util.BatfishObjectMapper;
import org.junit.jupiter.api.Test;

/** Tests of {@link IpRangeSetIpSpace}. */
final class IpRangeSetIpSpaceTest {
  private static final IpRangeSet RANGES =
      IpRangeSet.builder()
          .addRange(Ip.parse("1.1.1.1"), Ip.parse("1.1.1.9"))
          .add(Prefix.parse("200.0.0.0/24"))
          .build();

  private static final IpSpace SPACE = RANGES.toIpSpace();

  @Test
  void testContainsIp() {
    assertThat(SPACE, not(containsIp(Ip.parse("1.1.1.0"))));
    assertThat(SPACE, containsIp(Ip.parse("1.1.1.1")));
    assertThat(SPACE, containsIp(Ip.parse("1.1.1.9")));
    assertThat(SPACE, not(containsIp(Ip.parse("1.1.1.10"))));
    assertThat(SPACE, containsIp(Ip.parse("200.0.0.255")));
    assertThat(SPACE, not(containsIp(Ip.parse("200.0.1.0"))));
  }

  @Test
  void testComplement() {
    IpSpace complement = SPACE.complement();
    assertThat(complement, equalTo(RANGES.complement().toIpSpace()));
    assertThat(complement, containsIp(Ip.parse("1.1.1.0")));
    assertThat(complement, not(containsIp(Ip.parse("1.1.1.1"))));
    assertThat(complement.complement(), equalTo(SPACE));
    // The complement is a set of ranges, not an AclIpSpace that holds this space.
    assertThat(
        IpRangeSet.range(Ip.ZERO, Ip.parse("0.0.0.2")).toIpSpace().complement(),
        equalTo(IpRangeSet.range(Ip.parse("0.0.0.3"), Ip.MAX).toIpSpace()));
  }

  @Test
  void testEquals() {
    new EqualsTester()
        .addEqualityGroup(SPACE, RANGES.toIpSpace())
        .addEqualityGroup(IpRangeSet.range(Ip.parse("1.1.1.1"), Ip.parse("1.1.1.9")).toIpSpace())
        // the same addresses in another kind of space
        .addEqualityGroup(IpRange.range(Ip.parse("1.1.1.1"), Ip.parse("1.1.1.9")))
        .testEquals();
  }

  @Test
  void testCompareTo() {
    IpSpace other = IpRangeSet.range(Ip.parse("1.1.1.1"), Ip.parse("1.1.1.8")).toIpSpace();
    assertThat(SPACE.compareTo(RANGES.toIpSpace()), equalTo(0));
    assertThat(other.compareTo(SPACE), lessThan(0));
    assertThat(SPACE.compareTo(other), greaterThan(0));
  }

  @Test
  void testJsonSerialization() {
    assertThat(BatfishObjectMapper.clone(SPACE, IpSpace.class), equalTo(SPACE));
  }

  @Test
  void testJavaSerialization() {
    assertThat(SerializationUtils.clone(SPACE), equalTo(SPACE));
  }

  @Test
  void testEmptyAndUniverseAreNotWrapped() {
    assertThat(IpRangeSet.EMPTY.toIpSpace(), sameInstance(EmptyIpSpace.INSTANCE));
    assertThat(IpRangeSet.UNIVERSE.toIpSpace(), sameInstance(UniverseIpSpace.INSTANCE));
  }
}
