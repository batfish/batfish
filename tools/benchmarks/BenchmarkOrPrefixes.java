package tools.benchmarks;

import java.util.Random;
import java.util.concurrent.TimeUnit;
import net.sf.javabdd.BDD;
import net.sf.javabdd.BDDFactory;
import net.sf.javabdd.JFactory;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

/**
 * The union of a set of prefixes of a 32-bit integer (IP prefixes, say) as a BDD, built in two ways
 * that give the same BDD:
 *
 * <ul>
 *   <li>{@link #benchCubesAndOrAll}: {@link BDDFactory#cube} of each prefix, united by {@link
 *       BDDFactory#orAll}. {@link #benchCubes} is its first half alone, the cube per prefix.
 *   <li>{@link #benchOrPrefixes}: {@link BDDFactory#orPrefixes}, from the prefixes.
 * </ul>
 *
 * <p>The sets are generated, in two shapes (see {@link Shape}), and are in no particular order.
 *
 * <p>Every invocation unites the next of many sets, and builds its BDD anew:
 *
 * <ul>
 *   <li>Uniting the same set again would measure the factory's operation cache, which returns the
 *       earlier result, rather than the construction.
 *   <li>The factory starts with a small node table ({@link #INITIAL_NODES}), so it soon collects
 *       the nodes that earlier unions left behind, and empties its caches with them. There are
 *       enough sets ({@link #TOTAL_PREFIXES} prefixes in all) that this happens many times before a
 *       set comes round again.
 * </ul>
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(1)
@Warmup(iterations = 3, time = 3)
@Measurement(iterations = 5, time = 5)
public class BenchmarkOrPrefixes {
  /** Where the prefixes of a set are. In both shapes half are /24s and the rest /25 to /32. */
  public enum Shape {
    /** Each prefix is at a random address. */
    UNIFORM,
    /**
     * The prefixes are in runs of up to 256 subnets that follow one another, half of them directly
     * and half after a gap of one to three subnets of the same size, each run starting at a random
     * /16: the way the networks of a routing table fill the blocks they are allocated from.
     */
    CLUSTERED
  }

  /** The number of prefixes in all the sets of a trial together. */
  private static final int TOTAL_PREFIXES = 2_000_000;

  /** The size of the factory's node table at the start; it grows when a union needs more. */
  private static final int INITIAL_NODES = 100_000;

  /** One operation cache entry per this many nodes. */
  private static final int CACHE_RATIO = 8;

  private static final int MAX_RUN = 256;

  private static final int NUM_BITS = 32;

  @Param({"10", "100", "1000", "10000", "100000"})
  public int _numPrefixes;

  @Param({"UNIFORM", "CLUSTERED"})
  public Shape _shape;

  private BDDFactory _factory;

  /** The variables of the integer's bits, most significant first. */
  private BDD[] _vars;

  /** The sets: the values and the lengths of the prefixes of each. */
  private long[][] _values;

  private int[][] _lengths;

  /** The set of the next invocation. */
  private int _next;

  private static int randomLength(Random rng) {
    return rng.nextBoolean() ? 24 : 25 + rng.nextInt(8);
  }

  private static void uniformSet(long[] values, int[] lengths, Random rng) {
    for (int i = 0; i < values.length; i++) {
      lengths[i] = randomLength(rng);
      values[i] = rng.nextInt() & 0xFFFFFFFFL & (-1L << (NUM_BITS - lengths[i]));
    }
  }

  private static void clusteredSet(long[] values, int[] lengths, Random rng) {
    int i = 0;
    while (i < values.length) {
      // Not in the last /16s, so that the longest run still ends inside the address space.
      long address = (long) rng.nextInt((1 << 16) - 16) << 16;
      for (int end = Math.min(values.length, i + MAX_RUN); i < end; i++) {
        lengths[i] = randomLength(rng);
        long size = 1L << (NUM_BITS - lengths[i]);
        address = (address + size - 1) & -size; // the next subnet of this size
        values[i] = address;
        address += size;
        if (rng.nextBoolean()) {
          address += size * (1 + rng.nextInt(3)); // a gap
        }
      }
    }
    // Put the set in no particular order.
    for (int j = values.length - 1; j > 0; j--) {
      int k = rng.nextInt(j + 1);
      long value = values[j];
      values[j] = values[k];
      values[k] = value;
      int length = lengths[j];
      lengths[j] = lengths[k];
      lengths[k] = length;
    }
  }

  @Setup(Level.Trial)
  public void setUp() {
    _factory = JFactory.init(INITIAL_NODES, INITIAL_NODES / CACHE_RATIO);
    _factory.setCacheRatio(CACHE_RATIO);
    _factory.setVarNum(NUM_BITS);
    _vars = new BDD[NUM_BITS];
    for (int i = 0; i < NUM_BITS; i++) {
      _vars[i] = _factory.ithVar(i);
    }
    Random rng = new Random(1);
    int numSets = TOTAL_PREFIXES / _numPrefixes;
    _values = new long[numSets][_numPrefixes];
    _lengths = new int[numSets][_numPrefixes];
    for (int s = 0; s < numSets; s++) {
      if (_shape == Shape.UNIFORM) {
        uniformSet(_values[s], _lengths[s], rng);
      } else {
        clusteredSet(_values[s], _lengths[s], rng);
      }
    }
  }

  private int nextSet() {
    int set = _next;
    _next = set + 1 == _values.length ? 0 : set + 1;
    return set;
  }

  private BDD[] cubes(long[] values, int[] lengths) {
    BDD[] cubes = new BDD[values.length];
    for (int i = 0; i < values.length; i++) {
      cubes[i] = _factory.cube(_vars, -1L << (NUM_BITS - lengths[i]), values[i]);
    }
    return cubes;
  }

  /** A cube per prefix, united by orAll. */
  @Benchmark
  public void benchCubesAndOrAll() {
    int set = nextSet();
    _factory.orAllAndFree(cubes(_values[set], _lengths[set])).free();
  }

  /** The cube per prefix alone: what {@link #benchCubesAndOrAll} spends before orAll. */
  @Benchmark
  public void benchCubes() {
    int set = nextSet();
    for (BDD cube : cubes(_values[set], _lengths[set])) {
      cube.free();
    }
  }

  /** The union built from the prefixes. */
  @Benchmark
  public void benchOrPrefixes() {
    int set = nextSet();
    _factory.orPrefixes(_vars, _values[set], _lengths[set]).free();
  }
}
