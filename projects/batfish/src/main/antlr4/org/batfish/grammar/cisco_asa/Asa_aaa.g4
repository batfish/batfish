parser grammar Asa_aaa;

import Asa_common;

options {
   tokenVocab = AsaLexer;
}

no_aaa_server
:
   NO AAA_SERVER null_rest_of_line
;

s_aaa_server
:
   AAA_SERVER group = variable
   (
      aaas_host
      | aaas_protocol
   )
;

aaas_host
:
   (
      PAREN_LEFT nameif = variable PAREN_RIGHT
   )? HOST host = variable null_rest_of_line
   (
      aaash_key
      | aaash_null
      | aaash_timeout
   )*
;

aaash_key
:
   // Do not consume a following `key chain` stanza.
   KEY ~( CHAIN | NEWLINE ) ~NEWLINE* NEWLINE
;

aaash_null
:
   (
      ACCOUNTING_PORT
      | AUTHENTICATION_PORT
      | LDAP_ATTRIBUTE_MAP
      | LDAP_BASE_DN
      | LDAP_GROUP_BASE_DN
      | LDAP_LOGIN_DN
      | LDAP_LOGIN_PASSWORD
      | LDAP_NAMING_ATTRIBUTE
      | LDAP_OVER_SSL
      | LDAP_SCOPE
      | MSCHAPV2_CAPABLE
      | RADIUS_COMMON_PW
      | RETRY_INTERVAL
      | SERVER_PORT
      | SERVER_TYPE
   ) null_rest_of_line
;

aaash_timeout
:
   // Do not consume a following global `timeout <name> <time>` command.
   TIMEOUT dec NEWLINE
;

aaas_protocol
:
   PROTOCOL type = variable NEWLINE aaasp_null*
;

aaasp_null
:
   (
      ACCOUNTING_MODE
      | DYNAMIC_AUTHORIZATION
      | INTERIM_ACCOUNTING_UPDATE
      | MAX_FAILED_ATTEMPTS
      | MERGE_DACL
      | REACTIVATION_MODE
   ) null_rest_of_line
;
