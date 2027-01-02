package org.batfish.representation.juniper;

import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.Prefix6;

/** An IPv6 {@link GeneratedRoute}. Not converted. */
@ParametersAreNonnullByDefault
public final class GeneratedRouteV6 extends AbstractAggregateRoute<Prefix6> {

  public GeneratedRouteV6(Prefix6 prefix) {
    super(prefix);
  }

  public void inheritUnsetFields(GeneratedRouteV6 parent) {
    super.inheritUnsetFieldsSuper(parent);
  }
}
