package org.batfish.grammar.fortios;

import static com.google.common.base.MoreObjects.firstNonNull;
import static org.batfish.grammar.fortios.FortiosLexer.UNQUOTED_WORD_CHARS;
import static org.batfish.representation.fortios.FortiosConfiguration.DEFAULT_VDOM;
import static org.batfish.representation.fortios.FortiosConfiguration.computeVdomObjectName;
import static org.batfish.representation.fortios.FortiosStructureUsage.BGP_UPDATE_SOURCE_INTERFACE;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Range;
import com.google.common.primitives.Ints;
import com.google.common.primitives.Longs;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ErrorNode;
import org.antlr.v4.runtime.tree.TerminalNode;
import org.apache.commons.lang3.SerializationUtils;
import org.batfish.common.Warnings;
import org.batfish.common.Warnings.ParseWarning;
import org.batfish.datamodel.ConcreteInterfaceAddress;
import org.batfish.datamodel.ConcreteInterfaceAddress6;
import org.batfish.datamodel.IntegerSpace;
import org.batfish.datamodel.Ip;
import org.batfish.datamodel.Ip6;
import org.batfish.datamodel.IpWildcard;
import org.batfish.datamodel.IpsecEncapsulationMode;
import org.batfish.datamodel.LongSpace;
import org.batfish.datamodel.Prefix;
import org.batfish.datamodel.Prefix6;
import org.batfish.grammar.BatfishCombinedParser;
import org.batfish.grammar.SilentSyntaxListener;
import org.batfish.grammar.UnrecognizedLineToken;
import org.batfish.grammar.fortios.FortiosParser.Access_list_nameContext;
import org.batfish.grammar.fortios.FortiosParser.Access_list_or_prefix_list_nameContext;
import org.batfish.grammar.fortios.FortiosParser.Acl_rule_numberContext;
import org.batfish.grammar.fortios.FortiosParser.Address6_typeContext;
import org.batfish.grammar.fortios.FortiosParser.Address_nameContext;
import org.batfish.grammar.fortios.FortiosParser.Address_namesContext;
import org.batfish.grammar.fortios.FortiosParser.Address_typeContext;
import org.batfish.grammar.fortios.FortiosParser.Addrgrp_typeContext;
import org.batfish.grammar.fortios.FortiosParser.Allow_or_denyContext;
import org.batfish.grammar.fortios.FortiosParser.Bgp_asContext;
import org.batfish.grammar.fortios.FortiosParser.Bgp_neighbor_idContext;
import org.batfish.grammar.fortios.FortiosParser.Bgp_network_idContext;
import org.batfish.grammar.fortios.FortiosParser.Bgp_remote_asContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa6_config_addressContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa6_config_taggingContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa6_editContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa6_renameContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa6_set_commentContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa6_set_end_ipContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa6_set_fabric_objectContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa6_set_ip6Context;
import org.batfish.grammar.fortios.FortiosParser.Cfa6_set_not_extractedContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa6_set_start_ipContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa6_set_typeContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa_editContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa_renameContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa_set_allow_routingContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa_set_associated_interfaceContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa_set_commentContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa_set_end_ipContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa_set_fabric_objectContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa_set_interfaceContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa_set_start_ipContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa_set_subnetContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa_set_typeContext;
import org.batfish.grammar.fortios.FortiosParser.Cfa_set_wildcardContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp6_append_exclude_memberContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp6_append_memberContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp6_editContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp6_renameContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp6_set_commentContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp6_set_excludeContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp6_set_exclude_memberContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp6_set_fabric_objectContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp6_set_memberContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp_append_exclude_memberContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp_append_memberContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp_editContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp_renameContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp_set_commentContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp_set_excludeContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp_set_exclude_memberContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp_set_fabric_objectContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp_set_memberContext;
import org.batfish.grammar.fortios.FortiosParser.Cfaddrgrp_set_typeContext;
import org.batfish.grammar.fortios.FortiosParser.Cfisn_editContext;
import org.batfish.grammar.fortios.FortiosParser.Cfisne_set_internet_service_idContext;
import org.batfish.grammar.fortios.FortiosParser.Cfisne_set_typeContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_append_dstaddrContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_append_dstintfContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_append_serviceContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_append_srcaddrContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_append_srcintfContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_cloneContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_deleteContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_editContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_moveContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_set_actionContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_set_commentsContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_set_dstaddrContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_set_dstaddr_negateContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_set_dstintfContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_set_nameContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_set_serviceContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_set_service_negateContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_set_srcaddrContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_set_srcaddr_negateContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_set_srcintfContext;
import org.batfish.grammar.fortios.FortiosParser.Cfp_set_statusContext;
import org.batfish.grammar.fortios.FortiosParser.Cfsc_editContext;
import org.batfish.grammar.fortios.FortiosParser.Cfsc_renameContext;
import org.batfish.grammar.fortios.FortiosParser.Cfsc_set_commentContext;
import org.batfish.grammar.fortios.FortiosParser.Cfsc_set_icmpcodeContext;
import org.batfish.grammar.fortios.FortiosParser.Cfsc_set_icmptypeContext;
import org.batfish.grammar.fortios.FortiosParser.Cfsc_set_protocolContext;
import org.batfish.grammar.fortios.FortiosParser.Cfsc_set_protocol_numberContext;
import org.batfish.grammar.fortios.FortiosParser.Cfsc_set_sctp_portrangeContext;
import org.batfish.grammar.fortios.FortiosParser.Cfsc_set_tcp_portrangeContext;
import org.batfish.grammar.fortios.FortiosParser.Cfsc_set_udp_portrangeContext;
import org.batfish.grammar.fortios.FortiosParser.Cfsc_unset_icmpcodeContext;
import org.batfish.grammar.fortios.FortiosParser.Cfsc_unset_icmptypeContext;
import org.batfish.grammar.fortios.FortiosParser.Cfsg_editContext;
import org.batfish.grammar.fortios.FortiosParser.Cfsg_renameContext;
import org.batfish.grammar.fortios.FortiosParser.Cfsg_set_commentContext;
import org.batfish.grammar.fortios.FortiosParser.Cfsg_set_memberContext;
import org.batfish.grammar.fortios.FortiosParser.Cfsga_memberContext;
import org.batfish.grammar.fortios.FortiosParser.Cfv_editContext;
import org.batfish.grammar.fortios.FortiosParser.Cfv_set_extintfContext;
import org.batfish.grammar.fortios.FortiosParser.Cfv_set_extipContext;
import org.batfish.grammar.fortios.FortiosParser.Cfv_set_extportContext;
import org.batfish.grammar.fortios.FortiosParser.Cfv_set_filterContext;
import org.batfish.grammar.fortios.FortiosParser.Cfv_set_portforwardContext;
import org.batfish.grammar.fortios.FortiosParser.Cfv_set_protocolContext;
import org.batfish.grammar.fortios.FortiosParser.Cfv_set_statusContext;
import org.batfish.grammar.fortios.FortiosParser.Cfv_set_typeContext;
import org.batfish.grammar.fortios.FortiosParser.Cr_bgpContext;
import org.batfish.grammar.fortios.FortiosParser.Cral_editContext;
import org.batfish.grammar.fortios.FortiosParser.Crale_set_commentsContext;
import org.batfish.grammar.fortios.FortiosParser.Cralecr_editContext;
import org.batfish.grammar.fortios.FortiosParser.Cralecre_set_actionContext;
import org.batfish.grammar.fortios.FortiosParser.Cralecre_set_exact_matchContext;
import org.batfish.grammar.fortios.FortiosParser.Cralecre_set_prefixContext;
import org.batfish.grammar.fortios.FortiosParser.Cralecre_set_wildcardContext;
import org.batfish.grammar.fortios.FortiosParser.Crb_set_asContext;
import org.batfish.grammar.fortios.FortiosParser.Crb_set_router_idContext;
import org.batfish.grammar.fortios.FortiosParser.Crbcn_editContext;
import org.batfish.grammar.fortios.FortiosParser.Crbcne_set_next_hop_selfContext;
import org.batfish.grammar.fortios.FortiosParser.Crbcne_set_remote_asContext;
import org.batfish.grammar.fortios.FortiosParser.Crbcne_set_route_map_inContext;
import org.batfish.grammar.fortios.FortiosParser.Crbcne_set_route_map_outContext;
import org.batfish.grammar.fortios.FortiosParser.Crbcr_set_statusContext;
import org.batfish.grammar.fortios.FortiosParser.Crpl_editContext;
import org.batfish.grammar.fortios.FortiosParser.Crple_set_commentsContext;
import org.batfish.grammar.fortios.FortiosParser.Crplecr_editContext;
import org.batfish.grammar.fortios.FortiosParser.Crplecre_set_actionContext;
import org.batfish.grammar.fortios.FortiosParser.Crplecre_set_geContext;
import org.batfish.grammar.fortios.FortiosParser.Crplecre_set_leContext;
import org.batfish.grammar.fortios.FortiosParser.Crplecre_set_prefixContext;
import org.batfish.grammar.fortios.FortiosParser.Crplecre_unset_geContext;
import org.batfish.grammar.fortios.FortiosParser.Crplecre_unset_leContext;
import org.batfish.grammar.fortios.FortiosParser.Crrm_editContext;
import org.batfish.grammar.fortios.FortiosParser.Crrme_set_commentsContext;
import org.batfish.grammar.fortios.FortiosParser.Crrmecr_editContext;
import org.batfish.grammar.fortios.FortiosParser.Crrmecre_set_actionContext;
import org.batfish.grammar.fortios.FortiosParser.Crrmecre_set_match_ip_addressContext;
import org.batfish.grammar.fortios.FortiosParser.Crs_editContext;
import org.batfish.grammar.fortios.FortiosParser.Crs_set_blackholeContext;
import org.batfish.grammar.fortios.FortiosParser.Crs_set_deviceContext;
import org.batfish.grammar.fortios.FortiosParser.Crs_set_distanceContext;
import org.batfish.grammar.fortios.FortiosParser.Crs_set_dstContext;
import org.batfish.grammar.fortios.FortiosParser.Crs_set_gatewayContext;
import org.batfish.grammar.fortios.FortiosParser.Crs_set_sdwanContext;
import org.batfish.grammar.fortios.FortiosParser.Crs_set_sdwan_zoneContext;
import org.batfish.grammar.fortios.FortiosParser.Crs_set_statusContext;
import org.batfish.grammar.fortios.FortiosParser.Crs_set_vrfContext;
import org.batfish.grammar.fortios.FortiosParser.Cs_replacemsgContext;
import org.batfish.grammar.fortios.FortiosParser.Cs_sdwanContext;
import org.batfish.grammar.fortios.FortiosParser.Csd_set_statusContext;
import org.batfish.grammar.fortios.FortiosParser.Csdm_editContext;
import org.batfish.grammar.fortios.FortiosParser.Csdm_set_gatewayContext;
import org.batfish.grammar.fortios.FortiosParser.Csdm_set_interfaceContext;
import org.batfish.grammar.fortios.FortiosParser.Csdm_set_statusContext;
import org.batfish.grammar.fortios.FortiosParser.Csdm_set_zoneContext;
import org.batfish.grammar.fortios.FortiosParser.Csdz_editContext;
import org.batfish.grammar.fortios.FortiosParser.Csg_hostnameContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_append_memberContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_clear_memberContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_editContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_set_aliasContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_set_descriptionContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_set_interfaceContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_set_ipContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_set_memberContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_set_mtuContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_set_mtu_overrideContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_set_secondary_ipContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_set_speedContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_set_statusContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_set_typeContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_set_vdomContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_set_vlanidContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_set_vrfContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_unselect_memberContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_unset_aliasContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_unset_descriptionContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_unset_interfaceContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_unset_ipContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_unset_memberContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_unset_mtuContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_unset_mtu_overrideContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_unset_secondary_ipContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_unset_speedContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_unset_statusContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_unset_typeContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_unset_vdomContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_unset_vlanidContext;
import org.batfish.grammar.fortios.FortiosParser.Csi_unset_vrfContext;
import org.batfish.grammar.fortios.FortiosParser.Csiecsip_editContext;
import org.batfish.grammar.fortios.FortiosParser.Csiecsipe_set_ipContext;
import org.batfish.grammar.fortios.FortiosParser.Csiecv6_set_ip6_addressContext;
import org.batfish.grammar.fortios.FortiosParser.Csiecv6_set_ip6_link_localContext;
import org.batfish.grammar.fortios.FortiosParser.Csiecv6_unset_ip6_addressContext;
import org.batfish.grammar.fortios.FortiosParser.Csiecv6_unset_ip6_link_localContext;
import org.batfish.grammar.fortios.FortiosParser.Csiecv6ce_editContext;
import org.batfish.grammar.fortios.FortiosParser.Csr_set_bufferContext;
import org.batfish.grammar.fortios.FortiosParser.Csr_unset_bufferContext;
import org.batfish.grammar.fortios.FortiosParser.Csz_append_interfaceContext;
import org.batfish.grammar.fortios.FortiosParser.Csz_editContext;
import org.batfish.grammar.fortios.FortiosParser.Csz_renameContext;
import org.batfish.grammar.fortios.FortiosParser.Csz_set_descriptionContext;
import org.batfish.grammar.fortios.FortiosParser.Csz_set_interfaceContext;
import org.batfish.grammar.fortios.FortiosParser.Csz_set_intrazoneContext;
import org.batfish.grammar.fortios.FortiosParser.Cvip1_editContext;
import org.batfish.grammar.fortios.FortiosParser.Cvip1_set_dhgrpContext;
import org.batfish.grammar.fortios.FortiosParser.Cvip1_set_interfaceContext;
import org.batfish.grammar.fortios.FortiosParser.Cvip1_set_local_gwContext;
import org.batfish.grammar.fortios.FortiosParser.Cvip1_set_proposalContext;
import org.batfish.grammar.fortios.FortiosParser.Cvip1_set_psksecretContext;
import org.batfish.grammar.fortios.FortiosParser.Cvip1_set_remote_gwContext;
import org.batfish.grammar.fortios.FortiosParser.Cvip1_set_typeContext;
import org.batfish.grammar.fortios.FortiosParser.Cvip2_editContext;
import org.batfish.grammar.fortios.FortiosParser.Cvip2_set_dhgrpContext;
import org.batfish.grammar.fortios.FortiosParser.Cvip2_set_dst_subnetContext;
import org.batfish.grammar.fortios.FortiosParser.Cvip2_set_encapsulationContext;
import org.batfish.grammar.fortios.FortiosParser.Cvip2_set_pfsContext;
import org.batfish.grammar.fortios.FortiosParser.Cvip2_set_phase1nameContext;
import org.batfish.grammar.fortios.FortiosParser.Cvip2_set_proposalContext;
import org.batfish.grammar.fortios.FortiosParser.Cvip2_set_src_subnetContext;
import org.batfish.grammar.fortios.FortiosParser.Device_hostnameContext;
import org.batfish.grammar.fortios.FortiosParser.Double_quoted_stringContext;
import org.batfish.grammar.fortios.FortiosParser.Enable_or_disableContext;
import org.batfish.grammar.fortios.FortiosParser.Fortios_configurationContext;
import org.batfish.grammar.fortios.FortiosParser.Interface_aliasContext;
import org.batfish.grammar.fortios.FortiosParser.Interface_nameContext;
import org.batfish.grammar.fortios.FortiosParser.Interface_namesContext;
import org.batfish.grammar.fortios.FortiosParser.Interface_or_zone_nameContext;
import org.batfish.grammar.fortios.FortiosParser.Interface_or_zone_namesContext;
import org.batfish.grammar.fortios.FortiosParser.Interface_speedContext;
import org.batfish.grammar.fortios.FortiosParser.Interface_typeContext;
import org.batfish.grammar.fortios.FortiosParser.Internet_service_idContext;
import org.batfish.grammar.fortios.FortiosParser.Internet_service_nameContext;
import org.batfish.grammar.fortios.FortiosParser.Internet_service_name_typeContext;
import org.batfish.grammar.fortios.FortiosParser.Ip_addressContext;
import org.batfish.grammar.fortios.FortiosParser.Ip_address_with_mask_or_prefixContext;
import org.batfish.grammar.fortios.FortiosParser.Ip_address_with_mask_or_prefix_or_anyContext;
import org.batfish.grammar.fortios.FortiosParser.Ip_prefixContext;
import org.batfish.grammar.fortios.FortiosParser.Ip_protocol_numberContext;
import org.batfish.grammar.fortios.FortiosParser.Ip_wildcardContext;
import org.batfish.grammar.fortios.FortiosParser.Ipv6_prefixContext;
import org.batfish.grammar.fortios.FortiosParser.MtuContext;
import org.batfish.grammar.fortios.FortiosParser.Permit_or_denyContext;
import org.batfish.grammar.fortios.FortiosParser.Policy_actionContext;
import org.batfish.grammar.fortios.FortiosParser.Policy_nameContext;
import org.batfish.grammar.fortios.FortiosParser.Policy_numberContext;
import org.batfish.grammar.fortios.FortiosParser.Policy_statusContext;
import org.batfish.grammar.fortios.FortiosParser.Port_rangeContext;
import org.batfish.grammar.fortios.FortiosParser.Prefix_list_actionContext;
import org.batfish.grammar.fortios.FortiosParser.Prefix_list_lengthContext;
import org.batfish.grammar.fortios.FortiosParser.Prefix_list_nameContext;
import org.batfish.grammar.fortios.FortiosParser.Prefix_list_rule_numberContext;
import org.batfish.grammar.fortios.FortiosParser.Replacemsg_major_typeContext;
import org.batfish.grammar.fortios.FortiosParser.Replacemsg_minor_typeContext;
import org.batfish.grammar.fortios.FortiosParser.Route_distanceContext;
import org.batfish.grammar.fortios.FortiosParser.Route_map_actionContext;
import org.batfish.grammar.fortios.FortiosParser.Route_map_nameContext;
import org.batfish.grammar.fortios.FortiosParser.S_vdom_wrapperContext;
import org.batfish.grammar.fortios.FortiosParser.Service_nameContext;
import org.batfish.grammar.fortios.FortiosParser.Service_namesContext;
import org.batfish.grammar.fortios.FortiosParser.Service_port_rangeContext;
import org.batfish.grammar.fortios.FortiosParser.Service_port_rangesContext;
import org.batfish.grammar.fortios.FortiosParser.Service_protocolContext;
import org.batfish.grammar.fortios.FortiosParser.Single_quoted_stringContext;
import org.batfish.grammar.fortios.FortiosParser.StrContext;
import org.batfish.grammar.fortios.FortiosParser.Subnet_maskContext;
import org.batfish.grammar.fortios.FortiosParser.Svw_editContext;
import org.batfish.grammar.fortios.FortiosParser.Uint16Context;
import org.batfish.grammar.fortios.FortiosParser.Uint8Context;
import org.batfish.grammar.fortios.FortiosParser.Up_or_downContext;
import org.batfish.grammar.fortios.FortiosParser.Vip_protocolContext;
import org.batfish.grammar.fortios.FortiosParser.Vip_typeContext;
import org.batfish.grammar.fortios.FortiosParser.VlanidContext;
import org.batfish.grammar.fortios.FortiosParser.VrfContext;
import org.batfish.grammar.fortios.FortiosParser.WordContext;
import org.batfish.grammar.fortios.FortiosParser.Zone_nameContext;
import org.batfish.grammar.silent_syntax.SilentSyntaxCollection;
import org.batfish.representation.fortios.AccessList;
import org.batfish.representation.fortios.AccessListRule;
import org.batfish.representation.fortios.Address;
import org.batfish.representation.fortios.Address6;
import org.batfish.representation.fortios.Addrgrp;
import org.batfish.representation.fortios.BatfishUUID;
import org.batfish.representation.fortios.BgpNeighbor;
import org.batfish.representation.fortios.BgpNetwork;
import org.batfish.representation.fortios.BgpRedistribution;
import org.batfish.representation.fortios.FortiosConfiguration;
import org.batfish.representation.fortios.FortiosStructureType;
import org.batfish.representation.fortios.FortiosStructureUsage;
import org.batfish.representation.fortios.Interface;
import org.batfish.representation.fortios.Interface.Speed;
import org.batfish.representation.fortios.Interface.Type;
import org.batfish.representation.fortios.InternetServiceName;
import org.batfish.representation.fortios.IpsecPhase1Interface;
import org.batfish.representation.fortios.IpsecPhase2Interface;
import org.batfish.representation.fortios.OspfInterface;
import org.batfish.representation.fortios.OspfNetwork;
import org.batfish.representation.fortios.OspfRedistribution;
import org.batfish.representation.fortios.Policy;
import org.batfish.representation.fortios.Policy.Action;
import org.batfish.representation.fortios.Policy.Status;
import org.batfish.representation.fortios.PrefixList;
import org.batfish.representation.fortios.PrefixListRule;
import org.batfish.representation.fortios.Replacemsg;
import org.batfish.representation.fortios.RouteMap;
import org.batfish.representation.fortios.RouteMapRule;
import org.batfish.representation.fortios.Sdwan;
import org.batfish.representation.fortios.SdwanMember;
import org.batfish.representation.fortios.SecondaryIp;
import org.batfish.representation.fortios.Service;
import org.batfish.representation.fortios.Service.Protocol;
import org.batfish.representation.fortios.ServiceGroup;
import org.batfish.representation.fortios.StaticRoute;
import org.batfish.representation.fortios.Vip;
import org.batfish.representation.fortios.Zone;
import org.batfish.representation.fortios.Zone.IntrazoneAction;

/**
 * Given a parse tree, builds a {@link FortiosConfiguration} that has been prepopulated with
 * metadata and defaults by {@link FortiosPreprocessor}.
 */
public final class FortiosConfigurationBuilder extends FortiosParserBaseListener
    implements SilentSyntaxListener {

  public FortiosConfigurationBuilder(
      String text,
      FortiosCombinedParser parser,
      Warnings warnings,
      FortiosConfiguration configuration,
      SilentSyntaxCollection silentSyntax) {
    _text = text;
    _parser = parser;
    _w = warnings;
    _c = configuration;
    _silentSyntax = silentSyntax;
  }

  /** Get a new, unique BatfishUUID. */
  public @Nonnull BatfishUUID getUUID() {
    return new BatfishUUID(_uuidSequenceNumber++);
  }

  @Override
  public String getInputText() {
    return _text;
  }

  @Override
  public BatfishCombinedParser<?, ?> getParser() {
    return _parser;
  }

  @Override
  public Warnings getWarnings() {
    return _w;
  }

  @Override
  public void exitFortios_configuration(Fortios_configurationContext ctx) {
    // After renaming is complete, generate object names from UUIDs
    for (Policy policy : _c.getPolicies().values()) {
      policy.setSrcAddr(toNames(policy.getSrcAddrUUIDs()));
      policy.setDstAddr(toNames(policy.getDstAddrUUIDs()));
      policy.setService(toNames(policy.getServiceUUIDs()));
      policy.setDstIntfZones(toNames(policy.getDstIntfZoneUUIDs()));
      policy.setSrcIntfZones(toNames(policy.getSrcIntfZoneUUIDs()));
    }

    for (ServiceGroup group : _c.getServiceGroups().values()) {
      group.setMember(toNames(group.getMemberUUIDs()));
    }

    for (Addrgrp group : _c.getAddrgrps().values()) {
      group.setExcludeMember(toNames(group.getExcludeMemberUUIDs()));
      group.setMember(toNames(group.getMemberUUIDs()));
    }

    for (Addrgrp group : _c.getAddrgrp6s().values()) {
      group.setExcludeMember(toNames(group.getExcludeMemberUUIDs()));
      group.setMember(toNames(group.getMemberUUIDs()));
    }

    for (Address address : _c.getAddresses().values()) {
      BatfishUUID uuid = address.getAssociatedInterfaceZoneUUID();
      if (uuid != null) {
        address.setAssociatedInterfaceZone(toName(uuid));
      }
    }
  }

  /**
   * Convert set of {@link BatfishUUID} to a set of {@link
   * org.batfish.representation.fortios.FortiosRenameableObject} names
   */
  private Set<String> toNames(Set<BatfishUUID> uuids) {
    return uuids.stream().map(this::toName).collect(ImmutableSet.toImmutableSet());
  }

  private String toName(BatfishUUID uuid) {
    return _c.getRenameableObjects().get(uuid).getName();
  }

  @Override
  public void exitCsg_hostname(Csg_hostnameContext ctx) {
    toString(ctx, ctx.host).ifPresent(_c::setHostname);
  }

  @Override
  public void enterCs_sdwan(Cs_sdwanContext ctx) {
    _currentSdwan = _c.getSdwans().computeIfAbsent(_currentVdom, vdom -> new Sdwan());
    if (!_c.getZones().containsKey(Sdwan.DEFAULT_ZONE)) {
      defineSdwanZone(new Zone(Sdwan.DEFAULT_ZONE, getUUID()), ctx);
    }
  }

  @Override
  public void exitCs_sdwan(Cs_sdwanContext ctx) {
    _currentSdwan = null;
    // Zone interfaces come from the members of the VDOMs that have SD-WAN enabled
    _c.getZones().values().stream()
        .filter(Zone::getSdwan)
        .forEach(zone -> zone.getInterface().clear());
    _c.getSdwans().values().stream()
        .filter(Sdwan::getStatusEffective)
        .flatMap(sdwan -> sdwan.getMembers().values().stream())
        .forEach(member ->
            _c.getZones().get(member.getZoneEffective()).getInterface().add(member.getInterface()));
  }

  @Override
  public void exitCsd_set_status(Csd_set_statusContext ctx) {
    _currentSdwan.setStatus(toBoolean(ctx.enabled));
  }

  private void defineSdwanZone(Zone zone, ParserRuleContext ctx) {
    String name = zone.getName();
    zone.setSdwan(true);
    _c.defineStructure(FortiosStructureType.ZONE, name, ctx);
    _c.referenceStructure(
        FortiosStructureType.ZONE,
        name,
        FortiosStructureUsage.SDWAN_ZONE_SELF_REF,
        ctx.start.getLine());
    _c.getZones().put(name, zone);
    _c.getRenameableObjects().put(zone.getBatfishUUID(), zone);
  }

  @Override
  public void exitCsdz_edit(Csdz_editContext ctx) {
    Optional<String> maybeName = toString(ctx, ctx.zone_name());
    if (!maybeName.isPresent()) {
      warn(ctx, "SD-WAN zone edit block ignored: name is invalid");
      return;
    }
    String name = maybeName.get();
    Zone existing = _c.getZones().get(name);
    if (_c.getInterfaces().containsKey(name)) {
      warn(ctx, "SD-WAN zone edit block ignored: name conflicts with a system interface name");
    } else if (existing != null && !existing.getSdwan()) {
      warn(ctx, "SD-WAN zone edit block ignored: name conflicts with a system zone name");
    } else {
      defineSdwanZone(existing != null ? existing : new Zone(name, getUUID()), ctx);
    }
  }

  @Override
  public void enterCsdm_edit(Csdm_editContext ctx) {
    Optional<Long> seqNum =
        toLongInSpace(
            ctx, ctx.member_num().str(), SDWAN_MEMBER_NUM_SPACE, "SD-WAN member sequence number");
    SdwanMember existing =
        seqNum.map(Object::toString).map(_currentSdwan.getMembers()::get).orElse(null);
    _currentSdwanMember =
        existing != null
            ? SerializationUtils.clone(existing)
            : new SdwanMember(toString(ctx.member_num().str()));
    _currentSdwanMemberNumValid = seqNum.isPresent();
  }

  @Override
  public void exitCsdm_edit(Csdm_editContext ctx) {
    if (!_currentSdwanMemberNumValid) {
      warn(ctx, "SD-WAN member edit block ignored: sequence number is invalid");
    } else if (_currentSdwanMember.getInterface() == null) {
      warn(ctx, "SD-WAN member edit block ignored: interface must be set");
    } else {
      _currentSdwan.getMembers().put(_currentSdwanMember.getSeqNum(), _currentSdwanMember);
    }
    _currentSdwanMember = null;
  }

  @Override
  public void exitCsdm_set_gateway(Csdm_set_gatewayContext ctx) {
    _currentSdwanMember.setGateway(toIp(ctx.gateway));
  }

  @Override
  public void exitCsdm_set_interface(Csdm_set_interfaceContext ctx) {
    String name = toString(ctx.iface.str());
    int line = ctx.start.getLine();
    if (!_c.getInterfaces().containsKey(name)) {
      _c.undefined(
          FortiosStructureType.INTERFACE, name, FortiosStructureUsage.SDWAN_MEMBER_INTERFACE, line);
      warn(
          ctx,
          String.format(
              "Interface %s is undefined and cannot be added to SD-WAN member %s",
              name, _currentSdwanMember.getSeqNum()));
      return;
    }
    boolean inSystemZone =
        _c.getZones().values().stream()
            .anyMatch(zone -> !zone.getSdwan() && zone.getInterface().contains(name));
    boolean inOtherMember =
        _currentSdwan.getMembers().values().stream()
            .anyMatch(member ->
                !member.getSeqNum().equals(_currentSdwanMember.getSeqNum())
                    && name.equals(member.getInterface()));
    if (inSystemZone || inOtherMember) {
      warn(
          ctx,
          String.format(
              "Interface %s is already in a zone or SD-WAN member and cannot be added to SD-WAN"
                  + " member %s",
              name, _currentSdwanMember.getSeqNum()));
      return;
    }
    _c.referenceStructure(
        FortiosStructureType.INTERFACE, name, FortiosStructureUsage.SDWAN_MEMBER_INTERFACE, line);
    _currentSdwanMember.setInterface(name);
  }

  @Override
  public void exitCsdm_set_status(Csdm_set_statusContext ctx) {
    _currentSdwanMember.setStatus(toBoolean(ctx.enabled));
  }

  @Override
  public void exitCsdm_set_zone(Csdm_set_zoneContext ctx) {
    toSdwanZone(ctx, ctx.zone, FortiosStructureUsage.SDWAN_MEMBER_ZONE)
        .ifPresent(_currentSdwanMember::setZone);
  }

  /** Returns the name of the referenced SD-WAN zone, or empty if there is no such zone. */
  private Optional<String> toSdwanZone(
      ParserRuleContext ctx, Zone_nameContext zoneName, FortiosStructureUsage usage) {
    String name = toString(zoneName.str());
    Zone zone = _c.getZones().get(name);
    if (zone == null || !zone.getSdwan()) {
      _c.undefined(FortiosStructureType.ZONE, name, usage, ctx.start.getLine());
      warn(ctx, String.format("SD-WAN zone %s is undefined", name));
      return Optional.empty();
    }
    _c.referenceStructure(FortiosStructureType.ZONE, name, usage, ctx.start.getLine());
    return Optional.of(name);
  }

  @Override
  public void exitCrs_set_sdwan_zone(Crs_set_sdwan_zoneContext ctx) {
    ImmutableSet.Builder<String> zones = ImmutableSet.builder();
    for (Zone_nameContext zoneName : ctx.zones.zone_name()) {
      Optional<String> zone =
          toSdwanZone(ctx, zoneName, FortiosStructureUsage.STATIC_ROUTE_SDWAN_ZONE);
      if (!zone.isPresent()) {
        return;
      }
      zones.add(zone.get());
    }
    _currentStaticRoute.setSdwanZones(zones.build());
  }

  @Override
  public void enterCs_replacemsg(Cs_replacemsgContext ctx) {
    String majorType = toString(ctx.major_type);
    Optional<String> maybeMinorType = toString(ctx, ctx.minor_type);
    if (!maybeMinorType.isPresent()) {
      _currentReplacemsg = new Replacemsg(); // dummy
      return;
    }
    _currentReplacemsg =
        _c.getReplacemsgs()
            .computeIfAbsent(majorType, n -> new HashMap<>())
            .computeIfAbsent(maybeMinorType.get(), n -> new Replacemsg());
  }

  @Override
  public void exitCs_replacemsg(Cs_replacemsgContext ctx) {
    _currentReplacemsg = null;
  }

  @Override
  public void exitCsr_set_buffer(Csr_set_bufferContext ctx) {
    _currentReplacemsg.setBuffer(toString(ctx.buffer));
  }

  @Override
  public void exitCsr_unset_buffer(Csr_unset_bufferContext ctx) {
    _currentReplacemsg.setBuffer(null);
  }

  @Override
  public void exitCfa_rename(Cfa_renameContext ctx) {
    Optional<String> currentNameOpt = toString(ctx, ctx.current_name);
    Optional<String> newNameOpt = toString(ctx, ctx.new_name);
    assert currentNameOpt.isPresent();
    assert newNameOpt.isPresent();

    String currentName = currentVdomObjectName(currentNameOpt.get());
    String newName = currentVdomObjectName(newNameOpt.get());
    if (!_c.getAddresses().containsKey(currentName)) {
      warnRenameNonExistent(ctx, currentName, FortiosStructureType.ADDRESS);
      return;
    }
    if (_c.getAddresses().containsKey(newName) || _c.getAddrgrps().containsKey(newName)) {
      // TODO handle conflicting renames
      warnRenameConflict(ctx, currentName, newName, FortiosStructureType.ADDRESS);
      return;
    }
    // Rename refs / def
    _c.renameStructure(
        currentName,
        newName,
        FortiosStructureType.ADDRESS,
        ImmutableSet.of(FortiosStructureType.ADDRESS, FortiosStructureType.ADDRGRP));
    // Rename the object itself
    Address currentAddress = _c.getAddresses().remove(currentName);
    currentAddress.setName(newName);
    _c.getAddresses().put(newName, currentAddress);
    // Add the rename as part of the def
    _c.defineStructure(FortiosStructureType.ADDRESS, newName, ctx);
  }

  @Override
  public void enterCfa_edit(FortiosParser.Cfa_editContext ctx) {
    Optional<String> name = toString(ctx, ctx.address_name()).map(this::currentVdomObjectName);
    Address existingAddress = name.map(_c.getAddresses()::get).orElse(null);
    if (existingAddress != null) {
      // Make a clone to edit
      _currentAddress = SerializationUtils.clone(existingAddress);
    } else {
      _currentAddress =
          new Address(currentVdomObjectName(toString(ctx.address_name().str())), getUUID());
    }
    _currentAddressNameValid = name.isPresent();
  }

  @Override
  public void exitCfa_edit(Cfa_editContext ctx) {
    // If edited address is valid, add/update the entry in VS addresses map.
    String invalidReason = addressValid(_currentAddress, _currentAddressNameValid);
    if (invalidReason == null) {
      _c.defineStructure(FortiosStructureType.ADDRESS, _currentAddress.getName(), ctx);
      _c.getAddresses().put(_currentAddress.getName(), _currentAddress);
      _c.getRenameableObjects().put(_currentAddress.getBatfishUUID(), _currentAddress);
    } else {
      warn(ctx, String.format("Address edit block ignored: %s", invalidReason));
    }
    _currentAddress = null;
  }

  @Override
  public void exitCfa_set_allow_routing(Cfa_set_allow_routingContext ctx) {
    _currentAddress.setAllowRouting(toBoolean(ctx.value));
    todo(ctx);
  }

  @Override
  public void exitCfa_set_associated_interface(Cfa_set_associated_interfaceContext ctx) {
    Optional<String> optName = toString(ctx, ctx.name);
    if (!optName.isPresent()) {
      return;
    }
    // Permitted zone names are a superset of permitted interface names, so at this point we know
    // the name is a valid zone name, but it may or may not be a valid interface name.
    String name = optName.get();
    int line = ctx.start.getLine();

    if (_c.getZones().containsKey(name)) {
      _currentAddress.setAssociatedInterfaceZoneUUID(_c.getZones().get(name).getBatfishUUID());
      _c.referenceStructure(
          FortiosStructureType.ZONE,
          name,
          FortiosStructureUsage.ADDRESS_ASSOCIATED_INTERFACE,
          line);
      return;
    }

    if (_c.getInterfaces().containsKey(name)) {
      // Zoned interfaces can't be referenced in this context
      ImmutableSet<String> zonedIfaceNames =
          _c.getZones().values().stream()
              .map(Zone::getInterface)
              .flatMap(Collection::stream)
              .collect(ImmutableSet.toImmutableSet());
      if (zonedIfaceNames.contains(name)) {
        warn(ctx, "Cannot reference zoned interface " + name);
        return;
      }

      _currentAddress.setAssociatedInterface(name);
      _c.referenceStructure(
          FortiosStructureType.INTERFACE,
          name,
          FortiosStructureUsage.ADDRESS_ASSOCIATED_INTERFACE,
          line);
      return;
    }

    warn(ctx, "No interface or zone named " + name);
    _c.undefined(
        FortiosStructureType.INTERFACE_OR_ZONE,
        name,
        FortiosStructureUsage.ADDRESS_ASSOCIATED_INTERFACE,
        line);
  }

  @Override
  public void exitCfa_set_comment(Cfa_set_commentContext ctx) {
    _currentAddress.setComment(toString(ctx.comment));
  }

  @Override
  public void exitCfa_set_fabric_object(Cfa_set_fabric_objectContext ctx) {
    todo(ctx);
    _currentAddress.setFabricObject(toBoolean(ctx.value));
  }

  @Override
  public void exitCfa_set_start_ip(Cfa_set_start_ipContext ctx) {
    if (_currentAddress.getType() == Address.Type.IPRANGE) {
      _currentAddress.getTypeSpecificFields().setIp1(toIp(ctx.ip));
    } else {
      warn(ctx, "Cannot set start-ip for address type " + _currentAddress.getTypeEffective());
    }
  }

  @Override
  public void exitCfa_set_end_ip(Cfa_set_end_ipContext ctx) {
    if (_currentAddress.getType() == Address.Type.IPRANGE) {
      _currentAddress.getTypeSpecificFields().setIp2(toIp(ctx.ip));
    } else {
      warn(ctx, "Cannot set end-ip for address type " + _currentAddress.getTypeEffective());
    }
  }

  @Override
  public void exitCfa_set_interface(Cfa_set_interfaceContext ctx) {
    if (_currentAddress.getType() != Address.Type.INTERFACE_SUBNET) {
      warn(ctx, "Cannot set interface for address type " + _currentAddress.getTypeEffective());
      return;
    }
    Optional<String> name = toString(ctx, ctx.name);
    if (name.isPresent()) {
      if (_c.getInterfaces().containsKey(name.get())) {
        _currentAddress.getTypeSpecificFields().setInterface(name.get());
      } else {
        // TODO File undefined reference to interface
        warn(ctx, "No interface named " + name.get());
      }
    }
  }

  @Override
  public void exitCfa_set_subnet(Cfa_set_subnetContext ctx) {
    Address.Type currentType = _currentAddress.getTypeEffective();
    if (currentType == Address.Type.IPMASK || currentType == Address.Type.INTERFACE_SUBNET) {
      if (ctx.subnet.ip_prefix() != null) {
        Prefix prefix = toPrefix(ctx.subnet.ip_prefix());
        _currentAddress.getTypeSpecificFields().setIp1(prefix.getStartIp());
        // getPrefixWildcard returns a mask where the 1s indicate bits that DON'T matter,
        // so invert it to get the correct mask for FortiOS
        _currentAddress.getTypeSpecificFields().setIp2(prefix.getPrefixWildcard().inverted());
      } else {
        assert ctx.subnet.ip != null && ctx.subnet.mask != null;
        // Convert to wildcard to get canonicalized IP (CLI automatically zeroes out bits in the IP
        // that are zeros in the mask, even if the mask is invalid).
        IpWildcard wildcard = toIpWildcard(ctx.subnet.ip, ctx.subnet.mask, true);
        _currentAddress.getTypeSpecificFields().setIp1(wildcard.getIp());
        _currentAddress.getTypeSpecificFields().setIp2(toIp(ctx.subnet.mask));
      }
    } else {
      warn(ctx, "Cannot set subnet for address type " + currentType);
    }
  }

  @Override
  public void exitCfa_set_type(Cfa_set_typeContext ctx) {
    Address.Type newType = toAddressType(ctx.type);
    Address prevAddress = _c.getAddresses().get(_currentAddress.getName());
    if (prevAddress != null
        && validExcludeMemberType(prevAddress.getTypeEffective())
        && !validExcludeMemberType(newType)) {
      // Note: this can warn even when the type-change is okay / isn't used as addrgrp exclude
      warn(
          ctx,
          "If this address is used as an addrgrp exclude, the FortiOS CLI will reject this line");
    }
    _currentAddress.setType(newType);
  }

  @Override
  public void exitCfa_set_wildcard(Cfa_set_wildcardContext ctx) {
    if (_currentAddress.getType() == Address.Type.WILDCARD) {
      // Convert to wildcard; canonicalizes IP based on mask bits
      IpWildcard wildcard = toIpWildcard(ctx.wildcard, true);
      // Set IP and mask in _currentAddress. Invert mask bits because IpWildcard interprets set bits
      // as "don't matter" while FortiOS interprets unset bits as "don't matter".
      _currentAddress.getTypeSpecificFields().setIp1(wildcard.getIp());
      _currentAddress.getTypeSpecificFields().setIp2(wildcard.getWildcardMaskAsIp().inverted());
    } else {
      warn(ctx, "Cannot set wildcard for address type " + _currentAddress.getTypeEffective());
    }
  }

  @Override
  public void exitCfa6_rename(Cfa6_renameContext ctx) {
    Optional<String> currentNameOpt = toString(ctx, ctx.current_name);
    Optional<String> newNameOpt = toString(ctx, ctx.new_name);
    if (!currentNameOpt.isPresent() || !newNameOpt.isPresent()) {
      return;
    }

    String currentName = currentVdomObjectName(currentNameOpt.get());
    String newName = currentVdomObjectName(newNameOpt.get());
    if (!_c.getAddress6s().containsKey(currentName)) {
      warnRenameNonExistent(ctx, currentName, FortiosStructureType.ADDRESS6);
      return;
    }
    if (_c.getAddress6s().containsKey(newName) || _c.getAddrgrp6s().containsKey(newName)) {
      warnRenameConflict(ctx, currentName, newName, FortiosStructureType.ADDRESS6);
      return;
    }
    _c.renameStructure(
        currentName,
        newName,
        FortiosStructureType.ADDRESS6,
        ImmutableSet.of(FortiosStructureType.ADDRESS6, FortiosStructureType.ADDRGRP6));
    Address6 current = _c.getAddress6s().remove(currentName);
    current.setName(newName);
    _c.getAddress6s().put(newName, current);
    _c.defineStructure(FortiosStructureType.ADDRESS6, newName, ctx);
  }

  @Override
  public void enterCfa6_edit(Cfa6_editContext ctx) {
    Optional<String> name = toString(ctx, ctx.address_name()).map(this::currentVdomObjectName);
    Address6 existing = name.map(_c.getAddress6s()::get).orElse(null);
    if (existing != null) {
      // Make a clone to edit
      _currentAddress6 = SerializationUtils.clone(existing);
    } else {
      _currentAddress6 =
          new Address6(currentVdomObjectName(toString(ctx.address_name().str())), getUUID());
    }
    _currentAddress6NameValid = name.isPresent();
  }

  @Override
  public void exitCfa6_edit(Cfa6_editContext ctx) {
    String invalidReason = address6Valid(_currentAddress6, _currentAddress6NameValid);
    if (invalidReason == null) {
      _c.defineStructure(FortiosStructureType.ADDRESS6, _currentAddress6.getName(), ctx);
      _c.getAddress6s().put(_currentAddress6.getName(), _currentAddress6);
      _c.getRenameableObjects().put(_currentAddress6.getBatfishUUID(), _currentAddress6);
    } else {
      warn(ctx, String.format("Address6 edit block ignored: %s", invalidReason));
    }
    _currentAddress6 = null;
  }

  /** Returns message indicating why address6 can't be committed in the CLI, or null if it can */
  private static @Nullable String address6Valid(Address6 a, boolean nameValid) {
    if (!nameValid) {
      return "name is invalid";
    }
    if (a.getTypeEffective() == Address6.Type.IPRANGE) {
      Ip6 endIp = firstNonNull(a.getEndIp(), Ip6.ZERO);
      if (endIp.equals(Ip6.ZERO)) {
        return "end-ip cannot be ::";
      }
      if (endIp.compareTo(firstNonNull(a.getStartIp(), Ip6.ZERO)) < 0) {
        return "end-ip must be greater than start-ip";
      }
    }
    return null;
  }

  @Override
  public void exitCfa6_set_comment(Cfa6_set_commentContext ctx) {
    _currentAddress6.setComment(toString(ctx.comment));
  }

  @Override
  public void exitCfa6_set_fabric_object(Cfa6_set_fabric_objectContext ctx) {
    _currentAddress6.setFabricObject(toBoolean(ctx.value));
  }

  @Override
  public void exitCfa6_set_type(Cfa6_set_typeContext ctx) {
    _currentAddress6.setType(toAddress6Type(ctx.type));
  }

  @Override
  public void exitCfa6_set_ip6(Cfa6_set_ip6Context ctx) {
    if (_currentAddress6.getTypeEffective() != Address6.Type.IPPREFIX) {
      warn(ctx, "Cannot set ip6 for address6 type " + _currentAddress6.getTypeEffective());
      return;
    }
    _currentAddress6.setIp6(Prefix6.parse(ctx.prefix.getText()));
  }

  @Override
  public void exitCfa6_set_start_ip(Cfa6_set_start_ipContext ctx) {
    if (_currentAddress6.getTypeEffective() != Address6.Type.IPRANGE) {
      warn(ctx, "Cannot set start-ip for address6 type " + _currentAddress6.getTypeEffective());
      return;
    }
    _currentAddress6.setStartIp(Ip6.parse(ctx.ip.getText()));
  }

  @Override
  public void exitCfa6_set_end_ip(Cfa6_set_end_ipContext ctx) {
    if (_currentAddress6.getTypeEffective() != Address6.Type.IPRANGE) {
      warn(ctx, "Cannot set end-ip for address6 type " + _currentAddress6.getTypeEffective());
      return;
    }
    _currentAddress6.setEndIp(Ip6.parse(ctx.ip.getText()));
  }

  @Override
  public void exitCfa6_set_not_extracted(Cfa6_set_not_extractedContext ctx) {
    warn(ctx, String.format("set %s is not extracted", ctx.getStart().getText()));
  }

  @Override
  public void exitCfa6_config_address(Cfa6_config_addressContext ctx) {
    warn(ctx, String.format("config %s is not extracted", ctx.getChild(1).getText()));
  }

  @Override
  public void exitCfa6_config_tagging(Cfa6_config_taggingContext ctx) {
    warn(ctx, "config tagging is not extracted");
  }

  private static @Nonnull Address6.Type toAddress6Type(Address6_typeContext ctx) {
    if (ctx.DYNAMIC() != null) {
      return Address6.Type.DYNAMIC;
    } else if (ctx.FQDN() != null) {
      return Address6.Type.FQDN;
    } else if (ctx.GEOGRAPHY() != null) {
      return Address6.Type.GEOGRAPHY;
    } else if (ctx.IPPREFIX() != null) {
      return Address6.Type.IPPREFIX;
    } else if (ctx.IPRANGE() != null) {
      return Address6.Type.IPRANGE;
    } else if (ctx.MAC() != null) {
      return Address6.Type.MAC;
    } else if (ctx.ROUTE_TAG() != null) {
      return Address6.Type.ROUTE_TAG;
    } else {
      assert ctx.TEMPLATE() != null;
      return Address6.Type.TEMPLATE;
    }
  }

  @Override
  public void enterCfv_edit(Cfv_editContext ctx) {
    Optional<String> name =
        toString(ctx, ctx.vip_name().str(), "vip name", ADDRESS_NAME_PATTERN)
            .map(this::currentVdomObjectName);
    Vip existing = name.map(_c.getVips()::get).orElse(null);
    if (existing != null) {
      // Make a clone to edit
      _currentVip = SerializationUtils.clone(existing);
    } else {
      _currentVip = new Vip(currentVdomObjectName(toString(ctx.vip_name().str())), getUUID());
    }
    _currentVipNameValid = name.isPresent();
  }

  @Override
  public void exitCfv_edit(Cfv_editContext ctx) {
    String invalidReason = vipValid(_currentVip, _currentVipNameValid);
    if (invalidReason == null) {
      _c.defineStructure(FortiosStructureType.VIP, _currentVip.getName(), ctx);
      _c.getVips().put(_currentVip.getName(), _currentVip);
      _c.getRenameableObjects().put(_currentVip.getBatfishUUID(), _currentVip);
    } else {
      warn(ctx, String.format("VIP edit block ignored: %s", invalidReason));
    }
    _currentVip = null;
  }

  @Override
  public void exitCfv_set_extintf(Cfv_set_extintfContext ctx) {
    String name = toString(ctx.name.str());
    if (name.equals(Vip.ANY_INTERFACE)) {
      _currentVip.setExtIntf(name);
    } else if (_c.getInterfaces().containsKey(name)) {
      _currentVip.setExtIntf(name);
      _c.referenceStructure(
          FortiosStructureType.INTERFACE,
          name,
          FortiosStructureUsage.VIP_EXTINTF,
          ctx.start.getLine());
    } else {
      _c.undefined(
          FortiosStructureType.INTERFACE,
          name,
          FortiosStructureUsage.VIP_EXTINTF,
          ctx.start.getLine());
      warn(ctx, String.format("Interface %s is undefined and cannot be referenced", name));
    }
  }

  @Override
  public void exitCfv_set_extip(Cfv_set_extipContext ctx) {
    String text = toString(ctx.ip_range);
    String[] ips = text.split("-", -1);
    Optional<Ip> start = Ip.tryParse(ips[0]);
    Optional<Ip> end = ips.length == 2 ? Ip.tryParse(ips[1]) : start;
    if (ips.length > 2
        || !start.isPresent()
        || !end.isPresent()
        || end.get().asLong() < start.get().asLong()) {
      warn(ctx, String.format("Cannot parse %s as an IP address or range", text));
      return;
    }
    _currentVip.setExtIp(Range.closed(start.get(), end.get()));
  }

  @Override
  public void exitCfv_set_extport(Cfv_set_extportContext ctx) {
    _currentVip.setExtPort(toIntegerSpace(ctx.ports));
  }

  @Override
  public void exitCfv_set_filter(Cfv_set_filterContext ctx) {
    _currentVip.setHasUnsupportedFilter();
  }

  @Override
  public void exitCfv_set_portforward(Cfv_set_portforwardContext ctx) {
    _currentVip.setPortForward(toBoolean(ctx.value));
  }

  @Override
  public void exitCfv_set_protocol(Cfv_set_protocolContext ctx) {
    _currentVip.setProtocol(toProtocol(ctx.protocol));
  }

  @Override
  public void exitCfv_set_status(Cfv_set_statusContext ctx) {
    _currentVip.setStatus(toBoolean(ctx.value));
  }

  @Override
  public void exitCfv_set_type(Cfv_set_typeContext ctx) {
    _currentVip.setType(toVipType(ctx.type));
  }

  private static @Nonnull Vip.Protocol toProtocol(Vip_protocolContext ctx) {
    if (ctx.TCP() != null) {
      return Vip.Protocol.TCP;
    } else if (ctx.UDP() != null) {
      return Vip.Protocol.UDP;
    } else if (ctx.SCTP() != null) {
      return Vip.Protocol.SCTP;
    }
    assert ctx.ICMP_LOWER() != null;
    return Vip.Protocol.ICMP;
  }

  private static @Nonnull Vip.Type toVipType(Vip_typeContext ctx) {
    if (ctx.ACCESS_PROXY() != null) {
      return Vip.Type.ACCESS_PROXY;
    } else if (ctx.DNS_TRANSLATION() != null) {
      return Vip.Type.DNS_TRANSLATION;
    } else if (ctx.FQDN() != null) {
      return Vip.Type.FQDN;
    } else if (ctx.LOAD_BALANCE() != null) {
      return Vip.Type.LOAD_BALANCE;
    } else if (ctx.SERVER_LOAD_BALANCE() != null) {
      return Vip.Type.SERVER_LOAD_BALANCE;
    }
    assert ctx.STATIC_NAT() != null;
    return Vip.Type.STATIC_NAT;
  }

  /** Returns message indicating why a VIP can't be committed in the CLI, or null if it can */
  private static @Nullable String vipValid(Vip vip, boolean nameValid) {
    if (!nameValid) {
      return "name is invalid";
    }
    if (vip.getExtIp() == null) {
      return "extip must be set";
    }
    if (vip.getPortForwardEffective()
        && vip.getProtocolEffective() != Vip.Protocol.ICMP
        && vip.getExtPort() == null) {
      return "extport must be set when portforward is enabled";
    }
    return null;
  }

  @Override
  public void enterCfaddrgrp_edit(Cfaddrgrp_editContext ctx) {
    Optional<String> name = toString(ctx, ctx.address_name()).map(this::currentVdomObjectName);
    Addrgrp existingAddrgrp = name.map(_c.getAddrgrps()::get).orElse(null);
    if (existingAddrgrp != null) {
      // Make a clone to edit
      _currentAddrgrp = SerializationUtils.clone(existingAddrgrp);
    } else {
      _currentAddrgrp =
          new Addrgrp(currentVdomObjectName(toString(ctx.address_name().str())), getUUID());
    }
    _currentAddrgrpNameValid = name.isPresent();
  }

  @Override
  public void exitCfaddrgrp_edit(Cfaddrgrp_editContext ctx) {
    // If edited addrgrp is valid, add/update the entry in VS addresses map.
    String invalidReason = addrgrpValid(_currentAddrgrp, _currentAddrgrpNameValid);
    if (invalidReason == null) {
      _c.defineStructure(FortiosStructureType.ADDRGRP, _currentAddrgrp.getName(), ctx);
      _c.getAddrgrps().put(_currentAddrgrp.getName(), _currentAddrgrp);
      _c.getRenameableObjects().put(_currentAddrgrp.getBatfishUUID(), _currentAddrgrp);
    } else {
      warn(ctx, String.format("Addrgrp edit block ignored: %s", invalidReason));
    }
    _currentAddrgrp = null;
  }

  @Override
  public void exitCfaddrgrp_set_comment(Cfaddrgrp_set_commentContext ctx) {
    _currentAddrgrp.setComment(toString(ctx.comment));
  }

  @Override
  public void exitCfaddrgrp_set_exclude(Cfaddrgrp_set_excludeContext ctx) {
    // TODO better validation
    // some types of address object members will cause `exclude enable` to be rejected
    _currentAddrgrp.setExclude(toBoolean(ctx.exclude));
  }

  @Override
  public void exitCfaddrgrp_set_fabric_object(Cfaddrgrp_set_fabric_objectContext ctx) {
    todo(ctx);
    _currentAddrgrp.setFabricObject(toBoolean(ctx.value));
  }

  @Override
  public void exitCfaddrgrp_set_type(Cfaddrgrp_set_typeContext ctx) {
    Addrgrp prevGrp = _c.getAddrgrps().get(_currentAddrgrp.getName());
    if (prevGrp != null) {
      warn(ctx, "The type of address group cannot be changed");
      return;
    }
    _currentAddrgrp.setType(toAddrgrpType(ctx, ctx.type));
  }

  @Override
  public void exitCfaddrgrp_set_exclude_member(Cfaddrgrp_set_exclude_memberContext ctx) {
    if (!_currentAddrgrp.getExcludeEffective()) {
      warn(ctx, "Cannot set exclude-member when exclude is not enabled");
      return;
    }

    toAddressUUIDs(ctx.address_names(), FortiosStructureUsage.ADDRGRP_EXCLUDE_MEMBER)
        .ifPresent(addresses -> {
          if (!checkAddrgrpMembersValidAndWarn(ctx, addresses)) {
            return;
          }

          Set<BatfishUUID> addrs = _currentAddrgrp.getExcludeMemberUUIDs();
          addrs.clear();
          addrs.addAll(addresses);
        });
  }

  @Override
  public void exitCfaddrgrp_set_member(Cfaddrgrp_set_memberContext ctx) {
    toAddrgrpMemberUUIDs(ctx.address_names(), FortiosStructureUsage.ADDRGRP_MEMBER, false)
        .ifPresent(addresses -> {
          if (!checkAddrgrpMembersValidAndWarn(ctx, addresses)) {
            return;
          }

          Set<BatfishUUID> addrs = _currentAddrgrp.getMemberUUIDs();
          addrs.clear();
          addrs.addAll(addresses);
        });
  }

  @Override
  public void exitCfaddrgrp_append_exclude_member(Cfaddrgrp_append_exclude_memberContext ctx) {
    if (!_currentAddrgrp.getExcludeEffective()) {
      warn(ctx, "Cannot set exclude-member when exclude is not enabled");
      return;
    }

    toAddressUUIDs(ctx.address_names(), FortiosStructureUsage.ADDRGRP_EXCLUDE_MEMBER)
        .ifPresent(addresses -> {
          if (!checkAddrgrpMembersValidAndWarn(ctx, addresses)) {
            return;
          }

          Set<BatfishUUID> addrs = _currentAddrgrp.getExcludeMemberUUIDs();
          addrs.addAll(addresses);
        });
  }

  @Override
  public void exitCfaddrgrp_append_member(Cfaddrgrp_append_memberContext ctx) {
    toAddrgrpMemberUUIDs(ctx.address_names(), FortiosStructureUsage.ADDRGRP_MEMBER, false)
        .ifPresent(addresses -> {
          if (!checkAddrgrpMembersValidAndWarn(ctx, addresses)) {
            return;
          }

          Set<BatfishUUID> addrs = _currentAddrgrp.getMemberUUIDs();
          addrs.addAll(addresses);
        });
  }

  /**
   * Check if the supplied addrgrp members are valid for the current addrgrp. Warns and returns
   * {@code false} if not valid, otherwise returns {@code true}.
   */
  private boolean checkAddrgrpMembersValidAndWarn(
      ParserRuleContext ctx, Set<BatfishUUID> newMembers) {
    Addrgrp parent =
        getParentAddrgrp(_currentAddrgrp.getBatfishUUID(), newMembers, _c.getAddrgrps().values());
    if (parent != null) {
      warn(
          ctx,
          String.format(
              "Addrgrp %s cannot be added to %s as it would create a cycle",
              parent.getName(), _currentAddrgrp.getName()));
      return false;
    }
    return true;
  }

  @Override
  public void exitCfaddrgrp_rename(Cfaddrgrp_renameContext ctx) {
    Optional<String> currentNameOpt = toString(ctx, ctx.current_name);
    Optional<String> newNameOpt = toString(ctx, ctx.new_name);
    if (!newNameOpt.isPresent() || !currentNameOpt.isPresent()) {
      return;
    }

    String currentName = currentVdomObjectName(currentNameOpt.get());
    String newName = currentVdomObjectName(newNameOpt.get());
    if (!_c.getAddrgrps().containsKey(currentName)) {
      warnRenameNonExistent(ctx, currentName, FortiosStructureType.ADDRGRP);
      return;
    }
    if (_c.getAddresses().containsKey(newName) || _c.getAddrgrps().containsKey(newName)) {
      // TODO handle conflicting renames
      warnRenameConflict(ctx, currentName, newName, FortiosStructureType.ADDRGRP);
      return;
    }
    // Rename refs / def
    _c.renameStructure(
        currentName,
        newName,
        FortiosStructureType.ADDRGRP,
        ImmutableSet.of(FortiosStructureType.ADDRESS, FortiosStructureType.ADDRGRP));
    // Rename the object itself
    Addrgrp current = _c.getAddrgrps().remove(currentName);
    current.setName(newName);
    _c.getAddrgrps().put(newName, current);
    // Add the rename as part of the def
    _c.defineStructure(FortiosStructureType.ADDRGRP, newName, ctx);
  }

  @Override
  public void enterCfaddrgrp6_edit(Cfaddrgrp6_editContext ctx) {
    Optional<String> name = toString(ctx, ctx.address_name()).map(this::currentVdomObjectName);
    Addrgrp existing = name.map(_c.getAddrgrp6s()::get).orElse(null);
    if (existing != null) {
      // Make a clone to edit
      _currentAddrgrp6 = SerializationUtils.clone(existing);
    } else {
      _currentAddrgrp6 =
          new Addrgrp(currentVdomObjectName(toString(ctx.address_name().str())), getUUID());
    }
    _currentAddrgrp6NameValid = name.isPresent();
  }

  @Override
  public void exitCfaddrgrp6_edit(Cfaddrgrp6_editContext ctx) {
    String invalidReason = addrgrpValid(_currentAddrgrp6, _currentAddrgrp6NameValid);
    if (invalidReason == null) {
      _c.defineStructure(FortiosStructureType.ADDRGRP6, _currentAddrgrp6.getName(), ctx);
      _c.getAddrgrp6s().put(_currentAddrgrp6.getName(), _currentAddrgrp6);
      _c.getRenameableObjects().put(_currentAddrgrp6.getBatfishUUID(), _currentAddrgrp6);
    } else {
      warn(ctx, String.format("Addrgrp6 edit block ignored: %s", invalidReason));
    }
    _currentAddrgrp6 = null;
  }

  @Override
  public void exitCfaddrgrp6_set_comment(Cfaddrgrp6_set_commentContext ctx) {
    _currentAddrgrp6.setComment(toString(ctx.comment));
  }

  @Override
  public void exitCfaddrgrp6_set_exclude(Cfaddrgrp6_set_excludeContext ctx) {
    _currentAddrgrp6.setExclude(toBoolean(ctx.exclude));
  }

  @Override
  public void exitCfaddrgrp6_set_fabric_object(Cfaddrgrp6_set_fabric_objectContext ctx) {
    _currentAddrgrp6.setFabricObject(toBoolean(ctx.value));
  }

  @Override
  public void exitCfaddrgrp6_set_exclude_member(Cfaddrgrp6_set_exclude_memberContext ctx) {
    addAddrgrp6ExcludeMembers(ctx, ctx.address_names(), true);
  }

  @Override
  public void exitCfaddrgrp6_append_exclude_member(Cfaddrgrp6_append_exclude_memberContext ctx) {
    addAddrgrp6ExcludeMembers(ctx, ctx.address_names(), false);
  }

  @Override
  public void exitCfaddrgrp6_set_member(Cfaddrgrp6_set_memberContext ctx) {
    addAddrgrp6Members(ctx, ctx.address_names(), true);
  }

  @Override
  public void exitCfaddrgrp6_append_member(Cfaddrgrp6_append_memberContext ctx) {
    addAddrgrp6Members(ctx, ctx.address_names(), false);
  }

  private void addAddrgrp6ExcludeMembers(
      ParserRuleContext ctx, Address_namesContext names, boolean replace) {
    if (!_currentAddrgrp6.getExcludeEffective()) {
      warn(ctx, "Cannot set exclude-member when exclude is not enabled");
      return;
    }
    toAddress6UUIDs(names)
        .ifPresent(uuids -> {
          Set<BatfishUUID> members = _currentAddrgrp6.getExcludeMemberUUIDs();
          if (replace) {
            members.clear();
          }
          members.addAll(uuids);
        });
  }

  private void addAddrgrp6Members(
      ParserRuleContext ctx, Address_namesContext names, boolean replace) {
    toAddrgrp6MemberUUIDs(names)
        .ifPresent(uuids -> {
          Addrgrp parent =
              getParentAddrgrp(
                  _currentAddrgrp6.getBatfishUUID(), uuids, _c.getAddrgrp6s().values());
          if (parent != null) {
            warn(
                ctx,
                String.format(
                    "Addrgrp6 %s cannot be added to %s as it would create a cycle",
                    parent.getName(), _currentAddrgrp6.getName()));
            return;
          }
          Set<BatfishUUID> members = _currentAddrgrp6.getMemberUUIDs();
          if (replace) {
            members.clear();
          }
          members.addAll(uuids);
        });
  }

  @Override
  public void exitCfaddrgrp6_rename(Cfaddrgrp6_renameContext ctx) {
    Optional<String> currentNameOpt = toString(ctx, ctx.current_name);
    Optional<String> newNameOpt = toString(ctx, ctx.new_name);
    if (!currentNameOpt.isPresent() || !newNameOpt.isPresent()) {
      return;
    }

    String currentName = currentVdomObjectName(currentNameOpt.get());
    String newName = currentVdomObjectName(newNameOpt.get());
    if (!_c.getAddrgrp6s().containsKey(currentName)) {
      warnRenameNonExistent(ctx, currentName, FortiosStructureType.ADDRGRP6);
      return;
    }
    if (_c.getAddress6s().containsKey(newName) || _c.getAddrgrp6s().containsKey(newName)) {
      warnRenameConflict(ctx, currentName, newName, FortiosStructureType.ADDRGRP6);
      return;
    }
    _c.renameStructure(
        currentName,
        newName,
        FortiosStructureType.ADDRGRP6,
        ImmutableSet.of(FortiosStructureType.ADDRESS6, FortiosStructureType.ADDRGRP6));
    Addrgrp current = _c.getAddrgrp6s().remove(currentName);
    current.setName(newName);
    _c.getAddrgrp6s().put(newName, current);
    _c.defineStructure(FortiosStructureType.ADDRGRP6, newName, ctx);
  }

  /**
   * Generate the address6 UUIDs for the supplied Address_names context. Returns {@link
   * Optional#empty()} if invalid.
   */
  private Optional<Set<BatfishUUID>> toAddress6UUIDs(Address_namesContext ctx) {
    int line = ctx.start.getLine();
    ImmutableSet.Builder<BatfishUUID> uuids = ImmutableSet.builder();
    for (Address_nameContext nameCtx : ctx.address_name()) {
      String configuredName = toString(nameCtx.str());
      String name = currentVdomObjectName(configuredName);
      Address6 address = _c.getAddress6s().get(name);
      if (address == null) {
        _c.undefined(
            FortiosStructureType.ADDRESS6,
            name,
            FortiosStructureUsage.ADDRGRP6_EXCLUDE_MEMBER,
            line);
        warn(
            ctx,
            String.format("Address6 %s is undefined and cannot be referenced", configuredName));
        return Optional.empty();
      }
      uuids.add(address.getBatfishUUID());
      _c.referenceStructure(
          FortiosStructureType.ADDRESS6, name, FortiosStructureUsage.ADDRGRP6_EXCLUDE_MEMBER, line);
    }
    return Optional.of(uuids.build());
  }

  /**
   * Generate the addrgrp6 member UUIDs for the supplied Address_names context. Returns {@link
   * Optional#empty()} if invalid.
   */
  private Optional<Set<BatfishUUID>> toAddrgrp6MemberUUIDs(Address_namesContext ctx) {
    int line = ctx.start.getLine();
    FortiosStructureUsage usage = FortiosStructureUsage.ADDRGRP6_MEMBER;
    ImmutableSet.Builder<BatfishUUID> uuids = ImmutableSet.builder();
    for (Address_nameContext nameCtx : ctx.address_name()) {
      String configuredName = toString(nameCtx.str());
      String name = currentVdomObjectName(configuredName);
      if (_c.getAddress6s().containsKey(name)) {
        uuids.add(_c.getAddress6s().get(name).getBatfishUUID());
        _c.referenceStructure(FortiosStructureType.ADDRESS6, name, usage, line);
      } else if (_c.getAddrgrp6s().containsKey(name)) {
        uuids.add(_c.getAddrgrp6s().get(name).getBatfishUUID());
        _c.referenceStructure(FortiosStructureType.ADDRGRP6, name, usage, line);
      } else {
        _c.undefined(FortiosStructureType.ADDRESS6_OR_ADDRGRP6, name, usage, line);
        warn(
            ctx,
            String.format(
                "Address6 or addrgrp6 %s is undefined and cannot be referenced", configuredName));
        return Optional.empty();
      }
    }
    return Optional.of(uuids.build());
  }

  @Override
  public void enterCsiecsip_edit(Csiecsip_editContext ctx) {
    Optional<Long> number = toLong(ctx, ctx.sip_number());
    _currentSecondaryip =
        number
            .map(Objects::toString)
            .map(i -> _currentInterface.getSecondaryip().get(i))
            .map(SerializationUtils::clone)
            .orElseGet(() -> new SecondaryIp(toString(ctx.sip_number().str())));
    _currentSecondaryipNameValid = number.isPresent();

    // TODO 0 is allowed as a special case, representing some currently unused number
    if (number.isPresent() && number.get() == 0L) {
      warn(ctx, "Secondaryip number 0 is not yet supported");
      _currentSecondaryipNameValid = false;
    }
  }

  /** Returns message indicating why secondaryip can't be committed in the CLI, or null if it can */
  private static @Nullable String secondaryipValid(Interface iface, boolean nameValid) {
    if (!iface.getSecondaryIpEffective()) {
      return "cannot configure a secondaryip when secondary-IP is not enabled";
    }
    if (!nameValid) {
      return "name is invalid";
    }
    return null;
  }

  @Override
  public void exitCsiecsip_edit(Csiecsip_editContext ctx) {
    String number = _currentSecondaryip.getName();
    String invalidReason = secondaryipValid(_currentInterface, _currentSecondaryipNameValid);
    if (invalidReason == null) {
      _currentInterface.getSecondaryip().put(number, _currentSecondaryip);
    } else {
      warn(ctx, String.format("Secondaryip edit block ignored: %s", invalidReason));
    }
    _currentSecondaryip = null;
  }

  @Override
  public void exitCsiecsipe_set_ip(Csiecsipe_set_ipContext ctx) {
    ConcreteInterfaceAddress pip = _currentInterface.getIp();
    if (pip == null) {
      warn(ctx, "Primary ip address must be configured before a secondaryip can be configured");
      return;
    }

    ConcreteInterfaceAddress sip = toConcreteInterfaceAddress(ctx.ip);
    if (pip.getIp().equals(sip.getIp())) {
      warn(
          ctx,
          "This secondaryip will be ignored; must use a secondaryip other than the primary ip"
              + " address");
      return;
    }
    for (SecondaryIp otherSip : _currentInterface.getSecondaryip().values()) {
      ConcreteInterfaceAddress otherIp = otherSip.getIp();
      if (otherIp != null && otherIp.getIp().equals(sip.getIp())) {
        warn(
            ctx,
            "This secondaryip will be ignored; must use a secondaryip other than existing"
                + " secondaryip addresses");
        return;
      }
    }

    _currentSecondaryip.setIp(sip);
  }

  @Override
  public void exitCsiecv6ce_edit(Csiecv6ce_editContext ctx) {
    toInterfaceAddress6(ctx, ctx.ipv6_prefix())
        .ifPresent(_currentInterface.getIp6ExtraAddresses()::add);
  }

  @Override
  public void exitCsiecv6_set_ip6_address(Csiecv6_set_ip6_addressContext ctx) {
    if (isDefaultIp6Address(ctx.ipv6_prefix())) {
      _currentInterface.setIp6Address(null);
      return;
    }
    toInterfaceAddress6(ctx, ctx.ipv6_prefix()).ifPresent(_currentInterface::setIp6Address);
  }

  @Override
  public void exitCsiecv6_set_ip6_link_local(Csiecv6_set_ip6_link_localContext ctx) {
    if (isDefaultIp6Address(ctx.ipv6_prefix())) {
      _currentInterface.setIp6LinkLocal(null);
      return;
    }
    toInterfaceAddress6(ctx, ctx.ipv6_prefix()).ifPresent(_currentInterface::setIp6LinkLocal);
  }

  @Override
  public void exitCsiecv6_unset_ip6_address(Csiecv6_unset_ip6_addressContext ctx) {
    _currentInterface.setIp6Address(null);
  }

  @Override
  public void exitCsiecv6_unset_ip6_link_local(Csiecv6_unset_ip6_link_localContext ctx) {
    _currentInterface.setIp6LinkLocal(null);
  }

  @Override
  public void enterCsi_edit(Csi_editContext ctx) {
    Optional<String> name = toString(ctx, ctx.interface_name());
    _currentInterface =
        name.map(_c.getInterfaces()::get)
            .orElseGet(() -> new Interface(toString(ctx.interface_name().str())));
    _currentInterfaceNameValid = name.isPresent();
  }

  /** Returns message indicating why interface can't be committed in the CLI, or null if it can */
  public static @Nullable String interfaceValid(
      Interface iface, Set<String> zoneNames, boolean nameValid) {
    if (!nameValid) {
      return "name is invalid";
    }
    if (zoneNames.contains(iface.getName())) {
      return "name conflicts with a zone name";
    }
    if (iface.getTypeEffective() == Type.VLAN) {
      if (iface.getInterface() == null) {
        return "interface must be set";
      }
      if (iface.getVlanid() == null) {
        return "vlanid must be set";
      }
    }
    // TODO better validation for types other than VLAN
    return null;
  }

  @Override
  public void exitCsi_edit(Csi_editContext ctx) {
    String name = _currentInterface.getName();
    String invalidReason =
        interfaceValid(_currentInterface, _c.getZones().keySet(), _currentInterfaceNameValid);
    if (invalidReason == null) {
      _c.defineStructure(FortiosStructureType.INTERFACE, name, ctx);
      _c.referenceStructure(
          FortiosStructureType.INTERFACE,
          name,
          FortiosStructureUsage.INTERFACE_SELF_REF,
          ctx.start.getLine());
      _c.getInterfaces().put(name, _currentInterface);
    } else {
      warn(ctx, String.format("Interface edit block ignored: %s", invalidReason));
    }
    _currentInterface = null;
  }

  @Override
  public void exitCsi_set_vdom(Csi_set_vdomContext ctx) {
    _currentInterface.setVdom(toString(ctx.vdom));
  }

  @Override
  public void exitCsi_set_ip(Csi_set_ipContext ctx) {
    _currentInterface.setIp(toConcreteInterfaceAddress(ctx.ip));
  }

  @Override
  public void exitCsi_set_type(Csi_set_typeContext ctx) {
    if (canChangeInterfaceType(ctx)) {
      _currentInterface.setType(toInterfaceType(ctx.type));
    }
  }

  private boolean canChangeInterfaceType(ParserRuleContext ctx) {
    if (_c.getInterfaces().containsKey(_currentInterface.getName())) {
      warn(ctx, "The type of an interface cannot be changed");
      return false;
    }
    return true;
  }

  @Override
  public void exitCsi_set_alias(Csi_set_aliasContext ctx) {
    toString(ctx, ctx.alias).ifPresent(s -> _currentInterface.setAlias(s));
  }

  @Override
  public void exitCsi_set_secondary_ip(Csi_set_secondary_ipContext ctx) {
    _currentInterface.setSecondaryIp(toBoolean(ctx.value));
  }

  @Override
  public void exitCsi_set_speed(Csi_set_speedContext ctx) {
    _currentInterface.setSpeed(toSpeed(ctx.interface_speed()));
  }

  @Override
  public void exitCsi_set_status(Csi_set_statusContext ctx) {
    _currentInterface.setStatus(toStatus(ctx.status));
  }

  @Override
  public void exitCsi_set_mtu_override(Csi_set_mtu_overrideContext ctx) {
    _currentInterface.setMtuOverride(toBoolean(ctx.value));
  }

  @Override
  public void exitCsi_set_description(Csi_set_descriptionContext ctx) {
    _currentInterface.setDescription(toString(ctx.description));
  }

  @Override
  public void exitCsi_set_interface(Csi_set_interfaceContext ctx) {
    toInterface(ctx, ctx.interface_name(), FortiosStructureUsage.INTERFACE_INTERFACE)
        .ifPresent(_currentInterface::setInterface);
  }

  @Override
  public void exitCsi_set_mtu(Csi_set_mtuContext ctx) {
    toInteger(ctx, ctx.value).ifPresent(m -> _currentInterface.setMtu(m));
  }

  @Override
  public void exitCsi_set_vrf(Csi_set_vrfContext ctx) {
    toInteger(ctx, ctx.value).ifPresent(v -> _currentInterface.setVrf(v));
  }

  @Override
  public void exitCsi_set_vlanid(Csi_set_vlanidContext ctx) {
    toInteger(ctx, ctx.vlanid()).ifPresent(v -> _currentInterface.setVlanid(v));
  }

  @Override
  public void exitCsi_set_member(Csi_set_memberContext ctx) {
    toInterfaceMembers(ctx.members)
        .ifPresent(newMembers -> {
          Set<String> members = _currentInterface.getMembers();
          members.clear();
          members.addAll(newMembers);
        });
  }

  @Override
  public void exitCsi_append_member(Csi_append_memberContext ctx) {
    toInterfaceMembers(ctx.members).ifPresent(_currentInterface.getMembers()::addAll);
  }

  @Override
  public void exitCsi_unselect_member(Csi_unselect_memberContext ctx) {
    for (String name : getNewInterfacesName(ctx.members)) {
      if (!_currentInterface.getMembers().remove(name)) {
        warn(
            ctx,
            String.format("Interface %s is not a member of %s", name, _currentInterface.getName()));
      }
    }
  }

  @Override
  public void exitCsi_clear_member(Csi_clear_memberContext ctx) {
    _currentInterface.getMembers().clear();
  }

  @Override
  public void exitCsi_unset_alias(Csi_unset_aliasContext ctx) {
    _currentInterface.setAlias(null);
  }

  @Override
  public void exitCsi_unset_description(Csi_unset_descriptionContext ctx) {
    _currentInterface.setDescription(null);
  }

  @Override
  public void exitCsi_unset_interface(Csi_unset_interfaceContext ctx) {
    _currentInterface.setInterface(null);
  }

  @Override
  public void exitCsi_unset_ip(Csi_unset_ipContext ctx) {
    _currentInterface.setIp(null);
  }

  @Override
  public void exitCsi_unset_member(Csi_unset_memberContext ctx) {
    _currentInterface.getMembers().clear();
  }

  @Override
  public void exitCsi_unset_mtu(Csi_unset_mtuContext ctx) {
    _currentInterface.setMtu(null);
  }

  @Override
  public void exitCsi_unset_mtu_override(Csi_unset_mtu_overrideContext ctx) {
    _currentInterface.setMtuOverride(null);
  }

  @Override
  public void exitCsi_unset_secondary_ip(Csi_unset_secondary_ipContext ctx) {
    _currentInterface.setSecondaryIp(null);
  }

  @Override
  public void exitCsi_unset_speed(Csi_unset_speedContext ctx) {
    _currentInterface.setSpeed(null);
  }

  @Override
  public void exitCsi_unset_status(Csi_unset_statusContext ctx) {
    _currentInterface.setStatus(Interface.Status.UNKNOWN);
  }

  @Override
  public void exitCsi_unset_type(Csi_unset_typeContext ctx) {
    if (canChangeInterfaceType(ctx)) {
      _currentInterface.setType(null);
    }
  }

  @Override
  public void exitCsi_unset_vdom(Csi_unset_vdomContext ctx) {
    _currentInterface.setVdom(null);
  }

  @Override
  public void exitCsi_unset_vlanid(Csi_unset_vlanidContext ctx) {
    _currentInterface.setVlanid(null);
  }

  @Override
  public void exitCsi_unset_vrf(Csi_unset_vrfContext ctx) {
    _currentInterface.setVrf(null);
  }

  @Override
  public void enterCr_bgp(Cr_bgpContext ctx) {
    _c.initBgpProcess();
  }

  @Override
  public void exitCrb_set_as(Crb_set_asContext ctx) {
    toLong(ctx, ctx.bgp_as()).ifPresent(_c.getBgpProcess()::setAs);
  }

  @Override
  public void exitCrb_set_ebgp_multipath(FortiosParser.Crb_set_ebgp_multipathContext ctx) {
    _c.getBgpProcess().setEbgpMultipath(toBoolean(ctx.enable_or_disable()));
  }

  @Override
  public void exitCrb_set_ibgp_multipath(FortiosParser.Crb_set_ibgp_multipathContext ctx) {
    _c.getBgpProcess().setIbgpMultipath(toBoolean(ctx.enable_or_disable()));
  }

  @Override
  public void exitCrb_set_router_id(Crb_set_router_idContext ctx) {
    Ip routerId = toIp(ctx.router_id);
    if (routerId.equals(Ip.ZERO)) {
      warn(ctx, "Cannot use 0.0.0.0 as BGP router-id");
    } else {
      _c.getBgpProcess().setRouterId(routerId);
    }
  }

  @Override
  public void enterCrbcn_edit(Crbcn_editContext ctx) {
    Optional<Ip> neighborId = toIp(ctx, ctx.bgp_neighbor_id());
    BgpNeighbor existing = neighborId.map(_c.getBgpProcess().getNeighbors()::get).orElse(null);
    if (existing != null) {
      // Make a clone to edit
      _currentBgpNeighbor = SerializationUtils.clone(existing);
    } else {
      // If neighbor ID can't be interpreted as an IP, make a dummy BgpNeighbor.
      // TODO: Shouldn't need a dummy once neighbor ID is strictly parsed as an IP.
      // Also, the BgpNeighbor constructor can then enforce that neighbor ID isn't 0.0.0.0.
      _currentBgpNeighbor = new BgpNeighbor(neighborId.orElse(Ip.ZERO));
    }
  }

  @Override
  public void exitCrbcn_edit(Crbcn_editContext ctx) {
    String invalidReason = bgpNeighborValid(_currentBgpNeighbor);
    if (invalidReason == null) {
      _c.getBgpProcess().getNeighbors().put(_currentBgpNeighbor.getIp(), _currentBgpNeighbor);
    } else {
      warn(ctx, String.format("BGP neighbor edit block ignored: %s", invalidReason));
    }
    _currentBgpNeighbor = null;
  }

  @Override
  public void enterCrbcnet_edit(FortiosParser.Crbcnet_editContext ctx) {
    Optional<Long> networkId = toLong(ctx, ctx.bgp_network_id());
    if (networkId.isPresent() && networkId.get() == 0) {
      // "edit 0" picks a new non-zero ID based on the existing network IDs
      networkId = getNextVal(_c.getBgpProcess().getNetworks().keySet(), BGP_NETWORK_ID_SPACE);
    }
    // Using 0 as a dummy ID for edit blocks with invalid network IDs
    long id = networkId.orElse(0L);
    _currentBgpNetwork =
        Optional.ofNullable(_c.getBgpProcess().getNetworks().get(id))
            .map(SerializationUtils::clone)
            .orElseGet(() -> new BgpNetwork(id));
  }

  /**
   * Gets the default next value that the CLI will select in certain contexts when the user enters
   * "edit 0". The CLI is interprets this as shorthand for "make a new edit block with any ID".
   *
   * <p>The CLI will select the number of currently-configured values plus one, unless that value is
   * already in use, in which case it will select the next higher value that is not in use.
   *
   * @param existing Values that are already taken
   * @param permitted Space of permitted values
   * @return the value selected by the CLI, or empty optional if the selected value would be outside
   *     of the permitted values. (Not expected to ever happen in practice.)
   */
  private static Optional<Long> getNextVal(Set<Long> existing, LongSpace permitted) {
    long candidate = existing.size() + 1;
    while (existing.contains(candidate)) {
      candidate++;
    }
    return permitted.contains(candidate) ? Optional.of(candidate) : Optional.empty();
  }

  @Override
  public void exitCrbcnet_edit(FortiosParser.Crbcnet_editContext ctx) {
    String invalidReason = bgpNetworkValid(_currentBgpNetwork);
    if (invalidReason == null) {
      _c.getBgpProcess().getNetworks().put(_currentBgpNetwork.getId(), _currentBgpNetwork);
    } else {
      warn(ctx, String.format("BGP network edit block ignored: %s", invalidReason));
    }
    _currentBgpNetwork = null;
  }

  private static String bgpNetworkValid(BgpNetwork bgpNetwork) {
    if (bgpNetwork.getId() == 0L) {
      // Indicates invalid name
      return "name is invalid";
    } else if (bgpNetwork.getPrefix() == null) {
      return "prefix must be set";
    }
    return null;
  }

  @Override
  public void exitCrbcnete_set_prefix(FortiosParser.Crbcnete_set_prefixContext ctx) {
    Prefix network = toPrefix(ctx.network);
    if (network.equals(Prefix.ZERO)) {
      warn(ctx, "Prefix 0.0.0.0/0 is not allowed for a BGP network prefix");
    } else if (_c.getBgpProcess().getNetworks().values().stream()
        .anyMatch(bgpNetwork -> network.equals(bgpNetwork.getPrefix()))) {
      warn(
          ctx,
          String.format(
              "Cannot set BGP network prefix %s: Another BGP network already has this prefix",
              network));
    } else {
      _currentBgpNetwork.setPrefix(network);
    }
  }

  @Override
  public void exitCrbcne_set_next_hop_self(Crbcne_set_next_hop_selfContext ctx) {
    _currentBgpNeighbor.setNextHopSelf(toBoolean(ctx.enable_or_disable()));
  }

  @Override
  public void exitCrbcne_set_remote_as(Crbcne_set_remote_asContext ctx) {
    toLong(ctx, ctx.bgp_remote_as()).ifPresent(_currentBgpNeighbor::setRemoteAs);
  }

  @Override
  public void exitCrbcne_set_route_map_in(Crbcne_set_route_map_inContext ctx) {
    toRouteMap(ctx.route_map_name(), FortiosStructureUsage.BGP_NEIGHBOR_ROUTE_MAP_IN)
        .ifPresent(_currentBgpNeighbor::setRouteMapIn);
  }

  @Override
  public void exitCrbcne_set_route_map_out(Crbcne_set_route_map_outContext ctx) {
    toRouteMap(ctx.route_map_name(), FortiosStructureUsage.BGP_NEIGHBOR_ROUTE_MAP_OUT)
        .ifPresent(_currentBgpNeighbor::setRouteMapOut);
  }

  private Interface.Speed toSpeed(Interface_speedContext ctx) {
    if (ctx.AUTO() != null) {
      return Speed.AUTO;
    } else if (ctx.TEN_FULL() != null) {
      return Speed.TEN_FULL;
    } else if (ctx.TEN_HALF() != null) {
      return Speed.TEN_HALF;
    } else if (ctx.HUNDRED_FULL() != null) {
      return Speed.HUNDRED_FULL;
    } else if (ctx.HUNDRED_HALF() != null) {
      return Speed.HUNDRED_HALF;
    } else if (ctx.THOUSAND_FULL() != null) {
      return Speed.THOUSAND_FULL;
    } else if (ctx.THOUSAND_HALF() != null) {
      return Speed.THOUSAND_HALF;
    } else if (ctx.TEN_THOUSAND_FULL() != null) {
      return Speed.TEN_THOUSAND_FULL;
    } else if (ctx.TEN_THOUSAND_HALF() != null) {
      return Speed.TEN_THOUSAND_HALF;
    } else if (ctx.HUNDRED_GFULL() != null) {
      return Speed.HUNDRED_GFULL;
    }
    assert ctx.HUNDRED_GHALF() != null;
    return Speed.HUNDRED_GHALF;
  }

  private Optional<String> toRouteMap(Route_map_nameContext ctx, FortiosStructureUsage usage) {
    String name = toString(ctx.str());
    int line = ctx.start.getLine();
    if (_c.getRouteMaps().containsKey(name)) {
      _c.referenceStructure(FortiosStructureType.ROUTE_MAP, name, usage, line);
      return Optional.of(name);
    }
    warn(ctx, String.format("Route-map %s is undefined and cannot be referenced", name));
    _c.undefined(FortiosStructureType.ROUTE_MAP, name, usage, line);
    return Optional.empty();
  }

  @Override
  public void exitCrbcne_set_update_source(FortiosParser.Crbcne_set_update_sourceContext ctx) {
    toInterface(ctx, ctx.interface_name(), BGP_UPDATE_SOURCE_INTERFACE)
        .ifPresent(_currentBgpNeighbor::setUpdateSource);
  }

  @Override
  public void enterCrbc_redistribute(FortiosParser.Crbc_redistributeContext ctx) {
    String protocolStr = toString(ctx.bgp_redist_protocol().str());
    BgpRedistribution.Protocol protocol = BGP_REDISTRIBUTE_PROTOCOLS.get(protocolStr);
    if (protocol == null) {
      warn(ctx, String.format("Unrecognized BGP redistribution protocol '%s'", protocolStr));
      // Use a throwaway object so that nested settings can still be processed
      _currentBgpRedistribution = new BgpRedistribution(BgpRedistribution.Protocol.STATIC);
      _currentBgpRedistributionValid = false;
      return;
    }
    _currentBgpRedistributionValid = true;
    _currentBgpRedistribution =
        Optional.ofNullable(_c.getBgpProcess().getRedistributions().get(protocol))
            .map(SerializationUtils::clone)
            .orElseGet(() -> new BgpRedistribution(protocol));
  }

  @Override
  public void exitCrbc_redistribute(FortiosParser.Crbc_redistributeContext ctx) {
    if (_currentBgpRedistributionValid) {
      _c.getBgpProcess()
          .getRedistributions()
          .put(_currentBgpRedistribution.getProtocol(), _currentBgpRedistribution);
    }
    _currentBgpRedistribution = null;
  }

  @Override
  public void exitCrbcr_set_route_map(FortiosParser.Crbcr_set_route_mapContext ctx) {
    toRouteMap(ctx.route_map_name(), FortiosStructureUsage.BGP_REDISTRIBUTE_ROUTE_MAP)
        .ifPresent(_currentBgpRedistribution::setRouteMap);
  }

  @Override
  public void exitCrbcr_set_status(Crbcr_set_statusContext ctx) {
    _currentBgpRedistribution.setStatus(toBoolean(ctx.enable_or_disable()));
  }

  @Override
  public void enterCr_ospf(FortiosParser.Cr_ospfContext ctx) {
    _c.initOspfProcess();
  }

  @Override
  public void exitCro_set_auto_cost_ref_bandwidth(
      FortiosParser.Cro_set_auto_cost_ref_bandwidthContext ctx) {
    toLongInSpace(
            ctx,
            ctx.ospf_ref_bandwidth().str(),
            OSPF_REF_BANDWIDTH_SPACE,
            "OSPF auto-cost-ref-bandwidth")
        .ifPresent(_c.getOspfProcess()::setAutoCostRefBandwidth);
  }

  @Override
  public void exitCro_set_default_metric(FortiosParser.Cro_set_default_metricContext ctx) {
    toLongInSpace(ctx, ctx.ospf_metric().str(), OSPF_METRIC_SPACE, "OSPF default-metric")
        .ifPresent(_c.getOspfProcess()::setDefaultMetric);
  }

  @Override
  public void exitCro_set_passive_interface(FortiosParser.Cro_set_passive_interfaceContext ctx) {
    _c.getOspfProcess().getPassiveInterfaces().clear();
    ctx.interface_names()
        .interface_name()
        .forEach(name ->
            toInterface(ctx, name, FortiosStructureUsage.OSPF_PASSIVE_INTERFACE)
                .ifPresent(_c.getOspfProcess().getPassiveInterfaces()::add));
  }

  @Override
  public void exitCro_set_router_id(FortiosParser.Cro_set_router_idContext ctx) {
    Ip routerId = toIp(ctx.router_id);
    if (routerId.equals(Ip.ZERO)) {
      warn(ctx, "Cannot use 0.0.0.0 as OSPF router-id");
    } else {
      _c.getOspfProcess().setRouterId(routerId);
    }
  }

  @Override
  public void exitCrocarea_edit(FortiosParser.Crocarea_editContext ctx) {
    toAreaId(ctx, ctx.ospf_area_id()).ifPresent(_c.getOspfProcess().getAreas()::add);
  }

  @Override
  public void enterCrocn_edit(FortiosParser.Crocn_editContext ctx) {
    Optional<Long> networkId =
        toLongInSpace(ctx, ctx.ospf_network_id().str(), OSPF_NETWORK_ID_SPACE, "OSPF network ID");
    if (networkId.isPresent() && networkId.get() == 0) {
      // "edit 0" picks a new non-zero ID based on the existing network IDs
      networkId = getNextVal(_c.getOspfProcess().getNetworks().keySet(), OSPF_NETWORK_ID_SPACE);
    }
    // Using 0 as a dummy ID for edit blocks with invalid network IDs
    long id = networkId.orElse(0L);
    _currentOspfNetwork =
        Optional.ofNullable(_c.getOspfProcess().getNetworks().get(id))
            .map(SerializationUtils::clone)
            .orElseGet(() -> new OspfNetwork(id));
  }

  @Override
  public void exitCrocn_edit(FortiosParser.Crocn_editContext ctx) {
    if (_currentOspfNetwork.getId() == 0L) {
      warn(ctx, "OSPF network edit block ignored: name is invalid");
    } else if (_currentOspfNetwork.getPrefix() == null) {
      warn(ctx, "OSPF network edit block ignored: prefix must be set");
    } else {
      _c.getOspfProcess().getNetworks().put(_currentOspfNetwork.getId(), _currentOspfNetwork);
    }
    _currentOspfNetwork = null;
  }

  @Override
  public void exitCrocne_set_area(FortiosParser.Crocne_set_areaContext ctx) {
    toAreaId(ctx, ctx.ospf_area_id()).ifPresent(_currentOspfNetwork::setArea);
  }

  @Override
  public void exitCrocne_set_prefix(FortiosParser.Crocne_set_prefixContext ctx) {
    _currentOspfNetwork.setPrefix(toPrefix(ctx.network));
  }

  @Override
  public void enterCrocoi_edit(FortiosParser.Crocoi_editContext ctx) {
    String name = toString(ctx.ospf_interface_name().str());
    _currentOspfInterface =
        Optional.ofNullable(_c.getOspfProcess().getOspfInterfaces().get(name))
            .map(SerializationUtils::clone)
            .orElseGet(() -> new OspfInterface(name));
  }

  @Override
  public void exitCrocoi_edit(FortiosParser.Crocoi_editContext ctx) {
    if (_currentOspfInterface.getInterface() == null) {
      warn(ctx, "OSPF interface edit block ignored: interface must be set");
    } else {
      _c.getOspfProcess()
          .getOspfInterfaces()
          .put(_currentOspfInterface.getName(), _currentOspfInterface);
    }
    _currentOspfInterface = null;
  }

  @Override
  public void exitCrocoie_set_cost(FortiosParser.Crocoie_set_costContext ctx) {
    toLongInSpace(ctx, ctx.ospf_cost().str(), OSPF_COST_SPACE, "OSPF interface cost")
        .ifPresent(cost -> _currentOspfInterface.setCost(cost.intValue()));
  }

  @Override
  public void exitCrocoie_set_dead_interval(FortiosParser.Crocoie_set_dead_intervalContext ctx) {
    toLongInSpace(ctx, ctx.ospf_interval().str(), OSPF_INTERVAL_SPACE, "OSPF dead-interval")
        .ifPresent(interval -> _currentOspfInterface.setDeadInterval(interval.intValue()));
  }

  @Override
  public void exitCrocoie_set_hello_interval(FortiosParser.Crocoie_set_hello_intervalContext ctx) {
    toLongInSpace(ctx, ctx.ospf_interval().str(), OSPF_INTERVAL_SPACE, "OSPF hello-interval")
        .ifPresent(interval -> _currentOspfInterface.setHelloInterval(interval.intValue()));
  }

  @Override
  public void exitCrocoie_set_interface(FortiosParser.Crocoie_set_interfaceContext ctx) {
    toInterface(ctx, ctx.interface_name(), FortiosStructureUsage.OSPF_INTERFACE_INTERFACE)
        .ifPresent(_currentOspfInterface::setInterface);
  }

  @Override
  public void exitCrocoie_set_network_type(FortiosParser.Crocoie_set_network_typeContext ctx) {
    OspfInterface.NetworkType type;
    if (ctx.BROADCAST() != null) {
      type = OspfInterface.NetworkType.BROADCAST;
    } else if (ctx.NON_BROADCAST() != null) {
      type = OspfInterface.NetworkType.NON_BROADCAST;
    } else if (ctx.POINT_TO_MULTIPOINT() != null) {
      type = OspfInterface.NetworkType.POINT_TO_MULTIPOINT;
    } else if (ctx.POINT_TO_MULTIPOINT_NON_BROADCAST() != null) {
      type = OspfInterface.NetworkType.POINT_TO_MULTIPOINT_NON_BROADCAST;
    } else {
      assert ctx.POINT_TO_POINT() != null;
      type = OspfInterface.NetworkType.POINT_TO_POINT;
    }
    _currentOspfInterface.setNetworkType(type);
  }

  @Override
  public void exitCrocoie_set_status(FortiosParser.Crocoie_set_statusContext ctx) {
    _currentOspfInterface.setStatus(toBoolean(ctx.enable_or_disable()));
  }

  @Override
  public void enterCroc_redistribute(FortiosParser.Croc_redistributeContext ctx) {
    String protocolStr = toString(ctx.ospf_redist_protocol().str());
    OspfRedistribution.Protocol protocol = OSPF_REDISTRIBUTE_PROTOCOLS.get(protocolStr);
    if (protocol == null) {
      warn(ctx, String.format("Unrecognized OSPF redistribution protocol '%s'", protocolStr));
      // Use a throwaway object so that nested settings can still be processed
      _currentOspfRedistribution = new OspfRedistribution(OspfRedistribution.Protocol.STATIC);
      _currentOspfRedistributionValid = false;
      return;
    }
    _currentOspfRedistributionValid = true;
    _currentOspfRedistribution =
        Optional.ofNullable(_c.getOspfProcess().getRedistributions().get(protocol))
            .map(SerializationUtils::clone)
            .orElseGet(() -> new OspfRedistribution(protocol));
  }

  @Override
  public void exitCroc_redistribute(FortiosParser.Croc_redistributeContext ctx) {
    if (_currentOspfRedistributionValid) {
      _c.getOspfProcess()
          .getRedistributions()
          .put(_currentOspfRedistribution.getProtocol(), _currentOspfRedistribution);
    }
    _currentOspfRedistribution = null;
  }

  @Override
  public void exitCrocr_set_metric(FortiosParser.Crocr_set_metricContext ctx) {
    toLongInSpace(ctx, ctx.ospf_metric().str(), OSPF_METRIC_SPACE, "OSPF redistribution metric")
        .ifPresent(_currentOspfRedistribution::setMetric);
  }

  @Override
  public void exitCrocr_set_metric_type(FortiosParser.Crocr_set_metric_typeContext ctx) {
    String type = toString(ctx.ospf_metric_type().str());
    if (type.equals("1")) {
      _currentOspfRedistribution.setMetricType(OspfRedistribution.MetricType.E1);
    } else if (type.equals("2")) {
      _currentOspfRedistribution.setMetricType(OspfRedistribution.MetricType.E2);
    } else {
      warn(ctx, String.format("Expected OSPF metric-type 1 or 2, but got '%s'", type));
    }
  }

  @Override
  public void exitCrocr_set_routemap(FortiosParser.Crocr_set_routemapContext ctx) {
    toRouteMap(ctx.route_map_name(), FortiosStructureUsage.OSPF_REDISTRIBUTE_ROUTE_MAP)
        .ifPresent(_currentOspfRedistribution::setRoutemap);
  }

  @Override
  public void exitCrocr_set_status(FortiosParser.Crocr_set_statusContext ctx) {
    _currentOspfRedistribution.setStatus(toBoolean(ctx.enable_or_disable()));
  }

  /** Converts an OSPF area ID, either an IP address or a 32-bit integer, to its numeric value. */
  private @Nonnull Optional<Long> toAreaId(
      ParserRuleContext messageCtx, FortiosParser.Ospf_area_idContext ctx) {
    String str = toString(ctx.str());
    if (str.indexOf('.') >= 0) {
      try {
        return Optional.of(Ip.parse(str).asLong());
      } catch (IllegalArgumentException e) {
        warn(messageCtx, String.format("Cannot parse %s as an OSPF area ID", str));
        return Optional.empty();
      }
    }
    return toLongInSpace(messageCtx, str, OSPF_AREA_ID_SPACE, "OSPF area ID");
  }

  @Override
  public void exitSvw_edit(Svw_editContext ctx) {
    _currentVdom = toString(ctx.vdom);
  }

  @Override
  public void exitS_vdom_wrapper(S_vdom_wrapperContext ctx) {
    if (ctx.VDOM_NEXT() != null || ctx.VDOM_WRAPPER_END() != null) {
      _currentVdom = DEFAULT_VDOM;
    }
  }

  /**
   * Name of an address, addrgrp, virtual IP, service, or service group of the VDOM being
   * configured.
   */
  private @Nonnull String currentVdomObjectName(String name) {
    return computeVdomObjectName(_currentVdom, name);
  }

  /** Static routes of the VDOM being configured, by sequence number. */
  private @Nonnull Map<String, StaticRoute> currentVdomStaticRoutes() {
    return _c.getStaticRoutes().computeIfAbsent(_currentVdom, vdom -> new HashMap<>());
  }

  @Override
  public void enterCvip1_edit(Cvip1_editContext ctx) {
    Optional<String> name = toString(ctx, ctx.interface_name());
    _currentIpsecPhase1Interface =
        name.map(n -> _c.getIpsecPhase1Interfaces().computeIfAbsent(n, IpsecPhase1Interface::new))
            // Parsed but discarded
            .orElseGet(() -> new IpsecPhase1Interface(toString(ctx.interface_name().str())));
  }

  @Override
  public void exitCvip1_edit(Cvip1_editContext ctx) {
    _currentIpsecPhase1Interface = null;
  }

  @Override
  public void exitCvip1_set_dhgrp(Cvip1_set_dhgrpContext ctx) {
    _currentIpsecPhase1Interface.setDhGroups(toIntegers(ctx.groups));
  }

  @Override
  public void exitCvip1_set_interface(Cvip1_set_interfaceContext ctx) {
    toString(ctx, ctx.iface).ifPresent(_currentIpsecPhase1Interface::setInterface);
  }

  @Override
  public void exitCvip1_set_local_gw(Cvip1_set_local_gwContext ctx) {
    _currentIpsecPhase1Interface.setLocalGw(toIp(ctx.gateway));
  }

  @Override
  public void exitCvip1_set_proposal(Cvip1_set_proposalContext ctx) {
    _currentIpsecPhase1Interface.setProposals(toStrings(ctx.proposals));
  }

  @Override
  public void exitCvip1_set_psksecret(Cvip1_set_psksecretContext ctx) {
    _currentIpsecPhase1Interface.setPskSecret(String.join(" ", toStrings(ctx.values)));
  }

  @Override
  public void exitCvip1_set_type(Cvip1_set_typeContext ctx) {
    _currentIpsecPhase1Interface.setType(
        IpsecPhase1Interface.Type.valueOf(ctx.type.getText().toUpperCase()));
  }

  @Override
  public void enterCvip2_edit(Cvip2_editContext ctx) {
    String name = toString(ctx.ipsec_phase2_name().str());
    _currentIpsecPhase2Interface =
        _c.getIpsecPhase2Interfaces().computeIfAbsent(name, IpsecPhase2Interface::new);
  }

  @Override
  public void exitCvip2_edit(Cvip2_editContext ctx) {
    _currentIpsecPhase2Interface = null;
  }

  @Override
  public void exitCvip2_set_dhgrp(Cvip2_set_dhgrpContext ctx) {
    _currentIpsecPhase2Interface.setDhGroups(toIntegers(ctx.groups));
  }

  @Override
  public void exitCvip2_set_dst_subnet(Cvip2_set_dst_subnetContext ctx) {
    _currentIpsecPhase2Interface.setDstSubnet(toPrefix(ctx.subnet));
  }

  @Override
  public void exitCvip2_set_encapsulation(Cvip2_set_encapsulationContext ctx) {
    _currentIpsecPhase2Interface.setEncapsulation(
        ctx.encap.TUNNEL_MODE() != null
            ? IpsecEncapsulationMode.TUNNEL
            : IpsecEncapsulationMode.TRANSPORT);
  }

  @Override
  public void exitCvip2_set_pfs(Cvip2_set_pfsContext ctx) {
    _currentIpsecPhase2Interface.setPfs(toBoolean(ctx.value));
  }

  @Override
  public void exitCvip2_set_phase1name(Cvip2_set_phase1nameContext ctx) {
    toString(ctx, ctx.name).ifPresent(_currentIpsecPhase2Interface::setPhase1Name);
  }

  @Override
  public void exitCvip2_set_proposal(Cvip2_set_proposalContext ctx) {
    _currentIpsecPhase2Interface.setProposals(toStrings(ctx.proposals));
  }

  @Override
  public void exitCvip2_set_src_subnet(Cvip2_set_src_subnetContext ctx) {
    _currentIpsecPhase2Interface.setSrcSubnet(toPrefix(ctx.subnet));
  }

  private static @Nonnull List<Integer> toIntegers(List<Uint8Context> ctxs) {
    return ctxs.stream()
        .map(ctx -> Integer.parseInt(ctx.getText()))
        .collect(ImmutableList.toImmutableList());
  }

  private static @Nonnull List<String> toStrings(List<StrContext> ctxs) {
    return ctxs.stream()
        .map(FortiosConfigurationBuilder::toString)
        .collect(ImmutableList.toImmutableList());
  }

  @Override
  public void exitCvip1_set_remote_gw(Cvip1_set_remote_gwContext ctx) {
    _currentIpsecPhase1Interface.setRemoteGw(toIp(ctx.gateway));
  }

  @Override
  public void enterCrs_edit(Crs_editContext ctx) {
    Optional<Long> routeNum = toLong(ctx, ctx.route_num());
    StaticRoute existing =
        routeNum.map(Object::toString).map(currentVdomStaticRoutes()::get).orElse(null);
    if (existing != null) {
      // Make a clone to edit
      _currentStaticRoute = SerializationUtils.clone(existing);
    } else {
      _currentStaticRoute = new StaticRoute(toString(ctx.route_num().str()));
    }
    _currentStaticRouteNumValid = routeNum.isPresent();
  }

  @Override
  public void exitCrs_edit(Crs_editContext ctx) {
    String invalidReason = staticRouteValid(_currentStaticRoute, _currentStaticRouteNumValid);
    if (invalidReason == null) {
      currentVdomStaticRoutes().put(_currentStaticRoute.getSeqNum(), _currentStaticRoute);
    } else {
      warn(ctx, String.format("Static route edit block ignored: %s", invalidReason));
    }
    _currentStaticRoute = null;
  }

  @Override
  public void exitCrs_set_blackhole(Crs_set_blackholeContext ctx) {
    _currentStaticRoute.setBlackhole(toBoolean(ctx.enabled));
  }

  @Override
  public void exitCrs_set_device(Crs_set_deviceContext ctx) {
    toInterface(ctx, ctx.iface, FortiosStructureUsage.STATIC_ROUTE_DEVICE)
        .ifPresent(_currentStaticRoute::setDevice);
  }

  @Override
  public void exitCrs_set_distance(Crs_set_distanceContext ctx) {
    toInteger(ctx, ctx.route_distance()).ifPresent(_currentStaticRoute::setDistance);
  }

  @Override
  public void exitCrs_set_dst(Crs_set_dstContext ctx) {
    _currentStaticRoute.setDst(toPrefix(ctx.dst));
  }

  @Override
  public void exitCrs_set_gateway(Crs_set_gatewayContext ctx) {
    _currentStaticRoute.setGateway(toIp(ctx.gateway));
  }

  @Override
  public void exitCrs_set_sdwan(Crs_set_sdwanContext ctx) {
    _currentStaticRoute.setSdwanEnabled(toBoolean(ctx.enabled));
  }

  @Override
  public void exitCrs_set_status(Crs_set_statusContext ctx) {
    _currentStaticRoute.setStatus(
        toBoolean(ctx.enabled) ? StaticRoute.Status.ENABLE : StaticRoute.Status.DISABLE);
  }

  @Override
  public void exitCrs_set_vrf(Crs_set_vrfContext ctx) {
    toInteger(ctx, ctx.value).ifPresent(_currentStaticRoute::setVrf);
  }

  @Override
  public void enterCrrm_edit(Crrm_editContext ctx) {
    Optional<String> name = toString(ctx, ctx.route_map_name());
    _currentRouteMap =
        name.map(_c.getRouteMaps()::get)
            .orElseGet(() -> new RouteMap(toString(ctx.route_map_name().str())));
    _currentRouteMapNameValid = name.isPresent();
  }

  @Override
  public void exitCrrm_edit(Crrm_editContext ctx) {
    // If edited item is valid, add/update the entry in VS map
    if (_currentRouteMapNameValid) {
      String name = _currentRouteMap.getName();
      _c.defineStructure(FortiosStructureType.ROUTE_MAP, name, ctx);
      _c.getRouteMaps().put(name, _currentRouteMap);
    } else {
      warn(ctx, "Route-map edit block ignored: name is invalid");
    }
    _currentRouteMap = null;
  }

  @Override
  public void exitCrrme_set_comments(Crrme_set_commentsContext ctx) {
    _currentRouteMap.setComments(toString(ctx.comment));
  }

  @Override
  public void enterCrrmecr_edit(Crrmecr_editContext ctx) {
    Optional<Long> name = toLong(ctx, ctx.route_map_rule_number());
    RouteMapRule existing =
        name.map(l -> _currentRouteMap.getRules().get(l.toString())).orElse(null);
    _currentRouteMapRuleNameValid = name.isPresent();
    if (existing != null) {
      // Make a clone to edit
      _currentRouteMapRule = SerializationUtils.clone(existing);
    } else {
      _currentRouteMapRule = new RouteMapRule(toString(ctx.route_map_rule_number().str()));
    }
  }

  @Override
  public void exitCrrmecr_edit(Crrmecr_editContext ctx) {
    // If edited item is valid, add/update the entry in VS map
    if (_currentRouteMapRuleNameValid) {
      String name = _currentRouteMapRule.getNumber();
      _currentRouteMap.getRules().put(name, _currentRouteMapRule);
    } else {
      warn(ctx, "Route-map rule edit block ignored: name is invalid");
    }
    _currentRouteMapRule = null;
  }

  @Override
  public void exitCrrmecre_set_action(Crrmecre_set_actionContext ctx) {
    _currentRouteMapRule.setAction(toAction(ctx.route_map_action()));
  }

  @Override
  public void exitCrrmecre_set_match_ip_address(Crrmecre_set_match_ip_addressContext ctx) {
    toAccessListOrPrefixList(ctx.access_list_or_prefix_list_name())
        .ifPresent(_currentRouteMapRule::setMatchIpAddress);
  }

  private Optional<String> toAccessListOrPrefixList(Access_list_or_prefix_list_nameContext ctx) {
    String name = toString(ctx.access_list_name().str());
    int line = ctx.start.getLine();
    FortiosStructureUsage usage = FortiosStructureUsage.ROUTE_MAP_MATCH_IP_ADDRESS;
    if (_c.getAccessLists().containsKey(name)) {
      _c.referenceStructure(FortiosStructureType.ACCESS_LIST, name, usage, line);
      return Optional.of(name);
    }
    if (_c.getPrefixLists().containsKey(name)) {
      _c.referenceStructure(FortiosStructureType.PREFIX_LIST, name, usage, line);
      return Optional.of(name);
    }
    warn(
        ctx,
        String.format("Access-list or prefix-list %s is undefined and cannot be referenced", name));
    _c.undefined(FortiosStructureType.ACCESS_LIST_OR_PREFIX_LIST, name, usage, line);
    return Optional.empty();
  }

  @Override
  public void enterCfisn_edit(Cfisn_editContext ctx) {
    Optional<String> name = toString(ctx, ctx.internet_service_name());
    _currentInternetServiceName =
        name.map(_c.getInternetServiceNames()::get)
            .orElseGet(() -> new InternetServiceName(toString(ctx.internet_service_name().str())));
    _currentInternetServiceNameNameValid = name.isPresent();
  }

  @Override
  public void exitCfisn_edit(Cfisn_editContext ctx) {
    String name = _currentInternetServiceName.getName();
    // TODO better validation
    if (_currentInternetServiceNameNameValid) {
      _c.getInternetServiceNames().put(name, _currentInternetServiceName);
    } else {
      warn(ctx, "Internet-service-name edit block ignored: name is invalid");
    }
    _currentInternetServiceName = null;
  }

  @Override
  public void exitCfisne_set_internet_service_id(Cfisne_set_internet_service_idContext ctx) {
    toLong(ctx, ctx.internet_service_id())
        .ifPresent(_currentInternetServiceName::setInternetServiceId);
  }

  @Override
  public void exitCfisne_set_type(Cfisne_set_typeContext ctx) {
    _currentInternetServiceName.setType(toType(ctx.internet_service_name_type()));
  }

  private InternetServiceName.Type toType(Internet_service_name_typeContext ctx) {
    if (ctx.DEFAULT() != null) {
      return InternetServiceName.Type.DEFAULT;
    }
    assert ctx.LOCATION() != null;
    return InternetServiceName.Type.LOCATION;
  }

  @Override
  public void enterCfp_edit(Cfp_editContext ctx) {
    Optional<Long> number = toLong(ctx, ctx.policy_number());
    Policy existing = number.map(Object::toString).map(_c.getPolicies()::get).orElse(null);
    if (existing != null) {
      // Make a clone to edit
      _currentPolicy = SerializationUtils.clone(existing);
    } else {
      _currentPolicy = new Policy(toString(ctx.policy_number().str()));
    }
    _currentPolicyValid = number.isPresent();
  }

  @Override
  public void exitCfp_edit(Cfp_editContext ctx) {
    // If edited policy is valid, add/update the entry in VS map
    String number = _currentPolicy.getNumber();
    String invalidReason = policyValid(_currentPolicy, _currentPolicyValid);
    if (invalidReason == null && negatesVip(_currentPolicy)) {
      invalidReason = "cannot negate vips";
    }
    if (invalidReason == null) { // policy is valid
      _c.defineStructure(FortiosStructureType.POLICY, number, ctx);
      _c.referenceStructure(
          FortiosStructureType.POLICY,
          number,
          FortiosStructureUsage.POLICY_SELF_REF,
          ctx.start.getLine());
      _c.getPolicies().put(number, _currentPolicy);
    } else {
      warn(ctx, String.format("Policy edit block ignored: %s", invalidReason));
    }
    _currentPolicy = null;
  }

  @Override
  public void exitCfp_clone(Cfp_cloneContext ctx) {
    String name = toString(ctx.name.str());
    Policy existing = _c.getPolicies().get(name);
    if (existing == null) {
      warn(ctx, String.format("Cannot clone a non-existent policy %s", name));
      _c.undefined(
          FortiosStructureType.POLICY,
          name,
          FortiosStructureUsage.POLICY_CLONE,
          ctx.start.getLine());
      return;
    }

    Optional<Long> to = toLong(ctx, ctx.to);
    if (!to.isPresent()) {
      warn(ctx, "Cannot create a cloned policy with an invalid name");
      return;
    }

    String toNumber = to.get().toString();
    if (_c.getPolicies().containsKey(toNumber)) {
      warn(ctx, String.format("Cannot clone, policy %s already exists", toNumber));
      return;
    }
    Policy clone = SerializationUtils.clone(existing);
    clone.setNumber(toNumber);
    _c.getPolicies().put(toNumber, clone);
    _c.defineStructure(FortiosStructureType.POLICY, toNumber, ctx);
    _c.referenceStructure(
        FortiosStructureType.POLICY,
        toNumber,
        FortiosStructureUsage.POLICY_SELF_REF,
        ctx.start.getLine());
  }

  @Override
  public void exitCfp_delete(Cfp_deleteContext ctx) {
    String name = toString(ctx.name.str());
    if (!_c.getPolicies().containsKey(name)) {
      warn(ctx, String.format("Cannot delete a non-existent policy %s", name));
      _c.undefined(
          FortiosStructureType.POLICY,
          name,
          FortiosStructureUsage.POLICY_DELETE,
          ctx.start.getLine());
      return;
    }
    _c.deleteStructure(name, FortiosStructureType.POLICY);
    _c.getPolicies().remove(name);
  }

  @Override
  public void exitCfp_move(Cfp_moveContext ctx) {
    String name = toString(ctx.name.str());
    String pivot = toString(ctx.pivot.str());
    if (!_c.getPolicies().containsKey(name)) {
      warn(ctx, String.format("Cannot move a non-existent policy %s", name));
      _c.undefined(
          FortiosStructureType.POLICY,
          name,
          FortiosStructureUsage.POLICY_MOVE,
          ctx.start.getLine());
      return;
    }
    if (!_c.getPolicies().containsKey(pivot)) {
      warn(ctx, String.format("Cannot move around a non-existent policy %s", pivot));
      _c.undefined(
          FortiosStructureType.POLICY,
          name,
          FortiosStructureUsage.POLICY_MOVE_PIVOT,
          ctx.start.getLine());
      return;
    }

    if (ctx.after_or_before().AFTER() != null) {
      _c.getPolicies().moveAfter(name, pivot);
    } else {
      assert ctx.after_or_before().BEFORE() != null;
      _c.getPolicies().moveBefore(name, pivot);
    }
  }

  @Override
  public void exitCfp_set_action(Cfp_set_actionContext ctx) {
    _currentPolicy.setAction(toAction(ctx.policy_action()));
  }

  @Override
  public void exitCfp_set_comments(Cfp_set_commentsContext ctx) {
    _currentPolicy.setComments(toString(ctx.comments));
  }

  @Override
  public void exitCfp_set_name(Cfp_set_nameContext ctx) {
    toString(ctx, ctx.name).ifPresent(_currentPolicy::setName);
  }

  @Override
  public void exitCfp_set_status(Cfp_set_statusContext ctx) {
    _currentPolicy.setStatus(toStatus(ctx.status));
  }

  @Override
  public void exitCfp_set_srcaddr_negate(Cfp_set_srcaddr_negateContext ctx) {
    _currentPolicy.setSrcAddrNegate(toBoolean(ctx.value));
  }

  @Override
  public void exitCfp_set_dstaddr_negate(Cfp_set_dstaddr_negateContext ctx) {
    _currentPolicy.setDstAddrNegate(toBoolean(ctx.value));
  }

  @Override
  public void exitCfp_set_service_negate(Cfp_set_service_negateContext ctx) {
    _currentPolicy.setServiceNegate(toBoolean(ctx.value));
  }

  // List items
  @Override
  public void exitCfp_set_dstaddr(Cfp_set_dstaddrContext ctx) {
    toAddrgrpMemberUUIDs(ctx.addresses, FortiosStructureUsage.POLICY_DSTADDR, true)
        .ifPresent(addresses -> {
          Set<BatfishUUID> addrs = _currentPolicy.getDstAddrUUIDs();
          addrs.clear();
          addrs.addAll(addresses);
        });
  }

  @Override
  public void exitCfp_set_srcaddr(Cfp_set_srcaddrContext ctx) {
    toAddrgrpMemberUUIDs(ctx.addresses, FortiosStructureUsage.POLICY_SRCADDR, true)
        .ifPresent(addresses -> {
          Set<BatfishUUID> addrs = _currentPolicy.getSrcAddrUUIDs();
          addrs.clear();
          addrs.addAll(addresses);
        });
  }

  @Override
  public void exitCfp_set_dstintf(Cfp_set_dstintfContext ctx) {
    toInterfacesAndZones(ctx.interfaces, FortiosStructureUsage.POLICY_DSTINTF, false)
        .ifPresent(i -> {
          Set<String> ifaces = _currentPolicy.getDstIntf();
          ifaces.clear();
          ifaces.addAll(i.getInterfaces());

          Set<BatfishUUID> zones = _currentPolicy.getDstIntfZoneUUIDs();
          zones.clear();
          zones.addAll(i.getZones());
        });
  }

  @Override
  public void exitCfp_set_srcintf(Cfp_set_srcintfContext ctx) {
    toInterfacesAndZones(ctx.interfaces, FortiosStructureUsage.POLICY_SRCINTF, true)
        .ifPresent(i -> {
          Set<String> ifaces = _currentPolicy.getSrcIntf();
          ifaces.clear();
          ifaces.addAll(i.getInterfaces());

          Set<BatfishUUID> zones = _currentPolicy.getSrcIntfZoneUUIDs();
          zones.clear();
          zones.addAll(i.getZones());
        });
  }

  @Override
  public void exitCfp_set_service(Cfp_set_serviceContext ctx) {
    toServiceGroupMemberUUIDs(ctx.services, FortiosStructureUsage.POLICY_SERVICE, true)
        .ifPresent(s -> {
          Set<BatfishUUID> service = _currentPolicy.getServiceUUIDs();
          service.clear();
          service.addAll(s);
        });
  }

  @Override
  public void exitCfp_append_dstaddr(Cfp_append_dstaddrContext ctx) {
    toAddrgrpMemberUUIDs(ctx.addresses, FortiosStructureUsage.POLICY_DSTADDR, true)
        .ifPresent(a -> {
          Set<BatfishUUID> addrs = _currentPolicy.getDstAddrUUIDs();
          addrs.addAll(a);
        });
  }

  @Override
  public void exitCfp_append_srcaddr(Cfp_append_srcaddrContext ctx) {
    toAddrgrpMemberUUIDs(ctx.addresses, FortiosStructureUsage.POLICY_SRCADDR, true)
        .ifPresent(a -> {
          Set<BatfishUUID> addrs = _currentPolicy.getSrcAddrUUIDs();
          addrs.addAll(a);
        });
  }

  @Override
  public void exitCfp_append_dstintf(Cfp_append_dstintfContext ctx) {
    toInterfacesAndZones(ctx.interfaces, FortiosStructureUsage.POLICY_DSTINTF, false)
        .ifPresent(i -> {
          Set<String> ifaces = _currentPolicy.getDstIntf();
          ifaces.addAll(i.getInterfaces());

          Set<BatfishUUID> zones = _currentPolicy.getDstIntfZoneUUIDs();
          zones.addAll(i.getZones());
        });
  }

  @Override
  public void exitCfp_append_srcintf(Cfp_append_srcintfContext ctx) {
    toInterfacesAndZones(ctx.interfaces, FortiosStructureUsage.POLICY_SRCINTF, true)
        .ifPresent(i -> {
          Set<String> ifaces = _currentPolicy.getSrcIntf();
          ifaces.addAll(i.getInterfaces());

          Set<BatfishUUID> zones = _currentPolicy.getSrcIntfZoneUUIDs();
          zones.addAll(i.getZones());
        });
  }

  @Override
  public void exitCfp_append_service(Cfp_append_serviceContext ctx) {
    toServiceGroupMemberUUIDs(ctx.services, FortiosStructureUsage.POLICY_SERVICE, true)
        .ifPresent(s -> {
          Set<BatfishUUID> service = _currentPolicy.getServiceUUIDs();
          service.addAll(s);
        });
  }

  @Override
  public void enterCfsg_edit(Cfsg_editContext ctx) {
    Optional<String> name = toString(ctx, ctx.service_name()).map(this::currentVdomObjectName);
    ServiceGroup existing = name.map(_c.getServiceGroups()::get).orElse(null);
    if (existing != null) {
      // Make a clone to edit
      _currentServiceGroup = SerializationUtils.clone(existing);
    } else {
      _currentServiceGroup =
          new ServiceGroup(currentVdomObjectName(toString(ctx.service_name().str())), getUUID());
    }
    _currentServiceGroupNameValid = name.isPresent();
  }

  @Override
  public void exitCfsg_edit(Cfsg_editContext ctx) {
    String name = _currentServiceGroup.getName();
    String invalidReason = serviceGroupValid(_currentServiceGroup, _currentServiceGroupNameValid);
    if (invalidReason == null) { // service group edit block is valid
      _c.getRenameableObjects().put(_currentServiceGroup.getBatfishUUID(), _currentServiceGroup);
      _c.defineStructure(FortiosStructureType.SERVICE_GROUP, name, ctx);
      _c.getServiceGroups().put(name, _currentServiceGroup);
    } else {
      warn(ctx, String.format("Service group edit block ignored: %s", invalidReason));
    }
    _currentServiceGroup = null;
  }

  @Override
  public void exitCfsg_rename(Cfsg_renameContext ctx) {
    Optional<String> currentNameOpt = toString(ctx, ctx.current_name);
    Optional<String> newNameOpt = toString(ctx, ctx.new_name);
    if (!newNameOpt.isPresent() || !currentNameOpt.isPresent()) {
      return;
    }

    String currentName = currentVdomObjectName(currentNameOpt.get());
    String newName = currentVdomObjectName(newNameOpt.get());
    if (!_c.getServiceGroups().containsKey(currentName)) {
      warnRenameNonExistent(ctx, currentName, FortiosStructureType.SERVICE_GROUP);
      return;
    }
    if (_c.getServices().containsKey(newName) || _c.getServiceGroups().containsKey(newName)) {
      // TODO handle conflicting renames
      warnRenameConflict(ctx, currentName, newName, FortiosStructureType.SERVICE_GROUP);
      return;
    }
    // Rename refs / def
    _c.renameStructure(
        currentName,
        newName,
        FortiosStructureType.SERVICE_GROUP,
        ImmutableSet.of(FortiosStructureType.SERVICE_CUSTOM, FortiosStructureType.SERVICE_GROUP));
    // Rename the object itself
    ServiceGroup current = _c.getServiceGroups().remove(currentName);
    current.setName(newName);
    _c.getServiceGroups().put(newName, current);
    // Add the rename as part of the def
    _c.defineStructure(FortiosStructureType.SERVICE_GROUP, newName, ctx);
  }

  @Override
  public void exitCfsg_set_comment(Cfsg_set_commentContext ctx) {
    _currentServiceGroup.setComment(toString(ctx.comment));
  }

  @Override
  public void exitCfsg_set_member(Cfsg_set_memberContext ctx) {
    toServiceGroupMemberUUIDs(
            ctx.service_names(), FortiosStructureUsage.SERVICE_GROUP_MEMBER, false)
        .ifPresent(newMembers -> {
          // See if any of the new members is invalid / the parent of the current group
          ServiceGroup parent =
              getParentServiceGroup(
                  _currentServiceGroup.getBatfishUUID(),
                  newMembers,
                  _c.getServiceGroups().values());
          if (parent != null) {
            warn(
                ctx,
                String.format(
                    "Service group %s cannot be added to %s as it would create a cycle",
                    parent.getName(), _currentServiceGroup.getName()));
            return;
          }

          Set<BatfishUUID> members = _currentServiceGroup.getMemberUUIDs();
          members.clear();
          members.addAll(newMembers);
        });
  }

  @Override
  public void exitCfsga_member(Cfsga_memberContext ctx) {
    toServiceGroupMemberUUIDs(
            ctx.service_names(), FortiosStructureUsage.SERVICE_GROUP_MEMBER, false)
        .ifPresent(newMembers -> {
          // See if any of the new members is invalid / the parent of the current group
          ServiceGroup parent =
              getParentServiceGroup(
                  _currentServiceGroup.getBatfishUUID(),
                  newMembers,
                  _c.getServiceGroups().values());
          if (parent != null) {
            warn(
                ctx,
                String.format(
                    "Service group %s cannot be added to %s as it would create a cycle",
                    parent.getName(), _currentServiceGroup.getName()));
            return;
          }

          _currentServiceGroup.getMemberUUIDs().addAll(newMembers);
        });
  }

  @Override
  public void enterCfsc_edit(Cfsc_editContext ctx) {
    Optional<String> name = toString(ctx, ctx.service_name()).map(this::currentVdomObjectName);
    Service existing = name.map(_c.getServices()::get).orElse(null);
    if (existing != null) {
      // Make a clone to edit
      _currentService = SerializationUtils.clone(existing);
    } else {
      _currentService =
          new Service(currentVdomObjectName(toString(ctx.service_name().str())), getUUID());
    }
    _currentServiceValid = name.isPresent();
  }

  @Override
  public void exitCfsc_edit(Cfsc_editContext ctx) {
    String name = _currentService.getName();
    String invalidReason = serviceValid(_currentService, _currentServiceValid);
    if (invalidReason == null) { // service edit block is valid
      _c.getRenameableObjects().put(_currentService.getBatfishUUID(), _currentService);
      _c.defineStructure(FortiosStructureType.SERVICE_CUSTOM, name, ctx);
      _c.getServices().put(name, _currentService);
    } else {
      warn(ctx, String.format("Service edit block ignored: %s", invalidReason));
    }
    _currentService = null;
  }

  @Override
  public void exitCfsc_rename(Cfsc_renameContext ctx) {
    Optional<String> currentNameOpt = toString(ctx, ctx.current_name);
    Optional<String> newNameOpt = toString(ctx, ctx.new_name);
    assert currentNameOpt.isPresent();
    assert newNameOpt.isPresent();

    String currentName = currentVdomObjectName(currentNameOpt.get());
    String newName = currentVdomObjectName(newNameOpt.get());
    if (!_c.getServices().containsKey(currentName)) {
      warnRenameNonExistent(ctx, currentName, FortiosStructureType.SERVICE_CUSTOM);
      return;
    }
    if (_c.getServices().containsKey(newName) || _c.getServiceGroups().containsKey(newName)) {
      // TODO handle conflicting renames
      warnRenameConflict(ctx, currentName, newName, FortiosStructureType.SERVICE_CUSTOM);
      return;
    }
    // Rename refs / def
    _c.renameStructure(
        currentName,
        newName,
        FortiosStructureType.SERVICE_CUSTOM,
        ImmutableSet.of(FortiosStructureType.SERVICE_CUSTOM, FortiosStructureType.SERVICE_GROUP));
    // Rename the object itself
    Service currentService = _c.getServices().remove(currentName);
    currentService.setName(newName);
    _c.getServices().put(newName, currentService);
    // Add the rename as part of the def
    _c.defineStructure(FortiosStructureType.SERVICE_CUSTOM, newName, ctx);
  }

  @Override
  public void exitCfsc_set_comment(Cfsc_set_commentContext ctx) {
    _currentService.setComment(toString(ctx.comment));
  }

  @Override
  public void exitCfsc_set_icmpcode(Cfsc_set_icmpcodeContext ctx) {
    if (_currentService.getProtocolEffective() != Protocol.ICMP
        && _currentService.getProtocolEffective() != Protocol.ICMP6) {
      warn(
          ctx,
          String.format(
              "Cannot set ICMP code for service %s when protocol is not set to ICMP or ICMP6.",
              _currentService.getName()));
      return;
    } else if (_currentService.getIcmpType() == null) {
      warn(
          ctx,
          String.format(
              "Cannot set ICMP code for service %s when ICMP type is not set.",
              _currentService.getName()));
      return;
    }
    _currentService.setIcmpCode(toInteger(ctx.code));
  }

  @Override
  public void exitCfsc_set_icmptype(Cfsc_set_icmptypeContext ctx) {
    if (_currentService.getProtocolEffective() != Protocol.ICMP
        && _currentService.getProtocolEffective() != Protocol.ICMP6) {
      warn(
          ctx,
          String.format(
              "Cannot set ICMP type for service %s when protocol is not set to ICMP or ICMP6.",
              _currentService.getName()));
      return;
    }
    _currentService.setIcmpType(toInteger(ctx.type));
  }

  @Override
  public void exitCfsc_set_protocol(Cfsc_set_protocolContext ctx) {
    _currentService.setProtocol(toProtocol(ctx.protocol));
  }

  @Override
  public void exitCfsc_set_protocol_number(Cfsc_set_protocol_numberContext ctx) {
    if (_currentService.getProtocolEffective() != Protocol.IP) {
      warn(
          ctx,
          String.format(
              "Cannot set IP protocol number for service %s when protocol is not set to IP.",
              _currentService.getName()));
      return;
    }
    toInteger(ctx, ctx.ip_protocol_number()).ifPresent(_currentService::setProtocolNumber);
  }

  @Override
  public void exitCfsc_set_sctp_portrange(Cfsc_set_sctp_portrangeContext ctx) {
    if (_currentService.getProtocolEffective() != Protocol.TCP_UDP_SCTP) {
      warn(
          ctx,
          String.format(
              "Cannot set SCTP port range for service %s when protocol is not set to TCP/UDP/SCTP.",
              _currentService.getName()));
      return;
    }
    _currentService.setSctpPortRangeDst(toDstIntegerSpace(ctx.service_port_ranges()));
    _currentService.setSctpPortRangeSrc(toSrcIntegerSpace(ctx.service_port_ranges()).orElse(null));
  }

  @Override
  public void exitCfsc_set_tcp_portrange(Cfsc_set_tcp_portrangeContext ctx) {
    if (_currentService.getProtocolEffective() != Protocol.TCP_UDP_SCTP) {
      warn(
          ctx,
          String.format(
              "Cannot set TCP port range for service %s when protocol is not set to TCP/UDP/SCTP.",
              _currentService.getName()));
      return;
    }
    _currentService.setTcpPortRangeDst(toDstIntegerSpace(ctx.service_port_ranges()));
    _currentService.setTcpPortRangeSrc(toSrcIntegerSpace(ctx.service_port_ranges()).orElse(null));
  }

  @Override
  public void exitCfsc_set_udp_portrange(Cfsc_set_udp_portrangeContext ctx) {
    if (_currentService.getProtocolEffective() != Protocol.TCP_UDP_SCTP) {
      warn(
          ctx,
          String.format(
              "Cannot set UDP port range for service %s when protocol is not set to TCP/UDP/SCTP.",
              _currentService.getName()));
      return;
    }
    _currentService.setUdpPortRangeDst(toDstIntegerSpace(ctx.service_port_ranges()));
    _currentService.setUdpPortRangeSrc(toSrcIntegerSpace(ctx.service_port_ranges()).orElse(null));
  }

  @Override
  public void enterCfsc_unset_icmpcode(Cfsc_unset_icmpcodeContext ctx) {
    if (_currentService.getProtocolEffective() != Protocol.ICMP
        && _currentService.getProtocolEffective() != Protocol.ICMP6) {
      warn(
          ctx,
          String.format(
              "Cannot unset ICMP code for service %s when protocol is not set to ICMP or ICMP6.",
              _currentService.getName()));
      return;
    } else if (_currentService.getIcmpType() == null) {
      warn(
          ctx,
          String.format(
              "Cannot unset ICMP code for service %s when icmptype is unset.",
              _currentService.getName()));
      return;
    }
    _currentService.setIcmpCode(null);
  }

  @Override
  public void enterCfsc_unset_icmptype(Cfsc_unset_icmptypeContext ctx) {
    if (_currentService.getProtocolEffective() != Protocol.ICMP
        && _currentService.getProtocolEffective() != Protocol.ICMP6) {
      warn(
          ctx,
          String.format(
              "Cannot unset ICMP type for service %s when protocol is not set to ICMP or ICMP6.",
              _currentService.getName()));
      return;
    }
    _currentService.setIcmpType(null);
    // device also clears code
    _currentService.setIcmpCode(null);
  }

  @Override
  public void enterCsz_edit(Csz_editContext ctx) {
    Optional<String> name = toString(ctx, ctx.zone_name());
    Zone existing = name.map(_c.getZones()::get).orElse(null);
    _currentZoneNameValid = name.isPresent();
    if (existing != null) {
      // Make a clone to edit
      _currentZone = SerializationUtils.clone(existing);
    } else {
      _currentZone = new Zone(toString(ctx.zone_name().str()), getUUID());
    }
  }

  /** Returns message indicating why this zone can't be committed in the CLI, or null if it can */
  private static @Nullable String getZoneInvalidReason(
      Zone zone, boolean nameValid, Set<String> interfaceNames) {
    if (!nameValid) {
      return "name is invalid";
    } else if (interfaceNames.contains(zone.getName())) {
      return "name conflicts with a system interface name";
    } else if (zone.getInterface().isEmpty()) {
      return "interface must be set";
    }
    return null;
  }

  @Override
  public void exitCsz_edit(Csz_editContext ctx) {
    // If edited item is valid, add/update the entry in VS map
    String invalidReason =
        _currentZone.getSdwan()
            ? "name conflicts with an SD-WAN zone name"
            : getZoneInvalidReason(
                _currentZone, _currentZoneNameValid, _c.getInterfaces().keySet());
    if (invalidReason == null) { // is valid
      String name = _currentZone.getName();
      _c.defineStructure(FortiosStructureType.ZONE, name, ctx);
      _c.referenceStructure(
          FortiosStructureType.ZONE,
          name,
          FortiosStructureUsage.ZONE_SELF_REF,
          ctx.start.getLine());
      _c.getZones().put(name, _currentZone);
      _c.getRenameableObjects().put(_currentZone.getBatfishUUID(), _currentZone);
    } else {
      warn(ctx, String.format("Zone edit block ignored: %s", invalidReason));
    }
    _currentZone = null;
  }

  @Override
  public void exitCsz_rename(Csz_renameContext ctx) {
    Optional<String> currentNameOpt = toString(ctx, ctx.current_name);
    Optional<String> newNameOpt = toString(ctx, ctx.new_name);
    if (!newNameOpt.isPresent() || !currentNameOpt.isPresent()) {
      return;
    }

    String currentName = currentNameOpt.get();
    String newName = newNameOpt.get();
    Zone renamed = _c.getZones().get(currentName);
    if (renamed == null || renamed.getSdwan()) {
      warnRenameNonExistent(ctx, currentName, FortiosStructureType.ZONE);
      return;
    }
    if (_c.getZones().containsKey(newName) || _c.getInterfaces().containsKey(newName)) {
      // TODO handle conflicting renames
      warnRenameConflict(ctx, currentName, newName, FortiosStructureType.ZONE);
      return;
    }
    // Rename refs / def
    _c.renameStructure(
        currentName,
        newName,
        FortiosStructureType.ZONE,
        ImmutableSet.of(FortiosStructureType.ZONE, FortiosStructureType.INTERFACE));
    // Rename the object itself
    Zone current = _c.getZones().remove(currentName);
    current.setName(newName);
    _c.getZones().put(newName, current);
    // Add the rename as part of the def
    _c.defineStructure(FortiosStructureType.ZONE, newName, ctx);
  }

  @Override
  public void exitCsz_set_description(Csz_set_descriptionContext ctx) {
    _currentZone.setDescription(toString(ctx.description));
  }

  @Override
  public void exitCsz_set_intrazone(Csz_set_intrazoneContext ctx) {
    _currentZone.setIntrazone(toIntrazoneAction(ctx.value));
  }

  @Override
  public void exitCsz_set_interface(Csz_set_interfaceContext ctx) {
    toZoneInterfaces(ctx.interfaces)
        .ifPresent(newInterfaces -> {
          Set<String> ifaces = _currentZone.getInterface();
          ifaces.clear();
          ifaces.addAll(newInterfaces);
        });
  }

  @Override
  public void exitCsz_append_interface(Csz_append_interfaceContext ctx) {
    toZoneInterfaces(ctx.interfaces)
        .ifPresent(newInterfaces -> _currentZone.getInterface().addAll(newInterfaces));
  }

  @Override
  public void enterCral_edit(Cral_editContext ctx) {
    Optional<String> name = toString(ctx, ctx.access_list_name());
    AccessList existing = name.map(_c.getAccessLists()::get).orElse(null);
    _currentAccessListNameValid = name.isPresent();
    _currentAccessList =
        existing == null ? new AccessList(toString(ctx.access_list_name().str())) : existing;
  }

  @Override
  public void exitCral_edit(Cral_editContext ctx) {
    // If edited item is valid, add/update the entry in VS map
    if (!_currentAccessListNameValid) {
      warn(ctx, "Access-list edit block ignored: name is invalid");
    } else if (_c.getPrefixLists().containsKey(_currentAccessList.getName())) {
      warn(ctx, "Access-list edit block ignored: " + ACCESS_LIST_PREFIX_LIST_NAME_CONFLICT);
    } else {
      String name = _currentAccessList.getName();
      _c.defineStructure(FortiosStructureType.ACCESS_LIST, name, ctx);
      _c.getAccessLists().put(name, _currentAccessList);
    }
    _currentAccessList = null;
  }

  @Override
  public void exitCrale_set_comments(Crale_set_commentsContext ctx) {
    _currentAccessList.setComments(toString(ctx.comment));
  }

  @Override
  public void enterCralecr_edit(Cralecr_editContext ctx) {
    Optional<Long> name = toLong(ctx, ctx.acl_rule_number());
    AccessListRule existing =
        name.map(l -> _currentAccessList.getRules().get(l.toString())).orElse(null);
    _currentAccessListRuleNameValid = name.isPresent();
    if (existing != null) {
      // Make a clone to edit
      _currentAccessListRule = SerializationUtils.clone(existing);
    } else {
      _currentAccessListRule = new AccessListRule(toString(ctx.acl_rule_number().str()));
    }
  }

  /**
   * Returns message indicating why this access-list rule can't be committed in the CLI, or null if
   * it can
   */
  private static @Nullable String getAccessListRuleInvalidReason(
      AccessListRule rule, boolean nameValid) {
    if (!nameValid) {
      return "name is invalid";
    } else if (rule.getWildcard() == null && rule.getPrefix() == null) {
      return "prefix or wildcard must be set";
    }
    return null;
  }

  @Override
  public void exitCralecr_edit(Cralecr_editContext ctx) {
    // If edited item is valid, add/update the entry in VS map
    String invalidReason =
        getAccessListRuleInvalidReason(_currentAccessListRule, _currentAccessListRuleNameValid);
    if (invalidReason == null) { // is valid
      String name = _currentAccessListRule.getNumber();
      _currentAccessList.getRules().put(name, _currentAccessListRule);
    } else {
      warn(ctx, String.format("Access-list rule edit block ignored: %s", invalidReason));
    }
    _currentAccessListRule = null;
  }

  @Override
  public void exitCralecre_set_action(Cralecre_set_actionContext ctx) {
    _currentAccessListRule.setAction(toAction(ctx.permit_or_deny()));
  }

  @Override
  public void exitCralecre_set_exact_match(Cralecre_set_exact_matchContext ctx) {
    _currentAccessListRule.setExactMatch(toBoolean(ctx.enable_or_disable()));
  }

  @Override
  public void exitCralecre_set_prefix(Cralecre_set_prefixContext ctx) {
    _currentAccessListRule.setPrefix(toPrefix(ctx.ip_address_with_mask_or_prefix_or_any()));
  }

  @Override
  public void exitCralecre_set_wildcard(Cralecre_set_wildcardContext ctx) {
    // In this context, FortiOS defies their usual wildcard convention and uses a "Cisco-style"
    // wildcard, meaning that 0s in the mask indicate bits that matter. This matches the convention
    // in the VI IpWildcard class, so do not invert the mask bits when converting this wildcard.
    _currentAccessListRule.setWildcard(toIpWildcard(ctx.ip_wildcard(), false));
  }

  @Override
  public void enterCrpl_edit(Crpl_editContext ctx) {
    Optional<String> name = toString(ctx, ctx.prefix_list_name());
    PrefixList existing = name.map(_c.getPrefixLists()::get).orElse(null);
    _currentPrefixListNameValid = name.isPresent();
    _currentPrefixList =
        existing == null ? new PrefixList(toString(ctx.prefix_list_name().str())) : existing;
  }

  @Override
  public void exitCrpl_edit(Crpl_editContext ctx) {
    // If edited item is valid, add/update the entry in VS map
    if (!_currentPrefixListNameValid) {
      warn(ctx, "Prefix-list edit block ignored: name is invalid");
    } else if (_c.getAccessLists().containsKey(_currentPrefixList.getName())) {
      warn(ctx, "Prefix-list edit block ignored: " + ACCESS_LIST_PREFIX_LIST_NAME_CONFLICT);
    } else {
      String name = _currentPrefixList.getName();
      _c.defineStructure(FortiosStructureType.PREFIX_LIST, name, ctx);
      _c.getPrefixLists().put(name, _currentPrefixList);
    }
    _currentPrefixList = null;
  }

  @Override
  public void exitCrple_set_comments(Crple_set_commentsContext ctx) {
    _currentPrefixList.setComments(toString(ctx.comment));
  }

  @Override
  public void enterCrplecr_edit(Crplecr_editContext ctx) {
    Optional<Long> name = toLong(ctx, ctx.prefix_list_rule_number());
    PrefixListRule existing =
        name.map(l -> _currentPrefixList.getRules().get(l.toString())).orElse(null);
    _currentPrefixListRuleNameValid = name.isPresent();
    if (existing != null) {
      // Make a clone to edit
      _currentPrefixListRule = SerializationUtils.clone(existing);
    } else {
      _currentPrefixListRule = new PrefixListRule(toString(ctx.prefix_list_rule_number().str()));
    }
  }

  /**
   * Returns message indicating why this prefix-list rule can't be committed in the CLI, or null if
   * it can
   */
  private static @Nullable String getPrefixListRuleInvalidReason(
      PrefixListRule rule, boolean nameValid) {
    if (!nameValid) {
      return "name is invalid";
    } else if (rule.getPrefix() == null && !rule.getAny()) {
      return "prefix must be set";
    }
    Integer ge = rule.getGe();
    Integer le = rule.getLe();
    if (rule.getAny()) {
      // FortiOS rejects ge and le with prefix any
      return ge == null && le == null ? null : INVALID_PREFIX_RANGE;
    }
    int prefixLength = rule.getPrefix().getPrefixLength();
    if ((ge != null && ge <= prefixLength)
        || (le != null && le <= prefixLength)
        || (ge != null && le != null && ge > le)) {
      return INVALID_PREFIX_RANGE;
    }
    return null;
  }

  @Override
  public void exitCrplecr_edit(Crplecr_editContext ctx) {
    // If edited item is valid, add/update the entry in VS map
    String invalidReason =
        getPrefixListRuleInvalidReason(_currentPrefixListRule, _currentPrefixListRuleNameValid);
    if (invalidReason == null) { // is valid
      String name = _currentPrefixListRule.getNumber();
      _currentPrefixList.getRules().put(name, _currentPrefixListRule);
    } else {
      warn(ctx, String.format("Prefix-list rule edit block ignored: %s", invalidReason));
    }
    _currentPrefixListRule = null;
  }

  @Override
  public void exitCrplecre_set_action(Crplecre_set_actionContext ctx) {
    _currentPrefixListRule.setAction(toAction(ctx.prefix_list_action()));
  }

  @Override
  public void exitCrplecre_set_ge(Crplecre_set_geContext ctx) {
    toInteger(ctx, ctx.prefix_list_length(), "prefix-list ge")
        .ifPresent(_currentPrefixListRule::setGe);
  }

  @Override
  public void exitCrplecre_set_le(Crplecre_set_leContext ctx) {
    toInteger(ctx, ctx.prefix_list_length(), "prefix-list le")
        .ifPresent(_currentPrefixListRule::setLe);
  }

  @Override
  public void exitCrplecre_set_prefix(Crplecre_set_prefixContext ctx) {
    if (ctx.ANY() != null) {
      _currentPrefixListRule.setAny();
    } else {
      _currentPrefixListRule.setPrefix(toPrefix(ctx.ip_address_with_mask_or_prefix()));
    }
  }

  @Override
  public void exitCrplecre_unset_ge(Crplecre_unset_geContext ctx) {
    _currentPrefixListRule.setGe(null);
  }

  @Override
  public void exitCrplecre_unset_le(Crplecre_unset_leContext ctx) {
    _currentPrefixListRule.setLe(null);
  }

  private IntrazoneAction toIntrazoneAction(Allow_or_denyContext ctx) {
    if (ctx.ALLOW() != null) {
      return IntrazoneAction.ALLOW;
    }
    assert ctx.DENY() != null;
    return IntrazoneAction.DENY;
  }

  /**
   * Generate a list of service group member UUIDs for the supplied Service_names context. Returns
   * {@link Optional#empty()} if invalid. If {@code pruneAll} is true, then the special {@code ALL}
   * service is removed when specified with other services.
   *
   * <p>If any service group member contains the current service group as a descendant, then the
   * context is considered invalid as a cycle would be introduced.
   */
  private Optional<Set<BatfishUUID>> toServiceGroupMemberUUIDs(
      Service_namesContext ctx, FortiosStructureUsage usage, boolean pruneAll) {
    int line = ctx.start.getLine();
    Map<String, Service> servicesMap = _c.getServices();
    Map<String, ServiceGroup> serviceGroupsMap = _c.getServiceGroups();

    ImmutableSet.Builder<BatfishUUID> uuidsBuilder = ImmutableSet.builder();
    Set<String> members =
        ctx.service_name().stream()
            .map(n -> toString(n.str()))
            .collect(ImmutableSet.toImmutableSet());
    for (String configuredName : members) {
      if (pruneAll && configuredName.equals(Policy.ALL_SERVICE) && members.size() > 1) {
        warn(ctx, "Cannot combine 'ALL' with other services");
        return Optional.empty();
      }
      String name = currentVdomObjectName(configuredName);
      if (servicesMap.containsKey(name)) {
        uuidsBuilder.add(servicesMap.get(name).getBatfishUUID());
        _c.referenceStructure(FortiosStructureType.SERVICE_CUSTOM, name, usage, line);
      } else if (serviceGroupsMap.containsKey(name)) {
        ServiceGroup serviceGroup = serviceGroupsMap.get(name);
        uuidsBuilder.add(serviceGroup.getBatfishUUID());
        _c.referenceStructure(FortiosStructureType.SERVICE_GROUP, name, usage, line);
      } else {
        _c.undefined(FortiosStructureType.SERVICE_CUSTOM_OR_SERVICE_GROUP, name, usage, line);
        warn(
            ctx,
            String.format(
                "Service or service group %s is undefined and cannot be referenced",
                configuredName));
        return Optional.empty();
      }
    }
    return Optional.of(uuidsBuilder.build());
  }

  /**
   * Returns a parent Addrgrp which directly or indirectly contains the specified AddrgrpMember
   * UUID, or {@code null} if none contain it. Searches only the specified parent UUIDs and their
   * descendants and uses the provided collection of groups to expand indirect descendants/map UUIDs
   * to objects.
   */
  private static @Nullable Addrgrp getParentAddrgrp(
      BatfishUUID childUuid,
      Collection<BatfishUUID> candidateParents,
      Collection<Addrgrp> allAddrgrps) {
    Map<BatfishUUID, Addrgrp> allAddrgrpsByUUID =
        allAddrgrps.stream()
            .collect(ImmutableMap.toImmutableMap(Addrgrp::getBatfishUUID, Function.identity()));

    for (BatfishUUID parentUUID : candidateParents) {
      if (!allAddrgrpsByUUID.containsKey(parentUUID)) {
        // If the candidate parent doesn't exist (e.g. is an Address, not a group) skip it
        continue;
      }
      Addrgrp parent = allAddrgrpsByUUID.get(parentUUID);
      if (addrgrpContains(parent, childUuid, allAddrgrpsByUUID)) {
        return parent;
      }
    }
    return null;
  }

  /**
   * Helper function that returns a boolean indicating if the specified parent Addrgrp directly or
   * indirectly contains the a member with the specified UUID. Uses the provided map of groups to
   * expand indirect descendants.
   */
  static boolean addrgrpContains(
      Addrgrp parent, BatfishUUID uuid, Map<BatfishUUID, Addrgrp> allAddrgrps) {
    Set<BatfishUUID> members = parent.getMemberUUIDs();
    if (parent.getBatfishUUID().equals(uuid) || members.contains(uuid)) {
      return true;
    }
    return members.stream()
        .anyMatch(m ->
            allAddrgrps.containsKey(m) && addrgrpContains(allAddrgrps.get(m), uuid, allAddrgrps));
  }

  /**
   * Returns a parent ServiceGroup which directly or indirectly contains the specified
   * ServiceGroupMember UUID, or {@code null} if none contain it. Searches only the specified parent
   * UUIDs and their descendants and uses the provided collection of service groups to expand
   * indirect descendants/map UUIDs to objects.
   */
  private static @Nullable ServiceGroup getParentServiceGroup(
      BatfishUUID childUuid,
      Collection<BatfishUUID> candidateParents,
      Collection<ServiceGroup> allServiceGroups) {
    Map<BatfishUUID, ServiceGroup> allServiceGroupsByUUID =
        allServiceGroups.stream()
            .collect(
                ImmutableMap.toImmutableMap(ServiceGroup::getBatfishUUID, Function.identity()));

    for (BatfishUUID parentUUID : candidateParents) {
      if (!allServiceGroupsByUUID.containsKey(parentUUID)) {
        // If the candidate parent doesn't exist (e.g. is a Service, not a group) skip it
        continue;
      }
      ServiceGroup parent = allServiceGroupsByUUID.get(parentUUID);
      if (serviceGroupContains(parent, childUuid, allServiceGroupsByUUID)) {
        return parent;
      }
    }
    return null;
  }

  /**
   * Helper function that returns a boolean indicating if the specified parent ServiceGroup directly
   * or indirectly contains the a member with the specified UUID. Uses the provided map of service
   * groups to expand indirect descendants.
   */
  static boolean serviceGroupContains(
      ServiceGroup parent, BatfishUUID uuid, Map<BatfishUUID, ServiceGroup> allServiceGroups) {
    Set<BatfishUUID> members = parent.getMemberUUIDs();
    if (parent.getBatfishUUID().equals(uuid) || members.contains(uuid)) {
      return true;
    }
    return members.stream()
        .anyMatch(m ->
            allServiceGroups.containsKey(m)
                && serviceGroupContains(allServiceGroups.get(m), uuid, allServiceGroups));
  }

  /**
   * Generate a list of address UUIDs for the supplied Address_names context. Returns {@link
   * Optional#empty()} if invalid.
   */
  private Optional<Set<BatfishUUID>> toAddressUUIDs(
      Address_namesContext ctx, FortiosStructureUsage usage) {
    int line = ctx.start.getLine();
    Map<String, Address> addressesMap = _c.getAddresses();
    ImmutableSet.Builder<BatfishUUID> addressUuidsBuilder = ImmutableSet.builder();
    Set<String> addresses =
        ctx.address_name().stream()
            .map(n -> toString(n.str()))
            .collect(ImmutableSet.toImmutableSet());
    for (String configuredName : addresses) {
      String name = currentVdomObjectName(configuredName);
      if (addressesMap.containsKey(name)) {
        addressUuidsBuilder.add(addressesMap.get(name).getBatfishUUID());
        _c.referenceStructure(FortiosStructureType.ADDRESS, name, usage, line);
      } else {
        _c.undefined(FortiosStructureType.ADDRESS, name, usage, line);
        warn(
            ctx, String.format("Address %s is undefined and cannot be referenced", configuredName));
        return Optional.empty();
      }
    }
    return Optional.of(addressUuidsBuilder.build());
  }

  /**
   * Generate a list of addrgrp member UUIDs for the supplied Address_names context. Returns {@link
   * Optional#empty()} if invalid.
   */
  private Optional<Set<BatfishUUID>> toAddrgrpMemberUUIDs(
      Address_namesContext ctx, FortiosStructureUsage usage, boolean pruneAll) {
    int line = ctx.start.getLine();
    Map<String, Address> addressesMap = _c.getAddresses();
    Map<String, Addrgrp> addrgrpsMap = _c.getAddrgrps();
    ImmutableSet.Builder<BatfishUUID> addressUuidsBuilder = ImmutableSet.builder();
    Set<String> addresses =
        ctx.address_name().stream()
            .map(n -> toString(n.str()))
            .collect(ImmutableSet.toImmutableSet());
    for (String configuredName : addresses) {
      if (pruneAll && configuredName.equals(Policy.ALL_ADDRESSES) && addresses.size() > 1) {
        warn(ctx, "When 'all' is set together with other address(es), it is removed");
        continue;
      }
      String name = currentVdomObjectName(configuredName);
      if (addressesMap.containsKey(name)) {
        addressUuidsBuilder.add(addressesMap.get(name).getBatfishUUID());
        _c.referenceStructure(FortiosStructureType.ADDRESS, name, usage, line);
      } else if (addrgrpsMap.containsKey(name)) {
        addressUuidsBuilder.add(addrgrpsMap.get(name).getBatfishUUID());
        _c.referenceStructure(FortiosStructureType.ADDRGRP, name, usage, line);
      } else if (usage == FortiosStructureUsage.POLICY_DSTADDR && _c.getVips().containsKey(name)) {
        addressUuidsBuilder.add(_c.getVips().get(name).getBatfishUUID());
        _c.referenceStructure(FortiosStructureType.VIP, name, usage, line);
      } else {
        _c.undefined(FortiosStructureType.ADDRESS_OR_ADDRGRP, name, usage, line);
        warn(
            ctx,
            String.format(
                "Address or addrgrp %s is undefined and cannot be referenced", configuredName));
        return Optional.empty();
      }
    }
    return Optional.of(addressUuidsBuilder.build());
  }

  /** Returns the name of all new interfaces in the configuration context */
  private Set<String> getNewInterfacesName(Interface_namesContext ctx) {
    return ctx.interface_name().stream()
        .map(n -> toString(n.str()))
        .collect(ImmutableSet.toImmutableSet());
  }

  /**
   * Convert names in the specified context into an optional set of interface names. Returns an
   * empty optional if the line would not be accepted.
   *
   * <p>Note: we are simplifying allowed interface specification here - any valid interface not
   * already zoned is permitted. This means we are ignoring some (buggy) interface-restriction
   * applied by real devices here; specifically: some versions of fortiOS cli will prevent you from
   * using an interface you just removed.
   */
  private Optional<Set<String>> toZoneInterfaces(Interface_namesContext ctx) {
    int line = ctx.start.getLine();
    Map<String, Interface> ifacesMap = _c.getInterfaces();
    String currentZoneName = _currentZone.getName();

    ImmutableSet<String> usedIfaceNames =
        _c.getZones().values().stream()
            .filter(z -> !z.getName().equals(currentZoneName))
            .map(Zone::getInterface)
            .flatMap(Collection::stream)
            .collect(ImmutableSet.toImmutableSet());

    ImmutableSet.Builder<String> ifaceNameBuilder = ImmutableSet.builder();
    Set<String> newIfaces = getNewInterfacesName(ctx);

    for (String name : newIfaces) {
      if (usedIfaceNames.contains(name)) {
        warn(
            ctx,
            String.format(
                "Interface %s is already in another zone and cannot be added to zone %s",
                name, currentZoneName));
        return Optional.empty();
      } else if (ifacesMap.containsKey(name)) {
        ifaceNameBuilder.add(name);
        _c.referenceStructure(
            FortiosStructureType.INTERFACE, name, FortiosStructureUsage.ZONE_INTERFACE, line);
      } else {
        _c.undefined(
            FortiosStructureType.INTERFACE, name, FortiosStructureUsage.ZONE_INTERFACE, line);
        warn(
            ctx,
            String.format(
                "Interface %s is undefined and cannot be added to zone %s", name, currentZoneName));
        return Optional.empty();
      }
    }

    return Optional.of(ifaceNameBuilder.build());
  }

  /**
   * Convert names in the specified context into an optional set of interface names. Returns an
   * empty optional if the line would not be accepted. Usable interface for aggregate and redundant
   * interfaces as to follow criteria: We test for the first 4 points: 1. Interface must exist and
   * is PHYSICAL. 2. Interface must not be in an other aggregate or redundant interface. 3.
   * Interface must be in the same VDOM as the aggregate/redundant interface. 4. Interface must not
   * have an IP address
   * https://docs.fortinet.com/document/fortigate/7.6.2/administration-guide/567758/aggregation-and-redundancy
   */
  private Optional<Set<String>> toInterfaceMembers(Interface_namesContext ctx) {
    int line = ctx.start.getLine();
    Map<String, Interface> ifacesMap = _c.getInterfaces();
    String currentInterfaceName = _currentInterface.getName();

    // Search for interfaces used in other aggregate/redundant interface
    ImmutableSet<String> usedIfaceNames =
        _c.getInterfaces().values().stream()
            .filter(i -> !i.getName().equals(currentInterfaceName))
            .map(Interface::getMembers)
            .flatMap(Collection::stream)
            .collect(ImmutableSet.toImmutableSet());

    ImmutableSet.Builder<String> ifaceNameBuilder = ImmutableSet.builder();
    Set<String> newIfaces = getNewInterfacesName(ctx);

    for (String name : newIfaces) {
      if (usedIfaceNames.contains(name)) {
        warn(ctx, "Interface is already in another aggregate/redundant interface");
        return Optional.empty();
      } else if (ifacesMap.containsKey(name)) {
        // set current interface as parent of the new member
        Interface iface = ifacesMap.get(name);

        if (iface.getType() != Interface.Type.PHYSICAL) {
          warn(ctx, "Only physical interfaces are allowed");
          return Optional.empty();
        }

        if (!Objects.equals(iface.getVdom(), _currentInterface.getVdom())) {
          warn(
              ctx,
              String.format(
                  "Interface is in a different vdom (%s) than the current interface (%s)",
                  iface.getVdom(), _currentInterface.getVdom()));
          return Optional.empty();
        }

        if (iface.getIp() != null) {
          warn(ctx, String.format("Interface has an IP address (%s)", iface.getIp()));
          return Optional.empty();
        }

        ifaceNameBuilder.add(name);
        _c.referenceStructure(
            FortiosStructureType.INTERFACE, name, FortiosStructureUsage.INTERFACE_INTERFACE, line);
      } else {
        _c.undefined(
            FortiosStructureType.INTERFACE, name, FortiosStructureUsage.INTERFACE_INTERFACE, line);
        warn(ctx, "Interface is undefined");
        return Optional.empty();
      }
    }

    return Optional.of(ifaceNameBuilder.build());
  }

  /**
   * Convert specified interface or zone names context into interface and zone identifiers. If
   * {@code pruneAny} is true, then the special 'any' interface will be removed if specified with
   * other interfaces.
   */
  private Optional<InterfacesAndZones> toInterfacesAndZones(
      Interface_or_zone_namesContext ctx, FortiosStructureUsage usage, boolean pruneAny) {
    int line = ctx.start.getLine();
    Map<String, Interface> ifacesMap = _c.getInterfaces();
    Map<String, Zone> zonesMap = _c.getZones();
    ImmutableSet.Builder<String> ifaceNameBuilder = ImmutableSet.builder();
    ImmutableSet.Builder<BatfishUUID> zonesUuidBuilder = ImmutableSet.builder();

    Set<String> ifaces =
        ctx.interface_or_zone_name().stream()
            .map(n -> toString(n.str()))
            .collect(ImmutableSet.toImmutableSet());
    for (String name : ifaces) {
      if (name.equals(Policy.ANY_INTERFACE)) {
        if (pruneAny && ifaces.size() > 1) {
          warn(ctx, "When 'any' is set together with other interfaces, it is removed");
          continue;
        }
        ifaceNameBuilder.add(Policy.ANY_INTERFACE);
      } else if (ifacesMap.containsKey(name)) {
        ifaceNameBuilder.add(name);
        _c.referenceStructure(FortiosStructureType.INTERFACE, name, usage, line);
      } else if (zonesMap.containsKey(name)) {
        zonesUuidBuilder.add(zonesMap.get(name).getBatfishUUID());
        _c.referenceStructure(FortiosStructureType.ZONE, name, usage, line);
      } else {
        _c.undefined(FortiosStructureType.INTERFACE_OR_ZONE, name, usage, line);
        warn(
            ctx,
            String.format(
                "Interface/zone %s is undefined and cannot be added to policy %s",
                name, _currentPolicy.getNumber()));
        return Optional.empty();
      }
    }
    return Optional.of(new InterfacesAndZones(ifaceNameBuilder.build(), zonesUuidBuilder.build()));
  }

  /**
   * Convert specified interface name context into the corresponding interface name, or return empty
   * optional if there is no such interface.
   */
  private Optional<String> toInterface(
      ParserRuleContext ctx, Interface_nameContext ifaceNameCtx, FortiosStructureUsage usage) {
    String ifaceName = toString(ifaceNameCtx.str());
    if (!_c.getInterfaces().containsKey(ifaceName)) {
      warn(ctx, String.format("Interface %s is undefined", ifaceName));
      _c.undefined(FortiosStructureType.INTERFACE, ifaceName, usage, ctx.start.getLine());
      return Optional.empty();
    }
    _c.referenceStructure(FortiosStructureType.INTERFACE, ifaceName, usage, ctx.start.getLine());
    return Optional.of(ifaceName);
  }

  /**
   * Convert specified service_port_ranges context into an IntegerSpace representing the destination
   * ports specified by the context.
   */
  private @Nonnull IntegerSpace toDstIntegerSpace(Service_port_rangesContext ctx) {
    IntegerSpace.Builder spaces = IntegerSpace.builder();
    for (Service_port_rangeContext range : ctx.service_port_range()) {
      assert range.dst_ports != null;
      spaces.including(toIntegerSpace(range.dst_ports));
    }
    return spaces.build();
  }

  /**
   * Convert specified service_port_ranges context into an optional IntegerSpace representing the
   * source ports specified by the context. An IntegerSpace is only returned if a source port space
   * is specified.
   */
  private Optional<IntegerSpace> toSrcIntegerSpace(Service_port_rangesContext ctx) {
    IntegerSpace.Builder spaces = IntegerSpace.builder();
    boolean isSet = false;
    for (Service_port_rangeContext range : ctx.service_port_range()) {
      if (range.src_ports != null) {
        isSet = true;
        spaces.including(toIntegerSpace(range.src_ports));
      }
    }
    return isSet ? Optional.of(spaces.build()) : Optional.empty();
  }

  private IntegerSpace toIntegerSpace(Port_rangeContext ctx) {
    int low = toInteger(ctx.port_low);
    if (ctx.port_high != null) {
      int high = toInteger(ctx.port_high);
      return IntegerSpace.of(Range.closed(low, high));
    }
    return IntegerSpace.of(low);
  }

  private @Nonnull RouteMapRule.Action toAction(Route_map_actionContext ctx) {
    if (ctx.permit_or_deny().PERMIT() != null) {
      return RouteMapRule.Action.PERMIT;
    }
    assert ctx.permit_or_deny().DENY() != null;
    return RouteMapRule.Action.DENY;
  }

  private @Nonnull PrefixListRule.Action toAction(Prefix_list_actionContext ctx) {
    if (ctx.permit_or_deny().PERMIT() != null) {
      return PrefixListRule.Action.PERMIT;
    }
    assert ctx.permit_or_deny().DENY() != null;
    return PrefixListRule.Action.DENY;
  }

  private @Nonnull AccessListRule.Action toAction(Permit_or_denyContext ctx) {
    if (ctx.PERMIT() != null) {
      return AccessListRule.Action.PERMIT;
    }
    assert ctx.DENY() != null;
    return AccessListRule.Action.DENY;
  }

  private @Nonnull Policy.Action toAction(Policy_actionContext ctx) {
    if (ctx.ACCEPT() != null) {
      return Action.ACCEPT;
    } else if (ctx.DENY() != null) {
      return Action.DENY;
    } else {
      assert ctx.IPSEC() != null;
      return Action.IPSEC;
    }
  }

  private Service.Protocol toProtocol(Service_protocolContext ctx) {
    if (ctx.ICMP() != null) {
      return Protocol.ICMP;
    } else if (ctx.ICMP6() != null) {
      return Protocol.ICMP6;
    } else if (ctx.IP_UPPER() != null) {
      return Protocol.IP;
    } else {
      assert ctx.TCP_UDP_SCTP() != null;
      return Protocol.TCP_UDP_SCTP;
    }
  }

  private boolean toBoolean(Enable_or_disableContext ctx) {
    if (ctx.ENABLE() != null) {
      return true;
    }
    assert ctx.DISABLE() != null;
    return false;
  }

  private @Nonnull Policy.Status toStatus(Policy_statusContext ctx) {
    return toBoolean(ctx.enable_or_disable()) ? Status.ENABLE : Status.DISABLE;
  }

  private Interface.Status toStatus(Up_or_downContext ctx) {
    if (ctx.UP() != null) {
      return Interface.Status.UP;
    }
    assert ctx.DOWN() != null;
    return Interface.Status.DOWN;
  }

  private Address.Type toAddressType(Address_typeContext ctx) {
    if (ctx.INTERFACE_SUBNET() != null) {
      return Address.Type.INTERFACE_SUBNET;
    } else if (ctx.IPMASK() != null) {
      return Address.Type.IPMASK;
    } else if (ctx.IPRANGE() != null) {
      return Address.Type.IPRANGE;
    } else if (ctx.WILDCARD() != null) {
      return Address.Type.WILDCARD;
    } else if (ctx.DYNAMIC() != null) {
      return Address.Type.DYNAMIC;
    } else if (ctx.FQDN() != null) {
      return Address.Type.FQDN;
    } else if (ctx.GEOGRAPHY() != null) {
      return Address.Type.GEOGRAPHY;
    } else {
      assert ctx.MAC() != null;
      return Address.Type.MAC;
    }
  }

  private Addrgrp.Type toAddrgrpType(ParserRuleContext ctx, Addrgrp_typeContext addrgrpCtx) {
    if (addrgrpCtx.DEFAULT() != null) {
      return Addrgrp.Type.DEFAULT;
    } else {
      assert addrgrpCtx.FOLDER() != null;
      warn(ctx, "Addrgrp type folder is not yet supported");
      return Addrgrp.Type.FOLDER;
    }
  }

  private Interface.Type toInterfaceType(Interface_typeContext ctx) {
    if (ctx.AGGREGATE() != null) {
      return Type.AGGREGATE;
    } else if (ctx.EMAC_VLAN() != null) {
      return Type.EMAC_VLAN;
    } else if (ctx.LOOPBACK() != null) {
      return Type.LOOPBACK;
    } else if (ctx.PHYSICAL() != null) {
      return Type.PHYSICAL;
    } else if (ctx.REDUNDANT() != null) {
      return Type.REDUNDANT;
    } else if (ctx.TUNNEL() != null) {
      return Type.TUNNEL;
    } else if (ctx.VLAN() != null) {
      return Type.VLAN;
    } else {
      assert ctx.WL_MESH() != null;
      return Type.WL_MESH;
    }
  }

  private @Nonnull ConcreteInterfaceAddress toConcreteInterfaceAddress(
      Ip_address_with_mask_or_prefixContext ctx) {
    if (ctx.ip_prefix() != null) {
      return ConcreteInterfaceAddress.parse(ctx.ip_prefix().getText());
    } else {
      assert ctx.ip_address() != null && ctx.subnet_mask() != null;
      return ConcreteInterfaceAddress.create(toIp(ctx.ip_address()), toIp(ctx.subnet_mask()));
    }
  }

  /** Whether this is {@code ::/0}, the default value, which means there is no address. */
  private static boolean isDefaultIp6Address(Ipv6_prefixContext ctx) {
    String[] parts = ctx.getText().split("/");
    return Ip6.parse(parts[0]).equals(Ip6.ZERO) && Integer.parseInt(parts[1]) == 0;
  }

  private @Nonnull Optional<ConcreteInterfaceAddress6> toInterfaceAddress6(
      ParserRuleContext messageCtx, Ipv6_prefixContext ctx) {
    String[] parts = ctx.getText().split("/");
    int length = Integer.parseInt(parts[1]);
    if (length == 0) {
      warn(messageCtx, "Ignoring IPv6 address with prefix length 0");
      return Optional.empty();
    }
    return Optional.of(ConcreteInterfaceAddress6.create(Ip6.parse(parts[0]), length));
  }

  private @Nonnull Prefix toPrefix(Ip_address_with_mask_or_prefixContext ctx) {
    if (ctx.ip_prefix() != null) {
      return toPrefix(ctx.ip_prefix());
    } else {
      assert ctx.ip_address() != null && ctx.subnet_mask() != null;
      return Prefix.create(toIp(ctx.ip_address()), toIp(ctx.subnet_mask()));
    }
  }

  private @Nonnull Prefix toPrefix(Ip_address_with_mask_or_prefix_or_anyContext ctx) {
    if (ctx.ANY() != null) {
      return Prefix.ZERO;
    }
    assert ctx.ip_address_with_mask_or_prefix() != null;
    return toPrefix(ctx.ip_address_with_mask_or_prefix());
  }

  private @Nonnull Prefix toPrefix(Ip_prefixContext ctx) {
    return Prefix.parse(ctx.getText());
  }

  private @Nonnull Optional<String> toString(
      ParserRuleContext messageCtx, Access_list_nameContext ctx) {
    return toString(messageCtx, ctx.str(), "access-list name", ACCESS_LIST_NAME_PATTERN);
  }

  private @Nonnull Optional<String> toString(
      ParserRuleContext messageCtx, Prefix_list_nameContext ctx) {
    return toString(messageCtx, ctx.str(), "prefix-list name", PREFIX_LIST_NAME_PATTERN);
  }

  private @Nonnull Optional<String> toString(
      ParserRuleContext messageCtx, Address_nameContext ctx) {
    return toString(messageCtx, ctx.str(), "address name", ADDRESS_NAME_PATTERN);
  }

  private @Nonnull Optional<String> toString(ParserRuleContext messageCtx, Zone_nameContext ctx) {
    return toString(messageCtx, ctx.str(), "zone name", ZONE_NAME_PATTERN);
  }

  private @Nonnull Optional<String> toString(ParserRuleContext messageCtx, Policy_nameContext ctx) {
    return toString(messageCtx, ctx.str(), "policy name", POLICY_NAME_PATTERN);
  }

  private @Nonnull Optional<String> toString(
      ParserRuleContext messageCtx, Route_map_nameContext ctx) {
    return toString(messageCtx, ctx.str(), "route-map name", ROUTE_MAP_NAME_PATTERN);
  }

  private @Nonnull Optional<String> toString(
      ParserRuleContext messageCtx, Service_nameContext ctx) {
    return toString(messageCtx, ctx.str(), "service name", SERVICE_NAME_PATTERN);
  }

  private @Nonnull Optional<String> toString(
      ParserRuleContext messageCtx, Interface_nameContext ctx) {
    return toString(messageCtx, ctx.str(), "interface name", INTERFACE_NAME_PATTERN);
  }

  private @Nonnull Optional<String> toString(
      ParserRuleContext messageCtx, Internet_service_nameContext ctx) {
    return toString(
        messageCtx, ctx.str(), "internet-service-name name", INTERNET_SERVICE_NAME_NAME_PATTERN);
  }

  private @Nonnull Optional<String> toString(
      ParserRuleContext messageCtx, Interface_or_zone_nameContext ctx) {
    return toString(messageCtx, ctx.str(), "zone or interface name", ZONE_NAME_PATTERN);
  }

  private @Nonnull Optional<String> toString(
      ParserRuleContext messageCtx, Interface_aliasContext ctx) {
    return toString(messageCtx, ctx.str(), "interface alias", INTERFACE_ALIAS_PATTERN);
  }

  private @Nonnull String toString(Replacemsg_major_typeContext ctx) {
    return ctx.getText();
  }

  private @Nonnull Optional<String> toString(
      ParserRuleContext messageCtx, Replacemsg_minor_typeContext ctx) {
    return toString(messageCtx, ctx.word(), "replacemsg minor type");
  }

  private @Nonnull Optional<String> toString(
      ParserRuleContext messageCtx, Device_hostnameContext ctx) {
    return toString(messageCtx, ctx.str(), "device hostname", DEVICE_HOSTNAME_PATTERN);
  }

  private @Nonnull Optional<String> toString(
      ParserRuleContext messageCtx, StrContext ctx, String type, Pattern pattern) {
    return toString(messageCtx, ctx, type, s -> pattern.matcher(s).matches());
  }

  private @Nonnull Optional<String> toString(
      ParserRuleContext messageCtx, StrContext ctx, String type, Predicate<String> predicate) {
    String text = toString(ctx);
    if (!predicate.test(text)) {
      warn(messageCtx, String.format("Illegal value for %s", type));
      return Optional.empty();
    }
    return Optional.of(text);
  }

  private @Nonnull Optional<String> toString(
      ParserRuleContext messageCtx, WordContext ctx, String type) {
    return toString(messageCtx, ctx.str(), type, WORD_PATTERN);
  }

  private static @Nonnull String toString(StrContext ctx) {
    /*
     * Extract the text from a str.
     *
     * A str is composed of a sequence of single-quoted strings, double-quoted strings,
     * and unquoted non-whitespace characters.
     * - single-quoted strings do not interpret any characters specially
     * - double-quoted strings recognize the following three escape sequences:
     *   \" -> "
     *   \' -> ' <---Note that single-quotes are canonically escaped in double-quotes, but need not be.
     *   \\ -> \
     *   A backslash followed by any other character is treated as a literal backslash.
     *   So e.g.
     *   \n -> \n <---The letter 'n', not newline.
     * - outside of quotes, a backslash followed by any character other than a newline is stripped.
     *   E.g.
     *   \n -> n
     *   \" -> "
     *   \(space) -> (space)
     *   A backslash followed immediately by a newline character indicates a line continuation.
     *   That is, the backslash and the newline are both stripped.
     */
    return ctx.str_content().children.stream()
        .map(child -> {
          if (child instanceof Double_quoted_stringContext double_quoted_stringContext) {
            return toString(double_quoted_stringContext);
          } else if (child instanceof Single_quoted_stringContext single_quoted_stringContext) {
            return toString(single_quoted_stringContext);
          } else {
            assert child instanceof TerminalNode;
            int type = ((TerminalNode) child).getSymbol().getType();
            assert type == UNQUOTED_WORD_CHARS;
            return ESCAPED_UNQUOTED_CHAR_PATTERN.matcher(child.getText()).replaceAll("$1");
          }
        })
        .collect(Collectors.joining(""));
  }

  private static @Nonnull String toString(Double_quoted_stringContext ctx) {
    if (ctx.text == null) {
      return "";
    }
    String quotedText = ctx.text.getText();
    return ESCAPED_DOUBLE_QUOTED_CHAR_PATTERN.matcher(quotedText).replaceAll("$1");
  }

  private static @Nonnull String toString(Single_quoted_stringContext ctx) {
    return ctx.text != null ? ctx.text.getText() : "";
  }

  private @Nonnull Optional<Long> toLong(ParserRuleContext messageCtx, Bgp_asContext ctx) {
    return toLongInSpace(messageCtx, ctx.str(), BGP_AS_SPACE, "BGP AS");
  }

  private @Nonnull Optional<Long> toLong(ParserRuleContext messageCtx, Bgp_network_idContext ctx) {
    return toLongInSpace(messageCtx, ctx.str(), BGP_NETWORK_ID_SPACE, "BGP network ID");
  }

  private @Nonnull Optional<Long> toLong(ParserRuleContext messageCtx, Bgp_remote_asContext ctx) {
    return toLongInSpace(messageCtx, ctx.str(), BGP_REMOTE_AS_SPACE, "BGP remote AS");
  }

  private @Nonnull Optional<Long> toLong(ParserRuleContext messageCtx, Acl_rule_numberContext ctx) {
    return toLongInSpace(
        messageCtx, ctx.str(), ACCESS_LIST_RULE_NUMBER_SPACE, "access-list rule number");
  }

  private @Nonnull Optional<Long> toLong(
      ParserRuleContext messageCtx, Prefix_list_rule_numberContext ctx) {
    return toLongInSpace(
        messageCtx, ctx.str(), PREFIX_LIST_RULE_NUMBER_SPACE, "prefix-list rule number");
  }

  private @Nonnull Optional<Long> toLong(
      ParserRuleContext messageCtx, Internet_service_idContext ctx) {
    return toLongInSpace(
        messageCtx, ctx.str(), INTERNET_SERVICE_ID_NUMBER_SPACE, "internet-service-id");
  }

  private @Nonnull Optional<Long> toLong(ParserRuleContext messageCtx, Policy_numberContext ctx) {
    return toLongInSpace(messageCtx, ctx.str(), POLICY_NUMBER_SPACE, "policy number");
  }

  private Optional<Long> toLong(
      ParserRuleContext ctx, FortiosParser.Route_map_rule_numberContext num) {
    return toLongInSpace(ctx, num.str(), ROUTE_MAP_RULE_NUM_SPACE, "route-map rule number");
  }

  private Optional<Long> toLong(ParserRuleContext ctx, FortiosParser.Sip_numberContext num) {
    return toLongInSpace(ctx, num.str(), SECONDARY_IP_NUM_SPACE, "secondaryip number");
  }

  private Optional<Long> toLong(ParserRuleContext ctx, FortiosParser.Route_numContext routeNum) {
    return toLongInSpace(
        ctx, routeNum.str(), STATIC_ROUTE_NUM_SPACE, "static route sequence number");
  }

  private @Nonnull Optional<Long> toLongInSpace(
      ParserRuleContext messageCtx, StrContext ctx, LongSpace space, String name) {
    return toLongInSpace(messageCtx, toString(ctx), space, name);
  }

  /**
   * Convert a {@link String} to a {@link Long} if it represents a number that is contained in the
   * provided {@code space}, or else {@link Optional#empty}.
   */
  private @Nonnull Optional<Long> toLongInSpace(
      ParserRuleContext messageCtx, String str, LongSpace space, String name) {
    Long num = Longs.tryParse(str);
    if (num == null || !space.contains(num)) {
      warn(messageCtx, String.format("Expected %s in range %s, but got '%s'", name, space, str));
      return Optional.empty();
    }
    return Optional.of(num);
  }

  private @Nonnull Optional<Integer> toIntegerInSpace(
      ParserRuleContext messageCtx, Uint8Context ctx, IntegerSpace space, String name) {
    return toIntegerInSpace(messageCtx, ctx.getText(), space, name);
  }

  private @Nonnull Optional<Integer> toIntegerInSpace(
      ParserRuleContext messageCtx, Uint16Context ctx, IntegerSpace space, String name) {
    return toIntegerInSpace(messageCtx, ctx.getText(), space, name);
  }

  /**
   * Convert a {@link String} to an {@link Integer} if it represents a number that is contained in
   * the provided {@code space}, or else {@link Optional#empty}.
   */
  private @Nonnull Optional<Integer> toIntegerInSpace(
      ParserRuleContext messageCtx, String str, IntegerSpace space, String name) {
    Integer num = Ints.tryParse(str);
    if (num == null || !space.contains(num)) {
      warn(messageCtx, String.format("Expected %s in range %s, but got '%d'", name, space, num));
      return Optional.empty();
    }
    return Optional.of(num);
  }

  /** Generate a warning for trying to rename a non-existent structure. */
  private void warnRenameNonExistent(
      ParserRuleContext ctx, String name, FortiosStructureType type) {
    warn(ctx, String.format("Cannot rename non-existent %s %s", type.getDescription(), name));
  }

  /** Generate a warning for trying to rename a structure with a name already in use. */
  private void warnRenameConflict(
      ParserRuleContext ctx, String currentName, String newName, FortiosStructureType type) {
    warn(
        ctx,
        String.format(
            "Renaming %s %s conflicts with an existing object %s, ignoring this rename operation",
            type.getDescription(), currentName, newName));
  }

  @Override
  public void visitErrorNode(ErrorNode errorNode) {
    Token token = errorNode.getSymbol();
    int line = token.getLine();
    String lineText = errorNode.getText().replace("\n", "").replace("\r", "").trim();
    _c.setUnrecognized(true);

    if (token instanceof UnrecognizedLineToken unrecToken) {
      _w.getParseWarnings()
          .add(
              new ParseWarning(
                  line, lineText, unrecToken.getParserContext(), "This syntax is unrecognized"));
    } else {
      String msg = String.format("Unrecognized Line: %d: %s", line, lineText);
      _w.redFlag(msg + " SUBSEQUENT LINES MAY NOT BE PROCESSED CORRECTLY");
    }
  }

  private Optional<Integer> toInteger(ParserRuleContext ctx, Ip_protocol_numberContext num) {
    return toIntegerInSpace(ctx, num.uint8(), IP_PROTOCOL_NUMBER_SPACE, "ip protocol-number");
  }

  private Optional<Integer> toInteger(
      ParserRuleContext ctx, Prefix_list_lengthContext length, String name) {
    return toIntegerInSpace(ctx, length.uint8(), PREFIX_LIST_LENGTH_SPACE, name);
  }

  private Optional<Integer> toInteger(ParserRuleContext ctx, MtuContext mtu) {
    return toIntegerInSpace(ctx, mtu.uint16(), MTU_SPACE, "mtu");
  }

  private Optional<Integer> toInteger(ParserRuleContext ctx, Route_distanceContext routeDistance) {
    return toIntegerInSpace(
        ctx, routeDistance.uint8(), ADMIN_DISTANCE_SPACE, "route administrative distance");
  }

  private Optional<Integer> toInteger(ParserRuleContext ctx, VlanidContext vlanid) {
    return toIntegerInSpace(ctx, vlanid.uint16(), VLANID_SPACE, "vlanid");
  }

  private Optional<Integer> toInteger(ParserRuleContext ctx, VrfContext vrf) {
    return toIntegerInSpace(ctx, vrf.uint8(), VRF_SPACE, "vrf");
  }

  private static int toInteger(Subnet_maskContext ctx) {
    return Ip.parse(ctx.getText()).numSubnetBits();
  }

  private static int toInteger(Uint16Context ctx) {
    return Integer.parseInt(ctx.getText());
  }

  private static int toInteger(Uint8Context ctx) {
    return Integer.parseInt(ctx.getText());
  }

  private @Nonnull Optional<Ip> toIp(ParserRuleContext ctx, Bgp_neighbor_idContext neighborIdCtx) {
    String ipStr = toString(neighborIdCtx.str());
    try {
      return Optional.of(Ip.parse(ipStr));
    } catch (IllegalArgumentException e) {
      warn(ctx, String.format("Cannot parse %s as an IP", ipStr));
      return Optional.empty();
    }
  }

  private static @Nonnull Ip toIp(Ip_addressContext ctx) {
    return Ip.parse(ctx.getText());
  }

  private static @Nonnull Ip toIp(Subnet_maskContext ctx) {
    return Ip.parse(ctx.getText());
  }

  /**
   * Creates an {@link IpWildcard} from the given wildcard context.
   *
   * @param invertMask Whether to invert the mask when converting. In {@link IpWildcard}, 0s
   *     indicate bits that matter, so this param should be true if {@code ctx} is from a context
   *     where the 1s in the mask indicate bits that matter.
   */
  private static @Nonnull IpWildcard toIpWildcard(Ip_wildcardContext ctx, boolean invertMask) {
    return toIpWildcard(ctx.ip, ctx.mask, invertMask);
  }

  /**
   * Creates an {@link IpWildcard} from the given IP and mask.
   *
   * @param invertMask Whether to invert the mask when converting. In {@link IpWildcard}, 0s
   *     indicate bits that matter, so this param should be true if {@code mask} is from a context
   *     where the 1s in the mask indicate bits that matter.
   */
  private static @Nonnull IpWildcard toIpWildcard(
      Ip_addressContext ip, Ip_addressContext mask, boolean invertMask) {
    // Invert mask because in FortiOS, bits that are set matter, whereas the opposite is true for
    // the mask in IpWildcard
    Ip maskIp = toIp(mask);
    return IpWildcard.ipWithWildcardMask(toIp(ip), invertMask ? maskIp.inverted() : maskIp);
  }

  /** Returns message indicating why address can't be committed in the CLI, or null if it can */
  @VisibleForTesting
  public static @Nullable String addressValid(Address a, boolean nameValid) {
    if (!nameValid) {
      return "name is invalid";
    }
    switch (a.getTypeEffective()) {
      case IPMASK:
        Ip subnetMask = a.getTypeSpecificFields().getIp2Effective();
        if (!subnetMask.isValidNetmask1sLeading()) {
          return String.format("%s is not a valid subnet mask", subnetMask);
        }
        return null;
      case IPRANGE:
        Ip endIp = a.getTypeSpecificFields().getIp2Effective();
        if (endIp.equals(Ip.ZERO)) {
          // This is the warning the CLI gives if end-ip is not set
          return "end-ip cannot be 0";
        }
        Ip startIp = a.getTypeSpecificFields().getIp1Effective();
        if (endIp.asLong() < startIp.asLong()) {
          return "end-ip must be greater than start-ip";
        }
        return null;
      case WILDCARD: // Any IPs are valid for wildcard
      case INTERFACE_SUBNET: // All cases from here on are unsupported
      case DYNAMIC:
      case FQDN:
      case GEOGRAPHY:
      case MAC:
        return null;
    }
    throw new IllegalStateException("This line should be unreachable");
  }

  /** Returns message indicating why addrgrp can't be committed in the CLI, or null if it can */
  @VisibleForTesting
  public static @Nullable String addrgrpValid(Addrgrp a, boolean nameValid) {
    if (!nameValid) {
      return "name is invalid";
    }
    if (a.getMemberUUIDs().isEmpty()) {
      return "addrgrp requires at least one member";
    }
    if (a.getExcludeEffective() && a.getExcludeMemberUUIDs().isEmpty()) {
      return "addrgrp requires at least one exclude-member when exclude is enabled";
    }
    return null;
  }

  private static @Nullable String bgpNeighborValid(BgpNeighbor bgpNeighbor) {
    if (bgpNeighbor.getIp().equals(Ip.ZERO)) {
      return "neighbor ID is invalid";
    } else if (bgpNeighbor.getRemoteAs() == null) {
      return "remote-as must be set";
    }
    return null;
  }

  /** FortiOS refuses {@code dstaddr-negate} on a policy whose {@code dstaddr} has a virtual IP. */
  private boolean negatesVip(Policy p) {
    return p.getDstAddrNegateEffective()
        && p.getDstAddrUUIDs().stream()
            .anyMatch(uuid -> _c.getRenameableObjects().get(uuid) instanceof Vip);
  }

  /** Returns message indicating why policy can't be committed in the CLI, or null if it can */
  @VisibleForTesting
  public static @Nullable String policyValid(Policy p, boolean valid) {
    // _valid indicates whether any invalid lines have gone into current policy that would cause the
    // CLI to pop out of its edit block
    if (!valid) {
      return "name is invalid"; // currently, only invalid name can cause valid to be false
    } else if (p.getSrcIntf().isEmpty() && p.getSrcIntfZoneUUIDs().isEmpty()) {
      return "srcintf must be set";
    } else if (p.getDstIntf().isEmpty() && p.getDstIntfZoneUUIDs().isEmpty()) {
      return "dstintf must be set";
    } else if (p.getSrcAddrUUIDs().isEmpty()) {
      return "srcaddr must be set";
    } else if (p.getDstAddrUUIDs().isEmpty()) {
      return "dstaddr must be set";
    } else if (p.getServiceUUIDs().isEmpty()) {
      return "service must be set";
    }
    // TODO "schedule" must be set to commit policy, but we don't parse it. Should we?
    return null;
  }

  /** Returns message indicating why service can't be committed in the CLI, or null if it can */
  @VisibleForTesting
  public static @Nullable String serviceValid(Service s, boolean valid) {
    // Indicates whether any invalid lines have gone into current service that would cause the
    // CLI to pop out of its edit block
    if (!valid) {
      return "name is invalid"; // currently, only invalid name can cause valid to be false
    }
    // TODO Check validity of _ipRange; it is not yet used in conversion
    return switch (s.getProtocolEffective()) {
      case TCP_UDP_SCTP -> {
        if (s.getTcpPortRangeDst() == null
            && s.getUdpPortRangeDst() == null
            && s.getSctpPortRangeDst() == null) {
          yield "TCP/UDP/SCTP portrange cannot all be empty";
        }
        yield null;
      }
      // both ICMP type and ICMP code are allowed to be unset
      case ICMP, ICMP6, IP ->
          // protocol-number is allowed to be unset
          null;
    };
  }

  /**
   * Returns message indicating why service group can't be committed in the CLI, or null if it can
   */
  @VisibleForTesting
  public static @Nullable String serviceGroupValid(ServiceGroup s, boolean nameValid) {
    if (!nameValid) {
      return "name is invalid";
    }
    if (s.getMemberUUIDs().isEmpty()) {
      return "service group requires at least one member";
    }

    return null;
  }

  private static @Nullable String staticRouteValid(StaticRoute staticRoute, boolean seqNumValid) {
    if (!seqNumValid) {
      return "sequence number is invalid";
    } else if (staticRoute.getDevice() == null
        && staticRoute.getSdwanZones().isEmpty()
        && !staticRoute.getBlackholeEffective()) {
      return "device must be set";
    }
    return null;
  }

  /**
   * Returns a boolean indicating if the specified address type is valid to use for an exclude
   * member for an addrgrp.
   */
  private static boolean validExcludeMemberType(Address.Type type) {
    return type == Address.Type.IPRANGE || type == Address.Type.IPMASK;
  }

  @Override
  public @Nonnull SilentSyntaxCollection getSilentSyntax() {
    return _silentSyntax;
  }

  /**
   * Class representing a set of interfaces as well as a set of zones. For use with firewall
   * policies srcintf and dstintf references.
   */
  private static final class InterfacesAndZones {
    Set<String> getInterfaces() {
      return _interfaces;
    }

    Set<BatfishUUID> getZones() {
      return _zones;
    }

    InterfacesAndZones(Set<String> interfaces, Set<BatfishUUID> zones) {
      _interfaces = ImmutableSet.copyOf(interfaces);
      _zones = ImmutableSet.copyOf(zones);
    }

    private final Set<String> _interfaces;
    private final Set<BatfishUUID> _zones;
  }

  // FortiOS error messages, reused in warnings
  private static final String ACCESS_LIST_PREFIX_LIST_NAME_CONFLICT =
      "access-list name and prefix-list name can not be same";
  private static final String INVALID_PREFIX_RANGE =
      "Invalid prefix range -- make sure: len < ge-value <= le-value";

  // TODO determine more precise limitations on allowed chars; at least no spaces or quotes
  private static final Pattern ACCESS_LIST_NAME_PATTERN =
      Pattern.compile("^[^ \r\n()'\"#<>]{1,35}$");
  private static final Pattern ADDRESS_NAME_PATTERN = Pattern.compile("^[^\r\n]{1,79}$");
  private static final Pattern DEVICE_HOSTNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_-]+$");
  private static final Pattern ESCAPED_DOUBLE_QUOTED_CHAR_PATTERN =
      Pattern.compile("\\\\(['\"\\\\])");
  private static final Pattern ESCAPED_UNQUOTED_CHAR_PATTERN = Pattern.compile("\\\\([^\\r\\n])");
  private static final Pattern INTERFACE_NAME_PATTERN = Pattern.compile("^[^\r\n]{1,15}$");
  private static final Pattern INTERNET_SERVICE_NAME_NAME_PATTERN =
      Pattern.compile("^[^\n" + "]{1,63}$");
  private static final Pattern INTERFACE_ALIAS_PATTERN = Pattern.compile("^[^\r\n]{0,25}$");
  private static final Pattern POLICY_NAME_PATTERN = Pattern.compile("^[^\r\n]{1,35}$");
  // TODO determine more precise limitations on allowed chars for prefix-list name
  private static final Pattern PREFIX_LIST_NAME_PATTERN =
      Pattern.compile("^[^ \r\n()'\"#<>]{1,35}$");
  // TODO determine more precise limitations on allowed chars for route-map name
  private static final Pattern ROUTE_MAP_NAME_PATTERN = Pattern.compile("^[^ \r\n()'\"#<>]{1,35}$");
  private static final Pattern SERVICE_NAME_PATTERN = Pattern.compile("^[^\r\n]{1,79}$");
  private static final Pattern WORD_PATTERN = Pattern.compile("^[^ \t\r\n]+$");
  private static final Pattern ZONE_NAME_PATTERN = Pattern.compile("^[^\r\n]{1,35}$");

  private static final LongSpace ACCESS_LIST_RULE_NUMBER_SPACE =
      LongSpace.of(Range.closed(0L, 4294967295L));
  private static final LongSpace BGP_AS_SPACE = LongSpace.of(Range.closed(0L, 4294967295L));
  private static final LongSpace BGP_NETWORK_ID_SPACE = LongSpace.of(Range.closed(0L, 4294967295L));
  private static final LongSpace BGP_REMOTE_AS_SPACE = LongSpace.of(Range.closed(1L, 4294967295L));
  private static final IntegerSpace IP_PROTOCOL_NUMBER_SPACE =
      IntegerSpace.of(Range.closed(0, 254));
  private static final IntegerSpace MTU_SPACE = IntegerSpace.of(Range.closed(68, 65535));
  private static final LongSpace INTERNET_SERVICE_ID_NUMBER_SPACE =
      LongSpace.of(Range.closed(0L, 4294967295L));
  private static final IntegerSpace PREFIX_LIST_LENGTH_SPACE =
      IntegerSpace.of(Range.closed(0, Prefix.MAX_PREFIX_LENGTH));
  private static final LongSpace PREFIX_LIST_RULE_NUMBER_SPACE =
      LongSpace.of(Range.closed(0L, 4294967295L));
  private static final LongSpace OSPF_AREA_ID_SPACE = LongSpace.of(Range.closed(0L, 4294967295L));
  private static final LongSpace OSPF_COST_SPACE = LongSpace.of(Range.closed(0L, 65535L));
  private static final LongSpace OSPF_INTERVAL_SPACE = LongSpace.of(Range.closed(1L, 65535L));
  private static final LongSpace OSPF_METRIC_SPACE = LongSpace.of(Range.closed(0L, 16777214L));
  private static final LongSpace OSPF_NETWORK_ID_SPACE =
      LongSpace.of(Range.closed(0L, 4294967295L));
  private static final LongSpace OSPF_REF_BANDWIDTH_SPACE =
      LongSpace.of(Range.closed(1L, 1000000L));
  private static final Map<String, BgpRedistribution.Protocol> BGP_REDISTRIBUTE_PROTOCOLS =
      ImmutableMap.of(
          "connected", BgpRedistribution.Protocol.CONNECTED,
          "isis", BgpRedistribution.Protocol.ISIS,
          "ospf", BgpRedistribution.Protocol.OSPF,
          "rip", BgpRedistribution.Protocol.RIP,
          "static", BgpRedistribution.Protocol.STATIC);

  private static final Map<String, OspfRedistribution.Protocol> OSPF_REDISTRIBUTE_PROTOCOLS =
      ImmutableMap.of(
          "bgp", OspfRedistribution.Protocol.BGP,
          "connected", OspfRedistribution.Protocol.CONNECTED,
          "isis", OspfRedistribution.Protocol.ISIS,
          "rip", OspfRedistribution.Protocol.RIP,
          "static", OspfRedistribution.Protocol.STATIC);
  private static final LongSpace POLICY_NUMBER_SPACE = LongSpace.of(Range.closed(0L, 4294967294L));
  private static final LongSpace ROUTE_MAP_RULE_NUM_SPACE =
      LongSpace.of(Range.closed(0L, 4294967295L));
  private static final IntegerSpace ADMIN_DISTANCE_SPACE = IntegerSpace.of(Range.closed(1, 255));
  private static final LongSpace SECONDARY_IP_NUM_SPACE =
      LongSpace.of(Range.closed(0L, 4294967295L));
  private static final LongSpace SDWAN_MEMBER_NUM_SPACE = LongSpace.of(Range.closed(0L, 512L));
  private static final LongSpace STATIC_ROUTE_NUM_SPACE =
      LongSpace.of(Range.closed(0L, 4294967295L));
  private static final IntegerSpace VLANID_SPACE = IntegerSpace.of(Range.closed(1, 4094));
  private static final IntegerSpace VRF_SPACE = IntegerSpace.of(Range.closed(0, 31));

  private AccessList _currentAccessList;
  private boolean _currentAccessListNameValid;
  private AccessListRule _currentAccessListRule;
  private boolean _currentAccessListRuleNameValid;

  private Address _currentAddress;

  /**
   * Whether the current address has invalid lines that would prevent committing the address in CLI.
   * This field being true does not guarantee the current address is valid; use {@link
   * #addressValid(Address, boolean)}.
   */
  private boolean _currentAddressNameValid;

  private Address6 _currentAddress6;

  private boolean _currentAddress6NameValid;

  private Vip _currentVip;
  private boolean _currentVipNameValid;
  private Addrgrp _currentAddrgrp;
  private boolean _currentAddrgrpNameValid;

  private Addrgrp _currentAddrgrp6;

  private boolean _currentAddrgrp6NameValid;
  private BgpNeighbor _currentBgpNeighbor;
  private PrefixList _currentPrefixList;
  private boolean _currentPrefixListNameValid;
  private PrefixListRule _currentPrefixListRule;
  private boolean _currentPrefixListRuleNameValid;
  private BgpNetwork _currentBgpNetwork;
  private OspfInterface _currentOspfInterface;
  private OspfNetwork _currentOspfNetwork;
  private BgpRedistribution _currentBgpRedistribution;
  private boolean _currentBgpRedistributionValid;
  private OspfRedistribution _currentOspfRedistribution;
  private boolean _currentOspfRedistributionValid;
  private Interface _currentInterface;
  private boolean _currentInterfaceNameValid;
  private InternetServiceName _currentInternetServiceName;
  private boolean _currentInternetServiceNameNameValid;
  private Policy _currentPolicy;

  /**
   * Whether the current policy has invalid lines that would prevent committing the policy in CLI.
   * This field being true does not guarantee the current policy is valid; use {@link
   * #policyValid(Policy, boolean)}.
   */
  private boolean _currentPolicyValid;

  private Replacemsg _currentReplacemsg;

  private RouteMap _currentRouteMap;
  private boolean _currentRouteMapNameValid;

  private RouteMapRule _currentRouteMapRule;
  private boolean _currentRouteMapRuleNameValid;

  private SecondaryIp _currentSecondaryip;
  private boolean _currentSecondaryipNameValid;
  private Service _currentService;

  /**
   * Whether the current service has invalid lines that would prevent committing the service in CLI.
   * This field being true does not guarantee the current service is valid; use {@link
   * #serviceValid(Service, boolean)}.
   */
  private boolean _currentServiceValid;

  private ServiceGroup _currentServiceGroup;
  private boolean _currentServiceGroupNameValid;

  private IpsecPhase1Interface _currentIpsecPhase1Interface;
  private IpsecPhase2Interface _currentIpsecPhase2Interface;
  private Sdwan _currentSdwan;
  private SdwanMember _currentSdwanMember;

  /** Whether the current SD-WAN member has a valid sequence number. */
  private boolean _currentSdwanMemberNumValid;

  private StaticRoute _currentStaticRoute;
  // VDOM whose configuration is being parsed. Without VDOMs, everything is in the default VDOM.
  private @Nonnull String _currentVdom = DEFAULT_VDOM;
  private boolean _currentStaticRouteNumValid;
  private Zone _currentZone;

  /** Whether the current zone has an invalid name. */
  private boolean _currentZoneNameValid;

  private final @Nonnull FortiosConfiguration _c;
  private final @Nonnull FortiosCombinedParser _parser;
  private final @Nonnull String _text;
  // Internal sequence number to generate unique UUIDs for structure that may be renamed or cloned
  private int _uuidSequenceNumber = 0;
  private final @Nonnull Warnings _w;
  private final @Nonnull SilentSyntaxCollection _silentSyntax;

  @Override
  public void exitEveryRule(ParserRuleContext ctx) {
    tryProcessSilentSyntax(ctx);
  }
}
