parser grammar FortiosParser;

import
  Fortios_access_list,
  Fortios_address,
  Fortios_address6,
  Fortios_addrgrp,
  Fortios_addrgrp6,
  Fortios_bgp,
  Fortios_common,
  Fortios_firewall,
  Fortios_interface,
  Fortios_internet_service_name,
  Fortios_ospf,
  Fortios_policy,
  Fortios_prefix_list,
  Fortios_route_map,
  Fortios_router,
  Fortios_service,
  Fortios_static,
  Fortios_system,
  Fortios_vip,
  Fortios_vpn,
  Fortios_zone;

options {
  superClass = 'org.batfish.grammar.fortios.parsing.FortiosBaseParser';
  tokenVocab = FortiosLexer;
}

fortios_configuration: NEWLINE? statement+ EOF;

statement: s_config | s_vdom_wrapper;

// In multi-VDOM mode, global configuration is in config global and each
// VDOM's configuration is in config vdom / edit <vdom>. The lexer marks
// those lines, so a block the parser does not recognize cannot end a VDOM
// early. Each is parsed on its own; the statements between them are
// ordinary top-level statements.
s_vdom_wrapper
:
    CONFIG (GLOBAL_WRAPPER | VDOM_WRAPPER) newline
    | svw_edit
    | VDOM_NEXT newline
    | VDOM_WRAPPER_END newline
;

svw_edit: VDOM_EDIT vdom = str newline;

s_config
:
    CONFIG (
        c_system
        | c_firewall
        | c_router
        | c_vpn
        | IGNORED_CONFIG_BLOCK
    ) END NEWLINE
;
