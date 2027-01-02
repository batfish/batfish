package org.batfish.representation.juniper;

import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.Prefix6;

/** An IPv6 {@link AggregateRoute}. Not converted. */
@ParametersAreNonnullByDefault
public final class AggregateRouteV6 extends AbstractAggregateRoute<Prefix6> {

  public AggregateRouteV6(Prefix6 prefix) {
    super(prefix);
  }

  public void inheritUnsetFields(AggregateRouteV6 parent) {
    super.inheritUnsetFieldsSuper(parent);
  }
}
