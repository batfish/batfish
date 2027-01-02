package org.batfish.representation.juniper;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;

import org.batfish.datamodel.EmptyIpSpace;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.Prefix6;
import org.junit.jupiter.api.Test;

final class PrefixListTest {
  @Test
  void testToIpSpace() {
    PrefixList pl = new PrefixList("name");
    // empty
    assertThat(pl.toIpSpace(), equalTo(EmptyIpSpace.INSTANCE));
    // v6 only
    pl.getPrefixes6().add(Prefix6.parse("2001:db8::/32"));
    assertThat(pl.toIpSpace(), equalTo(EmptyIpSpace.INSTANCE));
    // mixed
    pl.getPrefixes().add(Prefix.parse("1.2.3.4/24"));
    assertThat(pl.toIpSpace(), equalTo(Prefix.parse("1.2.3.4/24").toIpSpace()));
    // v4 only
    pl.getPrefixes6().clear();
    assertThat(pl.toIpSpace(), equalTo(Prefix.parse("1.2.3.4/24").toIpSpace()));
  }
}
