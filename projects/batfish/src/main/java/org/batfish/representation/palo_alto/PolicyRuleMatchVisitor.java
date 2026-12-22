package org.batfish.representation.palo_alto;

/** A visitor of {@link PolicyRuleMatch}. */
public interface PolicyRuleMatchVisitor<T> {

  T visitPolicyRuleMatchAddressPrefixSet(
      PolicyRuleMatchAddressPrefixSet policyRuleMatchAddressPrefixSet);

  T visitPolicyRuleMatchAsPathRegex(PolicyRuleMatchAsPathRegex policyRuleMatchAsPathRegex);

  T visitPolicyRuleMatchCommunityRegex(PolicyRuleMatchCommunityRegex policyRuleMatchCommunityRegex);

  T visitPolicyRuleMatchExtendedCommunityRegex(
      PolicyRuleMatchExtendedCommunityRegex policyRuleMatchExtendedCommunityRegex);

  T visitPolicyRuleMatchFromPeerSet(PolicyRuleMatchFromPeerSet policyRuleMatchFromPeerSet);

  T visitPolicyRuleMatchMed(PolicyRuleMatchMed policyRuleMatchMed);

  T visitPolicyRuleMatchNextHop(PolicyRuleMatchNextHop policyRuleMatchNextHop);

  T visitPolicyRuleMatchRouteTable(PolicyRuleMatchRouteTable policyRuleMatchRouteTable);
}
