package org.batfish.representation.cisco_asa;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Consumer;
import javax.annotation.Nonnull;
import org.batfish.datamodel.IcmpType;
import org.batfish.datamodel.IpProtocol;
import org.batfish.datamodel.NamedPort;
import org.batfish.datamodel.SubRange;

/**
 * Definitions of ASA predefined service objects, as listed by {@code show running-config all object
 * service}.
 */
public final class AsaPredefinedServiceObject {

  private static final Map<String, Consumer<ServiceObject>> DEFINITIONS =
      ImmutableMap.<String, Consumer<ServiceObject>>builder()
          .put("ah", protocol(IpProtocol.AHP))
          .put("eigrp", protocol(IpProtocol.EIGRP))
          .put("esp", protocol(IpProtocol.ESP))
          .put("gre", protocol(IpProtocol.GRE))
          .put("icmp", protocol(IpProtocol.ICMP))
          .put("icmp6", protocol(IpProtocol.IPV6_ICMP))
          .put("igmp", protocol(IpProtocol.IGMP))
          .put("igrp", protocol(IpProtocol.IGP))
          .put("ip", anyProtocol())
          .put("ipinip", protocol(IpProtocol.IPINIP))
          .put("ipsec", protocol(IpProtocol.ESP))
          .put("nos", protocol(IpProtocol.IPIP))
          .put("ospf", protocol(IpProtocol.OSPF))
          .put("pcp", protocol(IpProtocol.IPCOMP))
          .put("pim", protocol(IpProtocol.PIM))
          .put("pptp", protocol(IpProtocol.GRE))
          .put("snp", protocol(IpProtocol.SNP))
          .put("tcp", protocol(IpProtocol.TCP))
          .put("udp", protocol(IpProtocol.UDP))
          .put("tcp-aol", tcp(NamedPort.AOL))
          .put("tcp-bgp", tcp(NamedPort.BGP))
          .put("tcp-chargen", tcp(NamedPort.CHARGEN))
          .put("tcp-cifs", tcp(NamedPort.CIFS))
          .put("tcp-citrix-ica", tcp(NamedPort.CITRIX_ICA))
          .put("tcp-ctiqbe", tcp(NamedPort.CTIQBE))
          .put("tcp-daytime", tcp(NamedPort.DAYTIME))
          .put("tcp-discard", tcp(NamedPort.DISCARD))
          .put("tcp-domain", tcp(NamedPort.DOMAIN))
          .put("tcp-echo", tcp(NamedPort.ECHO))
          .put("tcp-exec", tcp(NamedPort.BIFFudp_OR_EXECtcp))
          .put("tcp-finger", tcp(NamedPort.FINGER))
          .put("tcp-ftp", tcp(NamedPort.FTP))
          .put("tcp-ftp-data", tcp(NamedPort.FTP_DATA))
          .put("tcp-gopher", tcp(NamedPort.GOPHER))
          .put("tcp-ident", tcp(NamedPort.IDENT))
          .put("tcp-imap4", tcp(NamedPort.IMAP))
          .put("tcp-irc", tcp(NamedPort.IRC))
          .put("tcp-hostname", tcp(NamedPort.HOSTNAME))
          .put("tcp-kerberos", tcp(NamedPort.KERBEROS))
          .put("tcp-klogin", tcp(NamedPort.KLOGIN))
          .put("tcp-kshell", tcp(NamedPort.KSHELL))
          .put("tcp-ldap", tcp(NamedPort.LDAP))
          .put("tcp-ldaps", tcp(NamedPort.LDAPS))
          .put("tcp-login", tcp(NamedPort.LOGINtcp_OR_WHOudp))
          .put("tcp-lotusnotes", tcp(NamedPort.LOTUSNOTES))
          .put("tcp-nfs", tcp(NamedPort.NFSD))
          .put("tcp-netbios-ssn", tcp(NamedPort.NETBIOS_SSN))
          .put("tcp-whois", tcp(NamedPort.WHOIS))
          .put("tcp-nntp", tcp(NamedPort.NNTP))
          .put("tcp-pcanywhere-data", tcp(NamedPort.PCANYWHERE_DATA))
          .put("tcp-pim-auto-rp", tcp(NamedPort.PIM_AUTO_RP))
          .put("tcp-pop2", tcp(NamedPort.POP2))
          .put("tcp-pop3", tcp(NamedPort.POP3))
          .put("tcp-pptp", tcp(NamedPort.PPTP))
          .put("tcp-lpd", tcp(NamedPort.LPD))
          .put("tcp-rsh", tcp(NamedPort.CMDtcp_OR_SYSLOGudp))
          .put("tcp-rtsp", tcp(NamedPort.RTSP))
          .put("tcp-sip", tcp(NamedPort.SIP_5060))
          .put("tcp-smtp", tcp(NamedPort.SMTP))
          .put("tcp-ssh", tcp(NamedPort.SSH))
          .put("tcp-sunrpc", tcp(NamedPort.SUNRPC))
          .put("tcp-tacacs", tcp(NamedPort.TACACS))
          .put("tcp-talk", tcp(NamedPort.TALK))
          .put("tcp-telnet", tcp(NamedPort.TELNET))
          .put("tcp-uucp", tcp(NamedPort.UUCP))
          .put("tcp-www", tcp(NamedPort.HTTP))
          .put("tcp-http", tcp(NamedPort.HTTP))
          .put("tcp-https", tcp(NamedPort.HTTPS))
          .put("tcp-cmd", tcp(NamedPort.CMDtcp_OR_SYSLOGudp))
          .put("tcp-sqlnet", tcp(NamedPort.SQLNET))
          .put("tcp-h323", tcp(NamedPort.H323))
          .put("tcp-udp-cifs", tcpUdp(NamedPort.CIFS))
          .put("tcp-udp-discard", tcpUdp(NamedPort.DISCARD))
          .put("tcp-udp-domain", tcpUdp(NamedPort.DOMAIN))
          .put("tcp-udp-echo", tcpUdp(NamedPort.ECHO))
          .put("tcp-udp-kerberos", tcpUdp(NamedPort.KERBEROS))
          .put("tcp-udp-nfs", tcpUdp(NamedPort.NFSD))
          .put("tcp-udp-pim-auto-rp", tcpUdp(NamedPort.PIM_AUTO_RP))
          .put("tcp-udp-sip", tcpUdp(NamedPort.SIP_5060))
          .put("tcp-udp-sunrpc", tcpUdp(NamedPort.SUNRPC))
          .put("tcp-udp-tacacs", tcpUdp(NamedPort.TACACS))
          .put("tcp-udp-www", tcpUdp(NamedPort.HTTP))
          .put("tcp-udp-http", tcpUdp(NamedPort.HTTP))
          .put("tcp-udp-talk", tcpUdp(NamedPort.TALK))
          .put("udp-biff", udp(NamedPort.BIFFudp_OR_EXECtcp))
          .put("udp-bootpc", udp(NamedPort.BOOTPC))
          .put("udp-bootps", udp(NamedPort.BOOTPS_OR_DHCP))
          .put("udp-cifs", udp(NamedPort.CIFS))
          .put("udp-discard", udp(NamedPort.DISCARD))
          .put("udp-domain", udp(NamedPort.DOMAIN))
          .put("udp-dnsix", udp(NamedPort.DNSIX))
          .put("udp-echo", udp(NamedPort.ECHO))
          .put("udp-www", udp(NamedPort.HTTP))
          .put("udp-http", udp(NamedPort.HTTP))
          .put("udp-nameserver", udp(NamedPort.NAMESERVER))
          .put("udp-kerberos", udp(NamedPort.KERBEROS))
          .put("udp-mobile-ip", udp(NamedPort.MOBILE_IP_AGENT))
          .put("udp-nfs", udp(NamedPort.NFSD))
          .put("udp-netbios-ns", udp(NamedPort.NETBIOS_NS))
          .put("udp-netbios-dgm", udp(NamedPort.NETBIOS_DGM))
          .put("udp-ntp", udp(NamedPort.NTP))
          .put("udp-pcanywhere-status", udp(NamedPort.PCANYWHERE_STATUS))
          .put("udp-pim-auto-rp", udp(NamedPort.PIM_AUTO_RP))
          .put("udp-radius", udp(NamedPort.RADIUS_1_AUTH))
          .put("udp-radius-acct", udp(NamedPort.RADIUS_1_ACCT))
          .put("udp-rip", udp(NamedPort.EFStcp_OR_RIPudp))
          .put("udp-secureid-udp", udp(NamedPort.SECUREID_UDP))
          .put("udp-sip", udp(NamedPort.SIP_5060))
          .put("udp-snmp", udp(NamedPort.SNMP))
          .put("udp-snmptrap", udp(NamedPort.SNMPTRAP))
          .put("udp-sunrpc", udp(NamedPort.SUNRPC))
          .put("udp-syslog", udp(NamedPort.CMDtcp_OR_SYSLOGudp))
          .put("udp-tacacs", udp(NamedPort.TACACS))
          .put("udp-talk", udp(NamedPort.TALK))
          .put("udp-tftp", udp(NamedPort.TFTP))
          .put("udp-time", udp(NamedPort.TIME))
          .put("udp-who", udp(NamedPort.LOGINtcp_OR_WHOudp))
          .put("udp-xdmcp", udp(NamedPort.XDMCP))
          .put("udp-isakmp", udp(NamedPort.ISAKMP))
          .put("icmp6-unreachable", icmp6(1))
          .put("icmp6-packet-too-big", icmp6(2))
          .put("icmp6-time-exceeded", icmp6(3))
          .put("icmp6-parameter-problem", icmp6(4))
          .put("icmp6-echo", icmp6(128))
          .put("icmp6-echo-reply", icmp6(129))
          .put("icmp6-membership-query", icmp6(130))
          .put("icmp6-membership-report", icmp6(131))
          .put("icmp6-membership-reduction", icmp6(132))
          .put("icmp6-router-renumbering", icmp6(138))
          .put("icmp6-router-solicitation", icmp6(133))
          .put("icmp6-router-advertisement", icmp6(134))
          .put("icmp6-neighbor-solicitation", icmp6(135))
          .put("icmp6-neighbor-advertisement", icmp6(136))
          .put("icmp6-neighbor-redirect", icmp6(137))
          .put("icmp-echo", icmp(IcmpType.ECHO_REQUEST))
          .put("icmp-echo-reply", icmp(IcmpType.ECHO_REPLY))
          .put("icmp-unreachable", icmp(IcmpType.DESTINATION_UNREACHABLE))
          .put("icmp-source-quench", icmp(IcmpType.SOURCE_QUENCH))
          .put("icmp-redirect", icmp(IcmpType.REDIRECT_MESSAGE))
          .put("icmp-alternate-address", icmp(IcmpType.ALTERNATE_ADDRESS))
          .put("icmp-router-advertisement", icmp(IcmpType.ROUTER_ADVERTISEMENT))
          .put("icmp-router-solicitation", icmp(IcmpType.ROUTER_SOLICITATION))
          .put("icmp-time-exceeded", icmp(IcmpType.TIME_EXCEEDED))
          .put("icmp-parameter-problem", icmp(IcmpType.PARAMETER_PROBLEM))
          .put("icmp-timestamp-request", icmp(IcmpType.TIMESTAMP_REQUEST))
          .put("icmp-timestamp-reply", icmp(IcmpType.TIMESTAMP_REPLY))
          .put("icmp-information-request", icmp(IcmpType.INFO_REQUEST))
          .put("icmp-information-reply", icmp(IcmpType.INFO_REPLY))
          .put("icmp-mask-request", icmp(IcmpType.MASK_REQUEST))
          .put("icmp-mask-reply", icmp(IcmpType.MASK_REPLY))
          .put("icmp-traceroute", icmp(IcmpType.TRACEROUTE))
          .put("icmp-conversion-error", icmp(IcmpType.CONVERSION_ERROR))
          .put("icmp-mobile-redirect", icmp(IcmpType.MOBILE_REDIRECT))
          .build();

  public static boolean isPredefined(String name) {
    return DEFINITIONS.containsKey(name);
  }

  /** Returns a new definition of the predefined service object with the given name. */
  public static @Nonnull ServiceObject forName(String name) {
    Consumer<ServiceObject> definition = DEFINITIONS.get(name);
    if (definition == null) {
      throw new IllegalArgumentException("Not a predefined service object: " + name);
    }
    ServiceObject serviceObject = new ServiceObject(name);
    definition.accept(serviceObject);
    return serviceObject;
  }

  private static Consumer<ServiceObject> anyProtocol() {
    return so -> {};
  }

  private static Consumer<ServiceObject> protocol(IpProtocol... protocols) {
    return so -> Arrays.stream(protocols).forEach(so::addProtocol);
  }

  private static Consumer<ServiceObject> ports(NamedPort port, IpProtocol... protocols) {
    return protocol(protocols)
        .andThen(so -> so.addDstPorts(ImmutableList.of(SubRange.singleton(port.number()))));
  }

  private static Consumer<ServiceObject> tcp(NamedPort port) {
    return ports(port, IpProtocol.TCP);
  }

  private static Consumer<ServiceObject> udp(NamedPort port) {
    return ports(port, IpProtocol.UDP);
  }

  private static Consumer<ServiceObject> tcpUdp(NamedPort port) {
    return ports(port, IpProtocol.TCP, IpProtocol.UDP);
  }

  private static Consumer<ServiceObject> icmp(int type) {
    return protocol(IpProtocol.ICMP).andThen(so -> so.setIcmpType(type));
  }

  private static Consumer<ServiceObject> icmp6(int type) {
    return protocol(IpProtocol.IPV6_ICMP).andThen(so -> so.setIcmpType(type));
  }

  private AsaPredefinedServiceObject() {}
}
