package com.ksu.phonegames.game42;

import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Simulate a process ending between the file replacement and a city checkpoint. */
public final class PolicyRecovery {
    private static byte[] next(byte[] bytes, int generation) {
        byte[] update = bytes.clone();
        ByteBuffer.wrap(update).putInt(28, generation);
        int boundary = bytes.length - 32;
        System.arraycopy(PolicyBank.digest(update, boundary), 0, update, boundary, 32);
        return update;
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("ss-generation-");
        Path input = dir.resolve("update.nn");
        try {
            byte[] apk = Files.readAllBytes(Path.of("app/src/main/assets/city.nn"));
            PolicyStore models = new PolicyStore(dir.toFile(), apk);
            int v = models.current().generation();
            byte[] original = models.checkpoint();
            Files.write(input, next(apk, v + 1));
            assert models.adopt().generation() == v + 1;
            byte[] revised = models.checkpoint();

            models = new PolicyStore(dir.toFile(), apk);
            // A v2 save has only a generation number. The other half of the pair may match.
            models.resume(v, null);
            assert models.current().generation() == v;
            models.resume(v, original);
            assert Arrays.equals(original, models.checkpoint());
            models.resume(v + 1, revised);
            assert models.rollback().generation() == v;
            models = new PolicyStore(dir.toFile(), apk);
            models.resume(v + 1, revised);
            assert models.current().generation() == v + 1;
            byte[] damaged = revised.clone();
            damaged[damaged.length - 1] ^= 1;
            for (byte[] invalid : new byte[][] {original, damaged, Arrays.copyOf(revised, 60)}) {
                try {
                    models.resume(v + 1, invalid);
                    throw new AssertionError("invalid pair accepted");
                } catch (IllegalArgumentException expected) {
                    assert Arrays.equals(revised, models.checkpoint());
                }
            }
            assert models.rollback().generation() == v;
            System.out.println("Interrupted install, interrupted rollback and legacy generation recovery passed");
        } finally {
            Files.deleteIfExists(input);
            Files.deleteIfExists(dir.resolve("policies.pair"));
            Files.deleteIfExists(dir.resolve("policies.tmp"));
            Files.delete(dir);
        }
    }
}
