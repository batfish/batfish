package org.batfish.vendor.cisco_nxos.representation;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;

/** Configuration of a VNI inside of s_evpn. */
@ParametersAreNonnullByDefault
public final class EvpnVni implements Serializable {
  public EvpnVni(int vni) {
    _vni = vni;
  }

  public @Nullable ExtendedCommunityOrAuto getExportRt() {
    return _exportRt;
  }

  public void setExportRt(@Nullable ExtendedCommunityOrAuto exportRt) {
    _exportRt = exportRt;
  }

  public @Nullable ExtendedCommunityOrAuto getImportRt() {
    return _importRt;
  }

  /** Every configured import route target, of which {@link #getImportRt()} is the last. */
  public @Nonnull List<ExtendedCommunityOrAuto> getImportRts() {
    return Collections.unmodifiableList(_importRts);
  }

  public void addImportRt(ExtendedCommunityOrAuto importRt) {
    _importRt = importRt;
    _importRts.add(importRt);
  }

  public @Nullable RouteDistinguisherOrAuto getRd() {
    return _rd;
  }

  public void setRd(@Nullable RouteDistinguisherOrAuto rd) {
    _rd = rd;
  }

  public int getVni() {
    return _vni;
  }

  //////////////////////////////////////////
  ///// Private implementation details /////
  //////////////////////////////////////////

  private final int _vni;

  private @Nullable RouteDistinguisherOrAuto _rd;
  private @Nullable ExtendedCommunityOrAuto _exportRt;
  private @Nullable ExtendedCommunityOrAuto _importRt;
  private final @Nonnull List<ExtendedCommunityOrAuto> _importRts = new ArrayList<>();
}
