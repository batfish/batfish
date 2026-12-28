package org.batfish.datamodel.vendor_family.fastpath;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import java.util.Objects;
import javax.annotation.Nullable;

/**
 * FastPath (Broadcom FASTPATH / ICOS) settings with no vendor-independent equivalent.
 *
 * <p>Values are as configured, with no device defaults applied: {@code null} means the config does
 * not set the value.
 */
public final class FastpathFamily implements Serializable {

  private static final String PROP_TELNET_SERVER_ENABLED = "telnetServerEnabled";

  private final @Nullable Boolean _telnetServerEnabled;

  @JsonCreator
  public FastpathFamily(
      @JsonProperty(PROP_TELNET_SERVER_ENABLED) @Nullable Boolean telnetServerEnabled) {
    _telnetServerEnabled = telnetServerEnabled;
  }

  /**
   * {@code TRUE} for {@code ip telnet server enable}, {@code FALSE} for {@code no ip telnet server
   * enable}, {@code null} if the config has neither. FastPath omits default values from {@code show
   * running-config}, so {@code null} means the device default is in effect.
   */
  @JsonProperty(PROP_TELNET_SERVER_ENABLED)
  public @Nullable Boolean getTelnetServerEnabled() {
    return _telnetServerEnabled;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof FastpathFamily fastpathFamily)) {
      return false;
    }
    return Objects.equals(_telnetServerEnabled, fastpathFamily._telnetServerEnabled);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(_telnetServerEnabled);
  }
}
