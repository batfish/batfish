package org.batfish.representation.juniper;

import com.google.common.collect.ImmutableList;
import javax.annotation.Nonnull;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.HeaderSpace;
import org.batfish.datamodel.SubRange;
import org.batfish.datamodel.TraceElement;
import org.batfish.datamodel.acl.AclLineMatchExpr;
import org.batfish.datamodel.acl.FalseExpr;
import org.batfish.datamodel.acl.MatchHeaderSpace;
import org.batfish.representation.juniper.FwTerm.Field;

/** Class for firewall filter from dscp */
public final class FwFromDscp implements FwFrom {

  // a number or range of numbers, a user-defined alias, or a builtin alias
  private final String _spec;

  public FwFromDscp(String spec) {
    _spec = spec;
  }

  @Override
  public @Nonnull Field getField() {
    return Field.DSCP;
  }

  @Override
  public @Nonnull AclLineMatchExpr toAclLineMatchExpr(
      JuniperConfiguration jc, Configuration c, Warnings w) {
    // Junos does not commit illegal values or undefined aliases. Batfish treats them as matching no
    // packet, and the trace shows the user what happened if the term is hit.

    // try in following order: number or range, defined alias, builtin
    SubRange range = DscpUtil.parseNumericSpec(_spec).orElse(null);
    if (range != null) {
      return !range.isEmpty() && range.getEnd() < 64
          ? match(range.asStream().boxed().collect(ImmutableList.toImmutableList()))
          : new FalseExpr(
              TraceElement.of(
                  String.format("Treated illegal DSCP value '%s' as not matching", _spec)));
    }

    if (jc.getMasterLogicalSystem().getDscpAliases().containsKey(_spec)) {
      // no need to check if defined value is <64 because only legal values are parsed
      return match(ImmutableList.of(jc.getMasterLogicalSystem().getDscpAliases().get(_spec)));
    }

    return DscpUtil.defaultValue(_spec)
        .<AclLineMatchExpr>map(integer -> match(ImmutableList.of(integer)))
        .orElseGet(() ->
            new FalseExpr(
                TraceElement.of(
                    String.format("Treated undefined DSCP alias '%s' as not matching", _spec))));
  }

  private @Nonnull AclLineMatchExpr match(ImmutableList<Integer> dscps) {
    return new MatchHeaderSpace(
        HeaderSpace.builder().setDscps(dscps).build(),
        TraceElement.of(String.format("Matched DSCP %s", _spec)));
  }
}
