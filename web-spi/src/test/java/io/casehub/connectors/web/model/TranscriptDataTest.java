package io.casehub.connectors.web.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TranscriptDataTest {

    @Test
    void createsWithValidLines() {
        var line = new TranscriptData.Line("Alice", 0, 5000, "Hello");
        var data = new TranscriptData(List.of(line));
        assertEquals(1, data.lines().size());
        assertEquals("Alice", data.lines().get(0).speaker());
        assertEquals("Hello", data.lines().get(0).text());
    }

    @Test
    void linesListIsUnmodifiable() {
        var data = new TranscriptData(List.of(
            new TranscriptData.Line(null, 0, 1000, "hi")));
        assertThrows(UnsupportedOperationException.class,
            () -> data.lines().add(new TranscriptData.Line(null, 0, 0, "x")));
    }

    @Test
    void nullLinesDefaultsToEmpty() {
        var data = new TranscriptData(null);
        assertTrue(data.lines().isEmpty());
    }

    @Test
    void lineRejectsNullText() {
        assertThrows(NullPointerException.class,
            () -> new TranscriptData.Line("Alice", 0, 1000, null));
    }

    @Test
    void lineRejectsEndBeforeStart() {
        assertThrows(IllegalArgumentException.class,
            () -> new TranscriptData.Line("Alice", 5000, 4000, "hello"));
    }

    @Test
    void lineRejectsNegativeStartMs() {
        assertThrows(IllegalArgumentException.class,
                     () -> new TranscriptData.Line("Alice", -1, 1000, "hello"));
    }


    @Test
    void lineAcceptsNullSpeaker() {
        var line = new TranscriptData.Line(null, 0, 1000, "hello");
        assertNull(line.speaker());
        assertEquals("hello", line.text());
    }
}
