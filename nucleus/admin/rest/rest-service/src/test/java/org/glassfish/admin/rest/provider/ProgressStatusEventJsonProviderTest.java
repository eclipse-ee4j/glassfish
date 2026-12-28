/*
 * Copyright (c) 2026 Contributors to the Eclipse Foundation
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0, which is available at
 * http://www.eclipse.org/legal/epl-2.0.
 *
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the
 * Eclipse Public License v. 2.0 are satisfied: GNU General Public License,
 * version 2 with the GNU Classpath Exception, which is available at
 * https://www.gnu.org/software/classpath/license.html.
 *
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 */

package org.glassfish.admin.rest.provider;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import org.glassfish.api.admin.progress.ProgressStatusEvent;
import org.glassfish.api.admin.progress.ProgressStatusEventComplete;
import org.glassfish.api.admin.progress.ProgressStatusEventCreateChild;
import org.glassfish.api.admin.progress.ProgressStatusEventProgress;
import org.glassfish.api.admin.progress.ProgressStatusEventSet;
import org.junit.jupiter.api.Test;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ProgressStatusEventJsonProviderTest {

    @Test
    void eventWireFormat() throws IOException {
        checkEvent(new ProgressStatusEventSet("a", 10, null), "\"set\":{\"total-step-count\":10}");
        checkEvent(new ProgressStatusEventProgress("a", 2, "caf\u00e9", true),
                "\"progres\":{\"steps\":2,\"message\":\"caf\u00e9\",\"spinner\":true}");
        checkEvent(new ProgressStatusEventProgress("a", 1, null, false), "\"progres\":{\"steps\":1}");
        checkEvent(new ProgressStatusEventComplete("a", null), "\"complete\":{}");
        checkEvent(new ProgressStatusEventCreateChild("a", "child", "b", 3, 5),
                "\"create-child\":{\"id\":\"b\",\"allocated-steps\":3,\"total-step-count\":5,\"name\":\"child\"}");
    }

    private void checkEvent(ProgressStatusEvent event, String body) throws IOException {
        String json = "{\"progress-status-event\":{\"id\":\"a\"," + body + "}}";
        assertEquals(json, write(event));
    }

    private String write(ProgressStatusEvent event) throws IOException {
        var output = new ByteArrayOutputStream();
        new ProgressStatusEventJsonProvider().writeTo(event, event.getClass(), null, null, null, null, output);
        return output.toString(UTF_8);
    }
}
