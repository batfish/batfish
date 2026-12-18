package net.sf.javabdd;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.lessThan;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Tests of {@link PackedPrefixes}. Most use prefixes of a 4-bit integer, written as their bits:
 * {@code p("10")} is the packed prefix 10xx.
 */
class PackedPrefixesTest {
  private static final int NUM_BITS = 4;

  private static long p(String bits) {
    long value = bits.isEmpty() ? 0 : Long.parseLong(bits, 2) << (NUM_BITS - bits.length());
    return PackedPrefixes.pack(value, bits.length());
  }

  /** The prefixes that {@link PackedPrefixes#sortDisjoint} keeps of the given ones. */
  private static long[] sortDisjoint(int numBits, long... prefixes) {
    long[] sorted = prefixes.clone();
    int kept = PackedPrefixes.sortDisjoint(sorted, numBits);
    return Arrays.copyOf(sorted, kept);
  }

  /** Whether packed prefix {@code a} of a {@code numBits} integer contains {@code b}. */
  private static boolean contains(long a, long b, int numBits) {
    int shift = numBits - PackedPrefixes.length(a);
    return PackedPrefixes.length(a) <= PackedPrefixes.length(b)
        && PackedPrefixes.value(a) >>> shift == PackedPrefixes.value(b) >>> shift;
  }

  /** {@code count} random packed prefixes of a {@code numBits} integer, {@code minLength} up. */
  private static long[] randomPrefixes(Random random, int count, int numBits, int minLength) {
    long[] prefixes = new long[count];
    for (int i = 0; i < count; i++) {
      int length = minLength + random.nextInt(numBits - minLength + 1);
      long value = random.nextLong() >>> (Long.SIZE - numBits);
      long mask = length == 0 ? 0 : (-1L >>> (Long.SIZE - length)) << (numBits - length);
      prefixes[i] = PackedPrefixes.pack(value & mask, length);
    }
    return prefixes;
  }

  @Test
  void testPack() {
    long prefix = PackedPrefixes.pack(0b1010, 3);
    assertEquals(0b1010, PackedPrefixes.value(prefix));
    assertEquals(3, PackedPrefixes.length(prefix));

    // the widest integer and the longest prefix of it
    long widest = PackedPrefixes.pack((1L << PackedPrefixes.MAX_BITS) - 1, PackedPrefixes.MAX_BITS);
    assertEquals((1L << PackedPrefixes.MAX_BITS) - 1, PackedPrefixes.value(widest));
    assertEquals(PackedPrefixes.MAX_BITS, PackedPrefixes.length(widest));
    assertThat(0L, lessThan(widest));
  }

  @Test
  void testPack_order() {
    // by value, then by length: a prefix comes before every prefix inside it.
    assertThat(p("0"), lessThan(p("1")));
    assertThat(p("011"), lessThan(p("10")));
    assertThat(p(""), lessThan(p("0")));
    assertThat(p("10"), lessThan(p("100")));
    assertThat(p("10"), lessThan(p("1011")));
  }

  @Test
  void testSortDisjoint() {
    // no prefixes
    assertThat(sortDisjoint(NUM_BITS), equalTo(new long[] {}));
    assertThat(sortDisjoint(NUM_BITS, p("10")), equalTo(new long[] {p("10")}));
    // disjoint prefixes are all kept, sorted.
    assertThat(
        sortDisjoint(NUM_BITS, p("1001"), p("000"), p("11"), p("01")),
        equalTo(new long[] {p("000"), p("01"), p("1001"), p("11")}));
    // also when they are in order already
    assertThat(
        sortDisjoint(NUM_BITS, p("000"), p("01"), p("1001"), p("11")),
        equalTo(new long[] {p("000"), p("01"), p("1001"), p("11")}));
    // adjacent prefixes are not merged.
    assertThat(sortDisjoint(NUM_BITS, p("1"), p("0")), equalTo(new long[] {p("0"), p("1")}));
  }

  @Test
  void testSortDisjoint_duplicates() {
    assertThat(
        sortDisjoint(NUM_BITS, p("10"), p("011"), p("10"), p("011"), p("10")),
        equalTo(new long[] {p("011"), p("10")}));
  }

  @Test
  void testSortDisjoint_nested() {
    // 1 contains 101 and 1100, whichever comes first.
    assertThat(
        sortDisjoint(NUM_BITS, p("1"), p("101"), p("01"), p("1100")),
        equalTo(new long[] {p("01"), p("1")}));
    assertThat(
        sortDisjoint(NUM_BITS, p("1100"), p("01"), p("101"), p("1")),
        equalTo(new long[] {p("01"), p("1")}));
    // a prefix inside one that is itself inside another
    assertThat(sortDisjoint(NUM_BITS, p("0101"), p("010"), p("01")), equalTo(new long[] {p("01")}));
    // 11 is inside 1, although 101 sorts between them.
    assertThat(sortDisjoint(NUM_BITS, p("11"), p("101"), p("1")), equalTo(new long[] {p("1")}));
    // the prefix of length 0 contains every other.
    assertThat(sortDisjoint(NUM_BITS, p("01"), p(""), p("111")), equalTo(new long[] {p("")}));
  }

  @Test
  void testSortDisjoint_random() {
    Random random = new Random(1);
    // below and above the size from which the radix sort is used. From length 0, the prefix of
    // length 0 is among the many and only it is kept; from 8, many are nested; from 20, few.
    for (int size : new int[] {2, 30, PackedPrefixes.RADIX_SORT_MIN - 1, 2000}) {
      for (int minLength : new int[] {0, 8, 20}) {
        long[] prefixes = randomPrefixes(random, size, 32, minLength);
        long[] kept = sortDisjoint(32, prefixes);

        // what is kept: every prefix that is inside no other, once, sorted.
        long[] expected =
            Arrays.stream(prefixes)
                .filter(p -> Arrays.stream(prefixes).noneMatch(q -> q != p && contains(q, p, 32)))
                .sorted()
                .distinct()
                .toArray();
        assertThat("size " + size + " from length " + minLength, kept, equalTo(expected));
      }
    }
  }

  @Test
  void testSortDisjoint_widestInteger() {
    Random random = new Random(2);
    int numBits = PackedPrefixes.MAX_BITS;
    long[] prefixes = randomPrefixes(random, 1000, numBits, numBits - 8);
    long[] expected = Arrays.stream(prefixes).sorted().distinct().toArray();

    // long random prefixes of a wide integer are disjoint, so only the duplicates go.
    assertThat(sortDisjoint(numBits, prefixes), equalTo(expected));
  }

  @Test
  void testRadixSort() {
    Random random = new Random(3);
    // key widths that take one digit, several, and all of a long but its sign
    for (int keyBits : new int[] {6, 11, 17, 38, 63}) {
      long[] keys = new long[3000];
      for (int i = 0; i < keys.length; i++) {
        keys[i] = random.nextLong() >>> (Long.SIZE - keyBits);
      }
      long[] expected = keys.clone();
      Arrays.sort(expected);

      PackedPrefixes.radixSort(keys, keyBits);

      assertThat("keyBits " + keyBits, keys, equalTo(expected));
    }
  }

  @Test
  void testRadixSort_equalKeys() {
    long[] keys = new long[100];
    Arrays.fill(keys, 12345L);

    PackedPrefixes.radixSort(keys, 38);

    long[] expected = new long[100];
    Arrays.fill(expected, 12345L);
    assertThat(keys, equalTo(expected));
  }
}
