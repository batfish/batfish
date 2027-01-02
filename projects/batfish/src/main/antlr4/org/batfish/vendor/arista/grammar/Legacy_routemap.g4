parser grammar Legacy_routemap;

import Legacy_common;

options {
   tokenVocab = AristaLexer;
}

as_expr
:
   asn = bgp_asn
   | AUTO
;

continue_rm_stanza
:
   CONTINUE dec? NEWLINE
;

match_as_number_rm_stanza
:
   AS_NUMBER num = dec NEWLINE
;

match_as_path_access_list_rm_stanza
:
   AS_PATH
   (
      name_list += variable
   )+ NEWLINE
;

match_as_rm_stanza
:
   AS asn = bgp_asn NEWLINE
;

match_community_list_rm_stanza
:
   COMMUNITY
   (
      name_list += variable
   )+ NEWLINE
;

match_extcommunity_rm_stanza
:
   EXTCOMMUNITY
   (
      name_list += variable
   )+ NEWLINE
;

match_interface_rm_stanza
:
   INTERFACE interface_name+ NEWLINE
;

match_ip_access_list_rm_stanza
:
   IP ADDRESS
   (
      name_list += variable_access_list
   )+ NEWLINE
;

match_ipv6_access_list_rm_stanza
:
   IPV6 ADDRESS
   (
      name_list += variable_access_list
   )+ NEWLINE
;

match_ip_multicast_rm_stanza
:
   IP MULTICAST null_rest_of_line
;

match_ip_next_hop_rm_stanza_null
:
   IP NEXT_HOP
   (
      NULL
   ) NEWLINE
;

match_ip_prefix_list_rm_stanza
:
   IP ADDRESS IP? PREFIX_LIST
   (
      name_list += variable
   )+ NEWLINE
;

match_ip_route_source_rm_stanza
:
   IP ROUTE_SOURCE src = dec NEWLINE
;

match_ipv6_prefix_list_rm_stanza
:
   IPV6 ADDRESS PREFIX_LIST
   (
      name_list += variable
   )+ NEWLINE
;

match_length_rm_stanza
:
   LENGTH null_rest_of_line
;

match_policy_list_rm_stanza
:
   POLICY_LIST
   (
      name_list += variable
   )+ NEWLINE
;

match_route_type_rm_stanza
:
   ROUTE_TYPE variable NEWLINE
;

match_source_protocol_rm_stanza
:
   SOURCE_PROTOCOL
   (
       BGP (bgpasn = bgp_asn)?
       | CONNECTED
       | ISIS
       | OSPF (area = dec)?
       | RIP
       | STATIC
   )+ NEWLINE
;

match_rm_stanza
:
   MATCH
   (
      match_as_number_rm_stanza
      | match_as_path_access_list_rm_stanza
      | match_as_rm_stanza
      | match_community_list_rm_stanza
      | match_extcommunity_rm_stanza
      | match_interface_rm_stanza
      | match_ip_access_list_rm_stanza
      | match_ip_multicast_rm_stanza
      | match_ip_next_hop_rm_stanza_null
      | match_ip_prefix_list_rm_stanza
      | match_ip_route_source_rm_stanza
      | match_ipv6_access_list_rm_stanza
      | match_ipv6_prefix_list_rm_stanza
      | match_length_rm_stanza
      | match_policy_list_rm_stanza
      | match_route_type_rm_stanza
      | match_source_protocol_rm_stanza
      | match_tag_rm_stanza
   )
;

match_tag_rm_stanza
:
   TAG (tag_list += uint32)+ NEWLINE
;

no_route_map_stanza
:
   NO ROUTE_MAP name = variable NEWLINE
;

null_rm_stanza
:
   NO?
   (
      DESCRIPTION
      | SUB_ROUTE_MAP
   ) null_rest_of_line
;

origin_expr_literal
:
   (
      EGP bgp_asn
   )
   | IGP
   | INCOMPLETE
;

rm_stanza
:
   continue_rm_stanza
   | match_rm_stanza
   | null_rm_stanza
   | rm_set
;

route_map_stanza
:
   // Both action and number are optional but number must come with action
   ROUTE_MAP name = variable (rmt = access_list_action (num = dec)?)? NEWLINE
   rm_stanza*
;


set_extcommunity_rm_stanza
:
   EXTCOMMUNITY
   (
      COST extended_community
      |
      (
         RT rts += rm_extcommunity_value
         | SOO soos += rm_extcommunity_value
      )+ (ADDITIVE | DELETE)?
   ) NEWLINE
;

// Unlike route_target, allows a 4-byte number after the colon. The extractor checks the range.
rm_extcommunity_value
:
   (IP_ADDRESS | bgp_asn) COLON uint32
;

set_interface_rm_stanza
:
   INTERFACE null_rest_of_line
;

set_ip_default_nexthop_stanza
:
   IP DEFAULT NEXT_HOP nhip = IP_ADDRESS NEWLINE
;

set_ip_df_rm_stanza
:
   IP DF null_rest_of_line
;

set_ip_precedence_stanza
:
   IP PRECEDENCE
   (
      val = DIGIT
      | CRITICAL
      | FLASH
      | FLASH_OVERRIDE
      | IMMEDIATE
      | INTERNET
      | NETWORK
      | PRIORITY
      | ROUTE
   ) NEWLINE
;

set_local_preference_rm_stanza
:
   LOCAL_PREFERENCE pref = int_expr NEWLINE
;

set_metric_rm_stanza
:
   METRIC metric = int_expr NEWLINE
;

set_metric_type_rm_stanza
:
   METRIC_TYPE type = variable NEWLINE
;

set_mpls_label_rm_stanza
:
   MPLS_LABEL NEWLINE
;

set_next_hop_peer_address_stanza
:
   IP NEXT_HOP PEER_ADDRESS NEWLINE
;

set_next_hop_rm_stanza
:
   IP? NEXT_HOP
   (
      nexthop_list += IP_ADDRESS
   )+ NEWLINE
;

set_nlri_rm_stanza_null
:
   NLRI
   (
      UNICAST
      | MULTICAST
   )+ NEWLINE
;

set_origin_rm_stanza
:
   ORIGIN origin_expr_literal NEWLINE
;

set_tag_rm_stanza
:
   TAG tag = uint32 NEWLINE
;

set_traffic_index_rm_stanza_null
:
   TRAFFIC_INDEX index = dec NEWLINE
;

set_weight_rm_stanza
:
   WEIGHT weight = dec NEWLINE
;

rm_set
:
  SET
  (
    // EOS up here
    rms_as_path
    | rms_community
    | rms_distance
    | rms_ipv6
    | rms_large_community
    // Legacy below
    | set_extcommunity_rm_stanza
    | set_interface_rm_stanza
    | set_ip_default_nexthop_stanza
    | set_ip_df_rm_stanza
    | set_ip_precedence_stanza
    | set_local_preference_rm_stanza
    | set_metric_rm_stanza
    | set_metric_type_rm_stanza
    | set_mpls_label_rm_stanza
    | set_next_hop_peer_address_stanza
    | set_next_hop_rm_stanza
    | set_nlri_rm_stanza_null
    | set_origin_rm_stanza
    | set_tag_rm_stanza
    | set_traffic_index_rm_stanza_null
    | set_weight_rm_stanza
  )
;

rms_as_path
:
  AS_PATH
  (
    rmsap_match
    | rmsap_prepend
    | rmsap_tag
  )
;

rmsap_match
:
  MATCH rmsapm_all
;

rmsapm_all
:
  ALL rmsapma_replacement
;

rmsapma_replacement
:
  REPLACEMENT
  (
    rmsapmar_list
    | rmsapmar_none
  )
;

rmsapmar_list: as_list += as_expr+ NEWLINE;

rmsapmar_none: NONE NEWLINE;

rmsap_prepend
:
  PREPEND LAST_AS? as_list += as_expr+ NEWLINE
;

rmsap_tag: TAG NEWLINE;

rms_community
:
  COMMUNITY
  (
    rmsc_communities
    | rmsc_community_list
    | rmsc_none
  )
;

rmsc_communities
:
  communities += literal_standard_community+ (ADDITIVE | DELETE)? NEWLINE
;

rmsc_community_list
:
  COMMUNITY_LIST names += community_list_name+ (ADDITIVE | DELETE)? NEWLINE
;

community_list_name
:
  ~(ADDITIVE | DELETE | NEWLINE)
;

rmsc_none: NONE NEWLINE;

rms_distance
:
// 1-255
  DISTANCE distance = dec NEWLINE
;

rms_ipv6
:
  IPV6
  (
    rmsip6_next_hop
    | rmsip6_null
  )
;

rmsip6_next_hop
:
  NEXT_HOP
  (
    rmsip6nh_address
    | rmsip6nh_null
    | rmsip6nh_peer_address
  )
;

// A list of addresses is skipped, not stored.
rmsip6nh_address
:
  nexthop = IPV6_ADDRESS
  (
    NEWLINE
    | IPV6_ADDRESS null_rest_of_line
  )
;

rmsip6nh_null: ~(IPV6_ADDRESS | NEWLINE | PEER_ADDRESS) null_rest_of_line;

rmsip6nh_peer_address: PEER_ADDRESS NEWLINE;

rmsip6_null: ~(NEWLINE | NEXT_HOP) null_rest_of_line;

rms_large_community
:
  LARGE_COMMUNITY
  (
    rmslc_communities
    | rmslc_none
  )
;

rmslc_communities
:
  communities += literal_large_community+ (ADDITIVE | DELETE)? NEWLINE
;

rmslc_none: NONE NEWLINE;

literal_large_community
:
  global_administrator = uint32 COLON local_data_1 = uint32 COLON local_data_2 = uint32
;

variable_access_list
:
   ~( IP | IPV6 | NEWLINE | PREFIX_LIST )
;
