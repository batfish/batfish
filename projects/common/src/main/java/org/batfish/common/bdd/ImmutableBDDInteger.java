package org.batfish.common.bdd;

import static com.google.common.base.Preconditions.checkArgument;
import static org.batfish.common.bdd.BDDUtils.bitvector;

import java.io.Serializable;
import java.util.BitSet;
import java.util.Optional;
import javax.annotation.Nonnull;
import net.sf.javabdd.BDD;
import net.sf.javabdd.BDDFactory;
import org.batfish.datamodel.IpWildcard;
import org.batfish.datamodel.Prefix;

public class ImmutableBDDInteger extends BDDInteger implements Serializable {
  private BDD _vars;

  /**
   * Create an integer from the given bit vector, most significant bit first. Each element of {@code
   * bitvec} must be a variable (see {@link BDD#isVar()}), with strictly increasing levels.
   */
  public ImmutableBDDInteger(BDDFactory factory, BDD[] bitvec) {
    super(factory, bitvec);
  }

  /**
   * Create an integer, and initialize its values as "don't care" This requires knowing the start
   * index variables the bitvector will use.
   */
  public static ImmutableBDDInteger makeFromIndex(BDDFactory factory, int length, int start) {
    return new ImmutableBDDInteger(factory, bitvector(factory, length, start, false));
  }

  @Override
  public Optional<Long> getValueSatisfying(BDD bdd) {
    return bdd.isZero()
        ? Optional.empty()
        : Optional.of(satAssignmentToLong(bdd.minAssignmentBits()));
  }

  /** Returns a {@link BDD} containing all the variables of this {@link BDDInteger}. */
  public @Nonnull BDD getVars() {
    if (_vars == null) {
      _vars = value(_maxVal);
    }
    return _vars;
  }

  @Override
  public long satAssignmentToLong(BDD satAssignment) {
    checkArgument(satAssignment.isAssignment(), "not a satisfying assignment");
    return satAssignmentToLong(satAssignment.minAssignmentBits());
  }

  @Override
  protected BDD firstBitsEqual(long value, int length) {
    checkArgument(length <= _bitvec.length, "Not enough bits");
    long mask = length == 0 ? 0 : -1L << (_bitvec.length - length);
    return _factory.cube(_bitvec, mask, value);
  }

  /**
   * Returns the union of prefixes of this integer: the assignments in which, for some {@code i},
   * the first {@code lengths[i]} bits of this integer equal those of {@code values[i]}. Equivalent
   * to the union of {@link #firstBitsEqual(long, int)} of each prefix, without a BDD per prefix.
   * Supports integers of up to 57 bits; see {@link BDDFactory#orPrefixes(BDD[], long[], int[])}.
   */
  public BDD orPrefixes(long[] values, int[] lengths) {
    return _factory.orPrefixes(_bitvec, values, lengths);
  }

  @Override
  public BDD toBDD(IpWildcard ipWildcard) {
    checkArgument(_bitvec.length >= Prefix.MAX_PREFIX_LENGTH);
    if (ipWildcard.isPrefix()) {
      return firstBitsEqual(
          ipWildcard.getIp().asLong(),
          Integer.numberOfLeadingZeros((int) ipWildcard.getWildcardMask()));
    }
    // The IP corresponds to the first 32 bits of the bitvector.
    int shift = _bitvec.length - Prefix.MAX_PREFIX_LENGTH;
    long significant = ~ipWildcard.getWildcardMask() & 0xFFFFFFFFL;
    return _factory.cube(_bitvec, significant << shift, ipWildcard.getIp().asLong() << shift);
  }

  public int satAssignmentToInt(BitSet bits) {
    checkArgument(
        _bitvec.length <= 31, "Only BDDInteger of 31 or fewer bits can be converted to int");
    return (int) satAssignmentToLong(bits);
  }

  public long satAssignmentToLong(BitSet bits) {
    long value = 0;
    for (int i = 0; i < _bitvec.length; i++) {
      BDD bitBDD = _bitvec[_bitvec.length - i - 1];
      if (bits.get(bitBDD.level())) {
        value |= 1L << i;
      }
    }
    return value;
  }
}
