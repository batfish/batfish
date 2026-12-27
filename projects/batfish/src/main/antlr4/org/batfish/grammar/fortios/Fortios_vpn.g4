parser grammar Fortios_vpn;

options {
  tokenVocab = FortiosLexer;
}

c_vpn: VPN IPSEC cvi_phase1_interface;

cvi_phase1_interface: PHASE1_INTERFACE newline cvip1_edit*;

cvip1_edit: EDIT interface_name newline cvip1e* NEXT newline;

cvip1e: SET cvip1_set_remote_gw;

cvip1_set_remote_gw: REMOTE_GW gateway = ip_address newline;
