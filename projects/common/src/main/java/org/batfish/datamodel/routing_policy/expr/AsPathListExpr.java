package org.batfish.datamodel.routing_policy.expr;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.google.common.collect.ImmutableList;
import java.io.Serializable;
import java.util.List;
import org.batfish.datamodel.AsSet;
import org.batfish.datamodel.routing_policy.Environment;

@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS, property = "class")
public abstract class AsPathListExpr implements Serializable {

  @Override
  public abstract boolean equals(Object obj);

  public abstract List<Long> evaluate(Environment environment);

  /** The expression as AS-path segments. By default, each ASN is its own segment. */
  public List<AsSet> evaluateAsSets(Environment environment) {
    return evaluate(environment).stream().map(AsSet::of).collect(ImmutableList.toImmutableList());
  }

  @Override
  public abstract int hashCode();
}
