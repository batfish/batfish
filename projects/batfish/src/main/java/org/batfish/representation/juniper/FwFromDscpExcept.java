package org.batfish.representation.juniper;

import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.HeaderSpace;
import org.batfish.datamodel.TraceElement;
import org.batfish.datamodel.acl.AclLineMatchExpr;
import org.batfish.datamodel.acl.MatchHeaderSpace;
import org.batfish.representation.juniper.FwTerm.Field;

/** Class for firewall filter from dscp-except */
@ParametersAreNonnullByDefault
public final class FwFromDscpExcept implements FwFrom {

  // same forms as FwFromDscp
  private final @Nonnull String _spec;

  public FwFromDscpExcept(String spec) {
    _spec = spec;
  }

  @Override
  public @Nonnull Field getField() {
    return Field.DSCP_EXCEPT;
  }

  @Override
  public @Nonnull AclLineMatchExpr toAclLineMatchExpr(
      JuniperConfiguration jc, Configuration c, Warnings w) {
    AclLineMatchExpr dscp = new FwFromDscp(_spec).toAclLineMatchExpr(jc, c, w);
    if (!(dscp instanceof MatchHeaderSpace match)) {
      // an illegal value or undefined alias, which does not match any packet
      return dscp;
    }
    return new MatchHeaderSpace(
        HeaderSpace.builder().setNotDscps(match.getHeaderspace().getDscps()).build(),
        TraceElement.of(String.format("Matched DSCP-except %s", _spec)));
  }
}
