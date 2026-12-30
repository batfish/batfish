package org.batfish.representation.cisco;

import java.io.Serializable;
import javax.annotation.Nullable;

/**
 * An IOS-XE interface template ({@code template NAME}). An interface with {@code source template
 * NAME} inherits these settings unless it configures them itself.
 */
public final class InterfaceTemplate implements Serializable {

  public @Nullable String getDescription() {
    return _description;
  }

  public void setDescription(@Nullable String description) {
    _description = description;
  }

  public @Nullable String getVrf() {
    return _vrf;
  }

  public void setVrf(@Nullable String vrf) {
    _vrf = vrf;
  }

  private @Nullable String _description;
  private @Nullable String _vrf;
}
