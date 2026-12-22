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

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.apache.maven.jxr.pacman.PackageManager;
import org.codehaus.plexus.util.DirectoryScanner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main entry point into Maven used to kick off the XReference code building.
 *
 * @author <a href="mailto:burton@apache.org">Kevin A. Burton</a>
 */
public class JXR {
    private static final Logger LOGGER = LoggerFactory.getLogger(JXR.class);

    private final PackageManager pkgmgr;

    /**
     * Handles taking .java files and changing them into HTML. "More than meets
     * the eye!" :)
     */
    private final JavaCodeTransform transformer;

    /**
     * The default list of include patterns to use.
     */
    private static final String[] DEFAULT_INCLUDES = {"**/*.java"};

    /**
     * Path to destination.
     */
    private Path destDir;

    private Locale locale;

    private String inputEncoding;

    private String outputEncoding;

    /**
     * Relative path to javadocs, suitable for hyperlinking.
     */
    private Path javadocLinkDir;

    /**
     * The revision of the module currently being processed.
     */
    private String revision;

    /**
     * Whether the generated pages use frames.
     */
    private boolean frames = true;

    /**
     * The list of exclude patterns to use.
     */
    private String[] excludes = null;

    /**
     * The list of include patterns to use.
     */
    private String[] includes = DEFAULT_INCLUDES;

    public JXR(PackageManager pkgmgr, JavaCodeTransform transformer) {
        this.pkgmgr = pkgmgr;
        this.transformer = transformer;
    }

    /**
     * Now that we have instantiated everything. Process this JXR task.
     *
     * @param packageManager package manager
     * @param sourceDir source directory.
     * @param bottom bottom text
     * @throws IOException on transformation error
     */
    public void processPath(PackageManager packageManager, Path sourceDir, String bottom) throws IOException {
        DirectoryScanner ds = new DirectoryScanner();
        // I'm not sure why we don't use the directoryScanner in packageManager,
        // but since we don't we need to set includes/excludes here as well
        List<String> scanExcludes = new ArrayList<>();
        if (excludes != null) {
            scanExcludes.addAll(Arrays.asList(excludes));
        }
        scanExcludes.add("**/package-info.java");
        ds.setExcludes(scanExcludes.toArray(new String[0]));
        ds.setIncludes(includes);
        ds.addDefaultExcludes();

        ds.setBasedir(sourceDir.toString());
        ds.scan();

        // now get the list of included files

        String[] files = ds.getIncludedFiles();

        for (String file : files) {
            Path sourceFile = sourceDir.resolve(file);

            if (isJavaFile(sourceFile.toString())) {
                String newFileName = file.replaceFirst(".java$", ".html");

                transform(sourceFile, this.destDir.resolve(newFileName), bottom);
            }
        }
    }

    /**
     * Check to see if the file is a Java source file.
     *
     * @param filename The name of the file to check
     * @return {@code true} if the file is a Java file
     */
    public static boolean isJavaFile(String filename) {
        return filename.endsWith(".java");
    }

    /**
     * Checks to see if the file is an HTML file.
     *
     * @param filename The name of the file to check
     * @return {@code true} if the file is an HTML file
     */
    public static boolean isHtmlFile(String filename) {
        return filename.endsWith(".html");
    }

    /**
     * Sets the destination.
     *
     * @param dest destination
     */
    public void setDest(Path dest) {
        this.destDir = dest;
    }

    /**
     * Sets the locale.
     *
     * @param locale locale
     */
    public void setLocale(Locale locale) {
        this.locale = locale;
    }

    /**
     * Sets the input encoding.
     *
     * @param inputEncoding input encoding
     */
    public void setInputEncoding(String inputEncoding) {
        this.inputEncoding = inputEncoding;
    }

    /**
     * Sets the output encoding.
     *
     * @param outputEncoding output encoding
     */
    public void setOutputEncoding(String outputEncoding) {
        this.outputEncoding = outputEncoding;
    }

    /**
     * Sets the relative path to javadocs.
     * @param javadocLinkDir path to javadocs
     */
    public void setJavadocLinkDir(Path javadocLinkDir) {
        // get a relative link to the javadocs
        this.javadocLinkDir = javadocLinkDir;
    }

    /**
     * Sets the revision.
     *
     * @param revision revision
     */
    public void setRevision(String revision) {
        this.revision = revision;
    }

    /**
     * Sets whether the pages are generated with frames, which is the default. Without frames every page gets a
     * navigation bar with a search box instead, like the pages of Javadoc since Java 13. The template directory
     * passed to {@link #xref(List, String, String, String, String)} has to match: {@code templates/jdk13} is the
     * set without frames, the older sets all use frames. The style sheet is up to the caller as before, and
     * should have rules for the search box then, like the style sheet for Java 8 of the JXR Plugin has.
     *
     * @param frames {@code false} to generate pages without frames
     * @since 3.7.0
     */
    public void setFrames(boolean frames) {
        this.frames = frames;
        this.transformer.setFrames(frames);
    }

    /**
     * Performs the cross-referencing.
     *
     * @param sourceDirs source directories
     * @param templateDir template directory
     * @param windowTitle window title
     * @param docTitle document title
     * @param bottom bottom text
     * @throws IOException on I/O error
     * @throws JxrException on Velocity error
     */
    public void xref(List<String> sourceDirs, String templateDir, String windowTitle, String docTitle, String bottom)
            throws IOException, JxrException {
        pkgmgr.setExcludes(excludes);
        pkgmgr.setIncludes(includes);
        transformer.setDocTitle(docTitle);

        // go through each source directory and xref the java files
        for (String dir : sourceDirs) {
            Path path = Paths.get(dir).toRealPath();

            pkgmgr.process(path);

            processPath(pkgmgr, path, bottom);
        }

        // once we have all the source files xref'd, create the index pages
        DirectoryIndexer indexer = new DirectoryIndexer(pkgmgr, destDir.toString());
        indexer.setOutputEncoding(outputEncoding);
        indexer.setTemplateDir(templateDir);
        indexer.setWindowTitle(windowTitle);
        indexer.setDocTitle(docTitle);
        indexer.setBottom(bottom);
        indexer.setFrames(frames);
        indexer.process();
    }

    // ----------------------------------------------------------------------
    // private methods
    // ----------------------------------------------------------------------
    /**
     * Given a source file transform it into HTML and write it to the
     * destination (dest) file.
     *
     * @param sourceFile The java source file
     * @param destFile The directory to put the HTML into
     * @param bottom The bottom footer text just as in the package pages
     * @throws IOException if the transform can't happen for some reason
     */
    private void transform(Path sourceFile, Path destFile, String bottom) throws IOException {
        LOGGER.debug(sourceFile + " -> " + destFile);

        // get a relative link to the javadocs
        Path javadoc = javadocLinkDir != null ? getRelativeLink(destFile.getParent(), javadocLinkDir) : null;
        transformer.transform(
                sourceFile, destFile, locale, inputEncoding, outputEncoding, javadoc, this.revision, bottom);
    }

    /**
     * Creates a relative link from one directory to another.
     *
     * Example:
     * given {@code /foo/bar/baz/oink}
     * and {@code /foo/bar/schmoo}
     *
     * this method will return a string of {@code "../../schmoo/"}
     *
     * @param fromDir The directory from which the link is relative.
     * @param toDir The directory into which the link points.
     * @return a String of format {@code "../../schmoo/"}
     */
    private static Path getRelativeLink(Path fromDir, Path toDir) {
        return fromDir.relativize(toDir);
    }

    public void setExcludes(String[] excludes) {
        this.excludes = excludes;
    }

    public void setIncludes(String[] includes) {
        if (includes == null) {
            // We should not include non-java files, so we use a sensible default pattern
            this.includes = DEFAULT_INCLUDES;
        } else {
            this.includes = includes;
        }
    }
}
