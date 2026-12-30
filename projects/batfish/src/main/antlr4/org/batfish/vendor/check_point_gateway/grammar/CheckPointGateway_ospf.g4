parser grammar CheckPointGateway_ospf;

options {
    tokenVocab = CheckPointGatewayLexer;
}

s_ospf: OSPF INSTANCE DEFAULT (so_area | so_interface);

so_area: AREA ospf_area on_or_off;

so_interface: INTERFACE interface_name (soi_area | soi_priority);

soi_area: AREA ospf_area on_or_off;

soi_priority: PRIORITY uint8;

ospf_area: BACKBONE | ip_address | uint32;
