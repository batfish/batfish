package org.batfish.representation.cisco_asa;

import static org.batfish.datamodel.acl.AclLineMatchExprs.and;

import java.util.Map;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.acl.AclLineMatchExpr;
import org.batfish.datamodel.acl.FalseExpr;
import org.batfish.datamodel.acl.PermittedByAcl;

/**
 * An extended access list line whose destination ports are given by a service object-group, e.g.
 * {@code permit tcp any host 10.0.0.1 object-group WEB}.
 */
@ParametersAreNonnullByDefault
public final class PortObjectGroupServiceSpecifier implements AccessListServiceSpecifier {

  private final @Nonnull AccessListServiceSpecifier _serviceSpecifier;
  private final @Nonnull String _portGroupName;

  public PortObjectGroupServiceSpecifier(
      AccessListServiceSpecifier serviceSpecifier, String portGroupName) {
    _serviceSpecifier = serviceSpecifier;
    _portGroupName = portGroupName;
  }

  @Override
  public @Nonnull AclLineMatchExpr toAclLineMatchExpr(
      Map<String, ObjectGroup> objectGroups, Map<String, ServiceObject> serviceObjects) {
    if (!(objectGroups.get(_portGroupName) instanceof ServiceObjectGroup)) {
      return FalseExpr.INSTANCE;
    }
    return and(
        _serviceSpecifier.toAclLineMatchExpr(objectGroups, serviceObjects),
        new PermittedByAcl(
            AsaConfiguration.computeServiceObjectGroupAclName(_portGroupName),
            String.format("Match object-group: '%s'", _portGroupName)));
  }
}
