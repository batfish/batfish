package org.batfish.representation.juniper;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;

import com.google.common.testing.EqualsTester;
import java.util.ArrayList;
import java.util.List;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.routing_policy.statement.Statement;
import org.junit.jupiter.api.Test;

final class PsThenNextHopIp6Test {

  @Test
  void testApplyTo() {
    PsThenNextHopIp6 then = new PsThenNextHopIp6(Ip6.parse("2001:db8::1"));
    List<Statement> statements = new ArrayList<>();

    then.applyTo(
        statements,
        new JuniperConfiguration(),
        new Configuration("c", ConfigurationFormat.FLAT_JUNIPER),
        new Warnings());

    assertThat(then.getNextHopIp(), equalTo(Ip6.parse("2001:db8::1")));
    assertThat(statements, empty());
  }

  @Test
  void testEquals() {
    PsThenNextHopIp6 then = new PsThenNextHopIp6(Ip6.parse("2001:db8::1"));
    new EqualsTester()
        .addEqualityGroup(then, then, new PsThenNextHopIp6(Ip6.parse("2001:db8::1")))
        .addEqualityGroup(new PsThenNextHopIp6(Ip6.parse("2001:db8::2")))
        .testEquals();
  }
}
