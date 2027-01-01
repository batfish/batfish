package org.batfish.dataplane;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.EvpnType5Route;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.bgp.community.Community;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.bgp.community.StandardCommunity;
import org.batfish.dataplane.ibdp.IncrementalDataPlane;
import org.batfish.main.Batfish;
import org.batfish.main.BatfishTestUtils;
import org.batfish.main.TestrigText;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests the EVPN type 5 routes a Junos routing instance with {@code vrf-export} originates. */
class JunosEvpnType5VrfExportTest {

  private static final String TESTRIG =
      "org/batfish/dataplane/testrigs/junos-evpn-type5-vrf-export";

  @TempDir public java.io.File _folder;

  @Test
  void testVrfExport() throws IOException {
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            TestrigText.builder()
                .setConfigurationFiles(TESTRIG, ImmutableList.of("pe1", "pe2", "ce1"))
                .build(),
            _folder);
    batfish.computeDataPlane(batfish.getSnapshot());
    IncrementalDataPlane dp = (IncrementalDataPlane) batfish.loadDataPlane(batfish.getSnapshot());

    Map<Prefix, Set<Community>> received =
        dp.getEvpnRoutes().get("pe2", Configuration.DEFAULT_VRF_NAME).stream()
            .filter(r -> r instanceof EvpnType5Route)
            .collect(
                ImmutableMap.toImmutableMap(
                    r -> r.getNetwork(), r -> r.getCommunities().getCommunities()));

    assertThat(
        received,
        equalTo(
            ImmutableMap.<Prefix, Set<Community>>of(
                // Static route, accepted by `from protocol static`. 10.1.2.0/24 is rejected.
                Prefix.parse("10.1.1.0/24"),
                ImmutableSet.of(ExtendedCommunity.target(65000, 1)),
                // Route learned from the eBGP neighbor, accepted by `from protocol bgp`.
                Prefix.parse("10.9.0.0/24"),
                ImmutableSet.of(
                    ExtendedCommunity.target(65000, 1), StandardCommunity.of(65000, 100)),
                // The second policy of the chain. The vrf-target target is not attached.
                Prefix.parse("10.2.1.0/24"),
                ImmutableSet.of(ExtendedCommunity.target(65000, 22)),
                // A policy that adds no route target
                Prefix.parse("10.3.1.0/24"),
                ImmutableSet.of(),
                // vrf-export without vrf-target
                Prefix.parse("10.4.1.0/24"),
                ImmutableSet.of(ExtendedCommunity.target(65000, 4)))));
  }
}
