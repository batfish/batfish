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

/* The modeled IPv6 settings of a layer3, loopback, tunnel, or VLAN interface. */
if_ipv6
:
    IPV6
    (
        if6_address
        | if6_enabled
        | if6_interface_id
    )
;

if6_address
:
    ADDRESS
    (
        address = variable
        (
            if6a_advertise
            | if6a_anycast
            | if6a_enable_on_interface
            | if6a_prefix
        )?
    )?
;

if6a_advertise
:
    ADVERTISE null_rest_of_line
;

if6a_anycast
:
    ANYCAST
;

if6a_enable_on_interface
:
    ENABLE_ON_INTERFACE yes_or_no
;

if6a_prefix
:
    PREFIX
;

if6_enabled
:
    ENABLED yes_or_no
;

if6_interface_id
:
    INTERFACE_ID id = variable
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
        | if_ipv6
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
        | if_ipv6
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
    )
;

sniel2_units
:
    UNITS sniel2_unit?
;

// Common syntax between layer3 interfaces and subinterfaces (units)
sniel3_common
:
    (
        if_ipv6
        | sniel3_adjust_tcp_mss_null
        | sniel3_ip
        | sniel3_ipv6_null
        | sniel3_lldp_null
        | sniel3_mtu
        | sniel3_ndp_proxy_null
        | sniel3_netflow_profile_null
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
sniel3_lldp_null
:
   LLDP null_rest_of_line
;
sniel3_ipv6_null
:
   IPV6 (~(ADDRESS | ENABLED | INTERFACE_ID | NEWLINE) null_rest_of_line)?
;
sniel3_ndp_proxy_null
:
   NDP_PROXY null_rest_of_line
;
sniel3_netflow_profile_null
:
   NETFLOW_PROFILE null_rest_of_line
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

snil_ip
:
    IP address = interface_address_or_reference
;

snil_unit
:
    name = variable
    (
        if_common
        | if_ipv6
        | snil_ip
    )?
;

snil_units
:
    UNITS snil_unit?
;

snit_ip
:
    IP address = interface_address_or_reference
;

snit_mtu
:
    MTU mtu = uint32
;

snit_unit
:
    name = variable
    (
        if_common
        | if_ipv6
        | snit_ip
        | snit_mtu
    )?
;

snit_units
:
    UNITS snit_unit?
;

snivu_ip
:
    IP address = interface_address_or_reference
;

snivu_mtu
:
    MTU mtu = uint32
;

sniv_unit
:
    name = variable
    (
        if_common
        | if_ipv6
        | snivu_ip
        | snivu_mtu
    )?
;

sniv_units
:
    UNITS sniv_unit?
;
