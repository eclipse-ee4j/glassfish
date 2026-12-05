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

package org.glassfish.main.test.app.cdi.adv.lib;

import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.spi.AfterDeploymentValidation;
import jakarta.enterprise.inject.spi.BeanManager;
import jakarta.enterprise.inject.spi.Extension;
import jakarta.enterprise.inject.spi.ProcessAnnotatedType;

import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;

/**
 * Reproduces the CDI module from issue #26337: an extension packaged as a library
 * observes {@link AfterDeploymentValidation} - the only kind of observer Weld
 * delivers container lifecycle events to - and resolves the data source that the
 * consuming application defines with {@code @DataSourceDefinition}, both directly
 * via JNDI and via a producer bean with an injected {@code @Resource} field.
 * The results are recorded in static fields so that the status servlet of the
 * application can report them.
 */
public class AdvDsdExtension implements Extension {

    public static final String DATA_SOURCE_NAME = "java:app/jdbc/advObserverDS";

    private static volatile String jndiStatus = "AfterDeploymentValidation not observed";
    private static volatile String instanceStatus = "AfterDeploymentValidation not observed";

    // the BeanManager of the archive that hosts the application bean; the one passed
    // to the AfterDeploymentValidation observer method does not see application beans.
    // ProcessAnnotatedType is fired per archive with the manager of that archive.
    private volatile BeanManager appBeanManager;

    <T> void captureBeanManager(@Observes ProcessAnnotatedType<T> event, BeanManager beanManager) {
        if (event.getAnnotatedType().getJavaClass().getName()
                .equals("org.glassfish.main.test.app.cdi.adv.webapp.DataSourceProducer")) {
            appBeanManager = beanManager;
        }
    }

    void onAfterDeploymentValidation(@Observes AfterDeploymentValidation event, BeanManager beanManager) {
        jndiStatus = lookupDataSource();
        instanceStatus = resolveProducedDataSource(beanManager);
    }

    public static String getJndiStatus() {
        return jndiStatus;
    }

    public static String getInstanceStatus() {
        return instanceStatus;
    }

    private static String lookupDataSource() {
        try {
            Object dataSource = new InitialContext().lookup(DATA_SOURCE_NAME);
            return dataSource instanceof DataSource ? "OK" : "Not a DataSource: " + dataSource;
        } catch (NamingException e) {
            return e.toString();
        }
    }

    private String resolveProducedDataSource(BeanManager beanManager) {
        try {
            BeanManager bm = appBeanManager != null ? appBeanManager : beanManager;
            Instance<Object> instance = bm.createInstance();
            DataSource dataSource = instance.select(DataSource.class).get();
            if (dataSource == null) {
                return "null";
            }
            // force creation of the normal-scoped delegate: this runs the injected
            // @Resource field injection and the producer method itself
            int loginTimeout = dataSource.getLoginTimeout();
            return "OK:" + dataSource.getClass().getName() + " loginTimeout=" + loginTimeout;
        } catch (Throwable t) {
            Throwable root = t;
            while (root.getCause() != null && root.getCause() != root) {
                root = root.getCause();
            }
            return root.getClass().getSimpleName() + ": " + root.getMessage();
        }
    }
}
