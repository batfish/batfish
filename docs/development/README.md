# Batfish Development

This section provides information about the Batfish development environment, technology stack, and contribution guidelines.

## Technology Stack

### Core Technologies

- **Java**: Primary implementation language
- **ANTLR**: Parser generator used for network configuration parsing
- **Python**: Used for the Pybatfish client library
- **Bazel**: Build system
- **Docker**: Container platform for deployment

### Key Libraries and Dependencies

- **BDD (Binary Decision Diagrams)**: Used for symbolic analysis
- **Jackson**: JSON processing
- **Jersey**: RESTful web services
- **JUnit**: Testing framework
- **Guava**: Google core libraries for Java

## Development Environment

### Prerequisites

- Java JDK 21 (minimum) or 25 (preferred)
- [Bazelisk](https://github.com/bazelbuild/bazelisk#installation)
- Python 3.10 or later (for Pybatfish)
- Docker (for containerized deployment)

### IDE Setup

Batfish developers primarily use IntelliJ IDEA. Detailed setup instructions are available in the [IntelliJ setup guide](intellij_setup/README.md).

### Build System

Batfish uses Bazel as its build system. Key commands:

- `bazel build //...`: Build all targets
- `bazel test //...`: Run all tests
- `./tools/bazel_run.sh`: Run a local Batfish server, which listens on loopback only
- `bazel run //tools:flatten -- <args>`: Run any other binary. `bazel build` does not create the
  runfiles tree a binary needs to start from `bazel-bin`; see
  [Troubleshooting](../troubleshooting.md#error-cannot-locate-runfiles-directory)

**IMPORTANT**: Batfish uses Bazel, NOT Maven. All build and test operations must use Bazel commands.

## Getting Started

- [Building and Running](../building_and_running/README.md): Instructions for building and running Batfish
- [Contributing](../contributing/README.md): Guidelines for contributing to Batfish
- [PR Preparation Guide](pr_preparation.md): Step-by-step guide for preparing pull requests

## Development Documentation

- [Coding Standards](coding_standards.md): Style guidelines and best practices
- [Testing Guide](testing_guide.md): Comprehensive testing information
- [BDD Best Practices](bdd_best_practices.md): Working with Binary Decision Diagrams
- [Git Workflow](git_workflow.md): Version control workflow and practices

## Development Workflow

1. **Issue Tracking**: GitHub Issues
2. **Version Control**: Git with GitHub
3. **Code Review**: Pull requests with required reviews
4. **Continuous Integration**: GitHub Actions

## Project Principles

1. **Correctness**: Batfish prioritizes accurate analysis over speed
2. **Usability**: The tool should be accessible to network engineers without requiring programming expertise
3. **Extensibility**: The architecture should allow for easy addition of new device types and analysis capabilities
4. **Community-Driven**: Development priorities are guided by real-world network engineering needs
