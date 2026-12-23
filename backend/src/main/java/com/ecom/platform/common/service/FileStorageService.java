package com.ecom.platform.common.service;

import com.ecom.platform.common.exception.BusinessRuleException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * WHY local disk storage for now (not S3): this keeps Phase 6 self-
 * contained without requiring AWS credentials/setup right now. The
 * "Cloud Ready" requirement from the original project spec is satisfied
 * by isolating ALL storage logic behind this ONE class - swapping to S3
 * later (Phase 13/AWS deployment) means rewriting THIS class only;
 * ProductController and everything calling it never changes, because
 * they depend on the store()/method contract, not the storage mechanism -
 * the exact same interface-isolation principle used for Cart -> Redis.
 */
@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);

    // WHY an explicit allowlist of extensions instead of trusting the
    // client-provided Content-Type header: Content-Type is trivially
    // spoofable (a client can label a .exe as image/png). Checking the
    // actual file EXTENSION plus size limit is a basic, cheap guard - a
    // production system would go further and inspect the file's magic
    // bytes/actual content, not just its name, to prevent disguised
    // malicious uploads.
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    public String store(MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessRuleException("EMPTY_FILE", "Uploaded file is empty");
        }

        String originalFilename = StringUtils.cleanPath(file.getOriginalFilename() != null ? file.getOriginalFilename() : "");
        String extension = getExtension(originalFilename);

        if (!ALLOWED_EXTENSIONS.contains(extension.toLowerCase())) {
            throw new BusinessRuleException("INVALID_FILE_TYPE",
                    "Only image files are allowed: " + ALLOWED_EXTENSIONS);
        }

        // WHY generate a random UUID filename instead of keeping the
        // original: (1) prevents filename collisions between different
        // uploads, (2) prevents PATH TRAVERSAL attacks - a malicious
        // filename like "../../etc/passwd" could otherwise escape the
        // intended upload directory entirely if used directly.
        String storedFilename = UUID.randomUUID() + "." + extension;

        try {
            Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(uploadPath);

            Path targetPath = uploadPath.resolve(storedFilename);
            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

            log.info("Stored file: {} (original: {})", storedFilename, originalFilename);
            // WHY return a URL path (/uploads/xxx), not a filesystem path:
            // the CALLER (ProductController) needs something usable
            // directly in a <img src="..."> tag from the frontend - a raw
            // server filesystem path is meaningless to a browser.
            return "/uploads/" + storedFilename;
        } catch (IOException ex) {
            throw new RuntimeException("Failed to store file: " + originalFilename, ex);
        }
    }

    public List<String> storeAll(List<MultipartFile> files) {
        return files.stream().map(this::store).toList();
    }

    private String getExtension(String filename) {
        int lastDot = filename.lastIndexOf('.');
        if (lastDot == -1 || lastDot == filename.length() - 1) {
            throw new BusinessRuleException("INVALID_FILE_TYPE", "File must have a valid extension");
        }
        return filename.substring(lastDot + 1);
    }
}