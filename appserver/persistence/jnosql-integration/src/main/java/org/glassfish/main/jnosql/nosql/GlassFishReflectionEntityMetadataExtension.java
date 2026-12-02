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
package org.glassfish.main.jnosql.nosql;

import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.spi.AfterBeanDiscovery;
import jakarta.enterprise.inject.spi.BeanManager;
import jakarta.enterprise.inject.spi.configurator.BeanConfigurator;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.jnosql.mapping.metadata.GroupEntityMetadata;
import org.eclipse.jnosql.mapping.reflection.spi.ReflectionEntityMetadataExtension;

/**
 * Registered instead of {@link ReflectionEntityMetadataExtension}, to restrict the types of the
 * {@link GroupEntityMetadata} bean it adds.
 *
 * <p>
 * JNoSQL reads the bean attributes from the {@link CDIGroupEntityMetadata} class, so the bean also has
 * type {@code Object}. As it's an alternative with priority {@code APPLICATION}, it is then selected
 * for every injection point of type {@code Object} in every application, such as {@code Instance<?>},
 * over the alternatives of the application.
 *
 * <p>
 * TODO - remove when JNoSQL restricts the types itself
 */
public class GlassFishReflectionEntityMetadataExtension extends ReflectionEntityMetadataExtension {

    @Override
    public void afterBeanDiscovery(@Observes AfterBeanDiscovery afterBeanDiscovery, BeanManager beanManager) {
        List<BeanConfigurator<?>> addedBeans = new ArrayList<>();
        super.afterBeanDiscovery(recordAddedBeans(afterBeanDiscovery, addedBeans), beanManager);

        // The configurators are only turned into beans after this observer method returns,
        // so the types set here replace the ones read from the class
        for (BeanConfigurator<?> addedBean : addedBeans) {
            addedBean.types(GroupEntityMetadata.class, CDIGroupEntityMetadata.class);
        }
    }

    private static AfterBeanDiscovery recordAddedBeans(AfterBeanDiscovery afterBeanDiscovery, List<BeanConfigurator<?>> addedBeans) {
        return (AfterBeanDiscovery) Proxy.newProxyInstance(
            AfterBeanDiscovery.class.getClassLoader(),
            new Class<?>[] {AfterBeanDiscovery.class},
            (proxy, method, args) -> {
                Object result;
                try {
                    result = method.invoke(afterBeanDiscovery, args);
                } catch (InvocationTargetException e) {
                    throw e.getCause();
                }
                if (method.getName().equals("addBean") && method.getParameterCount() == 0) {
                    addedBeans.add((BeanConfigurator<?>) result);
                }
                return result;
            });
    }
}
