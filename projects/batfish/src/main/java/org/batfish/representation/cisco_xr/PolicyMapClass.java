package org.batfish.representation.cisco_xr;

import java.io.Serializable;
import javax.annotation.Nonnull;

/** A class within a QoS {@link PolicyMap}. */
public final class PolicyMapClass implements Serializable {

  /** The name of the class that matches all traffic no other class matches. */
  public static final String CLASS_DEFAULT = "class-default";

  public PolicyMapClass(String name) {
    _name = name;
  }

  public @Nonnull String getName() {
    return _name;
  }

  /** Whether the class is policed with {@code conform-action drop}. */
  public boolean getPoliceConformDrop() {
    return _policeConformDrop;
  }

  public void setPoliceConformDrop(boolean policeConformDrop) {
    _policeConformDrop = policeConformDrop;
  }

  private final @Nonnull String _name;
  private boolean _policeConformDrop;
}
