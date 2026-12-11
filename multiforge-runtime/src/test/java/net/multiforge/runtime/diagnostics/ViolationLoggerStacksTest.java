/*
 * MultiForge — Copyright (c) 2026 MultiForge authors.
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, version 3.
 * This program is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package net.multiforge.runtime.diagnostics;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ViolationLoggerStacksTest {

    @Test
    void stackCaptureLogsAndNotifiesOncePerLoggedLine() throws Exception {
        boolean previous = ViolationLogger.setStacks(true);
        List<String> seen = new ArrayList<>();
        AutoCloseable sub = ViolationLogger.subscribe(e -> seen.add(e.site()));
        try {
            ViolationLogger.warn("test.stacks.site", "first");
            ViolationLogger.warn("test.stacks.other", "second");
        } finally {
            sub.close();
            ViolationLogger.setStacks(previous);
        }
        assertThat(seen).containsExactly("test.stacks.site", "test.stacks.other");
    }

    @Test
    void theStackCarrierIsNotAnException() {
        assertThat(new ViolationLogger.ViolationStack()).isNotInstanceOf(Exception.class);
        assertThat(new ViolationLogger.ViolationStack().getStackTrace()).isNotEmpty();
    }
}
