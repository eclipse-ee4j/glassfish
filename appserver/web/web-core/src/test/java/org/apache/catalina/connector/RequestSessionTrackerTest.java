/*
 * Copyright (c) 2026 Contributors to the Eclipse Foundation.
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

package org.apache.catalina.connector;

import org.apache.catalina.Context;
import org.apache.catalina.Globals;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.easymock.EasyMock.createNiceMock;
import static org.easymock.EasyMock.replay;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A concurrent request can invalidate the tracked session while the request which created it is being recycled.
 * The {@link SessionTracker} then removes the session cookies, for which it needs the context of the request.
 */
class RequestSessionTrackerTest {

    @Test
    @Timeout(10)
    void contextIsAvailableWhileSessionTrackerIsInUse() throws Exception {
        final Context context = createNiceMock(Context.class);
        replay(context);
        final Request request = new Request();
        request.setContext(null); // Registers the session tracker
        request.context = context;
        final Object sessionTracker = request.getNote(Globals.SESSION_TRACKER);
        final Thread recycler = new Thread(request::recycle);

        synchronized (sessionTracker) {
            recycler.start();
            while (recycler.getState() != Thread.State.BLOCKED) {
                assertTrue(recycler.isAlive());
                Thread.sleep(1);
            }
            assertNotNull(request.getContext());
        }

        recycler.join();
        assertNull(request.getContext());
    }
}
