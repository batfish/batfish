package org.batfish.dataplane.rib;

import static org.batfish.datamodel.ResolutionRestriction.alwaysTrue;
import static org.batfish.datamodel.bgp.NextHopIpTieBreaker.HIGHEST_NEXT_HOP_IP;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Multimaps;
import com.google.common.collect.SortedSetMultimap;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.AbstractRoute;
import org.batfish.datamodel.AnnotatedRoute;
import org.batfish.datamodel.BgpRoute;
import org.batfish.datamodel.BgpTieBreaker;
import org.batfish.datamodel.Bgpv4Route;
import org.batfish.datamodel.GenericRibReadOnly;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.MultipathEquivalentAsPathMatchMode;
import org.batfish.datamodel.OriginMechanism;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.ResolutionRestriction;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.bgp.LocalOriginationTypeTieBreaker;
import org.batfish.datamodel.bgp.MedComparisonScope;
import org.batfish.datamodel.bgp.NextHopIpTieBreaker;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.route.nh.NextHopInterface;
import org.batfish.datamodel.route.nh.NextHopIp;
import org.batfish.datamodel.route.nh.NextHopVisitor;
import org.batfish.datamodel.route.nh.NextHopVrf;
import org.batfish.datamodel.route.nh.NextHopVtep;

/** BGPv4-specific RIB implementation */
@ParametersAreNonnullByDefault
public final class Bgpv4Rib extends BgpRib<Bgpv4Route> {
  private final class ResolvabilityEnforcer {
    /** Map of NHIP to {@link Bgpv4Route} with that NHIP */
    private final @Nonnull CompactSetMultimap<Ip, Bgpv4Route> _bgpRoutesByNhip;

    /**
     * Mapping : prefix -> routes tracked herein with that prefix.
     *
     * <p>Needed for efficient bookkeeping
     */
    private final @Nonnull CompactSetMultimap<Prefix, Bgpv4Route> _bgpRoutesByPrefix;

    /** The keys of {@link #_bgpRoutesByNhip}, ordered so the NHIPs inside a prefix can be found. */
    private final @Nonnull TreeSet<Ip> _nhips;

    /**
     * NHIPs in {@link #_bgpRoutesByNhip} that were unresolvable the last time all of their routes
     * were (de)activated together: when the NHIP's first route arrived, or in {@link
     * #updateActiveRoutes}. All other tracked NHIPs were resolvable then.
     */
    private final @Nonnull Set<Ip> _unresolvableNhips;

    /**
     * NHIPs for which a route arrived and observed a resolvability different from the one recorded
     * in {@link #_unresolvableNhips}, so their routes are no longer all in the same state and must
     * be (de)activated together at the next {@link #updateActiveRoutes}.
     */
    private final @Nonnull Set<Ip> _mixedNhips;

    private ResolvabilityEnforcer() {
      _bgpRoutesByNhip = new CompactSetMultimap<>();
      _bgpRoutesByPrefix = new CompactSetMultimap<>();
      _nhips = new TreeSet<>();
      _unresolvableNhips = new HashSet<>();
      _mixedNhips = new HashSet<>();
    }

    boolean isTracked(Ip nhip) {
      return _bgpRoutesByNhip.containsKey(nhip);
    }

    void addBgpRoute(Bgpv4Route route) {
      Ip nhip = route.getNextHopIp();
      if (nhip != null) {
        _bgpRoutesByNhip.put(nhip, route);
        _nhips.add(nhip);
      }
      _bgpRoutesByPrefix.put(route.getNetwork(), route);
    }

    void removeBgpRoute(Bgpv4Route route) {
      Ip nhip = route.getNextHopIp();
      if (nhip != null) {
        _bgpRoutesByNhip.remove(nhip, route);
        if (!_bgpRoutesByNhip.containsKey(nhip)) {
          _nhips.remove(nhip);
          _unresolvableNhips.remove(nhip);
          _mixedNhips.remove(nhip);
        }
      }
      _bgpRoutesByPrefix.remove(route.getNetwork(), route);
    }

    /**
     * Record that all routes with {@code nhip} have just been (de)activated according to {@code
     * resolvable}.
     */
    void setResolvable(Ip nhip, boolean resolvable) {
      if (resolvable) {
        _unresolvableNhips.remove(nhip);
      } else {
        _unresolvableNhips.add(nhip);
      }
      _mixedNhips.remove(nhip);
    }

    /**
     * Record that a route with already-tracked {@code nhip} was just (de)activated according to
     * {@code resolvable}, which may differ from what its other routes saw.
     */
    void addedRoute(Ip nhip, boolean resolvable) {
      if (resolvable == _unresolvableNhips.contains(nhip)) {
        _mixedNhips.add(nhip);
      }
    }

    /**
     * Whether every route with {@code nhip} is already (de)activated according to {@code
     * resolvable}, so that (de)activating them again would have no effect.
     */
    boolean allRoutesConsistentWith(Ip nhip, boolean resolvable) {
      return resolvable != _unresolvableNhips.contains(nhip) && !_mixedNhips.contains(nhip);
    }

    /**
     * Get all routes with the given {@code prefix} tracked by the resolvability enforcer, as a view
     * that is valid until the enforcer is next modified.
     */
    @Nonnull
    Collection<Bgpv4Route> getBgpRoutes(Prefix prefix) {
      return _bgpRoutesByPrefix.get(prefix);
    }

    /**
     * Returns the tracked NHIPs whose routes may need (de)activating after routes for the given
     * main RIB prefixes were added or removed: those inside one of the prefixes, plus those whose
     * routes arrived under different main RIB states (a withdrawal and re-add of the same route in
     * one delta cancel out, so the delta alone can miss them). NHIPs shadowed by a more specific
     * main RIB route are included; the caller finds their resolvability unchanged.
     *
     * <p>The result is a copy, so the caller may (de)activate routes, which mutates the tracked
     * NHIPs, while iterating it.
     */
    @Nonnull
    SortedSet<Ip> getAffectedNextHopIps(Stream<Prefix> changedPrefixes) {
      TreeSet<Ip> affected = new TreeSet<>(_mixedNhips);
      changedPrefixes.forEach(prefix ->
          affected.addAll(_nhips.subSet(prefix.getStartIp(), true, prefix.getEndIp(), true)));
      return affected;
    }

    @Nonnull
    Set<Bgpv4Route> getRoutesWithNhip(Ip nhip) {
      return ImmutableSet.copyOf(_bgpRoutesByNhip.get(nhip));
    }

    /**
     * Evict any distinct existing route with the same values as {@code route} for {@link
     * BgpRoute#getNetwork()}, {@link BgpRoute#getReceivedFrom()}, and {@link BgpRoute#getPathId()}.
     *
     * <p>See also the same-named function in {@link BgpRib}.
     */
    void evictSamePrefixReceivedFromPathId(Bgpv4Route route) {
      Bgpv4Route oldRoute =
          getRouteSamePrefixReceivedFromPathId(route, getBgpRoutes(route.getNetwork()));
      if (oldRoute != null && !route.equals(oldRoute)) {
        removeBgpRoute(oldRoute);
      }
    }
  }

  private final @Nonnull ResolvabilityEnforcer _resolvabilityEnforcer;

  private final @Nonnull Map<OriginMechanism, SortedSetMultimap<Prefix, Bgpv4Route>> _localRoutes;
  private final @Nonnull Map<OriginMechanism, Comparator<Bgpv4Route>> _localRouteComparators;
  private final @Nonnull ResolutionRestriction<AnnotatedRoute<AbstractRoute>>
      _nextHopIpResolverRestriction;

  /**
   * Construct a Bgpv4Rib
   *
   * @param mainRib If non-null, the main RIB used to check resolvability of routes merged into this
   *     RIB.
   * @param tieBreaker The tie-breaker used to compare routes merged into this RIB.
   * @param maxPaths The maximum number of paths to install in this RIB for the same prefix.
   * @param multipathEquivalentAsPathMatchMode How to determine whether two routes merged into this
   *     RIB are multipath-equivalent with respect to their AS paths.
   * @param clusterListAsIgpCost Whether to use cluster list length as IGP cost when comparing IGP
   *     cost to next hop for different routes for the same prefix merged into this RIB.
   * @param localOriginationTypeTieBreaker How to tie-break two local routes merged into this RIB
   *     based on their {@link OriginMechanism}.
   * @param networkNextHopIpTieBreaker How to tie-break two local routes merged into this RIB
   *     orignated via {@link OriginMechanism#NETWORK}.
   * @param redistributeNextHopIpTieBreaker How to tie-break two local routes merged into this RIB
   *     orignated via {@link OriginMechanism#REDISTRIBUTE}.
   * @param nextHopIpResolverRestriction A predicate on a next-hop IP's direct LPM routes in the
   *     main RIB. If no direct LPM routes for a next-hop IP are matched by this predicate, routes
   *     with that next hop IP are considered unresolvable.
   */
  /** Constructs a RIB with {@link MedComparisonScope#NEIGHBOR_AS}. */
  @VisibleForTesting
  Bgpv4Rib(
      @Nullable GenericRibReadOnly<AnnotatedRoute<AbstractRoute>> mainRib,
      BgpTieBreaker tieBreaker,
      @Nullable Integer maxPaths,
      @Nullable MultipathEquivalentAsPathMatchMode multipathEquivalentAsPathMatchMode,
      boolean clusterListAsIgpCost,
      LocalOriginationTypeTieBreaker localOriginationTypeTieBreaker,
      NextHopIpTieBreaker networkNextHopIpTieBreaker,
      NextHopIpTieBreaker redistributeNextHopIpTieBreaker,
      ResolutionRestriction<AnnotatedRoute<AbstractRoute>> nextHopIpResolverRestriction) {
    this(
        mainRib,
        tieBreaker,
        maxPaths,
        multipathEquivalentAsPathMatchMode,
        clusterListAsIgpCost,
        MedComparisonScope.NEIGHBOR_AS,
        localOriginationTypeTieBreaker,
        networkNextHopIpTieBreaker,
        redistributeNextHopIpTieBreaker,
        nextHopIpResolverRestriction);
  }

  public Bgpv4Rib(
      @Nullable GenericRibReadOnly<AnnotatedRoute<AbstractRoute>> mainRib,
      BgpTieBreaker tieBreaker,
      @Nullable Integer maxPaths,
      @Nullable MultipathEquivalentAsPathMatchMode multipathEquivalentAsPathMatchMode,
      boolean clusterListAsIgpCost,
      MedComparisonScope medComparisonScope,
      LocalOriginationTypeTieBreaker localOriginationTypeTieBreaker,
      NextHopIpTieBreaker networkNextHopIpTieBreaker,
      NextHopIpTieBreaker redistributeNextHopIpTieBreaker,
      ResolutionRestriction<AnnotatedRoute<AbstractRoute>> nextHopIpResolverRestriction) {
    super(
        mainRib,
        tieBreaker,
        maxPaths,
        multipathEquivalentAsPathMatchMode,
        true,
        clusterListAsIgpCost,
        medComparisonScope,
        localOriginationTypeTieBreaker);
    _resolvabilityEnforcer = new ResolvabilityEnforcer();
    _localRouteComparators =
        initLocalRouteComparators(networkNextHopIpTieBreaker, redistributeNextHopIpTieBreaker);
    _localRoutes = new EnumMap<>(OriginMechanism.class);
    _nextHopIpResolverRestriction = nextHopIpResolverRestriction;
  }

  private static @Nonnull Map<OriginMechanism, Comparator<Bgpv4Route>> initLocalRouteComparators(
      NextHopIpTieBreaker networkNextHopIpTieBreaker,
      NextHopIpTieBreaker redistributeNextHopIpTieBreaker) {
    Map<OriginMechanism, Comparator<Bgpv4Route>> map = new EnumMap<>(OriginMechanism.class);
    map.put(OriginMechanism.NETWORK, toLocalRouteComparator(networkNextHopIpTieBreaker));
    map.put(OriginMechanism.REDISTRIBUTE, toLocalRouteComparator(redistributeNextHopIpTieBreaker));
    return map;
  }

  private static @Nonnull Comparator<Bgpv4Route> toLocalRouteComparator(
      NextHopIpTieBreaker nextHopIpTieBreaker) {
    Comparator<Ip> nhipComparator =
        nextHopIpTieBreaker == HIGHEST_NEXT_HOP_IP
            ? Comparator.nullsFirst(Comparator.reverseOrder())
            : Comparator.nullsFirst(Ip::compareTo);
    return Comparator.comparing(Bgpv4Route::getNextHopIp, nhipComparator)
        .thenComparing(Bgpv4Route::getSrcProtocol);
  }

  @Override
  public @Nonnull RibDelta<Bgpv4Route> mergeRouteGetDelta(Bgpv4Route route) {
    /*
      Do not merge routes for which next hop is not reachable.
      However, due to some complications with how we create routes, we must skip this check for:
      - routes with link-local address as next hop (i.e., next-hop interface is set to something)
      - routes with protocol AGGREGATE (for locally-generated routes/aggregates)
      - routes that have a next vrf as the next hop
    */
    if (shouldCheckNextHopReachability(route) && _mainRib != null) {
      assert route.getNextHop() instanceof NextHopIp
          : "shouldCheckNextHopReachability should only return true for NextHopIp";
      Ip nhip = route.getNextHopIp();
      _resolvabilityEnforcer.evictSamePrefixReceivedFromPathId(route);
      boolean firstRouteForNhip = !_resolvabilityEnforcer.isTracked(nhip);
      _resolvabilityEnforcer.addBgpRoute(route);
      boolean resolvable = isResolvable(nhip);
      if (firstRouteForNhip) {
        _resolvabilityEnforcer.setResolvable(nhip, resolvable);
      } else {
        _resolvabilityEnforcer.addedRoute(nhip, resolvable);
      }
      if (!resolvable) {
        return RibDelta.empty();
      }
    } else if (route.isTrackableLocalRoute()) {
      // TODO: more correct to filter main rib routes prior to converting to BGP
      return addLocalRoute(route);
    }
    return super.mergeRouteGetDelta(route);
  }

  private boolean isBestLocalRoute(Bgpv4Route route) {
    OriginMechanism o = route.getOriginMechanism();
    assert _localRoutes.containsKey(o);
    SortedSet<Bgpv4Route> routesForPrefix = _localRoutes.get(o).get(route.getNetwork());
    assert !routesForPrefix.isEmpty();
    return route.equals(routesForPrefix.first());
  }

  /**
   * Add tracking for a local (non-learned) route. Then add it to the RIB, withdrawing any non-best
   * local routes for the same origin mechanism and prefix.
   */
  private @Nonnull RibDelta<Bgpv4Route> addLocalRoute(Bgpv4Route route) {
    Prefix prefix = route.getNetwork();
    SortedSet<Bgpv4Route> routesForMechanismAndPrefix =
        _localRoutes
            .computeIfAbsent(
                route.getOriginMechanism(),
                o ->
                    Multimaps.newSortedSetMultimap(
                        new HashMap<>(),
                        () ->
                            new TreeSet<>(_localRouteComparators.get(route.getOriginMechanism()))))
            .get(prefix);
    Optional<Bgpv4Route> maybeOldBest =
        routesForMechanismAndPrefix.isEmpty()
            ? Optional.empty()
            : Optional.of(routesForMechanismAndPrefix.first());
    routesForMechanismAndPrefix.add(route);
    Bgpv4Route newBest = routesForMechanismAndPrefix.first();
    if (!route.equals(newBest)
        || (maybeOldBest.isPresent() && maybeOldBest.get().equals(newBest))) {
      return RibDelta.empty();
    }
    // route is new best, so needs to be added
    RibDelta.Builder<Bgpv4Route> delta =
        RibDelta.<Bgpv4Route>builder().from(super.mergeRouteGetDelta(route));
    // if old best was present, remove it
    maybeOldBest.ifPresent(oldBest -> delta.from(super.removeRouteGetDelta(oldBest)));
    return delta.build();
  }

  @Override
  public @Nonnull RibDelta<Bgpv4Route> removeRouteGetDelta(Bgpv4Route route) {
    if (route.isTrackableLocalRoute()) {
      return removeLocalRoute(route);
    }
    // Remove route from resolvability enforcer so it can't get reactivated.
    // No effect if the main RIB is null or if the route doesn't need resolving.
    _resolvabilityEnforcer.removeBgpRoute(route);
    return super.removeRouteGetDelta(route);
  }

  private @Nonnull RibDelta<Bgpv4Route> removeLocalRoute(Bgpv4Route route) {
    // TODO: In the case that two main RIB routes get redistributed to the same route here,
    //       withdrawal of one will improperly cause withdrawal of the BGP route. This is actually
    //       a problem for all iBDP redistribution (and even add-path) that needs to be addressed
    //       carefully.
    OriginMechanism o = route.getOriginMechanism();
    if (!_localRoutes.containsKey(o)) {
      // no routes of this mechanism, so nothing to do
      return RibDelta.empty();
    }
    SortedSet<Bgpv4Route> routesForMechanismAndPrefix = _localRoutes.get(o).get(route.getNetwork());
    // stop tracking this route
    routesForMechanismAndPrefix.remove(route);
    RibDelta.Builder<Bgpv4Route> delta = RibDelta.builder();
    if (!routesForMechanismAndPrefix.isEmpty()) {
      // add the new best. no effect if already present.
      delta.from(super.mergeRouteGetDelta(routesForMechanismAndPrefix.first()));
    }
    // remove the route. no effect if already absent.
    delta.from(super.removeRouteGetDelta(route));
    return delta.build();
  }

  public MultipathRibDelta<Bgpv4Route> updateActiveRoutes(
      RibDelta<AnnotatedRoute<AbstractRoute>> mainRibDelta) {
    // Should only be null in tests, and those tests shouldn't be using this function
    assert _mainRib != null;

    // (De)activate BGP routes whose NHIP's resolvability changed with the main RIB update
    RibDelta.Builder<Bgpv4Route> bestPathDelta = RibDelta.builder();
    RibDelta.Builder<Bgpv4Route> multipathDelta = RibDelta.builder();
    _resolvabilityEnforcer
        .getAffectedNextHopIps(mainRibDelta.getPrefixes())
        .forEach(nhip -> {
          boolean resolvable = isResolvable(nhip);
          if (_resolvabilityEnforcer.allRoutesConsistentWith(nhip, resolvable)) {
            // Re-(de)activating would be a no-op, e.g. the changed prefix is shadowed by a
            // more specific main RIB route for this NHIP.
            return;
          }
          for (Bgpv4Route affectedRoute : _resolvabilityEnforcer.getRoutesWithNhip(nhip)) {
            MultipathRibDelta<Bgpv4Route> delta;
            if (resolvable) {
              delta = super.multipathMergeRouteGetDelta(affectedRoute);
            } else {
              // Note this step removes affectedRoute from resolvability enforcer due to super
              // class calling this class's removeRouteGetDelta
              delta = super.multipathRemoveRouteGetDelta(affectedRoute);
              // Re-add affected route to resolvability enforcer so it can potentially be
              // reactivated by a future main RIB update
              // TODO: fix call chain so we don't have to re-add
              _resolvabilityEnforcer.addBgpRoute(affectedRoute);
            }
            bestPathDelta.from(delta.getBestPathDelta());
            multipathDelta.from(delta.getMultipathDelta());
          }
          // Set after the loop: removing a route may have cleared this NHIP's record.
          _resolvabilityEnforcer.setResolvable(nhip, resolvable);
        });
    return new MultipathRibDelta<>(bestPathDelta.build(), multipathDelta.build());
  }

  /**
   * Returns whether the given next hop IP is resolvable in the main RIB. Assumes that main RIB is
   * not {@code null}.
   */
  private boolean isResolvable(Ip nhip) {
    assert _mainRib != null;
    for (AnnotatedRoute<AbstractRoute> route : _mainRib.longestPrefixMatch(nhip, alwaysTrue())) {
      if (_nextHopIpResolverRestriction.test(route)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns whether to check reachability (i.e., look for a route in main RIB that resolves this
   * route's next hop IP), if applicable.
   */
  private static boolean shouldCheckNextHopReachability(Bgpv4Route route) {
    if (route.getProtocol() == RoutingProtocol.AGGREGATE || route.isTrackableLocalRoute()) {
      return false;
    }
    return NEXT_HOP_REACHABILITY_VISITOR.visit(route.getNextHop());
  }

  private static final NextHopVisitor<Boolean> NEXT_HOP_REACHABILITY_VISITOR =
      new NextHopVisitor<Boolean>() {
        @Override
        public Boolean visitNextHopIp(NextHopIp nextHopIp) {
          // Real IP, we should make sure we can reach it.
          return true;
        }

        @Override
        public Boolean visitNextHopInterface(NextHopInterface nextHopInterface) {
          // Next hop-interface. Likely BGP unnumbered, nothing to check
          return false;
        }

        @Override
        public Boolean visitNextHopDiscard(NextHopDiscard nextHopDiscard) {
          // Discard route, nothing to check
          return false;
        }

        @Override
        public Boolean visitNextHopVrf(NextHopVrf nextHopVrf) {
          // The next hop is in a different VRF, so nothing to check in current main RIB
          return false;
        }

        @Override
        public Boolean visitNextHopVtep(NextHopVtep nextHopVtep) {
          // The next hop is over a VXLAN edge, so nothing to check in current main RIB
          return false;
        }
      };
}
