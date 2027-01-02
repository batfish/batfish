package org.batfish.representation.juniper;

import java.io.Serializable;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nonnull;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.Prefix6;

/** A Juniper RIB */
public class RoutingInformationBase implements Serializable {

  public static final String RIB_IPV4_MPLS = "inet.3";
  public static final String RIB_IPV4_MULTICAST = "inet.1";
  public static final String RIB_IPV4_UNICAST = "inet.0";
  public static final String RIB_IPV6_UNICAST = "inet6.0";
  public static final String RIB_ISIS = "iso.0";
  public static final String RIB_MPLS = "mpls.0";

  private final Map<Prefix, AggregateRoute> _aggregateRoutes;
  private final Map<Prefix6, AggregateRouteV6> _aggregateRoutesV6;
  private final AggregateRouteV6 _aggregateRouteDefaultsV6;
  private final Map<Prefix6, GeneratedRouteV6> _generatedRoutesV6;
  private final GeneratedRouteV6 _generatedRouteDefaultsV6;
  private boolean _multipath;
  private boolean _multipathAsPathCompare;
  private boolean _multipathVpnEqualExternalInternal;
  private boolean _multipathVpnUnequalCost;
  private final Map<Prefix, GeneratedRoute> _generatedRoutes;
  private final String _name;
  private final Map<Prefix, StaticRouteV4> _staticRoutes;
  private final Map<Prefix6, StaticRouteV6> _staticRoutesV6;
  private final StaticRouteV4 _staticRouteDefaults;
  private final StaticRouteV6 _staticRouteDefaultsV6;

  public RoutingInformationBase(@Nonnull String name) {
    _name = name;
    _aggregateRoutes = new TreeMap<>();
    _generatedRoutes = new TreeMap<>();
    _aggregateRoutesV6 = new TreeMap<>();
    _generatedRoutesV6 = new TreeMap<>();
    _aggregateRouteDefaultsV6 = new AggregateRouteV6(Prefix6.ZERO);
    _aggregateRouteDefaultsV6.initDefaults();
    _generatedRouteDefaultsV6 = new GeneratedRouteV6(Prefix6.ZERO);
    _generatedRouteDefaultsV6.initDefaults();
    _staticRoutes = new TreeMap<>();
    _staticRoutesV6 = new TreeMap<>();
    // Attributes from this RIB's "static defaults" block, inherited by its static routes. The
    // defaults route has no parent defaults of its own.
    _staticRouteDefaults = new StaticRouteV4(Prefix.ZERO, null);
    _staticRouteDefaultsV6 = new StaticRouteV6(Prefix6.ZERO, null);
  }

  public @Nonnull Map<Prefix, AggregateRoute> getAggregateRoutes() {
    return _aggregateRoutes;
  }

  public @Nonnull Map<Prefix, GeneratedRoute> getGeneratedRoutes() {
    return _generatedRoutes;
  }

  public @Nonnull Map<Prefix6, AggregateRouteV6> getAggregateRoutesV6() {
    return _aggregateRoutesV6;
  }

  /** Default attributes of the IPv6 aggregate routes of this RIB. */
  public @Nonnull AggregateRouteV6 getAggregateRouteDefaultsV6() {
    return _aggregateRouteDefaultsV6;
  }

  public @Nonnull Map<Prefix6, GeneratedRouteV6> getGeneratedRoutesV6() {
    return _generatedRoutesV6;
  }

  /** Default attributes of the IPv6 generated routes of this RIB. */
  public @Nonnull GeneratedRouteV6 getGeneratedRouteDefaultsV6() {
    return _generatedRouteDefaultsV6;
  }

  public boolean getMultipath() {
    return _multipath;
  }

  public boolean getMultipathAsPathCompare() {
    return _multipathAsPathCompare;
  }

  public boolean getMultipathVpnEqualExternalInternal() {
    return _multipathVpnEqualExternalInternal;
  }

  public boolean getMultipathVpnUnequalCost() {
    return _multipathVpnUnequalCost;
  }

  public @Nonnull String getName() {
    return _name;
  }

  public @Nonnull Map<Prefix, StaticRouteV4> getStaticRoutes() {
    return _staticRoutes;
  }

  public @Nonnull Map<Prefix6, StaticRouteV6> getStaticRoutesV6() {
    return _staticRoutesV6;
  }

  /** Default attributes inherited by IPv4 static routes in this RIB. */
  public @Nonnull StaticRouteV4 getStaticRouteDefaults() {
    return _staticRouteDefaults;
  }

  /** Default attributes inherited by IPv6 static routes in this RIB. */
  public @Nonnull StaticRouteV6 getStaticRouteDefaultsV6() {
    return _staticRouteDefaultsV6;
  }

  public void setMultipath(boolean multipath) {
    _multipath = multipath;
  }

  public void setMultipathAsPathCompare(boolean multipathAsPathCompare) {
    _multipathAsPathCompare = multipathAsPathCompare;
  }

  public void setMultipathVpnEqualExternalInternal(boolean multipathVpnEqualExternalInternal) {
    _multipathVpnEqualExternalInternal = multipathVpnEqualExternalInternal;
  }

  public void setMultipathVpnUnequalCost(boolean multipathVpnUnequalCost) {
    _multipathVpnUnequalCost = multipathVpnUnequalCost;
  }
}
