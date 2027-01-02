package org.batfish.dataplane.rib;

import com.carrotsearch.hppc.ObjectObjectHashMap;
import com.carrotsearch.hppc.cursors.ObjectCursor;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;
import org.batfish.datamodel.AbstractRouteDecorator;
import org.batfish.datamodel.Prefix;

/**
 * Maps a prefix to the insertion-ordered set of routes a RIB was offered for it but does not hold,
 * because it prefers other routes for that prefix, so one can be restored when a better route is
 * withdrawn.
 *
 * <p>Only prefixes that were offered a losing route have an entry; on most snapshots that is a
 * small fraction of the RIB. Nearly every such prefix has only one or two backups, so a value is
 * the route itself when there is exactly one and a small list otherwise, rather than a per-prefix
 * set carrying its own hash table.
 *
 * <p>Ordering is per prefix: {@link #values} returns routes grouped by prefix, not in global
 * insertion order.
 */
@ParametersAreNonnullByDefault
final class BackupRoutes<R extends AbstractRouteDecorator> {

  // Open addressing rather than a java.util.HashMap, which spends a node on every entry.
  private final ObjectObjectHashMap<Prefix, Object> _byPrefix = new RepeatableOrderMap();

  /**
   * Iterates in an order that depends only on what was put in the map and when, as a {@link
   * java.util.HashMap} does. hppc otherwise starts each iteration at a different slot, and {@link
   * #values()} would return a RIB's backup routes in a different order on every run.
   */
  private static final class RepeatableOrderMap extends ObjectObjectHashMap<Prefix, Object> {
    @Override
    protected int nextIterationSeed() {
      return 0;
    }
  }

  /** Adds {@code route} under {@code prefix}, if not already present. */
  @SuppressWarnings("unchecked")
  void put(Prefix prefix, R route) {
    Object existing = _byPrefix.get(prefix);
    if (existing == null) {
      _byPrefix.put(prefix, route);
      return;
    }
    if (!(existing instanceof List)) {
      if (existing.equals(route)) {
        return;
      }
      List<R> grown = new ArrayList<>(2);
      grown.add((R) existing);
      grown.add(route);
      _byPrefix.put(prefix, grown);
      return;
    }
    List<R> routes = (List<R>) existing;
    if (!routes.contains(route)) {
      routes.add(route);
    }
  }

  /** The routes stored under {@code prefix} in insertion order, or empty if there are none. */
  @SuppressWarnings("unchecked")
  @Nonnull
  Set<R> get(Prefix prefix) {
    Object existing = _byPrefix.get(prefix);
    if (existing == null) {
      return ImmutableSet.of();
    }
    if (!(existing instanceof List)) {
      return ImmutableSet.of((R) existing);
    }
    return ImmutableSet.copyOf((List<R>) existing);
  }

  /**
   * The routes stored under {@code prefix} in insertion order, as a read-only view that is valid
   * until this is next modified. Empty if there are none. Unlike {@link #get}, does not copy.
   */
  @SuppressWarnings("unchecked")
  @Nonnull
  Collection<R> getView(Prefix prefix) {
    Object existing = _byPrefix.get(prefix);
    if (existing == null) {
      return ImmutableList.of();
    }
    if (!(existing instanceof List)) {
      return ImmutableList.of((R) existing);
    }
    return Collections.unmodifiableList((List<R>) existing);
  }

  /** Whether {@code route} is stored under {@code prefix}. */
  @SuppressWarnings("unchecked")
  boolean containsEntry(Prefix prefix, R route) {
    Object existing = _byPrefix.get(prefix);
    if (existing == null) {
      return false;
    }
    if (!(existing instanceof List)) {
      return existing.equals(route);
    }
    return ((List<R>) existing).contains(route);
  }

  /** Removes {@code route} from {@code prefix}, if present. */
  @SuppressWarnings("unchecked")
  void remove(Prefix prefix, R route) {
    Object existing = _byPrefix.get(prefix);
    if (existing == null) {
      return;
    }
    if (!(existing instanceof List)) {
      if (existing.equals(route)) {
        _byPrefix.remove(prefix);
      }
      return;
    }
    List<R> routes = (List<R>) existing;
    routes.remove(route);
    if (routes.isEmpty()) {
      _byPrefix.remove(prefix);
    } else if (routes.size() == 1) {
      _byPrefix.put(prefix, routes.get(0));
    }
  }

  /** Every stored route. See the class javadoc on ordering. */
  @SuppressWarnings("unchecked")
  @Nonnull
  Collection<R> values() {
    List<R> out = new ArrayList<>(_byPrefix.size());
    for (ObjectCursor<Object> cursor : _byPrefix.values()) {
      Object value = cursor.value;
      if (value instanceof List) {
        out.addAll((List<R>) value);
      } else {
        out.add((R) value);
      }
    }
    return out;
  }

  void clear() {
    _byPrefix.clear();
  }
}
