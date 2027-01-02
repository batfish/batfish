package org.batfish.representation.fortios;

import org.batfish.vendor.StructureType;

public enum FortiosStructureType implements StructureType {
  ACCESS_LIST("access-list"),
  ACCESS_LIST_OR_PREFIX_LIST("access-list or prefix-list"),
  ADDRESS("address"),
  ADDRGRP("addrgrp"),
  ADDRESS_OR_ADDRGRP("address or addrgrp"),
  ADDRESS6("address6"),
  ADDRGRP6("addrgrp6"),
  ADDRESS6_OR_ADDRGRP6("address6 or addrgrp6"),
  INTERFACE("interface"),
  INTERFACE_OR_ZONE("interface or zone"),
  POLICY("policy"),
  PREFIX_LIST("prefix-list"),
  ROUTE_MAP("route-map"),
  SERVICE_GROUP("service group"),
  SERVICE_CUSTOM("service custom"),
  SERVICE_CUSTOM_OR_SERVICE_GROUP("service custom or service group"),
  VIP("vip"),
  ZONE("zone");

  private final String _description;

  FortiosStructureType(String description) {
    _description = description;
  }

  @Override
  public String getDescription() {
    return _description;
  }
}
