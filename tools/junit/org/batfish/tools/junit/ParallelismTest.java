package org.batfish.tools.junit;

import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;

/**
 * Tests that {@code junit_tests} with {@code parallelism = 3} runs three test methods at once, two
 * in this class and one in {@link ParallelismOtherClassTest}. Each waits for the other two, so if
 * JUnit ran methods or classes one after another, they would time out.
 */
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
