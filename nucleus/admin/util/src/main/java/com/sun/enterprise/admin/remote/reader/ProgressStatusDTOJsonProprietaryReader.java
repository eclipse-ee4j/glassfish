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
import jakarta.json.stream.JsonParser;
import jakarta.json.stream.JsonParser.Event;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;

import org.glassfish.api.admin.progress.ProgressStatusDTO;
import org.glassfish.api.admin.progress.ProgressStatusDTO.ChildProgressStatusDTO;

/**
 *
 * @author mmares
 */
public final class ProgressStatusDTOJsonProprietaryReader implements ProprietaryReader<ProgressStatusDTO> {

    @Override
    public boolean isReadable(Class<?> type, String mimetype) {
        return type.isAssignableFrom(ProgressStatusDTO.class);
    }

    public ProgressStatusDTO readFrom(final HttpURLConnection urlConnection) throws IOException {
        return readFrom(urlConnection.getInputStream(), urlConnection.getContentType());
    }

    @Override
    public ProgressStatusDTO readFrom(final InputStream is, final String contentType) throws IOException {
        try (JsonParser parser = Json.createParser(is)) {
            if (!parser.hasNext() || parser.next() != Event.START_OBJECT || parser.next() != Event.KEY_NAME
                    || !"progress-status".equals(parser.getString()) || parser.next() != Event.START_OBJECT) {
                throw new IOException("Expected progress-status object");
            }
            return readChildProgressStatus(parser).getProgressStatus();
        } catch (JsonException | IllegalStateException | ArithmeticException ex) {
            throw new IOException("Invalid progress-status", ex);
        }
    }

    private static ChildProgressStatusDTO readChildProgressStatus(JsonParser parser) throws IOException {
        ProgressStatusDTO status = new ProgressStatusDTO();
        int allocatedSteps = 0;
        while (parser.next() != Event.END_OBJECT) {
            String key = parser.getString();
            Event value = parser.next();
            switch (key) {
                case "name" -> status.setName(value == Event.VALUE_NULL ? null : parser.getString());
                case "id" -> status.setId(value == Event.VALUE_NULL ? null : parser.getString());
                case "total-step-count" -> status.setTotalStepCount(parser.getInt());
                case "current-step-count" -> status.setCurrentStepCount(parser.getInt());
                case "complete" -> {
                    if (value != Event.VALUE_TRUE && value != Event.VALUE_FALSE) {
                        throw new IOException("Expected boolean completion flag");
                    }
                    status.setCompleted(value == Event.VALUE_TRUE);
                }
                case "allocated-steps" -> allocatedSteps = parser.getInt();
                case "children" -> {
                    if (value != Event.START_ARRAY) {
                        throw new IOException("Expected children array");
                    }
                    Event child;
                    while ((child = parser.next()) != Event.END_ARRAY) {
                        if (child == Event.START_OBJECT) {
                            status.getChildren().add(readChildProgressStatus(parser));
                        } else if (child == Event.START_ARRAY) {
                            parser.skipArray();
                        }
                    }
                }
                default -> {
                    if (value == Event.START_OBJECT) {
                        parser.skipObject();
                    } else if (value == Event.START_ARRAY) {
                        parser.skipArray();
                    }
                }
            }
        }
        return new ChildProgressStatusDTO(allocatedSteps, status);
    }
}
