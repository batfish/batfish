package org.batfish.representation.fortios;

import static com.google.common.base.MoreObjects.firstNonNull;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** FortiOS datamodel component containing the {@code config system sdwan} of a VDOM */
public final class Sdwan implements Serializable {

  public static final boolean DEFAULT_STATUS = false;

  /** Name of the zone that always exists, and is the default zone of a member. */
  public static final String DEFAULT_ZONE = "virtual-wan-link";

  /** Sequence number -> member */
  public @Nonnull Map<String, SdwanMember> getMembers() {
    return _members;
  }

  public @Nullable Boolean getStatus() {
    return _status;
  }

  /** Effective status: {@code true} if SD-WAN is enabled. */
  public boolean getStatusEffective() {
    return firstNonNull(_status, DEFAULT_STATUS);
  }

  public void setStatus(boolean status) {
    _status = status;
  }

  private final @Nonnull Map<String, SdwanMember> _members = new LinkedHashMap<>();
  private @Nullable Boolean _status;
}
