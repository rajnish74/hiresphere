package com.hiresphere.common.storage;

import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.storage.type", havingValue = "database")
public class DatabaseFileStorageService implements FileStorageService {

    private final JdbcTemplate jdbc;

    @Override
    public String store(InputStream content, String fileExtension) {
        if (fileExtension == null || !fileExtension.matches("[a-z0-9]{1,8}")) {
            throw new IllegalArgumentException("Invalid file extension");
        }
        String key = UUID.randomUUID() + "." + fileExtension;
        try {
            byte[] bytes = content.readAllBytes();
            jdbc.update("INSERT INTO stored_files (storage_key, data) VALUES (?, ?)", key, bytes);
            return key;
        } catch (IOException e) {
            log.error("Failed to read file bytes for {}", key, e);
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not store the file");
        }
    }

    @Override
    public Resource load(String storageKey) {
        try {
            byte[] bytes = jdbc.queryForObject(
                    "SELECT data FROM stored_files WHERE storage_key = ?",
                    byte[].class,
                    storageKey
            );
            if (bytes == null || bytes.length == 0) {
                throw new ResourceNotFoundException("File not found");
            }
            return new ByteArrayResource(bytes);
        } catch (EmptyResultDataAccessException e) {
            throw new ResourceNotFoundException("File not found");
        }
    }

    @Override
    public void deleteQuietly(String storageKey) {
        try {
            jdbc.update("DELETE FROM stored_files WHERE storage_key = ?", storageKey);
        } catch (Exception e) {
            log.warn("Could not delete stored file {}", storageKey, e);
        }
    }

    @Override
    public String copy(String storageKey) {
        String extension = storageKey.contains(".")
                ? storageKey.substring(storageKey.lastIndexOf('.') + 1)
                : "bin";
        String newKey = UUID.randomUUID() + "." + extension;
        int inserted = jdbc.update(
                "INSERT INTO stored_files (storage_key, data) SELECT ?, data FROM stored_files WHERE storage_key = ?",
                newKey,
                storageKey
        );
        if (inserted == 0) {
            throw new ResourceNotFoundException("File not found");
        }
        return newKey;
    }
}