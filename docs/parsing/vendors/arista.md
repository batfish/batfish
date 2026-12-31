# Arista-Specific Parsing and Extraction

The Arista grammar is in
[`vendor/arista/grammar/`](../../../projects/batfish/src/main/antlr4/org/batfish/vendor/arista/grammar/).
It was forked from the Cisco grammar: read [Grammars Forked from the Cisco Grammar](legacy.md) before
changing it.

## EOS versions

EOS changed its configuration syntax in 4.23. For example, `ip community-list NAME expanded permit
REGEX` before 4.23 is `ip community-list regexp NAME permit REGEX` from 4.23.

- Record the EOS version in each test config, e.g. with `! boot system flash:/EOS-4.22.3M.swi`.
- Do not mix syntax from before and after the change in one test config.
- Where practical, comment grammar rules with the side of the change they belong to.
