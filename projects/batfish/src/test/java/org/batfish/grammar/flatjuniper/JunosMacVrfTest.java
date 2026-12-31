package org.batfish.grammar.flatjuniper;

import static org.batfish.common.matchers.ParseWarningMatchers.isTodo;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasDefinedStructure;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasNumReferrers;
import static org.batfish.datamodel.matchers.ConvertConfigurationAnswerElementMatchers.hasReferencedStructure;
import static org.batfish.grammar.JunosGrammarTestUtils.getBatfish;
import static org.batfish.grammar.JunosGrammarTestUtils.getParseWarnings;
import static org.batfish.grammar.JunosGrammarTestUtils.getVendorConfiguration;
import static org.batfish.representation.juniper.JuniperStructureType.INTERFACE;
import static org.batfish.representation.juniper.JuniperStructureType.MAC_VRF_VLAN;
import static org.batfish.representation.juniper.JuniperStructureType.VLAN;
import static org.batfish.representation.juniper.JuniperStructureUsage.INTERFACE_VLAN;
import static org.batfish.representation.juniper.JuniperStructureUsage.MAC_VRF_VLAN_L3_INTERFACE;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;

import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedMap;
import java.io.File;
import java.io.IOException;
import java.util.Map;
import org.batfish.common.Warnings;
import org.batfish.datamodel.IntegerSpace;
import org.batfish.datamodel.Interface;
import org.batfish.datamodel.answers.ConvertConfigurationAnswerElement;
import org.batfish.main.Batfish;
import org.batfish.representation.juniper.JuniperConfiguration;
import org.batfish.representation.juniper.MacVrfServiceType;
import org.batfish.representation.juniper.MacVrfVlan;
import org.batfish.representation.juniper.RoutingInstance;
import org.batfish.representation.juniper.RoutingInstanceType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class JunosMacVrfTest {

  private static final String HOSTNAME = "mac-vrf";

  @TempDir public File _folder;

  @Test
  void testMacVrf() throws IOException {
    Batfish batfish = getBatfish(_folder, HOSTNAME);
    JuniperConfiguration configuration = getVendorConfiguration(batfish, HOSTNAME);
    RoutingInstance evpn = configuration.getMasterLogicalSystem().getRoutingInstances().get("EVPN");
    RoutingInstance vlanBased =
        configuration.getMasterLogicalSystem().getRoutingInstances().get("EVPN-VLAN");
    RoutingInstance vlanBundle =
        configuration.getMasterLogicalSystem().getRoutingInstances().get("EVPN-BUNDLE");

    assertThat(evpn.getInstanceType(), equalTo(RoutingInstanceType.MAC_VRF));
    assertThat(evpn.getMacVrfServiceType(), equalTo(MacVrfServiceType.VLAN_AWARE));
    assertThat(evpn.getMacVrfVlans(), hasKey("USERS"));
    MacVrfVlan users = evpn.getMacVrfVlans().get("USERS");
    assertThat(users.getDescription(), equalTo("User VLAN"));
    assertThat(users.getL3Interface(), equalTo("irb.10"));
    assertThat(users.getVlanId(), equalTo(10));
    assertThat(users.getVniId(), equalTo(10010));
    assertThat(vlanBased.getInstanceType(), equalTo(RoutingInstanceType.MAC_VRF));
    assertThat(vlanBased.getMacVrfServiceType(), equalTo(MacVrfServiceType.VLAN_BASED));
    assertThat(vlanBundle.getInstanceType(), equalTo(RoutingInstanceType.MAC_VRF));
    assertThat(vlanBundle.getMacVrfServiceType(), equalTo(MacVrfServiceType.VLAN_BUNDLE));

    assertThat(
        getParseWarnings(batfish, HOSTNAME),
        containsInAnyOrder(
            isTodo("instance-type mac-vrf"),
            isTodo("service-type vlan-aware"),
            isTodo("vxlan vni 10010"),
            isTodo("instance-type mac-vrf"),
            isTodo("service-type vlan-based"),
            isTodo("instance-type mac-vrf"),
            isTodo("service-type vlan-bundle")));

    assertThat(
        batfish
            .loadConfigurations(batfish.getSnapshot())
            .get(HOSTNAME)
            .getAllInterfaces()
            .get("irb.10")
            .getVlan(),
        equalTo(10));
    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    String filename = "configs/" + HOSTNAME;
    assertThat(ccae, hasDefinedStructure(filename, MAC_VRF_VLAN, "EVPN USERS"));
    assertThat(
        ccae, hasReferencedStructure(filename, INTERFACE, "irb.10", MAC_VRF_VLAN_L3_INTERFACE));
    assertThat(
        ccae.getWarnings().getOrDefault(HOSTNAME, new Warnings()).getRedFlagWarnings(), empty());
  }

  @Test
  void testVlanMembers() throws IOException {
    String hostname = "junos-mac-vrf-vlan-members";
    Batfish batfish = getBatfish(_folder, hostname);
    Map<String, Interface> interfaces =
        batfish.loadConfigurations(batfish.getSnapshot()).get(hostname).getAllInterfaces();

    assertThat(interfaces.get("ge-0/0/0.0").getAllowedVlans(), equalTo(IntegerSpace.of(900)));
    assertThat(interfaces.get("ge-0/0/1.0").getAccessVlan(), equalTo(900));
    assertThat(interfaces.get("ge-0/0/2.0").getAccessVlan(), equalTo(200));
    assertThat(interfaces.get("ge-0/0/3.0").getAccessVlan(), equalTo(100));
    assertThat(interfaces.get("ge-0/0/4.0").getAllowedVlans(), equalTo(IntegerSpace.EMPTY));
    assertThat(interfaces.get("ge-0/0/5.0").getAccessVlan(), equalTo(300));

    ConvertConfigurationAnswerElement ccae =
        batfish.loadConvertConfigurationAnswerElementOrReparse(batfish.getSnapshot());
    String filename = "configs/" + hostname;
    assertThat(ccae, hasNumReferrers(filename, MAC_VRF_VLAN, "MACVRF V900", 2));
    assertThat(ccae, hasNumReferrers(filename, MAC_VRF_VLAN, "MACVRF SHARED", 1));
    assertThat(ccae, hasNumReferrers(filename, MAC_VRF_VLAN, "MACVRF RANGED", 1));
    assertThat(ccae, hasNumReferrers(filename, MAC_VRF_VLAN, "LSVRF LSV", 1));
    assertThat(ccae, hasNumReferrers(filename, VLAN, "SHARED", 1));
    // Only the port outside the instance names an undefined VLAN
    assertThat(
        ccae.getUndefinedReferences().get(filename),
        equalTo(
            ImmutableSortedMap.of(
                VLAN.getDescription(),
                ImmutableSortedMap.of(
                    "V900",
                    ImmutableSortedMap.of(INTERFACE_VLAN.getDescription(), ImmutableSet.of(12))))));
  }
}
