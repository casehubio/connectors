package io.casehub.connectors.web;

import io.casehub.platform.api.content.ContentResource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AudioExtractorTest {

    @Test
    void isAvailableReturnsTrueWhenFfmpegOnClasspath() {
        assertTrue(AudioExtractor.isAvailable());
    }

    @Test
    @EnabledIf("ffmpegCliAvailable")
    @org.junit.jupiter.api.condition.DisabledIfSystemProperty(named = "tika.on.classpath", matches = "true")
    void extractThrowsForEmptyInput() throws Exception {
        try (ContentResource empty = ContentResource.of(new byte[0], "video/mp4")) {
            assertThrows(AudioExtractionException.class,
                         () -> AudioExtractor.extract(empty));
        }
    }

    @Test
    @EnabledIf("ffmpegCliAvailable")
    @org.junit.jupiter.api.condition.DisabledIfSystemProperty(named = "tika.on.classpath", matches = "true")
    void extractProducesWavFromMp4() throws Exception {
        byte[] testMp4 = createMinimalMp4WithAudio();
        try (ContentResource video = ContentResource.of(testMp4, "video/mp4");
             ContentResource audio = AudioExtractor.extract(video)) {
            assertNotNull(audio);
            assertEquals("audio/wav", audio.mimeType());
            byte[] wavBytes = audio.toBytes();
            assertTrue(wavBytes.length > 44);
            assertEquals((byte) 'R', wavBytes[0]);
            assertEquals((byte) 'I', wavBytes[1]);
            assertEquals((byte) 'F', wavBytes[2]);
            assertEquals((byte) 'F', wavBytes[3]);
        }
    }

    @Test
    @EnabledIf("ffmpegCliAvailable")
    @org.junit.jupiter.api.condition.DisabledIfSystemProperty(named = "tika.on.classpath", matches = "true")
    void extractedResourceDeletesOnClose() throws Exception {
        byte[] testMp4 = createMinimalMp4WithAudio();
        Path   wavPath;
        try (ContentResource video = ContentResource.of(testMp4, "video/mp4");
             ContentResource audio = AudioExtractor.extract(video)) {
            wavPath = audio.materialize();
            assertTrue(Files.exists(wavPath));
        }
        assertFalse(Files.exists(wavPath));
    }

    static boolean ffmpegCliAvailable() {
        try {
            Process p = new ProcessBuilder("ffmpeg", "-version")
                                .redirectErrorStream(true).start();
            p.getInputStream().readAllBytes();
            return p.waitFor() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private byte[] createMinimalMp4WithAudio() {
        try {
            Path output = Files.createTempFile("test-", ".mp4");
            ProcessBuilder pb = new ProcessBuilder(
                    "ffmpeg", "-y", "-f", "lavfi", "-i", "sine=frequency=440:duration=1",
                    "-c:a", "aac", "-b:a", "64k", output.toString());
            pb.redirectErrorStream(true);
            Process p = pb.start();
            p.getInputStream().readAllBytes();
            int exit = p.waitFor();
            if (exit != 0) {throw new RuntimeException("ffmpeg CLI failed");}
            byte[] data = Files.readAllBytes(output);
            Files.delete(output);
            return data;
        } catch (Exception e) {
            throw new RuntimeException("Cannot create test mp4", e);
        }
    }
}
