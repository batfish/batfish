parser grammar CheckPointGateway_bgp;

options {
    tokenVocab = CheckPointGatewayLexer;
}

s_as: AS as_number;

// 1-4294967295
as_number: uint32;

s_router_id: ROUTER_ID (DEFAULT | ip_address);

s_bgp: BGP (sb_external | sb_internal);

sb_external: EXTERNAL REMOTE_AS as_number (on_or_off | sb_peer | sb_routemap);

sb_internal: INTERNAL (on_or_off | sb_peer | sb_routemap | sbi_interface | sbi_protocol);

sb_peer: PEER ip_address (on_or_off | sbp_route_refresh);

sbp_route_refresh: ROUTE_REFRESH on_or_off;

sb_routemap: (EXPORT_ROUTEMAP | IMPORT_ROUTEMAP) name = word PREFERENCE uint32 on_or_off;

sbi_interface: INTERFACE interface_name on_or_off;

sbi_protocol: PROTOCOL ALL on_or_off;
