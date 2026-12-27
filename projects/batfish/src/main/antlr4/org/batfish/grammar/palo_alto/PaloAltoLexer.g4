lexer grammar PaloAltoLexer;

options {
  superClass = 'org.batfish.grammar.palo_alto.parsing.PaloAltoBaseLexer';
}

tokens {
  BODY,
  DOUBLE_QUOTE,
  SINGLE_QUOTE,
  WORD
}

// Keywords

ANTI_REPLAY: 'anti-replay';

ANTI_REPLAY_WINDOW: 'anti-replay-window';

AUTHENTICATION_MULTIPLE: 'authentication-multiple';

COPY_FLOW_LABEL: 'copy-flow-label';

COPY_TOS: 'copy-tos';

DPD: 'dpd';

ENABLE_GRE_ENCAPSULATION: 'enable-gre-encapsulation';

EXCHANGE_MODE: 'exchange-mode';

GLOBAL_PROTECT_GATEWAY: 'global-protect-gateway';

GLOBAL_PROTECT_SATELLITE: 'global-protect-satellite';

GLOBAL_PROTECT_SITE_TO_SITE: 'global-protect-site-to-site';

GRE: 'gre';

IKEV2_PREFERRED: 'ikev2-preferred';

LIFESIZE: 'lifesize';

LOCAL_ID: 'local-id';

MANUAL_KEY: 'manual-key';

PEER_ID: 'peer-id';

PQ_PPK: 'pq-ppk';

PROTOCOL_COMMON: 'protocol-common';

PROXY_ID: 'proxy-id';

PROXY_ID_V6: 'proxy-id-v6';

REQUIRE_COOKIE: 'require-cookie';

SDWAN_GATEWAY: 'sdwan-gateway';

TUNNEL_MONITOR: 'tunnel-monitor';

TWO_BYTE: '2-byte';

FOUR_BYTE: '4-byte';

ACCEPT_SUMMARY: 'accept-summary';

ACCESS_LIST: 'access-list';

ACTION: 'action';

ACTIVE_ACTIVE: 'active-active';

ACTIVE_ACTIVE_DEVICE_BINDING: 'active-active-device-binding';

ADD_PATH: 'add-path';

ADDRESS: 'address';

ADDRESS_FAMILY: 'address-family';

ADDRESS_FAMILY_PROFILE: 'address-family-profile';

ADDRESS_GROUP: 'address-group';

ADDRESS_PREFIX: 'address-prefix';

ADDRESS_FAMILY_IDENTIFIER: 'address-family-identifier';

ADJUST_TCP_MSS: 'adjust-tcp-mss';

ADMIN_DIST: 'admin-dist';

ADMIN_DISTS: 'admin-dists';

ADMIN_ROLE: 'admin-role';

ADVANCE_ROUTING: 'advance-routing';

ADVERTISE: 'advertise';

ADVERTISE_NETWORK: 'advertise-network';

AES_128_CBC: 'aes-128-cbc';

AES_128_GCM: 'aes-128-gcm';

AES_192_CBC: 'aes-192-cbc';

AES_256_CBC: 'aes-256-cbc';

AES_256_GCM: 'aes-256-gcm';

AFTER: 'after';

AGGREGATE: 'aggregate';

AGGREGATE_ETHERNET: 'aggregate-ethernet';

AGGREGATE_GROUP: 'aggregate-group';

AGGREGATE_MED: 'aggregate-med';

AGGREGATE_ROUTES: 'aggregate-routes';

AGGREGATED_CONFED_AS_PATH: 'aggregated-confed-as-path';

AGGREGATOR: 'aggregator';

AH: 'ah';

ALGORITHM: 'algorithm';

ALL: 'all';

ALLOW: 'allow';

ALLOW_REDIST_DEFAULT_ROUTE: 'allow-redist-default-route';

ALLOWAS_IN: 'allowas-in';

ALWAYS_ADVERTISE_NETWORK_ROUTE: 'always-advertise-network-route';

ALWAYS_COMPARE_MED: 'always-compare-med';

ANY: 'any';

APPLICATION: 'application';

APPLICATION_FILTER: 'application-filter';

APPLICATION_GROUP: 'application-group';

APPLICATION_OVERRIDE: 'application-override';

AREA: 'area';

AS_FORMAT: 'as-format';

AS_OVERRIDE: 'as-override';

AS_PATH: 'as-path';

AS_PATH_ACCESS_LIST: 'as-path-access-list';

ASPATH_EXCLUDE: 'aspath-exclude';

ASPATH_PREPEND: 'aspath-prepend';

ATOMIC_AGGREGATE: 'atomic-aggregate';

AUTH: 'auth';

AUTH_PROFILE: 'auth-profile';

AUTHENTICATION: 'authentication';

AUTHENTICATION_PROFILE: 'authentication-profile';

AUTHENTICATION_TYPE: 'authentication-type';

AUTO: 'auto';

AUTO_KEY: 'auto-key';

BACKDOOR: 'backdoor';

BEFORE: 'before';

BFD: 'bfd';

BGP: 'bgp';

BGP_ENTRY: 'bgp-entry';

BGP_EXTERNAL: 'bgp-external';

BGP_INTERNAL: 'bgp-internal';

BGP_LOCAL: 'bgp-local';

BOTH: 'both';

BOTNET: 'botnet';

BOTTOM: 'bottom';

BROADCAST: 'broadcast';

BSD
:
    [Bb][Ss][Dd]
;

CATEGORY: 'category';

CERTIFICATE: 'certificate';

CERTIFICATE_PROFILE: 'certificate-profile';

CLIENT: 'client';

COLOR: 'color';

COMMENT: 'comment';

COMMENTS: 'comments';

COMMUNITY: 'community';

CONDITIONAL_ADVERTISEMENT: 'conditional-advertisement';

CONFEDERATION_MEMBER_AS: 'confederation-member-as';

CONNECT: 'connect';

CONNECTED: 'connected';

CONNECTED_STATIC: 'connected-static';

CONFIG: 'config';

CONNECTION_OPTIONS: 'connection-options';

CONTENT_PREVIEW: 'content-preview';

CRYPTO_PROFILES: 'crypto-profiles';

CUSTOM_URL_CATEGORY: 'custom-url-category';

DAMPENING_PROFILE: 'dampening-profile';

DATA_FILTERING: 'data-filtering';

DATA_OBJECTS: 'data-objects';

DAYS: 'days';

DEAD_COUNTS: 'dead-counts';

DECRYPTION: 'decryption';

DEFAULT: 'default';

DEFAULT_GATEWAY: 'default-gateway';

DEFAULT_LOCAL_PREFERENCE: 'default-local-preference';

DEFAULT_ORIGINATE: 'default-originate';

DEFAULT_ORIGINATE_MAP: 'default-originate-map';

DEFAULT_ROUTE: 'default-route';

DELETE: 'delete';

DENY: 'deny';

DES: 'des';

DESCRIPTION
:
    'description' -> pushMode(M_Value)
;

DESTINATION: 'destination';

DESTINATION_HIP: 'destination-hip';

DESTINATION_TRANSLATION: 'destination-translation';

DETERMINISTIC_MED_COMPARISON: 'deterministic-med-comparison';

DEVICES: 'devices';

DEVICE_GROUP: 'device-group';

DEVICE_ID: 'device-id';

DEVICECONFIG: 'deviceconfig';

DH_GROUP: 'dh-group';

DISABLE: 'disable';

DISABLED: 'disabled';

DISCARD: 'discard';

DISPLAY_NAME: 'display-name';

DISTRIBUTE_LIST: 'distribute-list';

DNS: 'dns';

DNS_SETTING: 'dns-setting';

DOMAIN: 'domain';

DOS_PROTECTION: 'dos-protection';

DOWN: 'down';

DROP: 'drop';

DYNAMIC: 'dynamic';

DYNAMIC_IP_AND_PORT: 'dynamic-ip-and-port';

EBGP: 'ebgp';

ECMP: 'ecmp';

ECMP_MULTI_AS: 'ecmp-multi-as';

EGP: 'egp';

ENABLE: 'enable';

ENABLE_MP_BGP: 'enable-mp-bgp';

ENABLE_SENDER_SIDE_LOOP_DETECTION: 'enable-sender-side-loop-detection';

ENCRYPTION: 'encryption';

ENFORCE_FIRST_AS: 'enforce-first-as';

ENTRY: 'entry';

ESP: 'esp';

EVASIVE: 'evasive';

EXACT: 'exact';

EXCESSIVE_BANDWIDTH_USE: 'excessive-bandwidth-use';

EXPORT: 'export';

EXPORT_NEXTHOP: 'export-nexthop';

EXT_1: 'ext-1';

EXT_2: 'ext-2';

EXTENDED_COMMUNITY: 'extended-community';

EXTERNAL: 'external';

EXTERNAL_LIST: 'external-list';

ETHERNET: 'ethernet';

FACILITY: 'facility';

FAILURE_CONDITION: 'failure-condition';

FAST_EXTERNAL_FAILOVER: 'fast-external-failover';

FILE_BLOCKING: 'file-blocking';

FILTER: 'filter';

FILTER_LIST: 'filter-list';

FILTERING_PROFILE: 'filtering-profile';

FILTERS: 'filters';

FLOATING_IP: 'floating-ip';

FORMAT: 'format';

FQDN: 'fqdn';

FROM: 'from';

FROM_PEER: 'from-peer';

FULL: 'full';

GATEWAY: 'gateway';

GLOBAL_BFD: 'global-bfd';

GLOBAL_PROTECT_APP_CRYPTO_PROFILES: 'global-protect-app-crypto-profiles';

GR_DELAY: 'gr-delay';

GRACEFUL_RESTART: 'graceful-restart';

GRACEFUL_SHUTDOWN: 'graceful-shutdown';

GREATER_THAN_OR_EQUAL: 'greater-than-or-equal';

GROUP: 'group';

GROUP1: 'group1';

GROUP2: 'group2';

GROUP5: 'group5';

GROUP14: 'group14';

GROUP15: 'group15';

GROUP16: 'group16';

GROUP19: 'group19';

GROUP20: 'group20';

GROUP21: 'group21';

GROUP_ID: 'group-id';

GTP: 'gtp';

HALF: 'half';

HA: 'ha';

HAS_KNOWN_VULNERABILITIES: 'has-known-vulnerabilities';

HASH: 'hash';

HELLO_INTERVAL: 'hello-interval';

HELPER_ENABLE: 'helper-enable';

HIGH_AVAILABILITY: 'high-availability';

HIP_OBJECTS: 'hip-objects';

HIP_PROFILES: 'hip-profiles';

HOLD_TIME:
    'hold-time'
;

HOSTNAME: 'hostname';

HOURLY: 'hourly';

HOURS: 'hours';

IBGP: 'ibgp';

ICMP: 'icmp';

IDLE_HOLD_TIME: 'idle-hold-time';

IETF
:
    [Ii][Ee][Tt][Ff]
;

IGP: 'igp';

IKE: 'ike';

IKE_CRYPTO_PROFILE: 'ike-crypto-profile';

IKE_CRYPTO_PROFILES: 'ike-crypto-profiles';

IKE_GATEWAY: 'ike-gateway';

IKEV1: 'ikev1';

IKEV2: 'ikev2';

IMPORT: 'import';

IMPORT_NEXTHOP: 'import-nexthop';

INBOUND: 'inbound';

INBOUND_NETWORK_FILTERS: 'inbound-network-filters';

INCOMING_BGP_CONNECTION: 'incoming-bgp-connection';

INCOMPLETE: 'incomplete';

INHERIT: 'inherit';

INSTALL_ROUTE: 'install-route';

INTERFACE: 'interface';

INTERZONE: 'interzone';

INTRAZONE: 'intrazone';

IP: 'ip';

IP_ADDRESS_LITERAL: 'ip-address';

IP_NETMASK: 'ip-netmask';

IP_RANGE_LITERAL: 'ip-range';

IPSEC: 'ipsec';

IPSEC_CRYPTO_PROFILE: 'ipsec-crypto-profile';

IPSEC_CRYPTO_PROFILES: 'ipsec-crypto-profiles';

IPSEC_MODE: 'ipsec-mode';

IPV4: 'ipv4';

IPV4_ENTRY: 'ipv4-entry';

IPV6: 'ipv6';

IPV6_ENTRY: 'ipv6-entry';

KEEP_ALIVE_INTERVAL: 'keep-alive-interval';

KEY: 'key';

LARGE_COMMUNITY: 'large-community';

LAYER2: 'layer2';

LAYER3: 'layer3';

LESS_THAN_OR_EQUAL: 'less-than-or-equal';

LIFETIME: 'lifetime';

LINK
:
    'link' -> pushMode ( M_Url )
;

LINK_DUPLEX: 'link-duplex';

LINK_SPEED: 'link-speed';

LINK_STATE: 'link-state';

LINK_TYPE: 'link-type';

LIST: 'list';

LLDP: 'lldp';

LOCAL_ADDRESS: 'local-address';

LOCAL_AS: 'local-as';

LOCAL_PORT: 'local-port';

LOCAL_PREFERENCE: 'local-preference';

LOCAL_RESTART_TIME: 'local-restart-time';

LOG_COLLECTOR: 'log-collector';

LOG_COLLECTOR_GROUP: 'log-collector-group';

LOG_END: 'log-end';

LOG_SETTING: 'log-setting';

LOG_SETTINGS: 'log-settings';

LOG_START: 'log-start';

LOGICAL_ROUTER: 'logical-router';

LOOPBACK: 'loopback';

MATCH: 'match';

MAX_PATH: 'max-path';

MAX_PEER_RESTART_TIME: 'max-peer-restart-time';

MAX_PREFIXES: 'max-prefixes';

MAXIMUM_PREFIX: 'maximum-prefix';

MD5: 'md5';

MED: 'med';

MESHED_CLIENT: 'meshed-client';

MIN_ROUTE_ADV_INTERVAL: 'min-route-adv-interval';

MINUTES: 'minutes';

MEMBERS: 'members';

METRIC: 'metric';

MGT_CONFIG: 'mgt-config';

MODE: 'mode';

MONITOR_DESTINATIONS: 'monitor-destinations';

MOVE: 'move';

MTU: 'mtu';

MULTICAST: 'multicast';

MULTIHOP: 'multihop';

NAT: 'nat';

NDP_PROXY: 'ndp-proxy';

NEGATE_DESTINATION: 'negate-destination';

NEGATE_SOURCE: 'negate-source';

NETMASK: 'netmask';

NETWORK: 'network';

NEXT_HOP: 'next-hop';

NEXT_LR: 'next-lr';

NEXT_VR: 'next-vr';

NEXTHOP: 'nexthop';

NO: 'no';

NO_PFS: 'no-pfs';

NO_REDIST: 'no-redist';

NON_CLIENT: 'non-client';

NONE: 'none';

NORMAL: 'normal';

NSSA: 'nssa';

NTP_SERVER_ADDRESS: 'ntp-server-address';

NTP_SERVERS: 'ntp-servers';

NULL: 'null';

OPEN_DELAY_TIME: 'open-delay-time';

ORF: 'orf';

ORIGIN: 'origin';

ORIGINAL: 'original';

ORIGINATOR_ID: 'originator-id';

OSPF: 'ospf';

OSPF_EXT: 'ospf-ext';

OSPF_INT: 'ospf-int';

OSPF_INTER: 'ospf-inter';

OSPF_INTRA: 'ospf-intra';

OSPFV3: 'ospfv3';

OSPFV3_EXT: 'ospfv3-ext';

OSPFV3_INT: 'ospfv3-int';

OSPFV3_INTER: 'ospfv3-inter';

OSPFV3_INTRA: 'ospfv3-intra';

OUTBOUND: 'outbound';

OUTBOUND_NETWORK_FILTERS: 'outbound-network-filters';

OUTGOING_BGP_CONNECTION: 'outgoing-bgp-connection';

OVERWRITE_LARGE_COMMUNITY: 'overwrite-large-community';

OVERWRITE_REGULAR_COMMUNITY: 'overwrite-regular-community';

P2P: 'p2p';

P2MP: 'p2mp';

PANORAMA: 'panorama';

PANORAMA_SERVER: 'panorama-server';

PARENT_DG: 'parent-dg';

PASSIVE: 'passive';

PASSWORD: 'password';

PATH_MONITOR: 'path-monitor';

PEER: 'peer';

PEER_ADDRESS: 'peer-address';

PEER_AS: 'peer-as';

PEER_GROUP: 'peer-group';

PEERING_TYPE: 'peering-type';

PERMIT: 'permit';

PERVASIVE: 'pervasive';

POLICY: 'policy';

PORT: 'port';

POST_RULEBASE: 'post-rulebase';

PRE_RULEBASE: 'pre-rulebase';

PRE_SHARED_KEY: 'pre-shared-key';

PREFIX: 'prefix';

PREFIX_LIST: 'prefix-list';

PRIMARY: 'primary';

PRIMARY_NTP_SERVER: 'primary-ntp-server';

PRIORITY: 'priority';

PROFILE: 'profile';

PROFILE_GROUP: 'profile-group';

PROFILES: 'profiles';

PRONE_TO_MISUSE: 'prone-to-misuse';

PROTOCOL: 'protocol';

QOS: 'qos';

READONLY: 'readonly';

RECONNECT_RETRY_INTERVAL: 'reconnect-retry-interval';

RECURRING: 'recurring';

REDIST: 'redist';

REDIST_ENTRY: 'redist-entry';

REDIST_PROFILE: 'redist-profile';

REDIST_RULES: 'redist-rules';

REDISTRIBUTION: 'redistribution';

REDISTRIBUTION_PROFILE: 'redistribution-profile';

REFLECTOR_CLIENT: 'reflector-client';

REFLECTOR_CLUSTER_ID: 'reflector-cluster-id';

REJECT_DEFAULT_ROUTE: 'reject-default-route';

REMOTE_PORT: 'remote-port';

REGEX: 'regex';

REMOVE: 'remove';

REMOVE_LARGE_COMMUNITY: 'remove-large-community';

REMOVE_PRIVATE_AS: 'remove-private-' [Aa][Ss];

REMOVE_REGULAR_COMMUNITY: 'remove-regular-community';

RESET_BOTH: 'reset-both';

RESET_CLIENT: 'reset-client';

RESET_SERVER: 'reset-server';

RESOLVE: 'resolve';

RESPONSE: 'response';

RESULT: 'result';

RETRANSMIT_INTERVAL: 'retransmit-interval';

RIB: 'rib';

RIB_FILTER: 'rib-filter';

RIP: 'rip';

RISK: 'risk';

ROUTE_MAP: 'route-map';

ROUTE_MAPS: 'route-maps';

ROUTE_REFLECTOR_CLIENT: 'route-reflector-client';

ROUTE_TABLE: 'route-table';

ROUTER_ID: 'router-id';

ROUTING_OPTIONS: 'routing-options';

ROUTING_PROFILE: 'routing-profile';

ROUTING_TABLE: 'routing-table';

RULE_TYPE: 'rule-type';

RULEBASE: 'rulebase';

RULES: 'rules';

SCTP: 'sctp';

SECONDARY: 'secondary';

SECONDARY_NTP_SERVER: 'secondary-ntp-server';

SECONDS: 'seconds';

SECRET: 'secret';

SECURITY: 'security';

SEND_COMMUNITY: 'send-community';

SERVER: 'server';

SERVER_PROFILE: 'server-profile';

SERVERS: 'servers';

SERVICE: 'service';

SERVICE_GROUP: 'service-group';

SET: 'set';

SET_ORIGIN: 'set-origin';

SETTING: 'setting';

SHA1: 'sha1';

SHA256: 'sha256';

SHA384: 'sha384';

SHA512: 'sha512';

SHARED: 'shared';

SHARED_GATEWAY: 'shared-gateway';

SOFT_RECONFIG_WITH_STORED_INFO: 'soft-reconfig-with-stored-info';

SOFT_RESET_WITH_STORED_INFO: 'soft-reset-with-stored-info';

SOURCE: 'source';

SOURCE_HIP: 'source-hip';

SOURCE_PORT: 'source-port';

SOURCE_TRANSLATION: 'source-translation';

SOURCE_USER: 'source-user';

SPYWARE: 'spyware';

SSL
:
    [Ss][Ss][Ll]
;

STALE_ROUTE_TIME: 'stale-route-time';

STATIC: 'static';

STATIC_IPV6: 'static-ipv6';

STATIC_ROUTE: 'static-route';

STRICT_LSA_CHECKING: 'strict-LSA-checking';

STRICT_SOURCE_PATH: 'strict-source-path';

STUB: 'stub';

SUBCATEGORY: 'subcategory';

SUBSEQUENT_ADDRESS_FAMILY_IDENTIFIER: 'subsequent-address-family-identifier';

SYMMETRIC_RETURN: 'symmetric-return';

SYSLOG: 'syslog';

SYSTEM: 'system';

TAG: 'tag';

TAP: 'tap';

TARGET: 'target';

TCP
:
    [Tt][Cc][Pp]
;

TECHNOLOGY: 'technology';

TEMPLATE: 'template';

TEMPLATES: 'templates';

TEMPLATE_STACK: 'template-stack';

THREE_DES: '3des';

TIMER_PROFILE: 'timer-profile';

TIMERS: 'timers';

TIMEZONE: 'timezone';

TO: 'to';

TOP: 'top';

TRANSFERS_FILES: 'transfers-files';

TRANSIT_DELAY: 'transit-delay';

TRANSLATED_ADDRESS: 'translated-address';

TRANSLATED_PORT: 'translated-port';

TRANSPORT: 'transport';

TUNNEL: 'tunnel';

TUNNEL_INTERFACE: 'tunnel-interface';

TUNNELS_OTHER_APPS: 'tunnels-other-apps';

TYPE: 'type';

UDP
:
    [Uu][Dd][Pp]
;

UNICAST: 'unicast';

UNITS: 'units';

UNIVERSAL: 'universal';

UNSUPPRESS_MAP: 'unsuppress-map';

UP: 'up';

UPDATE: 'update';

UPDATE_SCHEDULE: 'update-schedule';

UPDATE_SERVER: 'update-server';

URL: 'url';

URL_FILTERING: 'url-filtering';

USE_PEER: 'use-peer';

USE_SELF: 'use-self';

USED_BY: 'used-by';

USED_BY_MALWARE: 'used-by-malware';

USERID: 'userid';

USERNAME: 'username';

VERSION: 'version';

VIRTUAL_ROUTER: 'virtual-router';

VIRTUAL_WIRE: 'virtual-wire';

VIRUS: 'virus';

VISIBLE_VSYS: 'visible-vsys';

VLAN: 'vlan';

VRF: 'vrf';

VSYS: 'vsys';

VULNERABILITY: 'vulnerability';

WEIGHT: 'weight';

WILDFIRE_ANALYSIS: 'wildfire-analysis';

YES: 'yes';

ZONE: 'zone';

// Complex tokens

CLOSE_BRACKET
:
    ']'
;

COMMA
:
    ','
;

DASH: '-';

DOUBLE_QUOTED_STRING
:
    '"' ~'"'* '"'
;

IP_ADDRESS
:
    F_IpAddress
;

IP_PREFIX
:
    F_IpPrefix
;

IP_RANGE
:
    F_IpAddress '-' F_IpAddress
;

// Handle developer and RANCID-header-style line comments
COMMENT_LINE
:
  F_Whitespace* [!#] {lastTokenType() == NEWLINE || lastTokenType() == -1}?
  F_NonNewlineChar* (F_Newline+ | EOF) -> channel(HIDDEN)
;


NETFLOW_PROFILE: 'netflow-profile';

NEWLINE
:
    F_Newline+
;

OPEN_BRACKET
:
    '['
;

RANGE
:
    F_Digit+ '-' F_Digit+
;

SINGLE_QUOTED_STRING
:
    '\'' ~'\''* '\''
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

VARIABLE
:
    F_Variable_VarChar+
;

WS
:
    F_Whitespace+ -> channel(HIDDEN) // parser never sees tokens on hidden channel
;

// Fragments

fragment
F_DecByte
:
    F_Digit
    | F_PositiveDigit F_Digit
    | '1' F_Digit F_Digit
    | '2' [0-4] F_Digit
    | '25' [0-5]
;

fragment
F_Digit
:
    [0-9]
;

fragment
F_IpAddress
:
    F_DecByte '.' F_DecByte '.' F_DecByte '.' F_DecByte
;

fragment
F_IpPrefix
:
    F_IpAddress '/' F_IpPrefixLength
;

fragment
F_IpPrefixLength
:
    F_Digit
    | [12] F_Digit
    | [3] [012]
;

fragment
F_Newline
:
    [\r\n] // carriage return or line feed
;

fragment
F_NonNewlineChar
:
    ~[\r\n] // carriage return or line feed
;

fragment
F_PositiveDigit
:
    [1-9]
;

fragment
F_Uint8
:
    F_Digit
    | F_PositiveDigit F_Digit
    | '1' F_Digit F_Digit
    | '2' [0-4] F_Digit
    | '25' [0-5]
;

fragment
F_Uint16
:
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
    | F_PositiveDigit F_Digit F_Digit? F_Digit? F_Digit? F_Digit? F_Digit?
    F_Digit? F_Digit?
    | [1-3] F_Digit F_Digit F_Digit F_Digit F_Digit F_Digit F_Digit F_Digit
    F_Digit
    | '4' [0-1] F_Digit F_Digit F_Digit F_Digit F_Digit F_Digit F_Digit F_Digit
    | '42' [0-8] F_Digit F_Digit F_Digit F_Digit F_Digit F_Digit F_Digit
    | '429' [0-3] F_Digit F_Digit F_Digit F_Digit F_Digit F_Digit
    | '4294' [0-8] F_Digit F_Digit F_Digit F_Digit F_Digit
    | '42949' [0-5] F_Digit F_Digit F_Digit F_Digit
    | '429496' [0-6] F_Digit F_Digit F_Digit
    | '4294967' [0-1] F_Digit F_Digit
    | '42949672' [0-8] F_Digit
    | '429496729' [0-5]
;

fragment
F_Url
:
    F_UrlStart F_UrlInner+
;

F_UrlStart
:
    [a-zA-Z]
;

F_UrlInner
:
    F_UrlInnerAlphaNum
    | F_UrlInnerReserved
    | F_UrlInnerUnreserved
;

F_UrlInnerAlphaNum
:
    [a-zA-Z0-9]
;

F_UrlInnerReserved
:
    [!*'();:@&=+$,/?%#[\]]
;

F_UrlInnerUnreserved
:
    [-_.~]
;

fragment
F_Whitespace
:
    [ \t\u000C] // tab or space or unicode 0x000C
;

fragment
F_Variable_VarChar
:
    ~[ \t\n\r;,{}[\]&|()"']
;

fragment
F_NotWhitespaceNewlineOrQuote
:
    ~["' \r\n\t\u000C] // quote, space, newline, tab, or unicode 0x000C
;

// Modes

// PaloAlto devices can produce set-line output where quotes enclose unescaped quotes.
//
// Terminate quoted values when encountering the expected closing quote followed by a newline
// to avoid accidentally consuming following lines.
mode M_Value;
M_Value_WS
:
  F_Whitespace+ -> skip
;

M_Value_BODY
:
  F_NotWhitespaceNewlineOrQuote+ -> type(BODY), popMode
;

M_Value_DOUBLE_QUOTE
:
  '"' -> type(DOUBLE_QUOTE), mode(M_ValueDoubleQuoted)
;

M_Value_NEWLINE
:
  F_Newline+ -> type(NEWLINE), popMode
;

M_Value_SINGLE_QUOTE
:
  '\'' -> type(SINGLE_QUOTE), mode(M_ValueSingleQuoted)
;

mode M_ValueDoubleQuoted;

M_ValueDoubleQuoted_DOUBLE_QUOTE
:
  '"' {followedByNewline()}? -> type(DOUBLE_QUOTE), popMode
;

M_ValueDoubleQuoted_BODY
:
  (~'"' | ('"' {!followedByNewline()}?))+ -> type(BODY)
;

mode M_ValueSingleQuoted;

M_ValueSingleQuoted_SINGLE_QUOTE
:
  '\'' {followedByNewline()}? -> type(SINGLE_QUOTE), popMode
;

M_ValueSingleQuoted_BODY
:
  (~'\'' | ('\'' {!followedByNewline()}?))+ -> type(BODY)
;

mode M_Url;

M_Url_NEWLINE
:
    F_Newline+ -> type ( NEWLINE ) , popMode
;

M_Url_WORD
:
    F_Url -> type ( WORD ) , popMode
;

M_Url_WS
:
    F_Whitespace+ -> channel ( HIDDEN )
;