parser grammar Fortios_ospf;

options {
  tokenVocab = FortiosLexer;
}

cr_ospf: OSPF newline cro*;

cro: cro_set | cro_config;

cro_set: SET cro_set_singletons;

cro_set_singletons
:
    cro_set_auto_cost_ref_bandwidth
    | cro_set_default_metric
    | cro_set_passive_interface
    | cro_set_router_id
;

cro_set_auto_cost_ref_bandwidth: AUTO_COST_REF_BANDWIDTH ospf_ref_bandwidth newline;

cro_set_default_metric: DEFAULT_METRIC ospf_metric newline;

cro_set_passive_interface: PASSIVE_INTERFACE interface_names newline;

cro_set_router_id: ROUTER_ID router_id = ip_address newline;

cro_config
:
    CONFIG (
        croc_area
        | croc_network
        | croc_ospf_interface
        | croc_redistribute
    ) END NEWLINE
;

croc_area: AREA newline crocarea_edit*;

crocarea_edit: EDIT ospf_area_id newline NEXT newline;

croc_network: NETWORK newline crocn_edit*;

crocn_edit: EDIT ospf_network_id newline crocne* NEXT newline;

crocne
:
    SET (
        crocne_set_area
        | crocne_set_prefix
    )
;

crocne_set_area: AREA ospf_area_id newline;

crocne_set_prefix: PREFIX network = ip_address_with_mask_or_prefix newline;

croc_ospf_interface: OSPF_INTERFACE newline crocoi_edit*;

crocoi_edit: EDIT ospf_interface_name newline crocoie* NEXT newline;

crocoie
:
    SET (
        crocoie_set_cost
        | crocoie_set_dead_interval
        | crocoie_set_hello_interval
        | crocoie_set_interface
        | crocoie_set_network_type
        | crocoie_set_status
    )
;

crocoie_set_cost: COST ospf_cost newline;

crocoie_set_dead_interval: DEAD_INTERVAL ospf_interval newline;

crocoie_set_hello_interval: HELLO_INTERVAL ospf_interval newline;

crocoie_set_interface: INTERFACE interface_name newline;

crocoie_set_network_type
:
    NETWORK_TYPE (
        BROADCAST
        | NON_BROADCAST
        | POINT_TO_MULTIPOINT
        | POINT_TO_MULTIPOINT_NON_BROADCAST
        | POINT_TO_POINT
    ) newline
;

crocoie_set_status: STATUS enable_or_disable newline;

croc_redistribute: REDISTRIBUTE ospf_redist_protocol newline crocr*;

crocr
:
    SET (
        crocr_set_metric
        | crocr_set_metric_type
        | crocr_set_routemap
        | crocr_set_status
    )
;

crocr_set_metric: METRIC ospf_metric newline;

crocr_set_metric_type: METRIC_TYPE ospf_metric_type newline;

crocr_set_routemap: ROUTEMAP route_map_name newline;

crocr_set_status: STATUS enable_or_disable newline;

// An area ID, either as an IP address or as a 32-bit integer
ospf_area_id: str;

// 1-4294967295 Mbps
ospf_ref_bandwidth: str;

// 0-4294967295
ospf_network_id: str;

// 1-65535
ospf_interval: str;

// 0-65535
ospf_cost: str;

// 0-16777214
ospf_metric: str;

// 1-2
ospf_metric_type: str;

// Up to 35 characters
ospf_interface_name: str;

ospf_redist_protocol: str;
