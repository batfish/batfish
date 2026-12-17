package org.batfish.datamodel.visitors;

import com.google.common.collect.ImmutableMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.AclIpSpace;
import org.batfish.datamodel.AclIpSpaceLine;
import org.batfish.datamodel.EmptyIpSpace;
import org.batfish.datamodel.IpIpSpace;
import org.batfish.datamodel.IpRangeSet;
import org.batfish.datamodel.IpRangeSetIpSpace;
import org.batfish.datamodel.IpSpace;
import org.batfish.datamodel.IpSpaceReference;
import org.batfish.datamodel.IpWildcard;
import org.batfish.datamodel.IpWildcardIpSpace;
import org.batfish.datamodel.IpWildcardSetIpSpace;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.PrefixIpSpace;
import org.batfish.datamodel.UniverseIpSpace;

/**
 * Evaluates an {@link IpSpace} to the {@link IpRangeSet} of its addresses.
 *
 * <p>A space with an {@link IpSpaceReference}, or with an {@link IpWildcard} that is not a prefix,
 * is not evaluated: the first needs the named spaces, and the second can be a range per address.
 */
public final class IpSpaceToIpRangeSet implements GenericIpSpaceVisitor<IpRangeSet> {
  private static final IpSpaceToIpRangeSet INSTANCE = new IpSpaceToIpRangeSet(ImmutableMap.of());

  private final @Nonnull Map<String, IpSpace> _namedIpSpaces;

  private IpSpaceToIpRangeSet(Map<String, IpSpace> namedIpSpaces) {
    _namedIpSpaces = namedIpSpaces;
  }

  /** The addresses in {@code ipSpace}, or empty if it is not evaluated. */
  public static @Nonnull Optional<IpRangeSet> toIpRangeSet(IpSpace ipSpace) {
    return Optional.ofNullable(ipSpace.accept(INSTANCE));
  }

  /** As {@link #toIpRangeSet(IpSpace)}, resolving references in {@code namedIpSpaces}. */
  public static @Nonnull Optional<IpRangeSet> toIpRangeSet(
      IpSpace ipSpace, Map<String, IpSpace> namedIpSpaces) {
    return Optional.ofNullable(ipSpace.accept(new IpSpaceToIpRangeSet(namedIpSpaces)));
  }

  /**
   * The first matching line decides, so the lines are applied from last to first: a permit line
   * adds its addresses and a deny line removes them.
   */
  @Override
  public @Nullable IpRangeSet visitAclIpSpace(AclIpSpace aclIpSpace) {
    List<AclIpSpaceLine> lines = aclIpSpace.getLines();
    IpRangeSet result = IpRangeSet.EMPTY;
    int end = lines.size();
    while (end > 0) {
      // Consecutive lines with one action apply as their union.
      LineAction action = lines.get(end - 1).getAction();
      int start = end - 1;
      while (start > 0 && lines.get(start - 1).getAction() == action) {
        start--;
      }
      IpRangeSet run = union(lines.subList(start, end));
      if (run == null) {
        return null;
      }
      result = action == LineAction.PERMIT ? result.union(run) : result.difference(run);
      end = start;
    }
    return result;
  }

  private @Nullable IpRangeSet union(List<AclIpSpaceLine> lines) {
    if (lines.size() == 1) {
      // Not through the builder, which would sort a set that is already in order.
      return lines.get(0).getIpSpace().accept(this);
    }
    IpRangeSet.Builder union = IpRangeSet.builder();
    for (AclIpSpaceLine line : lines) {
      IpSpace space = line.getIpSpace();
      if (space instanceof IpIpSpace) {
        union.add(((IpIpSpace) space).getIp());
      } else if (space instanceof PrefixIpSpace) {
        union.add(((PrefixIpSpace) space).getPrefix());
      } else {
        IpRangeSet ranges = space.accept(this);
        if (ranges == null) {
          return null;
        }
        union.addAll(ranges);
      }
    }
    return union.build();
  }

  @Override
  public IpRangeSet visitEmptyIpSpace(EmptyIpSpace emptyIpSpace) {
    return IpRangeSet.EMPTY;
  }

  @Override
  public IpRangeSet visitIpIpSpace(IpIpSpace ipIpSpace) {
    return IpRangeSet.of(ipIpSpace.getIp());
  }

  @Override
  public IpRangeSet visitIpRangeSetIpSpace(IpRangeSetIpSpace ipRangeSetIpSpace) {
    return ipRangeSetIpSpace.getIpRangeSet();
  }

  @Override
  public @Nullable IpRangeSet visitIpSpaceReference(IpSpaceReference ipSpaceReference) {
    IpSpace referenced = _namedIpSpaces.get(ipSpaceReference.getName());
    return referenced == null ? null : referenced.accept(this);
  }

  @Override
  public @Nullable IpRangeSet visitIpWildcardIpSpace(IpWildcardIpSpace ipWildcardIpSpace) {
    IpWildcard wildcard = ipWildcardIpSpace.getIpWildcard();
    return wildcard.isPrefix() ? IpRangeSet.of(wildcard.toPrefix()) : null;
  }

  @Override
  public @Nullable IpRangeSet visitIpWildcardSetIpSpace(IpWildcardSetIpSpace ipWildcardSetIpSpace) {
    IpRangeSet whitelist = union(ipWildcardSetIpSpace.getWhitelist());
    IpRangeSet blacklist = union(ipWildcardSetIpSpace.getBlacklist());
    if (whitelist == null || blacklist == null) {
      return null;
    }
    return whitelist.difference(blacklist);
  }

  private static @Nullable IpRangeSet union(Set<IpWildcard> wildcards) {
    IpRangeSet.Builder union = IpRangeSet.builder();
    for (IpWildcard wildcard : wildcards) {
      if (!wildcard.isPrefix()) {
        return null;
      }
      union.add(wildcard.toPrefix());
    }
    return union.build();
  }

  @Override
  public IpRangeSet visitPrefixIpSpace(PrefixIpSpace prefixIpSpace) {
    return IpRangeSet.of(prefixIpSpace.getPrefix());
  }

  @Override
  public IpRangeSet visitUniverseIpSpace(UniverseIpSpace universeIpSpace) {
    return IpRangeSet.UNIVERSE;
  }
}
