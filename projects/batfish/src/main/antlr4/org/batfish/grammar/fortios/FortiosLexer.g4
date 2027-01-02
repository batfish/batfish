lexer grammar FortiosLexer;

options {
  superClass = 'org.batfish.grammar.fortios.parsing.FortiosBaseLexer';
}

tokens {
  GLOBAL_WRAPPER,
  IGNORED_ATTRIBUTE,
  IGNORED_CONFIG_BLOCK,
  IP6_ADDRESS,
  IP6_EXTRA_ADDR,
  IP6_LINK_LOCAL,
  QUOTED_TEXT,
  STR_SEPARATOR,
  UNIMPLEMENTED_PLACEHOLDER,
  UNQUOTED_WORD_CHARS,
  VDOM_EDIT,
  VDOM_NEXT,
  VDOM_WRAPPER,
  VDOM_WRAPPER_END
}

// Keyword Tokens

ACCPROFILE: 'accprofile' {
  // ignore config system accprofile
  if (lastTokenType() == SYSTEM && secondToLastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
ADMIN:
  'admin'
  {
    if (lastTokenType() == REPLACEMSG) {
      pushMode(M_Str);
    } else if (lastTokenType() == SYSTEM && secondToLastTokenType() == CONFIG) {
      // ignore config system admin
      setType(IGNORED_CONFIG_BLOCK);
      pushMode(M_IgnoredConfigBlock);
    }
  }
;
ACCEPT: 'accept';
ACCESS_LIST: 'access-list';
ACCESS_PROXY: 'access-proxy';
ACTION: 'action';
ADDRESS: 'address';
ADDRESS6: 'address6';
ADDRESS6_TEMPLATE: 'address6-template' {
  // ignore config firewall address6-template
  if (lastTokenType() == FIREWALL && secondToLastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
ADDRGRP: 'addrgrp';
ADDRGRP6: 'addrgrp6';
AFTER: 'after' -> pushMode(M_SingleStr);
AGGREGATE: 'aggregate';
ALERTMAIL: 'alertmail' {
  if (lastTokenType() == REPLACEMSG) {
    pushMode(M_Str);
  }
};
ALIAS: 'alias' -> pushMode(M_Str);
ALLOW: 'allow';
ALLOWACCESS: 'allowaccess' -> pushMode(M_Str);
ALLOW_ROUTING: 'allow-routing';
ANY: 'any';
API_USER: 'api-user' {
  if (lastTokenType() == SYSTEM && secondToLastTokenType() == CONFIG) {
    // ignore config system api-user
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
APPEND: 'append';
ARP_REPLY: 'arp-reply';
AREA: 'area' -> pushMode(M_Str);
AS: 'as' -> pushMode(M_Str);
ASSOCIATED_INTERFACE: 'associated-interface' -> pushMode(M_Str);
AUTH: 'auth' {
  if (lastTokenType() == REPLACEMSG) {
    pushMode(M_Str);
  }
};
AUTO: 'auto';
AUTO_COST_REF_BANDWIDTH: 'auto-cost-ref-bandwidth' -> pushMode(M_Str);
AUTOMATION_ACTION: 'automation-action' {
  // ignore config system automation-action
  if (lastTokenType() == SYSTEM && secondToLastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
AUTOMATION_STITCH: 'automation-stitch' {
  // ignore config system automation-stitch
  if (lastTokenType() == SYSTEM && secondToLastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
AUTOMATION_TRIGGER: 'automation-trigger' {
  // ignore config system automation-trigger
  if (lastTokenType() == SYSTEM && secondToLastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
BEFORE: 'before' -> pushMode(M_SingleStr);
BGP: 'bgp';
BLACKHOLE: 'blackhole';
BROADCAST: 'broadcast';
BUFFER: 'buffer' -> pushMode(M_Str);
CACHE_TTL: 'cache-ttl' {
  if (lastTokenType() == SET) {
    pushMode(M_Str);
  }
};
CATEGORY: 'category' {
  // ignore config firewall service category
  if (lastTokenType() == SERVICE && secondToLastTokenType() == FIREWALL) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  } else if (lastTokenType() == SET && secondToLastTokenType() == NEWLINE) {
    pushMode(M_Str);
  }
};
CLEAR: 'clear';
CLONE: 'clone' -> pushMode(M_SingleStr);
COLOR: 'color';
COMMENT: 'comment' -> pushMode(M_Str);
COMMENTS: 'comments' -> pushMode(M_Str);
CONFIG: 'config' { configOpened(); };
COUNTRY: 'country';
COST: 'cost' -> pushMode(M_Str);
CUSTOM: 'custom';
CUSTOM_LANGUAGE: 'custom-language' {
  // ignore config system custom-language
  if (lastTokenType() == SYSTEM && secondToLastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};

DUPLICATION: 'duplication' {
  // ignore config duplication inside config system sdwan
  if (lastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
DEAD_INTERVAL: 'dead-interval' -> pushMode(M_Str);
DDNS: 'ddns';
DEFAULT: 'default';
DEFAULT_METRIC: 'default-metric' -> pushMode(M_Str);
DELETE: 'delete' -> pushMode(M_Str);
DENY: 'deny';
DESCRIPTION: 'description' -> pushMode(M_Str);
DEVICE: 'device' -> pushMode(M_Str);
DHGRP: 'dhgrp';
DISABLE: 'disable';
DISTANCE: 'distance';
DNS_TRANSLATION: 'dns-translation';
DOWN: 'down';
DST: 'dst';
DSTADDR: 'dstaddr' -> pushMode(M_Str);
DSTADDR_NEGATE: 'dstaddr-negate';
DSTINTF: 'dstintf' -> pushMode(M_Str);
DST_SUBNET: 'dst-subnet';
DYNAMIC: 'dynamic';
EBGP_MULTIPATH: 'ebgp-multipath';
EDIT:
  'edit'
  {
    // edit <vdom> directly under a top-level config vdom
    if (atVdomWrapperTop()) {
      setType(VDOM_EDIT);
    }
  }
  -> pushMode(M_Str)
;
EMAC_VLAN: 'emac-vlan';
EMAIL_SERVER: 'email-server' {
  // ignore config system email-server
  if (lastTokenType() == SYSTEM && secondToLastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
ENCAPSULATION: 'encapsulation';
ENABLE: 'enable';
END:
  'end'
  {
    // the end of a top-level config global or config vdom
    if (configClosed()) {
      setType(VDOM_WRAPPER_END);
    }
  }
;
END_IP: 'end-ip';
EPG_NAME: 'epg-name' {
  if (lastTokenType() == SET) {
    pushMode(M_Str);
  }
};
EXACT_MATCH: 'exact-match';
EXCLUDE: 'exclude';
EXCLUDE_MEMBER: 'exclude-member' -> pushMode(M_Str);
EXTINTF: 'extintf' -> pushMode(M_Str);
EXTIP: 'extip' -> pushMode(M_Str);
EXTPORT: 'extport';
FABRIC_OBJECT: 'fabric-object';
FIREWALL: 'firewall';
FOLDER: 'folder';
FORTIGUARD_WF: 'fortiguard-wf' {
  if (lastTokenType() == REPLACEMSG) {
    pushMode(M_Str);
  }
};
FQDN: 'fqdn';
FTP: 'ftp' {
  if (lastTokenType() == REPLACEMSG) {
    pushMode(M_Str);
  }
};
GATEWAY: 'gateway';
GE: 'ge';
GEOGRAPHY: 'geography';
GLOBAL:
  'global'
  {
    // config global at the top level; config system global is a GLOBAL
    if (lastTokenType() == CONFIG && startsWrapper()) {
      setType(GLOBAL_WRAPPER);
      enterWrapper(false);
    }
  }
;
GROUP: 'group';
HELLO_INTERVAL: 'hello-interval' -> pushMode(M_Str);
HOST: 'host' {
  if (lastTokenType() == SET) {
    pushMode(M_Str);
  }
};
HOSTNAME: 'hostname' -> pushMode(M_Str);
HOST_TYPE: 'host-type' {
  if (lastTokenType() == SET) {
    pushMode(M_Str);
  }
};
HTTP: 'http' {
  if (lastTokenType() == REPLACEMSG) {
    pushMode(M_Str);
  }
};
IBGP_MULTIPATH: 'ibgp-multipath';
ICAP: 'icap' {
  if (lastTokenType() == REPLACEMSG) {
    pushMode(M_Str);
  }
};
ICMP: 'ICMP';
ICMP6: 'ICMP6';
ICMPCODE: 'icmpcode';
ICMPTYPE: 'icmptype';
ICMP_LOWER: 'icmp';
ID: 'id';
HEALTH_CHECK: 'health-check' {
  // ignore config health-check inside config system sdwan
  if (lastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
INTERFACE:
  'interface'
  {
    if (lastTokenType() == SYSTEM && secondToLastTokenType() == CONFIG) {
      systemInterfaceOpened();
    }
  }
  -> pushMode(M_Str)
;
INTERFACE_SUBNET: 'interface-subnet';
INTERNET_SERVICE_ID: 'internet-service-id' -> pushMode(M_Str);
INTERNET_SERVICE_NAME: 'internet-service-name';
INTRAZONE: 'intrazone';
IP: 'ip';
IPMASK: 'ipmask';
IPRANGE: 'iprange';
IPV6: 'ipv6' {
  if (lastTokenType() == CONFIG) {
    if (inSystemInterface()) {
      // config ipv6 inside config system interface edit blocks
      pushMode(M_InterfaceIpv6);
    } else {
      // ignore other config ipv6 blocks
      setType(IGNORED_CONFIG_BLOCK);
      pushMode(M_IgnoredConfigBlock);
    }
  }
};
IP6: 'ip6';
IPPREFIX: 'ipprefix';
IP_UPPER: 'IP';
IPSEC: 'ipsec';
LE: 'le';
LIST: 'list';
LOAD_BALANCE: 'load-balance';
LOCATION: 'location';
LOCAL_GW: 'local-gw';
LOOPBACK: 'loopback';
MAC: 'mac';
MACADDR: 'macaddr' {
  if (lastTokenType() == SET) {
    pushMode(M_Str);
  }
};
MAIL: 'mail' {
  if (lastTokenType() == REPLACEMSG) {
    pushMode(M_Str);
  }
};
MAPPEDIP: 'mappedip' -> pushMode(M_Str);
MAPPEDPORT: 'mappedport';
MATCH_IP_ADDRESS: 'match-ip-address' -> pushMode(M_Str);
MEMBER: 'member' -> pushMode(M_Str);
MEMBERS: 'members';
MINIMUM_SLA_MEET_MEMBERS: 'minimum-sla-meet-members' -> pushMode(M_Str);
MOVE: 'move' -> pushMode(M_SingleStr);
METRIC: 'metric' -> pushMode(M_Str);
METRIC_TYPE: 'metric-type' -> pushMode(M_Str);
MTU: 'mtu';
MTU_OVERRIDE: 'mtu-override';
MULTICAST_ADDRESS: 'multicast-address' {
  // ignore config firewall multicast-address
  if (lastTokenType() == FIREWALL && secondToLastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
NAC_QUAR: 'nac-quar' {
  if (lastTokenType() == REPLACEMSG) {
    pushMode(M_Str);
  }
};
NAME: 'name' -> pushMode(M_Str);
NAT_SOURCE_VIP: 'nat-source-vip';
NEIGHBOR: 'neighbor' {
  // ignore config neighbor inside config system sdwan. In config router bgp, it is parsed.
  if (lastTokenType() == CONFIG && inSdwan()) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
NETWORK: 'network';
NETWORK_TYPE: 'network-type';
NON_BROADCAST: 'non-broadcast';
NEXT:
  'next'
  {
    if (atVdomWrapperTop()) {
      setType(VDOM_NEXT);
    }
  }
;
NEXT_HOP_SELF: 'next-hop-self';
NP6: 'np6' {
  // ignore config system np6
  if (lastTokenType() == SYSTEM && secondToLastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
OBJ_ID: 'obj-id' {
  if (lastTokenType() == SET) {
    pushMode(M_Str);
  }
};
OSPF: 'ospf';
OSPF_INTERFACE: 'ospf-interface';
PASSIVE_INTERFACE: 'passive-interface' -> pushMode(M_Str);
PERMIT: 'permit';
PFS: 'pfs';
PHASE1_INTERFACE: 'phase1-interface';
PHASE1NAME: 'phase1name' -> pushMode(M_Str);
PHASE2_INTERFACE: 'phase2-interface';
PHYSICAL: 'physical';
POINT_TO_MULTIPOINT: 'point-to-multipoint';
POINT_TO_MULTIPOINT_NON_BROADCAST: 'point-to-multipoint-non-broadcast';
POINT_TO_POINT: 'point-to-point';
POLICY: 'policy';
PORTFORWARD: 'portforward';
PREFIX: 'prefix';
PREFIX_LIST: 'prefix-list';
PROPOSAL: 'proposal' -> pushMode(M_Str);
PROTOCOL: 'protocol';
PROTOCOL_NUMBER: 'protocol-number';
PSKSECRET: 'psksecret' -> pushMode(M_Str);
REALSERVERS: 'realservers' {
  // ignore config realservers inside config firewall vip edit blocks
  if (lastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
REDISTRIBUTE: 'redistribute' -> pushMode(M_Str);
REDUNDANT: 'redundant';
REMOTE_AS: 'remote-as' -> pushMode(M_Str);
REMOTE_GW: 'remote-gw';
RENAME: 'rename' -> pushMode(M_SingleStr);
REPLACEMSG: 'replacemsg';
REPLACEMSG_IMAGE: 'replacemsg-image'{
  // ignore config system replacemsg-image
  if (lastTokenType() == SYSTEM && secondToLastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
ROUTE_MAP:
  'route-map'
  {
    // 'set route-map' takes a string value; 'config router route-map' does not
    if (lastTokenType() == SET) {
      pushMode(M_Str);
    }
  }
;
ROUTE_MAP_IN: 'route-map-in' -> pushMode(M_Str);
ROUTE_MAP_OUT: 'route-map-out' -> pushMode(M_Str);
ROUTE_TAG: 'route-tag' {
  if (lastTokenType() == SET) {
    pushMode(M_Str);
  }
};
ROUTEMAP: 'routemap' -> pushMode(M_Str);
ROUTER: 'router';
ROUTER_ID: 'router-id';
RULE: 'rule';
SCTP: 'sctp';
SCTP_PORTRANGE: 'sctp-portrange';
SDN: 'sdn';
SDN_TAG: 'sdn-tag' {
  if (lastTokenType() == SET) {
    pushMode(M_Str);
  }
};
SDWAN: 'sdwan' {
  if (lastTokenType() == SYSTEM && secondToLastTokenType() == CONFIG) {
    sdwanOpened();
  }
};
SDWAN_ZONE: 'sdwan-zone' -> pushMode(M_Str);
SECONDARY_IP: 'secondary-IP';
SECONDARYIP: 'secondaryip';
SELECT: 'select';
SERVICE_SLA_TIE_BREAK: 'service-sla-tie-break' -> pushMode(M_Str);
SERVICE:
  'service'
  {
    if (lastTokenType() == CONFIG) {
      // ignore config service (SD-WAN rules) inside config system sdwan
      setType(IGNORED_CONFIG_BLOCK);
      pushMode(M_IgnoredConfigBlock);
    } else if (lastTokenType() != FIREWALL) {
      // After `firewall service`, we expect keywords, not strings
      pushMode(M_Str);
    }
  }
;
SERVICE_NEGATE: 'service-negate';
SESSION_HELPER: 'session-helper' {
  // ignore config system session-helper
  if (lastTokenType() == SYSTEM && secondToLastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
SERVER_LOAD_BALANCE: 'server-load-balance';
SERVER_TYPE: 'server-type';
SET: 'set';
SNMP_INDEX: 'snmp-index';
SPAM: 'spam' {
  if (lastTokenType() == REPLACEMSG) {
    pushMode(M_Str);
  }
};
SPECIFIC: 'specific';
SPEED: 'speed';
SRC_FILTER: 'src-filter';
SRCADDR: 'srcaddr' -> pushMode(M_Str);
SRCADDR_NEGATE: 'srcaddr-negate';
SRCINTF: 'srcintf' -> pushMode(M_Str);
SRCINTF_FILTER: 'srcintf-filter';
SRC_SUBNET: 'src-subnet';
SSLVPN: 'sslvpn' {
  if (lastTokenType() == REPLACEMSG) {
    pushMode(M_Str);
  }
};
SSO_ADMIN: 'sso-admin' {
  if (lastTokenType() == SYSTEM && secondToLastTokenType() == CONFIG) {
    // ignore config system sso-admin
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
START_IP: 'start-ip';
STATIC: 'static';
STATIC_NAT: 'static-nat';
STATUS: 'status';
STORAGE: 'storage' {
  // ignore config system storage
  if (lastTokenType() == SYSTEM && secondToLastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
SUBNET: 'subnet';
SUBNET_SEGMENT: 'subnet-segment';
SUB_TYPE: 'sub-type';
SWITCH_CONTROLLER: 'switch-controller' {
  // ignore config switch-controller
  if (lastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
SYSTEM: 'system';
TAGGING: 'tagging';
TAGS: 'tags' {
  if (lastTokenType() == SET) {
    pushMode(M_Str);
  }
};
TCP: 'tcp';
TCP_PORTRANGE: 'tcp-portrange';
TCP_UDP_SCTP: 'TCP/UDP/SCTP';
TEMPLATE: 'template' {
  if (lastTokenType() == SET) {
    pushMode(M_Str);
  }
};
TENANT: 'tenant' {
  if (lastTokenType() == SET) {
    pushMode(M_Str);
  }
};
TO: 'to' -> pushMode(M_SingleStr);
TRANSPORT_MODE: 'transport-mode';
TRAFFIC_QUOTA: 'traffic-quota' {
  if (lastTokenType() == REPLACEMSG) {
    pushMode(M_Str);
  }
};
TUNNEL: 'tunnel';
TUNNEL_MODE: 'tunnel-mode';
TYPE: 'type';
UDP: 'udp';
UDP_PORTRANGE: 'udp-portrange';
UNSELECT: 'unselect';
UNSET: 'unset';
UP: 'up';
UPDATE_SOURCE: 'update-source' -> pushMode(M_Str);
UTM: 'utm' {
  if (lastTokenType() == REPLACEMSG) {
    pushMode(M_Str);
  }
};
UUID: 'uuid' -> pushMode(M_Str);
VALUE: 'value' {
  if (lastTokenType() == SET) {
    pushMode(M_Str);
  }
};
VDOM:
  'vdom'
  {
    // config vdom at the top level; set vdom is a VDOM
    if (lastTokenType() == CONFIG && startsWrapper()) {
      setType(VDOM_WRAPPER);
      enterWrapper(true);
    }
  }
  -> pushMode(M_Str)
;
VIP: 'vip';
// Unsupported blocks that must not lex as VIP followed by garbage
VIP_OTHER: ('vip' | 'vipgrp') ('6' | '46' | '64') | 'vipgrp';
VISIBILITY: 'visibility';
VLAN: 'vlan';
VLANID: 'vlanid';
VPN: 'vpn';
VRF: 'vrf';
WANOPT: 'wanopt' {
  // ignore config wanopt
  if (lastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
WEBPROXY: 'webproxy' {
  if (lastTokenType() == REPLACEMSG) {
    pushMode(M_Str);
  }
};
WILDCARD: 'wildcard';
WILDCARD_FQDN: 'wildcard-fqdn' {
  // ignore config firewall wildcard-fqdn
  if (lastTokenType() == FIREWALL && secondToLastTokenType() == CONFIG) {
    setType(IGNORED_CONFIG_BLOCK);
    pushMode(M_IgnoredConfigBlock);
  }
};
WL_MESH: 'wl-mesh';
ZONE: 'zone' {
  // `set zone <name>` in an SD-WAN member
  if (lastTokenType() == SET) {
    pushMode(M_Str);
  }
};

// Numeric tokens
TEN_FULL: '10full';
TEN_HALF: '10half';
HUNDRED_FULL: '100full';
HUNDRED_HALF: '100half';
THOUSAND_FULL: '1000full';
THOUSAND_HALF: '1000half';
TEN_THOUSAND_FULL: '10000full';
TEN_THOUSAND_HALF: '10000half';
HUNDRED_GFULL: '100Gfull';
HUNDRED_GHALF: '100Ghalf';

// Other Tokens

COLON: ':';

HYPHEN: '-';

COMMENT_LINE
:
  F_Whitespace* '#'
  {lastTokenType() == NEWLINE || lastTokenType() == -1}?
  F_NonNewline* (F_Newline | EOF) -> channel(HIDDEN)
;

DOUBLE_QUOTE: '"' -> pushMode(M_DoubleQuote);

SUBNET_MASK
:
  F_SubnetMask
;

IP_ADDRESS
:
  F_IpAddress
;

IP_PREFIX
:
  F_IpPrefix
;

IPV6_ADDRESS
:
  F_Ipv6Address
;

IPV6_PREFIX
:
  F_Ipv6Prefix
;

MAC_ADDRESS_LITERAL
:
  F_MacAddress
;

NEWLINE
:
  F_Newline
;

SINGLE_QUOTE: ['] -> pushMode(M_SingleQuote);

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
F_HexDigit
:
  [0-9A-Fa-f]
;

fragment
F_HexUint32
:
  '0x' F_HexDigit F_HexDigit? F_HexDigit? F_HexDigit? F_HexDigit? F_HexDigit? F_HexDigit? F_HexDigit?
;

fragment
F_IpAddress
:
  F_Uint8 '.' F_Uint8 '.' F_Uint8 '.' F_Uint8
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
F_Ipv6Address
:
  '::' F_Ipv6HexWordLE7
  | F_Ipv6HexWord '::' F_Ipv6HexWordLE6
  | F_Ipv6HexWord2 '::' F_Ipv6HexWordLE5
  | F_Ipv6HexWord3 '::' F_Ipv6HexWordLE4
  | F_Ipv6HexWord4 '::' F_Ipv6HexWordLE3
  | F_Ipv6HexWord5 '::' F_Ipv6HexWordLE2
  | F_Ipv6HexWord6 '::' F_Ipv6HexWordLE1
  | F_Ipv6HexWord7 '::'
  | F_Ipv6HexWord8
;

fragment
F_Ipv6HexWord
:
  F_HexDigit F_HexDigit? F_HexDigit? F_HexDigit?
;

fragment
F_Ipv6HexWord2
:
  F_Ipv6HexWord ':' F_Ipv6HexWord
;

fragment
F_Ipv6HexWord3
:
  F_Ipv6HexWord2 ':' F_Ipv6HexWord
;

fragment
F_Ipv6HexWord4
:
  F_Ipv6HexWord3 ':' F_Ipv6HexWord
;

fragment
F_Ipv6HexWord5
:
  F_Ipv6HexWord4 ':' F_Ipv6HexWord
;

fragment
F_Ipv6HexWord6
:
  F_Ipv6HexWord5 ':' F_Ipv6HexWord
;

fragment
F_Ipv6HexWord7
:
  F_Ipv6HexWord6 ':' F_Ipv6HexWord
;

fragment
F_Ipv6HexWord8
:
  F_Ipv6HexWord6 ':' F_Ipv6HexWordFinal2
;

fragment
F_Ipv6HexWordFinal2
:
  F_Ipv6HexWord2
  | F_IpAddress
;

fragment
F_Ipv6HexWordFinal3
:
  F_Ipv6HexWord ':' F_Ipv6HexWordFinal2
;

fragment
F_Ipv6HexWordFinal4
:
  F_Ipv6HexWord ':' F_Ipv6HexWordFinal3
;

fragment
F_Ipv6HexWordFinal5
:
  F_Ipv6HexWord ':' F_Ipv6HexWordFinal4
;

fragment
F_Ipv6HexWordFinal6
:
  F_Ipv6HexWord ':' F_Ipv6HexWordFinal5
;

fragment
F_Ipv6HexWordFinal7
:
  F_Ipv6HexWord ':' F_Ipv6HexWordFinal6
;

fragment
F_Ipv6HexWordLE1
:
  F_Ipv6HexWord?
;

fragment
F_Ipv6HexWordLE2
:
  F_Ipv6HexWordLE1
  | F_Ipv6HexWordFinal2
;

fragment
F_Ipv6HexWordLE3
:
  F_Ipv6HexWordLE2
  | F_Ipv6HexWordFinal3
;

fragment
F_Ipv6HexWordLE4
:
  F_Ipv6HexWordLE3
  | F_Ipv6HexWordFinal4
;

fragment
F_Ipv6HexWordLE5
:
  F_Ipv6HexWordLE4
  | F_Ipv6HexWordFinal5
;

fragment
F_Ipv6HexWordLE6
:
  F_Ipv6HexWordLE5
  | F_Ipv6HexWordFinal6
;

fragment
F_Ipv6HexWordLE7
:
  F_Ipv6HexWordLE6
  | F_Ipv6HexWordFinal7
;

fragment
F_Ipv6Prefix
:
  F_Ipv6Address '/' F_Ipv6PrefixLength
;

fragment
F_Ipv6PrefixLength
:
  F_Digit
  | F_PositiveDigit F_Digit
  | '1' [01] F_Digit
  | '12' [0-8]
;

fragment
F_MacAddress
:
  F_HexDigit F_HexDigit F_HexDigit F_HexDigit '.'
  F_HexDigit F_HexDigit F_HexDigit F_HexDigit '.'
  F_HexDigit F_HexDigit F_HexDigit F_HexDigit
;

// Any number of newlines, allowing whitespace in between
fragment
F_Newline
:
  F_NewlineChar (F_Whitespace* F_NewlineChar+)*
;

// A single newline character [sequence - allowing \r, \r\n, or \n]
fragment
F_NewlineChar
:
  '\r' '\n'?
  | '\n'
;

fragment
F_NonNewline
:
  ~[\n\r]
;

fragment
F_NonWhitespace
:
  ~[ \t\u000C\u00A0\n\r]
;

fragment
F_PositiveDigit
:
  [1-9]
;

fragment
F_StandardCommunity
:
  F_Uint16 ':' F_Uint16
;

fragment
F_SubnetMask
:
  F_SubnetMaskOctet '.0.0.0'
  | '255.' F_SubnetMaskOctet '.0.0'
  | '255.255.' F_SubnetMaskOctet '.0'
  | '255.255.255.' F_SubnetMaskOctet
;

fragment
F_SubnetMaskOctet
:
  '0'
  | '128'
  | '192'
  | '224'
  | '240'
  | '248'
  | '252'
  | '254'
  | '255'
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
F_Whitespace
:
  ' '
  | '\t'
  | '\u000C'
  | '\u00A0'
;

fragment
F_LineContinuation: '\\' F_Newline;

fragment
F_UnquotedEscapedChar: '\\' ~[\n];

fragment
F_QuotedEscapedChar: '\\' ["'\\];

fragment
F_WordChar: ~[ \t\u000C\u00A0\r\n#()<>?'"\\];

mode M_DoubleQuote;

M_DoubleQuote_DOUBLE_QUOTE: '"' -> type(DOUBLE_QUOTE), popMode;

M_DoubleQuote_QUOTED_TEXT: (F_QuotedEscapedChar | ~'"')+ -> type(QUOTED_TEXT);

mode M_SingleQuote;

M_SingleQuote_SINGLE_QUOTE: ['] -> type(SINGLE_QUOTE), popMode;

M_SingleQuote_QUOTED_TEXT: ~[']+ -> type(QUOTED_TEXT);

mode M_Str;

M_Str_DOUBLE_QUOTE: '"' -> type(DOUBLE_QUOTE), pushMode(M_DoubleQuote);

M_Str_SINGLE_QUOTE: ['] -> type(SINGLE_QUOTE), pushMode(M_SingleQuote);

M_Str_LINE_CONTINUATION: F_LineContinuation -> skip;

M_Str_UNQUOTED_WORD_CHARS: (F_WordChar | F_UnquotedEscapedChar)+ -> type(UNQUOTED_WORD_CHARS);

M_Str_WS: F_Whitespace+ -> type(STR_SEPARATOR);

M_Str_NEWLINE: F_Newline -> type(NEWLINE), popMode;

mode M_SingleStr;

M_SingleStr_WS: F_Whitespace+ -> type(STR_SEPARATOR), mode(M_SingleStrValue);

M_SingleStr_NEWLINE: F_Newline -> type(NEWLINE), popMode;

mode M_SingleStrValue;

M_SingleStrValue_DOUBLE_QUOTE: '"' -> type(DOUBLE_QUOTE), pushMode(M_DoubleQuote);

M_SingleStrValue_SINGLE_QUOTE: ['] -> type(SINGLE_QUOTE), pushMode(M_SingleQuote);

M_SingleStrValue_LINE_CONTINUATION: F_LineContinuation -> skip;

M_SingleStrValue_UNQUOTED_WORD_CHARS: (F_WordChar | F_UnquotedEscapedChar)+ -> type(UNQUOTED_WORD_CHARS);

M_SingleStrValue_WS: F_Whitespace+ -> skip, popMode;

M_SingleStrValue_NEWLINE: F_Newline -> type(NEWLINE), popMode;


/////////////////////////////////////////////
/// Mode to ignore an entire config block ///
/////////////////////////////////////////////

// This is the entrance, after `config <something we want to ignore> [maybe more]`. Eat rest of line,
// then start ignoring inner lines.
mode M_IgnoredConfigBlock;

M_IgnoredConfigBlock_REST_OF_LINE: F_NonNewline* F_Newline -> more, mode(M_IgnoredConfigBlockInner);

// We are on some line inside an ignored config block. Eat lines, push if we hit an inner stanza.
mode M_IgnoredConfigBlockInner;

M_IgnoredConfigBlockInner_EDIT: 'edit' F_NonNewline* F_Newline -> more, pushMode(M_IgnoredEditBlock);

M_IgnoredConfigBlockInner_SINGLE_LINE: ('set' | 'unset') F_NonNewline* F_Newline -> more;

M_IgnoredConfigBlockInner_END: 'end' { configClosed(); } -> type(END), popMode;

M_IgnoredConfigBlockInner_WS: F_Whitespace+ -> more;

// This is the entrance to an edit line
mode M_IgnoredEditBlock;

M_IgnoredEditBlock_CONFIG: 'config' F_NonNewline* F_Newline -> more, pushMode(M_IgnoredInteriorConfigBlockInner);

M_IgnoredEditBlock_SINGLE_LINE: ('set' | 'unset') F_NonNewline* F_Newline -> more;

M_IgnoredEditBlock_NEXT: 'next' F_Whitespace* F_Newline -> more, popMode;

M_IgnoredEditBlock_WS: F_Whitespace+ -> more;

// We are on some line inside an ignored config block (not the outermost on).
// Eat lines, push if we hit an inner stanza.
// This is the same as M_IgnoredConfigBlockInner, except that the END token is also skipped.
mode M_IgnoredInteriorConfigBlockInner;

M_IgnoredInteriorConfigBlockInner_EDIT: 'edit' F_NonNewline* F_Newline -> more, pushMode(M_IgnoredEditBlock);

M_IgnoredInteriorConfigBlockInner_SINGLE_LINE: ('set' | 'unset') F_NonNewline* F_Newline -> more;

M_IgnoredInteriorConfigBlockInner_END: 'end' F_Whitespace* F_Newline -> more, popMode;

M_IgnoredInteriorConfigBlockInner_WS: F_Whitespace+ -> more;

//////////////////////////////////////////////////
/// config ipv6 inside config system interface ///
//////////////////////////////////////////////////

// Only the addresses are extracted. Every other attribute and block is lexed so that it can be
// ignored, whatever its value is.

// The start of a line in config ipv6 or in config ip6-extra-addr. Each config pushes a mode and each
// end pops one.
mode M_InterfaceIpv6;

M_InterfaceIpv6_APPEND: 'append' -> type(APPEND), pushMode(M_InterfaceIpv6Attribute);

M_InterfaceIpv6_CLEAR: 'clear' -> type(CLEAR), pushMode(M_InterfaceIpv6Attribute);

M_InterfaceIpv6_CONFIG: 'config' { configOpened(); } -> type(CONFIG), pushMode(M_InterfaceIpv6Config);

M_InterfaceIpv6_EDIT: 'edit' -> type(EDIT), pushMode(M_InterfaceIpv6Value);

M_InterfaceIpv6_END: 'end' { configClosed(); } -> type(END), popMode;

M_InterfaceIpv6_NEWLINE: F_Newline -> type(NEWLINE);

M_InterfaceIpv6_NEXT: 'next' -> type(NEXT);

M_InterfaceIpv6_SELECT: 'select' -> type(SELECT), pushMode(M_InterfaceIpv6Attribute);

M_InterfaceIpv6_SET: 'set' -> type(SET), pushMode(M_InterfaceIpv6Attribute);

M_InterfaceIpv6_UNSELECT: 'unselect' -> type(UNSELECT), pushMode(M_InterfaceIpv6Attribute);

M_InterfaceIpv6_UNSET: 'unset' -> type(UNSET), pushMode(M_InterfaceIpv6Attribute);

M_InterfaceIpv6_WS: F_Whitespace+ -> skip;

// The attribute name of a set, unset, etc.
mode M_InterfaceIpv6Attribute;

M_InterfaceIpv6Attribute_IP6_ADDRESS: 'ip6-address' -> type(IP6_ADDRESS), mode(M_InterfaceIpv6Value);

M_InterfaceIpv6Attribute_IP6_LINK_LOCAL: 'ip6-link-local' -> type(IP6_LINK_LOCAL), mode(M_InterfaceIpv6Value);

M_InterfaceIpv6Attribute_IGNORED_ATTRIBUTE: F_WordChar+ -> type(IGNORED_ATTRIBUTE), mode(M_InterfaceIpv6IgnoredValue);

M_InterfaceIpv6Attribute_NEWLINE: F_Newline -> type(NEWLINE), popMode;

M_InterfaceIpv6Attribute_WS: F_Whitespace+ -> skip;

// The name of a config block inside config ipv6
mode M_InterfaceIpv6Config;

M_InterfaceIpv6Config_IP6_EXTRA_ADDR: 'ip6-extra-addr' -> type(IP6_EXTRA_ADDR), mode(M_InterfaceIpv6);

M_InterfaceIpv6Config_IGNORED_CONFIG_BLOCK: F_WordChar+ -> type(IGNORED_CONFIG_BLOCK), mode(M_IgnoredConfigBlock);

M_InterfaceIpv6Config_NEWLINE: F_Newline -> type(NEWLINE), popMode;

M_InterfaceIpv6Config_WS: F_Whitespace+ -> skip;

// The value of an extracted attribute, or the name of an edit
mode M_InterfaceIpv6Value;

M_InterfaceIpv6Value_IPV6_PREFIX: F_Ipv6Prefix -> type(IPV6_PREFIX);

M_InterfaceIpv6Value_UNQUOTED_WORD_CHARS: F_WordChar+ -> type(UNQUOTED_WORD_CHARS);

M_InterfaceIpv6Value_NEWLINE: F_Newline -> type(NEWLINE), popMode;

M_InterfaceIpv6Value_WS: F_Whitespace+ -> skip;

// The value of an ignored attribute. A quoted string can span lines.
mode M_InterfaceIpv6IgnoredValue;

M_InterfaceIpv6IgnoredValue_VALUE
:
  (
    ~["'\\\r\n]
    | F_UnquotedEscapedChar
    | '"' (F_QuotedEscapedChar | ~["\\])* '"'
    | ['] ~[']* [']
  )+ -> skip
;

M_InterfaceIpv6IgnoredValue_NEWLINE: F_Newline -> type(NEWLINE), popMode;
