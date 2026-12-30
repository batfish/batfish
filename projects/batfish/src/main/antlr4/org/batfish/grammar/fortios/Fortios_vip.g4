parser grammar Fortios_vip;

options {
  tokenVocab = FortiosLexer;
}

cf_vip: VIP newline cfv_edit*;

cfv_edit: EDIT vip_name newline cfve* NEXT newline;

cfve: cfv_set | cfv_config;

// Real servers of a server-load-balance virtual IP, which is not supported
cfv_config: CONFIG IGNORED_CONFIG_BLOCK END newline;

cfv_set: SET cfv_set_singletons;

cfv_set_singletons:
    cfv_set_extintf
    | cfv_set_extip
    | cfv_set_extport
    | cfv_set_filter
    | cfv_set_portforward
    | cfv_set_protocol
    | cfv_set_status
    | cfv_set_type
    | cfv_set_null
;

cfv_set_extintf: EXTINTF name = interface_name newline;

cfv_set_extip: EXTIP ip_range = str newline;

cfv_set_extport: EXTPORT ports = port_range newline;

// Settings that restrict which traffic the virtual IP applies to
cfv_set_filter: (SERVICE | SRC_FILTER | SRCINTF_FILTER) null_rest_of_line;

cfv_set_portforward: PORTFORWARD value = enable_or_disable newline;

cfv_set_protocol: PROTOCOL protocol = vip_protocol newline;

cfv_set_status: STATUS value = enable_or_disable newline;

cfv_set_type: TYPE type = vip_type newline;

// Settings of the translation, which is not modeled, or with no effect on which traffic matches
cfv_set_null:
    (
        ARP_REPLY
        | COLOR
        | COMMENT
        | ID
        | MAPPEDIP
        | MAPPEDPORT
        | NAT_SOURCE_VIP
        | SERVER_TYPE
        | UUID
    ) null_rest_of_line
;

// 1-79 characters
vip_name: str;

vip_protocol: TCP | UDP | SCTP | ICMP_LOWER;

vip_type:
    ACCESS_PROXY
    | DNS_TRANSLATION
    | FQDN
    | LOAD_BALANCE
    | SERVER_LOAD_BALANCE
    | STATIC_NAT
;
