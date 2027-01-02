parser grammar FlatJuniper_firewall;

import FlatJuniper_common;

options {
   tokenVocab = FlatJuniperLexer;
}

f_common
:
   f_filter
   | f_policer
   | f_service_filter_null
;

// https://www.juniper.net/documentation/us/en/software/junos/security-services/topics/topic-map/configuring-ddos-protection.html
f_disable_arp_policers_null
:
   DISABLE_ARP_POLICER | DISABLE_ARP_POLICERS
;

f_family
:
   FAMILY
   (
      ANY
      | BRIDGE
      | CCC
      | ETHERNET_SWITCHING
      | INET
      | INET6
      | MPLS
   ) f_common
;

f_interface_set
:
   INTERFACE_SET set_name = junos_name (
      iface_name = interface_id
      | iface_wildcard = interface_wildcard
   )
;

f_filter
:
   FILTER name = filter_name
   (
      apply
      | ff_interface_specific
      | ff_term
   )
;

f_policer
:
   POLICER name = junos_name
   (
      fp_filter_specific
      | fp_if_exceeding
      | fp_logical_interface_policer
      | fp_shared_bandwidth_policer
      | fp_then
   )
;

fp_filter_specific
:
   FILTER_SPECIFIC
;

fp_if_exceeding
:
   IF_EXCEEDING
   (
      fpie_bandwidth_limit
      | fpie_burst_size_limit
   )+
;

fpie_bandwidth_limit
:
   BANDWIDTH_LIMIT bw_limit = bandwidth
;

fpie_burst_size_limit
:
   BURST_SIZE_LIMIT size = burst_size_limit
;

fp_logical_interface_policer
:
   LOGICAL_INTERFACE_POLICER
;

// https://www.juniper.net/documentation/us/en/software/junos/cli-reference/topics/ref/statement/shared-bandwidth-policer-edit-firewall-cs.html
fp_shared_bandwidth_policer
:
   SHARED_BANDWIDTH_POLICER
;

fp_then
:
   THEN
   (
      fpt_discard
   )
;

fpt_discard
:
   DISCARD
;

f_service_filter_null
:
   SERVICE_FILTER null_filler
;

ff_interface_specific
:
   INTERFACE_SPECIFIC
;

ff_term
:
   TERM name = junos_name
   (
      fft_filter
      | fft_from
      | fft_then
   )?
;

// https://www.juniper.net/documentation/us/en/software/junos/cli-reference/topics/ref/statement/term-edit-firewall.html
fft_filter
:
   FILTER name = filter_name
;

fft_from
:
   FROM
   (
      fftf_address
      | fftf_destination_address
      | fftf_destination_class
      | fftf_destination_port
      | fftf_destination_port_except
      | fftf_destination_port_range_optimize
      | fftf_destination_prefix_list
      | fftf_dscp
      | fftf_dscp_except
      | fftf_ether_type_null
      | fftf_exp
      | fftf_extension_header
      | fftf_first_fragment
      | fftf_forwarding_class
      | fftf_fragment_offset
      | fftf_fragment_offset_except
      | fftf_hop_limit
      | fftf_hop_limit_except
      | fftf_icmp_code
      | fftf_icmp_code_except
      | fftf_icmp_type
      | fftf_icmp_type_except
      | fftf_interface
      | fftf_interface_group
      | fftf_interface_group_except
      | fftf_interface_set
      | fftf_ip_options
      | fftf_ip_protocol
      | fftf_is_fragment
      | fftf_learn_vlan_1p_priority
      | fftf_learn_vlan_id
      | fftf_next_header
      | fftf_next_header_except
      | fftf_packet_length
      | fftf_packet_length_except
      | fftf_payload_protocol
      | fftf_payload_protocol_except
      | fftf_port
      | fftf_port_except
      | fftf_precedence
      | fftf_prefix_list
      | fftf_protocol
      | fftf_source_address
      | fftf_source_class
      | fftf_source_mac_address
      | fftf_source_port
      | fftf_source_port_except
      | fftf_source_port_range_optimize
      | fftf_source_prefix_list
      | fftf_tcp_established
      | fftf_tcp_flags
      | fftf_tcp_initial
      | fftf_traffic_class
      | fftf_traffic_class_except
      | fftf_ttl
      | fftf_ttl_except
      | fftf_vlan
   )
;

fft_then
:
   THEN
   (
      fftt_accept
      | fftt_decapsulate
      | fftt_discard
      | fftt_loss_priority
      | fftt_next_ip
      | fftt_next_ip6
      | fftt_next_term
      | fftt_nop
      | fftt_policer
      | fftt_port_mirror
      | fftt_reject
      | fftt_routing_instance
   )
;

fftfa_address_mask_prefix
:
   ip = ip_address
   | ip_and_mask = ip_address_and_mask
   | prefix = ip_prefix
;

fftf_address
:
   ADDRESS
   (
      fftfa_address_mask_prefix
      | prefix6 = ipv6_prefix_default_128 EXCEPT?
   )
;

fftf_destination_address
:
   (DESTINATION_ADDRESS | IP_DESTINATION_ADDRESS)
   (
      fftfa_address_mask_prefix
      | prefix6 = ipv6_prefix_default_128
   ) EXCEPT?
;

fftf_destination_class
:
   DESTINATION_CLASS name = junos_name
;

fftf_destination_port: DESTINATION_PORT port_range;

fftf_destination_port_except: DESTINATION_PORT_EXCEPT port_range;
fftf_destination_port_range_optimize: DESTINATION_PORT_RANGE_OPTIMIZE;

fftf_destination_prefix_list
:
   DESTINATION_PREFIX_LIST name = junos_name EXCEPT?
;

fftf_dscp
:
   DSCP name = junos_name
;

fftf_dscp_except
:
   DSCP_EXCEPT name = junos_name
;

fftf_exp
:
   EXP dec
;

fftf_extension_header
:
   EXTENSION_HEADER FRAGMENT
;

fftf_first_fragment
:
   FIRST_FRAGMENT
;

fftf_forwarding_class
:
   FORWARDING_CLASS name = junos_name
;

fftf_fragment_offset
:
   FRAGMENT_OFFSET fragment_offset_range
;

fftf_fragment_offset_except
:
   FRAGMENT_OFFSET_EXCEPT fragment_offset_range
;

fragment_offset_range: start = fragment_offset (DASH end = fragment_offset)?;

fragment_offset
:
  // 0-8191
  uint16
;

fftf_hop_limit
:
   HOP_LIMIT uint8_range
;

fftf_hop_limit_except
:
   HOP_LIMIT_EXCEPT uint8_range
;

fftf_icmp_code
:
   ICMP_CODE
   (
      icmp_code
      | icmp6_only_code
      | uint8_range
   )
;

fftf_icmp_code_except
:
   ICMP_CODE_EXCEPT
   (
      icmp_code
      | icmp6_only_code
      | uint8_range
   )
;

fftf_icmp_type
:
   ICMP_TYPE
   (
      icmp_type
      | icmp6_only_type
      | icmp6_additional_type
      | uint8_range
   )
;

fftf_icmp_type_except
:
   ICMP_TYPE_EXCEPT
   (
      icmp_type
      | icmp6_only_type
      | icmp6_additional_type
      | uint8_range
   )
;

// https://www.juniper.net/documentation/us/en/software/junos/routing-policy/topics/concept/firewall-filter-match-understanding.html
fftf_interface
:
   INTERFACE
   (
      iface_name = interface_id
      | iface_wildcard = interface_wildcard
   )
;

// https://www.juniper.net/documentation/us/en/software/junos/routing-policy/topics/example/firewall-filter-option-received-on-interface-group-example.html
fftf_interface_group
:
   INTERFACE_GROUP group = uint8_range
;

fftf_interface_group_except
:
   INTERFACE_GROUP_EXCEPT group = uint8_range
;

fftf_interface_set
:
   INTERFACE_SET name = junos_name
;

fftf_ip_options
:
  IP_OPTIONS option = ip_option
;

fftf_ip_protocol
:
   IP_PROTOCOL ip_protocol
;

fftf_is_fragment
:
   IS_FRAGMENT
;

fftf_learn_vlan_1p_priority
:
   LEARN_VLAN_1P_PRIORITY dec
;

// https://www.juniper.net/documentation/en_US/junos/topics/task/configuration/vpls-l2-packet-filtering-solutions.html
fftf_learn_vlan_id
:
   LEARN_VLAN_ID id = vlan_number
;

fftf_next_header
:
   NEXT_HEADER fftf_ip6_protocol
;

fftf_next_header_except
:
   NEXT_HEADER_EXCEPT fftf_ip6_protocol
;

// A protocol of the IPv6 next-header and payload-protocol matches.
fftf_ip6_protocol
:
   ip_protocol
   | DSTOPTS
   | FRAGMENT
   | ICMPV6
   | MOBILITY
   | NO_NEXT_HEADER
   | ROUTING
;

fftf_ether_type_null
:
   ETHER_TYPE null_filler
;
// https://www.juniper.net/documentation/us/en/software/junos/routing-policy/topics/concept/firewall-filter-match-conditions-for-ipv6-traffic.html
fftf_payload_protocol
:
   PAYLOAD_PROTOCOL
   (
      fftf_ip6_protocol
      | uint8_range
      | null_filler
   )
;

fftf_payload_protocol_except
:
   PAYLOAD_PROTOCOL_EXCEPT
   (
      fftf_ip6_protocol
      | uint8_range
   )
;

fftf_packet_length
:
   PACKET_LENGTH uint16_range
;

fftf_packet_length_except
:
   PACKET_LENGTH_EXCEPT uint16_range
;

fftf_port: PORT port_range;

fftf_port_except: PORT_EXCEPT port_range;

fftf_precedence
:
   PRECEDENCE precedence = dec
;

fftf_prefix_list
:
   PREFIX_LIST name = junos_name
;

fftf_protocol
:
   PROTOCOL
   (
     ip_protocol
   )
;

fftf_source_address
:
   (SOURCE_ADDRESS | IP_SOURCE_ADDRESS)
   (
      fftfa_address_mask_prefix
      | prefix6 = ipv6_prefix_default_128
   ) EXCEPT?
;

fftf_source_class
:
   SOURCE_CLASS name = junos_name
;

fftf_source_mac_address
:
   SOURCE_MAC_ADDRESS address = MAC_ADDRESS FORWARD_SLASH length = dec
;

fftf_source_port: SOURCE_PORT port_range;

fftf_source_port_except: SOURCE_PORT_EXCEPT port_range;
fftf_source_port_range_optimize: SOURCE_PORT_RANGE_OPTIMIZE;

fftf_source_prefix_list
:
   SOURCE_PREFIX_LIST name = junos_name EXCEPT?
;

fftf_tcp_established
:
   TCP_ESTABLISHED
;

// https://www.juniper.net/documentation/us/en/software/junos/routing-policy/topics/concept/firewall-filter-stateless-match-conditions-bit-field-values.html
fftf_tcp_flags
:
   TCP_FLAGS tcp_flags
;

fftf_tcp_initial
:
   TCP_INITIAL
;

fftf_traffic_class
:
   TRAFFIC_CLASS name = junos_name
;

fftf_traffic_class_except
:
   TRAFFIC_CLASS_EXCEPT name = junos_name
;

fftf_ttl
:
   TTL uint8_range
;

fftf_ttl_except
:
   TTL_EXCEPT uint8_range
;

fftf_vlan
:
   VLAN name = junos_name
;

fftt_accept
:
   ACCEPT
;

// https://www.juniper.net/documentation/us/en/software/junos/cli-reference/topics/ref/statement/decapsulate-l2tp-edit-firewall-filter-term-then.html
fftt_decapsulate
:
   DECAPSULATE
   (
      GRE
      | GRE_IN_UDP
      | MPLS_IN_UDP
   )
   (ROUTING_INSTANCE name = junos_name)?
;

fftt_discard
:
   DISCARD
;

fftt_loss_priority
:
   LOSS_PRIORITY
   (
      HIGH
      | MEDIUM_HIGH
      | MEDIUM_LOW
      | LOW
   )
;

fftt_next_ip
:
   NEXT_IP prefix = ip_prefix_default_32
;

fftt_next_ip6
:
   NEXT_IP6 (prefix = ipv6_prefix_default_128)? null_filler
;

fftt_next_term
:
   NEXT TERM
;

fftt_nop
:
   (
      COUNT
      | DSCP
      | FORWARDING_CLASS
      | LOG
      | SAMPLE
      | SYSLOG
   ) null_filler
;

fftt_policer
:
   POLICER name = junos_name
;

fftt_port_mirror
:
   PORT_MIRROR
;

fftt_reject
:
   REJECT
;

fftt_routing_instance
:
   ROUTING_INSTANCE name = junos_name
;

s_firewall
:
   FIREWALL
   (
      f_common
      | f_disable_arp_policers_null
      | f_family
      | f_interface_set
   )
;

tcp_flags
:
   alternatives += tcp_flags_alternative
   (
      PIPE alternatives += tcp_flags_alternative
   )*
;

tcp_flags_alternative
:
   (
      OPEN_PAREN literals += tcp_flags_literal
      (
         AMPERSAND literals += tcp_flags_literal
      )* CLOSE_PAREN
   )
   |
   (
      literals += tcp_flags_literal
      (
         AMPERSAND literals += tcp_flags_literal
      )*
   )
;

tcp_flags_atom
:
   ACK
   | CWR
   | ECE
   | FIN
   | PSH
   | RST
   | SYN
   | TCP_FLAGS_HEX
   | URG
;

tcp_flags_literal
:
   BANG? tcp_flags_atom
;
