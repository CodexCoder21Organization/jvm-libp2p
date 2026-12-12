import com.southernstorm.noise.protocol.CipherState;
import com.southernstorm.noise.protocol.Noise;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Standalone measurements, with integrity checks and no machine-speed assertions. */
public final class CipherMeasurement {
    static final int BLOCK = 65536, BLOCKS = 1024;
    static final ThreadMXBean CPU = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    static volatile int sink;
    public static void main(String[] args) throws Exception {
        System.out.println("runtime=" + System.getProperty("java.runtime.version") +
            " provider=" + Cipher.getInstance("ChaCha20-Poly1305").getProvider().getName());
        for (int round = -2; round < 5; round++) {
            String[] order = round % 2 == 0 ? new String[]{"portable", "jdk", "selected"} :
                new String[]{"selected", "jdk", "portable"};
            for (String mode : order) measure(mode, round);
        }
    }
    static void measure(String mode, int round) throws Exception {
        byte[] key = new byte[32], plain = new byte[BLOCK], encrypted = new byte[BLOCK + 16], decoded = new byte[BLOCK];
        for (int i = 0; i < plain.length; i++) plain[i] = (byte)(i * 31 + 7);
        CipherState sender = null, receiver = null;
        Cipher enc = null, dec = null;
        SecretKeySpec secret = new SecretKeySpec(key, "ChaCha20");
        if (mode.equals("jdk")) {
            enc = Cipher.getInstance("ChaCha20-Poly1305"); dec = Cipher.getInstance("ChaCha20-Poly1305");
        } else {
            Noise.setForceFallbacks(mode.equals("portable"));
            sender = Noise.createCipher("ChaChaPoly"); receiver = Noise.createCipher("ChaChaPoly");
            Noise.setForceFallbacks(false);
            sender.initializeKey(key, 0); receiver.initializeKey(key, 0);
        }
        long thread = Thread.currentThread().threadId();
        long alloc = CPU.getThreadAllocatedBytes(thread), cpu = CPU.getCurrentThreadCpuTime(), wall = System.nanoTime();
        try {
            for (int block = 0; block < BLOCKS; block++) {
                if (sender != null) {
                    sender.encryptWithAd(null, plain, 0, encrypted, 0, BLOCK);
                    receiver.decryptWithAd(null, encrypted, 0, decoded, 0, encrypted.length);
                } else {
                    byte[] nonce = new byte[12];
                    long n = block;
                    for (int b = 0; b < 8; b++) nonce[b + 4] = (byte)(n >>> (8 * b));
                    IvParameterSpec iv = new IvParameterSpec(nonce);
                    enc.init(Cipher.ENCRYPT_MODE, secret, iv);
                    enc.doFinal(plain, 0, BLOCK, encrypted, 0);
                    dec.init(Cipher.DECRYPT_MODE, secret, iv);
                    dec.doFinal(encrypted, 0, encrypted.length, decoded, 0);
                }
                sink ^= decoded[block % BLOCK];
            }
            long nanos = System.nanoTime() - wall, cpuNanos = CPU.getCurrentThreadCpuTime() - cpu;
            long allocated = CPU.getThreadAllocatedBytes(thread) - alloc;
            if (!Arrays.equals(plain, decoded)) throw new AssertionError("Round-trip bytes differ");
            if (round >= 0) System.out.printf(java.util.Locale.ROOT,
                "CIPHER,%d,%s,bytes=%d,MBps=%.3f,MiBps=%.3f,cpu_ms_per_MB=%.3f,alloc_bytes_per_MB=%.1f,wall_ms=%.3f%n",
                round, mode, (long)BLOCK * BLOCKS, BLOCK * (double)BLOCKS / nanos * 1000,
                64e9 / nanos, cpuNanos / (BLOCK * (double)BLOCKS),
                allocated / (BLOCK * (double)BLOCKS / 1e6), nanos / 1e6);
        } finally {
            if (sender != null) sender.destroy(); if (receiver != null) receiver.destroy();
        }
    }
}
