package com.muyulu.aijavainterviewer.service;

import com.muyulu.aijavainterviewer.common.exception.ResumeException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

/**
 * 简历原文件本地存储：文件落在服务器卷，数据库只存元数据。
 * storedFileName 由服务端生成 UUID，杜绝路径穿越。
 */
@Service
@Slf4j
public class ResumeFileStorage {

    private final Path storageDir;

    public ResumeFileStorage(@Value("${resume.storage-dir:./data/resumes}") String storageDir) {
        this.storageDir = Paths.get(storageDir).toAbsolutePath().normalize();
    }

    public String save(Long userId, MultipartFile file) {
        String ext = extensionOf(file.getOriginalFilename());
        String storedName = userId + "_" + UUID.randomUUID() + (ext.isEmpty() ? "" : "." + ext);
        try {
            Files.createDirectories(storageDir);
            file.transferTo(storageDir.resolve(storedName));
            return storedName;
        } catch (IOException e) {
            throw ResumeException.uploadFailed("保存简历原文件失败: " + e.getMessage());
        }
    }

    public Path load(String storedFileName) {
        if (storedFileName == null || storedFileName.isBlank()) {
            return null;
        }
        Path path = storageDir.resolve(storedFileName).normalize();
        if (!path.startsWith(storageDir) || !Files.isRegularFile(path)) {
            return null;
        }
        return path;
    }

    public void deleteQuietly(String storedFileName) {
        Path path = load(storedFileName);
        if (path != null) {
            try {
                Files.deleteIfExists(path);
            } catch (IOException e) {
                log.warn("删除旧简历文件失败: {}", storedFileName, e);
            }
        }
    }

    public static String extensionOf(String filename) {
        if (filename == null) return "";
        int idx = filename.lastIndexOf('.');
        if (idx < 0 || idx == filename.length() - 1) return "";
        String ext = filename.substring(idx + 1).toLowerCase();
        return ext.matches("[a-z0-9]{1,10}") ? ext : "";
    }
}
