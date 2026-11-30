package com.afico.infrastructure.adapter.in.web;

import com.afico.infrastructure.application.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * REST Controller para gestión de archivos
 * - Upload de imágenes de perfil
 * - Upload de documentos de préstamos
 * - Upload de comprobantes de pago
 * - Download de archivos
 * - URLs pre-firmadas
 */
@RestController
@RequestMapping({"/api/files", "/api/v1/files"})
@RequiredArgsConstructor
@Slf4j
public class FileStorageController {

    private final FileStorageService fileStorageService;
    
    /**
     * Upload genérico de archivo (público para solicitudes)
     * POST /api/v1/files/upload
     */
    @PostMapping("/upload")
    public ResponseEntity<Map<String, String>> uploadFile(@RequestParam("file") MultipartFile file) {
        try {
            // Validar tamaño (max 10MB)
            if (file.getSize() > 10 * 1024 * 1024) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Archivo demasiado grande. Máximo 10MB"));
            }

            String objectName = fileStorageService.uploadFile(file, "uploads");
            String presignedUrl = fileStorageService.getPresignedUrl(objectName, 60 * 24 * 7); // 7 días

            Map<String, String> response = new HashMap<>();
            response.put("success", "true");
            response.put("objectName", objectName);
            response.put("url", presignedUrl);

            log.info("File uploaded: {}", objectName);
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error uploading file: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al subir archivo: " + e.getMessage()));
        }
    }

    /**
     * Upload de imagen de perfil
     * POST /api/files/profile-image
     */
    @PostMapping("/profile-image")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, String>> uploadProfileImage(@RequestParam("file") MultipartFile file) {
        try {
            // Validar que sea imagen
            String contentType = file.getContentType();
            if (contentType == null || !contentType.startsWith("image/")) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Solo se permiten imágenes"));
            }

            // Validar tamaño (max 5MB)
            if (file.getSize() > 5 * 1024 * 1024) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Imagen demasiado grande. Máximo 5MB"));
            }

            String objectName = fileStorageService.uploadFile(file, "profile-images");
            String presignedUrl = fileStorageService.getPresignedUrl(objectName, 60); // 1 hora

            Map<String, String> response = new HashMap<>();
            response.put("success", "true");
            response.put("objectName", objectName);
            response.put("url", presignedUrl);

            log.info("Profile image uploaded: {}", objectName);
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error uploading profile image: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al subir imagen: " + e.getMessage()));
        }
    }

    /**
     * Upload de documento de préstamo
     * POST /api/files/loan-document
     */
    @PostMapping("/loan-document")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
    public ResponseEntity<Map<String, String>> uploadLoanDocument(@RequestParam("file") MultipartFile file) {
        try {
            // Validar tipo de archivo (PDF, imagen, Word)
            String contentType = file.getContentType();
            if (contentType == null || (!contentType.startsWith("image/") 
                    && !contentType.equals("application/pdf")
                    && !contentType.startsWith("application/msword")
                    && !contentType.startsWith("application/vnd.openxmlformats"))) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Tipo de archivo no permitido"));
            }

            // Validar tamaño (max 10MB)
            if (file.getSize() > 10 * 1024 * 1024) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Archivo demasiado grande. Máximo 10MB"));
            }

            String objectName = fileStorageService.uploadFile(file, "loan-documents");
            String presignedUrl = fileStorageService.getPresignedUrl(objectName, 60);

            Map<String, String> response = new HashMap<>();
            response.put("success", "true");
            response.put("objectName", objectName);
            response.put("url", presignedUrl);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error uploading loan document: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al subir documento: " + e.getMessage()));
        }
    }

    /**
     * Upload de comprobante de pago
     * POST /api/files/payment-receipt
     */
    @PostMapping("/payment-receipt")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR', 'COBRADOR')")
    public ResponseEntity<Map<String, String>> uploadPaymentReceipt(@RequestParam("file") MultipartFile file) {
        try {
            // Solo imágenes (fotos de comprobantes)
            String contentType = file.getContentType();
            if (contentType == null || !contentType.startsWith("image/")) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Solo se permiten imágenes"));
            }

            // Validar tamaño (max 5MB)
            if (file.getSize() > 5 * 1024 * 1024) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Imagen demasiado grande. Máximo 5MB"));
            }

            String objectName = fileStorageService.uploadFile(file, "payment-receipts");
            String presignedUrl = fileStorageService.getPresignedUrl(objectName, 60);

            Map<String, String> response = new HashMap<>();
            response.put("success", "true");
            response.put("objectName", objectName);
            response.put("url", presignedUrl);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error uploading payment receipt: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al subir comprobante: " + e.getMessage()));
        }
    }

    /**
     * Download de archivo (streaming)
     * GET /api/files/download/{folder}/{filename}
     */
    @GetMapping("/download/{folder}/{filename}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<InputStreamResource> downloadFile(
            @PathVariable String folder,
            @PathVariable String filename) {
        try {
            String objectName = folder + "/" + filename;

            if (!fileStorageService.fileExists(objectName)) {
                return ResponseEntity.notFound().build();
            }

            InputStream inputStream = fileStorageService.downloadFile(objectName);
            Map<String, String> metadata = fileStorageService.getFileMetadata(objectName);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(metadata.get("contentType")));
            headers.setContentDispositionFormData("attachment", filename);

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(new InputStreamResource(inputStream));

        } catch (Exception e) {
            log.error("Error downloading file: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Genera URL pre-firmada para acceso temporal
     * GET /api/files/presigned-url?objectName={objectName}&expiryMinutes={minutes}
     */
    @GetMapping("/presigned-url")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, String>> getPresignedUrl(
            @RequestParam String objectName,
            @RequestParam(defaultValue = "60") int expiryMinutes) {
        try {
            if (!fileStorageService.fileExists(objectName)) {
                return ResponseEntity.notFound().build();
            }

            String url = fileStorageService.getPresignedUrl(objectName, expiryMinutes);

            return ResponseEntity.ok(Map.of(
                    "success", "true",
                    "url", url,
                    "expiresIn", expiryMinutes + " minutes"
            ));

        } catch (Exception e) {
            log.error("Error generating presigned URL: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error generando URL: " + e.getMessage()));
        }
    }

    /**
     * Elimina un archivo
     * DELETE /api/files/{folder}/{filename}
     */
    @DeleteMapping("/{folder}/{filename}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
    public ResponseEntity<Map<String, String>> deleteFile(
            @PathVariable String folder,
            @PathVariable String filename) {
        try {
            String objectName = folder + "/" + filename;

            if (!fileStorageService.fileExists(objectName)) {
                return ResponseEntity.notFound().build();
            }

            fileStorageService.deleteFile(objectName);

            return ResponseEntity.ok(Map.of(
                    "success", "true",
                    "message", "Archivo eliminado exitosamente"
            ));

        } catch (Exception e) {
            log.error("Error deleting file: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error eliminando archivo: " + e.getMessage()));
        }
    }
}
