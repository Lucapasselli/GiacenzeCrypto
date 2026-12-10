package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Installazione di Node: la piattaforma scelta per lo scaricamento (bug M22, ARM trattato come x64) e il controllo di
 * completezza che sostituisce la sola esistenza della cartella (bug M21, estrazione interrotta creduta buona).
 */
class CcxtInteropInstallazioneNodeTest {

    @Test
    void laPiattaformaSegueSistemaEArchitettura() {
        assertEquals("linux-x64", CcxtInterop.PiattaformaNode("Linux", "amd64"));
        assertEquals("linux-x64", CcxtInterop.PiattaformaNode("Linux", "x86_64"));
        assertEquals("linux-arm64", CcxtInterop.PiattaformaNode("Linux", "aarch64"));
        assertEquals("darwin-arm64", CcxtInterop.PiattaformaNode("Mac OS X", "aarch64"));
        assertEquals("darwin-x64", CcxtInterop.PiattaformaNode("Mac OS X", "x86_64"));
        assertEquals("win-x64", CcxtInterop.PiattaformaNode("Windows 11", "amd64"));
        assertEquals("win-arm64", CcxtInterop.PiattaformaNode("Windows 11", "arm64"));
    }

    @Test
    void unaCartellaSenzaNpmNonECompleta(@TempDir Path dir) throws Exception {
        Path bin = Files.createDirectories(dir.resolve("bin"));
        assertFalse(CcxtInterop.DistribuzioneNodeCompleta(dir, false), "cartella vuota, come appena creata da tar");
        Files.writeString(bin.resolve("node"), "x");
        assertFalse(CcxtInterop.DistribuzioneNodeCompleta(dir, false), "c'e' node ma non npm");
        Files.writeString(bin.resolve("npm"), "x");
        assertTrue(CcxtInterop.DistribuzioneNodeCompleta(dir, false));
    }

    @Test
    void npmCollegatoAUnFileMancanteNonBasta(@TempDir Path dir) throws Exception {
        Path bin = Files.createDirectories(dir.resolve("bin"));
        Files.writeString(bin.resolve("node"), "x");
        try {
            //Nella distribuzione vera bin/npm punta a lib/node_modules/npm, estratto dopo
            Files.createSymbolicLink(bin.resolve("npm"), Path.of("../lib/node_modules/npm/bin/npm-cli.js"));
        } catch (UnsupportedOperationException | java.io.IOException ex) {
            assumeTrue(false, "collegamenti simbolici non disponibili");
        }
        assertFalse(CcxtInterop.DistribuzioneNodeCompleta(dir, false));
        Path cli = dir.resolve("lib/node_modules/npm/bin/npm-cli.js");
        Files.createDirectories(cli.getParent());
        Files.writeString(cli, "x");
        assertTrue(CcxtInterop.DistribuzioneNodeCompleta(dir, false));
    }

    @Test
    void suWindowsServonoNodeExeENpmCmd(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("node.exe"), "x");
        assertFalse(CcxtInterop.DistribuzioneNodeCompleta(dir, true));
        Files.writeString(dir.resolve("npm.cmd"), "x");
        assertTrue(CcxtInterop.DistribuzioneNodeCompleta(dir, true));
    }
}
