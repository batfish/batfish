package org.batfish.datamodel.routing_policy.expr;

import static com.google.common.base.Preconditions.checkArgument;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.google.common.collect.ImmutableList;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.AsSet;
import org.batfish.datamodel.routing_policy.Environment;

/** A literal {@link AsPath}, which unlike {@link LiteralAsList} may contain AS sets. */
@ParametersAreNonnullByDefault
public final class LiteralAsPath extends AsPathListExpr {
  private static final String PROP_AS_PATH = "asPath";

  private final @Nonnull AsPath _asPath;

  @JsonCreator
  private static LiteralAsPath jsonCreator(@JsonProperty(PROP_AS_PATH) @Nullable AsPath asPath) {
    checkArgument(asPath != null, "%s must be provided", PROP_AS_PATH);
    return new LiteralAsPath(asPath);
  }

  public LiteralAsPath(AsPath asPath) {
    _asPath = asPath;
  }

  @JsonProperty(PROP_AS_PATH)
  public @Nonnull AsPath getAsPath() {
    return _asPath;
  }

  /** All the ASNs in the path, in order, without segment boundaries. */
  @Override
  public List<Long> evaluate(Environment environment) {
    return _asPath.getAsSets().stream()
        .flatMap(asSet -> asSet.getAsns().stream())
        .collect(ImmutableList.toImmutableList());
  }

  @Override
  public List<AsSet> evaluateAsSets(Environment environment) {
    return _asPath.getAsSets();
  }

  @Override
  public boolean equals(@Nullable Object obj) {
    if (this == obj) {
      return true;
    } else if (!(obj instanceof LiteralAsPath)) {
      return false;
    }
    return _asPath.equals(((LiteralAsPath) obj)._asPath);
  }

  @Override
  public int hashCode() {
    return _asPath.hashCode();
  }
}
