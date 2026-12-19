package org.batfish.representation.palo_alto;

import java.io.Serializable;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.batfish.datamodel.Ip;

/**
 * Configuration of BGP within a virtual-router. Config at {@code network virtual-router NAME
 * protocol bgp}.
 */
public class BgpVr implements Serializable {
  /** From PAN admin UI - only shows in running config if checked (as yes). */
  private static final boolean DEFAULT_ALLOW_REDIST_DEFAULT_ROUTE = false;

  /** From PAN admin UI - only shows in running config if checked (as yes). */
  private static final boolean DEFAULT_ENABLE = false;

  /** From PAN admin UI - only shows in running config if checked (as yes). */
  private static final boolean DEFAULT_INSTALL_ROUTE = false;

  /** From PAN admin UI - only shows in running config if unchecked (as no). */
  private static final boolean DEFAULT_REJECT_DEFAULT_ROUTE = true;

  public BgpVr() {
    _allowRedistDefaultRoute = DEFAULT_ALLOW_REDIST_DEFAULT_ROUTE;
    _enable = DEFAULT_ENABLE;
    _importPolicyRules = new LinkedHashMap<>();
    _exportPolicyRules = new LinkedHashMap<>();
    _installRoute = DEFAULT_INSTALL_ROUTE;
    _peerGroups = new HashMap<>(0);
    _redistRules = new LinkedHashMap<>(0);
    _rejectDefaultRoute = DEFAULT_REJECT_DEFAULT_ROUTE;
    _routingOptions = new BgpVrRoutingOptions();
  }

  /**
   * Whether the default route may be redistributed into BGP. The setting is opt-in: "Select Allow
   * Redistribute Default Route to allow the firewall to redistribute the default route" (PAN-OS
   * 11.1 Networking Administration, Configure Route Redistribution).
   */
  public boolean getAllowRedistDefaultRoute() {
    return _allowRedistDefaultRoute;
  }

  public void setAllowRedistDefaultRoute(boolean allowRedistDefaultRoute) {
    _allowRedistDefaultRoute = allowRedistDefaultRoute;
  }

  public boolean getEnable() {
    return _enable;
  }

  public void setEnable(boolean enable) {
    _enable = enable;
  }

  /** Export policy rules in configuration order, which is the order they are evaluated. */
  public Map<String, PolicyRule> getExportPolicyRules() {
    return _exportPolicyRules;
  }

  public PolicyRule getOrCreateExportPolicyRule(String name) {
    return _exportPolicyRules.computeIfAbsent(name, PolicyRule::new);
  }

  /** Import policy rules in configuration order, which is the order they are evaluated. */
  public Map<String, PolicyRule> getImportPolicyRules() {
    return _importPolicyRules;
  }

  public PolicyRule getOrCreateImportPolicyRule(String name) {
    return _importPolicyRules.computeIfAbsent(name, PolicyRule::new);
  }

  /** Redist rules in configuration order. */
  public @Nonnull Map<RedistRuleRefNameOrPrefix, RedistRule> getRedistRules() {
    return _redistRules;
  }

  public @Nonnull RedistRule getOrCreateRedistRule(
      RedistRuleRefNameOrPrefix redistRuleRefNameOrPrefix) {
    return _redistRules.computeIfAbsent(
        redistRuleRefNameOrPrefix, redistRuleRefNameOrPrefix1 -> new RedistRule());
  }

  public boolean getInstallRoute() {
    return _installRoute;
  }

  public void setInstallRoute(boolean installRoute) {
    _installRoute = installRoute;
  }

  public @Nullable Long getLocalAs() {
    return _localAs;
  }

  public void setLocalAs(@Nullable Long localAs) {
    _localAs = localAs;
  }

  public @Nonnull BgpPeerGroup getOrCreatePeerGroup(String name) {
    return _peerGroups.computeIfAbsent(name, BgpPeerGroup::new);
  }

  public @Nonnull Map<String, BgpPeerGroup> getPeerGroups() {
    return Collections.unmodifiableMap(_peerGroups);
  }

  public boolean getRejectDefaultRoute() {
    return _rejectDefaultRoute;
  }

  public void setRejectDefaultRoute(boolean rejectDefaultRoute) {
    _rejectDefaultRoute = rejectDefaultRoute;
  }

  public @Nullable Ip getRouterId() {
    return _routerId;
  }

  public void setRouterId(@Nullable Ip routerId) {
    _routerId = routerId;
  }

  public @Nonnull BgpVrRoutingOptions getRoutingOptions() {
    return _routingOptions;
  }

  // private implementation details
  private final BgpVrRoutingOptions _routingOptions;

  private boolean _allowRedistDefaultRoute;
  private boolean _enable;
  private Map<String, PolicyRule> _exportPolicyRules;
  private boolean _installRoute;
  private Map<String, PolicyRule> _importPolicyRules;
  private @Nullable Long _localAs;
  private final @Nonnull Map<String, BgpPeerGroup> _peerGroups;

  /**
   * Redist rules used by this BGP process, keyed by the referred redist profile name or by the
   * prefix used for filtering, in configuration order
   */
  private final @Nonnull Map<RedistRuleRefNameOrPrefix, RedistRule> _redistRules;

  private boolean _rejectDefaultRoute;
  private @Nullable Ip _routerId;
}
