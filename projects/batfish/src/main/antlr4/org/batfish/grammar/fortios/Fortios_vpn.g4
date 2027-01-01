parser grammar Fortios_vpn;

options {
  tokenVocab = FortiosLexer;
}

c_vpn: VPN IPSEC (cvi_phase1_interface | cvi_phase2_interface);

cvi_phase1_interface: PHASE1_INTERFACE newline cvip1_edit*;

cvip1_edit: EDIT interface_name newline cvip1e* NEXT newline;

cvip1e: SET cvip1_set_singletons;

cvip1_set_singletons
:
    cvip1_set_dhgrp
    | cvip1_set_interface
    | cvip1_set_local_gw
    | cvip1_set_proposal
    | cvip1_set_psksecret
    | cvip1_set_remote_gw
    | cvip1_set_type
;

cvip1_set_dhgrp: DHGRP groups += uint8+ newline;

cvip1_set_interface: INTERFACE iface = interface_name newline;

cvip1_set_local_gw: LOCAL_GW gateway = ip_address newline;

cvip1_set_proposal: PROPOSAL proposals += str+ newline;

// show output is "*" or "ENC <ciphertext>"
cvip1_set_psksecret: PSKSECRET values += str+ newline;

cvip1_set_remote_gw: REMOTE_GW gateway = ip_address newline;

cvip1_set_type: TYPE type = ipsec_phase1_type newline;

ipsec_phase1_type: DDNS | DYNAMIC | STATIC;

cvi_phase2_interface: PHASE2_INTERFACE newline cvip2_edit*;

cvip2_edit: EDIT ipsec_phase2_name newline cvip2e* NEXT newline;

// Up to 35 characters
ipsec_phase2_name: str;

cvip2e: SET cvip2_set_singletons;

cvip2_set_singletons
:
    cvip2_set_dhgrp
    | cvip2_set_dst_subnet
    | cvip2_set_encapsulation
    | cvip2_set_pfs
    | cvip2_set_phase1name
    | cvip2_set_proposal
    | cvip2_set_src_subnet
;

cvip2_set_dhgrp: DHGRP groups += uint8+ newline;

cvip2_set_dst_subnet: DST_SUBNET subnet = ip_address_with_mask_or_prefix newline;

cvip2_set_encapsulation: ENCAPSULATION encap = ipsec_encapsulation newline;

ipsec_encapsulation: TRANSPORT_MODE | TUNNEL_MODE;

cvip2_set_pfs: PFS value = enable_or_disable newline;

cvip2_set_phase1name: PHASE1NAME name = interface_name newline;

cvip2_set_proposal: PROPOSAL proposals += str+ newline;

cvip2_set_src_subnet: SRC_SUBNET subnet = ip_address_with_mask_or_prefix newline;
