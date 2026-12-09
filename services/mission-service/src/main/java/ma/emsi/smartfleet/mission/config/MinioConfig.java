package ma.emsi.smartfleet.mission.config;

import com.amazonaws.auth.AWSStaticCredentialsProvider;
import com.amazonaws.auth.BasicAWSCredentials;
import com.amazonaws.client.builder.AwsClientBuilder;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.AmazonS3ClientBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Client MinIO compatible S3 pour les preuves de livraison. */
@Configuration
public class MinioConfig {

    @Bean
    public AmazonS3 amazonS3(@Value("${minio.endpoint:http://minio:9000}") String endpoint,
                             @Value("${minio.accessKey:minioadmin}") String accessKey,
                             @Value("${minio.secretKey:minio_dev_password_a_changer}") String secretKey) {
        return AmazonS3ClientBuilder.standard()
                .withEndpointConfiguration(new AwsClientBuilder.EndpointConfiguration(endpoint, "us-east-1"))
                .withCredentials(
                        new AWSStaticCredentialsProvider(new BasicAWSCredentials(accessKey, secretKey)))
                .withPathStyleAccessEnabled(true)
                .build();
    }
}
