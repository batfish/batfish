# Grammars Forked from the Cisco Grammar

The [Arista](arista.md), [Cisco ASA](cisco_asa.md), and [Cisco IOS-XR](ios_xr.md) grammars were
forked from the Cisco grammar and still hold rules inherited from it. Cisco NX-OS is not one of
them: its grammar was rewritten.

## Where new rules go

Put new rules in `<Vendor>_<topic>.g4` (`Arista_bgp.g4`, `Asa_aaa.g4`, `CiscoXr_bgp.g4`), creating
the file and importing it in the main parser if needed. Do not add new rules to the Arista
`Legacy_<topic>.g4` or ASA `AsaLegacy_<topic>.g4` files. IOS-XR has no separate legacy files.

## Improving inherited rules

Refactor inherited rules locally, as you work on them:

- Many rules start with `NO?`. Migrate them to [LL(1)](../parser_rule_conventions.md#ll1-grammar-design)
  rules, with separate rules for the positive and negated forms.
- Split [catch-all `_null` rules](../README.md#no-catch-all-_null-rules) into one rule per keyword.
- Delete syntax variants that do not apply to the vendor.

With sufficient lab coverage, it is fine to delete a grammar and replace it entirely. Base the
replacement on what the device accepts, e.g. its `?` completion. Check the device this way at least
before removing a `_null` rule.

## The Cisco grammar itself

The `cisco` grammar once parsed many vendors' formats, but can now be
[assumed to be Cisco IOS](cisco_ios.md). Code in that vendor does not need to check that the format
is IOS.
