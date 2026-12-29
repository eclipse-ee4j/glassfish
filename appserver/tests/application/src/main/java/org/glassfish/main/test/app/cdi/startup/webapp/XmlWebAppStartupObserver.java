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

package org.glassfish.main.test.app.cdi.startup.webapp;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.Startup;

import org.glassfish.main.test.app.cdi.startup.lib.XmlLibraryStartupObserver;

/**
 * Observes {@link Startup} from {@code WEB-INF/classes}, the same lookup as {@link XmlLibraryStartupObserver}.
 */
@ApplicationScoped
public class XmlWebAppStartupObserver {

    private volatile String status = "Startup event not observed";

    void onStartup(@Observes Startup event) {
        status = XmlLibraryStartupObserver.lookupDataSource();
    }

    public String getStatus() {
        return status;
    }
}