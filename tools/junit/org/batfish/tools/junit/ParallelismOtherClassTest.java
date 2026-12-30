package org.batfish.tools.junit;

import org.junit.jupiter.api.Test;

/** The third test method of {@link ParallelismTest}, in a class of its own. */
final class ParallelismOtherClassTest {
  @Test
  void testOtherClass() throws Exception {
    ParallelismTest.awaitOthers();
  }
}
