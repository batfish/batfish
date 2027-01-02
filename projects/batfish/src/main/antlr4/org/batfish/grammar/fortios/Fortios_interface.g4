parser grammar Fortios_interface;

options {
  tokenVocab = FortiosLexer;
}

cs_interface: INTERFACE newline csi_edit*;

csi_edit: EDIT interface_name newline csie* NEXT newline;

csie
:
    csie_append
    | csie_clear
    | csie_config
    | csie_select
    | csie_set
    | csie_unselect
    | csie_unset
;

csie_config: CONFIG (csiec_ipv6 | csiec_secondaryip | csiec_ignored);

csiec_ignored: IGNORED_CONFIG_BLOCK END newline;

csiec_ipv6: IPV6 newline csiecv6* END newline;

csiecv6
:
    csiecv6_config
    | csiecv6_null
    | csiecv6_set
    | csiecv6_unset
;

csiecv6_config: CONFIG (csiecv6c_extra_addr | csiec_ignored);

csiecv6c_extra_addr: IP6_EXTRA_ADDR newline csiecv6ce_edit* END newline;

csiecv6ce_edit: EDIT ipv6_prefix newline NEXT newline;

csiecv6_set: SET (csiecv6_set_ip6_address | csiecv6_set_ip6_link_local);

csiecv6_set_ip6_address: IP6_ADDRESS ipv6_prefix newline;

csiecv6_set_ip6_link_local: IP6_LINK_LOCAL ipv6_prefix newline;

csiecv6_unset: UNSET (csiecv6_unset_ip6_address | csiecv6_unset_ip6_link_local);

csiecv6_unset_ip6_address: IP6_ADDRESS newline;

csiecv6_unset_ip6_link_local: IP6_LINK_LOCAL newline;

// Attributes that are not modeled.
csiecv6_null: (APPEND | CLEAR | SELECT | SET | UNSELECT | UNSET) IGNORED_ATTRIBUTE newline;

csiec_secondaryip: SECONDARYIP newline csiecsip_edit* END newline;

csiecsip_edit: EDIT sip_number newline csiecsipe* NEXT newline;

csiecsipe
:
    csiecsipe_set
    | (UNSET | SELECT | UNSELECT | APPEND | CLEAR) unimplemented
;

csiecsipe_set: SET csiecsipe_set_ip;

csiecsipe_set_ip: IP ip = ip_address_with_mask_or_prefix newline;

csie_set: SET csi_set_singletons;

csie_unset: UNSET csi_unset_singletons;

csie_select: SELECT csi_select_singletons;

csie_unselect: UNSELECT csi_unselect_singletons;

csie_append: APPEND csi_append_singletons;

csie_clear: CLEAR csi_clear_singletons;

csi_set_singletons:
    csi_set_alias
    | csi_set_description
    | csi_set_interface
    | csi_set_ip
    | csi_set_member
    | csi_set_mtu
    | csi_set_mtu_override
    | csi_set_secondary_ip
    | csi_set_speed
    | csi_set_status
    | csi_set_type
    | csi_set_vdom
    | csi_set_vlanid
    | csi_set_vrf
    | csi_set_null
;

csi_unset_singletons:
    csi_unset_alias
    | csi_unset_description
    | csi_unset_interface
    | csi_unset_ip
    | csi_unset_member
    | csi_unset_mtu
    | csi_unset_mtu_override
    | csi_unset_secondary_ip
    | csi_unset_speed
    | csi_unset_status
    | csi_unset_type
    | csi_unset_vdom
    | csi_unset_vlanid
    | csi_unset_vrf
    | csi_unset_null
;

csi_select_singletons: csi_set_member | csi_select_null;

csi_unselect_singletons: csi_unselect_member | csi_unselect_null;

csi_append_singletons: csi_append_member | csi_append_null;

csi_clear_singletons: csi_clear_member | csi_clear_null;

csi_set_alias: ALIAS alias = interface_alias newline;

csi_set_description: DESCRIPTION description = str newline;

csi_set_interface: INTERFACE interface_name newline;

csi_set_ip: IP ip = ip_address_with_mask_or_prefix newline;

csi_set_member: MEMBER members = interface_names newline;

csi_set_mtu: MTU value = mtu newline;

csi_set_mtu_override: MTU_OVERRIDE value = enable_or_disable newline;

csi_set_secondary_ip: SECONDARY_IP value = enable_or_disable newline;

csi_set_speed: SPEED interface_speed newline;

csi_set_status: STATUS status = up_or_down newline;

csi_set_type: TYPE type = interface_type newline;

csi_set_vdom: VDOM vdom = str newline;

csi_set_vlanid: VLANID vlanid newline;

csi_set_vrf: VRF value = vrf newline;

csi_set_null: csi_null_attribute null_rest_of_line;

// Attributes that are not modeled.
csi_null_attribute: ALLOWACCESS | SNMP_INDEX;

csi_unset_alias: ALIAS newline;

csi_unset_description: DESCRIPTION newline;

csi_unset_interface: INTERFACE newline;

csi_unset_ip: IP newline;

csi_unset_member: MEMBER newline;

csi_unset_mtu: MTU newline;

csi_unset_mtu_override: MTU_OVERRIDE newline;

csi_unset_secondary_ip: SECONDARY_IP newline;

csi_unset_speed: SPEED newline;

csi_unset_status: STATUS newline;

csi_unset_type: TYPE newline;

csi_unset_vdom: VDOM newline;

csi_unset_vlanid: VLANID newline;

csi_unset_vrf: VRF newline;

csi_unset_null: csi_null_attribute null_rest_of_line;

csi_select_null: csi_null_attribute null_rest_of_line;

csi_unselect_member: MEMBER members = interface_names newline;

csi_unselect_null: csi_null_attribute null_rest_of_line;

csi_append_member: MEMBER members = interface_names newline;

csi_append_null: csi_null_attribute null_rest_of_line;

csi_clear_member: MEMBER newline;

csi_clear_null: csi_null_attribute null_rest_of_line;

// 68-65535
mtu: uint16;

// 0-31
vrf: uint8;

interface_type:
    AGGREGATE
    | EMAC_VLAN
    | LOOPBACK
    | PHYSICAL
    | REDUNDANT
    | TUNNEL
    | VLAN
    | WL_MESH
;

// Up to 25 characters
interface_alias: str;

// 0-4294967295
sip_number: str;

interface_speed
:
    AUTO
    | TEN_FULL
    | TEN_HALF
    | HUNDRED_FULL
    | HUNDRED_HALF
    | THOUSAND_FULL
    | THOUSAND_HALF
    | TEN_THOUSAND_FULL
    | TEN_THOUSAND_HALF
    | HUNDRED_GFULL
    | HUNDRED_GHALF
;
