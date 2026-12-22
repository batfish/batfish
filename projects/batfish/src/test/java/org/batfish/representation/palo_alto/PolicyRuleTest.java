package org.batfish.representation.palo_alto;

import com.google.common.testing.EqualsTester;
import org.junit.jupiter.api.Test;

/** Test of the matches and updates of {@link PolicyRule}. */
class PolicyRuleTest {

  @Test
  void testEquals() {
    new EqualsTester()
        .addEqualityGroup(
            new PolicyRuleMatchAsPathRegex("_65001_"), new PolicyRuleMatchAsPathRegex("_65001_"))
        .addEqualityGroup(new PolicyRuleMatchAsPathRegex("_65002_"))
        .addEqualityGroup(PolicyRuleUpdateAsPathRemove.instance())
        .testEquals();
  }
}
