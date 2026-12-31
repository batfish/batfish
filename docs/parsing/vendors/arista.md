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

## Route-map `match as`

`match as <asn>` compares against the BGP neighbor a route was learned from, not the AS path. On
cEOS 4.36.0.1F (batfish/lab-validation `eos_route_map_match_as`), it matches:

| Where the route-map is used | `<asn>` is compared to |
| --- | --- |
| Neighbor, inbound | the remote AS of the session |
| Neighbor, outbound, eBGP-learned route | the AS of the neighbor it was learned from |
| Neighbor, outbound, iBGP-learned route | the `router bgp` AS, or the VRF's `local-as` |
| Neighbor, outbound, local or aggregate route | the local AS of the session |
| `network` or `redistribute` | nothing; it never matches |

Conversion knows the session's ASes, so a route-map with `match as` is converted once per distinct
neighbor use, under a generated name such as `~RM~MATCH_AS_IN:65001~` (remote AS) or
`~RM~MATCH_AS_OUT:65000~` (local AS). See `MatchAsSession`. The routing policy with the route-map's
own name is the `network` and `redistribute` version. To test a neighbor's route-map with
`testRoutePolicies`, use the generated name
([#10886](https://github.com/batfish/batfish/issues/10886)).

Known differences from EOS:

- BGP routes do not record the AS of the neighbor they were learned from, so export compares the
  first AS of the path. The two differ after an inbound `set as-path`
  ([#10640](https://github.com/batfish/batfish/issues/10640)).
- On export in a confederation, EOS matches a route learned from a confederation peer by that peer's
  member AS, and a local route sent outside the confederation by the confederation identifier.
  Batfish does neither
  ([#10885](https://github.com/batfish/batfish/issues/10885)).
