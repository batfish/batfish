package org.batfish.grammar.flatjuniper;

import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

import com.google.common.collect.ImmutableMap;
import java.io.File;
import java.io.IOException;
import javax.annotation.Nullable;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.Flow;
import org.batfish.datamodel.Interface;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.IpAccessList;
import org.batfish.datamodel.IpProtocol;
import org.batfish.datamodel.LineAction;
import org.batfish.main.Batfish;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests that the input filter of a Junos loopback applies to traffic addressed to the device. */
final class JunosLoopbackInputFilterTest {

  private static final String HOSTNAME = "junos-loopback-input-filter";

  @TempDir public File _folder;

  private Configuration _c;

  @BeforeEach
  void setUp() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    _c = batfish.loadConfigurations(batfish.getSnapshot()).get(HOSTNAME);
  }

  /** Returns whether {@code iface} accepts a flow through all of its incoming filters. */
  private boolean accepts(String iface, String srcIp, String dstIp) {
    Flow flow =
        Flow.builder()
            .setIngressNode(HOSTNAME)
            .setIngressInterface(iface)
            .setIpProtocol(IpProtocol.TCP)
            .setSrcIp(Ip.parse(srcIp))
            .setDstIp(Ip.parse(dstIp))
            .setSrcPort(50000)
            .setDstPort(179)
            .build();
    Interface i = _c.getAllInterfaces().get(iface);
    return permits(i.getIncomingFilter(), flow)
        && permits(i.getPostTransformationIncomingFilter(), flow);
  }

  private boolean permits(@Nullable IpAccessList acl, Flow flow) {
    return acl == null
        || acl.filter(flow, flow.getIngressInterface(), _c.getIpAccessLists(), ImmutableMap.of())
                .getAction()
            == LineAction.PERMIT;
  }

  @Test
  void testHostBoundTraffic() {
    // Any address of the routing instance, on any of its interfaces
    for (String dst : new String[] {"1.1.1.1", "10.0.0.1", "10.0.1.1"}) {
      assertThat(accepts("ge-0/0/0.0", "2.2.2.2", dst), equalTo(false));
      assertThat(accepts("ge-0/0/1.0", "2.2.2.2", dst), equalTo(false));
      assertThat(accepts("ge-0/0/0.0", "5.5.5.5", dst), equalTo(true));
    }
  }

  @Test
  void testInterfaceFilterStillApplies() {
    assertThat(accepts("ge-0/0/0.0", "4.4.4.4", "1.1.1.1"), equalTo(false));
    assertThat(accepts("ge-0/0/1.0", "4.4.4.4", "1.1.1.1"), equalTo(true));
  }

  @Test
  void testTransitTraffic() {
    assertThat(accepts("ge-0/0/0.0", "2.2.2.2", "8.8.8.8"), equalTo(true));
    assertThat(accepts("ge-0/0/0.0", "2.2.2.2", "10.0.1.2"), equalTo(true));
    // An address of another routing instance is not host-bound here
    assertThat(accepts("ge-0/0/0.0", "2.2.2.2", "10.0.2.1"), equalTo(true));
  }

  @Test
  void testRoutingInstance() {
    assertThat(accepts("ge-0/0/2.0", "3.3.3.3", "10.0.2.1"), equalTo(false));
    assertThat(accepts("ge-0/0/2.0", "3.3.3.3", "1.1.1.2"), equalTo(false));
    assertThat(accepts("ge-0/0/2.0", "2.2.2.2", "10.0.2.1"), equalTo(true));
    // VR2 has no loopback unit
    assertThat(
        _c.getAllInterfaces().get("ge-0/0/3.0").getPostTransformationIncomingFilter(), nullValue());
  }
}
