package org.batfish.datamodel;

import static com.google.common.base.MoreObjects.firstNonNull;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.RuntimeJsonMappingException;
import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import com.google.common.collect.ImmutableList;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.common.util.BatfishObjectMapper;
import org.batfish.vendor.VendorStructureId;

/**
 * Filter list for IPV4 routes. Performs filtering on IPv4 prefixes with access-list-like behavior
 * (match in order, with an implicit "deny all" at the end).
 */
public class RouteFilterList implements Serializable {
  private static final String PROP_LINES = "lines";
  private static final String PROP_NAME = "name";
  private static final String PROP_VENDOR_STRUCTURE_ID = "vendorStructureId";

  private final Supplier<Set<Prefix>> _deniedCache;

  private final @Nonnull ImmutableList<RouteFilterLine> _lines;

  private final @Nullable String _name;

  private final @Nullable VendorStructureId _vendorStructureId;

  private final Supplier<Set<Prefix>> _permittedCache;

  private static class CacheSupplier implements Supplier<Set<Prefix>>, Serializable {

    @Override
    public Set<Prefix> get() {
      return Collections.newSetFromMap(new ConcurrentHashMap<>());
    }
  }

  @JsonCreator
  private static RouteFilterList create(
      @JsonProperty(PROP_NAME) @Nullable String name,
      @JsonProperty(PROP_LINES) @Nullable List<RouteFilterLine> lines,
      @JsonProperty(PROP_VENDOR_STRUCTURE_ID) @Nullable VendorStructureId vendorStructureId) {
    return new RouteFilterList(name, firstNonNull(lines, ImmutableList.of()), vendorStructureId);
  }

  /** Create an empty route filter list (with no lines) */
  public RouteFilterList(@Nullable String name) {
    this(name, ImmutableList.of());
  }

  public RouteFilterList(@Nullable String name, @Nonnull List<RouteFilterLine> lines) {
    this(name, lines, null);
  }

  public RouteFilterList(
      @Nullable String name,
      @Nonnull List<RouteFilterLine> lines,
      @Nullable VendorStructureId vendorStructureId) {
    _name = name;
    _deniedCache = Suppliers.memoize(new CacheSupplier());
    _permittedCache = Suppliers.memoize(new CacheSupplier());
    _lines = ImmutableList.copyOf(lines);
    _vendorStructureId = vendorStructureId;
  }

  @Override
  public boolean equals(Object o) {
    if (o == this) {
      return true;
    } else if (!(o instanceof RouteFilterList)) {
      return false;
    }
    RouteFilterList other = (RouteFilterList) o;
    return other._lines.equals(_lines);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(_lines);
  }

  @JsonProperty(PROP_NAME)
  public @Nullable String getName() {
    return _name;
  }

  /** The lines against which to check an IPV4 route */
  @JsonProperty(PROP_LINES)
  public @Nonnull List<RouteFilterLine> getLines() {
    return _lines;
  }

  @JsonProperty(PROP_VENDOR_STRUCTURE_ID)
  public @Nullable VendorStructureId getVendorStructureId() {
    return _vendorStructureId;
  }

  /**
   * A list with fewer lines than this is scanned on every call. A longer one remembers its answer
   * for each prefix it is asked about. That costs a map entry per list and prefix that is never
   * released, and where every device tests its routes against a few short lists it is an entry per
   * device, list, and route.
   */
  private static final int MIN_LINES_TO_CACHE = 9;

  private boolean scanLines(Prefix prefix) {
    for (RouteFilterLine line : _lines) {
      if (line.getIpWildcard().containsIp(prefix.getStartIp())) {
        int prefixLength = prefix.getPrefixLength();
        SubRange range = line.getLengthRange();
        if (prefixLength >= range.getStart() && prefixLength <= range.getEnd()) {
          return line.getAction() == LineAction.PERMIT;
        }
      }
    }
    return false;
  }

  private boolean evaluatePrefix(Prefix prefix) {
    boolean accept = scanLines(prefix);
    if (accept) {
      _permittedCache.get().add(prefix);
    } else {
      _deniedCache.get().add(prefix);
    }
    return accept;
  }

  /** Check if a given prefix is permitted by this filter list. */
  public boolean permits(Prefix prefix) {
    if (_lines.size() < MIN_LINES_TO_CACHE) {
      return scanLines(prefix);
    }
    if (_deniedCache.get().contains(prefix)) {
      return false;
    } else if (_permittedCache.get().contains(prefix)) {
      return true;
    }
    return evaluatePrefix(prefix);
  }

  /**
   * Returns a JSON string that represents the definition of this object, ignoring any irrelevant
   * fields.
   *
   * <p>Can be used for JSON-based comparison in questions line compareSameName.
   */
  @JsonIgnore
  public String definitionJson() {
    try {
      return BatfishObjectMapper.writePrettyString(_lines);
    } catch (JsonProcessingException e) {
      throw new RuntimeJsonMappingException("Could not map lines to JSON");
    }
  }
}
