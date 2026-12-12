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
package org.glassfish.main.test.app.web.session;

import java.io.File;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.util.List;

import org.glassfish.main.itest.tools.GlassFishTestEnvironment;
import org.glassfish.main.itest.tools.asadmin.Asadmin;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.exporter.ZipExporter;
import org.jboss.shrinkwrap.api.spec.WebArchive;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.glassfish.main.itest.tools.asadmin.AsadminResultMatcher.asadminOK;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The attributes of {@code SessionCookieConfig}, whether set by the {@code <attribute>} of {@code <cookie-config>} in
 * web.xml or by {@code SessionCookieConfig.setAttribute()}, end up in the session cookie, and a standard attribute
 * appears only once.
 */
public class SessionCookieAttributesTest {

    private static final String APP_NAME = SessionCookieAttributesTest.class.getSimpleName();

    private static final Asadmin ASADMIN = GlassFishTestEnvironment.getAsadmin();

    private static String sessionCookie;

    @BeforeAll
    static void deployAndGetSessionCookie() throws IOException {
        File war = createDeployment();
        try {
            assertThat(ASADMIN.exec("deploy", "--contextroot", "/" + APP_NAME, "--name", APP_NAME, war.getAbsolutePath()), asadminOK());
        } finally {
            war.delete();
        }

        HttpURLConnection connection = GlassFishTestEnvironment.openConnection(8080, "/" + APP_NAME + "/session");
        try {
            assertEquals(200, connection.getResponseCode());
            List<String> cookies = connection.getHeaderFields().get("Set-Cookie");
            sessionCookie = cookies.stream().filter(cookie -> cookie.startsWith("JSESSIONID=")).findFirst().orElseThrow();
        } finally {
            connection.disconnect();
        }
    }

    @AfterAll
    static void undeploy() {
        assertThat(ASADMIN.exec("undeploy", APP_NAME), asadminOK());
    }

    @Test
    void attributeFromWebXml() {
        assertTrue(sessionCookie.contains("; SameSite=Lax"), sessionCookie);
    }

    @Test
    void attributeFromApi() {
        assertTrue(sessionCookie.contains("; Priority=High"), sessionCookie);
    }

    @Test
    void standardAttributeOnlyOnce() {
        assertEquals(sessionCookie.indexOf("HttpOnly"), sessionCookie.lastIndexOf("HttpOnly"), sessionCookie);
    }

    private static File createDeployment() {
        WebArchive war = ShrinkWrap.create(WebArchive.class, APP_NAME + ".war")
            .addClasses(SessionCookieServlet.class, SessionCookieConfigListener.class)
            .addAsWebInfResource(SessionCookieServlet.class.getPackage(), "web.xml", "web.xml");
        try {
            File tempFile = File.createTempFile(APP_NAME, ".war");
            war.as(ZipExporter.class).exportTo(tempFile, true);
            return tempFile;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot export the deployment", e);
        }
    }
}
