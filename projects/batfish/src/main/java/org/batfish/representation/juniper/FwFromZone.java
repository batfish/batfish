package org.batfish.representation.juniper;

import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.acl.AclLineMatchExpr;
import org.batfish.datamodel.acl.AclLineMatchExprs;
import org.batfish.datamodel.acl.MatchSrcInterface;
import org.batfish.datamodel.acl.TrueExpr;
import org.batfish.representation.juniper.FwTerm.Field;

/** A {@code match from-zone} condition in a global security policy. */
public final class FwFromZone implements FwFrom {

  /** Matches traffic from any zone. */
  public static final FwFromZone ANY = new FwFromZone(null, false);

  /** Matches traffic originating from the device itself. */
  public static final FwFromZone JUNOS_HOST = new FwFromZone(null, true);

  private final @Nullable String _zoneName;

  private final boolean _junosHost;

  public FwFromZone(@Nonnull String zoneName) {
    this(zoneName, false);
  }

  private FwFromZone(@Nullable String zoneName, boolean junosHost) {
    _zoneName = zoneName;
    _junosHost = junosHost;
  }

  @Override
  public Field getField() {
    return Field.SOURCE_ZONE;
  }

  /** The zone name, or {@code null} for {@code any} or {@code junos-host}. */
  public @Nullable String getZoneName() {
    return _zoneName;
  }

  @Override
  public @Nonnull AclLineMatchExpr toAclLineMatchExpr(
      JuniperConfiguration jc, Configuration c, Warnings w) {
    if (_junosHost) {
      // Device-originated traffic is permitted before global policies are evaluated.
      return AclLineMatchExprs.FALSE;
    }
    if (_zoneName == null) {
      return TrueExpr.INSTANCE;
    }
    Zone zone = jc.getMasterLogicalSystem().getZones().get(_zoneName);
    if (zone == null) {
      // Undefined zones are reported once in JuniperConfiguration.
      return AclLineMatchExprs.FALSE;
    }
    return new MatchSrcInterface(
        zone.getInterfaces(), String.format("Matched source zone %s", _zoneName));
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof FwFromZone)) {
      return false;
    }
    FwFromZone that = (FwFromZone) o;
    return _junosHost == that._junosHost && Objects.equals(_zoneName, that._zoneName);
  }

  @Override
  public int hashCode() {
    return Objects.hash(_zoneName, _junosHost);
  }
}
