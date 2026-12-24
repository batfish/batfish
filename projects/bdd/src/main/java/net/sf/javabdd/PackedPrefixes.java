package net.sf.javabdd;

import com.google.common.annotations.VisibleForTesting;
import java.util.Arrays;

/**
 * Prefixes of an integer, each packed into one long so that an array of them can be sorted: the
 * prefix's value, with the bits after its length cleared, above its length. A packed prefix is not
 * negative, and sorting packed prefixes orders them by value and then by length, which puts a
 * prefix before every prefix inside it.
 *
 * <p>Used by {@link JFactory#orPrefixes}.
 */
final class PackedPrefixes {
  /** The number of low bits of a packed prefix that hold its length. */
  private static final int LENGTH_BITS = 6;

  /** The most bits of an integer whose prefixes can be packed. */
  static final int MAX_BITS = Long.SIZE - 1 - LENGTH_BITS;

  /**
   * Packs the prefix of the given length of {@code value}, an integer of at most {@link #MAX_BITS}
   * bits. The bits of {@code value} after the length must be 0.
   */
  static long pack(long value, int length) {
    return (value << LENGTH_BITS) | length;
  }

  /** The value of a packed prefix. */
  static long value(long prefix) {
    return prefix >>> LENGTH_BITS;
  }

  /** The length of a packed prefix. */
  static int length(long prefix) {
    return (int) (prefix & ((1 << LENGTH_BITS) - 1));
  }

  /**
   * Sorts the given packed prefixes of an integer of {@code numBits} bits, and moves those that are
   * not inside another to the front, still sorted. Returns how many those are; the rest of the
   * array is unspecified. Of equal prefixes one is kept.
   */
  static int sortDisjoint(long[] prefixes, int numBits) {
    if (prefixes.length == 0) {
      return 0;
    }
    boolean inOrder = true;
    for (int i = 1; i < prefixes.length && inOrder; i++) {
      inOrder = prefixes[i - 1] <= prefixes[i];
    }
    if (!inOrder) {
      if (prefixes.length < RADIX_SORT_MIN) {
        Arrays.sort(prefixes);
      } else {
        radixSort(prefixes, numBits + LENGTH_BITS);
      }
    }
    /* A prefix sorts before every prefix inside it, and after sorting a prefix that is not inside
     * the last one kept is not inside any earlier one either. */
    int kept = 1;
    long lastValue = value(prefixes[0]);
    int lastShift = numBits - length(prefixes[0]);
    for (int i = 1; i < prefixes.length; i++) {
      long value = value(prefixes[i]);
      if (value >>> lastShift == lastValue >>> lastShift) {
        continue;
      }
      prefixes[kept++] = prefixes[i];
      lastValue = value;
      lastShift = numBits - length(prefixes[i]);
    }
    return kept;
  }

  /** Arrays of at least this many prefixes are sorted by {@link #radixSort}. */
  @VisibleForTesting static final int RADIX_SORT_MIN = 512;

  private static final int RADIX_BITS = 11;

  /**
   * Sorts {@code keys}, which are not negative and have no bits set from {@code keyBits} on. A
   * radix sort, least significant digit first: for thousands of keys in no particular order it
   * takes a fraction of the time of a comparison sort.
   */
  @VisibleForTesting
  static void radixSort(long[] keys, int keyBits) {
    int length = keys.length;
    int mask = (1 << RADIX_BITS) - 1;
    int[] positions = new int[1 << RADIX_BITS];
    long[] from = keys;
    long[] to = new long[length];
    for (int shift = 0; shift < keyBits; shift += RADIX_BITS) {
      Arrays.fill(positions, 0);
      for (int i = 0; i < length; i++) {
        positions[(int) (from[i] >>> shift) & mask]++;
      }
      if (positions[(int) (from[0] >>> shift) & mask] == length) {
        // all keys have the same digit
        continue;
      }
      int position = 0;
      for (int digit = 0; digit <= mask; digit++) {
        int count = positions[digit];
        positions[digit] = position;
        position += count;
      }
      for (int i = 0; i < length; i++) {
        long key = from[i];
        to[positions[(int) (key >>> shift) & mask]++] = key;
      }
      long[] swap = from;
      from = to;
      to = swap;
    }
    if (from != keys) {
      System.arraycopy(from, 0, keys, 0, length);
    }
  }

  private PackedPrefixes() {}
}
