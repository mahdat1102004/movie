package com.movie.catalog_service.service;

import com.movie.catalog_service.exception.BadRequestException;
import com.movie.catalog_service.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class PosterStorageService {
    public static final String PUBLIC_PATH = "/api/v1/catalog/files/posters/";
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp");
    private static final Pattern SAFE_NAME = Pattern.compile("^[a-f0-9\\-]{36}\\.(jpg|png|webp)$");

    private final Path dir;
    private final String publicBaseUrl;

    public PosterStorageService(@Value("${app.upload-dir:uploads}") String uploadDir,
                                @Value("${app.public-base-url:http://localhost:8080}") String publicBaseUrl) {
        this.dir = Path.of(uploadDir, "posters").toAbsolutePath().normalize();
        this.publicBaseUrl = publicBaseUrl.replaceAll("/+$", "");
    }

    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BadRequestException("Chưa chọn ảnh poster");
        if (file.getSize() > MAX_BYTES) throw new BadRequestException("Ảnh poster tối đa 5MB");
        String ext = EXTENSIONS.get(file.getContentType());
        if (ext == null) throw new BadRequestException("Chỉ nhận ảnh JPG, PNG hoặc WEBP");
        String name = UUID.randomUUID() + "." + ext;
        try (InputStream in = file.getInputStream()) {
            Files.createDirectories(dir);
            Files.copy(in, dir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Không lưu được ảnh poster", e);
        }
        return publicBaseUrl + PUBLIC_PATH + name;
    }

    public Resource load(String name) {
        if (!SAFE_NAME.matcher(name).matches()) throw new ResourceNotFoundException("ảnh poster", name);
        Path file = dir.resolve(name).normalize();
        if (!file.startsWith(dir) || !Files.isRegularFile(file)) throw new ResourceNotFoundException("ảnh poster", name);
        try {
            return new UrlResource(file.toUri());
        } catch (MalformedURLException e) {
            throw new ResourceNotFoundException("ảnh poster", name);
        }
    }

    public String contentType(String name) {
        if (name.endsWith(".png")) return "image/png";
        if (name.endsWith(".webp")) return "image/webp";
        return "image/jpeg";
    }
}
