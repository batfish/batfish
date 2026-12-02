package org.batfish.coordinator;

import static org.batfish.identifiers.NodeRolesId.DEFAULT_NETWORK_NODE_ROLES_ID;

import com.google.common.collect.ImmutableSortedSet;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.annotation.Nullable;
import org.batfish.common.BatfishLogger;
import org.batfish.common.BfConsts;
import org.batfish.common.NetworkSnapshot;
import org.batfish.common.util.BatfishObjectMapper;
import org.batfish.common.util.CommonUtil;
import org.batfish.coordinator.id.IdManager;
import org.batfish.coordinator.id.StorageBasedIdManager;
import org.batfish.datamodel.SnapshotMetadata;
import org.batfish.datamodel.answers.Answer;
import org.batfish.datamodel.answers.AnswerMetadata;
import org.batfish.datamodel.answers.AnswerMetadataUtil;
import org.batfish.datamodel.pojo.Node;
import org.batfish.datamodel.pojo.Topology;
import org.batfish.datamodel.questions.Question;
import org.batfish.datamodel.questions.TestQuestion;
import org.batfish.identifiers.AnswerId;
import org.batfish.identifiers.NetworkId;
import org.batfish.identifiers.NodeRolesId;
import org.batfish.identifiers.QuestionId;
import org.batfish.identifiers.SnapshotId;
import org.batfish.role.NodeRolesData;
import org.batfish.storage.FileBasedStorage;
import org.batfish.storage.StorageProvider;

public final class WorkMgrTestUtils {

  private WorkMgrTestUtils() {}

  /**
   * Installs a {@link WorkMgr} that stores its data in {@code folder}. Returns its work executor,
   * which records what it is told to forget.
   */
  public static TestWorkExecutor initWorkManager(File folder) {
    TestWorkExecutor workExecutor = new TestWorkExecutor();
    BatfishLogger logger = new BatfishLogger("debug", false);
    Main.mainInit(new String[] {"-containerslocation", folder.toString()});
    Main.setLogger(logger);
    Main.initAuthorizer();
    FileBasedStorage fbs = new FileBasedStorage(Main.getSettings().getContainersLocation(), logger);
    WorkMgr workMgr =
        new WorkMgr(
            Main.getSettings(),
            logger,
            new StorageBasedIdManager(fbs),
            fbs,
            (l, s) -> workExecutor);
    // Setup some test version data
    Main.setWorkMgr(workMgr);
    return workExecutor;
  }

  public static void initSnapshotWithTopology(String network, String snapshot, Set<String> nodes)
      throws IOException {
    IdManager idManager = Main.getWorkMgr().getIdManager();
    SnapshotMetadataMgr ssmManager = Main.getWorkMgr().getSnapshotMetadataManager();
    NetworkId networkId = idManager.getNetworkId(network).get();
    SnapshotId snapshotId =
        idManager.hasSnapshotId(snapshot, networkId)
            ? idManager.getSnapshotId(snapshot, networkId).get()
            : idManager.generateSnapshotId();
    idManager.assignSnapshot(snapshot, networkId, snapshotId);
    ssmManager.writeMetadata(
        new SnapshotMetadata(new Date().toInstant(), null), networkId, snapshotId);
    Topology pojoTopology = new Topology(snapshot);
    pojoTopology.setNodes(nodes.stream().map(Node::new).collect(Collectors.toSet()));
    Main.getWorkMgr().getStorage().storePojoTopology(pojoTopology, networkId, snapshotId);
    org.batfish.datamodel.Topology envTopology =
        new org.batfish.datamodel.Topology(ImmutableSortedSet.of());
    Main.getWorkMgr().getStorage().storeInitialTopology(envTopology, networkId, snapshotId);
  }

  public static void setSnapshotNodeRoles(
      NodeRolesData nodeRolesData, String network, String snapshot) throws IOException {
    IdManager idManager = Main.getWorkMgr().getIdManager();
    NetworkId networkId = idManager.getNetworkId(network).get();
    SnapshotId snapshotId = idManager.getSnapshotId(snapshot, networkId).get();
    NodeRolesId snapshotNodeRolesId = idManager.getSnapshotNodeRolesId(networkId, snapshotId);
    Main.getWorkMgr().getStorage().storeNodeRoles(networkId, nodeRolesData, snapshotNodeRolesId);
  }

  public static void initWorkManager(IdManager idManager, StorageProvider storage) {
    BatfishLogger logger = new BatfishLogger("debug", false);
    Main.mainInit(new String[] {});
    Main.setLogger(logger);
    Main.initAuthorizer();
    Main.setWorkMgr(
        new WorkMgr(
            Main.getSettings(), logger, idManager, storage, (l, s) -> new TestWorkExecutor()));
  }

  public static boolean uploadTestSnapshot(String network, String snapshot, File folder)
      throws IOException {
    return uploadTestSnapshot(network, snapshot, "c1", folder);
  }

  public static boolean uploadTestSnapshot(
      String network, String snapshot, String fileName, File folder) throws IOException {
    return uploadTestSnapshot(network, snapshot, fileName, "content", folder);
  }

  public static boolean uploadTestSnapshot(
      String network, String snapshot, String fileName, String content, File folder)
      throws IOException {
    Path tmpSnapshotZip = createSingleFileSnapshotZip(snapshot, fileName, content, folder);
    try (InputStream inputStream = Files.newInputStream(tmpSnapshotZip)) {
      return Main.getWorkMgr().uploadSnapshot(network, snapshot, inputStream);
    }
  }

  /** Creates and returns path to a snapshot dir with the specified config */
  public static Path createSnapshot(String snapshot, String fileName, String content, File folder) {
    Path tmpSnapshotSrcDir = folder.toPath().resolve(snapshot);
    // intentional duplication of snapshot to provide subdir
    Path tmpSnapshotConfig =
        tmpSnapshotSrcDir
            .resolve(snapshot)
            .resolve(BfConsts.RELPATH_CONFIGURATIONS_DIR)
            .resolve(fileName);
    tmpSnapshotConfig.getParent().toFile().mkdirs();
    CommonUtil.writeFile(tmpSnapshotConfig, content);
    return tmpSnapshotSrcDir;
  }

  /** Creates a snapshot zip with the specified config and returns the path to that zip. */
  public static Path createSingleFileSnapshotZip(
      String snapshot, String fileName, String content, File folder) {
    Path snapshotZipPath = folder.toPath().resolve(snapshot + ".zip");
    try (FileOutputStream fos = new FileOutputStream(snapshotZipPath.toFile());
        ZipOutputStream zos = new ZipOutputStream(fos)) {
      String entryName =
          String.format("%s/%s/%s", snapshot, BfConsts.RELPATH_CONFIGURATIONS_DIR, fileName);
      zos.putNextEntry(new ZipEntry(entryName));
      zos.write(content.getBytes(StandardCharsets.UTF_8));
      zos.closeEntry();
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
    return snapshotZipPath;
  }

  public static void setupQuestionAndAnswer(
      String network, String snapshot, String questionName, @Nullable Answer answer)
      throws IOException {
    setupQuestionAndAnswer(network, snapshot, questionName, answer, null);
  }

  /** Setup question and optionally answer on specified network and snapshot */
  public static void setupQuestionAndAnswer(
      String network,
      String snapshot,
      String questionName,
      @Nullable Answer answer,
      @Nullable String referenceSnapshot)
      throws IOException {
    WorkMgr manager = Main.getWorkMgr();
    IdManager idManager = manager.getIdManager();
    StorageProvider storage = manager.getStorage();
    Question question = new TestQuestion();
    NetworkId networkId = idManager.getNetworkId(network).get();
    SnapshotId snapshotId = idManager.getSnapshotId(snapshot, networkId).get();

    idManager.assignQuestion(questionName, networkId, idManager.generateQuestionId());
    QuestionId questionId = idManager.getQuestionId(questionName, networkId).get();
    storage.storeQuestion(BatfishObjectMapper.writeString(question), networkId, questionId);

    // Setup answer iff one was passed in
    if (answer != null) {
      SnapshotId referenceSnapshotId =
          referenceSnapshot == null
              ? null
              : idManager.getSnapshotId(referenceSnapshot, networkId).get();
      AnswerId answerId =
          idManager.getAnswerId(
              networkId,
              snapshotId,
              questionId,
              DEFAULT_NETWORK_NODE_ROLES_ID,
              referenceSnapshotId);
      String answerStr = BatfishObjectMapper.writeString(answer);
      AnswerMetadata answerMetadata =
          AnswerMetadataUtil.computeAnswerMetadata(answer, Main.getLogger());
      storage.storeAnswer(networkId, snapshotId, answerStr, answerId);
      storage.storeAnswerMetadata(networkId, snapshotId, answerMetadata, answerId);
    }
  }

  /** A {@link WorkExecutor} that cannot run work, and records what it is told to forget. */
  public static final class TestWorkExecutor implements WorkExecutor {
    final List<NetworkId> _forgottenNetworks = new ArrayList<>();
    final List<NetworkSnapshot> _forgottenSnapshots = new ArrayList<>();

    @Override
    public SubmissionResult submit(QueuedWork work) {
      throw new UnsupportedOperationException();
    }

    @Override
    public void forgetNetwork(NetworkId network) {
      _forgottenNetworks.add(network);
    }

    @Override
    public void forgetSnapshot(NetworkSnapshot snapshot) {
      _forgottenSnapshots.add(snapshot);
    }
  }
}
