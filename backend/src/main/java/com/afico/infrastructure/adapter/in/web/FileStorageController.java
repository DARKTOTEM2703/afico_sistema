package com.afico.infrastructure.adapter.in.web;

import com.afico.infrastructure.adapter.out.storage.FileStorageService;
import com.afico.infrastructure.security.CurrentUser;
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
@RequestMapping("/api/v1/files")
@RequiredArgsConstructor
@Slf4j
public class FileStorageController {

    // Lista cerrada: image/* dejaría pasar SVG, que puede ejecutar código en el navegador
    private static final java.util.Set<String> IMAGE_TYPES = java.util.Set.of("image/jpeg", "image/png", "image/webp");
    private static final java.util.Set<String> DOCUMENT_TYPES = java.util.Set.of(
            "image/jpeg", "image/png", "image/webp", "application/pdf");
    private static final int MAX_URL_MINUTES = 60;
    private static final java.util.regex.Pattern CLIENT_PHOTO = java.util.regex.Pattern.compile("client-(\\d{1,18})_.*");

    private final FileStorageService fileStorageService;
    private final CurrentUser currentUser;
    private final com.afico.infrastructure.adapter.out.persistence.repository.LoanRepository loans;

    /**
     * Upload genérico de archivo (público para solicitudes)
     * POST /api/v1/files/upload
     */
    @PostMapping("/upload")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
    public ResponseEntity<Map<String, String>> uploadFile(@RequestParam("file") MultipartFile file) {
        try {
            // Validar tamaño (max 10MB)
            if (file.getSize() > 10 * 1024 * 1024) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Archivo demasiado grande. Máximo 10MB"));
            }

            if (!DOCUMENT_TYPES.contains(file.getContentType())) {
                return ResponseEntity.badRequest().body(Map.of("error", "Tipo de archivo no permitido"));
            }

            String objectName = fileStorageService.uploadFile(file, "uploads");
            String presignedUrl = fileStorageService.getPresignedUrl(objectName, MAX_URL_MINUTES);

            Map<String, String> response = new HashMap<>();
            response.put("success", "true");
            response.put("objectName", objectName);
            response.put("url", presignedUrl);

            log.info("File uploaded: {}", objectName);
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error uploading file: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al subir archivo"));
        }
    }

    /**
     * Upload de imagen de perfil
     * POST /api/files/profile-image
     * Sin clientId es la foto de quien la sube; con clientId, la de ese cliente (oficina o su cobrador).
     * El inicio del nombre dice de quién es, y de ahí sale quién puede abrirla.
     */
    @PostMapping("/profile-image")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, String>> uploadProfileImage(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) Long clientId,
            org.springframework.security.core.Authentication authentication) {
        String owner = clientId == null ? userPrefix(authentication) : clientPrefix(clientId, authentication);
        try {
            // Validar que sea imagen
            String contentType = file.getContentType();
            if (!IMAGE_TYPES.contains(contentType)) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Solo se permiten imágenes JPG, PNG o WebP"));
            }

            // Validar tamaño (max 5MB)
            if (file.getSize() > 5 * 1024 * 1024) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Imagen demasiado grande. Máximo 5MB"));
            }

            String objectName = fileStorageService.uploadFile(file, "profile-images", owner);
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
                    .body(Map.of("error", "Error al subir imagen"));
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
            if (!DOCUMENT_TYPES.contains(contentType)) {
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
                    .body(Map.of("error", "Error al subir documento"));
        }
    }

    /**
     * Upload de comprobante de pago
     * POST /api/files/payment-receipt
     */
    @PostMapping("/payment-receipt")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR', 'COBRADOR')")
    public ResponseEntity<Map<String, String>> uploadPaymentReceipt(
            @RequestParam("file") MultipartFile file,
            org.springframework.security.core.Authentication authentication) {
        String owner = ownerPrefix(authentication);
        try {
            // Solo imágenes (fotos de comprobantes)
            String contentType = file.getContentType();
            if (!IMAGE_TYPES.contains(contentType)) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Solo se permiten imágenes JPG, PNG o WebP"));
            }

            // Validar tamaño (max 5MB)
            if (file.getSize() > 5 * 1024 * 1024) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Imagen demasiado grande. Máximo 5MB"));
            }

            String objectName = fileStorageService.uploadFile(file, "payment-receipts", owner);
            String presignedUrl = fileStorageService.getPresignedUrl(objectName, 60);

            Map<String, String> response = new HashMap<>();
            response.put("success", "true");
            response.put("objectName", objectName);
            response.put("url", presignedUrl);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error uploading payment receipt: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al subir comprobante"));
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
            @PathVariable String filename,
            org.springframework.security.core.Authentication authentication) {
        requireFileAccess(folder + "/" + filename, authentication);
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
            @RequestParam(defaultValue = "60") int expiryMinutes,
            org.springframework.security.core.Authentication authentication) {
        requireFileAccess(objectName, authentication);
        expiryMinutes = Math.max(1, Math.min(expiryMinutes, MAX_URL_MINUTES));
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
                    .body(Map.of("error", "Error generando URL"));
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
                    .body(Map.of("error", "Error eliminando archivo"));
        }
    }

    /**
     * La oficina abre todo. Una foto de perfil la abre además su dueño y, si es de un cliente, el cobrador que tiene con
     * él un préstamo vigente o vencido. Un cobrador abre solo los comprobantes que él subió. Lo anterior sin dueño en el nombre,
     * solo la oficina.
     */
    private void requireFileAccess(String objectName, org.springframework.security.core.Authentication authentication) {
        if (office(authentication)) {
            return;
        }
        String[] path = objectName.split("/", -1);
        boolean allowed = path.length == 2 && switch (path[0]) {
            case "profile-images" -> path[1].startsWith(userPrefix(authentication))
                    || assignedCollectorOf(path[1], authentication);
            case "payment-receipts" -> collector(authentication) && path[1].startsWith(ownerPrefix(authentication));
            default -> false;
        };
        if (!allowed) {
            throw new com.afico.domain.exception.ForbiddenOperationException("No tiene acceso a este archivo");
        }
    }

    private boolean assignedCollectorOf(String filename, org.springframework.security.core.Authentication authentication) {
        var client = CLIENT_PHOTO.matcher(filename);
        return collector(authentication) && client.matches()
                && collects(Long.valueOf(client.group(1)), authentication);
    }

    /** El cobrador tiene hoy un préstamo vigente o vencido de este cliente; uno ya cerrado no basta. */
    private boolean collects(Long clientId, org.springframework.security.core.Authentication authentication) {
        return loans.existsByClientIdAndCollectorIdAndStatusIn(clientId, currentUser.from(authentication).getId(),
                java.util.List.of("ACTIVE", "OVERDUE", "DEFAULTED"));
    }

    private String clientPrefix(Long clientId, org.springframework.security.core.Authentication authentication) {
        if (!office(authentication) && !(collector(authentication) && collects(clientId, authentication))) {
            throw new com.afico.domain.exception.ForbiddenOperationException("Este cliente no está en su cartera");
        }
        return "client-" + clientId + "_";
    }

    private String userPrefix(org.springframework.security.core.Authentication authentication) {
        return "user-" + ownerPrefix(authentication);
    }

    private static boolean office(org.springframework.security.core.Authentication authentication) {
        return authentication.getAuthorities().stream().map(Object::toString)
                .anyMatch(java.util.Set.of("ROLE_ADMIN", "ROLE_GERENTE", "ROLE_OPERADOR")::contains);
    }

    private static boolean collector(org.springframework.security.core.Authentication authentication) {
        return authentication.getAuthorities().stream().map(Object::toString).anyMatch("ROLE_COBRADOR"::equals);
    }

    private String ownerPrefix(org.springframework.security.core.Authentication authentication) {
        return currentUser.from(authentication).getId() + "_";
    }
}
