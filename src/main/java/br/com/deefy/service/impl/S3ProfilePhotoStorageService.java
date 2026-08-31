package br.com.deefy.service.impl;

import br.com.deefy.exception.ProfilePhotoStorageException;
import br.com.deefy.model.User;
import br.com.deefy.service.ProfilePhotoStorageService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@ConditionalOnProperty(name = "storage.provider", havingValue = "s3", matchIfMissing = true)
public class S3ProfilePhotoStorageService implements ProfilePhotoStorageService {

    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp",
            "image/gif",
            "image/svg+xml"
    );

    private final S3Client s3Client;

    @Value("${aws.s3.bucket:deefy-bucket-app}")
    private String bucket;

    @Value("${aws.s3.public-base-url:}")
    private String publicBaseUrl;

    @Value("${aws.s3.endpoint:}")
    private String endpoint;

    @Value("${aws.s3.region:us-east-1}")
    private String region;

    @Value("${aws.s3.prefix.profiles:fotos-de-perfil}")
    private String prefixProfiles;

    public S3ProfilePhotoStorageService(S3Client s3Client) {
        this.s3Client = s3Client;
    }

    @Override
    public String uploadProfilePhoto(User user, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ProfilePhotoStorageException("Arquivo de foto de perfil não pode estar vazio.");
        }

        String contentType = resolveContentType(file);
        if (!ALLOWED_IMAGE_TYPES.contains(contentType)) {
            throw new ProfilePhotoStorageException("Tipo de arquivo não suportado para foto de perfil: " + contentType);
        }

        ensureBucketExists(bucket);

        String extension = resolveExtension(file.getOriginalFilename());
        String objectName = prefixProfiles + "/" + (user != null && user.getId() != null ? user.getId() : UUID.randomUUID()) + extension;

        try {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(objectName)
                            .contentType(contentType)
                            .build(),
                    RequestBody.fromInputStream(file.getInputStream(), file.getSize())
            );
        } catch (IOException ex) {
            throw new ProfilePhotoStorageException("Erro ao ler a foto antes do upload para S3.", ex);
        } catch (Exception ex) {
            throw new ProfilePhotoStorageException("Erro ao enviar foto de perfil para o bucket S3.", ex);
        }

        return buildPublicUrl(bucket, objectName);
    }

    private void ensureBucketExists(String bucketName) {
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(bucketName).build());
        } catch (NoSuchBucketException ex) {
            throw new ProfilePhotoStorageException("Bucket S3 não encontrado: " + bucketName + ". Crie o bucket antes do upload.", ex);
        } catch (Exception ex) {
            throw new ProfilePhotoStorageException("Não foi possível validar o bucket S3: " + bucketName, ex);
        }
    }

    static String getString(String bucketName, String objectName, String publicBaseUrl, String endpoint, String region) {
        if (StringUtils.hasText(publicBaseUrl)) {
            String normalizedBase = publicBaseUrl.endsWith("/") ? publicBaseUrl.substring(0, publicBaseUrl.length() - 1) : publicBaseUrl;
            return normalizedBase + "/" + bucketName + "/" + objectName;
        }

        if (StringUtils.hasText(endpoint)) {
            String normalizedBase = endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
            return normalizedBase + "/" + bucketName + "/" + objectName;
        }

        return "https://" + bucketName + ".s3." + region + ".amazonaws.com/" + objectName;
    }

    private String buildPublicUrl(String bucketName, String objectName) {
        return getString(bucketName, objectName, publicBaseUrl, endpoint, region);
    }

    private String resolveContentType(MultipartFile file) {
        String contentType = file.getContentType();
        if (contentType == null || contentType.isBlank()) {
            return "application/octet-stream";
        }
        return contentType.toLowerCase(Locale.ROOT);
    }

    private String resolveExtension(String originalFilename) {
        if (!StringUtils.hasText(originalFilename) || !originalFilename.contains(".")) {
            return ".png";
        }

        String extension = originalFilename.substring(originalFilename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        return "." + extension;
    }
}
