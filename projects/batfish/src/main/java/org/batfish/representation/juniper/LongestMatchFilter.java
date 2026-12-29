package org.batfish.representation.juniper;

import com.google.common.collect.ImmutableList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.RouteFilterLine;
import org.batfish.datamodel.SubRange;

/**
 * The Junos longest-match lookup over the {@code route-filter} and {@code prefix-list-filter}
 * statements of a term.
 *
 * <p>The longest lookup prefix that contains a route is the only one considered. Its entries are
 * tried in order, and if none of their match types match, the lookup does not fall back to a
 * shorter prefix.
 */
@ParametersAreNonnullByDefault
final class LongestMatchFilter {

  /**
   * One prefix of a filter statement: the prefix used for the lookup, the routes its match type
   * matches, and the statement's actions. Entries of one statement share its {@link PsThens}.
   */
  record Entry(Prefix lookupPrefix, List<RouteFilterLine> matches, PsThens thens) {}

  /**
   * Returns lines that permit exactly the routes for which the lookup chooses an entry satisfying
   * {@code selected}.
   */
  static @Nonnull List<RouteFilterLine> toRouteFilterLines(
      List<Entry> entries, Predicate<Entry> selected) {
    Map<Prefix, ImmutableList.Builder<Entry>> byPrefix = new LinkedHashMap<>();
    for (Entry entry : entries) {
      byPrefix.computeIfAbsent(entry.lookupPrefix(), p -> ImmutableList.builder()).add(entry);
    }
    ImmutableList.Builder<RouteFilterLine> lines = ImmutableList.builder();
    byPrefix.keySet().stream()
        .sorted(Comparator.comparingInt(Prefix::getPrefixLength).reversed())
        .forEach(prefix -> {
          List<Entry> group = byPrefix.get(prefix).build();
          int lastSelected = -1;
          for (int i = 0; i < group.size(); i++) {
            if (selected.test(group.get(i))) {
              lastSelected = i;
            }
          }
          for (int i = 0; i < group.size(); i++) {
            Entry entry = group.get(i);
            if (selected.test(entry)) {
              lines.addAll(entry.matches());
            } else if (i < lastSelected) {
              entry.matches().forEach(match -> lines.add(deny(match)));
            }
          }
          // Block fallback to a selected entry with a shorter lookup prefix.
          if (entries.stream()
              .anyMatch(other ->
                  selected.test(other)
                      && other.lookupPrefix().getPrefixLength() < prefix.getPrefixLength()
                      && other.lookupPrefix().containsPrefix(prefix))) {
            lines.add(
                new RouteFilterLine(
                    LineAction.DENY,
                    prefix,
                    new SubRange(prefix.getPrefixLength(), Prefix.MAX_PREFIX_LENGTH)));
          }
        });
    List<RouteFilterLine> result = lines.build();
    if (result.stream().allMatch(line -> line.getAction() == LineAction.PERMIT)) {
      // Order does not matter, so keep the configured order.
      return entries.stream()
          .filter(selected)
          .flatMap(entry -> entry.matches().stream())
          .collect(ImmutableList.toImmutableList());
    }
    return result;
  }

  private static RouteFilterLine deny(RouteFilterLine line) {
    return new RouteFilterLine(LineAction.DENY, line.getIpWildcard(), line.getLengthRange());
  }

  private LongestMatchFilter() {}
}
