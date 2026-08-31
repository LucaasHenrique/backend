package br.com.deefy.service.impl;

import br.com.deefy.service.CatalogStorageService;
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

import static br.com.deefy.service.impl.S3ProfilePhotoStorageService.getString;

@Service
@ConditionalOnProperty(name = "storage.provider", havingValue = "s3", matchIfMissing = true)
public class S3CatalogStorageService implements CatalogStorageService {

    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp",
            "image/gif",
            "image/svg+xml"
    );

    private static final Set<String> ALLOWED_AUDIO_TYPES = Set.of(
            "audio/mpeg",
            "audio/mp3",
            "audio/wav",
            "audio/x-wav",
            "audio/m4a",
            "audio/aac",
            "audio/ogg",
            "audio/flac"
    );

    private final S3Client s3Client;

    @Value("${aws.s3.bucket:deefy-bucket-app}")
    private String bucket;

    @Value("${aws.s3.public-base-url:}")
    private String publicBaseUrl;

    @Value("${aws.s3.region:us-east-1}")
    private String region;

    @Value("${aws.s3.endpoint:}")
    private String endpoint;

    @Value("${aws.s3.prefix.musicas:musicas}")
    private String prefixMusicas;

    @Value("${aws.s3.prefix.imagens:imagens}")
    private String prefixImagens;

    @Value("${aws.s3.prefix.profiles:fotos-de-perfil}")
    private String prefixProfiles;

    public S3CatalogStorageService(S3Client s3Client) {
        this.s3Client = s3Client;
    }

    @Override
    public String uploadImage(MultipartFile file) {
        return upload(file, bucket, prefixImagens, ALLOWED_IMAGE_TYPES);
    }

    @Override
    public String uploadAudio(MultipartFile file) {
        return upload(file, bucket, prefixMusicas, ALLOWED_AUDIO_TYPES);
    }

    private String upload(MultipartFile file, String bucketName, String type, Set<String> allowedTypes) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Arquivo " + type + " nao pode estar vazio.");
        }

        String contentType = resolveContentType(file);
        if (!allowedTypes.contains(contentType)) {
            throw new IllegalArgumentException("Tipo de arquivo nao suportado para " + type + ": " + contentType);
        }

        ensureBucketExists(bucketName);

        String extension = resolveExtension(file.getOriginalFilename());
        String objectName = type + "/" + UUID.randomUUID() + extension;

        try {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucketName)
                            .key(objectName)
                            .contentType(contentType)
                            .build(),
                    RequestBody.fromInputStream(file.getInputStream(), file.getSize())
            );
        } catch (IOException ex) {
            throw new IllegalStateException("Erro ao ler o arquivo antes do upload para S3: " + bucketName, ex);
        } catch (Exception ex) {
            throw new IllegalStateException("Erro ao enviar arquivo para o bucket S3: " + bucketName, ex);
        }

        return buildPublicUrl(bucketName, objectName);
    }

    private void ensureBucketExists(String bucketName) {
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(bucketName).build());
        } catch (NoSuchBucketException ex) {
            throw new IllegalStateException("Bucket S3 nao encontrado: " + bucketName + ". Crie o bucket antes do upload.", ex);
        } catch (Exception ex) {
            throw new IllegalStateException("Nao foi possivel validar o bucket S3: " + bucketName, ex);
        }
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
            return "";
        }

        String extension = originalFilename.substring(originalFilename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        return "." + extension;
    }
}
