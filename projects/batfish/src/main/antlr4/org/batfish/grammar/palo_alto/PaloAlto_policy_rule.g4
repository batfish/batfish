parser grammar PaloAlto_policy_rule;

import PaloAlto_common;

options {
    tokenVocab = PaloAltoLexer;
}


bgp_med
:
// 0 - 4294967295
  uint32
;

as_path_prepend_count
:
  // 1 - 255
  uint8
;

bgp_weight
:
  // 0 - 65535
  uint16
;

bgp_policy_rule
:
    RULES name = variable
    (
        pr_action
        | pr_enable
        | pr_match
        | pr_used_by
    )?
;

pr_action
:
    ACTION
    (
        pra_allow
        | pra_deny
    )
;

pr_enable
:
    ENABLE yn = yes_or_no
;

pr_match
:
    MATCH
    (
        prm_address_prefix
        | prm_as_path
        | prm_community
        | prm_extended_community
        | prm_from_peer
        | prm_med
        | prm_nexthop
        | prm_route_table
    )
;

pr_used_by
:
    USED_BY name = variable
;

pra_allow
:
    ALLOW
    (
        praa_dampening_null
        | praa_update
    )?
;

pra_deny
:
    DENY
;

praa_dampening_null
:
    DAMPENING name = variable
;

praa_update
:
    UPDATE
    (
        praau_as_path
        | praau_as_path_limit_null
        | praau_community
        | praau_extended_community
        | praau_local_preference
        | praau_med
        | praau_nexthop
        | praau_origin
        | praau_weight
    )?
;

praau_as_path
:
    AS_PATH
    (
        praauap_none
        | praauap_prepend
        | praauap_remove
        | praauap_remove_and_prepend
    )
;

praau_as_path_limit_null
:
    // 1-255
    AS_PATH_LIMIT uint8
;

praau_community
:
    COMMUNITY
    (
        praauc_append
        | praauc_none
        | praauc_overwrite
        | praauc_remove_all
        | praauc_remove_regex
    )
;

praau_extended_community
:
    EXTENDED_COMMUNITY
    (
        praauec_append
        | praauec_none
        | praauec_overwrite
        | praauec_remove_all
        | praauec_remove_regex
    )
;

praau_local_preference
:
    LOCAL_PREFERENCE val = uint32
;

praau_med
:
    MED val = bgp_med
;

praau_nexthop
:
    NEXTHOP ip_address
;

praau_origin
:
    ORIGIN (EGP | IGP | INCOMPLETE)
;

praau_weight
:
    WEIGHT val = bgp_weight
;

praauap_none
:
    NONE
;

praauap_prepend
:
    PREPEND count = as_path_prepend_count
;

praauap_remove
:
    REMOVE
;

praauap_remove_and_prepend
:
    REMOVE_AND_PREPEND count = as_path_prepend_count
;

praauc_append
:
    APPEND communities = variable_list
;

praauc_none
:
    NONE
;

praauc_overwrite
:
    OVERWRITE communities = variable_list
;

praauc_remove_all
:
    REMOVE_ALL
;

praauc_remove_regex
:
    REMOVE_REGEX regex = value
;

praauec_append
:
    APPEND communities = variable_list
;

praauec_none
:
    NONE
;

praauec_overwrite
:
    OVERWRITE communities = variable_list
;

praauec_remove_all
:
    REMOVE_ALL
;

praauec_remove_regex
:
    REMOVE_REGEX regex = value
;

prm_address_prefix
:
    ADDRESS_PREFIX ip_prefix EXACT yn = yes_or_no
;

prm_as_path
:
    AS_PATH prmap_regex
;

prm_community
:
    COMMUNITY prmc_regex
;

prm_extended_community
:
    EXTENDED_COMMUNITY prmec_regex
;

prm_from_peer
:
    FROM_PEER variable_list
;

prm_med
:
    MED val = bgp_med
;

prm_nexthop
:
    NEXTHOP ip_prefix_list
;

prm_route_table
:
    ROUTE_TABLE
    (
        BOTH
        | MULTICAST
        | UNICAST
    )
;

prmap_regex
:
    REGEX regex = value
;

prmc_regex
:
    REGEX regex = value
;

prmec_regex
:
    REGEX regex = value
;
