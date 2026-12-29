package org.batfish.representation.juniper;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableList;
import org.junit.jupiter.api.Test;

class InterfaceRangeMemberTest {

  @Test
  void testConstructorInvalid() {
    Throwable exception =
        assertThrows(IllegalArgumentException.class, () -> new InterfaceRangeMember("ge-0/0/1*"));
    assertThat(exception.getMessage(), containsString("Unexpected member id pattern"));
  }

  @Test
  void testMatches() {
    InterfaceRangeMember member = new InterfaceRangeMember("ge-*/0/[1-2]");
    assertTrue(member.matches("ge-0/0/1"));
    assertTrue(member.matches("ge-11/0/2"));
    assertFalse(member.matches("ge-0/0/3"));
    assertFalse(member.matches("ge-0/1/1"));
    assertFalse(member.matches("xe-0/0/1"));
    assertFalse(member.matches("lo0"));
  }

  @Test
  void testExpandComponent() {
    assertThat(InterfaceRangeMember.expandComponent("0"), equalTo(ImmutableList.of(0)));
    assertThat(InterfaceRangeMember.expandComponent("[0-0]"), equalTo(ImmutableList.of(0)));
    assertThat(InterfaceRangeMember.expandComponent("[0]"), equalTo(ImmutableList.of(0)));
    assertThat(InterfaceRangeMember.expandComponent("[0-2]"), equalTo(ImmutableList.of(0, 1, 2)));
    assertThat(InterfaceRangeMember.expandComponent("[0,2,4]"), equalTo(ImmutableList.of(0, 2, 4)));
  }

  @Test
  void testGetAllMembers() {
    assertThat(
        new InterfaceRangeMember("ge-0/0/0").getAllMembers(),
        equalTo(ImmutableList.of("ge-0/0/0")));
    assertThat(
        new InterfaceRangeMember("ge-[0-1]/0/0").getAllMembers(),
        equalTo(ImmutableList.of("ge-0/0/0", "ge-1/0/0")));
    assertThat(
        new InterfaceRangeMember("ge-0/[0-1]/0").getAllMembers(),
        equalTo(ImmutableList.of("ge-0/0/0", "ge-0/1/0")));
    assertThat(
        new InterfaceRangeMember("ge-0/0/[0-1]").getAllMembers(),
        equalTo(ImmutableList.of("ge-0/0/0", "ge-0/0/1")));
  }

  @Test
  void testGetAllMembersWildcard() {
    assertThat(new InterfaceRangeMember("ge-0/0/*").getAllMembers(), empty());
  }
}
