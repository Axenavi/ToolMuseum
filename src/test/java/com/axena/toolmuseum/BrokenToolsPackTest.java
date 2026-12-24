package com.axena.toolmuseum;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BrokenToolsPackTest {

    /** Players cannot load the pack if this does not fit. */
    @Test
    void theHashFitsThePack() throws IOException, NoSuchAlgorithmException {
        byte[] pack = Files.readAllBytes(Path.of("resource-pack", "broken-tools.zip"));
        assertEquals(BrokenToolsPack.SHA1, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(pack)));
    }
}
