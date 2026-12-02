package org.batfish.coordinator.resources;

import static javax.ws.rs.core.Response.Status.NOT_FOUND;
import static javax.ws.rs.core.Response.Status.OK;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;

import com.google.common.collect.ImmutableList;
import java.io.File;
import java.io.IOException;
import javax.ws.rs.client.Entity;
import javax.ws.rs.client.Invocation.Builder;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import org.batfish.common.CoordConsts;
import org.batfish.common.CoordConstsV2;
import org.batfish.coordinator.Main;
import org.batfish.coordinator.WorkMgrServiceV2TestBase;
import org.batfish.coordinator.WorkMgrTestUtils;
import org.batfish.coordinator.WorkMgrTestUtils.TestWorkExecutor;
import org.batfish.role.NodeRoleDimension;
import org.batfish.role.NodeRolesData;
import org.batfish.role.RoleDimensionMapping;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class NetworkNodeRoleDimensionResourceTest extends WorkMgrServiceV2TestBase {

  @TempDir public File _folder;

  private Builder getNodeRoleDimensionTarget(String network, String dimension) {
    return target(CoordConsts.SVC_CFG_WORK_MGR2)
        .path(CoordConstsV2.RSC_NETWORKS)
        .path(network)
        .path(CoordConstsV2.RSC_NODE_ROLES)
        .path(dimension)
        .request()
        .header(CoordConstsV2.HTTP_HEADER_BATFISH_APIKEY, CoordConsts.DEFAULT_API_KEY);
  }

  @BeforeEach
  void initTestEnvironment() {
    WorkMgrTestUtils.initWorkManager(_folder, new TestWorkExecutor());
  }

  @Test
  void testDelNodeRoleDimensionMissingDimension() throws IOException {
    String network = "network1";
    String dimension = "dimension1";
    Main.getWorkMgr().initNetwork(network, null);
    Main.getWorkMgr().putNetworkNodeRoles(NodeRolesData.builder().build(), network);

    try (Response response = getNodeRoleDimensionTarget(network, dimension).delete()) {
      assertThat(response.getStatus(), equalTo(NOT_FOUND.getStatusCode()));
    }
  }

  @Test
  void testDelNodeRoleDimensionMissingNetwork() {
    String network = "network1";
    String dimension = "dimension1";

    try (Response response = getNodeRoleDimensionTarget(network, dimension).delete()) {
      assertThat(response.getStatus(), equalTo(NOT_FOUND.getStatusCode()));
    }
  }

  @Test
  void testDelNodeRoleDimensionSuccess() throws IOException {
    String network = "network1";
    String dimension = "dimension1";
    Main.getWorkMgr().initNetwork(network, null);
    NodeRoleDimension nodeRoleDimension =
        NodeRoleDimension.builder()
            .setName(dimension)
            .setRoleDimensionMappings(ImmutableList.of(new RoleDimensionMapping("(.*)")))
            .build();
    Main.getWorkMgr()
        .putNetworkNodeRoles(
            NodeRolesData.builder().setRoleDimensions(ImmutableList.of(nodeRoleDimension)).build(),
            network);
    try (Response response = getNodeRoleDimensionTarget(network, dimension).delete()) {

      assertThat(response.getStatus(), equalTo(OK.getStatusCode()));
      assertThat(
          Main.getWorkMgr()
              .getNetworkNodeRoles(network)
              .nodeRoleDimensionFor(dimension)
              .isPresent(),
          equalTo(false));
    }

    // deleting again should fail
    try (Response response2 = getNodeRoleDimensionTarget(network, dimension).delete()) {
      assertThat(response2.getStatus(), equalTo(NOT_FOUND.getStatusCode()));
    }
  }

  @Test
  void testGetNodeRoleDimensionMissingDimension() throws IOException {
    String network = "network1";
    String dimension = "dimension1";
    Main.getWorkMgr().initNetwork(network, null);
    Main.getWorkMgr().putNetworkNodeRoles(NodeRolesData.builder().build(), network);

    try (Response response = getNodeRoleDimensionTarget(network, dimension).get()) {
      assertThat(response.getStatus(), equalTo(NOT_FOUND.getStatusCode()));
    }
  }

  @Test
  void testGetNodeRoleDimensionMissingNetwork() {
    String network = "network1";
    String dimension = "dimension1";

    try (Response response = getNodeRoleDimensionTarget(network, dimension).get()) {
      assertThat(response.getStatus(), equalTo(NOT_FOUND.getStatusCode()));
    }
  }

  @Test
  void testGetNodeRoleDimensionSuccess() throws IOException {
    String network = "network1";
    String dimension = "dimension1";
    Main.getWorkMgr().initNetwork(network, null);
    NodeRoleDimension nodeRoleDimension =
        NodeRoleDimension.builder()
            .setName(dimension)
            .setRoleDimensionMappings(ImmutableList.of(new RoleDimensionMapping("(.*)")))
            .build();
    Main.getWorkMgr()
        .putNetworkNodeRoles(
            NodeRolesData.builder().setRoleDimensions(ImmutableList.of(nodeRoleDimension)).build(),
            network);

    try (Response response = getNodeRoleDimensionTarget(network, dimension).get()) {
      assertThat(response.getStatus(), equalTo(OK.getStatusCode()));
      assertThat(
          response.readEntity(NodeRoleDimensionBean.class).toNodeRoleDimension(),
          equalTo(nodeRoleDimension));
    }
  }

  @Test
  void testPutNodeRoleDimensionMissingNetwork() {
    String network = "network1";
    String dimension = "dimension1";

    NodeRoleDimensionBean dimBean =
        new NodeRoleDimensionBean(NodeRoleDimension.builder("dimension1").build(), null);
    try (Response response =
        getNodeRoleDimensionTarget(network, dimension)
            .put(Entity.entity(dimBean, MediaType.APPLICATION_JSON))) {
      assertThat(response.getStatus(), equalTo(NOT_FOUND.getStatusCode()));
    }
  }

  @Test
  void testPutNodeRoleDimensionSuccess() throws IOException {
    String network = "network1";
    String dimension = "dimension1";
    Main.getWorkMgr().initNetwork(network, null);

    NodeRoleDimensionBean dimBean =
        new NodeRoleDimensionBean(
            NodeRoleDimension.builder(dimension)
                .setRoleDimensionMappings(ImmutableList.of(new RoleDimensionMapping("(.*)")))
                .build(),
            null);
    try (Response response =
        getNodeRoleDimensionTarget(network, dimension)
            .put(Entity.entity(dimBean, MediaType.APPLICATION_JSON))) {

      assertThat(response.getStatus(), equalTo(OK.getStatusCode()));
      NodeRolesData nrData = Main.getWorkMgr().getNetworkNodeRoles(network);
      assertThat(nrData.nodeRoleDimensionFor(dimension).isPresent(), equalTo(true));
    }

    // put again should succeed and have new content
    RoleDimensionMapping rdMapping = new RoleDimensionMapping("\\(.*\\)");
    dimBean.roleDimensionMappings = ImmutableList.of(new RoleDimensionMappingBean(rdMapping));
    try (Response response2 =
        getNodeRoleDimensionTarget(network, dimension)
            .put(Entity.entity(dimBean, MediaType.APPLICATION_JSON))) {
      assertThat(response2.getStatus(), equalTo(OK.getStatusCode()));
      NodeRoleDimension dim2 =
          Main.getWorkMgr().getNetworkNodeRoles(network).nodeRoleDimensionFor(dimension).get();
      assertThat(dim2.getRoleDimensionMappings(), equalTo(ImmutableList.of(rdMapping)));
    }
  }
}
