package org.batfish.representation.palo_alto;

import static org.batfish.datamodel.Names.generatedBgpCommonExportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpMainRibIndependentNetworkPolicyName;
import static org.batfish.datamodel.Names.generatedBgpPeerExportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpPeerImportPolicyName;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.Range;
import com.google.common.primitives.Ints;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.IntegerSpace;
import org.batfish.datamodel.IpProtocol;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.PrefixRange;
import org.batfish.datamodel.PrefixSpace;
import org.batfish.datamodel.RoutingProtocol;
import org.batfish.datamodel.SubRange;
import org.batfish.datamodel.routing_policy.RoutingPolicy;
import org.batfish.datamodel.routing_policy.as_path.AsPathMatchAny;
import org.batfish.datamodel.routing_policy.as_path.AsPathMatchExpr;
import org.batfish.datamodel.routing_policy.as_path.AsPathMatchRegex;
import org.batfish.datamodel.routing_policy.as_path.AsSetsMatchingRanges;
import org.batfish.datamodel.routing_policy.as_path.InputAsPath;
import org.batfish.datamodel.routing_policy.as_path.MatchAsPath;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.BooleanExprs;
import org.batfish.datamodel.routing_policy.expr.CallExpr;
import org.batfish.datamodel.routing_policy.expr.Conjunction;
import org.batfish.datamodel.routing_policy.expr.DestinationNetwork;
import org.batfish.datamodel.routing_policy.expr.DiscardNextHop;
import org.batfish.datamodel.routing_policy.expr.Disjunction;
import org.batfish.datamodel.routing_policy.expr.ExplicitAs;
import org.batfish.datamodel.routing_policy.expr.ExplicitPrefixSet;
import org.batfish.datamodel.routing_policy.expr.LiteralAsList;
import org.batfish.datamodel.routing_policy.expr.LiteralInt;
import org.batfish.datamodel.routing_policy.expr.LiteralLong;
import org.batfish.datamodel.routing_policy.expr.LiteralOrigin;
import org.batfish.datamodel.routing_policy.expr.MatchPrefixSet;
import org.batfish.datamodel.routing_policy.expr.MatchProtocol;
import org.batfish.datamodel.routing_policy.expr.Not;
import org.batfish.datamodel.routing_policy.statement.Comment;
import org.batfish.datamodel.routing_policy.statement.ExcludeAsPath;
import org.batfish.datamodel.routing_policy.statement.If;
import org.batfish.datamodel.routing_policy.statement.SetMetric;
import org.batfish.datamodel.routing_policy.statement.SetNextHop;
import org.batfish.datamodel.routing_policy.statement.SetOrigin;
import org.batfish.datamodel.routing_policy.statement.SetWeight;
import org.batfish.datamodel.routing_policy.statement.Statement;
import org.batfish.datamodel.routing_policy.statement.Statements;
import org.batfish.representation.palo_alto.PolicyRule.Action;
import org.batfish.representation.palo_alto.RedistRule.AddressFamilyIdentifier;
import org.batfish.representation.palo_alto.RedistRule.RouteTableType;
import org.batfish.representation.palo_alto.application_definitions.ApplicationDefinition;
import org.batfish.representation.palo_alto.application_definitions.Default;
import org.batfish.representation.palo_alto.application_definitions.Port;

/** Utility conversions functions for {@link PaloAltoConfiguration} */
final class Conversions {

  private static final Statement ROUTE_MAP_PERMIT_STATEMENT =
      new If(
          BooleanExprs.CALL_EXPR_CONTEXT,
          ImmutableList.of(Statements.ReturnTrue.toStaticStatement()),
          ImmutableList.of(Statements.ExitAccept.toStaticStatement()));
  private static final Statement ROUTE_MAP_DENY_STATEMENT =
      new If(
          BooleanExprs.CALL_EXPR_CONTEXT,
          ImmutableList.of(Statements.ReturnFalse.toStaticStatement()),
          ImmutableList.of(Statements.ExitReject.toStaticStatement()));

  static @Nonnull Statement toStatement(PolicyRule policyRule, Warnings w) {
    ImmutableList.Builder<Statement> trueStatements = ImmutableList.builder();
    ImmutableList.Builder<BooleanExpr> conjuncts = ImmutableList.builder();

    // matches
    policyRule.getMatches().map(match -> toBooleanExpr(match, w)).forEach(conjuncts::add);

    // updates
    policyRule.getUpdates().map(u -> toStatement(u, policyRule, w)).forEach(trueStatements::add);

    assert policyRule.getAction() != null;
    trueStatements.add(
        policyRule.getAction() == Action.ALLOW
            ? ROUTE_MAP_PERMIT_STATEMENT
            : ROUTE_MAP_DENY_STATEMENT);

    // if the condition of this policy rule does not match then fall through (no false statements)
    return new If(new Conjunction(conjuncts.build()), trueStatements.build(), ImmutableList.of());
  }

  /** Creates and stores a routing policy from the given statement in configuration object */
  static void statementToRoutingPolicy(
      Statement statement, Configuration c, String routingPolicyName) {
    RoutingPolicy.builder()
        .setOwner(c)
        .setName(routingPolicyName)
        .setStatements(ImmutableList.of(statement))
        .build();
  }

  private static @Nonnull BooleanExpr toBooleanExpr(PolicyRuleMatch match, Warnings w) {
    return match.accept(
        new PolicyRuleMatchVisitor<BooleanExpr>() {
          @Override
          public BooleanExpr visitPolicyRuleMatchAddressPrefixSet(
              PolicyRuleMatchAddressPrefixSet policyRuleMatchAddressPrefixSet) {
            Disjunction disjunction = new Disjunction();
            for (AddressPrefix addressPrefix :
                policyRuleMatchAddressPrefixSet.getAddressPrefixes()) {
              if (addressPrefix.getExact()) {
                disjunction
                    .getDisjuncts()
                    .add(
                        new MatchPrefixSet(
                            DestinationNetwork.instance(),
                            new ExplicitPrefixSet(
                                new PrefixSpace(
                                    PrefixRange.fromPrefix(addressPrefix.getPrefix())))));
              } else {
                disjunction
                    .getDisjuncts()
                    .add(
                        new MatchPrefixSet(
                            DestinationNetwork.instance(),
                            new ExplicitPrefixSet(
                                new PrefixSpace(
                                    new PrefixRange(
                                        addressPrefix.getPrefix(),
                                        new SubRange(
                                            addressPrefix.getPrefix().getPrefixLength(),
                                            Prefix.MAX_PREFIX_LENGTH))))));
              }
            }
            return disjunction;
          }

          @Override
          public BooleanExpr visitPolicyRuleMatchAsPathRegex(
              PolicyRuleMatchAsPathRegex policyRuleMatchAsPathRegex) {
            String regex = toJavaRegex(policyRuleMatchAsPathRegex.getRegex());
            try {
              Pattern.compile(regex);
            } catch (PatternSyntaxException e) {
              w.redFlagf(
                  "Unsupported as-path regex %s: treating it as matching no routes",
                  policyRuleMatchAsPathRegex.getRegex());
              return BooleanExprs.FALSE;
            }
            return MatchAsPath.of(InputAsPath.instance(), AsPathMatchRegex.of(regex));
          }

          @Override
          public BooleanExpr visitPolicyRuleMatchFromPeerSet(
              PolicyRuleMatchFromPeerSet policyRuleMatchFromPeerSet) {
            // Cannot be currently represented by any match boolean expressions
            return BooleanExprs.TRUE;
          }
        });
  }

  /** Converts a PAN-OS as-path regex, where {@code _} matches an AS number boundary, to Java. */
  private static @Nonnull String toJavaRegex(String regex) {
    return regex.replace("_", "(,|\\{|\\}|^|$| )");
  }

  /** Matches an as-path regex that names exactly one AS number, such as {@code _65001_}. */
  private static final Pattern SINGLE_AS_REGEX = Pattern.compile("_([0-9]{1,10})_");

  /**
   * Converts {@code as-path remove}. The only modeled case is a rule whose as-path regex names a
   * single AS number, in which case PAN-OS removes that AS and keeps the rest of the path.
   */
  private static @Nonnull Statement toAsPathRemoveStatement(PolicyRule rule, Warnings w) {
    PolicyRuleMatchAsPathRegex match = rule.getMatchAsPathRegex();
    if (match != null) {
      Matcher matcher = SINGLE_AS_REGEX.matcher(match.getRegex());
      if (matcher.matches()) {
        return new ExcludeAsPath(
            new LiteralAsList(ImmutableList.of(new ExplicitAs(Long.parseLong(matcher.group(1))))));
      }
    }
    w.redFlagf(
        "Policy rule %s: as-path remove is only supported with an as-path regex naming a single AS,"
            + " such as _65001_; ignoring it",
        rule.getName());
    return new Comment("unsupported as-path remove");
  }

  private static @Nonnull Statement toStatement(
      PolicyRuleUpdate update, PolicyRule rule, Warnings w) {
    return update.accept(
        new PolicyRuleUpdateVisitior<Statement>() {
          @Override
          public Statement visitPolicyRuleUpdateAsPathRemove(
              PolicyRuleUpdateAsPathRemove policyRuleUpdateAsPathRemove) {
            return toAsPathRemoveStatement(rule, w);
          }

          @Override
          public Statement visitPolicyRuleUpdateMetric(
              PolicyRuleUpdateMetric policyRuleUpdateMetric) {
            return new SetMetric(new LiteralLong(policyRuleUpdateMetric.getMetric()));
          }

          @Override
          public Statement visitPolicyRuleUpdateOrigin(
              PolicyRuleUpdateOrigin policyRuleUpdateOrigin) {
            return new SetOrigin(new LiteralOrigin(policyRuleUpdateOrigin.getOrigin(), null));
          }

          @Override
          public Statement visitPolicyRuleUpdateWeight(
              PolicyRuleUpdateWeight policyRuleUpdateWeight) {
            return new SetWeight(new LiteralInt(policyRuleUpdateWeight.getWeight()));
          }
        });
  }

  /** Returns a routing policy representing all the redist-rules at the BgpVr level */
  static RoutingPolicy getBgpCommonExportPolicy(
      BgpVr bgpVr, VirtualRouter vr, Warnings w, Configuration c) {
    Map<RedistRuleRefNameOrPrefix, RedistRule> redistRules = bgpVr.getRedistRules();
    ImmutableList.Builder<Statement> statementsForCommonExportPolicy = ImmutableList.builder();

    for (Entry<RedistRuleRefNameOrPrefix, RedistRule> redistRule : redistRules.entrySet()) {
      if (redistRule.getValue().getAddressFamilyIdentifier() != AddressFamilyIdentifier.IPV4) {
        // no export policies will be created for IPv6
        continue;
      }
      Prefix redistPrefix = redistRule.getKey().getPrefix();
      if (redistPrefix != null) {
        if (Boolean.FALSE.equals(redistRule.getValue().getEnable())) {
          continue;
        }
        statementsForCommonExportPolicy.add(
            redistPrefixRuleToIfStatement(redistRule.getValue(), redistPrefix));
        continue;
      }
      RedistProfile redistProfile =
          vr.getRedistProfiles().get(redistRule.getKey().getRedistProfileName());
      if (redistProfile == null) {
        w.redFlagf(
            "redist-profile %s referred in %s: BGP does not exist",
            redistRule.getKey().getRedistProfileName(), vr.getName());
        continue;
      }
      If ifStatement = redistRuleToIfStatement(redistRule.getValue(), redistProfile);
      if (ifStatement == null) {
        continue;
      }
      statementsForCommonExportPolicy.add(ifStatement);
    }

    // all BGP/IBGP type routes should be eligible for export
    statementsForCommonExportPolicy.add(
        new If(
            new MatchProtocol(RoutingProtocol.BGP, RoutingProtocol.IBGP),
            ImmutableList.of(Statements.ReturnTrue.toStaticStatement()),
            ImmutableList.of()));

    // Finally, the export policy ends with returning false: if the route falls through till this
    // point then it should not be exported
    statementsForCommonExportPolicy.add(Statements.ReturnFalse.toStaticStatement());

    String policyName = generatedBgpCommonExportPolicyName(vr.getName());
    RoutingPolicy commonExportPolicy = new RoutingPolicy(policyName, c);
    commonExportPolicy.getStatements().addAll(statementsForCommonExportPolicy.build());
    return commonExportPolicy;
  }

  /**
   * Returns a main-RIB-independent BGP network policy for a logical router with {@code
   * always-advertise-network-route} enabled, originating each enabled IPv4 unicast {@code
   * advertise-network} prefix regardless of whether it is in the main RIB.
   */
  static @Nonnull RoutingPolicy generateBgpMainRibIndependentNetworkPolicy(
      BgpVr bgpVr, VirtualRouter vr, Configuration c) {
    ImmutableList.Builder<Statement> statements = ImmutableList.builder();
    statements.add(new SetNextHop(DiscardNextHop.INSTANCE));
    bgpVr.getRedistRules().entrySet().stream()
        .filter(
            e ->
                e.getKey().getPrefix() != null
                    && !Boolean.FALSE.equals(e.getValue().getEnable())
                    && e.getValue().getAddressFamilyIdentifier() == AddressFamilyIdentifier.IPV4
                    && (e.getValue().getRouteTableType() == RouteTableType.UNICAST
                        || e.getValue().getRouteTableType() == RouteTableType.BOTH))
        .sorted(Comparator.comparing(e -> e.getKey().getPrefix()))
        .forEach(
            e -> {
              Prefix prefix = e.getKey().getPrefix();
              RedistRule rule = e.getValue();
              ImmutableList.Builder<Statement> trueStatements = ImmutableList.builder();
              if (rule.getOrigin() != null) {
                trueStatements.add(new SetOrigin(new LiteralOrigin(rule.getOrigin(), null)));
              }
              trueStatements.add(Statements.ExitAccept.toStaticStatement());
              statements.add(
                  new If(
                      new Conjunction(
                          ImmutableList.of(
                              new Not(
                                  new MatchProtocol(
                                      RoutingProtocol.BGP,
                                      RoutingProtocol.IBGP,
                                      RoutingProtocol.AGGREGATE)),
                              new MatchPrefixSet(
                                  DestinationNetwork.instance(),
                                  new ExplicitPrefixSet(
                                      new PrefixSpace(PrefixRange.fromPrefix(prefix)))))),
                      trueStatements.build(),
                      ImmutableList.of()));
            });
    statements.add(Statements.ExitReject.toStaticStatement());
    return RoutingPolicy.builder()
        .setOwner(c)
        .setName(generatedBgpMainRibIndependentNetworkPolicyName(vr.getName()))
        .setStatements(statements.build())
        .build();
  }

  /**
   * Returns a statement that redistributes non-BGP routes whose network is exactly {@code prefix}.
   */
  private static If redistPrefixRuleToIfStatement(RedistRule redistRule, Prefix prefix) {
    PrefixSpace prefixSpace = new PrefixSpace();
    prefixSpace.addPrefix(prefix);
    ImmutableList.Builder<Statement> trueStatements = ImmutableList.builder();
    if (redistRule.getOrigin() != null) {
      trueStatements.add(new SetOrigin(new LiteralOrigin(redistRule.getOrigin(), null)));
    }
    trueStatements.add(ROUTE_MAP_PERMIT_STATEMENT);
    return new If(
        new Conjunction(
            ImmutableList.of(
                new Not(new MatchProtocol(RoutingProtocol.BGP, RoutingProtocol.IBGP)),
                new MatchPrefixSet(
                    DestinationNetwork.instance(), new ExplicitPrefixSet(prefixSpace)))),
        trueStatements.build(),
        // just fall through if the conditions are not matched
        ImmutableList.of());
  }

  private static @Nullable If redistRuleToIfStatement(
      RedistRule redistRule, RedistProfile redistProfile) {
    // TODO: handle priority of redist profile
    RedistProfileFilter filter = redistProfile.getFilter();
    if (filter == null) {
      return null;
    }

    ImmutableList.Builder<BooleanExpr> redistConditions = ImmutableList.builder();

    ImmutableList.Builder<RoutingProtocol> protocolConditions = ImmutableList.builder();
    for (RoutingProtocol protocol : filter.getRoutingProtocols()) {
      protocolConditions.add(protocol);
      // BGP means both BGP and IBGP
      if (protocol == RoutingProtocol.BGP) {
        protocolConditions.add(RoutingProtocol.IBGP);
      }
    }
    redistConditions.add(new MatchProtocol(protocolConditions.build()));

    // If prefixes are specified, match them. If not, any prefix is allowed.
    if (!filter.getDestinationPrefixes().isEmpty()) {
      PrefixSpace prefixSpace = new PrefixSpace();
      for (Prefix prefix : filter.getDestinationPrefixes()) {
        prefixSpace.addPrefix(prefix);
      }
      MatchPrefixSet matchPrefixSet =
          new MatchPrefixSet(DestinationNetwork.instance(), new ExplicitPrefixSet(prefixSpace));
      redistConditions.add(matchPrefixSet);
    }

    ImmutableList.Builder<Statement> trueStatements = ImmutableList.builder();
    if (redistRule.getOrigin() != null) {
      trueStatements.add(new SetOrigin(new LiteralOrigin(redistRule.getOrigin(), null)));
    }
    trueStatements.add(
        redistProfile.getAction() == RedistProfile.Action.REDIST
            ? ROUTE_MAP_PERMIT_STATEMENT
            : ROUTE_MAP_DENY_STATEMENT);

    return new If(
        new Conjunction(redistConditions.build()),
        trueStatements.build(),
        // just fall through if the conditions are not matched
        ImmutableList.of());
  }

  static RoutingPolicy computeAndSetPerPeerExportPolicy(
      BgpPeer peer,
      Configuration c,
      VirtualRouter vr,
      BgpVr bgpVr,
      String peerGroupName,
      boolean removePrivateAs,
      Warnings w) {
    List<PolicyRule> exportPolicyRulesUsedByThisPeer =
        bgpVr.getExportPolicyRules().values().stream()
            .filter(Conversions::isPolicyRuleEnabled)
            .filter(ep -> ep.getUsedBy().contains(peerGroupName))
            .collect(ImmutableList.toImmutableList());

    List<Statement> statementsForExportPolicyRules =
        exportPolicyRulesUsedByThisPeer.stream()
            .map(rule -> toStatement(rule, w))
            .collect(ImmutableList.toImmutableList());

    // making a routing policy for the above statements so we can use it later in a CallExpr (we
    // need CallExpr to use in a Conjunction as list of If statements cannot be used in a
    // Conjunction)
    String policyRulesRpNameForPeer =
        getRoutingPolicyNameForExportPolicyRulesForPeer(vr.getName(), peer.getName());
    RoutingPolicy.builder()
        .setOwner(c)
        .setName(policyRulesRpNameForPeer)
        .setStatements(
            !statementsForExportPolicyRules.isEmpty()
                ? statementsForExportPolicyRules
                : ImmutableList.of(Statements.ExitAccept.toStaticStatement()))
        .build();

    // for a route to be exported by this peer, it has to match the common BGP export policy AND
    // "any" of the policy rules used by this peer
    Conjunction canMatchRedistributeAndAllExportRules =
        new Conjunction(
            ImmutableList.of(
                new CallExpr(generatedBgpCommonExportPolicyName(vr.getName())),
                new CallExpr(policyRulesRpNameForPeer)));

    ImmutableList.Builder<Statement> statements = ImmutableList.builder();
    if (removePrivateAs) {
      // Before the policy rules, so that ASes they prepend are kept.
      statements.add(REMOVE_PRIVATE_AS_IF_ALL_PRIVATE);
    }
    statements.add(
        new If(
            canMatchRedistributeAndAllExportRules,
            ImmutableList.of(Statements.ExitAccept.toStaticStatement()),
            ImmutableList.of(Statements.ExitReject.toStaticStatement())));

    return RoutingPolicy.builder()
        .setOwner(c)
        .setName(generatedBgpPeerExportPolicyName(vr.getName(), peer.getName()))
        .setStatements(statements.build())
        .build();
  }

  /** Matches an AS path that contains a public AS number. */
  private static final AsPathMatchExpr CONTAINS_PUBLIC_AS =
      AsPathMatchAny.of(
          Stream.of(
                  Range.closed(0L, 64511L),
                  Range.closed(65535L, 4199999999L),
                  Range.singleton(4294967295L))
              .map(range -> AsSetsMatchingRanges.of(false, false, ImmutableList.of(range)))
              .collect(ImmutableList.toImmutableList()));

  /**
   * PAN-OS {@code remove-private-as}: empties an AS path made up only of private AS numbers. A path
   * that also has a public AS number is left intact.
   */
  private static final Statement REMOVE_PRIVATE_AS_IF_ALL_PRIVATE =
      new If(
          new Not(MatchAsPath.of(InputAsPath.instance(), CONTAINS_PUBLIC_AS)),
          ImmutableList.of(Statements.RemovePrivateAs.toStaticStatement()));

  static @Nullable RoutingPolicy computeAndSetPerPeerImportPolicy(
      BgpPeer peer,
      Configuration c,
      VirtualRouter vr,
      BgpVr bgpVr,
      String peerGroupName,
      Warnings w) {
    List<PolicyRule> importPolicyRulesUsedByThisPeer =
        bgpVr.getImportPolicyRules().values().stream()
            .filter(Conversions::isPolicyRuleEnabled)
            .filter(ep -> ep.getUsedBy().contains(peerGroupName))
            .collect(ImmutableList.toImmutableList());

    if (importPolicyRulesUsedByThisPeer.isEmpty()) {
      return null;
    }

    List<Statement> statementsForImportPolicyRules =
        Stream.concat(
                importPolicyRulesUsedByThisPeer.stream().map(rule -> toStatement(rule, w)),
                // adding a final false statement to reject anything which didn't match any of the
                // above policy rules
                Stream.of(Statements.ReturnFalse.toStaticStatement()))
            .collect(ImmutableList.toImmutableList());

    return RoutingPolicy.builder()
        .setOwner(c)
        .setName(generatedBgpPeerImportPolicyName(vr.getName(), peer.getName()))
        .setStatements(statementsForImportPolicyRules)
        .build();
  }

  /**
   * Returns {@code false} only for a policy rule explicitly disabled with {@code enable no}. A rule
   * with no {@code enable} line is treated as enabled.
   */
  private static boolean isPolicyRuleEnabled(PolicyRule rule) {
    return !Boolean.FALSE.equals(rule.getEnable());
  }

  static String getRoutingPolicyNameForExportPolicyRulesForPeer(String vrName, String peerName) {
    return String.format("~BGP_POLICY_RULE_EXPORT_POLICY:%s:%s~", vrName, peerName);
  }

  /** Convert an {@link ApplicationDefinition} into a datamodel {@link Application}. */
  @VisibleForTesting
  static @Nonnull Application definitionToApp(ApplicationDefinition appDef) {
    String appName = appDef.getName();
    return Application.builder(appName)
        .setDescription(String.format("built-in application %s", appName))
        .addServices(toServices(appDef))
        .build();
  }

  /**
   * Return a {@link List} of {@link Service}s corresponding to the specified {@link
   * ApplicationDefinition}.
   */
  private static @Nonnull List<Service> toServices(ApplicationDefinition appDef) {
    String appName = appDef.getName();
    Default defaultVal = appDef.getDefault();
    // Skip applications without any default port/protocol info - nothing to do in Batfish yet
    if (defaultVal == null) {
      return ImmutableList.of();
    }

    if (defaultVal.getPort() != null) {
      return portToServices(appName, defaultVal.getPort());
    } else if (defaultVal.getIdentByIpProtocol() != null) {
      return protocolToServices(appName, defaultVal.getIdentByIpProtocol());
    } else if (defaultVal.getIdentByIcmpType() != null) {
      return ImmutableList.of(icmpTypeToService(appName, defaultVal.getIdentByIcmpType()));
    }
    // Just ignore ping6/icmp6 type for now
    assert appName.equals("ping6");
    return ImmutableList.of();
  }

  private static @Nonnull List<Service> portToServices(String appName, Port port) {
    return port.getMember().stream()
        .map(m -> portMemberToService(appName, m))
        .filter(Optional::isPresent)
        .map(Optional::get)
        .collect(ImmutableList.toImmutableList());
  }

  /**
   * Convert a {@link Port} {@code member} string to its corresponding {@link Service}. If there is
   * no IPv4 service that corresponds to this member, then {@link Optional#empty()} is returned.
   */
  private static Optional<Service> portMemberToService(String appName, String member) {
    Service.Builder service = Service.builder(String.format("%s (%s)", appName, member));
    String[] parts = member.split("/", -1);
    assert parts.length == 2;
    String protocol = parts[0];
    String ports = parts[1];

    // Only TCP and UDP built-in applications have specific ports
    if (protocol.equals("tcp") || protocol.equals("udp")) {
      portsStringToIntegerSpace(ports).getSubRanges().forEach(service::addPorts);
    } else {
      assert ports.equals("dynamic");
    }

    switch (protocol) {
      case "icmp":
        return Optional.of(service.setIpProtocol(IpProtocol.ICMP).build());
      case "icmp6":
        return Optional.empty();
      case "tcp":
        return Optional.of(service.setIpProtocol(IpProtocol.TCP).build());
      case "udp":
      default:
        assert protocol.equals("udp");
        return Optional.of(service.setIpProtocol(IpProtocol.UDP).build());
    }
  }

  /**
   * Convert a string representing an application's ports into its {@link IntegerSpace}
   * representation.
   */
  @VisibleForTesting
  static IntegerSpace portsStringToIntegerSpace(String ports) {
    String[] parts = ports.replace(" ", "").split(",", -1);

    IntegerSpace.Builder space = IntegerSpace.builder();
    for (String part : parts) {
      // Keyword
      // TODO confirm behavior of dynamic
      if (part.equals("dynamic") || part.equals("any")) {
        return IntegerSpace.PORTS;
      }

      // Plain number
      if (!part.contains("-")) {
        Integer val = Ints.tryParse(part);
        assert val != null;
        space.including(val);
        continue;
      }

      // Range
      space.including(rangeStringToSubRange(part));
    }
    return space.build();
  }

  /**
   * Convert a simple range-string (e.g. "1234-1236") into a {@link SubRange}. The provided {@code
   * range} must be a {@link String} containing a start number, hyphen, and end number.
   */
  private static @Nonnull SubRange rangeStringToSubRange(String range) {
    String[] loHi = range.split("-", -1);
    assert loHi.length == 2;
    Integer lo = Ints.tryParse(loHi[0]);
    Integer hi = Ints.tryParse(loHi[1]);
    assert lo != null && hi != null;
    assert hi >= lo;
    return new SubRange(lo, hi);
  }

  /**
   * Return a {@link List} of {@link Service}s representing the specified {@code protocol} (number
   * or number range).
   */
  private static @Nonnull List<Service> protocolToServices(String appName, String protocol) {
    // Range of protocol numbers
    if (protocol.contains("-")) {
      return rangeStringToSubRange(protocol)
          .asStream()
          .mapToObj(i ->
              Service.builder(String.format("%s (IP protocol %d)", appName, i))
                  .setIpProtocol(IpProtocol.fromNumber(i))
                  .build())
          .collect(ImmutableList.toImmutableList());
    }

    // Single number
    Integer protocolNumber = Ints.tryParse(protocol);
    assert protocolNumber != null;
    return ImmutableList.of(
        Service.builder(appName).setIpProtocol(IpProtocol.fromNumber(protocolNumber)).build());
  }

  /** Return a {@link Service} representing the specified {@code icmpType} (number). */
  private static @Nonnull Service icmpTypeToService(String appName, String icmpType) {
    Integer integer = Ints.tryParse(icmpType);
    assert integer != null;
    return Service.builder(appName).setIpProtocol(IpProtocol.ICMP).setIcmpType(integer).build();
  }

  private Conversions() {} // don't allow instantiation
}
