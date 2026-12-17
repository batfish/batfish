package org.batfish.datamodel.visitors;

import static org.batfish.datamodel.visitors.IpSpaceToIpRangeSet.toIpRangeSet;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;

import com.google.common.collect.ImmutableMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import org.batfish.datamodel.AclIpSpace;
import org.batfish.datamodel.AclIpSpaceLine;
import org.batfish.datamodel.EmptyIpSpace;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.IpRangeSet;
import org.batfish.datamodel.IpSpace;
import org.batfish.datamodel.IpSpaceReference;
import org.batfish.datamodel.IpWildcard;
import org.batfish.datamodel.IpWildcardSetIpSpace;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.UniverseIpSpace;
import org.junit.jupiter.api.Test;

/** Tests of {@link IpSpaceToIpRangeSet}. */
final class IpSpaceToIpRangeSetTest {
  private static final IpWildcard NOT_A_PREFIX = IpWildcard.parse("1.2.3.4:0.0.255.0");

  private static IpRangeSet range(String low, String high) {
    return IpRangeSet.range(Ip.parse(low), Ip.parse(high));
  }

  @Test
  void testEmptyAndUniverse() {
    assertThat(toIpRangeSet(EmptyIpSpace.INSTANCE), equalTo(Optional.of(IpRangeSet.EMPTY)));
    assertThat(toIpRangeSet(UniverseIpSpace.INSTANCE), equalTo(Optional.of(IpRangeSet.UNIVERSE)));
  }

  @Test
  void testIp() {
    Ip ip = Ip.parse("1.2.3.4");
    assertThat(toIpRangeSet(ip.toIpSpace()), equalTo(Optional.of(IpRangeSet.of(ip))));
  }

  @Test
  void testPrefix() {
    Prefix prefix = Prefix.parse("1.2.3.0/24");
    assertThat(toIpRangeSet(prefix.toIpSpace()), equalTo(Optional.of(IpRangeSet.of(prefix))));
  }

  @Test
  void testIpRangeSet() {
    IpRangeSet ranges = range("1.2.3.4", "1.2.3.9");
    assertThat(toIpRangeSet(ranges.toIpSpace()), equalTo(Optional.of(ranges)));
  }

  @Test
  void testIpWildcard() {
    Prefix prefix = Prefix.parse("1.2.3.0/24");
    assertThat(
        toIpRangeSet(IpWildcard.create(prefix).toIpSpace()),
        equalTo(Optional.of(IpRangeSet.of(prefix))));
    assertThat(toIpRangeSet(NOT_A_PREFIX.toIpSpace()), equalTo(Optional.empty()));
  }

  @Test
  void testIpWildcardSet() {
    assertThat(
        toIpRangeSet(Prefix.parse("10.0.0.0/24").toHostIpSpace()),
        equalTo(Optional.of(range("10.0.0.1", "10.0.0.254"))));
    assertThat(
        toIpRangeSet(
            IpWildcardSetIpSpace.builder()
                .including(IpWildcard.parse("10.0.0.0/24"), IpWildcard.parse("10.0.1.0/24"))
                .excluding(IpWildcard.parse("10.0.0.128/25"))
                .build()),
        equalTo(
            Optional.of(range("10.0.0.0", "10.0.0.127").union(range("10.0.1.0", "10.0.1.255")))));
    // A blacklist with nothing whitelisted is empty.
    assertThat(
        toIpRangeSet(
            IpWildcardSetIpSpace.builder().excluding(IpWildcard.parse("10.0.0.0/24")).build()),
        equalTo(Optional.of(IpRangeSet.EMPTY)));
    assertThat(
        toIpRangeSet(IpWildcardSetIpSpace.builder().including(NOT_A_PREFIX).build()),
        equalTo(Optional.empty()));
    assertThat(
        toIpRangeSet(
            IpWildcardSetIpSpace.builder()
                .including(IpWildcard.ANY)
                .excluding(NOT_A_PREFIX)
                .build()),
        equalTo(Optional.empty()));
  }

  @Test
  void testIpSpaceReference() {
    assertThat(toIpRangeSet(new IpSpaceReference("name")), equalTo(Optional.empty()));
  }

  @Test
  void testAclFirstMatchWins() {
    IpSpace acl =
        AclIpSpace.builder()
            .thenRejecting(Ip.parse("10.0.0.5").toIpSpace())
            .thenPermitting(Prefix.parse("10.0.0.0/29").toIpSpace())
            // no effect: every address here is decided above
            .thenRejecting(Prefix.parse("10.0.0.0/30").toIpSpace())
            .thenPermitting(Ip.parse("10.0.0.5").toIpSpace())
            .thenRejecting(Ip.parse("10.0.0.9").toIpSpace())
            .thenPermitting(Prefix.parse("10.0.0.8/31").toIpSpace())
            .build();
    assertThat(
        toIpRangeSet(acl),
        equalTo(Optional.of(range("10.0.0.0", "10.0.0.4").union(range("10.0.0.6", "10.0.0.8")))));
  }

  @Test
  void testAclOfSetOperations() {
    IpSpace a = Prefix.parse("10.0.0.0/24").toIpSpace();
    IpSpace b = range("10.0.0.200", "10.0.1.50").toIpSpace();
    assertThat(
        toIpRangeSet(AclIpSpace.union(a, b)), equalTo(Optional.of(range("10.0.0.0", "10.0.1.50"))));
    assertThat(
        toIpRangeSet(AclIpSpace.intersection(a, b)),
        equalTo(Optional.of(range("10.0.0.200", "10.0.0.255"))));
    assertThat(
        toIpRangeSet(AclIpSpace.difference(a, b)),
        equalTo(Optional.of(range("10.0.0.0", "10.0.0.199"))));
    assertThat(
        toIpRangeSet(AclIpSpace.difference(a, b).complement()),
        equalTo(Optional.of(range("10.0.0.0", "10.0.0.199").complement())));
  }

  @Test
  void testAclNotEvaluated() {
    assertThat(
        toIpRangeSet(
            AclIpSpace.builder()
                .thenRejecting(NOT_A_PREFIX.toIpSpace())
                .thenPermitting(UniverseIpSpace.INSTANCE)
                .build()),
        equalTo(Optional.empty()));
    // among several lines with one action
    assertThat(
        toIpRangeSet(
            AclIpSpace.union(
                Ip.parse("1.1.1.1").toIpSpace(),
                new IpSpaceReference("name"),
                Ip.parse("2.2.2.2").toIpSpace())),
        equalTo(Optional.empty()));
  }

  /** Checks random ACLs, nested one level, against {@link IpSpace#containsIp} on each address. */
  @Test
  void testAclAgainstContainsIp() {
    long base = Ip.parse("10.0.0.0").asLong();
    int window = 32;
    Random random = new Random(49);
    for (int trial = 0; trial < 500; trial++) {
      IpSpace acl = randomAcl(random, base, window, 2);
      IpRangeSet ranges = toIpRangeSet(acl).get();
      for (int i = -1; i <= window; i++) {
        Ip ip = Ip.create(base + i);
        assertThat(
            "address " + ip + " of " + acl,
            ranges.containsIp(ip),
            equalTo(acl.containsIp(ip, ImmutableMap.of())));
      }
    }
  }

  private static IpSpace randomAcl(Random random, long base, int window, int depth) {
    List<AclIpSpaceLine> lines = new ArrayList<>();
    int count = 1 + random.nextInt(8);
    for (int i = 0; i < count; i++) {
      IpSpace space;
      switch (random.nextInt(depth > 0 ? 5 : 4)) {
        case 0 -> space = Ip.create(base + random.nextInt(window)).toIpSpace();
        case 1 -> {
          int length = 28 + random.nextInt(4);
          space = Prefix.create(Ip.create(base + random.nextInt(window)), length).toIpSpace();
        }
        case 2 -> {
          long low = base + random.nextInt(window);
          long high = Math.min(base + window - 1, low + random.nextInt(8));
          space = IpRangeSet.range(Ip.create(low), Ip.create(high)).toIpSpace();
        }
        case 3 ->
            space =
                IpWildcardSetIpSpace.builder()
                    .including(
                        IpWildcard.create(
                            Prefix.create(Ip.create(base + random.nextInt(window)), 28)))
                    .excluding(IpWildcard.create(Ip.create(base + random.nextInt(window))))
                    .build();
        default -> space = randomAcl(random, base, window, depth - 1);
      }
      lines.add(random.nextBoolean() ? AclIpSpaceLine.permit(space) : AclIpSpaceLine.reject(space));
    }
    return AclIpSpace.of(lines);
  }
}
