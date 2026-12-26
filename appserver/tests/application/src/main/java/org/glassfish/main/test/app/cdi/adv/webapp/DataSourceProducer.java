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

package org.glassfish.main.test.app.cdi.adv.webapp;

import jakarta.annotation.Resource;
import jakarta.annotation.sql.DataSourceDefinition;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;

import java.util.concurrent.atomic.AtomicReference;

import javax.sql.DataSource;

import org.glassfish.main.test.app.cdi.adv.lib.AdvDsdExtension;

/**
 * Reproduces the consumer application from issue #26337: exposes the data source
 * defined with {@code @DataSourceDefinition} via an injected {@code @Resource} field
 * and a producer method. If {@code AfterDeploymentValidation} resolves the produced
 * data source before the module environment is bound, the injected field is
 * {@code null} and the producer fails with WELD-000052.
 */
@DataSourceDefinition(
    name = AdvDsdExtension.DATA_SOURCE_NAME,
    className = "org.apache.derby.jdbc.ClientDataSource",
    serverName = "localhost",
    portNumber = 1527,
    databaseName = "sun-appserv-samples;create=true",
    user = "APP",
    password = "APP")
@ApplicationScoped
public class DataSourceProducer {

    @Resource(lookup = AdvDsdExtension.DATA_SOURCE_NAME)
    private DataSource dataSource;

    private static final AtomicReference<String> lastExpose = new AtomicReference<>("not called");

    @Produces
    @ApplicationScoped
    public DataSource expose() {
        lastExpose.compareAndSet("not called",
            dataSource != null ? "OK" : "null on thread " + Thread.currentThread().getName());
        return dataSource;
    }

    public static String getLastExpose() {
        return lastExpose.get();
    }
}
