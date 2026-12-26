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
package org.glassfish.main.test.app.rest.iface;

import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.ClientBuilder;
import jakarta.ws.rs.core.Response;

import java.io.File;
import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.glassfish.main.itest.tools.GlassFishTestEnvironment;
import org.glassfish.main.itest.tools.asadmin.Asadmin;
import org.glassfish.main.itest.tools.asadmin.AsadminResult;
import org.glassfish.main.itest.tools.asadmin.AsadminResultMatcher;
import org.glassfish.main.test.app.rest.iface.client.GreetingResource;
import org.glassfish.main.test.app.rest.iface.orphan.ItemsResource;
import org.glassfish.main.test.app.rest.iface.shared.SharedResource;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.exporter.ZipExporter;
import org.jboss.shrinkwrap.api.spec.WebArchive;
import org.junit.jupiter.api.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Interfaces annotated with {@code @Path} found by the servlet container scanning (MicroProfile REST
 * Client interfaces, API contracts implemented by resources) must not be treated as root resources.
 *
 * @see <a href="https://github.com/eclipse-ee4j/glassfish/issues/26113">#26113</a>
 */
public class RestInterfaceResourceTest {

    private static final Logger LOG = System.getLogger(RestInterfaceResourceTest.class.getName());

    private static final Asadmin ASADMIN = GlassFishTestEnvironment.getAsadmin();

    private static final String EMPTY_RESOURCE_WARNING = "is empty. It has no resource";

    private static final String WAR_SUFFIX = ".war";

    /**
     * Interface and its implementation both declare the same {@code @Path}.
     */
    @Test
    public void interfaceImplementedByResourceWithSamePath() {
        String appName = "RestInterfaceShared";
        long logLinesBefore = deploy(appName, SharedResource.class.getPackage());
        try {
            assertAll(
                () -> assertGet(appName, "shared", 200, "shared-resource"),
                () -> assertNoEmptyResourceWarning(logLinesBefore)
            );
        } finally {
            undeploy(appName);
        }
    }

    /**
     * MicroProfile REST Client interface with the same path as an unrelated resource.
     */
    @Test
    public void restClientInterfaceWithSamePathAsResource() {
        String appName = "RestInterfaceClient";
        long logLinesBefore = deploy(appName, GreetingResource.class.getPackage());
        try {
            assertAll(
                () -> assertGet(appName, "greeting", 200, "greeting-resource"),
                () -> assertNoEmptyResourceWarning(logLinesBefore)
            );
        } finally {
            undeploy(appName);
        }
    }

    /**
     * Interfaces without implementation must not expose any endpoint.
     */
    @Test
    public void interfacesWithoutImplementation() {
        String appName = "RestInterfaceOrphan";
        long logLinesBefore = deploy(appName, ItemsResource.class.getPackage());
        try {
            assertAll(
                () -> assertGet(appName, "items", 200, "items-resource"),
                () -> assertGet(appName, "items/remote", 404, null),
                () -> assertGet(appName, "orphan", 404, null),
                () -> assertNoEmptyResourceWarning(logLinesBefore)
            );
        } finally {
            undeploy(appName);
        }
    }


    private static void assertGet(String appName, String path, int expectedStatus, String expectedEntity) {
        try (Client client = ClientBuilder.newClient()) {
            Response response = client.target("http://localhost:8080/").path(appName).path(path).request().get();
            assertEquals(expectedStatus, response.getStatus(), "HTTP status of " + path);
            if (expectedEntity != null) {
                assertEquals(expectedEntity, response.readEntity(String.class), "Response of " + path);
            }
        }
    }


    /**
     * The resource model of an ignored (non-instantiable) class must not be built or validated,
     * so the "is empty" validation warning must not appear for it. The "cannot be instantiated
     * and will be ignored" warning for the skipped class is expected and allowed.
     *
     * @param logLinesBefore lines logged before the deployment, which may come from previous runs.
     */
    private static void assertNoEmptyResourceWarning(long logLinesBefore) throws IOException {
        List<String> warnings;
        try (var lines = Files.lines(getServerLog())) {
            warnings = lines.skip(logLinesBefore).filter(line -> line.contains(EMPTY_RESOURCE_WARNING)).toList();
        }
        assertThat(warnings, empty());
    }


    private static long countServerLogLines() {
        try (var lines = Files.lines(getServerLog())) {
            return lines.count();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read the server log!", e);
        }
    }


    private static Path getServerLog() {
        return GlassFishTestEnvironment.getDomain1Directory().resolve(Path.of("logs", "server.log"));
    }


    /**
     * @return number of server log lines before the deployment.
     */
    private static long deploy(String appName, Package appPackage) {
        WebArchive war = ShrinkWrap.create(WebArchive.class, appName + WAR_SUFFIX).addPackage(appPackage);
        LOG.log(Level.INFO, war.toString(true));
        File warFile;
        try {
            warFile = File.createTempFile(appName, WAR_SUFFIX);
            war.as(ZipExporter.class).exportTo(warFile, true);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot export the deployment archive!", e);
        }
        try {
            long logLinesBefore = countServerLogLines();
            AsadminResult result = ASADMIN.exec("deploy", "--contextroot", appName, "--name", appName,
                warFile.getAbsolutePath());
            assertThat(result, AsadminResultMatcher.asadminOK());
            return logLinesBefore;
        } finally {
            warFile.delete();
        }
    }


    private static void undeploy(String appName) {
        AsadminResult result = ASADMIN.exec("undeploy", appName);
        assertThat(result, AsadminResultMatcher.asadminOK());
    }
}
