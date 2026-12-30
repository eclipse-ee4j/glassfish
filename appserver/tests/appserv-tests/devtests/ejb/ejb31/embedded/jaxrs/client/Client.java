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

package com.acme;

import org.glassfish.tests.ejb.sample.Simple;
import embedded.util.ZipUtil;

import jakarta.ejb.*;
import jakarta.ejb.embeddable.EJBContainer;
import javax.naming.Context;
import javax.naming.NamingException;
import java.io.*;
import java.net.*;
import java.util.*;

import com.sun.ejte.ccl.reporter.SimpleReporterAdapter;
import org.glassfish.embeddable.GlassFish;
import org.glassfish.embeddable.GlassFishProperties;
import org.glassfish.embeddable.GlassFishRuntime;

public class Client {

    private static SimpleReporterAdapter stat =
        new SimpleReporterAdapter("appserv-tests");

    private static String appName;
    private static String type = "xxx";

    public static void main(String[] s) {
        appName = s[0];
        type = s[2];
        stat.addDescription(appName);
        Client t = new Client();
        if (s[1].equals("ejb")) {
            try {
                System.out.println("Running test via EJB....");
                t.testEJB(s);
            } catch (Exception e) {
                e.printStackTrace();
            }
        } else if (s[1].equals("rest")) {
            try {
                System.out.println("Running test via REST....");
                t.testREST(s);
            } catch (Exception e) {
                e.printStackTrace();
            }
        } else {
            System.out.println("WRONG TEST TYPE: " + s[1]);
        }

        stat.printSummary(appName + "-" + type);
    }

    private void testEJB(String[] args) {

        boolean pass = true;
        EJBContainer c = null;
        try {
           c = EJBContainer.createEJBContainer();
            Context ic = c.getContext();
            System.out.println("Looking up EJB...");
            Simple ejb = (Simple) ic.lookup("java:global/sample/SimpleEjb!org.glassfish.tests.ejb.sample.Simple");
            System.out.println("Invoking EJB...");
            System.out.println("EJB said: " + ejb.saySomething());
            System.out.println("JPA call returned: " + ejb.testJPA());

        } catch (Exception e) {
            pass = false;
            System.out.println("ERROR calling EJB:");
            e.printStackTrace();
            System.out.println("Saving temp instance dir...");
            ZipUtil.zipInstanceDirectory(appName + "-" + type);

        } finally {
            if (c != null) {
                try {
                    c.close();
                } catch (Exception e) {
                    pass = false;
                    System.out.println("ERROR Closing container:");
                    e.printStackTrace();
                }
            }
        }
        stat.addStatus("EJB embedded " + appName + " EJB", (pass)? stat.PASS : stat.FAIL);
        System.out.println("..........FINISHED test");
    }

    private void testREST(String[] args) {

        boolean pass = true;
        GlassFish glassfish = null;
        try {
            int port = Integer.parseInt(args[4]);
            GlassFishProperties properties = new GlassFishProperties();
            properties.setPort("http-listener", port);
            glassfish = GlassFishRuntime.bootstrap().newGlassFish(properties);
            glassfish.start();
            String contextRoot = appName + "-web";
            glassfish.getDeployer().deploy(new File(args[3]), "--contextroot=" + contextRoot);

            String endpoint = "http://localhost:" + port + "/" + contextRoot + "/test/";
            System.out.println("Testing EJB via REST...");
            System.out.println("EJB said: " + testResourceAtUrl(URI.create(endpoint + "simple").toURL()));
            System.out.println("JPA call returned: " + testResourceAtUrl(URI.create(endpoint + "jpa").toURL()));

        } catch (Exception e) {
            pass = false;
            System.out.println("ERROR calling EJB:");
            e.printStackTrace();
        } finally {
            if (glassfish != null) {
                try {
                    glassfish.dispose();
                } catch (Exception e) {
                    pass = false;
                    System.out.println("ERROR Closing container:");
                    e.printStackTrace();
                }
            }
        }
        stat.addStatus("EJB embedded " + appName + " EJB", (pass)? stat.PASS : stat.FAIL);
        System.out.println("..........FINISHED test");
    }

    private static String testResourceAtUrl(URL url) throws Exception {

        try {
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();

            connection.setRequestMethod("GET");
            connection.connect();

            InputStream inputStream = connection.getInputStream();

            BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream));
            String firstLineOfText = reader.readLine();//1 line is enough
            System.out.println("Read: " + firstLineOfText);

            connection.disconnect();
            return firstLineOfText;

        } catch (Exception e) {
            e.printStackTrace();
        }

        throw new Exception("could not establish connection to " + url.toExternalForm());
    }

}
