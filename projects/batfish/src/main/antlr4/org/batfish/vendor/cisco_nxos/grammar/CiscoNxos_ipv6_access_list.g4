parser grammar CiscoNxos_ipv6_access_list;

import CiscoNxos_common;

options {
  tokenVocab = CiscoNxosLexer;
}

ipv6_access_list
:
  ACCESS_LIST name = ip_access_list_name NEWLINE ipv6_access_list_inner*
;

ipv6_access_list_inner
:
  acl6_fragments
  | acl6_line
  | acl6_num_null
  | acl6_statistics_null
;

acl6_fragments
:
  FRAGMENTS
  (
    deny = DENY_ALL
    | permit = PERMIT_ALL
  ) NEWLINE
;

acl6_line
:
  num = ip_access_list_line_number?
  (
    acl6l_action
    | acl6l_remark
    // Must be last, so that it only matches lines no other alternative does.
    | acl6l_unsupported
  )
;

acl6l_action
:
  action = line_action
  (
    acl6la_icmp
    | acl6la_l3
    | acl6la_sctp
    | acl6la_tcp
    | acl6la_udp
  )
;

acl6l_remark
:
  REMARK text = REMARK_TEXT NEWLINE
;

acl6l_unsupported
:
  (
    DENY
    | PERMIT
  ) null_rest_of_line
;

acl6la_icmp
:
  ICMP src = acl6_address_spec dst = acl6_address_spec
  acl6_option* acl6_icmp_message? acl6_option* NEWLINE
;

acl6la_l3
:
  prot = acl6_l3_protocol src = acl6_address_spec dst = acl6_address_spec acl6_option*
  NEWLINE
;

acl6la_sctp
:
  SCTP src = acl6_address_spec src_port = acl6_sctp_port_spec? dst = acl6_address_spec
  dst_port = acl6_sctp_port_spec? acl6_option* NEWLINE
;

acl6la_tcp
:
  TCP src = acl6_address_spec src_port = acllal4tcp_port_spec? dst = acl6_address_spec
  dst_port = acllal4tcp_port_spec?
  (
    acl6_option
    | acl6_tcp_option
  )* NEWLINE
;

acl6la_udp
:
  UDP src = acl6_address_spec src_port = acllal4udp_port_spec? dst = acl6_address_spec
  dst_port = acllal4udp_port_spec? acl6_option* NEWLINE
;

acl6_l3_protocol
:
  num = uint8
  | EIGRP
  | IPV6
  | PIM
;

acl6_address_spec
:
  address = ipv6_address wildcard = ipv6_address
  | prefix = ipv6_prefix
  | ADDRGROUP group = WORD
  | ANY
  | HOST host = ipv6_address
;

acl6_sctp_port_spec
:
  literal = acl6_sctp_port_spec_literal
  | PORTGROUP group = WORD
;

acl6_sctp_port_spec_literal
:
  eq = EQ arg1 = acl6_sctp_port
  | lt = LT arg1 = acl6_sctp_port
  | gt = GT arg1 = acl6_sctp_port
  | neq = NEQ arg1 = acl6_sctp_port
  | range = RANGE arg1 = acl6_sctp_port arg2 = acl6_sctp_port
;

// SCTP ports may be written with the names of TCP or UDP ports.
acl6_sctp_port
:
  tcp = tcp_port
  | udp = udp_port
;

acl6_option
:
  DSCP dscp = dscp_spec
  | FLOW_LABEL flow_label = uint32
  | FRAGMENTS
  | LOG
;

acl6_tcp_option
:
  ACK
  | ESTABLISHED
  | FIN
  | PSH
  | RST
  | SYN
  | URG
;

acl6_icmp_message
:
  type = uint8
  | BEYOND_SCOPE
  | DESTINATION_UNREACHABLE
  | ECHO_REPLY
  | ECHO_REQUEST
  | HEADER
  | HOP_LIMIT
  | MLD_QUERY
  | MLD_REDUCTION
  | MLD_REPORT
  | ND_NA
  | ND_NS
  | NEXT_HEADER
  | NO_ADMIN
  | NO_ROUTE
  | PACKET_TOO_BIG
  | PARAMETER_OPTION
  | PARAMETER_PROBLEM
  | PORT_UNREACHABLE
  | REASSEMBLY_TIMEOUT
  | REDIRECT
  | RENUM_COMMAND
  | RENUM_RESULT
  | RENUM_SEQ_NUMBER
  | ROUTER_ADVERTISEMENT
  | ROUTER_RENUMBERING
  | ROUTER_SOLICITATION
  | TIME_EXCEEDED
  | UNREACHABLE
;

acl6_num_null: uint32 null_rest_of_line;
acl6_statistics_null: STATISTICS null_rest_of_line;
