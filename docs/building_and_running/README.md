# Building and running Batfish and its tests

Batfish runs as a service that can be accessed via RESTful APIs.
A [Python client](https://github.com/batfish/pybatfish) comes bundled
with
the [suggested allinone Docker container](https://github.com/batfish/batfish#how-do-i-get-started)
or can be [set up separately](https://github.com/batfish/pybatfish#how-do-i-get-started).

## Prerequisites

- Java JDK 21 (minimum) or 25 (preferred)
- Python 3.10 or later (for Pybatfish)
- git
- [`bazelisk`](https://github.com/bazelbuild/bazelisk#installation)

We provide OS-specific advice below.

- `Ubuntu`: Read [Ubuntu notes](#ubuntu) first
- `macOS`: Read [macOS notes](#macos) first

### Operation-system specific prerequisite installation

### macOS

Do the following before doing anything

1. Install XCode command-line tools.

   - `xcode-select --install`

1. Install Homebrew. Follow [these steps](https://brew.sh/).

1. Open a fresh terminal to ensure the utilities are correctly picked up.

1. If you don't already have a suitable Java JDK installed, first install homebrew cask and then Java
   using the following commands. Batfish requires JDK 21 at a minimum; JDK 25 is preferred.

   - `brew tap homebrew/cask-versions`
   - `brew install --cask temurin@25`

1. If you don't already have it, install Bazelisk.
   - `brew install bazelisk`

### Ubuntu

Do the following before doing anything

1. Install a Java JDK and corresponding debug symbols. Batfish requires JDK 21 at a minimum;
   JDK 25 is preferred.

   - `sudo apt install openjdk-21-jdk openjdk-21-dbg`

1. If you don't already have it, install `wget`:

   - `sudo apt-get install wget`

1. If you don't already have it, install Bazelisk.

   - Open the [bazelisk release page](https://github.com/bazelbuild/bazelisk/releases)
   - Copy the link for the `bazelisk-linux-amd64` release asset for the latest version
   - Download and install bazelisk using the copied link (example url below is for `v1.12.2`, but
     you should use the latest version):

     `wget -O- https://github.com/bazelbuild/bazelisk/releases/download/v1.12.2/bazelisk-linux-amd64 | sudo tee /usr/local/bin/bazelisk > /dev/null`

   - Make bazelisk executable:

     `sudo chmod +x /usr/local/bin/bazelisk`

   - Symlink bazel to bazelisk:

     `sudo ln -s bazelisk /usr/local/bin/bazel`

### Note: multiple versions of Java

If you have multiple versions of Java installed on your machine, the default `java`/`javac` commands may still not be
using a supported JVM. In that case, you can force the version of Java in use by setting `JAVA_HOME`. @dhalperi has these aliases
in his `.zshrc` to control which Java is running in a given shell on macOS:

```sh
# Java options
# j21q switches to Java 21, quietly. Could make a loud version that runs `java -version` after.
function j21q() {
    export JAVA_HOME=`/usr/libexec/java_home -v 21`
}
function j25q() {
    export JAVA_HOME=`/usr/libexec/java_home -v 25`
}
# Default to Java 25.
j25q
```

## Installation steps

1. Check out the Batfish code
   - `git clone https://github.com/batfish/batfish.git`
   - `cd batfish`

## Running (simple)

1. To build any unbuilt changes and run the Batfish service:
   - `tools/bazel_run.sh`

## Running (advanced)

1. (Optional, done automatically in next step) Compile Batfish

   - ```
     bazel build //projects/allinone:allinone_main
     ```

1. Run the Batfish service

   - ```
     bazel run //projects/allinone:allinone_main -- -runclient false -coordinatorargs "-templatedirs $(git rev-parse --show-toplevel)/questions -containerslocation $(git rev-parse --show-toplevel)/containers"
     ```
     will start Batfish in service mode using the library of questions within the Batfish
     repository.

   Data stored by the service to analyze a network will be stored in a `containers` folder.

   If you wish to provide Java arguments, use the `--jvmopt` option once for each java argument in
   between `run` and `//projects/allinone:allinone_main`:

   To set the RAM:

   ```
   bazel run --jvmopt=-Xmx2g //projects/allinone:allinone_main -- -runclient false -coordinatorargs "-templatedirs $(git rev-parse --show-toplevel)/questions -containerslocation $(git rev-parse --show-toplevel)/containers"
   ```

   To turn on assertions and enable a debugger to attach:

   ```
   bazel run --jvmopt=-ea --jvmopt=-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=5009 //projects/allinone:allinone_main -- -runclient false -coordinatorargs "-templatedirs $(git rev-parse --show-toplevel)/questions -containerslocation $(git rev-parse --show-toplevel)/containers"
   ```

   For more info, see the Bazel documentation.

1. Explore using Pybatfish

   Once the service is running, you can
   use [Pybatfish](https://github.com/batfish/pybatfish) to analyze
   your network.

## Running tests

You can run all tests in this repository by running:

```
bazel test //...
```

The above is a specific instance of the general form for running all tests in all Bazel packages
in a subtree. The above uses the entire repository `//` as the root; to test only the `coordinator`:

```
bazel test //projects/coordinator/...
```

To run a specific test, just use its Bazel target:

```
bazel test //projects/coordinator/src/test/java:coordinator_tests
```

You can also combine multiple test target expressions:

```
bazel test //projects/coordinator/... //projects/question/...
```

`bazel test` also runs PMD on the Java libraries its target patterns name, and a PMD violation
fails the build. `bazel build` does not run PMD. To leave PMD out of a test run:

```
bazel test --norun_validations //...
```

If you want to test just a single function of a `junit_tests` target, do:

```
bazel test --test_filter=<fully-qualified-class-name>#test-function$ -- <test-target-containing-test-class>
```

For example, to run just the `getNonExistNetwork` test function of the `WorkMgrServiceTest` class,
do:

```
bazel test --test_filter=org.batfish.coordinator.WorkMgrServiceTest#getNonExistNetwork$ -- //projects/coordinator/src/test/java:coordinator_tests
```

## Dependency management and upgrades

We use Bazel's bzlmod with [`rules_jvm_external`](https://github.com/bazelbuild/rules_jvm_external) to manage our Java dependencies
from Maven. All external dependencies are declared in [`MODULE.bazel`](https://github.com/batfish/batfish/blob/master/MODULE.bazel).
Refer to the `rules_jvm_external` [bzlmod documentation](https://github.com/bazelbuild/rules_jvm_external/blob/master/docs/bzlmod.md)
to understand how it works, how Maven dependencies are versioned and captured in `maven_install.json`, and
other information.

Commonly, some Java library will have a CVE and we will want to upgrade our dependence on it. Here are the steps:

1. Edit [`MODULE.bazel`](https://github.com/batfish/batfish/blob/master/MODULE.bazel) to update the version of
   the artifact in the `maven.install()` block.
   - For Jackson dependencies, update the version in the `boms` list instead of individual artifact versions,
     as Jackson uses Maven BOM for centralized version management.
2. Run `REPIN=1 bazel run @maven//:pin` to re-generate `maven_install.json`.
3. Manually review the changes (e.g., with `git diff`) to ensure all needed upgrades are achieved.
4. Run all the tests (e.g., `bazel test //...`) to ensure that Batfish still builds and the tests still pass.
5. Submit a PR to this repository as usual.

## Building a deployable batfish or allinone docker image

- Use the batfish image if you just want the batfish service.
- Use the allinone image if you want the batfish service and a built-in jupyter notebook server.

### Building images locally

Docker images for Batfish are built in a separate repository: [batfish/docker](https://github.com/batfish/docker).

To build Docker images locally:

1. **Clone the docker repository**:
   ```bash
   git clone https://github.com/batfish/docker.git
   cd docker
   ```

2. **Build the batfish service image**:
   ```bash
   docker build -t batfish/batfish:latest -f batfish/Dockerfile .
   ```

3. **Build the allinone image** (includes Jupyter notebooks):
   ```bash
   docker build -t batfish/allinone:latest -f allinone/Dockerfile .
   ```

4. **Run the container**:
   ```bash
   # For allinone (with Jupyter)
   docker run -p 9997:9997 batfish/allinone:latest

   # For batfish service only
   docker run -p 9997:9997 batfish/batfish:latest
   ```

**Note**: The Docker build process pulls pre-built JAR files from Maven Central or builds them from the batfish/batfish repository. See the [docker repository](https://github.com/batfish/docker) for detailed build instructions.

### Building images via GitHub actions

The Batfish repository does not directly build Docker images via GitHub Actions. Instead:

1. **Image Building**: Docker images are built and published by the separate [batfish/docker](https://github.com/batfish/docker) repository
2. **Vulnerability Scanning**: This repository includes GitHub Actions workflows that scan published images for vulnerabilities:
   - `.github/workflows/vulnerability-scan.yml`
   - `.github/workflows/reusable-vulnerability-scan.yml`

3. **Image Availability**:
   - Images are published to Docker Hub as `batfish/batfish` and `batfish/allinone`
   - New images are typically published with each release
   - Use `docker pull batfish/allinone:latest` to get the latest version

**For development**: Use `tools/bazel_run.sh` to run Batfish locally without Docker.
