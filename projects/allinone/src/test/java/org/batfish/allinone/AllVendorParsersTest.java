package org.batfish.allinone;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;

import com.google.common.collect.ImmutableSet;
import java.util.Arrays;
import java.util.Set;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.vendor.VendorParsers;
import org.junit.jupiter.api.Test;

/**
 * Tests that {@code //projects/batfish}, from which the Batfish binary is built, has a parser for
 * every format that a vendor library parses.
 */
class AllVendorParsersTest {

  @Test
  void testFormatsWithParsers() {
    Set<ConfigurationFormat> withParser =
        Arrays.stream(ConfigurationFormat.values())
            .filter(format -> VendorParsers.forFormat(format).isPresent())
            .collect(ImmutableSet.toImmutableSet());

    // A missing format means its library is not in VENDOR_PARSERS of
    // //projects/batfish/src/main/java/org/batfish, or its parser lacks @AutoService.
    assertThat(
        withParser,
        equalTo(
            ImmutableSet.of(
                ConfigurationFormat.A10_ACOS,
                ConfigurationFormat.ARISTA,
                ConfigurationFormat.ARUBAOS,
                ConfigurationFormat.CADANT,
                ConfigurationFormat.CHECK_POINT_GATEWAY,
                ConfigurationFormat.CISCO_ASA,
                ConfigurationFormat.CISCO_IOS,
                ConfigurationFormat.CISCO_IOS_XR,
                ConfigurationFormat.CISCO_NX,
                ConfigurationFormat.CUMULUS_CONCATENATED,
                ConfigurationFormat.CUMULUS_NCLU,
                ConfigurationFormat.F5_BIGIP_STRUCTURED,
                ConfigurationFormat.FASTPATH,
                ConfigurationFormat.FLAT_JUNIPER,
                ConfigurationFormat.FORCE10,
                ConfigurationFormat.FORTIOS,
                ConfigurationFormat.FOUNDRY,
                ConfigurationFormat.JUNIPER,
                ConfigurationFormat.NOKIA_SROS,
                ConfigurationFormat.PALO_ALTO,
                ConfigurationFormat.PALO_ALTO_NESTED,
                ConfigurationFormat.SONIC)));
  }
}
