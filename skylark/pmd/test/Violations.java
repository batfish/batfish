package skylark.pmd.test;

/** Breaks two rules of the PMD ruleset, for {@code pmd_reports_violations_test}. */
public class Violations extends Base {
  // MissingOverride. PMD can only tell if it resolves Base, which is on the aux classpath.
  public String name() {
    return "violations";
  }

  public int sign(int x) {
    // ControlStatementBraces.
    if (x > 0) return 1;
    return 0;
  }
}
