package com.afico.infrastructure.application.service;

import io.minio.*;
import io.minio.errors.*;
import io.minio.http.Method;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.PostConstruct;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Servicio para almacenamiento de archivos en MinIO usando Streams
 * - Upload con streaming (sin cargar todo en memoria)
 * - Download con streaming
 * - Generación de URLs pre-firmadas
 * - Soporte para imágenes, PDFs, documentos
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FileStorageService {

    private final MinioClient minioClient;

    @Value("${app.minio.bucket}")
    private String bucketName;

    /**
     * Inicializa el bucket si no existe
     */
    @PostConstruct
    public void init() {
        try {
            boolean bucketExists = minioClient.bucketExists(
                    BucketExistsArgs.builder().bucket(bucketName).build()
            );

            if (!bucketExists) {
                minioClient.makeBucket(
                        MakeBucketArgs.builder().bucket(bucketName).build()
                );
                log.info("Created MinIO bucket: {}", bucketName);
            } else {
                log.info("MinIO bucket already exists: {}", bucketName);
            }
        } catch (Exception e) {
            log.error("Error initializing MinIO bucket: {}", e.getMessage(), e);
        }
    }

    /**
     * Upload de archivo usando Stream (eficiente para archivos grandes)
     * 
     * @param file Archivo multipart del request
     * @param folder Carpeta dentro del bucket (ej: "profile-images", "loan-documents")
     * @return URL del archivo subido
     */
    public String uploadFile(MultipartFile file, String folder) throws IOException {
        try {
            // Generar nombre único
            String originalFilename = file.getOriginalFilename();
            String extension = originalFilename != null && originalFilename.contains(".")
                    ? originalFilename.substring(originalFilename.lastIndexOf("."))
                    : "";
            String filename = UUID.randomUUID().toString() + extension;
            String objectName = folder + "/" + filename;

            // Metadata
            Map<String, String> metadata = new HashMap<>();
            metadata.put("original-filename", originalFilename);
            metadata.put("uploaded-by", "afico-system");

            // Upload con streaming (NO carga todo en memoria)
            try (InputStream inputStream = file.getInputStream()) {
                minioClient.putObject(
                        PutObjectArgs.builder()
                                .bucket(bucketName)
                                .object(objectName)
                                .stream(inputStream, file.getSize(), -1)
                                .contentType(file.getContentType())
                                .userMetadata(metadata)
                                .build()
                );
            }

            log.info("File uploaded successfully: {}", objectName);
            return objectName;

        } catch (Exception e) {
            log.error("Error uploading file: {}", e.getMessage(), e);
            throw new IOException("Failed to upload file", e);
        }
    }

    /**
     * Upload de archivo desde InputStream (para casos custom)
     */
    public String uploadStream(InputStream inputStream, String filename, String contentType, long size, String folder) throws IOException {
        try {
            String objectName = folder + "/" + filename;

            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .stream(inputStream, size, -1)
                            .contentType(contentType)
                            .build()
            );

            log.info("Stream uploaded successfully: {}", objectName);
            return objectName;

        } catch (Exception e) {
            log.error("Error uploading stream: {}", e.getMessage(), e);
            throw new IOException("Failed to upload stream", e);
        }
    }

    /**
     * Download de archivo como Stream (eficiente para archivos grandes)
     */
    public InputStream downloadFile(String objectName) throws IOException {
        try {
            return minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .build()
            );
        } catch (Exception e) {
            log.error("Error downloading file: {}", e.getMessage(), e);
            throw new IOException("Failed to download file", e);
        }
    }

    /**
     * Genera URL pre-firmada para acceso temporal (sin autenticación)
     * Útil para mostrar imágenes en frontend
     * 
     * @param objectName Nombre del objeto en MinIO
     * @param expiryMinutes Minutos de validez (máx 7 días)
     * @return URL pre-firmada
     */
    public String getPresignedUrl(String objectName, int expiryMinutes) throws IOException {
        try {
            return minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(bucketName)
                            .object(objectName)
                            .expiry(expiryMinutes, TimeUnit.MINUTES)
                            .build()
            );
        } catch (Exception e) {
            log.error("Error generating presigned URL: {}", e.getMessage(), e);
            throw new IOException("Failed to generate presigned URL", e);
        }
    }

    /**
     * Genera URL pre-firmada para upload directo desde frontend
     */
    public String getPresignedUploadUrl(String objectName, int expiryMinutes) throws IOException {
        try {
            return minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.PUT)
                            .bucket(bucketName)
                            .object(objectName)
                            .expiry(expiryMinutes, TimeUnit.MINUTES)
                            .build()
            );
        } catch (Exception e) {
            log.error("Error generating presigned upload URL: {}", e.getMessage(), e);
            throw new IOException("Failed to generate presigned upload URL", e);
        }
    }

    /**
     * Elimina un archivo del bucket
     */
    public void deleteFile(String objectName) throws IOException {
        try {
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .build()
            );
            log.info("File deleted successfully: {}", objectName);
        } catch (Exception e) {
            log.error("Error deleting file: {}", e.getMessage(), e);
            throw new IOException("Failed to delete file", e);
        }
    }

    /**
     * Verifica si un archivo existe
     */
    public boolean fileExists(String objectName) {
        try {
            minioClient.statObject(
                    StatObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .build()
            );
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Obtiene metadata de un archivo
     */
    public Map<String, String> getFileMetadata(String objectName) throws IOException {
        try {
            StatObjectResponse stat = minioClient.statObject(
                    StatObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .build()
            );

            Map<String, String> metadata = new HashMap<>();
            metadata.put("size", String.valueOf(stat.size()));
            metadata.put("contentType", stat.contentType());
            metadata.put("lastModified", stat.lastModified().toString());
            metadata.putAll(stat.userMetadata());

            return metadata;
        } catch (Exception e) {
            log.error("Error getting file metadata: {}", e.getMessage(), e);
            throw new IOException("Failed to get file metadata", e);
        }
    }
}
