package org.batfish.representation.cisco;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;
import org.batfish.datamodel.LineAction;

public class InspectPolicyMap implements Serializable {

  private LineAction _classDefaultAction;

  // A flow gets the action of the first class it matches, in configured order.
  private Map<String, InspectPolicyMapInspectClass> _inspectClasses;

  private final String _name;

  public InspectPolicyMap(String name) {
    _name = name;
    _classDefaultAction = LineAction.DENY;
    _inspectClasses = new LinkedHashMap<>();
  }

  public LineAction getClassDefaultAction() {
    return _classDefaultAction;
  }

  public Map<String, InspectPolicyMapInspectClass> getInspectClasses() {
    return _inspectClasses;
  }

  public String getName() {
    return _name;
  }

  public void setClassDefaultAction(LineAction classDefaultAction) {
    _classDefaultAction = classDefaultAction;
  }
}
