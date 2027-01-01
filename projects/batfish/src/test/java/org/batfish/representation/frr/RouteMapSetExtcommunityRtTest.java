package org.batfish.representation.frr;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;

import com.google.common.collect.ImmutableList;
import java.util.List;
import org.batfish.datamodel.bgp.community.ExtendedCommunity;
import org.batfish.datamodel.routing_policy.communities.CommunitySet;
import org.batfish.datamodel.routing_policy.communities.CommunitySetUnion;
import org.batfish.datamodel.routing_policy.communities.InputCommunities;
import org.batfish.datamodel.routing_policy.communities.LiteralCommunitySet;
import org.batfish.datamodel.routing_policy.communities.SetCommunities;
import org.junit.jupiter.api.Test;

class RouteMapSetExtcommunityRtTest {

  @Test
  void toStatements() {
    List<ExtendedCommunity> communities =
        ImmutableList.of(ExtendedCommunity.target(65000, 1), ExtendedCommunity.target(65000, 2));
    RouteMapSetExtcommunityRt set = new RouteMapSetExtcommunityRt(communities);

    assertThat(
        set.toStatements(null, null, null).collect(ImmutableList.toImmutableList()),
        equalTo(
            ImmutableList.of(
                new SetCommunities(
                    CommunitySetUnion.of(
                        InputCommunities.instance(),
                        new LiteralCommunitySet(CommunitySet.of(communities)))))));
  }
}
