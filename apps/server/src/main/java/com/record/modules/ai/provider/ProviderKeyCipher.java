package com.record.modules.ai.provider;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 供应商 API Key 的静态加解密工具（AES-256-GCM）。
 *
 * 设计要点：
 * - 主密钥（KEK）不落库，走环境变量 {@code APP_AI_PROVIDER_KEK}；库里只存密文 + 明文尾 4 位 hint。
 * - 密文格式：base64(iv(12B) || ciphertext+tag)，每次加密随机 IV，同一明文两次加密密文不同。
 * - KEK 长度不限：不足 32 字节时用 SHA-256 派生 32 字节 AES key，超长直接截断前 32 字节。
 * - KEK 缺失时抛 {@link IllegalStateException}，由调用方转为用户可读的业务异常。
 */
public final class ProviderKeyCipher {

    public static final String KEK_ENV = "APP_AI_PROVIDER_KEK";

    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private ProviderKeyCipher() {
    }

    /** KEK 是否可用（存在且非空白）。bootstrap / 保存接口用它在入口处给出明确报错。 */
    public static boolean kekAvailable() {
        String kek = System.getenv(KEK_ENV);
        return kek != null && !kek.isBlank();
    }

    public static String encrypt(String plainText) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            byte[] iv = new byte[GCM_IV_BYTES];
            RANDOM.nextBytes(iv);
            cipher.init(Cipher.ENCRYPT_MODE, kek(), new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("API Key 加密失败", ex);
        }
    }

    public static String decrypt(String cipherTextBase64) {
        try {
            byte[] combined = Base64.getDecoder().decode(cipherTextBase64);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, kek(),
                    new GCMParameterSpec(GCM_TAG_BITS, combined, 0, GCM_IV_BYTES));
            byte[] plain = cipher.doFinal(combined, GCM_IV_BYTES, combined.length - GCM_IV_BYTES);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("API Key 解密失败（主密钥 APP_AI_PROVIDER_KEK 与加密时不一致？）", ex);
        }
    }

    /** 明文尾 4 位 hint，用于前端展示"sk-***abcd"。明文不足 8 位时不给 hint。 */
    public static String hint(String plainText) {
        if (plainText == null || plainText.length() < 8) {
            return null;
        }
        return plainText.substring(plainText.length() - 4);
    }

    private static SecretKey kek() {
        String kek = System.getenv(KEK_ENV);
        if (kek == null || kek.isBlank()) {
            throw new IllegalStateException("未配置主密钥环境变量 " + KEK_ENV + "，无法加密/解密供应商 API Key");
        }
        try {
            byte[] raw = kek.getBytes(StandardCharsets.UTF_8);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] key32 = digest.digest(raw);
            return new SecretKeySpec(key32, "AES");
        } catch (Exception ex) {
            throw new IllegalStateException("主密钥派生失败", ex);
        }
    }
}
