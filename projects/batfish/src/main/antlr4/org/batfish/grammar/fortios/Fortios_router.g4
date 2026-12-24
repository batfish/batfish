parser grammar Fortios_router;

options {
  tokenVocab = FortiosLexer;
}

c_router: ROUTER (
    cr_access_list
    | cr_bgp
    | cr_ospf
    | cr_prefix_list
    | cr_route_map
    | cr_static
);
