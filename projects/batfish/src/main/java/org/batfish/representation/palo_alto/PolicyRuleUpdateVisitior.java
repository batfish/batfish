package org.batfish.representation.palo_alto;

/** A visitor of {@link PolicyRuleUpdate}. */
public interface PolicyRuleUpdateVisitior<T> {
  T visitPolicyRuleUpdateAsPath(PolicyRuleUpdateAsPath policyRuleUpdateAsPath);

  T visitPolicyRuleUpdateLocalPreference(
      PolicyRuleUpdateLocalPreference policyRuleUpdateLocalPreference);

  T visitPolicyRuleUpdateMetric(PolicyRuleUpdateMetric policyRuleUpdateMetric);

  T visitPolicyRuleUpdateNextHop(PolicyRuleUpdateNextHop policyRuleUpdateNextHop);

  T visitPolicyRuleUpdateOrigin(PolicyRuleUpdateOrigin policyRuleUpdateOrigin);

  T visitPolicyRuleUpdateWeight(PolicyRuleUpdateWeight policyRuleUpdateWeight);
}
