/*
 * Copyright (c) 2022, 2023 Contributors to the Eclipse Foundation
 * Copyright (c) 2013, 2018 Oracle and/or its affiliates. All rights reserved.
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

package com.sun.enterprise.admin.remote.reader;

import jakarta.json.Json;
import jakarta.json.JsonException;
import jakarta.json.JsonObject;
import jakarta.json.stream.JsonParser;
import jakarta.json.stream.JsonParser.Event;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;

import org.glassfish.api.admin.progress.ProgressStatusEvent;
import org.glassfish.api.admin.progress.ProgressStatusEventComplete;
import org.glassfish.api.admin.progress.ProgressStatusEventCreateChild;
import org.glassfish.api.admin.progress.ProgressStatusEventProgress;
import org.glassfish.api.admin.progress.ProgressStatusEventSet;

/**
 * @author mmares
 */
public final class ProgressStatusEventJsonProprietaryReader implements ProprietaryReader<ProgressStatusEvent> {

    @Override
    public boolean isReadable(Class<?> type, String mimetype) {
        return type.isAssignableFrom(ProgressStatusEvent.class);
    }

    public ProgressStatusEvent readFrom(HttpURLConnection urlConnection) throws IOException {
        return readFrom(urlConnection.getInputStream(), urlConnection.getContentType());
    }

    @Override
    public ProgressStatusEvent readFrom(final InputStream is, final String contentType) throws IOException {
        try (JsonParser parser = Json.createParser(is)) {
            if (!parser.hasNext() || parser.next() != Event.START_OBJECT || parser.next() != Event.KEY_NAME
                    || !"progress-status-event".equals(parser.getString()) || parser.next() != Event.START_OBJECT) {
                throw new IOException("Expected progress-status-event object");
            }
            return readProgressStatusEvent(parser);
        } catch (JsonException | IllegalStateException | ClassCastException ex) {
            throw new IOException("Invalid progress-status-event", ex);
        }
    }

    private static ProgressStatusEvent readProgressStatusEvent(JsonParser parser) {
        JsonObject event = parser.getObject();
        String id = event.getString("id", null);
        for (String key : event.keySet()) {
            switch (key) {
                case "set" -> {
                    JsonObject data = event.getJsonObject(key);
                    ProgressStatusEventSet result = new ProgressStatusEventSet(id);
                    if (data.containsKey("total-step-count")) {
                        result.setTotalStepCount(data.getInt("total-step-count"));
                    }
                    if (data.containsKey("current-step-count")) {
                        result.setCurrentStepCount(data.getInt("current-step-count"));
                    }
                    return result;
                }
                case "progres" -> {
                    JsonObject data = event.getJsonObject(key);
                    ProgressStatusEventProgress result = new ProgressStatusEventProgress(id);
                    result.setSteps(data.getInt("steps", 0));
                    result.setMessage(data.getString("message", null));
                    result.setSpinner(data.getBoolean("spinner", false));
                    return result;
                }
                case "complete" -> {
                    ProgressStatusEventComplete result = new ProgressStatusEventComplete(id);
                    result.setMessage(event.getJsonObject(key).getString("message", null));
                    return result;
                }
                case "create-child" -> {
                    JsonObject data = event.getJsonObject(key);
                    ProgressStatusEventCreateChild result = new ProgressStatusEventCreateChild(id);
                    result.setChildId(data.getString("id", null));
                    result.setAllocatedSteps(data.getInt("allocated-steps", 0));
                    result.setTotalSteps(data.getInt("total-step-count", 0));
                    result.setName(data.getString("name", null));
                    return result;
                }
            }
        }
        return null;
    }
}
