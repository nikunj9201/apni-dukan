package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.config.R2Properties;
import com.apnidukan.apnidukan.config.R2StorageConfiguration;
import com.apnidukan.apnidukan.dto.response.ProductImageResponse;
import com.apnidukan.apnidukan.entity.Product;
import com.apnidukan.apnidukan.entity.Shop;
import com.apnidukan.apnidukan.entity.Shopkeeper;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.ProductImageRepository;
import com.apnidukan.apnidukan.repository.ProductRepository;
import com.apnidukan.apnidukan.repository.ShopRepository;
import com.apnidukan.apnidukan.repository.ShopkeeperRepository;
import com.apnidukan.apnidukan.service.ImageStorageService;
import com.apnidukan.apnidukan.service.ProductImageService;
import com.apnidukan.apnidukan.service.ShopImageService;
import com.apnidukan.apnidukan.service.StorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ImageStorageServiceTests {
    @Mock private StorageService storageService;
    @Mock private ProductImageRepository productImageRepository;
    @Mock private ProductRepository productRepository;
    @Mock private ShopRepository shopRepository;
    @Mock private ShopkeeperRepository shopkeeperRepository;

    @Test
    void acceptsRealPngAndUploadsOptimizedJpegVariantsWithUniqueKeys() throws Exception {
        ImageStorageService service = new ImageStorageService(storageService);

        ImageStorageService.StoredImage stored = service.store("shops/12/products/9", imageFile("image/png"));

        assertThat(stored.contentType()).isEqualTo("image/jpeg");
        assertThat(stored.width()).isEqualTo(80);
        assertThat(stored.height()).isEqualTo(40);
        assertThat(stored.thumbnailKey()).endsWith("/thumbnail.jpg");
        assertThat(stored.mediumKey()).endsWith("/medium.jpg");
        assertThat(stored.largeKey()).endsWith("/large.jpg");
        assertThat(stored.thumbnailKey()).startsWith("shops/12/products/9/");
        assertThat(stored.thumbnailKey()).doesNotContain("..");
        verify(storageService, times(3)).upload(anyString(), any(), eq("image/jpeg"), anyString());
    }

    @Test
    void rejectsExecutableBytesEvenWhenFilenameAndContentTypeClaimPng() {
        ImageStorageService service = new ImageStorageService(storageService);
        MockMultipartFile file = new MockMultipartFile("file", "not-really.png",
                "image/png", "MZ-not-an-image".getBytes());

        assertThatThrownBy(() -> service.store("shops/1/logo", file))
                .isInstanceOf(ApiException.class)
                .hasMessage("Only JPEG and PNG images are supported");
        verify(storageService, never()).upload(anyString(), any(), anyString(), anyString());
    }

    @Test
    void rejectsMimeTypeThatDoesNotMatchDecodedImage() throws Exception {
        ImageStorageService service = new ImageStorageService(storageService);

        assertThatThrownBy(() -> service.store("shops/1/logo", imageFile("image/jpeg")))
                .isInstanceOf(ApiException.class)
                .hasMessage("Declared content type does not match the image data");
        verify(storageService, never()).upload(anyString(), any(), anyString(), anyString());
    }

    @Test
    void removesPreviouslyUploadedVariantsWhenALaterUploadFails() throws Exception {
        ImageStorageService service = new ImageStorageService(storageService);
        AtomicInteger uploads = new AtomicInteger();
        doAnswer(invocation -> {
            if (uploads.incrementAndGet() == 2) {
                throw new IllegalStateException("R2 upload failed");
            }
            return null;
        }).when(storageService).upload(anyString(), any(), anyString(), anyString());

        assertThatThrownBy(() -> service.store("shops/1/logo", imageFile("image/png")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("R2 upload failed");
        verify(storageService).delete(argThat(key -> key.endsWith("/thumbnail.jpg")));
    }

    @Test
    void productImageUploadRequiresTheAuthenticatedShopkeeperToOwnTheShop() throws Exception {
        Shopkeeper owner = new Shopkeeper();
        owner.setId(5L);
        when(shopkeeperRepository.findByUser_Id(40L)).thenReturn(Optional.of(owner));
        when(shopRepository.findByIdAndShopkeeper_Id(12L, 5L)).thenReturn(Optional.empty());
        ImageStorageService imageStorage = mock(ImageStorageService.class);
        ProductImageService service = new ProductImageService(productImageRepository, productRepository,
                shopRepository, shopkeeperRepository, imageStorage);

        assertThatThrownBy(() -> service.upload(40L, 12L, 9L, imageFile("image/png"), 0, false))
                .isInstanceOf(ApiException.class)
                .hasMessage("Shop not found");
        verify(imageStorage, never()).store(anyString(), any());
    }

    @Test
    void productImageUploadPersistsMetadataAndKeepsImageKeysShopScoped() throws Exception {
        Shopkeeper owner = new Shopkeeper();
        owner.setId(5L);
        Shop shop = new Shop();
        shop.setId(12L);
        Product product = new Product();
        product.setId(9L);
        product.setShop(shop);
        when(shopkeeperRepository.findByUser_Id(40L)).thenReturn(Optional.of(owner));
        when(shopRepository.findByIdAndShopkeeper_Id(12L, 5L)).thenReturn(Optional.of(shop));
        when(productRepository.findLockedByIdAndShopId(9L, 12L)).thenReturn(Optional.of(product));
        when(productImageRepository.countByProduct_Id(9L)).thenReturn(0L);
        when(productImageRepository.findAllByProduct_IdOrderByPrimaryDescDisplayOrderAscIdAsc(9L))
                .thenReturn(List.of());
        ImageStorageService imageStorage = mock(ImageStorageService.class);
        when(imageStorage.store(eq("shops/12/products/9"), any())).thenReturn(
                new ImageStorageService.StoredImage("shops/12/products/9/abc/thumbnail.jpg",
                        "shops/12/products/9/abc/medium.jpg", "shops/12/products/9/abc/large.jpg",
                        "image/jpeg", 500L, 1600, 800));
        when(imageStorage.url(anyString())).thenReturn("https://images.example.test/image.jpg");
        when(productImageRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            var image = invocation.<com.apnidukan.apnidukan.entity.ProductImage>getArgument(0);
            image.setId(18L);
            return image;
        });
        ProductImageService service = new ProductImageService(productImageRepository, productRepository,
                shopRepository, shopkeeperRepository, imageStorage);

        ProductImageResponse response = service.upload(40L, 12L, 9L, imageFile("image/png"), 1, false);

        assertThat(response.imageId()).isEqualTo(18L);
        assertThat(response.primary()).isTrue();
        assertThat(response.fileSize()).isEqualTo(500L);
        verify(productImageRepository).saveAndFlush(argThat(image ->
                image.getImageKey().startsWith("shops/12/products/9/")
                        && image.getProduct().getId().equals(9L)));
    }

    @Test
    void shopImageUploadRequiresShopOwnershipBeforeWritingStorage() throws Exception {
        when(shopRepository.findLockedByIdAndShopkeeperUserId(12L, 40L)).thenReturn(Optional.empty());
        ImageStorageService imageStorage = mock(ImageStorageService.class);
        ShopImageService service = new ShopImageService(shopRepository, imageStorage);

        assertThatThrownBy(() -> service.upload(40L, 12L, "logo", imageFile("image/png")))
                .isInstanceOf(ApiException.class)
                .hasMessage("Shop not found");
        verify(imageStorage, never()).store(anyString(), any());
    }

    @Test
    void incompleteR2ConfigurationIsRejectedBeforeClientConstruction() {
        R2StorageConfiguration configuration = new R2StorageConfiguration();

        assertThatThrownBy(() -> configuration.r2S3Client(new R2Properties()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("R2 enabled but one or more required storage settings are missing");
    }

    @Test
    void configuredR2S3ClientAndPresignerCanBeConstructedWithoutExposingCredentials() {
        R2Properties properties = new R2Properties();
        properties.setEnabled(true);
        properties.setAccountId("account-id");
        properties.setAccessKeyId("access-key");
        properties.setSecretAccessKey("secret-key");
        properties.setBucket("private-images");
        R2StorageConfiguration configuration = new R2StorageConfiguration();

        try (var client = configuration.r2S3Client(properties);
             var presigner = configuration.r2S3Presigner(properties)) {
            assertThat(client.serviceName()).isEqualTo("s3");
            assertThat(presigner).isNotNull();
        }
    }

    private MockMultipartFile imageFile(String contentType) throws Exception {
        BufferedImage image = new BufferedImage(80, 40, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        return new MockMultipartFile("file", "uploaded-file.dat", contentType, bytes.toByteArray());
    }
}
