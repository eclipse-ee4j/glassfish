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

package org.glassfish.main.test.app.cdi.adv;

import java.io.File;
import java.io.IOException;
import java.net.HttpURLConnection;

import org.glassfish.common.util.HttpParser;
import org.glassfish.main.itest.tools.GlassFishTestEnvironment;
import org.glassfish.main.itest.tools.asadmin.Asadmin;
import org.glassfish.main.itest.tools.asadmin.AsadminResult;
import org.glassfish.main.test.app.cdi.adv.lib.AdvDsdExtension;
import org.glassfish.main.test.app.cdi.adv.webapp.AdvStatusServlet;
import org.glassfish.main.test.app.cdi.adv.webapp.DataSourceProducer;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.asset.EmptyAsset;
import org.jboss.shrinkwrap.api.exporter.ZipExporter;
import org.jboss.shrinkwrap.api.spec.JavaArchive;
import org.jboss.shrinkwrap.api.spec.WebArchive;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.glassfish.main.itest.tools.GlassFishTestEnvironment.openConnection;
import static org.glassfish.main.itest.tools.asadmin.AsadminResultMatcher.asadminOK;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;

/**
 * The {@code AfterDeploymentValidation} event must not be fired before the resources
 * that the web application defines with {@code @DataSourceDefinition} are bound in
 * JNDI. Reproduces the module/consumer scenario of #26337: a CDI module in
 * {@code WEB-INF/lib} observes the event (as a CDI extension, the only kind of
 * observer Weld delivers container lifecycle events to) and resolves the data source
 * provided by the application, both via JNDI and through a producer bean with an
 * injected {@code @Resource} field. On main the event is fired within the
 * {@code APPLICATION_LOADED} event, before the web module binds its component
 * environment: the JNDI name is not bound and the EE resource injection of the
 * producer bean is silently skipped (no registered component environment), so the
 * field stays {@code null} and the non-dependent producer fails with WELD-000052.
 */
class AfterDeploymentValidationDataSourceTest {

    private static final Asadmin ASADMIN = GlassFishTestEnvironment.getAsadmin();
    private static final String APP_NAME = AfterDeploymentValidationDataSourceTest.class.getSimpleName();

    @BeforeAll
    static void deploy() throws IOException {
        File war = createDeployment();
        try {
            AsadminResult result = ASADMIN.exec("deploy", "--contextroot", "/" + APP_NAME, "--name", APP_NAME,
                war.getAbsolutePath());
            assertThat(result, asadminOK());
        } finally {
            war.delete();
        }
    }

    @AfterAll
    static void undeploy() {
        AsadminResult result = ASADMIN.exec("undeploy", APP_NAME);
        assertThat(result, asadminOK());
    }

    @Test
    void dataSourceAvailableInAdvObserver() throws Exception {
        HttpURLConnection connection = openConnection(8080, "/" + APP_NAME + "/status");
        connection.setRequestMethod("GET");
        try {
            assertThat(connection.getResponseCode(), equalTo(200));
            String response = HttpParser.readResponseInputStream(connection);
            assertThat(response, containsString("advJndi=OK"));
            assertThat(response, containsString("advDs=OK"));
            assertThat(response, containsString("producer=OK"));
        } finally {
            connection.disconnect();
        }
    }

    private static File createDeployment() throws IOException {
        JavaArchive module = ShrinkWrap.create(JavaArchive.class, "adv-dsd-module.jar")
            .addClass(AdvDsdExtension.class)
            .addAsManifestResource(EmptyAsset.INSTANCE, "beans.xml")
            .addAsServiceProvider(jakarta.enterprise.inject.spi.Extension.class, AdvDsdExtension.class);
        WebArchive war = ShrinkWrap.create(WebArchive.class, APP_NAME + ".war")
            .addClasses(AdvStatusServlet.class, DataSourceProducer.class)
            .addAsLibrary(module);
        File warFile = File.createTempFile(APP_NAME, ".war");
        war.as(ZipExporter.class).exportTo(warFile, true);
        return warFile;
    }
}
