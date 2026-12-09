package ma.emsi.smartfleet.mission.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.model.ObjectMetadata;

import java.io.ByteArrayInputStream;

/** Stockage des preuves de livraison sur MinIO (API S3 compatible). */
@Component
public class MinioService {

    private final AmazonS3 s3;
    private final String bucket;
    private final String endpoint;

    public MinioService(AmazonS3 s3,
                        @Value("${minio.bucket:proofs-of-delivery}") String bucket,
                        @Value("${minio.endpoint:http://minio:9000}") String endpoint) {
        this.s3 = s3;
        this.bucket = bucket;
        this.endpoint = endpoint;
    }

    public String upload(byte[] content, String key, String contentType) {
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentLength(content.length);
        metadata.setContentType(contentType);
        s3.putObject(bucket, key, new ByteArrayInputStream(content), metadata);
        return key;
    }

    public String bucket() {
        return bucket;
    }

    public String objectUrl(String key) {
        return endpoint + "/" + bucket + "/" + key;
    }
}
