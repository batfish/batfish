package org.batfish.representation.fortios;

import java.io.Serializable;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip;

/** A {@code config vpn ipsec phase1-interface} entry, named after its tunnel interface. */
public class IpsecPhase1Interface implements Serializable {

  public IpsecPhase1Interface(String name) {
    _name = name;
  }

  public @Nonnull String getName() {
    return _name;
  }

  /** IP address of the remote gateway, or {@code null} if not configured. */
  public @Nullable Ip getRemoteGw() {
    return _remoteGw;
  }

  public void setRemoteGw(@Nullable Ip remoteGw) {
    _remoteGw = remoteGw;
  }

  private final @Nonnull String _name;
  private @Nullable Ip _remoteGw;
}
