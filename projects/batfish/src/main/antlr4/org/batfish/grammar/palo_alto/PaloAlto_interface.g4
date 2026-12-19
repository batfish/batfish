parser grammar PaloAlto_interface;

import PaloAlto_common;

options {
    tokenVocab = PaloAltoLexer;
}

sn_interface
:
    INTERFACE
    (
        sni_aggregate_ethernet
        | sni_ethernet
        | sni_loopback
        | sni_tunnel
        | sni_vlan
    )
;

/* A set of commands you can run on ANY interface, top-level or unit. */
if_common
:
    if_comment
;

if_comment
:
    COMMENT text = variable
;

interface_mtu
:
// 576-9216
    uint16
;

/* tag command can be run on almost any unit's l2 or l3 config. */
if_tag
:
    TAG tag = vlan_tag
;

sni_aggregate_ethernet
:
    AGGREGATE_ETHERNET sni_aggregate_ethernet_definition?
;

sni_aggregate_ethernet_definition
:
    name = variable
    (
        if_common
        | snie_layer2
        | snie_layer3
        | snie_virtual_wire
    )?
;

sni_ethernet
:
    ETHERNET sni_ethernet_definition?
;

sni_ethernet_definition
:
    name = variable
    (
        if_common
        | snie_aggregate_group
        | snie_ha
        | snie_layer2
        | snie_layer3
        | snie_link_duplex
        | snie_link_speed
        | snie_link_state
        | snie_tap
        | snie_virtual_wire
    )?
;

sni_loopback
:
    LOOPBACK
    (
        if_common
        | snil_ip
        | snil_units
    )?
;

sni_tunnel
:
    TUNNEL (
        if_common
        | snit_units
    )?
;

sni_vlan
:
    VLAN
    (
        if_common
        | sniv_units
    )?
;

snie_aggregate_group
:
    AGGREGATE_GROUP group = variable
;

snie_ha
:
    HA
;

snie_layer2
:
    LAYER2
    (
        sniel2_units
    )?
;

snie_layer3
:
    LAYER3
    (
        sniel3_common
        | sniel3_units
    )?
;

snie_link_duplex
:
    LINK_DUPLEX
    (
        AUTO
        | FULL
        | HALF
    )
;

snie_link_speed
:
    LINK_SPEED
    (
        AUTO
        | fixed = uint16
    )
;

snie_link_state
:
    LINK_STATE
    (
        AUTO
        | DOWN
        | UP
    )
;

snie_tap
:
    TAP
;

snie_virtual_wire
:
    VIRTUAL_WIRE
;

sniel2_unit
:
    name = variable
    (
        if_common
        | if_tag
        | sniel2_netflow_profile_null
    )
;

sniel2_netflow_profile_null
:
    NETFLOW_PROFILE null_rest_of_line
;

sniel2_units
:
    UNITS sniel2_unit?
;

// Common syntax between layer3 interfaces and subinterfaces (units)
sniel3_common
:
    (
        sniel3_adjust_tcp_mss_null
        | sniel3_arp_null
        | sniel3_bonjour_null
        | sniel3_ddns_config_null
        | sniel3_decrypt_forward_null
        | sniel3_dhcp_client_null
        | sniel3_interface_management_profile_null
        | sniel3_ip
        | sniel3_ipv6_null
        | sniel3_lldp_null
        | sniel3_mtu
        | sniel3_ndp_proxy_null
        | sniel3_netflow_profile_null
        | sniel3_pppoe_null
        | sniel3_sdwan_link_settings_null
    )
;

sniel3_ip
:
    IP address = interface_address_or_reference
    (
        sniel3_ip_sdwan_gateway_null
    )?
;

// On an SD-WAN interface the gateway is nested under the address, so the address is a
// block with a child rather than a leaf. Flattening yields a single line carrying both,
// and the address is never emitted on its own -- without this the whole line fails to
// match and the interface ends up with no address at all.
sniel3_ip_sdwan_gateway_null
:
    SDWAN_GATEWAY null_rest_of_line
;

sniel3_mtu
:
    MTU mtu = uint32
;

sniel3_adjust_tcp_mss_null
:
   ADJUST_TCP_MSS null_rest_of_line
;
sniel3_arp_null
:
   ARP null_rest_of_line
;
sniel3_bonjour_null
:
   BONJOUR null_rest_of_line
;
sniel3_ddns_config_null
:
   DDNS_CONFIG null_rest_of_line
;
sniel3_decrypt_forward_null
:
   DECRYPT_FORWARD null_rest_of_line
;
sniel3_dhcp_client_null
:
   DHCP_CLIENT null_rest_of_line
;
sniel3_interface_management_profile_null
:
   INTERFACE_MANAGEMENT_PROFILE null_rest_of_line
;
sniel3_lldp_null
:
   LLDP null_rest_of_line
;
sniel3_ipv6_null
:
   IPV6 null_rest_of_line
;
sniel3_ndp_proxy_null
:
   NDP_PROXY null_rest_of_line
;
sniel3_netflow_profile_null
:
   NETFLOW_PROFILE null_rest_of_line
;
sniel3_pppoe_null
:
   PPPOE null_rest_of_line
;
sniel3_sdwan_link_settings_null
:
   SDWAN_LINK_SETTINGS null_rest_of_line
;

sniel3_unit
:
    name = variable
    (
        if_common
        | sniel3_common
        | if_tag
    )
;

sniel3_units
:
    UNITS sniel3_unit?
;

snil_adjust_tcp_mss_null
:
    ADJUST_TCP_MSS null_rest_of_line
;

snil_interface_management_profile_null
:
    INTERFACE_MANAGEMENT_PROFILE null_rest_of_line
;

snil_ip
:
    IP address = interface_address_or_reference
;

snil_ipv6_null
:
    IPV6 null_rest_of_line
;

snil_mtu
:
    MTU mtu = interface_mtu
;

snil_netflow_profile_null
:
    NETFLOW_PROFILE null_rest_of_line
;

snil_unit
:
    name = variable
    (
        if_common
        | snil_adjust_tcp_mss_null
        | snil_interface_management_profile_null
        | snil_ip
        | snil_ipv6_null
        | snil_mtu
        | snil_netflow_profile_null
    )?
;

snil_units
:
    UNITS snil_unit?
;

snit_interface_management_profile_null
:
    INTERFACE_MANAGEMENT_PROFILE null_rest_of_line
;

snit_ip
:
    IP address = interface_address_or_reference
;

snit_ipv6_null
:
    IPV6 null_rest_of_line
;

snit_mtu
:
    MTU mtu = uint32
;

snit_netflow_profile_null
:
    NETFLOW_PROFILE null_rest_of_line
;

snit_unit
:
    name = variable
    (
        if_common
        | snit_interface_management_profile_null
        | snit_ip
        | snit_ipv6_null
        | snit_mtu
        | snit_netflow_profile_null
    )?
;

snit_units
:
    UNITS snit_unit?
;

snivu_adjust_tcp_mss_null
:
    ADJUST_TCP_MSS null_rest_of_line
;

snivu_arp_null
:
    ARP null_rest_of_line
;

snivu_ddns_config_null
:
    DDNS_CONFIG null_rest_of_line
;

snivu_dhcp_client_null
:
    DHCP_CLIENT null_rest_of_line
;

snivu_interface_management_profile_null
:
    INTERFACE_MANAGEMENT_PROFILE null_rest_of_line
;

snivu_ip
:
    IP address = interface_address_or_reference
;

snivu_ipv6_null
:
    IPV6 null_rest_of_line
;

snivu_mtu
:
    MTU mtu = uint32
;

snivu_ndp_proxy_null
:
    NDP_PROXY null_rest_of_line
;

snivu_netflow_profile_null
:
    NETFLOW_PROFILE null_rest_of_line
;

sniv_unit
:
    name = variable
    (
        if_common
        | snivu_adjust_tcp_mss_null
        | snivu_arp_null
        | snivu_ddns_config_null
        | snivu_dhcp_client_null
        | snivu_interface_management_profile_null
        | snivu_ip
        | snivu_ipv6_null
        | snivu_mtu
        | snivu_ndp_proxy_null
        | snivu_netflow_profile_null
    )?
;

sniv_units
:
    UNITS sniv_unit?
;
