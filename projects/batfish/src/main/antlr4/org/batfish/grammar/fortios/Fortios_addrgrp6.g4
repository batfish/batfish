parser grammar Fortios_addrgrp6;

options {
  tokenVocab = FortiosLexer;
}

cf_addrgrp6: ADDRGRP6 newline cfaddrgrp6*;

cfaddrgrp6: cfaddrgrp6_edit | cfaddrgrp6_rename;

cfaddrgrp6_rename: RENAME current_name = address_name TO new_name = address_name newline;

cfaddrgrp6_edit: EDIT address_name newline cfaddrgrp6e* NEXT newline;

cfaddrgrp6e
:
    cfaddrgrp6_set
    | cfaddrgrp6_select
    | cfaddrgrp6_append
    | cfa6_config_tagging
;

cfaddrgrp6_set: SET (cfaddrgrp6_set_singletons | cfaddrgrp6_set_lists);

cfaddrgrp6_select: SELECT cfaddrgrp6_set_lists;

cfaddrgrp6_set_singletons:
    cfaddrgrp6_set_comment
    | cfaddrgrp6_set_exclude
    | cfaddrgrp6_set_fabric_object
    | cfaddrgrp6_set_null
;

cfaddrgrp6_set_comment: COMMENT comment = str newline;

cfaddrgrp6_set_exclude: EXCLUDE exclude = enable_or_disable newline;

cfaddrgrp6_set_fabric_object: FABRIC_OBJECT value = enable_or_disable newline;

// Cosmetic/non-functional attributes
cfaddrgrp6_set_null:
    (
        COLOR
        | UUID
    ) null_rest_of_line
;

cfaddrgrp6_set_lists
:
    cfaddrgrp6_set_exclude_member
    | cfaddrgrp6_set_member
;

cfaddrgrp6_set_exclude_member: EXCLUDE_MEMBER address_names newline;

cfaddrgrp6_set_member: MEMBER address_names newline;

cfaddrgrp6_append: APPEND cfaddrgrp6_append_lists;

cfaddrgrp6_append_lists
:
    cfaddrgrp6_append_exclude_member
    | cfaddrgrp6_append_member
;

cfaddrgrp6_append_exclude_member: EXCLUDE_MEMBER address_names newline;

cfaddrgrp6_append_member: MEMBER address_names newline;
