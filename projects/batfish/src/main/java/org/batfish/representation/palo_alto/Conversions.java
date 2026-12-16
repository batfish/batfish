package org.batfish.representation.palo_alto;

import static org.batfish.datamodel.Names.generatedBgpCommonExportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpPeerExportPolicyName;
import static org.batfish.datamodel.Names.generatedBgpPeerImportPolicyName;
import static org.batfish.datamodel.routing_policy.Common.DEFAULT_UNDERSCORE_REPLACEMENT;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ImmutableList;
import com.google.common.primitives.Ints;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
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
import org.batfish.datamodel.routing_policy.as_path.AsPathMatchRegex;
import org.batfish.datamodel.routing_policy.as_path.InputAsPath;
import org.batfish.datamodel.routing_policy.as_path.MatchAsPath;
import org.batfish.datamodel.routing_policy.communities.AllExtendedCommunities;
import org.batfish.datamodel.routing_policy.communities.AllStandardCommunities;
import org.batfish.datamodel.routing_policy.communities.ColonSeparatedRendering;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchAll;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchExpr;
import org.batfish.datamodel.routing_policy.communities.CommunityMatchRegex;
import org.batfish.datamodel.routing_policy.communities.CommunitySet;
import org.batfish.datamodel.routing_policy.communities.CommunitySetDifference;
import org.batfish.datamodel.routing_policy.communities.CommunitySetExpr;
import org.batfish.datamodel.routing_policy.communities.CommunitySetUnion;
import org.batfish.datamodel.routing_policy.communities.HasCommunity;
import org.batfish.datamodel.routing_policy.communities.InputCommunities;
import org.batfish.datamodel.routing_policy.communities.LiteralCommunitySet;
import org.batfish.datamodel.routing_policy.communities.MatchCommunities;
import org.batfish.datamodel.routing_policy.communities.SetCommunities;
import org.batfish.datamodel.routing_policy.expr.BooleanExpr;
import org.batfish.datamodel.routing_policy.expr.BooleanExprs;
import org.batfish.datamodel.routing_policy.expr.CallExpr;
import org.batfish.datamodel.routing_policy.expr.Conjunction;
import org.batfish.datamodel.routing_policy.expr.DestinationNetwork;
import org.batfish.datamodel.routing_policy.expr.Disjunction;
import org.batfish.datamodel.routing_policy.expr.ExplicitPrefixSet;
import org.batfish.datamodel.routing_policy.expr.IntComparator;
import org.batfish.datamodel.routing_policy.expr.IpNextHop;
import org.batfish.datamodel.routing_policy.expr.IpPrefix;
import org.batfish.datamodel.routing_policy.expr.LiteralInt;
import org.batfish.datamodel.routing_policy.expr.LiteralLong;
import org.batfish.datamodel.routing_policy.expr.LiteralOrigin;
import org.batfish.datamodel.routing_policy.expr.LocalAs;
import org.batfish.datamodel.routing_policy.expr.MatchMetric;
import org.batfish.datamodel.routing_policy.expr.MatchPrefixSet;
import org.batfish.datamodel.routing_policy.expr.MatchProtocol;
import org.batfish.datamodel.routing_policy.expr.MultipliedAs;
import org.batfish.datamodel.routing_policy.expr.NextHopIp;
import org.batfish.datamodel.routing_policy.statement.Comment;
import org.batfish.datamodel.routing_policy.statement.If;
import org.batfish.datamodel.routing_policy.statement.PrependAsPath;
import org.batfish.datamodel.routing_policy.statement.SetLocalPreference;
import org.batfish.datamodel.routing_policy.statement.SetMetric;
import org.batfish.datamodel.routing_policy.statement.SetNextHop;
import org.batfish.datamodel.routing_policy.statement.SetOrigin;
import org.batfish.datamodel.routing_policy.statement.SetWeight;
import org.batfish.datamodel.routing_policy.statement.Statement;
import org.batfish.datamodel.routing_policy.statement.Statements;
import org.batfish.representation.palo_alto.PolicyRule.Action;
import org.batfish.representation.palo_alto.PolicyRuleMatchRouteTable.RouteTable;
import org.batfish.representation.palo_alto.RedistRule.AddressFamilyIdentifier;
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

  /**
   * Converts a policy rule. {@code importPeerName} is the peer whose import policy the statement is
   * for, or {@code null} for an export policy.
   */
  static @Nonnull Statement toStatement(PolicyRule policyRule, @Nullable String importPeerName) {
    ImmutableList.Builder<Statement> trueStatements = ImmutableList.builder();
    ImmutableList.Builder<BooleanExpr> conjuncts = ImmutableList.builder();

    // matches
    policyRule
        .getMatches()
        .map(match -> toBooleanExpr(match, importPeerName))
        .forEach(conjuncts::add);

    // updates
    policyRule.getUpdates().map(Conversions::toStatement).forEach(trueStatements::add);
    toSetCommunities(policyRule).ifPresent(trueStatements::add);

    // A rule with no action is treated as deny; PaloAltoConfiguration files a warning for it.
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

  private static @Nonnull BooleanExpr toBooleanExpr(
      PolicyRuleMatch match, @Nullable String importPeerName) {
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
            return MatchAsPath.of(
                InputAsPath.instance(),
                AsPathMatchRegex.of(toJavaRegex(policyRuleMatchAsPathRegex.getRegex())));
          }

          @Override
          public BooleanExpr visitPolicyRuleMatchCommunityRegex(
              PolicyRuleMatchCommunityRegex policyRuleMatchCommunityRegex) {
            return new MatchCommunities(
                InputCommunities.instance(),
                new HasCommunity(
                    CommunityMatchAll.matchAll(
                        ImmutableList.of(
                            AllStandardCommunities.instance(),
                            toCommunityMatchRegex(policyRuleMatchCommunityRegex.getRegex())))));
          }

          @Override
          public BooleanExpr visitPolicyRuleMatchExtendedCommunityRegex(
              PolicyRuleMatchExtendedCommunityRegex policyRuleMatchExtendedCommunityRegex) {
            // Extended communities have no regex rendering; PaloAltoConfiguration warns.
            return BooleanExprs.FALSE;
          }

          @Override
          public BooleanExpr visitPolicyRuleMatchFromPeerSet(
              PolicyRuleMatchFromPeerSet policyRuleMatchFromPeerSet) {
            if (importPeerName == null) {
              // Locally originated routes have no originating peer and never match. An export
              // policy cannot tell which peer a BGP route came from, so any BGP route matches;
              // PaloAltoConfiguration warns.
              return new MatchProtocol(RoutingProtocol.BGP, RoutingProtocol.IBGP);
            }
            // An import policy is built for a single peer, so the condition is known statically.
            return policyRuleMatchFromPeerSet.getFromPeers().contains(importPeerName)
                ? BooleanExprs.TRUE
                : BooleanExprs.FALSE;
          }

          @Override
          public BooleanExpr visitPolicyRuleMatchMed(PolicyRuleMatchMed policyRuleMatchMed) {
            return new MatchMetric(IntComparator.EQ, new LiteralLong(policyRuleMatchMed.getMed()));
          }

          @Override
          public BooleanExpr visitPolicyRuleMatchNextHop(
              PolicyRuleMatchNextHop policyRuleMatchNextHop) {
            // Match a next hop anywhere in each configured prefix.
            PrefixSpace nextHops = new PrefixSpace();
            policyRuleMatchNextHop
                .getNextHops()
                .forEach(prefix ->
                    nextHops.addPrefixRange(
                        new PrefixRange(
                            prefix,
                            new SubRange(prefix.getPrefixLength(), Prefix.MAX_PREFIX_LENGTH))));
            return new MatchPrefixSet(
                new IpPrefix(NextHopIp.instance(), new LiteralInt(Prefix.MAX_PREFIX_LENGTH)),
                new ExplicitPrefixSet(nextHops));
          }

          @Override
          public BooleanExpr visitPolicyRuleMatchRouteTable(
              PolicyRuleMatchRouteTable policyRuleMatchRouteTable) {
            // Batfish models only the unicast table.
            return policyRuleMatchRouteTable.getRouteTable() == RouteTable.MULTICAST
                ? BooleanExprs.FALSE
                : BooleanExprs.TRUE;
          }
        });
  }

  private static @Nonnull Statement toStatement(PolicyRuleUpdate update) {
    return update.accept(
        new PolicyRuleUpdateVisitior<Statement>() {
          @Override
          public Statement visitPolicyRuleUpdateAsPath(
              PolicyRuleUpdateAsPath policyRuleUpdateAsPath) {
            switch (policyRuleUpdateAsPath.getType()) {
              case PREPEND:
              case REMOVE_AND_PREPEND:
                // Removing the matched AS numbers is not modeled; PaloAltoConfiguration warns.
                // On an eBGP session, prepend N advertises N copies of the local AS in total, so
                // the rule adds N - 1 to the copy that eBGP export adds. iBGP behavior is
                // unverified; the same N - 1 copies are added there.
                int extraCopies = policyRuleUpdateAsPath.getPrependCount() - 1;
                if (extraCopies == 0) {
                  return new Comment(
                      String.format("as-path %s 1", policyRuleUpdateAsPath.getType()));
                }
                return new PrependAsPath(
                    new MultipliedAs(LocalAs.instance(), new LiteralInt(extraCopies)));
              case NONE:
              case REMOVE:
                return new Comment(String.format("as-path %s", policyRuleUpdateAsPath.getType()));
            }
            throw new IllegalStateException(
                "Unhandled as-path update type " + policyRuleUpdateAsPath.getType());
          }

          @Override
          public Statement visitPolicyRuleUpdateLocalPreference(
              PolicyRuleUpdateLocalPreference policyRuleUpdateLocalPreference) {
            return new SetLocalPreference(
                new LiteralLong(policyRuleUpdateLocalPreference.getLocalPreference()));
          }

          @Override
          public Statement visitPolicyRuleUpdateNextHop(
              PolicyRuleUpdateNextHop policyRuleUpdateNextHop) {
            return new SetNextHop(
                new IpNextHop(ImmutableList.of(policyRuleUpdateNextHop.getNextHop())));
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

  /**
   * Returns a statement that applies the rule's community and extended-community updates, or
   * nothing if neither changes the route's communities. Both updates go into one {@link
   * SetCommunities}, since each such statement computes the route's communities from the input
   * route rather than from the output of an earlier statement.
   */
  private static @Nonnull Optional<Statement> toSetCommunities(PolicyRule policyRule) {
    CommunitySetExpr communities = InputCommunities.instance();
    PolicyRuleCommunityUpdate standard = policyRule.getUpdateCommunity();
    if (standard != null) {
      communities = applyCommunityUpdate(communities, standard, false);
    }
    PolicyRuleCommunityUpdate extended = policyRule.getUpdateExtendedCommunity();
    if (extended != null) {
      communities = applyCommunityUpdate(communities, extended, true);
    }
    return communities == InputCommunities.instance()
        ? Optional.empty()
        : Optional.of(new SetCommunities(communities));
  }

  /**
   * Applies a {@code community} update, or an {@code extended-community} update if {@code
   * extended}, to {@code communities}. Each kind of update replaces or removes only communities of
   * its own kind.
   */
  private static @Nonnull CommunitySetExpr applyCommunityUpdate(
      CommunitySetExpr communities, PolicyRuleCommunityUpdate update, boolean extended) {
    CommunityMatchExpr kind =
        extended ? AllExtendedCommunities.instance() : AllStandardCommunities.instance();
    switch (update.getType()) {
      case NONE:
        return communities;
      case REMOVE_ALL:
        return new CommunitySetDifference(communities, kind);
      case REMOVE_REGEX:
        if (extended) {
          // Extended communities have no regex rendering; PaloAltoConfiguration warns.
          return communities;
        }
        assert update.getRegex() != null;
        return new CommunitySetDifference(
            communities,
            CommunityMatchAll.matchAll(
                ImmutableList.of(kind, toCommunityMatchRegex(update.getRegex()))));
      case APPEND:
        return CommunitySetUnion.of(
            communities, new LiteralCommunitySet(CommunitySet.of(update.getCommunities())));
      case OVERWRITE:
        return CommunitySetUnion.of(
            new CommunitySetDifference(communities, kind),
            new LiteralCommunitySet(CommunitySet.of(update.getCommunities())));
    }
    throw new IllegalStateException("Unhandled community update type " + update.getType());
  }

  /**
   * Converts a PAN-OS community regex to a match on a standard community rendered as {@code
   * AS:VAL}. PAN-OS uses {@code _} as a delimiter that matches a boundary, as Cisco does.
   */
  private static @Nonnull CommunityMatchRegex toCommunityMatchRegex(String regex) {
    return new CommunityMatchRegex(ColonSeparatedRendering.instance(), toJavaRegex(regex));
  }

  /** Converts a PAN-OS BGP regex to a Java regex, translating the {@code _} delimiter. */
  private static @Nonnull String toJavaRegex(String regex) {
    return regex.replaceAll("_", DEFAULT_UNDERSCORE_REPLACEMENT);
  }

  /** Returns a routing policy representing all the redist-rules at the BgpVr level */
  static RoutingPolicy getBgpCommonExportPolicy(
      BgpVr bgpVr, VirtualRouter vr, Warnings w, Configuration c) {
    Map<RedistRuleRefNameOrPrefix, RedistRule> redistRules = bgpVr.getRedistRules();
    ImmutableList.Builder<Statement> statementsForCommonExportPolicy = ImmutableList.builder();

    for (Entry<RedistRuleRefNameOrPrefix, RedistRule> redistRule : redistRules.entrySet()) {
      if (redistRule.getKey().getRedistProfileName() == null) {
        // TODO handle redist-rules with prefix and IP addresses
        continue;
      }
      if (redistRule.getValue().getAddressFamilyIdentifier() != AddressFamilyIdentifier.IPV4) {
        // no export policies will be created for IPv6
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
      BgpPeer peer, Configuration c, VirtualRouter vr, BgpVr bgpVr, String peerGroupName) {
    List<PolicyRule> exportPolicyRulesUsedByThisPeer =
        bgpVr.getExportPolicyRules().values().stream()
            .filter(Conversions::isPolicyRuleEnabled)
            .filter(ep -> ep.getUsedBy().contains(peerGroupName))
            .collect(ImmutableList.toImmutableList());

    List<Statement> statementsForExportPolicyRules =
        exportPolicyRulesUsedByThisPeer.stream()
            .map(rule -> toStatement(rule, null))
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

    return RoutingPolicy.builder()
        .setOwner(c)
        .setName(generatedBgpPeerExportPolicyName(vr.getName(), peer.getName()))
        .setStatements(
            ImmutableList.of(
                new If(
                    canMatchRedistributeAndAllExportRules,
                    ImmutableList.of(Statements.ExitAccept.toStaticStatement()),
                    ImmutableList.of(Statements.ExitReject.toStaticStatement()))))
        .build();
  }

  static @Nullable RoutingPolicy computeAndSetPerPeerImportPolicy(
      BgpPeer peer, Configuration c, VirtualRouter vr, BgpVr bgpVr, String peerGroupName) {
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
                importPolicyRulesUsedByThisPeer.stream()
                    .map(rule -> toStatement(rule, peer.getName())),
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
  static boolean isPolicyRuleEnabled(PolicyRule rule) {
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
