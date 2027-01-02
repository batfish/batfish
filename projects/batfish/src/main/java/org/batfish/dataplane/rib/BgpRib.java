package org.batfish.dataplane.rib;

import static com.google.common.base.Preconditions.checkArgument;
import static org.batfish.datamodel.OriginMechanism.NETWORK;
import static org.batfish.datamodel.OriginMechanism.REDISTRIBUTE;
import static org.batfish.datamodel.ResolutionRestriction.alwaysTrue;
import static org.batfish.datamodel.bgp.LocalOriginationTypeTieBreaker.NO_PREFERENCE;
import static org.batfish.datamodel.bgp.LocalOriginationTypeTieBreaker.PREFER_NETWORK;
import static org.batfish.datamodel.bgp.LocalOriginationTypeTieBreaker.PREFER_REDISTRIBUTE;

import com.carrotsearch.hppc.ObjectLongHashMap;
import com.carrotsearch.hppc.ObjectObjectHashMap;
import com.carrotsearch.hppc.cursors.ObjectLongCursor;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.Comparators;
import com.google.common.collect.ImmutableSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.function.BinaryOperator;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.AbstractRoute;
import org.batfish.datamodel.AnnotatedRoute;
import org.batfish.datamodel.AsPath;
import org.batfish.datamodel.AsSet;
import org.batfish.datamodel.BgpRoute;
import org.batfish.datamodel.BgpTieBreaker;
import org.batfish.datamodel.GenericRibReadOnly;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.MultipathEquivalentAsPathMatchMode;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.ReceivedFrom;
import org.batfish.datamodel.ReceivedFromInterface;
import org.batfish.datamodel.ReceivedFromIp;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.bgp.LocalOriginationTypeTieBreaker;
import org.batfish.datamodel.bgp.MedComparisonScope;
import org.batfish.datamodel.route.nh.NextHop;
import org.batfish.datamodel.route.nh.NextHopDiscard;
import org.batfish.datamodel.route.nh.NextHopInterface;
import org.batfish.datamodel.route.nh.NextHopIp;
import org.batfish.datamodel.route.nh.NextHopVisitor;
import org.batfish.datamodel.route.nh.NextHopVrf;
import org.batfish.datamodel.route.nh.NextHopVtep;
import org.batfish.datamodel.visitors.LegacyReceivedFromToIpConverter;
import org.batfish.datamodel.visitors.ReceivedFromVisitor;
import org.batfish.dataplane.rib.RouteAdvertisement.Reason;

/**
 * A generic BGP RIB containing the common properties among the RIBs for different types of BGP
 * routes
 */
@ParametersAreNonnullByDefault
public abstract class BgpRib<R extends BgpRoute<?, ?>> extends AbstractRib<R> {

  private static final int MAX_RESOLUTION_DEPTH = 10;

  /** Main RIB to use for IGP cost estimation and next hop resolution */
  protected final @Nullable GenericRibReadOnly<AnnotatedRoute<AbstractRoute>> _mainRib;

  /** Tie breaker to use if all route attributes appear to be equal */
  protected final @Nonnull BgpTieBreaker _tieBreaker;

  /** Maximum number of paths to install. Unconstrained (infinite) if {@code null} */
  protected final @Nullable Integer _maxPaths;

  /**
   * For multipath: how strict should the comparison of AS Path be for paths to be considered equal
   */
  protected final @Nullable MultipathEquivalentAsPathMatchMode _multipathEquivalentAsPathMatchMode;

  // Best BGP paths of the prefixes that have more than one route; the best path of any other
  // prefix is its only route. Invariant: must be re-evaluated (per prefix) each time a route is
  // added or evicted.
  private final @Nonnull ObjectObjectHashMap<Prefix, R> _bestPathsOfMany;

  /** The number of prefixes this RIB has a route for, each of which has one best path. */
  private int _numBestPaths;

  /**
   * Memoized {@link #getBestPathRoutes()}, dropped when a best path changes. Every BGP process asks
   * for it at the end of every round, and most rounds change few RIBs.
   */
  private transient @Nullable Set<R> _bestPathRoutes;

  /**
   * This logical clock helps us keep track when routes were merged into the RIB to determine their
   * age. It's incremented each time a route is merged into the RIB.
   */
  protected long _logicalClock;

  /**
   * When each route was merged in, by {@link #_logicalClock}. One entry per route the RIB holds, so
   * kept as a primitive-valued map rather than a boxed one.
   */
  protected ObjectLongHashMap<R> _logicalArrivalTime;

  /** For FRR, Cluster List Length is used as an IGP metric. */
  protected boolean _clusterListAsIgpCost;

  /** Which pairs of paths to compare the MEDs of. */
  private final @Nonnull MedComparisonScope _medComparisonScope;

  /**
   * Tie-breaking mode for local routes. Only relevant on devices that use an independent network
   * policy.
   */
  private final @Nonnull LocalOriginationTypeTieBreaker _localOriginationTypeTieBreaker;

  protected BgpRib(
      @Nullable GenericRibReadOnly<AnnotatedRoute<AbstractRoute>> mainRib,
      BgpTieBreaker tieBreaker,
      @Nullable Integer maxPaths,
      @Nullable MultipathEquivalentAsPathMatchMode multipathEquivalentAsPathMatchMode,
      boolean withBackups,
      boolean clusterListAsIgpCost,
      MedComparisonScope medComparisonScope,
      LocalOriginationTypeTieBreaker localOriginationTypeTieBreaker) {
    super(withBackups);
    _mainRib = mainRib;
    _tieBreaker = tieBreaker;
    _clusterListAsIgpCost = clusterListAsIgpCost;
    _medComparisonScope = medComparisonScope;
    checkArgument(maxPaths == null || maxPaths > 0, "Invalid max-paths value %s", maxPaths);
    if (maxPaths != null && maxPaths > 1) {
      /*
       * Essentially make this infinite. This is a design choice to enable more comprehensive path
       * analysis up the stack (e.g., reachability, multipath consistency, etc.)
       */
      _maxPaths = null;
    } else {
      _maxPaths = maxPaths;
    }
    checkArgument(
        Integer.valueOf(1).equals(maxPaths) || multipathEquivalentAsPathMatchMode != null,
        "Multipath AS-Path-Match-mode must be specified for a multipath BGP RIB");
    _multipathEquivalentAsPathMatchMode = multipathEquivalentAsPathMatchMode;
    _bestPathsOfMany = new ObjectObjectHashMap<>();
    _logicalArrivalTime = new ObjectLongHashMap<>();
    _logicalClock = 0;
    _localOriginationTypeTieBreaker = localOriginationTypeTieBreaker;
  }

  /*
   * Resources for understanding this logic and the missing features:
   *
   * - https://www.cisco.com/c/en/us/support/docs/ip/border-gateway-protocol-bgp/13753-25.html
   * - https://www.juniper.net/documentation/en_US/junos/topics/reference/general/routing-protocols-address-representation.html
   * - http://docs.frrouting.org/en/latest/bgp.html
   */
  @Override
  public int comparePreference(R lhs, R rhs) {
    // TODO: this step might need to go in a different position
    if (_localOriginationTypeTieBreaker != NO_PREFERENCE
        && lhs.getOriginMechanism() != rhs.getOriginMechanism()
        && lhs.isTrackableLocalRoute()
        && rhs.isTrackableLocalRoute()) {
      // comparing local routes with different origin mechanisms, and one mechanism is preferred
      // over the other.
      if (_localOriginationTypeTieBreaker == PREFER_NETWORK) {
        return lhs.getOriginMechanism() == NETWORK ? 1 : -1;
      } else {
        assert _localOriginationTypeTieBreaker == PREFER_REDISTRIBUTE;
        return lhs.getOriginMechanism() == REDISTRIBUTE ? 1 : -1;
      }
    }

    // Multipath comparison: inline for hotpath optimization
    int result;

    // Prefer higher Weight (cisco only)
    result = Integer.compare(lhs.getWeight(), rhs.getWeight());
    if (result != 0) {
      return result;
    }

    // Prefer higher LocalPref
    result = Long.compare(lhs.getLocalPreference(), rhs.getLocalPreference());
    if (result != 0) {
      return result;
    }

    // NOTE: Accumulated interior gateway protocol (AIGP) is not supported
    // Aggregates (for non-juniper devices, won't appear on Juniper)
    result =
        Integer.compare(
            getAggregatePreference(lhs.getProtocol()), getAggregatePreference(rhs.getProtocol()));
    if (result != 0) {
      return result;
    }

    // AS path: prefer shorter (lower is better)
    // TODO: support `bestpath as-path ignore` (both cisco, juniper)
    result = Integer.compare(lhs.getAsPath().length(), rhs.getAsPath().length());
    if (result != 0) {
      return -result;
    }

    // Prefer certain origin type Internal over External over Incomplete (higher is better)
    result =
        Integer.compare(lhs.getOriginType().getPreference(), rhs.getOriginType().getPreference());
    if (result != 0) {
      return result;
    }

    /*
     * Prefer lower Multi-Exit Discriminator (MED), compared only between the paths that
     * _medComparisonScope covers (RFC 4271, section 9.1.2.2, step c).
     *
     * This deliberately models non-deterministic MED, pending deterministic MED
     * (https://github.com/batfish/batfish/issues/10535). Because the MED is compared only for some
     * pairs, this comparison is not transitive, and RibTree#mergeRoute compares a new path with
     * just one of the paths it holds. So with three or more paths from two or more neighboring
     * ASes, the selected path, and with multipath the set of paths kept, can depend on arrival
     * order. For example, with PATH_LENGTH multipath, A (AS 1, MED 10) ties B (AS 2, MED 0) and
     * D (AS 1, MED 5) ties B, but D beats A. Devices without deterministic MED can oscillate in
     * such networks (RFC 3345). Batfish does not re-compare backup paths, so it can instead
     * converge on a best path that a backup beats (https://github.com/batfish/batfish/issues/10544).
     *
     * TODO: other MED rules are not supported:
     *    - deterministic MED: the default on Junos and NX-OS and with FRR `frr defaults
     *      datacenter`; `bgp deterministic-med` elsewhere
     *    - `bgp bestpath med missing-as-worst` changes missing MED values from 0 to MAX_INT
     */
    result = Long.compare(lhs.getMetric(), rhs.getMetric());
    if (result != 0 && shouldCompareMed(_medComparisonScope, lhs.getAsPath(), rhs.getAsPath())) {
      return -result;
    }

    // Prefer eBGP over iBGP (higher is better)
    result = Integer.compare(getTypeCost(lhs.getProtocol()), getTypeCost(rhs.getProtocol()));
    if (result != 0) {
      return result;
    }

    // Prefer next hop IPs with the lowest IGP metric (lower is better)
    result = Long.compare(getIgpCostToNextHopIp(lhs), getIgpCostToNextHopIp(rhs));
    if (result != 0) {
      return -result;
    }

    // Prefer lowest CLL as a proxy for IGP Metric. FRR-Only (lower is better)
    result = Integer.compare(getClusterListLength(lhs), getClusterListLength(rhs));
    if (result != 0) {
      return -result;
    }

    // Evaluate AS path compatibility for multipath
    result = compareRouteAsPath(lhs, rhs);
    if (result != 0 || isMultipath()) {
      return result;
    }

    // Continue with best path selection if tied on multipath criteria
    return bestPathComparator(lhs, rhs);
  }

  @Override
  public @Nonnull RibDelta<R> mergeRouteGetDelta(R route) {
    // Evict older non-trackable-local routes for same prefix, receivedFrom, and path-id.
    // Note that trackable local routes are managed elsewhere,
    // e.g. in Bgpv4Rib.{add,remove}LocalRoute
    RibDelta<R> evictionDelta =
        route.isTrackableLocalRoute() ? RibDelta.empty() : evictSamePrefixReceivedFromPathId(route);

    R previousBestPath = getBestPath(route.getNetwork());
    RibDelta<R> delta = actionRouteGetDelta(route, super::mergeRouteGetDelta);
    if (_tieBreaker == BgpTieBreaker.ARRIVAL_ORDER) {
      // One hash probe to look up and insert, like putIfAbsent.
      int index = _logicalArrivalTime.indexOf(route);
      if (!_logicalArrivalTime.indexExists(index)) {
        _logicalArrivalTime.indexInsert(index, route, _logicalClock);
        _logicalClock++;
      }
    }
    // Even when the delta is empty: in a multipath RIB a route joins the others for its prefix
    // without appearing in the delta if a better one has its next hop.
    selectBestPath(route.getNetwork(), previousBestPath);
    return RibDelta.<R>builder().from(evictionDelta).from(delta).build();
  }

  /**
   * Evict any distinct existing route with the same values as {@code route} for {@link
   * BgpRoute#getNetwork()}, {@link BgpRoute#getReceivedFrom()}, and {@link BgpRoute#getPathId()}.
   */
  private @Nonnull RibDelta<R> evictSamePrefixReceivedFromPathId(R route) {
    Prefix prefix = route.getNetwork();
    R oldRoute = getRouteSamePrefixReceivedFromPathId(route, getRoutesAndBackups(prefix));
    if (oldRoute == null || route.equals(oldRoute)) {
      return RibDelta.empty();
    } else {
      return removeRouteGetDelta(oldRoute);
    }
  }

  /**
   * Return a BGP route with the same values as {@code route} for {@link BgpRoute#getNetwork()},
   * {@link BgpRoute#getReceivedFrom()}, and {@link BgpRoute#getPathId()} from {@code oldRoutes}.
   *
   * <p>If no such route is found in {@code oldRoutes}, return {@code null}.
   */
  protected final @Nullable R getRouteSamePrefixReceivedFromPathId(R route, Iterable<R> oldRoutes) {
    for (R oldRoute : oldRoutes) {
      if (route.getReceivedFrom().equals(oldRoute.getReceivedFrom())
          && Objects.equals(route.getPathId(), oldRoute.getPathId())) {
        return oldRoute;
      }
    }
    return null;
  }

  @Override
  public @Nonnull Set<R> getRoutes(Prefix prefix) {
    return ImmutableSet.copyOf(
        super.getRoutes(prefix).stream()
            .collect(
                Collectors.toMap(
                    BgpRoute::getNextHop,
                    Function.identity(),
                    BinaryOperator.maxBy(this::bestPathComparator)))
            .values());
  }

  /**
   * Given an initial delta resulting from applying superclass merge/remove that ignores the
   * requirement for unique next hops among ECMP routes, post-process that delta into one that
   * respects the unique next-hop constraint.
   *
   * @param initialDelta Superclass RibDelta resulting from merging or removing a route
   * @param beforeRoutes All routes for the prefix of the initially merged/removed route that were
   *     ECMP-best (ignoring next-hop) prior to the initial action.
   */
  private @Nonnull RibDelta<R> uniqueNextHopPostProcessDelta(
      RibDelta<R> initialDelta, Set<R> beforeRoutes) {
    RibDelta.Builder<R> builder = RibDelta.builder();
    Map<NextHop, SortedSet<R>> bestByNh = new HashMap<>(); // lazily computed
    for (RouteAdvertisement<R> action : initialDelta.getActions()) {
      R route = action.getRoute();
      SortedSet<R> routesForNh =
          bestByNh.computeIfAbsent(
              route.getNextHop(),
              nh -> {
                SortedSet<R> beforeWithNh = new TreeSet<>(this::bestPathComparator);
                for (R r : beforeRoutes) {
                  if (r.getNextHop().equals(nh)) {
                    beforeWithNh.add(r);
                  }
                }
                return beforeWithNh;
              });

      if (action.isWithdrawn()) {
        // withdraw
        assert routesForNh.contains(route);
        R oldBest = routesForNh.last();
        routesForNh.remove(route);
        if (oldBest.equals(route)) {
          builder.from(action);
          if (!routesForNh.isEmpty()) {
            // the removed route was best, so promote the new best
            builder.add(routesForNh.last());
          } // else the removed route was the last one, so the removal is the only action
        } // else another route was better, so no change occurred
      } else {
        // add
        assert !routesForNh.contains(route);
        if (routesForNh.isEmpty()) {
          routesForNh.add(route);
          builder.from(action);
          continue;
        }
        R oldBest = routesForNh.last();
        routesForNh.add(route);
        R newBest = routesForNh.last();
        if (newBest.equals(route)) {
          builder.remove(oldBest, Reason.REPLACE).from(action);
        } // else not the best, so do nothing with this action
      }
    }
    return builder.build();
  }

  /**
   * Compute the multipath-aware delta for taking the given action (add/remove) on the given route.
   */
  private RibDelta<R> actionRouteGetDelta(R route, Function<R, RibDelta<R>> actionFn) {
    if (isMultipath()) {
      Set<R> beforeRoutes = super.getRoutes(route.getNetwork());
      RibDelta<R> delta = actionFn.apply(route);
      return uniqueNextHopPostProcessDelta(delta, beforeRoutes);
    }
    return actionFn.apply(route);
  }

  @Override
  public @Nonnull RibDelta<R> removeRouteGetDelta(R route) {
    R previousBestPath = getBestPath(route.getNetwork());
    RibDelta<R> delta = actionRouteGetDelta(route, super::removeRouteGetDelta);
    if (_tieBreaker == BgpTieBreaker.ARRIVAL_ORDER) {
      _logicalArrivalTime.remove(route);
    }
    selectBestPath(route.getNetwork(), previousBestPath);
    if (!delta.isEmpty()) {
      if (_tieBreaker == BgpTieBreaker.ARRIVAL_ORDER) {
        for (RouteAdvertisement<R> a : delta.getActions()) {
          if (a.isWithdrawn()) {
            _logicalArrivalTime.remove(a.getRoute());
          }
        }
      }
    }
    return delta;
  }

  /** Represents the result of a route being added or removed in a potentially multipath BGP RIB. */
  public static class MultipathRibDelta<T extends BgpRoute<?, ?>> {
    private final @Nonnull RibDelta<T> _bestPathDelta;
    private final @Nonnull RibDelta<T> _multipathDelta;

    public MultipathRibDelta(RibDelta<T> bestPathDelta, RibDelta<T> multipathDelta) {
      _bestPathDelta = bestPathDelta;
      _multipathDelta = multipathDelta;
    }

    public @Nonnull RibDelta<T> getBestPathDelta() {
      return _bestPathDelta;
    }

    public @Nonnull RibDelta<T> getMultipathDelta() {
      return _multipathDelta;
    }
  }

  /** Returns a {@link MultipathRibDelta} reflecting the merge of the given {@code route} */
  public @Nonnull MultipathRibDelta<R> multipathMergeRouteGetDelta(R route) {
    if (!isMultipath()) {
      RibDelta<R> multipathDelta = mergeRouteGetDelta(route);
      return new MultipathRibDelta<>(multipathDelta, multipathDelta);
    }
    R currentBestPathRoute = getBestPath(route.getNetwork());
    RibDelta<R> multipathDelta = mergeRouteGetDelta(route);
    if (currentBestPathRoute == null) {
      // Since there was previously no best path, both deltas should be equal
      return new MultipathRibDelta<>(multipathDelta, multipathDelta);
    }
    // Check if best path changed
    R newBestPathRoute = getBestPath(route.getNetwork());
    if (currentBestPathRoute.equals(newBestPathRoute)) {
      // The best path route did not change, so best path delta should be empty
      return new MultipathRibDelta<>(RibDelta.empty(), multipathDelta);
    }
    // The best path changed. The new best path is usually the merged route, but may be a different
    // route if the merged route evicted the old best path without being better than the others.
    RibDelta.Builder<R> bestPathDeltaBuilder =
        RibDelta.<R>builder().remove(currentBestPathRoute, RouteAdvertisement.Reason.REPLACE);
    if (newBestPathRoute != null) {
      bestPathDeltaBuilder.add(newBestPathRoute);
    }
    return new MultipathRibDelta<>(bestPathDeltaBuilder.build(), multipathDelta);
  }

  /** Returns a {@link MultipathRibDelta} reflecting the removal of the given {@code route} */
  public @Nonnull MultipathRibDelta<R> multipathRemoveRouteGetDelta(R route) {
    if (!isMultipath()) {
      RibDelta<R> multipathDelta = removeRouteGetDelta(route);
      return new MultipathRibDelta<>(multipathDelta, multipathDelta);
    }
    if (!route.equals(getBestPath(route.getNetwork()))) {
      // Since this route is not the best path, the best path delta should be empty
      return new MultipathRibDelta<>(RibDelta.empty(), removeRouteGetDelta(route));
    }
    // This route is the best path. If there is a new best path, add it to best path delta.
    RibDelta<R> multipathDelta = removeRouteGetDelta(route);
    RibDelta.Builder<R> bestPathDeltaBuilder =
        RibDelta.<R>builder().remove(route, RouteAdvertisement.Reason.WITHDRAW);
    Optional.ofNullable(getBestPath(route.getNetwork())).ifPresent(bestPathDeltaBuilder::add);
    return new MultipathRibDelta<>(bestPathDeltaBuilder.build(), multipathDelta);
  }

  @Override
  protected @Nonnull Set<R> computeRoutes() {
    if (!isMultipath()) {
      return getBestPathRoutes();
    }
    Map<NextHop, Map<Prefix, R>> routesByNhAndPrefix = new HashMap<>();
    for (R route : super.computeRoutes()) {
      routesByNhAndPrefix
          .computeIfAbsent(route.getNextHop(), n -> new HashMap<>())
          .compute(
              route.getNetwork(),
              (p, other) ->
                  other == null ? route : Comparators.max(other, route, this::bestPathComparator));
    }
    return routesByNhAndPrefix.values().stream()
        .flatMap(m -> m.values().stream())
        .collect(ImmutableSet.toImmutableSet());
  }

  /** The best path for {@code prefix}, or null if this RIB holds no route for it. */
  private @Nullable R getBestPath(Prefix prefix) {
    R onlyRoute = getOnlyTreeRoute(prefix);
    return onlyRoute != null ? onlyRoute : _bestPathsOfMany.get(prefix);
  }

  /** Passes the best path of every prefix to {@code consumer}. */
  private void forEachBestPath(Consumer<R> consumer) {
    forEachPrefixRoutes(
        consumer,
        routes -> consumer.accept(_bestPathsOfMany.get(routes.iterator().next().getNetwork())));
  }

  public int getNumBestPathRoutes() {
    return _numBestPaths;
  }

  public Set<R> getBestPathRoutes() {
    if (_bestPathRoutes == null) {
      ImmutableSet.Builder<R> routes = ImmutableSet.builder();
      forEachBestPath(routes::add);
      _bestPathRoutes = routes.build();
    }
    return _bestPathRoutes;
  }

  private int compareRouteAsPath(R lhs, R rhs) {
    return compareAsPath(lhs.getAsPath(), rhs.getAsPath());
  }

  private int compareAsPath(AsPath lhs, AsPath rhs) {
    if (_multipathEquivalentAsPathMatchMode == null) {
      // Nothing to do; defer to best-path selection
      return 0;
    }
    return switch (_multipathEquivalentAsPathMatchMode) {
      case EXACT_PATH -> lhs.equals(rhs) ? 0 : -1;
      case FIRST_AS -> {
        AsSet lhsFirstAsSet = lhs.getAsSets().isEmpty() ? AsSet.empty() : lhs.getAsSets().get(0);
        AsSet rhsFirstAsSet = rhs.getAsSets().isEmpty() ? AsSet.empty() : rhs.getAsSets().get(0);
        yield lhsFirstAsSet.equals(rhsFirstAsSet) ? 0 : -1;
      }
      case PATH_LENGTH -> {
        assert lhs.length() == rhs.length();
        yield 0;
      }
    };
  }

  /**
   * Selects the best path for {@code prefix} again, after its routes may have changed.
   *
   * @param previousBestPath its best path before they did
   */
  private void selectBestPath(Prefix prefix, @Nullable R previousBestPath) {
    R bestPath = getOnlyTreeRoute(prefix);
    // optimization - avoid extra computation from override of getRoutes(prefix) in this class
    Set<R> routes = bestPath == null ? super.getRoutes(prefix) : ImmutableSet.of();
    if (!routes.isEmpty()) {
      // Several routes.
      bestPath = Collections.max(routes, this::bestPathComparator);
      _bestPathsOfMany.put(prefix, bestPath);
    } else if (!_bestPathsOfMany.isEmpty()) {
      // No routes, or one that is the best path.
      _bestPathsOfMany.remove(prefix);
    }
    if (Objects.equals(bestPath, previousBestPath)) {
      return;
    }
    _bestPathRoutes = null;
    if (previousBestPath == null) {
      _numBestPaths++;
    } else if (bestPath == null) {
      _numBestPaths--;
    }
  }

  /**
   * Compare two routes for best path selection. Assumes that given routes have already been checked
   * for multipath equivalence, and thus have the same protocol (e/iBGP, same as path length, etc)
   */
  @VisibleForTesting
  int bestPathComparator(R lhs, R rhs) {
    int result;

    // Arrival order tie-breaking (only for eBGP routes) - prefer earlier arrival (lower is better)
    if (_tieBreaker == BgpTieBreaker.ARRIVAL_ORDER
        && lhs.getProtocol() == RoutingProtocol.BGP
        && rhs.getProtocol() == RoutingProtocol.BGP) {
      long lhsArrival = _logicalArrivalTime.getOrDefault(lhs, _logicalClock);
      long rhsArrival = _logicalArrivalTime.getOrDefault(rhs, _logicalClock);
      result = Long.compare(lhsArrival, rhsArrival);
      if (result != 0) {
        return -result;
      }
    }

    if (_tieBreaker == BgpTieBreaker.CLUSTER_LIST_LENGTH) {
      // Prefer lower cluster list length before originator ID (lower is better)
      result = Integer.compare(lhs.getClusterList().size(), rhs.getClusterList().size());
      if (result != 0) {
        return -result;
      }
    }

    // Prefer lower originator router ID (lower is better)
    result = lhs.getOriginatorIp().compareTo(rhs.getOriginatorIp());
    if (result != 0) {
      return -result;
    }

    if (_tieBreaker != BgpTieBreaker.CLUSTER_LIST_LENGTH) {
      // Prefer lower cluster list length after originator ID (lower is better)
      result = Integer.compare(lhs.getClusterList().size(), rhs.getClusterList().size());
      if (result != 0) {
        return -result;
      }
    }

    // Compare ReceivedFrom
    result = compareReceivedFrom(lhs.getReceivedFrom(), rhs.getReceivedFrom());
    if (result != 0) {
      return result;
    }

    // Prefer no path ID, then lower path ID (lower is better, null is lowest)
    Integer lhsPathId = lhs.getPathId();
    Integer rhsPathId = rhs.getPathId();
    if (lhsPathId == null && rhsPathId == null) {
      return 0;
    }
    if (lhsPathId == null) {
      return 1; // lhs preferred (no path ID is lowest)
    }
    if (rhsPathId == null) {
      return -1; // rhs preferred (no path ID is lowest)
    }
    result = Integer.compare(lhsPathId, rhsPathId);
    return -result; // lower is better
  }

  @VisibleForTesting
  static int compareReceivedFrom(ReceivedFrom lhs, ReceivedFrom rhs) {
    // Prefer lower neighbor IP, then break tie on ReceivedFrom subtype, then on
    // ReceivedFromInterface interface if applicable, else yield a tie.

    // Compare neighbor IPs (prefer lower, so negate)
    Ip lhsIp = LegacyReceivedFromToIpConverter.convert(lhs);
    Ip rhsIp = LegacyReceivedFromToIpConverter.convert(rhs);
    int result = lhsIp.compareTo(rhsIp);
    if (result != 0) {
      return -result;
    }

    // Compare ReceivedFrom type preference (higher is better)
    int lhsPref = RECEIVED_FROM_TYPE_PREFERENCE.visit(lhs);
    int rhsPref = RECEIVED_FROM_TYPE_PREFERENCE.visit(rhs);
    result = Integer.compare(lhsPref, rhsPref);
    if (result != 0) {
      return result;
    }

    // Compare interface name if both are ReceivedFromInterface
    return compareReceivedFromInterface(lhs, rhs);
  }

  private static final ReceivedFromVisitor<Integer> RECEIVED_FROM_TYPE_PREFERENCE =
      new ReceivedFromVisitor<Integer>() {
        @Override
        public Integer visitReceivedFromIp(ReceivedFromIp receivedFromIp) {
          return 1;
        }

        @Override
        public Integer visitReceivedFromInterface(ReceivedFromInterface receivedFromInterface) {
          return 0;
        }

        @Override
        public Integer visitReceivedFromSelf() {
          return 2;
        }
      };

  private static int compareReceivedFromInterface(ReceivedFrom lhs, ReceivedFrom rhs) {
    // lhs and rhs should have same type if previously compared via type preference
    assert lhs.getClass().equals(rhs.getClass());
    if (!(lhs instanceof ReceivedFromInterface ilhs)) {
      return 0;
    }
    ReceivedFromInterface irhs = (ReceivedFromInterface) rhs;
    return ilhs.getInterface().compareTo(irhs.getInterface());
  }

  /** Returns {@code true} iff this RIB is configured to be a BGP multipath RIB. */
  public boolean isMultipath() {
    return _maxPaths == null || _maxPaths > 1;
  }

  /**
   * Returns whether best-path selection compares the MEDs of paths with the given AS paths. The
   * neighboring AS of a path is its leftmost AS outside any confederation segment; a path whose
   * leftmost such segment is an AS_SET has no single neighboring AS.
   */
  @VisibleForTesting
  static boolean shouldCompareMed(MedComparisonScope scope, AsPath lhs, AsPath rhs) {
    if (scope == MedComparisonScope.ALWAYS) {
      return true;
    }
    if (scope == MedComparisonScope.NEIGHBOR_AS_OR_CONFEDERATION_OR_SUB_AS
        && haveSameFirstConfederationSubAs(lhs, rhs)) {
      return true;
    }
    AsSet lhsFirst = firstNonConfederationAsSet(lhs);
    AsSet rhsFirst = firstNonConfederationAsSet(rhs);
    if (lhsFirst != null && rhsFirst != null) {
      return lhsFirst.size() == 1 && lhsFirst.equals(rhsFirst);
    }
    if (lhsFirst != null || rhsFirst != null) {
      return false;
    }
    // Neither path has an AS outside the local confederation.
    return switch (scope) {
      case NEIGHBOR_AS -> lhs.getAsSets().isEmpty() && rhs.getAsSets().isEmpty();
      case NEIGHBOR_AS_OR_CONFEDERATION, NEIGHBOR_AS_OR_CONFEDERATION_OR_SUB_AS, ALWAYS -> true;
    };
  }

  private static boolean haveSameFirstConfederationSubAs(AsPath lhs, AsPath rhs) {
    List<AsSet> lhsAsSets = lhs.getAsSets();
    List<AsSet> rhsAsSets = rhs.getAsSets();
    if (lhsAsSets.isEmpty() || rhsAsSets.isEmpty()) {
      return false;
    }
    AsSet lhsFirst = lhsAsSets.get(0);
    return lhsFirst.isConfederationAsSet()
        && lhsFirst.size() == 1
        && lhsFirst.equals(rhsAsSets.get(0));
  }

  private static @Nullable AsSet firstNonConfederationAsSet(AsPath asPath) {
    for (AsSet asSet : asPath.getAsSets()) {
      if (!asSet.isConfederationAsSet()) {
        return asSet;
      }
    }
    return null;
  }

  /** Establish total ordering: Prefer BGP aggregate routes */
  private static int getAggregatePreference(RoutingProtocol protocol) {
    if (protocol == RoutingProtocol.AGGREGATE) {
      return 1;
    } else {
      return 0;
    }
  }

  /**
   * Establish total ordering: BGP aggregate routes preferred over eBGP, which is preferred over
   * iBGP
   */
  private static int getTypeCost(RoutingProtocol protocol) {
    switch (protocol) {
      case AGGREGATE:
        return 2;
      case BGP: // eBGP
        return 1;
      case IBGP:
        return 0;
      default:
        throw new IllegalArgumentException(String.format("Invalid BGP protocol: %s", protocol));
    }
  }

  /**
   * Attempt to calculate the cost to reach given routes next hop IP.
   *
   * @param route bgp route
   * @return if next hop IP matches a route we have, returns the metric for that route; otherwise
   *     {@link Long#MAX_VALUE}
   */
  private long getIgpCostToNextHopIp(R route) {
    if (_mainRib == null) {
      return Long.MAX_VALUE;
    }
    return getIgpCostToNextHopIpHelper(route, 0);
  }

  private long getIgpCostToNextHopIpHelper(AbstractRoute route, int depth) {
    if (depth > MAX_RESOLUTION_DEPTH) {
      return Long.MAX_VALUE;
    }
    assert _mainRib != null;
    return route
        .getNextHop()
        .accept(
            new NextHopVisitor<Long>() {
              @Override
              public Long visitNextHopIp(NextHopIp nextHopIp) {
                // TODO: implement resolution restriction
                Set<AnnotatedRoute<AbstractRoute>> s =
                    _mainRib.longestPrefixMatch(nextHopIp.getIp(), alwaysTrue());
                return s.isEmpty()
                    ? Long.MAX_VALUE
                    : getIgpCostToNextHopIpHelper(
                        s.iterator().next().getAbstractRoute(), depth + 1);
              }

              @Override
              public Long visitNextHopInterface(NextHopInterface nextHopInterface) {
                return route.getMetric();
              }

              @Override
              public Long visitNextHopDiscard(NextHopDiscard nextHopDiscard) {
                return Long.MAX_VALUE;
              }

              @Override
              public Long visitNextHopVrf(NextHopVrf nextHopVrf) {
                // TODO: something better?
                return Long.MAX_VALUE;
              }

              @Override
              public Long visitNextHopVtep(NextHopVtep nextHopVtep) {
                // TODO: something better?
                return Long.MAX_VALUE;
              }
            });
  }

  /**
   * return Cluster List Length for a given route, if appropriate. For non-FRR RIBs, we simply
   * return 0's here to guarantee equivalence.
   *
   * @param route bgp route
   * @return integer representing cluster list length. 0 by default.
   */
  private int getClusterListLength(R route) {
    if (!_clusterListAsIgpCost) {
      return 0;
    }
    return route.getClusterList().size();
  }

  @VisibleForTesting
  @Nonnull
  Map<R, Long> getArrivalTimeForTesting() {
    Map<R, Long> out = new HashMap<>(_logicalArrivalTime.size());
    for (ObjectLongCursor<R> c : _logicalArrivalTime) {
      out.put(c.key, c.value);
    }
    return out;
  }
}
