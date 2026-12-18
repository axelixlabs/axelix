/*
 * Copyright (C) 2025-2026 Axelix Labs
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
package com.axelixlabs.axelix.common.packaging;

import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.jar.JarFile;
import java.util.stream.Stream;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests for JWT dependency isolation in packaged starter JARs.
 *
 * @author Nikita Kirillov
 */
class StarterJwtPackagingTest {

    private static final String AUTH = "com.axelixlabs.axelix.common.auth.";
    private static final String SHADED = "com.axelixlabs.axelix.internal.shaded.";
    private static final String SIGNING_KEY = "packaged-starter-jwt-test-key-".repeat(3);

    static Stream<Path> starterJars() {
        return Arrays.stream(System.getProperty("axelix.starter.jars").split(File.pathSeparator))
                .map(Path::of);
    }

    @ParameterizedTest
    @MethodSource("starterJars")
    void jwtWorksWithoutApplicationJacksonOrJjwt(Path jar) throws Exception {
        // The platform parent deliberately excludes every library on the test runner's classpath.
        try (URLClassLoader loader =
                new URLClassLoader(new URL[] {jar.toUri().toURL()}, ClassLoader.getPlatformClassLoader())) {
            Thread thread = Thread.currentThread();
            ClassLoader original = thread.getContextClassLoader();
            thread.setContextClassLoader(loader);
            try {
                Class<?> algorithmType = loader.loadClass(AUTH + "core.JwtAlgorithm");
                Class<?> userType = loader.loadClass(AUTH + "core.TechUser");
                Class<?> serializerType = loader.loadClass(AUTH + "service.tech.DefaultTechUserJwtSerializer");
                Class<?> deserializerType = loader.loadClass(AUTH + "service.tech.DefaultTechUserJwtDeserializer");
                Object master = userType.getField("MASTER").get(null);
                String subject = (String) userType.getMethod("getId").invoke(master);

                for (int bits : new int[] {256, 384, 512}) {
                    Object algorithm = algorithmType.getField("HMAC" + bits).get(null);
                    Object serializer = serializerType
                            .getConstructor(algorithmType, String.class)
                            .newInstance(algorithm, SIGNING_KEY);
                    Object deserializer = deserializerType
                            .getConstructor(algorithmType, String.class)
                            .newInstance(algorithm, SIGNING_KEY);
                    String token = (String)
                            serializerType.getMethod("serialize", userType).invoke(serializer, master);
                    assertEquals(
                            master,
                            deserializerType
                                    .getMethod("deserialize", String.class)
                                    .invoke(deserializer, token));

                    // Sign independently with JCA to verify the wire format, not just a private round trip.
                    Mac mac = Mac.getInstance("HmacSHA" + bits);
                    mac.init(new SecretKeySpec(SIGNING_KEY.getBytes(StandardCharsets.UTF_8), mac.getAlgorithm()));
                    String[] parts = token.split("\\.");
                    assertEquals(
                            parts[2],
                            encode(mac.doFinal((parts[0] + "." + parts[1]).getBytes(StandardCharsets.UTF_8))));
                    long now = Instant.now().getEpochSecond();
                    String payload = "{\"sub\":\"" + subject + "\",\"iat\":" + now + ",\"exp\":" + (now + 60) + "}";
                    String input = encode(("{\"alg\":\"HS" + bits + "\"}").getBytes(StandardCharsets.UTF_8)) + "."
                            + encode(payload.getBytes(StandardCharsets.UTF_8));
                    String externalToken = input + "." + encode(mac.doFinal(input.getBytes(StandardCharsets.UTF_8)));
                    assertEquals(
                            master,
                            deserializerType
                                    .getMethod("deserialize", String.class)
                                    .invoke(deserializer, externalToken));

                    String invalidToken = input + "." + encode(new byte[bits / 8]);
                    InvocationTargetException failure = assertThrows(
                            InvocationTargetException.class,
                            () -> deserializerType
                                    .getMethod("deserialize", String.class)
                                    .invoke(deserializer, invalidToken));
                    assertEquals(
                            AUTH + "exception.InvalidJwtTokenException",
                            failure.getCause().getClass().getName());
                }
                assertThrows(ClassNotFoundException.class, () -> loader.loadClass("io.jsonwebtoken.Jwts"));
                assertThrows(
                        ClassNotFoundException.class,
                        () -> loader.loadClass("com.fasterxml.jackson.databind.ObjectMapper"));
                assertEquals(
                        "2.23.1",
                        loader.loadClass(SHADED + "jackson.databind.cfg.PackageVersion")
                                .getField("VERSION")
                                .get(null)
                                .toString());
            } finally {
                thread.setContextClassLoader(original);
            }
        }
    }

    @ParameterizedTest
    @MethodSource("starterJars")
    void coexistsWithApplicationJacksonAndJjwt(Path jar) throws Exception {
        try (URLClassLoader loader =
                new URLClassLoader(new URL[] {jar.toUri().toURL()}, getClass().getClassLoader())) {
            Class<?> algorithmType = loader.loadClass(AUTH + "core.JwtAlgorithm");
            Object algorithm = algorithmType.getField("HMAC512").get(null);
            Class<?> userType = loader.loadClass(AUTH + "core.TechUser");
            Object master = userType.getField("MASTER").get(null);
            String subject = (String) userType.getMethod("getId").invoke(master);
            Class<?> deserializerType = loader.loadClass(AUTH + "service.tech.DefaultTechUserJwtDeserializer");
            Object deserializer =
                    deserializerType.getConstructor(algorithmType, String.class).newInstance(algorithm, SIGNING_KEY);
            var key = Keys.hmacShaKeyFor(SIGNING_KEY.getBytes(StandardCharsets.UTF_8));
            String applicationToken = Jwts.builder()
                    .setSubject(subject)
                    .setIssuedAt(new Date())
                    .setExpiration(Date.from(Instant.now().plusSeconds(60)))
                    .signWith(key)
                    .compact();
            assertEquals(
                    master,
                    deserializerType.getMethod("deserialize", String.class).invoke(deserializer, applicationToken));

            Class<?> serializerType = loader.loadClass(AUTH + "service.tech.DefaultTechUserJwtSerializer");
            Object serializer =
                    serializerType.getConstructor(algorithmType, String.class).newInstance(algorithm, SIGNING_KEY);
            String starterToken =
                    (String) serializerType.getMethod("serialize", userType).invoke(serializer, master);
            assertEquals(
                    subject,
                    Jwts.parserBuilder()
                            .setSigningKey(key)
                            .build()
                            .parseClaimsJws(starterToken)
                            .getBody()
                            .getSubject());
            ObjectMapper applicationMapper = new ObjectMapper();
            assertEquals("2.13.5", applicationMapper.version().toString());
            assertEquals(
                    subject,
                    applicationMapper
                            .readTree(Base64.getUrlDecoder().decode(starterToken.split("\\.")[1]))
                            .get("sub")
                            .asText());
            assertEquals(loader, loader.loadClass(SHADED + "jjwt.Jwts").getClassLoader());
        }
    }

    @ParameterizedTest
    @MethodSource("starterJars")
    void onlyJwtUsesPrivateJackson(Path jar) throws Exception {
        try (JarFile archive = new JarFile(jar.toFile())) {
            assertFalse(archive.stream()
                    .anyMatch(entry -> entry.getName().startsWith("io/jsonwebtoken/")
                            || entry.getName().startsWith("com/fasterxml/jackson/")
                            || entry.getName().startsWith("org/bouncycastle/")));
            String service = "META-INF/services/" + SHADED + "jjwt.io.Deserializer";
            assertTrue(new String(
                            archive.getInputStream(archive.getJarEntry(service)).readAllBytes(), StandardCharsets.UTF_8)
                    .contains(SHADED + "jjwt.jackson.io.JacksonDeserializer"));
            String contract = "com/axelixlabs/axelix/common/contract/jwt/TechUserJwtToken.class";
            assertTrue(new String(
                            archive.getInputStream(archive.getJarEntry(contract))
                                    .readAllBytes(),
                            StandardCharsets.ISO_8859_1)
                    .contains("internal/shaded/jackson/annotation/JsonProperty"));
            String applicationIntegration =
                    "com/axelixlabs/axelix/sbs/spring/core/configprops/Jackson2ConfigurationPropertiesBeanSerializer.class";
            assertTrue(new String(
                            archive.getInputStream(archive.getJarEntry(applicationIntegration))
                                    .readAllBytes(),
                            StandardCharsets.ISO_8859_1)
                    .contains("com/fasterxml/jackson/databind/"));
        }
    }

    private static String encode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
