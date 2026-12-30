package org.batfish.representation.juniper;

import static org.batfish.datamodel.acl.AclLineMatchExprs.FALSE;

import com.google.common.collect.ImmutableSet;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.SubRange;
import org.batfish.datamodel.TraceElement;
import org.batfish.datamodel.acl.AclLineMatchExpr;
import org.batfish.datamodel.acl.MatchSrcInterface;
import org.batfish.representation.juniper.FwTerm.Field;

/** Matches traffic received on an interface assigned to a numbered interface group. */
@ParametersAreNonnullByDefault
public final class FwFromInterfaceGroup implements FwFrom {

  public FwFromInterfaceGroup(SubRange group, boolean except, Family family) {
    _except = except;
    _family = family;
    _group = group;
  }

  public boolean getExcept() {
    return _except;
  }

  public @Nonnull Family getFamily() {
    return _family;
  }

  @Override
  public Field getField() {
    return Field.SOURCE_INTERFACE;
  }

  public @Nonnull SubRange getGroup() {
    return _group;
  }

  @Override
  public AclLineMatchExpr toAclLineMatchExpr(JuniperConfiguration jc, Configuration c, Warnings w) {
    ImmutableSet.Builder<String> matchingInterfaces = ImmutableSet.builder();
    for (Interface iface : jc.getMasterLogicalSystem().getInterfaces().values()) {
      // Interface groups are configured on units, so only units can receive matching packets.
      for (Interface unit : iface.getUnits().values()) {
        if (matches(unit)) {
          matchingInterfaces.add(unit.getName());
        }
      }
    }
    ImmutableSet<String> interfaces = matchingInterfaces.build();
    if (interfaces.isEmpty()) {
      return FALSE;
    }
    return new MatchSrcInterface(
        interfaces,
        TraceElement.of(
            String.format(
                "Matched source interface group%s %s", _except ? "-except" : "", _group)));
  }

  private boolean matches(Interface unit) {
    Integer group = _family == Family.INET6 ? unit.getInterfaceGroup6() : unit.getInterfaceGroup();
    // An interface in no group is matched by interface-group-except and not by interface-group.
    boolean inGroup = group != null && _group.includes(group);
    return inGroup != _except;
  }

  private final boolean _except;
  private final @Nonnull Family _family;
  private final @Nonnull SubRange _group;
}
