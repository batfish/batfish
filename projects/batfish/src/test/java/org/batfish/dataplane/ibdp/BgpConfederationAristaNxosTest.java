package org.batfish.dataplane.ibdp;

import static org.batfish.datamodel.Configuration.DEFAULT_VRF_NAME;
import static org.batfish.datamodel.bgp.BgpTopologyUtils.ConfedSessionType.ACROSS_CONFED_BORDER;
import static org.batfish.datamodel.bgp.BgpTopologyUtils.ConfedSessionType.WITHIN_CONFED;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;

import com.google.common.graph.ValueGraph;
import java.io.File;
import java.io.IOException;
import java.util.List;
import org.batfish.datamodel.BgpPeerConfigId;
import org.batfish.datamodel.BgpSessionProperties;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.bgp.BgpTopologyUtils.ConfedSessionType;
import org.batfish.main.Batfish;
import org.batfish.main.BatfishTestUtils;
import org.batfish.main.TestrigText;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Arista and NX-OS confederation sessions (https://github.com/batfish/batfish/issues/10540).
 *
 * <p>Topology: a1 (Arista, sub-AS 65001) and n2 (NX-OS, sub-AS 65002) are members of confederation
 * 64510. x (IOS, AS 64496) peers with both at remote-as 64510.
 */
final class BgpConfederationAristaNxosTest {

  @TempDir public File _folder;

  /** The confederation types of the sessions from the given peer, one per established session. */
  private static List<ConfedSessionType> sessionTypes(
      ValueGraph<BgpPeerConfigId, BgpSessionProperties> bgpGraph,
      String hostname,
      Ip remotePeerIp) {
    BgpPeerConfigId peerId =
        new BgpPeerConfigId(hostname, DEFAULT_VRF_NAME, Prefix.create(remotePeerIp, 32), false);
    return bgpGraph.successors(peerId).stream()
        .map(remote -> bgpGraph.edgeValue(peerId, remote).get().getConfedSessionType())
        .toList();
  }

  @Test
  void testSessionsEstablished() throws IOException {
    String snapshotPath = "org/batfish/dataplane/ibdp/bgp-confederation-arista-nxos";
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder().setConfigurationFiles(snapshotPath, "a1", "n2", "x").build(),
            _folder);
    batfish.computeDataPlane(batfish.getSnapshot());
    ValueGraph<BgpPeerConfigId, BgpSessionProperties> bgpGraph =
        batfish.getTopologyProvider().getBgpTopology(batfish.getSnapshot()).getGraph();

    // Between member ASes of the confederation.
    assertThat(sessionTypes(bgpGraph, "a1", Ip.parse("10.0.12.1")), contains(WITHIN_CONFED));
    assertThat(sessionTypes(bgpGraph, "n2", Ip.parse("10.0.12.0")), contains(WITHIN_CONFED));

    // With an external peer at remote-as <confederation id>.
    assertThat(sessionTypes(bgpGraph, "a1", Ip.parse("10.0.13.1")), contains(ACROSS_CONFED_BORDER));
    assertThat(sessionTypes(bgpGraph, "x", Ip.parse("10.0.13.0")), contains(ACROSS_CONFED_BORDER));
    assertThat(sessionTypes(bgpGraph, "n2", Ip.parse("10.0.23.1")), contains(ACROSS_CONFED_BORDER));
    assertThat(sessionTypes(bgpGraph, "x", Ip.parse("10.0.23.0")), contains(ACROSS_CONFED_BORDER));
  }
}
