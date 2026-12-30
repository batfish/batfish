package org.batfish.grammar.juniper;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.batfish.common.util.Resources.readResource;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.instanceOf;

import com.google.common.collect.ImmutableList;
import java.util.Collections;
import java.util.List;
import org.batfish.common.BatfishLogger;
import org.batfish.common.Warnings;
import org.batfish.config.Settings;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.grammar.VendorConfigurationFormatDetector;
import org.batfish.grammar.flattener.Flattener;
import org.batfish.grammar.flattener.FlattenerLineMap;
import org.batfish.main.Batfish;
import org.junit.jupiter.api.Test;

class JuniperFlattenerTest {
  private static final String TESTCONFIGS_PREFIX = "org/batfish/grammar/juniper/testconfigs/";

  /** Test that sequences of flat lines do not create a linear tree. */
  @Test
  void testFlatLinesDoNotNest() {
    String hostname = "flatten-flat-lines-no-nesting";

    int numCopies = 33;

    List<String> copies = Collections.nCopies(numCopies, "set routing-options autonomous-system 5");

    String text =
        String.join(
            "\n",
            ImmutableList.<String>builder()
                .add("system { host-name " + hostname + " }")
                .addAll(copies)
                .build());

    Flattener flattener =
        Batfish.flatten(
            text,
            new BatfishLogger(BatfishLogger.LEVELSTR_OUTPUT, false),
            new Settings(),
            new Warnings(),
            ConfigurationFormat.JUNIPER,
            VendorConfigurationFormatDetector.BATFISH_FLATTENED_JUNIPER_HEADER);
    assertThat(flattener, instanceOf(JuniperFlattener.class));
    // Should not throw
    String flatText = flattener.getFlattenedConfigurationText();

    // All the copies should still be there in sequence
    assertThat(flatText, containsString(String.join("\n", copies)));
  }

  @Test
  void testEscapedQuotedStrings() {
    Flattener flattener =
        Batfish.flatten(
            readResource(TESTCONFIGS_PREFIX + "junos-escaped-quoted-string", UTF_8),
            new BatfishLogger(BatfishLogger.LEVELSTR_OUTPUT, false),
            new Settings(),
            new Warnings(),
            ConfigurationFormat.JUNIPER,
            VendorConfigurationFormatDetector.BATFISH_FLATTENED_JUNIPER_HEADER);
    assertThat(flattener, instanceOf(JuniperFlattener.class));
    assertThat(
        flattener.getFlattenedConfigurationText(),
        allOf(
            containsString(
                "commands \"request pfe execute target fpc0 command \\\"set slot[0] register"
                    + " example 1\\\"\""),
            containsString(
                "commands \"request pfe execute target fpc0 command \\\"set shell"
                    + " \\\\\"register EXAMPLE=1\\\\\"\\\"\"")));
  }

  /** Test that configurations with `apply-flags omit` are flattened correctly. */
  @Test
  void testFlattenWithApplyFlagsOmit() {
    Flattener flattener =
        Batfish.flatten(
            readResource(TESTCONFIGS_PREFIX + "flatten-with-apply-flags-omit", UTF_8),
            new BatfishLogger(BatfishLogger.LEVELSTR_OUTPUT, false),
            new Settings(),
            new Warnings(),
            ConfigurationFormat.JUNIPER,
            VendorConfigurationFormatDetector.BATFISH_FLATTENED_JUNIPER_HEADER);
    assertThat(flattener, instanceOf(JuniperFlattener.class));
    String flatText = flattener.getFlattenedConfigurationText();
    assertThat(
        flatText,
        equalTo(
            String.join(
                    "\n",
                    new String[] {
                      "####BATFISH FLATTENED JUNIPER CONFIG####",
                      "set system login",
                      "set system root-authentication",
                      "set system host-name flatten-with-apply-flags-omit"
                    })
                + '\n'));
  }

  /** Test for https://github.com/batfish/batfish/issues/6149. */
  @Test
  void testGH6149Flatten() {
    String hostname = "gh-6149-flatten";
    Flattener flattener =
        Batfish.flatten(
            readResource(TESTCONFIGS_PREFIX + hostname, UTF_8),
            new BatfishLogger(BatfishLogger.LEVELSTR_OUTPUT, false),
            new Settings(),
            new Warnings(),
            ConfigurationFormat.JUNIPER,
            VendorConfigurationFormatDetector.BATFISH_FLATTENED_JUNIPER_HEADER);
    assertThat(flattener, instanceOf(JuniperFlattener.class));
    String flatText = flattener.getFlattenedConfigurationText();
    // Flattening the configs does not lose either of the filter lines in the input.
    assertThat(
        flatText,
        allOf(
            containsString(
                "set groups FOO interfaces <*> unit <*> family inet filter input-list filterA"),
            containsString(
                "set groups FOO interfaces <*> unit <*> family inet filter input-list filterB")));
  }

  @Test
  void testNestedConfigLineMap() {
    String hostname = "nested-config-with-flat-statements";
    Flattener flattener =
        Batfish.flatten(
            readResource(TESTCONFIGS_PREFIX + hostname, UTF_8),
            new BatfishLogger(BatfishLogger.LEVELSTR_OUTPUT, false),
            new Settings(),
            new Warnings(),
            ConfigurationFormat.JUNIPER,
            VendorConfigurationFormatDetector.BATFISH_FLATTENED_JUNIPER_HEADER);
    assertThat(flattener, instanceOf(JuniperFlattener.class));
    FlattenerLineMap lineMap = flattener.getOriginalLineMap();

    /*
     * Flattened config should be 3 lines: header, set-host-name, and set-security-policies.
     * This test checks the latter two.
     */

    {
      /* Confirm original line numbers are preserved for hierarchical words */
      String flatText = flattener.getFlattenedConfigurationText().split("\n", -1)[1];
      assertThat(lineMap.getOriginalLine(2, flatText.indexOf("system")), equalTo(2));
      assertThat(lineMap.getOriginalLine(2, flatText.indexOf("host-name")), equalTo(3));
      assertThat(
          lineMap.getOriginalLine(2, flatText.indexOf("nested-config-with-flat-statements")),
          equalTo(3));
    }
    /* Confirm original line number preserved for flat statements */
    {
      String statement =
          "set security policies from-zone A to-zone B policy P match source-address any";
      for (int index = 0; index < statement.length(); ++index) {
        assertThat(lineMap.getOriginalLine(3, index), equalTo(5));
      }
    }
  }

  @Test
  void testRoutingEnginePrompts() {
    Flattener flattener =
        Batfish.flatten(
            readResource(TESTCONFIGS_PREFIX + "flatten-routing-engine-prompts", UTF_8),
            new BatfishLogger(BatfishLogger.LEVELSTR_OUTPUT, false),
            new Settings(),
            new Warnings(),
            ConfigurationFormat.JUNIPER,
            VendorConfigurationFormatDetector.BATFISH_FLATTENED_JUNIPER_HEADER);
    assertThat(flattener, instanceOf(JuniperFlattener.class));
    assertThat(
        flattener.getFlattenedConfigurationText(),
        equalTo(
            """
            ####BATFISH FLATTENED JUNIPER CONFIG####
            set system host-name device
            """));
  }

  /** A protected parent hierarchy and all its children remain in the effective configuration. */
  @Test
  void testProtectedHierarchy() {
    Flattener flattener =
        Batfish.flatten(
            readResource(TESTCONFIGS_PREFIX + "flatten-protect", UTF_8),
            new BatfishLogger(BatfishLogger.LEVELSTR_OUTPUT, false),
            new Settings(),
            new Warnings(),
            ConfigurationFormat.JUNIPER,
            VendorConfigurationFormatDetector.BATFISH_FLATTENED_JUNIPER_HEADER);
    assertThat(flattener, instanceOf(JuniperFlattener.class));
    assertThat(
        flattener.getFlattenedConfigurationText(),
        equalTo(
            """
            ####BATFISH FLATTENED JUNIPER CONFIG####
            protect system
            set system host-name router
            set system license keys key "%CENSORED%"
            set system login user test-user uid 1000
            """));
  }

  /**
   * Test that delete and replace tags do not generate spurious set lines.
   *
   * <p>Top-level delete (delete: protocols bgp) should not generate a set line.
   *
   * <p>Nested delete inside braces (xe-0/0/0 { delete: unit 0; }) should still generate a set line
   * for the parent block (set interfaces xe-0/0/0), since the parent exists even though its content
   * was deleted.
   */
  @Test
  void testDeleteReplaceNoSpuriousSetLines() {
    String hostname = "flatten-delete-replace";
    Flattener flattener =
        Batfish.flatten(
            readResource(TESTCONFIGS_PREFIX + hostname, UTF_8),
            new BatfishLogger(BatfishLogger.LEVELSTR_OUTPUT, false),
            new Settings(),
            new Warnings(),
            ConfigurationFormat.JUNIPER,
            VendorConfigurationFormatDetector.BATFISH_FLATTENED_JUNIPER_HEADER);
    assertThat(flattener, instanceOf(JuniperFlattener.class));
    String flatText = flattener.getFlattenedConfigurationText();
    assertThat(
        flatText,
        equalTo(
            """
            ####BATFISH FLATTENED JUNIPER CONFIG####
            replace system host-name "some-device"
            set system host-name "some-device"
            delete protocols bgp
            delete interfaces xe-0/0/0 unit 0
            set interfaces xe-0/0/0
            """));
  }

  /** Junos ends a statement that has no {@code ;} at the end of its line. */
  @Test
  void testMissingSemicolon() {
    Flattener flattener =
        Batfish.flatten(
            readResource(TESTCONFIGS_PREFIX + "junos-missing-semicolon", UTF_8),
            new BatfishLogger(BatfishLogger.LEVELSTR_OUTPUT, false),
            new Settings(),
            new Warnings(),
            ConfigurationFormat.JUNIPER,
            VendorConfigurationFormatDetector.BATFISH_FLATTENED_JUNIPER_HEADER);
    assertThat(
        flattener.getFlattenedConfigurationText(),
        equalTo(
            """
            ####BATFISH FLATTENED JUNIPER CONFIG####
            set system host-name junos-missing-semicolon
            set interfaces ge-0/0/0 description "dc1 peer spine03"
            set interfaces ge-0/0/0 unit 0 family inet address 10.0.0.1/31
            set interfaces ge-0/0/1 description dc1-spine04
            set interfaces ge-0/0/1 unit 0 family inet address 10.0.0.3/31
            set interfaces ge-0/0/2 mtu 9000
            set interfaces ge-0/0/2 unit 0 family inet address 10.0.0.5/31
            """));
  }

  /**
   * A curly quote is a syntax error. Without a {@code ;} on its line, Junos also skips what
   * follows, through the end of the next block.
   */
  @Test
  void testCurlyQuote() {
    Flattener flattener =
        Batfish.flatten(
            readResource(TESTCONFIGS_PREFIX + "junos-curly-quote", UTF_8),
            new BatfishLogger(BatfishLogger.LEVELSTR_OUTPUT, false),
            new Settings(),
            new Warnings(),
            ConfigurationFormat.JUNIPER,
            VendorConfigurationFormatDetector.BATFISH_FLATTENED_JUNIPER_HEADER);
    assertThat(
        flattener.getFlattenedConfigurationText(),
        equalTo(
            """
            ####BATFISH FLATTENED JUNIPER CONFIG####
            set system host-name junos-curly-quote
            syntax-error interfaces ge-0/0/0 description “dc1 mgmt network ”
            set interfaces ge-0/0/0 unit 0 family inet address 10.0.0.1/31
            syntax-error interfaces ge-0/0/1 description “dc1 peer spine01”
            syntax-error interfaces ge-0/0/2 description “dc1 peer spine02"
            set interfaces ge-0/0/3 description "dc1 “quoted” name"
            set interfaces ge-0/0/3 unit 0 family inet address 10.0.0.7/31
            """));
  }

  /**
   * A non-ASCII character outside quotes is a syntax error. Junos keeps what precedes it in the
   * word.
   */
  @Test
  void testNonAscii() {
    Flattener flattener =
        Batfish.flatten(
            readResource(TESTCONFIGS_PREFIX + "junos-non-ascii", UTF_8),
            new BatfishLogger(BatfishLogger.LEVELSTR_OUTPUT, false),
            new Settings(),
            new Warnings(),
            ConfigurationFormat.JUNIPER,
            VendorConfigurationFormatDetector.BATFISH_FLATTENED_JUNIPER_HEADER);
    assertThat(
        flattener.getFlattenedConfigurationText(),
        equalTo(
            """
            ####BATFISH FLATTENED JUNIPER CONFIG####
            set system host-name junos-non-ascii
            set interfaces ge-0/0/0 description caf
            syntax-error interfaces ge-0/0/0 description café-uplink
            set interfaces ge-0/0/0 unit 0 family inet address 10.0.0.1/31
            syntax-error interfaces ge-0/0/1 description €uro
            set interfaces ge-0/0/1 unit 0 family inet address 10.0.0.3/31
            set interfaces ge-0/0/2 description dc1
            syntax-error interfaces ge-0/0/2 description dc1“spine
            set interfaces ge-0/0/3 description "café — 東京"
            set interfaces ge-0/0/3 unit 0 family inet address 10.0.0.7/31
            """));
  }
}
