lexer grammar FastpathLexer;

options {
  superClass = 'FastpathBaseLexer';
}

tokens {
  DEFAULT,
  QUOTED_TEXT,
  REMAINDER,
  SECRET,
  WORD
}

AAA: 'aaa';

ACCOUNTING: 'accounting';

AGING: 'aging';

ALERT: 'alert';

AUTHENTICATION: 'authentication';

AUTHORIZATION: 'authorization';

BGP: 'bgp';

BROADCAST: 'broadcast';

BUFFERED: 'buffered';

CHARACTER_CLASSES: 'character-classes';

CLI_COMMAND: 'cli-command';

CLIENT: 'client';

COMMANDS
:
  'commands'
  {
    if (lastTokenType() == AUTHORIZATION || lastTokenType() == ACCOUNTING) {
      pushMode(M_AaaListName);
    }
  }
;

CONSECUTIVE_CHARACTERS: 'consecutive-characters';

CONSOLE: 'console';

CRITICAL: 'critical';

DEBUG: 'debug';

DENY: 'deny';

DNS: 'dns';

DOMAIN: 'domain';

DOT1X
:
  'dot1x'
  {
    if (lastTokenType() == ACCOUNTING || lastTokenType() == AUTHENTICATION) {
      pushMode(M_AaaListName);
    }
  }
;

EMAIL
:
  'email' -> pushMode ( M_Remainder )
;

EMERGENCY: 'emergency';

ENABLE
:
  'enable'
  {
    if (lastTokenType() == AUTHENTICATION) {
      pushMode(M_AaaListName);
    }
  }
;

ENCRYPTED: 'encrypted';

ERROR: 'error';

EXCLUDE_KEYWORD: 'exclude-keyword' -> pushMode ( M_Word );

EXEC
:
  'exec'
  {
    if (lastTokenType() == AUTHORIZATION || lastTokenType() == ACCOUNTING) {
      pushMode(M_AaaListName);
    }
  }
;

EXECUTE: 'execute';

EXIT: 'exit';

HISTORY: 'history';

HOST
:
  'host'
  {
    // `logging host <host>` / `tacacs-server host <host>`: the host (quoted, IP, or bare word)
    // follows in M_HostValue. `ip host ...` is consumed as a null rest-of-line in DEFAULT mode.
    if (lastTokenType() == LOGGING || lastTokenType() == TACACS_SERVER) {
      pushMode(M_HostValue);
    }
  }
;

HOSTNAME
:
  'hostname' -> pushMode ( M_Word )
;

IAS: 'ias';

IAS_USER: 'ias-user';

INFO: 'info';

IP: 'ip';

IPV4: 'ipv4';

IPV6: 'ipv6';

KEY
:
  'key' -> pushMode ( M_Key )
;

KEYSTRING: 'keystring';

LEVEL: 'level';

LINE: 'line';

LIST: 'list';

LOCAL: 'local';

LOCK_OUT: 'lock-out';

LOGGING: 'logging';

LOGIN
:
  'login'
  {
    if (lastTokenType() == AUTHENTICATION) {
      pushMode(M_AaaListName);
    }
  }
;

LOOKUP: 'lookup';

LOOPBACK: 'loopback';

LOWERCASE_LETTERS: 'lowercase-letters';

MAXIMUM: 'maximum';

MIN_LENGTH: 'min-length';

MINIMUM: 'minimum';

MODE: 'mode';

NAME
:
  'name'
  {
    // `ip domain name <value>`: the domain follows in M_Word (quoted or bare word). Other uses
    // (`ip name server`, `ip name source-interface`) are followed by keywords in DEFAULT mode.
    if (lastTokenType() == DOMAIN) {
      pushMode(M_Word);
    }
  }
;

NO: 'no';

NONE: 'none';

NOPASSWORD: 'nopassword';

NOTICE: 'notice';

NUMERIC_CHARACTERS: 'numeric-characters';

OSPF: 'ospf';

OVERRIDE_COMPLEXITY_CHECK: 'override-complexity-check';

PASSWORD
:
  'password'
  {
    if (lastTokenType() == NEWLINE) {
      pushMode(M_Remainder);
    } else {
      pushMode(M_Secret);
    }
  }
;

PASSWORDS: 'passwords';

PERSISTENT: 'persistent';

POLL_INTERVAL: 'poll-interval';

POLL_RETRY: 'poll-retry';

PORT: 'port';

PRIORITY: 'priority';

PROMPT
:
  'prompt' -> pushMode ( M_Word )
;

RADIUS: 'radius';

READ: 'read';

RECONFIGURE: 'reconfigure';

REMOVE: 'remove';

REPEATED_CHARACTERS: 'repeated-characters';

RETRY: 'retry';

SERVER
:
  'server'
  {
    // `sntp server <host>`: the host (quoted, IP, or bare word) follows in M_HostValue.
    // `ip name server <ip>...` is followed by bare IP addresses in DEFAULT mode.
    if (lastTokenType() == SNTP) {
      pushMode(M_HostValue);
    }
  }
;

SERVICEPORT: 'serviceport';

SESSION_ID
:
  'session-id' -> pushMode ( M_Remainder )
;

SET: 'set';

SNTP: 'sntp';

SOURCE_INTERFACE: 'source-interface';

SPECIAL_CHARACTERS: 'special-characters';

START_STOP: 'start-stop';

STATUS
:
  'status' -> pushMode ( M_Remainder )
;

STOP_ONLY: 'stop-only';

STRENGTH: 'strength';

STRENGTH_CHECK: 'strength-check';

SYSLOG: 'syslog';

TACACS: 'tacacs';

TACACS_SERVER: 'tacacs-server';

TASK: 'task';

TASKGROUP
:
  'taskgroup' -> pushMode ( M_Word )
;

TELNET: 'telnet';

TIMEOUT: 'timeout';

TRAPS: 'traps';

TUNNEL: 'tunnel';

UNICAST: 'unicast';

UNLOCK: 'unlock';

UPPERCASE_LETTERS: 'uppercase-letters';

USERGROUP
:
  'usergroup' -> pushMode ( M_Word )
;

USERNAME
:
  'username' -> pushMode ( M_Word )
;

VLAN: 'vlan';

WARNING: 'warning';

WRAP: 'wrap';

WRITE: 'write';

// Other Tokens

COMMENT_LINE
:
  (
    F_Whitespace
  )* '!'
  {lastTokenType() == NEWLINE || lastTokenType() == -1}?

  F_NonNewlineChar*
  (
    F_Newline
    | EOF
  ) -> channel ( HIDDEN )
;

DOUBLE_QUOTE
:
  '"' -> pushMode ( M_DoubleQuote )
;

FORWARD_SLASH: '/';

IP_ADDRESS
:
  F_IpAddress
;

NEWLINE
:
  F_Newline
;

UINT8
:
  F_Uint8
;

UINT16
:
  F_Uint16
;

UINT32
:
  F_Uint32
;

WS
:
  F_Whitespace+ -> channel ( HIDDEN )
;

// Fragments

fragment
F_Digit
:
  [0-9]
;

fragment
F_PositiveDigit
:
  [1-9]
;

fragment
F_FiveDigits
:
  F_Digit F_Digit F_Digit F_Digit F_Digit
;

fragment
F_IpAddress
:
  F_Uint8 '.' F_Uint8 '.' F_Uint8 '.' F_Uint8
;

fragment
F_Uint8
:
// 0-255
  F_Digit
  | F_PositiveDigit F_Digit
  | '1' F_Digit F_Digit
  | '2' [0-4] F_Digit
  | '25' [0-5]
;

fragment
F_Uint16
:
// 0-65535
  F_Digit
  | F_PositiveDigit F_Digit F_Digit? F_Digit?
  | [1-5] F_Digit F_Digit F_Digit F_Digit
  | '6' [0-4] F_Digit F_Digit F_Digit
  | '65' [0-4] F_Digit F_Digit
  | '655' [0-2] F_Digit
  | '6553' [0-5]
;

fragment
F_Uint32
:
// 0-4294967295
  F_Digit
  | F_PositiveDigit F_Digit F_Digit? F_Digit? F_Digit? F_Digit? F_Digit? F_Digit? F_Digit?
  | [1-3] F_Digit F_Digit F_Digit F_Digit F_FiveDigits
  | '4' [0-1] F_Digit F_Digit F_Digit F_FiveDigits
  | '42' [0-8] F_Digit F_Digit F_FiveDigits
  | '429' [0-3] F_Digit F_FiveDigits
  | '4294' [0-8] F_FiveDigits
  | '42949' [0-5] F_Digit F_Digit F_Digit F_Digit
  | '429496' [0-6] F_Digit F_Digit F_Digit
  | '4294967' [0-1] F_Digit F_Digit
  | '42949672' [0-8] F_Digit
  | '429496729' [0-5]
;

fragment
F_Newline
:
  F_NewlineChar ( F_Whitespace* F_NewlineChar+ )*
;

fragment
F_NewlineChar
:
  '\r' '\n'?
  | '\n'
;

fragment
F_NonNewlineChar
:
  ~[\r\n]
;

fragment
F_NonWhitespaceChar
:
  ~[ \t\u000C\r\n]
;

fragment
F_Whitespace
:
  [ \t\u000C]
;

fragment
F_Word
:
  F_WordChar+
;

fragment
F_WordChar
:
  [0-9A-Za-z!@#$%^&*()_=+.;:{}/<>]
  | '-'
;

fragment
F_EscapedDoubleQuote
:
  '\\"'
;

mode M_DoubleQuote;

M_DoubleQuote_DOUBLE_QUOTE
:
  '"' -> type ( DOUBLE_QUOTE ) , popMode
;

M_DoubleQuote_NEWLINE
:
  F_Newline -> type ( NEWLINE ) , popMode
;

M_DoubleQuote_QUOTED_TEXT
:
  ( F_EscapedDoubleQuote | ~["\r\n] )+ -> type ( QUOTED_TEXT )
;

mode M_Word;

M_Word_DOUBLE_QUOTE
:
  '"' -> type ( DOUBLE_QUOTE ) , mode ( M_DoubleQuote )
;

M_Word_WORD
:
  F_Word -> type ( WORD ) , popMode
;

M_Word_NEWLINE
:
  F_Newline -> type ( NEWLINE ) , popMode
;

M_Word_WS
:
  F_Whitespace+ -> channel ( HIDDEN )
;

mode M_Remainder;

M_Remainder_REMAINDER
:
  F_NonNewlineChar+ -> type ( REMAINDER )
;

M_Remainder_NEWLINE
:
  F_Newline -> type ( NEWLINE ) , popMode
;

// Host value for `sntp server` / `logging host` / `tacacs-server host`: a quoted string, a bare IP,
// or a bare word (hostname). The keyword alternatives that can appear in this position instead of
// a host are recognized explicitly so they route to their own parser rules: `status` (sntp
// operational leakage) and `reconfigure`/`remove` (logging host maintenance). Emits exactly one
// token then returns to DEFAULT so any trailing tokens (priority/version/port, address-type,
// severity) lex normally.
mode M_HostValue;

M_HostValue_STATUS
:
  'status' -> type ( STATUS ) , mode ( M_Remainder )
;

M_HostValue_RECONFIGURE
:
  'reconfigure' -> type ( RECONFIGURE ) , popMode
;

M_HostValue_REMOVE
:
  'remove' -> type ( REMOVE ) , popMode
;

M_HostValue_DOUBLE_QUOTE
:
  '"' -> type ( DOUBLE_QUOTE ) , mode ( M_DoubleQuote )
;

M_HostValue_IP_ADDRESS
:
  F_IpAddress -> type ( IP_ADDRESS ) , popMode
;

M_HostValue_WORD
:
  F_Word -> type ( WORD ) , popMode
;

M_HostValue_WS
:
  F_Whitespace+ -> channel ( HIDDEN )
;

M_HostValue_NEWLINE
:
  F_Newline -> type ( NEWLINE ) , popMode
;

mode M_AaaListName;

M_AaaListName_DEFAULT
:
  'default' -> type ( DEFAULT ) , popMode
;

M_AaaListName_DOUBLE_QUOTE
:
  '"' -> type ( DOUBLE_QUOTE ) , mode ( M_DoubleQuote )
;

M_AaaListName_WORD
:
  F_Word -> type ( WORD ) , popMode
;

M_AaaListName_WS
:
  F_Whitespace+ -> channel ( HIDDEN )
;

M_AaaListName_NEWLINE
:
  F_Newline -> type ( NEWLINE ) , popMode
;

mode M_Key;

M_Key_ENCRYPTED
:
  'encrypted' -> type ( ENCRYPTED )
;

M_Key_DOUBLE_QUOTE
:
  '"' -> type ( DOUBLE_QUOTE ) , mode ( M_DoubleQuote )
;

M_Key_WORD
:
  F_Word -> type ( WORD ) , popMode
;

M_Key_WS
:
  F_Whitespace+ -> channel ( HIDDEN )
;

M_Key_NEWLINE
:
  F_Newline -> type ( NEWLINE ) , popMode
;

mode M_Secret;

M_Secret_SECRET
:
  F_NonWhitespaceChar+ -> type ( SECRET ) , popMode
;

M_Secret_WS
:
  F_Whitespace+ -> channel ( HIDDEN )
;

M_Secret_NEWLINE
:
  F_Newline -> type ( NEWLINE ) , popMode
;
