"""Test rule checking that PMD fails on a library that breaks its ruleset."""

load("@rules_java//java/common:java_info.bzl", "JavaInfo")
load("//skylark:pmd.bzl", "pmd_request")

def _pmd_violations_test_impl(ctx):
    # The same request pmd_aspect makes, addressed by runfiles paths.
    args = ctx.actions.args()
    inputs = pmd_request(args, ctx.file._ruleset, ctx.attr.lib[JavaInfo], runfiles = True)
    args.set_param_file_format("multiline")
    request = ctx.actions.declare_file(ctx.attr.name + ".request")
    ctx.actions.write(request, args)

    script = """#!/usr/bin/env bash
output="$({pmd} @{request} --report "${{TEST_TMPDIR}}/report" 2>&1)"
status=$?
if [[ ${{status}} -ne 1 ]]; then
  echo "Expected PMD to exit with status 1, got ${{status}}. Its output:"
  echo "${{output}}"
  exit 1
fi
for rule in {rules}; do
  if ! grep -q "${{rule}}" <<< "${{output}}"; then
    echo "Expected PMD to report ${{rule}}. Its output:"
    echo "${{output}}"
    exit 1
  fi
done
""".format(
        pmd = ctx.executable._pmd.short_path,
        request = request.short_path,
        rules = " ".join(ctx.attr.rules),
    )
    test = ctx.actions.declare_file(ctx.attr.name)
    ctx.actions.write(test, script, is_executable = True)
    runfiles = ctx.runfiles(files = [request], transitive_files = inputs)
    runfiles = runfiles.merge(ctx.attr._pmd[DefaultInfo].default_runfiles)
    return [DefaultInfo(executable = test, runfiles = runfiles)]

pmd_violations_test = rule(
    implementation = _pmd_violations_test_impl,
    attrs = {
        "lib": attr.label(
            mandatory = True,
            providers = [JavaInfo],
            doc = "A java_library that breaks the PMD ruleset.",
        ),
        "rules": attr.string_list(
            mandatory = True,
            doc = "The names of the rules PMD must report.",
        ),
        "_pmd": attr.label(
            executable = True,
            cfg = "target",
            default = Label("//skylark/pmd"),
        ),
        "_ruleset": attr.label(
            allow_single_file = True,
            default = Label("//skylark/pmd:pmd-ruleset.xml"),
        ),
    },
    test = True,
    doc = "Runs PMD on lib as pmd_aspect would and checks that it fails and reports each of rules.",
)
