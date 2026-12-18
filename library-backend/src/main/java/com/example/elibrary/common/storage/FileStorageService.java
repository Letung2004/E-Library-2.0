package com.example.elibrary.common.storage;

import com.example.elibrary.common.exception.BadRequestException;
import com.example.elibrary.common.exception.FileStorageException;
import com.example.elibrary.common.exception.ResourceNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
public class FileStorageService {

    private final Path fileStorageLocation;
    private final long maxFileSize;
    private final List<String> allowedContentTypes;

    public FileStorageService(@Value("${file.upload-dir:uploads}") String uploadDir,
                              @Value("${file.max-size:104857600}") long maxFileSize) {
        this.maxFileSize = maxFileSize;
        this.allowedContentTypes = Arrays.asList(
                "application/pdf",
                "image/jpeg", "image/png", "image/gif", "image/webp",
                "text/plain",
                "application/msword",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.ms-excel",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/vnd.ms-powerpoint",
                "application/vnd.openxmlformats-officedocument.presentationml.presentation");

        this.fileStorageLocation = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.fileStorageLocation);
            log.info("File storage directory initialized at: {}", this.fileStorageLocation);
        } catch (Exception ex) {
            log.error("Could not create file storage directory", ex);
            throw new FileStorageException("Không thể khởi tạo thư mục lưu trữ file upload", ex);
        }
    }

    public String storeFile(MultipartFile file) {
        log.info("Storing file: {}", file != null ? file.getOriginalFilename() : "null");

        validateFile(file);

        String originalFileName = StringUtils.cleanPath(file.getOriginalFilename());
        if (originalFileName.contains("..")) {
            throw new BadRequestException("Tên file chứa chuỗi đường dẫn không hợp lệ: " + originalFileName);
        }

        String uniqueFileName = UUID.randomUUID() + "_" + originalFileName;

        try {
            Path targetLocation = this.fileStorageLocation.resolve(uniqueFileName).normalize();
            if (!targetLocation.startsWith(this.fileStorageLocation)) {
                throw new BadRequestException("Đường dẫn lưu trữ file không hợp lệ");
            }
            Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);

            log.info("File stored successfully: {}", uniqueFileName);
            return uniqueFileName;
        } catch (IOException ex) {
            log.error("Could not store file {}", originalFileName, ex);
            throw new FileStorageException("Không thể lưu file " + originalFileName + ". Vui lòng thử lại!", ex);
        }
    }

    public Resource loadFileAsResource(String fileName) {
        log.debug("Loading file as resource: {}", fileName);

        try {
            Path filePath = this.fileStorageLocation.resolve(fileName).normalize();
            if (!filePath.startsWith(this.fileStorageLocation)) {
                throw new BadRequestException("Đường dẫn truy cập file không hợp lệ");
            }
            Resource resource = new UrlResource(filePath.toUri());

            if (resource.exists() && resource.isReadable()) {
                return resource;
            } else {
                throw new ResourceNotFoundException("Không tìm thấy file: " + fileName);
            }
        } catch (MalformedURLException ex) {
            log.error("Invalid file path: {}", fileName, ex);
            throw new ResourceNotFoundException("Đường dẫn file không hợp lệ: " + fileName);
        }
    }

    public boolean deleteFile(String fileName) {
        if (!StringUtils.hasText(fileName)) {
            return false;
        }
        log.info("Deleting file: {}", fileName);

        try {
            Path filePath = this.fileStorageLocation.resolve(fileName).normalize();
            if (!filePath.startsWith(this.fileStorageLocation)) {
                log.warn("Blocked attempt to delete file outside upload directory: {}", fileName);
                return false;
            }
            boolean deleted = Files.deleteIfExists(filePath);

            if (deleted) {
                log.info("File deleted successfully: {}", fileName);
            } else {
                log.warn("File not found for deletion: {}", fileName);
            }

            return deleted;
        } catch (IOException ex) {
            log.error("Could not delete file {}", fileName, ex);
            return false;
        }
    }

    public long getFileSize(String fileName) {
        try {
            Path filePath = this.fileStorageLocation.resolve(fileName).normalize();
            return Files.size(filePath);
        } catch (IOException ex) {
            log.error("Could not get file size for {}", fileName, ex);
            return -1;
        }
    }

    public boolean fileExists(String fileName) {
        Path filePath = this.fileStorageLocation.resolve(fileName).normalize();
        return Files.exists(filePath);
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("File upload không được để trống");
        }

        if (file.getSize() > maxFileSize) {
            throw new BadRequestException("Kích thước file vượt quá giới hạn tối đa " + maxFileSize + " bytes");
        }

        String contentType = file.getContentType();
        if (contentType == null || !allowedContentTypes.contains(contentType)) {
            throw new BadRequestException("Định dạng file không được hỗ trợ: " + contentType);
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.trim().isEmpty()) {
            throw new BadRequestException("Tên file không được để trống");
        }
    }
}
