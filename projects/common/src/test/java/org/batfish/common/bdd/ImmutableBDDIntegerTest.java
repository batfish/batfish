package org.batfish.common.bdd;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.common.collect.ImmutableList;
import java.util.BitSet;
import net.sf.javabdd.BDD;
import net.sf.javabdd.BDDFactory;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.IpWildcard;
import org.batfish.datamodel.Prefix;
import org.junit.jupiter.api.Test;

class ImmutableBDDIntegerTest {

  @Test
  void testGetVars_emptyVar() {
    BDDFactory factory = BDDUtils.bddFactory(10);
    ImmutableBDDInteger x = ImmutableBDDInteger.makeFromIndex(factory, 0, 0);
    assertEquals(factory.one(), x.getVars());
  }

  @Test
  void testIpToBDD() {
    BDDFactory factory = BDDUtils.bddFactory(32);
    ImmutableBDDInteger x = ImmutableBDDInteger.makeFromIndex(factory, 32, 0);
    Ip ip = Ip.parse("1.2.3.4");
    BDD bdd = x.toBDD(ip);
    assertThat(x.getValuesSatisfying(bdd, 100), contains(ip.asLong()));
  }

  @Test
  void testPrefixToBDD() {
    BDDFactory factory = BDDUtils.bddFactory(32);
    ImmutableBDDInteger x = ImmutableBDDInteger.makeFromIndex(factory, 32, 0);
    Prefix p = Prefix.parse("1.2.3.64/30");
    BDD bdd = x.toBDD(p);
    assertThat(
        x.getValuesSatisfying(bdd, 100),
        contains(
            Ip.parse("1.2.3.64").asLong(),
            Ip.parse("1.2.3.65").asLong(),
            Ip.parse("1.2.3.66").asLong(),
            Ip.parse("1.2.3.67").asLong()));
  }

  @Test
  void testValue() {
    BDDFactory factory = BDDUtils.bddFactory(10);
    ImmutableBDDInteger x = ImmutableBDDInteger.makeFromIndex(factory, 10, 0);
    assertThat(x.getValuesSatisfying(x.value(0), 100), contains(0L));
    assertThat(x.getValuesSatisfying(x.value(1023), 100), contains(1023L));
    assertThat(x.getValuesSatisfying(x.value(0b1010011001), 100), contains(0b1010011001L));
  }

  @Test
  void testIpWildcardToBDD() {
    BDDFactory factory = BDDUtils.bddFactory(32);
    ImmutableBDDInteger x = ImmutableBDDInteger.makeFromIndex(factory, 32, 0);
    IpWildcard wildcard = IpWildcard.ipWithWildcardMask(Ip.parse("1.2.3.4"), Ip.parse("0.0.1.1"));
    assertThat(
        x.getValuesSatisfying(x.toBDD(wildcard), 100),
        containsInAnyOrder(
            Ip.parse("1.2.2.4").asLong(),
            Ip.parse("1.2.2.5").asLong(),
            Ip.parse("1.2.3.4").asLong(),
            Ip.parse("1.2.3.5").asLong()));
  }

  @Test
  void testIpWildcardToBDD_wideInteger() {
    // The IP corresponds to the first 32 bits of a wider integer.
    BDDFactory factory = BDDUtils.bddFactory(34);
    ImmutableBDDInteger x = ImmutableBDDInteger.makeFromIndex(factory, 34, 0);
    IpWildcard wildcard = IpWildcard.ipWithWildcardMask(Ip.parse("1.2.3.4"), Ip.parse("0.0.1.1"));
    ImmutableList.Builder<Long> expected = ImmutableList.builder();
    for (String ip : new String[] {"1.2.2.4", "1.2.2.5", "1.2.3.4", "1.2.3.5"}) {
      long base = Ip.parse(ip).asLong() << 2;
      expected.add(base, base + 1, base + 2, base + 3);
    }
    assertThat(
        x.getValuesSatisfying(x.toBDD(wildcard), 100),
        containsInAnyOrder(expected.build().toArray()));
  }

  @Test
  void testOrPrefixes() {
    BDDFactory factory = BDDUtils.bddFactory(32);
    ImmutableBDDInteger x = ImmutableBDDInteger.makeFromIndex(factory, 32, 0);
    Prefix p1 = Prefix.parse("1.2.3.64/30");
    Prefix p2 = Prefix.parse("10.0.0.0/8");
    Ip ip = Ip.parse("192.168.1.1");

    BDD bdd =
        x.orPrefixes(
            new long[] {p1.getStartIp().asLong(), p2.getStartIp().asLong(), ip.asLong()},
            new int[] {p1.getPrefixLength(), p2.getPrefixLength(), Prefix.MAX_PREFIX_LENGTH});

    assertEquals(x.toBDD(p1).or(x.toBDD(p2)).or(x.toBDD(ip)), bdd);
  }

  @Test
  void testSatAssignmentToInt() {
    BDDFactory factory = BDDUtils.bddFactory(64);
    ImmutableBDDInteger i = ImmutableBDDInteger.makeFromIndex(factory, 31, 7);
    // Ensure we read exactly the right bits, and all of them.
    assertThat(
        i.satAssignmentToInt(BitSet.valueOf(new long[] {0x7FFFFFFFL << 7})),
        equalTo(Integer.MAX_VALUE));
    // Ensure that zeroing out the lower order 4 bits is equivalent to having the 4 MSBs of the BDD
    // zero. (Since we use most-significant closest to top in BDDs).
    assertThat(
        i.satAssignmentToInt(BitSet.valueOf(new long[] {0x7FFFFFF0L << 7})),
        equalTo(Integer.MAX_VALUE >> 4));
    // Ensure that zeroing out the higher order 3 bits is equivalent to having the 3 LSBs of the BDD
    // zero. (Since we use most-significant closest to top in BDDs).
    assertThat(
        i.satAssignmentToInt(BitSet.valueOf(new long[] {0x0FFFFFFFL << 7})),
        equalTo(Integer.MAX_VALUE - 7));
    // Surround our bits with 1s to ensure we don't have any weird overflows.
    assertThat(
        i.satAssignmentToInt(BitSet.valueOf(new long[] {0xFFFFFFFFFFFFFFFFL})),
        equalTo(Integer.MAX_VALUE));
  }
}
