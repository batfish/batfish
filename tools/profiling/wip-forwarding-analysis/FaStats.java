import static org.batfish.main.TestrigText.loadTestrig;

import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.LongAdder;
import java.util.stream.Stream;
import net.jpountz.lz4.LZ4FrameInputStream;
import org.batfish.common.NetworkSnapshot;
import org.batfish.config.Settings;
import org.batfish.datamodel.AclIpSpace;
import org.batfish.datamodel.AclIpSpaceLine;
import org.batfish.datamodel.DataPlane;
import org.batfish.datamodel.EmptyIpSpace;
import org.batfish.datamodel.ForwardingAnalysis;
import org.batfish.datamodel.InterfaceForwardingBehavior;
import org.batfish.datamodel.IpIpSpace;
import org.batfish.datamodel.IpSpace;
import org.batfish.datamodel.IpWildcard;
import org.batfish.datamodel.IpWildcardIpSpace;
import org.batfish.datamodel.IpWildcardSetIpSpace;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.PrefixIpSpace;
import org.batfish.datamodel.UniverseIpSpace;
import org.batfish.datamodel.VrfForwardingBehavior;
import org.batfish.main.Batfish;
import org.batfish.main.BatfishTestUtils;
import org.batfish.storage.StorageProvider;

/**
 * Computes a snapshot's dataplane and measures the forwarding analysis in it: what is stored today,
 * how much of it is network-wide spaces repeated per host, and how large each space would be as a
 * set of disjoint IP ranges.
 *
 * <pre>FaStats SNAPSHOT_DIR [--load]</pre>
 */
public final class FaStats {
  static final int BIG = 65536;
  static final long MAX_IP = 0xFFFFFFFFL;
  static final long[] EMPTY = {};
  static final long[] UNIVERSE = {0, MAX_IP};

  // ---- range sets: sorted, disjoint, non-adjacent inclusive [lo, hi] pairs ----

  static long[] normalize(long[] pairs, int len) {
    int n = len / 2;
    if (n == 0) {
      return EMPTY;
    }
    long[] keys = new long[n];
    for (int i = 0; i < n; i++) {
      keys[i] = (pairs[2 * i] << 32) | pairs[2 * i + 1];
    }
    // keys are unsigned; flip the sign bit to sort them as signed
    for (int i = 0; i < n; i++) {
      keys[i] ^= Long.MIN_VALUE;
    }
    Arrays.sort(keys);
    long[] out = new long[len];
    int o = 0;
    long lo = -1;
    long hi = -2;
    for (int i = 0; i < n; i++) {
      long k = keys[i] ^ Long.MIN_VALUE;
      long l = k >>> 32;
      long h = k & MAX_IP;
      if (lo >= 0 && l <= hi + 1) {
        hi = Math.max(hi, h);
      } else {
        if (lo >= 0) {
          out[o++] = lo;
          out[o++] = hi;
        }
        lo = l;
        hi = h;
      }
    }
    out[o++] = lo;
    out[o++] = hi;
    return Arrays.copyOf(out, o);
  }

  static long[] union(long[] a, long[] b) {
    if (a.length == 0) {
      return b;
    } else if (b.length == 0) {
      return a;
    }
    long[] both = Arrays.copyOf(a, a.length + b.length);
    System.arraycopy(b, 0, both, a.length, b.length);
    return normalize(both, both.length);
  }

  static long[] complement(long[] a) {
    long[] out = new long[a.length + 2];
    int o = 0;
    long next = 0;
    for (int i = 0; i < a.length; i += 2) {
      if (a[i] > next) {
        out[o++] = next;
        out[o++] = a[i] - 1;
      }
      next = a[i + 1] + 1;
    }
    if (next <= MAX_IP) {
      out[o++] = next;
      out[o++] = MAX_IP;
    }
    return Arrays.copyOf(out, o);
  }

  static long[] intersect(long[] a, long[] b) {
    if (a.length == 0 || b.length == 0) {
      return EMPTY;
    }
    long[] out = new long[a.length + b.length];
    int o = 0;
    int i = 0;
    int j = 0;
    while (i < a.length && j < b.length) {
      long lo = Math.max(a[i], b[j]);
      long hi = Math.min(a[i + 1], b[j + 1]);
      if (lo <= hi) {
        out[o++] = lo;
        out[o++] = hi;
      }
      if (a[i + 1] < b[j + 1]) {
        i += 2;
      } else {
        j += 2;
      }
    }
    return Arrays.copyOf(out, o);
  }

  static long[] minus(long[] a, long[] b) {
    if (a.length == 0 || b.length == 0) {
      return a;
    }
    return intersect(a, complement(b));
  }

  static final class Unsupported extends RuntimeException {
    Unsupported(String m) {
      super(m, null, false, false);
    }
  }

  static final class Id {
    final Object _o;

    Id(Object o) {
      _o = o;
    }

    @Override
    public boolean equals(Object x) {
      return x instanceof Id && ((Id) x)._o == _o;
    }

    @Override
    public int hashCode() {
      return System.identityHashCode(_o);
    }
  }

  static final ConcurrentMap<Id, long[]> MEMO = new ConcurrentHashMap<>();

  static long[] wildcard(IpWildcard w) {
    if (!w.isPrefix()) {
      throw new Unsupported("non-prefix wildcard " + w);
    }
    Prefix p = w.toPrefix();
    return new long[] {p.getStartIp().asLong(), p.getEndIp().asLong()};
  }

  static long[] wildcards(Set<IpWildcard> ws) {
    long[] pairs = new long[2 * ws.size()];
    int o = 0;
    for (IpWildcard w : ws) {
      long[] r = wildcard(w);
      pairs[o++] = r[0];
      pairs[o++] = r[1];
    }
    return normalize(pairs, o);
  }

  static long[] toRanges(IpSpace s) {
    if (s instanceof EmptyIpSpace) {
      return EMPTY;
    } else if (s instanceof UniverseIpSpace) {
      return UNIVERSE;
    } else if (s instanceof IpIpSpace i) {
      long v = i.getIp().asLong();
      return new long[] {v, v};
    } else if (s instanceof PrefixIpSpace p) {
      return new long[] {p.getPrefix().getStartIp().asLong(), p.getPrefix().getEndIp().asLong()};
    } else if (s instanceof IpWildcardIpSpace w) {
      return wildcard(w.getIpWildcard());
    } else if (s instanceof IpWildcardSetIpSpace w) {
      boolean memo = w.getWhitelist().size() + w.getBlacklist().size() > 256;
      if (memo) {
        long[] cached = MEMO.get(new Id(w));
        if (cached != null) {
          return cached;
        }
      }
      long[] r = minus(wildcards(w.getWhitelist()), wildcards(w.getBlacklist()));
      if (memo) {
        MEMO.put(new Id(w), r);
      }
      return r;
    } else if (s instanceof AclIpSpace a) {
      boolean memo = a.getLines().size() > 256;
      if (memo) {
        long[] cached = MEMO.get(new Id(a));
        if (cached != null) {
          return cached;
        }
      }
      long[] r = acl(a);
      if (memo) {
        MEMO.put(new Id(a), r);
      }
      return r;
    }
    if (s.getClass().getSimpleName().equals("IpRangeSetIpSpace")) {
      long[] cached = MEMO.get(new Id(s));
      if (cached == null) {
        cached = rangeSet(s);
        MEMO.put(new Id(s), cached);
      }
      return cached;
    }
    if (s instanceof org.batfish.datamodel.IpSpaceReference r && NAMED.containsKey(r.getName())) {
      return toRanges(NAMED.get(r.getName()));
    }
    throw new Unsupported(s.getClass().getSimpleName());
  }

  /** The spaces a forwarding analysis refers to by name, if this build has any. */
  static Map<String, IpSpace> NAMED = Map.of();

  @SuppressWarnings("unchecked")
  static void readNamed(ForwardingAnalysis fa) {
    try {
      NAMED = (Map<String, IpSpace>) fa.getClass().getMethod("getNamedIpSpaces").invoke(fa);
    } catch (ReflectiveOperationException e) {
      NAMED = Map.of();
    }
    try {
      List<IpSpace> shared = (List<IpSpace>) fa.getClass().getMethod("getSnapshotIpSpaces").invoke(fa);
      for (IpSpace space : shared) {
        System.out.printf(
            "SNAPSHOT_SPACE %s ranges=%d serialized_bytes=%d%n",
            space.getClass().getSimpleName(),
            toRanges(space).length / 2,
            serializedSize(space, null));
      }
    } catch (ReflectiveOperationException e) {
      // this build has none
    }
    NAMED.forEach(
        (name, space) -> {
          String size;
          try {
            size = String.valueOf(toRanges(space).length / 2);
          } catch (Unsupported e) {
            size = "unsupported";
          }
          System.out.printf(
              "NAMED %s %s ranges=%s serialized_bytes=%d%n",
              name, space.getClass().getSimpleName(), size, serializedSize(space, null));
        });
  }

  /** The ranges of an IpRangeSetIpSpace, read reflectively: the baseline has no such class. */
  static long[] rangeSet(IpSpace s) {
    try {
      Object set = s.getClass().getMethod("getIpRangeSet").invoke(s);
      @SuppressWarnings("unchecked")
      List<com.google.common.collect.Range<org.batfish.datamodel.Ip>> ranges =
          (List<com.google.common.collect.Range<org.batfish.datamodel.Ip>>)
              set.getClass().getMethod("getRanges").invoke(set);
      long[] out = new long[2 * ranges.size()];
      int o = 0;
      for (com.google.common.collect.Range<org.batfish.datamodel.Ip> r : ranges) {
        out[o++] = r.lowerEndpoint().asLong();
        out[o++] = r.upperEndpoint().asLong();
      }
      return out;
    } catch (ReflectiveOperationException e) {
      throw new RuntimeException(e);
    }
  }

  /** First match wins, so apply the lines last to first, batching runs of one action. */
  static long[] acl(AclIpSpace a) {
    List<AclIpSpaceLine> lines = a.getLines();
    long[] acc = EMPTY;
    long[] buf = new long[64];
    int len = 0;
    LineAction bufAction = null;
    for (int i = lines.size() - 1; i >= 0; i--) {
      AclIpSpaceLine line = lines.get(i);
      if (bufAction != null && line.getAction() != bufAction) {
        long[] u = normalize(buf, len);
        acc = bufAction == LineAction.PERMIT ? union(acc, u) : minus(acc, u);
        len = 0;
      }
      bufAction = line.getAction();
      long[] r = toRanges(line.getIpSpace());
      if (len + r.length > buf.length) {
        buf = Arrays.copyOf(buf, Math.max(2 * buf.length, len + r.length));
      }
      System.arraycopy(r, 0, buf, len, r.length);
      len += r.length;
    }
    if (bufAction != null) {
      long[] u = normalize(buf, len);
      acc = bufAction == LineAction.PERMIT ? union(acc, u) : minus(acc, u);
    }
    return acc;
  }

  // ---- stats ----

  static final class Cat {
    final LongAdder spaces = new LongAdder();
    final LongAdder nonEmpty = new LongAdder();
    final LongAdder bytes = new LongAdder();
    final LongAdder ranges = new LongAdder();
    final LongAdder unsupported = new LongAdder();
    final LongAdder maxRanges = new LongAdder(); // not a max; see MAX
    final ConcurrentMap<String, LongAdder> hist = new ConcurrentHashMap<>();
  }

  static final ConcurrentMap<String, Cat> CATS = new ConcurrentHashMap<>();
  static final ConcurrentMap<String, Long> MAX = new ConcurrentHashMap<>();
  static final Set<Id> BIG_OBJECTS = ConcurrentHashMap.newKeySet();
  static final ConcurrentMap<String, LongAdder> BIG_REFS = new ConcurrentHashMap<>();
  static final LongAdder FA_BYTES = new LongAdder();
  static final LongAdder FA_BYTES_NO_BIG = new LongAdder();
  static final ConcurrentMap<String, LongAdder> FA_BYTES_BY_ROLE = new ConcurrentHashMap<>();

  static long serializedSize(Object o, Set<Id> replace) {
    long[] count = {0};
    OutputStream counting =
        new OutputStream() {
          @Override
          public void write(int b) {
            count[0]++;
          }

          @Override
          public void write(byte[] b, int off, int len) {
            count[0] += len;
          }
        };
    try (ObjectOutputStream oos =
        new ObjectOutputStream(counting) {
          {
            enableReplaceObject(replace != null);
          }

          @Override
          protected Object replaceObject(Object obj) {
            return replace.contains(new Id(obj)) ? Integer.valueOf(7) : obj;
          }
        }) {
      oos.writeObject(o);
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
    return count[0];
  }

  static String bucket(int n) {
    if (n <= 4) {
      return String.valueOf(n);
    }
    int lo = Integer.highestOneBit(n - 1) + 1;
    return lo + "-" + (2 * (lo - 1));
  }

  static void findBig(IpSpace s, IdentityHashMap<Object, Boolean> seen, String where) {
    if (s instanceof AclIpSpace a) {
      if (seen.put(a, Boolean.TRUE) != null) {
        return;
      }
      if (a.getLines().size() > BIG) {
        BIG_OBJECTS.add(new Id(a));
        BIG_REFS.computeIfAbsent("acl lines=" + a.getLines().size(), k -> new LongAdder())
            .increment();
      }
      for (AclIpSpaceLine l : a.getLines()) {
        IpSpace ls = l.getIpSpace();
        if (ls instanceof AclIpSpace || ls instanceof IpWildcardSetIpSpace) {
          findBig(ls, seen, where);
        }
      }
    } else if (s instanceof IpWildcardSetIpSpace w) {
      int n = w.getWhitelist().size() + w.getBlacklist().size();
      if (n > BIG && seen.put(w, Boolean.TRUE) == null) {
        BIG_OBJECTS.add(new Id(w));
        BIG_REFS.computeIfAbsent(
                "wset white=" + w.getWhitelist().size() + " black=" + w.getBlacklist().size(),
                k -> new LongAdder())
            .increment();
      }
    }
  }

  static final ConcurrentMap<String, LongAdder> DIGEST = new ConcurrentHashMap<>();

  /** Adds one space's addresses to its category's digest; the sum is independent of order. */
  static void digest(String cat, String key, IpSpace s) {
    long h;
    try {
      h = 31L * key.hashCode() + Arrays.hashCode(toRanges(s));
    } catch (Unsupported e) {
      h = 0x5DEECE66DL;
    }
    // spread, so that sums of similar hashes do not cancel
    h *= 0x9E3779B97F4A7C15L;
    h ^= h >>> 29;
    DIGEST.computeIfAbsent(cat, k -> new LongAdder()).add(h);
  }

  static void category(String cat, List<IpSpace> spaces) {
    Cat c = CATS.computeIfAbsent(cat, k -> new Cat());
    c.spaces.add(spaces.size());
    c.bytes.add(serializedSize(new ArrayList<>(spaces), null));
    for (IpSpace s : spaces) {
      if (!(s instanceof EmptyIpSpace)) {
        c.nonEmpty.increment();
      }
      try {
        int n = toRanges(s).length / 2;
        c.ranges.add(n);
        c.hist.computeIfAbsent(bucket(n), k -> new LongAdder()).increment();
        MAX.merge(cat, (long) n, Math::max);
      } catch (Unsupported e) {
        c.unsupported.increment();
      }
    }
  }

  static void host(String host, ForwardingAnalysis fa) {
    Map<String, IpSpace> arpReplies = fa.getArpReplies().getOrDefault(host, Map.of());
    Map<String, VrfForwardingBehavior> vfbs =
        fa.getVrfForwardingBehavior().getOrDefault(host, Map.of());
    Object[] part = {arpReplies, vfbs};
    long bytes = serializedSize(part, null);
    FA_BYTES.add(bytes);
    FA_BYTES_BY_ROLE.computeIfAbsent(host.replaceAll("[0-9]+", "N"), k -> new LongAdder())
        .add(bytes);

    List<IpSpace> arpTrue = new ArrayList<>();
    List<IpSpace> accepted = new ArrayList<>();
    List<IpSpace> delivered = new ArrayList<>();
    List<IpSpace> exits = new ArrayList<>();
    List<IpSpace> insufficient = new ArrayList<>();
    List<IpSpace> unreachable = new ArrayList<>();
    List<IpSpace> nextVrf = new ArrayList<>();
    List<IpSpace> nullRouted = new ArrayList<>();
    List<IpSpace> routable = new ArrayList<>();
    arpReplies.forEach((i, s) -> digest("arpReplies", host + "/" + i, s));
    vfbs.forEach(
        (vrf, vfb) -> {
          String v = host + "/" + vrf;
          vfb.getArpTrueEdge().forEach((e, s) -> digest("arpTrueEdge", v + "/" + e, s));
          vfb.getNextVrfIps().forEach((n, s) -> digest("nextVrf", v + "/" + n, s));
          digest("nullRouted", v, vfb.getNullRoutedIps());
          digest("routable", v, vfb.getRoutableIps());
          vfb.getInterfaceForwardingBehavior()
              .forEach(
                  (i, ifb) -> {
                    String k = v + "/" + i;
                    digest("accepted", k, ifb.getAcceptedIps());
                    digest("deliveredToSubnet", k, ifb.getDeliveredToSubnet());
                    digest("exitsNetwork", k, ifb.getExitsNetwork());
                    digest("insufficientInfo", k, ifb.getInsufficientInfo());
                    digest("neighborUnreachable", k, ifb.getNeighborUnreachable());
                  });
        });
    for (VrfForwardingBehavior vfb : vfbs.values()) {
      arpTrue.addAll(vfb.getArpTrueEdge().values());
      nextVrf.addAll(vfb.getNextVrfIps().values());
      nullRouted.add(vfb.getNullRoutedIps());
      routable.add(vfb.getRoutableIps());
      for (InterfaceForwardingBehavior ifb : vfb.getInterfaceForwardingBehavior().values()) {
        accepted.add(ifb.getAcceptedIps());
        delivered.add(ifb.getDeliveredToSubnet());
        exits.add(ifb.getExitsNetwork());
        insufficient.add(ifb.getInsufficientInfo());
        unreachable.add(ifb.getNeighborUnreachable());
      }
    }
    IdentityHashMap<Object, Boolean> seen = new IdentityHashMap<>();
    Stream.of(
            arpReplies.values(),
            arpTrue,
            accepted,
            delivered,
            exits,
            insufficient,
            unreachable,
            nextVrf,
            nullRouted,
            routable)
        .flatMap(c -> c.stream())
        .forEach(s -> findBig(s, seen, host));
    FA_BYTES_NO_BIG.add(serializedSize(part, BIG_OBJECTS));

    category("arpReplies", new ArrayList<>(arpReplies.values()));
    category("arpTrueEdge", arpTrue);
    category("accepted", accepted);
    category("deliveredToSubnet", delivered);
    category("exitsNetwork", exits);
    category("insufficientInfo", insufficient);
    category("neighborUnreachable", unreachable);
    category("nextVrf", nextVrf);
    category("nullRouted", nullRouted);
    category("routable", routable);
  }

  // ---- BDD conversion: time per category, and a digest of each space's BDD ----

  static final Map<String, long[]> BDD_STATS = new TreeMap<>(); // {nanos, digest, spaces}

  /** A hash of the function a BDD computes: of its variables and branches, not of its node ids. */
  static long structure(net.sf.javabdd.BDD b, Map<net.sf.javabdd.BDD, Long> memo) {
    if (b.isZero()) {
      return 0x1234567L;
    } else if (b.isOne()) {
      return 0x7654321L;
    }
    Long known = memo.get(b);
    if (known != null) {
      return known;
    }
    long h = 31L * (b.var() + 1);
    h = (h ^ structure(b.low(), memo)) * 0x9E3779B97F4A7C15L;
    h = (h ^ Long.rotateLeft(structure(b.high(), memo), 23)) * 0xC2B2AE3D27D4EB4FL;
    h ^= h >>> 31;
    memo.put(b, h);
    return h;
  }

  static void bddSpace(
      org.batfish.common.bdd.IpSpaceToBDD toBdd,
      Map<net.sf.javabdd.BDD, Long> memo,
      String cat,
      String key,
      IpSpace s) {
    long t = System.nanoTime();
    net.sf.javabdd.BDD b = toBdd.visit(s);
    long nanos = System.nanoTime() - t;
    long h = (31L * key.hashCode() + structure(b, memo)) * 0x9E3779B97F4A7C15L;
    h ^= h >>> 29;
    long[] st = BDD_STATS.computeIfAbsent(cat, k -> new long[3]);
    st[0] += nanos;
    st[1] += h;
    st[2]++;
  }

  /** Converts every space as BDDReachabilityAnalysisFactory does: one thread, one IpSpaceToBDD. */
  static void bdd(ForwardingAnalysis fa, java.util.SortedSet<String> hosts) {
    org.batfish.common.bdd.IpSpaceToBDD base =
        new org.batfish.common.bdd.BDDPacket().getDstIpSpaceToBDD();
    org.batfish.common.bdd.IpSpaceToBDD toBdd =
        NAMED.isEmpty() ? base : new org.batfish.common.bdd.IpSpaceToBDD(base, NAMED);
    Map<net.sf.javabdd.BDD, Long> memo = new java.util.HashMap<>();
    long t0 = System.currentTimeMillis();
    for (String host : hosts) {
      fa.getArpReplies()
          .getOrDefault(host, Map.of())
          .forEach((i, s) -> bddSpace(toBdd, memo, "arpReplies", host + "/" + i, s));
      fa.getVrfForwardingBehavior()
          .getOrDefault(host, Map.of())
          .forEach(
              (vrf, vfb) -> {
                String v = host + "/" + vrf;
                vfb.getArpTrueEdge()
                    .forEach((e, s) -> bddSpace(toBdd, memo, "arpTrueEdge", v + "/" + e, s));
                vfb.getNextVrfIps()
                    .forEach((n, s) -> bddSpace(toBdd, memo, "nextVrf", v + "/" + n, s));
                bddSpace(toBdd, memo, "nullRouted", v, vfb.getNullRoutedIps());
                bddSpace(toBdd, memo, "routable", v, vfb.getRoutableIps());
                vfb.getInterfaceForwardingBehavior()
                    .forEach(
                        (i, ifb) -> {
                          String k = v + "/" + i;
                          bddSpace(toBdd, memo, "accepted", k, ifb.getAcceptedIps());
                          bddSpace(
                              toBdd, memo, "deliveredToSubnet", k, ifb.getDeliveredToSubnet());
                          bddSpace(toBdd, memo, "exitsNetwork", k, ifb.getExitsNetwork());
                          bddSpace(toBdd, memo, "insufficientInfo", k, ifb.getInsufficientInfo());
                          bddSpace(
                              toBdd, memo, "neighborUnreachable", k, ifb.getNeighborUnreachable());
                        });
              });
    }
    BDD_STATS.forEach(
        (cat, st) ->
            System.out.printf(
                "BDD %-20s spaces=%d ms=%d digest=%016x%n", cat, st[2], st[0] / 1_000_000, st[1]));
    System.out.printf("BDD total_ms=%d%n", System.currentTimeMillis() - t0);
  }

  /**
   * For each space the forwarding analysis lists as shared: of the equal spaces that the
   * dispositions hold, how many are the listed object itself and how many are another object.
   */
  @SuppressWarnings("unchecked")
  static void identity(ForwardingAnalysis fa) throws Exception {
    List<IpSpace> shared = (List<IpSpace>) fa.getClass().getMethod("getSnapshotIpSpaces").invoke(fa);
    LongAdder[] same = new LongAdder[shared.size()];
    LongAdder[] other = new LongAdder[shared.size()];
    Set<Id>[] otherObjects = new Set[shared.size()];
    for (int i = 0; i < shared.size(); i++) {
      same[i] = new LongAdder();
      other[i] = new LongAdder();
      otherObjects[i] = ConcurrentHashMap.newKeySet();
    }
    fa.getVrfForwardingBehavior().values().parallelStream()
        .flatMap(m -> m.values().stream())
        .flatMap(v -> v.getInterfaceForwardingBehavior().values().stream())
        .forEach(
            ifb -> {
              IdentityHashMap<Object, Boolean> seen = new IdentityHashMap<>();
              java.util.ArrayDeque<IpSpace> stack = new java.util.ArrayDeque<>();
              stack.push(ifb.getDeliveredToSubnet());
              stack.push(ifb.getExitsNetwork());
              stack.push(ifb.getInsufficientInfo());
              stack.push(ifb.getNeighborUnreachable());
              while (!stack.isEmpty()) {
                IpSpace n = stack.pop();
                if (seen.put(n, Boolean.TRUE) != null) {
                  continue;
                }
                for (int i = 0; i < shared.size(); i++) {
                  IpSpace sh = shared.get(i);
                  if (n == sh) {
                    same[i].increment();
                  } else if (n.getClass() == sh.getClass() && n.hashCode() == sh.hashCode() && n.equals(sh)) {
                    other[i].increment();
                    otherObjects[i].add(new Id(n));
                  }
                }
                if (n instanceof AclIpSpace a && a.getLines().size() < 1000) {
                  for (AclIpSpaceLine l : a.getLines()) {
                    IpSpace ls = l.getIpSpace();
                    if (ls instanceof AclIpSpace || ls instanceof IpWildcardSetIpSpace) {
                      stack.push(ls);
                    }
                  }
                }
              }
            });
    for (int i = 0; i < shared.size(); i++) {
      System.out.printf(
          "IDENTITY shared[%d] %s: held as the listed object %d times, as an equal other object %d"
              + " times (%d distinct other objects)%n",
          i,
          shared.get(i).getClass().getSimpleName(),
          same[i].sum(),
          other[i].sum(),
          otherObjects[i].size());
    }
  }

  static long usedHeap() {
    for (int i = 0; i < 3; i++) {
      System.gc();
    }
    Runtime rt = Runtime.getRuntime();
    return rt.totalMemory() - rt.freeMemory();
  }

  static void countBig(
      IpSpace s, IdentityHashMap<Object, Boolean> seen, Set<Id> acls, Set<Id> lists, Set<Id> wsets) {
    if (s instanceof AclIpSpace a) {
      if (seen.put(a, Boolean.TRUE) != null) {
        return;
      }
      if (a.getLines().size() > BIG) {
        acls.add(new Id(a));
        lists.add(new Id(a.getLines()));
      }
      for (AclIpSpaceLine l : a.getLines()) {
        IpSpace ls = l.getIpSpace();
        if (ls instanceof AclIpSpace || ls instanceof IpWildcardSetIpSpace) {
          countBig(ls, seen, acls, lists, wsets);
        }
      }
    } else if (s instanceof IpWildcardSetIpSpace w) {
      if (w.getWhitelist().size() + w.getBlacklist().size() > BIG) {
        wsets.add(new Id(w));
      }
    } else if (s.getClass().getSimpleName().equals("IpRangeSetIpSpace")
        && seen.put(s, Boolean.TRUE) == null
        && toRanges(s).length / 2 > 1024) {
      // counted with the wildcard sets: a large set of ranges held by a disposition
      wsets.add(new Id(s));
    }
  }

  static void histogram(int lines) throws Exception {
    Object out =
        java.lang.management.ManagementFactory.getPlatformMBeanServer()
            .invoke(
                new javax.management.ObjectName("com.sun.management:type=DiagnosticCommand"),
                "gcClassHistogram",
                new Object[] {new String[0]},
                new String[] {String[].class.getName()});
    String[] all = out.toString().split("\\n");
    for (int i = 0; i < Math.min(lines + 3, all.length); i++) {
      System.out.println("HISTO " + all[i]);
    }
  }

  /** FaStats --load-only DIR: in a fresh JVM, the heap a stored dataplane takes once loaded. */
  static void loadOnly(Path dir) throws Exception {
    List<String> ids = Files.readAllLines(dir.resolve("snapshot.txt"));
    NetworkSnapshot snapshot =
        new NetworkSnapshot(
            new org.batfish.identifiers.NetworkId(ids.get(0)),
            new org.batfish.identifiers.SnapshotId(ids.get(1)));
    StorageProvider storage =
        new org.batfish.storage.FileBasedStorage(
            dir, new org.batfish.common.BatfishLogger("output", false));
    long before = usedHeap();
    long t = System.currentTimeMillis();
    DataPlane loaded = storage.loadDataPlane(snapshot);
    long ms = System.currentTimeMillis() - t;
    long after = usedHeap();
    System.out.printf(
        "LOAD_ONLY ms=%d heap_before_mb=%d heap_with_loaded_mb=%d hosts=%d%n",
        ms, before >> 20, after >> 20, loaded.getFibs().size());
    // Drop everything but the forwarding analysis to see its share.
    ForwardingAnalysis fa = loaded.getForwardingAnalysis();
    readNamed(fa);
    // How many copies of each space of the whole network did loading make?
    Set<Id> bigAcls = ConcurrentHashMap.newKeySet();
    Set<Id> bigLists = ConcurrentHashMap.newKeySet();
    Set<Id> bigWsets = ConcurrentHashMap.newKeySet();
    fa.getVrfForwardingBehavior().values().parallelStream()
        .flatMap(m -> m.values().stream())
        .flatMap(v -> v.getInterfaceForwardingBehavior().values().stream())
        .forEach(
            ifb -> {
              IdentityHashMap<Object, Boolean> seen = new IdentityHashMap<>();
              for (IpSpace s :
                  List.of(
                      ifb.getDeliveredToSubnet(),
                      ifb.getExitsNetwork(),
                      ifb.getInsufficientInfo(),
                      ifb.getNeighborUnreachable())) {
                countBig(s, seen, bigAcls, bigLists, bigWsets);
              }
            });
    System.out.printf(
        "LOAD_ONLY distinct_big acls=%d acl_line_lists=%d wsets=%d%n",
        bigAcls.size(), bigLists.size(), bigWsets.size());
    bigAcls.clear();
    bigLists.clear();
    bigWsets.clear();
    Map<String, Map<String, IpSpace>> arp = Map.copyOf(fa.getArpReplies());
    Map<String, Map<String, VrfForwardingBehavior>> vfb = Map.copyOf(fa.getVrfForwardingBehavior());
    loaded = null;
    fa = null;
    System.out.printf(
        "LOAD_ONLY heap_with_fa_only_mb=%d (%d %d)%n", usedHeap() >> 20, arp.size(), vfb.size());
    histogram(12);
    System.out.flush();
    Runtime.getRuntime().halt(0);
  }

  public static void main(String[] args) throws Exception {
    if (args[0].equals("--load-only")) {
      loadOnly(Path.of(args[1]));
      return;
    }
    Path snapshotDir = Path.of(args[0]);
    List<String> flags = Arrays.asList(args).subList(1, args.length);
    boolean load = flags.contains("--load");
    boolean bdd = flags.contains("--bdd");
    boolean faTime = flags.contains("--fa-time");
    Path keep = flags.contains("--keep") ? Path.of(flags.get(flags.indexOf("--keep") + 1)) : null;
    Path tmp = keep != null ? Files.createDirectories(keep) : Files.createTempDirectory("FaStats");
    Batfish batfish =
        BatfishTestUtils.getBatfishFromTestrigText(
            loadTestrig(snapshotDir.toString(), f -> true), tmp);
    Settings settings = batfish.getSettings();
    settings.setDisableUnrecognized(false);
    settings.setHaltOnConvertError(false);
    settings.setHaltOnParseError(false);
    settings.setThrowOnLexerError(false);
    settings.setThrowOnParserError(false);
    NetworkSnapshot snapshot = batfish.getSnapshot();
    batfish.loadConfigurations(snapshot);
    long t0 = System.currentTimeMillis();
    batfish.computeDataPlane(snapshot);
    System.out.printf("DATAPLANE ms=%d%n", System.currentTimeMillis() - t0);
    DataPlane dp = batfish.loadDataPlane(snapshot);
    ForwardingAnalysis fa = dp.getForwardingAnalysis();
    readNamed(fa);
    if (keep != null) {
      Files.write(
          keep.resolve("snapshot.txt"),
          List.of(snapshot.getNetwork().getId(), snapshot.getSnapshot().getId()));
      System.out.println("KEPT " + keep);
      System.out.flush();
      Runtime.getRuntime().halt(0);
    }

    // stored dataplane: on-disk and decompressed bytes
    List<Path> files;
    try (Stream<Path> s = Files.walk(tmp)) {
      files =
          s.filter(
                  p ->
                      Files.isRegularFile(p)
                          && (p.toString().contains("/dp/")
                              || p.toString().endsWith("dp_named_ip_spaces")
                              || p.toString().endsWith("dp_snapshot_ip_spaces")))
              .toList();
    }
    LongAdder disk = new LongAdder();
    LongAdder raw = new LongAdder();
    files.parallelStream()
        .forEach(
            p -> {
              try (InputStream in = new LZ4FrameInputStream(Files.newInputStream(p))) {
                disk.add(Files.size(p));
                byte[] b = new byte[1 << 16];
                int n;
                while ((n = in.read(b)) > 0) {
                  raw.add(n);
                }
              } catch (IOException e) {
                throw new RuntimeException(e);
              }
            });
    System.out.printf(
        "STORED_DP files=%d disk_bytes=%d raw_bytes=%d%n", files.size(), disk.sum(), raw.sum());

    long t1 = System.currentTimeMillis();
    dp.getFibs().keySet().parallelStream().forEach(h -> host(h, fa));
    System.out.printf("STATS ms=%d%n", System.currentTimeMillis() - t1);

    System.out.printf(
        "FA raw_bytes=%d without_big_objects=%d%n", FA_BYTES.sum(), FA_BYTES_NO_BIG.sum());
    new TreeMap<>(FA_BYTES_BY_ROLE)
        .forEach((k, v) -> System.out.printf("  FA role %s raw_bytes=%d%n", k, v.sum()));
    for (Id id : BIG_OBJECTS) {
      Object o = id._o;
      long[] r = toRanges((IpSpace) o);
      String desc =
          o instanceof AclIpSpace a
              ? "acl lines=" + a.getLines().size()
              : "wset white="
                  + ((IpWildcardSetIpSpace) o).getWhitelist().size()
                  + " black="
                  + ((IpWildcardSetIpSpace) o).getBlacklist().size();
      System.out.printf(
          "BIG %s serialized_bytes=%d ranges=%d range_bytes=%d%n",
          desc, serializedSize(o, null), r.length / 2, 4L * r.length);
    }
    new TreeMap<>(BIG_REFS)
        .forEach((k, v) -> System.out.printf("  BIG host_streams %s = %d%n", k, v.sum()));

    System.out.printf(
        "%-20s %10s %10s %15s %12s %14s %8s %6s%n",
        "category", "spaces", "nonEmpty", "raw_bytes", "ranges", "range_bytes", "maxRng", "unsup");
    long totalRanges = 0;
    long totalSpaces = 0;
    for (Map.Entry<String, Cat> e : new TreeMap<>(CATS).entrySet()) {
      Cat c = e.getValue();
      totalRanges += c.ranges.sum();
      totalSpaces += c.spaces.sum();
      System.out.printf(
          "%-20s %10d %10d %15d %12d %14d %8d %6d%n",
          e.getKey(),
          c.spaces.sum(),
          c.nonEmpty.sum(),
          c.bytes.sum(),
          c.ranges.sum(),
          8 * c.ranges.sum() + 4 * c.spaces.sum(),
          MAX.getOrDefault(e.getKey(), 0L),
          c.unsupported.sum());
      List<Map.Entry<String, LongAdder>> h = new ArrayList<>(c.hist.entrySet());
      h.sort((x, y) -> Long.compare(y.getValue().sum(), x.getValue().sum()));
      StringBuilder sb = new StringBuilder("    ranges/space:");
      h.stream().limit(8).forEach(x -> sb.append(' ').append(x.getKey()).append('=').append(x.getValue().sum()));
      System.out.println(sb);
    }
    System.out.printf(
        "TOTAL spaces=%d ranges=%d range_bytes=%d%n",
        totalSpaces, totalRanges, 8 * totalRanges + 4 * totalSpaces);
    new TreeMap<>(DIGEST)
        .forEach((k, v) -> System.out.printf("DIGEST %s %016x%n", k, v.sum()));

    if (flags.contains("--identity")) {
      identity(fa);
    }
    if (faTime) {
      // The forwarding analysis alone, rebuilt from the same inputs.
      Map<String, org.batfish.datamodel.Configuration> configs =
          batfish.loadConfigurations(snapshot);
      org.batfish.common.topology.IpOwners ipOwners =
          batfish.getTopologyProvider().getInitialIpOwners(snapshot);
      org.batfish.datamodel.Topology l3 = batfish.getTopologyProvider().getLayer3Topology(snapshot);
      for (int i = 0; i < 4; i++) {
        long t = System.currentTimeMillis();
        Map<org.batfish.specifier.Location, org.batfish.specifier.LocationInfo> li =
            org.batfish.specifier.LocationInfoUtils.computeLocationInfo(ipOwners, configs);
        long tl = System.currentTimeMillis();
        ForwardingAnalysis again =
            new org.batfish.datamodel.ForwardingAnalysisImpl(
                configs, dp.getFibs(), l3, li, ipOwners);
        System.out.printf(
            "FA_TIME location_info_ms=%d forwarding_analysis_ms=%d vrfs=%d%n",
            tl - t,
            System.currentTimeMillis() - tl,
            again.getVrfForwardingBehavior().size());
      }
    }
    if (bdd) {
      bdd(fa, new java.util.TreeSet<>(dp.getFibs().keySet()));
    }
    if (load) {
      Field sf = Batfish.class.getDeclaredField("_storage");
      sf.setAccessible(true);
      StorageProvider storage = (StorageProvider) sf.get(batfish);
      for (int i = 0; i < 2; i++) {
        long t = System.currentTimeMillis();
        storage.storeDataPlane(dp, snapshot);
        System.out.printf("STORE ms=%d%n", System.currentTimeMillis() - t);
      }
      MEMO.clear();
      long before = usedHeap();
      for (int i = 0; i < 2; i++) {
        long t = System.currentTimeMillis();
        DataPlane loaded = storage.loadDataPlane(snapshot);
        long ms = System.currentTimeMillis() - t;
        long after = usedHeap();
        System.out.printf(
            "LOAD ms=%d heap_before_mb=%d heap_with_loaded_mb=%d hosts=%d%n",
            ms, before >> 20, after >> 20, loaded.getFibs().size());
        loaded = null;
      }
    }
    com.google.common.io.MoreFiles.deleteRecursively(
        tmp, com.google.common.io.RecursiveDeleteOption.ALLOW_INSECURE);
    System.out.println("DONE");
    System.out.flush();
    Runtime.getRuntime().halt(0);
  }
}
