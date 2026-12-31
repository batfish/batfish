package org.batfish.representation.juniper;

import java.io.Serializable;
import javax.annotation.Nullable;

/** A Juniper {@code bridge-domain}. */
public final class BridgeDomain implements Serializable {

  public @Nullable String getRoutingInterface() {
    return _routingInterface;
  }

  public void setRoutingInterface(@Nullable String routingInterface) {
    _routingInterface = routingInterface;
  }

  /** Whether any {@code interface} is listed directly under the bridge domain. */
  public boolean getHasInterface() {
    return _hasInterface;
  }

  public void setHasInterface(boolean hasInterface) {
    _hasInterface = hasInterface;
  }

  /** Whether {@code vxlan} is configured under the bridge domain. */
  public boolean getHasVxlan() {
    return _hasVxlan;
  }

  public void setHasVxlan(boolean hasVxlan) {
    _hasVxlan = hasVxlan;
  }

  public @Nullable BridgeDomainVlanId getVlanId() {
    return _vlanId;
  }

  public void setVlanId(@Nullable BridgeDomainVlanId vlanId) {
    _vlanId = vlanId;
  }

  private boolean _hasInterface;
  private boolean _hasVxlan;
  private @Nullable String _routingInterface;
  private @Nullable BridgeDomainVlanId _vlanId;
}
