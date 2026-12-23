/*
 * Copyright (c) 2025 Contributors to the Eclipse Foundation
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

package org.glassfish.main.test.app.security.jakartasecurity;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.security.enterprise.AuthenticationException;
import jakarta.security.enterprise.AuthenticationStatus;
import jakarta.security.enterprise.authentication.mechanism.http.AutoApplySession;
import jakarta.security.enterprise.authentication.mechanism.http.HttpAuthenticationMechanism;
import jakarta.security.enterprise.authentication.mechanism.http.HttpMessageContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import static java.util.Collections.singleton;

@ApplicationScoped
@AutoApplySession
public class TestAuthenticationMechanism implements HttpAuthenticationMechanism {

    /** The request parameter which lets this mechanism do nothing, via {@link HttpMessageContext#doNothing()}. */
    static final String DO_NOTHING = "doNothing";

    /** The request parameter which lets this mechanism return only {@link AuthenticationStatus#NOT_DONE}. */
    static final String NOT_DONE = "notDone";

    /** The request parameter which lets this mechanism log in only when the application asks for it. */
    static final String ON_DEMAND = "onDemand";

    @Override
    public AuthenticationStatus validateRequest(HttpServletRequest request, HttpServletResponse response, HttpMessageContext httpMessageContext) throws AuthenticationException {

        if (request.getParameter(NOT_DONE) != null) {
            return AuthenticationStatus.NOT_DONE;
        }

        if (request.getParameter(DO_NOTHING) != null
            || request.getParameter(ON_DEMAND) != null && !httpMessageContext.isAuthenticationRequest()) {
            return httpMessageContext.doNothing();
        }

        httpMessageContext.notifyContainerAboutLogin(
            new CustomPrincipal("admin" + System.currentTimeMillis()),
            singleton("admin"));

        return AuthenticationStatus.SUCCESS;
    }

}
