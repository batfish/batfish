package org.batfish.vendor;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.anEmptyMap;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import java.util.Set;
import org.batfish.datamodel.ConfigurationFormat;
import org.junit.jupiter.api.Test;

class VendorParsersTest {

  private static final class TestParser implements VendorParser {
    private final Set<ConfigurationFormat> _formats;

    TestParser(ConfigurationFormat... formats) {
      _formats = ImmutableSet.copyOf(formats);
    }

    @Override
    public Set<ConfigurationFormat> getFormats() {
      return _formats;
    }

    @Override
    public VendorConfiguration parse(VendorParseContext context) {
      throw new UnsupportedOperationException();
    }
  }

  @Test
  void testByFormat() {
    VendorParser juniper =
        new TestParser(ConfigurationFormat.JUNIPER, ConfigurationFormat.FLAT_JUNIPER);
    VendorParser arista = new TestParser(ConfigurationFormat.ARISTA);

    assertThat(
        VendorParsers.byFormat(ImmutableList.of(juniper, arista)),
        equalTo(
            ImmutableMap.of(
                ConfigurationFormat.JUNIPER,
                juniper,
                ConfigurationFormat.FLAT_JUNIPER,
                juniper,
                ConfigurationFormat.ARISTA,
                arista)));
  }

  @Test
  void testByFormatNoParsers() {
    assertThat(VendorParsers.byFormat(ImmutableList.of()), anEmptyMap());
  }

  @Test
  void testByFormatRejectsTwoParsersForOneFormat() {
    VendorParser first = new TestParser(ConfigurationFormat.ARISTA);
    VendorParser second = new TestParser(ConfigurationFormat.CISCO_IOS, ConfigurationFormat.ARISTA);

    IllegalStateException e =
        assertThrows(
            IllegalStateException.class,
            () -> VendorParsers.byFormat(ImmutableList.of(first, second)));
    assertThat(e.getMessage(), allOf(containsString("ARISTA"), containsString("TestParser")));
  }
}
