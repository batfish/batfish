package org.batfish.representation.juniper;

import com.google.common.collect.ImmutableList;
import java.io.Serializable;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.common.Warnings;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.RouteFilterLine;
import org.batfish.datamodel.SubRange;

/** Represents a "from prefix-list-filter PREFIX_LIST_NAME MATCH_TYPE" line in a {@link PsTerm} */
@ParametersAreNonnullByDefault
public final class PsFromPrefixListFilter implements Serializable {

  public enum MatchType {
    EXACT,
    LONGER,
    ORLONGER
  }

  private final @Nonnull String _prefixList;
  private final @Nonnull MatchType _matchType;
  private final @Nonnull PsThens _thens;

  public PsFromPrefixListFilter(String prefixList, MatchType matchType) {
    _prefixList = prefixList;
    _matchType = matchType;
    _thens = new PsThens();
  }

  public @Nonnull String getPrefixList() {
    return _prefixList;
  }

  public @Nonnull MatchType getMatchType() {
    return _matchType;
  }

  public @Nonnull PsThens getThens() {
    return _thens;
  }

  /** Returns this statement's entries in the term's longest-match lookup, one per IPv4 prefix. */
  List<LongestMatchFilter.Entry> toEntries(JuniperConfiguration jc, Warnings warnings) {
    PrefixList pl = jc.getMasterLogicalSystem().getPrefixLists().get(_prefixList);
    if (pl == null) {
      warnings.redFlag("Reference to undefined prefix-list: \"" + _prefixList + "\"");
      return ImmutableList.of();
    }
    if (pl.getPrefixes().isEmpty() && !pl.getHasIpv6()) {
      warnings.redFlag("Empty prefix-list: \"" + _prefixList + "\"");
    }
    return pl.getPrefixes().stream()
        .map(prefix -> new LongestMatchFilter.Entry(prefix, toLines(prefix), _thens))
        .collect(ImmutableList.toImmutableList());
  }

  private @Nonnull List<RouteFilterLine> toLines(Prefix prefix) {
    int length = prefix.getPrefixLength();
    int min = _matchType == MatchType.LONGER ? length + 1 : length;
    int max = _matchType == MatchType.EXACT ? length : Prefix.MAX_PREFIX_LENGTH;
    if (min > Prefix.MAX_PREFIX_LENGTH) {
      return ImmutableList.of();
    }
    return ImmutableList.of(new RouteFilterLine(LineAction.PERMIT, prefix, new SubRange(min, max)));
  }
}
