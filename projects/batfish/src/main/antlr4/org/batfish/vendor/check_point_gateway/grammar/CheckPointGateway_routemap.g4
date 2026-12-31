parser grammar CheckPointGateway_routemap;

import CheckPointGateway_common;

options {
    tokenVocab = CheckPointGatewayLexer;
}

s_routemap: ROUTEMAP name = word (OFF | sr_id);

sr_id: ID uint16 (on_or_off | sr_action_type | sr_match | sr_action);

sr_action_type: ALLOW | RESTRICT | INACTIVE;

sr_match: MATCH (srm_interface | srm_protocol | srm_unsupported);

srm_interface: INTERFACE interface_name on_or_off;

srm_protocol: PROTOCOL (srm_protocol_name | UNSUPPORTED);

srm_protocol_name: AGGREGATE | BGP | DIRECT | OSPF2 | OSPF2ASE | RIP | STATIC;

srm_unsupported: UNSUPPORTED;

// "set routemap ... action ...", which changes attributes of the matched routes
sr_action: ACTION;
