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
package com.sun.enterprise.server.logging.logviewer.backend;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Tests the log file name validation used by {@link LogFilter} and
 * {@link LogFilterForInstance} to prevent path traversal (FISH-14151).
 */
public class LogFilterFileNameTest {

    @TempDir
    Path temporaryFolder;

    private File logsDir;
    private File configDir;

    @BeforeEach
    void setUp() throws IOException {
        File domainDir = new File(temporaryFolder.toFile(), "domain1");
        logsDir = new File(domainDir, "logs");
        configDir = new File(domainDir, "config");
        logsDir.mkdirs();
        configDir.mkdirs();
        new File(logsDir, "server.log").createNewFile();
        new File(logsDir, "server.log_2026-11-10T10-00-00").createNewFile();
        new File(configDir, "domain.xml").createNewFile();
    }

    @Test
    void sanitizeAcceptsBareFileNames() {
        assertEquals("server.log", LogFilter.sanitizeLogFileName("server.log"));
        assertEquals("server.log", LogFilter.sanitizeLogFileName("  server.log  "));
        assertEquals("server.log_2026-11-10T10-00-00",
                LogFilter.sanitizeLogFileName("server.log_2026-11-10T10-00-00"));
        assertEquals("..server.log", LogFilter.sanitizeLogFileName("..server.log"));
    }

    @Test
    void sanitizeRejectsUnsafeNames() {
        assertNull(LogFilter.sanitizeLogFileName(null));
        assertNull(LogFilter.sanitizeLogFileName(""));
        assertNull(LogFilter.sanitizeLogFileName("   "));
        assertNull(LogFilter.sanitizeLogFileName("."));
        assertNull(LogFilter.sanitizeLogFileName(".."));
        assertNull(LogFilter.sanitizeLogFileName("../config/domain.xml"));
        assertNull(LogFilter.sanitizeLogFileName("..\\config\\domain.xml"));
        assertNull(LogFilter.sanitizeLogFileName("/etc/passwd"));
        assertNull(LogFilter.sanitizeLogFileName("C:\\Windows\\win.ini"));
        assertNull(LogFilter.sanitizeLogFileName("../../../../../../etc/passwd"));
        assertNull(LogFilter.sanitizeLogFileName("${com.sun.aas.instanceRoot}/logs/server.log"));
        assertNull(LogFilter.sanitizeLogFileName("server.log\0.txt"));
    }

    @Test
    void resolveReturnsFileInsideLogDirectory() throws IOException {
        assertEquals(new File(logsDir, "server.log").getCanonicalFile(),
                LogFilter.resolveLogFileInDirectory(logsDir, "server.log"));
        assertEquals(new File(logsDir, "server.log_2026-11-10T10-00-00").getCanonicalFile(),
                LogFilter.resolveLogFileInDirectory(logsDir, "server.log_2026-11-10T10-00-00"));
    }

    @Test
    void resolveRejectsTraversal() {
        assertNull(LogFilter.resolveLogFileInDirectory(logsDir, "../config/domain.xml"));
        assertNull(LogFilter.resolveLogFileInDirectory(logsDir, "../../../../../../../../etc/passwd"));
        assertNull(LogFilter.resolveLogFileInDirectory(logsDir, new File(configDir, "domain.xml").getAbsolutePath()));
        assertNull(LogFilter.resolveLogFileInDirectory(logsDir, ".."));
        assertNull(LogFilter.resolveLogFileInDirectory(logsDir, null));
        assertNull(LogFilter.resolveLogFileInDirectory(null, "server.log"));
    }

    @Test
    void resolveRejectsSymlinkEscapingLogDirectory() throws IOException {
        Path link = new File(logsDir, "evil.log").toPath();
        boolean created;
        try {
            Files.createSymbolicLink(link, new File(configDir, "domain.xml").toPath());
            created = true;
        } catch (UnsupportedOperationException | IOException e) {
            created = false;
        }
        assumeTrue(created, "Symbolic links not supported on this platform");
        assertNull(LogFilter.resolveLogFileInDirectory(logsDir, "evil.log"));
    }
}
