package de.photon.anticheataddition.util.log;

import de.photon.anticheataddition.AntiCheatAddition;
import de.photon.anticheataddition.Dummy;
import org.bukkit.Bukkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LogFileHandlerTest
{
    @TempDir Path directory;
    private Logger logger;
    private Logger serverLogger;
    private LogFileHandler handler;

    @BeforeEach
    void setup()
    {
        Dummy.mockAntiCheatAddition();
        when(AntiCheatAddition.getInstance().getDataFolder()).thenReturn(directory.toFile());
        logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        serverLogger = mock(Logger.class);
        when(Bukkit.getLogger()).thenReturn(serverLogger);
        handler = new LogFileHandler(logger);
    }

    @AfterEach
    void cleanup()
    {
        handler.close();
    }

    private void rotate() throws Exception
    {
        final var method = LogFileHandler.class.getDeclaredMethod("replaceDebugFile");
        method.setAccessible(true);
        method.invoke(handler);
    }

    private Set<Path> lockFiles() throws IOException
    {
        try (var files = Files.list(directory.resolve("logs"))) {
            return files.filter(path -> path.toString().endsWith(".lck")).collect(Collectors.toSet());
        }
    }

    private void failNewHandlerCreation() throws IOException
    {
        final var file = Files.createFile(directory.resolve("not-a-directory"));
        when(AntiCheatAddition.getInstance().getDataFolder()).thenReturn(file.toFile());
    }

    @Test
    void rotationAndShutdownReleaseFileLocks() throws Exception
    {
        rotate();
        final var original = logger.getHandlers()[0];
        final var originalLocks = lockFiles();
        assertEquals(1, originalLocks.size());

        rotate();
        assertEquals(1, logger.getHandlers().length);
        assertNotSame(original, logger.getHandlers()[0]);
        assertEquals(1, lockFiles().size());
        assertTrue(originalLocks.stream().noneMatch(Files::exists));

        handler.close();
        assertEquals(0, logger.getHandlers().length);
        assertTrue(lockFiles().isEmpty());
        assertDoesNotThrow(handler::close);
    }

    @Test
    void failedRotationKeepsExistingHandlerAttachedAndWritable() throws Exception
    {
        rotate();
        final var original = logger.getHandlers()[0];
        final var originalLocks = lockFiles();
        failNewHandlerCreation();

        rotate();
        assertArrayEquals(new Object[]{original}, logger.getHandlers());
        assertEquals(originalLocks, lockFiles());
        verify(serverLogger).log(eq(Level.SEVERE), anyString(), isA(IOException.class));

        original.setLevel(Level.INFO);
        logger.info("logging continues after rotation failure");
        original.flush();
        try (var files = Files.list(directory.resolve("logs"))) {
            final var log = files.filter(path -> path.toString().endsWith(".log")).findFirst().orElseThrow();
            assertTrue(Files.readString(log).contains("logging continues after rotation failure"));
        }
    }

    @Test
    void initialCreationFailureLeavesNoHandlerAndCanBeClosed() throws Exception
    {
        failNewHandlerCreation();
        rotate();
        assertEquals(0, logger.getHandlers().length);
        verify(serverLogger).log(eq(Level.SEVERE), anyString(), isA(IOException.class));
        handler.close();
        assertDoesNotThrow(handler::close);
    }
}
