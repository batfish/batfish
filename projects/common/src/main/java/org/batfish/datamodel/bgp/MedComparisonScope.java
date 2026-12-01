package org.batfish.datamodel.bgp;

/**
 * Which pairs of paths BGP best-path selection compares the MEDs of (RFC 4271, section 9.1.2.2).
 * The neighboring AS of a path is its leftmost AS outside any confederation segment.
 */
public enum MedComparisonScope {
  /** Paths with the same neighboring AS. Paths with an empty AS path are not compared (IOS-XR). */
  NONEMPTY_NEIGHBOR_AS,
  /**
   * Paths with the same neighboring AS, or two paths with empty AS paths (Cisco and most vendors by
   * default).
   */
  NEIGHBOR_AS,
  /**
   * As {@link #NEIGHBOR_AS}, and also paths that have no AS outside the local confederation (Cisco
   * {@code bgp bestpath med confed}; Junos by default).
   */
  NEIGHBOR_AS_OR_CONFEDERATION,
  /**
   * As {@link #NEIGHBOR_AS_OR_CONFEDERATION}, and also paths whose AS paths begin with the same
   * confederation sub-AS (FRR).
   */
  NEIGHBOR_AS_OR_CONFEDERATION_OR_SUB_AS,
  /** All paths ({@code always-compare-med}). */
  ALWAYS
}
