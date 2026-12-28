package org.batfish.coordinator.resources;

import static com.google.common.base.MoreObjects.firstNonNull;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSortedSet;
import java.util.Objects;
import java.util.Set;
import org.batfish.referencelibrary.AddressGroup;

/** A bean for {@link AddressGroup} */
public class AddressGroupBean {

  /**
   * The set of address in this address group. An address can be an IP address, prefix, or
   * address:mask
   */
  public Set<String> addresses;

  /** Names of sub groups in this group */
  public Set<String> childGroupNames;

  /** The name of this address group */
  public String name;

  @JsonCreator
  private AddressGroupBean() {}

  public AddressGroupBean(AddressGroup addressGroup) {
    name = addressGroup.getName();
    addresses = ImmutableSet.copyOf(addressGroup.getAddresses());
    childGroupNames = ImmutableSet.copyOf(addressGroup.getChildGroupNames());
  }

  @Override
  public boolean equals(Object o) {
    if (!(o instanceof AddressGroupBean addressGroupBean)) {
      return false;
    }
    return Objects.equals(addresses, addressGroupBean.addresses)
        && Objects.equals(childGroupNames, addressGroupBean.childGroupNames)
        && Objects.equals(name, addressGroupBean.name);
  }

  @Override
  public int hashCode() {
    return Objects.hash(childGroupNames, addresses, name);
  }

  public AddressGroup toAddressGroup() {
    return new AddressGroup(
        name,
        ImmutableSortedSet.copyOf(firstNonNull(addresses, ImmutableSet.of())),
        ImmutableSortedSet.copyOf(firstNonNull(childGroupNames, ImmutableSet.of())));
  }
}
