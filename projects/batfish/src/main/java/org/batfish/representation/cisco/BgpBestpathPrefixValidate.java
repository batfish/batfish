package org.batfish.representation.cisco;

/** The {@code bgp bestpath prefix-validate} setting. A later line replaces an earlier one. */
public enum BgpBestpathPrefixValidate {
  /** {@code bgp bestpath prefix-validate allow-invalid}. */
  ALLOW_INVALID,
  /** {@code bgp bestpath prefix-validate disable}. */
  DISABLE,
  /** Neither keyword, set explicitly by a {@code no bgp bestpath prefix-validate} line. */
  VALIDATE
}
