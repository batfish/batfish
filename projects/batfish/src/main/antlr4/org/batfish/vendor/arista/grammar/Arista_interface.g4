parser grammar Arista_interface;

options {
   tokenVocab = AristaLexer;
}

if_ip_virtual_router
:
   VIRTUAL_ROUTER ADDRESS addr = ip_prefix_default_32 NEWLINE
;
