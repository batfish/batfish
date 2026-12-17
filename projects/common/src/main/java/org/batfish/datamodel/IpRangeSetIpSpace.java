package org.batfish.datamodel;

import static com.google.common.base.Preconditions.checkArgument;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.google.common.base.MoreObjects;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.visitors.GenericIpSpaceVisitor;

/** An {@link IpSpace} of the addresses in an {@link IpRangeSet}. */
public final class IpRangeSetIpSpace extends IpSpace {
  private static final String PROP_IP_RANGE_SET = "ipRangeSet";

  private final @Nonnull IpRangeSet _ipRangeSet;

  @JsonCreator
  static IpRangeSetIpSpace create(@JsonProperty(PROP_IP_RANGE_SET) @Nullable IpRangeSet ranges) {
    checkArgument(ranges != null, "Missing %s", PROP_IP_RANGE_SET);
    return new IpRangeSetIpSpace(ranges);
  }

  private IpRangeSetIpSpace(IpRangeSet ipRangeSet) {
    _ipRangeSet = ipRangeSet;
  }

  @Override
  public <R> R accept(GenericIpSpaceVisitor<R> visitor) {
    return visitor.visitIpRangeSetIpSpace(this);
  }

  @Override
  public IpSpace complement() {
    return _ipRangeSet.complement().toIpSpace();
  }

  @Override
  protected int compareSameClass(IpSpace o) {
    return _ipRangeSet.compareTo(((IpRangeSetIpSpace) o)._ipRangeSet);
  }

  @Override
  protected boolean exprEquals(Object o) {
    return _ipRangeSet.equals(((IpRangeSetIpSpace) o)._ipRangeSet);
  }

  @JsonProperty(PROP_IP_RANGE_SET)
  public @Nonnull IpRangeSet getIpRangeSet() {
    return _ipRangeSet;
  }

  @Override
  public int hashCode() {
    return _ipRangeSet.hashCode();
  }

  @Override
  public String toString() {
    return MoreObjects.toStringHelper(getClass()).add(PROP_IP_RANGE_SET, _ipRangeSet).toString();
  }
}
