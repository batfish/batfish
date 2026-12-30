package org.batfish.representation.juniper;

import com.google.common.collect.ImmutableSet;
import java.util.Map;
import javax.annotation.Nonnull;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.acl.AclLineMatchExpr;
import org.batfish.datamodel.acl.AclLineMatchExprs;
import org.batfish.datamodel.acl.MatchSrcInterface;
import org.batfish.representation.juniper.FwTerm.Field;

public class FwFromInterface implements FwFrom {
  private final @Nonnull String _interfaceName;

  public FwFromInterface(String interfaceSetName) {
    _interfaceName = interfaceSetName;
  }

  @Override
  public Field getField() {
    return Field.SOURCE_INTERFACE;
  }

  public @Nonnull String getInterfaceName() {
    return _interfaceName;
  }

  @Override
  public AclLineMatchExpr toAclLineMatchExpr(JuniperConfiguration jc, Configuration c, Warnings w) {
    Map<String, Interface> configuredIfaces = jc.getMasterLogicalSystem().getInterfaces();
    ImmutableSet.Builder<String> matchingInterfaces = ImmutableSet.builder();
    Interface physical = configuredIfaces.get(_interfaceName);
    if (physical != null) {
      // A physical interface name matches packets received on any of its units.
      matchingInterfaces.add(_interfaceName).addAll(physical.getUnits().keySet());
    } else if (configuredIfaces.values().stream()
        .anyMatch(iface -> iface.getUnits().containsKey(_interfaceName))) {
      matchingInterfaces.add(_interfaceName);
    } else {
      w.redFlagf("Missing interface '%s'", _interfaceName);
      return AclLineMatchExprs.FALSE;
    }
    return new MatchSrcInterface(
        matchingInterfaces.build(), String.format("Matched source interface %s", _interfaceName));
  }
}
