package org.batfish.representation.juniper;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;

import org.batfish.common.Warnings;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.RouteFilterLine;
import org.batfish.datamodel.SubRange;
import org.batfish.representation.juniper.PsFromPrefixListFilter.MatchType;
import org.junit.jupiter.api.Test;

class PsFromPrefixListFilterTest {

  private static final Prefix HOST = Prefix.parse("1.2.3.4/32");
  private static final Prefix NETWORK = Prefix.parse("2.0.0.0/8");

  private static JuniperConfiguration configurationWithList() {
    PrefixList pl = new PrefixList("pl");
    pl.getPrefixes().add(HOST);
    pl.getPrefixes().add(NETWORK);
    JuniperConfiguration jc = new JuniperConfiguration();
    jc.getMasterLogicalSystem().getPrefixLists().put(pl.getName(), pl);
    return jc;
  }

  private static RouteFilterLine permit(Prefix prefix, int min, int max) {
    return new RouteFilterLine(LineAction.PERMIT, prefix, new SubRange(min, max));
  }

  @Test
  void testToEntries() {
    JuniperConfiguration jc = configurationWithList();

    assertThat(
        new PsFromPrefixListFilter("pl", MatchType.EXACT)
            .toEntries(jc, new Warnings()).stream()
                .flatMap(entry -> entry.matches().stream())
                .toList(),
        contains(permit(HOST, 32, 32), permit(NETWORK, 8, 8)));
    // A host prefix has nothing longer, but keeps its place in the lookup.
    var longer = new PsFromPrefixListFilter("pl", MatchType.LONGER).toEntries(jc, new Warnings());
    assertThat(longer.get(0).lookupPrefix(), equalTo(HOST));
    assertThat(longer.get(0).matches(), empty());
    assertThat(longer.get(1).matches(), contains(permit(NETWORK, 9, 32)));
    assertThat(
        new PsFromPrefixListFilter("pl", MatchType.ORLONGER)
            .toEntries(jc, new Warnings()).stream()
                .flatMap(entry -> entry.matches().stream())
                .toList(),
        contains(permit(HOST, 32, 32), permit(NETWORK, 8, 32)));
  }

  @Test
  void testUndefinedAndEmptyList() {
    JuniperConfiguration jc = new JuniperConfiguration();
    jc.getMasterLogicalSystem().getPrefixLists().put("empty", new PrefixList("empty"));
    Warnings warnings = new Warnings(true, true, true);

    assertThat(
        new PsFromPrefixListFilter("undefined", MatchType.EXACT).toEntries(jc, warnings), empty());
    assertThat(
        new PsFromPrefixListFilter("empty", MatchType.EXACT).toEntries(jc, warnings), empty());
    assertThat(
        warnings.getRedFlagWarnings().stream().map(w -> w.getText()).toList(),
        containsInAnyOrder(
            "Reference to undefined prefix-list: \"undefined\"", "Empty prefix-list: \"empty\""));
  }
}
