package org.batfish.representation.juniper;

import static org.batfish.representation.juniper.RegexCommunityMember.getUnintendedCommunityMatches;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.regex.Pattern;
import org.batfish.datamodel.bgp.community.Community;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.bgp.community.LargeCommunity;
import org.batfish.datamodel.bgp.community.StandardCommunity;
import org.batfish.datamodel.routing_policy.communities.CommunityContext;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchExprEvaluator;
import org.junit.jupiter.api.Test;

class RegexCommunityMemberTest {

  private static void assertMatches(String junosRegex, String community) {
    assertMatch(junosRegex, community, true);
  }

  private static void assertNoMatch(String junosRegex, String community) {
    assertMatch(junosRegex, community, false);
  }

  private static void assertMatch(String junosRegex, String community, boolean expected) {
    String javaRegex = new RegexCommunityMember(junosRegex).getJavaRegex();
    assertEquals(
        expected,
        Pattern.compile(javaRegex).matcher(community).find(),
        () ->
            String.format(
                "Junos regex %s (Java regex %s) should%s match %s",
                junosRegex, javaRegex, expected ? "" : " not", community));
  }

  /** Device results are from vJunos-router 25.4R1.12. */
  @Test
  void testLeadingStarMatchesWholeValue() {
    assertMatches("*:100", "65001:100");
    assertMatches("*:100", "1:100");
    assertNoMatch("*:100", "65001:1001");
    assertMatches("*:10", "65001:10");
    assertNoMatch("*:10", "65001:100");
    assertNoMatch("*:10", "1:100");
    assertMatches("*:*", "65001:100");
    assertMatches("*:100$", "65001:100");
    assertNoMatch("*:100$", "65001:1001");
    assertMatches("*:100|200", "1:200");
    assertNoMatch("*:100|200", "1:2000");
    // Written as .*, the regex is searched for anywhere
    assertMatches(".*:100", "65001:1001");
  }

  @Test
  void testStarAfterColon() {
    assertMatches("65001:*", "65001:100");
    assertMatches("^65001:*$", "65001:100");
    assertMatches("target:*:100", "target:65001:100");
    // Followed by something else, * repeats the colon
    assertNoMatch("65001:*0", "65001:100");
    assertNoMatch("65001:*0", "65001:10");
  }

  /**
   * Junos large-community regexes, matched against {@code GA:LD1:LD2}. Device results are from
   * vJunos-router 25.4R1.12.
   */
  @Test
  void testLargeCommunity() {
    assertMatches("large:*:*:*", "65000:1:2");
    assertMatches("large:*:*:*", "650:100:100");
    assertNoMatch("large:*:*:*", "65000:100");
    assertMatches("large:65000:*:*", "65000:10:20");
    assertNoMatch("large:65000:*:*", "65001:1:2");
    assertMatches("large:*:1:2", "65001:1:2");
    assertNoMatch("large:*:1:2", "65000:10:20");
    assertMatches("large:65000:*:2", "65000:1:2");
    assertNoMatch("large:65000:*:2", "65000:10:20");
    assertNoMatch("large:65000:*:2$", "65000:10:20");
    assertMatches("large:.*:1:2", "65001:1:2");
    assertMatches("large:65000:1.:2.", "65000:10:20");
    assertNoMatch("large:65000:1.:2.", "65000:1:2");
    assertNoMatch("large:65000:*0:2", "65000:1:2");
    assertNoMatch("large:65000:*0:2", "65000:10:20");
    assertMatches("large:65000:*:2|20", "65000:10:20");
    assertMatches("^large:65000:1:.*$", "65000:1:2");
    assertNoMatch("large:65000:1|10:5", "65000:1:2");
  }

  private static boolean matches(String junosRegex, Community community) {
    return new RegexCommunityMember(junosRegex)
        .toCommunityMatchExpr()
        .accept(new CommunityMatchExprEvaluator(CommunityContext.builder().build()), community);
  }

  /** {@code *} as both fields of a regex. Device results are from vJunos-router 25.4R1.12. */
  @Test
  void testToCommunityMatchExprWildcards() {
    ExtendedCommunity target = ExtendedCommunity.target(65000L, 100L);
    ExtendedCommunity target4Byte = ExtendedCommunity.target(655360L, 100L);
    ExtendedCommunity origin = ExtendedCommunity.of(0x0003, 65000L, 100L);
    StandardCommunity standard = StandardCommunity.of(65000, 100);
    LargeCommunity large = LargeCommunity.of(65000, 1, 2);

    for (String regex : new String[] {"target:*:*", "target:.*:.*", "^target:*:*$"}) {
      assertTrue(matches(regex, target), regex);
      assertTrue(matches(regex, target4Byte), regex);
      assertFalse(matches(regex, origin), regex);
      assertFalse(matches(regex, standard), regex);
      assertFalse(matches(regex, large), regex);
    }
    for (String regex : new String[] {"*:*", ".*:.*", "^.*:.*$"}) {
      assertTrue(matches(regex, target), regex);
      assertTrue(matches(regex, origin), regex);
      assertTrue(matches(regex, standard), regex);
      assertTrue(matches(regex, large), regex);
    }
  }

  /** A literal global administrator with any local administrator. */
  @Test
  void testToCommunityMatchExprRouteTargetGlobalAdministrator() {
    for (String regex : new String[] {"target:65000:*", "target:65000:.*", "^target:65000:*$"}) {
      assertTrue(matches(regex, ExtendedCommunity.target(65000L, 100L)), regex);
      assertTrue(matches(regex, ExtendedCommunity.target(65000L, 10L)), regex);
      assertFalse(matches(regex, ExtendedCommunity.target(65001L, 100L)), regex);
      assertFalse(matches(regex, ExtendedCommunity.target(655360L, 100L)), regex);
      assertFalse(matches(regex, ExtendedCommunity.of(0x0003, 65000L, 100L)), regex);
      assertFalse(matches(regex, StandardCommunity.of(65000, 100)), regex);
      assertFalse(matches(regex, LargeCommunity.of(65000, 1, 2)), regex);
    }
    // Junos prints an administrator above 65535 with a suffix, so it is not matched as a number.
    assertFalse(matches("target:655360:*", ExtendedCommunity.target(655360L, 100L)));
  }

  @Test
  void testIsRiskyCommunityRegex() {
    assertThat(getUnintendedCommunityMatches("^1:2$"), empty());
    assertThat(getUnintendedCommunityMatches("12345:23456"), empty());
    assertThat(getUnintendedCommunityMatches(".....:....."), empty());
    assertThat(getUnintendedCommunityMatches(".*:.*"), empty());
    assertThat(getUnintendedCommunityMatches("*:*"), empty());
    assertThat(getUnintendedCommunityMatches("12345:*"), empty());
    assertThat(getUnintendedCommunityMatches("*:12345"), empty());
    assertThat(getUnintendedCommunityMatches("*:100"), empty());
    assertThat(getUnintendedCommunityMatches("*:100$"), empty());
    assertThat(getUnintendedCommunityMatches("[0-9]*:[0-9]*"), empty());
    assertThat(getUnintendedCommunityMatches("[0-9]+:[0-9]+"), empty());
    assertThat(getUnintendedCommunityMatches("[0-9]{5}:[0-9]{5}"), empty());
    assertThat(getUnintendedCommunityMatches("12345:6..$"), empty());
    assertThat(getUnintendedCommunityMatches("12345:4{5}"), empty());
    assertThat(getUnintendedCommunityMatches("12345:[67]...."), empty());

    assertThat(getUnintendedCommunityMatches("123:4"), contains("1123:4", "123:40"));
    assertThat(getUnintendedCommunityMatches("^123:4"), contains("123:40"));
    assertThat(getUnintendedCommunityMatches("123:4$"), contains("1123:4"));
    assertThat(getUnintendedCommunityMatches("12345:5[12][34]"), contains("12345:5130"));
    assertThat(getUnintendedCommunityMatches("12345:"), contains("12345:0"));
  }

  /**
   * The dk.brics RegExp syntax reserves chars (e.g., {@code <>~&#@"}) that have no special meaning
   * in Java regex. Such chars must be escaped before passing to dk.brics so analysis doesn't crash.
   * The chars themselves can never appear in a real BGP community (digits and {@code :} only), so
   * any regex containing them as literals matches nothing valid; analysis still proceeds on the
   * surrounding parts of the regex.
   *
   * <p>Verified on vJunos 25.4R1.12 that {@code set policy-options community FOO members
   * "12345<?:1"} (quoted or unquoted) is accepted by the CLI and passes {@code commit check}, so
   * Batfish must handle it.
   */
  @Test
  void testDkBricsReservedCharsDoNotCrash() {
    // 12345<?:1 is literal "12345", optional "<", then ":1" — analysis suggests "12345:10" which
    // is reasonable: the regex matches both "12345:1" and "12345<:1" and can extend at the end.
    assertThat(getUnintendedCommunityMatches("12345<?:1"), contains("12345:10"));
    // Each of these chars is literal in Java regex but special in dk.brics; escaping prevents the
    // crash. Returns empty because the literal char rules out matching any standard community.
    assertThat(getUnintendedCommunityMatches("123<:456"), empty());
    assertThat(getUnintendedCommunityMatches("123~:456"), empty());
    assertThat(getUnintendedCommunityMatches("123&:456"), empty());
    assertThat(getUnintendedCommunityMatches("123@:456"), empty());
    assertThat(getUnintendedCommunityMatches("123#:456"), empty());
    assertThat(getUnintendedCommunityMatches("123\":456"), empty());
  }
}
