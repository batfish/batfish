parser grammar Fortios_firewall;

options {
  tokenVocab = FortiosLexer;
}

c_firewall: FIREWALL (
  cf_address
  | cf_address6
  | cf_addrgrp
  | cf_addrgrp6
  | cf_internet_service_name
  | cf_policy
  | cf_service
  | cf_vip
  | IGNORED_CONFIG_BLOCK
);
