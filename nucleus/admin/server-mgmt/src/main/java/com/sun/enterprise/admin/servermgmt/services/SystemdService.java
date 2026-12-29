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

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Consumer;

final class SystemdService extends ServiceAdapter {

    private final Path directory;
    private final Consumer<String[]> systemctl;
    private Path unit;

    SystemdService(ServerDirs dirs, AppserverServiceType type) {
        this(dirs, type, Path.of("/etc/systemd/system"), SystemdService::runSystemctl);
    }

    SystemdService(ServerDirs dirs, AppserverServiceType type, Path directory, Consumer<String[]> systemctl) {
        super(dirs, type);
        this.directory = directory;
        this.systemctl = systemctl;
    }

    @Override
    public void initializeInternal() {
        if (!info.serviceName.matches("[A-Za-z0-9_.-]+")) {
            throw new IllegalArgumentException(Strings.get("systemd.invalidName", info.serviceName));
        }
        unit = directory.resolve("glassfish-" + info.serviceName + ".service");
    }

    @Override
    public String getLocationArgsStart() {
        ServerDirs dirs = getServerDirs();
        if (isDomain()) {
            return "--domaindir " + argument(dirs.getServerParentDir().getPath());
        }
        return "--nodedir " + argument(dirs.getServerGrandParentDir().getPath())
            + " --node " + argument(dirs.getServerParentDir().getName());
    }

    @Override
    public String getLocationArgsStop() {
        return getLocationArgsStart();
    }

    private static String literal(String value) {
        if (value.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException(Strings.get("systemd.control"));
        }
        return value.replace("%", "%%");
    }

    private static String argument(String value) {
        return "\"" + literal(value).replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "$$") + "\"";
    }

    private String command(String action) {
        String credentials = "";
        if (info.passwordFile != null) {
            if (info.appserverUser != null && !info.appserverUser.isEmpty()) {
                credentials = " --user " + argument(info.appserverUser);
            }
            credentials += " --passwordfile " + argument(info.passwordFile.getPath());
        }
        return argument(info.asadminScript.getPath()) + credentials + " " + action + " "
            + getLocationArgsStart() + " " + argument(getServerDirs().getServerName());
    }

    String renderUnit() {
        String user = info.serviceUser == null ? info.osUser : info.serviceUser;
        if (!user.matches("[A-Za-z0-9_.-]+\\$?")) {
            throw new IllegalArgumentException(Strings.get("systemd.invalidUser", user));
        }
        return """
            [Unit]
            Description=Eclipse GlassFish - %s
            Wants=network-online.target
            After=network-online.target

            [Service]
            Type=forking
            PIDFile=%s
            User=%s
            ExecStart=%s
            ExecStop=%s
            TimeoutStartSec=300
            Restart=on-failure

            [Install]
            WantedBy=multi-user.target
            """.formatted(literal(getServerDirs().getServerName()), literal(getServerDirs().getPidFile().getPath()),
                user, command(info.type.startCommand()), command(info.type.stopCommand()));
    }

    @Override
    public void createServiceInternal() {
        String content = renderUnit();
        if (Files.exists(unit, LinkOption.NOFOLLOW_LINKS) && !info.force) {
            throw new IllegalStateException(Strings.get("systemd.exists", unit));
        }
        if (info.dryRun) {
            dryRun(unit + "\n" + content);
            return;
        }
        try {
            Path temp = Files.createTempFile(directory, ".glassfish-", ".tmp");
            try {
                Files.writeString(temp, content);
                if (info.force) {
                    Files.move(temp, unit, StandardCopyOption.REPLACE_EXISTING);
                } else {
                    Files.move(temp, unit);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
            systemctl.accept(new String[] {"daemon-reload"});
            systemctl.accept(new String[] {"enable", unit.getFileName().toString()});
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void deleteServiceInternal() {
        if (!Files.isRegularFile(unit, LinkOption.NOFOLLOW_LINKS)) {
            throw new IllegalStateException(Strings.get("not_installed"));
        }
        if (info.dryRun) {
            dryRun(unit.toString());
            return;
        }
        systemctl.accept(new String[] {"disable", "--now", unit.getFileName().toString()});
        try {
            Files.delete(unit);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        systemctl.accept(new String[] {"daemon-reload"});
    }

    private static void runSystemctl(String[] args) {
        ProcessBuilder builder = new ProcessBuilder("systemctl");
        builder.command().addAll(java.util.List.of(args));
        try {
            int status = builder.inheritIO().start().waitFor();
            if (status != 0) {
                throw new IllegalStateException(Strings.get("systemd.failed", String.join(" ", builder.command()), status));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @Override
    public String getSuccessMessage() {
        return info.dryRun ? Strings.get("dryrun") : Strings.get("systemd.created", unit, unit.getFileName());
    }

    @Override
    public void writeReadmeFile(String message) {
        if (!info.dryRun) {
            ServicesUtils.appendTextToFile(new File(getServerDirs().getServerDir(), Constants.README), message);
        }
    }
}
