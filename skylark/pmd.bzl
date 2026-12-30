"""PMD static analysis of Java libraries.

pmd_aspect analyzes the sources of each java_library it is applied to, in a
validation action. A violation fails that action and with it the build. .bazelrc
applies the aspect to the targets of every build and runs validation actions
under `bazel test`.
"""

load("@rules_java//java/common:java_info.bzl", "JavaInfo")

# A java_library with this tag is not analyzed.
NO_PMD_TAG = "no-pmd"

def _short_path(file):
    return file.short_path

def pmd_request(args, ruleset, java_info, runfiles = False):
    """Adds to args what PMD needs to analyze a library, except where to report.

    Args:
      args: the Args to add to.
      ruleset: the File holding the PMD ruleset.
      java_info: the JavaInfo of the library, which must have one source jar.
      runfiles: if True, name files by their runfiles paths, for use in a test,
        instead of by their exec paths, for use in an action.

    Returns:
      A depset of the files the arguments name.
    """
    src_jar = java_info.source_jars[0]

    # Header jars are enough for PMD to resolve types, and they change only when
    # an API does, so PMD analyzes a library again only when its sources or the
    # APIs it depends on change.
    classpath = java_info.transitive_compile_time_jars
    args.add("--ruleset", ruleset.short_path if runfiles else ruleset)
    args.add("--sources", src_jar.short_path if runfiles else src_jar)
    args.add_joined(
        "--aux-classpath",
        classpath,
        join_with = ":",
        map_each = _short_path if runfiles else None,
        omit_if_empty = False,
    )
    return depset(direct = [ruleset, src_jar], transitive = [classpath])

def _pmd_aspect_impl(target, ctx):
    if ctx.rule.kind != "java_library" or target.label.repo_name:
        return []
    if NO_PMD_TAG in ctx.rule.attr.tags:
        return []

    # A library of generated sources only, such as an ANTLR parser, has nothing
    # of ours to analyze.
    if not [src for src in ctx.rule.files.srcs if src.is_source]:
        return []
    java_info = target[JavaInfo]
    if len(java_info.source_jars) != 1:
        fail("Expected one source jar for %s, got %s" % (target.label, java_info.source_jars))

    report = ctx.actions.declare_file(target.label.name + ".pmd")
    args = ctx.actions.args()
    inputs = pmd_request(args, ctx.file._ruleset, java_info)
    args.add("--report", report)
    args.use_param_file("@%s", use_always = True)
    args.set_param_file_format("multiline")

    # A persistent worker runs the analysis, because starting a JVM and loading
    # PMD costs more than analyzing a typical library.
    ctx.actions.run(
        executable = ctx.executable._pmd,
        arguments = [args],
        inputs = inputs,
        outputs = [report],
        mnemonic = "Pmd",
        progress_message = "Running PMD on %{label}",
        # PMD analyzes sources as the newest Java it knows and otherwise warns
        # on every run that the aux classpath has no JDK of that version.
        env = {"PMD_JAVA_DISABLE_AUX_CLASSPATH_WARNINGS": "true"},
        execution_requirements = {
            "requires-worker-protocol": "json",
            "supports-multiplex-workers": "1",
            "supports-workers": "1",
        },
    )
    return [OutputGroupInfo(_validation = depset([report]))]

pmd_aspect = aspect(
    implementation = _pmd_aspect_impl,
    attrs = {
        "_pmd": attr.label(
            executable = True,
            cfg = "exec",
            default = Label("//skylark/pmd"),
        ),
        "_ruleset": attr.label(
            allow_single_file = True,
            default = Label("//skylark/pmd:pmd-ruleset.xml"),
        ),
    },
    doc = "Runs PMD on a java_library that has sources of its own and is not tagged no-pmd.",
)
