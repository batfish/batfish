# Batfish Testing Guide

This document provides guidelines and best practices for testing Batfish code.

## Testing Philosophy

Batfish follows a comprehensive testing approach that includes:

1. **Unit Tests**: Testing individual components in isolation
2. **Reference Tests**: Testing parsing and conversion against known-good outputs

Our testing philosophy emphasizes:

- Test-driven development when appropriate
- Comprehensive test coverage
- Testing both normal cases and edge cases
- Maintaining test readability and maintainability
- Using the right type of test for each situation

## Preferred Testing Workflow

When implementing new features or fixing bugs, follow this testing workflow:

1. **ALWAYS run the specific test first** that directly verifies your changes:

   ```bash
   # Run a specific test method within a test target
   bazel test --test_filter=org.batfish.grammar.flatjuniper.JunosMplsAdminGroupTest#testAdminGroupDefinitions //projects/batfish/src/test/java/org/batfish/grammar/flatjuniper:tests

   # Run a specific test class within a test target
   bazel test --test_filter=org.batfish.grammar.flatjuniper.JunosMplsAdminGroupTest //projects/batfish/src/test/java/org/batfish/grammar/flatjuniper:tests
   ```

2. **Only after the specific test passes**, run related tests or the full test suite:

   ```bash
   # Run all tests in a package/directory
   bazel test //projects/batfish/src/test/java/org/batfish/grammar/flatjuniper/...

   # Run a specific test target (common pattern: :tests)
   bazel test //projects/batfish:tests

   # Run all tests
   bazel test //...
   ```

This approach is more efficient and helps you focus on fixing the specific issue at hand before verifying broader compatibility.

## Unit Testing

### When to Write Unit Tests

- For all non-trivial methods and classes
- When fixing bugs (to prevent regression)
- When implementing new features
- When refactoring existing code

### Unit Test Best Practices

1. **Test One Thing**: Each test should focus on testing one specific behavior
2. **Use Descriptive Names**: Test method names should clearly describe what is being tested
3. **Follow AAA Pattern**: Arrange (setup), Act (execute), Assert (verify)
4. **Keep Tests Independent**: Tests should not depend on each other
5. **Fake Dependencies**: Prefer real tests (Batfish) over fakes (TestBatfish) over mocks (Mockito), to isolate the code under test
6. **Test Edge Cases**: Include tests for boundary conditions and error cases
7. **Keep Tests Fast**: Unit tests should execute quickly
8. **Make Tests Deterministic**: Tests should produce the same result every time they run

### Example Unit Test

From `PrefixTest.java`:

```java
@Test
public void testContainsIp() {
  Prefix p = Prefix.parse("192.0.2.0/24");
  assertTrue(p.containsIp(Ip.parse("192.0.2.1")));
  assertFalse(p.containsIp(Ip.parse("127.0.0.1")));
}
```

### Writing Effective Unit Tests

1. **Use Meaningful Test Names**: Name tests after the functionality being tested (e.g., `testContainsIp` instead of generic names like `testMethod1`).
2. **Write Direct, Readable Assertions**: Avoid unnecessary temporary variables when direct assertions are clearer.
3. **Clear Test Structure**: Follow the AAA pattern (Arrange-Act-Assert) with clear separation between sections.
4. **Self-Explanatory Tests**: A test should clearly communicate what it's testing without requiring additional documentation.

## Reference Testing

### How Reference Tests Work

Reference tests compare the output of a function (like parsing or conversion) against a known-good reference output. When the expected behavior changes, the reference files are updated.

1. **Input Files**: Configuration files or other inputs
2. **Reference Files**: Expected outputs stored in version control
3. **Test Logic**: Code that processes inputs and compares to reference outputs
4. **Update Mechanism**: Way to update reference files when behavior changes

### Reference Test Structure

Reference tests are located in the `//tests` directory, with subdirectories for different types of tests:

- `parsing-tests`: Tests for parsing various network configurations
- `parsing-errors-tests`: Tests for handling parsing errors
- `aws`: Tests for AWS-specific functionality
- `basic`: Basic functionality tests
- `questions`: Tests for Batfish questions

Each test directory typically contains:

- A `commands` file: Contains the test commands to execute
- `.ref` files: Reference output files that tests are compared against
- A `networks` directory: Contains input network configurations
- A `BUILD.bazel` file: Defines the tests using the `ref_tests` rule

`ref_tests(vendor_parsers = [...])` runs the commands on Batfish with only the listed vendor
grammar libraries, so the test reruns only after a change to one of those vendors. List the
library of every format in the test's networks: a missing one fails the test with `No parser for
file format X is on the classpath` in its output. Without `vendor_parsers` the test runs the
`allinone_main` binary and reruns after a change to any vendor.

### Running Reference Tests

To run a specific reference test:

```bash
bazel test //tests/parsing-tests:ref_tests
```

To run all reference tests (only after specific tests pass):

```bash
bazel test //tests/...
```

### Updating Reference Tests

When you make changes that intentionally modify the expected output of tests, you need to update the reference files. Batfish provides a script to automate this process:

```bash
./tools/update_refs.sh
```

This script:

1. Runs all tests in the `//tests` directory
2. If tests fail, patches the reference files using the test logs
3. Runs the tests again to verify they now pass
4. Warns if tests are non-deterministic

Always carefully review the changes to reference files after running this script to ensure they match your expectations.

### Reference Test Best Practices

1. **Version Control**: Store reference files in version control
2. **Clear Documentation**: Document what each reference test is testing
3. **Meaningful Diffs**: Structure reference files to produce meaningful diffs
4. **Selective Updates**: Update reference files only when behavior intentionally changes
5. **Review Changes**: Carefully review changes to reference files

## Test Coverage

### Coverage Goals

- Aim for high test coverage of business logic
- Focus on testing complex and critical code paths
- Don't obsess over 100% coverage
- Consider both line coverage and branch coverage
- Ensure all error handling paths are tested

### Measuring Coverage

- Batfish uses Bazel's built-in code coverage functionality
- Coverage results are tracked using codecov.io
- IntelliJ code coverage support works normally with the Bazel plugin
- Review coverage reports regularly
- Address coverage gaps in critical components
- Don't write tests just to increase coverage numbers

### Running Coverage Analysis

To run code coverage analysis:

```bash
bazel coverage //...
```

Note that some packages are excluded from coverage instrumentation to prevent crashes, as configured in the `.bazelrc` file.

## Testing Tools

### Bazel test targets

Declare JUnit tests with the `junit_tests` macro from `//skylark:junit.bzl`, not with a bare
`java_test`. The macro runs the tests on the JUnit Platform and sets the JVM flags below.

Test JVMs run with `-XX:TieredStopAtLevel=1 -XX:+UseSerialGC`. A test JVM lasts seconds and runs
mostly cold code, so C2 compilation and a multi-threaded garbage collector cost more CPU than they
save. A target that spends most of its time in long-running computation can restore C2 with
`jvm_flags = ["-XX:TieredStopAtLevel=4"]`, which follows the macro's flags on the command line;
`--jvmopt` precedes them and has no effect. Measure the target both ways with
`bazel test --cache_test_results=no` before keeping an override.

#### Vendor parsers in test targets

A test target depends on `//projects/batfish:batfish_core` and `//projects/batfish:batfish_testlib`,
which contain no vendor parser, plus the grammar library of each vendor whose configurations it
parses. A change to one vendor then reruns only the targets that list it. List a grammar library
in `deps` if the test uses its classes, and in `runtime_deps` otherwise:

```python
junit_tests(
    name = "tests",
    srcs = glob(["*Test.java"]),
    runtime_deps = ["//projects/batfish/src/main/java/org/batfish/grammar/cisco"],
    deps = [
        "//projects/batfish:batfish_core",
        "//projects/batfish:batfish_testlib",
        ...
    ],
)
```

A test that parses a format whose grammar library it does not list fails with `No parser for file
format X is on the classpath`. `//projects/batfish` has every vendor parser. Do not depend on it
from a test: the target would rerun after a change to any vendor.

To see which test targets rerun after a change to a library, ask Bazel which tests depend on it:

```bash
bazel query "kind('_test rule', rdeps(//..., //projects/batfish/src/main/java/org/batfish/representation/fortios))"
```

For a vendor's grammar or representation library, the answer is the tests of that vendor, the tests
that list its parser, and the few that use `//projects/batfish`. If nearly every target is listed, a
library that every test uses has gained a dependency on the vendor, and
`bazel query "somepath(//projects/batfish:batfish_core, <library>)"` prints the path.

#### Parallel test targets

`junit_tests(parallelism = N)` runs the target's test classes concurrently on N threads in one JVM,
with a parallel garbage collector in place of the serial one. The methods of a class still run one
at a time. In such a target:

- Classes must not share mutable state with each other: no static field that another class writes,
  no fixed file name or port.
- A class that changes global state, such as a system property, can run alone with `@Isolated`.

A class with most of a target's tests can also run its own methods concurrently, with
`@Execution(ExecutionMode.CONCURRENT)`. The large vendor grammar classes do, which cut
`flatjuniper:tests` from 20s to 5s. JUnit creates a new instance of the class for each test method,
so instance fields, including ones a `@BeforeEach` method sets and `@TempDir` fields, are not
shared. Static fields are: do not add the annotation to a class whose methods share a fixture built
in `@BeforeAll`, or to one that uses `@TestInstance(PER_CLASS)`.

Before adding `parallelism` to a target or the annotation to a class, and after adding a test to a
class that has the annotation, run the target repeatedly:

```bash
bazel test --runs_per_test=20 --cache_test_results=no //path/to:tests
```

### PMD

PMD checks every `java_library` that has sources of its own. `bazel test` runs the check on the
libraries its target patterns name, so `bazel test //...` checks all of them. A violation is a build
error that gives the file, line, and rule:

```
ERROR: projects/.../sros/grammar/BUILD.bazel:17:13: Running PMD on //projects/.../sros/grammar:grammar failed: ...
.../SrosCombinedParser.java:33:	ControlStatementBraces:	This statement should have braces
```

`bazel build` skips the check. To run it on one library without running tests:

```bash
bazel build --run_validations //projects/batfish/src/main/java/org/batfish/representation/juniper
```

`bazel test //path/to:tests` names only the test, so it does not check the test's sources;
`bazel test //path/to/...` does. To leave PMD out of a test run, pass `--norun_validations`.

The check is `pmd_aspect` in `//skylark:pmd.bzl`, which `.bazelrc` applies to every build. Its result
is cached like a compilation: PMD analyzes a library again only when its sources or the APIs it
depends on change. PMD does not check a library tagged `no-pmd`, or one whose sources are all
generated, such as an ANTLR parser.

### JUnit with Hamcrest matchers

- Use JUnit Jupiter for new tests
- Use Hamcrest matchers for more readable assertions
- Create custom matchers for domain-specific assertions

#### Prefer assertThat() over assertTrue()/assertNull()

Batfish developers consistently use Hamcrest matchers (`assertThat`) instead of JUnit's basic assertions (`assertTrue`, `assertNull`, `assertEquals`). This is more than a style preference—Hamcrest matchers provide significantly better error messages when tests fail.

**Why prefer matchers:**

```java
// BAD: assertTrue gives unhelpful error messages
assertTrue(someList().size() == 5);
// Failure: java.lang.AssertionError

// GOOD: Hamcrest matcher explains what went wrong
assertThat(someList(), hasSize(5));
// Failure: java.lang.AssertionError:
// Expected: a collection with size <5>
//      but: collection size was <3>
```

**Common patterns in Batfish tests:**

```java
// Instead of assertNull(myObject.getFoo())
assertThat(myObject.getFoo(), nullValue());

// Instead of assertTrue(myList.size() == 3)
assertThat(myList, hasSize(3));

// Instead of assertTrue(myValue == expectedValue)
assertThat(myValue, equalTo(expectedValue));

// Instead of assertTrue(myList.contains(item))
assertThat(myList, hasItem(item));

// Instead of assertTrue(mySet.containsAll(otherSet))
assertThat(mySet, hasItems(expectedItems.toArray(new String[0])));
```

**Better debugging with matchers:**

When a test fails, Hamcrest matchers show both the expected value and the actual value in a clear format:

```java
// Test code
assertThat(config.getInterfaces().keySet(), contains("eth0", "eth1", "eth2"));

// Failure output shows exactly what was expected vs. actual:
// Expected: iterable containing ["eth0", "eth1", "eth2"]
//      but: item 0 was "ge-0/0/0"
```

This makes debugging much faster compared to generic assertion failures.

#### Testing ACLs and Filters

Use idiomatic matchers for concise, readable ACL tests:

```java
// Test filter name
assertThat(c, hasInterface("eth0", hasIncomingFilter(hasName("my-acl"))));

// Test filter behavior with Flow evaluation
Flow testFlow = Flow.builder()...build();
assertThat(c, hasInterface("eth0", hasIncomingFilter(accepts(testFlow, "eth0", c))));
assertThat(c, hasInterface("eth0", hasIncomingFilter(rejects(testFlow, "eth0", c))));
```

Key matcher classes (see source for full list):
- `InterfaceMatchers` - interface properties including `hasIncomingFilter`
- `IpAccessListMatchers` - ACL properties like `hasName`, `accepts`, `rejects`
- `DataModelMatchers` - general data model matchers

## Continuous Integration

Batfish uses GitHub Actions for continuous integration. All tests are run on:

- Pull requests
- Merges to main branch
- Scheduled runs

### CI Best Practices

1. **Fix Failing Tests Promptly**: Address failing tests as soon as they're detected
2. **Don't Disable Tests**: Fix flaky tests rather than disabling them
3. **Keep the Build Fast**: Optimize tests to keep CI times reasonable
4. **Test on Multiple Platforms**: Test on all supported platforms
5. **Include Performance Tests**: Run performance tests to catch regressions
6. **Review Test Results**: Regularly review test results and coverage reports
7. **Don't Merge with Failing Tests**: Don't merge code that fails tests
