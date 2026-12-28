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

package org.glassfish.admingui.common.util;

import com.sun.net.httpserver.HttpServer;

import jakarta.ws.rs.client.ClientBuilder;
import jakarta.ws.rs.core.MediaType;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;

class RestUtilTest {

    @Test
    void readItemAndCollection() throws IOException {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                String item = "{\"name\":\"server\",\"enabled\":true}";
                String json = exchange.getRequestURI().getPath().equals("/item") ? item : "[" + item + "]";
                byte[] bytes = json.getBytes(UTF_8);
                exchange.getResponseHeaders().set("Content-Type", MediaType.APPLICATION_JSON);
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        server.start();
        try (var client = RestUtil.createClient(ClientBuilder.newBuilder())) {
            var target = client.target("http://127.0.0.1:" + server.getAddress().getPort());
            var item = Map.of("name", "server", "enabled", true);
            assertEquals(item, target.path("item").request(RestUtil.RESPONSE_TYPE).get(Map.class));
            assertEquals(List.of(item), target.path("items").request(RestUtil.RESPONSE_TYPE).get(List.class));
        } finally {
            server.stop(0);
        }
    }
}
