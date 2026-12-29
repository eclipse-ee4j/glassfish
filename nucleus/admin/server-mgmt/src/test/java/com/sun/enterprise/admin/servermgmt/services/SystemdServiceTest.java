/*
 * Copyright (c) 2026 Contributors to the Eclipse Foundation.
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

import com.sun.enterprise.util.io.ServerDirs;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SystemdServiceTest {

    @TempDir
    Path root;

    private final List<String> commands = new ArrayList<>();

    private SystemdService service(AppserverServiceType type) throws IOException {
        ServerDirs dirs = new ServerDirs(Files.createDirectories(root.resolve("nodes/node one/server1")).toFile());
        SystemdService service = new SystemdService(dirs, type, root, args -> commands.add(String.join(" ", args)));
        service.info.serviceName = "example";
        service.info.osUser = "root";
        service.info.asadminScript = root.resolve("glass fish$%/asadmin").toFile();
        service.initializeInternal();
        return service;
    }

    @Test
    void installReplaceAndRemove() throws IOException {
        SystemdService service = service(AppserverServiceType.Domain);
        service.createServiceInternal();
        Path unit = root.resolve("glassfish-example.service");
        String text = Files.readString(unit);
        assertTrue(text.contains("Type=forking\nPIDFile=" + service.getServerDirs().getPidFile() + "\nUser=root\n"));
        assertTrue(text.contains("glass fish$$%%"));
        assertTrue(text.contains(" start-domain --domaindir \""));
        assertTrue(text.contains(" stop-domain --domaindir \""));
        assertThrows(IllegalStateException.class, service::createServiceInternal);
        service.info.force = true;
        service.info.serviceUser = "glassfish";
        service.createServiceInternal();
        assertTrue(Files.readString(unit).contains("User=glassfish\n"));
        service.deleteServiceInternal();
        assertFalse(Files.exists(unit));
        assertEquals(List.of("daemon-reload", "enable glassfish-example.service",
            "daemon-reload", "enable glassfish-example.service",
            "disable --now glassfish-example.service", "daemon-reload"), commands);
    }

    @Test
    void instanceWithCredentials() throws IOException {
        SystemdService service = service(AppserverServiceType.Instance);
        service.info.passwordFile = root.resolve("admin password").toFile();
        service.info.appserverUser = "admin";
        String text = service.renderUnit();
        assertTrue(text.contains("--user \"admin\" --passwordfile \""));
        assertTrue(text.contains("admin password\" start-local-instance --nodedir "));
        assertTrue(text.contains("stop-local-instance --nodedir "));
        assertTrue(text.contains("--node \"node one\" \"server1\""));
    }

    @Test
    void dryRunDoesNotInstall() throws IOException {
        SystemdService service = service(AppserverServiceType.Domain);
        service.info.dryRun = true;
        service.createServiceInternal();
        assertFalse(Files.exists(root.resolve("glassfish-example.service")));
        assertTrue(commands.isEmpty());
    }

    @Test
    void rejectInvalidInput() throws IOException {
        SystemdService service = service(AppserverServiceType.Domain);
        service.info.serviceName = "../other";
        assertThrows(IllegalArgumentException.class, service::initializeInternal);
        service.info.serviceUser = "user\nExecStart=/bin/false";
        assertThrows(IllegalArgumentException.class, service::renderUnit);
    }
}
