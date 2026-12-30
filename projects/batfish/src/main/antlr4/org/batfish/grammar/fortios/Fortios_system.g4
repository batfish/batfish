parser grammar Fortios_system;

options {
  tokenVocab = FortiosLexer;
}

c_system: SYSTEM (
  cs_global
  | cs_interface
  | cs_replacemsg
  | cs_sdwan
  | cs_zone
  | IGNORED_CONFIG_BLOCK
);

cs_global: GLOBAL newline csg*;

cs_sdwan: SDWAN newline csd*;

csd: csd_set | csd_config;

csd_set: SET csd_set_status;

csd_set_status: STATUS enabled = enable_or_disable newline;

csd_config: CONFIG (csd_zone | csd_members | IGNORED_CONFIG_BLOCK) END NEWLINE;

csd_zone: ZONE newline csdz_edit*;

csdz_edit: EDIT zone_name newline csdze* NEXT newline;

// These affect only SD-WAN rules, which are not modeled
csdze: SET (MINIMUM_SLA_MEET_MEMBERS | SERVICE_SLA_TIE_BREAK) null_rest_of_line;

csd_members: MEMBERS newline csdm_edit*;

csdm_edit: EDIT member_num newline csdme* NEXT newline;

csdme: SET csdm_set_singletons;

csdm_set_singletons:
    csdm_set_gateway
    | csdm_set_interface
    | csdm_set_status
    | csdm_set_zone
;

csdm_set_gateway: GATEWAY gateway = ip_address newline;

csdm_set_interface: INTERFACE iface = interface_name newline;

csdm_set_status: STATUS enabled = enable_or_disable newline;

csdm_set_zone: ZONE zone = zone_name newline;

// 0-512
member_num: str;


csg: csg_set;

csg_set: SET csg_hostname;

csg_hostname: HOSTNAME host=device_hostname newline;

// [A-Za-z0-9_-]
device_hostname: str;

cs_replacemsg: REPLACEMSG major_type=replacemsg_major_type minor_type=replacemsg_minor_type newline csr*;

replacemsg_major_type:
  ADMIN
  | ALERTMAIL
  | AUTH
  | FORTIGUARD_WF
  | FTP
  | HTTP
  | ICAP
  | MAIL
  | NAC_QUAR
  | SPAM
  | SSLVPN
  | TRAFFIC_QUOTA
  | UTM
  | WEBPROXY
;

replacemsg_minor_type:
/* TODO: something smarter. Enumerating the minor types is complicated by the fact that in show
         output they appear in quotes, but need not be entered that way. */
  word;

csr: csr_set | csr_unset;

csr_set: SET csr_set_buffer;

csr_set_buffer: BUFFER buffer=str newline;

csr_unset: UNSET csr_unset_buffer;

csr_unset_buffer: BUFFER newline;
