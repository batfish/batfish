package org.batfish.tools.junit;

import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

/**
 * Tests that {@code junit_tests} with {@code parallelism = 3} runs three test methods at once: the
 * two in this class, because of its {@link Execution} annotation, and the one in {@link
 * ParallelismOtherClassTest}, because classes run concurrently. Each waits for the other two, so if
 * JUnit ran these methods or these classes one after another, they would time out.
 */
@Execution(ExecutionMode.CONCURRENT)
final class ParallelismTest {
  private static final CyclicBarrier ALL_RUNNING = new CyclicBarrier(3);

  static void awaitOthers() throws InterruptedException, BrokenBarrierException, TimeoutException {
    ALL_RUNNING.await(30, TimeUnit.SECONDS);
  }

  @Test
  void testFirstMethod() throws Exception {
    awaitOthers();
  }

  @Test
  void testSecondMethod() throws Exception {
    awaitOthers();
  }
}
