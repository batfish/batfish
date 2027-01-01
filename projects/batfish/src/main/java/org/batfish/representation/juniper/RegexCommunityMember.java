package org.batfish.representation.juniper;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;
import com.google.common.base.MoreObjects;
import com.google.common.collect.ImmutableList;
import dk.brics.automaton.Automaton;
import dk.brics.automaton.RegExp;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.bgp.community.Community;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.routing_policy.communities.AllExtendedCommunities;
import org.batfish.datamodel.routing_policy.communities.ColonSeparatedRendering;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchAll;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchAny;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchExpr;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchRegex;
import org.batfish.datamodel.routing_policy.communities.ExtendedCommunityGlobalAdministratorMatch;
import org.batfish.datamodel.routing_policy.communities.RouteTargetExtendedCommunities;
import org.batfish.datamodel.routing_policy.expr.IntComparator;
import org.batfish.datamodel.routing_policy.expr.LiteralLong;
import org.batfish.datamodel.routing_policy.expr.LongComparison;

/** A {@link CommunityMember} representing a regex match condition for a {@link Community}. */
@ParametersAreNonnullByDefault
public final class RegexCommunityMember implements CommunityMember {
  private static final LoadingCache<String, List<String>> REGEX_CACHE =
      Caffeine.newBuilder()
          .maximumSize(2048)
          .build(RegexCommunityMember::getUnintendedCommunityMatchesImpl);

  /**
   * Converts a Junos community regex to a Java regex to be searched for in the community string,
   * which for a large community is {@code GA:LD1:LD2}, without the {@code large:} prefix.
   *
   * <p>A standalone {@code *} stands for any value in Junos:
   *
   * <ul>
   *   <li>Before the colon, the rest of the regex must match the whole of the rest of the
   *       community: {@code *:10} matches 65001:10 but not 65001:100. This is unlike {@code .*:10}.
   *   <li>After the colon, {@code 65001:*} matches any value.
   * </ul>
   *
   * <p>A {@code *} followed by anything else after a colon, as in {@code 65001:*0}, is a POSIX
   * repetition of the colon.
   *
   * <p>TODO: this likely needs more work for regexes over extended communities or malformed
   * regexes.
   *
   * <p>See <a
   * href="https://www.juniper.net/documentation/us/en/software/junos/routing-policy/topics/concept/policy-bgp-communities-extended-communities-evaluation-in-routing-policy-match-conditions.html">Junos
   * documentation</a>}
   */
  private static String communityRegexToJavaRegex(String regex) {
    Matcher large = LARGE_REGEX.matcher(regex);
    if (large.matches()) {
      return largeCommunityRegexToJavaRegex(large);
    }
    String out = STANDALONE_STAR_AFTER_COLON.matcher(regex).replaceAll(":.*");
    if (out.startsWith("*:")) {
      String value = out.substring("*:".length());
      if (value.endsWith("$")) {
        value = value.substring(0, value.length() - 1);
      }
      if (value.contains("|")) {
        value = "(" + value + ")";
      }
      return "^[0-9]*:" + value + "$";
    }
    return out.replaceFirst("^\\*", ".*");
  }

  /**
   * Converts a match of {@link #LARGE_REGEX}. A standalone {@code *} stands for one field, and the
   * fields after it must match whole: {@code large:65000:*:2} does not match 65000:10:20. Without
   * one, the regex is searched for anywhere.
   *
   * <p>A field that is otherwise a {@code *} repetition of the colon, as in {@code
   * large:65000:*0:2}, is left unconverted and so matches nothing.
   */
  private static String largeCommunityRegexToJavaRegex(Matcher large) {
    String[] fields = {large.group("ga"), large.group("ld1"), large.group("ld2")};
    boolean anchorEnd = false;
    if (fields[2].endsWith("$")) {
      fields[2] = fields[2].substring(0, fields[2].length() - 1);
      anchorEnd = true;
    }
    for (int i = 0; i < fields.length; i++) {
      if (fields[i].equals("*")) {
        fields[i] = "[0-9]+";
        anchorEnd |= i < fields.length - 1;
      } else if (fields[i].startsWith("*")) {
        return large.group();
      } else if (fields[i].contains("|")) {
        fields[i] = "(" + fields[i] + ")";
      }
    }
    return large.group("start") + String.join(":", fields) + (anchorEnd ? "$" : "");
  }

  /** A regex over large communities: {@code large:GA:LD1:LD2}. */
  private static final Pattern LARGE_REGEX =
      Pattern.compile("(?<start>\\^?)large:(?<ga>[^:]+):(?<ld1>[^:]+):(?<ld2>[^:]+)");

  private static final Pattern STANDALONE_STAR_AFTER_COLON = Pattern.compile(":\\*(?=$|[$|):])");

  /**
   * Returns a list of {@link Community} literals that may be unintended matches for the given
   * regex. The definition of "unintended" is if it matches the given regex, but does not match if
   * the regex is limited with {@code ^} and {@code $}.
   *
   * <p>Note that in modern Junos releases, you do not need to truncate "longest possible" matches
   * like {@code 11111:*} because there is no standard-community that starts with 6 digits. So we
   * must constrain to regex-type-specific regexes.
   *
   * <p>TODO: this function currently handles only standard community regexes.
   *
   * <p>See <a
   * href="https://www.juniper.net/documentation/us/en/software/junos/routing-policy/topics/concept/policy-bgp-communities-extended-communities-evaluation-in-routing-policy-match-conditions.html">Junos
   * documentation</a>}
   */
  public static List<String> getUnintendedCommunityMatches(String junosRegex) {
    return REGEX_CACHE.get(junosRegex);
  }

  /**
   * Characters that have no special meaning in Java regex but are reserved in dk.brics automaton's
   * {@link RegExp} syntax (e.g., {@code <0-65535>} for numeric ranges, {@code ~} for complement,
   * {@code &} for intersection, {@code @} for any string, {@code #} for empty language, {@code "}
   * for literal strings). Escape these when feeding a Java-regex-like pattern to dk.brics so that
   * they are treated as literals — matching what {@link java.util.regex.Pattern} does at runtime.
   */
  private static final Pattern DK_BRICS_SPECIAL_CHARS = Pattern.compile("([<>~&@#\"])");

  private static String escapeForDkBrics(String javaRegex) {
    return DK_BRICS_SPECIAL_CHARS.matcher(javaRegex).replaceAll("\\\\$1");
  }

  private static List<String> getUnintendedCommunityMatchesImpl(String junosRegex) {
    if (junosRegex.split(":", -1).length != 2) {
      return ImmutableList.of();
    }
    String javaRegex = communityRegexToJavaRegex(junosRegex);

    // In Junos, a valid standard community regex is u16:u16.
    //
    // Note: this assumes a user doesn't do something like [community FOO members "no-ex.ort"]
    // to turn a well-known community into a regex. It may not work anyway, but we haven't tested
    // it. There's no good reason for this to happen, as community matches can mix regexes and
    // literals, unlike many Cisco-style platforms.
    String u16 = "((0|[1-9][0-9]*)&<0-65535>)";
    // The user's regex may already have ^$, but we will unconditionally append them. Therefore, we
    // must permit ^^ and $$. The automaton library does not implement ^ and $ as start/stop.
    Automaton valid = new RegExp("^^" + u16 + ":" + u16 + "$$").toAutomaton();

    // This replacement is necessary because otherwise something like .....:..... will be treated as
    // allowing shorter communities such as 1:2 by matching, e.g., xx^^1:2$$xx. Make the . only
    // match numbers to disallow this. This stems from the lack of ^$ support.
    String regex = escapeForDkBrics(javaRegex.replaceAll("\\.", "[0-9]"));

    RegExp r = new RegExp(".*" + regex + ".*");
    RegExp rClipped = new RegExp("^?^" + regex + "$$?");
    Automaton validR = r.toAutomaton().intersection(valid);
    Automaton validClipped = rClipped.toAutomaton().intersection(valid);
    if (validR.equals(validClipped)) {
      return ImmutableList.of();
    }
    Automaton exampleExtendingFront =
        new RegExp(".*" + regex + "$.*").toAutomaton().intersection(valid).minus(validClipped);
    Automaton exampleExtendingEnd =
        new RegExp(".*^" + regex + ".*").toAutomaton().intersection(valid).minus(validClipped);
    List<String> examples = new LinkedList<>();
    if (!exampleExtendingFront.minus(validClipped).isEmpty()) {
      String example = exampleExtendingFront.getShortestExample(true);
      assert example.startsWith("^^") && example.endsWith("$$");
      examples.add(example.substring(2, example.length() - 2));
    }
    if (!exampleExtendingEnd.minus(validClipped).isEmpty()) {
      String example = exampleExtendingEnd.getShortestExample(true);
      assert example.startsWith("^^") && example.endsWith("$$");
      examples.add(example.substring(2, example.length() - 2));
    }
    return examples;
  }

  /**
   * Returns a {@link CommunityMatchExpr} matching the individual communities that this regex
   * matches.
   */
  @Nonnull
  CommunityMatchExpr toCommunityMatchExpr() {
    if (matchesAnyRouteTarget()) {
      return RouteTargetExtendedCommunities.instance();
    }
    Optional<Long> routeTargetAdministrator = getRouteTargetAdministrator();
    if (routeTargetAdministrator.isPresent()) {
      return CommunityMatchAll.matchAll(
          ImmutableList.of(
              RouteTargetExtendedCommunities.instance(),
              new ExtendedCommunityGlobalAdministratorMatch(
                  new LongComparison(
                      IntComparator.EQ, new LiteralLong(routeTargetAdministrator.get())))));
    }
    CommunityMatchExpr match =
        new CommunityMatchRegex(ColonSeparatedRendering.instance(), getJavaRegex());
    if (ANY_COMMUNITY.matcher(_regex).matches()) {
      // The regex finds nothing in an extended community, which has an empty rendering.
      return CommunityMatchAny.matchAny(ImmutableList.of(match, AllExtendedCommunities.instance()));
    }
    return match;
  }

  /**
   * Whether this regex matches {@code community} as one of the route target regexes that are
   * converted without the community string: those of {@link #matchesAnyRouteTarget} and {@link
   * #getRouteTargetAdministrator}.
   */
  boolean matchesRouteTarget(ExtendedCommunity community) {
    if (!community.isRouteTarget()) {
      return false;
    }
    return matchesAnyRouteTarget()
        || getRouteTargetAdministrator()
            .map(ga -> ga == community.getGlobalAdministrator())
            .orElse(false);
  }

  /** Whether this regex is {@code target:*:*}, or the same written with {@code .*}. */
  private boolean matchesAnyRouteTarget() {
    return ANY_ROUTE_TARGET.matcher(_regex).matches();
  }

  /**
   * The global administrator if this regex is {@code target:GA:*}, or the same written with {@code
   * .*}, for a literal 2-byte {@code GA}. Junos rejects a larger one at commit without the {@code
   * L} suffix.
   *
   * <p>Junos matches the administrator as printed, so {@code target:65000:*} does not match {@code
   * target:65000L:100} or {@code target:0.0.253.232:100}. The conversion of this regex matches
   * both, because no {@link CommunityMatchExpr} tests the type of an extended community.
   */
  private @Nonnull Optional<Long> getRouteTargetAdministrator() {
    Matcher m = ROUTE_TARGET_ADMINISTRATOR.matcher(_regex);
    if (!m.matches()) {
      return Optional.empty();
    }
    long ga = Long.parseLong(m.group("ga"));
    return ga <= 0xFFFF ? Optional.of(ga) : Optional.empty();
  }

  /** A regex without a type, with any value in both fields. */
  private static final Pattern ANY_COMMUNITY = Pattern.compile("\\^?(\\*|\\.\\*):(\\*|\\.\\*)\\$?");

  private static final Pattern ANY_ROUTE_TARGET =
      Pattern.compile("\\^?target:(\\*|\\.\\*):(\\*|\\.\\*)\\$?");

  private static final Pattern ROUTE_TARGET_ADMINISTRATOR =
      Pattern.compile("\\^?target:(?<ga>0|[1-9][0-9]{0,4}):(\\*|\\.\\*)\\$?");

  public RegexCommunityMember(String regex) {
    _regex = regex;
  }

  @Override
  public <T> T accept(CommunityMemberVisitor<T> visitor) {
    return visitor.visitRegexCommunityMember(this);
  }

  /**
   * The raw text of the regex in Junos syntax.
   *
   * @see #getJavaRegex()
   */
  public @Nonnull String getRegex() {
    return _regex;
  }

  /**
   * A representation of this regex that can be used in Java to match against community strings.
   *
   * @see #getRegex()
   */
  public @Nonnull String getJavaRegex() {
    return communityRegexToJavaRegex(_regex);
  }

  private final @Nonnull String _regex;

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof RegexCommunityMember rcm)) {
      return false;
    }
    return _regex.equals(rcm._regex);
  }

  @Override
  public int hashCode() {
    return _regex.hashCode();
  }

  @Override
  public String toString() {
    return MoreObjects.toStringHelper(this).add("regex", _regex).toString();
  }
}
