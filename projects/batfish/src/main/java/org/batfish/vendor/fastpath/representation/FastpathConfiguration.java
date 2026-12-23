package org.batfish.vendor.fastpath.representation;

import static com.google.common.base.Preconditions.checkNotNull;
import static org.batfish.datamodel.Configuration.DEFAULT_VRF_NAME;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.common.VendorConversionException;
import org.batfish.datamodel.Configuration;
import org.batfish.datamodel.ConfigurationFormat;
import org.batfish.datamodel.DeviceModel;
import org.batfish.datamodel.LineAction;
import org.batfish.datamodel.Vrf;
import org.batfish.datamodel.vendor_family.fastpath.FastpathFamily;
import org.batfish.vendor.VendorConfiguration;

/** Vendor-specific datamodel for a FastPath (Broadcom FASTPATH / ICOS) device configuration. */
public final class FastpathConfiguration extends VendorConfiguration {

  private @Nullable String _hostname;
  private @Nullable String _rawHostname;
  private final Dns _dns;
  private final Sntp _sntp;
  private final Logging _logging;
  private final Tacacs _tacacs;
  private final Aaa _aaa;
  private final Map<String, UserAccount> _users;
  private final Map<String, Taskgroup> _taskgroups;
  private final Map<String, Usergroup> _usergroups;
  private final PasswordPolicy _passwordPolicy;
  private @Nullable Boolean _telnetServerEnabled;

  private transient Configuration _c;

  public FastpathConfiguration() {
    _dns = new Dns();
    _sntp = new Sntp();
    _logging = new Logging();
    _tacacs = new Tacacs();
    _aaa = new Aaa();
    _users = new LinkedHashMap<>();
    _taskgroups = new LinkedHashMap<>();
    _usergroups = new LinkedHashMap<>();
    _passwordPolicy = new PasswordPolicy();
  }

  @Override
  public @Nullable String getHostname() {
    return _hostname;
  }

  @Override
  public void setHostname(String hostname) {
    checkNotNull(hostname, "hostname cannot be null");
    _hostname = hostname.toLowerCase();
    _rawHostname = hostname;
  }

  @Override
  public void setVendor(ConfigurationFormat format) {}

  /** This device's DNS-client configuration. */
  public @Nonnull Dns getDns() {
    return _dns;
  }

  public @Nonnull Sntp getSntp() {
    return _sntp;
  }

  /** This device's {@code logging} configuration. */
  public @Nonnull Logging getLogging() {
    return _logging;
  }

  public @Nonnull Tacacs getTacacs() {
    return _tacacs;
  }

  public @Nonnull Aaa getAaa() {
    return _aaa;
  }

  public @Nonnull Map<String, UserAccount> getUsers() {
    return _users;
  }

  public @Nonnull Map<String, Taskgroup> getTaskgroups() {
    return _taskgroups;
  }

  public @Nonnull Map<String, Usergroup> getUsergroups() {
    return _usergroups;
  }

  public @Nonnull PasswordPolicy getPasswordPolicy() {
    return _passwordPolicy;
  }

  /**
   * {@code TRUE} for {@code ip telnet server enable}, {@code FALSE} for {@code no ip telnet server
   * enable}, {@code null} if neither appears (the device default applies).
   */
  public @Nullable Boolean getTelnetServerEnabled() {
    return _telnetServerEnabled;
  }

  public void setTelnetServerEnabled(@Nullable Boolean telnetServerEnabled) {
    _telnetServerEnabled = telnetServerEnabled;
  }

  private @Nonnull Configuration toVendorIndependentConfiguration() {
    _c = new Configuration(_hostname, ConfigurationFormat.FASTPATH);
    _c.setHumanName(_rawHostname);
    _c.setDeviceModel(DeviceModel.FASTPATH_UNSPECIFIED);
    _c.setDefaultCrossZoneAction(LineAction.PERMIT);
    _c.setDefaultInboundAction(LineAction.PERMIT);

    // Generated default VRF
    Vrf vrf = new Vrf(DEFAULT_VRF_NAME);
    _c.setVrfs(ImmutableMap.of(DEFAULT_VRF_NAME, vrf));

    convertDomainName();
    convertDnsServers();
    convertDnsSourceInterface();
    convertNtpServers();
    convertNtpSourceInterface();
    convertLoggingServers();
    convertLoggingSourceInterface();
    convertTacacsServers();
    convertTacacsSourceInterface();
    convertVendorFamily();

    return _c;
  }

  private void convertDomainName() {
    if (_dns.getDomainName() != null) {
      _c.setDomainName(_dns.getDomainName());
    }
  }

  private void convertDnsServers() {
    _c.setDnsServers(ImmutableSet.copyOf(_dns.getServers()));
  }

  private void convertDnsSourceInterface() {
    if (_dns.getSourceInterface() != null) {
      _c.setDnsSourceInterface(_dns.getSourceInterface());
    }
  }

  private void convertNtpServers() {
    _c.setNtpServers(ImmutableSet.copyOf(_sntp.getServers()));
  }

  private void convertNtpSourceInterface() {
    if (_sntp.getSourceInterface() != null) {
      _c.setNtpSourceInterface(_sntp.getSourceInterface());
    }
  }

  private void convertLoggingServers() {
    _c.setLoggingServers(ImmutableSet.copyOf(_logging.getServers().keySet()));
  }

  private void convertLoggingSourceInterface() {
    if (_logging.getSourceInterface() != null) {
      _c.setLoggingSourceInterface(_logging.getSourceInterface());
    }
  }

  private void convertTacacsServers() {
    _c.setTacacsServers(ImmutableSet.copyOf(_tacacs.getServers().keySet()));
  }

  private void convertTacacsSourceInterface() {
    if (_tacacs.getSourceInterface() != null) {
      _c.setTacacsSourceInterface(_tacacs.getSourceInterface());
    }
  }

  private void convertVendorFamily() {
    // As configured, no default applied: the default is a device property, not a config one.
    _c.getVendorFamily().setFastpath(new FastpathFamily(_telnetServerEnabled));
  }

  @Override
  public @Nonnull List<Configuration> toVendorIndependentConfigurations()
      throws VendorConversionException {
    return ImmutableList.of(toVendorIndependentConfiguration());
  }
}
