package org.batfish.representation.palo_alto;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

public final class ServiceOrServiceGroupReference
    implements Comparable<ServiceOrServiceGroupReference>, Reference {

  @Override
  public <T, U> T accept(ReferenceVisitor<T, U> visitor, U arg) {
    return visitor.visitServiceOrServiceGroupReference(this, arg);
  }

  public ServiceOrServiceGroupReference(String name) {
    _name = name;
  }

  @Override
  public int compareTo(ServiceOrServiceGroupReference o) {
    return _name.compareTo(o._name);
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof ServiceOrServiceGroupReference serviceOrServiceGroupReference)) {
      return false;
    }
    return _name.equals(serviceOrServiceGroupReference.getName());
  }

  @Override
  public int hashCode() {
    return _name.hashCode();
  }

  /** Return the name of the referenced Service or ServiceGroup */
  @Override
  public @Nonnull String getName() {
    return _name;
  }

  /**
   * Return the name of the vsys this reference is attached to, or return null if no match is found
   */
  @SuppressWarnings("fallthrough")
  @Nullable
  String getVsysName(PaloAltoConfiguration pc, Vsys vsys) {
    if (vsys.getServices().containsKey(_name) || vsys.getServiceGroups().containsKey(_name)) {
      return vsys.getName();
    }
    switch (vsys.getNamespaceType()) {
      case LEAF:
        if (pc.getPanorama() != null) {
          return getVsysName(pc, pc.getPanorama());
        }
      // fall-through
      case PANORAMA:
        if (pc.getShared() != null) {
          return getVsysName(pc, pc.getShared());
        }
      // fall-through
      default:
        return null;
    }
  }

  private final @Nonnull String _name;
}
