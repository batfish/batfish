package org.batfish.datamodel;

import static com.google.common.base.Preconditions.checkArgument;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.Range;
import java.io.Serializable;
import java.util.AbstractList;
import java.util.Arrays;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;

/**
 * A set of IPv4 addresses, held as its maximal ranges of consecutive addresses.
 *
 * <p>Union, intersection, difference, and complement return the resulting set. The same operations
 * on {@link AclIpSpace} return an expression that holds each operand.
 */
@ParametersAreNonnullByDefault
public final class IpRangeSet implements Comparable<IpRangeSet>, Serializable {
  private static final long MAX_IP = 0xFFFFFFFFL;

  /** The set with no addresses. */
  public static final IpRangeSet EMPTY = new IpRangeSet(new int[0]);

  /** The set of all addresses. */
  public static final IpRangeSet UNIVERSE = new IpRangeSet(new int[] {0, (int) MAX_IP});

  /**
   * The first and last address of each range as unsigned ints, in ascending order. Ranges neither
   * overlap nor touch.
   */
  private final @Nonnull int[] _bounds;

  private IpRangeSet(int[] bounds) {
    _bounds = bounds;
  }

  public static @Nonnull IpRangeSet of(Ip ip) {
    return range(ip.asLong(), ip.asLong());
  }

  public static @Nonnull IpRangeSet of(Prefix prefix) {
    return range(prefix.getStartIp().asLong(), prefix.getEndIp().asLong());
  }

  /** The addresses from {@code low} through {@code high}. */
  public static @Nonnull IpRangeSet range(Ip low, Ip high) {
    checkArgument(
        low.asLong() <= high.asLong(), "Invalid range: low %s is above high %s", low, high);
    return range(low.asLong(), high.asLong());
  }

  private static @Nonnull IpRangeSet range(long low, long high) {
    return new IpRangeSet(new int[] {(int) low, (int) high});
  }

  public static @Nonnull Builder builder() {
    return new Builder();
  }

  /** Builds the union of many addresses, prefixes, ranges, and sets in one pass. */
  public static final class Builder {
    /** One key per range added: first address in the high half, last in the low half. */
    private @Nonnull long[] _keys = new long[8];

    private int _size;

    private Builder() {}

    public @Nonnull Builder add(Ip ip) {
      return add(ip.asLong(), ip.asLong());
    }

    public @Nonnull Builder add(Prefix prefix) {
      return add(prefix.getStartIp().asLong(), prefix.getEndIp().asLong());
    }

    public @Nonnull Builder addRange(Ip low, Ip high) {
      checkArgument(
          low.asLong() <= high.asLong(), "Invalid range: low %s is above high %s", low, high);
      return add(low.asLong(), high.asLong());
    }

    public @Nonnull Builder addAll(IpRangeSet ranges) {
      int[] bounds = ranges._bounds;
      ensureCapacity(_size + bounds.length / 2);
      for (int i = 0; i < bounds.length; i += 2) {
        add(unsigned(bounds[i]), unsigned(bounds[i + 1]));
      }
      return this;
    }

    private @Nonnull Builder add(long low, long high) {
      ensureCapacity(_size + 1);
      // Flip the sign bit so that sorting the keys as signed longs orders them as unsigned.
      _keys[_size++] = ((low << 32) | high) ^ Long.MIN_VALUE;
      return this;
    }

    private void ensureCapacity(int capacity) {
      if (capacity > _keys.length) {
        _keys = Arrays.copyOf(_keys, Math.max(capacity, 2 * _keys.length));
      }
    }

    public @Nonnull IpRangeSet build() {
      if (_size == 0) {
        return EMPTY;
      }
      Arrays.sort(_keys, 0, _size);
      BoundsBuilder merged = new BoundsBuilder(_size);
      long low = -1;
      long high = -1;
      for (int i = 0; i < _size; i++) {
        long key = _keys[i] ^ Long.MIN_VALUE;
        long nextLow = key >>> 32;
        long nextHigh = key & MAX_IP;
        if (i == 0) {
          low = nextLow;
          high = nextHigh;
        } else if (nextLow <= high + 1) {
          high = Math.max(high, nextHigh);
        } else {
          merged.add(low, high);
          low = nextLow;
          high = nextHigh;
        }
      }
      merged.add(low, high);
      return merged.build();
    }
  }

  /** Accumulates ranges that are already in order and neither overlap nor touch. */
  private static final class BoundsBuilder {
    private @Nonnull int[] _bounds;
    private int _size;

    BoundsBuilder(int expectedRanges) {
      _bounds = new int[2 * Math.max(expectedRanges, 1)];
    }

    void add(long low, long high) {
      if (_size == _bounds.length) {
        _bounds = Arrays.copyOf(_bounds, 2 * _bounds.length);
      }
      _bounds[_size++] = (int) low;
      _bounds[_size++] = (int) high;
    }

    @Nonnull
    IpRangeSet build() {
      if (_size == 0) {
        return EMPTY;
      }
      return new IpRangeSet(_size == _bounds.length ? _bounds : Arrays.copyOf(_bounds, _size));
    }
  }

  private static long unsigned(int ip) {
    return ip & MAX_IP;
  }

  /**
   * The index into {@code bounds} of the first range, at or after the one at index {@code from},
   * that ends at or after {@code ip}; {@code bounds.length} if there is none.
   *
   * <p>Takes time logarithmic in the distance to that range, so a walk of a small set against a
   * large one skips the ranges of the large set it does not touch.
   */
  private static int seek(int[] bounds, int from, long ip) {
    int count = bounds.length >>> 1;
    // Every range before low ends before ip. The range at high, if there is one, ends at or after
    // it, once the loop below is done.
    int low = from >>> 1;
    int high = low;
    long step = 1;
    while (high < count && unsigned(bounds[2 * high + 1]) < ip) {
      low = high + 1;
      high = (int) Math.min(count, high + step);
      step <<= 1;
    }
    while (low < high) {
      int mid = (low + high) >>> 1;
      if (unsigned(bounds[2 * mid + 1]) < ip) {
        low = mid + 1;
      } else {
        high = mid;
      }
    }
    return 2 * low;
  }

  public boolean isEmpty() {
    return _bounds.length == 0;
  }

  /** Whether this is the set of all addresses. */
  public boolean isUniverse() {
    return _bounds.length == 2 && _bounds[0] == 0 && _bounds[1] == (int) MAX_IP;
  }

  public boolean containsIp(Ip ip) {
    long value = ip.asLong();
    int i = seek(_bounds, 0, value);
    return i < _bounds.length && unsigned(_bounds[i]) <= value;
  }

  /** The ranges of this set, in ascending order. Each is closed. */
  public @Nonnull List<Range<Ip>> getRanges() {
    return new AbstractList<Range<Ip>>() {
      @Override
      public Range<Ip> get(int index) {
        return Range.closed(
            Ip.create(unsigned(_bounds[2 * index])), Ip.create(unsigned(_bounds[2 * index + 1])));
      }

      @Override
      public int size() {
        return _bounds.length / 2;
      }
    };
  }

  public @Nonnull IpRangeSet union(IpRangeSet other) {
    if (isEmpty()) {
      return other;
    } else if (other.isEmpty()) {
      return this;
    }
    int[] a = _bounds;
    int[] b = other._bounds;
    BoundsBuilder union = new BoundsBuilder((a.length + b.length) / 2);
    int i = 0;
    int j = 0;
    long low = -1;
    long high = -1;
    while (i < a.length || j < b.length) {
      long nextLow;
      long nextHigh;
      if (j == b.length || (i < a.length && unsigned(a[i]) <= unsigned(b[j]))) {
        nextLow = unsigned(a[i]);
        nextHigh = unsigned(a[i + 1]);
        i += 2;
      } else {
        nextLow = unsigned(b[j]);
        nextHigh = unsigned(b[j + 1]);
        j += 2;
      }
      if (low < 0) {
        low = nextLow;
        high = nextHigh;
      } else if (nextLow <= high + 1) {
        high = Math.max(high, nextHigh);
      } else {
        union.add(low, high);
        low = nextLow;
        high = nextHigh;
      }
    }
    union.add(low, high);
    return union.build();
  }

  public @Nonnull IpRangeSet intersection(IpRangeSet other) {
    // Walk the set with fewer ranges, seeking in the other.
    int[] a = _bounds.length <= other._bounds.length ? _bounds : other._bounds;
    int[] b = a == _bounds ? other._bounds : _bounds;
    if (a.length == 0) {
      return EMPTY;
    }
    BoundsBuilder intersection = new BoundsBuilder(a.length / 2);
    int j = 0;
    for (int i = 0; i < a.length && j < b.length; i += 2) {
      long low = unsigned(a[i]);
      long high = unsigned(a[i + 1]);
      j = seek(b, j, low);
      for (int k = j; k < b.length && unsigned(b[k]) <= high; k += 2) {
        intersection.add(Math.max(low, unsigned(b[k])), Math.min(high, unsigned(b[k + 1])));
      }
    }
    return intersection.build();
  }

  /** The addresses in this set that are not in {@code other}. */
  public @Nonnull IpRangeSet difference(IpRangeSet other) {
    if (isEmpty() || other.isEmpty()) {
      return this;
    }
    int[] a = _bounds;
    int[] b = other._bounds;
    BoundsBuilder difference = new BoundsBuilder(a.length / 2);
    int j = 0;
    for (int i = 0; i < a.length; i += 2) {
      // What is left of this range starts at low.
      long low = unsigned(a[i]);
      long high = unsigned(a[i + 1]);
      j = seek(b, j, low);
      for (int k = j; k < b.length && low <= high && unsigned(b[k]) <= high; k += 2) {
        if (unsigned(b[k]) > low) {
          difference.add(low, unsigned(b[k]) - 1);
        }
        low = unsigned(b[k + 1]) + 1;
      }
      if (low <= high) {
        difference.add(low, high);
      }
    }
    return difference.build();
  }

  public @Nonnull IpRangeSet complement() {
    BoundsBuilder complement = new BoundsBuilder(_bounds.length / 2 + 1);
    long low = 0;
    for (int i = 0; i < _bounds.length; i += 2) {
      if (unsigned(_bounds[i]) > low) {
        complement.add(low, unsigned(_bounds[i]) - 1);
      }
      low = unsigned(_bounds[i + 1]) + 1;
    }
    if (low <= MAX_IP) {
      complement.add(low, MAX_IP);
    }
    return complement.build();
  }

  /**
   * This set as an {@link IpSpace}. A set that is empty, every address, one address, or one prefix
   * is the space for that: {@link AclIpSpace} simplifies on the first two, and the spaces for the
   * last two are interned.
   */
  public @Nonnull IpSpace toIpSpace() {
    if (isEmpty()) {
      return EmptyIpSpace.INSTANCE;
    } else if (isUniverse()) {
      return UniverseIpSpace.INSTANCE;
    } else if (_bounds.length == 2) {
      long low = unsigned(_bounds[0]);
      long size = unsigned(_bounds[1]) - low + 1;
      if (size == 1) {
        return Ip.create(low).toIpSpace();
      } else if (Long.bitCount(size) == 1 && (low & (size - 1)) == 0) {
        // As many addresses as a prefix has, starting where one of that length starts.
        return Prefix.create(
                Ip.create(low), Prefix.MAX_PREFIX_LENGTH - Long.numberOfTrailingZeros(size))
            .toIpSpace();
      }
    }
    return IpRangeSetIpSpace.create(this);
  }

  @Override
  public int compareTo(IpRangeSet o) {
    int common = Math.min(_bounds.length, o._bounds.length);
    for (int i = 0; i < common; i++) {
      int cmp = Integer.compareUnsigned(_bounds[i], o._bounds[i]);
      if (cmp != 0) {
        return cmp;
      }
    }
    return Integer.compare(_bounds.length, o._bounds.length);
  }

  @Override
  public boolean equals(@Nullable Object o) {
    if (this == o) {
      return true;
    } else if (!(o instanceof IpRangeSet)) {
      return false;
    }
    return Arrays.equals(_bounds, ((IpRangeSet) o)._bounds);
  }

  @Override
  public int hashCode() {
    return Arrays.hashCode(_bounds);
  }

  @JsonValue
  private @Nonnull List<String> toJson() {
    ImmutableList.Builder<String> ranges =
        ImmutableList.builderWithExpectedSize(_bounds.length / 2);
    for (int i = 0; i < _bounds.length; i += 2) {
      Ip low = Ip.create(unsigned(_bounds[i]));
      ranges.add(
          _bounds[i] == _bounds[i + 1]
              ? low.toString()
              : low + "-" + Ip.create(unsigned(_bounds[i + 1])));
    }
    return ranges.build();
  }

  @JsonCreator
  private static @Nonnull IpRangeSet fromJson(@Nullable List<String> ranges) {
    Builder builder = builder();
    if (ranges != null) {
      for (String range : ranges) {
        int dash = range.indexOf('-');
        if (dash < 0) {
          builder.add(Ip.parse(range));
        } else {
          builder.addRange(Ip.parse(range.substring(0, dash)), Ip.parse(range.substring(dash + 1)));
        }
      }
    }
    return builder.build();
  }

  @Override
  public String toString() {
    return toJson().toString();
  }
}
