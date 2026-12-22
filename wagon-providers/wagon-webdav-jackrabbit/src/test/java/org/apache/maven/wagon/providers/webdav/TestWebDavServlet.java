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
package org.apache.maven.wagon.providers.webdav;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

import org.eclipse.jetty.servlet.DefaultServlet;

/**
 * The two WebDAV methods used by Wagon. Jetty serves GET and HEAD and the shared HTTP fixture handles PUT.
 */
final class TestWebDavServlet extends DefaultServlet {
    private final Path root;

    TestWebDavServlet(Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String method = request.getMethod();
        if (!"MKCOL".equals(method) && !"PROPFIND".equals(method)) {
            super.service(request, response);
            return;
        }

        Path path = root.resolve(request.getPathInfo().substring(1)).normalize();
        if (!path.startsWith(root)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } else if ("MKCOL".equals(method)) {
            createCollection(path, response);
        } else {
            findProperties(path, request.getHeader("Depth"), response);
        }
    }

    private static void createCollection(Path path, HttpServletResponse response) throws IOException {
        try {
            // Wagon must create missing ancestors itself.
            Files.createDirectory(path);
            response.setStatus(HttpServletResponse.SC_CREATED);
        } catch (FileAlreadyExistsException e) {
            response.setStatus(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        } catch (NoSuchFileException e) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
        }
    }

    private void findProperties(Path path, String depth, HttpServletResponse response) throws IOException {
        if (!Files.exists(path)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!"0".equals(depth) && !"1".equals(depth)) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        response.setStatus(207);
        response.setContentType("application/xml;charset=UTF-8");
        try {
            XMLStreamWriter xml = XMLOutputFactory.newFactory().createXMLStreamWriter(response.getWriter());
            xml.writeStartElement("multistatus");
            xml.writeDefaultNamespace("DAV:");
            writeResource(xml, path);
            if ("1".equals(depth) && Files.isDirectory(path)) {
                try (DirectoryStream<Path> children = Files.newDirectoryStream(path)) {
                    for (Path child : children) {
                        writeResource(xml, child);
                    }
                }
            }
            xml.writeEndElement();
            xml.close();
        } catch (XMLStreamException e) {
            throw new IOException(e);
        }
    }

    private void writeResource(XMLStreamWriter xml, Path path) throws XMLStreamException {
        xml.writeStartElement("response");
        xml.writeStartElement("href");
        xml.writeCharacters("/" + root.toUri().relativize(path.toUri()).toASCIIString());
        xml.writeEndElement();
        xml.writeStartElement("propstat");
        xml.writeStartElement("prop");
        xml.writeStartElement("displayname");
        xml.writeCharacters(path.getFileName().toString());
        xml.writeEndElement();
        xml.writeStartElement("resourcetype");
        if (Files.isDirectory(path)) {
            xml.writeEmptyElement("collection");
        }
        xml.writeEndElement();
        xml.writeEndElement();
        xml.writeStartElement("status");
        xml.writeCharacters("HTTP/1.1 200 OK");
        xml.writeEndElement();
        xml.writeEndElement();
        xml.writeEndElement();
    }
}
