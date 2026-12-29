package org.batfish.representation.juniper;

import com.google.common.base.MoreObjects;
import java.io.Serializable;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.annotation.Nonnull;

/**
 * Represents a member of a Juniper Interface range.
 *
 * <p>Junos expands '*' as a component (e.g., ge-0/0/*) over every position of the platform, whose
 * size Batfish does not know. Such a member does not name interfaces by itself; it only {@link
 * #matches matches} interfaces known from elsewhere in the configuration.
 */
public class InterfaceRangeMember implements Serializable {

  private static final String WILDCARD = "*";

  private static final Pattern SOLO_PATTERN = Pattern.compile("[0-9]+");

  private static final Pattern RANGE_PATTERN = Pattern.compile("\\[[0-9]+-[0-9]+]");

  private static final Pattern LIST_PATTERN = Pattern.compile("\\[[0-9,]+]");

  private static final String COMPONENT_REGEX =
      String.format("\\*|%s|%s|%s", SOLO_PATTERN, RANGE_PATTERN, LIST_PATTERN);

  private static final Pattern MEMBER_ID_PATTERN =
      Pattern.compile(
          String.format(
              "^([a-z][a-z])-(%s)/(%s)/(%s)$", COMPONENT_REGEX, COMPONENT_REGEX, COMPONENT_REGEX));

  private static final Pattern INTERFACE_ID_PATTERN =
      Pattern.compile("^([a-z][a-z])-([0-9]+)/([0-9]+)/([0-9]+)$");

  private final @Nonnull String _type;
  private final @Nonnull String _fpc;
  private final @Nonnull String _pic;
  private final @Nonnull String _port;

  public InterfaceRangeMember(String memberId) {
    Matcher matcher = MEMBER_ID_PATTERN.matcher(memberId);
    if (matcher.matches()) {
      _type = matcher.group(1);
      _fpc = matcher.group(2);
      _pic = matcher.group(3);
      _port = matcher.group(4);
    } else {
      throw new IllegalArgumentException(
          String.format("Unexpected member id pattern in '%s'", memberId));
    }
  }

  static List<Integer> expandComponent(String component) {
    List<Integer> retList = new LinkedList<>();
    if (SOLO_PATTERN.matcher(component).matches()) {
      retList.add(Integer.parseInt(component));
    } else if (RANGE_PATTERN.matcher(component).matches()) {
      String strippedComponent = component.replaceAll("\\[|]", "");
      String[] range = strippedComponent.split("-");
      int lo = Integer.parseInt(range[0]);
      int hi = Integer.parseInt(range[1]);
      for (int i = lo; i <= hi; i++) {
        retList.add(i);
      }
    } else if (LIST_PATTERN.matcher(component).matches()) {
      String strippedComponent = component.replaceAll("\\[|]", "");
      String[] list = strippedComponent.split(",");
      Arrays.stream(list).forEach(i -> retList.add(Integer.parseInt(i)));
    } else {
      throw new IllegalArgumentException("Unknown pattern for component " + component);
    }
    return retList;
  }

  private boolean hasWildcard() {
    return _fpc.equals(WILDCARD) || _pic.equals(WILDCARD) || _port.equals(WILDCARD);
  }

  /** Returns whether this member includes the interface with the given name. */
  boolean matches(String interfaceId) {
    Matcher matcher = INTERFACE_ID_PATTERN.matcher(interfaceId);
    return matcher.matches()
        && _type.equals(matcher.group(1))
        && componentMatches(_fpc, matcher.group(2))
        && componentMatches(_pic, matcher.group(3))
        && componentMatches(_port, matcher.group(4));
  }

  private static boolean componentMatches(String component, String value) {
    return component.equals(WILDCARD)
        || expandComponent(component).contains(Integer.parseInt(value));
  }

  /** Returns the interfaces this member names. A member with '*' names none. */
  List<String> getAllMembers() {
    List<String> retList = new LinkedList<>();
    if (hasWildcard()) {
      return retList;
    }
    for (Integer fpc : InterfaceRangeMember.expandComponent(_fpc)) {
      for (Integer pic : InterfaceRangeMember.expandComponent(_pic)) {
        for (Integer port : InterfaceRangeMember.expandComponent(_port)) {
          retList.add(InterfaceRange.toInterfaceId(_type, fpc, pic, port));
        }
      }
    }
    return retList;
  }

  @Override
  public boolean equals(Object o) {
    if (!(o instanceof InterfaceRangeMember rhs)) {
      return false;
    }
    return Objects.equals(_type, rhs._type)
        && Objects.equals(_fpc, rhs._fpc)
        && Objects.equals(_pic, rhs._pic)
        && Objects.equals(_port, rhs._port);
  }

  @Override
  public int hashCode() {
    return Objects.hash(_type, _fpc, _pic, _port);
  }

  @Override
  public String toString() {
    return MoreObjects.toStringHelper(getClass())
        .add("type", _type)
        .add("fpc", _fpc)
        .add("pic", _pic)
        .add("port", _port)
        .toString();
  }
}
