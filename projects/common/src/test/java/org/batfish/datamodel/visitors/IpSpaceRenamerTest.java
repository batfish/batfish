package org.batfish.datamodel.visitors;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;

import com.google.common.collect.ImmutableMap;
import org.batfish.datamodel.AclIpSpace;
import org.batfish.datamodel.EmptyIpSpace;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.IpIpSpace;
import org.batfish.datamodel.IpRangeSet;
import org.batfish.datamodel.IpSpace;
import org.batfish.datamodel.IpSpaceReference;
import org.batfish.datamodel.IpWildcard;
import org.batfish.datamodel.IpWildcardIpSpace;
import org.batfish.datamodel.IpWildcardSetIpSpace;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.UniverseIpSpace;
import org.junit.jupiter.api.Test;

class IpSpaceRenamerTest {
  private static final String FOO = "foo";
  private static final IpSpaceReference FOO_REFERENCE = new IpSpaceReference(FOO);

  private static final String BAR = "bar";
  private static final IpSpaceReference BAR_REFERENCE = new IpSpaceReference(BAR);

  private static final IpIpSpace IP_IP_SPACE = Ip.parse("1.1.1.1").toIpSpace();

  private static final IpSpaceRenamer RENAMER = new IpSpaceRenamer(ImmutableMap.of(FOO, BAR)::get);
  private static final IpSpace PREFIX_IP_SPACE = Prefix.parse("1.0.0.0/8").toIpSpace();
  private static final IpSpace IP_RANGE_SET_IP_SPACE =
      IpRangeSet.range(Ip.parse("1.1.1.1"), Ip.parse("1.1.1.9")).toIpSpace();
  private static final IpWildcardIpSpace IP_WILDCARD_IP_SPACE =
      IpWildcard.parse("1.2.0.0/16").toIpSpace();
  private static final IpWildcardSetIpSpace IP_WILDCARD_SET_IP_SPACE =
      IpWildcardSetIpSpace.builder()
          .including(IpWildcard.parse("1.2.3.4"))
          .excluding(IpWildcard.parse("5.6.7.8"))
          .build();

  @Test
  void testIdentities() {
    assertThat(RENAMER.apply(UniverseIpSpace.INSTANCE), equalTo(UniverseIpSpace.INSTANCE));
    assertThat(RENAMER.apply(EmptyIpSpace.INSTANCE), equalTo(EmptyIpSpace.INSTANCE));
    assertThat(RENAMER.apply(IP_IP_SPACE), equalTo(IP_IP_SPACE));
    assertThat(RENAMER.apply(IP_RANGE_SET_IP_SPACE), equalTo(IP_RANGE_SET_IP_SPACE));
    assertThat(RENAMER.apply(PREFIX_IP_SPACE), equalTo(PREFIX_IP_SPACE));
    assertThat(RENAMER.apply(IP_WILDCARD_IP_SPACE), equalTo(IP_WILDCARD_IP_SPACE));
    assertThat(RENAMER.apply(IP_WILDCARD_SET_IP_SPACE), equalTo(IP_WILDCARD_SET_IP_SPACE));
  }

  @Test
  void testIpSpaceReference() {
    assertThat(RENAMER.apply(FOO_REFERENCE), equalTo(BAR_REFERENCE));
  }

  @Test
  void testAclIpSpace() {
    IpSpace input =
        AclIpSpace.builder()
            .thenPermitting(IP_IP_SPACE)
            .thenRejecting(PREFIX_IP_SPACE)
            .thenPermitting(FOO_REFERENCE)
            .thenRejecting(IP_WILDCARD_IP_SPACE)
            .thenPermitting(IP_WILDCARD_SET_IP_SPACE)
            .build();
    IpSpace output =
        AclIpSpace.builder()
            .thenPermitting(IP_IP_SPACE)
            .thenRejecting(PREFIX_IP_SPACE)
            .thenPermitting(BAR_REFERENCE)
            .thenRejecting(IP_WILDCARD_IP_SPACE)
            .thenPermitting(IP_WILDCARD_SET_IP_SPACE)
            .build();
    assertThat(RENAMER.apply(input), equalTo(output));
  }
}
