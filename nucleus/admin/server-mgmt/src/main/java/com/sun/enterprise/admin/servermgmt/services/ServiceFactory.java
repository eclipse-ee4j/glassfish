/*
 * Copyright (c) 2022, 2025 Contributors to the Eclipse Foundation.
 * Copyright (c) 1997, 2018 Oracle and/or its affiliates. All rights reserved.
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

package com.sun.enterprise.admin.servermgmt.services;

import com.sun.enterprise.util.OS;
import com.sun.enterprise.util.io.ServerDirs;

import java.nio.file.Files;
import java.nio.file.Path;

public final class ServiceFactory {

    public static Service getService(ServerDirs dirs, AppserverServiceType type) {
        // the order matters!
        if (OS.isLinux()) {
            if (Files.isDirectory(Path.of("/run/systemd/system"))) {
                return new SystemdService(dirs, type);
            }
            return new LinuxService(dirs, type);
        }
        if (WindowsService.apropos()) {
            return new WindowsService(dirs, type);
        }
        throw new RuntimeException(Strings.get("noSuitableServiceImplementation"));
    }

}
