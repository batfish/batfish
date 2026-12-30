parser grammar JuniperParser;

options {
  superClass = 'org.batfish.grammar.BatfishParser';
  tokenVocab = JuniperLexer;
}

@members {
  /**
   * Junos ends a statement that has no ';' at the end of its line. A statement with a syntax error,
   * a non-ASCII character outside quotes, instead runs on through the next ';' or block, all of which Junos ignores.
   */
  private boolean atStatementEndingNewline() {
    org.antlr.v4.runtime.Token previous = _input.LT(-1);
    org.antlr.v4.runtime.Token next = _input.LT(1);
    return next.getLine() > previous.getLine()
        && next.getType() != SEMICOLON
        && next.getType() != OPEN_BRACE
        && next.getType() != OPEN_BRACKET
        && next.getType() != EOF
        && !isSyntaxError(previous);
  }

  /** Whether this is a word with a non-ASCII character outside quotes. */
  public static boolean isSyntaxError(org.antlr.v4.runtime.Token token) {
    if (token.getType() != WORD) {
      return false;
    }
    String text = token.getText();
    char first = text.charAt(0);
    if (first == '"' || first == '(') {
      return false;
    }
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c > 0x7F && c != 0xFEFF) {
        return true;
      }
    }
    return false;
  }
}

braced_clause
:
  OPEN_BRACE statement*
;

bracketed_clause
:
  OPEN_BRACKET word+
;

juniper_configuration
:
  (statement | extra_close_brace)+ MULTILINE_COMMENT? EOF
;

extra_close_brace: CLOSE_BRACE;

statement
:
  empty_statement
  | flat_statement
  | hierarchical_statement
;

flat_statement
:
  START_FLAT_LINE words += word+ NEWLINE
;

hierarchical_statement
:
  descriptive_comment += MULTILINE_COMMENT*
  tag* words += word ({!atStatementEndingNewline()}? words += word)*
  (
    braced_clause MULTILINE_COMMENT* close = CLOSE_BRACE
    | bracketed_clause close = CLOSE_BRACKET terminator
    | terminator
  )
;

empty_statement
:
   (
      MULTILINE_COMMENT
   )*
   SEMICOLON
;

terminator
:
  SEMICOLON
  | {_input.LA(1) == CLOSE_BRACKET || _input.LA(1) == CLOSE_BRACE}?
  | {atStatementEndingNewline()}?
;

word
:
  WORD
;

tag
:
  ACTIVE
  | DELETE
  | INACTIVE
  | PROTECT
  | REPLACE
;
