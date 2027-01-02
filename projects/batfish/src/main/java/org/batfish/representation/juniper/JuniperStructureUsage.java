package org.batfish.representation.juniper;

import org.batfish.vendor.StructureUsage;

public enum JuniperStructureUsage implements StructureUsage {
  ACCESS_RADIUS_SERVER_RADSEC_DESTINATION("access radius-server radsec-destination"),
  ACCESS_RADIUS_SERVER_ROUTING_INSTANCE("access radius-server routing-instance"),
  ACCESS_RADSEC_DYNAMIC_REQUESTS_ROUTING_INSTANCE(
      "access radsec dynamic-requests routing-instance"),
  ACCESS_RADSEC_LOGICAL_SYSTEM("access radsec logical-system"),
  ACCESS_RADSEC_ROUTING_INSTANCE("access radsec routing-instance"),
  ADD_PATH_SEND_PREFIX_POLICY("add-path send prefix-policy"),
  ADDRESS_BOOK_ATTACH_ZONE("address-book attach zone"),
  AGGREGATE_ROUTE_POLICY("aggregate route policy"),
  APPLICATION_SET_MEMBER_APPLICATION("application-set member application"),
  APPLICATION_SET_MEMBER_APPLICATION_SET("application-set member application-set"),
  APPLY_GROUPS("apply-groups"),
  APPLY_GROUPS_EXCEPT("apply-groups-except"),
  AS_PATH_GROUP_AS_PATH_SELF_REFERENCE("as-path-group as-path"),
  AUTHENTICATION_KEY_CHAINS_POLICY("authentication-key-chains policy"),
  BGP_ALLOW("bgp group allow"),
  BGP_EXPORT_POLICY("bgp export policy-statement"),
  BGP_IMPORT_POLICY("bgp import policy-statement"),
  BGP_NEIGHBOR("bgp group neighbor"),
  BGP_NEIGHBOR_SELF_REFERENCE("bgp neighbor self ref"),
  BGP_FAMILY_INET_UNICAST_RIB_GROUP("bgp family inet unicast rib-group"),
  BGP_FAMILY_INET6_UNICAST_RIB_GROUP("bgp family inet6 unicast rib-group"),
  CLASS_OF_SERVICE_CLASSIFIERS_DSCP_FORWARDING_CLASS(
      "class-of-service classifiers dscp forwarding-class"),
  CLASS_OF_SERVICE_CLASSIFIERS_DSCP_CODE_POINTS("class-of-service classifiers dscp code-points"),
  CLASS_OF_SERVICE_CLASSIFIERS_DSCP_IMPORT("class-of-service classifiers dscp import"),
  CLASS_OF_SERVICE_CLASSIFIERS_DSCP_IPV6_FORWARDING_CLASS(
      "class-of-service classifiers dscp-ipv6 forwarding-class"),
  CLASS_OF_SERVICE_CLASSIFIERS_DSCP_IPV6_CODE_POINTS(
      "class-of-service classifiers dscp-ipv6 code-points"),
  CLASS_OF_SERVICE_CLASSIFIERS_EXP_FORWARDING_CLASS(
      "class-of-service classifiers exp forwarding-class"),
  CLASS_OF_SERVICE_CLASSIFIERS_EXP_CODE_POINTS("class-of-service classifiers exp code-points"),
  CLASS_OF_SERVICE_CLASSIFIERS_EXP_IMPORT("class-of-service classifiers exp import"),
  CLASS_OF_SERVICE_CLASSIFIERS_IEEE_802_1_FORWARDING_CLASS(
      "class-of-service classifiers ieee-802.1 forwarding-class"),
  CLASS_OF_SERVICE_CLASSIFIERS_IEEE_802_1_CODE_POINTS(
      "class-of-service classifiers ieee-802.1 code-points"),
  CLASS_OF_SERVICE_CLASSIFIERS_INET_PRECEDENCE_FORWARDING_CLASS(
      "class-of-service classifiers inet-precedence forwarding-class"),
  CLASS_OF_SERVICE_CLASSIFIERS_INET_PRECEDENCE_CODE_POINTS(
      "class-of-service classifiers inet-precedence code-points"),
  CLASS_OF_SERVICE_FORWARDING_CLASS_SETS_CLASS("class-of-service forwarding-class-sets class"),
  CLASS_OF_SERVICE_HOST_OUTBOUND_TRAFFIC_FORWARDING_CLASS(
      "class-of-service host-outbound-traffic forwarding-class"),
  CLASS_OF_SERVICE_INTERFACES_FORWARDING_CLASS("class-of-service interfaces forwarding-class"),
  CLASS_OF_SERVICE_INTERFACES_FORWARDING_CLASS_SET(
      "class-of-service interfaces forwarding-class-set"),
  CLASS_OF_SERVICE_INTERFACES_REWRITE_RULES_DSCP("class-of-service interfaces rewrite-rules dscp"),
  CLASS_OF_SERVICE_INTERFACES_REWRITE_RULES_DSCP_IPV6(
      "class-of-service interfaces rewrite-rules dscp-ipv6"),
  CLASS_OF_SERVICE_INTERFACES_REWRITE_RULES_EXP("class-of-service interfaces rewrite-rules exp"),
  CLASS_OF_SERVICE_INTERFACES_REWRITE_RULES_IEEE_802_1(
      "class-of-service interfaces rewrite-rules ieee-802.1"),
  CLASS_OF_SERVICE_INTERFACES_REWRITE_RULES_INET_PRECEDENCE(
      "class-of-service interfaces rewrite-rules inet-precedence"),
  CLASS_OF_SERVICE_INTERFACES_SCHEDULER_MAP("class-of-service interfaces scheduler-map"),
  CLASS_OF_SERVICE_INTERFACES_UNIT_CLASSIFIERS_DSCP(
      "class-of-service interfaces unit classifiers dscp"),
  CLASS_OF_SERVICE_INTERFACES_UNIT_CLASSIFIERS_DSCP_IPV6(
      "class-of-service interfaces unit classifiers dscp-ipv6"),
  CLASS_OF_SERVICE_INTERFACES_UNIT_CLASSIFIERS_EXP(
      "class-of-service interfaces unit classifiers exp"),
  CLASS_OF_SERVICE_INTERFACES_UNIT_CLASSIFIERS_IEEE_802_1(
      "class-of-service interfaces unit classifiers ieee-802.1"),
  CLASS_OF_SERVICE_INTERFACES_UNIT_CLASSIFIERS_INET_PRECEDENCE(
      "class-of-service interfaces unit classifiers inet-precedence"),
  CLASS_OF_SERVICE_INTERFACES_UNIT_FORWARDING_CLASS(
      "class-of-service interfaces unit forwarding-class"),
  CLASS_OF_SERVICE_INTERFACES_UNIT_REWRITE_RULES_DSCP(
      "class-of-service interfaces unit rewrite-rules dscp"),
  CLASS_OF_SERVICE_INTERFACES_UNIT_REWRITE_RULES_DSCP_IPV6(
      "class-of-service interfaces unit rewrite-rules dscp-ipv6"),
  CLASS_OF_SERVICE_INTERFACES_UNIT_REWRITE_RULES_EXP(
      "class-of-service interfaces unit rewrite-rules exp"),
  CLASS_OF_SERVICE_INTERFACES_UNIT_REWRITE_RULES_IEEE_802_1(
      "class-of-service interfaces unit rewrite-rules ieee-802.1"),
  CLASS_OF_SERVICE_INTERFACES_UNIT_REWRITE_RULES_INET_PRECEDENCE(
      "class-of-service interfaces unit rewrite-rules inet-precedence"),
  CLASS_OF_SERVICE_REWRITE_RULES_DSCP_FORWARDING_CLASS(
      "class-of-service rewrite-rules dscp forwarding-class"),
  CLASS_OF_SERVICE_REWRITE_RULES_DSCP_CODE_POINT("class-of-service rewrite-rules dscp code-point"),
  CLASS_OF_SERVICE_REWRITE_RULES_DSCP_IPV6_FORWARDING_CLASS(
      "class-of-service rewrite-rules dscp-ipv6 forwarding-class"),
  CLASS_OF_SERVICE_REWRITE_RULES_DSCP_IPV6_CODE_POINT(
      "class-of-service rewrite-rules dscp-ipv6 code-point"),
  CLASS_OF_SERVICE_REWRITE_RULES_EXP_FORWARDING_CLASS(
      "class-of-service rewrite-rules exp forwarding-class"),
  CLASS_OF_SERVICE_REWRITE_RULES_EXP_CODE_POINT("class-of-service rewrite-rules exp code-point"),
  CLASS_OF_SERVICE_REWRITE_RULES_EXP_IMPORT("class-of-service rewrite-rules exp import"),
  CLASS_OF_SERVICE_REWRITE_RULES_IEEE_802_1_FORWARDING_CLASS(
      "class-of-service rewrite-rules ieee-802.1 forwarding-class"),
  CLASS_OF_SERVICE_REWRITE_RULES_IEEE_802_1_CODE_POINT(
      "class-of-service rewrite-rules ieee-802.1 code-point"),
  CLASS_OF_SERVICE_REWRITE_RULES_IEEE_802_1_IMPORT(
      "class-of-service rewrite-rules ieee-802.1 import"),
  CLASS_OF_SERVICE_REWRITE_RULES_INET_PRECEDENCE_FORWARDING_CLASS(
      "class-of-service rewrite-rules inet-precedence forwarding-class"),
  CLASS_OF_SERVICE_REWRITE_RULES_INET_PRECEDENCE_CODE_POINT(
      "class-of-service rewrite-rules inet-precedence code-point"),
  CLASS_OF_SERVICE_REWRITE_RULES_DSCP_SELF_REFERENCE(
      "class-of-service rewrite-rules dscp self reference"),
  CLASS_OF_SERVICE_REWRITE_RULES_DSCP_IPV6_SELF_REFERENCE(
      "class-of-service rewrite-rules dscp-ipv6 self reference"),
  CLASS_OF_SERVICE_REWRITE_RULES_EXP_SELF_REFERENCE(
      "class-of-service rewrite-rules exp self reference"),
  CLASS_OF_SERVICE_REWRITE_RULES_IEEE_802_1_SELF_REFERENCE(
      "class-of-service rewrite-rules ieee-802.1 self reference"),
  CLASS_OF_SERVICE_REWRITE_RULES_INET_PRECEDENCE_SELF_REFERENCE(
      "class-of-service rewrite-rules inet-precedence self reference"),
  CLASS_OF_SERVICE_SCHEDULER_MAPS_FORWARDING_CLASS(
      "class-of-service scheduler-maps forwarding-class"),
  CLASS_OF_SERVICE_SCHEDULER_MAPS_SCHEDULER("class-of-service scheduler-maps scheduler"),
  CLASS_OF_SERVICE_SYSTEM_DEFAULTS_CLASSIFIERS_EXP(
      "class-of-service system-defaults classifiers exp"),
  BRIDGE_DOMAIN_SELF_REF("bridge-domain self reference"),
  BRIDGE_DOMAINS_ROUTING_INTERFACE("bridge-domains routing-interface"),
  DHCP_LOCAL_SERVER_GROUP_INTERFACE("dhcp local-server group interface"),
  DHCP_RELAY_GROUP_ACTIVE_SERVER_GROUP("dhcp relay group active-server-group"),
  DHCP_RELAY_OPTION_RELAY_SERVER_GROUP("dhcp relay option relay-server-group"),
  DOT1X_AUTHENTICATION_PROFILE("dot1x authentication-profile-name"),
  DOT1X_AUTHENTICATOR_INTERFACE("dot1x authenticator interface"),
  DYNAMIC_TUNNELS_INET_IMPORT_POLICY("dynamic-tunnels inet-import policy-statement"),
  FIREWALL_FILTER_DESTINATION_PREFIX_LIST("firewall filter destination prefix-list"),
  FIREWALL_FILTER_DSCP("firewall filter dscp"),
  FIREWALL_FILTER_TRAFFIC_CLASS("firewall family inet6 filter traffic-class"),
  FIREWALL_FILTER_FROM_DESTINATION_CLASS("firewall filter from destination-class"),
  FIREWALL_FILTER_FROM_SOURCE_CLASS("firewall filter from source-class"),
  FIREWALL_FILTER_PREFIX_LIST("firewall filter prefix-list"),
  FIREWALL_FILTER_SOURCE_PREFIX_LIST("firewall filter source prefix-list"),
  FIREWALL_FILTER_TERM_DEFINITION("firewall filter term"),
  FIREWALL_FILTER_TERM_FILTER("firewall filter term filter"),
  FIREWALL_FILTER_TERM_FROM_INTERFACE("firewall filter term from interface"),
  FIREWALL_FILTER_TERM_FROM_INTERFACE_SET("firewall filter term from interface-set"),
  FIREWALL_FILTER_THEN_POLICER("firewall filter then policer"),
  FIREWALL_FILTER_THEN_ROUTING_INSTANCE("firewall filter then routing-instance"),
  FIREWALL_INTERFACE_SET_MEMBER("firewall interface-set"),
  FORWARDING_OPTIONS_DHCP_RELAY_GROUP_INTERFACE("fowarding-options dhcp-relay group interface"),
  FORWARDING_TABLE_EXPORT_POLICY("forwarding-table export policy-statement"),
  GENERATED_ROUTE_POLICY("generated route policy-statement"),
  IKE_GATEWAY_EXTERNAL_INTERFACE("ike gateway external-interface"),
  IKE_GATEWAY_IKE_POLICY("ike gateway ike policy"),
  IKE_POLICY_IKE_PROPOSAL("ike policy ike proposal"),
  INTERFACE_ARP_POLICER("interface ARP policer"),
  INTERFACE_DEMUX_UNDERLYING_INTERFACE("interface demux-options underlying-interface"),
  INTERFACE_FILTER("interface firewall filter"),
  INTERFACE_INCOMING_FILTER("interface firewall filter input"),
  INTERFACE_INCOMING_FILTER_LIST("interface firewall filter input-list"),
  INTERFACE_INPUT_POLICER("interface input policer"),
  INTERFACE_MACSEC_CONNECTIVITY_ASSOCIATION("interface connectivity-association"),
  INTERFACE_OUTGOING_FILTER("interface firewall filter output"),
  INTERFACE_OUTGOING_FILTER_LIST("interface firewall filter output-list"),
  INTERFACE_OUTPUT_POLICER("interface output policer"),
  INTERFACE_RPF_CHECK_FAIL_FILTER("interface rpf-check fail-filter"),
  INTERFACE_ROUTING_OPTIONS("routing-options interface-routes"),
  INTERFACE_SELF_REFERENCE("interface"),
  INTERFACE_VLAN("interface vlan"),
  IPSEC_POLICY_IPSEC_PROPOSAL("ipsec policy ipsec proposal"),
  IPSEC_VPN_BIND_INTERFACE("ipsec vpn bind-interface"),
  IPSEC_VPN_IKE_GATEWAY("ipsec vpn ike gateway"),
  IPSEC_VPN_IPSEC_POLICY("ipsec vpn ipsec policy"),
  ISIS_EXPORT_POLICY("isis export"),
  ISIS_IMPORT_POLICY("isis import"),
  ISIS_INTERFACE("isis interface"),
  LOGIN_USER_CLASS("login user class"),
  MAC_VRF_VLAN_L3_INTERFACE("mac-vrf vlan l3-interface"),
  MACSEC_INTERFACE("macsec interface"),
  MACSEC_INTERFACE_CONNECTIVITY_ASSOCIATION("macsec interface connectivity-association"),
  MACSEC_PRE_SHARED_KEY_CHAIN("macsec pre-shared-key-chain"),
  MPLS_INTERFACE_ADMIN_GROUP("mpls interface admin-group"),
  MPLS_INTERFACE_SRLG("mpls interface srlg"),
  MPLS_LSP_ADMIN_GROUP_EXCLUDE("mpls lsp admin-group exclude"),
  MPLS_LSP_ADMIN_GROUP_INCLUDE_ALL("mpls lsp admin-group include-all"),
  MPLS_LSP_ADMIN_GROUP_INCLUDE_ANY("mpls lsp admin-group include-any"),
  MPLS_LSP_POLICING_FILTER("mpls lsp policing filter"),
  MPLS_LSP_PRIMARY_ADMIN_GROUP_EXCLUDE("mpls lsp primary admin-group exclude"),
  MPLS_LSP_PRIMARY_ADMIN_GROUP_INCLUDE_ALL("mpls lsp primary admin-group include-all"),
  MPLS_LSP_PRIMARY_ADMIN_GROUP_INCLUDE_ANY("mpls lsp primary admin-group include-any"),
  MPLS_LSP_PRIMARY_PATH("mpls lsp primary path"),
  MPLS_LSP_SECONDARY_ADMIN_GROUP_EXCLUDE("mpls lsp secondary admin-group exclude"),
  MPLS_LSP_SECONDARY_ADMIN_GROUP_INCLUDE_ALL("mpls lsp secondary admin-group include-all"),
  MPLS_LSP_SECONDARY_ADMIN_GROUP_INCLUDE_ANY("mpls lsp secondary admin-group include-any"),
  MPLS_LSP_SECONDARY_PATH("mpls lsp secondary path"),
  NAT_DESTINATION_RULE_SET_RULE_THEN("nat destination rule-set rule then pool"),
  NAT_PROXY_ARP_INTERFACE("nat proxy-arp interface"),
  NAT_RULE_SET_FROM_INTERFACE("nat rule-set rule from interface"),
  NAT_RULE_SET_FROM_ROUTING_INSTANCE("nat rule-set rule from routing-instance"),
  NAT_RULE_SET_TO_INTERFACE("nat rule-set rule to interface"),
  NAT_RULE_SET_TO_ROUTING_INSTANCE("nat rule-set rule to routing-instance"),
  NAT_SOURCE_RULE_SET_RULE_THEN("nat source rule-set rule then pool"),
  NAT_STATIC_RULE_THEN_ROUTING_INSTANCE("nat static rule then routing-instance"),
  NAT_STATIC_RULE_SET_RULE_THEN("nat static rule-set rule then pool"),
  NTP_SERVER_ROUTING_INSTANCE("ntp server routing-instance"),
  NTP_SOURCE_ADDRESS_ROUTING_INSTANCE("ntp source-address routing-instance"),
  OSPF3_RIB_GROUP("ospf3 rib-group"),
  OSPF_AREA_INTERFACE("ospf area interface"),
  OSPF_EXPORT_POLICY("ospf export policy-statement"),
  OSPF_RIB_GROUP("ospf rib-group"),
  PKI_CA_PROFILE_ROUTING_INSTANCE("pki ca-profile routing-instance"),
  POLICY_STATEMENT_FROM_AS_PATH("policy-statement from as-path"),
  POLICY_STATEMENT_FROM_AS_PATH_GROUP("policy-statement from as-path-group"),
  POLICY_STATEMENT_FROM_COMMUNITY("policy-statement from community"),
  POLICY_STATEMENT_FROM_CONDITION("policy-statement from condition"),
  POLICY_STATEMENT_FROM_INSTANCE("policy-statement from instance"),
  POLICY_STATEMENT_FROM_INTERFACE("policy-statement from interface"),
  POLICY_STATEMENT_POLICY("policy-statement policy"),
  POLICY_STATEMENT_PREFIX_LIST("policy-statement prefix-list"),
  POLICY_STATEMENT_PREFIX_LIST_FILTER("policy-statement prefix-list-filter"),
  POLICY_STATEMENT_RTF_PREFIX_LIST("policy-statement rtf-prefix-list"),
  POLICY_STATEMENT_TERM_DEFINITION("policy-statement term"),
  POLICY_STATEMENT_THEN_ADD_COMMUNITY("policy-statement then add community"),
  POLICY_STATEMENT_THEN_DAMPING("policy-statement then damping"),
  POLICY_STATEMENT_THEN_DELETE_COMMUNITY("policy-statement then delete community"),
  POLICY_STATEMENT_THEN_SET_COMMUNITY("policy-statement then set community"),
  POLICY_STATEMENT_THEN_TUNNEL_ATTRIBUTE("policy-statement then tunnel-attribute"),
  POLICY_STATEMENT_TO_POLICY("policy-statement to policy"),
  RESOLUTION_RIB_IMPORT_POLICY("routing-instance resolution rib import"),
  ROUTING_OPTIONS_RIB_GROUPS_IMPORT_POLICY("routing-options rib-groups import-policy"),
  ROUTING_INSTANCE_EVPN_IP_PREFIX_ROUTES_EXPORT("routing-instance evpn ip-prefix-routes export"),
  ROUTING_INSTANCE_EVPN_IP_PREFIX_ROUTES_IMPORT("routing-instance evpn ip-prefix-routes import"),
  ROUTING_INSTANCE_INTERFACE("routing-instance interface"),
  ROUTING_INSTANCE_SELF_REFERENCE("routing-instance"),
  ROUTING_INSTANCE_VRF_EXPORT("routing-instance vrf-export"),
  ROUTING_INSTANCE_VRF_IMPORT("routing-instance vrf-import"),
  ROUTING_OPTIONS_INSTANCE_EXPORT("routing-options instance-export"),
  ROUTING_OPTIONS_INSTANCE_IMPORT("routing-options instance-import"),
  SECURITY_POLICY_DEFINITION("security policy"),
  SECURITY_POLICY_TERM_DEFINITION("security policy term"),
  SECURITY_POLICY_MATCH_APPLICATION("security policy match application"),
  SECURITY_PROFILE_LOGICAL_SYSTEM("security-profile logical-system"),
  SECURITY_ZONES_SECURITY_ZONES_INTERFACE("security zones security-zone interfaces"),
  SNMP_COMMUNITY_LOGICAL_SYSTEM("snmp community logical-system"),
  SNMP_COMMUNITY_CLIENT_LIST_NAME("snmp community client-list-name"),
  SNMP_COMMUNITY_ROUTING_INSTANCE("snmp community routing-instance"),
  STATIC_NDP_L2_INTERFACE("static NDP l2-interface"),
  STATIC_ROUTE_NEXT_HOP_INTERFACE("static route next-hop"),
  SWITCH_OPTIONS_VRF_EXPORT("switch-options vrf-export"),
  SWITCH_OPTIONS_VRF_IMPORT("switch-options vrf-import"),
  SYSLOG_HOST_ROUTING_INSTANCE("syslog host routing-instance"),
  TACPLUS_SERVER_ROUTING_INSTANCE("tacplus-server routing-instance"),
  RSTP_INTERFACE("rstp interface"),
  STP_INTERFACE("stp interface"),
  SYSTEM_SERVICES_DNS_PROXY_INTERFACE("system services dns dns-proxy interface"),
  VLAN_INTERFACE("vlan interface"),
  VLAN_ISOLATED_VLAN("vlan isolated-vlan"),
  VLAN_L3_INTERFACE("vlan l3-interface"),
  VSTP_INTERFACE("vstp interface"),
  VSTP_VLAN("vstp vlan"),
  VTEP_SOURCE_INTERFACE("routing-instances vtep-source-interface");

  private final String _description;

  JuniperStructureUsage(String description) {
    _description = description;
  }

  @Override
  public String getDescription() {
    return _description;
  }
}
