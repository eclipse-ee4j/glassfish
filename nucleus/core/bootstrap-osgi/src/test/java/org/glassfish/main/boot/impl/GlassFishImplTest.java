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

package org.glassfish.main.boot.impl;

import com.sun.enterprise.module.bootstrap.ModuleStartup;
import com.sun.enterprise.module.bootstrap.StartupContext;

import org.glassfish.embeddable.GlassFishException;
import org.glassfish.hk2.api.ServiceLocator;
import org.glassfish.hk2.api.ServiceLocatorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.glassfish.embeddable.GlassFish.Status.STARTED;
import static org.glassfish.embeddable.GlassFish.Status.STOPPED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GlassFishImplTest {

    private ServiceLocator serviceLocator;

    @BeforeEach
    void createServiceLocator() {
        serviceLocator = ServiceLocatorFactory.getInstance().create(null);
    }

    @AfterEach
    void destroyServiceLocator() {
        ServiceLocatorFactory.getInstance().destroy(serviceLocator);
    }

    @Test
    void failedStartThrowsAndLeavesGlassFishStopped() throws Exception {
        final IllegalStateException failure = new IllegalStateException("The server failed to start, and was stopped.");
        final GlassFishImpl glassFish = new GlassFishImpl(new TestKernel(failure), serviceLocator);

        GlassFishException e = assertThrows(GlassFishException.class, glassFish::start);

        assertSame(failure, e.getCause());
        assertEquals(failure.getMessage(), e.getMessage());
        assertEquals(STOPPED, glassFish.getStatus());
    }

    @Test
    void startAfterFailedStart() throws Exception {
        final TestKernel kernel = new TestKernel(new IllegalStateException("The server failed to start, and was stopped."));
        final GlassFishImpl glassFish = new GlassFishImpl(kernel, serviceLocator);
        assertThrows(GlassFishException.class, glassFish::start);

        kernel.failure = null;
        glassFish.start();

        assertEquals(STARTED, glassFish.getStatus());
    }

    private static class TestKernel implements ModuleStartup {

        private RuntimeException failure;

        TestKernel(RuntimeException failure) {
            this.failure = failure;
        }

        @Override
        public void setStartupContext(StartupContext context) {
        }

        @Override
        public void start() {
            if (failure != null) {
                throw failure;
            }
        }

        @Override
        public void stop() {
        }
    }
}
