package org.batfish.dataplane.ibdp;

import static org.batfish.datamodel.Configuration.DEFAULT_VRF_NAME;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.graph.ValueGraph;
import java.io.File;
import java.io.IOException;
import org.batfish.datamodel.BgpPeerConfigId;
import org.batfish.datamodel.BgpSessionProperties;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.Prefix;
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

  private static boolean isSessionEstablished(Batfish batfish, String hostname, Ip remotePeerIp) {
    ValueGraph<BgpPeerConfigId, BgpSessionProperties> bgpGraph =
        batfish.getTopologyProvider().getBgpTopology(batfish.getSnapshot()).getGraph();
    BgpPeerConfigId peerId =
        new BgpPeerConfigId(hostname, DEFAULT_VRF_NAME, Prefix.create(remotePeerIp, 32), false);
    return bgpGraph.degree(peerId) > 0;
  }

  @Test
  void testSessionsEstablished() throws IOException {
    String snapshotPath = "org/batfish/dataplane/ibdp/bgp-confederation-arista-nxos";
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder().setConfigurationFiles(snapshotPath, "a1", "n2", "x").build(),
            _folder);
    batfish.computeDataPlane(batfish.getSnapshot());

    // Between member ASes of the confederation.
    assertTrue(isSessionEstablished(batfish, "a1", Ip.parse("10.0.12.1")));
    assertTrue(isSessionEstablished(batfish, "n2", Ip.parse("10.0.12.0")));

    // With an external peer at remote-as <confederation id>.
    assertTrue(isSessionEstablished(batfish, "a1", Ip.parse("10.0.13.1")));
    assertTrue(isSessionEstablished(batfish, "x", Ip.parse("10.0.13.0")));
    assertTrue(isSessionEstablished(batfish, "n2", Ip.parse("10.0.23.1")));
    assertTrue(isSessionEstablished(batfish, "x", Ip.parse("10.0.23.0")));
  }
}
