package com.record.modules.billmail.listener;

import com.record.modules.billmail.config.BillMailProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * 账单邮件 zip 落盘工具：统一管理 storage-dir 下的路径拼装与读写。
 * 目录结构：{storage-dir}/{userId}/{uuid}.zip
 */
@Component
public class BillMailStorage {

    private final BillMailProperties properties;

    public BillMailStorage(BillMailProperties properties) {
        this.properties = properties;
    }

    /** 落盘根目录（相对路径按工作目录解析）。 */
    public Path root() {
        return Path.of(properties.getStorageDir()).toAbsolutePath().normalize();
    }

    /** 解析记录里存的相对路径为绝对路径；rel 为空返回 null。 */
    public Path resolve(String relative) {
        if (relative == null || relative.isBlank()) {
            return null;
        }
        Path path = root().resolve(relative).normalize();
        // 防目录穿越：必须仍位于根目录下
        if (!path.startsWith(root())) {
            return null;
        }
        return path;
    }

    /**
     * 保存 zip 附件，返回相对路径（"{userId}/{uuid}.zip"）。
     */
    public String saveZip(Long userId, InputStream in) throws IOException {
        Path userDir = root().resolve(String.valueOf(userId));
        Files.createDirectories(userDir);
        Path target = userDir.resolve(UUID.randomUUID() + ".zip");
        Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        return userId + "/" + target.getFileName();
    }

    /** 删除已落盘 zip（存在才删）；返回是否删除了文件。 */
    public boolean deleteZip(String relative) {
        Path path = resolve(relative);
        if (path == null) {
            return false;
        }
        try {
            return Files.deleteIfExists(path);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
