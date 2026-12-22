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

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import org.apache.maven.wagon.repository.Repository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Optional read-only check against an independent local server. See the developer guide. */
@EnabledIfSystemProperty(named = "wagon.webdav.testPort", matches = "[0-9]+")
class WebDavInteropTest {
    @Test
    void listsAndReadsAnExistingResource() throws Exception {
        WebDavWagon wagon = new WebDavWagon();
        String url = "dav://127.0.0.1:" + Integer.getInteger("wagon.webdav.testPort") + "/";
        wagon.connect(new Repository("interop", url));
        try {
            assertTrue(wagon.getFileList("fixture").contains("hello world.txt"));
            assertFalse(wagon.resourceExists("fixture/missing.txt"));
            ByteArrayOutputStream content = new ByteArrayOutputStream();
            wagon.getToStream("fixture/hello world.txt", content);
            assertEquals(
                    "hello", content.toString(StandardCharsets.UTF_8.name()).trim());
        } finally {
            wagon.disconnect();
        }
    }
}
