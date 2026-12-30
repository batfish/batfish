package org.batfish.grammar.flatjuniper;

import com.google.common.collect.ImmutableList;
import java.util.List;

/**
 * Junos statements that take a single value. When such a statement is set both in the main
 * configuration and in applied groups, or in several applied groups, only one value is in effect.
 * {@code apply-path} expansion needs to know which statements these are, since it reads every value
 * below a statement.
 *
 * <p>Each item is the end of a statement's path, so it also covers the statement within a routing
 * instance or logical system. {@code <*>} matches any one path component.
 */
final class JuniperSingleValuePaths {

  static final List<String> JUNIPER_SINGLE_VALUE_PATHS =
      ImmutableList.of(
          "bgp cluster",
          "bgp group <*> cluster",
          "bgp group <*> neighbor <*> cluster",
          "bgp local-address",
          "bgp group <*> local-address",
          "bgp group <*> neighbor <*> local-address",
          "interfaces <*> unit <*> tunnel destination",
          "interfaces <*> unit <*> tunnel source",
          "policy-options prefix-list <*> apply-path",
          "routing-options router-id");

  private JuniperSingleValuePaths() {}
}
