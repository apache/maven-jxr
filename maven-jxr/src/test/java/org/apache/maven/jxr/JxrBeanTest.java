/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.maven.jxr;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;

import org.apache.maven.jxr.pacman.FileManager;
import org.apache.maven.jxr.pacman.PackageManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JxrBeanTest {
    private JXR jxrBean;

    @BeforeEach
    void setUp() {
        FileManager fileManager = new FileManager();
        PackageManager packageManager = new PackageManager(fileManager);
        JavaCodeTransform codeTransform = new JavaCodeTransform(packageManager, fileManager);
        jxrBean = new JXR(packageManager, codeTransform);
        jxrBean.setDest(Paths.get("target"));
        jxrBean.setInputEncoding("ISO-8859-1");
        jxrBean.setOutputEncoding("ISO-8859-1");
        jxrBean.setJavadocLinkDir(Paths.get("."));
    }

    @Test
    void xref() throws Exception {
        jxrBean.xref(Collections.singletonList("src/test/java"), "templates/jdk4", "title", "title", "copyright");
    }

    @Test
    void linksOnlyDocumentedClassesWhenJavadocIsAvailable(@TempDir Path site) throws Exception {
        Path javadoc = site.resolve("apidocs");
        Files.createDirectories(javadoc.resolve("include"));
        Files.createFile(javadoc.resolve("index.html"));
        Files.createFile(javadoc.resolve("include/IncludedClass.html"));
        Path xref = site.resolve("xref");
        jxrBean.setDest(xref);
        jxrBean.setJavadocLinkDir(javadoc);
        jxrBean.setIncludes(new String[] {"include/*.java"});

        jxrBean.xref(Collections.singletonList("src/test/resources"), "templates/jdk4", "title", "title", "copyright");

        String included =
                new String(Files.readAllBytes(xref.resolve("include/IncludedClass.html")), StandardCharsets.ISO_8859_1);
        String excluded = new String(
                Files.readAllBytes(xref.resolve("include/NotIncludedClass.html")), StandardCharsets.ISO_8859_1);
        assertTrue(included.contains("../../apidocs/include/IncludedClass.html"));
        assertTrue(excluded.contains("NotIncludedClass xref"));
        assertFalse(excluded.contains("View Javadoc"));
    }
}
