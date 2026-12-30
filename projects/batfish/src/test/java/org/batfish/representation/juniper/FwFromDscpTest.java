package org.batfish.representation.juniper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableList;
import org.batfish.common.Warnings;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.HeaderSpace;
import org.batfish.datamodel.TraceElement;
import org.batfish.datamodel.acl.FalseExpr;
import org.batfish.datamodel.acl.MatchHeaderSpace;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FwFromDscpTest {
  private JuniperConfiguration _jc;
  private Warnings _w;
  private Configuration _c;

  private static final String BASE_ALIAS = "alias";
  private static final int BASE_VALUE = 3;

  @BeforeEach
  void setup() {
    _jc = new JuniperConfiguration();
    _jc.getMasterLogicalSystem().getDscpAliases().put(BASE_ALIAS, BASE_VALUE);
    _w = new Warnings(true, true, true);
    _c = new Configuration("test", ConfigurationFormat.FLAT_JUNIPER);
  }

  @Test
  void testToAclLineMatchExpr() {
    // configured custom alias
    assertEquals(
        new FwFromDscp(BASE_ALIAS).toAclLineMatchExpr(_jc, _c, _w),
        new MatchHeaderSpace(
            HeaderSpace.builder().setDscps(ImmutableList.of(BASE_VALUE)).build(),
            TraceElement.of("Matched DSCP alias")));

    // builtin alias
    assertEquals(
        new FwFromDscp("cs1").toAclLineMatchExpr(_jc, _c, _w),
        new MatchHeaderSpace(
            HeaderSpace.builder()
                .setDscps(ImmutableList.of(DscpUtil.defaultValue("cs1").get()))
                .build(),
            TraceElement.of("Matched DSCP cs1")));

    // constant value
    assertEquals(
        new FwFromDscp("3").toAclLineMatchExpr(_jc, _c, _w),
        new MatchHeaderSpace(
            HeaderSpace.builder().setDscps(ImmutableList.of(3)).build(),
            TraceElement.of("Matched DSCP 3")));

    assertTrue(_w.getRedFlagWarnings().isEmpty());
  }

  @Test
  void testToAclLineMatchExpr_undefinedAlias() {
    assertEquals(
        new FwFromDscp("other").toAclLineMatchExpr(_jc, _c, _w),
        new FalseExpr(TraceElement.of("Treated undefined DSCP alias 'other' as not matching")));
  }

  @Test
  void testToAclLineMatchExpr_badConstant() {
    assertEquals(
        new FwFromDscp("93").toAclLineMatchExpr(_jc, _c, _w),
        new FalseExpr(TraceElement.of("Treated illegal DSCP value '93' as not matching")));
  }

  @Test
  void testToAclLineMatchExpr_numericForms() {
    for (String spec : new String[] {"0x30", "0X30", "b110000", "b0110000", "00048"}) {
      assertEquals(
          new MatchHeaderSpace(
              HeaderSpace.builder().setDscps(ImmutableList.of(48)).build(),
              TraceElement.of(String.format("Matched DSCP %s", spec))),
          new FwFromDscp(spec).toAclLineMatchExpr(_jc, _c, _w));
    }
    assertEquals(
        new MatchHeaderSpace(
            HeaderSpace.builder().setDscps(ImmutableList.of(47, 48, 49)).build(),
            TraceElement.of("Matched DSCP 47-49")),
        new FwFromDscp("47-49").toAclLineMatchExpr(_jc, _c, _w));
  }

  @Test
  void testToAclLineMatchExpr_badNumericForms() {
    for (String spec : new String[] {"0x40", "b1000000", "60-64", "7-0"}) {
      assertEquals(
          new FalseExpr(
              TraceElement.of(
                  String.format("Treated illegal DSCP value '%s' as not matching", spec))),
          new FwFromDscp(spec).toAclLineMatchExpr(_jc, _c, _w));
    }
  }

  @Test
  void testToAclLineMatchExpr_except() {
    assertEquals(
        new MatchHeaderSpace(
            HeaderSpace.builder().setNotDscps(ImmutableList.of(0)).build(),
            TraceElement.of("Matched DSCP-except be")),
        new FwFromDscpExcept("be").toAclLineMatchExpr(_jc, _c, _w));
    assertEquals(
        new FalseExpr(TraceElement.of("Treated undefined DSCP alias 'other' as not matching")),
        new FwFromDscpExcept("other").toAclLineMatchExpr(_jc, _c, _w));
  }
}
