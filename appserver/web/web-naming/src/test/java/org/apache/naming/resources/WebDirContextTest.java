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

package org.apache.naming.resources;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;

import javax.naming.Binding;
import javax.naming.NamingEnumeration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static java.util.zip.ZipFile.OPEN_READ;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebDirContextTest {

    private static final int LARGE_ASSET_BYTES = 600 * 1024;
    private static final String META_INF_RESOURCES = "META-INF/resources";
    private static final String LARGE_PATH = "/webjars/app/large.js";
    private static final String SMALL_PATH = "/webjars/app/small.js";
    private static final String HEX_PATTERN = "0123456789abcdef";
    private static final String SMALL_JS_CONTENT = "console.log('ok');";
    private static final String JAR_EXTENSION = ".jar";
    private static final AtomicInteger JAR_SEQUENCE = new AtomicInteger();

    @TempDir
    private Path tempDir;

    private TestJarProvider jarProvider;

    @AfterEach
    void closeJars() throws IOException {
        if (jarProvider != null) {
            jarProvider.closeAll();
        }
    }

    @Test
    void proxyDirContextRevalidatesLargeJarResourceAfterJarClose() throws Exception {
        byte[] largePayload = repeatedBytes(HEX_PATTERN, LARGE_ASSET_BYTES);
        byte[] smallPayload = SMALL_JS_CONTENT.getBytes(StandardCharsets.UTF_8);
        Path jarPath = createWebJar(largePayload, smallPayload);

        jarProvider = new TestJarProvider(jarPath);
        WebDirContext webDirContext = new WebDirContext();
        webDirContext.setDocBase(Files.createDirectory(tempDir.resolve("docbase")).toString());
        webDirContext.setJarFileResourcesProvider(jarProvider);
        ProxyDirContext proxyDirContext = new ProxyDirContext(new Hashtable<>(), webDirContext);

        CacheEntry initialEntry = proxyDirContext.lookupCache(LARGE_PATH);
        assertNull(initialEntry.resource.getContent(), "Large resource content should not be buffered");
        assertArrayEquals(largePayload, readAll(initialEntry.resource.streamContent()));
        assertEquals(1, jarProvider.getOpenCount());

        // Simulate idle reaper closing the JarFile handle
        jarProvider.closeAll();

        // Revalidation reopens JARs for attributes, but returns the same CacheEntry
        CacheEntry revalidatedEntry = proxyDirContext.lookupCache(LARGE_PATH);
        assertSame(initialEntry, revalidatedEntry);
        assertArrayEquals(largePayload, readAll(revalidatedEntry.resource.streamContent()));
        assertEquals(2, jarProvider.getOpenCount());

        // Subsequent request uses the refreshed handle without reopening again
        assertArrayEquals(largePayload, readAll(revalidatedEntry.resource.streamContent()));
        assertEquals(2, jarProvider.getOpenCount());
    }

    @Test
    void smallJarResourceServedFromMemoryAfterJarClose() throws Exception {
        byte[] largePayload = repeatedBytes(HEX_PATTERN, LARGE_ASSET_BYTES);
        byte[] smallPayload = SMALL_JS_CONTENT.getBytes(StandardCharsets.UTF_8);
        Path jarPath = createWebJar(largePayload, smallPayload);

        jarProvider = new TestJarProvider(jarPath);
        WebDirContext webDirContext = new WebDirContext();
        webDirContext.setDocBase(Files.createDirectory(tempDir.resolve("docbase-small")).toString());
        webDirContext.setJarFileResourcesProvider(jarProvider);
        ProxyDirContext proxyDirContext = new ProxyDirContext(new Hashtable<>(), webDirContext);

        CacheEntry entry = proxyDirContext.lookupCache(SMALL_PATH);
        assertNotNull(entry.resource.getContent());
        assertArrayEquals(smallPayload, readAll(entry.resource.streamContent()));

        jarProvider.closeAll();
        jarProvider.setReturnNull(true);

        assertArrayEquals(smallPayload, readAll(entry.resource.streamContent()));
    }

    @Test
    void jarResourceFromListSurvivesJarClose() throws Exception {
        byte[] largePayload = repeatedBytes("fedcba9876543210", LARGE_ASSET_BYTES);
        Path jarPath = createWebJar(largePayload, new byte[0]);

        jarProvider = new TestJarProvider(jarPath);
        WebDirContext webDirContext = new WebDirContext();
        webDirContext.setDocBase(Files.createDirectory(tempDir.resolve("docbase-list")).toString());
        webDirContext.setJarFileResourcesProvider(jarProvider);

        Resource largeResource = null;
        NamingEnumeration<Binding> bindings = webDirContext.listBindings("/webjars/app");
        while (bindings.hasMore()) {
            Binding binding = bindings.next();
            if ("large.js".equals(binding.getName())) {
                largeResource = (Resource) binding.getObject();
                break;
            }
        }
        assertNotNull(largeResource);

        jarProvider.closeAll();

        assertArrayEquals(largePayload, readAll(largeResource.streamContent()));
        assertEquals(2, jarProvider.getOpenCount());
    }

    @Test
    void concurrentStreamContentAfterJarClose() throws Exception {
        byte[] largePayload = repeatedBytes("concurrent-payload-", LARGE_ASSET_BYTES);
        Path jarPath = createWebJar(largePayload, new byte[0]);

        jarProvider = new TestJarProvider(jarPath);
        WebDirContext webDirContext = new WebDirContext();
        webDirContext.setDocBase(Files.createDirectory(tempDir.resolve("docbase-conc")).toString());
        webDirContext.setJarFileResourcesProvider(jarProvider);

        Resource resource = (Resource) webDirContext.lookup(LARGE_PATH);
        jarProvider.closeAll();

        int threads = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            List<Callable<byte[]>> tasks = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                tasks.add(() -> readAll(resource.streamContent()));
            }
            List<Future<byte[]>> futures = executor.invokeAll(tasks);
            for (Future<byte[]> future : futures) {
                assertArrayEquals(largePayload, future.get());
            }
            assertEquals(2, jarProvider.getOpenCount());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void throwsWhenProviderIsNullOrReturnsNull() throws Exception {
        byte[] payload = "abc".getBytes(StandardCharsets.UTF_8);
        Path jarPath = createWebJar(payload, payload);

        WebDirContext.JarResource withoutProvider;
        try (JarFile jf = new JarFile(jarPath.toFile(), true, OPEN_READ, Runtime.version())) {
            JarEntry entry = jf.getJarEntry(META_INF_RESOURCES + LARGE_PATH);
            withoutProvider = new WebDirContext.JarResource(jf, entry);
        }

        IllegalStateException nullProviderException =
                assertThrows(IllegalStateException.class, withoutProvider::streamContent);
        assertTrue(nullProviderException.getMessage().contains(jarPath.getFileName().toString()));
        assertTrue(nullProviderException.getMessage().contains(META_INF_RESOURCES + LARGE_PATH));
        assertInstanceOf(IllegalStateException.class, nullProviderException.getCause());

        jarProvider = new TestJarProvider(jarPath);
        WebDirContext webDirContext = new WebDirContext();
        webDirContext.setDocBase(Files.createDirectory(tempDir.resolve("docbase-null")).toString());
        webDirContext.setJarFileResourcesProvider(jarProvider);

        Resource withProvider = (Resource) webDirContext.lookup(LARGE_PATH);
        jarProvider.closeAll();
        jarProvider.setReturnNull(true);

        IllegalStateException unavailableException =
                assertThrows(IllegalStateException.class, withProvider::streamContent);
        assertTrue(unavailableException.getMessage().contains(jarPath.getFileName().toString()));
        assertTrue(unavailableException.getMessage().contains(META_INF_RESOURCES + LARGE_PATH));
        assertInstanceOf(IllegalStateException.class, unavailableException.getCause());
    }

    @Test
    void reopenMatchesOriginalJarWhenDuplicateEntriesExist() throws Exception {
        byte[] payloadOne = repeatedBytes("first-jar-payload-", LARGE_ASSET_BYTES);
        byte[] payloadTwo = repeatedBytes("second-jar-payload-", LARGE_ASSET_BYTES);
        Path jarOne = createWebJar(payloadOne, new byte[0]);
        Path jarTwo = createWebJar(payloadTwo, new byte[0]);

        jarProvider = new TestJarProvider(jarOne, jarTwo);
        WebDirContext webDirContext = new WebDirContext();
        webDirContext.setDocBase(Files.createDirectory(tempDir.resolve("docbase-dup")).toString());
        webDirContext.setJarFileResourcesProvider(jarProvider);

        Resource resource = (Resource) webDirContext.lookup(LARGE_PATH);
        assertArrayEquals(payloadOne, readAll(resource.streamContent()));

        jarProvider.closeAll();
        jarProvider.setReverseOrder(true);

        assertArrayEquals(payloadOne, readAll(resource.streamContent()));
    }

    @Test
    void storedLargeJarEntrySurvivesJarClose() throws Exception {
        byte[] storedPayload = repeatedBytes("stored-entry-payload-", LARGE_ASSET_BYTES);
        Path jarPath = tempDir.resolve("webjar-stored-" + JAR_SEQUENCE.incrementAndGet() + JAR_EXTENSION);
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jarPath))) {
            JarEntry storedEntry = new JarEntry(META_INF_RESOURCES + LARGE_PATH);
            storedEntry.setMethod(ZipEntry.STORED);
            storedEntry.setSize(storedPayload.length);
            storedEntry.setCompressedSize(storedPayload.length);
            CRC32 crc = new CRC32();
            crc.update(storedPayload);
            storedEntry.setCrc(crc.getValue());
            out.putNextEntry(storedEntry);
            out.write(storedPayload);
            out.closeEntry();
        }

        jarProvider = new TestJarProvider(jarPath);
        WebDirContext webDirContext = new WebDirContext();
        webDirContext.setDocBase(Files.createDirectory(tempDir.resolve("docbase-stored")).toString());
        webDirContext.setJarFileResourcesProvider(jarProvider);
        ProxyDirContext proxyDirContext = new ProxyDirContext(new Hashtable<>(), webDirContext);

        CacheEntry entry = proxyDirContext.lookupCache(LARGE_PATH);
        assertArrayEquals(storedPayload, readAll(entry.resource.streamContent()));

        jarProvider.closeAll();

        CacheEntry revalidated = proxyDirContext.lookupCache(LARGE_PATH);
        assertSame(entry, revalidated);
        assertArrayEquals(storedPayload, readAll(revalidated.resource.streamContent()));
    }

    private Path createWebJar(byte[] largePayload, byte[] smallPayload) throws IOException {
        Path jarPath = tempDir.resolve("webjar-" + JAR_SEQUENCE.incrementAndGet() + JAR_EXTENSION);
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jarPath))) {
            for (String dir : new String[] {
                META_INF_RESOURCES + "/",
                META_INF_RESOURCES + "/webjars/",
                META_INF_RESOURCES + "/webjars/app/",
            }) {
                out.putNextEntry(new JarEntry(dir));
                out.closeEntry();
            }
            out.putNextEntry(new JarEntry(META_INF_RESOURCES + LARGE_PATH));
            out.write(largePayload);
            out.closeEntry();
            out.putNextEntry(new JarEntry(META_INF_RESOURCES + SMALL_PATH));
            out.write(smallPayload);
            out.closeEntry();
        }
        return jarPath;
    }

    private static byte[] readAll(InputStream input) throws IOException {
        try (InputStream is = input) {
            return is.readAllBytes();
        }
    }

    private static byte[] repeatedBytes(String pattern, int totalLength) {
        byte[] seed = pattern.getBytes(StandardCharsets.UTF_8);
        byte[] result = new byte[totalLength];
        for (int i = 0; i < totalLength; i++) {
            result[i] = seed[i % seed.length];
        }
        return result;
    }

    private static final class TestJarProvider implements JarFileResourcesProvider {

        private final Path[] jarPaths;
        private final AtomicInteger openCount = new AtomicInteger();
        private JarFile[] currentJars;
        private volatile boolean returnNull;
        private volatile boolean reverseOrder;

        private TestJarProvider(Path... jarPaths) {
            this.jarPaths = jarPaths;
        }

        @Override
        public synchronized JarFile[] getJarFiles() {
            if (returnNull) {
                return null;
            }
            if (currentJars == null) {
                currentJars = new JarFile[jarPaths.length];
                try {
                    for (int i = 0; i < jarPaths.length; i++) {
                        currentJars[i] = new JarFile(jarPaths[i].toFile(), true, OPEN_READ, Runtime.version());
                    }
                    openCount.incrementAndGet();
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }
            if (!reverseOrder || currentJars.length <= 1) {
                return currentJars.clone();
            }
            JarFile[] reversed = new JarFile[currentJars.length];
            for (int i = 0; i < currentJars.length; i++) {
                reversed[i] = currentJars[currentJars.length - 1 - i];
            }
            return reversed;
        }

        synchronized void closeAll() throws IOException {
            if (currentJars != null) {
                for (JarFile jar : currentJars) {
                    if (jar != null) {
                        jar.close();
                    }
                }
                currentJars = null;
            }
        }

        void setReturnNull(boolean returnNull) {
            this.returnNull = returnNull;
        }

        void setReverseOrder(boolean reverseOrder) {
            this.reverseOrder = reverseOrder;
        }

        int getOpenCount() {
            return openCount.get();
        }
    }
}
