package org.batfish.representation.cisco_xr;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nonnull;

/** A QoS policy-map. */
public final class PolicyMap implements Serializable {

  public PolicyMap(String name) {
    _name = name;
    _classes = new LinkedHashMap<>();
  }

  public @Nonnull String getName() {
    return _name;
  }

  /** Classes by name, in configured order. */
  public @Nonnull Map<String, PolicyMapClass> getClasses() {
    return _classes;
  }

  private final @Nonnull String _name;
  private final @Nonnull Map<String, PolicyMapClass> _classes;
}
