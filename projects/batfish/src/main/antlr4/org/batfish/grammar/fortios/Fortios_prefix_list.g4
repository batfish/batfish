parser grammar Fortios_prefix_list;

options {
  tokenVocab = FortiosLexer;
}

cr_prefix_list: PREFIX_LIST newline crpl_edit*;

crpl_edit: EDIT prefix_list_name newline crple* NEXT newline;

crple: crple_set | crple_config;

crple_set: SET crple_set_comments;

crple_set_comments: COMMENTS comment = str newline;

crple_config: CONFIG crplec_rule;

crplec_rule: RULE newline crplecr_edit* END newline;

crplecr_edit: EDIT prefix_list_rule_number newline crplecre* NEXT newline;

crplecre: crplecre_set | crplecre_unset;

crplecre_set
:
    SET (
        crplecre_set_action
        | crplecre_set_ge
        | crplecre_set_le
        | crplecre_set_prefix
    )
;

crplecre_set_action: ACTION prefix_list_action newline;

crplecre_set_ge: GE prefix_list_length newline;

crplecre_set_le: LE prefix_list_length newline;

crplecre_set_prefix: PREFIX (ip_address_with_mask_or_prefix | ANY) newline;

crplecre_unset
:
    UNSET (
        crplecre_unset_ge
        | crplecre_unset_le
    )
;

crplecre_unset_ge: GE newline;

crplecre_unset_le: LE newline;

prefix_list_action: permit_or_deny;

// 0-32
prefix_list_length: uint8;

// 0-4294967295
prefix_list_rule_number: str;
