package org.batfish.datamodel.routing_policy.statement;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.google.common.base.MoreObjects;
import com.google.common.collect.ImmutableList;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.function.LongPredicate;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.AsSet;
import org.batfish.datamodel.BgpRoute;
import org.batfish.datamodel.HasWritableAsPath;
import org.batfish.datamodel.routing_policy.Environment;
import org.batfish.datamodel.routing_policy.Result;

/**
 * Removes private ASNs from the AS path, or replaces them with the local AS.
 *
 * <p>Unlike {@link Statements#RemovePrivateAs}, which removes every private ASN, this statement can
 * be limited to paths made up only of private ASNs, can replace instead of remove, and can keep the
 * remote AS so that the neighbor's loop detection still sees it.
 */
@ParametersAreNonnullByDefault
public final class RemovePrivateAsNumbers extends Statement {
  private static final String PROP_KEEP_REMOTE_AS = "keepRemoteAs";
  private static final String PROP_ONLY_IF_ALL_PRIVATE = "onlyIfAllPrivate";
  private static final String PROP_REPLACE_WITH_LOCAL_AS = "replaceWithLocalAs";

  private final boolean _keepRemoteAs;
  private final boolean _onlyIfAllPrivate;
  private final boolean _replaceWithLocalAs;

  /**
   * @param onlyIfAllPrivate only act when every ASN in the path is private
   * @param replaceWithLocalAs replace private ASNs with the local AS instead of removing them
   * @param keepRemoteAs leave ASNs equal to the remote AS in place
   */
  public RemovePrivateAsNumbers(
      boolean onlyIfAllPrivate, boolean replaceWithLocalAs, boolean keepRemoteAs) {
    _onlyIfAllPrivate = onlyIfAllPrivate;
    _replaceWithLocalAs = replaceWithLocalAs;
    _keepRemoteAs = keepRemoteAs;
  }

  @JsonCreator
  private static RemovePrivateAsNumbers jsonCreator(
      @JsonProperty(PROP_ONLY_IF_ALL_PRIVATE) @Nullable Boolean onlyIfAllPrivate,
      @JsonProperty(PROP_REPLACE_WITH_LOCAL_AS) @Nullable Boolean replaceWithLocalAs,
      @JsonProperty(PROP_KEEP_REMOTE_AS) @Nullable Boolean keepRemoteAs) {
    return new RemovePrivateAsNumbers(
        Boolean.TRUE.equals(onlyIfAllPrivate),
        Boolean.TRUE.equals(replaceWithLocalAs),
        Boolean.TRUE.equals(keepRemoteAs));
  }

  @JsonProperty(PROP_KEEP_REMOTE_AS)
  public boolean getKeepRemoteAs() {
    return _keepRemoteAs;
  }

  @JsonProperty(PROP_ONLY_IF_ALL_PRIVATE)
  public boolean getOnlyIfAllPrivate() {
    return _onlyIfAllPrivate;
  }

  @JsonProperty(PROP_REPLACE_WITH_LOCAL_AS)
  public boolean getReplaceWithLocalAs() {
    return _replaceWithLocalAs;
  }

  @Override
  public <T, U> T accept(StatementVisitor<T, U> visitor, U arg) {
    return visitor.visitRemovePrivateAsNumbers(this, arg);
  }

  @Override
  public Result execute(Environment environment) {
    if (!(environment.getOutputRoute() instanceof HasWritableAsPath<?, ?>)) {
      return new Result();
    }
    Optional<Long> remoteAs = environment.getRemoteAs();
    Optional<Long> localAs = environment.getLocalAs();
    if (_replaceWithLocalAs && !localAs.isPresent()) {
      return new Result();
    }
    HasWritableAsPath<?, ?> outputRoute = (HasWritableAsPath<?, ?>) environment.getOutputRoute();
    outputRoute.setAsPath(apply(outputRoute.getAsPath(), localAs, remoteAs));
    if (environment.getWriteToIntermediateBgpAttributes()) {
      BgpRoute.Builder<?, ?> ir = environment.getIntermediateBgpAttributes();
      ir.setAsPath(apply(ir.getAsPath(), localAs, remoteAs));
    }
    return new Result();
  }

  /** Returns the AS path that results from applying this statement to {@code asPath}. */
  @Nonnull
  AsPath apply(AsPath asPath, Optional<Long> localAs, Optional<Long> remoteAs) {
    if (_onlyIfAllPrivate && !allPrivate(asPath)) {
      return asPath;
    }
    Optional<Long> keptAs = _keepRemoteAs ? remoteAs : Optional.empty();
    LongPredicate affected =
        asn -> AsPath.isPrivateAs(asn) && !(keptAs.isPresent() && asn == keptAs.get());
    ImmutableList.Builder<AsSet> newAsSets = ImmutableList.builder();
    for (AsSet asSet : asPath.getAsSets()) {
      long[] asns = asSet.getAsns().stream().mapToLong(Long::longValue).toArray();
      long[] newAsns =
          _replaceWithLocalAs
              ? Arrays.stream(asns).map(asn -> affected.test(asn) ? localAs.get() : asn).toArray()
              : Arrays.stream(asns).filter(affected.negate()).toArray();
      if (newAsns.length == 0) {
        continue;
      }
      newAsSets.add(asSet.isConfederationAsSet() ? AsSet.confed(newAsns) : AsSet.of(newAsns));
    }
    return AsPath.of(newAsSets.build());
  }

  /** Returns true if {@code asPath} is non-empty and every ASN in it is private. */
  private static boolean allPrivate(AsPath asPath) {
    return !asPath.getAsSets().isEmpty()
        && asPath.getAsSets().stream()
            .allMatch(asSet -> asSet.getAsns().stream().allMatch(AsPath::isPrivateAs));
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) {
      return true;
    } else if (!(obj instanceof RemovePrivateAsNumbers)) {
      return false;
    }
    RemovePrivateAsNumbers other = (RemovePrivateAsNumbers) obj;
    return _keepRemoteAs == other._keepRemoteAs
        && _onlyIfAllPrivate == other._onlyIfAllPrivate
        && _replaceWithLocalAs == other._replaceWithLocalAs;
  }

  @Override
  public int hashCode() {
    return Objects.hash(_keepRemoteAs, _onlyIfAllPrivate, _replaceWithLocalAs);
  }

  @Override
  public String toString() {
    return MoreObjects.toStringHelper(this)
        .add(PROP_ONLY_IF_ALL_PRIVATE, _onlyIfAllPrivate)
        .add(PROP_REPLACE_WITH_LOCAL_AS, _replaceWithLocalAs)
        .add(PROP_KEEP_REMOTE_AS, _keepRemoteAs)
        .toString();
  }
}
