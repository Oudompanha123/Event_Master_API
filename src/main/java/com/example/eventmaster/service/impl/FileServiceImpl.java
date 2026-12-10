package com.example.eventmaster.service.impl;

import com.example.eventmaster.exception.ApiException;
import com.example.eventmaster.exception.ErrorCode;
import com.example.eventmaster.service.FileService;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class FileServiceImpl implements FileService {
    //store image in images folder
    private final Path path = Paths.get("src/main/resources/images");
    @Override
    public String saveFile(MultipartFile file) throws IOException {
        String fileName = file.getOriginalFilename();
        String type = file.getContentType();
        assert fileName != null;
        assert type != null;

        fileName = switch (type) {
            case "image/png" -> UUID.randomUUID() + ".png";
            case "image/jpeg" -> UUID.randomUUID() + ".jpeg";
            case "image/jpg" -> UUID.randomUUID() + ".jpg";
            case "image/webp" -> UUID.randomUUID() + ".webp";
            case "application/pdf" -> UUID.randomUUID() + ".pdf";
            default -> throw new ApiException(ErrorCode.FILE_FORMAT_NOT_SUPPORTED);
        };

        if (!Files.exists(path))
            Files.createDirectories(path);
        Files.copy(file.getInputStream(), path.resolve(fileName));
        return fileName;
    }


    @Override
    public Resource getFileByFileName(String fileName) throws IOException {
        //get file path
        Path path = Paths.get("src/main/resources/images/" + fileName);
        //read file as byte
        return new ByteArrayResource(Files.readAllBytes(path));
    }
}


