parser grammar Arista_extcommunity;

import Legacy_common;

options {
   tokenVocab = AristaLexer;
}

s_ip_extcommunity_list
:
  EXTCOMMUNITY_LIST name = WORD
  action = access_list_action
  (
    RT rts += rm_extcommunity_value
    | SOO soos += rm_extcommunity_value
  )+
  NEWLINE
;
