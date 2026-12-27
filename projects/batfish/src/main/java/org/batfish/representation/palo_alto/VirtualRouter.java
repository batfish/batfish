package org.batfish.representation.palo_alto;

import java.io.Serializable;
import java.util.Map;
import java.util.NavigableSet;
import java.util.TreeMap;
import java.util.TreeSet;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** A Palo Alto virtual-router. Config entered at {@code network virtual-router NAME}. */
public class VirtualRouter implements Serializable {

  public VirtualRouter(String name) {
    this(name, new AdminDistances(), null, null);
  }

  public static @Nonnull VirtualRouter logicalRouter(
      String name, String logicalRouterName, String logicalRouterVrfName) {
    return new VirtualRouter(
        name, AdminDistances.forLogicalRouter(), logicalRouterName, logicalRouterVrfName);
  }

  private VirtualRouter(
      String name,
      AdminDistances adminDists,
      @Nullable String logicalRouterName,
      @Nullable String logicalRouterVrfName) {
    _adminDists = adminDists;
    _bgp = null;
    _interfaceNames = new TreeSet<>();
    _logicalRouterName = logicalRouterName;
    _logicalRouterVrfName = logicalRouterVrfName;
    _name = name;
    _ospf = null;
    _redistProfiles = new TreeMap<>();
    _staticRoutes = new TreeMap<>();
  }

  public boolean isLogicalRouter() {
    return _logicalRouterName != null;
  }

  public @Nullable String getLogicalRouterName() {
    return _logicalRouterName;
  }

  public @Nullable String getLogicalRouterVrfName() {
    return _logicalRouterVrfName;
  }

  public @Nonnull AdminDistances getAdminDists() {
    return _adminDists;
  }

  public @Nullable BgpVr getBgp() {
    return _bgp;
  }

  public @Nonnull BgpVr getOrCreateBgp() {
    if (_bgp == null) {
      _bgp = new BgpVr();
    }
    return _bgp;
  }

  public @Nonnull Map<String, RedistProfile> getRedistProfiles() {
    return _redistProfiles;
  }

  public @Nonnull RedistProfile getOrCreateRedistProfile(String name) {
    return _redistProfiles.computeIfAbsent(name, RedistProfile::new);
  }

  public @Nullable OspfVr getOspf() {
    return _ospf;
  }

  public @Nonnull OspfVr getOrCreateOspf() {
    if (_ospf == null) {
      _ospf = new OspfVr();
    }
    return _ospf;
  }

  public NavigableSet<String> getInterfaceNames() {
    return _interfaceNames;
  }

  public String getName() {
    return _name;
  }

  public Map<String, StaticRoute> getStaticRoutes() {
    return _staticRoutes;
  }

  // Private implementation details

  private final @Nonnull AdminDistances _adminDists;
  private @Nullable BgpVr _bgp;
  private final NavigableSet<String> _interfaceNames;
  private final @Nullable String _logicalRouterName;
  private final @Nullable String _logicalRouterVrfName;
  private final String _name;
  private @Nullable OspfVr _ospf;
  private final @Nonnull Map<String, RedistProfile> _redistProfiles;
  private final Map<String, StaticRoute> _staticRoutes;
}
