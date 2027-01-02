parser grammar Fortios_address6;

options {
  tokenVocab = FortiosLexer;
}

cf_address6: ADDRESS6 newline cfa6*;

cfa6: cfa6_edit | cfa6_rename;

cfa6_rename: RENAME current_name = address_name TO new_name = address_name newline;

cfa6_edit: EDIT address_name newline cfa6e* NEXT newline;

cfa6e: cfa6_set | cfa6_config_address | cfa6_config_tagging;

cfa6_set: SET cfa6_set_singletons;

cfa6_set_singletons:
    cfa6_set_comment
    | cfa6_set_end_ip
    | cfa6_set_fabric_object
    | cfa6_set_ip6
    | cfa6_set_start_ip
    | cfa6_set_type
    | cfa6_set_not_extracted
    | cfa6_set_null
;

cfa6_set_comment: COMMENT comment = str newline;

cfa6_set_end_ip: END_IP ip = ipv6_address newline;

cfa6_set_fabric_object: FABRIC_OBJECT value = enable_or_disable newline;

cfa6_set_ip6: IP6 prefix = ipv6_prefix newline;

cfa6_set_start_ip: START_IP ip = ipv6_address newline;

cfa6_set_type: TYPE type = address6_type newline;

// Values of the address types of which only the type is stored
cfa6_set_not_extracted:
    (
        CACHE_TTL
        | COUNTRY
        | EPG_NAME
        | FQDN
        | HOST
        | HOST_TYPE
        | MACADDR
        | OBJ_ID
        | ROUTE_TAG
        | SDN
        | SDN_TAG
        | TEMPLATE
        | TENANT
    ) null_rest_of_line
;

// Cosmetic/non-functional attributes
cfa6_set_null:
    (
        COLOR
        | UUID
    ) null_rest_of_line
;

// Tables of an edit block that are not stored
cfa6_config_address: CONFIG (LIST | SUBNET_SEGMENT) newline cfa6c_edit* END newline;

// Also in an addrgrp6 edit block
cfa6_config_tagging: CONFIG TAGGING newline cfa6c_edit* END newline;

cfa6c_edit: EDIT str newline (SET null_rest_of_line)* NEXT newline;

address6_type:
    DYNAMIC
    | FQDN
    | GEOGRAPHY
    | IPPREFIX
    | IPRANGE
    | MAC
    | ROUTE_TAG
    | TEMPLATE
;
